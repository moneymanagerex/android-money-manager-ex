# Change Request (CR) - MMEX Android

> **AI Agent Instructions**: Use this rigorous technical template for every modification. The impact analysis must cite `.java` files, `.sql` files in `res/raw/`, and events in `*Event.java`.

---

## Metadata
- **CR ID**: CR-011-fix-dbmodule-openhelper-npe
- **Title**: Fix NullPointerException in DbModule.provideOpenHelper
- **Status**: COMPLETED
- **Author**: Agent

---

## 1. Objective and Technical Context
A crash occurs on the Play Store with `java.lang.NullPointerException: Cannot return null from a non-@Nullable @Provides method` coming from `DbModule.provideOpenHelper`.
This is caused because `app.openHelperAtomicReference` could be non-null, but its inner value could be `null` due to `MmexApplication.closeDatabase()` setting its value to `null`.
When `DbModule.provideOpenHelper` checks `if (app.openHelperAtomicReference == null)`, it evaluates to false, and then calls `return app.openHelperAtomicReference.get();`, returning `null`.
The solution is to check if either `openHelperAtomicReference` is null, or if its inner value `.get()` is null, and re-initialize the database in that case.

---

## 2. Architectural Impact Analysis (As-Is vs To-Be)

### 2.1 Database and SQL Engine (`res/raw/` & `database/`)
- *No impact*

### 2.2 Domain Model and Data Layer (`datalayer/` & `domainmodel/`)
- *No impact*

### 2.3 Core, IoC, and EventBus (`core/ioc/` & `events/`)
- *Impacted Dagger Modules (`DbModule`)*:
  - Modify `provideOpenHelper(MmexApplication app)` to also check `app.openHelperAtomicReference.get() == null` and re-init the database if so.

### 2.4 Sync Engine and Data Merger (`sync/`)
- *No impact*

---

## 3. Implementation Plan (Atomic Tasks)
*Sequential, surgical list of tasks with exact filenames to be modified:*
- [x] Task 1: Modify `com.money.manager.ex.core.ioc.DbModule.java` to check if `app.openHelperAtomicReference.get() == null` in `provideOpenHelper` method.

---

## 4. Test Plan (Robolectric / Unit)
*Required unit or instrumental tests:*
- Unit tests shouldn't be affected but the application flow when database is closed and requested again will now successfully re-instantiate it without a NPE.
