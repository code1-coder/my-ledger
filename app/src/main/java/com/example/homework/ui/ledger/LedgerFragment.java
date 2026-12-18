package com.example.homework.ui.ledger;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.homework.databinding.FragmentLedgerBinding;

/** 记账首页 Fragment，负责列表展示；流水查询后续应经领域仓库接入。 */
public class LedgerFragment extends Fragment {

    private FragmentLedgerBinding binding;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentLedgerBinding.inflate(inflater, container, false);
        // 当前仅配置列表和空状态，接入数据时由仓库查询并将结果交给适配器。
        binding.ledgerList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.ledgerList.setAdapter(new LedgerEntryAdapter());
        showEmptyState();
        return binding.getRoot();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void showEmptyState() {
        binding.ledgerList.setVisibility(View.GONE);
        binding.emptyState.setVisibility(View.VISIBLE);
    }
}
