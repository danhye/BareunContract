package com.bareun.contract.contracts.security;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ContractTokenRepository {
    /*
    Redis 저장
        KEY   = contract:token:{accessToken}
        VALUE = {contractId}
        TTL   = 24시간
    */

    private static final Duration TOKEN_TTL = Duration.ofHours(24);
    private static final String PREFIX = "contract:token:";
    private final StringRedisTemplate redisTemplate;

    public void save(String token, UUID contractID){
        redisTemplate.opsForValue()
                .set(PREFIX + token, contractID.toString(), TOKEN_TTL);
    }

    // 어떤 계약서에 대한 토큰인지 확인
    public UUID findContractIdByToken(String token){
        String value = redisTemplate.opsForValue().get(PREFIX + token);
        return value != null ? UUID.fromString(value) : null;
    }

    public void delete(String token){
        redisTemplate.delete(PREFIX + token);
    }
}
