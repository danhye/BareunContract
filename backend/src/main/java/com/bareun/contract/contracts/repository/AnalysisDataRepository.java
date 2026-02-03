package com.bareun.contract.contracts.repository;

import com.bareun.contract.contracts.entity.AnalysisData;
import com.bareun.contract.contracts.entity.Contract;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface AnalysisDataRepository extends JpaRepository<AnalysisData, UUID> {
    List<AnalysisData> findByContractOrderByOrderAsc(Contract contract);
    List<AnalysisData> findByContractAndChunkIdInOrderByOrderAsc(Contract contract, List<UUID> chunkIds);
    List<AnalysisData> findByContractAndChunkIdIn(Contract contract, List<UUID> chunkIds);
    void deleteByContract(Contract contract);
}
