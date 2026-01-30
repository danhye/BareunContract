package com.bareun.contract.contracts.controller;

import com.bareun.contract.contracts.dto.AiCallbackRequest;
import com.bareun.contract.contracts.dto.ContractUploadResponse;
import com.bareun.contract.contracts.service.ContractService;
import com.bareun.contract.contracts.service.ContractUploadService;
import com.bareun.contract.global.response.CommonResponse;
import com.bareun.contract.global.response.ResultCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/contracts")
@RequiredArgsConstructor
public class ContractController {

    private final ContractUploadService uploadService;
    private final ContractService contractService;

    @Operation(
            summary = "계약서 PDF 업로드",
            description = "계약서 PDF 파일을 업로드하고 분석을 시작"
    )
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CommonResponse<ContractUploadResponse>> upload(
            @RequestPart("file")
            @Schema(type = "string", format = "binary")
            MultipartFile file,
            @RequestPart("name") String name
    ) {
        ContractUploadResponse response = uploadService.upload(file, name);
        return ResponseEntity.status(ResultCode.SUCCESS.getStatus())
                .body(new CommonResponse<>(ResultCode.SUCCESS, response));
    }

    @Operation(
            summary = "AI 분석 결과 수신 (Callback)",
            description = "AI 서버로부터 분석된 results 리스트를 수신하여 DB에 저장"
    )
    @PostMapping("/callback")
    public ResponseEntity<CommonResponse<Void>> receiveAiResult(
            @RequestBody AiCallbackRequest request
    ) {
        contractService.saveAiAnalysisToContract(request);
        return ResponseEntity.status(ResultCode.SUCCESS.getStatus())
                .body(new CommonResponse<>(ResultCode.SUCCESS));
    }
}

