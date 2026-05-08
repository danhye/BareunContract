package com.bareun.contract.contracts.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class ContractDeleteScheduler {

    private final ContractDeleteService contractDeleteService;

    // 테스트용
    // @Scheduled(cron = "0 * * * * *") // 매 분 0초
    // 매일 03:00 실행
    @Scheduled(cron = "0 0 3 * * *")
    public void deleteDaily() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(1);
        int deletedCount = contractDeleteService.deleteOlderThan(cutoff);
        log.info("[delete] daily deletedCount={}, cutoff={}", deletedCount, cutoff);
    }
}
