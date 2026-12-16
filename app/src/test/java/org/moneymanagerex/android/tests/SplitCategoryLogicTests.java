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

import com.money.manager.ex.Constants;
import com.money.manager.ex.common.CommonSplitCategoryLogic;
import com.money.manager.ex.core.TransactionTypes;
import com.money.manager.ex.currency.CurrencyService;
import com.money.manager.ex.database.ISplitTransaction;
import com.money.manager.ex.domainmodel.SplitCategory;
import com.money.manager.ex.transactions.SplitCategoriesActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import info.javaperformance.money.Money;
import info.javaperformance.money.MoneyFactory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@RunWith(RobolectricTestRunner.class)
public class SplitCategoryLogicTests {
    private static SplitCategory split(String amount) {
        SplitCategory split = new SplitCategory();
        split.setAmount(MoneyFactory.fromString(amount));
        return split;
    }

    @Test
    public void missingOrEmptySplitsSumToZero() {
        assertTrue(CommonSplitCategoryLogic.calculateSum(null).isZero());
        assertTrue(CommonSplitCategoryLogic.calculateSum(Collections.emptyList()).isZero());
        assertTrue(CommonSplitCategoryLogic.calculateSum(Collections.singletonList(null)).isZero());
    }

    @Test
    public void totalTracksTypeChangesAndRemoval() {
        List<ISplitTransaction> splits = new ArrayList<>();
        SplitCategory smaller = split("3.25");
        splits.add(split("10"));
        splits.add(smaller);
        assertEquals(MoneyFactory.fromString("13.25"), CommonSplitCategoryLogic.calculateSum(splits));

        smaller.setTransactionType(TransactionTypes.Deposit, TransactionTypes.Withdrawal);
        assertEquals(MoneyFactory.fromString("6.75"), CommonSplitCategoryLogic.calculateSum(splits));
        assertTrue(CommonSplitCategoryLogic.validateSumSign(splits));

        splits.remove(0);
        assertEquals(MoneyFactory.fromString("-3.25"), CommonSplitCategoryLogic.calculateSum(splits));
        assertFalse(CommonSplitCategoryLogic.validateSumSign(splits));
    }

    @Test
    public void totalUsesTransactionCurrencyOrFallsBackToBase() {
        CurrencyService service = mock(CurrencyService.class);
        List<ISplitTransaction> splits = Collections.singletonList(split("12.50"));
        Money total = MoneyFactory.fromString("12.50");
        when(service.getCurrencyFormatted(5L, total)).thenReturn("12.50 USD");
        when(service.getBaseCurrencyFormatted(total)).thenReturn("12.50 EUR");
        assertEquals("12.50 USD", SplitCategoriesActivity.formatSplitTotal(splits, 5L, service));
        assertEquals("12.50 EUR", SplitCategoriesActivity.formatSplitTotal(splits, Constants.NOT_SET, service));
    }
}
