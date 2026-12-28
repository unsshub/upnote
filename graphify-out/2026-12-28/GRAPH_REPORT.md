# Graph Report - upnote  (2026-12-28)

## Corpus Check
- 84 files · ~86,212 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 16 file(s) not represented in the graph (top: .xml 9, (none) 2, .properties 2)

## Summary
- 1731 nodes · 5347 edges · 86 communities (37 shown, 49 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 346 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `d5359387`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- NotesDao
- SyncReminderRecord
- NotesAppViewModel.kt
- UI Primitives & Status Badges
- TaskLinksColumn
- NotebookEntity
- Architecture & Replica Specs
- ReminderReceivers.kt
- DrawerContent.kt
- DesktopMainScreen.kt
- SupabaseRealtimeListener
- .factory
- Editor Formatting Actions
- .reindexDerivedRelations
- SupabaseHttpSyncBackend
- NotesRepository.kt
- RoomSyncStore
- NotesAppViewModel
- SyncNotebookRecord
- DesktopSqliteStore
- InMemorySyncStore
- InMemorySyncServer
- TaskAttachmentComponents.kt
- TaskLineTarget
- DesktopAppController.kt
- SyncEngine
- Main.kt
- SyncTagRecord
- NotebookEntity
- DesktopSortMode
- SupabaseSession
- Drawer Component Spec
- NoteCard Component Spec
- DesktopAppController
- .runSync
- ReminderEntity
- ReminderPickerAndSyncTest.kt
- SyncStore
- DesktopSyncAndDbTest
- NoteEntity
- DesktopAppController.kt
- DesktopSessionStore
- DesktopTaskImageRow
- NoteFilterScope
- NotesRepository
- TaskAttachmentParser
- PreferencesRepository
- DesktopScope
- DesktopReminderScheduler
- ChecklistEditorLogic
- FlowsE2ETest.kt
- Milestone1SyncAndMigrationTest.kt
- ThemeTokens.kt
- NoteEditorScreen
- DesktopDaemon
- HANDOFF.md — Folio Notes (Android-native UpNote Clone)
- CinnamonNotificationDispatcher
- DesktopImageProcessor.kt
- MarkdownVisualTransformation.kt
- DesktopTaskLinksColumn
- CoverStoragePaths
- ImageProcessor
- TrashScreen
- DesktopMainScreen
- .computeLargeImageSizeDp
- HighlightSwatch
- DesktopNotebookCoverThumbnail

## God Nodes (most connected - your core abstractions)
1. `DesktopSqliteStore` - 118 edges
2. `NotesDao` - 103 edges
3. `NotesRepository` - 101 edges
4. `NotesAppViewModel` - 95 edges
5. `DesktopAppController` - 66 edges
6. `NoteEditorScreen()` - 65 edges
7. `NoteEntity` - 61 edges
8. `RoomSyncStore` - 49 edges
9. `SyncEngine` - 46 edges
10. `PreferencesRepository` - 44 edges

## Surprising Connections (you probably didn't know these)
- `3. FILE MAP` --references--> `CloudSyncGateway`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/repository/NotesRepository.kt
- `3. FILE MAP` --references--> `LocalStubSyncGateway`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/repository/NotesRepository.kt
- `5. SETTINGS AND DEFAULTS` --references--> `NotesRepository`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/repository/NotesRepository.kt
- `11. CHANGELOG` --references--> `NoteCardItem()`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/ui/components/Primitives.kt
- `11. CHANGELOG` --references--> `EditorFormattingToolbar()`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/ui/components/Primitives.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Critical E2E Defects Found & Fixed** — replica_bugs_bug_001, replica_bugs_bug_002, replica_bugs_bug_003 [EXTRACTED 1.00]
- **Note Organization & Backlink Data Model** — replica_recon_note_entity, replica_recon_notebook_entity, replica_recon_tag_entity, replica_recon_notelink_entity [EXTRACTED 1.00]
- **Offline-First Cloud Sync Pipeline** — replica_architecture_room_database, replica_architecture_syncworker, replica_architecture_supabase_postgres, replica_architecture_conflict_copy_resolution [EXTRACTED 1.00]

## Communities (86 total, 49 thin omitted)

### Community 3 - "NotesAppViewModel.kt"
Cohesion: 0.05
Nodes (26): DefaultHeadingStyle, H1, H2, H3, NORMAL, FontFamilyChoice, MONO, SANS (+18 more)

### Community 4 - "UI Primitives & Status Badges"
Cohesion: 0.05
Nodes (11): AccentColorSwatchPicker(), EditorFormattingToolbar(), EmptyStateView(), NoteCardItem(), NoteCardTaskRow(), SyncStatusBadge(), TaskDeletedUndoBar(), Routes (+3 more)

### Community 5 - "TaskLinksColumn"
Cohesion: 0.27
Nodes (6): AndroidFullImageCache, AndroidThumbnailCache, TaskImageThumb(), TaskImageThumbnailRow(), TaskLargeImage(), TaskLinksColumn()

### Community 6 - "NotebookEntity"
Cohesion: 0.11
Nodes (12): Converters, NotesDatabase, AttachmentEntity, NoteFtsEntity, NoteLinkCrossRef, NoteTagCrossRef, SyncStatus, CONFLICT (+4 more)

### Community 7 - "Architecture & Replica Specs"
Cohesion: 0.08
Nodes (25): Android Native Stack (Kotlin / Jetpack Compose), Phased Build Order (Vertical Slice to Could-Haves), Database Integrity Constraints, LocalBackupExport (SAF Markdown Export), Local Room Database (SQLite + FTS5), Supabase Postgres Cloud Database & Auth, SyncWorker (WorkManager Delta Sync), BUG-001: WorkManager IllegalStateException in Application.onCreate (+17 more)

### Community 8 - "ReminderReceivers.kt"
Cohesion: 0.05
Nodes (9): ReminderAlarmScheduler, ReminderAlarmReceiver, ReminderBootReceiver, SyncWorker, ReminderScheduleParser, ReminderScheduleParseResult, Invalid, Valid (+1 more)

### Community 9 - "DrawerContent.kt"
Cohesion: 0.07
Nodes (6): NotebookCoverThumbnail(), formatShortTimestamp(), DrawerContent(), DrawerRowItem(), DrawerSectionHeader(), NotebooksGridScreen()

### Community 10 - "DesktopMainScreen.kt"
Cohesion: 0.07
Nodes (3): appendSnippetValue(), DesktopChecklistVisualTransformation, DesktopShortcutEntry

### Community 13 - "Editor Formatting Actions"
Cohesion: 0.14
Nodes (14): FormatAction, BOLD, BULLET, CHECKLIST, CODE, DIVIDER, HEADING, HIGHLIGHT (+6 more)

### Community 14 - ".reindexDerivedRelations"
Cohesion: 0.12
Nodes (3): RestoreSummary, NoteNotebookCrossRef, 7. INVARIANTS

### Community 16 - "NotesRepository.kt"
Cohesion: 0.29
Nodes (7): BackupManager, BackupNote, BackupNotebook, BackupNoteNotebook, BackupReminder, BackupTag, FolioBackupBundle

### Community 17 - "RoomSyncStore"
Cohesion: 0.04
Nodes (3): RoomSyncStore, SyncAttachmentRecord, SyncStore

### Community 18 - "NotesAppViewModel"
Cohesion: 0.07
Nodes (14): FullSizeImageLightboxDialog(), MainAppShell(), NotebookPickerSheet(), InfoRow(), NoteEditorScreen(), NoteActionsSheet(), NoteListScreen(), SheetActionRow() (+6 more)

### Community 22 - "InMemorySyncServer"
Cohesion: 0.16
Nodes (9): InMemorySyncServer, ChangeEntry, PushResult, PushStatus, ALREADY_APPLIED, APPLIED, CONFLICT, MERGED_CANONICAL (+1 more)

### Community 24 - "TaskLineTarget"
Cohesion: 0.32
Nodes (5): TaskDeleteResult, TaskLineItem, TaskLineTarget, TaskListActionsLogic, TaskToggleResult

### Community 26 - "DesktopAppController.kt"
Cohesion: 0.11
Nodes (6): DesktopChecklistItem, DesktopHeadingItem, DesktopMarkdownUtils, DesktopNotebookTreeNode, DesktopDeletedTaskUndoState, SyncSummary

### Community 27 - "SyncEngine"
Cohesion: 0.33
Nodes (3): SyncEngine, PullStats, PushStats

### Community 28 - "Main.kt"
Cohesion: 0.06
Nodes (5): DesktopIpcServer, main(), DropTargetAdapter, object@L84, WindowFocusListener

### Community 29 - "SyncTagRecord"
Cohesion: 0.16
Nodes (3): PullChangesPage, SyncNoteNotebookLink, SyncTagRecord

### Community 30 - "NotebookEntity"
Cohesion: 0.18
Nodes (4): HeadingTocItem, NotebookEntity, NotebookTreeNode, NoteStats

### Community 32 - "DesktopSortMode"
Cohesion: 0.50
Nodes (4): DesktopSortMode, CREATED_DESC, TITLE_ASC, UPDATED_DESC

### Community 43 - ".runSync"
Cohesion: 0.23
Nodes (4): CloudSyncGateway, LocalStubSyncGateway, SyncResult, AuthScreen()

### Community 54 - "DesktopAppController.kt"
Cohesion: 0.13
Nodes (3): AndroidSyncCoordinator, NetworkCallback, NotesApplication

### Community 55 - "DesktopSessionStore"
Cohesion: 0.13
Nodes (3): DesktopConfigState, DesktopSessionStore, SupabaseEndpointConfig

### Community 56 - "DesktopTaskImageRow"
Cohesion: 0.26
Nodes (6): DesktopFullImageCache, DesktopImageLightboxDialog(), DesktopTaskImageRow(), DesktopTaskImageThumb(), DesktopTaskLargeImage(), DesktopThumbnailCache

### Community 58 - "NoteFilterScope"
Cohesion: 0.25
Nodes (8): NoteFilterScope, AllNotes, Notebook, QuickAccess, Tag, ToDo, Uncategorized, Unsynced

### Community 59 - "NotesRepository"
Cohesion: 0.15
Nodes (3): NotesRepository, DeletedTaskUndoState, 6. DATA FLOW

### Community 60 - "TaskAttachmentParser"
Cohesion: 0.28
Nodes (6): NoteListCard(), DesktopTaskLinksColumn(), openUrlInBrowser(), TaskAttachmentParser, TaskAttachmentRefs, TaskLinkRef

### Community 62 - "DesktopScope"
Cohesion: 0.20
Nodes (10): DesktopScope, AllNotes, Notebook, NotebooksGrid, QuickAccess, Reminders, Tag, Todos (+2 more)

### Community 64 - "ChecklistEditorLogic"
Cohesion: 0.27
Nodes (3): ChecklistEditorLogic, ChecklistEditResult, ChecklistPrefixSpan

### Community 67 - "ThemeTokens.kt"
Cohesion: 0.07
Nodes (15): MainActivity, PendingNoteOpen, AccentPreset, FolioNotesTheme(), NoteExtendedColors, NoteSpacing, noteTypography(), parseHexColorOrDefault() (+7 more)

### Community 68 - "NoteEditorScreen"
Cohesion: 0.17
Nodes (3): MarkdownParser, ChecklistItem, MarkdownParserTest

### Community 70 - "HANDOFF.md — Folio Notes (Android-native UpNote Clone)"
Cohesion: 0.22
Nodes (8): 0. RULES FOR FUTURE WORK, 12. SUGGESTED SKILLS, 13. NEXT SESSION FOCUS, 1. PURPOSE, 2. STACK AND SETUP, 8. KNOWN BUGS AND LIMITS, 9. DECISIONS AND WHY, HANDOFF.md — Folio Notes (Android-native UpNote Clone)

### Community 71 - "CinnamonNotificationDispatcher"
Cohesion: 0.32
Nodes (3): CinnamonNotificationDispatcher, DesktopNotificationPayload, NotificationDispatcher

### Community 73 - "MarkdownVisualTransformation.kt"
Cohesion: 0.15
Nodes (5): CompletedTodoStyle, DIMMED, NORMAL, STRIKETHROUGH, MarkdownVisualTransformation

### Community 81 - "DesktopMainScreen"
Cohesion: 0.16
Nodes (22): DesktopUiState, AuthDialog(), CreateOrEditNotebookDialog(), DesktopHoverTooltip(), DesktopMainScreen(), DesktopNotebooksGridPane(), DesktopNoteCardTaskRow(), DesktopSettingsDialog() (+14 more)

### Community 84 - "HighlightSwatch"
Cohesion: 0.40
Nodes (5): HighlightSwatch, BLUE, GREEN, PINK, YELLOW

## Knowledge Gaps
- **76 isolated node(s):** `HEADING`, `BOLD`, `ITALIC`, `UNDERLINE`, `STRIKE` (+71 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 295 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **49 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `NotesRepository` connect `NotesRepository` to `NotesDao`, `SettingsScreens.kt`, `NotesAppViewModel.kt`, `NotebookEntity`, `.factory`, `.reindexDerivedRelations`, `NotesRepository.kt`, `RoomSyncStore`, `NotesAppViewModel`, `InMemorySyncServer`, `SyncEngine`, `NotebookEntity`, `NoteEditorScreen.kt`, `.runSync`, `ReminderEntity`, `ReminderPickerAndSyncTest.kt`, `NoteEntity`, `DesktopAppController.kt`, `PreferencesRepository`, `FlowsE2ETest.kt`, `Milestone1SyncAndMigrationTest.kt`, `TrashScreen`?**
  _High betweenness centrality (0.125) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `DesktopSqliteStore` (e.g. with `11. CHANGELOG` and `4. FEATURES AND STATUS`) actually correct?**
  _`DesktopSqliteStore` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `HEADING`, `BOLD`, `ITALIC` to the rest of the system?**
  _76 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `NotesDao` be split into smaller, more focused modules?**
  _Cohesion score 0.0784313725490196 - nodes in this community are weakly interconnected._
- **Why does `11. CHANGELOG` connect `DesktopMainScreen` to `UI Primitives & Status Badges`, `TaskLinksColumn`, `ReminderReceivers.kt`, `SupabaseRealtimeListener`, `SupabaseHttpSyncBackend`, `RoomSyncStore`, `NotesAppViewModel`, `DesktopSqliteStore`, `SyncEngine`, `Main.kt`, `DesktopAppController`, `ReminderPickerAndSyncTest.kt`, `DesktopSyncAndDbTest`, `DesktopAppController.kt`, `DesktopSessionStore`, `DesktopTaskImageRow`, `TaskAttachmentParser`, `PreferencesRepository`, `DesktopReminderScheduler`, `ChecklistEditorLogic`, `FlowsE2ETest.kt`, `ThemeTokens.kt`, `DesktopDaemon`, `HANDOFF.md — Folio Notes (Android-native UpNote Clone)`, `CinnamonNotificationDispatcher`, `DesktopImageProcessor.kt`, `MarkdownVisualTransformation.kt`, `DesktopTaskLinksColumn`, `ImageProcessor`, `.computeLargeImageSizeDp`?**
  _High betweenness centrality (0.103) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `NotesAppViewModel` (e.g. with `4. FEATURES AND STATUS` and `5. SETTINGS AND DEFAULTS`) actually correct?**
  _`NotesAppViewModel` has 3 INFERRED edges - model-reasoned connections that need verification._
- **Should `SettingsScreens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.11673469387755102 - nodes in this community are weakly interconnected._