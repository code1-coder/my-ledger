package com.example.homework.ui.ledger;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.homework.data.local.SqliteLedgerRepository;
import com.example.homework.databinding.FragmentLedgerBinding;
import com.example.homework.domain.ledger.LedgerFilter;
import com.example.homework.model.LedgerEntry;
import com.example.homework.ui.entry.EntryFormActivity;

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
    private ActivityResultLauncher<Intent> addEntryLauncher;
    private String currentMonth;
    private String selectedCategory;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addEntryLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() == android.app.Activity.RESULT_OK
                            && result.getData() != null
                            && EntryFormActivity.OPERATION_CREATED.equals(result.getData()
                                    .getStringExtra(EntryFormActivity.EXTRA_OPERATION))) {
                        long entryId = result.getData().getLongExtra(
                                EntryFormActivity.EXTRA_ENTRY_ID, 0);
                        refreshAfterCreate(entryId);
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
        adapter = new LedgerEntryAdapter(entryId -> {
            // 阶段 6 接入编辑页前，列表行只保留稳定 ID 的页面回调。
        });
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
        if (queryExecutor != null) {
            queryExecutor.shutdownNow();
            queryExecutor = null;
        }
        if (repository != null) {
            repository.close();
            repository = null;
        }
        adapter = null;
        binding = null;
    }

    private void loadEntries() {
        if (binding == null || queryExecutor == null || repository == null) {
            return;
        }
        final String month = currentMonth;
        final String category = selectedCategory;
        queryExecutor.execute(() -> {
            try {
                List<LedgerEntry> entries = repository.getEntries(new LedgerFilter(month, null, category));
                mainHandler.post(() -> applyEntries(entries));
            } catch (RuntimeException exception) {
                mainHandler.post(() -> showQueryError());
            }
        });
    }

    private void refreshAfterCreate(long entryId) {
        if (queryExecutor == null || repository == null) {
            return;
        }
        queryExecutor.execute(() -> {
            try {
                LedgerEntry entry = repository.getEntry(entryId);
                String entryMonth = entry == null ? null : entry.getEntryDate().substring(0, 7);
                mainHandler.post(() -> {
                    if (binding == null) {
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
            } catch (RuntimeException exception) {
                mainHandler.post(this::showQueryError);
            }
        });
    }

    private void applyEntries(List<LedgerEntry> entries) {
        if (binding == null || adapter == null) {
            return;
        }
        adapter.submitList(entries);
        if (entries.isEmpty()) {
            showEmptyState();
        } else {
            binding.ledgerList.setVisibility(View.VISIBLE);
            binding.emptyState.setVisibility(View.GONE);
        }
    }

    private void showEmptyState() {
        binding.ledgerList.setVisibility(View.GONE);
        binding.emptyState.setVisibility(View.VISIBLE);
    }

    private void showQueryError() {
        if (getContext() != null) {
            Toast.makeText(requireContext(), getString(com.example.homework.R.string.ledger_load_error),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void changeMonth(int offset) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.YEAR, Integer.parseInt(currentMonth.substring(0, 4)));
        calendar.set(Calendar.MONTH, Integer.parseInt(currentMonth.substring(5, 7)) - 1);
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        calendar.add(Calendar.MONTH, offset);
        currentMonth = new SimpleDateFormat("yyyy-MM", Locale.US).format(calendar.getTime());
        binding.monthLabel.setText(currentMonth);
        loadEntries();
    }

    private void openAddEntry() {
        Intent intent = new Intent(requireContext(), EntryFormActivity.class);
        intent.putExtra(EntryFormActivity.EXTRA_ENTRY_DATE, today());
        addEntryLauncher.launch(intent);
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
