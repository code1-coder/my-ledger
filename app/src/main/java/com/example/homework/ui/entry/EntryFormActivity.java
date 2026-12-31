package com.example.homework.ui.entry;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.example.homework.R;
import com.example.homework.databinding.ActivityEntryFormBinding;
import com.example.homework.model.LedgerEntry;
import com.example.homework.model.TransactionType;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 新增与编辑共用的表单，通过 Activity Result 返回操作类型和流水 ID。 */
public class EntryFormActivity extends AppCompatActivity {

    public static final String EXTRA_ENTRY_DATE = "com.example.homework.extra.ENTRY_DATE";
    public static final String EXTRA_OPERATION = "com.example.homework.extra.OPERATION";
    public static final String EXTRA_ENTRY_ID = "com.example.homework.extra.ENTRY_ID";
    public static final String OPERATION_CREATED = "created";
    public static final String OPERATION_UPDATED = "updated";
    public static final String OPERATION_DELETED = "deleted";
    public static final String OPERATION_MISSING = "missing";
    public static final int RESULT_ENTRY_MISSING = RESULT_FIRST_USER;

    private static final String STATE_TYPE = "entry_type";
    private static final String STATE_CATEGORY = "entry_category";
    private static final String STATE_DATE = "entry_date";
    private static final String STATE_AMOUNT = "entry_amount";
    private static final String STATE_NOTE = "entry_note";
    private static final String STATE_READY = "entry_ready";
    private static final String STATE_ENTRY_ID = "entry_id";
    private static final String DATE_FORMAT = "yyyy-MM-dd";

