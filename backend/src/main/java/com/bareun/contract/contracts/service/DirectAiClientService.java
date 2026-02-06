package com.bareun.contract.contracts.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DirectAiClientService {

    private final RestTemplate restTemplate;

    @Value("${app.ai.direct-url:http://localhost:8000/analyze-file}")
    private String directUrl;

    public void send(UUID contractId, String payloadPath, String aiToken) {
        File payloadFile = new File(payloadPath);
        if (!payloadFile.exists()) {
            throw new IllegalArgumentException("Payload file not found: " + payloadPath);
        }

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new FileSystemResource(payloadFile));
        body.add("contractId", contractId.toString());
        body.add("aiToken", aiToken);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        restTemplate.postForEntity(directUrl, new HttpEntity<>(body, headers), String.class);
    }

    @Async("taskExecutor")
    public void sendAsync(UUID contractId, String payloadPath, String aiToken) {
        send(contractId, payloadPath, aiToken);
    }
}
