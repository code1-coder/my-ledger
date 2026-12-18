package com.example.homework.ui.report;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.homework.databinding.ActivityMonthlyReportBinding;

/** 月度报表页面入口；后续汇总数据应经领域仓库从数据层获取。 */
public class MonthlyReportActivity extends AppCompatActivity {

    private ActivityMonthlyReportBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityMonthlyReportBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
    }
}
