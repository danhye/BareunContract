package com.bareun.contract.contracts.service;

import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.repository.AnalysisDataRepository;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ContractDeleteService {

    private final ContractRepository contractRepository;
    private final AnalysisDataRepository analysisDataRepository;

    @Transactional
    public void deleteNow(UUID contractId) {
        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));

        String originPath = contract.getOriginPath();
        if (originPath == null || originPath.isBlank()) {
            throw new GlobalException(ResultCode.DOCUMENT_ORIGINAL_NOT_FOUND);
        }

        Path pdfPath = Path.of(originPath);
        if (!Files.exists(pdfPath)) {
            throw new GlobalException(ResultCode.DOCUMENT_ORIGINAL_NOT_FOUND);
        }

        try {
            Files.deleteIfExists(pdfPath);
        } catch (IOException e) {
            throw new GlobalException(ResultCode.FILE_SAVE_FAILED);
        }

        analysisDataRepository.deleteByContract(contract);

        contract.setStatus("DELETED");
        contract.setOriginPath(null);
        contract.setAnalysisResult(null);
        contractRepository.save(contract);
    }

    @Transactional
    public int deleteOlderThan(LocalDateTime cutoff) {
        List<Contract> targets = contractRepository.findByStatusNotAndCreatedAtBefore("DELETED", cutoff);
        //로그 기록용
        int deletedCount = 0;
        for (Contract contract : targets) {
            try {
                deleteNow(contract.getId());
                deletedCount++;
            } catch (GlobalException e) {
                log.warn("[delete] skip contractId={}, code={}, message={}",
                        contract.getId(), e.getResultCode().getCode(), e.getResultCode().getMessage());
            }
        }
        return deletedCount;
    }
}
