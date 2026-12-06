package com.finledger.controller;

import com.finledger.dto.request.CreateAccountRequest;
import com.finledger.dto.response.AccountResponse;
import com.finledger.dto.response.BalanceResponse;
import com.finledger.dto.response.LedgerEntryResponse;
import com.finledger.dto.response.PageResponse;
import com.finledger.security.CustomUserDetails;
import com.finledger.service.AccountService;
import io.swagger.v3.oas.annotations.Operation;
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
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
@Tag(name = "Accounts", description = "Wallet/account management, balances, and ledger history")
public class AccountController {

    private final AccountService accountService;

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Create a new account/wallet for the current user")
    public ResponseEntity<AccountResponse> createAccount(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody CreateAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(accountService.createAccount(principal.getId(), request));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "List the current user's accounts (paginated)")
    public ResponseEntity<PageResponse<AccountResponse>> listMyAccounts(
            @AuthenticationPrincipal CustomUserDetails principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var result = accountService.getAccountsForUser(principal.getId(), PageRequest.of(page, size, Sort.by("id").descending()));
        return ResponseEntity.ok(PageResponse.from(result));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get account details (owner or admin only)")
    public ResponseEntity<AccountResponse> getAccount(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id) {
        boolean isAdmin = principal.getRole().equals("ROLE_ADMIN");
        return ResponseEntity.ok(accountService.getAccount(id, principal.getId(), isAdmin));
    }

    @GetMapping("/{id}/balance")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get current balance for an account")
    public ResponseEntity<BalanceResponse> getBalance(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id) {
        boolean isAdmin = principal.getRole().equals("ROLE_ADMIN");
        return ResponseEntity.ok(accountService.getBalance(id, principal.getId(), isAdmin));
    }

    @GetMapping("/{id}/ledger")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get paginated ledger entries (transaction history) for an account")
    public ResponseEntity<PageResponse<LedgerEntryResponse>> getLedger(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        boolean isAdmin = principal.getRole().equals("ROLE_ADMIN");
        var result = accountService.getLedger(id, principal.getId(), isAdmin,
                PageRequest.of(page, size, Sort.by("createdAt").descending()));
        return ResponseEntity.ok(PageResponse.from(result));
    }
}
