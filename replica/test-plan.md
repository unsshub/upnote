# Test plan: Folio Notes (Android-native UpNote clone)

Build: `f47d353`  Date: 2026-12-26  Env: local Room SQLite (Robolectric) + Compose unit tests

| case | flow | type | steps | expected | auto | result |
| --- | --- | --- | --- | --- | --- | --- |
| F01-H1 | Create & format note | happy | Create note, set title + Markdown body with bold/checklist/`#tag`, save, reload from Room | Note persisted with excerpt, `hasTodos=true`, `syncStatus=PENDING` | unit/e2e | pass |
| F01-E1 | Create & format note | edge: emoji, accents & 60+ char title | Save note with `"🚀 Café résumé — " + 80 chars` | Stored verbatim, excerpt truncated cleanly with ellipsis | unit/e2e | pass |
| F01-E2 | Create & format note | edge: empty title & body | Create note with blank title and body | Saves without crash; renders `"Untitled"` in list | unit/e2e | pass |
| F01-N1 | Create & format note | negative: save nonexistent noteId | Call `saveNoteContent("missing-id", ...)` | Returns `null`, no crash or phantom row | unit/e2e | pass |
| F02-H1 | Nested notebooks & inline tags | happy | Create parent notebook + child notebook, assign note to both, add `#project` inline | Note appears in both notebooks and under `#project` tag | unit/e2e | pass |
| F02-E1 | Nested notebooks & inline tags | edge: rename tag across multiple notes | Rename `#project` to `#roadmap` | Inline `#project` rewritten to `#roadmap` in all tagged notes; sidebar count preserved | unit/e2e | pass |
| F02-E2 | Nested notebooks & inline tags | edge: hide/show tag in sidebar | Toggle `isHiddenInSidebar` on tag | Tag remains indexed on notes while hidden flag toggles | unit/e2e | pass |
| F02-N1 | Nested notebooks & inline tags | negative: invalid tag rename | Rename tag to `""` or `"bad tag!"` | Returns `Result.failure`, original tag untouched | unit/e2e | pass |
| F03-H1 | Global offline search | happy | Search by keyword, `"exact phrase"`, and `#tag` | Returns matching active notes only | unit/e2e | pass |
| F03-E1 | Global offline search | edge: title-only toggle | Search word that appears only in body with `titleOnly=true` | Excluded when `titleOnly=true`, included when `false` | unit/e2e | pass |
| F03-E2 | Global offline search | edge: trashed notes excluded | Move matching note to Trash, re-run search | Trashed note does not appear in search results | unit/e2e | pass |
| F03-N1 | Global offline search | negative: special FTS characters (`*`, `"`, `:`, `-`) | Search `C++ (test): "unclosed` | No SQLite FTS syntax crash; falls back gracefully | unit/e2e | pass |
| F04-H1 | Pin & Quick Access | happy | Pin note + add to Quick Access | Pinned note sorts above newer unpinned note; appears in Quick Access list | unit/e2e | pass |
| F04-E1 | Pin & Quick Access | edge: trash a Quick Access note | Move starred note to Trash | `isQuickAccess` cleared so trashed note leaves Quick Access | unit/e2e | pass |
| F05-H1 | Bi-directional `[[links]]` & TOC | happy | Note A links `[[Note B]]`; Note A has H1/H2 headings | Note B's `observeBacklinks` returns Note A; TOC returns H1 & H2 offsets | unit/e2e | pass |
| F05-E1 | Bi-directional `[[links]]` & TOC | edge: self-link `[[Note A]]` | Note A references its own title | Self-link ignored (no self-backlink row) | unit/e2e | pass |
| F05-E2 | Bi-directional `[[links]]` & TOC | edge: remove link from Note A | Edit Note A to remove `[[Note B]]` | Backlink removed from Note B | unit/e2e | pass |
| F06-H1 | Soft-delete to Trash & restore | happy | Move note to Trash, verify in Trash, restore it | Leaves All Notes when trashed; returns with notebook & tag links intact on restore | unit/e2e | pass |
| F06-E1 | Soft-delete to Trash & restore | edge: Empty Trash | Trash 2 notes, keep 1 active, call `emptyTrash()` | Trashed notes permanently deleted; active note untouched | unit/e2e | pass |
| F07-H1 | Theme & editor preferences | happy | Update theme mode, accent hex, font family, font size, layout, sort | DataStore persists and emits updated `UserPreferences` | unit/e2e | pass |
| F07-E1 | Theme & editor preferences | edge: out-of-range font size / line spacing | Pass `fontSizeSp=99`, `lineSpacing=10f` | Clamped safely to `[12, 28]` and `[1.0f, 2.5f]` | unit/e2e | pass |
| F08-H1 | Sign in & offline-first sync | happy | Create notes offline (`PENDING`), sign in with email, run sync | Local notes stamped with `userId`, marked `SYNCED`, `lastSyncedAt` updated | unit/e2e | pass |
| F08-N1 | Sign in & offline-first sync | negative: sync while signed out | Call `runSync()` with no signed-in account | Returns error `"Sign in to sync your notes"`, notes remain `PENDING` | unit/e2e | pass |
| F09-H1 | Create & nest notebooks | happy | Create Root -> Child -> Grandchild; delete Child | Grandchild detached to top level (`parentId=null`), Root intact | unit/e2e | pass |
| F09-N1 | Create & nest notebooks | negative: circular parent or empty name | Attempt to set Root's parent to Grandchild, or name `""` | Both rejected with `Result.failure` | unit/e2e | pass |
| M01 | Manual device/emulator click-through | manual | Install `app-debug.apk` on Android phone/emulator: verify IME keyboard toolbar, TalkBack labels, dark mode contrast, pull-to-refresh gesture | Smooth keyboard toolbar, zero layout overlap at 360dp & tablet width | manual | needs device |
