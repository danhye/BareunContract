package com.bareun.contract.document.dto.request;

// 리포트 요약 체크리스트 항목 DTO
public record FinalChecklistItemRequestDto(
        String title,
        String content
) {}
