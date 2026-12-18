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
package com.money.manager.ex.account;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.drawable.Drawable;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.lifecycle.Lifecycle;
import androidx.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.SubMenu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.SimpleCursorAdapter;
import android.widget.Spinner;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

import com.mikepenz.google_material_typeface_library.GoogleMaterial;
import com.money.manager.ex.Constants;
import com.money.manager.ex.R;
import com.money.manager.ex.account.events.RunningBalanceCalculatedEvent;
import com.money.manager.ex.common.AllDataListFragment;
import com.money.manager.ex.common.MmxCursorLoader;
import com.money.manager.ex.core.DateRange;
import com.money.manager.ex.core.DefinedDateRange;
import com.money.manager.ex.core.DefinedDateRangeName;
import com.money.manager.ex.core.DefinedDateRanges;
import com.money.manager.ex.core.TransactionStatuses;
import com.money.manager.ex.core.UIHelper;
import com.money.manager.ex.currency.CurrencyService;
import com.money.manager.ex.database.ITransactionEntity;
import com.money.manager.ex.database.QueryAccountBills;
import com.money.manager.ex.database.QueryAllData;
import com.money.manager.ex.database.WhereStatementGenerator;
import com.money.manager.ex.datalayer.AccountRepository;
import com.money.manager.ex.datalayer.Select;
import com.money.manager.ex.datalayer.StockRepository;
import com.money.manager.ex.domainmodel.Account;
import com.money.manager.ex.domainmodel.Stock;
import com.money.manager.ex.home.MainActivity;
import com.money.manager.ex.servicelayer.AccountService;
import com.money.manager.ex.settings.AppSettings;
import com.money.manager.ex.settings.LookAndFeelSettings;
import com.money.manager.ex.settings.PreferenceConstants;
import com.money.manager.ex.investment.PortfolioFragment;
import com.money.manager.ex.reports.ReportDateRangeSupport;
import com.money.manager.ex.transactions.CheckingTransactionEditActivity;
import com.money.manager.ex.transactions.EditTransactionActivityConstants;
import com.money.manager.ex.utils.MmxDate;
import com.money.manager.ex.utils.MmxDateTimeUtils;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.loader.app.LoaderManager;
import androidx.loader.content.Loader;
import info.javaperformance.money.Money;
import info.javaperformance.money.MoneyFactory;

/**
 * Checking account fragment.
 * Shows the list of transactions.
 */
