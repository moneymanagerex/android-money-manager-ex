/*
 * Copyright (C) 2012-2018 The Android Money Manager Ex Project Team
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
package com.money.manager.ex.common;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.SparseBooleanArray;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.cursoradapter.widget.CursorAdapter;
import androidx.lifecycle.Lifecycle;
import androidx.loader.app.LoaderManager;
import androidx.loader.content.Loader;

import com.mikepenz.google_material_typeface_library.GoogleMaterial;
import com.money.manager.ex.Constants;
import com.money.manager.ex.R;
import com.money.manager.ex.adapter.AllDataAdapter;
import com.money.manager.ex.adapter.AllDataAdapter.TypeCursor;
import com.money.manager.ex.core.ExportToCsvFile;
import com.money.manager.ex.core.TransactionTypes;
import com.money.manager.ex.core.UIHelper;
import com.money.manager.ex.currency.CurrencyService;
import com.money.manager.ex.database.Dataset;
import com.money.manager.ex.database.ITransactionEntity;
import com.money.manager.ex.database.QueryAllData;
import com.money.manager.ex.database.QueryMobileData;
import com.money.manager.ex.datalayer.AccountTransactionRepository;
import com.money.manager.ex.datalayer.Select;
import com.money.manager.ex.datalayer.SplitCategoryRepository;
import com.money.manager.ex.datalayer.TaglinkRepository;
import com.money.manager.ex.domainmodel.AccountTransaction;
import com.money.manager.ex.domainmodel.RefType;
import com.money.manager.ex.domainmodel.SplitCategory;
import com.money.manager.ex.home.DrawerMenuItem;
import com.money.manager.ex.home.DrawerMenuItemAdapter;
import com.money.manager.ex.investment.InvestmentTransactionEditActivity;
import com.money.manager.ex.search.SearchActivity;
import com.money.manager.ex.servicelayer.qif.QifExport;
import com.money.manager.ex.settings.AppSettings;
import com.money.manager.ex.transactions.CheckingTransactionEditActivity;
import com.money.manager.ex.transactions.EditTransactionActivityConstants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import info.javaperformance.money.Money;
import info.javaperformance.money.MoneyFactory;
import timber.log.Timber;

/**
 * Fragment that displays the transactions.
 */
