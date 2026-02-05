package com.bareun.contract.contracts.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AnalysisJobRegistry {
    private static final String LATEST_SENT_AT_KEY = "analysis:latest:sentAt";
    private static final String LATEST_CONTRACT_ID_KEY = "analysis:latest:contractId";
    private static final Duration TTL = Duration.ofHours(24);

    private final StringRedisTemplate redisTemplate;

    public void markLatest(UUID contractId, long sentAt) {
        redisTemplate.opsForValue().set(LATEST_SENT_AT_KEY, String.valueOf(sentAt), TTL);
        redisTemplate.opsForValue().set(LATEST_CONTRACT_ID_KEY, contractId.toString(), TTL);
    }
}
