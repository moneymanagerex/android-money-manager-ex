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

import android.app.AlertDialog;
import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.money.manager.ex.R;
import com.money.manager.ex.nestedcategory.NestedCategoryEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Multi-choice list of categories grouped by parent: only the main categories are shown,
 * "+" opens the subcategories, "−" closes them.
 */
final class CategoryMultiSelectDialog {

    private CategoryMultiSelectDialog() {
    }

    interface OnCategoriesSelectedListener {
        void onCategoriesSelected(List<Long> categoryIds);
    }

    static void show(Context context, List<NestedCategoryEntity> categories, List<Long> selectedIds,
                     OnCategoriesSelectedListener listener) {
        final Set<Long> checked = new LinkedHashSet<>(selectedIds);
        final List<Node> roots = buildTree(categories, checked);

        ListView listView = new ListView(context);
        final TreeAdapter adapter = new TreeAdapter(context, roots, checked);
        listView.setAdapter(adapter);

        new AlertDialog.Builder(context)
                .setTitle(R.string.categories)
                .setView(listView)
                .setPositiveButton(android.R.string.ok,
                        (dialog, which) -> listener.onCategoriesSelected(new ArrayList<>(checked)))
                .setNeutralButton(R.string.category_over_time_all_categories,
                        (dialog, which) -> listener.onCategoriesSelected(new ArrayList<>()))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    // Private

    private static List<Node> buildTree(List<NestedCategoryEntity> categories, Set<Long> checked) {
        Map<Long, Node> nodes = new HashMap<>();
        for (NestedCategoryEntity category : categories) {
            Node node = new Node();
            node.id = category.getCategoryId();
            node.parentId = category.getParentId();
            node.name = category.getBasename();
            nodes.put(node.id, node);
        }

        List<Node> roots = new ArrayList<>();
        for (NestedCategoryEntity category : categories) {
            Node node = nodes.get(category.getCategoryId());
            Node parent = nodes.get(node.parentId);
            if (parent == null || parent == node) {
                roots.add(node);
            } else {
                parent.children.add(node);
            }
        }

        sortAndPrepare(roots, 0, checked);
        return roots;
    }

    /** Sorts by name, sets the level and opens the branches that contain a chosen category. */
    private static boolean sortAndPrepare(List<Node> nodes, int level, Set<Long> checked) {
        Collections.sort(nodes, (a, b) -> String.CASE_INSENSITIVE_ORDER.compare(safe(a.name), safe(b.name)));
        boolean anyChecked = false;
        for (Node node : nodes) {
            node.level = level;
            boolean childChecked = sortAndPrepare(node.children, level + 1, checked);
            node.expanded = childChecked;
            anyChecked |= childChecked || checked.contains(node.id);
        }
        return anyChecked;
    }

    private static String safe(String text) {
        return text == null ? "" : text;
    }

    private static final class Node {
        long id;
        long parentId;
        String name;
        int level;
        boolean expanded;
        final List<Node> children = new ArrayList<>();
    }

    private static final class TreeAdapter
            extends BaseAdapter {

        private final Context mContext;
        private final List<Node> mRoots;
        private final Set<Long> mChecked;
        private final List<Node> mVisible = new ArrayList<>();
        private final int mIndent;
        private final int mToggleWidth;

        TreeAdapter(Context context, List<Node> roots, Set<Long> checked) {
            mContext = context;
            mRoots = roots;
            mChecked = checked;
            float density = context.getResources().getDisplayMetrics().density;
            mIndent = Math.round(24 * density);
            mToggleWidth = Math.round(40 * density);
            refresh();
        }

        @Override
        public int getCount() {
            return mVisible.size();
        }

        @Override
        public Object getItem(int position) {
            return mVisible.get(position);
        }

        @Override
        public long getItemId(int position) {
            return mVisible.get(position).id;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row = convertView instanceof LinearLayout
                    ? (LinearLayout) convertView
                    : createRow();
            TextView toggle = (TextView) row.getChildAt(0);
            CheckBox checkBox = (CheckBox) row.getChildAt(1);

            final Node node = mVisible.get(position);
            row.setPadding(node.level * mIndent, 0, 0, 0);

            if (node.children.isEmpty()) {
                toggle.setText("");
                toggle.setOnClickListener(null);
                toggle.setClickable(false);
            } else {
                toggle.setText(node.expanded ? "\u2212" : "+");
                toggle.setOnClickListener(v -> {
                    node.expanded = !node.expanded;
                    refresh();
                });
            }

            checkBox.setOnCheckedChangeListener(null);
            checkBox.setText(node.name);
            checkBox.setChecked(mChecked.contains(node.id));
            checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    mChecked.add(node.id);
                } else {
                    mChecked.remove(node.id);
                }
            });
            return row;
        }

        private LinearLayout createRow() {
            LinearLayout row = new LinearLayout(mContext);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            TextView toggle = new TextView(mContext);
            toggle.setLayoutParams(new LinearLayout.LayoutParams(mToggleWidth, mToggleWidth));
            toggle.setGravity(Gravity.CENTER);
            toggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            row.addView(toggle);

            CheckBox checkBox = new CheckBox(mContext);
            checkBox.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(checkBox);
            return row;
        }

        private void refresh() {
            mVisible.clear();
            addVisible(mRoots);
            notifyDataSetChanged();
        }

        private void addVisible(List<Node> nodes) {
            for (Node node : nodes) {
                mVisible.add(node);
                if (node.expanded) addVisible(node.children);
            }
        }
    }
}
