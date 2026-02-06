package com.bareun.contract.contracts.service;

import com.bareun.contract.contracts.dto.AnalysisRequestMessage;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.global.metrics.CsvMetricsWriter;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;
import java.util.Objects;

@Slf4j
@Component
@RequiredArgsConstructor
public class DlqConsumer {

    private final ObjectMapper objectMapper;
    private final ContractRepository contractRepository;
    private final CsvMetricsWriter csvMetricsWriter;
    private final AnalysisMessageProducer analysisMessageProducer;
    @Value("${app.rabbit.dlq-max-retries:2}")
    private int dlqMaxRetries;

    @RabbitListener(queues = "${app.rabbit.dlq}")
    public void handle(Message message) {
        AnalysisRequestMessage payload = null;
        try {
            payload = objectMapper.readValue(message.getBody(), AnalysisRequestMessage.class);
        } catch (Exception e) {
            log.error("[dlq] parse failed: {}", e.getMessage(), e);
        }

        if (payload == null) {
            log.warn("[dlq] received unknown payload, headers={}", message.getMessageProperties().getHeaders());
            return;
        }

        UUID contractId = payload.contractId();
        int retryCount = 0;
        Object retryHeader = message.getMessageProperties().getHeaders().get("x-retry-count");
        if (retryHeader instanceof Number) {
            retryCount = ((Number) retryHeader).intValue();
        } else if (retryHeader instanceof String) {
            try {
                retryCount = Integer.parseInt((String) retryHeader);
            } catch (NumberFormatException ignored) {
            }
        }

        int maxRetries = Math.max(0, dlqMaxRetries);
        log.warn("[dlq] received contractId={}, filename={}, retryCount={}", contractId, payload.filename(), retryCount);

        if (retryCount < maxRetries) {
            int nextRetry = retryCount + 1;
            AnalysisRequestMessage retryMessage = new AnalysisRequestMessage(
                    contractId,
                    payload.filename(),
                    payload.payloadPath(),
                    System.currentTimeMillis(),
                    payload.aiToken()
            );
            analysisMessageProducer.send(retryMessage, java.util.Map.of("x-retry-count", nextRetry));
            csvMetricsWriter.logEvent("dlq_requeue_auto", contractId.toString(), payload.sentAt(), Instant.now().toEpochMilli());
            log.warn("[dlq] requeued contractId={}, nextRetry={}", contractId, nextRetry);
            return;
        }

        contractRepository.findById(contractId).ifPresent(contract -> {
            contract.setStatus("FAILED");
            contractRepository.save(contract);
        });

        long endAt = Instant.now().toEpochMilli();
        if (payload.sentAt() > 0) {
            csvMetricsWriter.logEvent("dlq_received", contractId.toString(), payload.sentAt(), endAt);
        } else {
            csvMetricsWriter.logEvent("dlq_received", contractId.toString(), 0L, endAt);
        }
    }
}
