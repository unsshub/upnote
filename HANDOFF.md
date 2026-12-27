# HANDOFF.md — Folio Notes (Android-native UpNote Clone)

## 0. RULES FOR FUTURE WORK
Before changing anything: read this file, list the files you will touch, and wait for the user's go. After every change: update the features, invariants, known bugs, regression checklist and changelog sections, and tell the user what changed.

## 1. PURPOSE
Folio Notes (`com.personal.notes`) is an offline-first, clean-room Android-native (Kotlin + Jetpack Compose) note-taking app cloning UpNote's core loop for personal use. It provides a live-styled Markdown editor, nested notebooks with cover thumbnails, inline `#tags`, `[[backlinks]]`, offline FTS search, themes, and a sync-ready data layer.

## 2. STACK AND SETUP
- **Language / UI:** Kotlin 2.1.10, Jetpack Compose (BOM `2025.02.00`), Material 3, Navigation Compose `2.8.8`.
- **Storage / Jobs:** Room `2.7.0` (SQLite + `@Fts4`, DB `folio_notes.db`, schema v3 with `MIGRATION_1_2`, `MIGRATION_2_3`, no destructive fallback), Jetpack DataStore Preferences `1.1.3`, WorkManager `2.10.0`, AlarmManager exact reminder scheduling.
- **Shared Sync Module:** `:shared` pure Kotlin library (`SyncEngine`, `SupabaseHttpSyncBackend`, `InMemorySyncServer`) using `SUPABASE_URL` + `SUPABASE_ANON_KEY` only (no `service_role`).
- **Cloud Schema:** Supabase Postgres + RLS + monotonic cursor (`sync_change_log`) + idempotent push RPCs (`sync_applied_mutations`) + `reminders` + `attachments` in `replica/schema.sql`.
- **JDK requirement:** System default Java 21 on this host is JRE-only (no `javac`). Always run Gradle with JDK 17:
  ```bash
  JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew testDebugUnitTest assembleDebug
  ```
- **Install on device/emulator:** `adb install -r app/build/outputs/apk/debug/app-debug.apk`
- **Build-output folders (never edit by hand):** `build/`, `app/build/`, `.gradle/`, `.kotlin/`.
- **Real config files:** `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle.properties`, `local.properties` (points to `/home/unss/Android/Sdk`).
- **Project rules & graph:** `AGENTS.md`, `.agents/rules/graphify.md`, `graphify-out/`.

