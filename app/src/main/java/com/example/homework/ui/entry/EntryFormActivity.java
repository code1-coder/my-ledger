package com.example.homework.ui.entry;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.homework.databinding.ActivityEntryFormBinding;

/** 新增与编辑流水的页面入口，保存操作后续通过数据层仓库持久化。 */
public class EntryFormActivity extends AppCompatActivity {

    private ActivityEntryFormBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityEntryFormBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
    }
}
