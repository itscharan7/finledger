package com.finledger.dto.response;

import com.finledger.domain.enums.EntryType;

import java.math.BigDecimal;
import java.time.Instant;

public record LedgerEntryResponse(
        Long id,
        Long transactionId,
        Long accountId,
        EntryType entryType,
        BigDecimal amount,
        String currency,
        Instant createdAt
) {}
