package com.example.homework.data.local;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.homework.data.local.LedgerContract.Entry;

/** 初始化本地 SQLite 表结构；后续数据层仓库应通过此类获取数据库并执行查询与写入。 */
public class LedgerDbHelper extends SQLiteOpenHelper {

    static final String DATABASE_NAME = "personal_ledger.db";
    static final int DATABASE_VERSION = 1;

    private static final String SQL_CREATE_ENTRIES =
            "CREATE TABLE IF NOT EXISTS " + Entry.TABLE_NAME + " ("
                    + Entry._ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + Entry.COLUMN_TYPE + " TEXT NOT NULL CHECK ("
                    + Entry.COLUMN_TYPE + " IN ('income', 'expense')), "
                    + Entry.COLUMN_AMOUNT_CENTS + " INTEGER NOT NULL CHECK ("
                    + Entry.COLUMN_AMOUNT_CENTS + " > 0), "
                    + Entry.COLUMN_CATEGORY + " TEXT NOT NULL, "
                    + Entry.COLUMN_ENTRY_DATE + " TEXT NOT NULL, "
                    + Entry.COLUMN_NOTE + " TEXT"
                    + ")";

    private static final String SQL_CREATE_DATE_INDEX =
            "CREATE INDEX IF NOT EXISTS index_ledger_entries_entry_date ON "
                    + Entry.TABLE_NAME + " (" + Entry.COLUMN_ENTRY_DATE + ")";

    public LedgerDbHelper(Context context) {
        this(context, DATABASE_NAME, DATABASE_VERSION);
    }

    LedgerDbHelper(Context context, String databaseName, int databaseVersion) {
        super(context, databaseName, null, databaseVersion);
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        database.execSQL(SQL_CREATE_ENTRIES);
        database.execSQL(SQL_CREATE_DATE_INDEX);
    }

    @Override
    public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        database.beginTransaction();
        try {
            // 版本 1 只负责固定流水表和日期索引，迁移过程不会删除已有记录。
            if (oldVersion < 1) {
                database.execSQL(SQL_CREATE_ENTRIES);
                database.execSQL(SQL_CREATE_DATE_INDEX);
            }
            database.setTransactionSuccessful();
        } finally {
            database.endTransaction();
        }
    }
}
