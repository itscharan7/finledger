package com.finledger.dto.response;

import com.finledger.domain.enums.AccountStatus;
import com.finledger.domain.enums.AccountType;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(
        Long id,
        Long userId,
        String currency,
        AccountType accountType,
        AccountStatus status,
        BigDecimal balance,
        Instant createdAt
) {}
