# Graph Report - upnote  (2026-12-27)

## Corpus Check
- 53 files · ~45,076 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 10 file(s) not represented in the graph (top: .xml 3, (none) 2, .properties 2)

## Summary
- 1015 nodes · 2849 edges · 53 communities (25 shown, 28 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 186 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `36f5b159`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- NotesDao
- Theme & Markdown Visuals
- UI Primitives & Status Badges
- 3. FILE MAP
- NotebookEntity
- Architecture & Replica Specs
- ReminderReceivers.kt
- SupabaseHttpSyncBackend
- MainAppShell
- NotesAppViewModel.kt
- Editor Formatting Actions
- NotesAppViewModel
- DrawerContent.kt
- NotesRepository
- RoomSyncStore
- NoteEditorScreen
- SyncNotebookRecord
- PushResult
- Note Filter Scopes
- HANDOFF.md — Folio Notes (Android-native UpNote Clone)
- NotebookThumbnail.kt
- Default Heading Preferences
- InMemorySyncStore
- NoteListLayout
- SyncEngine
- App Theme Mode Selection
- SyncTagRecord
- ViewModel Factory Wiring
- Drawer Component Spec
- NoteCard Component Spec
- SyncReminderRecord
- NoteListScreen
- Milestone1SyncAndMigrationTest.kt
- SortField
- TrashScreen
- SyncStore

## God Nodes (most connected - your core abstractions)
1. `NotesDao` - 93 edges
2. `NotesAppViewModel` - 87 edges
3. `NotesRepository` - 82 edges
4. `NoteEntity` - 61 edges
5. `PreferencesRepository` - 38 edges
6. `RoomSyncStore` - 37 edges
7. `NotebookEntity` - 36 edges
8. `NoteEditorScreen()` - 36 edges
9. `InMemorySyncStore` - 33 edges
10. `SyncStore` - 30 edges

## Surprising Connections (you probably didn't know these)
- `3. FILE MAP` --references--> `NotesApplication`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/NotesApplication.kt
- `7. INVARIANTS` --references--> `NotesApplication`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/NotesApplication.kt
- `4. FEATURES AND STATUS` --references--> `BackupManager`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/backup/BackupManager.kt
- `3. FILE MAP` --references--> `NotesDao`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/db/NotesDatabase.kt
- `3. FILE MAP` --references--> `NotesDatabase`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/db/NotesDatabase.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Critical E2E Defects Found & Fixed** — replica_bugs_bug_001, replica_bugs_bug_002, replica_bugs_bug_003 [EXTRACTED 1.00]
- **Note Organization & Backlink Data Model** — replica_recon_note_entity, replica_recon_notebook_entity, replica_recon_tag_entity, replica_recon_notelink_entity [EXTRACTED 1.00]
- **Offline-First Cloud Sync Pipeline** — replica_architecture_room_database, replica_architecture_syncworker, replica_architecture_supabase_postgres, replica_architecture_conflict_copy_resolution [EXTRACTED 1.00]

## Communities (53 total, 28 thin omitted)

### Community 2 - "Theme & Markdown Visuals"
Cohesion: 0.07
Nodes (11): MarkdownVisualTransformation, AccentPreset, FolioNotesTheme(), NoteExtendedColors, NoteSpacing, noteTypography(), parseHexColorOrDefault(), toComposeFontFamily() (+3 more)

### Community 4 - "UI Primitives & Status Badges"
Cohesion: 0.07
Nodes (5): HighlightSwatch, BLUE, GREEN, PINK, YELLOW

### Community 5 - "3. FILE MAP"
Cohesion: 0.16
Nodes (12): AccentColorSwatchPicker(), EditorFormattingToolbar(), EmptyStateView(), formatShortTimestamp(), NoteCardItem(), SyncStatusBadge(), CreateOrEditNotebookDialog(), NotebookPickerSheet() (+4 more)

### Community 6 - "NotebookEntity"
Cohesion: 0.05
Nodes (30): BackupManager, BackupNote, BackupNotebook, BackupNoteNotebook, BackupReminder, BackupTag, FolioBackupBundle, RestoreSummary (+22 more)

### Community 7 - "Architecture & Replica Specs"
Cohesion: 0.08
Nodes (25): Android Native Stack (Kotlin / Jetpack Compose), Phased Build Order (Vertical Slice to Could-Haves), Database Integrity Constraints, LocalBackupExport (SAF Markdown Export), Local Room Database (SQLite + FTS5), Supabase Postgres Cloud Database & Auth, SyncWorker (WorkManager Delta Sync), BUG-001: WorkManager IllegalStateException in Application.onCreate (+17 more)

### Community 8 - "ReminderReceivers.kt"
Cohesion: 0.07
Nodes (5): ReminderAlarmScheduler, ReminderAlarmReceiver, ReminderBootReceiver, SyncWorker, NotesApplication

### Community 11 - "MainAppShell"
Cohesion: 0.13
Nodes (4): AuthScreen(), MainAppShell(), Routes, NotebooksGridScreen()

### Community 12 - "NotesAppViewModel.kt"
Cohesion: 0.14
Nodes (4): FontFamilyChoice, MONO, SANS, SERIF

### Community 13 - "Editor Formatting Actions"
Cohesion: 0.13
Nodes (14): FormatAction, BOLD, BULLET, CHECKLIST, CODE, DIVIDER, HEADING, HIGHLIGHT (+6 more)

### Community 14 - "NotesAppViewModel"
Cohesion: 0.16
Nodes (5): AppearanceSettingsScreen(), EditorSettingsScreen(), SettingsHomeScreen(), SettingsNavRow(), NotesAppViewModel

### Community 15 - "DrawerContent.kt"
Cohesion: 0.14
Nodes (3): DrawerContent(), DrawerRowItem(), DrawerSectionHeader()

### Community 16 - "NotesRepository"
Cohesion: 0.06
Nodes (5): PreferencesRepository, Keys, NotesRepository, SyncResult, FlowsE2ETest

### Community 17 - "RoomSyncStore"
Cohesion: 0.08
Nodes (3): RoomSyncStore, SyncNoteRecord, SyncStore

### Community 18 - "NoteEditorScreen"
Cohesion: 0.16
Nodes (3): InfoRow(), NoteEditorScreen(), 4. FEATURES AND STATUS

### Community 19 - "SyncNotebookRecord"
Cohesion: 0.15
Nodes (4): PullChangesPage, SyncNotebookRecord, SyncNoteNotebookLink, SyncSummary

### Community 20 - "PushResult"
Cohesion: 0.18
Nodes (8): ChangeEntry, PushResult, PushStatus, ALREADY_APPLIED, APPLIED, CONFLICT, MERGED_CANONICAL, SyncRemoteBackend

### Community 21 - "Note Filter Scopes"
Cohesion: 0.25
Nodes (8): NoteFilterScope, AllNotes, Notebook, QuickAccess, Tag, ToDo, Uncategorized, Unsynced

### Community 22 - "HANDOFF.md — Folio Notes (Android-native UpNote Clone)"
Cohesion: 0.15
Nodes (12): CloudSyncGateway, LocalStubSyncGateway, 0. RULES FOR FUTURE WORK, 10. REGRESSION CHECKLIST, 12. SUGGESTED SKILLS, 13. NEXT SESSION FOCUS, 1. PURPOSE, 2. STACK AND SETUP (+4 more)

### Community 24 - "Default Heading Preferences"
Cohesion: 0.33
Nodes (5): DefaultHeadingStyle, H1, H2, H3, NORMAL

### Community 25 - "InMemorySyncStore"
Cohesion: 0.41
Nodes (3): InMemorySyncServer, InMemorySyncStore, SyncEngineTest

### Community 26 - "NoteListLayout"
Cohesion: 0.18
Nodes (10): CompletedTodoStyle, DIMMED, NORMAL, STRIKETHROUGH, NoteListLayout, COMPACT, GRID, LIST (+2 more)

### Community 27 - "SyncEngine"
Cohesion: 0.33
Nodes (3): SyncEngine, PullStats, PushStats

### Community 28 - "App Theme Mode Selection"
Cohesion: 0.50
Nodes (4): ThemeMode, DARK, LIGHT, SYSTEM

### Community 41 - "NoteListScreen"
Cohesion: 0.29
Nodes (3): NoteActionsSheet(), NoteListScreen(), SheetActionRow()

### Community 43 - "SortField"
Cohesion: 0.25
Nodes (7): SortDirection, ASC, DESC, SortField, CREATED_AT, TITLE, UPDATED_AT

## Knowledge Gaps
- **65 isolated node(s):** `SYNCED`, `PENDING`, `CONFLICT`, `SYSTEM`, `LIGHT` (+60 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 251 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **28 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `NotesRepository` connect `NotesRepository` to `NotesDao`, `SettingsScreens.kt`, `3. FILE MAP`, `NotebookEntity`, `ReminderReceivers.kt`, `FlowsE2ETest.kt`, `MainAppShell`, `NotesAppViewModel.kt`, `NotesAppViewModel`, `RoomSyncStore`, `NoteEditorScreen`, `PushResult`, `HANDOFF.md — Folio Notes (Android-native UpNote Clone)`, `NoteListLayout`, `SyncEngine`, `ViewModel Factory Wiring`, `NoteListScreen.kt`, `NoteEditorScreen.kt`, `NoteListScreen`, `Milestone1SyncAndMigrationTest.kt`?**
  _High betweenness centrality (0.209) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `NotesAppViewModel` (e.g. with `4. FEATURES AND STATUS` and `5. SETTINGS AND DEFAULTS`) actually correct?**
  _`NotesAppViewModel` has 3 INFERRED edges - model-reasoned connections that need verification._
- **What connects `SYNCED`, `PENDING`, `CONFLICT` to the rest of the system?**
  _65 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `NotesDao` be split into smaller, more focused modules?**
  _Cohesion score 0.06049382716049383 - nodes in this community are weakly interconnected._
- **Why does `NotesAppViewModel` connect `NotesAppViewModel` to `NotesDao`, `SettingsScreens.kt`, `3. FILE MAP`, `NotebookEntity`, `MainAppShell`, `NotesAppViewModel.kt`, `DrawerContent.kt`, `NotesRepository`, `NoteEditorScreen`, `Note Filter Scopes`, `HANDOFF.md — Folio Notes (Android-native UpNote Clone)`, `NoteListLayout`, `ViewModel Factory Wiring`, `NoteListScreen.kt`, `NoteEditorScreen.kt`, `NoteListScreen`, `SortField`, `TrashScreen`?**
  _High betweenness centrality (0.136) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `NotesRepository` (e.g. with `4. FEATURES AND STATUS` and `5. SETTINGS AND DEFAULTS`) actually correct?**
  _`NotesRepository` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `SettingsScreens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.11740890688259109 - nodes in this community are weakly interconnected._