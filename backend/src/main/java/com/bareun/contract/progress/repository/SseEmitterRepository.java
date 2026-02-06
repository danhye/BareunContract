package com.bareun.contract.progress.repository;

import com.bareun.contract.progress.model.ProgressChannel;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class SseEmitterRepository {

    private final Map<String, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    private String key(UUID contractId, ProgressChannel channel) {
        return contractId + ":" + channel.name();
    }

    // 연결 등록
    public SseEmitter add(UUID contractId, ProgressChannel channel, SseEmitter emitter) {
                                                                // 동시성 제어를 해주는 ArrayList                        
        emitters.computeIfAbsent(key(contractId, channel), k -> new CopyOnWriteArrayList<>()).add(emitter);
        
        // 정상종료
        emitter.onCompletion(() -> remove(contractId, channel, emitter));
        // 타임아웃
        emitter.onTimeout(() -> remove(contractId, channel, emitter));
        // 전송 중 오류/연결 끊김
        emitter.onError(e -> remove(contractId, channel, emitter));

        return emitter;
    }

    // 연결 삭제
    private void remove(UUID contractId, ProgressChannel channel, SseEmitter emitter) {
        List<SseEmitter> list = emitters.get(key(contractId, channel));
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) emitters.remove(key(contractId, channel));
        }
    }

    // 연결 조회
    public List<SseEmitter> get(UUID contractId, ProgressChannel channel) {
        return emitters.getOrDefault(key(contractId, channel), List.of());
    }
}
