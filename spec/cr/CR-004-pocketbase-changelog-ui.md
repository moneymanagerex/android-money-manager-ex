# Change Request (CR) Template - MMEX Android

## Metadata
- **CR ID**: CR-004-pocketbase-changelog-ui
- **Title**: Add Changelog for PocketBase Sync Release and Setup UI Link
- **Status**: Implemented
- **Author**: Agent

---

## 1. Objective and Technical Context
Following the integration of PocketBase Cloud Sync into all standard release variants (CR-003), we need to communicate this major feature to the users via the in-app "What's New" changelog mechanism. Additionally, users navigating to the PocketBase Setup screen need a direct link to the official documentation (`https://moneymanagerex.org/mmex-sync/`) to understand how to configure their own server.

---

## 2. Architectural Impact Analysis (As-Is vs To-Be)

### 2.1 Database and SQL Engine (`res/raw/` & `database/`)
- *No impact.*

### 2.2 Domain Model and Data Layer (`datalayer/` & `domainmodel/`)
- *No impact.*

### 2.3 UI and String Resources (`res/layout/`, `res/values/`)
- *As-Is*: No changelog entry exists for `versionCode 2001`. `activity_pocketbase_setup.xml` lacks a documentation link.
- *To-Be*: 
  - Add `<string name="changelog_2001">` in `res/values/strings.xml` (and Italian translation).
  - Create `metadata/android/en-US/changelogs/2001.txt` for GitHub/Google Play release notes.
  - Add `<string name="pocketbase_more_info_button">` in `strings.xml`.
  - Add a "More Info" button/link to `activity_pocketbase_setup.xml` and bind it in `PocketBaseSetupActivity.java` to launch an Intent to the browser.

---

## 3. Implementation Plan (Atomic Tasks)
- [ ] Task 1: Create `metadata/android/en-US/changelogs/2001.txt` with the release notes announcing PocketBase Sync.
- [ ] Task 2: Add `<string name="changelog_2001">` and `<string name="pocketbase_more_info_button">` to `app/src/main/res/values/strings.xml` and `app/src/main/res/values-it-rIT/strings.xml`.
- [ ] Task 3: Modify `app/src/main/res/layout/activity_pocketbase_setup.xml` to include a new Material Button for "More Info", using the new string resource.
- [ ] Task 4: Update `PocketBaseSetupActivity.java` to handle the new button's click event and open `https://moneymanagerex.org/mmex-sync/` using `Intent.ACTION_VIEW`.

---

## 4. Test Plan
- Compile and run the app.
- Check that the "What's New" dialog appears with the new changelog text when upgrading to/running version 2001.
- Open the Cloud Sync setup page and verify the "More Info" button opens the correct URL in the external browser.