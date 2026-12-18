package com.example.homework.model;

/** 单条流水的不可变内存模型，金额以整数分表示。 */
public final class LedgerEntry {

    private final long id;
    private final TransactionType type;
    private final long amountCents;
    private final String category;
    private final String entryDate;
    private final String note;

    public LedgerEntry(
            long id,
            TransactionType type,
            long amountCents,
            String category,
            String entryDate,
            String note) {
        this.id = id;
        this.type = type;
        this.amountCents = amountCents;
        this.category = category;
        this.entryDate = entryDate;
        this.note = note;
    }

    public long getId() {
        return id;
    }

    public TransactionType getType() {
        return type;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public String getCategory() {
        return category;
    }

    public String getEntryDate() {
        return entryDate;
    }

    public String getNote() {
        return note;
    }
}
