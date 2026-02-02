package com.bareun.contract.contracts.repository;

import java.util.Optional;
import java.util.UUID;

public interface ContractTokenRepository {

    void save(String token, UUID contractId);

    // null 처리
    Optional<UUID> findContractIdByToken(String token);

    void delete(String token);
    
}
