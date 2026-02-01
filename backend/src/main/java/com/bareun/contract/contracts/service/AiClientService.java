package com.bareun.contract.contracts.service;

import com.bareun.contract.contracts.dto.AiAnalysisPayload;
import com.bareun.contract.contracts.entity.AnalysisData;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.repository.ContractRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiClientService {

    private final RestTemplate restTemplate;
    private final ContractRepository contractRepository;

    @Async("taskExecutor")
    public void sendToAiServer(Contract contract, List<AnalysisData> chunks) {
        AiAnalysisPayload payload = new AiAnalysisPayload(contract.getId(), contract.getName());
        File debugFile = null;

        try {
            String content = generateTextContent(chunks);

//            File debugDir = new File("debug_payloads");
//            if (!debugDir.exists()) debugDir.mkdir();
//
//            // 파일명: {ID}_{파일명}.txt
//            debugFile = new File(debugDir, payload.contractId() + "_" + payload.filename() + ".txt");
//            Files.writeString(debugFile.toPath(), content, StandardCharsets.UTF_8);

//            log.info("[Debug] AI 전송용 페이로드가 파일로 저장되었습니다: {}", debugFile.getAbsolutePath());

            File tempFile = File.createTempFile("llm_payload", ".txt");
            try {
                Files.writeString(tempFile.toPath(), content, StandardCharsets.UTF_8);

                MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
                body.add(AiAnalysisPayload.PART_FILE, new FileSystemResource(tempFile));
                body.add(AiAnalysisPayload.PART_CONTRACT_ID, payload.contractId().toString());

                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.MULTIPART_FORM_DATA);
                restTemplate.postForEntity("http://localhost:8000/analyze-file", new HttpEntity<>(body, headers), String.class);
            } finally {
                if (tempFile.exists()) tempFile.delete();
            }

        } catch (Exception e) {
            log.error("[AI-Async] 에러 발생: {}", e.getMessage());
        }
    }

    private void updateContractStatus(UUID contractId, String status) {
        contractRepository.findById(contractId).ifPresent(c -> {
            c.setStatus(status);
            contractRepository.save(c);
        });
    }

    private String generateTextContent(List<AnalysisData> chunks) {
        StringBuilder sb = new StringBuilder();
        for (AnalysisData chunk : chunks) {
            sb.append("<<<CID:").append(chunk.getChunkId()).append(" | ").append(chunk.getLabel()).append(">>>\n")
                    .append(chunk.getContent()).append("\n")
                    .append("<<<END-CID>>>\n\n");
        }
        return sb.toString();
    }
}