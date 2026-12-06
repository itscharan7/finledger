package com.finledger.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record BalanceResponse(
        Long accountId,
        BigDecimal availableBalance,
        String currency,
        Instant asOf
) {}
