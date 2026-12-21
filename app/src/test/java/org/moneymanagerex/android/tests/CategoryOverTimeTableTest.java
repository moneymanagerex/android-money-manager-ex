/*
 * Copyright (C) 2012-2026 The Android Money Manager Ex Project Team
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 3
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.moneymanagerex.android.tests;

import com.money.manager.ex.reports.CategoryOverTimeTable;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CategoryOverTimeTableTest {

    private static final double DELTA = 0.001;

    private static Date date(int year, int month, int day) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year, month - 1, day);
        return calendar.getTime();
    }

    @Test
    public void monthsBetweenCrossesTheYearInOrder() {
        List<CategoryOverTimeTable.YearMonth> months =
                CategoryOverTimeTable.monthsBetween(date(2025, 11, 15), date(2026, 2, 3));

        assertEquals(4, months.size());
        assertEquals(2025, months.get(0).year);
        assertEquals(11, months.get(0).month);
        assertEquals(2025, months.get(1).year);
        assertEquals(12, months.get(1).month);
        assertEquals(2026, months.get(2).year);
        assertEquals(1, months.get(2).month);
        assertEquals(2026, months.get(3).year);
        assertEquals(2, months.get(3).month);
    }

    @Test
    public void monthsBetweenSameMonthGivesOneColumn() {
        List<CategoryOverTimeTable.YearMonth> months =
                CategoryOverTimeTable.monthsBetween(date(2026, 3, 1), date(2026, 3, 31));

        assertEquals(1, months.size());
        assertEquals(3, months.get(0).month);
    }

    @Test
    public void monthsBetweenFullYearGivesTwelveColumns() {
        assertEquals(12, CategoryOverTimeTable.monthsBetween(date(2026, 1, 1), date(2026, 12, 31)).size());
    }

    @Test
    public void monthsBetweenReversedOrMissingDatesGivesNoColumns() {
        assertTrue(CategoryOverTimeTable.monthsBetween(date(2026, 5, 1), date(2026, 4, 1)).isEmpty());
        assertTrue(CategoryOverTimeTable.monthsBetween(null, date(2026, 4, 1)).isEmpty());
        assertTrue(CategoryOverTimeTable.monthsBetween(date(2026, 4, 1), null).isEmpty());
    }

    @Test
    public void averageCountsAlsoTheMonthsWithoutTransactions() {
        // 300 spent in one month out of a 12-month period -> 25 a month
        assertEquals(25.0, CategoryOverTimeTable.average(300, 12), DELTA);
        assertEquals(0.0, CategoryOverTimeTable.average(300, 0), DELTA);
    }

    @Test
    public void rowAndColumnTotalsAddUp() {
        CategoryOverTimeTable table = new CategoryOverTimeTable(
                CategoryOverTimeTable.monthsBetween(date(2026, 1, 1), date(2026, 3, 31)));

        double[] food = {-100.50, 0, -80.25};
        double[] salary = {2000, 2000, 0};
        table.addRow(food);
        table.addRow(salary);

        assertEquals(-180.75, CategoryOverTimeTable.rowTotal(food), DELTA);
        assertEquals(4000.0, CategoryOverTimeTable.rowTotal(salary), DELTA);
        assertEquals(1899.50, table.getMonthTotal(0), DELTA);
        assertEquals(2000.0, table.getMonthTotal(1), DELTA);
        assertEquals(-80.25, table.getMonthTotal(2), DELTA);
        assertEquals(3819.25, table.getGrandTotal(), DELTA);
        assertEquals(-60.25, table.getAverage(CategoryOverTimeTable.rowTotal(food)), DELTA);

        table.reset();
        assertEquals(0.0, table.getMonthTotal(0), DELTA);
        assertEquals(0.0, table.getGrandTotal(), DELTA);
    }

    @Test
    public void shorterRowCountsMissingMonthsAsZero() {
        CategoryOverTimeTable table = new CategoryOverTimeTable(
                CategoryOverTimeTable.monthsBetween(date(2026, 1, 1), date(2026, 3, 31)));

        table.addRow(new double[]{-10});

        assertEquals(-10.0, table.getMonthTotal(0), DELTA);
        assertEquals(0.0, table.getMonthTotal(1), DELTA);
        assertEquals(-10.0, table.getGrandTotal(), DELTA);
    }

    @Test
    public void monthSumExpressionSelectsYearAndMonth() {
        String sql = CategoryOverTimeTable.monthSumExpression(
                new CategoryOverTimeTable.YearMonth(2026, 1), 0, "Year", "Month", "AmountBaseConvRate");

        assertEquals("SUM(CASE WHEN Year = 2026 AND Month = 1 THEN AmountBaseConvRate ELSE 0 END) AS M0", sql);
    }

    @Test
    public void categoryFilterKeepsChosenCategoriesAndTheirSubcategories() {
        assertEquals("(FullCatID LIKE '%:3:%' OR FullCatID LIKE '%:15:%')",
                CategoryOverTimeTable.categoryFilterSelection(Arrays.asList(3L, 15L), "FullCatID"));
        assertEquals("", CategoryOverTimeTable.categoryFilterSelection(Collections.<Long>emptyList(), "FullCatID"));
    }

    @Test
    public void categoryIdsAreSavedAndReadBack() {
        String saved = CategoryOverTimeTable.joinCategoryIds(Arrays.asList(3L, 15L, 22L));
        assertEquals("3,15,22", saved);
        assertEquals(Arrays.asList(3L, 15L, 22L), CategoryOverTimeTable.parseCategoryIds(saved));
        assertEquals(Arrays.asList(4L), CategoryOverTimeTable.parseCategoryIds("x, 4,"));
        assertTrue(CategoryOverTimeTable.parseCategoryIds("").isEmpty());
    }
}
