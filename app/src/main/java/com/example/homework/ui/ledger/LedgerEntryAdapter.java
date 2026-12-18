package com.example.homework.ui.ledger;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.homework.databinding.ItemLedgerEntryBinding;
import com.example.homework.model.LedgerEntry;

import java.util.Collections;
import java.util.List;

/** 流水列表适配器，数据由首页查询后传入，后续 CRUD 在此接入行绑定与列表更新。 */
public class LedgerEntryAdapter
        extends RecyclerView.Adapter<LedgerEntryAdapter.EntryViewHolder> {

    private List<LedgerEntry> entries = Collections.emptyList();

    @NonNull
    @Override
    public EntryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemLedgerEntryBinding rowBinding = ItemLedgerEntryBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new EntryViewHolder(rowBinding);
    }

    @Override
    public void onBindViewHolder(@NonNull EntryViewHolder holder, int position) {
        // TODO：接通流水查询后，将当前位置的记录绑定到行视图。
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    public static final class EntryViewHolder extends RecyclerView.ViewHolder {

        EntryViewHolder(ItemLedgerEntryBinding binding) {
            super(binding.getRoot());
        }
    }
}
