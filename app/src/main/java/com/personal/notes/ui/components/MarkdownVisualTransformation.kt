package com.personal.notes.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.personal.notes.data.model.CompletedTodoStyle
import com.personal.notes.sync.ChecklistEditorLogic
import com.personal.notes.ui.theme.NoteExtendedColors

/**
 * Live Markdown styling via VisualTransformation using OffsetMapping.Identity.
 * Because character count never changes, Android IME composition and cursor
 * positioning remain 100% glitch-free while rendering headings, bold, italic,
 * strikethrough, inline code, highlights, #tags, [[links]], and completed tasks.
 */
class MarkdownVisualTransformation(
    private val primaryColor: Color,
    private val codeBgColor: Color,
    private val ext: NoteExtendedColors,
    private val completedTodoStyle: CompletedTodoStyle,
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val styled = buildAnnotatedString {
            append(raw)

            val mutedSyntax = SpanStyle(color = ext.textMuted.copy(alpha = 0.6f))

            // 1. Line-level styles (headings, quotes, completed checklists, code fences)
            var offset = 0
            var inCodeFence = false
            raw.lines().forEach { line ->
                val lineStart = offset
                val lineEnd = offset + line.length
                val trimmed = line.trimStart()

                when {
                    trimmed.startsWith("```") -> {
                        inCodeFence = !inCodeFence
                        addStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = ext.textMuted), lineStart, lineEnd)
                    }
                    inCodeFence -> {
                        addStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBgColor), lineStart, lineEnd)
                    }
                    trimmed.startsWith("# ") -> {
                        addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp), lineStart, lineEnd)
                        addStyle(mutedSyntax, lineStart, (lineStart + 2).coerceAtMost(lineEnd))
                    }
                    trimmed.startsWith("## ") -> {
                        addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp), lineStart, lineEnd)
                        addStyle(mutedSyntax, lineStart, (lineStart + 3).coerceAtMost(lineEnd))
                    }
                    trimmed.startsWith("### ") || trimmed.startsWith("#### ") -> {
                        addStyle(SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp), lineStart, lineEnd)
                    }
                    trimmed.startsWith("> ") -> {
                        addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = ext.textMuted), lineStart, lineEnd)
                    }
                }
                offset = lineEnd + 1
            }

            // 1b. Checklist prefix hiding (keeps OffsetMapping.Identity so real clickable checkboxes overlay cleanly)
            val lines = raw.split('\n')
            val lineEnds = IntArray(lines.size)
            var endOffset = 0
            for (i in lines.indices) {
                endOffset += lines[i].length
                lineEnds[i] = endOffset
                endOffset += 1
            }
            ChecklistEditorLogic.findChecklistPrefixes(raw).forEach { span ->
                addStyle(
                    SpanStyle(color = Color.Transparent, textDecoration = TextDecoration.None),
                    span.prefixStart,
                    span.prefixEnd,
                )
                if (span.checked && span.lineIndex in lineEnds.indices) {
                    val textStart = (span.prefixEnd + 1).coerceAtMost(lineEnds[span.lineIndex])
                    val style = when (completedTodoStyle) {
                        CompletedTodoStyle.STRIKETHROUGH -> SpanStyle(
                            textDecoration = TextDecoration.LineThrough,
                            color = ext.textMuted,
                        )
                        CompletedTodoStyle.DIMMED -> SpanStyle(color = ext.textMuted.copy(alpha = 0.65f))
                        CompletedTodoStyle.NORMAL -> null
                    }
                    if (style != null && textStart < lineEnds[span.lineIndex]) {
                        addStyle(style, textStart, lineEnds[span.lineIndex])
                    }
                }
            }

            // 2. Inline styles
            BOLD_REGEX.findAll(raw).forEach { m ->
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
                addStyle(mutedSyntax, m.range.first, m.range.first + 2)
                addStyle(mutedSyntax, m.range.last - 1, m.range.last + 1)
            }
            ITALIC_REGEX.findAll(raw).forEach { m ->
                addStyle(SpanStyle(fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
            }
            STRIKE_REGEX.findAll(raw).forEach { m ->
                addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), m.range.first, m.range.last + 1)
                addStyle(mutedSyntax, m.range.first, m.range.first + 2)
                addStyle(mutedSyntax, m.range.last - 1, m.range.last + 1)
            }
            UNDERLINE_REGEX.findAll(raw).forEach { m ->
                addStyle(SpanStyle(textDecoration = TextDecoration.Underline), m.range.first, m.range.last + 1)
            }
            INLINE_CODE_REGEX.findAll(raw).forEach { m ->
                addStyle(
                    SpanStyle(fontFamily = FontFamily.Monospace, background = codeBgColor),
                    m.range.first,
                    m.range.last + 1,
                )
            }
            HIGHLIGHT_REGEX.findAll(raw).forEach { m ->
                val colorTag = m.groupValues[1].lowercase()
                val bg = when (colorTag) {
                    "green" -> ext.highlightGreen
                    "blue" -> ext.highlightBlue
                    "pink" -> ext.highlightPink
                    else -> ext.highlightYellow
                }
                addStyle(SpanStyle(background = bg), m.range.first, m.range.last + 1)
                addStyle(mutedSyntax, m.range.first, m.range.first + 2)
                addStyle(mutedSyntax, m.range.last - 1, m.range.last + 1)
            }
            TAG_REGEX.findAll(raw).forEach { m ->
                addStyle(SpanStyle(color = primaryColor, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
            }
            WIKILINK_REGEX.findAll(raw).forEach { m ->
                addStyle(
                    SpanStyle(
                        color = primaryColor,
                        fontWeight = FontWeight.Medium,
                        textDecoration = TextDecoration.Underline,
                    ),
                    m.range.first,
                    m.range.last + 1,
                )
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }

    companion object {
        private val BOLD_REGEX = Regex("\\*\\*(?!\\s)([^*]+?)\\*\\*")
        private val ITALIC_REGEX = Regex("(?<!\\*)\\*(?!\\s|\\*)([^*]+?)\\*(?!\\*)")
        private val STRIKE_REGEX = Regex("~~([^~]+?)~~")
        private val UNDERLINE_REGEX = Regex("<u>([^<]+?)</u>")
        private val INLINE_CODE_REGEX = Regex("`([^`\\n]+?)`")
        private val HIGHLIGHT_REGEX = Regex("==(yellow|green|blue|pink)?:?([^=\\n]+?)==")
        private val TAG_REGEX = Regex("(?<=^|[\\s(])#[A-Za-z0-9][A-Za-z0-9_-]{0,49}")
        private val WIKILINK_REGEX = Regex("\\[\\[[^\\]]+]]")
    }
}
