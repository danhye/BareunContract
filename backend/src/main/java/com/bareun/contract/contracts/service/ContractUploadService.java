package com.bareun.contract.contracts.service;

import com.bareun.contract.contracts.dto.ContractUploadResponse;
import com.bareun.contract.contracts.engine.PdfExtractor;
import com.bareun.contract.contracts.entity.AnalysisData;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.repository.AnalysisDataRepository;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.contracts.security.ContractAccessTokenGenerator;
import com.bareun.contract.contracts.security.RedisContractTokenRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import com.bareun.contract.progress.model.ProgressChannel;
import com.bareun.contract.progress.model.ProgressEvent;
import com.bareun.contract.progress.service.ProgressPublisher;
import com.bareun.contract.progress.service.AiCallbackTokenService;
import com.bareun.contract.global.metrics.CsvMetricsWriter;
import com.bareun.contract.contracts.dto.AnalysisRequestMessage;
import org.springframework.beans.factory.annotation.Value;


import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional
public class ContractUploadService {

    // 계약서인지 체크
    private final ContractRepository contractRepository;
    private final FileStorageService fileStorageService;

    private final ContractAccessTokenGenerator tokenGenerator;
    private final RedisContractTokenRepository tokenRepository;

    private final AnalysisDataRepository analysisDataRepository;
    private final PdfExtractor pdfExtractor;
    private final CsvMetricsWriter csvMetricsWriter;
    private final AnalysisMessageProducer analysisMessageProducer;
    private final PayloadFileService payloadFileService;
    private final DirectAiClientService directAiClientService;

    private final ProgressPublisher progressPublisher;
    private final AiCallbackTokenService aiCallbackTokenService;

    @Value("${app.ai.mode:mq}")
    private String aiMode;

    @Value("${spring.servlet.multipart.max-file-size}")
    private String maxFileSize;

    @Value("${pdf.max-pages:100}")
    private int maxPages;

    @Value("${pdf.validate.text:true}")
    private boolean validateText;

    @Value("${pdf.validate.text.max-pages:2}")
    private int validateTextMaxPages;

    @Value("${pdf.contract-filter.keywords:계약서,계약,약정서,합의서,협약서,업무협약,비밀유지,당사자,갑,을,병,목적,체결,계약일,작성일,발효일,시행일,주소,대표자,사업자등록번호,연락처,주식회사,가맹,본부,프랜차이즈,지사}")
    private String contractFilterKeywords;

    @Value("${pdf.contract-filter.min-text-length:30}")
    private int contractFilterMinTextLength;

