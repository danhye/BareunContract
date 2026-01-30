package com.bareun.contract.contracts.dto;


import java.util.List;
import java.util.Map;

public record AiCallbackRequest(
        String contractId,
        List<Map<String, Object>> results
) {}
