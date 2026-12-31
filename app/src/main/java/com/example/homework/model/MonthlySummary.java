package com.example.homework.model;

/** 数据层返回的月度收支汇总，金额以整数分表示。 */
public final class MonthlySummary {

    private final long incomeCents;
    private final long expenseCents;
    private final long balanceCents;

    public MonthlySummary(long incomeCents, long expenseCents, long balanceCents) {
        this.incomeCents = incomeCents;
        this.expenseCents = expenseCents;
        this.balanceCents = balanceCents;
    }

    public long getIncomeCents() {
        return incomeCents;
    }

    public long getExpenseCents() {
        return expenseCents;
    }

    public long getBalanceCents() {
        return balanceCents;
    }
}
