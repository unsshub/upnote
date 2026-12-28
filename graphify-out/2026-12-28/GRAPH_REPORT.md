# Graph Report - upnote  (2026-12-28)

## Corpus Check
- 75 files · ~68,500 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 15 file(s) not represented in the graph (top: .xml 8, (none) 2, .properties 2)

## Summary
- 1480 nodes · 4373 edges · 83 communities (32 shown, 51 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 291 edges (avg confidence: 0.88)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3400ae3c`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- NotesDao
- .parseAndValidateFuture
- PreferencesRepository.kt
- UI Primitives & Status Badges
- DesktopSqliteStore
- NotebookEntity
- Architecture & Replica Specs
- ReminderReceivers.kt
- DesktopAppController.kt
- SupabaseHttpSyncBackend
- WebSocketListener
- Editor Formatting Actions
- DrawerContent.kt
- TrashScreen
- SyncStore
- InMemorySyncStore
- SyncNotebookRecord
- NotebooksGridScreen.kt
- 10. REGRESSION CHECKLIST
- InMemorySyncServer
- NotebookThumbnail.kt
- Default Heading Preferences
- CoverStoragePaths
- SyncEngine
- DesktopIpcServer
- SyncTagRecord
- Milestone1SyncAndMigrationTest.kt
- DesktopMainScreen.kt
- Drawer Component Spec
- NoteCard Component Spec
- NoteEditorScreen.kt
- DesktopSqliteStore
- ServerClockSync
- DesktopAppController
- AndroidSyncCoordinator
- ReminderPickerAndSyncTest.kt
- SyncStore
- NoteEntity
- SupabaseSession
- HANDOFF.md — Folio Notes (Android-native UpNote Clone)
- DesktopReminderScheduler
- NoteFilterScope
- NotesRepository
- NotesAppViewModel
- PreferencesRepository
- DesktopScope
- MarkdownVisualTransformation.kt
- .runSync
- DesktopMarkdownUtils
- Theme.kt
- DesktopDaemon
- FontFamilyChoice
- CinnamonNotificationDispatcher
- UserPreferences
- CompletedTodoStyle
- ThemeMode
- DesktopSortMode
- PushStatus
- CreateOrEditNotebookDialog
- WindowFocusListener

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
- `3. FILE MAP` --references--> `NotesApplication`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/NotesApplication.kt
- `7. INVARIANTS` --references--> `NotesApplication`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/NotesApplication.kt
- `11. CHANGELOG` --references--> `NoteEditorScreen()`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/ui/screens/NoteEditorScreen.kt
- `11. CHANGELOG` --references--> `DesktopReminderScheduler`  [INFERRED]
  HANDOFF.md → desktop/src/main/kotlin/com/personal/notes/desktop/daemon/DesktopReminderScheduler.kt
- `4. FEATURES AND STATUS` --references--> `DesktopReminderScheduler`  [INFERRED]
  HANDOFF.md → desktop/src/main/kotlin/com/personal/notes/desktop/daemon/DesktopReminderScheduler.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Critical E2E Defects Found & Fixed** — replica_bugs_bug_001, replica_bugs_bug_002, replica_bugs_bug_003 [EXTRACTED 1.00]
- **Note Organization & Backlink Data Model** — replica_recon_note_entity, replica_recon_notebook_entity, replica_recon_tag_entity, replica_recon_notelink_entity [EXTRACTED 1.00]
- **Offline-First Cloud Sync Pipeline** — replica_architecture_room_database, replica_architecture_syncworker, replica_architecture_supabase_postgres, replica_architecture_conflict_copy_resolution [EXTRACTED 1.00]

## Communities (83 total, 51 thin omitted)

### Community 2 - ".parseAndValidateFuture"
Cohesion: 0.33
Nodes (5): NoteRemindersPanel(), ReminderScheduleParser, ReminderScheduleParseResult, Invalid, Valid

### Community 3 - "PreferencesRepository.kt"
Cohesion: 0.12
Nodes (7): SortDirection, ASC, DESC, SortField, CREATED_AT, TITLE, UPDATED_AT

### Community 4 - "UI Primitives & Status Badges"
Cohesion: 0.07
Nodes (6): AccentColorSwatchPicker(), EditorFormattingToolbar(), EmptyStateView(), NoteCardItem(), SyncStatusBadge(), SearchScreen()

### Community 6 - "NotebookEntity"
Cohesion: 0.05
Nodes (34): BackupManager, BackupNote, BackupNotebook, BackupNoteNotebook, BackupReminder, BackupTag, FolioBackupBundle, RestoreSummary (+26 more)

### Community 7 - "Architecture & Replica Specs"
Cohesion: 0.08
Nodes (25): Android Native Stack (Kotlin / Jetpack Compose), Phased Build Order (Vertical Slice to Could-Haves), Database Integrity Constraints, LocalBackupExport (SAF Markdown Export), Local Room Database (SQLite + FTS5), Supabase Postgres Cloud Database & Auth, SyncWorker (WorkManager Delta Sync), BUG-001: WorkManager IllegalStateException in Application.onCreate (+17 more)

### Community 8 - "ReminderReceivers.kt"
Cohesion: 0.07
Nodes (5): ReminderAlarmScheduler, ReminderAlarmReceiver, ReminderBootReceiver, SyncWorker, MainActivity

### Community 13 - "Editor Formatting Actions"
Cohesion: 0.13
Nodes (14): FormatAction, BOLD, BULLET, CHECKLIST, CODE, DIVIDER, HEADING, HIGHLIGHT (+6 more)

### Community 15 - "DrawerContent.kt"
Cohesion: 0.14
Nodes (3): DrawerContent(), DrawerRowItem(), DrawerSectionHeader()

### Community 21 - "10. REGRESSION CHECKLIST"
Cohesion: 0.19
Nodes (4): DesktopNotebookTreeNode, DesktopReminderDaemonTest, DesktopSyncAndDbTest, 10. REGRESSION CHECKLIST

### Community 22 - "InMemorySyncServer"
Cohesion: 0.32
Nodes (4): InMemorySyncServer, ChangeEntry, PushResult, SyncRemoteBackend

### Community 23 - "NotebookThumbnail.kt"
Cohesion: 0.08
Nodes (6): copyCoverImageToAppStorage(), NotebookCoverThumbnail(), CreateOrEditNotebookDialog(), TagManagementSheet(), DesktopNotebookCoverThumbnail(), NotebookCoverDefaults

### Community 24 - "Default Heading Preferences"
Cohesion: 0.29
Nodes (5): DefaultHeadingStyle, H1, H2, H3, NORMAL

### Community 27 - "SyncEngine"
Cohesion: 0.33
Nodes (3): SyncEngine, PullStats, PushStats

### Community 29 - "SyncTagRecord"
Cohesion: 0.17
Nodes (3): PullChangesPage, SyncNoteNotebookLink, SyncTagRecord

### Community 32 - "DesktopMainScreen.kt"
Cohesion: 0.14
Nodes (18): DesktopUiState, appendSnippet(), AuthDialog(), DesktopMainScreen(), DesktopNotebooksGridPane(), EditorPane(), EditReminderDialog(), formatEpoch() (+10 more)

### Community 39 - "NoteEditorScreen.kt"
Cohesion: 0.07
Nodes (6): HighlightSwatch, BLUE, GREEN, PINK, YELLOW, InfoRow()

### Community 42 - "DesktopAppController"
Cohesion: 0.12
Nodes (3): DesktopAppController, main(), object@L74

### Community 55 - "SupabaseSession"
Cohesion: 0.10
Nodes (4): DesktopConfigState, DesktopSessionStore, SupabaseEndpointConfig, SupabaseSession

### Community 56 - "HANDOFF.md — Folio Notes (Android-native UpNote Clone)"
Cohesion: 0.22
Nodes (8): 0. RULES FOR FUTURE WORK, 12. SUGGESTED SKILLS, 13. NEXT SESSION FOCUS, 1. PURPOSE, 2. STACK AND SETUP, 8. KNOWN BUGS AND LIMITS, 9. DECISIONS AND WHY, HANDOFF.md — Folio Notes (Android-native UpNote Clone)

### Community 58 - "NoteFilterScope"
Cohesion: 0.25
Nodes (8): NoteFilterScope, AllNotes, Notebook, QuickAccess, Tag, ToDo, Uncategorized, Unsynced

### Community 60 - "NotesAppViewModel"
Cohesion: 0.09
Nodes (16): formatShortTimestamp(), MainAppShell(), NotebookPickerSheet(), NoteEditorScreen(), NoteActionsSheet(), NoteListScreen(), SheetActionRow(), AppearanceSettingsScreen() (+8 more)

### Community 61 - "PreferencesRepository"
Cohesion: 0.14
Nodes (6): NoteListLayout, COMPACT, GRID, LIST, PreferencesRepository, Keys

### Community 62 - "DesktopScope"
Cohesion: 0.18
Nodes (10): DesktopScope, AllNotes, Notebook, NotebooksGrid, QuickAccess, Reminders, Tag, Todos (+2 more)

### Community 65 - "DesktopMarkdownUtils"
Cohesion: 0.28
Nodes (3): DesktopChecklistItem, DesktopHeadingItem, DesktopMarkdownUtils

### Community 67 - "Theme.kt"
Cohesion: 0.11
Nodes (10): AccentPreset, NoteExtendedColors, NoteSpacing, parseHexColorOrDefault(), DesktopExtendedColors, FolioDesktopTheme(), parseHexColor(), NoteExtendedColors (+2 more)

### Community 70 - "FontFamilyChoice"
Cohesion: 0.40
Nodes (4): FontFamilyChoice, MONO, SANS, SERIF

### Community 71 - "CinnamonNotificationDispatcher"
Cohesion: 0.32
Nodes (3): CinnamonNotificationDispatcher, DesktopNotificationPayload, NotificationDispatcher

### Community 72 - "UserPreferences"
Cohesion: 0.33
Nodes (4): UserPreferences, FolioNotesTheme(), noteTypography(), toComposeFontFamily()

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
- **76 isolated node(s):** `Notebook`, `Tag`, `Tag`, `AllNotes`, `QuickAccess` (+71 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 284 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **51 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `NotesRepository` connect `NotesRepository` to `NotesDao`, `SettingsScreens.kt`, `NotebookEntity`, `DesktopAppController.kt`, `NotesAppViewModel.kt`, `MainAppShell.kt`, `TrashScreen`, `SyncStore`, `InMemorySyncServer`, `SyncEngine`, `Milestone1SyncAndMigrationTest.kt`, `FlowsE2ETest.kt`, `NoteEditorScreen.kt`, `AndroidSyncCoordinator`, `.renameTag`, `ReminderPickerAndSyncTest.kt`, `NoteEntity`, `NotesAppViewModel`, `PreferencesRepository`, `.runSync`, `.searchNotes`?**
  _High betweenness centrality (0.124) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `DesktopSqliteStore` (e.g. with `11. CHANGELOG` and `4. FEATURES AND STATUS`) actually correct?**
  _`DesktopSqliteStore` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Notebook`, `Tag`, `Tag` to the rest of the system?**
  _76 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `NotesDao` be split into smaller, more focused modules?**
  _Cohesion score 0.07127882599580712 - nodes in this community are weakly interconnected._
- **Why does `DesktopSqliteStore` connect `DesktopSqliteStore` to `DesktopSqliteStore`, `DesktopAppController.kt`, `SyncStore`, `SyncNotebookRecord`, `10. REGRESSION CHECKLIST`, `CoverStoragePaths`, `DesktopReminderDaemonTest.kt`, `SyncTagRecord`, `DesktopMainScreen.kt`, `DesktopAppController`, `DesktopReminderScheduler`, `NotesAppViewModel`, `DesktopDaemon`, `DesktopSqliteStore.kt`?**
  _High betweenness centrality (0.097) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `NotesAppViewModel` (e.g. with `4. FEATURES AND STATUS` and `5. SETTINGS AND DEFAULTS`) actually correct?**
  _`NotesAppViewModel` has 3 INFERRED edges - model-reasoned connections that need verification._
- **Should `SettingsScreens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.07837301587301587 - nodes in this community are weakly interconnected._