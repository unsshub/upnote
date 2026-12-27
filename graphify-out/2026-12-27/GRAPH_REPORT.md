# Graph Report - upnote  (2026-12-26)

## Corpus Check
- 40 files · ~28,767 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 10 file(s) not represented in the graph (top: .xml 3, (none) 2, .properties 2)

## Summary
- 687 nodes · 1834 edges · 38 communities (18 shown, 20 thin omitted)
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 28 edges (avg confidence: 0.88)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `427061cd`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Room DAO & Persistence
- Theme & Markdown Visuals
- Database Schema & Entities
- NoteCardItem
- Markdown Parser & Utilities
- Architecture & Replica Specs
- WorkManager Sync & App Bootstrap
- UserPreferences
- NoteListLayout
- MainAppShell
- Editor Formatting Actions
- Settings, Auth & Backup Export
- Navigation Routes & Drawer Host
- AuthScreen
- SearchScreen
- Preferences Repository Mutations
- Note Sorting Controls
- Note Filter Scopes
- MainActivity Entry Point
- NotebookThumbnail.kt
- Default Heading Preferences
- Trash Management & Recovery
- MarkdownVisualTransformation.kt
- NotesAppViewModel
- App Theme Mode Selection
- Text Highlight Swatches
- ViewModel Factory Wiring
- Drawer Component Spec
- NoteCard Component Spec

## God Nodes (most connected - your core abstractions)
1. `NotesAppViewModel` - 82 edges
2. `NotesRepository` - 59 edges
3. `NoteEntity` - 54 edges
4. `NotesDao` - 53 edges
5. `NotebookEntity` - 28 edges
6. `NoteEditorScreen()` - 28 edges
7. `MainAppShell()` - 26 edges
8. `PreferencesRepository` - 24 edges
9. `NoteListScreen()` - 24 edges
10. `MarkdownParser` - 22 edges

## Surprising Connections (you probably didn't know these)
- `MainAppShell()` --calls--> `DrawerContent()`  [INFERRED]
  app/src/main/java/com/personal/notes/ui/screens/MainAppShell.kt → app/src/main/java/com/personal/notes/ui/screens/DrawerContent.kt
- `MainAppShell()` --calls--> `AuthScreen()`  [INFERRED]
  app/src/main/java/com/personal/notes/ui/screens/MainAppShell.kt → app/src/main/java/com/personal/notes/ui/screens/AuthScreen.kt
- `MainAppShell()` --calls--> `CreateOrEditNotebookDialog()`  [INFERRED]
  app/src/main/java/com/personal/notes/ui/screens/MainAppShell.kt → app/src/main/java/com/personal/notes/ui/screens/NotebookAndTagDialogs.kt
- `MainAppShell()` --calls--> `TagManagementSheet()`  [INFERRED]
  app/src/main/java/com/personal/notes/ui/screens/MainAppShell.kt → app/src/main/java/com/personal/notes/ui/screens/NotebookAndTagDialogs.kt
- `MainAppShell()` --calls--> `NoteEditorScreen()`  [INFERRED]
  app/src/main/java/com/personal/notes/ui/screens/MainAppShell.kt → app/src/main/java/com/personal/notes/ui/screens/NoteEditorScreen.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Critical E2E Defects Found & Fixed** — replica_bugs_bug_001, replica_bugs_bug_002, replica_bugs_bug_003 [EXTRACTED 1.00]
- **Note Organization & Backlink Data Model** — replica_recon_note_entity, replica_recon_notebook_entity, replica_recon_tag_entity, replica_recon_notelink_entity [EXTRACTED 1.00]
- **Offline-First Cloud Sync Pipeline** — replica_architecture_room_database, replica_architecture_syncworker, replica_architecture_supabase_postgres, replica_architecture_conflict_copy_resolution [EXTRACTED 1.00]

## Communities (38 total, 20 thin omitted)

### Community 0 - "Room DAO & Persistence"
Cohesion: 0.06
Nodes (6): NotesDao, NoteEntity, NotesRepository, SyncResult, NotebookPickerSheet(), FlowsE2ETest

### Community 2 - "Theme & Markdown Visuals"
Cohesion: 0.13
Nodes (7): AccentPreset, NoteExtendedColors, NoteSpacing, parseHexColorOrDefault(), NoteExtendedColors, NoteSpacing, noteTypography()

### Community 3 - "Database Schema & Entities"
Cohesion: 0.06
Nodes (18): Converters, NotesDatabase, HeadingTocItem, NotebookEntity, NotebookTreeNode, NoteFtsEntity, NoteLinkCrossRef, NoteNotebookCrossRef (+10 more)

### Community 5 - "NoteCardItem"
Cohesion: 0.29
Nodes (6): AccentColorSwatchPicker(), EditorFormattingToolbar(), EmptyStateView(), formatShortTimestamp(), NoteCardItem(), SyncStatusBadge()

### Community 6 - "Markdown Parser & Utilities"
Cohesion: 0.09
Nodes (8): MarkdownParser, ChecklistItem, InfoRow(), NoteEditorScreen(), NoteActionsSheet(), NoteListScreen(), SheetActionRow(), MarkdownParserTest

