package com.finledger.service.impl;

import com.finledger.domain.entity.Transaction;
import com.finledger.domain.enums.TransactionStatus;
import com.finledger.domain.enums.TransactionType;
import com.finledger.dto.request.DepositRequest;
import com.finledger.dto.request.TransferRequest;
import com.finledger.dto.request.WithdrawRequest;
import com.finledger.dto.response.TransactionResponse;
import com.finledger.exception.AccountLockTimeoutException;
import com.finledger.exception.InvalidTransactionException;
import com.finledger.exception.ResourceNotFoundException;
import com.finledger.repository.TransactionRepository;
import com.finledger.service.TransactionService;
import com.finledger.service.idempotency.IdempotencyService;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * Orchestration layer only: idempotency check -> acquire distributed
 * lock(s) -> delegate to TransactionExecutor (a separate bean, so its
 * @Transactional methods go through the real Spring proxy - see the note
 * in TransactionExecutor for why this split exists) -> release lock(s).
 *
 * No direct DB writes happen in this class - that keeps the locking/retry
 * concern cleanly separated from the transactional business logic.
 */
@Service
@RequiredArgsConstructor
public class TransactionServiceImpl implements TransactionService {

    private static final long LOCK_WAIT_SECONDS = 5;
    private static final long LOCK_LEASE_SECONDS = 10;

    private final TransactionRepository transactionRepository;
    private final IdempotencyService idempotencyService;
    private final RedissonClient redissonClient;
    private final TransactionExecutor executor;

    @Override
    public TransactionResponse transfer(Long userId, TransferRequest request, String idempotencyKey) {
        if (request.sourceAccountId().equals(request.destinationAccountId())) {
            throw new InvalidTransactionException("Source and destination accounts must be different");
        }

        if (!idempotencyService.tryReserve(idempotencyKey)) {
            return findExistingOrExplain(idempotencyKey);
        }

        // Always lock in ascending account-ID order across ALL callers.
        // This global consistent ordering is what prevents deadlock between
        // a transfer(A->B) and a concurrent transfer(B->A) each holding one
        // lock and waiting on the other.
        Long firstLockId = Math.min(request.sourceAccountId(), request.destinationAccountId());
        Long secondLockId = Math.max(request.sourceAccountId(), request.destinationAccountId());

        RLock firstLock = redissonClient.getLock("account-lock:" + firstLockId);
        RLock secondLock = redissonClient.getLock("account-lock:" + secondLockId);
        boolean firstAcquired = false;
        boolean secondAcquired = false;

        try {
            firstAcquired = tryLock(firstLock, firstLockId);
            secondAcquired = tryLock(secondLock, secondLockId);
            return executor.executeTransfer(userId, request, idempotencyKey);
        } catch (RuntimeException ex) {
            idempotencyService.release(idempotencyKey);
            throw ex;
        } finally {
            if (secondAcquired) secondLock.unlock();
            if (firstAcquired) firstLock.unlock();
        }
    }

    @Override
    public TransactionResponse deposit(Long userId, DepositRequest request, String idempotencyKey) {
        if (!idempotencyService.tryReserve(idempotencyKey)) {
            return findExistingOrExplain(idempotencyKey);
        }

        RLock lock = redissonClient.getLock("account-lock:" + request.accountId());
        boolean acquired = false;
        try {
            acquired = tryLock(lock, request.accountId());
            return executor.executeDeposit(userId, request, idempotencyKey);
        } catch (RuntimeException ex) {
            idempotencyService.release(idempotencyKey);
            throw ex;
        } finally {
            if (acquired) lock.unlock();
        }
    }

    @Override
    public TransactionResponse withdraw(Long userId, WithdrawRequest request, String idempotencyKey) {
        if (!idempotencyService.tryReserve(idempotencyKey)) {
            return findExistingOrExplain(idempotencyKey);
        }

        RLock lock = redissonClient.getLock("account-lock:" + request.accountId());
        boolean acquired = false;
        try {
            acquired = tryLock(lock, request.accountId());
            return executor.executeWithdraw(userId, request, idempotencyKey);
        } catch (RuntimeException ex) {
            idempotencyService.release(idempotencyKey);
            throw ex;
        } finally {
            if (acquired) lock.unlock();
        }
    }

    @Override
    public TransactionResponse reverseTransaction(Long transactionId, Long adminUserId) {
        Transaction original = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + transactionId));

        if (original.getStatus() != TransactionStatus.COMPLETED) {
            throw new InvalidTransactionException("Only COMPLETED transactions can be reversed");
        }
        if (original.getType() == TransactionType.REVERSAL) {
            throw new InvalidTransactionException("Cannot reverse a reversal transaction");
        }

        return executor.executeReversal(original, adminUserId);
    }

    @Override
    public TransactionResponse getTransaction(Long transactionId) {
        return transactionRepository.findById(transactionId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + transactionId));
    }

    @Override
    public Page<TransactionResponse> getTransactions(String status, String type, Pageable pageable) {
        Specification<Transaction> spec = Specification.where(null);
        if (status != null && !status.isBlank()) {
            TransactionStatus s = TransactionStatus.valueOf(status.toUpperCase());
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), s));
        }
        if (type != null && !type.isBlank()) {
            TransactionType t = TransactionType.valueOf(type.toUpperCase());
            spec = spec.and((root, query, cb) -> cb.equal(root.get("type"), t));
        }
        return transactionRepository.findAll(spec, pageable).map(this::toResponse);
    }

    // ---------------------------------------------------------------- HELPERS

    private boolean tryLock(RLock lock, Long accountId) {
        try {
            boolean acquired = lock.tryLock(LOCK_WAIT_SECONDS, LOCK_LEASE_SECONDS, TimeUnit.SECONDS);
            if (!acquired) {
                throw new AccountLockTimeoutException("Could not acquire lock on account " + accountId + " - please retry");
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AccountLockTimeoutException("Lock acquisition interrupted for account " + accountId);
        }
    }

    private TransactionResponse findExistingOrExplain(String idempotencyKey) {
        return transactionRepository.findByIdempotencyKey(idempotencyKey)
                .map(this::toResponse)
                .orElseThrow(() -> new InvalidTransactionException(
                        "Duplicate request is still being processed - please retry shortly"));
    }

    private TransactionResponse toResponse(Transaction txn) {
        return new TransactionResponse(
                txn.getId(), txn.getIdempotencyKey(), txn.getType(), txn.getStatus(),
                txn.getSourceAccountId(), txn.getDestinationAccountId(),
                txn.getAmount(), txn.getCurrency(), txn.getFailureReason(),
                txn.getCreatedAt(), txn.getCompletedAt());
    }
}
