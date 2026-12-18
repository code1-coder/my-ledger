package com.example.homework.ui.entry;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.homework.databinding.ActivityEntryFormBinding;

/** Screen shell for creating or editing a ledger entry. */
public class EntryFormActivity extends AppCompatActivity {

    private ActivityEntryFormBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityEntryFormBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
    }
}
