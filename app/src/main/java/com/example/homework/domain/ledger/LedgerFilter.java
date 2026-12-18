package com.example.homework.domain.ledger;

/** Optional filters for a ledger list query. A null field means no constraint. */
public final class LedgerFilter {

    private final String month;
    private final String entryDate;
    private final String category;

    public LedgerFilter(String month, String entryDate, String category) {
        this.month = month;
        this.entryDate = entryDate;
        this.category = category;
    }

    public String getMonth() {
        return month;
    }

    public String getEntryDate() {
        return entryDate;
    }

    public String getCategory() {
        return category;
    }
}
