package com.finledger.service;

import com.finledger.dto.request.CreateAccountRequest;
import com.finledger.dto.response.AccountResponse;
import com.finledger.dto.response.BalanceResponse;
import com.finledger.dto.response.LedgerEntryResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;

public interface AccountService {
    AccountResponse createAccount(Long userId, CreateAccountRequest request);
    AccountResponse getAccount(Long accountId, Long requestingUserId, boolean isAdmin);
    BalanceResponse getBalance(Long accountId, Long requestingUserId, boolean isAdmin);
    Page<LedgerEntryResponse> getLedger(Long accountId, Long requestingUserId, boolean isAdmin, Pageable pageable);
    Page<AccountResponse> getAccountsForUser(Long userId, Pageable pageable);
}
