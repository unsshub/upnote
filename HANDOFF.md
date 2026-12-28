# HANDOFF.md — Folio Notes (Android-native UpNote Clone)

## 0. RULES FOR FUTURE WORK
Before changing anything: read this file, list the files you will touch, and wait for the user's go. After every change: update the features, invariants, known bugs, regression checklist and changelog sections, and tell the user what changed.

## 1. PURPOSE
Folio Notes (`com.personal.notes`) is an offline-first, clean-room Android-native (Kotlin + Jetpack Compose) note-taking app cloning UpNote's core loop for personal use. It provides a live-styled Markdown editor, nested notebooks with cover thumbnails, inline `#tags`, `[[backlinks]]`, offline FTS search, themes, and a sync-ready data layer.

## 2. STACK AND SETUP
- **Language / UI:** Kotlin 2.1.10, Jetpack Compose (BOM `2025.02.00`), Material 3, Navigation Compose `2.8.8`.
- **Storage / Jobs:** Room `2.7.0` (SQLite + `@Fts4`, DB `folio_notes.db`, schema v3 with `MIGRATION_1_2`, `MIGRATION_2_3`, no destructive fallback), Jetpack DataStore Preferences `1.1.3`, WorkManager `2.10.0`, AlarmManager exact reminder scheduling.
- **Shared Sync Module:** `:shared` pure Kotlin library (`SyncEngine`, `SupabaseHttpSyncBackend`, `InMemorySyncServer`) using `SUPABASE_URL` + `SUPABASE_ANON_KEY` only (no `service_role`).
- **Linux Desktop App (`:desktop`):** Compose Multiplatform Desktop (`org.jetbrains.compose` `1.7.3`) + `sqlite-jdbc` (`3.47.1.0`) with FTS5 (`~/.local/share/folio-notes/folio_notes.db`), XDG session config (`~/.config/folio-notes/session.json`, `0600`), 3-pane Material 3 UI, reusing `:shared` `SyncEngine`.
- **Cloud Schema:** Supabase Postgres + RLS + explicit `authenticated` role grants + monotonic cursor (`sync_change_log`) + idempotent push RPCs (`sync_applied_mutations`) + `reminders` + `attachments` in `replica/schema.sql`.
- **JDK requirement:** System default Java 21 on this host is JRE-only (no `javac`). Always run Gradle with JDK 17:
  ```bash
  JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew :shared:test :desktop:test :app:testDebugUnitTest :app:assembleDebug
  ```
