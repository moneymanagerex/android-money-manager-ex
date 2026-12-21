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

import android.content.Context;
import android.database.Cursor;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.cursoradapter.widget.CursorAdapter;

import com.money.manager.ex.R;
import com.money.manager.ex.core.UIHelper;
import com.money.manager.ex.currency.CurrencyService;
import com.money.manager.ex.database.QueryMobileData;

import java.util.List;

import info.javaperformance.money.MoneyFactory;

/**
 * Adapter for the "Spending by category over time" report.
 * One row per category: the total (fixed column), the month cells, then the monthly average.
 */
public class CategoryOverTimeAdapter
        extends CursorAdapter {

    /** Called when the user taps a category (monthIndex = -1) or one of its month cells. */
    public interface OnCellClickListener {
        void onCellClick(long categoryId, String categoryName, int monthIndex);
    }

    private final LayoutInflater mInflater;
    private final SyncedHorizontalScrollView.Group mScrollGroup;
    private final OnCellClickListener mClickListener;
    private final CurrencyService mCurrencyService;
    private final int mCellWidth;
    private final int mSelectableBackground;
    private final int mColorNegative;
    private final int mColorPositive;
    private CategoryOverTimeTable mTable = new CategoryOverTimeTable(null);

    public CategoryOverTimeAdapter(Context context, SyncedHorizontalScrollView.Group scrollGroup,
                                   OnCellClickListener clickListener) {
        super(context, null, false);

        mInflater = LayoutInflater.from(context);
        mScrollGroup = scrollGroup;
        mClickListener = clickListener;
        mCurrencyService = new CurrencyService(context.getApplicationContext());
        mCellWidth = context.getResources().getDimensionPixelSize(R.dimen.report_category_over_time_cell_width);

        TypedValue outValue = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);
        mSelectableBackground = outValue.resourceId;

        UIHelper uiHelper = new UIHelper(context);
        mColorNegative = ContextCompat.getColor(context, uiHelper.resolveAttribute(R.attr.holo_red_color_theme));
        mColorPositive = ContextCompat.getColor(context, uiHelper.resolveAttribute(R.attr.holo_green_color_theme));
    }

    public void setTable(CategoryOverTimeTable table) {
        mTable = table;
    }

    /** Creates a row view (also used for the header and the footer of the list). */
    public View createRowView(ViewGroup parent) {
        View view = mInflater.inflate(R.layout.item_report_category_over_time, parent, false);
        mScrollGroup.register(view.findViewById(R.id.scrollViewCells));
        return view;
    }

    @Override
    public View newView(Context context, Cursor cursor, ViewGroup parent) {
        return createRowView(parent);
    }

    @Override
    public void bindView(View view, Context context, Cursor cursor) {
        final long categoryId = cursor.getLong(cursor.getColumnIndexOrThrow(QueryMobileData.CATEGID));
        String category = cursor.getString(cursor.getColumnIndexOrThrow(QueryMobileData.Category));
        final String categoryName = category;
        if (TextUtils.isEmpty(category)) {
            category = context.getString(R.string.empty_category);
        }

        TextView categoryView = view.findViewById(R.id.textViewCategory);
        categoryView.setText(category);
        categoryView.setTypeface(null, TextUtils.isEmpty(categoryName) ? Typeface.ITALIC : Typeface.BOLD);
        categoryView.setOnClickListener(v -> mClickListener.onCellClick(categoryId, categoryName, -1));

        int monthCount = mTable.getMonthCount();
        double[] amounts = readMonthAmounts(cursor, monthCount);
        double total = CategoryOverTimeTable.rowTotal(amounts);

        TextView totalView = view.findViewById(R.id.textViewTotal);
        setAmount(totalView, total, Typeface.BOLD);
        totalView.setOnClickListener(v -> mClickListener.onCellClick(categoryId, categoryName, -1));

        LinearLayout cells = ensureCells(view, monthCount + 1);
        for (int i = 0; i < monthCount; i++) {
            final int monthIndex = i;
            TextView cell = (TextView) cells.getChildAt(i);
            setAmount(cell, amounts[i], Typeface.NORMAL);
            cell.setClickable(true);
            cell.setBackgroundResource(mSelectableBackground);
            cell.setOnClickListener(v -> mClickListener.onCellClick(categoryId, categoryName, monthIndex));
        }
        TextView averageCell = (TextView) cells.getChildAt(monthCount);
        averageCell.setOnClickListener(null);
        averageCell.setClickable(false);
        averageCell.setBackground(null);
        setAmount(averageCell, mTable.getAverage(total), Typeface.ITALIC);

        mScrollGroup.align(view.findViewById(R.id.scrollViewCells));
    }

    /** Header: "Category", "Total", the month names, "Average". */
    public void bindHeader(View view, List<String> monthLabels, Context context) {
        TextView categoryView = view.findViewById(R.id.textViewCategory);
        categoryView.setText(R.string.category);
        categoryView.setTypeface(null, Typeface.BOLD);

        setLabel(view.findViewById(R.id.textViewTotal), context.getString(R.string.total));

        LinearLayout cells = ensureCells(view, monthLabels.size() + 1);
        for (int i = 0; i < monthLabels.size(); i++) {
            setLabel((TextView) cells.getChildAt(i), monthLabels.get(i));
        }
        setLabel((TextView) cells.getChildAt(monthLabels.size()), context.getString(R.string.report_monthly_average));

        mScrollGroup.align(view.findViewById(R.id.scrollViewCells));
    }

    /** Footer: the total of each month, the grand total and the overall monthly average. */
    public void bindFooter(View view, Context context) {
        TextView categoryView = view.findViewById(R.id.textViewCategory);
        categoryView.setText(R.string.total);
        categoryView.setTypeface(null, Typeface.BOLD_ITALIC);

        double grandTotal = mTable.getGrandTotal();
        setAmount(view.findViewById(R.id.textViewTotal), grandTotal, Typeface.BOLD_ITALIC);

        int monthCount = mTable.getMonthCount();
        LinearLayout cells = ensureCells(view, monthCount + 1);
        for (int i = 0; i < monthCount; i++) {
            setAmount((TextView) cells.getChildAt(i), mTable.getMonthTotal(i), Typeface.BOLD_ITALIC);
        }
        setAmount((TextView) cells.getChildAt(monthCount), mTable.getAverage(grandTotal), Typeface.BOLD_ITALIC);

        mScrollGroup.align(view.findViewById(R.id.scrollViewCells));
    }

    /** Reads the month columns M0..Mn of the current row. A missing column counts as 0. */
    public static double[] readMonthAmounts(Cursor cursor, int monthCount) {
        double[] amounts = new double[monthCount];
        for (int i = 0; i < monthCount; i++) {
            int columnIndex = cursor.getColumnIndex(CategoryOverTimeTable.monthColumnName(i));
            amounts[i] = columnIndex >= 0 ? cursor.getDouble(columnIndex) : 0;
        }
        return amounts;
    }

    // Private

    private LinearLayout ensureCells(View rowView, int count) {
        LinearLayout cells = rowView.findViewById(R.id.layoutCells);
        Context context = rowView.getContext();
        while (cells.getChildCount() < count) {
            TextView cell = new TextView(context);
            cell.setLayoutParams(new LinearLayout.LayoutParams(mCellWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
            int padding = Math.round(4 * context.getResources().getDisplayMetrics().density);
            cell.setPadding(padding, padding, padding, padding);
            cell.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            cell.setSingleLine(true);
            cells.addView(cell);
        }
        while (cells.getChildCount() > count) {
            cells.removeViewAt(cells.getChildCount() - 1);
        }
        return cells;
    }

    private void setAmount(TextView cell, double amount, int typeface) {
        cell.setTypeface(null, typeface);
        if (amount == 0) {
            // Empty cell for months without transactions: easier to read.
            cell.setText("");
            return;
        }
        cell.setText(mCurrencyService.getCurrencyFormatted(mCurrencyService.getBaseCurrencyId(),
                MoneyFactory.fromDouble(amount)));
        cell.setTextColor(amount < 0 ? mColorNegative : mColorPositive);
    }

    private void setLabel(TextView cell, String text) {
        cell.setTypeface(null, Typeface.BOLD);
        cell.setText(text);
    }
}
