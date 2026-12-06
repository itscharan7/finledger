package com.finledger.service.impl;

import com.finledger.domain.entity.Account;
import com.finledger.domain.entity.AccountBalance;
import com.finledger.domain.entity.LedgerEntry;
import com.finledger.domain.enums.AccountStatus;
import com.finledger.dto.request.CreateAccountRequest;
import com.finledger.dto.response.AccountResponse;
import com.finledger.dto.response.BalanceResponse;
import com.finledger.dto.response.LedgerEntryResponse;
import com.finledger.exception.ResourceNotFoundException;
import com.finledger.repository.AccountBalanceRepository;
import com.finledger.repository.AccountRepository;
import com.finledger.repository.LedgerEntryRepository;
import com.finledger.service.AccountService;
import com.finledger.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;
    private final AccountBalanceRepository accountBalanceRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final AuditService auditService;

    @Override
    @Transactional
    public AccountResponse createAccount(Long userId, CreateAccountRequest request) {
        Account account = Account.builder()
                .userId(userId)
                .currency(request.currency())
                .accountType(request.accountType())
                .status(AccountStatus.ACTIVE)
                .build();

        account = accountRepository.save(account);

        // Seed a zero-balance row so every account always has a materialized
        // balance to read, instead of the read path needing a null-check.
        AccountBalance balance = AccountBalance.builder()
                .accountId(account.getId())
                .availableBalance(BigDecimal.ZERO)
                .computedAt(Instant.now())
                .build();
        accountBalanceRepository.save(balance);

        auditService.log(userId, "ACCOUNT_CREATED", "Account", account.getId(), null);

        return toResponse(account, BigDecimal.ZERO);
    }

    @Override
    public AccountResponse getAccount(Long accountId, Long requestingUserId, boolean isAdmin) {
        Account account = findAccountOrThrow(accountId);
        assertOwnerOrAdmin(account, requestingUserId, isAdmin);
        BigDecimal balance = currentBalance(accountId);
        return toResponse(account, balance);
    }

    @Override
    public BalanceResponse getBalance(Long accountId, Long requestingUserId, boolean isAdmin) {
        Account account = findAccountOrThrow(accountId);
        assertOwnerOrAdmin(account, requestingUserId, isAdmin);
        BigDecimal balance = currentBalance(accountId);
        return new BalanceResponse(accountId, balance, account.getCurrency(), Instant.now());
    }

    @Override
    public Page<LedgerEntryResponse> getLedger(Long accountId, Long requestingUserId, boolean isAdmin, Pageable pageable) {
        Account account = findAccountOrThrow(accountId);
        assertOwnerOrAdmin(account, requestingUserId, isAdmin);

        return ledgerEntryRepository.findByAccountIdOrderByCreatedAtDesc(accountId, pageable)
                .map(this::toLedgerResponse);
    }

    @Override
    public Page<AccountResponse> getAccountsForUser(Long userId, Pageable pageable) {
        return accountRepository.findByUserId(userId, pageable)
                .map(acc -> toResponse(acc, currentBalance(acc.getId())));
    }

    private BigDecimal currentBalance(Long accountId) {
        // Prefer the fast materialized cache; fall back to a live ledger sum
        // if the cache row is somehow missing (e.g. pre-existing data).
        return accountBalanceRepository.findById(accountId)
                .map(AccountBalance::getAvailableBalance)
                .orElseGet(() -> ledgerEntryRepository.computeBalance(accountId));
    }

    private Account findAccountOrThrow(Long accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountId));
    }

    private void assertOwnerOrAdmin(Account account, Long requestingUserId, boolean isAdmin) {
        if (!isAdmin && !account.getUserId().equals(requestingUserId)) {
            throw new AccessDeniedException("You do not have access to this account");
        }
    }

    private AccountResponse toResponse(Account account, BigDecimal balance) {
        return new AccountResponse(
                account.getId(), account.getUserId(), account.getCurrency(),
                account.getAccountType(), account.getStatus(), balance, account.getCreatedAt());
    }

    private LedgerEntryResponse toLedgerResponse(LedgerEntry entry) {
        return new LedgerEntryResponse(
                entry.getId(), entry.getTransactionId(), entry.getAccountId(),
                entry.getEntryType(), entry.getAmount(), entry.getCurrency(), entry.getCreatedAt());
    }
}
