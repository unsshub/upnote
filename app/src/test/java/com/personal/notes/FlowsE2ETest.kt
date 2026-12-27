package com.personal.notes

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personal.notes.data.db.NotesDatabase
import com.personal.notes.data.model.FontFamilyChoice
import com.personal.notes.data.model.NoteFilterScope
import com.personal.notes.data.model.NoteListLayout
import com.personal.notes.data.model.SortDirection
import com.personal.notes.data.model.SortField
import com.personal.notes.data.model.SyncStatus
import com.personal.notes.data.model.ThemeMode
import com.personal.notes.data.parser.MarkdownParser
import com.personal.notes.data.prefs.PreferencesRepository
import com.personal.notes.data.repository.NotesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FlowsE2ETest {

    private lateinit var context: Context
    private lateinit var db: NotesDatabase
    private lateinit var prefs: PreferencesRepository
    private lateinit var repo: NotesRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NotesDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesRepository(context)
        repo = NotesRepository(db.notesDao(), prefs)
    }

    @After
    fun tearDown() {
        db.close()
    }

    // --- F01: Create & format note ---
    @Test
    fun f01_createFormatEmojiAndMissingNote() = runTest {
        // F01-H1
        val created = repo.createNote(
            title = "Sprint Notes",
            contentMarkdown = "## Goals\n- [ ] Ship v1 #android\n**Bold** text",
        )
        val reloaded = repo.getNoteById(created.id)
        assertNotNull(reloaded)
        assertEquals("Sprint Notes", reloaded!!.title)
        assertTrue(reloaded.hasTodos)
        assertEquals(SyncStatus.PENDING, reloaded.syncStatus)
        assertTrue(reloaded.excerpt.contains("Goals"))

        // F01-E1: emoji, accents, long title/body
        val longTitle = "🚀 Café résumé — " + "A".repeat(80)
        val longBody = "🎉 ".repeat(100)
        val saved = repo.saveNoteContent(created.id, longTitle, longBody)
        assertNotNull(saved)
        assertEquals(longTitle, saved!!.title)
        assertTrue(saved.excerpt.length <= 140)
        assertTrue(saved.excerpt.endsWith("…"))

        // F01-E2: empty note
        val empty = repo.createNote(title = "", contentMarkdown = "")
        assertEquals("", empty.title)
        assertEquals("", empty.excerpt)

        // F01-N1: nonexistent note
        assertNull(repo.saveNoteContent("does-not-exist", "x", "y"))
    }

    // --- F02: Nested notebooks & inline tags ---
    @Test
    fun f02_notebooksMultiAssignAndTagRenameHide() = runTest {
        // F02-H1
        val parent = repo.createOrUpdateNotebook(name = "Work", parentId = null, coverColor = "#3654D1").getOrThrow()
        val child = repo.createOrUpdateNotebook(name = "Q4", parentId = parent.id, coverColor = "#1B7A46").getOrThrow()
        val note = repo.createNote(title = "Launch", contentMarkdown = "Ship checklist #project", notebookId = parent.id)
        repo.setNotebooksForNote(note.id, setOf(parent.id, child.id))

        assertEquals(1, repo.observeNotes(NoteFilterScope.Notebook(parent.id, parent.name)).first().size)
        assertEquals(1, repo.observeNotes(NoteFilterScope.Notebook(child.id, child.name)).first().size)

        val tags = repo.observeTags().first()
        val projectTag = tags.find { it.name.equals("project", ignoreCase = true) }
        assertNotNull(projectTag)
        assertEquals(1, repo.observeNotes(NoteFilterScope.Tag(projectTag!!.id, projectTag.name)).first().size)

        // F02-E1: rename tag across notes
        val renameRes = repo.renameTag(projectTag.id, "roadmap")
        assertTrue(renameRes.isSuccess)
        val updatedNote = repo.getNoteById(note.id)!!
        assertTrue(updatedNote.contentMarkdown.contains("#roadmap"))
        assertFalse(updatedNote.contentMarkdown.contains("#project"))

        // F02-E2: hide tag from sidebar
        repo.toggleTagHidden(projectTag.id)
        assertTrue(repo.observeTags().first().first { it.id == projectTag.id }.isHiddenInSidebar)

        // F02-N1: invalid tag rename
        assertTrue(repo.renameTag(projectTag.id, "").isFailure)
        assertTrue(repo.renameTag(projectTag.id, "bad tag!").isFailure)
    }

    // --- F03: Global offline search ---
    @Test
    fun f03_globalSearchFtsPhraseTagTitleOnlyAndEdgeChars() = runTest {
        val n1 = repo.createNote(title = "Architecture Plan", contentMarkdown = "Offline first Room SQLite #tech")
        val n2 = repo.createNote(title = "Groceries", contentMarkdown = "Buy coffee beans and architecture magazine #home")

        // F03-H1: keyword, exact phrase, #tag
        assertEquals(2, repo.searchNotes("architecture", titleOnly = false).size)
        assertEquals(1, repo.searchNotes("\"coffee beans\"", titleOnly = false).size)
        assertEquals(1, repo.searchNotes("#tech", titleOnly = false).size)
        assertEquals(1, repo.searchNotes("architecture #tech", titleOnly = false).size)

        // F03-E1: title-only toggle
        val titleOnlyResults = repo.searchNotes("architecture", titleOnly = true)
        assertEquals(1, titleOnlyResults.size)
        assertEquals(n1.id, titleOnlyResults.first().id)

        // F03-E2: trashed notes excluded
        repo.moveNoteToTrash(n2.id)
        assertEquals(1, repo.searchNotes("architecture", titleOnly = false).size)

        // F03-N1: special FTS syntax characters must not crash
        val weirdResults = repo.searchNotes("C++ (test): \"unclosed *", titleOnly = false)
        assertTrue(weirdResults.isEmpty())
    }

    // --- F04: Pin & Quick Access ---
    @Test
    fun f04_pinAndQuickAccess() = runTest {
        val older = repo.createNote(title = "Older Pinned", contentMarkdown = "body")
        val newer = repo.createNote(title = "Newer Note", contentMarkdown = "body")
        repo.togglePin(older.id)
        repo.toggleQuickAccess(older.id)

        val all = repo.observeNotes(NoteFilterScope.AllNotes).first()
        assertEquals(older.id, all.first().id)
        assertEquals(newer.id, all.last().id)
        assertEquals(1, repo.observeQuickAccessNotes().first().size)

        // F04-E1: trashing clears Quick Access
        repo.moveNoteToTrash(older.id)
        assertTrue(repo.observeQuickAccessNotes().first().isEmpty())
    }

    // --- F05: Bi-directional [[links]] & TOC ---
    @Test
    fun f05_backlinksAndToc() = runTest {
        val target = repo.createNote(title = "Target Note", contentMarkdown = "Destination")
        val source = repo.createNote(
            title = "Source Note",
            contentMarkdown = "# Intro\nLinks to [[Target Note]] and self [[Source Note]].\n## Details",
        )

        // F05-H1 + F05-E1 (no self-link)
        val backlinks = repo.observeBacklinks(target.id).first()
        assertEquals(1, backlinks.size)
        assertEquals(source.id, backlinks.first().id)
        assertTrue(repo.observeBacklinks(source.id).first().isEmpty())

        val headings = MarkdownParser.extractHeadings(source.contentMarkdown)
        assertEquals(listOf("Intro", "Details"), headings.map { it.text })

        // F05-E2: removing link clears backlink
        repo.saveNoteContent(source.id, source.title, "No links anymore")
        assertTrue(repo.observeBacklinks(target.id).first().isEmpty())
    }

    // --- F06: Trash, restore, empty trash ---
    @Test
    fun f06_trashRestoreAndEmpty() = runTest {
        val nb = repo.createOrUpdateNotebook(name = "Personal", parentId = null, coverColor = "#3654D1").getOrThrow()
        val n1 = repo.createNote(title = "Keep Me", contentMarkdown = "keep #stay", notebookId = nb.id)
        val n2 = repo.createNote(title = "Delete Me", contentMarkdown = "bye")

        repo.moveNoteToTrash(n1.id)
        assertEquals(1, repo.observeTrashedNotes().first().size)
        assertEquals(1, repo.observeNotes(NoteFilterScope.AllNotes).first().size)

        // Restore preserves notebook link
        repo.restoreNoteFromTrash(n1.id)
        assertEquals(0, repo.observeTrashedNotes().first().size)
        assertEquals(1, repo.observeNotes(NoteFilterScope.Notebook(nb.id, nb.name)).first().size)

        // Empty trash tombstones trashed notes so deletion syncs and stays recoverable
        repo.moveNoteToTrash(n2.id)
        repo.emptyTrash()
        assertEquals(0, repo.observeTrashedNotes().first().size)
        val tombstoned = repo.getNoteById(n2.id)
        assertNotNull(tombstoned)
        assertTrue(tombstoned!!.isDeleted)
        assertNotNull(tombstoned.deletedAt)
        assertEquals(SyncStatus.PENDING, tombstoned.syncStatus)
        val kept = repo.getNoteById(n1.id)
        assertNotNull(kept)
        assertFalse(kept!!.isDeleted)
    }

    // --- F07: Theme & editor preferences ---
    @Test
    fun f07_preferencesAndClamping() = runTest {
        prefs.updateThemeMode(ThemeMode.DARK)
        prefs.updateAccentHex("#1B7A46")
        prefs.updateFontFamily(FontFamilyChoice.SERIF)
        prefs.updateFontSize(99) // clamped to 28
        prefs.updateLineSpacing(10f) // clamped to 2.5f
        prefs.updateListLayout(NoteListLayout.GRID)
        prefs.updateSort(SortField.TITLE, SortDirection.ASC)

        val current = prefs.preferences.first()
        assertEquals(ThemeMode.DARK, current.themeMode)
        assertEquals("#1B7A46", current.accentHex)
        assertEquals(FontFamilyChoice.SERIF, current.fontFamily)
        assertEquals(28, current.fontSizeSp)
        assertEquals(2.5f, current.lineSpacing, 0.01f)
        assertEquals(NoteListLayout.GRID, current.noteListLayout)
        assertEquals(SortField.TITLE, current.sortField)
        assertEquals(SortDirection.ASC, current.sortDirection)
    }

    // --- F08: Auth & offline-first sync ---
    @Test
    fun f08_offlineSyncAndSignedOutGuard() = runTest {
        val note = repo.createNote(title = "Offline Draft", contentMarkdown = "Written on plane")

        // F08-N1: signed out
        val signedOutRes = repo.runSync()
        assertNotNull(signedOutRes.error)
        assertEquals(SyncStatus.PENDING, repo.getNoteById(note.id)!!.syncStatus)

        // F08-H1: sign in & sync stamps userId and marks SYNCED
        val syncRes = repo.signInAndSync("me@example.com")
        assertNull(syncRes.error)
        assertEquals(1, syncRes.pushedCount)
        val synced = repo.getNoteById(note.id)!!
        assertEquals(SyncStatus.SYNCED, synced.syncStatus)
        assertEquals("me@example.com", synced.userId)
        assertNotNull(prefs.preferences.first().lastSyncedAt)
    }

    // --- F09: Nested notebook delete & cycle guard ---
    @Test
    fun f09_notebookHierarchyDeleteAndCycleGuard() = runTest {
        val root = repo.createOrUpdateNotebook(name = "Root", parentId = null, coverColor = "#3654D1").getOrThrow()
        val child = repo.createOrUpdateNotebook(name = "Child", parentId = root.id, coverColor = "#3654D1").getOrThrow()
        val grand = repo.createOrUpdateNotebook(name = "Grand", parentId = child.id, coverColor = "#3654D1").getOrThrow()

        // F09-N1: cycle & empty name
        assertTrue(repo.createOrUpdateNotebook(id = root.id, name = "Root", parentId = grand.id, coverColor = "#3654D1").isFailure)
        assertTrue(repo.createOrUpdateNotebook(name = "   ", parentId = null, coverColor = "#3654D1").isFailure)

        // F09-H1: deleting child detaches grandchild to top level
        repo.deleteNotebook(child.id)
        val remaining = repo.observeNotebooks().first()
        assertEquals(2, remaining.size)
        assertNull(remaining.first { it.id == grand.id }.parentId)

        // Notebook cover image path persistence
        val withCover = repo.createOrUpdateNotebook(
            id = root.id,
            name = "Root",
            parentId = null,
            coverColor = "#3654D1",
            coverImagePath = "/data/user/0/com.personal.notes/files/covers/cover_1.jpg",
        ).getOrThrow()
        assertEquals("/data/user/0/com.personal.notes/files/covers/cover_1.jpg", withCover.coverImagePath)
        val reloadedRoot = repo.observeNotebooks().first().first { it.id == root.id }
        assertEquals("/data/user/0/com.personal.notes/files/covers/cover_1.jpg", reloadedRoot.coverImagePath)
    }
}
