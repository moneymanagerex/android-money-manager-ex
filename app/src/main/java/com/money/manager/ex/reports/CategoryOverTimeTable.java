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
package com.money.manager.ex.reports;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * Month columns and totals of the "Spending by category over time" report.
 * Plain Java (no Android classes), so it can be unit tested.
 */
public final class CategoryOverTimeTable {

    /** Prefix of the SQL alias of a month column: M0, M1, ... */
    public static final String MONTH_COLUMN_PREFIX = "M";
    /** SQL alias of the row total. */
    public static final String TOTAL_COLUMN = "TOTAL";

    /** One month of the report period. */
    public static final class YearMonth {
        public final int year;
        /** 1 = January ... 12 = December */
        public final int month;

        public YearMonth(int year, int month) {
            this.year = year;
            this.month = month;
        }
    }

    private final List<YearMonth> months;
    private final double[] monthTotals;
    private double grandTotal;

    public CategoryOverTimeTable(List<YearMonth> months) {
        this.months = months == null
                ? Collections.<YearMonth>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(months));
        this.monthTotals = new double[this.months.size()];
    }

    /**
     * All the months touched by the period, in order. Both ends included.
     * Returns an empty list if a date is missing or the period is reversed.
     */
    public static List<YearMonth> monthsBetween(Date from, Date to) {
        List<YearMonth> result = new ArrayList<>();
        if (from == null || to == null || from.after(to)) return result;

        Calendar cursor = Calendar.getInstance();
        cursor.setTime(from);
        int year = cursor.get(Calendar.YEAR);
        int month = cursor.get(Calendar.MONTH) + 1;

        Calendar end = Calendar.getInstance();
        end.setTime(to);
        int endYear = end.get(Calendar.YEAR);
        int endMonth = end.get(Calendar.MONTH) + 1;

        while (year < endYear || (year == endYear && month <= endMonth)) {
            result.add(new YearMonth(year, month));
            month++;
            if (month > 12) {
                month = 1;
                year++;
            }
        }
        return result;
    }

    /** SQL alias of the month column at the given position. */
    public static String monthColumnName(int index) {
        return MONTH_COLUMN_PREFIX + index;
    }

    /**
     * SQL expression that sums the amount of one month, e.g.
     * {@code SUM(CASE WHEN Year = 2026 AND Month = 1 THEN AmountBaseConvRate ELSE 0 END) AS M0}
     */
    public static String monthSumExpression(YearMonth yearMonth, int index,
                                            String yearColumn, String monthColumn, String amountColumn) {
        return "SUM(CASE WHEN " + yearColumn + " = " + yearMonth.year
                + " AND " + monthColumn + " = " + yearMonth.month
                + " THEN " + amountColumn + " ELSE 0 END) AS " + monthColumnName(index);
    }

    /** Average over all the months of the period, also the months without transactions. */
    public static double average(double total, int monthCount) {
        if (monthCount <= 0) return 0;
        return total / monthCount;
    }

    public static double rowTotal(double[] monthAmounts) {
        double total = 0;
        if (monthAmounts == null) return total;
        for (double amount : monthAmounts) {
            total += amount;
        }
        return total;
    }

    /** Reads the saved category filter ("3,15,22"). Invalid parts are skipped. */
    public static List<Long> parseCategoryIds(String raw) {
        List<Long> result = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return result;
        for (String part : raw.split(",")) {
            try {
                result.add(Long.parseLong(part.trim()));
            } catch (NumberFormatException ignored) {
                // skip
            }
        }
        return result;
    }

    public static String joinCategoryIds(List<Long> ids) {
        StringBuilder builder = new StringBuilder();
        for (Long id : ids) {
            if (builder.length() > 0) builder.append(',');
            builder.append(id);
        }
        return builder.toString();
    }

    /**
     * SQL condition that keeps only the chosen categories and their subcategories,
     * using the FullCatID path (":1:5:"). Empty when no category is chosen (= all).
     */
    public static String categoryFilterSelection(List<Long> categoryIds, String fullCatIdColumn) {
        if (categoryIds == null || categoryIds.isEmpty()) return "";
        StringBuilder builder = new StringBuilder("(");
        for (int i = 0; i < categoryIds.size(); i++) {
            if (i > 0) builder.append(" OR ");
            builder.append(fullCatIdColumn).append(" LIKE '%:").append(categoryIds.get(i)).append(":%'");
        }
        return builder.append(")").toString();
    }

    public List<YearMonth> getMonths() {
        return months;
    }

    public int getMonthCount() {
        return months.size();
    }

    /** Clears the column totals before reading the rows again. */
    public void reset() {
        for (int i = 0; i < monthTotals.length; i++) {
            monthTotals[i] = 0;
        }
        grandTotal = 0;
    }

    /** Adds one category row to the column totals. Missing months count as 0. */
    public void addRow(double[] monthAmounts) {
        if (monthAmounts == null) return;
        int count = Math.min(monthAmounts.length, monthTotals.length);
        for (int i = 0; i < count; i++) {
            monthTotals[i] += monthAmounts[i];
            grandTotal += monthAmounts[i];
        }
    }

    public double getMonthTotal(int index) {
        return monthTotals[index];
    }

    public double getGrandTotal() {
        return grandTotal;
    }

    public double getAverage(double total) {
        return average(total, getMonthCount());
    }
}
