package com.bareun.contract.document.mock;

import com.bareun.contract.document.dto.request.ContractHighlightPositionRequestDto;
import com.bareun.contract.document.dto.request.ContractReportRequestDto;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class MockContractStorage {

    // contractId 기준으로 리포트/좌표를 메모리에 저장 (swagger 테스트용)
    private final Map<java.util.UUID, ContractReportRequestDto> reportStore = new ConcurrentHashMap<>();
    private final Map<java.util.UUID, List<ContractHighlightPositionRequestDto>> positionStore = new ConcurrentHashMap<>();

    // 리포트 저장
    public void saveReport(java.util.UUID contractId, ContractReportRequestDto report) {
        reportStore.put(contractId, report);
    }

    // 좌표 저장
    public void savePositions(java.util.UUID contractId, List<ContractHighlightPositionRequestDto> positions) {
        positionStore.put(contractId, positions);
    }

    // 리포트 조회
    public Optional<ContractReportRequestDto> getReport(java.util.UUID contractId) {
        return Optional.ofNullable(reportStore.get(contractId));
    }

    // 좌표 조회
    public List<ContractHighlightPositionRequestDto> getPositions(java.util.UUID contractId) {
        return positionStore.getOrDefault(contractId, List.of());
    }
}
