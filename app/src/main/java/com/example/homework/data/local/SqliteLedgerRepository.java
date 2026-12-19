package com.example.homework.data.local;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.Nullable;

import com.example.homework.domain.ledger.LedgerFilter;
import com.example.homework.domain.ledger.LedgerRepository;
import com.example.homework.model.LedgerEntry;
import com.example.homework.model.MonthlyReport;
import com.example.homework.model.MonthlySummary;
import com.example.homework.model.TransactionType;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * 通过 LedgerDbHelper 访问流水表的仓库实现。
 * 页面只依赖 LedgerRepository，因此 SQLite 的 Cursor、投影和条件集中在此处。
 */
public final class SqliteLedgerRepository implements LedgerRepository {

    private static final String[] ENTRY_PROJECTION = {
            LedgerContract.Entry._ID,
            LedgerContract.Entry.COLUMN_TYPE,
            LedgerContract.Entry.COLUMN_AMOUNT_CENTS,
            LedgerContract.Entry.COLUMN_CATEGORY,
            LedgerContract.Entry.COLUMN_ENTRY_DATE,
            LedgerContract.Entry.COLUMN_NOTE
    };

    private static final String DATE_FORMAT = "yyyy-MM-dd";
    private static final String MONTH_FORMAT = "yyyy-MM";
    private static final String MONTH_SELECTION = LedgerContract.Entry.COLUMN_ENTRY_DATE + " >= ? AND "
            + LedgerContract.Entry.COLUMN_ENTRY_DATE + " < ?";

    private final LedgerDbHelper dbHelper;

    public SqliteLedgerRepository(Context context) {
        this(context, LedgerDbHelper.DATABASE_NAME);
    }

    SqliteLedgerRepository(Context context, String databaseName) {
        if (context == null) {
            throw new IllegalArgumentException("context 不能为空");
        }
        if (databaseName == null || databaseName.trim().isEmpty()) {
            throw new IllegalArgumentException("数据库名称不能为空");
        }
        dbHelper = new LedgerDbHelper(
                context.getApplicationContext(), databaseName, LedgerDbHelper.DATABASE_VERSION);
    }

    /** 释放 SQLiteOpenHelper 持有的连接，通常在所属组件销毁时调用。 */
    public void close() {
        dbHelper.close();
    }

    @Override
    public List<LedgerEntry> getEntries(LedgerFilter filter) {
        if (filter == null) {
            throw new IllegalArgumentException("流水筛选条件不能为空");
        }
        DateRange monthRange = monthRange(filter.getMonth());
        List<String> selectionArgs = new ArrayList<>();
        StringBuilder selection = new StringBuilder();
        appendCondition(selection, selectionArgs,
                LedgerContract.Entry.COLUMN_ENTRY_DATE + " >= ?", monthRange.startDate);
        appendCondition(selection, selectionArgs,
                LedgerContract.Entry.COLUMN_ENTRY_DATE + " < ?", monthRange.endDate);

        if (filter.getEntryDate() != null) {
            validateDate(filter.getEntryDate());
            appendCondition(selection, selectionArgs,
                    LedgerContract.Entry.COLUMN_ENTRY_DATE + " = ?", filter.getEntryDate());
        }
        if (filter.getCategory() != null) {
            if (filter.getCategory().trim().isEmpty()) {
                throw new IllegalArgumentException("类别不能为空字符串");
            }
            appendCondition(selection, selectionArgs,
                    LedgerContract.Entry.COLUMN_CATEGORY + " = ?", filter.getCategory());
        }

        SQLiteDatabase database = dbHelper.getReadableDatabase();
        List<LedgerEntry> entries = new ArrayList<>();
        try (Cursor cursor = database.query(
                LedgerContract.Entry.TABLE_NAME,
                ENTRY_PROJECTION,
                selection.toString(),
                selectionArgs.toArray(new String[0]),
                null,
                null,
                LedgerContract.Entry.COLUMN_ENTRY_DATE + " DESC, "
                        + LedgerContract.Entry._ID + " DESC")) {
            while (cursor.moveToNext()) {
                entries.add(readEntry(cursor));
            }
        }
        return entries;
    }

