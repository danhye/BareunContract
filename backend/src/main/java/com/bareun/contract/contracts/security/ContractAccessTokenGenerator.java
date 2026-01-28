package com.bareun.contract.contracts.security;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;

@Component
public class ContractAccessTokenGenerator {

    private static final SecureRandom secureRandom = new SecureRandom();

    public String generate() {
        byte[] bytes = new byte[32]; // 256bit
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
