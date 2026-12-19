package com.example.homework.ui.entry;

import androidx.annotation.Nullable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 集中校验表单金额与日期，并将金额精确转换为分。 */
final class EntryFormValidator {

    private static final String DATE_FORMAT = "yyyy-MM-dd";

    private EntryFormValidator() {
    }

    @Nullable
    static Long parseAmount(String amountText) {
        if (amountText == null || !amountText.matches("\\d+(?:\\.\\d{1,2})?")) {
            return null;
        }
        try {
            BigDecimal amount = new BigDecimal(amountText);
            if (amount.compareTo(new BigDecimal("0.01")) < 0
                    || amount.compareTo(new BigDecimal("999999.99")) > 0) {
                return null;
            }
            return amount.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
        } catch (ArithmeticException | NumberFormatException exception) {
            return null;
        }
    }

    @Nullable
    static Date parseDate(String dateText) {
        if (dateText == null || !dateText.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return null;
        }
        SimpleDateFormat format = new SimpleDateFormat(DATE_FORMAT, Locale.US);
        format.setLenient(false);
        ParsePosition position = new ParsePosition(0);
        Date date = format.parse(dateText, position);
        return date != null && position.getIndex() == dateText.length() ? date : null;
    }
}
