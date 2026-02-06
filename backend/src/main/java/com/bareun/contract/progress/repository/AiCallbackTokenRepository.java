package com.bareun.contract.progress.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class AiCallbackTokenRepository {

    private static final String PREFIX = "contract:ai:token:";
    private static final Duration TTL = Duration.ofHours(24);

    private final StringRedisTemplate redisTemplate;

    public void save(String token, UUID contractId) {
        String key = PREFIX + token;
        redisTemplate.opsForValue().set(key, contractId.toString(), TTL);
    }

    public UUID findContractIdByToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String value = redisTemplate.opsForValue().get(PREFIX + token);
        if (value == null) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (Exception e) {
            return null;
        }
    }
}
