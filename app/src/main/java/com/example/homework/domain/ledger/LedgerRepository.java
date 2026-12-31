package com.example.homework.domain.ledger;

import com.example.homework.model.LedgerEntry;
import com.example.homework.model.MonthlyReport;
import com.example.homework.model.MonthlySummary;

import java.util.List;

/** 定义页面使用的记账操作，将界面与 SQLite 实现隔离。 */
public interface LedgerRepository {

    List<LedgerEntry> getEntries(LedgerFilter filter);

    MonthlySummary getMonthlySummary(String month);

    /** 以 YYYY-MM 查询整月收支及支出分类。 */
    MonthlyReport getMonthlyReport(String month);

    LedgerEntry getEntry(long entryId);

    long insertEntry(LedgerEntry entry);

    boolean updateEntry(LedgerEntry entry);

    boolean deleteEntry(long entryId);
}
