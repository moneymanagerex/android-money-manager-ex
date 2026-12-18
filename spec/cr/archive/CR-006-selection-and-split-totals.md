# Change Request (CR) - MMEX Android

## Metadata
- **CR ID**: CR-006-selection-and-split-totals
- **Title**: Show count and sum of selected transactions; add a totals bar to the split screen
- **Status**: COMPLETED
- **Author**: morpheus2891

---

## 1. Objective and Technical Context
1. In the account transactions list (`AccountTransactionListFragment`), when one or more transactions are selected (multi-choice mode), the account header (which already shows balance and reconciled balance) must also show the number of selected transactions and the sum of their amounts.
2. The split categories screen (`SplitCategoriesActivity`) has no header bar. Add one, under the toolbar, showing the number of splits and the sum of the amounts entered so far.

Side fix found during analysis: `AllDataAdapter.setPositionChecked(position, false)` stored a `false` entry instead of removing it, so `AllDataListFragment.getTransactionIds()` (which iterates all keys) also returned rows the user had deselected (e.g. for delete / change status / duplicate).

---

## 2. Architectural Impact Analysis (As-Is vs To-Be)

### 2.1 Database and SQL Engine
- *No impact.* No schema or query changes.

### 2.2 Domain Model and Data Layer
- *No impact.*

### 2.3 Core, IoC, and EventBus
- *No new events.* Selection changes are passed with a plain listener (`AllDataListFragment.OnSelectionChangedListener`); split changes are observed with a `RecyclerView.AdapterDataObserver`.

### 2.4 Sync Engine
- *No impact.*

### 2.5 UI (`account/`, `common/`, `adapter/`, `transactions/`, `res/`)
- `adapter/AllDataAdapter.java`: `setPositionChecked(pos, false)` removes the entry.
- `common/AllDataListFragment.java`: new `OnSelectionChangedListener`, `notifySelectionChanged()` (called on item check change, select all, end of action mode, data reload) and `calculateTotalsForPositions()` (same rules as the footer totals: void rows excluded, transfers signed for the current account, multi-currency converted to base currency).
- `account/AccountTransactionListFragment.java` + `AccountTransactionsListViewHolder.java`: `showSelectionSummary()` shows/hides the new header row. Amount shown in the selected rows' currency, or in base currency if they are mixed.
- `res/layout/merge_header_fragment_account.xml` (+ `layout-land`): new row `tableRowSelection` with `textViewSelectionTitle` / `textViewSelectionTotal`, hidden by default.
- `transactions/SplitCategoriesActivity.java` + `res/layout/activity_split_categories.xml`: new bar `splitTotalBar` in the AppBarLayout, updated by `updateSplitTotal()` (same sum used by `onActionDoneClick()`).
- `res/values/strings.xml`, `res/values-it-rIT/strings.xml`: `selected_transactions_count`, `split_total`.

---

## 3. Implementation Plan (Atomic Tasks)
- [x] Task 1: Fix `AllDataAdapter.setPositionChecked` for deselected rows.
- [x] Task 2: Selection listener and totals in `AllDataListFragment`.
- [x] Task 3: Selection row in the account header (portrait + landscape) and `AccountTransactionListFragment`.
- [x] Task 4: Totals bar in `SplitCategoriesActivity`.
- [x] Task 5: String resources (en, it).
- [x] Task 6: Build and manual test on device / emulator.

---

## 4. Test Plan
- Manual: open an account, long-press a transaction, select more rows, deselect one, "select all", close selection: the row appears with the right count and sum and disappears at the end.
- Manual: deselect a row and use Delete: only the rows still selected are proposed for deletion.
- Manual: open a split transaction: the bar shows the count and the sum; it updates when an amount is entered, a split is added, swiped away, or switched between withdrawal/deposit.
- Unit (to add): `AllDataListFragment.calculateTotalsForPositions` with a MatrixCursor (void row ignored, only checked positions summed).
