# Change Request (CR) - MMEX Android

## Metadata
- **CR ID**: CR-008-favourite-accounts-home-only
- **Title**: "View favourite accounts" must filter only the Home screen, not the account selectors
- **Status**: COMPLETED
- **Author**: morpheus2891

---

## 1. Objective and Technical Context
Look & Feel has two preferences: "View open accounts" (default on) and "View favourite accounts" (default off).

1. With "View favourite accounts" on, non-favourite accounts disappear from the Home screen (wanted) **and** from every account selector (not wanted): a transfer to or from a non-favourite account cannot be entered.
2. With both preferences on, the favourite filter **replaces** the open filter on the Home screen, so closed favourite accounts are still listed and counted in the total.

Expected behaviour:

| Preferences | Home screen, its total and widgets | Account selectors |
|---|---|---|
| open on, favourite off | all open accounts | all open accounts |
| open on, favourite on | open **and** favourite accounts | all open accounts |
| open off, favourite on | favourite accounts, closed included | all accounts |
| open off, favourite off | all accounts | all accounts |

To hide an account everywhere, set it as closed.

---

## 2. Architectural Impact Analysis (As-Is vs To-Be)

### 2.1 Database and SQL Engine (`res/raw/` & `database/`)
- No schema or raw SQL change.
- `QueryAccountBills.getFilterAccountSelection()`: combines the two filters with AND. It becomes the only place that builds this filter; `HomeFragment` and `MmexApplication.getSummaryAccountsInternal()` had their own copies.

### 2.2 Domain Model and Data Layer (`datalayer/` & `domainmodel/`)
- None. Service layer: `AccountService.getAccountList()` and `loadTransactionAccountsToSpinner()` no longer apply the favourite filter.

### 2.3 Core, IoC, and EventBus (`core/ioc/` & `events/`)
- None.

### 2.4 Sync Engine and Data Merger (`sync/`)
- None.

### 2.5 User interface
- Transaction and scheduled transaction editor, account switcher in the transaction list, search, single account widget configuration: list all open accounts.
- `CurrencyService.getUsedCurrencies()` uses `getAccountList()`: it now includes the currencies of non-favourite accounts.
- New summary text for the "View favourite accounts" preference (English and Italian).

---

## 3. Implementation Plan (Atomic Tasks)
- [x] Task 1: `QueryAccountBills`, `HomeFragment`, `MmexApplication`: single filter, open AND favourite.
- [x] Task 2: `AccountService`, `EditTransactionCommonFunctions`, `SearchParametersFragment`: remove the favourite filter from the selectors.
- [x] Task 3: `preferences_look_and_feel.xml`, `strings.xml` (values, values-it-rIT): new summary.
- [x] Task 4: `QueryAccountBillsFilterTest`.

---

## 4. Test Plan (Robolectric / Unit)
- `QueryAccountBillsFilterTest`: the four combinations of the preferences.
- Manual, with "View favourite accounts" on: a non-favourite open account is not on Home, but can be chosen as source and destination of a transfer; a closed favourite account is not on Home and not in the total.
