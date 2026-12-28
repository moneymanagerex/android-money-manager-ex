# Change Request (CR) - MMEX Android

## Metadata
- **CR ID**: CR-009-group-transactions-by-date
- **Title**: Optional grouping by date in the transactions list, with pinned date heading
- **Status**: IN_PROGRESS
- **Author**: morpheus2891

---

## 1. Objective and Technical Context
In the transactions list every row repeats its date in a small box. With many transactions it is hard to see where a day starts and ends.

New option in *Look & Feel*, **off by default** ("Group Transactions by Date"). When it is on:
- the first transaction of each day has a heading with the full date, in the language of the app (e.g. "Monday, December 28, 2026");
- the heading of the first visible transaction stays pinned at the top while scrolling, until the heading of the next date pushes it out;
- the date box of the rows is replaced by a narrow stripe which keeps the color of the transaction status.

When it is off the list does not change.

The option applies to all the lists based on `AllDataListFragment`: account transactions, search results, transactions of a stock. Recurring transactions are not affected. When the search results are grouped by account, the date headings start again for each account.

---

## 2. Architectural Impact Analysis (As-Is vs To-Be)

### 2.1 Database and SQL Engine
- *No change.* The lists are already sorted by date.

### 2.2 Domain Model and Data Layer
- *No change.*

### 2.3 Core, IoC, and EventBus
- *No change.*

### 2.4 Sync Engine and Data Merger
- *No impact.*

### 2.5 UI
- The heading is part of the row of the first transaction of the day, it is not a separate row. The positions in the list still match the positions in the cursor, so selection, totals, CSV and QIF export do not change.
- `res/layout/item_date_header.xml` (new): the heading, used by the rows and by the pinned heading.
- `res/layout/item_alldata_account.xml`: includes the heading.
- `adapter/AllDataAdapter.java`: `setGroupByDate()`, `isFirstOfDate()`, `getDateHeaderText()`.
- `common/PinnedDateHeader.java` (new): the pinned heading, a view drawn over the list.
- `common/BaseListFragment.java`: new hook `onListScrolled()`, called by the existing scroll listener.
- `common/AllDataListFragment.java`: creates the pinned heading and reads the setting.
- `settings/LookAndFeelSettings.java`, `res/xml/preferences_look_and_feel.xml`, `res/values/prefids.xml`: new setting `pref_transaction_group_by_date`.
- `res/values/strings.xml`, `res/values-it-rIT/strings.xml`: title and summary of the setting.

---

## 3. Implementation Plan (Atomic Tasks)
- [x] Task 1: setting and strings.
- [x] Task 2: heading layout and grouping in `AllDataAdapter`.
- [x] Task 3: pinned heading in `AllDataListFragment`.
- [x] Task 4: unit tests.
- [ ] Task 5: test in the app, then update `spec/baseline/07` and `11` and archive.

---

## 4. Test Plan
- `AllDataAdapterDateGroupTest`: first transaction of each date (also with a time in the date, and with account groups), cursor position preserved, localized text.
- Manual: option off = list as before; option on = headings, pinned heading while scrolling up and down, light and dark theme, multiple selection, edit of a transaction, search results with and without grouping by account.
