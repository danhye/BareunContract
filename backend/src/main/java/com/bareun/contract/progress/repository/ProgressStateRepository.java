package com.bareun.contract.progress.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ProgressStateRepository {

    // Redis에 마지막 상태 저장하여 같은 상태를 반복해서 보내지 않도록 하기 위해서 !

    private static final String PREFIX = "contract:progress:";
    private static final String IDEMPOTENCY_PREFIX = "contract:progress:idempotency:";
    private static final String LAST_EVENT_PREFIX = "contract:progress:last:";
    private static final Duration TTL = Duration.ofHours(24);

    private final StringRedisTemplate redisTemplate;

    private String key(UUID contractId, String step) {
        return PREFIX + contractId + ":" + step;
    }

    public boolean isChanged(UUID contractId, String step, String incomingStatus) {
        String last = redisTemplate.opsForValue().get(key(contractId, step));
        // 이전 상태가 없을 경우, 이전 상태가 이번 상태와 다를 경우만 변경 상태
        return last == null || !last.equals(incomingStatus);
    }

    public void setLastStatus(UUID contractId, String step, String status) {
        redisTemplate.opsForValue().set(key(contractId, step), status, TTL);
    }

    public String getLastStatus(UUID contractId, String step) {
        return redisTemplate.opsForValue().get(key(contractId, step));
    }

    public void setLastEvent(UUID contractId, String channel, String payloadJson) {
        String key = LAST_EVENT_PREFIX + contractId + ":" + channel;
        redisTemplate.opsForValue().set(key, payloadJson, TTL);
    }

    public String getLastEvent(UUID contractId, String channel) {
        String key = LAST_EVENT_PREFIX + contractId + ":" + channel;
        return redisTemplate.opsForValue().get(key);
    }

    public boolean isDuplicateIdempotencyKey(UUID contractId, String step, String idempotencyKey) {
        String key = IDEMPOTENCY_PREFIX + contractId + ":" + step + ":" + idempotencyKey;
        Boolean ok = redisTemplate.opsForValue().setIfAbsent(key, "1", TTL);
        return ok == null || !ok;
    }
}
