# Graph Report - upnote  (2026-12-27)

## Corpus Check
- 41 files · ~30,627 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 10 file(s) not represented in the graph (top: .xml 3, (none) 2, .properties 2)

## Summary
- 704 nodes · 1922 edges · 40 communities (18 shown, 22 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 94 edges (avg confidence: 0.93)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ac39ce35`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- NotesDao
- Theme & Markdown Visuals
- FlowsE2ETest.kt
- 3. FILE MAP
- Markdown Parser & Utilities
- Architecture & Replica Specs
- WorkManager Sync & App Bootstrap
- NoteEntity
- NotesRepository
- NotesAppViewModel
- NotesAppViewModel.kt
- Editor Formatting Actions
- Settings, Auth & Backup Export
- .createNote
- NotebooksGridScreen.kt
- 4. FEATURES AND STATUS
- Models.kt
- .signInAndSync
- Note Filter Scopes
- SearchScreen
- NotebookThumbnail.kt
- Default Heading Preferences
- MarkdownVisualTransformation.kt
- App Theme Mode Selection
- Text Highlight Swatches
- ViewModel Factory Wiring
- Drawer Component Spec
- NoteCard Component Spec
- NoteActionsSheet
- DrawerContent

## God Nodes (most connected - your core abstractions)
1. `NotesAppViewModel` - 85 edges
2. `NotesRepository` - 60 edges
3. `NoteEntity` - 56 edges
4. `NotesDao` - 54 edges
5. `NotebookEntity` - 29 edges
6. `NoteEditorScreen()` - 29 edges
7. `MainAppShell()` - 27 edges
8. `MarkdownParser` - 24 edges
9. `PreferencesRepository` - 24 edges
10. `NoteListScreen()` - 24 edges

## Surprising Connections (you probably didn't know these)
- `3. FILE MAP` --references--> `EmptyStateView()`  [INFERRED]
  HANDOFF.md → app/src/main/java/com/personal/notes/ui/components/Primitives.kt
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

## Communities (40 total, 22 thin omitted)

### Community 2 - "Theme & Markdown Visuals"
Cohesion: 0.11
Nodes (10): AccentPreset, FolioNotesTheme(), NoteExtendedColors, NoteSpacing, noteTypography(), parseHexColorOrDefault(), toComposeFontFamily(), NoteExtendedColors (+2 more)

### Community 3 - "FlowsE2ETest.kt"
Cohesion: 0.05
Nodes (12): Converters, NoteListLayout, COMPACT, GRID, LIST, SyncStatus, CONFLICT, PENDING (+4 more)

### Community 5 - "3. FILE MAP"
Cohesion: 0.11
Nodes (21): CloudSyncGateway, LocalStubSyncGateway, copyCoverImageToAppStorage(), AccentColorSwatchPicker(), EditorFormattingToolbar(), formatShortTimestamp(), NoteCardItem(), SyncStatusBadge() (+13 more)

### Community 6 - "Markdown Parser & Utilities"
Cohesion: 0.09
Nodes (11): HeadingTocItem, NotebookEntity, NotebookTreeNode, NoteStats, MarkdownParser, ChecklistItem, InfoRow(), NoteEditorScreen() (+3 more)

### Community 7 - "Architecture & Replica Specs"
Cohesion: 0.08
Nodes (25): Android Native Stack (Kotlin / Jetpack Compose), Phased Build Order (Vertical Slice to Could-Haves), Database Integrity Constraints, LocalBackupExport (SAF Markdown Export), Local Room Database (SQLite + FTS5), Supabase Postgres Cloud Database & Auth, SyncWorker (WorkManager Delta Sync), BUG-001: WorkManager IllegalStateException in Application.onCreate (+17 more)

### Community 8 - "WorkManager Sync & App Bootstrap"
Cohesion: 0.06
Nodes (3): SyncWorker, NotesApplication, Routes

### Community 9 - "NoteEntity"
Cohesion: 0.15
Nodes (6): NotesDatabase, NoteEntity, NoteLinkCrossRef, NoteNotebookCrossRef, NoteTagCrossRef, TagEntity

### Community 11 - "NotesAppViewModel"
Cohesion: 0.13
Nodes (5): AuthScreen(), MainAppShell(), NoteListScreen(), TrashScreen(), NotesAppViewModel

### Community 12 - "NotesAppViewModel.kt"
Cohesion: 0.11
Nodes (9): SortDirection, ASC, DESC, SortField, CREATED_AT, TITLE, UPDATED_AT, UserPreferences (+1 more)

### Community 13 - "Editor Formatting Actions"
Cohesion: 0.13
Nodes (14): FormatAction, BOLD, BULLET, CHECKLIST, CODE, DIVIDER, HEADING, HIGHLIGHT (+6 more)

### Community 14 - "Settings, Auth & Backup Export"
Cohesion: 0.24
Nodes (4): AppearanceSettingsScreen(), EditorSettingsScreen(), SettingsHomeScreen(), SettingsNavRow()

### Community 19 - "Models.kt"
Cohesion: 0.20
Nodes (6): FontFamilyChoice, MONO, SANS, SERIF, NoteFtsEntity, TagWithCount

### Community 21 - "Note Filter Scopes"
Cohesion: 0.22
Nodes (8): NoteFilterScope, AllNotes, Notebook, QuickAccess, Tag, ToDo, Uncategorized, Unsynced

### Community 24 - "Default Heading Preferences"
Cohesion: 0.29
Nodes (5): DefaultHeadingStyle, H1, H2, H3, NORMAL

### Community 26 - "MarkdownVisualTransformation.kt"
Cohesion: 0.13
Nodes (5): CompletedTodoStyle, DIMMED, NORMAL, STRIKETHROUGH, MarkdownVisualTransformation

### Community 28 - "App Theme Mode Selection"
Cohesion: 0.40
Nodes (4): ThemeMode, DARK, LIGHT, SYSTEM

### Community 29 - "Text Highlight Swatches"
Cohesion: 0.40
Nodes (5): HighlightSwatch, BLUE, GREEN, PINK, YELLOW

### Community 42 - "DrawerContent"
Cohesion: 0.36
Nodes (3): DrawerContent(), DrawerRowItem(), DrawerSectionHeader()

## Knowledge Gaps
- **61 isolated node(s):** `HEADING`, `BOLD`, `ITALIC`, `UNDERLINE`, `STRIKE` (+56 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 220 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **22 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `NotesAppViewModel` connect `NotesAppViewModel` to `NotesDao`, `SettingsScreens.kt`, `FlowsE2ETest.kt`, `3. FILE MAP`, `Markdown Parser & Utilities`, `WorkManager Sync & App Bootstrap`, `NoteEntity`, `NotesRepository`, `NotesAppViewModel.kt`, `Settings, Auth & Backup Export`, `DrawerContent.kt`, `.createNote`, `NotebooksGridScreen.kt`, `4. FEATURES AND STATUS`, `Models.kt`, `Note Filter Scopes`, `SearchScreen`, `Default Heading Preferences`, `MarkdownVisualTransformation.kt`, `App Theme Mode Selection`, `ViewModel Factory Wiring`, `NoteListScreen.kt`, `NoteEditorScreen.kt`, `DrawerContent`?**
  _High betweenness centrality (0.164) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `NotesAppViewModel` (e.g. with `4. FEATURES AND STATUS` and `5. SETTINGS AND DEFAULTS`) actually correct?**
  _`NotesAppViewModel` has 3 INFERRED edges - model-reasoned connections that need verification._
- **What connects `HEADING`, `BOLD`, `ITALIC` to the rest of the system?**
  _61 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `NotesDao` be split into smaller, more focused modules?**
  _Cohesion score 0.1349206349206349 - nodes in this community are weakly interconnected._
- **Why does `NotesRepository` connect `NotesRepository` to `NotesDao`, `SettingsScreens.kt`, `FlowsE2ETest.kt`, `3. FILE MAP`, `Markdown Parser & Utilities`, `WorkManager Sync & App Bootstrap`, `NoteEntity`, `NotesAppViewModel`, `NotesAppViewModel.kt`, `.createNote`, `4. FEATURES AND STATUS`, `.signInAndSync`, `ViewModel Factory Wiring`, `NoteListScreen.kt`, `NoteEditorScreen.kt`?**
  _High betweenness centrality (0.150) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `NoteEntity` (e.g. with `3. FILE MAP` and `6. DATA FLOW`) actually correct?**
  _`NoteEntity` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `SettingsScreens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.08888888888888889 - nodes in this community are weakly interconnected._