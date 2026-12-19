package com.example.homework.ui.ledger;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.homework.databinding.ItemLedgerEntryBinding;
import com.example.homework.model.LedgerEntry;
import com.example.homework.model.TransactionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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
        holder.binding.dateLabel.setText(entry.getEntryDate());
        holder.binding.categoryLabel.setText(categoryName(
                entry.getCategory(), holder.binding.getRoot().getContext()));
        holder.binding.noteLabel.setText(entry.getNote() == null || entry.getNote().trim().isEmpty()
                ? "" : entry.getNote());
        holder.binding.amountLabel.setText(formatAmount(entry));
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

    private static String categoryName(String categoryId, android.content.Context context) {
        switch (categoryId) {
            case "food":
                return context.getString(com.example.homework.R.string.category_food);
            case "transport":
                return context.getString(com.example.homework.R.string.category_transport);
            case "learning":
                return context.getString(com.example.homework.R.string.category_learning);
            case "shopping":
                return context.getString(com.example.homework.R.string.category_shopping);
            case "daily":
                return context.getString(com.example.homework.R.string.category_daily);
            case "salary":
                return context.getString(com.example.homework.R.string.category_salary);
            case "bonus":
                return context.getString(com.example.homework.R.string.category_bonus);
            case "other":
                return context.getString(com.example.homework.R.string.category_other);
            default:
                return categoryId;
        }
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
