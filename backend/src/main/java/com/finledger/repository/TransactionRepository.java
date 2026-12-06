package com.finledger.repository;

import com.finledger.domain.entity.Transaction;
import com.finledger.domain.enums.TransactionStatus;
import com.finledger.domain.enums.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long>,
        JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByIdempotencyKey(String idempotencyKey);

    Page<Transaction> findByStatusAndType(TransactionStatus status, TransactionType type, Pageable pageable);

    Page<Transaction> findBySourceAccountIdOrDestinationAccountId(
            Long sourceAccountId, Long destinationAccountId, Pageable pageable);
}
