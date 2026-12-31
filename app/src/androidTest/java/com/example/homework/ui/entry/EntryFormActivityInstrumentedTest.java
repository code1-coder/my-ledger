package com.example.homework.ui.entry;

import android.app.Activity;
import android.app.Instrumentation.ActivityResult;
import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.homework.R;
import com.example.homework.data.local.SqliteLedgerRepository;
import com.example.homework.model.LedgerEntry;
import com.example.homework.model.TransactionType;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.withTagValue;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class EntryFormActivityInstrumentedTest {

    @Test
    public void editReturnsUpdatedOperationAndKeepsId() {
        Context context = ApplicationProvider.getApplicationContext();
        SqliteLedgerRepository repository = new SqliteLedgerRepository(context);
        long id = repository.insertEntry(new LedgerEntry(0, TransactionType.EXPENSE,
                1850, "food", "2026-06-18", "编辑测试"));
        Intent intent = new Intent(context, EntryFormActivity.class)
                .putExtra(EntryFormActivity.EXTRA_ENTRY_ID, id);

        try {
            try (ActivityScenario<EntryFormActivity> scenario = ActivityScenario.launchActivityForResult(intent)) {
                awaitFormReady(scenario);
                onView(withId(R.id.amount_input)).check(matches(withText("18.50")));
                onView(withId(R.id.amount_input)).perform(replaceText("20.25"), closeSoftKeyboard());
                onView(withId(R.id.save_entry_button)).perform(scrollTo(), click());
                assertOperation(scenario.getResult(), EntryFormActivity.OPERATION_UPDATED, id);
                awaitFinished(scenario);
            }
            assertEquals(2025L, repository.getEntry(id).getAmountCents());
        } finally {
            repository.deleteEntry(id);
            repository.close();
        }
    }

    @Test
    public void deleteRequiresConfirmationAndReturnsDeletedOperation() {
        Context context = ApplicationProvider.getApplicationContext();
        SqliteLedgerRepository repository = new SqliteLedgerRepository(context);
        long id = repository.insertEntry(new LedgerEntry(0, TransactionType.EXPENSE,
                1850, "food", "2026-06-18", "删除测试"));
        Intent intent = new Intent(context, EntryFormActivity.class)
                .putExtra(EntryFormActivity.EXTRA_ENTRY_ID, id);
        try {
            try (ActivityScenario<EntryFormActivity> scenario = ActivityScenario.launchActivityForResult(intent)) {
                awaitFormReady(scenario);
                onView(withId(R.id.delete_entry_button)).perform(scrollTo(), click());
                onView(withId(android.R.id.button2)).perform(click());
                assertNotNull(repository.getEntry(id));

                onView(withId(R.id.delete_entry_button)).perform(scrollTo(), click());
                onView(withId(android.R.id.button1)).perform(click());
                assertOperation(scenario.getResult(), EntryFormActivity.OPERATION_DELETED, id);
                awaitFinished(scenario);
            }
            assertNull(repository.getEntry(id));
        } finally {
            repository.deleteEntry(id);
            repository.close();
        }
    }

    @Test
    public void recreatedFormRetainsDraftAndRetriesFailedUpdate() {
        Context context = ApplicationProvider.getApplicationContext();
        SqliteLedgerRepository repository = new SqliteLedgerRepository(context);
        long id = repository.insertEntry(new LedgerEntry(0, TransactionType.EXPENSE,
                1850, "food", "2026-06-18", "编辑前"));
        Intent intent = new Intent(context, EntryFormActivity.class)
                .putExtra(EntryFormActivity.EXTRA_ENTRY_ID, id);

        try (SQLiteDatabase database = context.openOrCreateDatabase(
                "personal_ledger.db", Context.MODE_PRIVATE, null)) {
            database.execSQL("CREATE TRIGGER test_reject_update BEFORE UPDATE ON ledger_entries "
                    + "WHEN OLD._id = " + id + " BEGIN SELECT RAISE(ABORT, 'test write failure'); END");
            try (ActivityScenario<EntryFormActivity> scenario = ActivityScenario.launch(intent)) {
                awaitFormReady(scenario);
                onView(withId(R.id.income_type_button)).perform(click());
                onView(withTagValue(is((Object) "bonus"))).perform(scrollTo(), click());
                onView(withId(R.id.amount_input)).perform(replaceText("20.25"), closeSoftKeyboard());
                onView(withId(R.id.note_input)).perform(scrollTo(), replaceText("待保存备注"), closeSoftKeyboard());
                scenario.recreate();
                awaitFormReady(scenario);
                assertDraft();

                onView(withId(R.id.save_entry_button)).perform(scrollTo(), click());
                awaitFormError(scenario);
                onView(withId(R.id.entry_form_error)).check(matches(withText(R.string.entry_update_error)));
                assertDraft();
                assertEquals(1850L, repository.getEntry(id).getAmountCents());

                database.execSQL("DROP TRIGGER test_reject_update");
                onView(withId(R.id.save_entry_button)).perform(scrollTo(), click());
                awaitFinished(scenario);
                LedgerEntry saved = repository.getEntry(id);
                assertNotNull(saved);
                assertEquals(2025L, saved.getAmountCents());
                assertEquals(TransactionType.INCOME, saved.getType());
                assertEquals("bonus", saved.getCategory());
                assertEquals("待保存备注", saved.getNote());
                assertEquals("2026-06-18", saved.getEntryDate());
            } finally {
                database.execSQL("DROP TRIGGER IF EXISTS test_reject_update");
            }
        } finally {
            repository.deleteEntry(id);
            repository.close();
        }
    }

    private static void assertDraft() {
        onView(withId(R.id.income_type_button)).check(matches(isChecked()));
        onView(withTagValue(is((Object) "bonus"))).check(matches(isChecked()));
        onView(withId(R.id.amount_input)).check(matches(withText("20.25")));
        onView(withId(R.id.note_input)).check(matches(withText("待保存备注")));
                onView(withId(R.id.date_input)).check(matches(withText("2026/06/18")));
    }

    private static void awaitFormError(ActivityScenario<EntryFormActivity> scenario) {
        awaitCondition(scenario, activity -> activity.findViewById(R.id.entry_form_error).isShown(),
                "表单应显示保存失败信息");
    }

    private static void awaitFormReady(ActivityScenario<EntryFormActivity> scenario) {
        awaitCondition(scenario, activity -> activity.findViewById(R.id.save_entry_button).isEnabled(),
                "编辑表单应加载完成");
    }

    private static void awaitFinished(ActivityScenario<EntryFormActivity> scenario) {
        long deadline = SystemClock.uptimeMillis() + 5000;
        while (scenario.getState() != Lifecycle.State.DESTROYED
                && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(50);
        }
        assertEquals(Lifecycle.State.DESTROYED, scenario.getState());
    }

    private static void awaitCondition(ActivityScenario<EntryFormActivity> scenario,
                                       Predicate<EntryFormActivity> condition,
                                       String message) {
        AtomicBoolean ready = new AtomicBoolean();
        long deadline = SystemClock.uptimeMillis() + 5000;
        do {
            scenario.onActivity(activity -> ready.set(condition.test(activity)));
            if (ready.get()) {
                break;
            }
            SystemClock.sleep(50);
        } while (SystemClock.uptimeMillis() < deadline);
        assertTrue(message, ready.get());
    }

    private static void assertOperation(ActivityResult result, String operation, long id) {
        assertEquals(Activity.RESULT_OK, result.getResultCode());
        Intent data = result.getResultData();
        assertNotNull(data);
        assertEquals(operation, data.getStringExtra(EntryFormActivity.EXTRA_OPERATION));
        assertEquals(id, data.getLongExtra(EntryFormActivity.EXTRA_ENTRY_ID, 0));
    }
}
