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

import com.money.manager.ex.adapter.AllDataAdapter;
import com.money.manager.ex.adapter.AllDataAdapter.TypeCursor;
import com.money.manager.ex.database.QueryAllData;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Date headings of the transactions list in {@link AllDataAdapter}.
 */
@RunWith(RobolectricTestRunner.class)
public class AllDataAdapterDateGroupTest {

    private MatrixCursor cursor;
    private AllDataAdapter adapter;

    @Before
    public void setUp() {
        cursor = new MatrixCursor(new String[]{"_id", QueryAllData.Date, QueryAllData.TOACCOUNTID});
        cursor.addRow(new Object[]{1, "2026-12-28", 1});
        cursor.addRow(new Object[]{2, "2026-12-28T10:30:00", 1});
        cursor.addRow(new Object[]{3, "2026-12-27", 1});
        cursor.addRow(new Object[]{4, "2026-12-27", 2});

        adapter = new AllDataAdapter(RuntimeEnvironment.getApplication(), cursor, TypeCursor.ALLDATA);
    }

    @Test
    public void headingOnlyOnFirstTransactionOfEachDate() {
        assertTrue(adapter.isFirstOfDate(0));
        assertFalse("the time must be ignored", adapter.isFirstOfDate(1));
        assertTrue(adapter.isFirstOfDate(2));
        assertFalse(adapter.isFirstOfDate(3));
    }

    @Test
    public void headingIsRepeatedWhenTheAccountGroupChanges() {
        adapter.setShowAccountName(true);

        assertTrue(adapter.isFirstOfDate(3));
    }

    @Test
    public void cursorPositionIsPreserved() {
        cursor.moveToPosition(2);

        adapter.isFirstOfDate(1);

        assertEquals(2, cursor.getPosition());
    }

    @Test
    public void headingShowsFullLocalizedDate() {
        // The order of the parts comes from the locale data of the device, check only the parts.
        String english = AllDataAdapter.formatDateHeader("2026-12-28", Locale.US);
        assertTrue(english, english.startsWith("Monday"));
        assertTrue(english, english.contains("December"));
        assertTrue(english, english.contains("2026"));

        String italian = AllDataAdapter.formatDateHeader("2026-12-28", Locale.ITALY);
        assertTrue(italian, italian.startsWith("Lunedì"));
        assertTrue(italian, italian.contains("dicembre"));

        assertEquals("", AllDataAdapter.formatDateHeader("", Locale.US));
    }
}
