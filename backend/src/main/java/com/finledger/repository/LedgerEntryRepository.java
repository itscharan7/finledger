package com.finledger.repository;

import com.finledger.domain.entity.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    Page<LedgerEntry> findByAccountIdOrderByCreatedAtDesc(Long accountId, Pageable pageable);

    /**
     * The single source of truth for an account's balance:
     * SUM(credits) - SUM(debits). Used both for real-time balance
     * checks (with an account lock held) and for nightly reconciliation.
     */
    @Query("""
        select coalesce(sum(case when le.entryType = 'CREDIT' then le.amount else -le.amount end), 0)
        from LedgerEntry le
        where le.accountId = :accountId
        """)
    BigDecimal computeBalance(@Param("accountId") Long accountId);
}
