package com.example.homework.ui.ledger;

import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.widget.DatePicker;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.homework.MainActivity;
import com.example.homework.R;
import com.example.homework.data.local.SqliteLedgerRepository;
import com.example.homework.domain.ledger.LedgerFilter;
import com.example.homework.model.LedgerEntry;
import com.example.homework.model.TransactionType;

import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicBoolean;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class LedgerFilterInstrumentedTest {

    @Test
    public void ledgerAndReportDistinguishQueryFailureAndRecoverOnRetry() {
        Context context = ApplicationProvider.getApplicationContext();
        SqliteLedgerRepository repository = new SqliteLedgerRepository(context);
        long firstId = repository.insertEntry(new LedgerEntry(0, TransactionType.EXPENSE,
                Long.MAX_VALUE, "food", "2040-04-12", "恢复测试流水"));
        long secondId = 0;
        try {
            secondId = repository.insertEntry(new LedgerEntry(0, TransactionType.EXPENSE,
                    1, "transport", "2040-04-12", null));
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
                selectDate(2040, 4, 12);
                awaitVisibleText(R.id.empty_state, context.getString(R.string.ledger_load_error));
                onView(withId(R.id.balance_amount)).check(matches(withText(R.string.ledger_amount_unavailable)));
                onView(withId(R.id.amount_label)).check(doesNotExist());

                onView(withId(R.id.nav_report_button)).perform(click());
                awaitVisibleText(R.id.report_status, context.getString(R.string.report_load_error));
                onView(withId(R.id.report_content)).check(matches(not(isDisplayed())));
                repository.deleteEntry(secondId);
                onView(withId(R.id.report_retry_button)).perform(click());
                assertReport("2040-04", "¥-92233720368547758.07", "¥0.00", "¥92233720368547758.07");

                onView(withId(R.id.nav_ledger_button)).perform(click());
                awaitLedgerFocus(scenario);
                onView(withId(R.id.ledger_retry_button)).perform(click());
                awaitLedger(scenario, "¥-92233720368547758.07", firstId);
                onView(withId(R.id.amount_label)).check(matches(isDisplayed()));
            }
        } finally {
            repository.deleteEntry(firstId);
            repository.deleteEntry(secondId);
            repository.close();
        }
    }

    @Test
    public void createsEditsAndDeletesEntryAndRefreshesWholeMonthReport() {
        Context context = ApplicationProvider.getApplicationContext();
        SqliteLedgerRepository repository = new SqliteLedgerRepository(context);
        long[] ids = new long[3];
        try {
            ids[0] = repository.insertEntry(new LedgerEntry(0, TransactionType.INCOME,
                    230000, "salary", "2036-06-01", null));
            ids[2] = repository.insertEntry(new LedgerEntry(0, TransactionType.EXPENSE,
                    8450, "transport", "2036-06-18", null));

            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
                selectDate(2036, 6, 18);
                onView(withId(R.id.nav_add_button)).perform(click());
                onView(withId(R.id.date_input)).perform(scrollTo()).check(matches(withText("2036/06/18")));
                onView(withId(R.id.amount_input)).perform(scrollTo(), replaceText("18.50"));
                onView(withId(R.id.note_input)).perform(scrollTo(), replaceText("月报午餐"));
                onView(withId(R.id.save_entry_button)).perform(scrollTo(), click());
                awaitLedgerFocus(scenario);
                awaitVisibleText(R.id.balance_amount, "¥2197.00");
                LedgerFilter lunchFilter = new LedgerFilter("2036-06", "2036-06-18", "food");
                ids[1] = repository.getEntries(lunchFilter).get(0).getId();
                assertEquals(1850, repository.getEntry(ids[1]).getAmountCents());
                awaitLedger(scenario, "¥2197.00", ids[1], ids[2]);
                onView(withId(R.id.food_category_chip)).perform(click());
                awaitLedger(scenario, "¥2197.00", ids[1]);

                onView(withText("月报午餐")).perform(click());
                awaitVisibleText(R.id.amount_input, "18.50");
                onView(withId(R.id.note_input)).perform(scrollTo(), replaceText("午餐演示"));
                onView(withId(R.id.save_entry_button)).perform(scrollTo(), click());
                awaitLedgerFocus(scenario);
                awaitLedger(scenario, "¥2197.00", ids[1]);
                onView(withText("午餐演示")).check(matches(isDisplayed()));
                assertEquals("午餐演示", repository.getEntry(ids[1]).getNote());

                onView(withId(R.id.nav_report_button)).perform(click());
                assertReport("2036-06", "¥2197.00", "¥2300.00", "¥103.00");
                onView(allOf(withId(R.id.expense_category_detail), withText("¥84.50 · 82%")))
                        .perform(scrollTo()).check(matches(isDisplayed()));
                onView(allOf(withId(R.id.expense_category_detail), withText("¥18.50 · 18%")))
                        .perform(scrollTo()).check(matches(isDisplayed()));

                onView(withId(R.id.report_next_month_button)).perform(scrollTo(), click());
                assertReport("2036-07", "¥0.00", "¥0.00", "¥0.00");
                onView(withId(R.id.report_no_expenses)).perform(scrollTo()).check(matches(isDisplayed()));
                onView(withId(R.id.nav_ledger_button)).perform(click());
                awaitLedgerFocus(scenario);
                awaitLedger(scenario, "¥2197.00", ids[1]);

                onView(withText("午餐演示")).perform(click());
                awaitVisibleText(R.id.amount_input, "18.50");
                onView(withId(R.id.delete_entry_button)).perform(scrollTo(), click());
                onView(withId(android.R.id.button2)).perform(click());
                assertEquals(1850, repository.getEntry(ids[1]).getAmountCents());
                onView(withId(R.id.delete_entry_button)).perform(scrollTo(), click());
                onView(withId(android.R.id.button1)).perform(click());
                awaitLedger(scenario, "¥2215.50");

                onView(withId(R.id.nav_report_button)).perform(click());
                assertReport("2036-06", "¥2215.50", "¥2300.00", "¥84.50");
                onView(allOf(withId(R.id.expense_category_detail), withText("¥84.50 · 100%")))
                        .perform(scrollTo()).check(matches(isDisplayed()));
            }
        } finally {
            for (long id : ids) {
                repository.deleteEntry(id);
            }
            repository.close();
        }
    }

    @Test
    public void restoresCombinedFiltersAndResetsEachConditionIndependently() {
        Context context = ApplicationProvider.getApplicationContext();
        SqliteLedgerRepository repository = new SqliteLedgerRepository(context);
        long[] ids = new long[4];
        try {
            ids[0] = repository.insertEntry(new LedgerEntry(0, TransactionType.EXPENSE,
                    100, "food", "2032-02-01", null));
            ids[1] = repository.insertEntry(new LedgerEntry(0, TransactionType.EXPENSE,
                    200, "food", "2032-02-29", null));
            ids[2] = repository.insertEntry(new LedgerEntry(0, TransactionType.INCOME,
                    800, "salary", "2032-02-29", null));
            ids[3] = repository.insertEntry(new LedgerEntry(0, TransactionType.EXPENSE,
                    400, "food", "2032-03-01", null));

            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
                onView(withId(R.id.food_category_chip)).perform(click());
                selectDate(2032, 2, 29);
                onView(withId(R.id.month_label)).check(matches(withText("2032年2月")));
                awaitLedger(scenario, "¥5.00", ids[1]);

                scenario.recreate();
                onView(withId(R.id.food_category_chip)).check(matches(isChecked()));
                onView(withId(R.id.date_filter_button)).check(matches(withText(
                        context.getString(R.string.ledger_date_filter_selected, "2032-02-29"))));
                awaitLedger(scenario, "¥5.00", ids[1]);

                onView(withId(R.id.nav_add_button)).perform(click());
                onView(withId(R.id.date_input)).check(matches(withText("2032/02/29")));
                pressBack();
                awaitLedgerFocus(scenario);

                onView(withId(R.id.clear_date_filter_button)).perform(click());
                onView(withId(R.id.food_category_chip)).check(matches(isChecked()));
                awaitLedger(scenario, "¥5.00", ids[1], ids[0]);

                selectDate(2032, 2, 29);
                onView(withId(R.id.all_category_chip)).perform(click());
                onView(withId(R.id.date_filter_button)).check(matches(withText(
                        context.getString(R.string.ledger_date_filter_selected, "2032-02-29"))));
                awaitLedger(scenario, "¥5.00", ids[2], ids[1]);

                onView(withId(R.id.food_category_chip)).perform(click());
                onView(withId(R.id.next_month_button)).perform(click());
                onView(withId(R.id.month_label)).check(matches(withText("2032年3月")));
                onView(withId(R.id.date_filter_button)).check(matches(withText(R.string.ledger_date_filter_all)));
                onView(withId(R.id.food_category_chip)).check(matches(isChecked()));
                awaitLedger(scenario, "¥-4.00", ids[3]);

                selectDate(2032, 3, 2);
                awaitLedger(scenario, "¥-4.00");
                onView(withId(R.id.empty_state)).check(matches(withText(R.string.empty_filtered_ledger)));
                onView(withId(R.id.empty_state)).check(matches(isDisplayed()));
                onView(withId(R.id.nav_add_button)).check(matches(isDisplayed()));
            }
        } finally {
            for (long id : ids) {
                repository.deleteEntry(id);
            }
            repository.close();
        }
    }

    private static void selectDate(int year, int month, int day) {
        onView(withId(R.id.date_filter_button)).perform(click());
        onView(isAssignableFrom(DatePicker.class)).perform(new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isAssignableFrom(DatePicker.class);
            }

            @Override
            public String getDescription() {
                return "选择日期";
            }

            @Override
            public void perform(UiController uiController, View view) {
                ((DatePicker) view).updateDate(year, month - 1, day);
            }
        });
        onView(withId(android.R.id.button1)).perform(click());
    }

    private static void assertReport(String month, String balance, String income, String expense) {
        Context context = ApplicationProvider.getApplicationContext();
        onView(withId(R.id.report_month_label)).check(matches(withText(
                com.example.homework.ui.LedgerMonth.display(month))));
        awaitVisibleText(R.id.report_balance_amount, balance);
        onView(withId(R.id.report_income_amount)).check(matches(withText(
                context.getString(R.string.ledger_income_amount, income))));
        onView(withId(R.id.report_expense_amount)).check(matches(withText(
                context.getString(R.string.ledger_expense_amount, expense))));
    }

    private static void awaitVisibleText(int viewId, String expected) {
        onView(withId(viewId)).perform(new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isAssignableFrom(TextView.class);
            }

            @Override
            public String getDescription() {
                return "等待金额显示为 " + expected;
            }

            @Override
            public void perform(UiController uiController, View view) {
                TextView field = (TextView) view;
                long deadline = SystemClock.uptimeMillis() + 5000;
                while ((!field.isShown() || !expected.contentEquals(field.getText()))
                        && SystemClock.uptimeMillis() < deadline) {
                    uiController.loopMainThreadForAtLeast(50);
                }
                assertTrue(getDescription(), field.isShown() && expected.contentEquals(field.getText()));
            }
        });
    }

    private static void awaitLedgerFocus(ActivityScenario<MainActivity> scenario) {
        AtomicBoolean hasFocus = new AtomicBoolean();
        long deadline = SystemClock.uptimeMillis() + 5000;
        do {
            scenario.onActivity(activity -> hasFocus.set(activity.hasWindowFocus()));
            if (hasFocus.get()) {
                return;
            }
            SystemClock.sleep(50);
        } while (SystemClock.uptimeMillis() < deadline);
        assertTrue("首页应重新获得窗口焦点", hasFocus.get());
    }

    private static void awaitLedger(ActivityScenario<MainActivity> scenario, String balance, long... ids) {
        AtomicBoolean matches = new AtomicBoolean();
        long deadline = SystemClock.uptimeMillis() + 5000;
        do {
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.ledger_list);
                TextView amount = activity.findViewById(R.id.balance_amount);
                RecyclerView.Adapter<?> adapter = list == null ? null : list.getAdapter();
                View statusPanel = activity.findViewById(R.id.ledger_status_panel);
                matches.set(false);
                // 页头使用负数稳定 ID，流水使用 SQLite 自增正数 ID。
                int headerCount = 0;
                if (adapter != null) {
                    while (headerCount < adapter.getItemCount()
                            && adapter.getItemId(headerCount) < 0) {
                        headerCount++;
                    }
                }
                if (adapter == null || adapter.getItemCount() != ids.length + headerCount
                        || headerCount != 3
                        || amount == null || !balance.contentEquals(amount.getText())
                        || statusPanel == null || (ids.length > 0 && statusPanel.isShown())) {
                    return;
                }
                for (int index = 0; index < ids.length; index++) {
                    if (adapter.getItemId(index + headerCount) != ids[index]) {
                        return;
                    }
                }
                matches.set(true);
            });
            if (matches.get()) {
                return;
            }
            SystemClock.sleep(50);
        } while (SystemClock.uptimeMillis() < deadline);
        assertTrue("列表应显示预期流水，整月结余应为 " + balance, matches.get());
    }
}
