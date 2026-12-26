# Architecture: UpNote Clone (Android native — Kotlin / Jetpack Compose)

## Stack

| layer | choice | why |
| --- | --- | --- |
| mobile app | Kotlin + Jetpack Compose + Material 3 | Native Android performance, smooth keyboard/IME formatting toolbar, reactive UI |
| navigation | Navigation Compose (type-safe routes) | Single-activity navigation across all 16 screens with deep-link support |
| local database | Room (SQLite + FTS5) | Offline-first source of truth, reactive `Flow` queries, instant local full-text search |
| preferences | Jetpack DataStore (Preferences) | Async, type-safe reactive store for themes, fonts, spacing, and sort order |
| DI & async | Hilt + Coroutines / StateFlow | Standard Android DI and structured concurrency with lifecycle awareness |
| background jobs | Android WorkManager | Battery-aware, network-constrained delta sync (`NetworkType.CONNECTED`) |
| cloud database | Postgres on Supabase | Managed Postgres, free tier fits personal use, built-in Row Level Security (RLS) |
| cloud auth | Supabase Auth (Email + Google) | Integrates directly with Postgres `auth.uid()` RLS policies; zero custom auth server |
| cloud API client | `supabase-kt` (PostgREST + Auth) | Direct typed RPC/PostgREST access from Kotlin without building or hosting a separate backend |
| payments / email | None (personal use) / Supabase Auth emails | No monetization paywall needed; Supabase handles verification & password reset emails |

One cloud database (Supabase Postgres), one local database (Room SQLite). No custom backend server, no microservices.

## Schema

Cloud tables: **8** (`profiles`, `notebooks`, `notes`, `note_notebooks`, `tags`, `note_tags`, `note_links`, `user_preferences`).
Access rules: **Postgres Row Level Security (RLS)** on every table (`auth.uid() = user_id`).