public class AllDataListFragment
        extends BaseListFragment
        implements LoaderManager.LoaderCallbacks<Cursor>, IAllDataMultiChoiceModeListenerCallbacks {

    private static final String ARG_ACCOUNT_ID = "AccountId";
    private static final String ARG_SHOW_FLOATING_BUTTON = "ShowFloatingButton";
    private static final String ARG_USE_MOBILE_DATA = "UseMobileData";

    private static final int SORT_BY_DATE_DESC = 0;
    private static final int SORT_BY_DATE_ASC = 1;

    public static final int ID_LOADER_ALL_DATA_DETAIL = 1;

    public static final String KEY_ARGUMENTS_WHERE = "SearchResultFragment:ArgumentsWhere";
    public static final String KEY_ARGUMENTS_SORT = "SearchResultFragment:ArgumentsSort";

    public long accountId = Constants.NOT_SET;
    private LinearLayout footer;
    private LoaderManager.LoaderCallbacks<Cursor> mSearResultFragmentLoaderCallbacks;
    private boolean mAutoStarLoader = true;
    private boolean mShowHeader = false;
    private boolean mShowBalance = false;
    private AllDataMultiChoiceModeListener mMultiChoiceModeListener;
    private OnSelectionChangedListener mSelectionChangedListener;
    private Long mSelectionCurrencyId;
    private View mListHeader = null;
    private Bundle mArguments;
    private boolean mShowFooter = false;
    private PinnedDateHeader mPinnedDateHeader;

    public static AllDataListFragment newInstance(long accountId) {
        return newInstance(accountId, true, false);
    }

    public static AllDataListFragment newInstance(long accountId, boolean showFloatingButton) {
        return newInstance(accountId, showFloatingButton, false);
    }

    /**
     * Create a new instance of AllDataListFragment with accountId params
     *
     * @param accountId Id of account to display. If generic shown set -1
     * @return new instance AllDataListFragment
     */
    public static AllDataListFragment newInstance(long accountId, boolean showFloatingButton, boolean useMobileData) {
        AllDataListFragment fragment = new AllDataListFragment();

        Bundle args = new Bundle();
        args.putLong(ARG_ACCOUNT_ID, accountId);
        args.putBoolean(ARG_SHOW_FLOATING_BUTTON, showFloatingButton);
        args.putBoolean(ARG_USE_MOBILE_DATA, useMobileData);
        fragment.setArguments(args);

        return fragment;
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        setEmptyText(getString(R.string.no_data));
        setListShown(false);

        // Read arguments
        assert getArguments() != null;
        this.accountId = getArguments().getLong(ARG_ACCOUNT_ID);

        // Read header indicator directly from the activity.
        // todo: make this a parameter or a property.
        if (getActivity() instanceof SearchActivity) {
            SearchActivity activity = (SearchActivity) getActivity();
            setShownHeader(activity.ShowAccountHeaders);
        }

        // create adapter for data.
        AllDataAdapter adapter = new AllDataAdapter(getActivity(), null, TypeCursor.ALLDATA);
        adapter.setAccountId(this.accountId);
        adapter.setShowAccountName(isShownHeader());
        adapter.setShowBalanceAmount(isShownBalance());
        adapter.setGroupByDate(isGroupByDateEnabled());

        // set multi-choice mode in the list view.
        mMultiChoiceModeListener = new AllDataMultiChoiceModeListener();
        mMultiChoiceModeListener.setListener(this);
        getListView().setChoiceMode(ListView.CHOICE_MODE_MULTIPLE_MODAL);
        getListView().setMultiChoiceModeListener(mMultiChoiceModeListener);

        // e item click
        getListView().setOnItemClickListener((parent, view, position, id) -> {
            if (getListAdapter() != null && getListAdapter() instanceof AllDataAdapter) {
                Cursor cursor = ((AllDataAdapter) getListAdapter()).getCursor();
                if (cursor.moveToPosition(position - (mListHeader != null ? 1 : 0))) {
                    startEditAccountTransactionActivity(cursor);
                }
            }
        });

        // Header and footer must be added before setAdapter().

        // Add a header to the list view if one exists.
        if (getListAdapter() == null) {
            if (mListHeader != null)
                getListView().addHeaderView(mListHeader);
        }
        if (this.mShowFooter) {
            renderFooter();
        }

        // set adapter
        setListAdapter(adapter);

        // register context menu
        registerForContextMenu(getListView());

        // set animation progress
        setListShown(false);

        boolean showAddButton = getArguments().getBoolean(ARG_SHOW_FLOATING_BUTTON);
        if (showAddButton) {
            // Show floating action button.
            setFabVisible(true);
        }

        // start loader if asked to do so by the caller.
        if (isAutoStarLoader()) {
            loadData();
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

//        // setHasOptionsMenu(true);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        return super.onCreateView(inflater, container, savedInstanceState);
    }


    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mPinnedDateHeader = new PinnedDateHeader(getListView(), view.findViewById(R.id.listContainer));

        // Get the MenuHost from the parent Activity
        MenuHost menuHost = requireActivity();
        // Add the MenuProvider to the MenuHost
        menuHost.addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                Activity activity = getActivity();
                if (activity == null) return;

                // Inflate the menu resource
                MenuItem itemExportToCsv = menu.findItem(R.id.menu_export_to_csv);
                if (itemExportToCsv != null) itemExportToCsv.setVisible(true);
                MenuItem itemSearch = menu.findItem(R.id.menu_search_transaction);

                if (itemSearch != null) {
                    itemSearch.setVisible(!activity.getClass().getSimpleName()
                            .equals(SearchActivity.class.getSimpleName()));
                }

                // show this on all transactions lists later?
                // show this menu only when on Search Activity for now.
                if (activity.getClass().getSimpleName().equals(SearchActivity.class.getSimpleName())) {
                    // Add default menu options. todo: check why this is executed twice.
                    // Includes menu item for .qif export
                    MenuItem qifExport = menu.findItem(R.id.menu_qif_export);
                    if (qifExport == null) {
                        menuInflater.inflate(R.menu.menu_alldata_operations, menu);
                    }

                    // add sort menu in transaction list
                    menuInflater.inflate(R.menu.menu_sort_transaction, menu);
                    if (new AppSettings(getContext()).getTransactionSort() == SORT_BY_DATE_ASC) {
                        menu.findItem(R.id.menu_sort_date_asc).setChecked(true);
                    } else {
                        menu.findItem(R.id.menu_sort_date_desc).setChecked(true);
                    }
                }
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                // Handle menu item clicks here
                int itemId = menuItem.getItemId();

                if (itemId == R.id.menu_export_to_csv) {
                    exportDataToCSVFile();
                    return true;
                }
                if (itemId == R.id.menu_qif_export) {
                    // export visible transactions.
                    exportToQif();
                }

                if (itemId == R.id.menu_sort_date_desc) {
                    menuItem.setChecked(true);
                    (new AppSettings(getContext())).setTransactionSort(SORT_BY_DATE_DESC);
                    updateSearchSortArguments();
                    // restart search
                    restartLoader();
                    return true;
                }
                if (itemId == R.id.menu_sort_date_asc) {
                    menuItem.setChecked(true);
                    (new AppSettings(getContext())).setTransactionSort(SORT_BY_DATE_ASC);
                    updateSearchSortArguments();
                    // restart search
                    restartLoader();
                    return true;
                }

                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

        // Loader event handlers

    @Override
    @NonNull
    public Loader<Cursor> onCreateLoader(int id, Bundle args) {
        if (getSearchResultFragmentLoaderCallbacks() != null)
            getSearchResultFragmentLoaderCallbacks().onCreateLoader(id, args);
        //animation
        setListShown(false);

        if (id == ID_LOADER_ALL_DATA_DETAIL) {// compose selection and sort
            String selection = "";
            if (args != null && args.containsKey(KEY_ARGUMENTS_WHERE)) {
                selection = args.getString(KEY_ARGUMENTS_WHERE);
            }
//                String[] whereParams = new String[0];
//                if (args != null && args.containsKey(KEY_ARGUMENTS_WHERE_PARAMS)) {
//                    ArrayList<String> whereParamsList = args.getStringArrayList(KEY_ARGUMENTS_WHERE_PARAMS);
//                    whereParams = whereParamsList.toArray(whereParams);
//                }

            boolean useMobileData = getArguments() != null && getArguments().getBoolean(ARG_USE_MOBILE_DATA, false);
            Dataset dataset;
            if (useMobileData) {
                dataset = new QueryMobileData(getActivity());
            } else {
                dataset = new QueryAllData(getActivity());
            }

            // set sort
            String sort = (args != null) ? args.getString(KEY_ARGUMENTS_SORT) : null;

            //#2810: Transaction list order is inconsistent for transactions created on the same day
            if (TextUtils.isEmpty(sort)) {
                String sortDirection = (new AppSettings(getContext())).getTransactionSort() == 0 ? "DESC" : "ASC";
                String dateCol = useMobileData ? QueryMobileData.Date : QueryAllData.Date;
                String idCol = useMobileData ? QueryMobileData.ID : QueryAllData.ID;
                sort = dateCol + " " + sortDirection + ", " + idCol + " " + sortDirection;
            }

            Select query = new Select(dataset.getAllColumns())
                    .where(selection)
                    .orderBy(sort);

            return new MmxCursorLoader(getActivity(), dataset.getUri(), query);
        }
        return null;
    }

    @Override
    public void onLoaderReset(@NonNull Loader<Cursor> loader) {
        LoaderManager.LoaderCallbacks<Cursor> parent = getSearchResultFragmentLoaderCallbacks();
        if (parent != null) parent.onLoaderReset(loader);

        //((CursorAdapter) getListAdapter()).swapCursor(null);
        ((CursorAdapter) getListAdapter()).changeCursor(null);
    }

    @Override
    public void onLoadFinished(@NonNull Loader<Cursor> loader, Cursor data) {
        LoaderManager.LoaderCallbacks<Cursor> parent = getSearchResultFragmentLoaderCallbacks();
        if (parent != null) parent.onLoadFinished(loader, data);

        if (loader.getId() == ID_LOADER_ALL_DATA_DETAIL) {// Transactions list loaded.
            AllDataAdapter adapter = (AllDataAdapter) getListAdapter();
//                adapter.swapCursor(data);
            adapter.changeCursor(data);
            if (isResumed()) {
                setListShown(true);
                if (data != null && data.getCount() <= 0 && getFloatingActionButton() != null)
                    setFabVisible(true);
            } else {
                setListShownNoAnimation(true);
            }

            // reset the transaction groups (account name collection)
            adapter.resetAccountHeaderIndexes();
            updateSelectionSummary();

            // Show totals
            if (this.mShowFooter) {
                try {
                    this.updateFooter(data);
                } catch (Exception e) {
                    Timber.e(e, "displaying footer");
                }
            }
        }
    }

    // End loader event handlers

    @Override
    public void onDestroy() {
        if (mMultiChoiceModeListener != null)
            mMultiChoiceModeListener.onDestroyActionMode(null);
        super.onDestroy();
    }

    @Override
    public void onResume() {
        super.onResume();

        // The setting may have been changed in the meantime.
        AllDataAdapter adapter = getAllDataAdapter();
        if (adapter != null && adapter.isGroupByDate() != isGroupByDateEnabled()) {
            adapter.setGroupByDate(!adapter.isGroupByDate());
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    public void onDestroyView() {
        mPinnedDateHeader = null;
        super.onDestroyView();
    }

    @Override
    protected void onListScrolled() {
        if (mPinnedDateHeader != null) mPinnedDateHeader.update(getAllDataAdapter());
    }

    @Override
    public void onStop() {
        super.onStop();
        try {
            MmxBaseFragmentActivity activity = (MmxBaseFragmentActivity) getActivity();
            if (activity != null) {
                ActionBar actionBar = activity.getSupportActionBar();
                if (actionBar != null) {
                    View customView = actionBar.getCustomView();
                    if (customView != null) {
                        actionBar.setCustomView(null);
                    }
                }
            }
        } catch (Exception e) {
            Timber.e(e, "stopping the all-data fragment");
        }
    }

    private void restartLoader() {
        LoaderManager.getInstance(this).restartLoader(ID_LOADER_ALL_DATA_DETAIL, getLatestArguments(), this);
    }

    private void updateSearchSortArguments() {
        Activity activity = getActivity();
        if (!(activity instanceof SearchActivity)) return;

        Bundle latestArguments = getLatestArguments();
        if (latestArguments == null || !latestArguments.containsKey(KEY_ARGUMENTS_SORT)) return;

        latestArguments.putString(KEY_ARGUMENTS_SORT, getSearchResultsSortOrder(requireContext()));
        setLatestArguments(latestArguments);
    }

    public static String getSearchResultsSortOrder(@NonNull Context context) {
        AppSettings settings = new AppSettings(context);
        String sortDirection = settings.getTransactionSort() == SORT_BY_DATE_DESC ? "DESC" : "ASC";

        if (settings.getSearchResultsGroupByAccount()) {
            return QueryAllData.TOACCOUNTID + ", " + QueryAllData.Date + " " + sortDirection
                    + ", " + QueryAllData.TransactionType + ", " + QueryAllData.ID + " " + sortDirection;
        }

        return QueryAllData.Date + " " + sortDirection + ", " + QueryAllData.ID + " " + sortDirection;
    }

    @Override
    public String getSubTitle() {
        return null;
    }

    @Override
    public void onFloatingActionButtonClicked() {
        startEditAccountTransactionActivity();
    }

    // Multi-choice-mode listener callback handlers.

    /**
     * handler for multi-choice-mode listener
     */
    @Override
    public void onMultiChoiceCreated(android.view.Menu menu) {
        getActivity().getMenuInflater().inflate(R.menu.menu_all_data_adapter, menu);
    }

    @Override
    public void onDestroyActionMode() {
        if (getListAdapter() != null && getListAdapter() instanceof AllDataAdapter) {
            AllDataAdapter adapter = (AllDataAdapter) getListAdapter();
            adapter.clearPositionChecked();
            adapter.notifyDataSetChanged();
        }
        updateSelectionSummary();
    }

    @Override
    public void onDeleteClicked() {
        ArrayList<Long> transIds = getTransactionIds();

        showDialogDeleteCheckingAccount(transIds);
    }

    @Override
    public void onChangeTransactionStatusClicked() {
        ArrayList<Long> transIds = getTransactionIds();
        changeTransactionStatus(transIds);
    }

    @Override
    public void onTransactionStatusClicked(String status) {
        ArrayList<Long> transIds = getTransactionIds();

        if (setStatusCheckingAccount(convertArrayListToArray(transIds), status)) {
            ((AllDataAdapter) getListAdapter()).clearPositionChecked();
            loadData();
        }
    }

    @Override
    public void onSelectAllRecordsClicked() {
        selectAllRecords();
    }

    @Override
    public void onDuplicateTransactionsClicked() {
        ArrayList<Long> transIds = getTransactionIds();
        showDuplicateTransactionView(transIds);
    }

    @Override
    public void onItemCheckedStateChanged(int position, boolean checked) {
        if (getListHeader() != null) {
            position--;
        }

        if (getListAdapter() != null && getListAdapter() instanceof AllDataAdapter) {
            AllDataAdapter adapter = (AllDataAdapter) getListAdapter();
            adapter.setPositionChecked(position, checked);
            adapter.notifyDataSetChanged();
            updateSelectionSummary();
        }
    }

    // Methods

    public void displayRunningBalances(HashMap<Long, Money> balances) {
        AllDataAdapter adapter = getAllDataAdapter();
        if (adapter == null) return;

        adapter.setBalances(balances);
    }

    /**
     * Export data to CSV file
     */
    public void exportDataToCSVFile() {
        exportDataToCSVFile("");
    }

    /**
     * Export data to CSV file
     *
     * @param prefixName prefix for the file
     */
    public void exportDataToCSVFile(String prefixName) {
        ExportToCsvFile csv = new ExportToCsvFile(getActivity(), (AllDataAdapter) getListAdapter());
        csv.setPrefixName(prefixName);
        csv.execute();
    }

    /**
     * @return the mSearResultFragmentLoaderCallbacks
     */
    public LoaderManager.LoaderCallbacks<Cursor> getSearchResultFragmentLoaderCallbacks() {
        return mSearResultFragmentLoaderCallbacks;
    }

    /**
     * @param searResultFragmentLoaderCallbacks the searResultFragmentLoaderCallbacks to set
     */
    public void setSearResultFragmentLoaderCallbacks(LoaderManager.LoaderCallbacks<Cursor> searResultFragmentLoaderCallbacks) {
        this.mSearResultFragmentLoaderCallbacks = searResultFragmentLoaderCallbacks;
    }

    /**
     * @return the mAutoStarLoader
     */
    public boolean isAutoStarLoader() {
        return mAutoStarLoader;
    }

    /**
     * @param mAutoStarLoader the mAutoStarLoader to set
     */
    public void setAutoStarLoader(boolean mAutoStarLoader) {
        this.mAutoStarLoader = mAutoStarLoader;
    }

    /**
     * @return the mShowHeader
     */
    public boolean isShownHeader() {
        return mShowHeader;
    }

    /**
     * Start loader into fragment
     */
    public void loadData() {
        loadData(getLatestArguments());
    }

    public void loadData(Bundle arguments) {
        // set the account id in the data adapter
        AllDataAdapter adapter = getAllDataAdapter();
        if (adapter != null) {
            adapter.setAccountId(this.accountId);
            adapter.setBalances(null);
        }

        // set the current arguments / account id
        setLatestArguments(arguments);
        // reload data with the latest arguments.
         LoaderManager.getInstance(this).restartLoader(ID_LOADER_ALL_DATA_DETAIL, arguments, this);
    }

    /**
     * @param mShownHeader the mShowHeader to set
     */
    public void setShownHeader(boolean mShownHeader) {
        this.mShowHeader = mShownHeader;
    }

    public View getListHeader() {
        return mListHeader;
    }

    public void setListHeader(View mHeaderList) {
        this.mListHeader = mHeaderList;
    }

    /**
     * @return the mShowBalance
     */
    public boolean isShownBalance() {
        return mShowBalance;
    }

    /**
     * @param mShownBalance the mShowBalance to set
     */
    public void setShownBalance(boolean mShownBalance) {
        this.mShowBalance = mShownBalance;

        AllDataAdapter adapter = getAllDataAdapter();
        if (adapter == null) {
            return;
        }

        adapter.setShowBalanceAmount(mShownBalance);
    }

    public void showTotalsFooter() {
        this.mShowFooter = true;
    }

    // Private methods.

    private void renderFooter() {
        this.footer = (LinearLayout) View.inflate(getActivity(),
                R.layout.item_generic_report_2_columns, null);

        TextView txtColumn1 = footer.findViewById(R.id.textViewColumn1);
        TextView txtColumn2 = footer.findViewById(R.id.textViewColumn2);

        txtColumn1.setText(R.string.total);
        txtColumn1.setTypeface(null, Typeface.BOLD_ITALIC);
        txtColumn2.setText(R.string.total);
        txtColumn2.setTypeface(null, Typeface.BOLD_ITALIC);

        ListView listView = getListView();
        listView.addFooterView(footer);
    }

    public interface OnSelectionChangedListener {
        void onSelectionChanged(SelectionSummary summary);
    }

    public void setOnSelectionChangedListener(OnSelectionChangedListener listener) {
        mSelectionChangedListener = listener;
    }

    public void setSelectionCurrencyId(Long currencyId) {
        mSelectionCurrencyId = currencyId;
    }

    public void finishSelectionMode() {
        if (mMultiChoiceModeListener != null) mMultiChoiceModeListener.finishActionMode();
    }

    private void updateSelectionSummary() {
        AllDataAdapter adapter = getAllDataAdapter();
        SelectionSummary summary = SelectionSummary.EMPTY;
        if (adapter != null && adapter.getPositionsChecked().size() > 0 && isAdded()) {
            CurrencyService currencyService = new CurrencyService(requireContext());
            summary = calculateSelectedTotalsFromCursor(adapter.getCursor(),
                    adapter.getPositionsChecked(), accountId, currencyService);
            if (summary.selectedCount > 0) {
                mMultiChoiceModeListener.updateActionModeTitle(
                        getString(R.string.selected_transactions_count, summary.selectedCount),
                        formatSelectedAmount(summary, mSelectionCurrencyId, currencyService));
            }
        }
        if (summary.selectedCount == 0 && mMultiChoiceModeListener != null) {
            mMultiChoiceModeListener.updateActionModeTitle(null, null);
        }
        if (mSelectionChangedListener != null) mSelectionChangedListener.onSelectionChanged(summary);
    }

    public static final class SelectionSummary {
        public static final SelectionSummary EMPTY = new SelectionSummary(0, new TotalsSummary(null, null));
        public final int selectedCount;
        public final TotalsSummary totals;

        public SelectionSummary(int selectedCount, TotalsSummary totals) {
            this.selectedCount = selectedCount;
            this.totals = totals;
        }
    }

    public static String formatSelectedAmount(SelectionSummary summary, Long preferredCurrencyId,
                                              CurrencyService currencyService) {
        Map<Long, Money> amounts = summary.totals.totalsByCurrency;
        if (amounts.size() == 1) {
            Map.Entry<Long, Money> nativeTotal = amounts.entrySet().iterator().next();
            return currencyService.getCurrencyFormatted(nativeTotal.getKey(), nativeTotal.getValue());
        }
        if (amounts.isEmpty() && preferredCurrencyId != null && preferredCurrencyId != Constants.NOT_SET) {
            return currencyService.getCurrencyFormatted(preferredCurrencyId, MoneyFactory.fromString("0"));
        }
        return currencyService.getBaseCurrencyFormatted(summary.totals.baseTotal);
    }

    public static class TotalsSummary {
        public final Money baseTotal;
        public final Map<Long, Money> totalsByCurrency;

        public TotalsSummary(Money baseTotal, Map<Long, Money> totalsByCurrency) {
            this.baseTotal = baseTotal != null ? baseTotal : MoneyFactory.fromString("0");
            this.totalsByCurrency = totalsByCurrency != null
                    ? Collections.unmodifiableMap(new LinkedHashMap<>(totalsByCurrency))
                    : Collections.emptyMap();
        }
    }

    private static final class CurrencyAmount {
        final long currencyId;
        final Money amount;

        CurrencyAmount(long currencyId, Money amount) {
            this.currencyId = currencyId;
            this.amount = amount;
        }
    }

    public static TotalsSummary calculateTotalsFromCursor(Cursor cursor, long searchForAccount,
                                                          CurrencyService currencyService) {
        return aggregateRows(cursor, null, searchForAccount, currencyService).totals;
    }

    public static SelectionSummary calculateSelectedTotalsFromCursor(Cursor cursor,
            SparseBooleanArray checkedPositions, long searchForAccount, CurrencyService currencyService) {
        if (checkedPositions == null || checkedPositions.size() == 0) return SelectionSummary.EMPTY;
        return aggregateRows(cursor, checkedPositions, searchForAccount, currencyService);
    }

    // A null positions array means the footer needs every row.
    private static SelectionSummary aggregateRows(Cursor cursor, SparseBooleanArray positions,
            long searchForAccount, CurrencyService currencyService) {
        if (cursor == null || cursor.isClosed() || cursor.getCount() == 0) return SelectionSummary.EMPTY;

        RowTotals rowTotals = new RowTotals(currencyService);
        int originalPosition = cursor.getPosition();
        int limit = positions == null ? cursor.getCount() : positions.size();
        try {
            for (int i = 0; i < limit; i++) {
                if (moveToRow(cursor, positions, i)) {
                    rowTotals.add(cursor, searchForAccount);
                }
            }
        } finally {
            cursor.moveToPosition(originalPosition);
        }

        return rowTotals.toSummary();
    }

    private static boolean moveToRow(Cursor cursor, SparseBooleanArray positions, int index) {
        if (positions == null) return cursor.moveToPosition(index);
        if (!positions.valueAt(index)) return false;
        int position = positions.keyAt(index);
        return position >= 0 && position < cursor.getCount() && cursor.moveToPosition(position);
    }

    private static final class RowTotals {
        private final CurrencyService currencyService;
        private final long baseCurrencyId;
        private final Map<Long, Money> totalsByCurrency = new LinkedHashMap<>();
        private Money baseTotal = MoneyFactory.fromString("0");
        private int selectedCount = 0;

        RowTotals(CurrencyService currencyService) {
            this.currencyService = currencyService;
            this.baseCurrencyId = currencyService.getBaseCurrencyId();
        }

        void add(Cursor cursor, long searchForAccount) {
            // Void rows and excluded transfers still count towards the selection.
            selectedCount++;
            CurrencyAmount rowAmount = extractRowCurrencyAmount(cursor, searchForAccount);
            if (rowAmount == null) return;

            addCurrencyTotal(totalsByCurrency, rowAmount.currencyId, rowAmount.amount);
            Money converted = currencyService.doCurrencyExchange(
                    baseCurrencyId, rowAmount.amount, rowAmount.currencyId);
            baseTotal = baseTotal.add(converted);
        }

        SelectionSummary toSummary() {
            return new SelectionSummary(selectedCount, new TotalsSummary(baseTotal, totalsByCurrency));
        }
    }

    private static CurrencyAmount extractRowCurrencyAmount(Cursor cursor, long searchForAccount) {
        if (isVoidTransaction(cursor)) {
            return null;
        }

        String transType = getStringColumn(cursor, QueryAllData.TransactionType);
        if (transType == null || transType.isEmpty()) {
            return null;
        }
        TransactionTypes transactionType = TransactionTypes.valueOf(transType);

        if (isStockTransfer(cursor)) {
            // Treat only transfer-marked stock cash movements as transfer-like in list totals.
            return null;
        }

        if (transactionType.equals(TransactionTypes.Transfer)) {
            return extractTransferCurrencyAmount(cursor, searchForAccount);
        }

        return new CurrencyAmount(
                getLongColumn(cursor, QueryAllData.CURRENCYID, Constants.NOT_SET),
                getMoneyColumn(cursor, QueryAllData.AMOUNT));
    }

    private static boolean isVoidTransaction(Cursor cursor) {
        String status = getStringColumn(cursor, QueryAllData.STATUS);
        return "V".equalsIgnoreCase(status);
    }

    private static boolean isStockTransfer(Cursor cursor) {
        long isStockLinked = getLongColumn(cursor, QueryAllData.ISSTOCKLINKED, 0L);
        long toAccountId = getLongColumn(cursor, QueryAllData.TXTOACCOUNTID, Constants.NOT_SET);
        return isStockLinked == 1L && toAccountId != Constants.NOT_SET;
    }

    private static CurrencyAmount extractTransferCurrencyAmount(Cursor cursor, long searchForAccount) {
        // Issue 2054 adapt sign based on current account and direction
        if (searchForAccount == Constants.NOT_SET) {
            // ignore transaction since this has + and -
            return null;
        }

        long rowAccountId = getLongColumn(cursor, QueryAllData.ACCOUNTID, Constants.NOT_SET);
        if (searchForAccount == rowAccountId) {
            // source
            return new CurrencyAmount(
                    getLongColumn(cursor, QueryAllData.CURRENCYID, Constants.NOT_SET),
                    getMoneyColumn(cursor, QueryAllData.AMOUNT));
        }

        // destination
        return new CurrencyAmount(
                getLongColumn(cursor, QueryAllData.ToCurrencyId, Constants.NOT_SET),
                getMoneyColumn(cursor, QueryAllData.ToAmount));
    }

    private static void addCurrencyTotal(Map<Long, Money> totalsByCurrency, long currencyId, Money amount) {
        if (currencyId == Constants.NOT_SET) {
            return;
        }
        Money existing = totalsByCurrency.get(currencyId);
        totalsByCurrency.put(currencyId, existing == null ? amount : existing.add(amount));
    }

    public static String formatFooterTotals(int recordCount, String recordsLabel,
                                            TotalsSummary totals, CurrencyService currencyService) {
        Money baseTotal = totals != null ? totals.baseTotal : MoneyFactory.fromString("0");
        StringBuilder display = new StringBuilder();
        display.append(recordCount)
                .append(" ")
                .append(recordsLabel)
                .append(", ")
                .append(currencyService.getBaseCurrencyFormatted(baseTotal));

        if (totals == null || totals.totalsByCurrency == null || totals.totalsByCurrency.isEmpty()) {
            return display.toString();
        }

        long baseCurrencyId = currencyService.getBaseCurrencyId();
        List<Long> secondaryCurrencyIds = getSortedSecondaryCurrencyIds(
                totals.totalsByCurrency, baseCurrencyId);
        if (secondaryCurrencyIds.isEmpty()) {
            return display.toString();
        }

        appendNativeCurrencyTotals(display, totals.totalsByCurrency, baseCurrencyId,
                secondaryCurrencyIds, currencyService);
        return display.toString();
    }

    private static List<Long> getSortedSecondaryCurrencyIds(Map<Long, Money> totalsByCurrency,
                                                            long baseCurrencyId) {
        List<Long> secondaryCurrencyIds = new ArrayList<>();
        for (Long currencyId : totalsByCurrency.keySet()) {
            if (currencyId != null && currencyId != baseCurrencyId) {
                secondaryCurrencyIds.add(currencyId);
            }
        }
        Collections.sort(secondaryCurrencyIds);
        return secondaryCurrencyIds;
    }

    private static void appendNativeCurrencyTotals(StringBuilder display,
                                                   Map<Long, Money> totalsByCurrency,
                                                   long baseCurrencyId,
                                                   List<Long> secondaryCurrencyIds,
                                                   CurrencyService currencyService) {
        if (totalsByCurrency.containsKey(baseCurrencyId)) {
            appendFormattedCurrencyLine(display, baseCurrencyId,
                    totalsByCurrency.get(baseCurrencyId), currencyService);
        }

        for (Long currencyId : secondaryCurrencyIds) {
            appendFormattedCurrencyLine(display, currencyId,
                    totalsByCurrency.get(currencyId), currencyService);
        }
    }

    private static void appendFormattedCurrencyLine(StringBuilder display, long currencyId,
                                                    Money amount, CurrencyService currencyService) {
        display.append("\n(")
                .append(currencyService.getCurrencyFormatted(currencyId, amount))
                .append(")");
    }

    private void updateFooter(Cursor data) {
        if (data == null || this.footer == null) return;

        TextView txtColumn2 = this.footer.findViewById(R.id.textViewColumn2);
        if (txtColumn2 == null) return;

        CurrencyService currencyService = new CurrencyService(getContext());
        TotalsSummary totals = calculateTotalsFromCursor(data, this.accountId, currencyService);
        String display = formatFooterTotals(data.getCount(), getString(R.string.records), totals, currencyService);

        txtColumn2.setText(display);
    }

    private boolean setStatusCheckingAccount(long[] transId, String status) {
        // check if status = "U" convert to empty string
        if (TextUtils.isEmpty(status) || "U".equalsIgnoreCase(status)) status = "";

        for (long id : transId) {
            // content value for updates
            ContentValues values = new ContentValues();
            // set new state
            values.put(ITransactionEntity.STATUS, status.toUpperCase());

            AccountTransactionRepository repo = new AccountTransactionRepository(getActivity());

            // update
            long updateResult = getActivity().getContentResolver().update(repo.getUri(),
                    values,
                    AccountTransaction.TRANSID + "=?",
                    new String[]{Long.toString(id)});
            if (updateResult <= 0) {
                Toast.makeText(getActivity(), R.string.db_update_failed, Toast.LENGTH_LONG).show();

                return false;
            }
        }

        return true;
    }

    /**
     * @param transactionIds primary key of transaction
     */
    private void showDialogDeleteCheckingAccount(final ArrayList<Long> transactionIds) {
        // create alert binaryDialog and set title and message
        UIHelper ui = new UIHelper(getActivity());

        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle(R.string.delete_transaction)
                .setIcon(ui.getIcon(GoogleMaterial.Icon.gmd_warning))
                .setMessage(getResources().getQuantityString(R.plurals.plurals_delete_transactions,
                        transactionIds.size(), transactionIds.size()))
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {

                    for (long transactionId : transactionIds) {
                        // First delete any splits. See if there are any split records.
                        SplitCategoryRepository splitRepo = new SplitCategoryRepository(getActivity());
                        long splitCount = 0;
                        try (Cursor curSplit = getActivity().getContentResolver().query(splitRepo.getUri(), null,
                                SplitCategory.TRANSID + "=" + transactionId,
                                null, SplitCategory.SPLITTRANSID)) {
                            if (curSplit != null) {
                                splitCount = curSplit.getCount();
                            }
                        }

                        if (splitCount > 0) {
                            long deleteResult = getActivity().getContentResolver().delete(splitRepo.getUri(),
                                    SplitCategory.TRANSID + "=?",
                                    new String[]{Long.toString(transactionId)});
                            if (deleteResult != splitCount) {
                                Toast.makeText(getActivity(), R.string.db_delete_failed, Toast.LENGTH_SHORT).show();

                                return;
                            }
                        }

                        // Delete Tags
                        TaglinkRepository tagLinkRepo = new TaglinkRepository(getActivity());
                        tagLinkRepo.deleteForType(transactionId, RefType.TRANSACTION);

                        // Delete the transaction.
                        AccountTransactionRepository repo = new AccountTransactionRepository(getActivity());

                        long deleteResult = getActivity().getContentResolver().delete(repo.getUri(),
                                AccountTransaction.TRANSID + "=?",
                                new String[]{Long.toString(transactionId)});
                        if (deleteResult == 0) {
                            Toast.makeText(getActivity(), R.string.db_delete_failed, Toast.LENGTH_SHORT).show();

                            return;
                        }
                    }

                    // restart loader
                    loadData();
                })
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> dialog.cancel())
                .show();
    }

    /**
     * Start insert flow for a new cash transaction.
     */
    private void startEditAccountTransactionActivity() {
        startEditAccountTransactionActivity(null);
    }

    /**
     * Start edit flow for the selected ledger row.
     */
    private void startEditAccountTransactionActivity(Cursor cursor) {
        Long transId = null;
        if (cursor != null) {
            transId = cursor.getLong(cursor.getColumnIndexOrThrow(QueryAllData.ID));
        }

        if (cursor != null && transId != null && isInvestmentLinked(cursor)) {
            long stockId = getLongColumn(cursor, QueryAllData.STOCKID, Constants.NOT_SET);
            long stockAccountId = getLongColumn(cursor, QueryAllData.STOCKACCOUNTID, Constants.NOT_SET);

            if (stockId != Constants.NOT_SET && stockAccountId != Constants.NOT_SET) {
                Intent intent = new Intent(getActivity(), InvestmentTransactionEditActivity.class);
                intent.putExtra(InvestmentTransactionEditActivity.ARG_ACCOUNT_ID, stockAccountId);
                intent.putExtra(InvestmentTransactionEditActivity.ARG_STOCK_ID, stockId);
                intent.putExtra(InvestmentTransactionEditActivity.ARG_TRANS_ID, transId);
                intent.setAction(Intent.ACTION_EDIT);
                startActivity(intent);
                return;
            }
        }

        // Fallback to standard cash transaction editor.
        Intent intent = new Intent(getActivity(), CheckingTransactionEditActivity.class);
        intent.putExtra(EditTransactionActivityConstants.KEY_TRANS_SOURCE, "AllDataListFragment.java");

        if (transId != null) {
            intent.putExtra(EditTransactionActivityConstants.KEY_TRANS_ID, transId);
            intent.setAction(Intent.ACTION_EDIT);
        } else {
            intent.putExtra(EditTransactionActivityConstants.KEY_ACCOUNT_ID, this.accountId);
            intent.setAction(Intent.ACTION_INSERT);
        }

        startActivity(intent);
    }

    private boolean isInvestmentLinked(Cursor cursor) {
        return getLongColumn(cursor, QueryAllData.ISSTOCKLINKED, 0L) == 1L;
    }

    private static long getLongColumn(Cursor cursor, String columnName, long defaultValue) {
        int index = cursor.getColumnIndex(columnName);
        if (index < 0 || cursor.isNull(index)) {
            return defaultValue;
        }
        return cursor.getLong(index);
    }

    private static String getStringColumn(Cursor cursor, String columnName) {
        int index = cursor.getColumnIndex(columnName);
        if (index < 0 || cursor.isNull(index)) {
            return null;
        }
        return cursor.getString(index);
    }

    private static Money getMoneyColumn(Cursor cursor, String columnName) {
        int index = cursor.getColumnIndex(columnName);
        if (index < 0 || cursor.isNull(index)) {
            return MoneyFactory.fromString("0");
        }
        return MoneyFactory.fromString(Double.toString(cursor.getDouble(index)));
    }

    private boolean isGroupByDateEnabled() {
        return new AppSettings(requireContext()).getLookAndFeelSettings().getGroupTransactionsByDate();
    }

    private AllDataAdapter getAllDataAdapter() {
        AllDataAdapter adapter = null;

        ListAdapter listAdapter = getListAdapter();
        if (listAdapter instanceof AllDataAdapter) {
            adapter = (AllDataAdapter) getListAdapter();
        }

        return adapter;
    }

    private void selectAllRecords() {
        AllDataAdapter adapter = getAllDataAdapter();
        if (adapter == null) return;

        // Clear selection first.
        adapter.clearPositionChecked();

        long numRecords = adapter.getCount();
        for (int i = 0; i < numRecords; i++) {
            adapter.setPositionChecked(i, true);
        }

        adapter.notifyDataSetChanged();
        updateSelectionSummary();
    }

    private ArrayList<Long> getTransactionIds() {
        final ArrayList<Long> transIds = new ArrayList<>();

        AllDataAdapter adapter = getAllDataAdapter();
        if (adapter == null) return transIds;

        Cursor cursor = adapter.getCursor();
        if (cursor != null) {
            // get checked items & count from the adapter, not from the list view.
            // List view only contains the one that was tapped, ignoring the Select All.
//                SparseBooleanArray positionChecked = getListView().getCheckedItemPositions();
            SparseBooleanArray positionChecked = adapter.getPositionsChecked();
//                long checkedItemsCount = getListView().getCheckedItemCount();
            long checkedItemsCount = positionChecked.size();

            for (int i = 0; i < checkedItemsCount; i++) {
                int position = positionChecked.keyAt(i);
                if (cursor.moveToPosition(position)) {
                    transIds.add(cursor.getLong(cursor.getColumnIndexOrThrow(QueryAllData.ID)));
                }
            }
        }

        return transIds;
    }

    private void changeTransactionStatus(final ArrayList<Long> transIds) {
        final DrawerMenuItemAdapter adapter = new DrawerMenuItemAdapter(getActivity());
//        final Core core = new Core(getActivity().getApplicationContext());
        final Boolean isDarkTheme = new UIHelper(getActivity()).isUsingDarkTheme();

        // add status
        adapter.add(new DrawerMenuItem().withId(R.id.menu_none)
                .withText(getString(R.string.status_none))
                .withIcon(isDarkTheme ? R.drawable.ic_action_help_dark : R.drawable.ic_action_help_light)
                .withShortcut(""));
        adapter.add(new DrawerMenuItem().withId(R.id.menu_reconciled)
                .withText(getString(R.string.status_reconciled))
                .withIcon(isDarkTheme ? R.drawable.ic_action_done_dark : R.drawable.ic_action_done_light)
                .withShortcut("R"));
        adapter.add(new DrawerMenuItem().withId(R.id.menu_follow_up)
                .withText(getString(R.string.status_follow_up))
                .withIcon(isDarkTheme ? R.drawable.ic_action_alarm_on_dark : R.drawable.ic_action_alarm_on_light)
                .withShortcut("F"));
        adapter.add(new DrawerMenuItem().withId(R.id.menu_duplicate)
                .withText(getString(R.string.status_duplicate))
                .withIcon(isDarkTheme ? R.drawable.ic_action_copy_dark : R.drawable.ic_action_copy_light)
                .withShortcut("D"));
        adapter.add(new DrawerMenuItem().withId(R.id.menu_void)
                .withText(getString(R.string.status_void))
                .withIcon(isDarkTheme ? R.drawable.ic_action_halt_dark : R.drawable.ic_action_halt_light)
                .withShortcut("V"));

        // open binaryDialog
        final AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
        builder.setTitle(getString(R.string.change_status));

        // Set the adapter
        builder.setAdapter(adapter, (dialog, position) -> {
            DrawerMenuItem item = adapter.getItem(position);
            int itemId = item.getId();
            if (itemId == R.id.menu_none
                    || itemId == R.id.menu_reconciled
                    || itemId == R.id.menu_follow_up
                    || itemId == R.id.menu_duplicate
                    || itemId == R.id.menu_void) {
                String status = item.getShortcut();
                if (setStatusCheckingAccount(convertArrayListToArray(transIds), status)) {
                    ((AllDataAdapter) getListAdapter()).clearPositionChecked();
                    loadData();
                }
            }
            dialog.dismiss();
        });

        // Create and show the AlertDialog
        final AlertDialog dialog = builder.create();
        dialog.show();
    }

    private void showDuplicateTransactionView(ArrayList<Long> transIds) {
        // validation
        int transactionCount = transIds.size();
        if (transactionCount <= 0) return;

        long[] ids = convertArrayListToArray(transIds);
        Intent[] intents = new Intent[transactionCount];
        for (int i = 0; i < transactionCount; i++) {
            intents[i] = new Intent(getActivity(), CheckingTransactionEditActivity.class);
            intents[i].putExtra(EditTransactionActivityConstants.KEY_TRANS_ID, ids[i]);
            intents[i].setAction(Intent.ACTION_PASTE);
            intents[i].putExtra(EditTransactionActivityConstants.KEY_TRANS_SOURCE, "AllDataListFragment.java");
        }
        getActivity().startActivities(intents);
    }

    // end multi-choice-mode listener callback handlers.

    private void exportToQif() {
        AllDataAdapter adapter = (AllDataAdapter) getListAdapter();
        QifExport qif = new QifExport(getActivity());
        qif.export(adapter);
    }

    private long[] convertArrayListToArray(ArrayList<Long> list) {
        long[] result = new long[list.size()];
        for (int i = 0; i < list.size(); i++) {
            result[i] = list.get(i);
        }
        return result;
    }

    private Bundle getLatestArguments() {
        if (mArguments == null) {
            mArguments = getArguments();
        }
        return mArguments;
    }

    private void setLatestArguments(Bundle arguments) {
        mArguments = arguments;
    }

}
