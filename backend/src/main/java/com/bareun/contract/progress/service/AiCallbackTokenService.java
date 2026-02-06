package com.bareun.contract.progress.service;

import com.bareun.contract.contracts.security.ContractAccessTokenGenerator;
import com.bareun.contract.progress.repository.AiCallbackTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AiCallbackTokenService {

    private final AiCallbackTokenRepository repository;
    private final ContractAccessTokenGenerator tokenGenerator;

    public String issue(UUID contractId) {
        String token = tokenGenerator.generate();
        repository.save(token, contractId);
        return token;
    }
}
