package com.bareun.contract.progress.controller;

import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import com.bareun.contract.progress.model.ProgressChannel;
import com.bareun.contract.progress.repository.ProgressStateRepository;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.progress.repository.SseEmitterRepository;

import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.UUID;

@Hidden
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/contracts/{contractId}/progress")
public class ProgressSseController {

    // SSE 연결 유지 시간
    private static final long TIMEOUT = 60L * 60L * 1000L; // 1시간
    private final SseEmitterRepository emitterRepository;
    private final ProgressStateRepository progressStateRepository;

    private final ContractRepository contractRepository;

    private static final Map<String, ProgressChannel> CHANNEL_MAP = Map.of(
            "text-extraction", ProgressChannel.TEXT_EXTRACTION,
            "category-scan", ProgressChannel.CATEGORY_SCAN,
            "toxic-analysis", ProgressChannel.TOXIC_ANALYSIS,
            "report-generation", ProgressChannel.REPORT_GENERATION
    );

    @GetMapping(value="/{channel}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribe(
            @PathVariable UUID contractId,
            @PathVariable String channel
    ){
        ProgressChannel pc = CHANNEL_MAP.get(channel);
        if(pc == null) throw new GlobalException(ResultCode.INVALID_INPUT);
        return register(contractId, pc);
    }

    private SseEmitter register(UUID contractId, ProgressChannel channel) {
        SseEmitter emitter = new SseEmitter(TIMEOUT);
        emitterRepository.add(contractId, channel, emitter);
        sendLastEventIfExists(contractId, channel, emitter);
        return emitter;
    }

    private void sendLastEventIfExists(UUID contractId, ProgressChannel channel, SseEmitter emitter) {
        try {
            String last = progressStateRepository.getLastEvent(contractId, channel.name());
            
            // 1. Redis에 캐싱된 마지막 이벤트가 있으면 전송
            if (last != null && !last.isBlank()) {
                emitter.send(SseEmitter.event()
                        .name("progress")
                        .id("last")
                        .data(last));
                return;
            }

            // 2. 캐시가 없으면 DB 상태 확인 (이미 완료된 경우 복구)
            contractRepository.findById(contractId).ifPresent(contract -> {
                String status = contract.getStatus();
                boolean isCompleted = "COMPLETED".equals(status);
                boolean isAnalyzing = "ANALYZING".equals(status);
                
                // 문서 추출(TEXT_EXTRACTION)은 ANALYZING 상태면 이미 끝난 것임
                boolean shouldSendDone = isCompleted || (isAnalyzing && channel == ProgressChannel.TEXT_EXTRACTION);

                if (shouldSendDone) {
                    String stepName = getStepName(channel);
                    String json = String.format("{\"step\":\"%s\",\"status\":\"DONE\"}", stepName);
                    try {
                        emitter.send(SseEmitter.event()
                                .name("progress")
                                .id("recovery")
                                .data(json));
                    } catch (Exception ignored) {
                    }
                }
            });

        } catch (Exception e) {
            // Redis 연결 실패 등 예외 발생 시 마지막 상태 전송 스킵 (로그 출력)
            System.err.println("[SSE] Failed to get last event: " + e.getMessage());
        }
    }

    private String getStepName(ProgressChannel channel) {
        return switch (channel) {
            case TEXT_EXTRACTION -> "TEXT_EXTRACTING";
            case CATEGORY_SCAN -> "CATEGORY_SCAN";
            case TOXIC_ANALYSIS -> "TOXIC_ANALYSIS";
            case REPORT_GENERATION -> "REPORT_GENERATING";
        };
    }
}
