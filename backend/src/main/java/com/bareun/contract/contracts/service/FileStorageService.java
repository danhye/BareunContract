package com.bareun.contract.contracts.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class FileStorageService {

    @Value("${file.storage.base-path}")
    private String basePath;

    @PostConstruct
    public void init() throws IOException {
        Files.createDirectories(Path.of(basePath));
    }

    public String savePdf(MultipartFile file, UUID contractId) throws IOException {
        //계약서 단위로 폴더 분리
        Path dir = Path.of(basePath, contractId.toString());
        Files.createDirectories(dir);

        //파일명 고정
        Path filePath = dir.resolve("original.pdf");
        file.transferTo(filePath.toFile());

        return filePath.toString();
    }
}
