package com.example.homework.data.local;

import android.provider.BaseColumns;

/** Defines the SQLite table and column names used by the ledger. */
public final class LedgerContract {

    private LedgerContract() {
    }

    public static final class Entry implements BaseColumns {
        public static final String TABLE_NAME = "ledger_entries";
        public static final String COLUMN_TYPE = "type";
        public static final String COLUMN_AMOUNT_CENTS = "amount_cents";
        public static final String COLUMN_CATEGORY = "category";
        public static final String COLUMN_ENTRY_DATE = "entry_date";
        public static final String COLUMN_NOTE = "note";

        private Entry() {
        }
    }
}
