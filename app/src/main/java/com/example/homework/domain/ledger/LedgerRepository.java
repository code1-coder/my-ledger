package com.example.homework.domain.ledger;

import com.example.homework.model.LedgerEntry;
import com.example.homework.model.MonthlySummary;

import java.util.List;

/** Defines ledger operations without binding screens to a storage implementation. */
public interface LedgerRepository {

    List<LedgerEntry> getEntries(LedgerFilter filter);

    MonthlySummary getMonthlySummary(String month);

    LedgerEntry getEntry(long entryId);

    long insertEntry(LedgerEntry entry);

    boolean updateEntry(LedgerEntry entry);

    boolean deleteEntry(long entryId);
}
