package com.example.homework.data.local;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** 验证流水表结构、约束、索引和版本升级不丢数据。 */
@RunWith(AndroidJUnit4.class)
public class LedgerDbHelperInstrumentedTest {

    private static final String TEST_DATABASE = "ledger_schema_test.db";
    private static final String LEGACY_DATABASE = "ledger_schema_legacy_test.db";
    private static final String DATE_INDEX = "index_ledger_entries_entry_date";
    private static final String CATEGORY_DATE_INDEX = "index_ledger_entries_category_date";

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

        assertTrue(hasIndex(database, DATE_INDEX));
        assertTrue(hasIndex(database, CATEGORY_DATE_INDEX));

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
        long id;
        try (SQLiteDatabase legacy = createLegacyDatabase(0)) {
            id = legacy.insertOrThrow(LedgerContract.Entry.TABLE_NAME, null, validEntry());
        }
        assertUpgradePreservesEntry(id);
    }

    @Test
    public void upgradesVersionOneAndRetainsEntryAndIndexes() {
        long id;
        try (SQLiteDatabase legacy = createLegacyDatabase(1)) {
            legacy.execSQL("CREATE INDEX " + DATE_INDEX + " ON ledger_entries(entry_date)");
            id = legacy.insertOrThrow(LedgerContract.Entry.TABLE_NAME, null, validEntry());
        }
        assertUpgradePreservesEntry(id);
    }

    @Test
    public void failedUpgradeRollsBackAndCanBeRetried() {
        long id;
        try (SQLiteDatabase legacy = createLegacyDatabase(1)) {
            id = legacy.insertOrThrow(LedgerContract.Entry.TABLE_NAME, null, validEntry());
            // 第二条索引语句会失败，以此验证此前创建的日期索引会一起回滚。
            legacy.execSQL("CREATE TABLE " + CATEGORY_DATE_INDEX + " (test INTEGER)");
        }

        try (LedgerDbHelper helper = new LedgerDbHelper(context, LEGACY_DATABASE,
                LedgerDbHelper.DATABASE_VERSION)) {
            try {
                helper.getWritableDatabase();
                fail("应当报告索引名称冲突");
            } catch (SQLiteException expected) {
                assertTrue(expected.getMessage().contains(CATEGORY_DATE_INDEX));
            }
        }

        try (SQLiteDatabase legacy = context.openOrCreateDatabase(LEGACY_DATABASE, Context.MODE_PRIVATE, null)) {
            assertEquals(1, legacy.getVersion());
            assertFalse(hasIndex(legacy, DATE_INDEX));
            assertFalse(hasIndex(legacy, CATEGORY_DATE_INDEX));
            assertLegacyEntry(legacy, id);
            legacy.execSQL("DROP TABLE " + CATEGORY_DATE_INDEX);
        }
        assertUpgradePreservesEntry(id);
    }

    private SQLiteDatabase createLegacyDatabase(int version) {
        SQLiteDatabase database = context.openOrCreateDatabase(LEGACY_DATABASE, Context.MODE_PRIVATE, null);
        database.execSQL("CREATE TABLE ledger_entries ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "type TEXT NOT NULL CHECK (type IN ('income', 'expense')), "
                + "amount_cents INTEGER NOT NULL CHECK (amount_cents > 0), "
                + "category TEXT NOT NULL, entry_date TEXT NOT NULL, note TEXT)");
        database.setVersion(version);
        return database;
    }

    private void assertUpgradePreservesEntry(long id) {
        try (LedgerDbHelper helper = new LedgerDbHelper(context, LEGACY_DATABASE,
                LedgerDbHelper.DATABASE_VERSION)) {
            SQLiteDatabase database = helper.getWritableDatabase();
            assertEquals(2, database.getVersion());
            assertLegacyEntry(database, id);
            assertTrue(hasIndex(database, DATE_INDEX));
            assertTrue(hasIndex(database, CATEGORY_DATE_INDEX));
        }
    }

    private static void assertLegacyEntry(SQLiteDatabase database, long id) {
        try (Cursor cursor = database.rawQuery(
                "SELECT type, amount_cents, category, entry_date, note FROM ledger_entries WHERE _id = ?",
                new String[]{String.valueOf(id)})) {
            assertTrue(cursor.moveToFirst());
            assertEquals("expense", cursor.getString(0));
            assertEquals(1850L, cursor.getLong(1));
            assertEquals("food", cursor.getString(2));
            assertEquals("2026-06-18", cursor.getString(3));
            assertEquals("午餐", cursor.getString(4));
        }
    }

    private static boolean hasIndex(SQLiteDatabase database, String name) {
        try (Cursor cursor = database.rawQuery(
                "SELECT 1 FROM sqlite_master WHERE type = ? AND tbl_name = ? AND name = ?",
                new String[]{"index", LedgerContract.Entry.TABLE_NAME, name})) {
            return cursor.moveToFirst();
        }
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
