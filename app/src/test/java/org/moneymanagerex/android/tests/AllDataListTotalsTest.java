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
package org.moneymanagerex.android.tests;

import android.database.MatrixCursor;
import android.util.SparseBooleanArray;

import com.money.manager.ex.Constants;
import com.money.manager.ex.common.AllDataListFragment;
import com.money.manager.ex.common.AllDataListFragment.SelectionSummary;
import com.money.manager.ex.common.AllDataListFragment.TotalsSummary;
import com.money.manager.ex.core.FormatUtilities;
import com.money.manager.ex.currency.CurrencyService;
import com.money.manager.ex.database.QueryAllData;
import com.money.manager.ex.database.QueryMobileData;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.HashMap;
import java.util.Map;

import info.javaperformance.money.Money;
import info.javaperformance.money.MoneyFactory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for per-currency totals aggregation and footer formatting in {@link AllDataListFragment}.
 */
@RunWith(RobolectricTestRunner.class)
public class AllDataListTotalsTest {

    private static final long USD_ID = 1L;
    private static final long EUR_ID = 2L;
    private static final long THB_ID = 5L;

    private static final String[] ALL_DATA_COLUMNS = new String[] {
            QueryAllData.TransactionType,
            QueryAllData.CURRENCYID,
            QueryAllData.ToCurrencyId,
            QueryAllData.AMOUNT,
            QueryAllData.ToAmount,
            QueryAllData.ISSTOCKLINKED,
            QueryAllData.TXTOACCOUNTID,
            QueryAllData.STATUS,
            QueryAllData.ACCOUNTID
    };

    private static final String[] MOBILE_DATA_COLUMNS = new String[] {
            QueryMobileData.TransactionType,
            QueryMobileData.CURRENCYID,
            QueryMobileData.ToCurrencyID,
            QueryMobileData.Amount,
            QueryMobileData.TOTRANSAMOUNT,
            QueryMobileData.Status,
            QueryMobileData.ACCOUNTID
    };

    private CurrencyService currencyService;

    @Before
    public void setUp() {
        currencyService = createMockCurrencyService(0.90, 0.025);
    }

    @Test
    public void singleSecondaryCurrencyShowsBaseAndNativeTotals() {
        CurrencyService issueCurrencyService = createMockCurrencyService(786.12 / 853.50, 0.025);

        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);
        AllDataRow.withdrawal(USD_ID, -500.00, 10L).addTo(cursor);
        AllDataRow.withdrawal(USD_ID, -353.50, 10L).addTo(cursor);

        TotalsSummary totals = AllDataListFragment.calculateTotalsFromCursor(
                cursor, Constants.NOT_SET, issueCurrencyService);
        String formatted = AllDataListFragment.formatFooterTotals(
                cursor.getCount(), "records", totals, issueCurrencyService);

