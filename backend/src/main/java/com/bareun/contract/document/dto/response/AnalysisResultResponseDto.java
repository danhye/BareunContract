package com.bareun.contract.document.dto.response;

// 분석 결과 1건 응답 DTO
public record AnalysisResultResponseDto(
        java.util.UUID cid,
        String tag,
        String tagName,
        String text,
        String aiAnalysis,
        String negotiationScript,
        String checkItem
) {}
