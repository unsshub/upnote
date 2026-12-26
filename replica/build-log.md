# Build Log: Folio Notes (Android-native UpNote clone)

| ID | Screen | Date | Status | Missing / Notes | Harder than expected |
| --- | --- | --- | --- | --- | --- |
| S01 | Welcome / Auth | 2026-12-26 | partial | Validation, offline bypass, and sync trigger work; live Supabase Auth call wired in `/replica-backend` | — |
| S02 | Navigation Drawer | 2026-12-26 | done | Quick Access, System Filters, collapsible nested Notebooks, hideable Tags, Sync badge, Settings | Tree indentation + live note counts across nested notebooks |
| S03 | Note List | 2026-12-26 | done | List/Compact/Grid layouts, PullToRefresh sync, FAB, empty state, contextual multi-select (pin/merge/trash) | Balancing long-press single-note sheet vs multi-select mode |
| S04 | Note Editor | 2026-12-26 | done | Auto-save, live MarkdownVisualTransformation, interactive 1-tap checklist strip, 4-color highlight swatch bar, undo/redo, Focus/Typewriter modes, `[[` wikilink popup, Paste from Markdown | Avoiding IME composition glitches solved via OffsetMapping.Identity |
| S05 | Note Actions Sheet | 2026-12-26 | done | Pin, Quick Access, Assign Notebooks, Search in note, Focus Mode, Copy as Markdown, Duplicate, Trash | — |
| S06 | Note Info & TOC Sheet | 2026-12-26 | done | Created/updated timestamps, word/char/sentence/paragraph stats, clickable Heading TOC, incoming backlinks | Accurate char-offset mapping for heading jump |
| S07 | In-Note Search Bar | 2026-12-26 | done | Overlay bar with live match count and Prev/Next jump selection | — |
| S08 | Global Search | 2026-12-26 | done | Room FTS4 + fallback search, `"exact phrase"`, `#tag` filter, Title-only chip, recent searches | Room uses `@Fts4` by default on Android SQLite API 26+ (cleanly supports prefix & phrase queries) |
| S09 | Notebook Picker Sheet | 2026-12-26 | done | Multi-select nested notebook tree backed by `NoteNotebookCrossRef` | — |
| S10 | Create / Edit Notebook Dialog | 2026-12-26 | done | Name validation, parent nesting dropdown with cycle guard, cover color swatches, delete | Preventing circular parent chains cleanly in both UI and data layer |
| S11 | Tag Management Sheet | 2026-12-26 | done | Rename tag (rewrites inline `#tags` across notes), hide/show in sidebar, delete | Case-insensitive regex rewrite without touching code blocks |
| S12 | Sort & Filter Sheet | 2026-12-26 | done | Layout switcher (List/Compact/Grid) + sort by Updated/Created/Title persisted in DataStore | — |
| S13 | Trash Screen | 2026-12-26 | done | Trashed list, read-only preview sheet, Restore, Delete Permanently, Empty Trash confirm | — |
| S14 | Settings Home | 2026-12-26 | done | Account/Sync card, Appearance & Editor navigation, Markdown backup export | — |
| S15 | Appearance & Theme Settings | 2026-12-26 | done | Light/Dark/System mode, 5 WCAG AA accent presets, list density, live preview | — |
| S16 | Editor Settings | 2026-12-26 | done | Sans/Serif/Mono font family, font size & line spacing sliders, default heading, completed to-do style, Typewriter mode | — |

## Verification
- Debug APK compiled cleanly: `app/build/outputs/apk/debug/app-debug.apk`
- Unit tests passed: `MarkdownParserTest` (inline `#tag` extraction, `[[wikilink]]` & heading TOC parsing, checklist detection, circular notebook guard, selection wrapping, nested tree collapse).
- Note on screenshots: No Android emulator was attached during headless build, so `replica/clone-screens/` screenshots will be captured when running on an Android emulator or device during `/replica-test`.
