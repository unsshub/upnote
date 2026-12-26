# Recon map: UpNote (Android native — Kotlin / Jetpack Compose)

Scope: Core note-taking loop — rich-text/Markdown editor, nested notebooks, inline tags, search & filters, quick access & pinning, themes/typography, offline-first local storage + cloud sync.
For: Personal use / side project
Date: 2026-12-26

## Sources

| # | source | URL | notes |
| --- | --- | --- | --- |
| 1 | Google Play Store listing | https://play.google.com/store/apps/details?id=com.getupnote.android | App pitch, Android feature list, screenshot structure |
| 2 | Marketing site | https://getupnote.com | Core positioning, platform overview, pricing tiers |
| 3 | Help Center | https://help.getupnote.com/ | Detailed docs on notebooks, tags, editor, markdown, search, pin, quick access, trash, backlinks, info panel, sync |
| 4 | Android Release Notes | https://help.getupnote.com/more/release-notes/android-app | Recent Android UX additions (note merging, sidebar sorting, in-note search nav, completed to-do styling) |

## Core loop

Capture, format, organize, and retrieve notes seamlessly on Android with an offline-first rich-text/Markdown editor, nested notebooks, inline tags, and cross-device sync.

## Screens

| ID | screen | route / how to reach | purpose | key components | states seen |
| --- | --- | --- | --- | --- | --- |
| S01 | Welcome / Auth | `auth` (optional first launch or Settings > Sign in to sync) | Sign in or create an account to enable cloud sync, or continue offline locally | Logo, email/password inputs, primary button, "Continue offline" ghost button | default, loading, error, signed-in |
| S02 | Navigation Drawer (Sidebar) | Swipe right or tap menu icon in S03 | Switch between Quick Access, System Filters (All Notes, Uncategorized, To-Do, Unsynced, Trash), nested Notebooks, Tags, and Settings | ModalNavigationDrawer, TreeItem (expandable), BadgeCount, SyncStatusRow, Settings icon | collapsed, expanded, empty notebooks/tags, syncing, offline |
| S03 | Note List (Main Workspace) | `notes/{scopeId}` (default home) | Browse, sort, filter, multi-select, and create notes within the active view | TopAppBar, PinnedSectionHeader, NoteCard (list/compact/grid), PullToRefresh, FAB, MultiSelectActionBar | empty, loading, filled, multi-select, syncing, offline, filtered |
| S04 | Note Editor | `note/{noteId}` (tap note or FAB in S03) | Write and format notes with live rich-text rendering and Markdown shortcuts | EditorTopBar, TitleInput, RichTextCanvas, FormattingToolbar (keyboard accessory), WikiLinkPopup (`[[`), FocusModeChrome | new/empty, reading, editing, focus mode, typewriter mode, local-only, synced, conflict |
| S05 | Note Actions Bottom Sheet | Tap `...` in S04 or long-press note in S03 | Perform note-level or batch actions: Pin, Quick Access, Assign Notebooks, Search in note, Copy as Markdown, Duplicate, Merge (multi), Move to Trash | ModalBottomSheet, ActionListItem, ToggleActionRow | single-note, multi-note |
| S06 | Note Info & TOC Sheet | Tap info icon in S04 | Inspect note timestamps, word/char/paragraph counts, jump via auto-generated Heading TOC, and navigate incoming backlinks | ModalBottomSheet, CollapsibleSection, TocList, BacklinkList, MetadataRow | empty TOC/backlinks, populated |
| S07 | In-Note Search Bar | Tap "Search this note" in S05 | Find and jump between keyword matches inside the currently open note | SearchInputOverlay, MatchCounter (`2/7`), Prev/Next icon buttons, Close button | empty query, matches found, no matches |
| S08 | Global Search | `search` (tap search icon in S03) | Full-text search across notes supporting `"exact phrase"`, `#tag`, and title-only toggles | SearchTopBar, FilterChipRow (Title only, Current notebook), RecentSearchList, NoteCard results | initial/recent, loading, results, no results |
| S09 | Notebook Picker Sheet | Tap "Notebooks" in S05 or notebook chip in S04 | Assign or unassign a note to one or more notebooks (supports nested tree) and create a notebook inline | ModalBottomSheet, SearchInput, CheckableNotebookTree, NewNotebookButton | empty, populated, filtered |
| S10 | Create / Edit Notebook Dialog | Tap `+` next to Notebooks in S02 or long-press notebook > Edit | Create or edit a notebook's name, parent notebook (nesting), and cover color/icon | AlertDialog / Sheet, TextField, ParentNotebookDropdown, CoverColorPicker | create, edit, validation error |
| S11 | Tag Management Sheet | Long-press a tag in S02 | Rename tag across all notes, hide/unhide tag from sidebar, or delete tag | ModalBottomSheet, RenameDialog, ConfirmDeleteDialog | default, validation error, confirm delete |
| S12 | Sort & Filter Sheet | Tap sort/filter menu in S03 | Configure sort field (Updated, Created, Title), direction, list layout (List/Compact/Grid), and All Notes filters (All, To-Do, Unsynced) | ModalBottomSheet, RadioGroup, SegmentedControl, FilterChipGroup | default, active filter |
| S13 | Trash Screen | `trash` (tap Trash in S02) | View soft-deleted notes, restore individual notes, permanently delete notes, or empty trash | TopAppBar, EmptyTrashButton, TrashedNoteCard, Restore/PurgeBanner, ConfirmDialog | empty, filled, read-only preview, confirm empty |
| S14 | Settings Home | `settings` (tap gear icon in S02) | Hub for Account & Sync, Appearance, Editor preferences, and Local JSON/Markdown Backup | TopAppBar, PreferenceCategory, PreferenceRow, SyncStatusCard | signed-out (local), signed-in, sync error |
| S15 | Appearance & Theme Settings | `settings/theme` | Switch Light / Dark / System theme, choose accent color, and configure note list preview density | ThemeModeSelector, ColorSwatchPicker, PreviewCard | default |
| S16 | Editor Settings | `settings/editor` | Pick font family (Sans, Serif, Mono), font size, line/paragraph spacing, default heading style, completed to-do style, and Typewriter mode | FontPicker, SliderPreference, DropdownPreference, TogglePreference, LiveEditorPreview | default |