    private ActivityEntryFormBinding binding;
    private EntryFormViewModel viewModel;
    private Dialog activeDialog;
    private final OnBackPressedCallback blockBackDuringWrite = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            // 写入已开始，等结果返回再离开页面。
        }
    };
    private TransactionType selectedType = TransactionType.EXPENSE;
    private String selectedCategory;
    private String selectedDate;
    private long editingEntryId;
    private boolean formReady;
    private boolean renderingType;
    private List<String> categoryIds = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityEntryFormBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        long requestedId = getIntent().getLongExtra(EXTRA_ENTRY_ID, 0);
        editingEntryId = savedInstanceState == null ? requestedId
                : savedInstanceState.getLong(STATE_ENTRY_ID, requestedId);
        if (getIntent().hasExtra(EXTRA_ENTRY_ID) && editingEntryId <= 0) {
            finishWithOperation(OPERATION_MISSING, editingEntryId);
            return;
        }
        viewModel = new ViewModelProvider(this).get(EntryFormViewModel.class);
        getOnBackPressedDispatcher().addCallback(this, blockBackDuringWrite);

        selectedDate = initialDate(savedInstanceState);
        formReady = editingEntryId == 0;
        if (savedInstanceState != null) {
            selectedType = TransactionType.valueOf(
                    savedInstanceState.getString(STATE_TYPE, TransactionType.EXPENSE.name()));
            selectedCategory = savedInstanceState.getString(STATE_CATEGORY);
            formReady |= savedInstanceState.getBoolean(STATE_READY);
            binding.amountInput.setText(savedInstanceState.getString(STATE_AMOUNT));
            binding.noteInput.setText(savedInstanceState.getString(STATE_NOTE));
        }

        binding.dateInput.setText(displayDate(selectedDate));
        binding.clearEntryButton.setVisibility(editingEntryId > 0 ? View.GONE : View.VISIBLE);
        binding.clearEntryButton.setOnClickListener(view -> clearForm());
        binding.dateInput.setOnClickListener(view -> showDatePicker());
        binding.entryCategoryInput.setOnItemClickListener((parent, view, position, id) ->
                selectedCategory = categoryIds.get(position));
        binding.typeToggleGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked && !renderingType) {
                selectedType = checkedId == R.id.income_type_button
                        ? TransactionType.INCOME : TransactionType.EXPENSE;
                renderCategories("other".equals(selectedCategory) ? selectedCategory : null);
            }
        });
        binding.saveEntryButton.setOnClickListener(view -> saveEntry());
        binding.deleteEntryButton.setOnClickListener(view -> confirmDelete());
        binding.entryRetryButton.setOnClickListener(view -> viewModel.load(editingEntryId));
        renderTypeSelection();
        renderCategories(selectedCategory);
        if (editingEntryId > 0) {
            binding.entryFormTitle.setText(R.string.edit_entry);
            binding.deleteEntryButton.setVisibility(View.VISIBLE);
            setFormEnabled(false);
            viewModel.load(editingEntryId);
        }
        viewModel.state().observe(this, this::renderState);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putLong(STATE_ENTRY_ID, editingEntryId);
        outState.putString(STATE_TYPE, selectedType.name());
        outState.putString(STATE_CATEGORY, selectedCategory);
        outState.putString(STATE_DATE, selectedDate);
        outState.putString(STATE_AMOUNT, binding.amountInput.getText().toString());
        outState.putString(STATE_NOTE, binding.noteInput.getText().toString());
        outState.putBoolean(STATE_READY, formReady);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        if (activeDialog != null) {
            activeDialog.dismiss();
            activeDialog = null;
        }
        binding = null;
        super.onDestroy();
    }

    private void renderTypeSelection() {
        int checkedId = selectedType == TransactionType.INCOME
                ? R.id.income_type_button : R.id.expense_type_button;
        renderingType = true;
        binding.typeToggleGroup.check(checkedId);
        renderingType = false;
    }

    private void clearForm() {
        if (editingEntryId > 0 || !formReady) {
            return;
        }
        selectedType = TransactionType.EXPENSE;
        selectedCategory = "food";
        selectedDate = today();
        binding.amountInput.setText("");
        binding.noteInput.setText("");
        binding.dateInput.setText(displayDate(selectedDate));
        binding.amountInputLayout.setError(null);
        binding.noteInputLayout.setError(null);
        binding.dateInputLayout.setError(null);
        renderTypeSelection();
        renderCategories(selectedCategory);
    }

    private void renderCategories(String preferredCategory) {
        String[] ids = selectedType == TransactionType.INCOME
                ? new String[]{"salary", "bonus", "other"}
                : new String[]{"food", "transport", "learning", "shopping", "daily", "other"};
        String[] names = selectedType == TransactionType.INCOME
                ? new String[]{getString(R.string.category_salary), getString(R.string.category_bonus),
                        getString(R.string.category_other)}
                : new String[]{getString(R.string.category_food), getString(R.string.category_transport),
                        getString(R.string.category_learning), getString(R.string.category_shopping),
                        getString(R.string.category_daily), getString(R.string.category_other)};

        categoryIds = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int index = 0; index < ids.length; index++) {
            categoryIds.add(ids[index]);
            labels.add(names[index]);
        }
        if (preferredCategory != null && !categoryIds.contains(preferredCategory)) {
            categoryIds.add(preferredCategory);
            labels.add(com.example.homework.ui.LedgerDisplay.categoryName(this, preferredCategory));
        }
        binding.entryCategoryInput.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, labels));
        int selectedIndex = categoryIds.indexOf(preferredCategory);
        if (selectedIndex < 0) {
            selectedIndex = 0;
        }
        selectedCategory = categoryIds.get(selectedIndex);
        binding.entryCategoryInput.setText(labels.get(selectedIndex), false);
    }

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();
        java.util.Date parsedDate = EntryFormValidator.parseDate(selectedDate);
        if (parsedDate != null) {
            calendar.setTime(parsedDate);
        }
        activeDialog = new DatePickerDialog(this,
                (picker, year, month, dayOfMonth) -> {
                    Calendar selected = Calendar.getInstance();
                    selected.set(year, month, dayOfMonth);
                    selectedDate = new SimpleDateFormat(DATE_FORMAT, Locale.US)
                            .format(selected.getTime());
                    binding.dateInput.setText(displayDate(selectedDate));
                    binding.dateInputLayout.setError(null);
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH));
        activeDialog.show();
    }

    private void saveEntry() {
        if (!binding.saveEntryButton.isEnabled()) {
            return;
        }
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

        String note = binding.noteInput.getText().toString();
        if (note.length() > 50) {
            binding.noteInputLayout.setError(getString(R.string.validation_note));
            return;
        }
        binding.noteInputLayout.setError(null);
        if (note.trim().isEmpty()) {
            note = null;
        }
        LedgerEntry entry = new LedgerEntry(editingEntryId, selectedType, amountCents,
                selectedCategory, selectedDate, note);
        viewModel.save(entry);
    }

    private void renderState(EntryFormViewModel.State state) {
        if (isFinishing()) {
            return;
        }
        blockBackDuringWrite.setEnabled(state.status == EntryFormViewModel.Status.SAVING
                || state.status == EntryFormViewModel.Status.DELETING);
        binding.entryFormProgress.setVisibility(state.status == EntryFormViewModel.Status.LOADING
                || blockBackDuringWrite.isEnabled() ? View.VISIBLE : View.GONE);
        binding.entryFormError.setVisibility(View.GONE);
        binding.entryRetryButton.setVisibility(View.GONE);
        switch (state.status) {
            case LOADING:
            case SAVING:
            case DELETING:
                setFormEnabled(false);
                break;
            case READY:
                if (!formReady) {
                    populateEntry(state.entry);
                }
                setFormEnabled(true);
                break;
            case WRITE_FAILED:
                setFormEnabled(true);
                int message = OPERATION_DELETED.equals(state.operation) ? R.string.delete_error
                        : editingEntryId > 0 ? R.string.entry_update_error : R.string.entry_save_error;
                binding.entryFormError.setText(message);
                binding.entryFormError.setVisibility(View.VISIBLE);
                break;
            case LOAD_FAILED:
                setFormEnabled(false);
                binding.entryFormError.setText(R.string.entry_load_error);
                binding.entryFormError.setVisibility(View.VISIBLE);
                binding.entryRetryButton.setVisibility(View.VISIBLE);
                break;
            case FINISHED:
                finishWithOperation(state.operation, state.entryId);
                break;
            default:
                break;
        }
    }

    private void setFormEnabled(boolean enabled) {
        binding.clearEntryButton.setEnabled(enabled);
        binding.saveEntryButton.setEnabled(enabled);
        binding.deleteEntryButton.setEnabled(enabled);
        binding.typeToggleGroup.setEnabled(enabled);
        binding.amountInput.setEnabled(enabled);
        binding.dateInput.setEnabled(enabled);
        binding.noteInput.setEnabled(enabled);
        binding.entryCategoryInput.setEnabled(enabled);
    }

    private void populateEntry(LedgerEntry entry) {
        selectedType = entry.getType();
        selectedCategory = entry.getCategory();
        selectedDate = entry.getEntryDate();
        renderTypeSelection();
        renderCategories(selectedCategory);
        binding.amountInput.setText(formatAmountInput(entry.getAmountCents()));
        binding.dateInput.setText(displayDate(selectedDate));
        binding.noteInput.setText(entry.getNote());
        formReady = true;
    }

    private void confirmDelete() {
        if (editingEntryId <= 0 || !binding.deleteEntryButton.isEnabled()) {
            return;
        }
        activeDialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_delete_title)
                .setMessage(R.string.confirm_delete_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete_entry, (dialog, which) -> viewModel.delete(editingEntryId))
                .create();
        activeDialog.show();
    }

    private void finishWithOperation(String operation, long entryId) {
        Intent result = new Intent();
        result.putExtra(EXTRA_OPERATION, operation);
        result.putExtra(EXTRA_ENTRY_ID, entryId);
        boolean missing = OPERATION_MISSING.equals(operation);
        setResult(missing ? RESULT_ENTRY_MISSING : RESULT_OK, result);
        int message;
        switch (operation) {
            case OPERATION_MISSING:
                message = R.string.record_missing;
                break;
            case OPERATION_DELETED:
                message = R.string.delete_success;
                break;
            case OPERATION_UPDATED:
                message = R.string.entry_update_success;
                break;
            default:
                message = R.string.entry_save_success;
                break;
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        finish();
    }

    private static String formatAmountInput(long amountCents) {
        return String.format(Locale.US, "%d.%02d", amountCents / 100, amountCents % 100);
    }

    private static String displayDate(String date) {
        return date == null ? "" : date.replace('-', '/');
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

}
