package com.finledger.scheduler;

import com.finledger.service.ReconciliationService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReconciliationJob {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationJob.class);

    private final ReconciliationService reconciliationService;

    /**
     * Runs every night at 2:00 AM server time. Cron format: sec min hour day month weekday.
     * Can also be triggered manually via POST /api/v1/admin/reconciliation/run.
     */
    @Scheduled(cron = "0 0 2 * * *")
    public void runNightlyReconciliation() {
        log.info("Triggering scheduled nightly reconciliation");
        try {
            reconciliationService.runReconciliation();
        } catch (Exception ex) {
            log.error("Nightly reconciliation job failed: {}", ex.getMessage(), ex);
        }
    }
}
