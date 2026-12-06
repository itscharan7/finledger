package com.finledger.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Materialized read-model. This is a CACHE of "sum of all ledger entries
 * for this account", recomputed by the reconciliation job and updated
 * incrementally after each transaction, so reads don't need to aggregate
 * potentially millions of ledger rows every time. The ledger_entries table
 * remains the source of truth; this table can always be rebuilt from it.
 */
@Entity
@Table(name = "account_balances")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountBalance {

    @Id
    @Column(name = "account_id")
    private Long accountId;

    @Column(name = "available_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal availableBalance;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;
}
