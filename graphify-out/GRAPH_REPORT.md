# Graph Report - upnote  (2026-12-27)

## Corpus Check
- 41 files · ~30,458 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 10 file(s) not represented in the graph (top: .xml 3, (none) 2, .properties 2)

## Summary
- 703 nodes · 1913 edges · 44 communities (20 shown, 24 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 92 edges (avg confidence: 0.93)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `43ca9eb7`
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
- AuthScreen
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
- NoteListScreen
- DrawerContent
- Routes

## God Nodes (most connected - your core abstractions)
1. `NotesAppViewModel` - 85 edges
2. `NotesRepository` - 60 edges
3. `NoteEntity` - 56 edges
4. `NotesDao` - 54 edges
5. `NoteEditorScreen()` - 29 edges
6. `NotebookEntity` - 29 edges
7. `MainAppShell()` - 27 edges
8. `PreferencesRepository` - 24 edges
9. `NoteListScreen()` - 24 edges
10. `TagEntity` - 22 edges

## Surprising Connections (you probably didn't know these)
- `4. FEATURES AND STATUS` --references--> `NoteEditorScreen()`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/ui/screens/NoteEditorScreen.kt
- `3. FILE MAP` --references--> `NotesDao`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/db/NotesDatabase.kt
- `3. FILE MAP` --references--> `NotesDatabase`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/db/NotesDatabase.kt
- `3. FILE MAP` --references--> `NotebookEntity`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/model/Models.kt
- `3. FILE MAP` --references--> `NoteEntity`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/data/model/Models.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Critical E2E Defects Found & Fixed** — replica_bugs_bug_001, replica_bugs_bug_002, replica_bugs_bug_003 [EXTRACTED 1.00]
- **Note Organization & Backlink Data Model** — replica_recon_note_entity, replica_recon_notebook_entity, replica_recon_tag_entity, replica_recon_notelink_entity [EXTRACTED 1.00]
- **Offline-First Cloud Sync Pipeline** — replica_architecture_room_database, replica_architecture_syncworker, replica_architecture_supabase_postgres, replica_architecture_conflict_copy_resolution [EXTRACTED 1.00]

## Communities (44 total, 24 thin omitted)

### Community 0 - "Room DAO & Persistence"
Cohesion: 0.06
Nodes (7): NotesDao, NoteEntity, NotesRepository, SyncResult, NotebookPickerSheet(), 4. FEATURES AND STATUS, 6. DATA FLOW

### Community 2 - "Theme & Markdown Visuals"
Cohesion: 0.13
Nodes (7): AccentPreset, NoteExtendedColors, NoteSpacing, parseHexColorOrDefault(), NoteExtendedColors, NoteSpacing, noteTypography()

### Community 3 - "Database Schema & Entities"
Cohesion: 0.07
Nodes (17): Converters, NotesDatabase, HeadingTocItem, NotebookEntity, NotebookTreeNode, NoteFtsEntity, NoteLinkCrossRef, NoteNotebookCrossRef (+9 more)

### Community 5 - "NoteCardItem"
Cohesion: 0.26
Nodes (8): AccentColorSwatchPicker(), EditorFormattingToolbar(), EmptyStateView(), NoteCardItem(), SyncStatusBadge(), CreateOrEditNotebookDialog(), TagManagementSheet(), 3. FILE MAP

### Community 6 - "Markdown Parser & Utilities"
Cohesion: 0.11
Nodes (6): MarkdownParser, ChecklistItem, InfoRow(), NoteEditorScreen(), MarkdownParserTest, 7. INVARIANTS

### Community 7 - "Architecture & Replica Specs"
Cohesion: 0.08
Nodes (25): Android Native Stack (Kotlin / Jetpack Compose), Phased Build Order (Vertical Slice to Could-Haves), Database Integrity Constraints, LocalBackupExport (SAF Markdown Export), Local Room Database (SQLite + FTS5), Supabase Postgres Cloud Database & Auth, SyncWorker (WorkManager Delta Sync), BUG-001: WorkManager IllegalStateException in Application.onCreate (+17 more)

### Community 9 - "UserPreferences"
Cohesion: 0.33
Nodes (4): UserPreferences, FolioNotesTheme(), noteTypography(), toComposeFontFamily()

### Community 10 - "NoteListLayout"
Cohesion: 0.40
Nodes (4): NoteListLayout, COMPACT, GRID, LIST

### Community 11 - "MainAppShell"
Cohesion: 0.18
Nodes (4): MainAppShell(), NotebooksGridScreen(), SearchScreen(), NotesAppViewModel

### Community 13 - "Editor Formatting Actions"
Cohesion: 0.14
Nodes (14): FormatAction, BOLD, BULLET, CHECKLIST, CODE, DIVIDER, HEADING, HIGHLIGHT (+6 more)

### Community 14 - "Settings, Auth & Backup Export"
Cohesion: 0.18
Nodes (4): formatShortTimestamp(), AppearanceSettingsScreen(), SettingsHomeScreen(), SettingsNavRow()

### Community 19 - "Preferences Repository Mutations"
Cohesion: 0.16
Nodes (6): FontFamilyChoice, MONO, SANS, SERIF, PreferencesRepository, Keys

### Community 20 - "Note Sorting Controls"
Cohesion: 0.24
Nodes (7): SortDirection, ASC, DESC, SortField, CREATED_AT, TITLE, UPDATED_AT

### Community 21 - "Note Filter Scopes"
Cohesion: 0.25
Nodes (8): NoteFilterScope, AllNotes, Notebook, QuickAccess, Tag, ToDo, Uncategorized, Unsynced

### Community 24 - "Default Heading Preferences"
Cohesion: 0.33
Nodes (5): DefaultHeadingStyle, H1, H2, H3, NORMAL

### Community 26 - "MarkdownVisualTransformation.kt"
Cohesion: 0.07
Nodes (18): CompletedTodoStyle, DIMMED, NORMAL, STRIKETHROUGH, CloudSyncGateway, LocalStubSyncGateway, MarkdownVisualTransformation, 0. RULES FOR FUTURE WORK (+10 more)

### Community 28 - "App Theme Mode Selection"
Cohesion: 0.40
Nodes (4): ThemeMode, DARK, LIGHT, SYSTEM

### Community 29 - "Text Highlight Swatches"
Cohesion: 0.40
Nodes (5): HighlightSwatch, BLUE, GREEN, PINK, YELLOW

### Community 41 - "NoteListScreen"
Cohesion: 0.26
Nodes (3): NoteActionsSheet(), NoteListScreen(), SheetActionRow()

### Community 42 - "DrawerContent"
Cohesion: 0.36
Nodes (3): DrawerContent(), DrawerRowItem(), DrawerSectionHeader()

## Knowledge Gaps
- **61 isolated node(s):** `Notebook`, `Tag`, `AllNotes`, `QuickAccess`, `ToDo` (+56 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 220 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **24 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `NotesAppViewModel` connect `MainAppShell` to `Room DAO & Persistence`, `SettingsScreens.kt`, `Database Schema & Entities`, `Markdown Parser & Utilities`, `UserPreferences`, `Reactive State & List Layouts`, `Settings, Auth & Backup Export`, `Navigation Routes & Drawer Host`, `AuthScreen`, `DrawerContent.kt`, `Note Sorting Controls`, `Note Filter Scopes`, `MainActivity Entry Point`, `Trash Management & Recovery`, `MarkdownVisualTransformation.kt`, `NotesAppViewModel`, `App Theme Mode Selection`, `ViewModel Factory Wiring`, `NoteListScreen.kt`, `NoteEditorScreen.kt`, `NotebookAndTagDialogs.kt`, `NoteListScreen`, `DrawerContent`?**
  _High betweenness centrality (0.166) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `NotesAppViewModel` (e.g. with `4. FEATURES AND STATUS` and `5. SETTINGS AND DEFAULTS`) actually correct?**
  _`NotesAppViewModel` has 3 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Notebook`, `Tag`, `AllNotes` to the rest of the system?**
  _61 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Room DAO & Persistence` be split into smaller, more focused modules?**
  _Cohesion score 0.05634725634725635 - nodes in this community are weakly interconnected._
- **Why does `NotesRepository` connect `Room DAO & Persistence` to `Database Schema & Entities`, `Markdown Parser & Utilities`, `WorkManager Sync & App Bootstrap`, `MainAppShell`, `Reactive State & List Layouts`, `Settings, Auth & Backup Export`, `Navigation Routes & Drawer Host`, `Preferences Repository Mutations`, `MarkdownVisualTransformation.kt`, `ViewModel Factory Wiring`, `NoteListScreen.kt`, `NoteEditorScreen.kt`, `NotebookAndTagDialogs.kt`, `NoteListScreen`?**
  _High betweenness centrality (0.151) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `NoteEntity` (e.g. with `3. FILE MAP` and `6. DATA FLOW`) actually correct?**
  _`NoteEntity` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `SettingsScreens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.1330049261083744 - nodes in this community are weakly interconnected._