package com.finledger.dto.response;

import com.finledger.domain.enums.TransactionStatus;
import com.finledger.domain.enums.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(
        Long id,
        String idempotencyKey,
        TransactionType type,
        TransactionStatus status,
        Long sourceAccountId,
        Long destinationAccountId,
        BigDecimal amount,
        String currency,
        String failureReason,
        Instant createdAt,
        Instant completedAt
) {}
