package com.example.homework.model;

/** Immutable monthly totals returned by the data layer. Amounts use whole cents. */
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