## 3. FILE MAP
- `app/src/main/AndroidManifest.xml` — App manifest (`NotesApplication`, `MainActivity`, `adjustResize`).
- `app/src/main/java/com/personal/notes/NotesApplication.kt` — App bootstrap, `Configuration.Provider` for WorkManager, initial seed data.
- `app/src/main/java/com/personal/notes/MainActivity.kt` — Single-activity entry wiring `FolioNotesTheme` and `MainAppShell`.
- `app/src/main/java/com/personal/notes/data/model/Models.kt` — Room entities (`NoteEntity`, `NotebookEntity`, `NoteFtsEntity`, `TagEntity`, join tables) and preference/UI enums.
- `app/src/main/java/com/personal/notes/data/db/NotesDatabase.kt` — `NotesDao` (`@Upsert`, FTS4 queries, backlinks, sync helpers) and `NotesDatabase` (`MIGRATION_1_2`).
- `app/src/main/java/com/personal/notes/data/prefs/PreferencesRepository.kt` — DataStore persistence for `UserPreferences` and auth/sync metadata.
- `app/src/main/java/com/personal/notes/data/parser/MarkdownParser.kt` — Pure Kotlin parser for `#tags`, `[[wikilinks]]`, headings TOC, checklists, stats, excerpts, notebook cycle guard & tree builder.
- `app/src/main/java/com/personal/notes/data/repository/NotesRepository.kt` — Offline-first repository, derived tag/link reindexing, FTS search, `CloudSyncGateway` + `LocalStubSyncGateway`.
- `app/src/main/java/com/personal/notes/data/sync/SyncWorker.kt` — Periodic (15 min) and on-demand WorkManager delta sync worker.
- `app/src/main/java/com/personal/notes/ui/theme/Theme.kt` — Material 3 Light/Dark color schemes, 5 WCAG AA `AccentPresets`, `LocalNoteColors`, `NoteSpacing`, `NoteShapes`.
- `app/src/main/java/com/personal/notes/ui/components/Primitives.kt` — `NoteCardItem`, `EmptyStateView`, `SyncStatusBadge`, `AccentColorSwatchPicker`, `EditorFormattingToolbar`.
- `app/src/main/java/com/personal/notes/ui/components/MarkdownVisualTransformation.kt` — `OffsetMapping.Identity` live Markdown styling inside `BasicTextField`.
- `app/src/main/java/com/personal/notes/ui/components/NotebookThumbnail.kt` — `NotebookCoverThumbnail` and `copyCoverImageToAppStorage()`.
- `app/src/main/java/com/personal/notes/ui/state/NotesAppViewModel.kt` — Central `StateFlow` ViewModel for scopes, sorting, multi-select, notebooks, tags, search, trash, auth, preferences.
- `app/src/main/java/com/personal/notes/ui/screens/MainAppShell.kt` — `ModalNavigationDrawer` + `NavHost` routing all screens (`Routes`).
- `app/src/main/java/com/personal/notes/ui/screens/DrawerContent.kt` — Sidebar (`S02`): Quick Access, system filters, nested notebooks with 28dp thumbnails, tags, Trash, Settings.
- `app/src/main/java/com/personal/notes/ui/screens/NotebooksGridScreen.kt` — 2-column Notebooks cover thumbnail grid screen.
- `app/src/main/java/com/personal/notes/ui/screens/NoteListScreen.kt` — Note list (`S03`), pull-to-refresh, FAB, multi-select bar, Sort & View sheet (`S12`), `NoteActionsSheet` (`S05`).
- `app/src/main/java/com/personal/notes/ui/screens/NoteEditorScreen.kt` — Editor (`S04`), `Done` button, 1-tap Tasks strip, `[[` autocomplete, in-note search (`S07`), Info/TOC/Backlinks (`S06`).
- `app/src/main/java/com/personal/notes/ui/screens/NotebookAndTagDialogs.kt` — `NotebookPickerSheet` (`S09`), `CreateOrEditNotebookDialog` (`S10`), `TagManagementSheet` (`S11`).
- `app/src/main/java/com/personal/notes/ui/screens/SearchScreen.kt` — Global offline search (`S08`) with `"phrase"`, `#tag`, Title-only chip, recent searches.
- `app/src/main/java/com/personal/notes/ui/screens/TrashScreen.kt` — Trash (`S13`) with read-only preview, restore, permanent delete, empty trash.
- `app/src/main/java/com/personal/notes/ui/screens/AuthScreen.kt` — Sync sign-in screen (`S01`).
- `app/src/main/java/com/personal/notes/ui/screens/SettingsScreens.kt` — Settings Home (`S14`), Appearance (`S15`), Editor Settings (`S16`).
- `app/src/test/java/com/personal/notes/MarkdownParserTest.kt` — 6 pure JVM parser/tree/checklist unit tests.
- `app/src/test/java/com/personal/notes/FlowsE2ETest.kt` — 9 Robolectric + in-memory Room + DataStore flow tests (`F01`–`F09`).
- `replica/` — Recon (`recon.md`), architecture (`architecture.md`, `schema.sql`), design tokens (`design/`), feature matrix (`features.csv`), build log (`build-log.md`), QA (`test-plan.md`, `bugs.md`, `parity.md`).
- Project root reference images (untracked): `Done button.jpg`, `notebook thumbnil.jpg`, `notebook thumbnil side bar.jpg`.

