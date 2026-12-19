package com.example.homework.ui.ledger;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.database.SQLException;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.homework.R;
import com.example.homework.data.local.SqliteLedgerRepository;
import com.example.homework.databinding.FragmentLedgerBinding;
import com.example.homework.domain.ledger.LedgerFilter;
import com.example.homework.domain.ledger.LedgerRepository;
import com.example.homework.model.LedgerEntry;
import com.example.homework.model.MonthlySummary;
import com.example.homework.ui.LedgerDisplay;
import com.example.homework.ui.LedgerMonth;
import com.example.homework.ui.entry.EntryFormActivity;
import com.example.homework.ui.report.MonthlyReportActivity;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 记账首页 Fragment，负责当月查询、列表状态和筛选条件。 */
public class LedgerFragment extends Fragment {

    private static final String STATE_MONTH = "ledger_month";
    private static final String STATE_DATE = "ledger_date";
    private static final String STATE_CATEGORY = "ledger_category";
    private static final String STATE_CREATED_ENTRY_ID = "ledger_created_entry_id";

    private FragmentLedgerBinding binding;
    private LedgerEntryAdapter adapter;
    private SqliteLedgerRepository repository;
    private ExecutorService queryExecutor;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private ActivityResultLauncher<Intent> entryFormLauncher;
    private DatePickerDialog datePickerDialog;
    private String currentMonth;
    private String selectedDate;
    private String selectedCategory;
    private long pendingCreatedEntryId;
    private int queryVersion;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        currentMonth = LedgerMonth.current();
        if (savedInstanceState != null) {
            currentMonth = savedInstanceState.getString(STATE_MONTH, currentMonth);
            selectedDate = savedInstanceState.getString(STATE_DATE);
            selectedCategory = savedInstanceState.getString(STATE_CATEGORY);
            pendingCreatedEntryId = savedInstanceState.getLong(STATE_CREATED_ENTRY_ID);
        }
        entryFormLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    Intent data = result.getData();
                    if (data == null) {
                        return;
                    }
                    String operation = data.getStringExtra(EntryFormActivity.EXTRA_OPERATION);
                    if (result.getResultCode() == Activity.RESULT_OK) {
                        if (EntryFormActivity.OPERATION_CREATED.equals(operation)) {
                            refreshAfterCreate(data.getLongExtra(EntryFormActivity.EXTRA_ENTRY_ID, 0));
                        } else if (EntryFormActivity.OPERATION_UPDATED.equals(operation)
                                || EntryFormActivity.OPERATION_DELETED.equals(operation)) {
                            loadEntries();
                        }
                    } else if (result.getResultCode() == EntryFormActivity.RESULT_ENTRY_MISSING
                            && EntryFormActivity.OPERATION_MISSING.equals(operation)) {
                        loadEntries();
                    }
                });
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentLedgerBinding.inflate(inflater, container, false);
        repository = new SqliteLedgerRepository(requireContext().getApplicationContext());
        queryExecutor = Executors.newSingleThreadExecutor();
        renderDateFilter();
        binding.ledgerList.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new LedgerEntryAdapter(this::openEditEntry);
        binding.ledgerList.setAdapter(adapter);
        binding.previousMonthButton.setOnClickListener(view -> changeMonth(-1));
        binding.nextMonthButton.setOnClickListener(view -> changeMonth(1));
        binding.dateFilterButton.setOnClickListener(view -> showDatePicker());
        binding.clearDateFilterButton.setOnClickListener(view -> {
            selectedDate = null;
            renderDateFilter();
            loadEntries();
        });
        binding.addEntryButton.setOnClickListener(view -> openAddEntry());
        binding.ledgerRetryButton.setOnClickListener(view -> reloadCurrentView());
        binding.openReportButton.setOnClickListener(view -> startActivity(
                new Intent(requireContext(), MonthlyReportActivity.class)
                        .putExtra(MonthlyReportActivity.EXTRA_MONTH, currentMonth)));
        return binding.getRoot();
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        // 视图恢复检查状态后，再根据保存的类别 ID 初始化筛选。
        checkCategoryChip();
        binding.categoryFilters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            String category = checkedIds.isEmpty() ? null
                    : (String) group.findViewById(checkedIds.get(0)).getTag();
            if (!Objects.equals(selectedCategory, category)) {
                selectedCategory = category;
                loadEntries();
            }
        });
        reloadCurrentView();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_MONTH, currentMonth);
        outState.putString(STATE_DATE, selectedDate);
        outState.putString(STATE_CATEGORY, selectedCategory);
        outState.putLong(STATE_CREATED_ENTRY_ID, pendingCreatedEntryId);
    }

    @Override
    public void onDestroyView() {
        queryVersion++;
        binding.ledgerList.setAdapter(null);
        if (datePickerDialog != null) {
            datePickerDialog.dismiss();
            datePickerDialog = null;
        }
        queryExecutor.execute(repository::close);
        queryExecutor.shutdown();
        queryExecutor = null;
        repository = null;
        adapter = null;
        binding = null;
        super.onDestroyView();
    }

    private void reloadCurrentView() {
        if (pendingCreatedEntryId > 0) {
            refreshAfterCreate(pendingCreatedEntryId);
        } else {
            loadEntries();
        }
    }

    private void loadEntries() {
        pendingCreatedEntryId = 0;
        if (binding == null || queryExecutor == null || repository == null) {
            return;
        }
        String month = currentMonth;
        LedgerFilter filter = new LedgerFilter(month, selectedDate, selectedCategory);
        LedgerRepository source = repository;
        int version = ++queryVersion;
        showQueryStatus(R.string.ledger_loading, false);
        showUnavailableAmounts();
        queryExecutor.execute(() -> {
            try {
                List<LedgerEntry> entries = source.getEntries(filter);
                MonthlySummary summary = source.getMonthlySummary(month);
                mainHandler.post(() -> {
                    if (version == queryVersion) {
                        applyEntries(entries);
                        applySummary(summary);
                    }
                });
            } catch (SQLException | IllegalArgumentException exception) {
                mainHandler.post(() -> {
                    if (version == queryVersion) {
                        showQueryError();
                    }
                });
            }
        });
    }

    private void refreshAfterCreate(long entryId) {
        pendingCreatedEntryId = entryId;
        if (queryExecutor == null || repository == null) {
            return;
        }
        LedgerRepository source = repository;
        int version = ++queryVersion;
        showQueryStatus(R.string.ledger_loading, false);
        showUnavailableAmounts();
        queryExecutor.execute(() -> {
            try {
                LedgerEntry entry = source.getEntry(entryId);
                mainHandler.post(() -> {
                    if (version != queryVersion) {
                        return;
                    }
                    if (entry != null) {
                        String entryDate = entry.getEntryDate();
                        currentMonth = entryDate.substring(0, 7);
                        if (!entryDate.equals(selectedDate)) {
                            selectedDate = null;
                        }
                        renderDateFilter();
                        selectedCategory = null;
                        checkCategoryChip();
                    }
                    loadEntries();
                });
            } catch (SQLException exception) {
                mainHandler.post(() -> {
                    if (version == queryVersion) {
                        showQueryError();
                    }
                });
            }
        });
    }

    private void applyEntries(List<LedgerEntry> entries) {
        if (binding == null || adapter == null) {
            return;
        }
        adapter.submitList(entries);
        if (entries.isEmpty()) {
            showQueryStatus(selectedDate == null && selectedCategory == null
                    ? R.string.empty_ledger : R.string.empty_filtered_ledger, false);
        } else {
            binding.ledgerList.setVisibility(View.VISIBLE);
            binding.ledgerStatusPanel.setVisibility(View.GONE);
        }
    }

    private void applySummary(MonthlySummary summary) {
        binding.balanceAmount.setText(LedgerDisplay.currency(requireContext(), summary.getBalanceCents()));
        binding.incomeAmount.setText(getString(R.string.ledger_income_amount,
                LedgerDisplay.currency(requireContext(), summary.getIncomeCents())));
        binding.expenseAmount.setText(getString(R.string.ledger_expense_amount,
                LedgerDisplay.currency(requireContext(), summary.getExpenseCents())));
    }

    private void showQueryStatus(int message, boolean canRetry) {
        binding.ledgerList.setVisibility(View.GONE);
        binding.emptyState.setText(message);
        binding.ledgerRetryButton.setVisibility(canRetry ? View.VISIBLE : View.GONE);
        binding.ledgerStatusPanel.setVisibility(View.VISIBLE);
    }

    private void showQueryError() {
        showUnavailableAmounts();
        showQueryStatus(R.string.ledger_load_error, true);
    }

    private void showUnavailableAmounts() {
        binding.balanceAmount.setText(R.string.ledger_amount_unavailable);
        binding.incomeAmount.setText(R.string.ledger_income_unavailable);
        binding.expenseAmount.setText(R.string.ledger_expense_unavailable);
    }

    private void changeMonth(int offset) {
        currentMonth = LedgerMonth.shift(currentMonth, offset);
        selectedDate = null;
        renderDateFilter();
        loadEntries();
    }

    private void showDatePicker() {
        String initialDate = selectedDate;
        if (initialDate == null) {
            String today = today();
            initialDate = today.startsWith(currentMonth) ? today : currentMonth + "-01";
        }
        datePickerDialog = new DatePickerDialog(requireContext(), (picker, year, month, day) -> {
            selectedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day);
            currentMonth = selectedDate.substring(0, 7);
            renderDateFilter();
            loadEntries();
        }, Integer.parseInt(initialDate.substring(0, 4)),
                Integer.parseInt(initialDate.substring(5, 7)) - 1,
                Integer.parseInt(initialDate.substring(8, 10)));
        datePickerDialog.show();
    }

    private void renderDateFilter() {
        binding.monthLabel.setText(currentMonth);
        binding.dateFilterButton.setText(selectedDate == null
                ? getString(R.string.ledger_date_filter_all)
                : getString(R.string.ledger_date_filter_selected, selectedDate));
        binding.clearDateFilterButton.setVisibility(selectedDate == null ? View.GONE : View.VISIBLE);
    }

    private void openAddEntry() {
        Intent intent = new Intent(requireContext(), EntryFormActivity.class);
        intent.putExtra(EntryFormActivity.EXTRA_ENTRY_DATE, selectedDate == null ? today() : selectedDate);
        entryFormLauncher.launch(intent);
    }

    private void openEditEntry(long entryId) {
        Intent intent = new Intent(requireContext(), EntryFormActivity.class);
        intent.putExtra(EntryFormActivity.EXTRA_ENTRY_ID, entryId);
        entryFormLauncher.launch(intent);
    }

    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(Calendar.getInstance().getTime());
    }

    private void checkCategoryChip() {
        for (int index = 0; index < binding.categoryFilters.getChildCount(); index++) {
            View chip = binding.categoryFilters.getChildAt(index);
            if (Objects.equals(chip.getTag(), selectedCategory)) {
                binding.categoryFilters.check(chip.getId());
                return;
            }
        }
    }
}
