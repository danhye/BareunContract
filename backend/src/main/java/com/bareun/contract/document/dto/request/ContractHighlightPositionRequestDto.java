package com.bareun.contract.document.dto.request;

import com.bareun.contract.contracts.engine.model.LineBox;

// 하이라이트 대상 좌표 DTO
public record ContractHighlightPositionRequestDto(
        java.util.UUID cid,
        String clause,
        LineBox linebox
) {}
