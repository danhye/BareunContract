package com.bareun.contract.progress.controller;

import com.bareun.contract.progress.dto.AiProgressCallbackRequest;
import com.bareun.contract.progress.service.AiProgressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/contracts/{contractId}")
public class AiProgressCallbackController {

    private final AiProgressService aiProgressService;

    @PostMapping("/category-scan")
    @Operation(
            summary = "AI 카테고리 스캔 진행 콜백",
            description = "AI 서버에서 카테고리 스캔 진행 상태를 백엔드로 전달합니다."
    )
    public ResponseEntity<Void> categoryScan(
            @Parameter(required = true) @PathVariable UUID contractId,
            @Parameter(in = ParameterIn.HEADER, required = false)
            @RequestHeader(value = "X-ACCESS-TOKEN", required = false) String accessToken,
            @Parameter(in = ParameterIn.HEADER, required = false)
            @RequestHeader(value = "X-AI-TOKEN", required = false) String aiToken,
            @Parameter(in = ParameterIn.HEADER, required = true)
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody AiProgressCallbackRequest req) {
        aiProgressService.handleAiProgress(contractId, req, "CATEGORY_SCAN", idempotencyKey);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/toxic-analysis")
    @Operation(
            summary = "AI 독소 조항 분석 진행 콜백",
            description = "AI 서버에서 독소 조항 분석 진행 상태를 백엔드로 전달합니다."
    )

    public ResponseEntity<Void> toxicAnalysis(
            @Parameter(required = true) @PathVariable UUID contractId,
            @Parameter(in = ParameterIn.HEADER, required = false)
            @RequestHeader(value = "X-ACCESS-TOKEN", required = false) String accessToken,
            @Parameter(in = ParameterIn.HEADER, required = false)
            @RequestHeader(value = "X-AI-TOKEN", required = false) String aiToken,
            @Parameter(in = ParameterIn.HEADER, required = true)
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody AiProgressCallbackRequest req) {
        aiProgressService.handleAiProgress(contractId, req, "TOXIC_ANALYSIS", idempotencyKey);
        return ResponseEntity.ok().build();
    }
}