### Community 7 - "Architecture & Replica Specs"
Cohesion: 0.08
Nodes (25): Android Native Stack (Kotlin / Jetpack Compose), Phased Build Order (Vertical Slice to Could-Haves), Database Integrity Constraints, LocalBackupExport (SAF Markdown Export), Local Room Database (SQLite + FTS5), Supabase Postgres Cloud Database & Auth, SyncWorker (WorkManager Delta Sync), BUG-001: WorkManager IllegalStateException in Application.onCreate (+17 more)

### Community 9 - "UserPreferences"
Cohesion: 0.33
Nodes (4): UserPreferences, FolioNotesTheme(), noteTypography(), toComposeFontFamily()

### Community 10 - "NoteListLayout"
Cohesion: 0.40
Nodes (4): NoteListLayout, COMPACT, GRID, LIST

### Community 13 - "Editor Formatting Actions"
Cohesion: 0.14
Nodes (14): FormatAction, BOLD, BULLET, CHECKLIST, CODE, DIVIDER, HEADING, HIGHLIGHT (+6 more)

### Community 14 - "Settings, Auth & Backup Export"
Cohesion: 0.20
Nodes (3): AppearanceSettingsScreen(), SettingsHomeScreen(), SettingsNavRow()

### Community 19 - "Preferences Repository Mutations"
Cohesion: 0.16
Nodes (6): FontFamilyChoice, MONO, SANS, SERIF, PreferencesRepository, Keys

### Community 20 - "Note Sorting Controls"
Cohesion: 0.24
Nodes (7): SortDirection, ASC, DESC, SortField, CREATED_AT, TITLE, UPDATED_AT

### Community 21 - "Note Filter Scopes"
Cohesion: 0.22
Nodes (8): NoteFilterScope, AllNotes, Notebook, QuickAccess, Tag, ToDo, Uncategorized, Unsynced

### Community 23 - "NotebookThumbnail.kt"
Cohesion: 0.08
Nodes (7): copyCoverImageToAppStorage(), NotebookCoverThumbnail(), DrawerContent(), DrawerRowItem(), DrawerSectionHeader(), CreateOrEditNotebookDialog(), TagManagementSheet()

### Community 24 - "Default Heading Preferences"
Cohesion: 0.33
Nodes (5): DefaultHeadingStyle, H1, H2, H3, NORMAL

### Community 26 - "MarkdownVisualTransformation.kt"
Cohesion: 0.14
Nodes (5): CompletedTodoStyle, DIMMED, NORMAL, STRIKETHROUGH, MarkdownVisualTransformation

### Community 28 - "App Theme Mode Selection"
Cohesion: 0.40
Nodes (4): ThemeMode, DARK, LIGHT, SYSTEM

### Community 29 - "Text Highlight Swatches"
Cohesion: 0.40
Nodes (5): HighlightSwatch, BLUE, GREEN, PINK, YELLOW

## Knowledge Gaps
- **61 isolated node(s):** `SYNCED`, `PENDING`, `CONFLICT`, `SYSTEM`, `LIGHT` (+56 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 214 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **20 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `NotesRepository` connect `Room DAO & Persistence` to `NoteEditorScreen.kt`, `Database Schema & Entities`, `Markdown Parser & Utilities`, `WorkManager Sync & App Bootstrap`, `MainAppShell`, `Reactive State & List Layouts`, `Settings, Auth & Backup Export`, `Navigation Routes & Drawer Host`, `Preferences Repository Mutations`, `NotesAppViewModel`, `ViewModel Factory Wiring`?**
  _High betweenness centrality (0.181) - this node is a cross-community bridge._
- **What connects `SYNCED`, `PENDING`, `CONFLICT` to the rest of the system?**
  _61 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Room DAO & Persistence` be split into smaller, more focused modules?**
  _Cohesion score 0.05793408086986069 - nodes in this community are weakly interconnected._
- **Why does `NotesAppViewModel` connect `NotesAppViewModel` to `Room DAO & Persistence`, `NoteEditorScreen.kt`, `Database Schema & Entities`, `Markdown Parser & Utilities`, `UserPreferences`, `MainAppShell`, `Reactive State & List Layouts`, `Settings, Auth & Backup Export`, `Navigation Routes & Drawer Host`, `AuthScreen`, `SearchScreen`, `Note Sorting Controls`, `Note Filter Scopes`, `MainActivity Entry Point`, `NotebookThumbnail.kt`, `Trash Management & Recovery`, `App Theme Mode Selection`, `ViewModel Factory Wiring`?**
  _High betweenness centrality (0.168) - this node is a cross-community bridge._
- **Should `NoteEditorScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.05271439811172305 - nodes in this community are weakly interconnected._
- **Why does `NoteEntity` connect `Room DAO & Persistence` to `NoteEditorScreen.kt`, `Database Schema & Entities`, `UI Primitives & Status Badges`, `NoteCardItem`, `Markdown Parser & Utilities`, `Reactive State & List Layouts`, `Note Sorting Controls`, `NotesAppViewModel`?**
  _High betweenness centrality (0.104) - this node is a cross-community bridge._
- **Should `Theme & Markdown Visuals` be split into smaller, more focused modules?**
  _Cohesion score 0.13405797101449277 - nodes in this community are weakly interconnected._