        assertEquals(1, totals.totalsByCurrency.size());
        assertEquals(MoneyFactory.fromString("-853.50"), totals.totalsByCurrency.get(USD_ID));
        assertEquals("2 records, -786,12 €\n(-853,50 $)", formatted);
    }

    @Test
    public void baseCurrencyOnlyKeepsSingleLineFormat() {
        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);
        AllDataRow.withdrawal(EUR_ID, -40.00, 20L).addTo(cursor);
        AllDataRow.withdrawal(EUR_ID, -60.00, 20L).addTo(cursor);

        TotalsSummary totals = AllDataListFragment.calculateTotalsFromCursor(
                cursor, Constants.NOT_SET, currencyService);
        String formatted = AllDataListFragment.formatFooterTotals(
                cursor.getCount(), "records", totals, currencyService);

        assertEquals(MoneyFactory.fromString("-100.00"), totals.baseTotal);
        assertEquals("2 records, -100,00 €", formatted);
    }

    @Test
    public void mixedBaseAndSecondaryCurrenciesOrdersBaseFirstThenByCurrencyId() {
        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);
        AllDataRow.withdrawal(USD_ID, -100.00, 10L).addTo(cursor);
        AllDataRow.withdrawal(EUR_ID, -50.00, 20L).addTo(cursor);
        AllDataRow.withdrawal(USD_ID, -50.00, 10L).addTo(cursor);

        TotalsSummary totals = AllDataListFragment.calculateTotalsFromCursor(
                cursor, Constants.NOT_SET, currencyService);
        String formatted = AllDataListFragment.formatFooterTotals(
                cursor.getCount(), "records", totals, currencyService);

        assertEquals(MoneyFactory.fromString("-185.00"), totals.baseTotal);
        assertEquals(MoneyFactory.fromString("-50.00"), totals.totalsByCurrency.get(EUR_ID));
        assertEquals(MoneyFactory.fromString("-150.00"), totals.totalsByCurrency.get(USD_ID));
        assertEquals("3 records, -185,00 €\n(-50,00 €)\n(-150,00 $)", formatted);
    }

    @Test
    public void multipleSecondaryCurrenciesAreSortedByCurrencyId() {
        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);
        // Add THB (ID 5) before USD (ID 1) to verify deterministic currency ID ordering.
        AllDataRow.withdrawal(THB_ID, -1000.00, 30L).addTo(cursor);
        AllDataRow.withdrawal(USD_ID, -100.00, 10L).addTo(cursor);

        TotalsSummary totals = AllDataListFragment.calculateTotalsFromCursor(
                cursor, Constants.NOT_SET, currencyService);
        String formatted = AllDataListFragment.formatFooterTotals(
                cursor.getCount(), "records", totals, currencyService);

        assertEquals(MoneyFactory.fromString("-115.00"), totals.baseTotal);
        assertEquals("2 records, -115,00 €\n(-100,00 $)\n(-1.000,00 ฿)", formatted);
    }

    @Test
    public void excludesVoidAndStockLinkedTransfersAndKeepsNonTransferStockRows() {
        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);
        AllDataRow.withdrawal(EUR_ID, -40.00, 20L).addTo(cursor);
        AllDataRow.withdrawal(EUR_ID, -99.00, 20L).status("V").addTo(cursor);
        AllDataRow.withdrawal(USD_ID, -50.00, 10L).status("v").addTo(cursor);
        AllDataRow.withdrawal(USD_ID, -200.00, 10L).stockLinked(20L).addTo(cursor);
        AllDataRow.withdrawal(USD_ID, -100.00, 10L).stockLinked(Constants.NOT_SET).addTo(cursor);

        TotalsSummary totals = AllDataListFragment.calculateTotalsFromCursor(
                cursor, Constants.NOT_SET, currencyService);
        String formatted = AllDataListFragment.formatFooterTotals(
                cursor.getCount(), "records", totals, currencyService);

        assertEquals(MoneyFactory.fromString("-130.00"), totals.baseTotal);
        assertEquals(MoneyFactory.fromString("-40.00"), totals.totalsByCurrency.get(EUR_ID));
        assertEquals(MoneyFactory.fromString("-100.00"), totals.totalsByCurrency.get(USD_ID));
        assertEquals("5 records, -130,00 €\n(-40,00 €)\n(-100,00 $)", formatted);
    }

    @Test
    public void queryMobileDataCursorWithoutStockColumnsWorksCleanly() {
        MatrixCursor cursor = new MatrixCursor(MOBILE_DATA_COLUMNS);
        cursor.addRow(new Object[] { "Withdrawal", USD_ID, USD_ID, -50.00, 50.00, "", 10L });
        cursor.addRow(new Object[] { "Withdrawal", USD_ID, USD_ID, -50.00, 50.00, "", 10L });

        TotalsSummary totals = AllDataListFragment.calculateTotalsFromCursor(
                cursor, Constants.NOT_SET, currencyService);
        String formatted = AllDataListFragment.formatFooterTotals(
                cursor.getCount(), "records", totals, currencyService);

        assertEquals(MoneyFactory.fromString("-90.00"), totals.baseTotal);
        assertEquals(MoneyFactory.fromString("-100.00"), totals.totalsByCurrency.get(USD_ID));
        assertEquals("2 records, -90,00 €\n(-100,00 $)", formatted);
    }

    @Test
    public void emptyCursorRendersZeroBaseTotal() {
        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);

        TotalsSummary totals = AllDataListFragment.calculateTotalsFromCursor(
                cursor, Constants.NOT_SET, currencyService);
        String formatted = AllDataListFragment.formatFooterTotals(
                cursor.getCount(), "records", totals, currencyService);

        assertEquals(MoneyFactory.fromString("0"), totals.baseTotal);
        assertTrue(totals.totalsByCurrency.isEmpty());
        assertEquals("0 records, 0,00 €", formatted);
    }

    @Test
    public void restoresOriginalCursorPositionAfterCalculation() {
        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);
        AllDataRow.withdrawal(EUR_ID, -10.00, 20L).addTo(cursor);
        AllDataRow.withdrawal(USD_ID, -20.00, 10L).addTo(cursor);
        AllDataRow.deposit(EUR_ID, 30.00, 20L).addTo(cursor);
        cursor.moveToPosition(1);

        AllDataListFragment.calculateTotalsFromCursor(cursor, Constants.NOT_SET, currencyService);

        assertEquals(1, cursor.getPosition());
    }

    @Test
    public void transfersIgnoredWhenSearchingAllAccounts() {
        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);
        AllDataRow.transfer(USD_ID, -100.00, 10L).to(EUR_ID, 90.00, 20L).addTo(cursor);
        AllDataRow.deposit(EUR_ID, 50.00, 20L).addTo(cursor);

        TotalsSummary totals = AllDataListFragment.calculateTotalsFromCursor(
                cursor, Constants.NOT_SET, currencyService);
        String formatted = AllDataListFragment.formatFooterTotals(
                cursor.getCount(), "records", totals, currencyService);

        assertEquals(MoneyFactory.fromString("50.00"), totals.baseTotal);
        assertEquals(1, totals.totalsByCurrency.size());
        assertFalse(totals.totalsByCurrency.containsKey(USD_ID));
        assertEquals("2 records, 50,00 €", formatted);
    }

    @Test
    public void crossCurrencyTransfersUseSourceCurrencyForOutgoingAndDestCurrencyForIncoming() {
        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);
        // Outgoing from account 10 (USD) to account 20 (EUR): -100 USD -> +90 EUR
        AllDataRow.transfer(USD_ID, -100.00, 10L).to(EUR_ID, 90.00, 20L).addTo(cursor);
        // Incoming from account 20 (EUR) to account 10 (USD): -45 EUR -> +50 USD
        AllDataRow.transfer(EUR_ID, -45.00, 20L).to(USD_ID, 50.00, 10L).addTo(cursor);

        // Perspective of USD account (10): -100 USD outgoing + 50 USD incoming = -50 USD (-45 EUR)
        TotalsSummary usdAccountTotals = AllDataListFragment.calculateTotalsFromCursor(
                cursor, 10L, currencyService);
        String usdFormatted = AllDataListFragment.formatFooterTotals(
                cursor.getCount(), "records", usdAccountTotals, currencyService);

        assertEquals(MoneyFactory.fromString("-45.00"), usdAccountTotals.baseTotal);
        assertEquals(1, usdAccountTotals.totalsByCurrency.size());
        assertEquals(MoneyFactory.fromString("-50.00"), usdAccountTotals.totalsByCurrency.get(USD_ID));
        assertEquals("2 records, -45,00 €\n(-50,00 $)", usdFormatted);

        // Perspective of EUR account (20): +90 EUR incoming - 45 EUR outgoing = +45 EUR
        TotalsSummary eurAccountTotals = AllDataListFragment.calculateTotalsFromCursor(
                cursor, 20L, currencyService);
        String eurFormatted = AllDataListFragment.formatFooterTotals(
                cursor.getCount(), "records", eurAccountTotals, currencyService);

        assertEquals(MoneyFactory.fromString("45.00"), eurAccountTotals.baseTotal);
        assertEquals(1, eurAccountTotals.totalsByCurrency.size());
        assertEquals(MoneyFactory.fromString("45.00"), eurAccountTotals.totalsByCurrency.get(EUR_ID));
        assertEquals("2 records, 45,00 €", eurFormatted);
    }

    private static SparseBooleanArray checked(int... positions) {
        SparseBooleanArray checked = new SparseBooleanArray();
        for (int position : positions) checked.put(position, true);
        return checked;
    }

    @Test
    public void selectionSkipsUncheckedAndInvalidPositionsAndRestoresCursor() {
        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);
        AllDataRow.deposit(USD_ID, 20.25, 10L).addTo(cursor);
        AllDataRow.deposit(USD_ID, 100, 10L).addTo(cursor);
        AllDataRow.withdrawal(USD_ID, -7.50, 10L).addTo(cursor);
        AllDataRow.deposit(USD_ID, 200, 10L).addTo(cursor);
        cursor.moveToPosition(1);
        SparseBooleanArray positions = checked(-1, 0, 2, cursor.getCount());
        positions.put(1, false);

        SelectionSummary summary = AllDataListFragment.calculateSelectedTotalsFromCursor(
                cursor, positions, 10L, currencyService);

        assertEquals(1, cursor.getPosition());
        assertEquals(2, summary.selectedCount);
        assertEquals(MoneyFactory.fromString("12.75"), summary.totals.totalsByCurrency.get(USD_ID));
        assertEquals("12,75 $", AllDataListFragment.formatSelectedAmount(summary, USD_ID, currencyService));
    }

    @Test
    public void selectedTransfersCountInBothViewsButOnlyAffectAccountAmounts() {
        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);
        AllDataRow.transfer(USD_ID, -100, 10L).to(EUR_ID, 90, 20L).addTo(cursor);
        AllDataRow.transfer(EUR_ID, -45, 20L).to(USD_ID, 50, 10L).addTo(cursor);

        SelectionSummary account = AllDataListFragment.calculateSelectedTotalsFromCursor(
                cursor, checked(0, 1), 10L, currencyService);
        assertEquals(2, account.selectedCount);
        assertEquals(MoneyFactory.fromString("-50"), account.totals.totalsByCurrency.get(USD_ID));

        SelectionSummary all = AllDataListFragment.calculateSelectedTotalsFromCursor(
                cursor, checked(0, 1), Constants.NOT_SET, currencyService);
        assertEquals(2, all.selectedCount);
        assertTrue(all.totals.totalsByCurrency.isEmpty());
        assertTrue(all.totals.baseTotal.isZero());
    }

    @Test
    public void voidSelectionShowsZeroInAccountCurrency() {
        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);
        AllDataRow.withdrawal(USD_ID, -25, 10L).status("V").addTo(cursor);
        SelectionSummary summary = AllDataListFragment.calculateSelectedTotalsFromCursor(
                cursor, checked(0), 10L, currencyService);
        assertEquals(1, summary.selectedCount);
        assertTrue(summary.totals.baseTotal.isZero());
        assertTrue(summary.totals.totalsByCurrency.isEmpty());
        assertEquals("0,00 $", AllDataListFragment.formatSelectedAmount(summary, USD_ID, currencyService));
    }

    @Test
    public void allAccountsSelectionUsesNativeCurrencyUntilCurrenciesAreMixed() {
        MatrixCursor cursor = new MatrixCursor(ALL_DATA_COLUMNS);
        AllDataRow.deposit(USD_ID, 100, 10L).addTo(cursor);
        AllDataRow.withdrawal(EUR_ID, -20, 20L).addTo(cursor);
        SelectionSummary single = AllDataListFragment.calculateSelectedTotalsFromCursor(
                cursor, checked(0), Constants.NOT_SET, currencyService);
        assertEquals("100,00 $", AllDataListFragment.formatSelectedAmount(single, null, currencyService));

        SelectionSummary mixed = AllDataListFragment.calculateSelectedTotalsFromCursor(
                cursor, checked(0, 1), Constants.NOT_SET, currencyService);
        assertEquals("70,00 €", AllDataListFragment.formatSelectedAmount(mixed, Constants.NOT_SET, currencyService));
    }

    private static final class AllDataRow {
        private final String transactionType;
        private final long currencyId;
        private long toCurrencyId;
        private final double amount;
        private double toAmount;
        private long isStockLinked;
        private long txToAccountId = Constants.NOT_SET;
        private String status = "";
        private final long accountId;

        private AllDataRow(String transactionType, long currencyId, double amount, long accountId) {
            this.transactionType = transactionType;
            this.currencyId = currencyId;
            this.toCurrencyId = currencyId;
            this.amount = amount;
            this.toAmount = Math.abs(amount);
            this.accountId = accountId;
        }

        static AllDataRow withdrawal(long currencyId, double amount, long accountId) {
            return new AllDataRow("Withdrawal", currencyId, amount, accountId);
        }

        static AllDataRow deposit(long currencyId, double amount, long accountId) {
            return new AllDataRow("Deposit", currencyId, amount, accountId);
        }

        static AllDataRow transfer(long fromCurrencyId, double fromAmount, long fromAccountId) {
            return new AllDataRow("Transfer", fromCurrencyId, fromAmount, fromAccountId);
        }

        AllDataRow to(long toCurrencyId, double toAmount, long toAccountId) {
            this.toCurrencyId = toCurrencyId;
            this.toAmount = toAmount;
            this.txToAccountId = toAccountId;
            return this;
        }

        AllDataRow status(String status) {
            this.status = status;
            return this;
        }

        AllDataRow stockLinked(long txToAccountId) {
            this.isStockLinked = 1L;
            this.txToAccountId = txToAccountId;
            return this;
        }

        void addTo(MatrixCursor cursor) {
            cursor.addRow(new Object[] {
                    transactionType,
                    currencyId,
                    toCurrencyId,
                    amount,
                    toAmount,
                    isStockLinked,
                    txToAccountId,
                    status,
                    accountId
            });
        }
    }

    private static CurrencyService createMockCurrencyService(double usdToEurRate, double thbToEurRate) {
        CurrencyService mockService = mock(CurrencyService.class);

        Map<Long, Double> rates = new HashMap<>();
        rates.put(EUR_ID, 1.0);
        rates.put(USD_ID, usdToEurRate);
        rates.put(THB_ID, thbToEurRate);

        Map<Long, String> suffixes = new HashMap<>();
        suffixes.put(EUR_ID, " €");
        suffixes.put(USD_ID, " $");
        suffixes.put(THB_ID, " ฿");

        when(mockService.getBaseCurrencyId()).thenReturn(EUR_ID);

        when(mockService.doCurrencyExchange(anyLong(), any(Money.class), anyLong())).thenAnswer(invocation -> {
            Long toCurrencyId = invocation.getArgument(0);
            Money amount = invocation.getArgument(1);
            Long fromCurrencyId = invocation.getArgument(2);
            if (toCurrencyId.equals(fromCurrencyId)) {
                return amount;
            }
            double fromRate = rates.get(fromCurrencyId);
            double toRate = rates.get(toCurrencyId);
            return amount.multiply(fromRate).divide(toRate, Constants.DEFAULT_PRECISION);
        });

        when(mockService.getBaseCurrencyFormatted(any(Money.class))).thenAnswer(invocation -> {
            Money amount = invocation.getArgument(0);
            return formatCurrency(amount, suffixes.get(EUR_ID));
        });

        when(mockService.getCurrencyFormatted(anyLong(), any(Money.class))).thenAnswer(invocation -> {
            Long currencyId = invocation.getArgument(0);
            Money amount = invocation.getArgument(1);
            return formatCurrency(amount, suffixes.get(currencyId));
        });

        return mockService;
    }

    private static String formatCurrency(Money amount, String suffix) {
        return FormatUtilities.formatNumber(amount, 2, ",", ".", "", suffix);
    }
}