## 4. FEATURES AND STATUS
- **Offline note CRUD & auto-save:** Working (`NotesRepository.createNote`/`saveNoteContent`, `NoteEditorScreen`).
- **Live Markdown styling & formatting toolbar:** Working (`MarkdownVisualTransformation`, `EditorFormattingToolbar`, 4-color highlight swatch bar, undo/redo, Focus Mode, Typewriter Mode, Copy/Paste Markdown).
- **Interactive 1-tap checklists:** Working (`MarkdownParser.extractChecklistItems`/`toggleChecklistLine`/`toggleOrInsertChecklistAtCursor`, Tasks card in `NoteEditorScreen` with `Show more` / `Show less` toggle for full multi-line task content).
- **Editor `Done` button:** Working (`NoteEditorScreen.kt`) — saves, clears focus, hides keyboard, and exits the note via `onNavigateBack()`.
- **Nested notebooks & cycle prevention:** Working (`NotesRepository.createOrUpdateNotebook`, `MarkdownParser.wouldCreateNotebookCycle`/`buildNotebookTree`, `DrawerContent`, `NotebookPickerSheet`).
- **Notebook cover thumbnails:** Working — 2-column `NotebooksGridScreen`, 28dp sidebar thumbnails in `DrawerContent`, and gallery photo picker + 5 accent colors in `CreateOrEditNotebookDialog` (richer thumbnail customization cancelled by user).
- **Inline `#tags` & tag management:** Working (`MarkdownParser.extractInlineTags`, `NotesRepository.renameTag`/`toggleTagHidden`/`deleteTag`, `TagManagementSheet`).
- **Bi-directional `[[links]]`, backlinks & Heading TOC:** Working (`NoteEditorScreen`, `NotesDao.observeBacklinks`, `MarkdownParser.extractHeadings`).
- **Global offline search & in-note search:** Working (`NotesRepository.searchNotes`, `SearchScreen`, `NoteEditorScreen` S07 bar).
- **Pin, Quick Access, Sort/Layout, Trash:** Working (`NoteListScreen`, `TrashScreen`, `NotesAppViewModel`, `NoteCardItem` with `Show more` / `Show less` full-content expansion).
- **Themes, accent presets & editor typography:** Working (`Theme.kt`, `SettingsScreens.kt`, 34/34 WCAG AA pairs verified in `replica/design/tokens.json`).
- **Multi-select batch actions:** Partial — batch pin, merge, and trash work (`NoteListScreen`); batch move/tag not yet added.
- **Cloud auth & delta sync:** Working (`:shared` `SyncEngine` + `SupabaseHttpSyncBackend` wired into `NotesRepository`, stub-to-real-sync bootstrap, monotonic `sync_change_log` cursor, idempotent `client_mutation_id` pushes, conflict handling for notes/notebooks/tags/reminders, tombstone deletes). Configure `SUPABASE_URL` and `SUPABASE_ANON_KEY` in untracked `local.properties` to connect to a live Supabase project.
- **Reminders (Android):** Working (`ReminderEntity`, `NoteEditorScreen` Reminders sheet, `ReminderAlarmScheduler` with `AlarmManager.setExactAndAllowWhileIdle`, `ReminderAlarmReceiver`, `ReminderBootReceiver`).
- **Local backup export & restore:** Working — external SAF JSON backup export/restore outside `filesDir` (`BackupManager`, `SettingsHomeScreen`) + clipboard Markdown export + automatic pre-migration DB backup.
- **Device/emulator visual QA:** Untested (`[Unverified]` on physical/emulated Android screen; no device attached to `adb`).

## 5. SETTINGS AND DEFAULTS
All stored in DataStore `folio_preferences` (`PreferencesRepository.kt`), read via `NotesAppViewModel.preferences`:
- `themeMode`: `ThemeMode.SYSTEM` (`Theme.kt`, `AppearanceSettingsScreen`)
- `accentHex`: `"#3654D1"` (`Theme.kt`, `AppearanceSettingsScreen`)
- `fontFamily`: `FontFamilyChoice.SANS` (`Theme.kt`, `EditorSettingsScreen`)
- `fontSizeSp`: `16` (clamped `12..28`) (`NoteEditorScreen`, `EditorSettingsScreen`)
- `lineSpacing`: `1.4f` (clamped `1.0f..2.5f`) (`NoteEditorScreen`, `EditorSettingsScreen`)
- `paragraphSpacing`: `1.0f` (`UserPreferences`)
- `defaultHeadingStyle`: `DefaultHeadingStyle.H1` (`EditorSettingsScreen`)
- `completedTodoStyle`: `CompletedTodoStyle.STRIKETHROUGH` (`MarkdownVisualTransformation`, `NoteEditorScreen`, `EditorSettingsScreen`)
- `typewriterMode`: `false` (`NoteEditorScreen`, `EditorSettingsScreen`)
- `noteListLayout`: `NoteListLayout.LIST` (`NoteListScreen`, `AppearanceSettingsScreen`)
- `sortField` / `sortDirection`: `SortField.UPDATED_AT` / `SortDirection.DESC` (`NotesAppViewModel`, `NoteListScreen`)
- `signedInEmail` / `lastSyncedAt`: `null` / `null` (`SettingsHomeScreen`, `DrawerContent`, `NotesRepository`)

