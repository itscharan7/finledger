package com.finledger.domain.enums;

/**
 * Every ledger entry is either a DEBIT or a CREDIT.
 * For a transfer of amount X from account A to account B:
 *   - A gets a DEBIT entry of X   (money leaving)
 *   - B gets a CREDIT entry of X  (money arriving)
 * The two entries always sum to zero - this is what "double-entry" means.
 */
public enum EntryType {
    DEBIT,
    CREDIT
}
