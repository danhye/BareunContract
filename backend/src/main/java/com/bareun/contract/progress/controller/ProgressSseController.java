package com.bareun.contract.progress.controller;

import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import com.bareun.contract.progress.model.ProgressChannel;
import com.bareun.contract.progress.repository.ProgressStateRepository;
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
        String last = progressStateRepository.getLastEvent(contractId, channel.name());
        if (last == null || last.isBlank()) {
            return;
        }
        try {
            emitter.send(SseEmitter.event()
                    .name("progress")
                    .id("last")
                    .data(last));
        } catch (Exception ignored) {}
    }
}
