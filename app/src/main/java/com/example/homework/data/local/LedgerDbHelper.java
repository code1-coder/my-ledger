package com.example.homework.data.local;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.homework.data.local.LedgerContract.Entry;

/** 管理流水仓库使用的 SQLite 表结构和版本迁移。 */
public class LedgerDbHelper extends SQLiteOpenHelper {

    static final String DATABASE_NAME = "personal_ledger.db";
    static final int DATABASE_VERSION = 2;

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
    private static final String SQL_CREATE_CATEGORY_DATE_INDEX =
            "CREATE INDEX IF NOT EXISTS index_ledger_entries_category_date ON "
                    + Entry.TABLE_NAME + " (" + Entry.COLUMN_CATEGORY + ", "
                    + Entry.COLUMN_ENTRY_DATE + ")";

    public LedgerDbHelper(Context context) {
        this(context, DATABASE_NAME, DATABASE_VERSION);
    }

    LedgerDbHelper(Context context, String databaseName, int databaseVersion) {
        super(context, databaseName, null, databaseVersion);
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        database.execSQL(SQL_CREATE_ENTRIES);
        createIndexes(database);
    }

    @Override
    public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        // SQLiteOpenHelper 将升级 SQL 与 user_version 更新放在同一事务中。
        if (oldVersion == 1 && newVersion == 2) {
            createIndexes(database);
            return;
        }
        throw new SQLiteException("不支持的流水数据库升级：" + oldVersion + " → " + newVersion);
    }

    private static void createIndexes(SQLiteDatabase database) {
        database.execSQL(SQL_CREATE_DATE_INDEX);
        database.execSQL(SQL_CREATE_CATEGORY_DATE_INDEX);
    }
}
