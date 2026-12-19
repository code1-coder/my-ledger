package com.example.homework.data.local;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.homework.domain.ledger.LedgerFilter;
import com.example.homework.model.LedgerEntry;
import com.example.homework.model.MonthlySummary;
import com.example.homework.model.TransactionType;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** 验证仓库的增删改查、筛选、排序和月度汇总。 */
@RunWith(AndroidJUnit4.class)
public class SqliteLedgerRepositoryInstrumentedTest {

    private static final String TEST_DATABASE = "ledger_repository_test.db";

    private Context context;
    private SqliteLedgerRepository repository;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase(TEST_DATABASE);
        repository = new SqliteLedgerRepository(context, TEST_DATABASE);
    }

    @After
    public void tearDown() {
        repository.close();
        context.deleteDatabase(TEST_DATABASE);
    }

    @Test
    public void supportsInsertQueryUpdateAndDeleteById() {
        LedgerEntry original = new LedgerEntry(0, TransactionType.EXPENSE, 1850,
                "food", "2026-06-18", "午餐");
        long id = repository.insertEntry(original);

        LedgerEntry loaded = repository.getEntry(id);
        assertNotNull(loaded);
        assertEquals(id, loaded.getId());
        assertEquals(TransactionType.EXPENSE, loaded.getType());
        assertEquals(1850, loaded.getAmountCents());
        assertEquals("午餐", loaded.getNote());

        LedgerEntry updated = new LedgerEntry(id, TransactionType.INCOME, 230000,
                "salary", "2026-06-19", null);
        assertTrue(repository.updateEntry(updated));
        assertEquals(TransactionType.INCOME, repository.getEntry(id).getType());
        assertEquals(230000, repository.getEntry(id).getAmountCents());
        assertNull(repository.getEntry(id).getNote());

        assertTrue(repository.deleteEntry(id));
        assertFalse(repository.deleteEntry(id));
        assertNull(repository.getEntry(id));
    }

    @Test
    public void filtersMonthDateAndCategoryAndSortsByDateThenId() {
        long firstId = repository.insertEntry(entry(TransactionType.EXPENSE, 100, "food", "2026-06-18"));
        long secondId = repository.insertEntry(entry(TransactionType.EXPENSE, 200, "transport", "2026-06-18"));
        repository.insertEntry(entry(TransactionType.INCOME, 300, "salary", "2026-07-01"));

        List<LedgerEntry> monthEntries = repository.getEntries(new LedgerFilter("2026-06", null, null));
        assertEquals(2, monthEntries.size());
        assertEquals(secondId, monthEntries.get(0).getId());
        assertEquals(firstId, monthEntries.get(1).getId());

        List<LedgerEntry> filtered = repository.getEntries(
                new LedgerFilter("2026-06", "2026-06-18", "food"));
        assertEquals(1, filtered.size());
        assertEquals(firstId, filtered.get(0).getId());
    }

    @Test
    public void calculatesMonthlySummaryAndEmptyMonthAsZero() {
        repository.insertEntry(entry(TransactionType.INCOME, 230000, "salary", "2026-06-01"));
        repository.insertEntry(entry(TransactionType.EXPENSE, 10300, "food", "2026-06-18"));

        MonthlySummary summary = repository.getMonthlySummary("2026-06");
        assertEquals(230000, summary.getIncomeCents());
        assertEquals(10300, summary.getExpenseCents());
        assertEquals(219700, summary.getBalanceCents());

        MonthlySummary empty = repository.getMonthlySummary("2026-05");
        assertEquals(0, empty.getIncomeCents());
        assertEquals(0, empty.getExpenseCents());
        assertEquals(0, empty.getBalanceCents());
    }

    @Test
    public void usesExclusiveNextMonthBoundaryAcrossYear() {
        long decemberId = repository.insertEntry(
                entry(TransactionType.EXPENSE, 100, "food", "2025-12-31"));
        long januaryId = repository.insertEntry(
                entry(TransactionType.EXPENSE, 200, "food", "2026-01-01"));

        List<LedgerEntry> december = repository.getEntries(
                new LedgerFilter("2025-12", null, null));
        assertEquals(1, december.size());
        assertEquals(decemberId, december.get(0).getId());

        List<LedgerEntry> january = repository.getEntries(
                new LedgerFilter("2026-01", null, null));
        assertEquals(1, january.size());
        assertEquals(januaryId, january.get(0).getId());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsInvalidEntryBeforeWriting() {
        repository.insertEntry(new LedgerEntry(0, TransactionType.EXPENSE, 0,
                "food", "2026-06-18", null));
    }

    @Test
    public void returnsFalseWhenUpdatingMissingId() {
        LedgerEntry missingEntry = new LedgerEntry(98765, TransactionType.EXPENSE, 1850,
                "food", "2026-06-18", "不存在的记录");

        assertFalse(repository.updateEntry(missingEntry));
    }

    @Test
    public void requeryReflectsCrossMonthEditAndDeletion() {
        long id = repository.insertEntry(entry(TransactionType.EXPENSE, 1850, "food", "2026-06-18"));
        LedgerFilter juneFood = new LedgerFilter("2026-06", null, "food");
        LedgerFilter julyTransport = new LedgerFilter("2026-07", null, "transport");
        assertEquals(1, repository.getEntries(juneFood).size());

        assertTrue(repository.updateEntry(new LedgerEntry(id, TransactionType.EXPENSE, 2000,
                "transport", "2026-07-01", null)));
        assertTrue(repository.getEntries(juneFood).isEmpty());
        assertEquals(1, repository.getEntries(julyTransport).size());
        assertEquals(id, repository.getEntries(julyTransport).get(0).getId());
        assertEquals(0, repository.getMonthlySummary("2026-06").getExpenseCents());
        assertEquals(2000, repository.getMonthlySummary("2026-07").getExpenseCents());

        assertTrue(repository.deleteEntry(id));
        assertTrue(repository.getEntries(julyTransport).isEmpty());
        assertEquals(0, repository.getMonthlySummary("2026-07").getExpenseCents());
    }

    private static LedgerEntry entry(TransactionType type, long amount, String category, String date) {
        return new LedgerEntry(0, type, amount, category, date, null);
    }

}
