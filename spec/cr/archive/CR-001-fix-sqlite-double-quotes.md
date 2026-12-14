# Change Request (CR) Template - MMEX Android

> **AI Agent Instructions**: Use this rigorous technical template for every modification. The impact analysis must cite `.java` files, `.sql` files in `res/raw/`, and events in `*Event.java`.

---

## Metadata
- **CR ID**: CR-001-fix-sqlite-double-quotes
- **Title**: Fix SQLite double-quoted string literals warning
- **Status**: COMPLETED
- **Author**: AI Agent

---

## 1. Objective and Technical Context
*Description of the bug or feature and the business/technical necessity.*
SQLite on recent Android versions emits a warning `(28) double-quoted string literal` when string literals in SQL queries use double quotes (`"`) instead of single quotes (`'`). Double quotes are strictly meant for identifiers in standard SQL. This CR addresses the warnings generated during recursive category building (CTE) by replacing all occurrences of `":"` and `""` with `':'` and `''` inside the affected raw SQL files.

---

## 2. Architectural Impact Analysis (As-Is vs To-Be)

### 2.1 Database and SQL Engine (`res/raw/` & `database/`)
- *Impacted raw SQL files (`query_*.sql`, `tables_v1.sql`)*:
  - `app/src/main/res/raw/query_alldata.sql`
  - `app/src/main/res/raw/query_billdeposits.sql`
  - `app/src/main/res/raw/query_budgets.sql`
  - `app/src/main/res/raw/query_budgets_nestedcategory.sql`
  - `app/src/main/res/raw/query_mobiledata.sql`
  - `app/src/main/res/raw/query_onecategory.sql`
- *Schema modifications (Migration `database_version_XX.sql`)*: None. This is a read-only query syntax fix.
- *Impact on `MmxContentProvider.java` or `MmxOpenHelper.java`*: None.

### 2.2 Domain Model and Data Layer (`datalayer/` & `domainmodel/`)
- *Impacted `IEntity` / `EntityBase` models*: None.
- *Impacted Repositories derived from `SqlRepositoryBase`*: None.
- *`IModificationTraceable` management (Timestamp sync)*: None.

### 2.3 Core, IoC, and EventBus (`core/ioc/` & `events/`)
- *Modified/created Events (`*Event.java`)*: None.
- *Impacted Dagger Modules (`MmxModule`, `DbModule`, `RepositoryModule`)*: None.

### 2.4 Sync Engine and Data Merger (`sync/`)
- *Impact on PocketBase (`PocketBaseSyncEngine.java`) or SyncAdapter*: None.
- *Conflict resolution logic (`DataMerger.java`)*: None.

---

## 3. Implementation Plan (Atomic Tasks)
*Sequential, surgical list of tasks with exact filenames to be modified:*
- [ ] Task 1: Replace `":"` and `""` with `':'` and `''` in `app/src/main/res/raw/query_alldata.sql`
- [ ] Task 2: Replace `":"` and `""` with `':'` and `''` in `app/src/main/res/raw/query_billdeposits.sql`
- [ ] Task 3: Replace `":"` and `""` with `':'` and `''` in `app/src/main/res/raw/query_budgets.sql`
- [ ] Task 4: Replace `":"` and `""` with `':'` and `''` in `app/src/main/res/raw/query_budgets_nestedcategory.sql`
- [ ] Task 5: Replace `":"` and `""` with `':'` and `''` in `app/src/main/res/raw/query_mobiledata.sql`
- [ ] Task 6: Replace `":"` and `""` with `':'` and `''` in `app/src/main/res/raw/query_onecategory.sql`

---

## 4. Test Plan (Robolectric / Unit)
*Required unit or instrumental tests:*
- Application runtime test: Navigate through different sections of the app (Dashboard, Transactions, Budget, Mobile Data) and observe Logcat to ensure the `double-quoted string literal` warning is gone and the lists correctly render the nested category paths.