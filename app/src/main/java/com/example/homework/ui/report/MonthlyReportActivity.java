package com.example.homework.ui.report;

import android.database.SQLException;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.homework.R;
import com.example.homework.data.local.SqliteLedgerRepository;
import com.example.homework.databinding.ActivityMonthlyReportBinding;
import com.example.homework.databinding.ItemExpenseCategoryBinding;
import com.example.homework.domain.ledger.LedgerRepository;
import com.example.homework.model.MonthlyReport;
import com.example.homework.model.MonthlySummary;
import com.example.homework.ui.LedgerDisplay;
import com.example.homework.ui.LedgerMonth;
import com.example.homework.ui.entry.EntryFormActivity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 按所选月份查询并展示收支与支出构成。 */
public class MonthlyReportActivity extends AppCompatActivity {

    public static final String EXTRA_MONTH = "com.example.homework.extra.REPORT_MONTH";

    private static final String STATE_MONTH = "report_month";
    private static final int FULL_BAR = 1000;

    private ActivityMonthlyReportBinding binding;
    private SqliteLedgerRepository repository;
    private final ExecutorService queryExecutor = Executors.newSingleThreadExecutor();
    private String selectedMonth;
    private int queryVersion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityMonthlyReportBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        repository = new SqliteLedgerRepository(getApplicationContext());

        String initialMonth = savedInstanceState == null ? getIntent().getStringExtra(EXTRA_MONTH)
                : savedInstanceState.getString(STATE_MONTH);
        selectedMonth = LedgerMonth.isValid(initialMonth) ? initialMonth : LedgerMonth.current();
        binding.reportBackButton.setOnClickListener(view -> finish());
        binding.reportPreviousMonthButton.setOnClickListener(view -> changeMonth(-1));
        binding.reportNextMonthButton.setOnClickListener(view -> changeMonth(1));
        binding.reportRetryButton.setOnClickListener(view -> loadReport());
        binding.bottomNavigation.navLedgerButton.setOnClickListener(view -> finish());
        binding.bottomNavigation.navAddButton.setOnClickListener(view ->
                startActivity(new Intent(this, EntryFormActivity.class)));
        binding.bottomNavigation.navReportButton.setOnClickListener(view -> { });
        binding.bottomNavigation.navReportButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(getColor(R.color.ledger_wash)));
        binding.reportIncomeBar.setMax(FULL_BAR);
        binding.reportExpenseBar.setMax(FULL_BAR);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_MONTH, selectedMonth);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null && repository != null) {
            loadReport();
        }
    }

    @Override
    protected void onDestroy() {
        queryVersion++;
        queryExecutor.execute(repository::close);
        queryExecutor.shutdown();
        binding = null;
        super.onDestroy();
    }

    private void changeMonth(int offset) {
        selectedMonth = LedgerMonth.shift(selectedMonth, offset);
        loadReport();
    }

    private void loadReport() {
        String month = selectedMonth;
        int version = ++queryVersion;
        binding.reportMonthLabel.setText(LedgerMonth.display(month));
        binding.reportContent.setVisibility(View.GONE);
        binding.reportRetryButton.setVisibility(View.GONE);
        binding.reportStatus.setText(R.string.report_loading);
        binding.reportStatus.setVisibility(View.VISIBLE);

        LedgerRepository source = repository;
        queryExecutor.execute(() -> {
            try {
                MonthlyReport report = source.getMonthlyReport(month);
                runOnUiThread(() -> {
                    if (version == queryVersion) {
                        renderReport(report);
                    }
                });
            } catch (SQLException | IllegalArgumentException | ArithmeticException exception) {
                runOnUiThread(() -> {
                    if (version == queryVersion) {
                        binding.reportStatus.setText(R.string.report_load_error);
                        binding.reportRetryButton.setVisibility(View.VISIBLE);
                    }
                });
            }
        });
    }

    private void renderReport(MonthlyReport report) {
        MonthlySummary summary = report.getSummary();
        long income = summary.getIncomeCents();
        long expense = summary.getExpenseCents();
        long comparisonScale = Math.max(income, expense);
        binding.reportBalanceAmount.setText(LedgerDisplay.currency(this, summary.getBalanceCents()));
        binding.reportIncomeAmount.setText(getString(R.string.ledger_income_amount,
                LedgerDisplay.currency(this, income)));
        binding.reportExpenseAmount.setText(getString(R.string.ledger_expense_amount,
                LedgerDisplay.currency(this, expense)));
        binding.reportIncomeBar.setProgress(barProgress(income, comparisonScale));
        binding.reportExpenseBar.setProgress(barProgress(expense, comparisonScale));

        binding.reportExpenseCategories.removeAllViews();
        binding.reportNoExpenses.setVisibility(expense == 0 ? View.VISIBLE : View.GONE);
        if (expense > 0) {
            for (MonthlyReport.ExpenseCategory category : report.getExpenseCategories()) {
                addCategoryRow(category, expense);
            }
        }
        binding.reportStatus.setVisibility(View.GONE);
        binding.reportContent.setVisibility(View.VISIBLE);
    }

    private void addCategoryRow(MonthlyReport.ExpenseCategory category, long totalExpense) {
        ItemExpenseCategoryBinding row = ItemExpenseCategoryBinding.inflate(
                getLayoutInflater(), binding.reportExpenseCategories, false);
        int progress = barProgress(category.getAmountCents(), totalExpense);
        String percent = BigDecimal.valueOf(progress, 1).stripTrailingZeros().toPlainString();
        row.expenseCategoryName.setText(LedgerDisplay.categoryName(this, category.getCategoryId()));
        row.expenseCategoryDetail.setText(getString(R.string.report_expense_detail,
                LedgerDisplay.currency(this, category.getAmountCents()), percent));
        row.expenseCategoryBar.setMax(FULL_BAR);
        row.expenseCategoryBar.setProgress(progress);
        binding.reportExpenseCategories.addView(row.getRoot());
    }

    private static int barProgress(long amount, long scale) {
        if (scale == 0) {
            return 0;
        }
        return BigDecimal.valueOf(amount).multiply(BigDecimal.valueOf(FULL_BAR))
                .divide(BigDecimal.valueOf(scale), 0, RoundingMode.HALF_UP).intValueExact();
    }
}
