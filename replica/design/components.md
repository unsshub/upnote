# Component Specs: UpNote Clone (Android — Jetpack Compose / Material 3)

All components consume tokens from [tokens.json](file:///home/unss/upnote/replica/design/tokens.json) via [ThemeTokens.kt](file:///home/unss/upnote/replica/design/ThemeTokens.kt). Icons use Material Symbols Rounded (`androidx.compose.material:material-icons-extended`). Touch targets are minimum `48dp x 48dp`.

---

```
Button
  variants  primary, secondary, ghost, danger
  sizes     sm 36dp, md 44dp, lg 48dp (touch target always >= 48dp)
  states    default, pressed, focused (2dp accent ring), disabled (38% alpha), loading (spinner + preserved semantics)
  tokens    primary: bg accent, text on-accent, radius md (12dp), font sm/600
            secondary: bg surface-elevated, text text, border 1dp border
            ghost: bg transparent, text accent
            danger: bg danger, text on-danger
  a11y      Role.Button, contentDescription when icon-only, loading announces "Loading, <label>"
  used on   S01, S10, S11, S13
```

```
FAB (CreateNoteFab)
  variants  standard (56dp), extended (optional on tablet)
  sizes     56dp x 56dp
  states    default, pressed, focused, hidden-on-scroll (scale + fade 200ms)
  tokens    bg accent, icon on-accent, radius lg (16dp), elevation 3dp
  a11y      contentDescription = "New note", Role.Button
  used on   S03
```

```
TopAppBar
  variants  list, editor, search, settings, contextual-multiselect
  sizes     height 56dp, horizontal padding 8dp, icon buttons 48dp
  states    default (flat bg), scrolled (surface tint + 1dp border bottom), focus-hidden (Focus Mode in S04)
  tokens    bg bg (scrolled: surface), text text, icons text-muted / accent
  a11y      title marked heading(), back/drawer icons have explicit contentDescription
  used on   S03, S04, S08, S13, S14, S15, S16
```

```
NavigationDrawer
  variants  modal drawer (phone), permanent rail/drawer (tablet >= 840dp)
  sizes     width 304dp, section header height 36dp
  states    collapsed, expanded, syncing, offline
  tokens    bg surface, divider border, active pill accent @ 12% alpha with accent text
  a11y      paneTitle = "Navigation menu", swipe-to-dismiss, Escape key closes on hardware keyboard
  used on   S02
```

```
TreeItem
  variants  system-filter, quick-access-note, notebook (nested, 16dp indent per level), tag
  sizes     min height 44dp (touch target 48dp), icon 20dp, chevron 20dp
  states    default, selected, expanded, collapsed, hidden (muted tag), long-pressed
  tokens    selected: bg accent@12%, text accent; default: text text, count badge text-muted xs
  a11y      stateDescription = "Expanded"/"Collapsed" for parent notebooks; long-click label = "Manage item"
  used on   S02, S09
```

```
NoteCard
  variants  comfortable-list (title + 2-line excerpt + date + tags), compact-list (title + date), grid-card (2-col phone / 3-col tablet)
  sizes     padding 16dp (list) / 12dp (grid), gap 8dp
  states    default, pinned (pin badge), selected (accent border + checkmark), trashed (deleted timestamp), unsynced (warning dot)
  tokens    bg surface (grid) / bg with 1dp border divider (list), title base/600 text, excerpt sm text-muted, meta xs text-muted, radius md
  a11y      combined semantics (title + date + pinned/unsynced status); long-press enters multi-select
  used on   S03, S08, S13
```

```
RichTextCanvas
  variants  normal, focus-mode, typewriter-mode, read-only (trash preview)
  sizes     max width 720dp centered, horizontal padding 20dp, bottom imePadding + 96dp scroll buffer
  states    empty (placeholder "Title" / "Start writing..."), reading, editing, search-highlighted (highlight-yellow)
  tokens    bg bg, title display/700 text, body base (user-configured font/size/lineHeight) text, code block bg surface + mono font + radius sm
  a11y      proper IME action/next from title to body, checklists expose ToggleableState for TalkBack
  used on   S04, S13
```

```
FormattingToolbar
  variants  horizontal scrollable keyboard accessory bar + expandable sub-row (headings, colors/highlights)
  sizes     height 48dp, tool buttons 40dp visual / 48dp touch target
  states    default, active-format (accent tint pill), disabled (read-only), sub-picker-open
  tokens    bg surface, top border 1dp border, active bg accent@16% icon accent, inactive icon text-muted
  a11y      toggleable Role.Checkbox/Button with contentDescription ("Bold", "Checklist", "Highlight", etc.)
  used on   S04
```

```
ModalBottomSheet
  variants  note-actions (S05), info-and-toc (S06), notebook-picker (S09), tag-actions (S11), sort-and-filter (S12)
  sizes     top radius sheet (24dp), drag handle 32dp x 4dp, max height 85% viewport
  states    collapsed, expanded, scrollable content
  tokens    bg surface, drag handle border-input, section header xs/600 text-muted, divider border
  a11y      focus trapped inside sheet, scrim dismisses, TalkBack announces sheet title on open
  used on   S05, S06, S09, S11, S12
```

```
Dialog
  variants  text-input (create/edit notebook, rename tag), confirmation (delete tag, empty trash, permanent delete)
  sizes     min width 280dp, max width 400dp, padding 24dp
  states    default, validation-error (danger helper text), loading (disabled actions + progress)
  tokens    bg surface, radius lg (16dp), elevation 8dp, title lg/600 text, body sm text-muted
  a11y      alertDialog semantics, auto-focus text field on open, Enter submits when valid
  used on   S10, S11, S13
```

```
SearchBar
  variants  global-search (top bar in S08), in-note-overlay (floating bar in S07)
  sizes     height 48dp, radius pill (global) / md (in-note)
  states    empty, active/typing, has-query (clear X button), no-matches (in-note counter 0/0)
  tokens    bg surface-elevated, text text, placeholder text-muted, border 1dp border-input when focused
  a11y      imeAction = Search, liveRegion announcement of match count ("3 of 12 matches")
  used on   S07, S08
```

```
FilterChip
  variants  toggle-filter (Title only, Unsynced, To-Do), inline-tag-chip, notebook-chip
  sizes     height 32dp visual (48dp touch target), radius sm (6dp) or pill
  states    unselected, selected, focused, disabled
  tokens    unselected: bg surface, border 1dp border, text text-muted
            selected: bg accent@14%, border 1dp accent, text accent
  a11y      Role.Checkbox / selected semantics
  used on   S04, S08, S12
```

```
SyncStatusBadge
  variants  synced, syncing, pending-offline, error
  sizes     icon 18dp + optional xs label
  states    static, rotating spinner (syncing)
  tokens    synced: success; syncing: accent; pending: warning; error: danger
  a11y      contentDescription describes exact state ("All notes synced", "3 notes waiting to sync")
  used on   S02, S03, S14
```

```
EmptyState
  variants  no-notes, empty-notebook, no-search-results, empty-trash
  sizes     centered column, icon 48dp, max width 280dp, vertical gap 12dp
  states    default (with optional primary CTA button)
  tokens    icon text-muted, title lg/600 text, subtitle sm text-muted
  a11y      clear heading + actionable button label
  used on   S03, S08, S13
```

```
Snackbar
  variants  info (copied as Markdown), undo-action (moved to Trash), error (sync failed + Retry)
  sizes     min height 48dp, margin 16dp above FAB/toolbar
  states    visible (auto-dismiss 4s, longer with action), dismissed
  tokens    bg text (dark surface in dark mode), text bg, action text accent (high-contrast variant)
  a11y      liveRegion = Polite, action button >= 48dp touch target
  used on   S03, S04, S13
```

```
ColorSwatchPicker
  variants  accent-color (S15), notebook-cover (S10), editor-text/highlight-color (S04)
  sizes     swatch circle 36dp (48dp touch target), gap 8dp
  states    unselected, selected (2dp outer ring + checkmark icon), focused
  tokens    ring accent, checkmark contrasting icon
  a11y      each swatch has human color name ("Indigo", "Emerald", "Amber", "Rose") + selected state
  used on   S04, S10, S15
```
