package com.finledger.service;

import com.finledger.dto.request.DepositRequest;
import com.finledger.dto.request.TransferRequest;
import com.finledger.dto.request.WithdrawRequest;
import com.finledger.dto.response.TransactionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TransactionService {
    TransactionResponse transfer(Long userId, TransferRequest request, String idempotencyKey);
    TransactionResponse deposit(Long userId, DepositRequest request, String idempotencyKey);
    TransactionResponse withdraw(Long userId, WithdrawRequest request, String idempotencyKey);
    TransactionResponse getTransaction(Long transactionId);
    Page<TransactionResponse> getTransactions(String status, String type, Pageable pageable);
    TransactionResponse reverseTransaction(Long transactionId, Long adminUserId);
}
