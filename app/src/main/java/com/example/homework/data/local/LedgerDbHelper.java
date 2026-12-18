package com.example.homework.data.local;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.homework.data.local.LedgerContract.Entry;

/** Creates the local ledger schema. Database queries will live in the repository. */
public class LedgerDbHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "personal_ledger.db";
    private static final int DATABASE_VERSION = 1;

    private static final String SQL_CREATE_ENTRIES =
            "CREATE TABLE " + Entry.TABLE_NAME + " ("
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
            "CREATE INDEX index_ledger_entries_entry_date ON "
                    + Entry.TABLE_NAME + " (" + Entry.COLUMN_ENTRY_DATE + ")";

    public LedgerDbHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        database.execSQL(SQL_CREATE_ENTRIES);
        database.execSQL(SQL_CREATE_DATE_INDEX);
    }

    @Override
    public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        throw new IllegalStateException(
                "Add a data-preserving migration before increasing the database version.");
    }
}
