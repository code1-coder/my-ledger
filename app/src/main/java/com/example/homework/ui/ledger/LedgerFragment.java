package com.example.homework.ui.ledger;

import android.app.Activity;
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
import com.example.homework.ui.entry.EntryFormActivity;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 记账首页 Fragment，负责当月查询、列表状态和筛选条件。 */
public class LedgerFragment extends Fragment {

    private static final String STATE_MONTH = "ledger_month";
    private static final String STATE_CATEGORY = "ledger_category";

    private FragmentLedgerBinding binding;
    private LedgerEntryAdapter adapter;
    private SqliteLedgerRepository repository;
    private ExecutorService queryExecutor;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private ActivityResultLauncher<Intent> entryFormLauncher;
    private String currentMonth;
    private String selectedCategory;
    private int queryVersion;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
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
        currentMonth = currentMonth(savedInstanceState);
        repository = new SqliteLedgerRepository(requireContext().getApplicationContext());
        queryExecutor = Executors.newSingleThreadExecutor();
        binding.monthLabel.setText(currentMonth);
        binding.ledgerList.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new LedgerEntryAdapter(this::openEditEntry);
        binding.ledgerList.setAdapter(adapter);
        selectedCategory = savedInstanceState == null
                ? null : savedInstanceState.getString(STATE_CATEGORY);
        checkCategoryChip();
        binding.categoryFilters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            selectedCategory = checkedIds.isEmpty() || checkedIds.get(0) == com.example.homework.R.id.all_category_chip
                    ? null : categoryForChip(checkedIds.get(0));
            loadEntries();
        });
        binding.previousMonthButton.setOnClickListener(view -> changeMonth(-1));
        binding.nextMonthButton.setOnClickListener(view -> changeMonth(1));
        binding.addEntryButton.setOnClickListener(view -> openAddEntry());
        loadEntries();
        return binding.getRoot();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_MONTH, currentMonth);
        outState.putString(STATE_CATEGORY, selectedCategory);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        queryVersion++;
        queryExecutor.execute(repository::close);
        queryExecutor.shutdown();
        queryExecutor = null;
        repository = null;
        adapter = null;
        binding = null;
    }

    private void loadEntries() {
        if (binding == null || queryExecutor == null || repository == null) {
            return;
        }
        String month = currentMonth;
        LedgerFilter filter = new LedgerFilter(month, null, selectedCategory);
        LedgerRepository source = repository;
        int version = ++queryVersion;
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
        if (queryExecutor == null || repository == null) {
            return;
        }
        LedgerRepository source = repository;
        FragmentLedgerBinding currentBinding = binding;
        queryExecutor.execute(() -> {
            try {
                LedgerEntry entry = source.getEntry(entryId);
                String entryMonth = entry == null ? null : entry.getEntryDate().substring(0, 7);
                mainHandler.post(() -> {
                    if (binding != currentBinding) {
                        return;
                    }
                    if (entryMonth != null && !entryMonth.equals(currentMonth)) {
                        currentMonth = entryMonth;
                        binding.monthLabel.setText(currentMonth);
                    }
                    selectedCategory = null;
                    checkCategoryChip();
                    loadEntries();
                });
            } catch (SQLException exception) {
                mainHandler.post(() -> {
                    if (binding == currentBinding) {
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
            binding.emptyState.setText(R.string.empty_ledger);
            showEmptyState();
        } else {
            binding.ledgerList.setVisibility(View.VISIBLE);
            binding.emptyState.setVisibility(View.GONE);
        }
    }

    private void applySummary(MonthlySummary summary) {
        binding.balanceAmount.setText(formatCurrency(summary.getBalanceCents()));
        binding.incomeAmount.setText(getString(R.string.ledger_income_amount,
                formatCurrency(summary.getIncomeCents())));
        binding.expenseAmount.setText(getString(R.string.ledger_expense_amount,
                formatCurrency(summary.getExpenseCents())));
    }

    private String formatCurrency(long amountCents) {
        return getString(R.string.ledger_currency_amount,
                BigDecimal.valueOf(amountCents, 2).toPlainString());
    }

    private void showEmptyState() {
        binding.ledgerList.setVisibility(View.GONE);
        binding.emptyState.setVisibility(View.VISIBLE);
    }

    private void showQueryError() {
        String unavailable = getString(R.string.ledger_amount_unavailable);
        binding.balanceAmount.setText(unavailable);
        binding.incomeAmount.setText(getString(R.string.ledger_income_amount, unavailable));
        binding.expenseAmount.setText(getString(R.string.ledger_expense_amount, unavailable));
        binding.emptyState.setText(R.string.ledger_load_error);
        showEmptyState();
    }

    private void changeMonth(int offset) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        calendar.set(Calendar.YEAR, Integer.parseInt(currentMonth.substring(0, 4)));
        calendar.set(Calendar.MONTH, Integer.parseInt(currentMonth.substring(5, 7)) - 1);
        calendar.add(Calendar.MONTH, offset);
        currentMonth = new SimpleDateFormat("yyyy-MM", Locale.US).format(calendar.getTime());
        binding.monthLabel.setText(currentMonth);
        loadEntries();
    }

    private void openAddEntry() {
        Intent intent = new Intent(requireContext(), EntryFormActivity.class);
        intent.putExtra(EntryFormActivity.EXTRA_ENTRY_DATE, today());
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

    private static String currentMonth(Bundle savedInstanceState) {
        if (savedInstanceState != null && savedInstanceState.getString(STATE_MONTH) != null) {
            return savedInstanceState.getString(STATE_MONTH);
        }
        return new SimpleDateFormat("yyyy-MM", Locale.US).format(Calendar.getInstance().getTime());
    }

    private static String categoryForChip(int chipId) {
        if (chipId == com.example.homework.R.id.food_category_chip) {
            return "food";
        }
        if (chipId == com.example.homework.R.id.transport_category_chip) {
            return "transport";
        }
        if (chipId == com.example.homework.R.id.learning_category_chip) {
            return "learning";
        }
        return null;
    }

    private void checkCategoryChip() {
        if (binding == null) {
            return;
        }
        if ("food".equals(selectedCategory)) {
            binding.categoryFilters.check(com.example.homework.R.id.food_category_chip);
        } else if ("transport".equals(selectedCategory)) {
            binding.categoryFilters.check(com.example.homework.R.id.transport_category_chip);
        } else if ("learning".equals(selectedCategory)) {
            binding.categoryFilters.check(com.example.homework.R.id.learning_category_chip);
        } else {
            binding.categoryFilters.check(com.example.homework.R.id.all_category_chip);
        }
    }
}
