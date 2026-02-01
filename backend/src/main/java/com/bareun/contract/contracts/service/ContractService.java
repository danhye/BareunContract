package com.bareun.contract.contracts.service;

import com.bareun.contract.contracts.dto.AiCallbackRequest;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import com.bareun.contract.global.metrics.CsvMetricsWriter;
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
    private final CsvMetricsWriter csvMetricsWriter;

    @Transactional
public void saveAiAnalysisToContract(AiCallbackRequest request) {
    UUID contractUuid = UUID.fromString(request.contractId());
    Contract contract = contractRepository.findById(contractUuid)
            .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));

    JsonNode payload = request.payload();

JsonNode resultsNode = payload.path("results");
JsonNode finalChecklistNode = payload.path("finalChecklist");

    Map<String, Object> finalReportMap = new HashMap<>();
    finalReportMap.put("contractId", request.contractId());
    finalReportMap.put("fileName", payload.path("fileName").isMissingNode() ? null : payload.path("fileName").asText());
    finalReportMap.put("reportInfo", payload.path("reportInfo").isMissingNode() ? null : payload.path("reportInfo"));
    finalReportMap.put(
    "results",
    resultsNode.isArray() ? resultsNode : objectMapper.createArrayNode()
);

finalReportMap.put(
    "finalChecklist",
    finalChecklistNode.isArray() ? finalChecklistNode : objectMapper.createArrayNode()
);

    // finalReportMap.put("raw", payload);

    contract.setAnalysisResult(objectMapper.valueToTree(finalReportMap));
    contract.setStatus("COMPLETED");
}
}