## Flows

```
F01 Create and format a note
    S03 -> S04
    happy path clicks: 1 (tap FAB -> keyboard opens -> type title & body using Markdown shortcuts or FormattingToolbar)
    edge: app killed mid-edit (must auto-save locally to Room DB), empty note discarded on back, offline creation queued for sync

F02 Organize note into nested notebooks & inline tags
    S04 -> S05 -> S09 (-> S10 if creating new notebook)
    happy path clicks: 3 (open menu -> Notebooks -> check notebook(s))
    edge: note belongs to multiple notebooks, deleting a parent notebook with sub-notebooks, typing #tag inline auto-creates Tag entity

F03 Global search and retrieve a note
    S03 -> S08 -> S04
    happy path clicks: 2 (tap search icon -> type query -> tap matching note)
    edge: exact phrase `"..."`, combined `#tag` + keyword, title-only toggle, no results state, search works 100% offline via SQLite FTS5

F04 Pin note & add to Quick Access
    S03 -> S05 (or S04 -> S05)
    happy path clicks: 2 (long-press or overflow menu -> toggle Pin / Quick Access)
    edge: pinned notes stay above unpinned regardless of sort order; Quick Access appears at top of S02 drawer

F05 Link notes bi-directionally & jump via TOC
    S04 (type `[[` -> pick target note) -> S06 (view backlinks / tap heading) -> S04
    happy path clicks: 2 (select note in popup, or open Info Sheet -> tap heading/backlink)
    edge: target note renamed (link still resolves by noteId), target note trashed (show broken/trashed indicator)

