package com.bareun.contract.document.dto.response;

import java.util.List;

// 분석 결과 조회 응답 DTO
public record ContractReportResponseDto(
        java.util.UUID contractId,
        String status,
        String fileName,
        ReportInfoResponseDto reportInfo,
        List<AnalysisResultResponseDto> results,
        List<FinalChecklistResponseDto> finalChecklist
) {}
