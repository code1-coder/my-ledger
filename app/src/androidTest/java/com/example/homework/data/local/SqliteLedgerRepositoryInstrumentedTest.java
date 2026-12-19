package com.example.homework.data.local;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.homework.domain.ledger.LedgerFilter;
import com.example.homework.model.LedgerEntry;
import com.example.homework.model.MonthlyReport;
import com.example.homework.model.MonthlySummary;
import com.example.homework.model.TransactionType;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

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

    @Test
    public void combinesOptionalFiltersWithinLeapMonthAndKeepsFullMonthTotals() {
        long firstDay = repository.insertEntry(
                entry(TransactionType.EXPENSE, 100, "food", "2024-02-01"));
        long leapDayFood = repository.insertEntry(
                entry(TransactionType.EXPENSE, 200, "food", "2024-02-29"));
        long leapDayIncome = repository.insertEntry(
                entry(TransactionType.INCOME, 800, "bonus", "2024-02-29"));
        repository.insertEntry(entry(TransactionType.EXPENSE, 400, "food", "2024-03-01"));

        assertEquals(Arrays.asList(leapDayIncome, leapDayFood, firstDay),
                idsFor(new LedgerFilter("2024-02", null, null)));
        assertEquals(Arrays.asList(leapDayIncome, leapDayFood),
                idsFor(new LedgerFilter("2024-02", "2024-02-29", null)));
        assertEquals(Collections.singletonList(leapDayFood),
                idsFor(new LedgerFilter("2024-02", "2024-02-29", "food")));
        assertEquals(Arrays.asList(leapDayFood, firstDay),
                idsFor(new LedgerFilter("2024-02", null, "food")));
        assertTrue(idsFor(new LedgerFilter("2024-02", "2024-02-01", "bonus")).isEmpty());
        assertTrue(idsFor(new LedgerFilter("2024-02", "2024-03-01", "food")).isEmpty());

        MonthlySummary summary = repository.getMonthlySummary("2024-02");
        assertEquals(800, summary.getIncomeCents());
        assertEquals(300, summary.getExpenseCents());
        assertEquals(500, summary.getBalanceCents());
    }

    private List<Long> idsFor(LedgerFilter filter) {
        return repository.getEntries(filter).stream()
                .map(LedgerEntry::getId)
                .collect(Collectors.toList());
    }

    @Test
    public void reportGroupsExpensesAndRecalculatesAfterDeletion() {
        repository.insertEntry(entry(TransactionType.INCOME, 200000, "salary", "2026-06-01"));
        repository.insertEntry(entry(TransactionType.INCOME, 30000, "other", "2026-06-02"));
        long lunchId = repository.insertEntry(entry(TransactionType.EXPENSE, 1850, "food", "2026-06-18"));
        repository.insertEntry(entry(TransactionType.EXPENSE, 4500, "food", "2026-06-30"));
        repository.insertEntry(entry(TransactionType.EXPENSE, 1975, "transport", "2026-06-18"));
        repository.insertEntry(entry(TransactionType.EXPENSE, 1975, "other", "2026-06-20"));
        repository.insertEntry(entry(TransactionType.EXPENSE, 525, "transport", "2026-07-01"));

        MonthlyReport report = repository.getMonthlyReport("2026-06");
        assertReportTotals(report, 230000, 10300, 219700);
        List<MonthlyReport.ExpenseCategory> categories = report.getExpenseCategories();
        assertEquals(3, categories.size());
        assertEquals("food", categories.get(0).getCategoryId());
        assertEquals(6350, categories.get(0).getAmountCents());
        assertEquals("other", categories.get(1).getCategoryId());
        assertEquals(1975, categories.get(1).getAmountCents());
        assertEquals("transport", categories.get(2).getCategoryId());

        assertTrue(repository.deleteEntry(lunchId));
        MonthlyReport refreshed = repository.getMonthlyReport("2026-06");
        assertReportTotals(refreshed, 230000, 8450, 221550);
        assertEquals(4500, refreshed.getExpenseCategories().get(0).getAmountCents());
        assertEquals(repository.getMonthlySummary("2026-06").getBalanceCents(),
                refreshed.getSummary().getBalanceCents());
    }

    @Test
    public void reportHandlesIncomeOnlyExpenseOnlyAndEmptyMonths() {
        repository.insertEntry(entry(TransactionType.INCOME, 7500, "bonus", "2025-12-31"));
        repository.insertEntry(entry(TransactionType.EXPENSE, 1250, "food", "2026-01-01"));

        MonthlyReport incomeOnly = repository.getMonthlyReport("2025-12");
        assertReportTotals(incomeOnly, 7500, 0, 7500);
        assertTrue(incomeOnly.getExpenseCategories().isEmpty());

        MonthlyReport expenseOnly = repository.getMonthlyReport("2026-01");
        assertReportTotals(expenseOnly, 0, 1250, -1250);
        assertEquals("food", expenseOnly.getExpenseCategories().get(0).getCategoryId());

        MonthlyReport empty = repository.getMonthlyReport("2026-02");
        assertReportTotals(empty, 0, 0, 0);
        assertTrue(empty.getExpenseCategories().isEmpty());
    }

    private static void assertReportTotals(MonthlyReport report, long income, long expense, long balance) {
        assertEquals(income, report.getSummary().getIncomeCents());
        assertEquals(expense, report.getSummary().getExpenseCents());
        assertEquals(balance, report.getSummary().getBalanceCents());
        long categoryTotal = report.getExpenseCategories().stream()
                .mapToLong(MonthlyReport.ExpenseCategory::getAmountCents)
                .sum();
        assertEquals(expense, categoryTotal);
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
