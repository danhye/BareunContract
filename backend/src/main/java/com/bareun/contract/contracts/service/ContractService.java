package com.bareun.contract.contracts.service;

import com.bareun.contract.contracts.dto.AiCallbackRequest;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ContractService {

    private final ContractRepository contractRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void saveAiAnalysisToContract(AiCallbackRequest request) {
        UUID contractUuid = UUID.fromString(request.contractId());
        Contract contract = contractRepository.findById(contractUuid)
                .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));

        Map<String, Object> finalReportMap = new HashMap<>();
        finalReportMap.put("contractId", request.contractId());
        finalReportMap.put("fileName", null);
        finalReportMap.put("reportInfo", null);
        finalReportMap.put("results", request.results());
        finalReportMap.put("finalChecklist", Collections.emptyList());

        try {
            JsonNode finalJsonNode = objectMapper.valueToTree(finalReportMap);
            contract.setAnalysisResult(finalJsonNode);

            contract.setStatus("COMPLETED");
            contractRepository.save(contract);

        } catch (IllegalArgumentException e) {
            throw new GlobalException(ResultCode.PDF_ANALYSIS_FAILED);
        }
    }
}