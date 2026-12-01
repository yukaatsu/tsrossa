package com.yuka.musicplayer.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OtoMarkdownParserTest {

    @Test
    fun parseMarkdownBlocksRecognizesHeadingsBulletsOrderedQuotesDividersAndParagraphs() {
        val sample = """
            # Release v2.4.0
            Intro line one
            continues on line two.

            ## What's New
            - **Added** Album Grid/List toggle
              * Sub item detail
            1. Open Settings
            2. Tap Updates

            > Note for USB DAC users

            ---
        """.trimIndent()

        val blocks = parseMarkdownBlocks(sample)
        assertEquals(
            listOf(
                MarkdownBlock.Heading(1, "Release v2.4.0"),
                MarkdownBlock.Paragraph("Intro line one continues on line two."),
                MarkdownBlock.Heading(2, "What's New"),
                MarkdownBlock.BulletItem("**Added** Album Grid/List toggle", indentLevel = 0),
                MarkdownBlock.BulletItem("Sub item detail", indentLevel = 1),
                MarkdownBlock.OrderedItem("1", "Open Settings", indentLevel = 0),
                MarkdownBlock.OrderedItem("2", "Tap Updates", indentLevel = 0),
                MarkdownBlock.Blockquote("Note for USB DAC users"),
                MarkdownBlock.Divider
            ),
            blocks
        )
    }

    @Test
    fun tokenizeInlineMarkdownParsesBoldItalicCodeLinksAndHandlesUnclosedTokensSafely() {
        val tokens = tokenizeInlineMarkdown(
            "Fixed **MiniPlayer** *flicker* in `NowPlayingSheetHost` ([PR #12](https://example.com/pr/12))"
        )
        assertTrue(tokens.any { it.text == "MiniPlayer" && it.bold })
        assertTrue(tokens.any { it.text == "flicker" && it.italic })
        assertTrue(tokens.any { it.text == "NowPlayingSheetHost" && it.code })
        assertTrue(tokens.any { it.text == "PR #12" && it.linkUrl == "https://example.com/pr/12" })

        val malformed = tokenizeInlineMarkdown("Broken **bold and `code and [link(no-close")
        assertEquals("Broken **bold and `code and [link(no-close", malformed.joinToString("") { it.text })
    }
}
