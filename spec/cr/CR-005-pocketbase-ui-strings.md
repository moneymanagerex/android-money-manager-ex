# Change Request (CR) Template - MMEX Android

## Metadata
- **CR ID**: CR-005-pocketbase-ui-strings
- **Title**: Extract hardcoded strings in PocketBase Setup UI
- **Status**: Implemented
- **Author**: Agent

---

## 1. Objective and Technical Context
The `activity_pocketbase_setup.xml` layout contains several hardcoded string literals (e.g., "PocketBase Sync Setup", "Server URL", "Email", "Password", "Connect and Sync"). To comply with Android best practices and support full internationalization, these must be extracted into the `strings.xml` resource files.

---

## 2. Architectural Impact Analysis (As-Is vs To-Be)

### 2.1 Database and SQL Engine (`res/raw/` & `database/`)
- *No impact.*

### 2.2 Domain Model and Data Layer (`datalayer/` & `domainmodel/`)
- *No impact.*

### 2.3 UI and String Resources (`res/layout/`, `res/values/`)
- *As-Is*: `activity_pocketbase_setup.xml` has `android:text` and `android:hint` attributes with hardcoded strings.
- *To-Be*: 
  - Add the following keys to `values/strings.xml` and `values-it-rIT/strings.xml`:
    - `pocketbase_sync_setup_title`
    - `pocketbase_server_url_hint`
    - `pocketbase_email_hint`
    - `pocketbase_password_hint`
    - `pocketbase_connect_and_sync_btn`
  - Update `activity_pocketbase_setup.xml` to reference these `@string/` resources.

---

## 3. Implementation Plan (Atomic Tasks)
- [ ] Task 1: Add new string keys to `app/src/main/res/values/strings.xml` and their Italian translations to `app/src/main/res/values-it-rIT/strings.xml`.
- [ ] Task 2: Modify `app/src/main/res/layout/activity_pocketbase_setup.xml` to replace hardcoded strings with resource references.

---

## 4. Test Plan
- Run `lintGplayDebug` to verify no more hardcoded string warnings remain for `activity_pocketbase_setup.xml`.
- UI visual check to ensure texts render correctly.