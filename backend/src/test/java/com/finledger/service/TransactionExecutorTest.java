package com.finledger.service;

import com.finledger.domain.entity.Account;
import com.finledger.domain.entity.AccountBalance;
import com.finledger.domain.enums.AccountStatus;
import com.finledger.domain.enums.AccountType;
import com.finledger.dto.request.TransferRequest;
import com.finledger.dto.response.TransactionResponse;
import com.finledger.exception.InsufficientBalanceException;
import com.finledger.exception.InvalidTransactionException;
import com.finledger.repository.*;
import com.finledger.service.impl.TransactionExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the core double-entry transfer logic, with all
 * dependencies mocked. These test the DECISION logic (validation,
 * balance checks, ledger balancing) in isolation from the database
 * and Redis - see FinLedgerIntegrationTest for the real-infrastructure
 * concurrency proof.
 */
@ExtendWith(MockitoExtension.class)
class TransactionExecutorTest {

    @Mock private TransactionRepository transactionRepository;
    @Mock private AccountRepository accountRepository;
    @Mock private LedgerEntryRepository ledgerEntryRepository;
    @Mock private AccountBalanceRepository accountBalanceRepository;
    @Mock private OutboxEventRepository outboxEventRepository;
    @Mock private AuditService auditService;

    private TransactionExecutor executor;

    private Account sourceAccount;
    private Account destAccount;

    @BeforeEach
    void setUp() {
        executor = new TransactionExecutor(
                transactionRepository, accountRepository, ledgerEntryRepository,
                accountBalanceRepository, outboxEventRepository, auditService);

        sourceAccount = Account.builder().id(1L).userId(100L).currency("USD")
                .accountType(AccountType.WALLET).status(AccountStatus.ACTIVE).build();
        destAccount = Account.builder().id(2L).userId(200L).currency("USD")
                .accountType(AccountType.WALLET).status(AccountStatus.ACTIVE).build();
    }

    @Test
    void transfer_withSufficientBalance_succeedsAndWritesBalancedLedgerEntries() {
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(destAccount));
        when(accountBalanceRepository.findById(1L)).thenReturn(
                Optional.of(AccountBalance.builder().accountId(1L).availableBalance(new BigDecimal("500.00")).build()));
        when(accountBalanceRepository.findById(2L)).thenReturn(
                Optional.of(AccountBalance.builder().accountId(2L).availableBalance(new BigDecimal("100.00")).build()));
        when(transactionRepository.save(any())).thenAnswer(inv -> {
            var txn = inv.getArgument(0, com.finledger.domain.entity.Transaction.class);
            txn.setId(999L);
            return txn;
        });

        TransferRequest request = new TransferRequest(1L, 2L, new BigDecimal("150.00"));
        TransactionResponse response = executor.executeTransfer(100L, request, "test-key-1");

        assertThat(response.amount()).isEqualByComparingTo("150.00");

        // Exactly two ledger entries must be written - one debit, one credit - and they must balance.
        verify(ledgerEntryRepository).saveAll(argThat(entries -> {
            var list = (java.util.List<com.finledger.domain.entity.LedgerEntry>) entries;
            if (list.size() != 2) return false;
            BigDecimal net = list.stream()
                    .map(e -> e.getEntryType() == com.finledger.domain.enums.EntryType.CREDIT
                            ? e.getAmount() : e.getAmount().negate())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return net.compareTo(BigDecimal.ZERO) == 0;
        }));
    }

    @Test
    void transfer_withInsufficientBalance_throwsAndWritesNoLedgerEntries() {
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(destAccount));
        when(accountBalanceRepository.findById(1L)).thenReturn(
                Optional.of(AccountBalance.builder().accountId(1L).availableBalance(new BigDecimal("50.00")).build()));

        TransferRequest request = new TransferRequest(1L, 2L, new BigDecimal("150.00"));

        assertThatThrownBy(() -> executor.executeTransfer(100L, request, "test-key-2"))
                .isInstanceOf(InsufficientBalanceException.class);

        verify(ledgerEntryRepository, never()).saveAll(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void transfer_toFrozenAccount_isRejected() {
        destAccount.setStatus(AccountStatus.FROZEN);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(destAccount));

        TransferRequest request = new TransferRequest(1L, 2L, new BigDecimal("10.00"));

        assertThatThrownBy(() -> executor.executeTransfer(100L, request, "test-key-3"))
                .isInstanceOf(InvalidTransactionException.class)
                .hasMessageContaining("not active");
    }

    @Test
    void transfer_acrossDifferentCurrencies_isRejected() {
        destAccount.setCurrency("EUR");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(destAccount));

        TransferRequest request = new TransferRequest(1L, 2L, new BigDecimal("10.00"));

        assertThatThrownBy(() -> executor.executeTransfer(100L, request, "test-key-4"))
                .isInstanceOf(InvalidTransactionException.class)
                .hasMessageContaining("currency conversion");
    }
}
