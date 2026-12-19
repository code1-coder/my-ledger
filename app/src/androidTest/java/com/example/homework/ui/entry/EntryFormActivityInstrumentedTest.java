package com.example.homework.ui.entry;

import android.app.Activity;
import android.app.Instrumentation.ActivityResult;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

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

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class EntryFormActivityInstrumentedTest {

    @Test
    public void editKeepsIdAndDeleteRequiresConfirmation() {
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
                scenario.recreate();
                awaitFormReady(scenario);
                onView(withId(R.id.amount_input)).check(matches(withText("20.25")));
                onView(withId(R.id.save_entry_button)).perform(scrollTo(), click());
                assertOperation(scenario.getResult(), EntryFormActivity.OPERATION_UPDATED, id);
            }
            assertEquals(2025L, repository.getEntry(id).getAmountCents());

            try (ActivityScenario<EntryFormActivity> scenario = ActivityScenario.launchActivityForResult(intent)) {
                awaitFormReady(scenario);
                onView(withId(R.id.delete_entry_button)).perform(scrollTo(), click());
                onView(withId(android.R.id.button2)).perform(click());
                assertNotNull(repository.getEntry(id));

                onView(withId(R.id.delete_entry_button)).perform(scrollTo(), click());
                onView(withId(android.R.id.button1)).perform(click());
                assertOperation(scenario.getResult(), EntryFormActivity.OPERATION_DELETED, id);
            }
            assertNull(repository.getEntry(id));
        } finally {
            repository.deleteEntry(id);
            repository.close();
        }
    }

    private static void awaitFormReady(ActivityScenario<EntryFormActivity> scenario) {
        AtomicBoolean ready = new AtomicBoolean();
        long deadline = SystemClock.uptimeMillis() + 5000;
        do {
            scenario.onActivity(activity -> ready.set(activity.findViewById(R.id.save_entry_button).isEnabled()));
            if (ready.get()) {
                break;
            }
            SystemClock.sleep(50);
        } while (SystemClock.uptimeMillis() < deadline);
        assertTrue("编辑表单应加载完成", ready.get());
    }

    private static void assertOperation(ActivityResult result, String operation, long id) {
        assertEquals(Activity.RESULT_OK, result.getResultCode());
        Intent data = result.getResultData();
        assertNotNull(data);
        assertEquals(operation, data.getStringExtra(EntryFormActivity.EXTRA_OPERATION));
        assertEquals(id, data.getLongExtra(EntryFormActivity.EXTRA_ENTRY_ID, 0));
    }
}
