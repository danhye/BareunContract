package com.bareun.contract.contracts.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import com.bareun.contract.contracts.entity.Contract;


public record ContractUploadResponse(UUID contractId, String accessToken, String originalFileName, LocalDateTime uploadedAt) {

    public static ContractUploadResponse from(Contract contract, String accessToken) {
        return new ContractUploadResponse(
                contract.getId(),
                accessToken,
                contract.getName(),
                contract.getCreatedAt()
        );
    }

}
