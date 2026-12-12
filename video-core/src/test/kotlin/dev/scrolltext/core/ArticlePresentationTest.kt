package dev.scrolltext.core

import kotlin.test.*

class ArticlePresentationTest {
    @Test fun englishLinesWithShortGlyphsUseNormalLineSpacing() {
        val rows = listOf("The pages were", "in a box", "near the door.", "A reader", "found them.").mapIndexed { i, text ->
            val center = listOf(20.0, 63.0, 106.0, 175.0, 218.0)[i]
            val half = if (i in 1..2) 10.0 else 12.0
            ArticleLine(i, text, Box(10.0, center - half, 400.0, center + half), .9, "", 0)
        }
        assertEquals(listOf("The pages were in a box near the door.", "A reader found them."), ArticleExport.paragraphs(rows))
    }

    @Test fun repeatedEnglishWordBreaksBeatOneMergedReading() {
        val assembler = ArticleAssembler()
        val box = Box(10.0, 20.0, 400.0, 45.0)
        listOf("Look for a copy", "Look for a copy", "Look fora copy").forEachIndexed { i, text ->
            assembler.add(listOf(Observation(text, box, .8 + i * .04, i.toLong())), 0.0)
        }
        assertEquals("Look for a copy", assembler.lines.single().text)
    }

    @Test fun proofreadingDoesNotSplitWrappedParagraphs() {
        val rows = listOf("我们到达", "图书馆后，", "整理了书目。").mapIndexed { i, text ->
            ArticleLine(i, text, Box(10.0, 40.0 * i, 400.0, 40.0 * i + 30.0), .8, "", 0, edited = i == 1)
        }
        assertEquals(listOf("我们到达图书馆后，整理了书目。"), ArticleExport.paragraphs(rows))
        val multiline = rows[1].copy(text = "图书馆后，\n借了书，")
        assertEquals(3, ArticleExport.paragraphs(listOf(rows.first(), multiline, rows.last())).size)
    }

    @Test fun legacyGapDisplayPreservesEditedAndRecognizedContent() {
        val original = "此处画面无法可靠衔接，请回看录屏补充。"
        val gap = ArticleLine(1, original, Box(0.0, 0.0, 1.0, 1.0), 0.0, "", 1000,
            BlockKind.GAP, needsReview = true)
        assertTrue(ArticleExport.markdown("文章", listOf(gap)).contains(ArticleExport.gapText))
        assertTrue(ArticleExport.html("文章", listOf(gap)).contains(ArticleExport.gapText))
        assertEquals(original, gap.text)
        assertTrue(gap.needsReview)
        assertEquals(original, ArticleExport.displayText(gap.copy(edited = true)))
        assertEquals(original, ArticleExport.displayText(gap.copy(kind = BlockKind.TEXT)))
        val formula = gap.copy(kind = BlockKind.FORMULA, text = "\\text{公式识别失败，请校对原图}")
        assertEquals("\\text{对照原图校对公式}", ArticleExport.displayText(formula))
        assertEquals(formula.text, ArticleExport.displayText(formula.copy(edited = true)))
        assertEquals(formula.text, ArticleExport.displayText(formula.copy(kind = BlockKind.TEXT)))
    }
}
