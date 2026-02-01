package com.bareun.contract.contracts.service;

import com.bareun.contract.contracts.dto.ContractUploadResponse;
import com.bareun.contract.contracts.engine.PdfExtractor;
import com.bareun.contract.contracts.entity.AnalysisData;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.repository.AnalysisDataRepository;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.contracts.security.ContractAccessTokenGenerator;
import com.bareun.contract.contracts.security.ContractTokenRepository;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import com.bareun.contract.global.metrics.CsvMetricsWriter;


import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class ContractUploadService {

    private final ContractRepository contractRepository;
    private final FileStorageService fileStorageService;
    private final AiClientService aiClientService;

    private final ContractAccessTokenGenerator tokenGenerator;
    private final ContractTokenRepository tokenRepository;

    private final AnalysisDataRepository analysisDataRepository;
    private final PdfExtractor pdfExtractor;
    private final CsvMetricsWriter csvMetricsWriter;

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
            csvMetricsWriter.logEvent("ai_dispatch", contractId.toString(), System.currentTimeMillis() - startAt);
            aiClientService.sendToAiServer(contract, extractedChunks);

        } catch (Exception e) {
            contract.setStatus("FAILED");
            throw new GlobalException(ResultCode.PDF_ANALYSIS_FAILED);
        }

        csvMetricsWriter.logEvent("upload_response", contractId.toString(), System.currentTimeMillis() - startAt);
        return ContractUploadResponse.from(contract,accessToken);
    }

    private void validatePdf(MultipartFile file) {
        if(!Objects.equals(file.getContentType(), "application/pdf")) {
            throw new GlobalException(ResultCode.INVALID_FILE_TYPE);
}
        }
    
}
