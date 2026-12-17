# Change Request (CR) - MMEX Android

> **AI Agent Instructions**: Use this rigorous technical template for every modification. The impact analysis must cite `.java` files, `.sql` files in `res/raw/`, and events in `*Event.java`.

---

## Metadata
- **CR ID**: CR-006-fix-pocketbase-url-sanitization
- **Title**: Fix PocketBase URL sanitization
- **Status**: COMPLETED
- **Author**: AI Agent

---

## 1. Objective and Technical Context
When a user inputs `https://` or `http://` in the PocketBase URL field, the `PocketBaseSetupActivity` attempts to sanitize it, but later in `performInitialPull`, the raw value from the UI field is re-read. This unsanitized URL is then saved in `DatabaseMetadata.setRemoteServer`, resulting in an invalid internal URL format like `https://pocketbase:email@https://domain.com`. 
Furthermore, if the invalid URL is saved, it is later restored directly to the UI, leading to persistent errors even if the user tries to connect again.

---

## 2. Architectural Impact Analysis (As-Is vs To-Be)

### 2.1 Database and SQL Engine (`res/raw/` & `database/`)
- *Impacted raw SQL files (`query_*.sql`, `tables_v1.sql`)*: None
- *Schema modifications (Migration `database_version_XX.sql`)*: None
- *Impact on `MmxContentProvider.java` or `MmxOpenHelper.java`*: None

### 2.2 Domain Model and Data Layer (`datalayer/` & `domainmodel/`)
- *Impacted `IEntity` / `EntityBase` models*: None
- *Impacted Repositories derived from `SqlRepositoryBase`*: None
- *`IModificationTraceable` management (Timestamp sync)*: None

### 2.3 Core, IoC, and EventBus (`core/ioc/` & `events/`)
- *Modified/created Events (`*Event.java`)*: None
- *Impacted Dagger Modules (`MmxModule`, `DbModule`, `RepositoryModule`)*: None

### 2.4 Sync Engine and Data Merger (`sync/`)
- *Impact on PocketBase (`PocketBaseSyncEngine.java`) or SyncAdapter*: 
  - `PocketBaseSetupActivity.java`: We will refactor it to extract a `sanitizeUrl()` method.
  - `PocketBaseSetupActivity.java`: We will change `performInitialPull` to accept `url` and `email` parameters rather than re-reading the UI inputs.
  - `PocketBaseSetupActivity.java`: We will sanitize the URL loaded from `DatabaseMetadata` during `loadSavedCredentials` to clean up invalid data stored previously.

---

## 3. Implementation Plan (Atomic Tasks)
- [x] Task 1: Add a `sanitizeUrl(String url)` utility method in `PocketBaseSetupActivity.java`.
- [x] Task 2: Modify `performInitialPull(String dbPath, boolean overwriteExisting)` in `PocketBaseSetupActivity.java` to accept `url` and `email` as parameters: `performInitialPull(String dbPath, boolean overwriteExisting, String url, String email)`. Remove UI re-reads for these values.
- [x] Task 3: Update `authenticateAndSync()` in `PocketBaseSetupActivity.java` to pass the sanitized `url` and `email` to `performInitialPull`.
- [x] Task 4: Modify `loadSavedCredentials()` in `PocketBaseSetupActivity.java` to apply `sanitizeUrl()` when setting the text for `mEditTextUrl` to handle historically corrupted URLs.

---

## 4. Test Plan (Robolectric / Unit)
- Validate login flow with manually entered `https://` prefix to ensure the stored metadata contains the clean host without `https://https://`.
- Validate that loading corrupted metadata gracefully sanitizes it for display.