## 6. DATA FLOW
1. User taps FAB in `NoteListScreen` -> `NotesAppViewModel.createNoteInActiveScope()` -> `NotesRepository.createNote()` inserts `NoteEntity` (`SyncStatus.PENDING`) into Room `notes` (and `note_notebooks` if inside a notebook), triggers `reindexDerivedRelations()`, navigates to `Routes.editor(noteId)`.
2. Typing in `NoteEditorScreen` updates `title`/`bodyValue`, renders live styles via `MarkdownVisualTransformation`, and auto-saves after 350ms debounce (and on dispose/back/Done) via `NotesRepository.saveNoteContent()`.
3. `saveNoteContent()` calls `dao.upsertNote()` (`@Upsert`), regenerates `excerpt` and `hasTodos`, and calls `reindexDerivedRelations()` to update `tags`/`note_tags` and `note_links` in Room.
4. Room `Flow` queries emit reactively to `NotesAppViewModel`, updating `NoteListScreen`, `DrawerContent` counts, and `SearchScreen` FTS index immediately.

## 7. INVARIANTS
1. **Use `@Upsert`, never `@Insert(onConflict = REPLACE)`, on parent Room entities** (`notes`, `notebooks`, `tags`). `REPLACE` executes SQLite `DELETE + INSERT`, triggering `ON DELETE CASCADE` and wiping join rows (learned from `BUG-002`).
2. **`NotesApplication` must implement `Configuration.Provider`** so `WorkManager.getInstance()` never crashes during `onCreate()` (learned from `BUG-001`).
3. **In `renameTag()`, update `TagEntity` before rewriting notes** so `reindexDerivedRelations()` does not create a colliding duplicate tag row (learned from `BUG-003`).
4. **Never allow circular notebook nesting** (`MarkdownParser.wouldCreateNotebookCycle` + Postgres `prevent_notebook_cycle()`).
5. **Keep `MarkdownVisualTransformation` at `OffsetMapping.Identity`** so Android IME composition and cursor offsets never break.
6. **Tokens only:** UI components consume `MaterialTheme.colorScheme`, `LocalNoteColors`, `NoteSpacing`, and `NoteShapes` — no raw hex in screens. All token changes must pass `replica/design/contrast.py`.
7. **Clean-room rule:** Never copy UpNote code, proprietary assets, copy, or private APIs.
8. **Project workflow (`AGENTS.md` & `.agents/rules/graphify.md`):** Consult `graphify-out/` before broad file reads; run `graphify update .` after code edits; run Gradle tests/build after edits.
9. **User-stated UX rule:** Clicking **`Done`** in `NoteEditorScreen` must save and **exit from the note** (navigate back to the note list), not remain on the note screen.

## 8. KNOWN BUGS AND LIMITS
- **[Verified in code] Cloud sync is stubbed:** `LocalStubSyncGateway` in `NotesRepository.kt` marks notes `SYNCED` locally without network traffic. Live Supabase sync requires implementing `CloudSyncGateway` with `supabase-kt`.
- **[Verified in code] Minor Compose deprecation warnings:** `Icons.Rounded.FormatListBulleted`, `Icons.Rounded.MergeType`, and `Modifier.menuAnchor()` emit deprecation warnings during `compileDebugKotlin`.
- **[Suspected] Real-device UI/IME layout not visually verified:** No Android emulator/device was attached during builds, so `M01` in `replica/test-plan.md` is still pending on-device verification.

## 9. DECISIONS AND WHY
- **Android native (Kotlin + Compose) over React Native:** Explicit user choice.
- **Room `@Fts4` + fallback `LIKE` search:** Runs 100% offline with zero network latency; fallback prevents crashes on malformed FTS syntax characters.
- **Internal `filesDir/covers/` copy for notebook cover images:** Gallery `content://` URIs expire across app restarts; copying to app-private storage keeps thumbnails reliable without extra storage permissions.
- **Non-destructive Room `MIGRATION_1_2`:** Preserves user notes/notebooks when upgrading from DB v1 to v2.
- **Personal-use scope:** Excluded Play Billing/50-note paywall, Spaces, biometric lock, attachments, and desktop/iOS apps (documented in `replica/recon.md` and `replica/features.csv`).

