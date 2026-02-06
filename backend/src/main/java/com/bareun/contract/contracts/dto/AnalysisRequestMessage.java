package com.bareun.contract.contracts.dto;

import java.util.UUID;

public record AnalysisRequestMessage(
        UUID contractId,
        String filename,
        String payloadPath,
        long sentAt,
        String aiToken
) {}
