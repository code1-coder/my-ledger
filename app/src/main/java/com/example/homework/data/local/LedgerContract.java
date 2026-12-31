package com.example.homework.data.local;

import android.provider.BaseColumns;

/** 集中定义流水 SQLite 表名和列名，供数据库辅助类与仓库实现共同使用。 */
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
