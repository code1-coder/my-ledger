package com.example.homework;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.homework.R;
import com.example.homework.databinding.ActivityMainBinding;
import com.example.homework.ui.ledger.LedgerFragment;

/** 应用入口 Activity 通过容器承载记账首页，页面导航从此处接入。 */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.bottomNavigation.navLedgerButton.setOnClickListener(view -> { });
        binding.bottomNavigation.navLedgerButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(getColor(R.color.ledger_wash)));
        binding.bottomNavigation.navAddButton.setOnClickListener(view -> {
            LedgerFragment fragment = (LedgerFragment) getSupportFragmentManager()
                    .findFragmentById(binding.fragmentContainer.getId());
            if (fragment != null) {
                fragment.openAddEntryFromNavigation();
            }
        });
        binding.bottomNavigation.navReportButton.setOnClickListener(view -> openReport());

        if (savedInstanceState == null) {
            // 首页由 Activity 容器托管，后续页面跳转应沿用现有导航入口。
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(binding.fragmentContainer.getId(), new LedgerFragment())
                    .commit();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        LedgerFragment fragment = (LedgerFragment) getSupportFragmentManager()
                .findFragmentById(binding.fragmentContainer.getId());
        if (fragment != null) {
            fragment.refreshFromNavigation();
        }
    }

    private void openReport() {
        LedgerFragment fragment = (LedgerFragment) getSupportFragmentManager()
                .findFragmentById(binding.fragmentContainer.getId());
        if (fragment != null) {
            fragment.openReportFromNavigation();
        }
    }
}
