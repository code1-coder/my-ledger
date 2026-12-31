package com.example.homework.ui.ledger;

import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/** 将首页标题、月度摘要、筛选和查询状态依次放进流水列表。 */
final class LedgerHeaderAdapter extends RecyclerView.Adapter<LedgerHeaderAdapter.HeaderViewHolder> {
    private final View[] sections;

    LedgerHeaderAdapter(View... sections) {
        this.sections = sections;
        setHasStableIds(true);
    }

    @Override
    public int getItemCount() {
        return sections.length;
    }

    @Override
    public long getItemId(int position) {
        // SQLite 流水 ID 从 1 开始，负数保留给各个首页分区。
        return Long.MIN_VALUE + position;
    }

    @NonNull
    @Override
    public HeaderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new HeaderViewHolder(sections[viewType]);
    }

    @Override
    public void onBindViewHolder(@NonNull HeaderViewHolder holder, int position) {
        // 分区内容由 Fragment 随筛选和查询状态更新。
    }

    @Override
    public int getItemViewType(int position) {
        return position;
    }

    static final class HeaderViewHolder extends RecyclerView.ViewHolder {
        HeaderViewHolder(View header) {
            super(header);
        }
    }
}
