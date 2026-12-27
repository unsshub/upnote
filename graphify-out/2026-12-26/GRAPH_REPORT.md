# Graph Report - upnote  (2026-12-26)

## Corpus Check
- Corpus is ~27,603 words - fits in a single context window. You may not need a graph.

## Summary
- 654 nodes · 1728 edges · 39 communities (19 shown, 20 thin omitted)
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 27 edges (avg confidence: 0.88)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- Room DAO & Persistence
- Theme & Markdown Visuals
- Database Schema & Entities
- UI Primitives & Status Badges
- Markdown Parser & Utilities
- Architecture & Replica Specs
- WorkManager Sync & App Bootstrap
- App Shell & ViewModel Actions
- Reactive State & List Layouts
- Editor Formatting Actions
- Settings, Auth & Backup Export
- Navigation Routes & Drawer Host
- Note List & Batch Operations
- Preferences Repository Mutations
- Note Sorting Controls
- Note Filter Scopes
- MainActivity Entry Point
- Drawer Items & Tree Toggle
- Default Heading Preferences
- Trash Management & Recovery
- Completed Todo Display Style
- Editor Font Family Selection
- App Theme Mode Selection
- Text Highlight Swatches
- ViewModel Factory Wiring
- Appearance Settings Controls
- Drawer Component Spec
- NoteCard Component Spec

## God Nodes (most connected - your core abstractions)
1. `NotesAppViewModel` - 80 edges
2. `NotesRepository` - 59 edges
3. `NoteEntity` - 54 edges
4. `NotesDao` - 53 edges
5. `NoteEditorScreen()` - 28 edges
6. `NotebookEntity` - 27 edges
7. `MainAppShell()` - 25 edges
8. `PreferencesRepository` - 24 edges
9. `NoteListScreen()` - 24 edges
10. `MarkdownParser` - 22 edges

## Surprising Connections (you probably didn't know these)
- `MainAppShell()` --calls--> `DrawerContent()`  [INFERRED]
  app/src/main/java/com/personal/notes/ui/screens/MainAppShell.kt → app/src/main/java/com/personal/notes/ui/screens/DrawerContent.kt
- `MainAppShell()` --calls--> `CreateOrEditNotebookDialog()`  [INFERRED]
  app/src/main/java/com/personal/notes/ui/screens/MainAppShell.kt → app/src/main/java/com/personal/notes/ui/screens/NotebookAndTagDialogs.kt
- `MainAppShell()` --calls--> `TagManagementSheet()`  [INFERRED]
  app/src/main/java/com/personal/notes/ui/screens/MainAppShell.kt → app/src/main/java/com/personal/notes/ui/screens/NotebookAndTagDialogs.kt
- `MainAppShell()` --calls--> `NoteEditorScreen()`  [INFERRED]
  app/src/main/java/com/personal/notes/ui/screens/MainAppShell.kt → app/src/main/java/com/personal/notes/ui/screens/NoteEditorScreen.kt
- `MainAppShell()` --calls--> `NoteListScreen()`  [INFERRED]
  app/src/main/java/com/personal/notes/ui/screens/MainAppShell.kt → app/src/main/java/com/personal/notes/ui/screens/NoteListScreen.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Offline-First Cloud Sync Pipeline** — replica_architecture_room_database, replica_architecture_syncworker, replica_architecture_supabase_postgres, replica_architecture_conflict_copy_resolution [EXTRACTED 1.00]
- **Note Organization & Backlink Data Model** — replica_recon_note_entity, replica_recon_notebook_entity, replica_recon_tag_entity, replica_recon_notelink_entity [EXTRACTED 1.00]
- **Critical E2E Defects Found & Fixed** — replica_bugs_bug_001, replica_bugs_bug_002, replica_bugs_bug_003 [EXTRACTED 1.00]

## Communities (39 total, 20 thin omitted)

### Community 0 - "Room DAO & Persistence"
Cohesion: 0.05
Nodes (8): NotesDao, NoteEntity, CloudSyncGateway, LocalStubSyncGateway, NotesRepository, SyncResult, NotebookPickerSheet(), FlowsE2ETest

### Community 2 - "Theme & Markdown Visuals"
Cohesion: 0.07
Nodes (11): MarkdownVisualTransformation, AccentPreset, FolioNotesTheme(), NoteExtendedColors, NoteSpacing, noteTypography(), parseHexColorOrDefault(), toComposeFontFamily() (+3 more)

### Community 3 - "Database Schema & Entities"
Cohesion: 0.10
Nodes (18): Converters, NotesDatabase, HeadingTocItem, NotebookEntity, NotebookTreeNode, NoteFtsEntity, NoteLinkCrossRef, NoteNotebookCrossRef (+10 more)

### Community 4 - "UI Primitives & Status Badges"
Cohesion: 0.07
Nodes (4): AccentColorSwatchPicker(), EmptyStateView(), NoteCardItem(), SyncStatusBadge()

### Community 6 - "Markdown Parser & Utilities"
Cohesion: 0.12
Nodes (6): MarkdownParser, ChecklistItem, EditorFormattingToolbar(), InfoRow(), NoteEditorScreen(), MarkdownParserTest

### Community 7 - "Architecture & Replica Specs"
Cohesion: 0.08
Nodes (25): Android Native Stack (Kotlin / Jetpack Compose), Phased Build Order (Vertical Slice to Could-Haves), Database Integrity Constraints, LocalBackupExport (SAF Markdown Export), Local Room Database (SQLite + FTS5), Supabase Postgres Cloud Database & Auth, SyncWorker (WorkManager Delta Sync), BUG-001: WorkManager IllegalStateException in Application.onCreate (+17 more)

