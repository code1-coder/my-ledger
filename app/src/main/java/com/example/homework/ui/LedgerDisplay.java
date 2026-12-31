package com.example.homework.ui;

import android.content.Context;

import com.example.homework.R;

import java.math.BigDecimal;

/** 流水和月报共用的金额、类别显示格式。 */
public final class LedgerDisplay {

    private LedgerDisplay() {
    }

    public static String currency(Context context, long amountCents) {
        return context.getString(R.string.ledger_currency_amount,
                BigDecimal.valueOf(amountCents, 2).toPlainString());
    }

    public static String categoryName(Context context, String categoryId) {
        switch (categoryId) {
            case "food":
                return context.getString(R.string.category_food);
            case "transport":
                return context.getString(R.string.category_transport);
            case "learning":
                return context.getString(R.string.category_learning);
            case "shopping":
                return context.getString(R.string.category_shopping);
            case "daily":
                return context.getString(R.string.category_daily);
            case "salary":
                return context.getString(R.string.category_salary);
            case "bonus":
                return context.getString(R.string.category_bonus);
            case "other":
                return context.getString(R.string.category_other);
            default:
                return categoryId;
        }
    }
}
