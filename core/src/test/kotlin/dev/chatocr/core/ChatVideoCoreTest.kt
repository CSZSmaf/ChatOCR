package dev.chatocr.core

import org.junit.Assert.*
import org.junit.Test

class ChatVideoCoreTest {
    @Test fun legacyArchivesStayReadableAndExportedVideoUrisArePrivate() {
        val original = Session()
        val legacy = ChatExport.fromJson(ChatExport.json(original))
        assertNull(legacy.video)
        val source = ChatVideoSource("content://private/video", "video.mp4", 9000, 1000, 8000)
        val session = Session(video = source)
        session.frames += FrameRecord("one", "frames/one.jpg", 100000, 720, 1000, 1, 1400)
        val exported = ChatExport.fromJson(ChatExport.json(session))
        assertEquals("", exported.video!!.uri)
        assertEquals("", exported.video!!.name)
        assertEquals("video.mp4", source.name)
        assertEquals("content://private/video", source.uri)
        assertEquals(1400L, exported.frames.first().videoTimeMs)
        assertEquals(100000L, exported.frames.first().capturedAt)
    }
    @Test fun onlyWeakAvatarMarksNextToMessagesAreIgnored() {
        val bubble = Box(132f, 270f, 255f, 364f)
        val lines = listOf(OcrLine("0。", Box(37f, 296f, 83f, 328f), .24f),
            OcrLine("2", Box(166f, 288f, 197f, 335f), .31f),
            OcrLine("！", Box(32f, 488f, 80f, 526f), .21f))
        assertEquals(listOf("2", "！"), ChatParser.parse(lines, listOf(bubble), 1600f, false).map { it.text })
        assertTrue(ChatParser.parse(lines.drop(1) + lines.first().copy(text = "林"), listOf(bubble), 1600f, false)
            .any { it.text == "林" })
    }

    @Test fun keepTheDateForRepeatedViewsOfOneClockAndRetainOtherRows() {
        for (order in listOf(listOf("今天 07:15", "07:15", "07:15"), listOf("07:15", "今天 07:15"))) {
            val session = Session(config = CaptureConfig(direction = Direction.NEWER))
            val assembler = ChatAssembler(session)
            fun clock(t: String, y: Float) = Candidate(t, Side.SYSTEM, Kind.TIME, Box(400f, y, 600f, y + 38))
            order.forEachIndexed { i, t ->
                assembler.merge(listOf(clock(t, 250f), clock("07:15", 850f)), "f$i", 1600f, 0f)
            }
            assertEquals(listOf("今天 07:15", "07:15"), session.ordered().map { it.text })
        }
    }

    @Test fun agreeingGroupNamesClearOnlyTheNameFlagAndConflictsRequireReview() {
        val session = Session(config = CaptureConfig(group = true))
        fun observe(sender: String, index: Int, confidence: Float = .98f) {
            val candidate = Candidate("收到", Side.LEFT, Kind.TEXT, Box(130f, 200f, 335f, 300f),
                listOf("群成员待确认", "多帧文字不一致"), sender, senderConfidence = confidence)
            ChatAssembler(session).merge(listOf(candidate), "f$index", 1600f, 0f)
        }
        observe("小雨", 0)
        observe("小雨", 1, .6f)
        val m = session.messages.single()
        assertTrue("群成员待确认" in m.flags)
        observe("小雨", 2)
        assertEquals(listOf("多帧文字不一致"), m.flags)
        observe("小两", 3)
        assertTrue("群成员待确认" in m.flags)
        assertEquals("小雨", m.sender)
        assertFalse(ChatExport.json(session).contains("小两"))
    }

    @Test fun partialImageAndClippedClockMergeIntoFullRows() {
        val session = Session()
        val assembler = ChatAssembler(session)
        val image = Candidate("[图片 / 表情]", Side.RIGHT, Kind.MEDIA, Box(606f, 200f, 866f, 400f))
        val time = Candidate("今天 08:34", Side.SYSTEM, Kind.TIME, Box(410f, 600f, 590f, 632f))
        assembler.merge(listOf(image, time), "a", 1600f, 0f)
        assembler.merge(listOf(image.copy(box = Box(606f, 0f, 866f, 55f),
            flags = listOf("画面边缘，可能不完整"))), "b", 1600f, -371f)
        val fragment = Candidate("lll", Side.UNKNOWN, Kind.TEXT, Box(420f, 0f, 573f, 12f),
            listOf("画面边缘，可能不完整", "未定位气泡，请核对分段和发送方"))
        assembler.merge(listOf(fragment), "c", 1600f, -239f)
        assertEquals(listOf(Kind.MEDIA, Kind.TIME), session.ordered().map { it.kind })
        assertEquals(2, session.ordered().first().evidence.size)
    }

    @Test fun imageDetectorExcludesAvatarsAndUniformTextBubbles() {
        val w = 180; val h = 320
        val pixels = IntArray(w * h) { 0xffeeeeee.toInt() }
        for (y in 20..40) for (x in 20..120) pixels[y * w + x] = -1
        for (y in 60..100) for (x in 2..13) pixels[y * w + x] = (0xff000000.toInt() or ((x * 15) shl 16) or (y shl 8))
        for (y in 140..200) for (x in 24..84) pixels[y * w + x] = (0xff000000.toInt() or ((x * 2) shl 16) or (y shl 8) or 50)
        val boxes = MediaRegionDetector.detect(pixels, w, h)
        assertEquals(1, boxes.size)
        assertTrue(boxes.single().contains(300f, 900f))
    }
    @Test fun clippedGrayTextCannotBecomeASticker() {
        val w = 180; val h = 300
        val pixels = IntArray(w * h) { 0xffeeeeee.toInt() }
        for (y in 0..7) for (x in 45..110) {
            val gray = (x * 13 + y * 7) % 160
            pixels[y * w + x] = 0xff000000.toInt() or (gray shl 16) or (gray shl 8) or gray
        }
        assertTrue(MediaRegionDetector.detect(pixels, w, h).isEmpty())
    }
    @Test fun clippedGroupNicknameMovesToSenderEvidenceWhenBubbleAppears() {
        val s = Session(config = CaptureConfig(group = true, direction = Direction.NEWER))
        val assembler = ChatAssembler(s)
        assembler.merge(listOf(Candidate("小林", Side.LEFT, Kind.TEXT, Box(125f, 980f, 190f, 1008f),
            listOf("未定位气泡，请核对", "画面边缘，可能不完整"))), "first", 1000f)
        assembler.merge(listOf(Candidate("明天见", Side.LEFT, Kind.TEXT, Box(125f, 850f, 600f, 940f), sender = "小林")), "second", 1000f, -160f)
        assertEquals(1, s.count())
        assertEquals("小林", s.messages.single().sender)
        assertEquals("first", s.messages.single().senderEvidence!!.single().frameId)
    }
}