    @Override
    public MonthlySummary getMonthlySummary(String month) {
        DateRange monthRange = monthRange(month);
        String sql = "SELECT "
                + "SUM(CASE WHEN " + LedgerContract.Entry.COLUMN_TYPE + " = ? THEN "
                + LedgerContract.Entry.COLUMN_AMOUNT_CENTS + " ELSE 0 END), "
                + "SUM(CASE WHEN " + LedgerContract.Entry.COLUMN_TYPE + " = ? THEN "
                + LedgerContract.Entry.COLUMN_AMOUNT_CENTS + " ELSE 0 END) "
                + "FROM " + LedgerContract.Entry.TABLE_NAME
                + " WHERE " + MONTH_SELECTION;
        String[] queryArgs = {"income", "expense", monthRange.startDate, monthRange.endDate};

        SQLiteDatabase database = dbHelper.getReadableDatabase();
        try (Cursor cursor = database.rawQuery(sql, queryArgs)) {
            if (!cursor.moveToFirst()) {
                return new MonthlySummary(0, 0, 0);
            }
            long incomeCents = cursor.isNull(0) ? 0 : cursor.getLong(0);
            long expenseCents = cursor.isNull(1) ? 0 : cursor.getLong(1);
            return new MonthlySummary(incomeCents, expenseCents, incomeCents - expenseCents);
        }
    }

    @Override
    public MonthlyReport getMonthlyReport(String month) {
        DateRange range = monthRange(month);
        // 将收入聚合为一行，将支出按类别聚合。一次查询可让总额和分类来自同一批数据。
        String sql = "SELECT " + LedgerContract.Entry.COLUMN_TYPE
                + ", CASE WHEN " + LedgerContract.Entry.COLUMN_TYPE + " = ? THEN "
                + LedgerContract.Entry.COLUMN_CATEGORY + " END AS category_id"
                + ", SUM(" + LedgerContract.Entry.COLUMN_AMOUNT_CENTS + ") AS total_cents"
                + " FROM " + LedgerContract.Entry.TABLE_NAME
                + " WHERE " + MONTH_SELECTION
                + " GROUP BY " + LedgerContract.Entry.COLUMN_TYPE + ", category_id"
                + " ORDER BY total_cents DESC, category_id ASC";
        String[] args = {"expense", range.startDate, range.endDate};

        long incomeCents = 0;
        long expenseCents = 0;
        List<MonthlyReport.ExpenseCategory> categories = new ArrayList<>();
        try (Cursor cursor = dbHelper.getReadableDatabase().rawQuery(sql, args)) {
            while (cursor.moveToNext()) {
                long amountCents = cursor.getLong(2);
                if ("income".equals(cursor.getString(0))) {
                    incomeCents = amountCents;
                } else {
                    expenseCents = Math.addExact(expenseCents, amountCents);
                    categories.add(new MonthlyReport.ExpenseCategory(cursor.getString(1), amountCents));
                }
            }
        }
        MonthlySummary summary = new MonthlySummary(incomeCents, expenseCents, incomeCents - expenseCents);
        return new MonthlyReport(summary, categories);
    }

    @Nullable
    @Override
    public LedgerEntry getEntry(long entryId) {
        if (entryId <= 0) {
            return null;
        }
        SQLiteDatabase database = dbHelper.getReadableDatabase();
        try (Cursor cursor = database.query(
                LedgerContract.Entry.TABLE_NAME,
                ENTRY_PROJECTION,
                LedgerContract.Entry._ID + " = ?",
                new String[]{String.valueOf(entryId)},
                null,
                null,
                null,
                "1")) {
            return cursor.moveToFirst() ? readEntry(cursor) : null;
        }
    }

    @Override
    public long insertEntry(LedgerEntry entry) {
        validateEntry(entry, false);
        long insertedId = dbHelper.getWritableDatabase().insertOrThrow(
                LedgerContract.Entry.TABLE_NAME, null, toContentValues(entry));
        if (insertedId == -1) {
            throw new IllegalStateException("流水写入失败");
        }
        return insertedId;
    }

    @Override
    public boolean updateEntry(LedgerEntry entry) {
        validateEntry(entry, true);
        int affectedRows = dbHelper.getWritableDatabase().update(
                LedgerContract.Entry.TABLE_NAME,
                toContentValues(entry),
                LedgerContract.Entry._ID + " = ?",
                new String[]{String.valueOf(entry.getId())});
        return affectedRows == 1;
    }

