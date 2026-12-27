# Graph Report - upnote  (2026-12-27)

## Corpus Check
- 64 files · ~59,694 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 10 file(s) not represented in the graph (top: .xml 3, (none) 2, .properties 2)

## Summary
- 1289 nodes · 3728 edges · 78 communities (31 shown, 47 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 258 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `b569232c`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- NotesDao
- MarkdownVisualTransformation.kt
- 3. FILE MAP
- NotebookEntity
- Architecture & Replica Specs
- ReminderReceivers.kt
- Milestone1SyncAndMigrationTest.kt
- SupabaseHttpSyncBackend
- SyncNoteRecord
- NotesAppViewModel.kt
- Editor Formatting Actions
- MainAppShell
- DrawerContent.kt
- .createNote
- RoomSyncStore
- MarkdownParser
- SyncNotebookRecord
- PushResult
- Note Filter Scopes
- HANDOFF.md — Folio Notes (Android-native UpNote Clone)
- NotebookThumbnail.kt
- Default Heading Preferences
- InMemorySyncStore
- SyncEngine
- App Theme Mode Selection
- SyncTagRecord
- .factory
- DesktopMainScreen
- DesktopSessionStore.kt
- Drawer Component Spec
- NoteCard Component Spec
- NoteEditorScreen.kt
- SyncReminderRecord
- NoteListScreen
- DesktopAppController
- DesktopTheme.kt
- NotesAppViewModel
- SyncStore
- ThemeTokens.kt
- DesktopSessionStore
- BackupManager.kt
- ReminderEntity
- SupabaseSession
- SettingsHomeScreen
- PreferencesRepository
- CoverStoragePaths
- SearchScreen
- .runSync
- DesktopAppController.kt
- Theme.kt
- EditorSettingsScreen
- FontFamilyChoice
- NoteListLayout
- HighlightSwatch
- DesktopSyncAndDbTest
- PushStatus
- FlowsE2ETest.kt

## God Nodes (most connected - your core abstractions)
1. `NotesDao` - 93 edges
2. `DesktopSqliteStore` - 88 edges
3. `NotesAppViewModel` - 87 edges
4. `NotesRepository` - 82 edges
5. `NoteEntity` - 61 edges
6. `DesktopAppController` - 44 edges
7. `RoomSyncStore` - 40 edges
8. `SyncNotebookRecord` - 40 edges
9. `SyncNoteRecord` - 39 edges
10. `PreferencesRepository` - 38 edges

## Surprising Connections (you probably didn't know these)
- `3. FILE MAP` --references--> `NotesApplication`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/NotesApplication.kt
- `7. INVARIANTS` --references--> `NotesApplication`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/NotesApplication.kt
- `3. FILE MAP` --references--> `copyCoverImageToAppStorage()`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/ui/components/NotebookThumbnail.kt
- `3. FILE MAP` --references--> `NotebookCoverThumbnail()`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/ui/components/NotebookThumbnail.kt
- `11. CHANGELOG` --references--> `DesktopAppController`  [INFERRED]
  HANDOFF.md → desktop/src/main/kotlin/com/personal/notes/desktop/DesktopAppController.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Critical E2E Defects Found & Fixed** — replica_bugs_bug_001, replica_bugs_bug_002, replica_bugs_bug_003 [EXTRACTED 1.00]
- **Note Organization & Backlink Data Model** — replica_recon_note_entity, replica_recon_notebook_entity, replica_recon_tag_entity, replica_recon_notelink_entity [EXTRACTED 1.00]
- **Offline-First Cloud Sync Pipeline** — replica_architecture_room_database, replica_architecture_syncworker, replica_architecture_supabase_postgres, replica_architecture_conflict_copy_resolution [EXTRACTED 1.00]

## Communities (78 total, 47 thin omitted)

### Community 2 - "MarkdownVisualTransformation.kt"
Cohesion: 0.12
Nodes (5): CompletedTodoStyle, DIMMED, NORMAL, STRIKETHROUGH, MarkdownVisualTransformation

### Community 5 - "3. FILE MAP"
Cohesion: 0.20
Nodes (11): CloudSyncGateway, LocalStubSyncGateway, AccentColorSwatchPicker(), EditorFormattingToolbar(), EmptyStateView(), formatShortTimestamp(), NoteCardItem(), SyncStatusBadge() (+3 more)

### Community 6 - "NotebookEntity"
Cohesion: 0.12
Nodes (18): Converters, NotesDatabase, AttachmentEntity, HeadingTocItem, NotebookEntity, NotebookTreeNode, NoteEntity, NoteFtsEntity (+10 more)

### Community 7 - "Architecture & Replica Specs"
Cohesion: 0.08
Nodes (25): Android Native Stack (Kotlin / Jetpack Compose), Phased Build Order (Vertical Slice to Could-Haves), Database Integrity Constraints, LocalBackupExport (SAF Markdown Export), Local Room Database (SQLite + FTS5), Supabase Postgres Cloud Database & Auth, SyncWorker (WorkManager Delta Sync), BUG-001: WorkManager IllegalStateException in Application.onCreate (+17 more)

### Community 8 - "ReminderReceivers.kt"
Cohesion: 0.06
Nodes (6): ReminderAlarmScheduler, ReminderAlarmReceiver, ReminderBootReceiver, SyncWorker, MainActivity, NotesApplication

### Community 12 - "NotesAppViewModel.kt"
Cohesion: 0.12
Nodes (7): SortDirection, ASC, DESC, SortField, CREATED_AT, TITLE, UPDATED_AT

### Community 13 - "Editor Formatting Actions"
Cohesion: 0.13
Nodes (14): FormatAction, BOLD, BULLET, CHECKLIST, CODE, DIVIDER, HEADING, HIGHLIGHT (+6 more)

### Community 14 - "MainAppShell"
Cohesion: 0.11
Nodes (6): AuthScreen(), MainAppShell(), Routes, CreateOrEditNotebookDialog(), TagManagementSheet(), NotebooksGridScreen()

### Community 15 - "DrawerContent.kt"
Cohesion: 0.15
Nodes (3): DrawerContent(), DrawerRowItem(), DrawerSectionHeader()

### Community 18 - "MarkdownParser"
Cohesion: 0.13
Nodes (6): BackupManager, MarkdownParser, ChecklistItem, MarkdownParserTest, 4. FEATURES AND STATUS, 7. INVARIANTS

### Community 20 - "PushResult"
Cohesion: 0.32
Nodes (4): InMemorySyncServer, ChangeEntry, PushResult, SyncRemoteBackend

### Community 21 - "Note Filter Scopes"
Cohesion: 0.22
Nodes (8): NoteFilterScope, AllNotes, Notebook, QuickAccess, Tag, ToDo, Uncategorized, Unsynced

### Community 22 - "HANDOFF.md — Folio Notes (Android-native UpNote Clone)"
Cohesion: 0.20
Nodes (8): 0. RULES FOR FUTURE WORK, 11. CHANGELOG, 12. SUGGESTED SKILLS, 13. NEXT SESSION FOCUS, 1. PURPOSE, 2. STACK AND SETUP, 9. DECISIONS AND WHY, HANDOFF.md — Folio Notes (Android-native UpNote Clone)

### Community 23 - "NotebookThumbnail.kt"
Cohesion: 0.09
Nodes (5): copyCoverImageToAppStorage(), NotebookCoverThumbnail(), DesktopNotebooksGridPane(), DesktopNotebookCoverThumbnail(), NotebookCoverDefaults

### Community 24 - "Default Heading Preferences"
Cohesion: 0.29
Nodes (5): DefaultHeadingStyle, H1, H2, H3, NORMAL

### Community 27 - "SyncEngine"
Cohesion: 0.38
Nodes (3): SyncEngine, PullStats, PushStats

### Community 28 - "App Theme Mode Selection"
Cohesion: 0.40
Nodes (4): ThemeMode, DARK, LIGHT, SYSTEM

### Community 29 - "SyncTagRecord"
Cohesion: 0.13
Nodes (3): PullChangesPage, SyncNoteNotebookLink, SyncTagRecord

### Community 32 - "DesktopMainScreen"
Cohesion: 0.14
Nodes (18): main(), appendSnippet(), AuthDialog(), CreateOrEditNotebookDialog(), DesktopMainScreen(), EditorPane(), formatEpoch(), MiddleListPane() (+10 more)

### Community 41 - "NoteListScreen"
Cohesion: 0.26
Nodes (3): NoteActionsSheet(), NoteListScreen(), SheetActionRow()

### Community 43 - "DesktopTheme.kt"
Cohesion: 0.23
Nodes (3): DesktopExtendedColors, FolioDesktopTheme(), parseHexColor()

### Community 44 - "NotesAppViewModel"
Cohesion: 0.10
Nodes (5): NotesRepository, NotebookPickerSheet(), NoteEditorScreen(), NotesAppViewModel, 5. SETTINGS AND DEFAULTS

### Community 53 - "ThemeTokens.kt"
Cohesion: 0.25
Nodes (3): NoteExtendedColors, NoteSpacing, noteTypography()

### Community 56 - "BackupManager.kt"
Cohesion: 0.42
Nodes (6): BackupNote, BackupNotebook, BackupNoteNotebook, BackupReminder, BackupTag, FolioBackupBundle

### Community 60 - "SettingsHomeScreen"
Cohesion: 0.24
Nodes (3): AppearanceSettingsScreen(), SettingsHomeScreen(), SettingsNavRow()

### Community 65 - "DesktopAppController.kt"
Cohesion: 0.07
Nodes (20): DesktopChecklistItem, DesktopHeadingItem, DesktopMarkdownUtils, DesktopNotebookTreeNode, DesktopScope, AllNotes, Notebook, NotebooksGrid (+12 more)

### Community 67 - "Theme.kt"
Cohesion: 0.24
Nodes (8): UserPreferences, AccentPreset, FolioNotesTheme(), NoteExtendedColors, NoteSpacing, noteTypography(), parseHexColorOrDefault(), toComposeFontFamily()

### Community 70 - "FontFamilyChoice"
Cohesion: 0.40
Nodes (4): FontFamilyChoice, MONO, SANS, SERIF

### Community 71 - "NoteListLayout"
Cohesion: 0.50
Nodes (4): NoteListLayout, COMPACT, GRID, LIST

### Community 72 - "HighlightSwatch"
Cohesion: 0.40
Nodes (5): HighlightSwatch, BLUE, GREEN, PINK, YELLOW

### Community 74 - "PushStatus"
Cohesion: 0.40
Nodes (5): PushStatus, ALREADY_APPLIED, APPLIED, CONFLICT, MERGED_CANONICAL

## Knowledge Gaps
- **76 isolated node(s):** `AllNotes`, `QuickAccess`, `Todos`, `Unsynced`, `Reminders` (+71 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 272 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **47 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `NotesRepository` connect `NotesAppViewModel` to `NotesDao`, `SettingsScreens.kt`, `3. FILE MAP`, `NotebookEntity`, `ReminderReceivers.kt`, `Milestone1SyncAndMigrationTest.kt`, `NotesAppViewModel.kt`, `MainAppShell`, `.createNote`, `RoomSyncStore`, `MarkdownParser`, `PushResult`, `SyncEngine`, `NoteEditorScreen.kt`, `NoteListScreen`, `MainAppShell.kt`, `BackupManager.kt`, `ReminderEntity`, `.renameTag`, `SupabaseSession`, `PreferencesRepository`, `.runSync`, `FlowsE2ETest.kt`?**
  _High betweenness centrality (0.131) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `DesktopSqliteStore` (e.g. with `11. CHANGELOG` and `4. FEATURES AND STATUS`) actually correct?**
  _`DesktopSqliteStore` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `AllNotes`, `QuickAccess`, `Todos` to the rest of the system?**
  _76 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `NotesDao` be split into smaller, more focused modules?**
  _Cohesion score 0.06438631790744467 - nodes in this community are weakly interconnected._
- **Why does `NotesAppViewModel` connect `NotesAppViewModel` to `NotesDao`, `SettingsScreens.kt`, `MarkdownVisualTransformation.kt`, `3. FILE MAP`, `NotebookEntity`, `NotesAppViewModel.kt`, `MainAppShell`, `DrawerContent.kt`, `.createNote`, `MarkdownParser`, `Note Filter Scopes`, `Default Heading Preferences`, `App Theme Mode Selection`, `.factory`, `NoteEditorScreen.kt`, `NoteListScreen`, `MainAppShell.kt`, `.renameTag`, `SupabaseSession`, `SettingsHomeScreen`, `SearchScreen`, `.runSync`, `Theme.kt`, `EditorSettingsScreen`, `FontFamilyChoice`?**
  _High betweenness centrality (0.091) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `NotesAppViewModel` (e.g. with `4. FEATURES AND STATUS` and `5. SETTINGS AND DEFAULTS`) actually correct?**
  _`NotesAppViewModel` has 3 INFERRED edges - model-reasoned connections that need verification._
- **Should `SettingsScreens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.08196721311475409 - nodes in this community are weakly interconnected._