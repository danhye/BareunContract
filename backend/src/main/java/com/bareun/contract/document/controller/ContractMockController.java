package com.bareun.contract.document.controller;

import com.bareun.contract.document.dto.request.ContractHighlightPositionRequestDto;
import com.bareun.contract.document.dto.request.ContractReportRequestDto;
import com.bareun.contract.document.mock.MockContractStorage;
import com.bareun.contract.global.response.CommonResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/contracts/{contractId}/mock")
@RequiredArgsConstructor
public class ContractMockController {

    // Swagger에서 임시 데이터 저장용 in-memory 스토리지
    private final MockContractStorage storage;

    // AI 분석 리포트 저장 (swagger 임시 입력용)
    @PostMapping("/report")
    public CommonResponse<Void> saveReport(
            @PathVariable java.util.UUID contractId,
            @RequestBody ContractReportRequestDto report
    ) {
        storage.saveReport(contractId, report);
        return CommonResponse.success(null);
    }

    // 하이라이트 좌표 저장 (swagger 임시 입력용)
    @PostMapping("/positions")
    public CommonResponse<Void> savePositions(
            @PathVariable java.util.UUID contractId,
            @RequestBody List<ContractHighlightPositionRequestDto> positions
    ) {
        storage.savePositions(contractId, positions);
        return CommonResponse.success(null);
    }
}
