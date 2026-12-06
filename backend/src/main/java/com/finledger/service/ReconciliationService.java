package com.finledger.service;

public interface ReconciliationService {
    /**
     * Recomputes every account's balance from ledger_entries and compares it
     * against the cached account_balances row. Writes a ReconciliationReport
     * summarizing any discrepancies found. Runs nightly via ReconciliationJob,
     * and can also be triggered manually by an admin.
     */
    void runReconciliation();
}
