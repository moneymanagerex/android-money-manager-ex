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

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;
import android.widget.TextView;

import com.money.manager.ex.R;
import com.money.manager.ex.adapter.AllDataAdapter;

/**
 * Keeps the date of the first visible transaction pinned at the top of the list. The heading of
 * the next date pushes the pinned one out of the screen.
 */
class PinnedDateHeader {

    private final ListView mListView;
    private final TextView mPinnedView;

    /**
     * @param listView  The transactions list.
     * @param container The FrameLayout which contains the list. The pinned heading is drawn over it.
     */
    PinnedDateHeader(ListView listView, ViewGroup container) {
        mListView = listView;
        mPinnedView = (TextView) LayoutInflater.from(container.getContext())
                .inflate(R.layout.item_date_header, container, false);
        // The rows have a view with the same id.
        mPinnedView.setId(View.NO_ID);
        // Invisible, not gone, so that the height is known before it is shown.
        mPinnedView.setVisibility(View.INVISIBLE);
        container.addView(mPinnedView);
    }

    /**
     * Align the pinned heading with the current scroll position.
     */
    void update(AllDataAdapter adapter) {
        int position = mListView.getFirstVisiblePosition() - mListView.getHeaderViewsCount();
        View firstRow = mListView.getChildAt(0);

        if (adapter == null || !adapter.isGroupByDate() || firstRow == null
                || position < 0 || position >= adapter.getCount()
                || isOwnHeadingVisible(firstRow)) {
            mPinnedView.setVisibility(View.INVISIBLE);
            return;
        }

        String text = adapter.getDateHeaderText(position);
        if (!text.contentEquals(mPinnedView.getText())) {
            mPinnedView.setText(text);
        }
        mPinnedView.setTranslationY(getPushOffset(adapter, position));
        mPinnedView.setVisibility(View.VISIBLE);
    }

    /**
     * The heading inside the row is still completely on the screen, no need for the pinned one.
     */
    private boolean isOwnHeadingVisible(View row) {
        View heading = row.findViewById(R.id.textViewDateHeader);
        return heading != null && heading.getVisibility() == View.VISIBLE
                && row.getTop() + heading.getTop() >= 0;
    }

    /**
     * @return How much to move the pinned heading, zero or negative, to make room for the next one.
     */
    private int getPushOffset(AllDataAdapter adapter, int firstPosition) {
        int height = mPinnedView.getHeight();
        for (int i = 1; i < mListView.getChildCount(); i++) {
            int top = mListView.getChildAt(i).getTop();
            if (top >= height || firstPosition + i >= adapter.getCount()) break;
            if (adapter.isFirstOfDate(firstPosition + i)) return top - height;
        }
        return 0;
    }
}
