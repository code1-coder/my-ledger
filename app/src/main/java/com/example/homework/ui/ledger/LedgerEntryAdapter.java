package com.example.homework.ui.ledger;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.homework.databinding.ItemLedgerEntryBinding;
import com.example.homework.model.LedgerEntry;

import java.util.Collections;
import java.util.List;

/** RecyclerView adapter shell. Entry binding and diff updates are added with CRUD. */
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
        // TODO: Bind the selected entry when ledger queries are implemented.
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
