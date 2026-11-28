package com.threedhub.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class OrderDeadlineScheduler {

    private final StorePersistenceService persistenceService;

    @Scheduled(cron = "0 */5 * * * *")
    public void releaseOverdueOrders() {
        try {
            int updated = persistenceService.releaseExpiredOrders(Instant.now());
            if (updated > 0) {
                log.info("Overdue orders found: {}. Returning to the stock exchange", updated);
            }
        } catch (Exception e) {
            log.error("Deadline check cron error", e);
        }
    }
}