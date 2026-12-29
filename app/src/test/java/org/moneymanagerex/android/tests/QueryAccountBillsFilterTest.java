package org.moneymanagerex.android.tests;

import android.content.Context;

import com.money.manager.ex.database.QueryAccountBills;
import com.money.manager.ex.settings.AppSettings;
import com.money.manager.ex.settings.LookAndFeelSettings;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.moneymanagerex.android.testhelpers.UnitTestHelper;
import org.robolectric.RobolectricTestRunner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Accounts filter of the Home screen and its widgets.
 */
@RunWith(RobolectricTestRunner.class)
public class QueryAccountBillsFilterTest {

    private static final String OPEN = "LOWER(STATUS)='open'";
    private static final String FAVOURITE = "LOWER(FAVORITEACCT)='true'";

    private Context context;
    private LookAndFeelSettings settings;

    @Before
    public void setup() {
        context = UnitTestHelper.getContext();
        settings = new AppSettings(context).getLookAndFeelSettings();
    }

    private String getSelection(boolean open, boolean favourite) {
        settings.setViewOpenAccounts(open);
        settings.setViewFavouriteAccounts(favourite);
        return new QueryAccountBills(context).getFilterAccountSelection();
    }

    @Test
    public void noFilterShowsAllAccounts() {
        assertNull(getSelection(false, false));
    }

    @Test
    public void openOnly() {
        assertEquals(OPEN, getSelection(true, false));
    }

    @Test
    public void favouriteOnly() {
        assertEquals(FAVOURITE, getSelection(false, true));
    }

    @Test
    public void closedFavouritesStayHidden() {
        assertEquals("(" + OPEN + ") AND (" + FAVOURITE + ")", getSelection(true, true));
    }
}
