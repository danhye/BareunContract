package com.bareun.contract.progress.service;

import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import com.bareun.contract.progress.dto.AiProgressCallbackRequest;
import com.bareun.contract.progress.model.ProgressChannel;
import com.bareun.contract.progress.model.ProgressEvent;
import com.bareun.contract.progress.repository.ProgressStateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AiProgressService {

    private final ProgressPublisher progressPublisher;
    private final ProgressStateRepository progressStateRepository;

    private static final Set<String> ALLOWED_AI_STEPS = Set.of("CATEGORY_SCAN", "TOXIC_ANALYSIS");
    private static final Set<String> ALLOWED_STATUS = Set.of("IN_PROGRESS", "DONE", "FAILED");

    private static final Map<String, ProgressChannel> CHANNEL_MAP = Map.of(
            "CATEGORY_SCAN", ProgressChannel.CATEGORY_SCAN,
            "TOXIC_ANALYSIS", ProgressChannel.TOXIC_ANALYSIS
    );

    @Transactional
    public void handleAiProgress(UUID contractId, AiProgressCallbackRequest req, String expectedStep, String idempotencyKey) {
        if (req == null) throw new GlobalException(ResultCode.INVALID_INPUT);

        String step = normalize(req.step());
        String status = normalize(req.status());
        String expected = normalize(expectedStep);

        if (step == null || !ALLOWED_AI_STEPS.contains(step)) throw new GlobalException(ResultCode.INVALID_INPUT);
        if (expected == null || !step.equals(expected)) throw new GlobalException(ResultCode.INVALID_INPUT);
        if (status == null || !ALLOWED_STATUS.contains(status)) throw new GlobalException(ResultCode.INVALID_INPUT);
        if (idempotencyKey == null || idempotencyKey.isBlank()) throw new GlobalException(ResultCode.INVALID_INPUT);

        if (progressStateRepository.isDuplicateIdempotencyKey(contractId, step, idempotencyKey)) return;
        if (!progressStateRepository.isChanged(contractId, step, status)) return;
        progressStateRepository.setLastStatus(contractId, step, status);

        ProgressEvent event = "FAILED".equals(status)
                ? ProgressEvent.fail(
                        contractId.toString(),
                        step,
                        req.error() != null && req.error().code() != null ? req.error().code() : "AI_FAILED",
                        req.error() != null && req.error().message() != null ? req.error().message() : "AI failed"
                )
                : ProgressEvent.ok(contractId.toString(), step, status);

        progressPublisher.publish(contractId, CHANNEL_MAP.get(step), event);
    }

    private String normalize(String s) {
        return (s == null) ? null : s.trim().toUpperCase();
    }
}
