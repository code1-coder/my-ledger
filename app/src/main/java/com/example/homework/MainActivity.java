package com.example.homework;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.homework.databinding.ActivityMainBinding;
import com.example.homework.ui.ledger.LedgerFragment;

/** Hosts the initial feature screen. Navigation can grow from this activity. */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(binding.fragmentContainer.getId(), new LedgerFragment())
                    .commit();
        }
    }
}
