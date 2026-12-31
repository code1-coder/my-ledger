package com.example.homework.ui;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** 首页与月报共用的本地公历月份导航。 */
public final class LedgerMonth {

    private LedgerMonth() {
    }

    public static String current() {
        return new SimpleDateFormat("yyyy-MM", Locale.US).format(Calendar.getInstance().getTime());
    }

    public static boolean isValid(String month) {
        return month != null && month.matches("[0-9]{4}-(0[1-9]|1[0-2])")
                && !month.startsWith("0000");
    }

    public static String shift(String month, int offset) {
        Calendar calendar = Calendar.getInstance(Locale.US);
        calendar.clear();
        calendar.set(Integer.parseInt(month.substring(0, 4)),
                Integer.parseInt(month.substring(5, 7)) - 1, 1);
        calendar.add(Calendar.MONTH, offset);
        return new SimpleDateFormat("yyyy-MM", Locale.US).format(calendar.getTime());
    }

    /** 仅用于页面展示，查询参数仍保留 yyyy-MM。 */
    public static String display(String month) {
        String[] parts = month.split("-");
        return Integer.parseInt(parts[0]) + "年" + Integer.parseInt(parts[1]) + "月";
    }
}
