# Graph Report - upnote  (2026-12-28)

## Corpus Check
- 75 files · ~68,944 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 15 file(s) not represented in the graph (top: .xml 8, (none) 2, .properties 2)

## Summary
- 1485 nodes · 4394 edges · 78 communities (36 shown, 42 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 292 edges (avg confidence: 0.88)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3400ae3c`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- NotesDao
- DesktopSqliteStore
- PreferencesRepository.kt
- UI Primitives & Status Badges
- DesktopSqliteStore
- NotebookEntity
- Architecture & Replica Specs
- ReminderReceivers.kt
- DesktopAppController.kt
- SupabaseHttpSyncBackend
- WebSocketListener
- NotesAppViewModel.kt
- Editor Formatting Actions
- MainActivity
- NoteListScreen.kt
- NotesRepository.kt
- SyncStore
- InMemorySyncStore
- SyncNotebookRecord
- 3. FILE MAP
- 10. REGRESSION CHECKLIST
- InMemorySyncServer
- NotebookThumbnail.kt
- Default Heading Preferences
- CoverStoragePaths
- TagEntity
- SyncEngine
- DesktopIpcServer
- SyncTagRecord
- SettingsHomeScreen
- DesktopMainScreen.kt
- NoteNotebookCrossRef
- Drawer Component Spec
- NoteCard Component Spec
- DesktopSqliteStore
- ReminderEntity
- DesktopAppController
- AndroidSyncCoordinator
- RoomSyncStore
- FlowsE2ETest.kt
- SyncStore
- NoteActionsSheet
- NoteEntity
- SupabaseSession
- HANDOFF.md — Folio Notes (Android-native UpNote Clone)
- DesktopReminderScheduler
- NoteFilterScope
- NotesRepository
- NotesAppViewModel
- PreferencesRepository
- DesktopScope
- .runSync
- DesktopAppController.kt
- Theme.kt
- NoteEditorScreen
- DesktopDaemon
- FontFamilyChoice
- CinnamonNotificationDispatcher
- CompletedTodoStyle
- ThemeMode
- DesktopSortMode
- PushStatus

## God Nodes (most connected - your core abstractions)
1. `DesktopSqliteStore` - 100 edges
2. `NotesDao` - 93 edges
3. `NotesRepository` - 90 edges
4. `NotesAppViewModel` - 87 edges
5. `NoteEntity` - 61 edges
6. `DesktopAppController` - 57 edges
7. `NoteEditorScreen()` - 45 edges
8. `PreferencesRepository` - 42 edges
9. `RoomSyncStore` - 41 edges
10. `SyncEngine` - 41 edges

## Surprising Connections (you probably didn't know these)
- `3. FILE MAP` --references--> `MainActivity`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/MainActivity.kt
- `11. CHANGELOG` --references--> `ReminderAlarmScheduler`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/reminders/ReminderAlarmScheduler.kt
- `3. FILE MAP` --references--> `MainAppShell()`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/ui/screens/MainAppShell.kt
- `11. CHANGELOG` --references--> `DesktopAppController`  [INFERRED]
  HANDOFF.md → desktop/src/main/kotlin/com/personal/notes/desktop/DesktopAppController.kt
- `4. FEATURES AND STATUS` --references--> `DesktopAppController`  [INFERRED]
  HANDOFF.md → desktop/src/main/kotlin/com/personal/notes/desktop/DesktopAppController.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Critical E2E Defects Found & Fixed** — replica_bugs_bug_001, replica_bugs_bug_002, replica_bugs_bug_003 [EXTRACTED 1.00]
- **Note Organization & Backlink Data Model** — replica_recon_note_entity, replica_recon_notebook_entity, replica_recon_tag_entity, replica_recon_notelink_entity [EXTRACTED 1.00]
- **Offline-First Cloud Sync Pipeline** — replica_architecture_room_database, replica_architecture_syncworker, replica_architecture_supabase_postgres, replica_architecture_conflict_copy_resolution [EXTRACTED 1.00]

## Communities (78 total, 42 thin omitted)

### Community 3 - "PreferencesRepository.kt"
Cohesion: 0.08
Nodes (13): NoteListLayout, COMPACT, GRID, LIST, SortDirection, ASC, DESC, SortField (+5 more)

### Community 4 - "UI Primitives & Status Badges"
Cohesion: 0.06
Nodes (7): formatShortTimestamp(), HighlightSwatch, BLUE, GREEN, PINK, YELLOW, NoteCardItem()

### Community 6 - "NotebookEntity"
Cohesion: 0.09
Nodes (11): Converters, NotesDatabase, AttachmentEntity, NotebookEntity, NoteFtsEntity, NoteLinkCrossRef, NoteTagCrossRef, SyncStatus (+3 more)

### Community 7 - "Architecture & Replica Specs"
Cohesion: 0.08
Nodes (25): Android Native Stack (Kotlin / Jetpack Compose), Phased Build Order (Vertical Slice to Could-Haves), Database Integrity Constraints, LocalBackupExport (SAF Markdown Export), Local Room Database (SQLite + FTS5), Supabase Postgres Cloud Database & Auth, SyncWorker (WorkManager Delta Sync), BUG-001: WorkManager IllegalStateException in Application.onCreate (+17 more)

### Community 8 - "ReminderReceivers.kt"
Cohesion: 0.05
Nodes (9): ReminderAlarmScheduler, ReminderAlarmReceiver, ReminderBootReceiver, SyncWorker, ReminderScheduleParser, ReminderScheduleParseResult, Invalid, Valid (+1 more)

### Community 12 - "NotesAppViewModel.kt"
Cohesion: 0.12
Nodes (3): NotebookTreeNode, TagWithCount, Factory

### Community 13 - "Editor Formatting Actions"
Cohesion: 0.14
Nodes (14): FormatAction, BOLD, BULLET, CHECKLIST, CODE, DIVIDER, HEADING, HIGHLIGHT (+6 more)

### Community 15 - "NoteListScreen.kt"
Cohesion: 0.07
Nodes (3): DrawerContent(), DrawerRowItem(), DrawerSectionHeader()

### Community 16 - "NotesRepository.kt"
Cohesion: 0.23
Nodes (7): BackupManager, BackupNote, BackupNotebook, BackupNoteNotebook, BackupReminder, BackupTag, FolioBackupBundle

### Community 18 - "InMemorySyncStore"
Cohesion: 0.28
Nodes (3): InMemorySyncServer, InMemorySyncStore, SyncEngineTest

### Community 20 - "3. FILE MAP"
Cohesion: 0.15
Nodes (12): CloudSyncGateway, LocalStubSyncGateway, AccentColorSwatchPicker(), EditorFormattingToolbar(), EmptyStateView(), SyncStatusBadge(), Routes, CreateOrEditNotebookDialog() (+4 more)

### Community 22 - "InMemorySyncServer"
Cohesion: 0.29
Nodes (3): ChangeEntry, PushResult, SyncRemoteBackend

### Community 23 - "NotebookThumbnail.kt"
Cohesion: 0.09
Nodes (5): copyCoverImageToAppStorage(), NotebookCoverThumbnail(), parseHexColorOrDefault(), DesktopNotebookCoverThumbnail(), NotebookCoverDefaults

### Community 24 - "Default Heading Preferences"
Cohesion: 0.29
Nodes (5): DefaultHeadingStyle, H1, H2, H3, NORMAL

### Community 26 - "TagEntity"
Cohesion: 0.19
Nodes (3): RestoreSummary, TagEntity, 7. INVARIANTS

### Community 27 - "SyncEngine"
Cohesion: 0.33
Nodes (3): SyncEngine, PullStats, PushStats

### Community 28 - "DesktopIpcServer"
Cohesion: 0.14
Nodes (4): DesktopIpcServer, main(), object@L74, WindowFocusListener

### Community 29 - "SyncTagRecord"
Cohesion: 0.15
Nodes (3): PullChangesPage, SyncNoteNotebookLink, SyncTagRecord

### Community 30 - "SettingsHomeScreen"
Cohesion: 0.19
Nodes (3): AppearanceSettingsScreen(), SettingsHomeScreen(), SettingsNavRow()

### Community 32 - "DesktopMainScreen.kt"
Cohesion: 0.12
Nodes (21): DesktopUiState, appendSnippet(), AuthDialog(), CreateOrEditNotebookDialog(), DesktopMainScreen(), DesktopNotebooksGridPane(), EditorPane(), EditReminderDialog() (+13 more)

### Community 45 - "FlowsE2ETest.kt"
Cohesion: 0.05
Nodes (3): ReminderTimeUtils, Milestone1SyncAndMigrationTest, ReminderPickerAndSyncTest

### Community 55 - "SupabaseSession"
Cohesion: 0.12
Nodes (4): DesktopConfigState, DesktopSessionStore, SupabaseEndpointConfig, SupabaseSession

### Community 56 - "HANDOFF.md — Folio Notes (Android-native UpNote Clone)"
Cohesion: 0.22
Nodes (8): 0. RULES FOR FUTURE WORK, 12. SUGGESTED SKILLS, 13. NEXT SESSION FOCUS, 1. PURPOSE, 2. STACK AND SETUP, 8. KNOWN BUGS AND LIMITS, 9. DECISIONS AND WHY, HANDOFF.md — Folio Notes (Android-native UpNote Clone)

### Community 58 - "NoteFilterScope"
Cohesion: 0.22
Nodes (8): NoteFilterScope, AllNotes, Notebook, QuickAccess, Tag, ToDo, Uncategorized, Unsynced

### Community 60 - "NotesAppViewModel"
Cohesion: 0.10
Nodes (7): AuthScreen(), MainAppShell(), NoteListScreen(), SearchScreen(), TrashScreen(), NotesAppViewModel, 6. DATA FLOW

### Community 61 - "PreferencesRepository"
Cohesion: 0.15
Nodes (3): PreferencesRepository, Keys, FlowsE2ETest

### Community 62 - "DesktopScope"
Cohesion: 0.20
Nodes (10): DesktopScope, AllNotes, Notebook, NotebooksGrid, QuickAccess, Reminders, Tag, Todos (+2 more)

### Community 65 - "DesktopAppController.kt"
Cohesion: 0.14
Nodes (5): DesktopChecklistItem, DesktopHeadingItem, DesktopMarkdownUtils, DesktopNotebookTreeNode, SyncSummary

### Community 67 - "Theme.kt"
Cohesion: 0.07
Nodes (12): MarkdownVisualTransformation, NoteExtendedColors, NoteSpacing, noteTypography(), toComposeFontFamily(), DesktopExtendedColors, FolioDesktopTheme(), parseHexColor() (+4 more)

### Community 68 - "NoteEditorScreen"
Cohesion: 0.10
Nodes (8): HeadingTocItem, NoteStats, MarkdownParser, ChecklistItem, InfoRow(), NoteEditorScreen(), MarkdownParserTest, 4. FEATURES AND STATUS

### Community 70 - "FontFamilyChoice"
Cohesion: 0.22
Nodes (5): FontFamilyChoice, MONO, SANS, SERIF, EditorSettingsScreen()

### Community 71 - "CinnamonNotificationDispatcher"
Cohesion: 0.32
Nodes (3): CinnamonNotificationDispatcher, DesktopNotificationPayload, NotificationDispatcher

### Community 73 - "CompletedTodoStyle"
Cohesion: 0.33
Nodes (4): CompletedTodoStyle, DIMMED, NORMAL, STRIKETHROUGH

### Community 74 - "ThemeMode"
Cohesion: 0.33
Nodes (4): ThemeMode, DARK, LIGHT, SYSTEM

### Community 76 - "DesktopSortMode"
Cohesion: 0.50
Nodes (4): DesktopSortMode, CREATED_DESC, TITLE_ASC, UPDATED_DESC

### Community 80 - "PushStatus"
Cohesion: 0.40
Nodes (5): PushStatus, ALREADY_APPLIED, APPLIED, CONFLICT, MERGED_CANONICAL

## Knowledge Gaps
- **76 isolated node(s):** `AllNotes`, `QuickAccess`, `Todos`, `Unsynced`, `Reminders` (+71 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 284 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **42 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `NotesRepository` connect `NotesRepository` to `NotesDao`, `SettingsScreens.kt`, `NotebookEntity`, `DesktopAppController.kt`, `NotesAppViewModel.kt`, `NoteListScreen.kt`, `NotesRepository.kt`, `3. FILE MAP`, `InMemorySyncServer`, `TagEntity`, `SyncEngine`, `SettingsHomeScreen`, `NoteNotebookCrossRef`, `NoteEditorScreen.kt`, `ReminderEntity`, `AndroidSyncCoordinator`, `RoomSyncStore`, `FlowsE2ETest.kt`, `NoteEntity`, `NotesAppViewModel`, `PreferencesRepository`, `.runSync`, `Theme.kt`, `NoteEditorScreen`?**
  _High betweenness centrality (0.109) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `DesktopSqliteStore` (e.g. with `11. CHANGELOG` and `4. FEATURES AND STATUS`) actually correct?**
  _`DesktopSqliteStore` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `AllNotes`, `QuickAccess`, `Todos` to the rest of the system?**
  _76 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `NotesDao` be split into smaller, more focused modules?**
  _Cohesion score 0.08970099667774087 - nodes in this community are weakly interconnected._
- **Why does `DesktopSqliteStore` connect `DesktopSqliteStore` to `DesktopSqliteStore`, `DesktopAppController.kt`, `SyncStore`, `InMemorySyncStore`, `SyncNotebookRecord`, `10. REGRESSION CHECKLIST`, `CoverStoragePaths`, `SyncTagRecord`, `DesktopMainScreen.kt`, `DesktopSqliteStore`, `DesktopAppController`, `FlowsE2ETest.kt`, `DesktopReminderScheduler`, `DesktopAppController.kt`, `NoteEditorScreen`, `DesktopDaemon`, `DesktopSqliteStore.kt`?**
  _High betweenness centrality (0.093) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `NotesAppViewModel` (e.g. with `4. FEATURES AND STATUS` and `5. SETTINGS AND DEFAULTS`) actually correct?**
  _`NotesAppViewModel` has 3 INFERRED edges - model-reasoned connections that need verification._
- **Should `SettingsScreens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.08754208754208755 - nodes in this community are weakly interconnected._