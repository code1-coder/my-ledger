package com.example.homework.ui.report;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.homework.databinding.ActivityMonthlyReportBinding;

/** Screen shell for monthly totals and category summaries. */
public class MonthlyReportActivity extends AppCompatActivity {

    private ActivityMonthlyReportBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityMonthlyReportBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
    }
}
