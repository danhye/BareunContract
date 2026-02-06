package com.bareun.contract.progress.dto;

import com.bareun.contract.progress.model.ProgressEvent;
import io.swagger.v3.oas.annotations.media.Schema;

public record AiProgressCallbackRequest(
        @Schema(description = "진행 단계", example = "CATEGORY_SCAN || TOXIC_ANALYSIS")
        String step,
        @Schema(description = "상태", example = "IN_PROGRESS || DONE || FAILED")
        String status,
        @Schema(description = "실패 시 에러 정보")
        ProgressEvent.ErrorPayload error
) {}