- **Run Desktop App:**
  ```bash
  JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew :desktop:run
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
- `app/src/main/res/drawable/ic_launcher_{background,foreground,monochrome}.xml` & `app/src/main/res/mipmap-anydpi-v26/ic_launcher{,_round}.xml` — Android adaptive + monochrome vector launcher icons from `folio-notes-icon.svg`.
- `app/src/main/java/com/personal/notes/data/sync/AndroidSyncCoordinator.kt` — Live Android sync triggers (2.5s post-edit debounce, app start, foreground resume, network return, Supabase Realtime, 60s foreground fallback).
- `shared/src/main/kotlin/com/personal/notes/sync/` — Shared `SyncEngine`, `SupabaseHttpSyncBackend`, `SupabaseRealtimeListener`, `CoverThumbnailSpec`, `SyncStore`, `SyncModels`, `InMemorySyncServer`.
- `desktop/src/main/kotlin/com/personal/notes/desktop/` — Linux Mint Compose Desktop app (`Main.kt`, `DesktopAppController.kt`, `DesktopSqliteStore.kt`, `DesktopSessionStore.kt`, `DesktopMarkdownUtils.kt`, `DesktopMainScreen.kt`, `DesktopNotebookThumbnail.kt`, `DesktopTheme.kt`) + `desktop/src/main/resources/folio-notes-icon.png`.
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
- **Live Sync & Supabase Realtime:** Working on both Android (`AndroidSyncCoordinator`) and Desktop (`DesktopAppController`) via shared `SupabaseRealtimeListener` (`OkHttp` WebSocket subscribed to `public.sync_change_log` INSERT events). Triggers: 2.5s debounce after any local edit (notes, notebooks, covers, tags, reminders), app start, foreground/window focus, network return, Realtime push signal (500ms coalesce -> `SyncEngine`), and 60s foreground + 15-min Android WorkManager periodic fallbacks. Open editors refresh live on remote pull without overwriting unsaved local typing. Both apps display "Last synced" and any sync error.
- **Linux Mint Desktop App (`:desktop`):** Working — 3-pane Compose Multiplatform Desktop UI (Sidebar with Android-matching 28dp notebook cover thumbnails, Notebooks Cover Grid matching Android's `0.82f` aspect ratio & scrim, Add/Change/Remove cover editor, Note List with FTS5 search & sort, Markdown Editor with 1-tap Tasks strip, formatting bar, Info/TOC/Backlinks panel, Reminders panel, Supabase Auth & periodic sync, Dark/Light theme, `Ctrl+N`/`Ctrl+S` shortcuts).
- **Notebook Cover Image Binary Sync:** Working (`CoverThumbnailSpec.kt` shared constants/paths in `:shared`, `SupabaseHttpSyncBackend.uploadCover`/`downloadCover` against private `folio-media` bucket scoped to `{userId}/covers/`, `SyncEngine` auto-uploads existing phone covers & downloads/caches remote covers offline on PC and Android without ever deleting local cover files). Requires creating private bucket `folio-media` + Storage RLS policy in Supabase Dashboard for live cloud cover transfer.
- **Reminders (Android & Linux Mint Desktop):** Working — Android (`ReminderEntity` + `AlarmManager`); Desktop (`DesktopSqliteStore` create/edit/snooze/complete/delete + atomic `claimReminderForDesktopFire`, `CinnamonNotificationDispatcher` via `notify-send --action=default="Open Note" --wait` + `gdbus` fallback, `DesktopIpcServer` + `--open-note <noteId>` focus/launch, `DesktopReminderScheduler` with OS `FileLock` + atomic DB claim to prevent double-firing, headless `--daemon` mode + `systemd --user` service `folio-notes-daemon.service` shipped in `.deb` with login autostart).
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
- **[Verified in code] Minor Compose deprecation warnings:** `Icons.Rounded.MergeType`, `Icons.Rounded.Sort`, and `Modifier.menuAnchor()` emit deprecation warnings during Kotlin compilation.
- **[Pending user setup] Live binary cover Storage & Realtime SQL:** Live cover image binary transfer requires creating the private `folio-media` bucket + Storage RLS policy in Supabase Dashboard; instant `<10s` Realtime push requires running `alter publication supabase_realtime add table public.sync_change_log;` in Supabase SQL Editor.
- **[Unverified visually in headless session] Packaged `.deb` GUI rendering:** Verified clean startup, SQLite init, and live HTTPS sync from `/tmp` on `folio-notes_1.0.0-1_amd64.deb`, but interactive Cinnamon GUI rendering needs visual check on your desktop.

## 9. DECISIONS AND WHY
- **Android native (Kotlin + Compose) over React Native:** Explicit user choice.
- **Room `@Fts4` + fallback `LIKE` search:** Runs 100% offline with zero network latency; fallback prevents crashes on malformed FTS syntax characters.
- **Internal `filesDir/covers/` copy for notebook cover images:** Gallery `content://` URIs expire across app restarts; copying to app-private storage keeps thumbnails reliable without extra storage permissions.
- **Non-destructive Room `MIGRATION_1_2`:** Preserves user notes/notebooks when upgrading from DB v1 to v2.
- **Personal-use scope:** Excluded Play Billing/50-note paywall, Spaces, biometric lock, attachments, and desktop/iOS apps (documented in `replica/recon.md` and `replica/features.csv`).

## 10. REGRESSION CHECKLIST
1. `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew :shared:test :desktop:test :app:testDebugUnitTest` -> Expect **39 / 39 offline tests passing** (`SyncEngineTest` 9 + `DesktopReminderDaemonTest` 4 + `DesktopSyncAndDbTest` 3 + `MarkdownParserTest` 6 + `FlowsE2ETest` 9 + `Milestone1SyncAndMigrationTest` 5 + `ReminderPickerAndSyncTest` 3; `liveSupabaseSyncEngineRoundTrip_whenEnabled` skipped unless `RUN_LIVE_SUPABASE_GATE=true`, giving **40 / 40** when enabled).
2. `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew :app:assembleDebug :desktop:packageDeb` -> Expect `BUILD SUCCESSFUL` and updated `app/build/outputs/apk/debug/app-debug.apk` + `desktop/build/compose/binaries/main/deb/folio-notes_1.0.0-1_amd64.deb` (including `/usr/lib/systemd/user/folio-notes-daemon.service`).
3. `python3 /home/unss/.gemini/config/skills/replica-design/contrast.py replica/design/tokens.json` -> Expect `34 pairs, 0 failing AA`.
4. `python3 /home/unss/.gemini/config/skills/replica-diff/parity.py replica/features.csv` -> Expect `>= 89.0 / 100` (20+ of 22 must-haves).
5. `graphify update .` -> Expect clean incremental graph rebuild after code edits.

