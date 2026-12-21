/*
 * Copyright (C) 2012-2026 The Android Money Manager Ex Project Team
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
package com.money.manager.ex.reports;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.HorizontalScrollView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * HorizontalScrollView that reports its horizontal position, so that all the rows
 * of a table (header, rows, footer) can scroll together.
 */
public class SyncedHorizontalScrollView
        extends HorizontalScrollView {

    public interface OnScrollXChangedListener {
        void onScrollXChanged(SyncedHorizontalScrollView view, int scrollX);
    }

    private OnScrollXChangedListener mListener;

    public SyncedHorizontalScrollView(Context context) {
        super(context);
    }

    public SyncedHorizontalScrollView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public SyncedHorizontalScrollView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void setOnScrollXChangedListener(OnScrollXChangedListener listener) {
        mListener = listener;
    }

    @Override
    protected void onScrollChanged(int l, int t, int oldl, int oldt) {
        super.onScrollChanged(l, t, oldl, oldt);
        if (mListener != null && l != oldl) {
            mListener.onScrollXChanged(this, l);
        }
    }

    /**
     * Keeps a group of SyncedHorizontalScrollView at the same horizontal position.
     */
    public static class Group
            implements OnScrollXChangedListener {

        private final List<WeakReference<SyncedHorizontalScrollView>> mViews = new ArrayList<>();
        private int mScrollX = 0;
        private boolean mSyncing = false;

        public void register(SyncedHorizontalScrollView view) {
            mViews.add(new WeakReference<>(view));
            view.setOnScrollXChangedListener(this);
            align(view);
        }

        /** Moves the view to the position of the group, once it has been laid out. */
        public void align(final SyncedHorizontalScrollView view) {
            view.post(() -> view.scrollTo(mScrollX, 0));
        }

        @Override
        public void onScrollXChanged(SyncedHorizontalScrollView source, int scrollX) {
            if (mSyncing) return;
            mSyncing = true;
            try {
                mScrollX = scrollX;
                Iterator<WeakReference<SyncedHorizontalScrollView>> iterator = mViews.iterator();
                while (iterator.hasNext()) {
                    SyncedHorizontalScrollView view = iterator.next().get();
                    if (view == null) {
                        iterator.remove();
                    } else if (view != source && view.getScrollX() != scrollX) {
                        view.scrollTo(scrollX, 0);
                    }
                }
            } finally {
                mSyncing = false;
            }
        }
    }
}
