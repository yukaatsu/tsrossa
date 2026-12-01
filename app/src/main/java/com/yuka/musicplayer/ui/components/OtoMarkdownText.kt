package com.yuka.musicplayer.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill

internal sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class BulletItem(val text: String, val indentLevel: Int = 0) : MarkdownBlock
    data class OrderedItem(val number: String, val text: String, val indentLevel: Int = 0) : MarkdownBlock
    data class Blockquote(val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
}

internal data class MarkdownInlineToken(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val code: Boolean = false,
    val linkUrl: String? = null
)

private const val LINK_URL_TAG = "MARKDOWN_URL"
private val ORDERED_ITEM_REGEX = Regex("^(\\d+)\\.\\s+(.+)$")

internal fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    if (raw.isBlank()) return emptyList()
    val lines = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val blocks = mutableListOf<MarkdownBlock>()
    val paragraphBuffer = StringBuilder()

    fun flushParagraph() {
        val content = paragraphBuffer.toString().trim()
        if (content.isNotEmpty()) {
            blocks.add(MarkdownBlock.Paragraph(content))
        }
        paragraphBuffer.clear()
    }

    for (rawLine in lines) {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) {
            flushParagraph()
            continue
        }

        val headingMatch = when {
            trimmed.startsWith("### ") -> 3 to trimmed.removePrefix("### ").trim()
            trimmed.startsWith("## ") -> 2 to trimmed.removePrefix("## ").trim()
            trimmed.startsWith("# ") -> 1 to trimmed.removePrefix("# ").trim()
            else -> null
        }
        if (headingMatch != null && headingMatch.second.isNotEmpty()) {
            flushParagraph()
            blocks.add(MarkdownBlock.Heading(level = headingMatch.first, text = headingMatch.second))
            continue
        }

        val isDivider = trimmed.length >= 3 &&
            (trimmed.all { it == '-' } || trimmed.all { it == '*' } || trimmed.all { it == '_' })
        if (isDivider) {
            flushParagraph()
            blocks.add(MarkdownBlock.Divider)
            continue
        }

        if (trimmed.startsWith(">")) {
            val quoteText = trimmed.removePrefix(">").trimStart()
            if (quoteText.isNotEmpty()) {
                flushParagraph()
                blocks.add(MarkdownBlock.Blockquote(quoteText))
                continue
            }
        }

        val leadingSpaces = rawLine.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) 0 else it }
        val indentLevel = (leadingSpaces / 2).coerceIn(0, 3)

        val bulletText = when {
            trimmed.startsWith("- ") -> trimmed.removePrefix("- ").trim()
            trimmed.startsWith("* ") -> trimmed.removePrefix("* ").trim()
            trimmed.startsWith("• ") -> trimmed.removePrefix("• ").trim()
            else -> null
        }
        if (bulletText != null) {
            flushParagraph()
            blocks.add(MarkdownBlock.BulletItem(text = bulletText, indentLevel = indentLevel))
            continue
        }

        val orderedMatch = ORDERED_ITEM_REGEX.matchEntire(trimmed)
        if (orderedMatch != null) {
            flushParagraph()
            blocks.add(
                MarkdownBlock.OrderedItem(
                    number = orderedMatch.groupValues[1],
                    text = orderedMatch.groupValues[2].trim(),
                    indentLevel = indentLevel
                )
            )
            continue
        }

        if (paragraphBuffer.isNotEmpty()) {
            paragraphBuffer.append(' ')
        }
        paragraphBuffer.append(trimmed)
    }

    flushParagraph()
    return blocks
}

internal fun tokenizeInlineMarkdown(text: String): List<MarkdownInlineToken> {
    if (text.isEmpty()) return emptyList()
    val tokens = mutableListOf<MarkdownInlineToken>()
    val plain = StringBuilder()
    var i = 0

    fun flushPlain() {
        if (plain.isNotEmpty()) {
            tokens.add(MarkdownInlineToken(text = plain.toString()))
            plain.clear()
        }
    }

    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val close = text.indexOf("**", startIndex = i + 2)
                if (close > i + 2) {
                    flushPlain()
                    tokens.add(MarkdownInlineToken(text = text.substring(i + 2, close), bold = true))
                    i = close + 2
                } else {
                    plain.append("**")
                    i += 2
                }
            }
            text[i] == '`' -> {
                val close = text.indexOf('`', startIndex = i + 1)
                if (close > i + 1) {
                    flushPlain()
                    tokens.add(MarkdownInlineToken(text = text.substring(i + 1, close), code = true))
                    i = close + 1
                } else {
                    plain.append('`')
                    i++
                }
            }
            text[i] == '*' || text[i] == '_' -> {
                val marker = text[i]
                val close = text.indexOf(marker, startIndex = i + 1)
                val inner = if (close > i + 1) text.substring(i + 1, close) else ""
                val allowUnderscore = marker != '_' || (i == 0 || text[i - 1].isWhitespace())
                if (close > i + 1 && allowUnderscore && !inner.startsWith(' ') && !inner.endsWith(' ')) {
                    flushPlain()
                    tokens.add(MarkdownInlineToken(text = inner, italic = true))
                    i = close + 1
                } else {
                    plain.append(marker)
                    i++
                }
            }
            text[i] == '[' -> {
                val labelClose = text.indexOf(']', startIndex = i + 1)
                val hasUrlParen = labelClose > i + 1 && labelClose + 1 < text.length && text[labelClose + 1] == '('
                val urlClose = if (hasUrlParen) text.indexOf(')', startIndex = labelClose + 2) else -1
                if (hasUrlParen && urlClose > labelClose + 2) {
                    val label = text.substring(i + 1, labelClose)
                    val url = text.substring(labelClose + 2, urlClose).trim()
                    flushPlain()
                    tokens.add(MarkdownInlineToken(text = label, linkUrl = url))
                    i = urlClose + 1
                } else {
                    plain.append('[')
                    i++
                }
            }
            else -> {
                plain.append(text[i])
                i++
            }
        }
    }

    flushPlain()
    return tokens
}

