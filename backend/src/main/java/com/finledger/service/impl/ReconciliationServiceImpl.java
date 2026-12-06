package com.finledger.service.impl;

import com.finledger.domain.entity.Account;
import com.finledger.domain.entity.AccountBalance;
import com.finledger.domain.entity.ReconciliationReport;
import com.finledger.repository.AccountBalanceRepository;
import com.finledger.repository.AccountRepository;
import com.finledger.repository.LedgerEntryRepository;
import com.finledger.repository.ReconciliationReportRepository;
import com.finledger.service.ReconciliationService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReconciliationServiceImpl implements ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationServiceImpl.class);

    private final AccountRepository accountRepository;
    private final AccountBalanceRepository accountBalanceRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final ReconciliationReportRepository reconciliationReportRepository;

    @Override
    @Transactional
    public void runReconciliation() {
        log.info("Starting nightly reconciliation run");

        List<Account> allAccounts = accountRepository.findAll();
        List<String> discrepancies = new ArrayList<>();
        int checked = 0;

        for (Account account : allAccounts) {
            checked++;
            // The ledger (source of truth) says this:
            BigDecimal trueBalance = ledgerEntryRepository.computeBalance(account.getId());

            // The cache (what reads have been served) says this:
            BigDecimal cachedBalance = accountBalanceRepository.findById(account.getId())
                    .map(AccountBalance::getAvailableBalance)
                    .orElse(null);

            if (cachedBalance == null || trueBalance.compareTo(cachedBalance) != 0) {
                String detail = "accountId=%d expected(ledger)=%s actual(cache)=%s"
                        .formatted(account.getId(), trueBalance, cachedBalance);
                discrepancies.add(detail);
                log.warn("Reconciliation discrepancy found: {}", detail);

                // Self-heal: the ledger is always authoritative, so the cache
                // is corrected here rather than just being reported.
                AccountBalance corrected = accountBalanceRepository.findById(account.getId())
                        .orElse(AccountBalance.builder().accountId(account.getId()).build());
                corrected.setAvailableBalance(trueBalance);
                corrected.setComputedAt(Instant.now());
                accountBalanceRepository.save(corrected);
            }
        }

        ReconciliationReport report = ReconciliationReport.builder()
                .runDate(LocalDate.now())
                .totalAccountsChecked(checked)
                .discrepancyCount(discrepancies.size())
                .discrepancyDetails(String.join("; ", discrepancies))
                .status(discrepancies.isEmpty() ? "CLEAN" : "DISCREPANCIES_FOUND")
                .build();
        reconciliationReportRepository.save(report);

        log.info("Reconciliation complete: {} accounts checked, {} discrepancies found",
                checked, discrepancies.size());
    }
}