public class AccountTransactionListFragment
    extends Fragment
    implements LoaderManager.LoaderCallbacks<Cursor> {

    private static final String ARG_ACCOUNT_ID = "arg:accountId";

    private static final String KEY_CONTENT = "AccountTransactionListFragment:AccountId";
    private static final String KEY_STATUS = "AccountTransactionListFragment:StatusFilter";

    private static final int ID_LOADER_SUMMARY = 2;
    private static final String TAG_FILTER_DIALOG = "FilterDialogTag";
    private static final int MENU_VIEW_PORTFOLIO = 2001;

    /**
     * @param accountId Id of the Account to be displayed
     * @return initialized instance of Account Fragment.
     */
    public static AccountTransactionListFragment newInstance(long accountId) {
        AccountTransactionListFragment fragment = new AccountTransactionListFragment();

        Bundle args = new Bundle();
        args.putLong(ARG_ACCOUNT_ID, accountId);
        fragment.setArguments(args);

        // set name of child fragment
        fragment.setFragmentName(AccountTransactionListFragment.class.getSimpleName() + "_" +
                accountId);

        return fragment;
    }

    private AllDataListFragment mAllDataListFragment;
    private Long mAccountId = null;
    private String mFragmentName;
    private Money mAccountBalance = MoneyFactory.fromDouble(0),
            mAccountReconciled = MoneyFactory.fromDouble(0);
    private Account mAccount;
    private AccountTransactionsListViewHolder viewHolder;

    // filter
    private TransactionFilter mFilter;

    private boolean mSortTransactionsByType = true;

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);

    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // get account id from the arguments first.
        mAccountId = getArguments().getLong(ARG_ACCOUNT_ID);

        // initialize filter(s)
        this.mFilter = new TransactionFilter();

        // Select the default period.
        updateFilterDateRange();

        // Default value.
        mFilter.transactionStatus = new StatusFilter();

        restoreInstanceState(savedInstanceState);

    }

    private void setupMenuProviders() {
        MenuHost menuHost = requireActivity();

        // MenuProvider comune
        menuHost.addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                old_onCreateOptionsMenu(menu, menuInflater);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                return old_onOptionsItemSelected(menuItem);
            }

            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                old_onPrepareOptionsMenu(menu);
            }

        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        // Chiamata al metodo che le classi derivate possono sovrascrivere
        addCustomMenuProviders(menuHost);
    }

    // Metodo hook che le classi derivate possono sovrascrivere
    protected void addCustomMenuProviders(MenuHost menuHost) {
        // Implementazione di default vuota
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        setupMenuProviders();

        if ((savedInstanceState != null) && savedInstanceState.containsKey(KEY_CONTENT)) {
            mAccountId = savedInstanceState.getLong(KEY_CONTENT);
        }

        if (container == null) return null;

        // inflate layout
        View view = inflater.inflate(R.layout.fragment_account_transactions, container, false);

        // take object AccountList
        if (mAccount == null) {
            reloadAccountInfo();
        }

        this.viewHolder = new AccountTransactionsListViewHolder();
        initializeListHeader(inflater);

        // Transactions
        showTransactionsFragment(viewHolder.listHeader);

        // refresh user interface
        if (mAccount != null) {
            setImageViewFavorite();
        }

        // setHasOptionsMenu(true);

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // hide the title
        ActionBar actionBar = getActionBar();
        if (actionBar != null) {
            actionBar.setDisplayShowTitleEnabled(false);
        }
    }

    @Override
    public void onStart() {
        super.onStart();

        EventBus.getDefault().register(this);
    }

    @Override
    public void onResume() {
        super.onResume();

        refreshSettings();

        initializeAccountsSelector();
        selectCurrentAccount();

        // restart loader
        loadTransactions();
    }

    @Override
    public void onStop() {
        super.onStop();

        EventBus.getDefault().unregister(this);
    }

    // Menu

    public void old_onCreateOptionsMenu(Menu menu, MenuInflater inflater) {

        // hide the title
        if (getActivity() instanceof AppCompatActivity) {
            AppCompatActivity activity = (AppCompatActivity) getActivity();
            activity.getSupportActionBar().setDisplayShowTitleEnabled(false);
        }

        // add the date picker.
        inflater.inflate(R.menu.menu_period_picker_transactions, menu);

        // transaction Status picker
        inflater.inflate(R.menu.menu_transaction_status_selector, menu);
        initTransactionStatusMenu(menu);

        // filter
        inflater.inflate(R.menu.menu_transaction_filters, menu);
        initializeFilterMenu(menu);

        // call create option menu of fragment
        mAllDataListFragment.old_onCreateOptionsMenu(menu, inflater);

        if (menu.findItem(MENU_VIEW_PORTFOLIO) == null) {
            menu.add(Menu.NONE, MENU_VIEW_PORTFOLIO, Menu.NONE, R.string.portfolio);
        }
    }

    public void old_onPrepareOptionsMenu(Menu menu) {

        //force show add transaction
        MenuItem itemAddTransaction = menu.findItem(R.id.menu_add_transaction_account);
        if (itemAddTransaction != null) itemAddTransaction.setVisible(true);
        //manage dual panel
        if (getActivity() != null && getActivity() instanceof MainActivity) {
            MainActivity activity = (MainActivity) getActivity();
            if (!activity.isDualPanel()) {
                //hide sync toolbar
                MenuItem itemSync = menu.findItem(R.id.menu_sync);
                if (itemSync != null) itemSync.setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);

                // hide menu open database
                MenuItem itemOpenDatabase = menu.findItem(R.id.menu_open_database);
                if (itemOpenDatabase != null) {
                    //itemOpenDatabase.setVisible(isShownOpenDatabaseItemMenu());
                    itemOpenDatabase.setShowAsAction(!itemSync.isVisible()
                        ? MenuItem.SHOW_AS_ACTION_ALWAYS : MenuItem.SHOW_AS_ACTION_NEVER);
                }

                //hide dash board
                MenuItem itemDashboard = menu.findItem(R.id.menu_dashboard);
                if (itemDashboard != null)
                    itemDashboard.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
            }
        }

        MenuItem itemPortfolio = menu.findItem(MENU_VIEW_PORTFOLIO);
        if (itemPortfolio != null) {
            boolean isInvestment = mAccount != null &&
                    mAccount.getType() == AccountTypes.INVESTMENT;
            itemPortfolio.setVisible(isInvestment);
        }

        selectCurrentPeriod(menu);
        selectCurrentStatus(menu);
    }

    public boolean old_onOptionsItemSelected(MenuItem item) {
        boolean result;

        result = datePeriodItemSelected(item);
        if (result) return true;

        result = isStatusSelectionHandled(item);
        if (result) return true;

        result = isFilterSelected(item);
        if (result) return true;

        int itemId = item.getItemId();
        if (itemId == R.id.menu_add_transaction_account) {
            startCheckingAccountActivity();
            result = true;
        } else if (itemId == R.id.menu_export_to_csv) {
            if (mAllDataListFragment != null && mAccount != null)
                mAllDataListFragment.exportDataToCSVFile(mAccount.getName());
            result = true;
        } else if (itemId == MENU_VIEW_PORTFOLIO) {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showPortfolioFragment(mAccountId);
            }
            result = true;
        } else {
            result = false;
        }

        // If not consumed here (true), send for further processing to the parent.
        if (result) {
            return result;
        } else {
            return false;
        }
    }

    // Loader events.

    /**
     * Start Loader to retrieve data
     */
    public void loadTransactions() {
        if (mAllDataListFragment == null) return;

        Bundle arguments = prepareQuery();
        mAllDataListFragment.loadData(arguments);
    }

    @Override
    public Loader<Cursor> onCreateLoader(int id, Bundle args) {
        if (id == ID_LOADER_SUMMARY) {// Account summary (balances).
            Select query = new Select()
                    .where(QueryAccountBills.ACCOUNTID + "=?",
                            Long.toString(mAccountId));

            return new MmxCursorLoader(getActivity(),
                    new QueryAccountBills(getActivity()).getUri(),
                    query);
        }
        return null;
    }

    @Override
    public void onLoaderReset(Loader<Cursor> loader) {
        // This is already handled in AllDataListFragment.
    }

    @Override
    public void onLoadFinished(Loader<Cursor> loader, Cursor data) {
        switch (loader.getId()) {
            case ID_LOADER_SUMMARY:
                if (data != null && data.moveToFirst()) {
                    String balance = Double.toString(data.getDouble(data.getColumnIndexOrThrow(QueryAccountBills.TOTAL)));
                    mAccountBalance = MoneyFactory.fromString(balance);
                    String reconciled = Double.toString(data.getDouble(data.getColumnIndexOrThrow(QueryAccountBills.RECONCILED)));
                    mAccountReconciled = MoneyFactory.fromString(reconciled);
                } else {
                    mAccountBalance = MoneyFactory.fromString("0");
                    mAccountReconciled = MoneyFactory.fromString("0");
                }
                // show balance values
                setTextViewBalance();
                break;

            case AllDataListFragment.ID_LOADER_ALL_DATA_DETAIL:
                // Notification received from AllDataListFragment.
                // Once the transactions are loaded, load the summary data.
                LoaderManager.getInstance(this).restartLoader(ID_LOADER_SUMMARY, null, this);
                // load/reset running balance
                populateRunningBalance();

                break;
        }
    }

    // Other

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);

        if (mAccountId != null) {
            outState.putLong(KEY_CONTENT, mAccountId);
        }

        outState.putStringArrayList(KEY_STATUS, mFilter.transactionStatus.filter);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
    }

    public String getFragmentName() {
        return mFragmentName;
    }

    public void setFragmentName(String mFragmentName) {
        this.mFragmentName = mFragmentName;
    }

    // Events

    @Subscribe
    public void onEvent(RunningBalanceCalculatedEvent event) {
        // Update the UI controls
        mAllDataListFragment.displayRunningBalances(event.balances);
    }

    // Private

    private boolean datePeriodItemSelected(MenuItem item) {
        long itemId = item.getItemId();

        if (itemId == R.id.menu_custom_dates) {
            showCustomDatesDialog(item);
            return true;
        }

        DefinedDateRanges dateRanges = new DefinedDateRanges(getActivity());
        DefinedDateRange range = dateRanges.getByMenuId(itemId);
        if (range == null) return false;
        int stringId = range.nameResourceId;

        LookAndFeelSettings settings = new AppSettings(getActivity()).getLookAndFeelSettings();
        settings.setShowTransactions(range.key);
        // Switching to a pre-defined period clears any previously selected custom range.
        settings.setShowTransactionsCustomRange(null, null);

        // Save the selected period.
        mFilter.dateRange = new MmxDateTimeUtils().getDateRangeForPeriod(getActivity(), stringId);

        item.setChecked(true);

        loadTransactions();

        return true;
    }

    /**
     * Show the shared custom date-range picker (reused from the reports) and apply the
     * selected range to the transactions list.
     */
    private void showCustomDatesDialog(MenuItem item) {
        Date fromDate = mFilter.dateRange != null ? mFilter.dateRange.dateFrom : null;
        Date toDate = mFilter.dateRange != null ? mFilter.dateRange.dateTo : null;

        // Match the reports' behavior: when "All time" is the active period there is no
        // meaningful range to prefill, so fall back to today/today (handled by the dialog
        // when both dates are null).
        LookAndFeelSettings settings = new AppSettings(getActivity()).getLookAndFeelSettings();
        if (settings.getShowTransactionsCustomRange() == null
                && settings.getShowTransactions() == DefinedDateRangeName.ALL_TIME) {
            fromDate = null;
            toDate = null;
        }

        ReportDateRangeSupport.showCustomDateDialog(getActivity(), fromDate, toDate, (from, to) -> {
            mFilter.dateRange = new DateRange(from, to);

            settings.setShowTransactionsCustomRange(from, to);

            item.setChecked(true);

            loadTransactions();
        });
    }

    private Spinner getAccountsSpinner() {
//        Spinner spinner = null;
//
//        MenuItem item = menu.findItem(R.id.menuAccountSelector);
//        if (item != null) {
//            spinner = (Spinner) MenuItemCompat.getActionView(item);
//        }
//
//        return spinner;

        // get from custom view, not the menu.

        ActionBar actionBar = getActionBar();
        if (actionBar == null) return null;

        Spinner spinner = actionBar.getCustomView().findViewById(R.id.spinner);
        return spinner;
    }

    private ActionBar getActionBar() {
        if (!(getActivity() instanceof AppCompatActivity)) return null;

        AppCompatActivity activity = (AppCompatActivity) getActivity();
        ActionBar actionBar = activity.getSupportActionBar();
        return actionBar;
    }

    private void initializeFilterMenu(Menu menu) {
        MenuItem item = menu.findItem(R.id.menuTransactionFilters);

        Drawable icon = new UIHelper(getActivity()).getIcon(GoogleMaterial.Icon.gmd_keyboard_arrow_down);
        item.setIcon(icon);

        // selection handled in onOptionsItemSelected
    }

    private void initializeAccountsSelector() {
        ActionBar actionBar = getActionBar();
        if (actionBar == null) return;

        actionBar.setDisplayShowTitleEnabled(false);

        actionBar.setCustomView(R.layout.spinner);
        actionBar.setDisplayShowCustomEnabled(true);

        Spinner spinner = getAccountsSpinner();
        if (spinner == null) return;

        loadAccountsInto(spinner);
    }

    /**
     * Initialize the Transaction Type filter.
     * @param menu menu/toolbar to add the icon to.
     */
    private void initTransactionStatusMenu(Menu menu) {
//        MenuItem item = menu.findItem(R.id.menuTransactionStatusSelector);

        // todo Use a font icon.
//        UIHelper uiHelper = new UIHelper(getActivity());
//        IconicsDrawable icon = new IconicsDrawable(getActivity())
//                .icon(MMXIconFont.Icon.mmx_filter)
//                .color(uiHelper.getPrimaryColor())
//                .sizeDp(uiHelper.getToolbarIconSize());

        // selection handled in onOptionsItemSelected
    }

    private void initializeListHeader(LayoutInflater inflater) {
        this.viewHolder.listHeader = (ViewGroup) inflater.inflate(R.layout.account_header_fragment, null, false);

        // take reference text view from layout
        this.viewHolder.txtAccountBalanceTitle = this.viewHolder.listHeader.findViewById(R.id.textViewAccountBalanceTitle);
        this.viewHolder.txtAccountBalance = this.viewHolder.listHeader.findViewById(R.id.textViewAccountBalance);
        this.viewHolder.txtAccountReconciled = this.viewHolder.listHeader.findViewById(R.id.textViewAccountReconciled);
        this.viewHolder.txtAccountReconciledTitle = this.viewHolder.listHeader.findViewById(R.id.textViewAccountReconciledTitle);
        this.viewHolder.txtAccountDifference = this.viewHolder.listHeader.findViewById(R.id.textViewDifference);

        // investment header rows
        this.viewHolder.tableRowCashBalance = this.viewHolder.listHeader.findViewById(R.id.tableRowCashBalance);
        this.viewHolder.txtCashBalance = this.viewHolder.listHeader.findViewById(R.id.textViewCashBalance);
        this.viewHolder.tableRowMarketValue = this.viewHolder.listHeader.findViewById(R.id.tableRowMarketValue);
        this.viewHolder.txtMarketValue = this.viewHolder.listHeader.findViewById(R.id.textViewMarketValue);
        this.viewHolder.tableRowInvested = this.viewHolder.listHeader.findViewById(R.id.tableRowInvested);
        this.viewHolder.txtInvested = this.viewHolder.listHeader.findViewById(R.id.textViewInvested);
        this.viewHolder.tableRowGainLoss = this.viewHolder.listHeader.findViewById(R.id.tableRowGainLoss);
        this.viewHolder.txtGainLoss = this.viewHolder.listHeader.findViewById(R.id.textViewGainLoss);

        // multi-selection summary (hidden until at least one transaction is selected)
        this.viewHolder.txtSelectionTitle = this.viewHolder.listHeader.findViewById(R.id.textViewSelectionTitle);
        this.viewHolder.txtSelectionTotal = this.viewHolder.listHeader.findViewById(R.id.textViewSelectionTotal);
        showSelectionSummary(0, null);

        // favorite icon
        this.viewHolder.imgAccountFav = this.viewHolder.listHeader.findViewById(R.id.imageViewAccountFav);

        // set listener click on favorite icon for change image
        this.viewHolder.imgAccountFav.setOnClickListener(v -> {
            // set status account
            mAccount.setFavorite(!(mAccount.getFavorite()));

            AccountRepository repo = new AccountRepository(getActivity());
            boolean updated = repo.save(mAccount);

            if (!updated) {
                Toast.makeText(getActivity(), getActivity().getResources().getString(R.string.db_update_failed), Toast.LENGTH_LONG).show();
            } else {
                setImageViewFavorite();
            }
        });

        // goto account
        this.viewHolder.imgGotoAccount = this.viewHolder.listHeader.findViewById(R.id.imageViewGotoAccount);
        this.viewHolder.imgGotoAccount.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), AccountEditActivity.class);
            intent.putExtra(AccountEditActivity.KEY_ACCOUNT_ID, mAccountId);
            intent.setAction(Intent.ACTION_EDIT);
            startActivity(intent);
        });
    }

    private boolean isStatusSelectionHandled(MenuItem item) {
        int id = item.getItemId();
        boolean result = true;

        // turn filters on/off
        TransactionStatuses status = null;

        if (id == R.id.menu_none) {
            status = TransactionStatuses.NONE;
        } else if (id == R.id.menu_reconciled) {
            status = TransactionStatuses.RECONCILED;
        } else if (id == R.id.menu_void) {
            status = TransactionStatuses.VOID;
        } else if (id == R.id.menu_follow_up) {
            status = TransactionStatuses.FOLLOWUP;
        } else if (id == R.id.menu_duplicate) {
            status = TransactionStatuses.DUPLICATE;
        } else {
            // not handled here.
            result = false;
        }

        if (result) {
            if (item.isChecked()) {
                // remove filter
                mFilter.transactionStatus.filter.remove(status.getCode());
                item.setChecked(false);
            } else {
                // add filter
                mFilter.transactionStatus.filter.add(status.getCode());
                item.setChecked(true);
            }

            loadTransactions();
        }

        return result;
    }

    private boolean isFilterSelected(MenuItem item) {
        long id = item.getItemId();

        if (id == R.id.menuTransactionFilters) {
            // show binaryDialog
            showFilterDialog();
            return true;
        }

        return false;
    }

    private void loadAccountsInto(final Spinner spinner) {
        if (spinner == null) return;

        AccountService accountService = new AccountService(getActivity());
        accountService.loadTransactionAccountsToSpinner(spinner);

        // e switching of accounts.
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> adapterView, View view, int i, long l) {
                // switch account.
                Cursor cursor = (Cursor) adapterView.getItemAtPosition(i);
                Account account = new Account();
                account.loadFromCursor(cursor);

                long accountId = account.getId();
                switchAccount(accountId);

                // color the spinner text of the selected item.
                int spinnerItemTextColor = ContextCompat.getColor(getActivity(), R.color.material_grey_50);
                ((TextView) spinner.getSelectedView()).setTextColor(spinnerItemTextColor);
            }

            @Override
            public void onNothingSelected(AdapterView<?> adapterView) {

            }
        });
    }

    /**
     * Refreshes the running balance.
     */
    private void populateRunningBalance() {
        Bundle arguments = prepareQuery();

        CalculateRunningBalanceTask2 task = new CalculateRunningBalanceTask2(
            getContext(), this.mAccountId, mFilter.dateRange.dateFrom, arguments);
        // events now handled in onEvent, using an event bus.
        task.execute();

        // the result is received in #onTaskComplete.
    }

    /**
     * Implementation using Rx instead of AsyncTask.
     */
    private void populateRunningBalanceRx() {
        Bundle arguments = prepareQuery();


    }

    /**
     * Prepare SQL query for record selection.
     * @return bundle with query
     */
    private Bundle prepareQuery() {
        WhereStatementGenerator where = new WhereStatementGenerator();

//        where.addStatement("(" + QueryAllData.TOACCOUNTID + "=" + Integer.toString(mAccountId) +
//            " OR " + QueryAllData.ACCOUNTID + "=" + Integer.toString(mAccountId) + ")");
        where.addStatement(
            where.concatenateOr(
                where.getStatement(ITransactionEntity.TOACCOUNTID, "=", mAccountId),
                where.getStatement(ITransactionEntity.ACCOUNTID, "=", mAccountId)
            ));

        where.addStatement(QueryAllData.Date, ">=", new MmxDate(mFilter.dateRange.dateFrom)
                .toIsoDateString());
        where.addStatement(QueryAllData.Date, "<=", new MmxDate(mFilter.dateRange.dateTo)
                .toIsoDateString()+"T23:59:59");

        // Status
        where.addStatement(QueryAllData.STATUS, "IN", mFilter.transactionStatus.getSqlParameters());

        // create a bundle to returns

        String sortArgument = QueryAllData.Date + " DESC, ";
        if (mSortTransactionsByType) {
            sortArgument += QueryAllData.TransactionType + ", ";
        }
        sortArgument += QueryAllData.ID + " DESC";

        Bundle args = new Bundle();
        args.putString(AllDataListFragment.KEY_ARGUMENTS_WHERE, where.getWhere());
        args.putString(AllDataListFragment.KEY_ARGUMENTS_SORT, sortArgument);

        return args;
    }

    private void reloadAccountInfo() {
        AccountRepository repo = new AccountRepository(getActivity());
        mAccount = repo.load(mAccountId);
    }

    private void restoreInstanceState(Bundle savedInstanceState) {
        if (savedInstanceState == null) return;

        mAccountId = savedInstanceState.getLong(KEY_CONTENT);

        mFilter.transactionStatus.filter = savedInstanceState.getStringArrayList(KEY_STATUS);
    }

    /**
     * refresh UI, show favorite icon
     */
    private void setImageViewFavorite() {
        if (mAccount.getFavorite()) {
            this.viewHolder.imgAccountFav.setBackgroundResource(R.drawable.ic_star);
        } else {
            this.viewHolder.imgAccountFav.setBackgroundResource(R.drawable.ic_star_outline);
        }
    }

    /**
     * Show the account balances in the header. For Investment accounts, shows the
     * investment summary (total, cash, market value, invested, gain/loss). For all
     * other account types shows the standard balance and reconciled balance.
     */
    private void setTextViewBalance() {
        reloadAccountInfo();
        if (mAccount == null) return;

        // Reconciled-row visibility must honor the HideReconciledAmounts preference rather than
        // being forced visible by this data reload (#2989).
        applyReconciledVisibility();

        if (mAccount.getType() == AccountTypes.INVESTMENT) {
            configureInvestmentHeader();
        } else {
            // Ensure investment-only rows are hidden and labels are reset (defensive reset
            // against view reuse across account types).
            if (this.viewHolder.txtAccountBalanceTitle != null)
                this.viewHolder.txtAccountBalanceTitle.setText(R.string.account_balance);
            setGone(this.viewHolder.tableRowCashBalance);
            setGone(this.viewHolder.tableRowMarketValue);
            setGone(this.viewHolder.tableRowInvested);
            setGone(this.viewHolder.tableRowGainLoss);
            if (this.viewHolder.txtAccountDifference != null) {
                View diffRow = (View) this.viewHolder.txtAccountDifference.getParent();
                if (diffRow != null) diffRow.setVisibility(View.GONE);
            }

            CurrencyService currencyService = new CurrencyService(getActivity().getApplicationContext());
            this.viewHolder.txtAccountBalance.setText(currencyService.getCurrencyFormatted(
                    mAccount.getCurrencyId(), mAccountBalance));
            this.viewHolder.txtAccountReconciled.setText(currencyService.getCurrencyFormatted(
                    mAccount.getCurrencyId(), mAccountReconciled));
            this.viewHolder.txtAccountDifference.setText(currencyService.getCurrencyFormatted(
                    mAccount.getCurrencyId(), mAccountReconciled.subtract(mAccountBalance)));
        }
    }

    private void configureInvestmentHeader() {
        CurrencyService currencyService = new CurrencyService(getActivity().getApplicationContext());
        long currencyId = mAccount.getCurrencyId();

        // Make the difference row visible (balance values are set after stock loading).
        if (this.viewHolder.txtAccountDifference != null) {
            View diffRow = (View) this.viewHolder.txtAccountDifference.getParent();
            if (diffRow != null) diffRow.setVisibility(View.VISIBLE);
        }

        // Show market value and invested rows; leave cash balance and gain/loss hidden.
        setVisible(this.viewHolder.tableRowMarketValue);
        setVisible(this.viewHolder.tableRowInvested);

        loadInvestmentSummary(currencyId, currencyService);
    }

    private void loadInvestmentSummary(long currencyId, CurrencyService currencyService) {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            StockRepository repo = new StockRepository(requireContext());
            List<Stock> stocks = repo.loadByAccount(mAccountId);

            Money marketValue = MoneyFactory.fromDouble(0);
            Money invested = MoneyFactory.fromDouble(0);
            for (Stock s : stocks) {
                marketValue = marketValue.add(s.getCurrentPrice().multiply(s.getNumberOfShares()));
                // invested uses cost basis (VALUE field) which includes commission
                invested = invested.add(s.getValue());
            }

            // mAccountBalance and mAccountReconciled from QueryAccountBills both include market
            // value in their totals. Subtract it to get true cash-only figures.
            final Money finalMarketValue = marketValue;
            final Money finalInvested = invested;
            final Money cashBalance = mAccountBalance.subtract(marketValue);
            final Money reconciledBalance = mAccountReconciled.subtract(marketValue);
            final Money difference = cashBalance.subtract(reconciledBalance);

            requireActivity().runOnUiThread(() -> {
                if (this.viewHolder.txtAccountBalance != null) {
                    this.viewHolder.txtAccountBalance.setText(
                            currencyService.getCurrencyFormatted(currencyId, cashBalance));
                }
                if (this.viewHolder.txtAccountReconciled != null) {
                    this.viewHolder.txtAccountReconciled.setText(
                            currencyService.getCurrencyFormatted(currencyId, reconciledBalance));
                }
                if (this.viewHolder.txtAccountDifference != null) {
                    this.viewHolder.txtAccountDifference.setText(
                            currencyService.getCurrencyFormatted(currencyId, difference));
                }
                if (this.viewHolder.txtMarketValue != null) {
                    this.viewHolder.txtMarketValue.setText(
                            currencyService.getCurrencyFormatted(currencyId, finalMarketValue));
                }
                if (this.viewHolder.txtInvested != null) {
                    this.viewHolder.txtInvested.setText(
                            currencyService.getCurrencyFormatted(currencyId, finalInvested));
                }
            });
        });
        executor.shutdown();
    }

    /**
     * Show, in the account header, how many transactions are selected and the sum of their
     * amounts. Hidden when nothing is selected.
     */
    private void showSelectionSummary(int selectedCount, AllDataListFragment.TotalsSummary totals) {
        if (this.viewHolder == null
                || this.viewHolder.txtSelectionTitle == null
                || this.viewHolder.txtSelectionTotal == null) return;

        View selectionRow = (View) this.viewHolder.txtSelectionTitle.getParent();
        boolean isRow = selectionRow instanceof TableRow;

        if (selectedCount <= 0 || getActivity() == null) {
            setGone(this.viewHolder.txtSelectionTitle);
            setGone(this.viewHolder.txtSelectionTotal);
            if (isRow) setGone(selectionRow);
            return;
        }

        CurrencyService currencyService = new CurrencyService(getActivity().getApplicationContext());
        String amountText;
        if (totals != null && totals.totalsByCurrency.size() == 1) {
            // all selected amounts are in one currency (the usual case): show it as is
            Map.Entry<Long, Money> entry = totals.totalsByCurrency.entrySet().iterator().next();
            amountText = currencyService.getCurrencyFormatted(entry.getKey(), entry.getValue());
        } else if (totals != null && !totals.totalsByCurrency.isEmpty()) {
            // mixed currencies (e.g. transfers between currencies): show the base-currency total
            amountText = currencyService.getBaseCurrencyFormatted(totals.baseTotal);
        } else {
            // e.g. only void transactions selected
            Money zero = MoneyFactory.fromString("0");
            amountText = mAccount != null
                    ? currencyService.getCurrencyFormatted(mAccount.getCurrencyId(), zero)
                    : currencyService.getBaseCurrencyFormatted(zero);
        }

        this.viewHolder.txtSelectionTitle.setText(getString(R.string.selected_transactions_count, selectedCount));
        this.viewHolder.txtSelectionTotal.setText(amountText);
        if (isRow) setVisible(selectionRow);
        setVisible(this.viewHolder.txtSelectionTitle);
        setVisible(this.viewHolder.txtSelectionTotal);
    }

    private void setVisible(View view) {
        if (view != null) view.setVisibility(View.VISIBLE);
    }

    private void setGone(View view) {
        if (view != null) view.setVisibility(View.GONE);
    }

    /**
     * Select the current account in the accounts dropdown.
     */
    private void selectCurrentAccount() {
        Spinner spinner = getAccountsSpinner();
        if (spinner == null) return;

        // find account
        SimpleCursorAdapter adapter = (SimpleCursorAdapter) spinner.getAdapter();
        if (adapter == null) return;

        Cursor cursor = adapter.getCursor();
        int position = Constants.NOT_SET_INT;

        for (int i = 0; i < adapter.getCount(); i++) {
            cursor.moveToPosition(i);
            String accountIdString = cursor.getString(cursor.getColumnIndexOrThrow(Account.ACCOUNTID));
            long accountId = Long.parseLong(accountIdString);
            if (accountId == mAccountId) {
                position = i;
                break;
            }
        }

        spinner.setSelection(position);
    }

    private void selectCurrentPeriod(Menu menu) {
        MenuItem item = menu.findItem(R.id.menu_period);
        if (item == null) return;

        SubMenu subMenu = item.getSubMenu();

        // on init, mark the default item as checked
        AppSettings settings = new AppSettings(getActivity());

        // A custom date range, when set, takes precedence over the pre-defined periods.
        if (settings.getLookAndFeelSettings().getShowTransactionsCustomRange() != null) {
            MenuItem customItem = subMenu.findItem(R.id.menu_custom_dates);
            if (customItem != null) customItem.setChecked(true);
            return;
        }

        DefinedDateRangeName rangeName = settings.getLookAndFeelSettings().getShowTransactions();
        if (rangeName == null) return;

        DefinedDateRanges ranges = new DefinedDateRanges(getActivity());
        DefinedDateRange range = ranges.get(rangeName);
        if (range == null) return;
        int id = range.menuResourceId;

        MenuItem itemToMark = subMenu.findItem(id);
        if (itemToMark == null) return;

        itemToMark.setChecked(true);
    }

    private void selectCurrentStatus(Menu menu) {
        MenuItem toolbarItem = menu.findItem(R.id.menuTransactionStatusSelector);
        if (toolbarItem == null) return;

        SubMenu subMenu = toolbarItem.getSubMenu();

        for (int i = 0; i < subMenu.size(); i++) {
            MenuItem subItem = subMenu.getItem(i);
            int menuId = subItem.getItemId();

            if (mFilter.transactionStatus.contains(menuId)) {
                subItem.setChecked(true);
            }
        }
    }

    private void switchAccount(long accountId) {
        if (accountId == mAccountId) return;

        // switch account. Reload transactions.
        mAccountId = accountId;
        reloadAccountInfo();
        requireActivity().invalidateOptionsMenu();
        mAllDataListFragment.accountId = accountId;
        mAllDataListFragment.loadData(prepareQuery());

        // hide account details bar if all accounts are selected
        if (accountId == Constants.NOT_SET) {
            /*
            See Watchlist Fragment for reference.
             */
//            mAllDataListFragment.getListView().removeHeaderView(this.viewHolder.listHeader);
            this.viewHolder.listHeader.findViewById(R.id.headerRow).setVisibility(View.GONE);
        } else {
            if (mAllDataListFragment.getListView().getHeaderViewsCount() == 0) {
                mAllDataListFragment.getListView().addHeaderView(this.viewHolder.listHeader);
            }
            this.viewHolder.listHeader.findViewById(R.id.headerRow).setVisibility(View.VISIBLE);
        }
    }

    private void showFilterDialog() {
        int numberOfRecords = mAllDataListFragment.getListAdapter().getCount();
        FilterDialogFragment dialog = FilterDialogFragment.newInstance(mFilter, mAccount, numberOfRecords);
        dialog.show(getActivity().getSupportFragmentManager(), TAG_FILTER_DIALOG);
    }

    private void showTransactionsFragment(ViewGroup header) {
        FragmentTransaction transaction = getChildFragmentManager().beginTransaction();

        mAllDataListFragment = AllDataListFragment.newInstance(mAccountId);

        // append search arguments
//        mAllDataListFragment.setArguments(prepareQuery());
        Bundle searchQuery = prepareQuery();
        mAllDataListFragment.getArguments().putAll(searchQuery);

        if (header != null) mAllDataListFragment.setListHeader(header);
        updateAllDataListFragmentShowBalance();
        mAllDataListFragment.setAutoStarLoader(false);
        mAllDataListFragment.setSearResultFragmentLoaderCallbacks(this);
        mAllDataListFragment.setOnSelectionChangedListener(this::showSelectionSummary);

        // add fragment
        transaction.replace(R.id.fragmentMain, mAllDataListFragment, getFragmentName());
        transaction.commit();
    }

    /**
     * start the activity of transaction management
     *
     * @param transId null set if you want to do a new transaction, or transaction id
     */
    private void startCheckingAccountActivity(Long transId) {
        // create intent, set Account ID
        Intent intent = new Intent(getActivity(), CheckingTransactionEditActivity.class);
        intent.putExtra(EditTransactionActivityConstants.KEY_ACCOUNT_ID, mAccountId);
        // check transId not null
        if (transId != null) {
            intent.putExtra(EditTransactionActivityConstants.KEY_TRANS_ID, transId);
            intent.setAction(Intent.ACTION_EDIT);
        } else {
            intent.setAction(Intent.ACTION_INSERT);
        }
        // launch activity
        startActivity(intent);
    }

    /**
     * start the activity of transaction management
     */
    private void startCheckingAccountActivity() {
        this.startCheckingAccountActivity(null);
    }

    private void refreshSettings() {
        LookAndFeelSettings mLookAndFeelSettings = new AppSettings(getActivity()).getLookAndFeelSettings();
        mSortTransactionsByType = mLookAndFeelSettings.getSortTransactionsByType();

        updateFilterDateRange();
        updateAllDataListFragmentShowBalance();

        getActivity().invalidateOptionsMenu();

        applyReconciledVisibility();
    }

    /**
     * Apply the HideReconciledAmounts preference to the reconciled balance row. This is the
     * single place that decides the reconciled-row visibility so that data reloads (which call
     * {@link #setTextViewBalance()}) do not override the user's setting (#2989).
     */
    private void applyReconciledVisibility() {
        if (getActivity() == null) return;
        boolean hideReconciled = new AppSettings(getActivity()).getLookAndFeelSettings().getHideReconciledAmounts();
        int visibility = hideReconciled ? View.GONE : View.VISIBLE;
        if (this.viewHolder.txtAccountReconciled != null) {
            this.viewHolder.txtAccountReconciled.setVisibility(visibility);
        }
        if (this.viewHolder.txtAccountReconciledTitle != null) {
            this.viewHolder.txtAccountReconciledTitle.setVisibility(visibility);
        }
    }

    private void updateFilterDateRange() {
        LookAndFeelSettings settings = new AppSettings(getActivity()).getLookAndFeelSettings();

        // A custom date range, when set, takes precedence over the pre-defined periods.
        DateRange customRange = settings.getShowTransactionsCustomRange();
        if (customRange != null) {
            mFilter.dateRange = customRange;
            return;
        }

        DefinedDateRangeName rangeName = settings.getShowTransactions();
        DefinedDateRanges ranges = new DefinedDateRanges(getActivity());
        DefinedDateRange range = ranges.get(rangeName);

        mFilter.dateRange = new MmxDateTimeUtils().getDateRangeForPeriod(getActivity(), range.nameResourceId);
    }

    private void updateAllDataListFragmentShowBalance() {
        if (mAllDataListFragment == null) {
            return;
        }

        mAllDataListFragment.setShownBalance(PreferenceManager.getDefaultSharedPreferences(getActivity())
                .getBoolean(getString(PreferenceConstants.PREF_TRANSACTION_SHOWN_BALANCE), false));
    }
}
