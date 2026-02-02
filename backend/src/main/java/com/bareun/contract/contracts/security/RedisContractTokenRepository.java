package com.bareun.contract.contracts.security;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class RedisContractTokenRepository {
    /*
        Redis 저장소
         KEY   = contract:token:{accessToken}         -> {contractId} (SLIDING_TTL)
         KEY   = contract:token:issued:{accessToken}  -> {issuedAt}   (ABSOLUTE_TTL)
    */

    // SLIDING_TTL: 요청이 들어오면 연장
    private static final Duration SLIDING_TTL = Duration.ofHours(1);
    // ABSOLUTE_TTL: 발급 후 해당 시간이 지나면 무조건 만료
    private static final Duration ABSOLUTE_TTL = Duration.ofHours(24);
    private static final String PREFIX = "contract:token:";
    private static final String ISSUED_PREFIX = "contract:token:issued:";
    private final StringRedisTemplate redisTemplate;

    // 토큰 발급 시 contractId 저장 + ABSOLUTE_TTL 기록
    public void save(String token, UUID contractID){
        String key = PREFIX + token;
        String issuedKey = ISSUED_PREFIX + token;
        String issuedAt = String.valueOf(System.currentTimeMillis());
        redisTemplate.opsForValue()
                .set(key, contractID.toString(), SLIDING_TTL);
        // 발급 시각은  ABSOLUTE_TTL로 저장
        redisTemplate.opsForValue()
                .set(issuedKey, issuedAt, ABSOLUTE_TTL);
    }

    // 토큰 검증:  ABSOLUTE_TTL 확인 후 contractId 반환
    public UUID findContractIdByToken(String token){
        String key = PREFIX + token;
        String issuedKey = ISSUED_PREFIX + token;
        String issuedAt = redisTemplate.opsForValue().get(issuedKey);
        if (issuedAt == null) {
            return null;
        }

        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            return null;
        }
        // 유효한 접근마다 만료 시간을 갱신
        redisTemplate.expire(key, SLIDING_TTL);
        return UUID.fromString(value);
    }
}
