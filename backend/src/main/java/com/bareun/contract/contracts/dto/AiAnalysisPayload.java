package com.bareun.contract.contracts.dto;

import java.util.UUID;

public record AiAnalysisPayload(
        UUID contractId,
        String filename
) { public static final String PART_FILE = "file";
    public static final String PART_CONTRACT_ID = "contractId";
}