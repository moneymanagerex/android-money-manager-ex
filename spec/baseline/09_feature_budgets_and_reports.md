# Baseline 09: Feature - Budgets and Reports

Long-term planning and financial reporting functionalities.

## 1. Budget Management (`budget/`)
MMEX allows creating category budgets over monthly or yearly timeframes.
- **`BudgetService`**: Orchestration class. Coordinates the logic to aggregate actual expenses against set limits.
- **Complex Queries (`BudgetQuery`, `BudgetNestedQuery`)**: Specialized SQL datasets (often joins between `BUDGETENTRY_V1`, `CATEGORY_V1`, and `CHECKINGACCOUNT_V1` filtered by month).
- **`BudgetPeriods`**: Business logic to align the user calendar (e.g., financial year starting in April) with SQLite records.
- **`BudgetViewModel`**: Provides the reactive abstraction for the user interface fragment, injected to retrieve the live status of exceeded limits.

## 2. Reporting Engine (`reports/`)
Reports are based on the execution of heavy programmatic `SQLDataSet`s mapped to external charting libraries (e.g., MPAndroidChart) or lists.

### 2.1 Cashflow and Trend (`reports/cashflow/`)
- **`CashFlowReport`**: Extracts aggregated income and expenses over a specific time scale (Month/Year), utilizing `QueryReportIncomeVsExpenses`.
- **`IncomeVsExpenses`**: Fragment/Activity that visually shows (via bar chart) the monthly variance.

### 2.2 Category and Payee Reporting
- **`CategoriesReport`**: Lists or graphically represents (via `PieChartFragment`) the distribution of spending by category (e.g., Groceries 40%, Transport 20%).
- **`PayeesReport`**: Extracts expenses grouped by payee entity, answering the question "who did I give the most money to this year?".
- **`SummaryOfAccounts`**: Overall summary table that extracts the total Net Worth aggregating real assets, liabilities, investment accounts, and liquidity.

### 2.3 Spending by Category over Time (CR-007)
- **`CategoriesOverTimeReportActivity` / `CategoriesOverTimeReportFragment`** (extends `BaseReportFragment`): matrix categories x months. Category and row total fixed on the left; month columns and monthly average scroll horizontally (`SyncedHorizontalScrollView` + `Group` keep all rows aligned). Footer row with the totals of each month.
- **Query**: `QueryMobileData` source, same base selection as `CategoriesReportFragment` (`buildCategoryReportSelection()`: no void, Withdrawal/Deposit only, no stock movements); months pivoted in SQL with `SUM(CASE WHEN Year/Month ...) AS M0..Mn`, amounts in base currency (`AmountBaseConvRate`).
- **`CategoryOverTimeTable`**: plain Java helper (month list of the period, column totals, average over all months of the period, category filter SQL). Unit tests: `CategoryOverTimeTableTest`.
- **`CategoryOverTimeAdapter`**: `CursorAdapter`, one row per category (subcategories as separate rows, full name "Parent:Child"). Tap on a month cell or on the total opens `SearchActivity` for that category and month/period.
- **Options** (gear menu, saved in `LookAndFeelSettings`): account filter, Expenses / Income / Expenses and income, Categories (multi-choice; a chosen category includes its subcategories via `FullCatID`). "All time" is hidden; with no period the current year is used.
- Drawer entry `menu_report_category_over_time` in `MainActivity`.

