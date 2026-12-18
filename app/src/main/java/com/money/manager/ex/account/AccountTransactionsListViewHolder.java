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

import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * A view holder for the account transactions list fragment.
 */
public class AccountTransactionsListViewHolder {
    public TextView txtAccountBalanceTitle;
    public TextView txtAccountBalance;
    public TextView txtAccountReconciled;
    public TextView txtAccountReconciledTitle;
    public TextView txtAccountDifference;
    public ImageView imgAccountFav;
    public ImageView imgGotoAccount;
    public ViewGroup listHeader;

    // Investment account header fields
    public View tableRowCashBalance;
    public TextView txtCashBalance;
    public View tableRowMarketValue;
    public TextView txtMarketValue;
    public View tableRowInvested;
    public TextView txtInvested;
    public View tableRowGainLoss;
    public TextView txtGainLoss;

    // Multi-selection summary (number of selected transactions and sum of their amounts)
    public TextView txtSelectionTitle;
    public TextView txtSelectionTotal;
}
