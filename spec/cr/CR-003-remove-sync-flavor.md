# Change Request (CR) Template - MMEX Android

## Metadata
- **CR ID**: CR-003-remove-sync-flavor
- **Title**: Remove Sync Variant and Enable Cloud Sync Globally
- **Status**: Implemented
- **Author**: Agent

---

## 1. Objective and Technical Context
The `sync` product flavor is now mature and ready for general release. The cloud synchronization features previously isolated behind the `sync` flavor (and the `IS_SYNC_ENABLED` BuildConfig flag) must now be enabled across all standard builds, specifically `fdroid` and `gplay`. This simplifies the build matrix and ensures all users have access to the synchronization capabilities without requiring a separate APK.

---

## 2. Architectural Impact Analysis (As-Is vs To-Be)

### 2.1 Database and SQL Engine (`res/raw/` & `database/`)
- *No database schema changes required.*

### 2.2 Domain Model and Data Layer (`datalayer/` & `domainmodel/`)
- *No data layer changes required.*

### 2.3 Core, IoC, and EventBus (`core/ioc/` & `events/`)
- *No changes to IoC or Events required.*

### 2.4 Sync Engine and Data Merger (`sync/`)
- *No changes to the sync engine logic itself.*
- *The sync UI entry points (buttons and menus) will be made visible globally by removing the `BuildConfig.IS_SYNC_ENABLED` condition.*

### 2.5 Build System and Project Configuration (`app/build.gradle`)
- *As-Is*: `sync` is a `productFlavor`. `IS_SYNC_ENABLED` is `false` in `defaultConfig` and `true` in the `sync` flavor.
- *To-Be*: `sync` flavor is removed from `app/build.gradle`. The `BuildConfig.IS_SYNC_ENABLED` field is removed entirely. `fdroid` and `gplay` builds will naturally include the sync features.

### 2.6 Project Documentation (`README.md`)
- *As-Is*: `README.md` lists `*-sync.apk` as a separate beta variant.
- *To-Be*: `README.md` will remove the `*-sync.apk` variant from the Build Variants section and introduce a new chapter explicitly explaining the sync mechanism and referencing the `mmex-sync` repository.

---

## 3. Implementation Plan (Atomic Tasks)
*Sequential, surgical list of tasks with exact filenames to be modified:*
- [ ] Task 1: Update `app/build.gradle` to remove the `sync` product flavor and the `IS_SYNC_ENABLED` buildConfigField declarations.
- [ ] Task 2: Modify `app/src/main/java/com/money/manager/ex/home/MainActivity.java` to remove the `if (BuildConfig.IS_SYNC_ENABLED)` conditional check, permanently enabling the "Open from Cloud" menu item.
- [ ] Task 3: Modify `app/src/main/java/com/money/manager/ex/home/SelectDatabaseActivity.java` to remove the `if (BuildConfig.IS_SYNC_ENABLED)` conditional check and the associated `else` block, permanently making the "Open from Cloud" buttons visible.
- [ ] Task 4: Modify `README.md` to remove the `*-sync.apk` variant from the Build Variants list and add a new chapter explaining the PocketBase/mmex-sync mechanism.
- [ ] Task 5: Verify the build process for both `fdroid` and `gplay` variants, ensuring no missing dependencies or syntax errors remain.
- [ ] Task 6: Update `spec/baseline/00_project_and_build_variants.md` to document the removal of the `sync` flavor and the unification of sync features.

---

## 4. Test Plan (Robolectric / Unit)
- Compile `gplayDebug` and `fdroidDebug` to verify build succeeds.
- Ensure `SelectDatabaseActivity` and `MainActivity` compile and function correctly without the feature toggle.
