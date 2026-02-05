package com.bareun.contract.contracts.service;

import com.bareun.contract.contracts.dto.AiCallbackRequest;
import com.bareun.contract.contracts.dto.AnalysisRequestMessage;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import com.bareun.contract.global.metrics.CsvMetricsWriter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.time.Duration;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.Instant;
import java.nio.file.Path;

@Service
@RequiredArgsConstructor
@Slf4j
public class ContractService {

    private final ContractRepository contractRepository;
    private final ObjectMapper objectMapper;
    private final CsvMetricsWriter csvMetricsWriter;
    private final AnalysisMessageProducer analysisMessageProducer;
    private final PayloadFileService payloadFileService;
    private final StringRedisTemplate redisTemplate;

    private static final String CANCEL_PREFIX = "analysis:cancel:";
    private static final Duration CANCEL_TTL = Duration.ofHours(24);

    @Transactional
    public void saveAiAnalysisToContract(AiCallbackRequest request) {
    UUID contractUuid = UUID.fromString(request.contractId());
    Contract contract = contractRepository.findById(contractUuid)
            .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));
    if ("CANCELLED".equalsIgnoreCase(contract.getStatus())) {
        log.info("[callback] ignored (cancelled) contractId={}", contractUuid);
        return;
    }

    JsonNode payload = request.payload();

    JsonNode resultsNode = payload != null ? payload.path("results") : request.results();
    JsonNode finalChecklistNode = payload != null ? payload.path("finalChecklist") : request.finalChecklist();

    Map<String, Object> finalReportMap = new HashMap<>();
    finalReportMap.put("contractId", request.contractId());
    String fileName = payload != null
            ? (payload.path("fileName").isMissingNode() ? null : payload.path("fileName").asText())
            : request.fileName();
    JsonNode reportInfo = payload != null
            ? (payload.path("reportInfo").isMissingNode() ? null : payload.path("reportInfo"))
            : request.reportInfo();

    finalReportMap.put("fileName", fileName);
    finalReportMap.put("reportInfo", reportInfo);
    finalReportMap.put(
    "results",
    (resultsNode != null && resultsNode.isArray()) ? resultsNode : objectMapper.createArrayNode()
);

finalReportMap.put(
    "finalChecklist",
    (finalChecklistNode != null && finalChecklistNode.isArray()) ? finalChecklistNode : objectMapper.createArrayNode()
);

    // finalReportMap.put("raw", payload);

    contract.setAnalysisResult(objectMapper.valueToTree(finalReportMap));
    contract.setStatus("COMPLETED");
    contractRepository.save(contract);
    log.info("[callback] saved contractId={}, status=COMPLETED", contract.getId());
    logElapsedTime(contract);
}

    @Transactional
    public void cancelContract(UUID contractId) {
        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));
        contract.setStatus("CANCELLED");
        contractRepository.save(contract);
        redisTemplate.opsForValue().set(CANCEL_PREFIX + contractId, "1", CANCEL_TTL);
        log.info("[cancel] contractId={}, status=CANCELLED", contractId);
    }

    @Transactional
    public void requeueFromDlq(String contractId) {
        UUID contractUuid = UUID.fromString(contractId);
        Contract contract = contractRepository.findById(contractUuid)
                .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));

        Path payloadPath = payloadFileService.resolvePayloadPath(contractUuid);
        if (!payloadPath.toFile().exists()) {
            throw new GlobalException(ResultCode.PDF_ANALYSIS_FAILED);
        }

        contract.setStatus("ANALYZING");
        contractRepository.save(contract);

        AnalysisRequestMessage message = new AnalysisRequestMessage(
                contractUuid,
                contract.getName(),
                payloadPath.toString(),
                System.currentTimeMillis()
        );
        analysisMessageProducer.send(message);
        csvMetricsWriter.logEvent("dlq_requeue", contractId, System.currentTimeMillis(), System.currentTimeMillis());
    }

    private void logElapsedTime(Contract contract) {
        LocalDateTime createdAt = contract.getCreatedAt();
        if (createdAt == null) {
            return;
        }
        long startAt = createdAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long endAt = Instant.now().toEpochMilli();
        csvMetricsWriter.logEvent("analysis_complete", contract.getId().toString(), startAt, endAt);
    }
}
