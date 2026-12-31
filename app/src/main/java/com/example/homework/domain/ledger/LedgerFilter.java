package com.example.homework.domain.ledger;

/** 流水列表查询条件。月份必需，日期和类别为 null 时表示不按该字段筛选。 */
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
