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

import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteQueryBuilder;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.lifecycle.Lifecycle;
import androidx.loader.content.Loader;

import com.money.manager.ex.R;
import com.money.manager.ex.core.TransactionTypes;
import com.money.manager.ex.database.QueryMobileData;
import com.money.manager.ex.nestedcategory.NestedCategoryEntity;
import com.money.manager.ex.nestedcategory.QueryNestedCategory;
import com.money.manager.ex.search.CategorySub;
import com.money.manager.ex.search.SearchActivity;
import com.money.manager.ex.search.SearchParameters;
import com.money.manager.ex.settings.AppSettings;
import com.money.manager.ex.settings.LookAndFeelSettings;
import com.money.manager.ex.utils.MmxDate;

import org.parceler.Parcels;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * "Spending by category over time" report: one row per category, one column per month
 * of the selected period, then the total and the monthly average.
 */
public class CategoriesOverTimeReportFragment
        extends BaseReportFragment {

    private static final String TYPE_BOTH = "";

    private SyncedHorizontalScrollView.Group mScrollGroup;
    private CategoryOverTimeAdapter mAdapter;
    private CategoryOverTimeTable mTable = new CategoryOverTimeTable(null);
    private View mHeaderView;
    private View mFooterView;
    /** TransactionTypes.Withdrawal / Deposit name, or TYPE_BOTH. */
    private String mTypeFilter = TransactionTypes.Withdrawal.name();
    /** The period really used by the query (the menu may say "all time"). */
    private Date mPeriodFrom;
    private Date mPeriodTo;

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        setListAdapter(null);
        setSearchMenuVisible(false);

        mTypeFilter = getSettings().get(getTypeFilterPrefKey(), TransactionTypes.Withdrawal.name());

        mScrollGroup = new SyncedHorizontalScrollView.Group();
        mAdapter = new CategoryOverTimeAdapter(getActivity(), mScrollGroup, this::onCellClick);

        mHeaderView = mAdapter.createRowView(getListView());
        getListView().addHeaderView(mHeaderView, null, false);
        mFooterView = mAdapter.createRowView(getListView());

        setListAdapter(mAdapter);

        super.onActivityCreated(savedInstanceState);
    }

    @Override
    public String getSubTitle() {
        return null;
    }

    @Override
    protected void addCustomMenuProviders(MenuHost menuHost) {
        super.addCustomMenuProviders(menuHost);

        menuHost.addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                // A column per month: "all time" could make the table huge, so it is not offered.
                MenuItem allTime = menu.findItem(R.id.menu_all_time);
                if (allTime != null) allTime.setVisible(false);

                // Report settings in the gear menu, under the account filter:
                // Expenses / Income / Expenses and income, then Categories.
                // (Android does not allow a submenu inside a submenu, so the items are added directly.)
                MenuItem gear = menu.findItem(R.id.menu_account_filter);
                Menu target = gear != null && gear.hasSubMenu() ? gear.getSubMenu() : menu;

                target.add(R.id.menu_category_over_time_type_group, R.id.menu_category_over_time_expenses,
                        200, R.string.expenses);
                target.add(R.id.menu_category_over_time_type_group, R.id.menu_category_over_time_income,
                        201, R.string.income);
                target.add(R.id.menu_category_over_time_type_group, R.id.menu_category_over_time_both,
                        202, R.string.category_over_time_expenses_and_income);
                target.setGroupCheckable(R.id.menu_category_over_time_type_group, true, true);

                MenuItem selected = target.findItem(getTypeMenuItemId());
                if (selected != null) selected.setChecked(true);

                int selectedCategories = getSelectedCategoryIds().size();
                String categoriesTitle = getString(R.string.categories)
                        + (selectedCategories > 0 ? " (" + selectedCategories + ")" : "");
                // Own group: the account filter items (group 0) are single-choice radio items.
                target.add(R.id.menu_category_over_time_categories_group, R.id.menu_category_over_time_categories,
                        310, categoriesTitle);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem item) {
                String type;
                int itemId = item.getItemId();
                if (itemId == R.id.menu_category_over_time_categories) {
                    showCategorySelectionDialog();
                    return true;
                }
                if (itemId == R.id.menu_category_over_time_expenses) {
                    type = TransactionTypes.Withdrawal.name();
                } else if (itemId == R.id.menu_category_over_time_income) {
                    type = TransactionTypes.Deposit.name();
                } else if (itemId == R.id.menu_category_over_time_both) {
                    type = TYPE_BOTH;
                } else {
                    return false;
                }
                item.setChecked(true);
                mTypeFilter = type;
                getSettings().set(getTypeFilterPrefKey(), type);
                startLoader(new Bundle());
                return true;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    @Override
    protected String prepareQuery(String whereClause) {
        resolvePeriod();

        mTable = new CategoryOverTimeTable(CategoryOverTimeTable.monthsBetween(mPeriodFrom, mPeriodTo));
        mAdapter.setTable(mTable);
        mAdapter.bindHeader(mHeaderView, buildMonthLabels(), requireContext());

        List<String> projection = new ArrayList<>();
        projection.add(QueryMobileData.CATEGID + " AS _id");
        projection.add(QueryMobileData.CATEGID);
        projection.add(QueryMobileData.Category);
        List<CategoryOverTimeTable.YearMonth> months = mTable.getMonths();
        for (int i = 0; i < months.size(); i++) {
            projection.add(CategoryOverTimeTable.monthSumExpression(months.get(i), i,
                    QueryMobileData.Year, QueryMobileData.Month, QueryMobileData.AmountBaseConvRate));
        }
        projection.add("SUM(" + QueryMobileData.AmountBaseConvRate + ") AS " + CategoryOverTimeTable.TOTAL_COLUMN);

        String selection = CategoriesReportFragment.buildCategoryReportSelection();
        // Always limit the query to the period of the columns.
        selection += " AND " + ReportDateRangeSupport.buildWhereClause(mPeriodFrom, mPeriodTo, QueryMobileData.Date);
        String accountFilterSelection = getAccountFilterSelection(QueryMobileData.ACCOUNTID);
        if (!TextUtils.isEmpty(accountFilterSelection)) {
            selection += " AND " + accountFilterSelection;
        }
        String categoryFilterSelection = CategoryOverTimeTable.categoryFilterSelection(
                getSelectedCategoryIds(), QueryMobileData.FULLCATID);
        if (!TextUtils.isEmpty(categoryFilterSelection)) {
            selection += " AND " + categoryFilterSelection;
        }
        if (!TextUtils.isEmpty(whereClause)) {
            selection += " AND " + whereClause;
        }

        String groupBy = QueryMobileData.CATEGID + ", " + QueryMobileData.Category;

        String having = null;
        if (TransactionTypes.Withdrawal.name().equals(mTypeFilter)) {
            having = "SUM(" + QueryMobileData.AmountBaseConvRate + ") < 0";
        } else if (TransactionTypes.Deposit.name().equals(mTypeFilter)) {
            having = "SUM(" + QueryMobileData.AmountBaseConvRate + ") > 0";
        }

        SQLiteQueryBuilder builder = new SQLiteQueryBuilder();
        builder.setTables(new QueryMobileData(getContext()).getSource());
        return builder.buildQuery(projection.toArray(new String[0]), selection, groupBy, having,
                QueryMobileData.Category, null);
    }

    @Override
    public void onLoadFinished(Loader<Cursor> loader, Cursor data) {
        super.onLoadFinished(loader, data);

        if (loader.getId() != ID_LOADER || data == null) return;

        mTable.reset();
        data.moveToPosition(-1);
        while (data.moveToNext()) {
            mTable.addRow(CategoryOverTimeAdapter.readMonthAmounts(data, mTable.getMonthCount()));
        }
        mAdapter.bindFooter(mFooterView, requireContext());

        getListView().removeFooterView(mFooterView);
        if (data.getCount() > 0) {
            getListView().addFooterView(mFooterView, null, false);
        }
    }

    // Private

    /** The period of the menu; when it is open ("all time"), the current year. */
    private void resolvePeriod() {
        MmxDate today = MmxDate.newDate();
        mPeriodFrom = mDateFrom != null
                ? mDateFrom
                : new MmxDate(today.toDate()).firstMonthOfYear().firstDayOfMonth().toDate();
        mPeriodTo = mDateTo != null
                ? mDateTo
                : new MmxDate(today.toDate()).lastMonthOfYear().lastDayOfMonth().toDate();
    }

    private List<String> buildMonthLabels() {
        SimpleDateFormat format = new SimpleDateFormat("MMM yy", Locale.getDefault());
        Calendar calendar = Calendar.getInstance();
        List<String> labels = new ArrayList<>();
        for (CategoryOverTimeTable.YearMonth yearMonth : mTable.getMonths()) {
            calendar.clear();
            calendar.set(yearMonth.year, yearMonth.month - 1, 1);
            labels.add(format.format(calendar.getTime()));
        }
        return labels;
    }

    private void onCellClick(long categoryId, String categoryName, int monthIndex) {
        Date from = mPeriodFrom;
        Date to = mPeriodTo;
        if (monthIndex >= 0 && monthIndex < mTable.getMonthCount()) {
            CategoryOverTimeTable.YearMonth yearMonth = mTable.getMonths().get(monthIndex);
            Calendar calendar = Calendar.getInstance();
            calendar.clear();
            calendar.set(yearMonth.year, yearMonth.month - 1, 1);
            Date monthStart = calendar.getTime();
            calendar.set(Calendar.DAY_OF_MONTH, calendar.getActualMaximum(Calendar.DAY_OF_MONTH));
            Date monthEnd = calendar.getTime();
            // A month at the edge of the period may be only partly inside it.
            if (monthStart.after(from)) from = monthStart;
            if (monthEnd.before(to)) to = monthEnd;
        }

        CategorySub category = new CategorySub();
        category.categId = categoryId;
        category.categName = categoryName;

        SearchParameters parameters = new SearchParameters();
        parameters.category = category;
        parameters.dateFrom = from;
        parameters.dateTo = to;
        parameters.accountFilterWhere = getAccountFilterSelection(QueryMobileData.ACCOUNTID);

        Intent intent = new Intent(getActivity(), SearchActivity.class);
        intent.putExtra(SearchActivity.EXTRA_SEARCH_PARAMETERS, Parcels.wrap(parameters));
        intent.setAction(Intent.ACTION_INSERT);
        startActivity(intent);
    }

    /**
     * Lets the user choose some categories. A chosen category also brings its subcategories.
     * No category chosen = all categories.
     */
    private void showCategorySelectionDialog() {
        List<NestedCategoryEntity> categories = new QueryNestedCategory(requireContext())
                .getNestedCategoryEntities(null, QueryNestedCategory.CATEGNAME);
        List<Long> selectedIds = getSelectedCategoryIds();

        final long[] ids = new long[categories.size()];
        final CharSequence[] names = new CharSequence[categories.size()];
        final boolean[] checked = new boolean[categories.size()];
        for (int i = 0; i < categories.size(); i++) {
            ids[i] = categories.get(i).getCategoryId();
            names[i] = categories.get(i).getCategoryName();
            checked[i] = selectedIds.contains(ids[i]);
        }

        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.categories)
                .setMultiChoiceItems(names, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    List<Long> chosen = new ArrayList<>();
                    for (int i = 0; i < ids.length; i++) {
                        if (checked[i]) chosen.add(ids[i]);
                    }
                    saveSelectedCategoryIds(chosen);
                })
                .setNeutralButton(R.string.category_over_time_all_categories,
                        (dialog, which) -> saveSelectedCategoryIds(new ArrayList<>()))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private List<Long> getSelectedCategoryIds() {
        return CategoryOverTimeTable.parseCategoryIds(getSettings().get(getCategoriesPrefKey(), ""));
    }

    private void saveSelectedCategoryIds(List<Long> ids) {
        getSettings().set(getCategoriesPrefKey(), CategoryOverTimeTable.joinCategoryIds(ids));
        requireActivity().invalidateOptionsMenu();
        startLoader(new Bundle());
    }

    private String getCategoriesPrefKey() {
        return getClass().getSimpleName() + ":Categories";
    }

    private int getTypeMenuItemId() {
        if (TransactionTypes.Withdrawal.name().equals(mTypeFilter)) {
            return R.id.menu_category_over_time_expenses;
        } else if (TransactionTypes.Deposit.name().equals(mTypeFilter)) {
            return R.id.menu_category_over_time_income;
        }
        return R.id.menu_category_over_time_both;
    }

    private LookAndFeelSettings getSettings() {
        return new AppSettings(requireContext()).getLookAndFeelSettings();
    }

    private String getTypeFilterPrefKey() {
        return getClass().getSimpleName() + ":TypeFilter";
    }
}
