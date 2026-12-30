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
package com.money.manager.ex.database;

import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;

import com.money.manager.ex.R;
import com.money.manager.ex.settings.AppSettings;
import com.money.manager.ex.settings.LookAndFeelSettings;
import com.money.manager.ex.utils.MmxFileUtils;

/**
 * Select account bills = account data with balances.
 */
public class QueryAccountBills
        extends Dataset {

    public static final String ACCOUNTID = "ACCOUNTID";
    public static final String ACCOUNTNAME = "ACCOUNTNAME";
    public static final String STATUS = "STATUS";
    public static final String FAVORITEACCT = "FAVORITEACCT";
    public static final String CURRENCYID = "CURRENCYID";
    public static final String ACCOUNTTYPE = "ACCOUNTTYPE";
    public static final String TOTAL = "TOTAL";
    public static final String RECONCILED = "RECONCILED";
    public static final String TOTALBASECONVRATE = "TOTALBASECONVRATE";
    public static final String RECONCILEDBASECONVRATE = "RECONCILEDBASECONVRATE";

    private long accountId;
    private String accountName;
    private String status;
    private String favoriteAcct;
    private String accountType;
    private long currencyId;
    private double total;
    private double reconciled;
    private double totalBaseConvRate;
    private double reconciledBaseConvRate;

    private final Context context;

    // constructor
    public QueryAccountBills(Context context) {
        super(MmxFileUtils.getRawAsString(context, R.raw.query_account_bills), DatasetType.QUERY, "accountbills");

        this.context = context.getApplicationContext();
    }

    public double getReconciled() {
        return reconciled;
    }

    public void setReconciled(double reconciled) {
        this.reconciled = reconciled;
    }

    public double getTotalBaseConvRate() {
        return totalBaseConvRate;
    }

    public void setTotalBaseConvRate(double totalBaseConvRate) {
        this.totalBaseConvRate = totalBaseConvRate;
    }

    public double getReconciledBaseConvRate() {
        return reconciledBaseConvRate;
    }

    public void setReconciledBaseConvRate(double reconciledBaseConvRate) {
        this.reconciledBaseConvRate = reconciledBaseConvRate;
    }

    /**
     * @return the accountId
     */
    public long getAccountId() {
        return accountId;
    }

    /**
     * @param accountId the accountId to set
     */
    public void setAccountId(long accountId) {
        this.accountId = accountId;
    }

    /**
     * @return the accountName
     */
    public String getAccountName() {
        return accountName;
    }

    /**
     * @param accountName the accountName to set
     */
    public void setAccountName(String accountName) {
        this.accountName = accountName;
    }

    @Override
    public String[] getAllColumns() {
        return new String[]{"ACCOUNTID AS _id", ACCOUNTID, ACCOUNTNAME, STATUS, FAVORITEACCT,
                CURRENCYID, ACCOUNTTYPE, TOTAL, RECONCILED, TOTALBASECONVRATE,
                RECONCILEDBASECONVRATE};
    }

    /**
     * @return the currencyId
     */
    public long getCurrencyId() {
        return currencyId;
    }

    /**
     * @param currencyId the currencyId to set
     */
    public void setCurrencyId(long currencyId) {
        this.currencyId = currencyId;
    }

    /**
     * @return the favoriteAcct
     */
    public String getFavoriteAcct() {
        return favoriteAcct;
    }

    /**
     * @param favoriteAcct the favoriteAcct to set
     */
    public void setFavoriteAcct(String favoriteAcct) {
        this.favoriteAcct = favoriteAcct;
    }

    /**
     * Filter for the Home screen and its widgets, from the Look & Feel preferences.
     * @return selection for open and / or favourite accounts, null when all accounts are visible
     */
    public String getFilterAccountSelection() {
        LookAndFeelSettings settings = new AppSettings(this.context).getLookAndFeelSettings();

        // check if show only open accounts
        String where = settings.getViewOpenAccounts() ? "LOWER(" + STATUS + ")='open'" : null;
        // check if show fav accounts
        if (settings.getViewFavouriteAccounts()) {
            where = DatabaseUtils.concatenateWhere(where, "LOWER(" + FAVORITEACCT + ")='true'");
        }

        return where;
    }

    /**
     * @return the status
     */
    public String getStatus() {
        return status;
    }

    /**
     * @param status the status to set
     */
    public void setStatus(String status) {
        this.status = status;
    }

    /**
     * @return the total
     */
    public double getTotal() {
        return total;
    }

    /**
     * @param total the total to set
     */
    public void setTotal(double total) {
        this.total = total;
    }

    /**
     * @return the accountType
     */
    public String getAccountType() {
        return accountType;
    }

    /**
     * @param accountType the accountType to set
     */
    public void setAccountType(String accountType) {
        this.accountType = accountType;
    }

    @Override
    public void setValueFromCursor(Cursor c) {
        if (c == null) return;

        if (!(c.getColumnCount() == this.getAllColumns().length)) {
            return;
        }

        this.setAccountId(c.getLong(c.getColumnIndexOrThrow(ACCOUNTID)));
        this.setAccountName(c.getString(c.getColumnIndexOrThrow(ACCOUNTNAME)));
        this.setAccountType(c.getString(c.getColumnIndexOrThrow(ACCOUNTTYPE)));
        this.setCurrencyId(c.getLong(c.getColumnIndexOrThrow(CURRENCYID)));
        this.setFavoriteAcct(c.getString(c.getColumnIndexOrThrow(FAVORITEACCT)));
        this.setReconciled(c.getDouble(c.getColumnIndexOrThrow(RECONCILED)));
        this.setReconciledBaseConvRate(c.getDouble(c.getColumnIndexOrThrow(RECONCILEDBASECONVRATE)));
        this.setStatus(c.getString(c.getColumnIndexOrThrow(STATUS)));
        this.setTotal(c.getDouble(c.getColumnIndexOrThrow(TOTAL)));
        this.setTotalBaseConvRate(c.getDouble(c.getColumnIndexOrThrow(TOTALBASECONVRATE)));
    }
}