    @Override
    public boolean deleteEntry(long entryId) {
        if (entryId <= 0) {
            return false;
        }
        int affectedRows = dbHelper.getWritableDatabase().delete(
                LedgerContract.Entry.TABLE_NAME,
                LedgerContract.Entry._ID + " = ?",
                new String[]{String.valueOf(entryId)});
        return affectedRows == 1;
    }

    private static ContentValues toContentValues(LedgerEntry entry) {
        ContentValues values = new ContentValues();
        values.put(LedgerContract.Entry.COLUMN_TYPE, toDatabaseType(entry.getType()));
        values.put(LedgerContract.Entry.COLUMN_AMOUNT_CENTS, entry.getAmountCents());
        values.put(LedgerContract.Entry.COLUMN_CATEGORY, entry.getCategory());
        values.put(LedgerContract.Entry.COLUMN_ENTRY_DATE, entry.getEntryDate());
        if (entry.getNote() == null) {
            values.putNull(LedgerContract.Entry.COLUMN_NOTE);
        } else {
            values.put(LedgerContract.Entry.COLUMN_NOTE, entry.getNote());
        }
        return values;
    }

    private static LedgerEntry readEntry(Cursor cursor) {
        TransactionType type = "income".equals(cursor.getString(1))
                ? TransactionType.INCOME : TransactionType.EXPENSE;
        return new LedgerEntry(cursor.getLong(0), type, cursor.getLong(2),
                cursor.getString(3), cursor.getString(4),
                cursor.isNull(5) ? null : cursor.getString(5));
    }

    private static String toDatabaseType(TransactionType type) {
        if (type == null) {
            throw new IllegalArgumentException("流水类型不能为空");
        }
        return type == TransactionType.INCOME ? "income" : "expense";
    }

    private static void validateEntry(LedgerEntry entry, boolean requireId) {
        if (entry == null) {
            throw new IllegalArgumentException("流水不能为空");
        }
        if (requireId && entry.getId() <= 0) {
            throw new IllegalArgumentException("更新流水必须提供有效 ID");
        }
        toDatabaseType(entry.getType());
        if (entry.getAmountCents() <= 0) {
            throw new IllegalArgumentException("金额必须大于 0 分");
        }
        if (entry.getCategory() == null || entry.getCategory().trim().isEmpty()) {
            throw new IllegalArgumentException("类别不能为空");
        }
        validateDate(entry.getEntryDate());
    }

    private static void appendCondition(
            StringBuilder selection, List<String> args, String condition, String value) {
        if (selection.length() > 0) {
            selection.append(" AND ");
        }
        selection.append(condition);
        args.add(value);
    }

    private static DateRange monthRange(String month) {
        if (month == null || !month.matches("\\d{4}-\\d{2}")) {
            throw new IllegalArgumentException("月份必须使用 YYYY-MM 格式");
        }
        SimpleDateFormat format = new SimpleDateFormat(MONTH_FORMAT, Locale.US);
        format.setLenient(false);
        ParsePosition position = new ParsePosition(0);
        java.util.Date parsed = format.parse(month, position);
        if (parsed == null || position.getIndex() != month.length()) {
            throw new IllegalArgumentException("月份不是有效日期");
        }
        // 月界与月份解析使用同一公历，避免设备地区的默认历法改变查询范围。
        Calendar calendar = Calendar.getInstance(Locale.US);
        calendar.setTime(parsed);
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        String startDate = formatDate(calendar);
        calendar.add(Calendar.MONTH, 1);
        return new DateRange(startDate, formatDate(calendar));
    }

    private static void validateDate(String date) {
        if (date == null || !date.matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new IllegalArgumentException("日期必须使用 YYYY-MM-DD 格式");
        }
        SimpleDateFormat format = new SimpleDateFormat(DATE_FORMAT, Locale.US);
        format.setLenient(false);
        ParsePosition position = new ParsePosition(0);
        if (format.parse(date, position) == null || position.getIndex() != date.length()) {
            throw new IllegalArgumentException("日期不是有效日期");
        }
    }

    private static String formatDate(Calendar calendar) {
        return new SimpleDateFormat(DATE_FORMAT, Locale.US).format(calendar.getTime());
    }

    private static final class DateRange {
        private final String startDate;
        private final String endDate;

        private DateRange(String startDate, String endDate) {
            this.startDate = startDate;
            this.endDate = endDate;
        }
    }
}
