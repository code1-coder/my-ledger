package com.example.homework.ui.entry;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.homework.R;
import com.example.homework.data.local.SqliteLedgerRepository;
import com.example.homework.databinding.ActivityEntryFormBinding;
import com.example.homework.model.LedgerEntry;
import com.example.homework.model.TransactionType;
import com.google.android.material.chip.Chip;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 新增流水表单，通过仓库持久化成功后以 Activity Result 返回记录 ID。 */
public class EntryFormActivity extends AppCompatActivity {

    public static final String EXTRA_ENTRY_DATE = "com.example.homework.extra.ENTRY_DATE";
    public static final String EXTRA_OPERATION = "com.example.homework.extra.OPERATION";
    public static final String EXTRA_ENTRY_ID = "com.example.homework.extra.ENTRY_ID";
    public static final String OPERATION_CREATED = "created";

    private static final String STATE_TYPE = "entry_type";
    private static final String STATE_CATEGORY = "entry_category";
    private static final String STATE_DATE = "entry_date";
    private static final String DATE_FORMAT = "yyyy-MM-dd";

    private ActivityEntryFormBinding binding;
    private SqliteLedgerRepository repository;
    private final ExecutorService saveExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private TransactionType selectedType = TransactionType.EXPENSE;
    private String selectedCategory;
    private String selectedDate;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityEntryFormBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        repository = new SqliteLedgerRepository(getApplicationContext());

        selectedDate = initialDate(savedInstanceState);
        if (savedInstanceState != null) {
            selectedType = TransactionType.valueOf(
                    savedInstanceState.getString(STATE_TYPE, TransactionType.EXPENSE.name()));
            selectedCategory = savedInstanceState.getString(STATE_CATEGORY);
        }

