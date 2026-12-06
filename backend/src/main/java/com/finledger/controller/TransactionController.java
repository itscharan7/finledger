package com.finledger.controller;

import com.finledger.dto.request.DepositRequest;
import com.finledger.dto.request.TransferRequest;
import com.finledger.dto.request.WithdrawRequest;
import com.finledger.dto.response.PageResponse;
import com.finledger.dto.response.TransactionResponse;
import com.finledger.exception.InvalidTransactionException;
import com.finledger.security.CustomUserDetails;
import com.finledger.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
@Tag(name = "Transactions", description = "Transfers, deposits, and withdrawals - all idempotency-key protected")
public class TransactionController {

    private final TransactionService transactionService;

    @PostMapping("/transfer")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Transfer funds between two accounts",
            description = "Requires an Idempotency-Key header. Retrying the same key returns the original result instead of double-processing.")
    public ResponseEntity<TransactionResponse> transfer(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody TransferRequest request,
            @Parameter(description = "Client-generated unique key for this specific request attempt")
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        requireIdempotencyKey(idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.transfer(principal.getId(), request, idempotencyKey));
    }

    @PostMapping("/deposit")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Deposit funds into an account")
    public ResponseEntity<TransactionResponse> deposit(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody DepositRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        requireIdempotencyKey(idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.deposit(principal.getId(), request, idempotencyKey));
    }

    @PostMapping("/withdraw")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Withdraw funds from an account")
    public ResponseEntity<TransactionResponse> withdraw(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody WithdrawRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        requireIdempotencyKey(idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.withdraw(principal.getId(), request, idempotencyKey));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get a transaction by ID")
    public ResponseEntity<TransactionResponse> getTransaction(@PathVariable Long id) {
        return ResponseEntity.ok(transactionService.getTransaction(id));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "List transactions, optionally filtered by status/type (paginated)")
    public ResponseEntity<PageResponse<TransactionResponse>> listTransactions(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var result = transactionService.getTransactions(status, type,
                PageRequest.of(page, size, Sort.by("createdAt").descending()));
        return ResponseEntity.ok(PageResponse.from(result));
    }

    @PostMapping("/{id}/reverse")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Reverse a completed transaction (admin only)",
            description = "Creates a new compensating transaction rather than deleting/mutating the original - the ledger stays append-only.")
    public ResponseEntity<TransactionResponse> reverse(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(transactionService.reverseTransaction(id, principal.getId()));
    }

    private void requireIdempotencyKey(String key) {
        if (key == null || key.isBlank()) {
            throw new InvalidTransactionException("Idempotency-Key header is required for this operation");
        }
    }
}
