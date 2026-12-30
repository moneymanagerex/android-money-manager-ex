package org.moneymanagerex.android.tests;

import com.money.manager.ex.datalayer.BudgetRepository;
import com.money.manager.ex.utils.MmxDate;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.Calendar;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
public class BudgetNameTests {

    @Test
    public void lastDaysOfDecemberUseTheirOwnYear() {
        // The week of 2027-01-01 starts on 2026-12-27, so a week-year pattern gives 2027 here.
        MmxDate date = new MmxDate(2026, Calendar.DECEMBER, 28);
        assertEquals("2026-12", BudgetRepository.getMonthlyBudgetName(date));
        assertEquals("2026", BudgetRepository.getYearlyBudgetName(date));

        date = new MmxDate(2025, Calendar.DECEMBER, 31);
        assertEquals("2025-12", BudgetRepository.getMonthlyBudgetName(date));
        assertEquals("2025", BudgetRepository.getYearlyBudgetName(date));
    }

    @Test
    public void firstDaysOfJanuaryUseTheirOwnYear() {
        MmxDate date = new MmxDate(2027, Calendar.JANUARY, 1);
        assertEquals("2027-01", BudgetRepository.getMonthlyBudgetName(date));
        assertEquals("2027", BudgetRepository.getYearlyBudgetName(date));
    }
}
