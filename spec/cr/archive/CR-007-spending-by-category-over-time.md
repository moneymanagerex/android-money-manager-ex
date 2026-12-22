# Change Request (CR) - MMEX Android

## Metadata
- **CR ID**: CR-007-spending-by-category-over-time
- **Title**: New report "Spending by category over time" (categories x months, with total and average)
- **Status**: COMPLETED
- **Author**: morpheus2891

---

## 1. Objective and Technical Context
MMEX Android has category reports ("Where the Money Goes" / "Where the Money Comes From", `CategoriesReportActivity`) that show **one total per category** for the chosen period, plus a pie chart. It cannot show how each category moves **month by month**.

New read-only report, inspired by the "Spending by category over time" report of the old AnMoney app:
- one row per category: category and **Total** fixed on the left, then one column per month of the chosen period and a **Monthly average** column (these scroll horizontally);
- a last row with the totals of each month;
- filter: expenses only / income only / both (same meaning as the existing `REPORT_FILTERS` of `CategoriesReportActivity`);
- period: the same date range menu as the other reports (`ReportDateRangeSupport`). "All time" is hidden (one column per month could become huge); when no period is set the report uses the **current year**;
- accounts: the same account filter as the other reports (`AccountFilterSupport`);
- categories (added during IN_PROGRESS on user request): menu "Categories" (inside the gear menu, under the account filter) opens a multi-choice list of all categories (`QueryNestedCategory`); a chosen category also brings its subcategories (`FullCatID LIKE '%:id:%'`); no choice or "All categories" = no filter; saved in the settings;
- amounts in base currency (`AmountBaseConvRate`), void transactions and stock movements excluded, exactly like `CategoriesReportFragment`;
- tap on a cell opens the list of the transactions of that category in that month (same mechanism already used by `CategoriesReportFragment.onListItemClick`).

No database change: the report only reads data, so it stays fully compatible with MMEX desktop.

---

## 2. Architectural Impact Analysis (As-Is vs To-Be)

### 2.1 Database and SQL Engine
- *No schema change, no migration.*
- Reuses the `QueryMobileData` source (`database/QueryMobileData.java`, columns `CATEGID`, `Category`, `Year`, `Month`, `AmountBaseConvRate`, `Status`, `TransactionType`, `ACCOUNTTYPE`, `TOACCOUNTTYPE`).
- New query, built with `SQLiteQueryBuilder` like the existing reports:
  `SELECT CategID, Category, Year, Month, SUM(AmountBaseConvRate) AS TOTAL ... GROUP BY CategID, Category, Year, Month ORDER BY Category, Year, Month`.
- The WHERE part shared with `CategoriesReportFragment.prepareQuery()` (void excluded, Withdrawal/Deposit only, shares and stock-linked transactions excluded) is moved to one static helper so both reports use the same rules.

### 2.2 Domain Model and Data Layer
- *No change to entities or repositories.*
- New plain Java class `reports/CategoryOverTimeTable.java`: receives the grouped rows and builds the matrix (categories x months), filling months without data with 0, and computes row totals, column totals and monthly average (total / number of months in the period). Pure Java, no Android dependency, so it can be unit-tested.

### 2.3 Core, IoC, and EventBus
- *No new events, no Dagger change.*

### 2.4 Sync Engine and Data Merger
- *No impact* (read-only report).

### 2.5 UI (`reports/`, `home/`, `res/`)
- New `reports/CategoriesOverTimeReportActivity.java` (same structure as `CategoriesReportActivity`, toolbar + `R.id.fragmentMain`).
- New `reports/CategoriesOverTimeReportFragment.java` extending `BaseReportFragment` (date range menu, account filter, loader and `prepareQuery()` already provided there).
- New row layout `res/layout/item_report_category_over_time.xml` (used for header, rows and footer): category column fixed on the left, months + Total + Average in a `SyncedHorizontalScrollView`.
- New `reports/SyncedHorizontalScrollView.java` (+ inner `Group`): keeps all the rows at the same horizontal position.
- New `reports/CategoryOverTimeAdapter.java` (`CursorAdapter`): one row per category; the SQL pivots the months into columns `M0..Mn` with `SUM(CASE WHEN Year/Month ...)`.
- New `res/values/dimens_report_category_over_time.xml`: widths of category column and cells.
- Gear menu (account filter) also holds: Expenses / Income / Expenses and income (saved in the settings) and "Categories".
- `home/MainActivity.java`: new drawer entry in the "Reports" group (`childReports`) and new branch in the menu click handler (near `menu_report_where_money_goes`).
- `res/values/ids.xml`: new ids `menu_report_category_over_time`, `menu_category_over_time_*`.
- `AndroidManifest.xml`: new activity `.reports.CategoriesOverTimeReportActivity`.
- `res/values/strings.xml`, `res/values-it-rIT/strings.xml`: `menu_report_category_over_time` ("Spending by Category over Time" / "Spese per categoria nel tempo"), `report_monthly_average` ("Monthly average" / "Media mensile"), `category_over_time_expenses_and_income` ("Expenses and income" / "Uscite ed entrate").

---

## 3. Implementation Plan (Atomic Tasks)
- [x] Task 1: Extract the common WHERE of `CategoriesReportFragment.prepareQuery()` into a static helper (no behaviour change for the existing report).
- [x] Task 2: Create `CategoryOverTimeTable` (matrix, totals, average) + unit tests.
- [x] Task 3: Create `CategoriesOverTimeReportFragment` (query + date range, current year when none + account filter + expenses/income/both filter).
- [x] Task 4: Create layout and `CategoriesOverTimeReportActivity`; show the table with fixed category column and horizontal scroll.
- [x] Task 5: Tap on a cell -> transactions of that category in that month.
- [x] Task 6: Drawer entry in `MainActivity`, ids, English and Italian strings.
- [x] Task 6b: Category filter (menu "Categories", dialog, `CategoryOverTimeTable.categoryFilterSelection`) + tests.
- [x] Task 7: Manual test on emulator (gplayDebug), then update `spec/baseline/09_feature_budgets_and_reports.md`.

---

## 4. Test Plan (Robolectric / Unit)
- `CategoryOverTimeTableTest` (JUnit): months without transactions show 0; a period that crosses the year (Nov-Feb) keeps the right month order; row and column totals add up; average = total / months in the period; expenses and income signs kept.
- Regression: "Where the Money Goes" and "Where the Money Comes From" give the same totals as before Task 1.
- Manual: compare a few cells with the account transaction list filtered by category and month.

---

## 5. Decisions (agreed with the user, 2026-12-21)
1. The monthly average is computed over **all months of the period**, including months without transactions (AnMoney style).
2. Subcategories are shown as **separate rows** (full category name, e.g. "Car:Fuel").
3. **No chart** in this CR: a stacked bar chart will be a follow-up CR.
