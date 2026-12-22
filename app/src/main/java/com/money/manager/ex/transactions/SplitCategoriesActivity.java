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
package com.money.manager.ex.transactions;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.money.manager.ex.Constants;
import com.money.manager.ex.R;
import com.money.manager.ex.common.Calculator;
import com.money.manager.ex.common.CategoryListActivity;
import com.money.manager.ex.common.CommonSplitCategoryLogic;
import com.money.manager.ex.common.MmxBaseFragmentActivity;
import com.money.manager.ex.core.Core;
import com.money.manager.ex.core.MenuHelper;
import com.money.manager.ex.core.TransactionTypes;
import com.money.manager.ex.currency.CurrencyService;
import com.money.manager.ex.database.ISplitTransaction;
import com.money.manager.ex.transactions.events.AmountEntryRequestedEvent;
import com.money.manager.ex.transactions.events.CategoryRequestedEvent;
import com.money.manager.ex.transactions.events.SplitItemRemovedEvent;

import org.greenrobot.eventbus.Subscribe;
import org.parceler.Parcels;

import java.util.ArrayList;
import java.util.List;

import info.javaperformance.money.Money;

public class SplitCategoriesActivity
    extends MmxBaseFragmentActivity {

    public static final String KEY_SPLIT_TRANSACTION = "SplitCategoriesActivity:ArraysSplitTransaction";
    public static final String KEY_SPLIT_TRANSACTION_DELETED = "SplitCategoriesActivity:ArraysSplitTransactionDeleted";
    public static final String KEY_TRANSACTION_TYPE = "SplitCategoriesActivity:TransactionType";
    public static final String KEY_DATASET_TYPE = "SplitCategoriesActivity:DatasetType";
    public static final String KEY_CURRENCY_ID = "SplitCategoriesActivity:CurrencyId";

    public static final String INTENT_RESULT_SPLIT_TRANSACTION = "SplitCategoriesActivity:ResultSplitTransaction";
    public static final String INTENT_RESULT_SPLIT_TRANSACTION_DELETED = "SplitCategoriesActivity:ResultSplitTransactionDeleted";

    private static final int REQUEST_PICK_CATEGORY = 1;

    /**
     * The name of the entity to create when adding split transactions.
     * Needed to distinguish between SplitCategory and SplitRecurringCategory.
     */
    private String entityTypeName = null;
    private ArrayList<ISplitTransaction> mSplitDeleted = null;
    private SplitCategoriesAdapter mAdapter;
    private TextView mSplitTotalTextView;
    private ColorStateList mDefaultTotalColors;
    private CurrencyService mCurrencyService;
    private final RecyclerView.AdapterDataObserver mTotalObserver = new RecyclerView.AdapterDataObserver() {
        @Override
        public void onChanged() {
            updateSplitTotal();
        }

        @Override
        public void onItemRangeChanged(int positionStart, int itemCount) {
            updateSplitTotal();
        }

        @Override
        public void onItemRangeInserted(int positionStart, int itemCount) {
            updateSplitTotal();
        }

        @Override
        public void onItemRangeRemoved(int positionStart, int itemCount) {
            updateSplitTotal();
        }
    };
    private RecyclerView mRecyclerView;
    private final int amountRequestOffset = 1000; // used to offset the request number for Amounts.

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mAdapter = new SplitCategoriesAdapter();

        handleIntent();

        // restore collections
        if (savedInstanceState != null) {
            mAdapter.splitTransactions = Parcels.unwrap(savedInstanceState.getParcelable(KEY_SPLIT_TRANSACTION));
            mSplitDeleted = Parcels.unwrap(savedInstanceState.getParcelable(KEY_SPLIT_TRANSACTION_DELETED));
        }

        // If this is a new split (no existing split categories), then create the first one.
        if(mAdapter.splitTransactions == null || mAdapter.splitTransactions.isEmpty()) {
            addSplitTransaction();
        }

        setContentView(R.layout.activity_split_categories);

        mRecyclerView = findViewById(R.id.splitsRecyclerView);

        setDisplayHomeAsUpEnabled(true);

        mCurrencyService = new CurrencyService(this);
        mSplitTotalTextView = findViewById(R.id.textViewSplitTotal);
        mDefaultTotalColors = mSplitTotalTextView.getTextColors();
        initRecyclerView();
        updateSplitTotal();

        findViewById(R.id.fab).setOnClickListener(view -> addSplitTransaction());
    }

    @Override
    protected void onDestroy() {
        mAdapter.unregisterAdapterDataObserver(mTotalObserver);
        super.onDestroy();
    }

    public static String formatSplitTotal(List<ISplitTransaction> splits, long currencyId,
                                          CurrencyService currencyService) {
        return formatAmount(CommonSplitCategoryLogic.calculateSum(splits), currencyId, currencyService);
    }

    private static String formatAmount(Money total, long currencyId, CurrencyService currencyService) {
        return currencyId != Constants.NOT_SET
                ? currencyService.getCurrencyFormatted(currencyId, total)
                : currencyService.getBaseCurrencyFormatted(total);
    }

    private void updateSplitTotal() {
        Money total = CommonSplitCategoryLogic.calculateSum(mAdapter.splitTransactions);
        mSplitTotalTextView.setText(formatAmount(total, mAdapter.currencyId, mCurrencyService));
        if (total.toDouble() < 0) {
            mSplitTotalTextView.setTextColor(ContextCompat.getColor(this, R.color.material_red_700));
        } else {
            mSplitTotalTextView.setTextColor(mDefaultTotalColors);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        super.onCreateOptionsMenu(menu);

        new MenuHelper(this, menu).addSaveToolbarIcon();

        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == MenuHelper.save) {
            return onActionDoneClick();
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void handleActivityResult(int requestCode, int resultCode, Intent data) {

        if ((resultCode != Activity.RESULT_OK) || (data == null)) return;

        if (requestCode == REQUEST_PICK_CATEGORY) {
            long categoryId = data.getLongExtra(CategoryListActivity.INTENT_RESULT_CATEGID, Constants.NOT_SET);
            int location = data.getIntExtra(CategoryListActivity.KEY_REQUEST_ID, Constants.NOT_SET_INT);

            ISplitTransaction split = mAdapter.splitTransactions.get(location);
            split.setCategoryId(categoryId);

            mAdapter.notifyItemChanged(location);
        }

        if (requestCode >= amountRequestOffset) {
            int id = requestCode - amountRequestOffset;
            Money amount = Calculator.getAmountFromResult(data);
            onAmountEntered(id, amount);
        }
    }

    public boolean onActionDoneClick() {
        List<ISplitTransaction> allSplitTransactions = mAdapter.splitTransactions;
        Core core = new Core(this);

        // Validate Category.
        for (int i = 0; i < allSplitTransactions.size(); i++) {
            ISplitTransaction splitTransaction = allSplitTransactions.get(i);
            if (splitTransaction.getCategoryId() == Constants.NOT_SET) {
                core.alert(R.string.error_category_not_selected);
                return false;
            }
        }

        // total amount must not be negative.
        if (CommonSplitCategoryLogic.calculateSum(allSplitTransactions).toDouble() < 0) {
            core.alert(R.string.split_amount_negative);
            return false;
        }

        Intent result = new Intent();
        result.putExtra(INTENT_RESULT_SPLIT_TRANSACTION, Parcels.wrap(allSplitTransactions));
        result.putExtra(INTENT_RESULT_SPLIT_TRANSACTION_DELETED, Parcels.wrap(mSplitDeleted));
        setResult(RESULT_OK, result);
        finish();

        return true;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);

        outState.putParcelable(KEY_SPLIT_TRANSACTION, Parcels.wrap(mAdapter.splitTransactions));

        if (mSplitDeleted != null) {
            outState.putParcelable(KEY_SPLIT_TRANSACTION_DELETED, Parcels.wrap(mSplitDeleted));
        }
    }

    /*
        Events
     */

    @Subscribe
    public void onEvent(SplitItemRemovedEvent event) {
        onRemoveItem(event.entity);
    }

    @Subscribe
    public void onEvent(AmountEntryRequestedEvent event) {
        launchActivityForResult(Calculator.forActivity(this)
                .currency(mAdapter.currencyId)
                .amount(event.amount)
            .buildIntent(), event.requestId + amountRequestOffset);
    }

    @Subscribe
    public void onEvent(CategoryRequestedEvent event) {
        showCategorySelector(event.requestId);
    }

    /*
        Private
     */

    private void addSplitTransaction() {
        ISplitTransaction entity = SplitItemFactory.create(this.entityTypeName, mAdapter.transactionType);

        mAdapter.splitTransactions.add(entity);

        int position = mAdapter.splitTransactions.size() - 1;
        mAdapter.notifyItemInserted(position);

        if (mRecyclerView != null) {
//            mRecyclerView.smoothScrollToPosition(position);
            mRecyclerView.scrollToPosition(position);
        }
    }

    private void handleIntent() {
        Intent intent = getIntent();
        if (intent == null) return;

        this.entityTypeName = intent.getStringExtra(KEY_DATASET_TYPE);

        long transactionType = intent.getLongExtra(KEY_TRANSACTION_TYPE, 0);
        mAdapter.transactionType = TransactionTypes.values()[(int)transactionType];

        mAdapter.currencyId = intent.getLongExtra(KEY_CURRENCY_ID, Constants.NOT_SET);

        List<ISplitTransaction> splits = Parcels.unwrap(intent.getParcelableExtra(KEY_SPLIT_TRANSACTION));
        if (splits != null) {
            mAdapter.splitTransactions = splits;
        }
        mSplitDeleted = Parcels.unwrap(intent.getParcelableExtra(KEY_SPLIT_TRANSACTION_DELETED));
    }

    private void initRecyclerView() {
//        mRecyclerView = (RecyclerView) findViewById(R.id.splitsRecyclerView);
        if (mRecyclerView == null) return;

        // adapter
        mRecyclerView.setAdapter(mAdapter);
        mAdapter.registerAdapterDataObserver(mTotalObserver);

        // layout manager - LinearLayoutManager
        mRecyclerView.setLayoutManager(new LinearLayoutManager(this));

        // Support for swipe-to-dismiss
        ItemTouchHelper.Callback swipeCallback = new SplitItemTouchCallback(mAdapter);
        ItemTouchHelper touchHelper = new ItemTouchHelper(swipeCallback);
        touchHelper.attachToRecyclerView(mRecyclerView);
    }

    private void onAmountEntered(int requestId, Money amount) {
        if (amount.toDouble() < 0) {
            showInvalidAmountDialog();
            return;
        }
        // The amount is always positive, ensured by the validation above.

        ISplitTransaction split = mAdapter.splitTransactions.get(requestId);

        Money adjustedAmount = CommonSplitCategoryLogic.getStorageAmount(mAdapter.transactionType, amount, split);
        split.setAmount(adjustedAmount);

        mAdapter.notifyItemChanged(requestId);
    }

    private void onRemoveItem(ISplitTransaction splitTransaction) {
        if (splitTransaction == null) return;

        if (mSplitDeleted == null) {
            mSplitDeleted = new ArrayList<>();
        }

        // Add item to delete. Only if not a new, non-saved split item.
        if (splitTransaction.getId() != null && splitTransaction.getId() != Constants.NOT_SET) {
            // not new split transaction
            mSplitDeleted.add(splitTransaction);
        }
    }

    private void showCategorySelector(int requestId) {
        Intent intent = new Intent(this, CategoryListActivity.class);
        intent.setAction(Intent.ACTION_PICK);

        // add id of the item that requested the category.
        intent.putExtra(CategoryListActivity.KEY_REQUEST_ID, requestId);

        launchActivityForResult(intent, REQUEST_PICK_CATEGORY);
    }

    private void showInvalidAmountDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.error)
                .setMessage(R.string.error_amount_must_be_positive)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    // Handle positive button click if needed
                    dialog.dismiss();
                })
                .show();
    }
}
