package com.bareun.contract.document.dto.request;

import java.util.List;

// Swagger로 입력하는 AI 분석 리포트 요청 DTO
public record ContractReportRequestDto(
        java.util.UUID contractId,
        String fileName,
        ReportInfoRequestDto reportInfo,
        List<AnalysisResultRequestDto> results,
        List<FinalChecklistItemRequestDto> finalChecklist
) {}
