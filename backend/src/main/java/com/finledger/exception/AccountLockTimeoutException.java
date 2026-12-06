package com.finledger.exception;

/**
 * Thrown when the distributed lock on an account cannot be acquired within
 * the configured wait time - meaning another transaction is already in
 * flight on that account and this request should back off and retry
 * rather than wait forever.
 */
public class AccountLockTimeoutException extends RuntimeException {
    public AccountLockTimeoutException(String message) {
        super(message);
    }
}