Full SQL migration: [schema.sql](file:///home/unss/upnote/replica/schema.sql).

### Local Room mirror (offline-first)
The Android app mirrors the 8 cloud tables in Room with two local-only additions:
1. `sync_status` column (`SYNCED | PENDING | CONFLICT`) + `base_version` integer on `notes`, `notebooks`, and `tags` to power the **Unsynced** filter (`S02`/`S03`) and safe conflict detection.
2. `notes_fts` (`@Fts5`) virtual table indexing `title` and `content_markdown` for sub-10ms offline search (`S08`).

### Key database constraints
- **No circular notebooks**: `notebooks_no_self_parent` check constraint + `prevent_notebook_cycle()` trigger prevents `A -> B -> A` loops.
- **Case-insensitive unique tags**: `unique index tags_user_lower_name_uidx on tags (user_id, lower(name)) where is_deleted = false`.
- **Trash/delete consistency**: check constraints guarantee `trashed_at` and `deleted_at` are set if and only if their boolean flags are true.
- **No self-backlinks**: `note_links_no_self_link` check constraint (`source_note_id <> target_note_id`).

## API

Every user action writes to **Room first** (instant UI), then `SyncWorker` syncs deltas to Supabase PostgREST / RPC using the user's JWT.

| method path | does | who | input | output | flow |
| --- | --- | --- | --- | --- | --- |
| `POST /auth/v1/signup` | Create account | public | `email, password` | session JWT + user | F08 |
| `POST /auth/v1/token?grant_type=password` | Sign in | public | `email, password` | session JWT + user | F08 |
| `POST /auth/v1/logout` | Sign out | authed | bearer JWT | 204 | F08 |
| `POST /rest/v1/rpc/pull_changes` | Pull all changed entities & tombstones since last sync | authed | `{ since_ts }` | `{ server_time, notebooks, notes, tags, note_notebooks, note_tags, note_links, preferences }` | F08 |
| `POST /rest/v1/notes` (upsert) | Push created/edited/pinned/trashed note | authed | `NoteDto` (with `version`) | upserted `NoteDto` | F01, F04, F06, F08 |
| `DELETE /rest/v1/notes?id=eq.{id}` | Hard-purge a trashed note (or mark `is_deleted=true` tombstone) | authed | `id` | 204 | F06 |
| `POST /rest/v1/notebooks` (upsert) | Create, rename, nest, re-order, or soft-delete notebook | authed | `NotebookDto` | upserted `NotebookDto` | F02, F09, F08 |
| `POST /rest/v1/note_notebooks` | Assign note to notebook(s) | authed | `[{ note_id, notebook_id, user_id }]` | 201 | F02 |
| `DELETE /rest/v1/note_notebooks?note_id=eq.{n}&notebook_id=eq.{b}` | Remove note from notebook | authed | `note_id, notebook_id` | 204 | F02 |
| `POST /rest/v1/tags` (upsert) | Create, rename, hide, or soft-delete tag | authed | `TagDto` | upserted `TagDto` | F02, F08 |
| `POST /rest/v1/note_tags` / `DELETE /rest/v1/note_tags?note_id=eq.{n}` | Replace derived inline `#tag` links for a note | authed | `[{ note_id, tag_id, user_id }]` | 201 / 204 | F02 |
| `POST /rest/v1/note_links` / `DELETE /rest/v1/note_links?source_note_id=eq.{n}` | Replace derived `[[` backlink edges for a note | authed | `[{ source_note_id, target_note_id, user_id }]` | 201 / 204 | F05 |
| `POST /rest/v1/user_preferences` (upsert) | Sync theme, accent, typography, and sort preferences | authed | `UserPreferencesDto` | upserted `UserPreferencesDto` | F07, F08 |

*Note:* Global search (`F03`), in-note search (`S07`), and Heading TOC / word counts (`F05`/`S06`) run **100% locally** on Room + SQLite FTS5 with zero network calls.

Webhooks in: none.  Webhooks out: none.
Jobs:
- `SyncWorker` (Android WorkManager): runs debounced (2s after local edit), immediately on pull-to-refresh (`S03`), and periodically every 15 min when `NetworkType.CONNECTED` — pushes `PENDING` local rows and calls `pull_changes(last_synced_at)`.
- `LocalBackupExport` (on-demand coroutine in `S14`): exports all local notes & notebooks to a user-selected folder (Storage Access Framework) as `.md` files + metadata `.json`.

## The parts that bite

- **Time zones**: Store all timestamps in UTC (`Instant` / epoch millis in Room, `timestamptz` in Postgres). Convert to `ZoneId.systemDefault()` only in the UI layer when formatting dates.
- **Offline & sync conflicts**: Never silently overwrite a note edited on two devices. Compare `note.base_version` against server `version`: if server is newer and content differs, save the remote version as the primary note and duplicate the local edit as `"<Title> (Conflict Copy — <date>)"` marked `PENDING` so zero user text is ever lost.
- **Idempotency**: Clients generate UUIDv4 primary keys (`UUID.randomUUID()`) offline before syncing. All pushes use `UPSERT` on `id`, so retrying a dropped network request never creates duplicate notes or notebooks.
- **Deletions across devices**: Permanent deletes set `is_deleted = true, deleted_at = now()` tombstones in Postgres so other offline devices learn to remove the row on their next `pull_changes`.
- **Rich-text + Markdown editor IME quirks**: Android keyboards (Gboard, SwiftKey) use composing regions for autocorrect and swipe typing. Mutating `TextFieldValue` mid-composition breaks cursor position. Use Compose `TextFieldState` / `OutputTransformation` (or debounced AST styling that never rewrites active composing spans) and keep Markdown as the canonical stored string.
- **Derived `#tag` and `[[link]]` indexing**: Parse inline `#tags` and `[[noteId|Title]]` on a background coroutine (debounced 300ms after typing stops and on note exit), updating `note_tags` and `note_links` inside a single Room `@Transaction`.
- **Search performance**: Use SQLite FTS5 (`MATCH`) with prefix queries (`term*`), quoted exact phrases, and a joined `note_tags` filter for `#tag` tokens; exclude `is_trashed = 1` by default.
- **Local-only to Signed-in migration**: When a user starts offline (`user_id = null`) and later signs in (`S01`), stamp all local rows with `auth.uid()` and mark them `PENDING` inside one Room transaction before triggering the first `SyncWorker` run.

## Build order

1. **Vertical slice (proves the stack)**
   - Screens: `S02` (minimal drawer: All Notes), `S03` (note list + FAB), `S04` (plain auto-saving editor).
   - Tables: Room `notes` + `notes_fts`.
   - Routes: local Room repository only (no cloud yet).
   - Done when: you can launch the app, tap FAB, type a note, kill the app, reopen it, and see the note persisted.

2. **Must-haves (by area)**
   - **2a. Editor core**: formatting toolbar, live Markdown shortcuts, checklists, text/highlight colors, code blocks, undo/redo (`S04`, `S05`).
   - **2b. Notebooks & Tags**: nested notebook tree + cycle guard, multi-notebook picker, inline `#tag` parser, tag rename/hide/delete, system views (`S02`, `S09`, `S10`, `S11`; tables `notebooks`, `note_notebooks`, `tags`, `note_tags`).
   - **2c. Search, Organization & Trash**: FTS5 global search (`"phrase"`, `#tag`, title-only), Pin, Quick Access, Sort & Layout sheet, Trash restore/purge (`S03`, `S08`, `S12`, `S13`).
   - **2d. Appearance & Editor Settings**: Material 3 Light/Dark/System themes, accent picker, font family/size/spacing (`S14`, `S15`, `S16`; DataStore + `user_preferences`).
   - **2e. Cloud Auth & Delta Sync**: Apply [schema.sql](file:///home/unss/upnote/replica/schema.sql) to Supabase, wire `S01` auth + `SyncWorker` (`pull_changes` + upserts + conflict copy + Unsynced filter).

3. **Should-haves**
   - Focus Mode & Typewriter Mode (`S04`, `S16`).
   - `[[` internal note linking + Info/TOC/Backlinks sheet (`S04`, `S06`; table `note_links`).
   - In-note search bar (`S07`).
   - Multi-select batch actions (`S03`, `S05`), Copy/Paste as Markdown, notebook covers, completed to-do styling, local JSON/Markdown export & import (`S14`).

4. **Could-haves**
   - Collapsible heading sections, tables, saved searches, Jetpack Glance home widget, Android Share-to-app intent receiver.