F06 Soft-delete to Trash & restore or permanently delete
    S04 -> S05 (Move to Trash) -> S02 -> S13 (Restore or Delete Permanently)
    happy path clicks: 3
    edge: trashed notes excluded from All Notes/Search/Tags; restoring re-attaches existing notebook & tag links

F07 Customize theme & editor typography
    S03 -> S02 -> S14 -> S15 or S16
    happy path clicks: 3
    edge: immediate reactive theme/font update without losing scroll position or unsaved editor state

F08 Sign in & sync offline edits
    S03 -> S02 -> S14 -> S01 -> S03 (pull-to-refresh or automatic background sync)
    happy path clicks: 3 (1 pull gesture for manual sync)
    edge: offline edits merged on reconnect, sync conflict resolution (keep latest + duplicate conflict copy), Unsynced filter shows pending notes

F09 Create and manage nested notebooks
    S03 -> S02 -> S10
    happy path clicks: 2 (open drawer -> tap `+` -> enter name & optional parent -> Save)
    edge: prevent circular nesting (cannot set a notebook's parent to itself or its descendant)
```

## Components

| component | variants | states | used on |
| --- | --- | --- | --- |
| Button | primary, secondary, ghost, danger | default, pressed, disabled, loading | S01, S10, S11, S13 |
| FAB | create note | default, pressed, hidden on scroll | S03 |
| TopAppBar | list, editor, search, settings, contextual multi-select | default, scrolled/elevated, focus-hidden | S03, S04, S08, S13, S14, S15, S16 |
| NavigationDrawer | modal (phone), permanent rail/drawer (tablet) | collapsed, expanded | S02 |
| TreeItem | notebook (nested), system filter, tag, quick access | default, selected, expanded, collapsed, hidden | S02, S09 |
| NoteCard | comfortable list, compact list, grid card | default, pinned, selected, trashed, unsynced-badge | S03, S08, S13 |
| RichTextCanvas | normal, focus mode, typewriter mode, read-only (trash) | empty, reading, editing, search-highlighted | S04, S13 |
| FormattingToolbar | scrollable keyboard accessory bar | default, active format highlighted, sub-picker open (color/heading) | S04 |
| ModalBottomSheet | actions, picker, info/TOC, sort/filter | collapsed, expanded | S05, S06, S09, S11, S12 |
| Dialog | input (create/rename), confirmation (delete/empty trash) | default, validation error, loading | S10, S11, S13 |
| SearchBar | global, in-note overlay | empty, active/typing, clearable | S07, S08 |
| FilterChip | toggleable filter, tag chip, notebook chip | unselected, selected | S04, S08, S12 |
| SyncStatusBadge | synced, syncing, pending, offline, error | static, animated spinner | S02, S03, S14 |
| EmptyState | no notes, no search results, empty trash, empty notebook | default (with CTA where applicable) | S03, S08, S13 |
| Snackbar | undo trash, sync error, copied as markdown | default, with action | S03, S04, S13 |
| ColorSwatchPicker | accent colors, notebook covers, text/highlight colors | unselected, selected | S04, S10, S15 |

## Inferred data model

```
UserAccount      id (uuid), email, display_name, auth_provider (email | google),
                 last_synced_at (timestamp), created_at (timestamp)
                 evidence: S01, S14, help article "Sync notes across devices"
                 confidence: high

Notebook         id (uuid), user_id (uuid, nullable for local-only), parent_id (uuid, nullable),
                 name (text), cover_color (text), icon (text, nullable), sort_order (int),
                 is_deleted (bool), created_at (timestamp), updated_at (timestamp)
                 evidence: S02, S09, S10, help articles on nested notebooks & covers
                 confidence: high

Note             id (uuid), user_id (uuid, nullable), title (text), content_markdown (text),
                 excerpt (text), is_pinned (bool), is_quick_access (bool),
                 has_todos (bool), is_trashed (bool), trashed_at (timestamp, nullable),
                 sync_status (synced | pending | conflict), local_updated_at (timestamp),
                 server_updated_at (timestamp, nullable), created_at (timestamp),
                 updated_at (timestamp)
                 evidence: S03, S04, S05, S06, S13, help articles on pin/quick access/trash/sync
                 confidence: high

NoteNotebook     note_id (uuid), notebook_id (uuid), created_at (timestamp)
                 evidence: S09 (UpNote allows assigning a note to multiple notebooks)
                 confidence: high

Tag              id (uuid), user_id (uuid, nullable), name (text, unique per user),
                 is_hidden_in_sidebar (bool), created_at (timestamp), updated_at (timestamp)
                 evidence: S02, S11, help articles on inline #tags and hiding tags from sidebar
                 confidence: high

NoteTag          note_id (uuid), tag_id (uuid)
                 evidence: S04 inline #tag parsing, S02 tag filtering, S08 #tag search
                 confidence: high

NoteLink         source_note_id (uuid), target_note_id (uuid)
                 evidence: S04 `[[` internal linking, S06 "Links to This Note" backlinks
                 confidence: high

UserPreferences  theme_mode (system | light | dark), accent_color (text),
                 font_family (sans | serif | mono), font_size_sp (int),
                 line_spacing (float), paragraph_spacing (float),
                 default_heading_style (normal | h1 | h2 | h3),
                 completed_todo_style (strikethrough | dimmed | normal),
                 typewriter_mode_enabled (bool), note_list_layout (list | compact | grid),
                 sort_field (updated_at | created_at | title), sort_direction (asc | desc)
                 evidence: S12, S15, S16, Android release notes & Editor settings docs
                 confidence: medium (exact preference keys are inferred)
```

Relationships:
- `UserAccount 1-n Notebook`, `UserAccount 1-n Note`, `UserAccount 1-n Tag`
- `Notebook 1-n Notebook` (self-referencing `parent_id` for nested notebooks)
- `Note n-m Notebook` (via `NoteNotebook`)
- `Note n-m Tag` (via `NoteTag`, synced automatically from inline `#tag` tokens)
- `Note n-m Note` (via `NoteLink` for bi-directional `[[` links and backlinks)

## Feature matrix

See [features.csv](file:///home/unss/upnote/replica/features.csv). Must: 22, should: 10, could: 5, skip: 7.

## Out of scope (cannot or should not be cloned)

- **UpNote's proprietary cloud sync backend & user accounts** — we build our own sync backend (e.g., Supabase / Firebase / self-hosted) rather than connecting to UpNote's infrastructure.
- **Google Play Billing / Premium subscription paywall** — this clone is for personal use, so no 50-note free cap or IAP paywall is needed.
- **Desktop (macOS / Windows / Linux) & iOS apps** — out of scope for this Android-native build (though a shared backend schema keeps future expansion possible).
- **Browser Web Clipper extensions (Chrome, Safari, Firefox)** — separate browser extension project.
- **UpNote's licensed custom notebook cover illustrations & proprietary brand assets** — use Material icons, color palettes, or original artwork.
- **Spaces (multi-workspace separation), Biometric/Passcode Lock, File/Image Attachments, PDF/HTML Export, Templates, and Version History** — excluded from the core-loop slice to keep scope focused; can be added in a later phase.

## Size

Screens: 16, flows: 9, entities: 8.
Hard parts:
1. **Rich-text + Markdown hybrid editor in Jetpack Compose** (live inline formatting, checklists, code blocks, quotes, `[[` autocomplete, `#tag` parsing, and undo/redo without cursor/IME glitches).
2. **Offline-first local DB + cloud sync engine** (Room + WorkManager delta sync, conflict handling, optimistic UI, and Unsynced tracking).
3. **Fast offline full-text search & live backlink/tag indexing** (SQLite FTS5 + incremental parsing on save).

Size: **M** (a few weeks for a polished Android-native Kotlin/Compose build).
