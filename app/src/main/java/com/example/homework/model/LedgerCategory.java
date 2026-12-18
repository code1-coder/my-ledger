package com.example.homework.model;

/** A displayable category belonging to a single transaction type. */
public final class LedgerCategory {

    private final String id;
    private final String displayName;
    private final TransactionType transactionType;

    public LedgerCategory(String id, String displayName, TransactionType transactionType) {
        this.id = id;
        this.displayName = displayName;
        this.transactionType = transactionType;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public TransactionType getTransactionType() {
        return transactionType;
    }
}
