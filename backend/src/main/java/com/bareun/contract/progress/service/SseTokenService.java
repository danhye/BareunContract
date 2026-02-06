package com.bareun.contract.progress.service;

import com.bareun.contract.progress.repository.SseTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SseTokenService {

    private final SseTokenRepository sseTokenRepository;

    public String issue(UUID contractId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        sseTokenRepository.save(token, contractId);
        return token;
    }
}
