package com.bareun.contract.contracts.service;

import com.bareun.contract.contracts.entity.AnalysisData;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PayloadFileService {

    @Value("${app.payload.base-path:}")
    private String payloadBasePath;

    @Value("${file.storage.base-path}")
    private String fileBasePath;

    public String writePayload(UUID contractId, List<AnalysisData> chunks) {
        String content = buildPayload(chunks);
        Path payloadPath = resolvePayloadPath(contractId);
        try {
            Files.createDirectories(payloadPath.getParent());
            Files.writeString(payloadPath, content, StandardCharsets.UTF_8);
            return payloadPath.toString();
        } catch (Exception e) {
            throw new RuntimeException("Failed to write payload", e);
        }
    }

    public Path resolvePayloadPath(UUID contractId) {
        Path base = (payloadBasePath == null || payloadBasePath.isBlank())
                ? Path.of(fileBasePath, "payloads")
                : Path.of(payloadBasePath);
        Path contractDir = base.resolve(contractId.toString());
        return contractDir.resolve("llm_payload.txt");
    }

    private String buildPayload(List<AnalysisData> chunks) {
        return chunks.stream()
                .map(c -> "<<<CID:" + c.getChunkId() + " | " + c.getLabel() + ">>>\n" +
                        c.getContent() + "\n<<<END-CID>>>")
                .collect(Collectors.joining("\n\n")) + "\n";
    }
}
