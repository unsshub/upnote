package com.personal.notes

import com.personal.notes.data.model.NotebookEntity
import com.personal.notes.data.parser.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun extractsInlineTagsAndIgnoresCodeBlocks() {
        val md = """
            Working on #android and #Jetpack_Compose today.
            ```kotlin
            val ignored = "#notATag"
            ```
            Also `#inline_ignored` and duplicate #Android.
        """.trimIndent()

        val tags = MarkdownParser.extractInlineTags(md)
        assertEquals(listOf("android", "Jetpack_Compose"), tags)
    }

    @Test
    fun extractsWikiLinksAndHeadings() {
        val md = """
            # Main Heading
            See [[Weekly Plan]] and [[Reading List|Books]].
            ## Sub Section
            - [ ] Task one
        """.trimIndent()

        assertEquals(listOf("Weekly Plan", "Reading List"), MarkdownParser.extractWikiLinks(md))
        val headings = MarkdownParser.extractHeadings(md)
        assertEquals(2, headings.size)
        assertEquals(1, headings[0].level)
        assertEquals("Main Heading", headings[0].text)
        assertEquals(2, headings[1].level)
        assertEquals("Sub Section", headings[1].text)
        assertTrue(MarkdownParser.hasChecklists(md))
    }

    @Test
    fun preventsCircularNotebookNesting() {
        val root = NotebookEntity(id = "a", parentId = null, name = "Root")
        val child = NotebookEntity(id = "b", parentId = "a", name = "Child")
        val grandChild = NotebookEntity(id = "c", parentId = "b", name = "GrandChild")
        val all = listOf(root, child, grandChild)

        assertTrue(MarkdownParser.wouldCreateNotebookCycle(all, "a", "a"))
        assertTrue(MarkdownParser.wouldCreateNotebookCycle(all, "a", "c"))
        assertFalse(MarkdownParser.wouldCreateNotebookCycle(all, "c", "a"))
        assertFalse(MarkdownParser.wouldCreateNotebookCycle(all, "b", null))
    }

    @Test
    fun wrapsSelectionAndFindsInNoteMatches() {
        val (wrapped, cursor) = MarkdownParser.wrapSelection("hello world", 6, 11, "**", "**")
        assertEquals("hello **world**", wrapped)
        assertEquals(13, cursor)

        val matches = MarkdownParser.findAllMatchOffsets("Note one, note two, NOTE three", "note")
        assertEquals(3, matches.size)
    }

    @Test
    fun buildsNestedNotebookTreeWithCollapse() {
        val root = NotebookEntity(id = "a", parentId = null, name = "Projects")
        val child = NotebookEntity(id = "b", parentId = "a", name = "Mobile")
        val counts = mapOf("a" to 2, "b" to 5)

        val expanded = MarkdownParser.buildNotebookTree(listOf(root, child), counts)
        assertEquals(2, expanded.size)
        assertEquals(0, expanded[0].depth)
        assertEquals(1, expanded[1].depth)

        val collapsed = MarkdownParser.buildNotebookTree(listOf(root, child), counts, collapsedIds = setOf("a"))
        assertEquals(1, collapsed.size)
    }

    @Test
    fun extractsAndTogglesChecklistItems() {
        val md = """
            ## Tasks
            - [ ] Buy milk
            - [x] Walk dog
        """.trimIndent()

        val items = MarkdownParser.extractChecklistItems(md)
        assertEquals(2, items.size)
        assertFalse(items[0].checked)
        assertEquals("Buy milk", items[0].text)
        assertTrue(items[1].checked)

        val toggled = MarkdownParser.toggleChecklistLine(md, items[0].lineIndex)
        assertTrue(MarkdownParser.extractChecklistItems(toggled)[0].checked)

        val (inserted, _) = MarkdownParser.toggleOrInsertChecklistAtCursor("Plain line", 5)
        assertEquals("- [ ] Plain line", inserted)

        val (checked, _) = MarkdownParser.toggleOrInsertChecklistAtCursor("- [ ] Plain line", 8)
        assertEquals("- [x] Plain line", checked)
    }
}
