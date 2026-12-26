# Bugs: Folio Notes (Android-native UpNote clone)

### BUG-001: WorkManager throws IllegalStateException during Application.onCreate

- Severity: S1
- Flow / case: App startup / F08
- Screen: All (Application bootstrap)
- Build: `f47d353`  Env: Robolectric SDK 34 (`FlowsE2ETest`)

Steps
1. Launch `NotesApplication.onCreate()`.
2. `SyncWorker.schedulePeriodic(this)` invokes `WorkManager.getInstance(context)`.

Expected: WorkManager initializes cleanly and schedules periodic sync.
Actual: `java.lang.IllegalStateException: WorkManager is not initialized properly... your Application does not implement Configuration.Provider`.
Evidence: `FlowsE2ETest` failed 9/9 tests on `NotesApplication.onCreate(NotesApplication.kt:27)`.
Suspected cause: `NotesApplication` did not implement `androidx.work.Configuration.Provider`, so calling `WorkManager.getInstance()` inside `onCreate()` before App Startup's `WorkManagerInitializer` runs throws.
Status: fixed in NotesApplication.kt

### BUG-002: Updating or trashing a note wipes its notebook, tag, and backlink associations via ON DELETE CASCADE

- Severity: S1
- Flow / case: F06 / F06-H1 (also affects F01, F04, F05)
- Screen: S03, S04, S13 (all screens that update a note)
- Build: `f47d353`  Env: Robolectric SDK 34 + Room SQLite (`FlowsE2ETest.f06_trashRestoreAndEmpty`)

Steps
1. Create a notebook and a note assigned to that notebook (`note_notebooks` row inserted).
2. Move the note to Trash (`moveNoteToTrash`) and restore it (`restoreNoteFromTrash`).
3. Query notes in the notebook.

Expected: Restored note remains assigned to its notebook (`size == 1`).
Actual: Notebook returned `0` notes (`AssertionError: expected:<1> but was:<0>`).
Evidence: `FlowsE2ETest.f06_trashRestoreAndEmpty` failure at `FlowsE2ETest.kt:202`.
Suspected cause: `NotesDao.upsertNote`, `upsertNotebook`, and `upsertTag` used `@Insert(onConflict = OnConflictStrategy.REPLACE)`. SQLite implements `INSERT OR REPLACE` as DELETE + INSERT, firing `ON DELETE CASCADE` on `note_notebooks`, `note_tags`, and `note_links`.
Status: fixed in NotesDatabase.kt

### BUG-003: Renaming a tag throws SQLiteConstraintException on tags.name_lower

- Severity: S2
- Flow / case: F02 / F02-E1
- Screen: S11 (Tag Management Sheet)
- Build: `f47d353`  Env: Robolectric SDK 34 + Room SQLite (`FlowsE2ETest.f02_notebooksMultiAssignAndTagRenameHide`)

Steps
1. Create a note containing `#project`.
2. Rename `#project` to `#roadmap` via `renameTag()`.

Expected: Existing tag row is renamed to `#roadmap` and inline `#project` in notes is rewritten to `#roadmap`.
Actual: `SQLiteConstraintException: UNIQUE constraint failed: tags.name_lower`.
Evidence: `FlowsE2ETest.f02_notebooksMultiAssignAndTagRenameHide`.
Suspected cause: `renameTag()` rewrote note markdown and ran `reindexDerivedRelations()` before updating the `TagEntity` row, creating a brand-new `roadmap` tag row that collided with the subsequent `upsertTag()`.
Status: fixed in NotesRepository.kt (verified: 14/14 tests passing)
