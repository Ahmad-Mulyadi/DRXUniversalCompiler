package com.derrex.universalcompiler.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import kotlinx.coroutines.delay

sealed class MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock()
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock()
    data class BulletItem(val text: String, val indentLevel: Int = 0) : MarkdownBlock()
    data class OrderedItem(val number: String, val text: String, val indentLevel: Int = 0) : MarkdownBlock()
    data class BlockQuote(val text: String) : MarkdownBlock()
    data object Divider : MarkdownBlock()
    data class Paragraph(val text: String) : MarkdownBlock()
}

object DrxMarkdownParser {

    private val HEADING_REGEX = Regex("""^(#{1,6})\s+(.+?)\s*#*$""")
    private val BULLET_REGEX = Regex("""^(\s*)[-*+]\s+(.+)$""")
    private val ORDERED_REGEX = Regex("""^(\s*)(\d+)\.\s+(.+)$""")
    private val DIVIDER_REGEX = Regex("""^\s*(?:[-*_]\s*){3,}$""")

    fun parseBlocks(raw: String): List<MarkdownBlock> {
        if (raw.isBlank()) return emptyList()
        val lines = raw.replace("\r\n", "\n").lines()
        val blocks = mutableListOf<MarkdownBlock>()
        val paragraphBuf = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphBuf.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(paragraphBuf.joinToString("\n")))
                paragraphBuf.clear()
            }
        }

        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            // Fenced code blocks (supports streaming/unclosed blocks cleanly)
            if (trimmed.startsWith("```")) {
                flushParagraph()
                val lang = trimmed.removePrefix("```").trim()
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                blocks.add(MarkdownBlock.CodeBlock(language = lang, code = codeLines.joinToString("\n")))
                i++
                continue
            }

            if (trimmed.isEmpty()) {
                flushParagraph()
                i++
                continue
            }

            if (DIVIDER_REGEX.matches(trimmed)) {
                flushParagraph()
                blocks.add(MarkdownBlock.Divider)
                i++
                continue
            }

            val headingMatch = HEADING_REGEX.matchEntire(trimmed)
            if (headingMatch != null) {
                flushParagraph()
                val level = headingMatch.groupValues[1].length.coerceIn(1, 4)
                val title = headingMatch.groupValues[2].trim()
                blocks.add(MarkdownBlock.Heading(level = level, text = title))
                i++
                continue
            }

            if (trimmed.startsWith(">")) {
                flushParagraph()
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines.add(lines[i].trim().removePrefix(">").trimStart())
                    i++
                }
                blocks.add(MarkdownBlock.BlockQuote(quoteLines.joinToString("\n")))
                continue
            }

            val bulletMatch = BULLET_REGEX.matchEntire(line)
            if (bulletMatch != null) {
                flushParagraph()
                val indent = (bulletMatch.groupValues[1].length / 2).coerceIn(0, 3)
                blocks.add(MarkdownBlock.BulletItem(text = bulletMatch.groupValues[2].trim(), indentLevel = indent))
                i++
                continue
            }

            val orderedMatch = ORDERED_REGEX.matchEntire(line)
            if (orderedMatch != null) {
                flushParagraph()
                val indent = (orderedMatch.groupValues[1].length / 2).coerceIn(0, 3)
                val num = orderedMatch.groupValues[2]
                blocks.add(MarkdownBlock.OrderedItem(number = num, text = orderedMatch.groupValues[3].trim(), indentLevel = indent))
                i++
                continue
            }

            paragraphBuf.add(line.trimEnd())
            i++
        }

        flushParagraph()
        return blocks
    }

    fun parseInline(
        text: String,
        codeColor: Color,
        codeBackground: Color,
        linkColor: Color
    ): AnnotatedString = buildAnnotatedString {
        var idx = 0
        val len = text.length

        while (idx < len) {
            // Escaped markdown punctuation
            if (text[idx] == '\\' && idx + 1 < len && text[idx + 1] in "*_`~[]#>-") {
                append(text[idx + 1])
                idx += 2
                continue
            }

            // Inline code: `code`
            if (text[idx] == '`') {
                val end = text.indexOf('`', idx + 1)
                if (end != -1) {
                    val codeText = text.substring(idx + 1, end)
                    withStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = codeColor,
                            background = codeBackground,
                            fontWeight = FontWeight.Medium
                        )
                    ) {
                        append(" $codeText ")
                    }
                    idx = end + 1
                    continue
                }
            }

            // Bold + italic: ***text***
            if (text.startsWith("***", idx)) {
                val end = text.indexOf("***", idx + 3)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                        append(parseInline(text.substring(idx + 3, end), codeColor, codeBackground, linkColor))
                    }
                    idx = end + 3
                    continue
                }
            }

            // Bold: **text** or __text__
            if (text.startsWith("**", idx) || text.startsWith("__", idx)) {
                val marker = text.substring(idx, idx + 2)
                val end = text.indexOf(marker, idx + 2)
                if (end != -1 && end > idx + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(parseInline(text.substring(idx + 2, end), codeColor, codeBackground, linkColor))
                    }
                    idx = end + 2
                    continue
                }
            }

            // Strikethrough: ~~text~~
            if (text.startsWith("~~", idx)) {
                val end = text.indexOf("~~", idx + 2)
                if (end != -1 && end > idx + 2) {
                    withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                        append(parseInline(text.substring(idx + 2, end), codeColor, codeBackground, linkColor))
                    }
                    idx = end + 2
                    continue
                }
            }

            // Italic: *text* (avoid matching stray bullet or unclosed *)
            if (text[idx] == '*' && idx + 1 < len && text[idx + 1] != ' ' && text[idx + 1] != '*') {
                val end = findSingleDelimiterEnd(text, '*', idx + 1)
                if (end != -1 && end > idx + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(parseInline(text.substring(idx + 1, end), codeColor, codeBackground, linkColor))
                    }
                    idx = end + 1
                    continue
                }
            }

            // Italic: _text_ only on word boundaries so snake_case identifiers stay intact
            if (text[idx] == '_' && idx + 1 < len && text[idx + 1] != ' ' && text[idx + 1] != '_' &&
                (idx == 0 || !text[idx - 1].isLetterOrDigit())
            ) {
                val end = findUnderscoreItalicEnd(text, idx + 1)
                if (end != -1 && end > idx + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(parseInline(text.substring(idx + 1, end), codeColor, codeBackground, linkColor))
                    }
                    idx = end + 1
                    continue
                }
            }

            // Link: [label](url)
            if (text[idx] == '[') {
                val closeBracket = text.indexOf(']', idx + 1)
                if (closeBracket != -1 && closeBracket + 1 < len && text[closeBracket + 1] == '(') {
                    val closeParen = text.indexOf(')', closeBracket + 2)
                    if (closeParen != -1) {
                        val label = text.substring(idx + 1, closeBracket)
                        withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium)) {
                            append(label)
                        }
                        idx = closeParen + 1
                        continue
                    }
                }
            }

            append(text[idx])
            idx++
        }
    }

    private fun findSingleDelimiterEnd(text: String, delim: Char, start: Int): Int {
        var i = start
        while (i < text.length) {
            if (text[i] == delim && text[i - 1] != ' ' && (i + 1 >= text.length || text[i + 1] != delim)) {
                return i
            }
            i++
        }
        return -1
    }

    private fun findUnderscoreItalicEnd(text: String, start: Int): Int {
        var i = start
        while (i < text.length) {
            if (text[i] == '_' && text[i - 1] != ' ' &&
                (i + 1 >= text.length || !text[i + 1].isLetterOrDigit())
            ) {
                return i
            }
            i++
        }
        return -1
    }
}