## 10. REGRESSION CHECKLIST
1. `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew testDebugUnitTest` -> Expect **15 / 15 tests passing, 0 failures** (`MarkdownParserTest` 6 + `FlowsE2ETest` 9).
2. `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew assembleDebug` -> Expect `BUILD SUCCESSFUL` and updated `app/build/outputs/apk/debug/app-debug.apk`.
3. `python3 /home/unss/.gemini/config/skills/replica-design/contrast.py replica/design/tokens.json` -> Expect `34 pairs, 0 failing AA`.
4. `python3 /home/unss/.gemini/config/skills/replica-diff/parity.py replica/features.csv` -> Expect `>= 89.0 / 100` (20+ of 22 must-haves).
5. `graphify update .` -> Expect clean incremental graph rebuild after code edits.

## 11. CHANGELOG
- `2026-12-27`: **Milestone 1 complete** — Updated `replica/schema.sql` with monotonic cursor (`sync_change_log`), idempotent push RPCs, `reminders`, and `attachments`; added `:shared` `SyncEngine` + `SupabaseHttpSyncBackend`; upgraded Room to v3 (`MIGRATION_2_3`, removed destructive fallback, pre-migration backup + SAF external backup/restore, tombstone deletes); added Android Reminders UI + `AlarmManager` exact notifications; verified with `:shared:test` (6/6) and `:app:testDebugUnitTest` (20/20).
- `2026-12-27`: Added `Show more` / `Show less` button to `NoteCardItem` (`Primitives.kt`) using `MarkdownParser.formatPlainPreview()` so note/task cards in the main list and grid can expand to show full content.
- `2026-12-27`: Added `Show more` / `Show less` toggle to the Tasks card in `NoteEditorScreen.kt` so overflowing checklist items can expand to show full multi-line content.
- `2026-12-27`: Fixed editor `Done` button in `NoteEditorScreen.kt` to save, hide the keyboard, and exit the note via `onNavigateBack()`. Cancelled richer notebook thumbnail customization per user request.
- `2026-12-26` (`43ca9eb`): Added `NotebooksGridScreen`, 28dp sidebar notebook thumbnails, gallery cover photo picker (`MIGRATION_1_2`), and editor `Done` button + keyboard-hide chevron.
- `2026-12-26` (`427061c`): Closed 3 editor must-have gaps (`MarkdownVisualTransformation`, 1-tap Tasks checklist strip, 4-color highlight swatch bar, Paste from Markdown); parity rose to 89.0/100.
- `2026-12-26` (`d30d46a`): Added Room/DataStore E2E flow suite (`FlowsE2ETest`), fixed `BUG-001` (WorkManager init), `BUG-002` (`@Upsert` cascade data loss), and `BUG-003` (tag rename unique collision).
- `2026-12-26` (`f47d353`): Initial clean-room Android build of screens `S01`–`S16`, Room DB, DataStore, WorkManager, and Material 3 design tokens.

## 12. SUGGESTED SKILLS
- `graphify` — Query `graphify-out/` before reading raw files, and run `graphify update .` after edits.
- `replica-build` — Use when polishing screens (`NoteEditorScreen`, `NotebooksGridScreen`, `CreateOrEditNotebookDialog`) and updating `replica/features.csv`.
- `replica-test` — Add/run Robolectric tests for any new thumbnail customization or `Done` navigation behavior.
- `replica-backend` — Use later when ready to wire live Supabase Auth + Postgres delta sync (`replica/schema.sql`).
- `handoff` — Update this `HANDOFF.md` at the end of the next session.

## 13. NEXT SESSION FOCUS
1. **Milestone 2 — Linux Mint Desktop App (`:desktop`):** Build Compose Multiplatform Desktop app reusing `:shared`, local SQLite DB, and 3-pane desktop UI (after user reviews Milestone 1 test results).
2. **Milestone 3 — Native Linux Mint Notifications & Background Daemon:** Headless `--daemon` mode + `systemd --user` service + Cinnamon notifications + missed-reminder catch-up.
3. **Milestone 4 — `.deb` Packaging for Linux Mint 22.1.**