    public ContractUploadResponse upload(MultipartFile file, String filename) {

        validatePdf(file);

        long startAt = System.currentTimeMillis();

        Contract contract = Contract.create(filename, "");
        contractRepository.save(contract);
        UUID contractId = contract.getId();
        System.out.println("[upload] contractId=" + contractId + ", filename=" + filename);

        String path;
        File savedFile;
       try {
            path = fileStorageService.savePdf(file, contractId);
            savedFile = new File(path);
        } catch (IOException e) {
            throw new GlobalException(ResultCode.FILE_SAVE_FAILED);
        }

        String accessToken = tokenGenerator.generate();
        tokenRepository.save(accessToken, contractId);
        String aiCallbackToken = aiCallbackTokenService.issue(contractId);

        contract.setOriginPath(path);
        contract.setStatus("ANALYZING");

        try {
            // 텍스트 추출 시작 직전 IN_PROGRESS 
            progressPublisher.publish(
                contractId,
                ProgressChannel.TEXT_EXTRACTION,
                ProgressEvent.ok(contractId.toString(), "TEXT_EXTRACTING", "IN_PROGRESS")
            );

            // 전처리
            List<AnalysisData> extractedChunks = pdfExtractor.process(savedFile, contract);

            // 텍스트 추출 후 DONE
            progressPublisher.publish(
                contractId,
                ProgressChannel.TEXT_EXTRACTION,
                ProgressEvent.ok(contractId.toString(), "TEXT_EXTRACTING", "DONE")
            );

            analysisDataRepository.saveAll(extractedChunks);
            String payloadPath = payloadFileService.writePayload(contractId, extractedChunks);
            AnalysisRequestMessage message = new AnalysisRequestMessage(
                    contractId,
                    filename,
                    payloadPath,
                    System.currentTimeMillis(),
                    aiCallbackToken
            );
            Runnable sendTask = () -> {
                if ("direct".equalsIgnoreCase(aiMode)) {
                    directAiClientService.send(contractId, payloadPath, aiCallbackToken);
                    csvMetricsWriter.logEvent("direct_send", contractId.toString(), startAt, System.currentTimeMillis());
                } else if ("direct-async".equalsIgnoreCase(aiMode)) {
                    directAiClientService.sendAsync(contractId, payloadPath, aiCallbackToken);
                    csvMetricsWriter.logEvent("direct_async_send", contractId.toString(), startAt, System.currentTimeMillis());
                } else {
                    analysisMessageProducer.send(message);
                    csvMetricsWriter.logEvent("mq_publish", contractId.toString(), startAt, System.currentTimeMillis());
                }
            };
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        sendTask.run();
                    }
                });
            } else {
                sendTask.run();
            }

        } catch (Exception e) {
            log.error("[upload] analysis failed contractId={}, mode={}, error={}", contractId, aiMode, e.getMessage(), e);
            contract.setStatus("FAILED");
            throw new GlobalException(ResultCode.PDF_ANALYSIS_FAILED);
        }

        csvMetricsWriter.logEvent("upload_response", contractId.toString(), startAt, System.currentTimeMillis());
        return ContractUploadResponse.from(contract,accessToken);
    }

    private void validatePdf(MultipartFile file) {

        // PDF 업로드 시 텍스트 추출(page 2) 소요 시간
        // long validateStartNs = System.nanoTime();
        if (file == null || file.isEmpty()) {
            throw new GlobalException(ResultCode.INVALID_INPUT);
        }

        // MIME 타입
        if (!"application/pdf".equalsIgnoreCase(file.getContentType())) {
            throw new GlobalException(ResultCode.INVALID_FILE_TYPE);
        }

        // 파일 크기
        long maxSize = DataSize.parse(maxFileSize).toBytes();
        if (file.getSize() > maxSize) {
            throw new GlobalException(ResultCode.INVALID_FILE_SIZE);
        }

        // PDF 구조 검증
        byte[] bytes = readBytes(file);
        validatePdfSignature(bytes);
        validatePdfStructure(bytes);
        // long validateElapsedMs = (System.nanoTime() - validateStartNs) / 1_000_000;
        // log.info("[validatePdf] validateText={}, totalMs={}", validateText, validateElapsedMs);
    }

    private byte[] readBytes(MultipartFile file) {
        try (InputStream is = file.getInputStream()) {
            return is.readAllBytes();
        } catch (IOException e) {
            throw new GlobalException(ResultCode.PDF_PARSE_FAILED);
        }
    }

    private void validatePdfSignature(byte[] bytes) {
        if (bytes.length < 5) {
            throw new GlobalException(ResultCode.PDF_PARSE_FAILED);
        }
        String signature = new String(bytes, 0, 5, StandardCharsets.US_ASCII);
        if (!"%PDF-".equals(signature)) {
            throw new GlobalException(ResultCode.INVALID_FILE_TYPE);
        }
    }

    private void validatePdfStructure(byte[] bytes) {
        try (PDDocument document = Loader.loadPDF(bytes)) {

            // 암호화 PDF 차단
            if (document.isEncrypted()) {
                throw new GlobalException(ResultCode.PDF_PASSWORD_PROTECTED);
            }

            // 페이지 수 체크
            int pages = document.getNumberOfPages();
            if (pages == 0) {
                throw new GlobalException(ResultCode.PDF_PARSE_FAILED);
            }
            if (pages > maxPages) {
                throw new GlobalException(ResultCode.PDF_TOO_MANY_PAGES);
            }

            String textForCheck = null;
            {
                // long textStartNs = System.nanoTime();
                textForCheck = extractTextForCheck(document, pages);
                // long textElapsedMs = (System.nanoTime() - textStartNs) / 1_000_000;
                // log.info("[validatePdf] textExtractMs={}, pages={}, maxPages={}", textElapsedMs, pages, validateTextMaxPages);
            }

            // 텍스트 추출 가능 여부
            if (validateText) {
                if (textForCheck == null || textForCheck.trim().isEmpty()) {
                    throw new GlobalException(ResultCode.PDF_EMPTY_CONTENT);
                }
            }

            // 계약서 여부 
            if (textForCheck == null || textForCheck.trim().length() < contractFilterMinTextLength) {
                throw new GlobalException(ResultCode.PDF_NOT_CONTRACT);
            }
            if (!containsAnyKeyword(textForCheck, contractFilterKeywords)) {
                throw new GlobalException(ResultCode.PDF_NOT_CONTRACT);
            }

        } catch (GlobalException e) {
            throw e;
        } catch (InvalidPasswordException e) {
            throw new GlobalException(ResultCode.PDF_PASSWORD_PROTECTED);
        } catch (IOException e) {
            // PDFBox 내부에서 손상/깨짐/형식 문제 발생 시 -> IOException
            throw new GlobalException(ResultCode.PDF_PARSE_FAILED);
        } catch (Exception e) {
            throw new GlobalException(ResultCode.MALICIOUS_FILE_DETECTED);
        }
    }

    private String extractTextForCheck(PDDocument document, int pages) throws IOException {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setStartPage(1);
        stripper.setEndPage(Math.min(validateTextMaxPages, pages));
        return stripper.getText(document);
    }

    private boolean containsAnyKeyword(String text, String keywordCsv) {
        String lower = text.toLowerCase();
        String[] keywords = keywordCsv.split(",");
        for (String raw : keywords) {
            String k = raw.trim();
            if (!k.isEmpty() && lower.contains(k.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

}
