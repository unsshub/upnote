package com.personal.notes.desktop.data

import com.personal.notes.sync.SyncNotebookRecord

data class DesktopChecklistItem(
    val lineIndex: Int,
    val checked: Boolean,
    val text: String,
)

data class DesktopHeadingItem(
    val level: Int,
    val text: String,
    val lineIndex: Int,
)

data class DesktopNotebookTreeNode(
    val notebook: SyncNotebookRecord,
    val depth: Int,
    val noteCount: Int,
)

object DesktopMarkdownUtils {
    private val inlineTagRegex = Regex("""(?:^|[\s(])#([A-Za-z][A-Za-z0-9_/-]{0,48})""")
    private val wikiLinkRegex = Regex("""\[\[([^\]\n]{1,120})]]""")
    private val checklistRegex = Regex("""^\s*[-*]\s+\[([ xX])]\s+(.*)$""")
    private val headingRegex = Regex("""^(#{1,6})\s+(.+?)\s*$""")

    fun extractInlineTags(markdown: String): List<String> =
        inlineTagRegex.findAll(markdown)
            .map { it.groupValues[1].trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()

    fun extractWikiLinks(markdown: String): List<String> =
        wikiLinkRegex.findAll(markdown)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()

    fun extractChecklistItems(markdown: String): List<DesktopChecklistItem> =
        markdown.lines().mapIndexedNotNull { idx, line ->
            val m = checklistRegex.matchEntire(line) ?: return@mapIndexedNotNull null
            DesktopChecklistItem(
                lineIndex = idx,
                checked = m.groupValues[1].equals("x", ignoreCase = true),
                text = m.groupValues[2].trim(),
            )
        }

    fun hasTodos(markdown: String): Boolean =
        markdown.lines().any { checklistRegex.matches(it) }

    fun toggleChecklistLine(markdown: String, lineIndex: Int): String {
        val lines = markdown.lines().toMutableList()
        if (lineIndex !in lines.indices) return markdown
        val line = lines[lineIndex]
        val updated = when {
            line.contains("[ ]") -> line.replaceFirst("[ ]", "[x]")
            line.contains("[x]") -> line.replaceFirst("[x]", "[ ]")
            line.contains("[X]") -> line.replaceFirst("[X]", "[ ]")
            else -> line
        }
        lines[lineIndex] = updated
        return lines.joinToString("\n")
    }

    fun extractHeadings(markdown: String): List<DesktopHeadingItem> =
        markdown.lines().mapIndexedNotNull { idx, line ->
            val m = headingRegex.matchEntire(line) ?: return@mapIndexedNotNull null
            DesktopHeadingItem(
                level = m.groupValues[1].length,
                text = m.groupValues[2].trim(),
                lineIndex = idx,
            )
        }

    fun generateExcerpt(markdown: String, maxChars: Int = 140): String {
        val cleaned = markdown
            .replace(Regex("""```[\s\S]*?```"""), " ")
            .replace(Regex("""^[#>*\-+]+\s*""", RegexOption.MULTILINE), "")
            .replace(Regex("""\[([ xX])]\s*"""), "")
            .replace(Regex("""\*\*|__|~~|`"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return if (cleaned.length <= maxChars) cleaned else cleaned.take(maxChars - 1).trimEnd() + "…"
    }

    fun wouldCreateNotebookCycle(
        notebooks: List<SyncNotebookRecord>,
        notebookId: String,
        proposedParentId: String?,
    ): Boolean {
        if (proposedParentId == null) return false
        if (proposedParentId == notebookId) return true
        val byId = notebooks.associateBy { it.id }
        var cur: String? = proposedParentId
        val seen = mutableSetOf<String>()
        while (cur != null) {
            if (cur == notebookId) return true
            if (!seen.add(cur)) return true
            cur = byId[cur]?.parentId
        }
        return false
    }

    fun buildNotebookTree(
        notebooks: List<SyncNotebookRecord>,
        counts: Map<String, Int>,
    ): List<DesktopNotebookTreeNode> {
        val active = notebooks.filter { !it.isDeleted }
        val byParent = active.groupBy { it.parentId }
        val activeIds = active.map { it.id }.toSet()
        val result = mutableListOf<DesktopNotebookTreeNode>()
        val visited = mutableSetOf<String>()

        fun dfs(parentId: String?, depth: Int) {
            val children = byParent[parentId].orEmpty()
                .sortedWith(compareBy<SyncNotebookRecord> { it.sortOrder }.thenBy { it.name.lowercase() })
            for (nb in children) {
                if (!visited.add(nb.id)) continue
                result += DesktopNotebookTreeNode(nb, depth, counts[nb.id] ?: 0)
                dfs(nb.id, depth + 1)
            }
        }

        dfs(null, 0)
        // Orphaned notebooks whose parent isn't in activeIds
        for (nb in active.sortedBy { it.name.lowercase() }) {
            if (nb.id !in visited && (nb.parentId == null || nb.parentId !in activeIds)) {
                visited.add(nb.id)
                result += DesktopNotebookTreeNode(nb, 0, counts[nb.id] ?: 0)
                dfs(nb.id, 1)
            }
        }
        return result
    }
}
