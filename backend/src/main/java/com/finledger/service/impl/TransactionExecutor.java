package com.finledger.service.impl;

import com.finledger.domain.entity.*;
import com.finledger.domain.enums.AccountStatus;
import com.finledger.domain.enums.EntryType;
import com.finledger.domain.enums.TransactionStatus;
import com.finledger.domain.enums.TransactionType;
import com.finledger.dto.request.DepositRequest;
import com.finledger.dto.request.TransferRequest;
import com.finledger.dto.request.WithdrawRequest;
import com.finledger.dto.response.TransactionResponse;
import com.finledger.exception.InsufficientBalanceException;
import com.finledger.exception.InvalidTransactionException;
import com.finledger.exception.ResourceNotFoundException;
import com.finledger.repository.*;
import com.finledger.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * IMPORTANT DESIGN NOTE:
 * This logic used to live as @Transactional methods directly inside
 * TransactionServiceImpl, called from its own public methods (e.g.
 * transfer() calling executeTransfer()). That is a classic Spring pitfall:
 * @Transactional is implemented via a dynamic proxy, and a self-invocation
 * (a method calling another method on "this") bypasses the proxy entirely -
 * so the method would silently run WITHOUT a real transaction boundary,
 * undermining the exact atomicity this project is meant to demonstrate.
 *
 * The fix: this logic lives in its OWN Spring bean. TransactionServiceImpl
 * holds a lock, then calls THIS bean's method from the outside - which goes
 * through the real Spring proxy and gets a genuine transaction.
 */
@Component
@RequiredArgsConstructor
public class TransactionExecutor {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final AccountBalanceRepository accountBalanceRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final AuditService auditService;

    @Transactional
    public TransactionResponse executeTransfer(Long userId, TransferRequest request, String idempotencyKey) {
        Account source = getAccountForUpdate(request.sourceAccountId());
        Account destination = getAccountForUpdate(request.destinationAccountId());

        validateActive(source);
        validateActive(destination);
        validateSameCurrency(source, destination);

        BigDecimal sourceBalance = accountBalanceRepository.findById(source.getId())
                .map(AccountBalance::getAvailableBalance).orElse(BigDecimal.ZERO);

        if (sourceBalance.compareTo(request.amount()) < 0) {
            throw new InsufficientBalanceException(
                    "Insufficient balance in account " + source.getId() +
                            ": available " + sourceBalance + ", requested " + request.amount());
        }

        Transaction txn = Transaction.builder()
                .idempotencyKey(idempotencyKey)
                .type(TransactionType.TRANSFER)
                .sourceAccountId(source.getId())
                .destinationAccountId(destination.getId())
                .amount(request.amount())
                .currency(source.getCurrency())
                .status(TransactionStatus.COMPLETED)
                .completedAt(Instant.now())
                .build();
        txn = transactionRepository.save(txn);

        writeBalancedLedgerEntries(txn.getId(), source.getId(), destination.getId(), request.amount(), source.getCurrency());
        adjustCachedBalance(source.getId(), request.amount().negate());
        adjustCachedBalance(destination.getId(), request.amount());
        writeOutboxEvent(txn, "transaction.completed");
        auditService.log(userId, "TRANSFER_COMPLETED", "Transaction", txn.getId(), null);

        return toResponse(txn);
    }

    @Transactional
    public TransactionResponse executeDeposit(Long userId, DepositRequest request, String idempotencyKey) {
        Account account = getAccountForUpdate(request.accountId());
        validateActive(account);

        Transaction txn = Transaction.builder()
                .idempotencyKey(idempotencyKey)
                .type(TransactionType.DEPOSIT)
                .destinationAccountId(account.getId())
                .amount(request.amount())
                .currency(account.getCurrency())
                .status(TransactionStatus.COMPLETED)
                .completedAt(Instant.now())
                .build();
        txn = transactionRepository.save(txn);

        LedgerEntry credit = LedgerEntry.builder()
                .transactionId(txn.getId()).accountId(account.getId())
                .entryType(EntryType.CREDIT).amount(request.amount()).currency(account.getCurrency())
                .build();
        ledgerEntryRepository.save(credit);

        adjustCachedBalance(account.getId(), request.amount());
        writeOutboxEvent(txn, "transaction.completed");
        auditService.log(userId, "DEPOSIT_COMPLETED", "Transaction", txn.getId(), null);

        return toResponse(txn);
    }

    @Transactional
    public TransactionResponse executeWithdraw(Long userId, WithdrawRequest request, String idempotencyKey) {
        Account account = getAccountForUpdate(request.accountId());
        validateActive(account);

        BigDecimal balance = accountBalanceRepository.findById(account.getId())
                .map(AccountBalance::getAvailableBalance).orElse(BigDecimal.ZERO);

        if (balance.compareTo(request.amount()) < 0) {
            throw new InsufficientBalanceException(
                    "Insufficient balance in account " + account.getId() +
                            ": available " + balance + ", requested " + request.amount());
        }

        Transaction txn = Transaction.builder()
                .idempotencyKey(idempotencyKey)
                .type(TransactionType.WITHDRAWAL)
                .sourceAccountId(account.getId())
                .amount(request.amount())
                .currency(account.getCurrency())
                .status(TransactionStatus.COMPLETED)
                .completedAt(Instant.now())
                .build();
        txn = transactionRepository.save(txn);

        LedgerEntry debit = LedgerEntry.builder()
                .transactionId(txn.getId()).accountId(account.getId())
                .entryType(EntryType.DEBIT).amount(request.amount()).currency(account.getCurrency())
                .build();
        ledgerEntryRepository.save(debit);

        adjustCachedBalance(account.getId(), request.amount().negate());
        writeOutboxEvent(txn, "transaction.completed");
        auditService.log(userId, "WITHDRAWAL_COMPLETED", "Transaction", txn.getId(), null);

        return toResponse(txn);
    }