## 11. CHANGELOG
- `2026-12-28`: **Fixed Android Reminder Delay (`setAlarmClock`) & Notification Tap-to-Open-Note** — Diagnosed ~3-minute delay from phone `dumpsys alarm` & `logcat` (`setExactAndAllowWhileIdle` hit Android/MIUI 9-minute Doze allow-while-idle throttling + closed-app background sync delay for PC-created reminders); switched `ReminderAlarmScheduler` to `AlarmManager.setAlarmClock` (exempt from Doze throttling & MIUI batching) with exact scheduled-vs-actual `FolioReminderTZ` fire delay logging; wired `ReminderAlarmReceiver` + `MainActivity` (`singleTop`, `onNewIntent`) + `MainAppShell` so tapping a notification opens that exact note (cold, background, or open) with Back returning to the note list, and shows `"This note was deleted."` instead of crashing on both Android and Desktop. Verified 39/39 offline tests passing and installed via wireless ADB (`192.168.100.22:43387`).
- `2026-12-28`: **Fixed Android vs Desktop 1-Hour Timezone Offset (Morocco `tzdata 2026b` vs `2026f`)** — Diagnosed root cause: Linux Mint & bundled JDK 17 have `tzdata 2026f` (`Africa/Casablanca` = `UTC+0`), whereas the Android phone has outdated `tzdata 2026b` (`Africa/Casablanca` = `+01:00`) with `auto_time=0` and manual clock set 1h behind real UTC so local clocks matched. Added dynamic `ServerClockSync` in `:shared` measuring `serverUtcMs - deviceUtcMs` from Supabase HTTP `Date` headers (zero hardcoded offsets, persists across restarts on Android, auto-resets to `0` when OS tzdata/clock is updated), wired into `SupabaseHttpSyncBackend`, `ReminderScheduleParser`, `ReminderAlarmScheduler`, `NoteEditorScreen`, `DesktopReminderScheduler`, and `DesktopMainScreen` with `FolioReminderTZ` diagnostic logs. Verified 39/39 offline tests passing and installed on phone via wireless ADB.
- `2026-12-28`: **Unified Desktop-Style Reminder Picker on Android** — Extracted `ReminderScheduleParser` (`YYYY-MM-DD HH:mm`, default `+1h`, past-time & format validation) into `:shared` for both Desktop and Android; replaced Android's clock-dial `TimePicker` and `DatePickerDialog` in `NoteEditorScreen.kt` with Desktop's exact layout (`Note Reminders` -> `Reminder title` -> `+15m`/`+1h`/`+1d` touch-friendly buttons -> `YYYY-MM-DD HH:mm` field -> `Schedule Reminder` button -> existing reminders list + `EditReminderDialog`), adapted for small screens & large font sizes (`verticalScroll`, `imePadding`, `FlowRow`, `48.dp+` buttons). Verified 38/38 offline tests passing and installed on phone via wireless ADB (`192.168.100.22:43387`).
- `2026-12-28`: **Android Custom Date & Time Reminder Picker** — Added Material 3 `DatePickerDialog` + `TimePicker` ("Pick date and time") alongside the `+15 min`, `+1 hour`, `+1 day` shortcuts in `NoteEditorScreen.kt` (following `DateFormat.is24HourFormat(context)`), inline past-time validation, per-reminder Edit button (updates same ID without duplicates, cancels old alarm, clears `snoozedUntil`, schedules new alarm, syncs), timezone-safe UTC-date/local-time conversion in `ReminderTimeUtils.kt`, and `POST_NOTIFICATIONS` / `SCHEDULE_EXACT_ALARM` permission prompts in `ReminderAlarmScheduler.kt` & `NoteEditorScreen.kt`. Verified 37/37 offline tests passing (`ReminderPickerAndSyncTest` 3/3) + rebuilt `app-debug.apk`.
- `2026-12-28`: **Milestone 3 complete — Linux Mint 22.1 Cinnamon Reminder Notifications & Background Daemon** — Added reminder edit & snooze (`+15m`, `+1h`, `Tomorrow 9:00 AM`) and atomic `claimReminderForDesktopFire()` in `DesktopSqliteStore`; added `CinnamonNotificationDispatcher` (`notify-send --action=default="Open Note" --wait` + `gdbus` fallback), `DesktopIpcServer` + `--open-note <noteId>`, `DesktopReminderScheduler` (OS `FileLock` + atomic SQLite claim for zero double-firing + missed-reminder catch-up), and headless `--daemon` mode (`DesktopDaemon`); packaged `usr/lib/systemd/user/folio-notes-daemon.service` + `default.target.wants` autostart symlink + `postinst`/`prerm` hooks inside `folio-notes_1.0.0-1_amd64.deb`; verified 34/34 offline tests passing and headless `--daemon` missed-reminder firing from `/tmp`.
- `2026-12-27`: **Fixed Packaged `.deb` Runtime Modules (`java.sql` crash)** — Added `modules("java.instrument", "java.sql", "jdk.unsupported", "jdk.crypto.ec")` under `nativeDistributions` in `desktop/build.gradle.kts` (from `:desktop:suggestRuntimeModules` + `jdk.crypto.ec` for HTTPS/TLS); rebuilt `folio-notes_1.0.0-1_amd64.deb`; verified packaged binary launches cleanly from `/tmp` with isolated XDG dirs, resolves Supabase config from `DesktopBuildConfig` without `local.properties`, signs in & syncs over HTTPS/TLS, and contains no `service_role` or test credentials.
- `2026-12-27`: **Live Real-Time Sync Across Android & Desktop** — Added shared `SupabaseRealtimeListener` (`OkHttp` WebSocket on `public.sync_change_log`) in `:shared`; added `AndroidSyncCoordinator` (2.5s post-edit debounce on all mutations, app start, `MainActivity.onStart()` foreground resume, `ConnectivityManager` network return, Realtime 500ms pull signal, 60s foreground + 15-min WorkManager fallback, auto JWT refresh, mutex-coalesced `runSync`); added matching live triggers + `WindowFocusListener` + network watcher on Desktop; made both Android `NoteEditorScreen` and Desktop `EditorPane` refresh live after remote pulls while never overwriting active unsaved typing; surfaced "Last synced" and `lastSyncError` in Android drawer/settings and Desktop status bar. Verified 30/30 offline tests passing + debug APK built.
- `2026-12-27`: **Desktop Notebook Thumbnails & Private Storage Cover Sync** — Shared visual constants & `{userId}/covers/` Storage path/hash helpers in `:shared` (`CoverThumbnailSpec.kt`); implemented binary cover upload/download in `SupabaseHttpSyncBackend` + `SyncEngine` + `RoomSyncStore` + `DesktopSqliteStore` (auto-uploads existing phone covers, caches locally on PC for offline viewing, supports add/change/remove on Desktop synced back to Android, never deletes existing cover files); matched Android's 28dp sidebar thumbnails, `0.82f` Notebooks Cover Grid, and `AutoStories` gradient fallback on Desktop (`DesktopNotebookThumbnail.kt`, `DesktopMainScreen.kt`). Verified 29/29 offline tests passing (including phone<->PC cover sync, offline edits, removal without file deletion, and User B Storage isolation).
- `2026-12-27`: **Live Supabase Gate Passed + Milestone 2 complete** — Added Section 15 explicit `GRANT`s for `authenticated` (and `REVOKE` from `anon`) in `replica/schema.sql`; verified live Supabase auth, token refresh, all 5 RPCs, idempotent retry, optimistic conflict, and full User B cross-user RLS isolation; built `:desktop` Linux Mint Compose Multiplatform Desktop app (`DesktopSqliteStore` with FTS5 + `SyncStore`, `DesktopSessionStore`, `DesktopAppController`, 3-pane `DesktopMainScreen`, `Main.kt`, `DesktopSyncAndDbTest`); verified 29/29 tests passing including live Kotlin `SyncEngine` round-trip.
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
1. **Commit Milestone 2/3 & Icon Changes** on `feat/Desktop-sync` once user finishes on-desktop visual QA (reinstall `.deb`, logout/login check, clicking a Cinnamon notification, and phone-to-PC reminder test).
2. Optional: Create private Storage bucket `folio-media` + Storage RLS policy in Supabase Dashboard for live cover image binary sync, and run `alter publication supabase_realtime add table public.sync_change_log;` for instant `<10s` Realtime sync.
