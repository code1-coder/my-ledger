package com.example.homework.data.local;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** 验证流水表结构、约束、索引和版本升级不丢数据。 */
@RunWith(AndroidJUnit4.class)
public class LedgerDbHelperInstrumentedTest {

    private static final String TEST_DATABASE = "ledger_schema_test.db";
    private static final String LEGACY_DATABASE = "ledger_schema_legacy_test.db";

    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase(TEST_DATABASE);
        context.deleteDatabase(LEGACY_DATABASE);
    }

    @After
    public void tearDown() {
        context.deleteDatabase(TEST_DATABASE);
        context.deleteDatabase(LEGACY_DATABASE);
    }

    @Test
    public void createsSchemaAndDateIndex() {
        LedgerDbHelper helper = new LedgerDbHelper(context, TEST_DATABASE, LedgerDbHelper.DATABASE_VERSION);
        SQLiteDatabase database = helper.getWritableDatabase();

        try (Cursor columns = database.rawQuery(
                "PRAGMA table_info(" + LedgerContract.Entry.TABLE_NAME + ")", null)) {
            assertEquals(6, columns.getCount());
        }

        try (Cursor indexes = database.rawQuery(
                "PRAGMA index_list(" + LedgerContract.Entry.TABLE_NAME + ")", null)) {
            assertTrue(indexes.moveToFirst());
            boolean foundDateIndex = false;
            do {
                foundDateIndex = foundDateIndex
                        || "index_ledger_entries_entry_date".equals(indexes.getString(1));
            } while (indexes.moveToNext());
            assertTrue(foundDateIndex);
        }

        helper.close();
    }

    @Test
    public void rejectsInvalidTypeAndNonPositiveAmount() {
        LedgerDbHelper helper = new LedgerDbHelper(context, TEST_DATABASE, LedgerDbHelper.DATABASE_VERSION);
        SQLiteDatabase database = helper.getWritableDatabase();

        ContentValues values = validEntry();
        values.put(LedgerContract.Entry.COLUMN_TYPE, "unknown");
        assertConstraintFailure(database, values);

        values = validEntry();
        values.put(LedgerContract.Entry.COLUMN_AMOUNT_CENTS, 0L);
        assertConstraintFailure(database, values);

        values = validEntry();
        values.put(LedgerContract.Entry.COLUMN_AMOUNT_CENTS, -1L);
        assertConstraintFailure(database, values);

        helper.close();
    }

    @Test
    public void reopensWithStoredEntry() {
        LedgerDbHelper helper = new LedgerDbHelper(context, TEST_DATABASE, LedgerDbHelper.DATABASE_VERSION);
        long id = helper.getWritableDatabase().insertOrThrow(
                LedgerContract.Entry.TABLE_NAME, null, validEntry());
        helper.close();

        LedgerDbHelper reopened = new LedgerDbHelper(
                context, TEST_DATABASE, LedgerDbHelper.DATABASE_VERSION);
        try (Cursor cursor = reopened.getReadableDatabase().query(
                LedgerContract.Entry.TABLE_NAME,
                new String[]{LedgerContract.Entry._ID},
                LedgerContract.Entry._ID + " = ?",
                new String[]{String.valueOf(id)},
                null,
                null,
                null)) {
            assertTrue(cursor.moveToFirst());
            assertEquals(id, cursor.getLong(0));
        }
        reopened.close();
    }

    @Test
    public void upgradesLegacyDatabaseWithoutDroppingEntry() {
        SQLiteDatabase legacy = context.openOrCreateDatabase(
                LEGACY_DATABASE, Context.MODE_PRIVATE, null);
        legacy.execSQL("CREATE TABLE ledger_entries ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "type TEXT NOT NULL, "
                + "amount_cents INTEGER NOT NULL, "
                + "category TEXT NOT NULL, "
                + "entry_date TEXT NOT NULL, "
                + "note TEXT)");
        long id = legacy.insertOrThrow(
                LedgerContract.Entry.TABLE_NAME, null, validEntry());
        legacy.execSQL("PRAGMA user_version = 0");
        legacy.close();

        LedgerDbHelper upgraded = new LedgerDbHelper(
                context, LEGACY_DATABASE, LedgerDbHelper.DATABASE_VERSION);
        try (Cursor cursor = upgraded.getReadableDatabase().query(
                LedgerContract.Entry.TABLE_NAME,
                new String[]{LedgerContract.Entry._ID},
                LedgerContract.Entry._ID + " = ?",
                new String[]{String.valueOf(id)},
                null,
                null,
                null)) {
            assertTrue(cursor.moveToFirst());
            assertEquals(id, cursor.getLong(0));
        }
        upgraded.close();
    }

    private static ContentValues validEntry() {
        ContentValues values = new ContentValues();
        values.put(LedgerContract.Entry.COLUMN_TYPE, "expense");
        values.put(LedgerContract.Entry.COLUMN_AMOUNT_CENTS, 1850L);
        values.put(LedgerContract.Entry.COLUMN_CATEGORY, "food");
        values.put(LedgerContract.Entry.COLUMN_ENTRY_DATE, "2026-06-18");
        values.put(LedgerContract.Entry.COLUMN_NOTE, "午餐");
        return values;
    }

    private static void assertConstraintFailure(SQLiteDatabase database, ContentValues values) {
        try {
            database.insertOrThrow(LedgerContract.Entry.TABLE_NAME, null, values);
            fail("应拒绝违反 SQLite CHECK 约束的记录");
        } catch (SQLiteConstraintException expected) {
            // 约束拒绝是本测试要验证的结果。
        }
    }
}
