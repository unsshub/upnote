# Graph Report - upnote  (2026-12-27)

## Corpus Check
- 66 files · ~61,771 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 10 file(s) not represented in the graph (top: .xml 3, (none) 2, .properties 2)

## Summary
- 1352 nodes · 3935 edges · 73 communities (29 shown, 44 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 261 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `b569232c`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- NotesDao
- Theme.kt
- UI Primitives & Status Badges
- NotebookEntity
- Architecture & Replica Specs
- SyncWorker.kt
- AndroidSyncCoordinator.kt
- SupabaseHttpSyncBackend
- SyncNoteRecord
- NotesAppViewModel.kt
- Editor Formatting Actions
- RoomSyncStore
- DrawerContent.kt
- FlowsE2ETest
- RoomSyncStore
- MarkdownParser
- SyncNotebookRecord
- PushResult
- Note Filter Scopes
- 3. FILE MAP
- NotebookThumbnail.kt
- Default Heading Preferences
- InMemorySyncStore
- CoverStoragePaths
- SyncEngine
- App Theme Mode Selection
- SyncTagRecord
- ReminderReceivers.kt
- DesktopMainScreen.kt
- SupabaseRealtimeListener
- Drawer Component Spec
- NoteCard Component Spec
- NoteEditorScreen.kt
- SyncReminderRecord
- NoteListScreen
- DesktopAppController
- AndroidSyncCoordinator
- NotesRepository
- Milestone1SyncAndMigrationTest.kt
- SyncStore
- ReminderAlarmScheduler
- NoteEntity
- DesktopSessionStore
- BackupManager.kt
- ReminderEntity
- .reindexDerivedRelations
- .createNote
- NotesAppViewModel
- PreferencesRepository
- DesktopScope
- CompletedTodoStyle
- .runSync
- DesktopMarkdownUtils
- Main.kt
- FontFamilyChoice
- DesktopSyncAndDbTest
- PushStatus

## God Nodes (most connected - your core abstractions)
1. `NotesDao` - 93 edges
2. `NotesRepository` - 88 edges
3. `DesktopSqliteStore` - 88 edges
4. `NotesAppViewModel` - 87 edges
5. `NoteEntity` - 61 edges
6. `DesktopAppController` - 51 edges
7. `RoomSyncStore` - 41 edges
8. `SyncNotebookRecord` - 40 edges
9. `SyncNoteRecord` - 39 edges
10. `PreferencesRepository` - 38 edges

## Surprising Connections (you probably didn't know these)
- `3. FILE MAP` --references--> `MainActivity`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/MainActivity.kt
- `3. FILE MAP` --references--> `NotesApplication`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/NotesApplication.kt
- `5. SETTINGS AND DEFAULTS` --references--> `NotesRepository`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/repository/NotesRepository.kt
- `4. FEATURES AND STATUS` --references--> `SettingsHomeScreen()`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/ui/screens/SettingsScreens.kt
- `4. FEATURES AND STATUS` --references--> `NotesAppViewModel`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/ui/state/NotesAppViewModel.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Critical E2E Defects Found & Fixed** — replica_bugs_bug_001, replica_bugs_bug_002, replica_bugs_bug_003 [EXTRACTED 1.00]
- **Note Organization & Backlink Data Model** — replica_recon_note_entity, replica_recon_notebook_entity, replica_recon_tag_entity, replica_recon_notelink_entity [EXTRACTED 1.00]
- **Offline-First Cloud Sync Pipeline** — replica_architecture_room_database, replica_architecture_syncworker, replica_architecture_supabase_postgres, replica_architecture_conflict_copy_resolution [EXTRACTED 1.00]

## Communities (73 total, 44 thin omitted)

### Community 2 - "Theme.kt"
Cohesion: 0.07
Nodes (13): MarkdownVisualTransformation, AccentPreset, NoteExtendedColors, NoteSpacing, noteTypography(), parseHexColorOrDefault(), toComposeFontFamily(), DesktopExtendedColors (+5 more)

### Community 4 - "UI Primitives & Status Badges"
Cohesion: 0.06
Nodes (10): AccentColorSwatchPicker(), EditorFormattingToolbar(), EmptyStateView(), HighlightSwatch, BLUE, GREEN, PINK, YELLOW (+2 more)

### Community 6 - "NotebookEntity"
Cohesion: 0.10
Nodes (17): Converters, NotesDatabase, AttachmentEntity, HeadingTocItem, NotebookEntity, NotebookTreeNode, NoteFtsEntity, NoteLinkCrossRef (+9 more)

### Community 7 - "Architecture & Replica Specs"
Cohesion: 0.08
Nodes (25): Android Native Stack (Kotlin / Jetpack Compose), Phased Build Order (Vertical Slice to Could-Haves), Database Integrity Constraints, LocalBackupExport (SAF Markdown Export), Local Room Database (SQLite + FTS5), Supabase Postgres Cloud Database & Auth, SyncWorker (WorkManager Delta Sync), BUG-001: WorkManager IllegalStateException in Application.onCreate (+17 more)

### Community 12 - "NotesAppViewModel.kt"
Cohesion: 0.09
Nodes (13): NoteListLayout, COMPACT, GRID, LIST, SortDirection, ASC, DESC, SortField (+5 more)

### Community 13 - "Editor Formatting Actions"
Cohesion: 0.14
Nodes (14): FormatAction, BOLD, BULLET, CHECKLIST, CODE, DIVIDER, HEADING, HIGHLIGHT (+6 more)

### Community 15 - "DrawerContent.kt"
Cohesion: 0.15
Nodes (3): DrawerContent(), DrawerRowItem(), DrawerSectionHeader()

### Community 18 - "MarkdownParser"
Cohesion: 0.14
Nodes (5): MarkdownParser, ChecklistItem, NoteEditorScreen(), MarkdownParserTest, 4. FEATURES AND STATUS

### Community 19 - "SyncNotebookRecord"
Cohesion: 0.14
Nodes (3): PullChangesPage, SyncNotebookRecord, SyncNoteNotebookLink

### Community 20 - "PushResult"
Cohesion: 0.32
Nodes (4): InMemorySyncServer, ChangeEntry, PushResult, SyncRemoteBackend

### Community 21 - "Note Filter Scopes"
Cohesion: 0.25
Nodes (8): NoteFilterScope, AllNotes, Notebook, QuickAccess, Tag, ToDo, Uncategorized, Unsynced

### Community 22 - "3. FILE MAP"
Cohesion: 0.13
Nodes (15): CloudSyncGateway, LocalStubSyncGateway, formatShortTimestamp(), NoteCardItem(), Routes, 0. RULES FOR FUTURE WORK, 11. CHANGELOG, 12. SUGGESTED SKILLS (+7 more)

### Community 23 - "NotebookThumbnail.kt"
Cohesion: 0.08
Nodes (6): copyCoverImageToAppStorage(), NotebookCoverThumbnail(), CreateOrEditNotebookDialog(), TagManagementSheet(), DesktopNotebookCoverThumbnail(), NotebookCoverDefaults

### Community 24 - "Default Heading Preferences"
Cohesion: 0.29
Nodes (5): DefaultHeadingStyle, H1, H2, H3, NORMAL

### Community 27 - "SyncEngine"
Cohesion: 0.30
Nodes (4): 2. STACK AND SETUP, SyncEngine, PullStats, PushStats

### Community 28 - "App Theme Mode Selection"
Cohesion: 0.40
Nodes (4): ThemeMode, DARK, LIGHT, SYSTEM

### Community 30 - "ReminderReceivers.kt"
Cohesion: 0.17
Nodes (3): ReminderAlarmReceiver, ReminderBootReceiver, MainActivity

### Community 32 - "DesktopMainScreen.kt"
Cohesion: 0.09
Nodes (22): DesktopSortMode, CREATED_DESC, TITLE_ASC, UPDATED_DESC, DesktopUiState, appendSnippet(), AuthDialog(), CreateOrEditNotebookDialog() (+14 more)

### Community 41 - "NoteListScreen"
Cohesion: 0.13
Nodes (3): NoteActionsSheet(), NoteListScreen(), SheetActionRow()

### Community 42 - "DesktopAppController"
Cohesion: 0.10
Nodes (4): DesktopAppController, main(), DesktopMainScreen(), SyncSummary

### Community 44 - "NotesRepository"
Cohesion: 0.10
Nodes (3): NotesRepository, NotebookPickerSheet(), TrashScreen()

### Community 55 - "DesktopSessionStore"
Cohesion: 0.12
Nodes (3): DesktopConfigState, DesktopSessionStore, SupabaseEndpointConfig

### Community 56 - "BackupManager.kt"
Cohesion: 0.33
Nodes (7): BackupManager, BackupNote, BackupNotebook, BackupNoteNotebook, BackupReminder, BackupTag, FolioBackupBundle

### Community 60 - "NotesAppViewModel"
Cohesion: 0.09
Nodes (8): AuthScreen(), MainAppShell(), SearchScreen(), AppearanceSettingsScreen(), SettingsHomeScreen(), SettingsNavRow(), NotesAppViewModel, Factory

### Community 62 - "DesktopScope"
Cohesion: 0.20
Nodes (10): DesktopScope, AllNotes, Notebook, NotebooksGrid, QuickAccess, Reminders, Tag, Todos (+2 more)

### Community 63 - "CompletedTodoStyle"
Cohesion: 0.33
Nodes (4): CompletedTodoStyle, DIMMED, NORMAL, STRIKETHROUGH

### Community 65 - "DesktopMarkdownUtils"
Cohesion: 0.21
Nodes (4): DesktopChecklistItem, DesktopHeadingItem, DesktopMarkdownUtils, DesktopNotebookTreeNode

### Community 70 - "FontFamilyChoice"
Cohesion: 0.22
Nodes (5): FontFamilyChoice, MONO, SANS, SERIF, EditorSettingsScreen()

### Community 74 - "PushStatus"
Cohesion: 0.40
Nodes (5): PushStatus, ALREADY_APPLIED, APPLIED, CONFLICT, MERGED_CANONICAL

## Knowledge Gaps
- **76 isolated node(s):** `AllNotes`, `QuickAccess`, `Todos`, `Unsynced`, `Reminders` (+71 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 278 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **44 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `NotesRepository` connect `NotesRepository` to `NotesDao`, `SettingsScreens.kt`, `NotebookEntity`, `AndroidSyncCoordinator.kt`, `NotesAppViewModel.kt`, `RoomSyncStore`, `FlowsE2ETest`, `MarkdownParser`, `PushResult`, `3. FILE MAP`, `SyncEngine`, `NoteEditorScreen.kt`, `NoteListScreen`, `AndroidSyncCoordinator`, `Milestone1SyncAndMigrationTest.kt`, `NoteEntity`, `BackupManager.kt`, `.reindexDerivedRelations`, `.createNote`, `NotesAppViewModel`, `PreferencesRepository`, `.runSync`, `FlowsE2ETest.kt`?**
  _High betweenness centrality (0.152) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `DesktopSqliteStore` (e.g. with `11. CHANGELOG` and `4. FEATURES AND STATUS`) actually correct?**
  _`DesktopSqliteStore` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `AllNotes`, `QuickAccess`, `Todos` to the rest of the system?**
  _76 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `NotesDao` be split into smaller, more focused modules?**
  _Cohesion score 0.07692307692307693 - nodes in this community are weakly interconnected._
- **Why does `DesktopAppController` connect `DesktopAppController` to `.scheduleDebouncedSync`, `SupabaseHttpSyncBackend`, `SyncNoteRecord`, `RoomSyncStore`, `SyncNotebookRecord`, `3. FILE MAP`, `SyncEngine`, `DesktopMainScreen.kt`, `SupabaseRealtimeListener`, `SyncReminderRecord`, `DesktopSessionStore`?**
  _High betweenness centrality (0.095) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `NotesAppViewModel` (e.g. with `4. FEATURES AND STATUS` and `5. SETTINGS AND DEFAULTS`) actually correct?**
  _`NotesAppViewModel` has 3 INFERRED edges - model-reasoned connections that need verification._
- **Should `SettingsScreens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.06046511627906977 - nodes in this community are weakly interconnected._