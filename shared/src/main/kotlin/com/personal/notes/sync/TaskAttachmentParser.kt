package com.personal.notes.sync

data class TaskLinkRef(
    val url: String,
    val label: String?,
)

data class TaskAttachmentRefs(
    val attachmentIds: List<String>,
    val links: List<TaskLinkRef>,
    val displayText: String,
)

/**
 * Shared parser for task-level images (`![alt](folio-att://<attachmentId>)`) and
 * web links (`[label](https://...)` or bare `https://...`) embedded in Markdown checklist lines.
 * Preserves existing note content untouched and works identically on Android and Desktop.
 */
object TaskAttachmentParser {
    const val MAX_VISIBLE_THUMBNAILS: Int = 3

    private val imageTokenRegex = Regex("""!\[[^\]\n]*]\(folio-att://([A-Za-z0-9_-]{8,64})\)""")
    private val markdownLinkRegex = Regex("""(?<!!)\[([^\]\n]+)]\(([^)\s]+)\)""")
    private val bareUrlRegex = Regex("""(https?://[^\s<>()\[\]"']+)""", RegexOption.IGNORE_CASE)

    fun isSafeWebUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    fun sanitizeUrl(raw: String): String? {
        val cleaned = trimTrailingPunctuation(raw.trim())
        return cleaned.takeIf { isSafeWebUrl(it) }
    }

    fun parseTaskLine(taskText: String): TaskAttachmentRefs {
        val ids = imageTokenRegex.findAll(taskText).map { it.groupValues[1] }.distinct().toList()
        val links = extractSafeWebUrls(taskText)

        val cleanedText = imageTokenRegex.replace(taskText, "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()

        return TaskAttachmentRefs(
            attachmentIds = ids,
            links = links,
            displayText = cleanedText,
        )
    }

    fun extractSafeWebUrls(markdown: String): List<TaskLinkRef> {
        val links = mutableListOf<TaskLinkRef>()
        val seenUrls = mutableSetOf<String>()

        markdownLinkRegex.findAll(markdown).forEach { m ->
            val label = m.groupValues[1].trim()
            val url = sanitizeUrl(m.groupValues[2]) ?: return@forEach
            if (seenUrls.add(url)) {
                links += TaskLinkRef(url = url, label = label.takeIf { it.isNotEmpty() })
            }
        }
        val withoutMdLinks = markdownLinkRegex.replace(markdown, " ")
        bareUrlRegex.findAll(withoutMdLinks).forEach { m ->
            val url = sanitizeUrl(m.groupValues[1]) ?: return@forEach
            if (seenUrls.add(url)) {
                links += TaskLinkRef(url = url, label = null)
            }
        }
        return links
    }

    fun appendImageToTaskLine(markdown: String, lineIndex: Int, attachmentId: String, alt: String = "image"): String {
        val lines = markdown.lines().toMutableList()
        if (lineIndex !in lines.indices) return markdown
        val token = "![${alt.replace("]", "").ifBlank { "image" }}](folio-att://$attachmentId)"
        if (lines[lineIndex].contains("folio-att://$attachmentId")) return markdown
        lines[lineIndex] = "${lines[lineIndex].trimEnd()} $token"
        return lines.joinToString("\n")
    }

    fun removeImageFromTaskLine(markdown: String, lineIndex: Int, attachmentId: String): String {
        val lines = markdown.lines().toMutableList()
        if (lineIndex !in lines.indices) return markdown
        val specific = Regex("""\s*!\[[^\]\n]*]\(folio-att://${Regex.escape(attachmentId)}\)""")
        lines[lineIndex] = specific.replace(lines[lineIndex], "").trimEnd()
        return lines.joinToString("\n")
    }

    fun remoteAttachmentPath(userId: String, attachmentId: String, sha256: String, ext: String): String {
        val shortHash = sha256.take(12).ifBlank { "000000000000" }
        val cleanExt = ext.trimStart('.').lowercase().ifBlank { "jpg" }
        return "$userId/attachments/${attachmentId}_$shortHash.$cleanExt"
    }

    private fun trimTrailingPunctuation(url: String): String =
        url.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '\'', '"')
}
