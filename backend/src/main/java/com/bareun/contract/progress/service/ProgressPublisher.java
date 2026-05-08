package com.bareun.contract.progress.service;

import com.bareun.contract.progress.model.ProgressChannel;
import com.bareun.contract.progress.model.ProgressEvent;
import com.bareun.contract.progress.repository.ProgressStateRepository;
import com.bareun.contract.progress.repository.SseEmitterRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProgressPublisher {

    // 현재 살아있는 SSE 연결 저장소
    private final SseEmitterRepository emitterRepository;
    private final ProgressStateRepository progressStateRepository;
    private final ObjectMapper objectMapper;
    // 동시성 제어한 SSE 이벤트 id
    private final AtomicLong seq = new AtomicLong(1);

    public void publish(UUID contractId, ProgressChannel channel, ProgressEvent payload) {
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            log.warn("[sse] failed to serialize payload. contractId={}, channel={}", contractId, channel, e);
            return;
        }

        // 클라이언트 접속 여부와 상관없이 마지막 이벤트 저장
        // Redis 장애가 있어도 실시간 SSE 전송 자체는 계속 시도한다.
        try {
            progressStateRepository.setLastEvent(contractId, channel.name(), json);
        } catch (Exception e) {
            log.warn("[sse] failed to persist last event. contractId={}, channel={}", contractId, channel, e);
        }

        List<SseEmitter> emitters = emitterRepository.get(contractId, channel);
        log.info(
                "[sse] publish contractId={}, channel={}, step={}, status={}, emitters={}",
                contractId,
                channel,
                payload != null ? payload.step() : null,
                payload != null ? payload.status() : null,
                emitters.size()
        );

        if (emitters.isEmpty()) {
            log.warn("[sse] no active emitters. saved last event only. contractId={}, channel={}", contractId, channel);
            return;
        }

        String id = String.valueOf(seq.getAndIncrement());

        // 전송
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name("progress")
                        .id(id)
                        .data(json));
            } catch (Exception ignored) {
            }
        }
    }
}
