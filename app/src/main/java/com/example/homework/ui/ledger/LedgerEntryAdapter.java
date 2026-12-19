package com.example.homework.ui.ledger;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.homework.databinding.ItemLedgerEntryBinding;
import com.example.homework.R;
import com.example.homework.model.LedgerEntry;
import com.example.homework.model.TransactionType;
import com.example.homework.ui.LedgerDisplay;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.text.SimpleDateFormat;
import java.util.Date;

/** 流水列表适配器，只负责绑定记录并将稳定 ID 的点击事件交给页面。 */
public class LedgerEntryAdapter
        extends RecyclerView.Adapter<LedgerEntryAdapter.EntryViewHolder> {

    public interface OnEntryClickListener {
        void onEntryClick(long entryId);
    }

    private final OnEntryClickListener clickListener;
    private List<LedgerEntry> entries = new ArrayList<>();

    public LedgerEntryAdapter(OnEntryClickListener clickListener) {
        this.clickListener = clickListener;
        setHasStableIds(true);
    }

    /** 在主线程提交查询结果，让 DiffUtil 根据稳定 ID 更新可见行。 */
    public void submitList(List<LedgerEntry> newEntries) {
        List<LedgerEntry> replacement = newEntries == null
                ? new ArrayList<LedgerEntry>() : new ArrayList<>(newEntries);
        List<LedgerEntry> oldEntries = entries;
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new EntryDiffCallback(oldEntries, replacement));
        entries = replacement;
        diffResult.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public EntryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemLedgerEntryBinding rowBinding = ItemLedgerEntryBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new EntryViewHolder(rowBinding);
    }

    @Override
    public void onBindViewHolder(@NonNull EntryViewHolder holder, int position) {
        LedgerEntry entry = entries.get(position);
        boolean firstEntryForDate = position == 0 || !entry.getEntryDate().equals(
                entries.get(position - 1).getEntryDate());
        holder.binding.dateLabel.setVisibility(firstEntryForDate ? android.view.View.VISIBLE
                : android.view.View.GONE);
        if (firstEntryForDate) {
            holder.binding.dateLabel.setText(holder.binding.getRoot().getContext().getString(
                    R.string.ledger_date_group, formatDate(entry.getEntryDate()),
                    countEntriesForDate(position, entry.getEntryDate())));
        }
        holder.binding.categoryLabel.setText(LedgerDisplay.categoryName(
                holder.binding.getRoot().getContext(), entry.getCategory()));
        holder.binding.noteLabel.setText(entry.getNote() == null || entry.getNote().trim().isEmpty()
                ? "" : entry.getNote());
        holder.binding.amountLabel.setText(formatAmount(entry));
        holder.binding.amountLabel.setTextColor(holder.binding.getRoot().getContext().getColor(
                entry.getType() == TransactionType.INCOME
                        ? R.color.ledger_income : R.color.ledger_expense));
        holder.binding.getRoot().setOnClickListener(view -> clickListener.onEntryClick(entry.getId()));
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    @Override
    public long getItemId(int position) {
        return entries.get(position).getId();
    }

    private static String formatAmount(LedgerEntry entry) {
        long yuan = entry.getAmountCents() / 100;
        long cents = entry.getAmountCents() % 100;
        String sign = entry.getType() == TransactionType.INCOME ? "+" : "-";
        return String.format(Locale.US, "%s¥%d.%02d", sign, yuan, cents);
    }

    private static String formatDate(String entryDate) {
        try {
            Date date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(entryDate);
            return new SimpleDateFormat("M月d日", Locale.CHINA).format(date);
        } catch (java.text.ParseException exception) {
            return entryDate;
        }
    }

    private int countEntriesForDate(int start, String date) {
        int count = 0;
        for (int index = start; index < entries.size()
                && date.equals(entries.get(index).getEntryDate()); index++) {
            count++;
        }
        return count;
    }

    public static final class EntryViewHolder extends RecyclerView.ViewHolder {

        private final ItemLedgerEntryBinding binding;

        EntryViewHolder(ItemLedgerEntryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

    }

    private static final class EntryDiffCallback extends DiffUtil.Callback {
        private final List<LedgerEntry> oldEntries;
        private final List<LedgerEntry> newEntries;

        private EntryDiffCallback(List<LedgerEntry> oldEntries, List<LedgerEntry> newEntries) {
            this.oldEntries = oldEntries;
            this.newEntries = newEntries;
        }

        @Override
        public int getOldListSize() {
            return oldEntries.size();
        }

        @Override
        public int getNewListSize() {
            return newEntries.size();
        }

        @Override
        public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
            return oldEntries.get(oldItemPosition).getId() == newEntries.get(newItemPosition).getId();
        }

        @Override
        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
            LedgerEntry oldEntry = oldEntries.get(oldItemPosition);
            LedgerEntry newEntry = newEntries.get(newItemPosition);
            return oldEntry.getType() == newEntry.getType()
                    && oldEntry.getAmountCents() == newEntry.getAmountCents()
                    && same(oldEntry.getCategory(), newEntry.getCategory())
                    && same(oldEntry.getEntryDate(), newEntry.getEntryDate())
                    && same(oldEntry.getNote(), newEntry.getNote());
        }

        private static boolean same(String first, String second) {
            return first == null ? second == null : first.equals(second);
        }
    }
}
