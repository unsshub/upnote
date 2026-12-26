package com.personal.notes.data.parser

import com.personal.notes.data.model.HeadingTocItem
import com.personal.notes.data.model.NoteStats
import com.personal.notes.data.model.NotebookEntity
import com.personal.notes.data.model.NotebookTreeNode

object MarkdownParser {
    private val FENCED_CODE_REGEX = Regex("```[\\s\\S]*?```")
    private val INLINE_CODE_REGEX = Regex("`[^`]+`")
    private val TAG_REGEX = Regex("(?<=^|[\\s(])#([A-Za-z0-9][A-Za-z0-9_-]{0,49})")
    private val WIKILINK_REGEX = Regex("\\[\\[([^\\]|]+)(?:\\|[^\\]]+)?]]")
    private val HEADING_REGEX = Regex("^(#{1,4})\\s+(.+)$")
    private val CHECKLIST_REGEX = Regex("^\\s*- \\[( |x|X)]\\s", RegexOption.MULTILINE)

    fun extractInlineTags(markdown: String): List<String> {
        val stripped = stripCode(markdown)
        return TAG_REGEX.findAll(stripped)
            .map { it.groupValues[1] }
            .distinctBy { it.lowercase() }
            .toList()
    }

    fun extractWikiLinks(markdown: String): List<String> {
        val stripped = stripCode(markdown)
        return WIKILINK_REGEX.findAll(stripped)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .toList()
    }

    fun hasChecklists(markdown: String): Boolean = CHECKLIST_REGEX.containsMatchIn(markdown)

    fun extractHeadings(markdown: String): List<HeadingTocItem> {
        val items = mutableListOf<HeadingTocItem>()
        var offset = 0
        var inCodeFence = false
        markdown.lines().forEachIndexed { idx, line ->
            if (line.trimStart().startsWith("```")) {
                inCodeFence = !inCodeFence
            } else if (!inCodeFence) {
                val match = HEADING_REGEX.matchEntire(line.trim())
                if (match != null) {
                    items += HeadingTocItem(
                        level = match.groupValues[1].length,
                        text = match.groupValues[2].trim(),
                        lineIndex = idx,
                        charOffset = offset,
                    )
                }
            }
            offset += line.length + 1
        }
        return items
    }

    fun computeStats(title: String, markdown: String): NoteStats {
        val combined = buildString {
            if (title.isNotBlank()) {
                append(title.trim())
                append("\n")
            }
            append(markdown)
        }.trim()
        if (combined.isEmpty()) {
            return NoteStats(words = 0, characters = 0, sentences = 0, paragraphs = 0)
        }
        val words = combined.split(Regex("\\s+")).count { it.isNotBlank() }
        val chars = combined.length
        val sentences = combined.split(Regex("[.!?]+\\s*")).count { it.isNotBlank() }
        val paragraphs = combined.split(Regex("\\n\\s*\\n")).count { it.isNotBlank() }
        return NoteStats(words = words, characters = chars, sentences = sentences, paragraphs = paragraphs)
    }

    fun buildExcerpt(markdown: String, maxChars: Int = 140): String {
        val cleaned = markdown
            .replace(FENCED_CODE_REGEX, " [code] ")
            .replace(Regex("(?m)^#{1,6}\\s+"), "")
            .replace(Regex("(?m)^\\s*- \\[( |x|X)]\\s+"), "☐ ")
            .replace(Regex("(?m)^\\s*[-*>]\\s+"), "")
            .replace(Regex("[*_~`]+"), "")
            .replace(WIKILINK_REGEX, "$1")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleaned.length <= maxChars) cleaned else cleaned.take(maxChars - 1).trimEnd() + "…"
    }

    fun wrapSelection(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        prefix: String,
        suffix: String = prefix,
        placeholder: String = "text",
    ): Pair<String, Int> {
        val start = selectionStart.coerceIn(0, text.length)
        val end = selectionEnd.coerceIn(start, text.length)
        val selected = text.substring(start, end)
        val inner = selected.ifEmpty { placeholder }
        val replacement = "$prefix$inner$suffix"
        val updated = text.replaceRange(start, end, replacement)
        val newCursor = start + prefix.length + inner.length
        return updated to newCursor
    }

    fun prefixCurrentLine(
        text: String,
        cursor: Int,
        linePrefix: String,
    ): Pair<String, Int> {
        val safeCursor = cursor.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (safeCursor - 1).coerceAtLeast(0))
            .let { if (it == -1) 0 else it + 1 }
        val updated = text.substring(0, lineStart) + linePrefix + text.substring(lineStart)
        return updated to (safeCursor + linePrefix.length)
    }

    fun findAllMatchOffsets(text: String, query: String): List<IntRange> {
        if (query.isBlank()) return emptyList()
        val lowerText = text.lowercase()
        val lowerQuery = query.lowercase()
        val results = mutableListOf<IntRange>()
        var idx = lowerText.indexOf(lowerQuery)
        while (idx >= 0) {
            results += idx until (idx + lowerQuery.length)
            idx = lowerText.indexOf(lowerQuery, startIndex = idx + lowerQuery.length)
        }
        return results
    }

    fun wouldCreateNotebookCycle(
        notebooks: List<NotebookEntity>,
        notebookId: String,
        proposedParentId: String?,
    ): Boolean {
        if (proposedParentId == null) return false
        if (proposedParentId == notebookId) return true
        val byId = notebooks.associateBy { it.id }
        var cursor: String? = proposedParentId
        var steps = 0
        while (cursor != null && steps < 64) {
            if (cursor == notebookId) return true
            cursor = byId[cursor]?.parentId
            steps++
        }
        return false
    }

    fun buildNotebookTree(
        notebooks: List<NotebookEntity>,
        countsByNotebook: Map<String, Int>,
        collapsedIds: Set<String> = emptySet(),
    ): List<NotebookTreeNode> {
        val childrenByParent = notebooks.groupBy { it.parentId }
        val result = mutableListOf<NotebookTreeNode>()

        fun visit(parentId: String?, depth: Int) {
            val children = childrenByParent[parentId].orEmpty()
                .sortedWith(compareBy<NotebookEntity> { it.sortOrder }.thenBy { it.name.lowercase() })
            for (nb in children) {
                val hasKids = !childrenByParent[nb.id].isNullOrEmpty()
                result += NotebookTreeNode(
                    notebook = nb,
                    depth = depth,
                    noteCount = countsByNotebook[nb.id] ?: 0,
                    hasChildren = hasKids,
                )
                if (hasKids && nb.id !in collapsedIds) {
                    visit(nb.id, depth + 1)
                }
            }
        }
        visit(null, 0)
        return result
    }

    private fun stripCode(markdown: String): String =
        markdown.replace(FENCED_CODE_REGEX, " ").replace(INLINE_CODE_REGEX, " ")
}
