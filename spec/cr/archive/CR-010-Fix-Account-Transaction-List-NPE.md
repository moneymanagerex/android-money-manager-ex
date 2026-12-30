# Change Request (CR) - MMEX Android

---

## Metadata
- **CR ID**: CR-001-Fix-Account-Transaction-List-NPE
- **Title**: Fix NullPointerException in AccountTransactionListFragment on Landscape Orientation
- **Status**: COMPLETED
- **Author**: AI Agent

---

## 1. Objective and Technical Context
In version 5.6.3, a feature was added to display the total of selected transactions in the account header (`updateSelectionSummary`). 
When loading finishes in `AllDataListFragment`, it calls `AccountTransactionListFragment.updateSelectionHeader()`, which in turn attempts to set the visibility of `viewHolder.tableRowSelected` to `GONE`.
However, `tableRowSelected` (along with its text views) was only added to `res/layout/merge_header_fragment_account.xml` and omitted from the landscape variations (`layout-land` and `layout-sw600dp-land`). This results in a `NullPointerException` when the user opens an account in landscape mode.

The objective is to resolve this regression by:
1. Adding the missing `tableRowSelected` UI components to the landscape layouts.
2. Adding safe null-checks in `AccountTransactionListFragment.updateSelectionHeader()` to prevent crashes even if a layout lacks these views.

---

## 2. Architectural Impact Analysis (As-Is vs To-Be)

### 2.1 Database and SQL Engine (`res/raw/` & `database/`)
- *Impacted raw SQL files*: None
- *Schema modifications*: None
- *Impact on `MmxContentProvider.java` or `MmxOpenHelper.java`*: None

### 2.2 Domain Model and Data Layer (`datalayer/` & `domainmodel/`)
- *Impacted `IEntity` / `EntityBase` models*: None
- *Impacted Repositories derived from `SqlRepositoryBase`*: None
- *`IModificationTraceable` management (Timestamp sync)*: None

### 2.3 Core, IoC, and EventBus (`core/ioc/` & `events/`)
- *Modified/created Events (`*Event.java`)*: None
- *Impacted Dagger Modules*: None

### 2.4 Presentation Layer (UI / Views)
- *Impacted Layouts*:
  - `app/src/main/res/layout-land/merge_header_fragment_account.xml`
  - `app/src/main/res/layout-sw600dp-land/merge_header_fragment_account.xml`
- *Impacted Fragments*: 
  - `app/src/main/java/com/money/manager/ex/account/AccountTransactionListFragment.java`

---

## 3. Implementation Plan (Atomic Tasks)
- [ ] Task 1: Copy the `tableRowSelected` block from `res/layout/merge_header_fragment_account.xml` into `res/layout-land/merge_header_fragment_account.xml` and `res/layout-sw600dp-land/merge_header_fragment_account.xml`.
- [ ] Task 2: Add null-checks for `tableRowSelected`, `textViewSelectedTitle`, and `textViewSelectedAmount` in `AccountTransactionListFragment.java` inside `updateSelectionHeader()` and `ViewHolder` class.

---

## 4. Test Plan (Robolectric / Unit)
- Run the app or UI tests in landscape orientation, navigate to an account, and ensure no NPE is thrown when the transaction list is populated.
