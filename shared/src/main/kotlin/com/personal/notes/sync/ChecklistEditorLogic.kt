package com.personal.notes.sync

data class ChecklistEditResult(
    val text: String,
    val selectionStart: Int,
    val selectionEnd: Int,
)

data class ChecklistPrefixSpan(
    val lineIndex: Int,
    val prefixStart: Int,
    val prefixEnd: Int,
    val checked: Boolean,
)

/**
 * Shared one-tap checklist editing logic used by both Android (:app) and Desktop (:desktop)
 * so both platforms behave identically while preserving standard Markdown (`- [ ] ` / `- [x] `).
 */
object ChecklistEditorLogic {

    private const val NEW_TASK_PREFIX = "- [ ] "

    private val CHECKLIST_PREFIX_REGEX = Regex("""^(\s*)([-*]\s+\[([ xX])])(\s?)""")
    private val LEADING_WHITESPACE_REGEX = Regex("""^(\s*)""")
    private val EMPTY_BRACKETS_START_REGEX = Regex("""^(\s*)\[\]$""")

    /**
     * Turns the current line or all lines overlapping [selectionStart, selectionEnd] into tasks (`- [ ] `).
     * If all touched lines (ignoring blank lines when multiple lines are selected) are already tasks,
     * removes the checkbox prefix from each while preserving indentation, text, links, and attachments.
     */
    fun toggleChecklistOnSelection(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
    ): ChecklistEditResult {
        val rawStart = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val rawEnd = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val wasReversed = selectionStart > selectionEnd

        val lines = text.split('\n')
        val lineStarts = IntArray(lines.size)
        var offset = 0
        for (i in lines.indices) {
            lineStarts[i] = offset
            offset += lines[i].length + 1
        }

        val firstLine = findLineIndex(lineStarts, lines, rawStart)
        val effectiveEnd = if (rawEnd > rawStart && rawEnd > 0 && text[rawEnd - 1] == '\n') {
            rawEnd - 1
        } else {
            rawEnd
        }
        val lastLine = findLineIndex(lineStarts, lines, effectiveEnd)

        val touchedIndices = firstLine..lastLine
        val nonBlankTouched = touchedIndices.filter { lines[it].isNotBlank() }
        val decisionIndices = if (nonBlankTouched.isNotEmpty()) nonBlankTouched else touchedIndices.toList()
        val allAlreadyChecklists = decisionIndices.all { CHECKLIST_PREFIX_REGEX.containsMatchIn(lines[it]) }

        var newStart = rawStart
        var newEnd = rawEnd
        var cumulativeDelta = 0
        val outLines = lines.toMutableList()

        for (idx in touchedIndices) {
            val origLine = lines[idx]
            val origLineStart = lineStarts[idx]

            if (allAlreadyChecklists) {
                val match = CHECKLIST_PREFIX_REGEX.find(origLine) ?: continue
                val indentLen = match.groupValues[1].length
                val removedLen = match.value.length - indentLen
                val prefixOrigStart = origLineStart + indentLen
                val prefixOrigEnd = origLineStart + match.value.length

                outLines[idx] = origLine.removeRange(indentLen, match.value.length)

                newStart = adjustPosAfterRemoval(newStart, rawStart, prefixOrigStart, prefixOrigEnd, removedLen, cumulativeDelta)
                newEnd = adjustPosAfterRemoval(newEnd, rawEnd, prefixOrigStart, prefixOrigEnd, removedLen, cumulativeDelta)
                cumulativeDelta -= removedLen
            } else {
                if (CHECKLIST_PREFIX_REGEX.containsMatchIn(origLine)) continue
                val indentLen = LEADING_WHITESPACE_REGEX.find(origLine)?.value?.length ?: 0
                val insertOrigPos = origLineStart + indentLen

                outLines[idx] = origLine.substring(0, indentLen) + NEW_TASK_PREFIX + origLine.substring(indentLen)

                if (rawStart >= insertOrigPos) {
                    newStart += NEW_TASK_PREFIX.length
                }
                if (rawEnd >= insertOrigPos) {
                    newEnd += NEW_TASK_PREFIX.length
                }
                cumulativeDelta += NEW_TASK_PREFIX.length
            }
        }

        val updatedText = outLines.joinToString("\n")
        val clampedStart = newStart.coerceIn(0, updatedText.length)
        val clampedEnd = newEnd.coerceIn(0, updatedText.length)
        return if (wasReversed) {
            ChecklistEditResult(updatedText, clampedEnd, clampedStart)
        } else {
            ChecklistEditResult(updatedText, clampedStart, clampedEnd)
        }
    }

