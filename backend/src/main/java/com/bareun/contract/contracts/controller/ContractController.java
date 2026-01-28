package com.bareun.contract.contracts.controller;

import com.bareun.contract.contracts.dto.ContractUploadResponse;
import com.bareun.contract.contracts.service.ContractUploadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/contracts")
@RequiredArgsConstructor
public class ContractController {

    private final ContractUploadService uploadService;

    @Operation(
           summary = "계약서 PDF 업로드",
            description = "계약서 PDF 파일을 업로드하고 AccessToken을 발급"
    )
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ContractUploadResponse> upload(
            @RequestPart("file")
            @Schema(type = "string", format = "binary")
            MultipartFile file,

            @RequestPart("name")
            String name
    ) {
        ContractUploadResponse response = uploadService.upload(file, name);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