    @Transactional
    public TransactionResponse executeReversal(Transaction original, Long adminUserId) {
        String reversalKey = "reversal:" + original.getId() + ":" + Instant.now().toEpochMilli();
        Transaction reversal = Transaction.builder()
                .idempotencyKey(reversalKey)
                .type(TransactionType.REVERSAL)
                .sourceAccountId(original.getDestinationAccountId())
                .destinationAccountId(original.getSourceAccountId())
                .amount(original.getAmount())
                .currency(original.getCurrency())
                .referenceTransactionId(original.getId())
                .status(TransactionStatus.COMPLETED)
                .completedAt(Instant.now())
                .build();
        reversal = transactionRepository.save(reversal);

        if (original.getType() == TransactionType.TRANSFER) {
            writeBalancedLedgerEntries(reversal.getId(), original.getDestinationAccountId(),
                    original.getSourceAccountId(), original.getAmount(), original.getCurrency());
            adjustCachedBalance(original.getDestinationAccountId(), original.getAmount().negate());
            adjustCachedBalance(original.getSourceAccountId(), original.getAmount());
        } else if (original.getType() == TransactionType.DEPOSIT) {
            LedgerEntry debit = LedgerEntry.builder()
                    .transactionId(reversal.getId()).accountId(original.getDestinationAccountId())
                    .entryType(EntryType.DEBIT).amount(original.getAmount()).currency(original.getCurrency())
                    .build();
            ledgerEntryRepository.save(debit);
            adjustCachedBalance(original.getDestinationAccountId(), original.getAmount().negate());
        } else if (original.getType() == TransactionType.WITHDRAWAL) {
            LedgerEntry credit = LedgerEntry.builder()
                    .transactionId(reversal.getId()).accountId(original.getSourceAccountId())
                    .entryType(EntryType.CREDIT).amount(original.getAmount()).currency(original.getCurrency())
                    .build();
            ledgerEntryRepository.save(credit);
            adjustCachedBalance(original.getSourceAccountId(), original.getAmount());
        }

        original.setStatus(TransactionStatus.REVERSED);
        transactionRepository.save(original);

        writeOutboxEvent(reversal, "transaction.reversed");
        auditService.log(adminUserId, "TRANSACTION_REVERSED", "Transaction", original.getId(), null);

        return toResponse(reversal);
    }

    // ---------------------------------------------------------------- HELPERS

    private Account getAccountForUpdate(Long accountId) {
        return accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountId));
    }

    private void validateActive(Account account) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidTransactionException("Account " + account.getId() + " is not active (status: " + account.getStatus() + ")");
        }
    }

    private void validateSameCurrency(Account a, Account b) {
        if (!a.getCurrency().equals(b.getCurrency())) {
            throw new InvalidTransactionException(
                    "Cross-currency transfers require a currency conversion step (not yet supported): "
                            + a.getCurrency() + " -> " + b.getCurrency());
        }
    }

    private void writeBalancedLedgerEntries(Long transactionId, Long debitAccountId, Long creditAccountId,
                                             BigDecimal amount, String currency) {
        List<LedgerEntry> entries = new ArrayList<>();
        entries.add(LedgerEntry.builder()
                .transactionId(transactionId).accountId(debitAccountId)
                .entryType(EntryType.DEBIT).amount(amount).currency(currency).build());
        entries.add(LedgerEntry.builder()
                .transactionId(transactionId).accountId(creditAccountId)
                .entryType(EntryType.CREDIT).amount(amount).currency(currency).build());
        ledgerEntryRepository.saveAll(entries);
    }

    private void adjustCachedBalance(Long accountId, BigDecimal delta) {
        AccountBalance balance = accountBalanceRepository.findById(accountId)
                .orElseGet(() -> AccountBalance.builder()
                        .accountId(accountId).availableBalance(BigDecimal.ZERO).computedAt(Instant.now()).build());
        balance.setAvailableBalance(balance.getAvailableBalance().add(delta));
        balance.setComputedAt(Instant.now());
        accountBalanceRepository.save(balance);
    }

    private void writeOutboxEvent(Transaction txn, String eventType) {
        String payload = """
                {"transactionId": %d, "type": "%s", "amount": %s, "currency": "%s", "status": "%s"}
                """.formatted(txn.getId(), txn.getType(), txn.getAmount(), txn.getCurrency(), txn.getStatus());

        OutboxEvent event = OutboxEvent.builder()
                .aggregateType("Transaction")
                .aggregateId(txn.getId())
                .eventType(eventType)
                .payload(payload)
                .build();
        outboxEventRepository.save(event);
    }

    private TransactionResponse toResponse(Transaction txn) {
        return new TransactionResponse(
                txn.getId(), txn.getIdempotencyKey(), txn.getType(), txn.getStatus(),
                txn.getSourceAccountId(), txn.getDestinationAccountId(),
                txn.getAmount(), txn.getCurrency(), txn.getFailureReason(),
                txn.getCreatedAt(), txn.getCompletedAt());
    }
}