@Composable
fun DrxMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color = LocalDrxColors.current.textPrimary,
    fontSize: TextUnit = 13.sp,
    lineHeight: TextUnit = 20.sp
) {
    val c = LocalDrxColors.current
    val blocks = remember(markdown) { DrxMarkdownParser.parseBlocks(markdown) }
    val codeBg = c.bgElevated
    val codeFg = c.info
    val linkFg = c.accent

    SelectionContainer(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            blocks.forEach { block ->
                when (block) {
                    is MarkdownBlock.Heading -> {
                        val size = when (block.level) {
                            1 -> 17.sp
                            2 -> 15.5.sp
                            3 -> 14.sp
                            else -> 13.5.sp
                        }
                        val styled = remember(block.text, codeFg, codeBg, linkFg) {
                            DrxMarkdownParser.parseInline(block.text, codeFg, codeBg, linkFg)
                        }
                        Text(
                            text = styled,
                            color = if (block.level <= 2) c.textPrimary else c.accent,
                            fontSize = size,
                            fontWeight = FontWeight.Bold,
                            lineHeight = (size.value + 5f).sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    is MarkdownBlock.Paragraph -> {
                        val styled = remember(block.text, codeFg, codeBg, linkFg) {
                            DrxMarkdownParser.parseInline(block.text, codeFg, codeBg, linkFg)
                        }
                        Text(
                            text = styled,
                            color = textColor,
                            fontSize = fontSize,
                            lineHeight = lineHeight
                        )
                    }

                    is MarkdownBlock.BulletItem -> {
                        val styled = remember(block.text, codeFg, codeBg, linkFg) {
                            DrxMarkdownParser.parseInline(block.text, codeFg, codeBg, linkFg)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = (block.indentLevel * 12).dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "•",
                                color = c.accent,
                                fontSize = fontSize,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text(
                                text = styled,
                                color = textColor,
                                fontSize = fontSize,
                                lineHeight = lineHeight,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    is MarkdownBlock.OrderedItem -> {
                        val styled = remember(block.text, codeFg, codeBg, linkFg) {
                            DrxMarkdownParser.parseInline(block.text, codeFg, codeBg, linkFg)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = (block.indentLevel * 12).dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "${block.number}.",
                                color = c.accent,
                                fontSize = fontSize,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = JetBrainsMonoFontFamily,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text(
                                text = styled,
                                color = textColor,
                                fontSize = fontSize,
                                lineHeight = lineHeight,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    is MarkdownBlock.BlockQuote -> {
                        val styled = remember(block.text, codeFg, codeBg, linkFg) {
                            DrxMarkdownParser.parseInline(block.text, codeFg, codeBg, linkFg)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.bgElevated.copy(alpha = 0.65f))
                                .padding(end = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(c.accent)
                            )
                            Text(
                                text = styled,
                                color = c.textSecondary,
                                fontSize = fontSize,
                                lineHeight = lineHeight,
                                fontStyle = FontStyle.Italic,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    is MarkdownBlock.Divider -> {
                        HorizontalDivider(
                            color = c.borderSubtle,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    is MarkdownBlock.CodeBlock -> {
                        MarkdownCodeCard(
                            language = block.language,
                            code = block.code
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownCodeCard(
    language: String,
    code: String
) {
    val c = LocalDrxColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(c.bgDeep)
            .border(1.dp, c.borderSubtle, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.bgElevated)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = language.ifBlank { "code" }.lowercase(),
                color = c.textSecondary,
                fontSize = 11.sp,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Medium
            )
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(code))
                    copied = true
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                    contentDescription = if (copied) "Copied code" else "Copy code block",
                    tint = if (copied) c.success else c.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(10.dp)
        ) {
            Text(
                text = code,
                color = c.textPrimary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontFamily = JetBrainsMonoFontFamily
            )
        }
    }
}
