package com.bareun.contract.contracts.dto;

import com.fasterxml.jackson.databind.JsonNode;

public record AiCallbackRequest(
        String contractId,
        JsonNode results,
        JsonNode finalChecklist,
        JsonNode reportInfo,
        String fileName,
        JsonNode payload
) {}
