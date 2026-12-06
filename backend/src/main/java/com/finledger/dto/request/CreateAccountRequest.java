package com.finledger.dto.request;

import com.finledger.domain.enums.AccountType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CreateAccountRequest(
        @NotNull(message = "Account type is required")
        AccountType accountType,

        @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a 3-letter ISO code, e.g. USD, INR")
        String currency
) {}