private fun buildMarkdownAnnotatedString(
    rawInline: String,
    baseColor: Color,
    boldColor: Color,
    accentColor: Color,
    codeBgColor: Color
): AnnotatedString {
    val tokens = tokenizeInlineMarkdown(rawInline)
    return buildAnnotatedString {
        tokens.forEach { token ->
            when {
                token.linkUrl != null -> {
                    pushStringAnnotation(tag = LINK_URL_TAG, annotation = token.linkUrl)
                    pushStyle(
                        SpanStyle(
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.Underline
                        )
                    )
                    append(token.text)
                    pop()
                    pop()
                }
                token.code -> {
                    pushStyle(
                        SpanStyle(
                            fontFamily = OtoMonoFont,
                            color = boldColor,
                            background = codeBgColor
                        )
                    )
                    append(" ${token.text} ")
                    pop()
                }
                token.bold -> {
                    pushStyle(SpanStyle(color = boldColor, fontWeight = FontWeight.SemiBold))
                    append(token.text)
                    pop()
                }
                token.italic -> {
                    pushStyle(SpanStyle(color = baseColor, fontStyle = FontStyle.Italic))
                    append(token.text)
                    pop()
                }
                else -> append(token.text)
            }
        }
    }
}

@Composable
internal fun OtoMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val onSurface = m3OnSurface()
    val onSurfaceVariant = m3OnSurfaceVariant()
    val codeBg = m3SubtleFill(0.14f)
    val dividerColor = m3SubtleFill(0.16f)
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val fontSize = when (block.level) {
                        1 -> 15.5.sp
                        2 -> 14.sp
                        else -> 13.sp
                    }
                    val color = if (block.level >= 3) accent else onSurface
                    Text(
                        text = block.text,
                        color = color,
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = fontSize,
                        lineHeight = (fontSize.value + 4f).sp,
                        modifier = Modifier.padding(top = if (block.level <= 2) 3.dp else 1.dp)
                    )
                }
                is MarkdownBlock.BulletItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indentLevel * 12).dp)
                    ) {
                        Text(
                            text = "•",
                            color = accent,
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            lineHeight = 17.5.sp,
                            modifier = Modifier.width(14.dp)
                        )
                        InlineMarkdownText(
                            rawInline = block.text,
                            baseColor = onSurfaceVariant,
                            boldColor = onSurface,
                            accentColor = accent,
                            codeBgColor = codeBg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MarkdownBlock.OrderedItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indentLevel * 12).dp)
                    ) {
                        Text(
                            text = "${block.number}.",
                            color = accent,
                            fontFamily = OtoMonoFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            lineHeight = 17.5.sp,
                            modifier = Modifier.width(22.dp)
                        )
                        InlineMarkdownText(
                            rawInline = block.text,
                            baseColor = onSurfaceVariant,
                            boldColor = onSurface,
                            accentColor = accent,
                            codeBgColor = codeBg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MarkdownBlock.Blockquote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(4.dp))
                            .background(m3SubtleFill(0.06f))
                            .padding(vertical = 4.dp, horizontal = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(accent)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        InlineMarkdownText(
                            rawInline = block.text,
                            baseColor = onSurfaceVariant,
                            boldColor = onSurface,
                            accentColor = accent,
                            codeBgColor = codeBg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                MarkdownBlock.Divider -> {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(dividerColor)
                    )
                }
                is MarkdownBlock.Paragraph -> {
                    InlineMarkdownText(
                        rawInline = block.text,
                        baseColor = onSurfaceVariant,
                        boldColor = onSurface,
                        accentColor = accent,
                        codeBgColor = codeBg
                    )
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun InlineMarkdownText(
    rawInline: String,
    baseColor: Color,
    boldColor: Color,
    accentColor: Color,
    codeBgColor: Color,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val styledText = remember(rawInline, baseColor, boldColor, accentColor, codeBgColor) {
        buildMarkdownAnnotatedString(
            rawInline = rawInline,
            baseColor = baseColor,
            boldColor = boldColor,
            accentColor = accentColor,
            codeBgColor = codeBgColor
        )
    }
    val hasLinks = remember(styledText) {
        styledText.getStringAnnotations(tag = LINK_URL_TAG, start = 0, end = styledText.length).isNotEmpty()
    }
    val textStyle = TextStyle(
        color = baseColor,
        fontFamily = ModernSansFont,
        fontSize = 12.sp,
        lineHeight = 17.5.sp
    )

    if (hasLinks) {
        ClickableText(
            text = styledText,
            style = textStyle,
            modifier = modifier,
            onClick = { offset ->
                val url = styledText.getStringAnnotations(tag = LINK_URL_TAG, start = offset, end = offset)
                    .firstOrNull()
                    ?.item
                    ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                if (url != null) {
                    runCatching { uriHandler.openUri(url) }
                }
            }
        )
    } else {
        Text(
            text = styledText,
            style = textStyle,
            modifier = modifier
        )
    }
}
