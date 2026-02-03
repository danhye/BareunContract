package com.bareun.contract.contracts.repository;

import com.bareun.contract.contracts.entity.Contract;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface ContractRepository extends JpaRepository<Contract, UUID> {
    List<Contract> findByStatusNotAndCreatedAtBefore(String status, LocalDateTime cutoff);
}