### Community 11 - "App Shell & ViewModel Actions"
Cohesion: 0.18
Nodes (4): AuthScreen(), MainAppShell(), SearchScreen(), NotesAppViewModel

### Community 12 - "Reactive State & List Layouts"
Cohesion: 0.14
Nodes (5): NoteListLayout, COMPACT, GRID, LIST, UserPreferences

### Community 13 - "Editor Formatting Actions"
Cohesion: 0.13
Nodes (14): FormatAction, BOLD, BULLET, CHECKLIST, CODE, DIVIDER, HEADING, HIGHLIGHT (+6 more)

### Community 14 - "Settings, Auth & Backup Export"
Cohesion: 0.16
Nodes (4): formatShortTimestamp(), EditorSettingsScreen(), SettingsHomeScreen(), SettingsNavRow()

### Community 17 - "Note List & Batch Operations"
Cohesion: 0.26
Nodes (3): NoteActionsSheet(), NoteListScreen(), SheetActionRow()

### Community 20 - "Note Sorting Controls"
Cohesion: 0.25
Nodes (7): SortDirection, ASC, DESC, SortField, CREATED_AT, TITLE, UPDATED_AT

### Community 21 - "Note Filter Scopes"
Cohesion: 0.25
Nodes (8): NoteFilterScope, AllNotes, Notebook, QuickAccess, Tag, ToDo, Uncategorized, Unsynced

### Community 23 - "Drawer Items & Tree Toggle"
Cohesion: 0.36
Nodes (3): DrawerContent(), DrawerRowItem(), DrawerSectionHeader()

### Community 24 - "Default Heading Preferences"
Cohesion: 0.29
Nodes (5): DefaultHeadingStyle, H1, H2, H3, NORMAL

### Community 26 - "Completed Todo Display Style"
Cohesion: 0.33
Nodes (4): CompletedTodoStyle, DIMMED, NORMAL, STRIKETHROUGH

### Community 27 - "Editor Font Family Selection"
Cohesion: 0.40
Nodes (4): FontFamilyChoice, MONO, SANS, SERIF

### Community 28 - "App Theme Mode Selection"
Cohesion: 0.40
Nodes (4): ThemeMode, DARK, LIGHT, SYSTEM

### Community 29 - "Text Highlight Swatches"
Cohesion: 0.40
Nodes (5): HighlightSwatch, BLUE, GREEN, PINK, YELLOW

## Knowledge Gaps
- **61 isolated node(s):** `SYNCED`, `PENDING`, `CONFLICT`, `SYSTEM`, `LIGHT` (+56 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 202 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **20 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `NotesRepository` connect `Room DAO & Persistence` to `Core Screens & Material UI`, `Database Schema & Entities`, `Note Editor & Settings UI`, `Markdown Parser & Utilities`, `WorkManager Sync & App Bootstrap`, `End-to-End & Parser Tests`, `App Shell & ViewModel Actions`, `Reactive State & List Layouts`, `Settings, Auth & Backup Export`, `Navigation Routes & Drawer Host`, `Notebook & Tag Dialogs`, `Note List & Batch Operations`, `Preferences Repository Mutations`, `Trash Management & Recovery`, `ViewModel Factory Wiring`?**
  _High betweenness centrality (0.191) - this node is a cross-community bridge._
- **What connects `SYNCED`, `PENDING`, `CONFLICT` to the rest of the system?**
  _61 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Room DAO & Persistence` be split into smaller, more focused modules?**
  _Cohesion score 0.054184132898618224 - nodes in this community are weakly interconnected._
- **Why does `NotesAppViewModel` connect `App Shell & ViewModel Actions` to `Room DAO & Persistence`, `Core Screens & Material UI`, `Database Schema & Entities`, `Note Editor & Settings UI`, `Markdown Parser & Utilities`, `Navigation Drawer Layout`, `Reactive State & List Layouts`, `Settings, Auth & Backup Export`, `Navigation Routes & Drawer Host`, `Notebook & Tag Dialogs`, `Note List & Batch Operations`, `Note Sorting Controls`, `Note Filter Scopes`, `MainActivity Entry Point`, `Drawer Items & Tree Toggle`, `Default Heading Preferences`, `Trash Management & Recovery`, `Completed Todo Display Style`, `Editor Font Family Selection`, `App Theme Mode Selection`, `ViewModel Factory Wiring`, `Appearance Settings Controls`?**
  _High betweenness centrality (0.169) - this node is a cross-community bridge._
- **Should `Core Screens & Material UI` be split into smaller, more focused modules?**
  _Cohesion score 0.09929078014184398 - nodes in this community are weakly interconnected._
- **Why does `NoteEntity` connect `Room DAO & Persistence` to `Core Screens & Material UI`, `Database Schema & Entities`, `UI Primitives & Status Badges`, `Note Editor & Settings UI`, `App Shell & ViewModel Actions`, `Reactive State & List Layouts`, `Note List & Batch Operations`, `Note Sorting Controls`?**
  _High betweenness centrality (0.110) - this node is a cross-community bridge._
- **Should `Theme & Markdown Visuals` be split into smaller, more focused modules?**
  _Cohesion score 0.07171717171717172 - nodes in this community are weakly interconnected._