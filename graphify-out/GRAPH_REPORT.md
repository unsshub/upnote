# Graph Report - upnote  (2026-12-28)

## Corpus Check
- 83 files · ~84,797 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 16 file(s) not represented in the graph (top: .xml 9, (none) 2, .properties 2)

## Summary
- 1715 nodes · 5274 edges · 87 communities (36 shown, 51 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 352 edges (avg confidence: 0.83)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `d5359387`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- NotesDao
- SettingsScreens.kt
- SyncReminderRecord
- NotesAppViewModel.kt
- DesktopMainScreen.kt
- TaskLinksColumn
- NotebookEntity
- Architecture & Replica Specs
- ReminderReceivers.kt
- DrawerContent.kt
- DesktopChecklistVisualTransformation
- SupabaseRealtimeListener
- MainActivity.kt
- Editor Formatting Actions
- SupabaseHttpSyncBackend
- NotesRepository.kt
- RoomSyncStore
- NoteEditorScreen
- SyncNotebookRecord
- SyncNoteRecord
- InMemorySyncStore
- InMemorySyncServer
- TaskAttachmentComponents.kt
- DesktopIpcServer
- CoverStoragePaths
- DesktopAppController.kt
- SyncEngine
- Main.kt
- SyncTagRecord
- DesktopSortMode
- 3. FILE MAP
- Drawer Component Spec
- NoteCard Component Spec
- DesktopAppController
- .runSync
- ReminderEntity
- ReminderPickerAndSyncTest.kt
- CompletedTodoStyle
- DesktopSyncAndDbTest
- NoteEntity
- DesktopAppController.kt
- DesktopSessionStore
- DesktopTaskImageRow
- NoteFilterScope
- SearchScreen
- TaskAttachmentParser
- NotesRepository
- DesktopScope
- DesktopReminderScheduler
- ChecklistEditorLogic
- ThemeTokens.kt
- NoteEditorScreen
- DesktopDaemon
- DefaultHeadingStyle
- CinnamonNotificationDispatcher
- DesktopImageProcessor.kt
- MarkdownVisualTransformation.kt
- DesktopTaskLinksColumn
- ReminderTimeUtils
- ImageProcessor
- NotesAppViewModel
- DesktopMainScreen
- .computeLargeImageSizeDp
- SyncStore
- DesktopNotebookCoverThumbnail
- PushStatus

## God Nodes (most connected - your core abstractions)
1. `DesktopSqliteStore` - 118 edges
2. `NotesDao` - 103 edges
3. `NotesRepository` - 100 edges
4. `NotesAppViewModel` - 96 edges
5. `DesktopAppController` - 66 edges
6. `NoteEditorScreen()` - 65 edges
7. `NoteEntity` - 62 edges
8. `RoomSyncStore` - 49 edges
9. `PreferencesRepository` - 45 edges
10. `SyncEngine` - 45 edges

## Surprising Connections (you probably didn't know these)
- `3. FILE MAP` --references--> `NotesDao`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/db/NotesDatabase.kt
- `3. FILE MAP` --references--> `NotesDatabase`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/db/NotesDatabase.kt
- `3. FILE MAP` --references--> `NotebookEntity`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/model/Models.kt
- `3. FILE MAP` --references--> `NoteEntity`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/model/Models.kt
- `6. DATA FLOW` --references--> `NoteEntity`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/model/Models.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Critical E2E Defects Found & Fixed** — replica_bugs_bug_001, replica_bugs_bug_002, replica_bugs_bug_003 [EXTRACTED 1.00]
- **Note Organization & Backlink Data Model** — replica_recon_note_entity, replica_recon_notebook_entity, replica_recon_tag_entity, replica_recon_notelink_entity [EXTRACTED 1.00]
- **Offline-First Cloud Sync Pipeline** — replica_architecture_room_database, replica_architecture_syncworker, replica_architecture_supabase_postgres, replica_architecture_conflict_copy_resolution [EXTRACTED 1.00]

## Communities (87 total, 51 thin omitted)

### Community 3 - "NotesAppViewModel.kt"
Cohesion: 0.05
Nodes (21): FontFamilyChoice, MONO, SANS, SERIF, NoteListLayout, COMPACT, GRID, LIST (+13 more)

### Community 4 - "DesktopMainScreen.kt"
Cohesion: 0.04
Nodes (8): HighlightSwatch, BLUE, GREEN, PINK, YELLOW, appendSnippetValue(), DesktopShortcutEntry, SidebarNavItem()

### Community 5 - "TaskLinksColumn"
Cohesion: 0.27
Nodes (6): AndroidFullImageCache, AndroidThumbnailCache, TaskImageThumb(), TaskImageThumbnailRow(), TaskLargeImage(), TaskLinksColumn()

### Community 6 - "NotebookEntity"
Cohesion: 0.08
Nodes (18): RestoreSummary, Converters, NotesDatabase, AttachmentEntity, HeadingTocItem, NotebookEntity, NotebookTreeNode, NoteFtsEntity (+10 more)

### Community 7 - "Architecture & Replica Specs"
Cohesion: 0.08
Nodes (25): Android Native Stack (Kotlin / Jetpack Compose), Phased Build Order (Vertical Slice to Could-Haves), Database Integrity Constraints, LocalBackupExport (SAF Markdown Export), Local Room Database (SQLite + FTS5), Supabase Postgres Cloud Database & Auth, SyncWorker (WorkManager Delta Sync), BUG-001: WorkManager IllegalStateException in Application.onCreate (+17 more)

### Community 8 - "ReminderReceivers.kt"
Cohesion: 0.05
Nodes (9): ReminderAlarmScheduler, ReminderAlarmReceiver, ReminderBootReceiver, SyncWorker, ReminderScheduleParser, ReminderScheduleParseResult, Invalid, Valid (+1 more)

### Community 12 - "MainActivity.kt"
Cohesion: 0.14
Nodes (4): MainActivity, PendingNoteOpen, Factory, FolioNotesTheme()

### Community 13 - "Editor Formatting Actions"
Cohesion: 0.13
Nodes (14): FormatAction, BOLD, BULLET, CHECKLIST, CODE, DIVIDER, HEADING, HIGHLIGHT (+6 more)

### Community 16 - "NotesRepository.kt"
Cohesion: 0.38
Nodes (7): BackupManager, BackupNote, BackupNotebook, BackupNoteNotebook, BackupReminder, BackupTag, FolioBackupBundle

### Community 17 - "RoomSyncStore"
Cohesion: 0.05
Nodes (3): RoomSyncStore, SyncAttachmentRecord, SyncStore

### Community 18 - "NoteEditorScreen"
Cohesion: 0.18
Nodes (5): InfoRow(), NoteEditorScreen(), NoteActionsSheet(), NoteListScreen(), SheetActionRow()

### Community 22 - "InMemorySyncServer"
Cohesion: 0.30
Nodes (4): InMemorySyncServer, ChangeEntry, PushResult, SyncRemoteBackend

### Community 23 - "TaskAttachmentComponents.kt"
Cohesion: 0.08
Nodes (3): copyCoverImageToAppStorage(), NotebookCoverThumbnail(), NotebookCoverDefaults

### Community 26 - "DesktopAppController.kt"
Cohesion: 0.14
Nodes (5): DesktopChecklistItem, DesktopHeadingItem, DesktopMarkdownUtils, DesktopNotebookTreeNode, SyncSummary

### Community 27 - "SyncEngine"
Cohesion: 0.30
Nodes (4): 2. STACK AND SETUP, SyncEngine, PullStats, PushStats

### Community 28 - "Main.kt"
Cohesion: 0.09
Nodes (4): main(), DropTargetAdapter, object@L84, WindowFocusListener

### Community 29 - "SyncTagRecord"
Cohesion: 0.11
Nodes (3): PullChangesPage, SyncNoteNotebookLink, SyncTagRecord

### Community 32 - "DesktopSortMode"
Cohesion: 0.50
Nodes (4): DesktopSortMode, CREATED_DESC, TITLE_ASC, UPDATED_DESC

### Community 34 - "3. FILE MAP"
Cohesion: 0.21
Nodes (11): AccentColorSwatchPicker(), EditorFormattingToolbar(), EmptyStateView(), NoteCardItem(), NoteTrashedUndoBar(), SyncStatusBadge(), Routes, CreateOrEditNotebookDialog() (+3 more)

### Community 43 - ".runSync"
Cohesion: 0.31
Nodes (3): CloudSyncGateway, LocalStubSyncGateway, SyncResult

### Community 46 - "CompletedTodoStyle"
Cohesion: 0.13
Nodes (7): CompletedTodoStyle, DIMMED, NORMAL, STRIKETHROUGH, AppearanceSettingsScreen(), EditorSettingsScreen(), SettingsNavRow()

### Community 54 - "DesktopAppController.kt"
Cohesion: 0.10
Nodes (3): AndroidSyncCoordinator, NetworkCallback, NotesApplication

### Community 55 - "DesktopSessionStore"
Cohesion: 0.13
Nodes (3): DesktopConfigState, DesktopSessionStore, SupabaseEndpointConfig

### Community 56 - "DesktopTaskImageRow"
Cohesion: 0.29
Nodes (5): DesktopFullImageCache, DesktopTaskImageRow(), DesktopTaskImageThumb(), DesktopTaskLargeImage(), DesktopThumbnailCache

### Community 58 - "NoteFilterScope"
Cohesion: 0.25
Nodes (8): NoteFilterScope, AllNotes, Notebook, QuickAccess, Tag, ToDo, Uncategorized, Unsynced

### Community 60 - "TaskAttachmentParser"
Cohesion: 0.29
Nodes (5): DesktopTaskLinksColumn(), openUrlInBrowser(), TaskAttachmentParser, TaskAttachmentRefs, TaskLinkRef

### Community 61 - "NotesRepository"
Cohesion: 0.08
Nodes (5): PreferencesRepository, Keys, NotesRepository, FlowsE2ETest, Milestone1SyncAndMigrationTest

### Community 62 - "DesktopScope"
Cohesion: 0.20
Nodes (10): DesktopScope, AllNotes, Notebook, NotebooksGrid, QuickAccess, Reminders, Tag, Todos (+2 more)

### Community 64 - "ChecklistEditorLogic"
Cohesion: 0.27
Nodes (4): 11. CHANGELOG, ChecklistEditorLogic, ChecklistEditResult, ChecklistPrefixSpan

### Community 67 - "ThemeTokens.kt"
Cohesion: 0.10
Nodes (12): AccentPreset, NoteExtendedColors, NoteSpacing, noteTypography(), parseHexColorOrDefault(), toComposeFontFamily(), DesktopExtendedColors, FolioDesktopTheme() (+4 more)

### Community 68 - "NoteEditorScreen"
Cohesion: 0.10
Nodes (12): MarkdownParser, ChecklistItem, MarkdownParserTest, 0. RULES FOR FUTURE WORK, 12. SUGGESTED SKILLS, 13. NEXT SESSION FOCUS, 1. PURPOSE, 4. FEATURES AND STATUS (+4 more)

### Community 70 - "DefaultHeadingStyle"
Cohesion: 0.29
Nodes (5): DefaultHeadingStyle, H1, H2, H3, NORMAL

### Community 71 - "CinnamonNotificationDispatcher"
Cohesion: 0.26
Nodes (3): CinnamonNotificationDispatcher, DesktopNotificationPayload, NotificationDispatcher

### Community 80 - "NotesAppViewModel"
Cohesion: 0.10
Nodes (9): formatShortTimestamp(), AuthScreen(), DrawerContent(), MainAppShell(), NotebooksGridScreen(), SettingsHomeScreen(), TrashScreen(), NotesAppViewModel (+1 more)

### Community 81 - "DesktopMainScreen"
Cohesion: 0.18
Nodes (21): DesktopUiState, AuthDialog(), CreateOrEditNotebookDialog(), DesktopHoverTooltip(), DesktopMainScreen(), DesktopNotebooksGridPane(), DesktopSettingsDialog(), EditorPane() (+13 more)

### Community 86 - "PushStatus"
Cohesion: 0.40
Nodes (5): PushStatus, ALREADY_APPLIED, APPLIED, CONFLICT, MERGED_CANONICAL

## Knowledge Gaps
- **76 isolated node(s):** `SYNCED`, `PENDING`, `CONFLICT`, `SYSTEM`, `LIGHT` (+71 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 297 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **51 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `11. CHANGELOG` connect `ChecklistEditorLogic` to `SyncReminderRecord`, `TaskLinksColumn`, `ReminderReceivers.kt`, `SupabaseRealtimeListener`, `MainActivity.kt`, `SupabaseHttpSyncBackend`, `RoomSyncStore`, `NoteEditorScreen`, `DesktopIpcServer`, `SyncEngine`, `Main.kt`, `3. FILE MAP`, `DesktopAppController`, `ReminderPickerAndSyncTest.kt`, `DesktopSyncAndDbTest`, `DesktopAppController.kt`, `DesktopSessionStore`, `DesktopTaskImageRow`, `TaskAttachmentParser`, `NotesRepository`, `DesktopReminderScheduler`, `NoteEditorScreen`, `DesktopDaemon`, `CinnamonNotificationDispatcher`, `DesktopImageProcessor.kt`, `MarkdownVisualTransformation.kt`, `DesktopTaskLinksColumn`, `ImageProcessor`, `NotesAppViewModel`, `DesktopMainScreen`, `.computeLargeImageSizeDp`?**
  _High betweenness centrality (0.123) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `DesktopSqliteStore` (e.g. with `11. CHANGELOG` and `4. FEATURES AND STATUS`) actually correct?**
  _`DesktopSqliteStore` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `SYNCED`, `PENDING`, `CONFLICT` to the rest of the system?**
  _76 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `NotesDao` be split into smaller, more focused modules?**
  _Cohesion score 0.061072261072261075 - nodes in this community are weakly interconnected._
- **Why does `NotesRepository` connect `NotesRepository` to `NotesDao`, `SettingsScreens.kt`, `NotesAppViewModel.kt`, `NotebookEntity`, `MainActivity.kt`, `.renameTag`, `NotesRepository.kt`, `RoomSyncStore`, `NoteEditorScreen`, `InMemorySyncServer`, `SyncEngine`, `.deleteNotebook`, `3. FILE MAP`, `NoteEditorScreen.kt`, `.runSync`, `ReminderEntity`, `ReminderPickerAndSyncTest.kt`, `NoteEntity`, `DesktopAppController.kt`, `SearchScreen`, `ChecklistEditorLogic`, `FlowsE2ETest.kt`, `Milestone1SyncAndMigrationTest.kt`, `NotesAppViewModel`?**
  _High betweenness centrality (0.119) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `NotesRepository` (e.g. with `11. CHANGELOG` and `5. SETTINGS AND DEFAULTS`) actually correct?**
  _`NotesRepository` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `SettingsScreens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.10304789550072568 - nodes in this community are weakly interconnected._