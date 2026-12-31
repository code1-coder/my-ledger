package com.example.homework.model;

/** 记账类别及其所属的单一收支类型。 */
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
