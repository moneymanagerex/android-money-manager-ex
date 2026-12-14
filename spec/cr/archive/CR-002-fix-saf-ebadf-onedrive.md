# Change Request (CR) Template - MMEX Android

> **AI Agent Instructions**: Use this rigorous technical template for every modification. The impact analysis must cite `.java` files, `.sql` files in `res/raw/`, and events in `*Event.java`.

---

## Metadata
- **CR ID**: CR-002-fix-saf-ebadf-onedrive
- **Title**: Fix SAF EBADF (Bad file descriptor) during database upload to OneDrive
- **Status**: COMPLETED
- **Author**: AI Agent / Developer

---

## 1. Objective and Technical Context
Resolve the `write failed: EBADF (Bad file descriptor)` failure during the upload of a local MMEX database to a remote database selected via the Storage Access Framework (SAF), specifically with Microsoft OneDrive.

The required behavior is:
- The app must use the standard flow for a SAF provider like OneDrive.
- The content of the local database must be fully copied to the remote URI.
- Remote data must be validated as a complete file before considering the synchronization successful.
- Provider errors must be propagated in a controlled manner and visible in logs.
- Remote files must not be overwritten or considered synchronized in case of a copy failure.

**Root Cause:**
In `FileStorageHelper.uploadDatabase(...)`, the app currently opens the remote URI using `ContentResolver.openFileDescriptor(remoteUri, "w")`, then creates a `FileOutputStream` directly from `pfd.getFileDescriptor()`, and finally copies the local file using `java.nio.file.Files.copy(...)`. 
This implementation bypasses the output stream managed by the provider. Recent updates (e.g., OneDrive Android 7.72.1) return an incompatible handle for this direct write method, causing `EBADF`. This error occurs at the write point towards the remote provider and does not indicate a corrupted local database.

---

## 2. Architectural Impact Analysis (As-Is vs To-Be)

### 2.1 Database and SQL Engine (`res/raw/` & `database/`)
- *Impacted raw SQL files (`query_*.sql`, `tables_v1.sql`)*: None.
- *Schema modifications (Migration `database_version_XX.sql`)*: None.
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
- **Impact on SAF/File Storage (`core/docstorage/FileStorageHelper.java`)**: 
  - `uploadDatabase(...)` will be refactored to avoid `ParcelFileDescriptor` and raw `FileDescriptor`.
  - It will use `ContentResolver.openOutputStream(remoteUri, "wt")`.
  - Strict resource management with try-with-resources.
  - Proper exception handling (`FileNotFoundException`, `IOException`, `SecurityException`) without fallback to raw descriptors.
  - Verification of bytes copied versus local file size.

---

## 3. Implementation Plan (Atomic Tasks)
*Sequential, surgical list of tasks with exact filenames to be modified:*
- [ ] **Task 1: Refactor `uploadDatabase` in `FileStorageHelper.java`**
  - Convert `metadata.remotePath` to `Uri`.
  - Verify local file exists and is readable.
  - Open stream using `resolver.openOutputStream(remoteUri, "wt")` inside a try-with-resources block.
  - Copy content using `Files.copy(localFile.toPath(), outputStream)` (or stream buffer equivalent).
  - Flush the stream.
  - After successful try-with-resources closure, call `resolver.notifyChange(remoteUri, null)`.
  - Return `true` only upon complete and verified copy (check copied bytes vs `localFile.length()`).
- [ ] **Task 2: Implement robust Error Handling in `FileStorageHelper.java`**
  - Catch `FileNotFoundException` (stream/file unavailable).
  - Catch `IOException` (copy/provider errors).
  - Catch `SecurityException` (missing/revoked persistent permissions).
  - In catch blocks: log URI, local size, and exception type via Timber; do not modify `remoteLastChangedDate` or `localSnapshotTimestamp`; restore previous sync date if applicable; return `false` without triggering `notifyChange`.
- [ ] **Task 3: Refactor/Add Unit Tests**
  - Create or update tests for the copy flow ensuring: full byte copy succeeds; null output stream fails; exceptions during copy prevent `notifyChange`; partial copies do not update sync status.

---

## 4. Test Plan (Robolectric / Unit / Integration)
*Required unit or instrumental tests:*
- **Unit Tests**:
  - Test valid source file and valid output stream -> all bytes copied.
  - Test null output stream -> returns failure.
  - Test exception during copy -> no `notifyChange` emitted, sync state unchanged.
  - Ensure tests do not mock Android descriptor if stream semantics can be verified directly.
- **Manual/Integration Tests**:
  1. Test on Android with affected OneDrive version, existing `.mmb` database.
  2. Select database via SAF from OneDrive.
  3. Modify local database.
  4. Execute upload.
  5. Verify remote content size matches local file.
  6. Verify modification is correctly read after download.
  7. Execute with Google Drive or local provider.
  8. Test with revoked/lost URI permission.
  9. Test with provider unavailable (offline).
  10. Edge cases: Encrypted `.emb` database, Unicode filenames, existing remote file, background auto-sync, interrupted copy.

---

## 5. Acceptance Criteria
- Upload to OneDrive no longer generates `EBADF` via the new implemented path.
- The remote database is entirely replaced by the local file.
- The stream is always closed safely.
- Local/remote contents and timestamps are updated ONLY upon success.
- Provider errors yield diagnostic logs and a negative sync status.
- The remote database remains usable after a full download/upload round-trip.
- Existing SAF origins (Google Drive, Local) continue to function correctly.