        binding.dateInput.setText(selectedDate);
        binding.dateInput.setOnClickListener(view -> showDatePicker());
        binding.typeToggleGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                selectedType = checkedId == R.id.income_type_button
                        ? TransactionType.INCOME : TransactionType.EXPENSE;
                renderCategories(selectedCategory);
            }
        });
        binding.saveEntryButton.setOnClickListener(view -> saveEntry());
        renderTypeSelection();
        renderCategories(selectedCategory);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putString(STATE_TYPE, selectedType.name());
        outState.putString(STATE_CATEGORY, selectedCategory);
        outState.putString(STATE_DATE, selectedDate);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        saveExecutor.shutdownNow();
        super.onDestroy();
    }

    private void renderTypeSelection() {
        int checkedId = selectedType == TransactionType.INCOME
                ? R.id.income_type_button : R.id.expense_type_button;
        if (binding.typeToggleGroup.getCheckedButtonId() != checkedId) {
            binding.typeToggleGroup.check(checkedId);
        }
    }

    private void renderCategories(String preferredCategory) {
        binding.entryCategoryGroup.setOnCheckedStateChangeListener(null);
        binding.entryCategoryGroup.removeAllViews();
        String[] categoryIds = selectedType == TransactionType.INCOME
                ? new String[]{"salary", "bonus", "other"}
                : new String[]{"food", "transport", "learning", "shopping", "daily", "other"};
        String[] categoryNames = selectedType == TransactionType.INCOME
                ? new String[]{getString(R.string.category_salary), getString(R.string.category_bonus),
                        getString(R.string.category_other)}
                : new String[]{getString(R.string.category_food), getString(R.string.category_transport),
                        getString(R.string.category_learning), getString(R.string.category_shopping),
                        getString(R.string.category_daily), getString(R.string.category_other)};

        String categoryToCheck = contains(categoryIds, preferredCategory)
                ? preferredCategory : categoryIds[0];
        selectedCategory = categoryToCheck;
        int checkedViewId = View.NO_ID;
        for (int index = 0; index < categoryIds.length; index++) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setText(categoryNames[index]);
            chip.setCheckable(true);
            chip.setMinHeight((int) (48 * getResources().getDisplayMetrics().density + 0.5f));
            chip.setTag(categoryIds[index]);
            binding.entryCategoryGroup.addView(chip);
            if (categoryIds[index].equals(categoryToCheck)) {
                checkedViewId = chip.getId();
            }
        }
        binding.entryCategoryGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                View checkedView = group.findViewById(checkedIds.get(0));
                Object category = checkedView == null ? null : checkedView.getTag();
                selectedCategory = category instanceof String ? (String) category : null;
            }
        });
        binding.entryCategoryGroup.check(checkedViewId);
    }

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();
        java.util.Date parsedDate = EntryFormValidator.parseDate(selectedDate);
        if (parsedDate != null) {
            calendar.setTime(parsedDate);
        }
        DatePickerDialog dialog = new DatePickerDialog(this,
                (picker, year, month, dayOfMonth) -> {
                    Calendar selected = Calendar.getInstance();
                    selected.set(year, month, dayOfMonth);
                    selectedDate = new SimpleDateFormat(DATE_FORMAT, Locale.US)
                            .format(selected.getTime());
                    binding.dateInput.setText(selectedDate);
                    binding.dateInputLayout.setError(null);
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH));
        dialog.show();
    }

    private void saveEntry() {
        String amountText = binding.amountInput.getText() == null
                ? "" : binding.amountInput.getText().toString().trim();
        Long amountCents = EntryFormValidator.parseAmount(amountText);
        if (amountCents == null) {
            binding.amountInputLayout.setError(getString(R.string.validation_amount));
            binding.amountInput.requestFocus();
            return;
        }
        binding.amountInputLayout.setError(null);

        if (selectedCategory == null) {
            Toast.makeText(this, R.string.validation_category, Toast.LENGTH_SHORT).show();
            return;
        }
        if (EntryFormValidator.parseDate(selectedDate) == null) {
            binding.dateInputLayout.setError(getString(R.string.validation_date));
            return;
        }
        binding.dateInputLayout.setError(null);

        String note = binding.noteInput.getText() == null
                ? null : binding.noteInput.getText().toString().trim();
        if (note != null && note.isEmpty()) {
            note = null;
        }
        LedgerEntry entry = new LedgerEntry(0, selectedType, amountCents,
                selectedCategory, selectedDate, note);
        binding.saveEntryButton.setEnabled(false);
        saveExecutor.execute(() -> {
            try {
                long entryId = repository.insertEntry(entry);
                mainHandler.post(() -> completeSave(entryId));
            } catch (IllegalArgumentException | android.database.SQLException exception) {
                mainHandler.post(this::showSaveError);
            } finally {
                if (isFinishing() || isDestroyed()) {
                    repository.close();
                    repository = null;
                }
            }
        });
    }

    private void completeSave(long entryId) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        Intent result = new Intent();
        result.putExtra(EXTRA_OPERATION, OPERATION_CREATED);
        result.putExtra(EXTRA_ENTRY_ID, entryId);
        setResult(RESULT_OK, result);
        Toast.makeText(this, R.string.entry_save_success, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void showSaveError() {
        if (isFinishing() || isDestroyed() || binding == null) {
            return;
        }
        binding.saveEntryButton.setEnabled(true);
        Toast.makeText(this, R.string.entry_save_error, Toast.LENGTH_SHORT).show();
    }

    @Nullable
    private String initialDate(@Nullable Bundle savedInstanceState) {
        if (savedInstanceState != null) {
            return savedInstanceState.getString(STATE_DATE, today());
        }
        String requestedDate = getIntent().getStringExtra(EXTRA_ENTRY_DATE);
        return EntryFormValidator.parseDate(requestedDate) == null ? today() : requestedDate;
    }

    private String today() {
        return new SimpleDateFormat(DATE_FORMAT, Locale.US).format(Calendar.getInstance().getTime());
    }

    private static boolean contains(String[] values, String target) {
        if (target == null) {
            return false;
        }
        for (String value : values) {
            if (value.equals(target)) {
                return true;
            }
        }
        return false;
    }
}
