package dev.scrolltext.core

import kotlin.test.*

class ProseReviewTest {
    private fun row(text: String) = ArticleLine(1, text, Box(10.0, 8.0, 520.0, 40.0), .67, "frame.jpg", 3200,
        needsReview = true, sourceQuality = .7, readings = mutableListOf(Reading(text, .7, 1)))

    @Test fun independentReadingCorrectsChineseAndKeepsOriginalForReview() {
        val line = row("气象站在早晨测星降雨量。")
        assertTrue(ProseReview.shouldRead(line))
        ProseReview.apply(line, "气象站在早晨测量降雨量。", .99)
        assertEquals("气象站在早晨测量降雨量。", line.text)
        assertTrue(line.needsReview)
        assertEquals("气象站在早晨测星降雨量。", line.readings.last().text)
        assertEquals("frame.jpg", line.source)
        assertEquals(1, line.observations)
    }

    @Test fun punctuationIsLocalToProseAndAgreementClearsLowConfidence() {
        val line = row("时间:08:30, 现场登记1,200件,每件重12.5克。")
        ProseReview.apply(line, "时间：08:30，现场登记1,200件，每件重12.5克。", .99)
        assertEquals("时间：08:30， 现场登记1,200件，每件重12.5克。", line.text)
        assertFalse(line.needsReview)
    }

    @Test fun differentNumbersNamesAndOperatorsRemainReviewable() {
        for ((original, proposed) in listOf("1.0" to "10", "3" to "30", "A-12" to "a-12",
                "A-12" to "A-13", "x + y" to "x - y", "11:30" to "11:50")) {
            val line = row("本次记录为 $original 请确认结果。")
            val other = line.text.replace(original, proposed)
            line.readings.add(Reading(other, .7, 1))
            ProseReview.apply(line, other, .999)
            assertEquals("本次记录为 $original 请确认结果。", line.text)
            assertTrue(line.needsReview)
            ProseReview.apply(line, line.text, .999)
            assertTrue(line.needsReview)
        }
    }

    @Test fun repeatedFullStopNeedsAnIndependentReading() {
        val line = row("本页正文到此结束.。")
        ProseReview.apply(line, null, .0)
        assertEquals("本页正文到此结束.。", line.text)
        ProseReview.apply(line, "本页正文到此结束。", .99)
        assertEquals("本页正文到此结束。", line.text)
    }

    @Test fun decimalPointRequiresASecondFrameAndAnIndependentReading() {
        val line = row("样品的测量值为326毫升。")
        val candidate = "样品的测量值为32.6毫升。"
        line.readings.add(Reading(candidate, .72, 1))
        ProseReview.apply(line, candidate, .998)
        assertEquals("样品的测量值为326毫升。", line.text)
        line.readings.add(Reading("样品的測量值为32. 6毫升。", .64, 1))
        ProseReview.apply(line, candidate, .998)
        assertEquals(candidate, line.text)
        assertTrue(line.needsReview)
        ProseReview.apply(line, "样品的测量值为326毫升。", .999)
        assertEquals(candidate, line.text)
    }

    @Test fun aPageBorderCanBeDiscardedWithoutAffectingInlineBars() {
        val clean = "我们沿着小路走到了河边的一座木桥。"
        val line = row("|$clean")
        ProseReview.apply(line, clean, .999)
        assertEquals(clean, line.text)
        assertTrue(line.needsReview)
        val inline = row("左栏|右栏的数字应该逐行对照。")
        ProseReview.apply(inline, "左栏右栏的数字应该逐行对照。", .999)
        assertTrue('|' in inline.text)
    }

    @Test fun lostWordsAreNotRemovedBySecondModel() {
        val line = row("下午工作人员依次登记了进场车辆。")
        line.readings.single().count = 2
        ProseReview.apply(line, "下午作员依次登记了进场车辆。", .98)
        assertEquals("下午工作人员依次登记了进场车辆。", line.text)
        assertTrue(line.needsReview)
    }

    @Test fun highConfidenceDisagreementOffersTheAlternativeForProofreading() {
        val line = row("文档中的编号是 R0I。")
        ProseReview.apply(line, "文档中的编号是 ROI。", .999)
        assertTrue(line.needsReview)
        assertEquals("文档中的编号是 R0I。", line.text)
        assertTrue(line.readings.any { it.text == "文档中的编号是 ROI。" })
    }

    @Test fun restoringMissingIdentifierRequiresTwoIndependentReadings() {
        val line = row("登记的编号为 A-12、B-")
        val complete = "登记的编号为 A-12、B-36"
        ProseReview.apply(line, complete, .99)
        assertNotEquals(complete, line.text)
        line.readings.add(Reading(complete, .66, 1))
        ProseReview.apply(line, complete, .99)
        assertEquals(complete, line.text)
        assertTrue(line.needsReview)
    }

    @Test fun protectedLinesPassThroughUnchanged() {
        val original = row("按页面顺序,记录数据。")
        for (line in listOf(original.copy(edited = true), original.copy(clipped = true),
                original.copy(kind = BlockKind.FORMULA), original.copy(kind = BlockKind.GAP),
                row("计算结果满足 x < 1.2"), row("网址为 https://example.org"),
                row("The second edition, published in 2026."), row("公式为 \$x+1\$ 。"))) {
            val expected = line.copy()
            assertFalse(ProseReview.shouldRead(line))
            ProseReview.apply(line, "按页面顺序，记录数据。", .999)
            assertEquals(expected, line)
        }
    }
}
