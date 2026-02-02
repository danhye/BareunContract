package com.bareun.contract.contracts.service;

import com.bareun.contract.contracts.dto.ContractUploadResponse;
import com.bareun.contract.contracts.engine.PdfExtractor;
import com.bareun.contract.contracts.entity.AnalysisData;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.repository.AnalysisDataRepository;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.contracts.security.ContractAccessTokenGenerator;
import com.bareun.contract.contracts.security.RedisContractTokenRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import com.bareun.contract.global.metrics.CsvMetricsWriter;
import com.bareun.contract.contracts.dto.AnalysisRequestMessage;
import com.bareun.contract.contracts.service.AnalysisMessageProducer;
import com.bareun.contract.contracts.service.PayloadFileService;
import org.springframework.beans.factory.annotation.Value;


import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional
public class ContractUploadService {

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

    @Value("${app.ai.mode:mq}")
    private String aiMode;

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

        contract.setOriginPath(path);
        contract.setStatus("ANALYZING");

        try {
            List<AnalysisData> extractedChunks = pdfExtractor.process(savedFile, contract);

            analysisDataRepository.saveAll(extractedChunks);
            String payloadPath = payloadFileService.writePayload(contractId, extractedChunks);
            AnalysisRequestMessage message = new AnalysisRequestMessage(contractId, filename, payloadPath, System.currentTimeMillis());
            Runnable sendTask = () -> {
                if ("direct".equalsIgnoreCase(aiMode)) {
                    directAiClientService.send(contractId, payloadPath);
                    csvMetricsWriter.logEvent("direct_send", contractId.toString(), startAt, System.currentTimeMillis());
                } else if ("direct-async".equalsIgnoreCase(aiMode)) {
                    directAiClientService.sendAsync(contractId, payloadPath);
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
        if(!Objects.equals(file.getContentType(), "application/pdf")) {
            throw new GlobalException(ResultCode.INVALID_FILE_TYPE);
}
        }
    
}