    /**
     * Intercepts editor text changes for:
     * 1. Enter on a non-empty task -> inserts a new task (`- [ ] `) with matching indentation.
     * 2. Enter on an empty task -> ends the checklist by removing the empty `- [ ] ` prefix and newline.
     * 3. Typing `[]` at the start of a line -> converts it into `- [ ] `.
     *
     * Returns null if no checklist transformation applies.
     */
    fun handleTextChange(
        oldText: String,
        newText: String,
        newCursor: Int,
    ): ChecklistEditResult? {
        if (oldText == newText) return null
        val cursor = newCursor.coerceIn(0, newText.length)

        // 1. Enter key handling (a '\n' was just inserted at cursor - 1)
        if (cursor > 0 && newText[cursor - 1] == '\n') {
            val beforeNewline = newText.substring(0, cursor - 1)
            val afterNewline = newText.substring(cursor)
            val isNewlineInsert =
                oldText.startsWith(beforeNewline) &&
                    oldText.endsWith(afterNewline) &&
                    oldText.length >= beforeNewline.length + afterNewline.length

            if (isNewlineInsert) {
                val prevLineStart = if (cursor - 1 == 0) {
                    0
                } else {
                    newText.lastIndexOf('\n', cursor - 2).let { if (it < 0) 0 else it + 1 }
                }
                val prevLine = newText.substring(prevLineStart, cursor - 1)
                val match = CHECKLIST_PREFIX_REGEX.find(prevLine)
                if (match != null) {
                    val indent = match.groupValues[1]
                    val contentBeforeCursor = prevLine.substring(match.value.length)
                    val nextNewlineIdx = newText.indexOf('\n', cursor).let { if (it < 0) newText.length else it }
                    val contentAfterCursor = newText.substring(cursor, nextNewlineIdx)

                    if (contentBeforeCursor.isBlank() && contentAfterCursor.isBlank()) {
                        // Empty task: remove empty checkbox prefix and the inserted newline
                        val updated = newText.substring(0, prevLineStart) + newText.substring(cursor)
                        return ChecklistEditResult(updated, prevLineStart, prevLineStart)
                    } else {
                        // Non-empty task: continue checklist on the new line
                        val insertion = "$indent$NEW_TASK_PREFIX"
                        val updated = newText.substring(0, cursor) + insertion + newText.substring(cursor)
                        val nextCursor = cursor + insertion.length
                        return ChecklistEditResult(updated, nextCursor, nextCursor)
                    }
                }
            }
        }

        // 2. Typing "[]" at the start of a line (only when inserting, never when deleting)
        if (newText.length > oldText.length && cursor >= 2) {
            val lineStart = newText.lastIndexOf('\n', cursor - 1).let { if (it < 0) 0 else it + 1 }
            val lineToCursor = newText.substring(lineStart, cursor)
            val match = EMPTY_BRACKETS_START_REGEX.find(lineToCursor)
            if (match != null) {
                val indent = match.groupValues[1]
                val replaceStart = lineStart + indent.length
                val hasTrailingSpace = cursor < newText.length && newText[cursor] == ' '
                val replacement = if (hasTrailingSpace) "- [ ]" else NEW_TASK_PREFIX
                val updated = newText.substring(0, replaceStart) + replacement + newText.substring(cursor)
                val nextCursor = replaceStart + replacement.length + if (hasTrailingSpace) 1 else 0
                return ChecklistEditResult(updated, nextCursor, nextCursor)
            }
        }

        return null
    }

    /**
     * Finds every checklist prefix (`- [ ]` / `- [x]` / `* [ ]` / `* [x]`) outside fenced code blocks,
     * returning exact character ranges for visual rendering and interactive checkbox overlays.
     */
    fun findChecklistPrefixes(text: String): List<ChecklistPrefixSpan> {
        if (text.isEmpty()) return emptyList()
        val result = mutableListOf<ChecklistPrefixSpan>()
        val lines = text.split('\n')
        var offset = 0
        var inCodeFence = false

        lines.forEachIndexed { lineIndex, line ->
            val trimmed = line.trimStart()
            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence
            } else if (!inCodeFence) {
                val match = CHECKLIST_PREFIX_REGEX.find(line)
                if (match != null) {
                    val indentLen = match.groupValues[1].length
                    val markerLen = match.groupValues[2].length
                    val checked = match.groupValues[3].equals("x", ignoreCase = true)
                    result += ChecklistPrefixSpan(
                        lineIndex = lineIndex,
                        prefixStart = offset + indentLen,
                        prefixEnd = offset + indentLen + markerLen,
                        checked = checked,
                    )
                }
            }
            offset += line.length + 1
        }
        return result
    }

    /**
     * Toggles the checkbox state (`[ ]` <-> `[x]`) on [lineIndex], preserving indentation,
     * bullet marker, task text, URLs, and `folio-att://` image tokens.
     */
    fun toggleTaskChecked(text: String, lineIndex: Int): String {
        val lines = text.split('\n').toMutableList()
        if (lineIndex !in lines.indices) return text
        val line = lines[lineIndex]
        val match = CHECKLIST_PREFIX_REGEX.find(line) ?: return text
        val indent = match.groupValues[1]
        val marker = match.groupValues[2]
        val isChecked = match.groupValues[3].equals("x", ignoreCase = true)
        val bullet = marker.first()
        val toggledMarker = if (isChecked) "$bullet [ ]" else "$bullet [x]"
        val rest = line.substring(indent.length + marker.length)
        lines[lineIndex] = indent + toggledMarker + rest
        return lines.joinToString("\n")
    }

    private fun findLineIndex(lineStarts: IntArray, lines: List<String>, pos: Int): Int {
        for (i in lines.indices) {
            val end = lineStarts[i] + lines[i].length
            if (pos <= end || i == lines.lastIndex) return i
        }
        return lines.lastIndex
    }

    private fun adjustPosAfterRemoval(
        currentPos: Int,
        origPos: Int,
        prefixOrigStart: Int,
        prefixOrigEnd: Int,
        removedLen: Int,
        cumulativeDelta: Int,
    ): Int {
        return when {
            origPos >= prefixOrigEnd -> currentPos - removedLen
            origPos > prefixOrigStart -> prefixOrigStart + cumulativeDelta
            else -> currentPos
        }
    }
}
