package com.example.homework.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 整月收支及按类别汇总的支出，金额以整数分表示。 */
public final class MonthlyReport {

    private final MonthlySummary summary;
    private final List<ExpenseCategory> expenseCategories;

    public MonthlyReport(MonthlySummary summary, List<ExpenseCategory> expenseCategories) {
        this.summary = summary;
        this.expenseCategories = Collections.unmodifiableList(new ArrayList<>(expenseCategories));
    }

    public MonthlySummary getSummary() {
        return summary;
    }

    public List<ExpenseCategory> getExpenseCategories() {
        return expenseCategories;
    }

    public static final class ExpenseCategory {
        private final String categoryId;
        private final long amountCents;

        public ExpenseCategory(String categoryId, long amountCents) {
            this.categoryId = categoryId;
            this.amountCents = amountCents;
        }

        public String getCategoryId() {
            return categoryId;
        }

        public long getAmountCents() {
            return amountCents;
        }
    }
}
