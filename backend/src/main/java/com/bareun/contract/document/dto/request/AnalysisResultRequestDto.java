package com.bareun.contract.document.dto.request;

// AI 분석 결과 1건 DTO
public record AnalysisResultRequestDto(
        java.util.UUID cid,
        String tag,
        String tagName,
        String aiAnalysis,
        String negotiationScript,
        String checkItem
) {}
