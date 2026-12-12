package dev.scrolltext.core

/** Compare independent line recognition with the page readings after spatial assembly. */
object ProseReview {
    private val han = Regex("[\\u3400-\\u9fff]+")
    private val technical = Regex("""https?://|www\.|[\x60@<>=\\{}]""", RegexOption.IGNORE_CASE)
    private val literal = Regex("""[A-Za-z]+|[+-]?\d+(?:[.,:/-]\d+)*%?""")
    private val numericSpace = Regex("""(?<=\d)([.,×])\s+(?=\d)""")
    private val dimension = Regex("""(?<=\d)[xX]\s*(?=\d)""")
    private val decimal = Regex("""(?<=\d)\.(?=\d)""")

    private fun eligible(line: ArticleLine): Boolean = line.kind == BlockKind.TEXT && !line.edited &&
        !line.clipped && !ArticleExport.hasMath(line) && line.text.count { it.isHan() } >= 3 &&
        !technical.containsMatchIn(line.text)

    fun shouldRead(line: ArticleLine): Boolean = eligible(line) && line.source.isNotEmpty() &&
        (line.needsReview || line.confidence < .80 || line.readings.size > 1) &&
        line.box.width <= line.box.height * 37

    private fun Char.isHan() = this in '\u3400'..'\u9fff'

    // Restrict typography changes to punctuation touching Chinese prose. This leaves
    // times, thousands separators, decimals and English phrases intact.
    private fun punctuation(text: String) = buildString {
        for ((i, c) in text.withIndex()) {
            if (c !in ",:;?!") {
                append(c)
                continue
            }
            val adjacent = text.take(i).lastOrNull { !it.isWhitespace() }?.isHan() == true ||
                text.drop(i + 1).firstOrNull { !it.isWhitespace() }?.isHan() == true
            append(if (!adjacent) c else when (c) {
                ',' -> '，'
                ':' -> '：'
                ';' -> '；'
                '?' -> '？'
                '!' -> '！'
                else -> c
            })
        }
    }.replace(numericSpace, "$1")

    // Each Han run has to occupy the same position among the original numbers,
    // Latin words and symbols. Use the original spacing for everything else.
    private fun structure(text: String) = han.split(text).map { it.trim() }

    private fun preservesLiterals(original: String, extended: String): Boolean {
        val found = literal.findAll(extended).iterator()
        return literal.findAll(original).all { token ->
            found.asSequence().any { it.value == token.value }
        }
    }

    private fun sentenceEnd(text: String, proposed: String): String {
        if (!proposed.endsWith('。') || text.isEmpty()) return text
        if (text.endsWith(".。") && text.getOrNull(text.length - 3)?.isHan() == true) return text.dropLast(2) + '。'
        val stem = text.dropLastWhile { it == '.' || it == '，' }
        if (text.length - stem.length > 1 || stem.lastOrNull()?.let { it.isHan() || it.isDigit() } != true) return text
        return stem + '。'
    }

    private fun confirmedNotation(original: String, proposed: String, readings: List<Reading>): Boolean {
        // Require two page observations before putting a missing decimal point back.
        // Never substitute a digit or remove a recorded decimal point.
        if (proposed.filter(Char::isDigit) != original.filter(Char::isDigit)) return false
        val pattern = structure(proposed)
        val votes = readings.filter { structure(punctuation(it.text)) == pattern }.sumOf { it.count }
        if (votes == 0) return false
        if (structure(original).map { it.filterNot(Char::isWhitespace) } == pattern.map { it.filterNot(Char::isWhitespace) }) {
            return readings.any { punctuation(it.text) == proposed }
        }
        if (votes >= 2 && decimal.findAll(proposed).any {
                structure(proposed.removeRange(it.range)) == structure(original)
            }) return true
        return '×' in proposed && structure(dimension.replace(original, "×")) == pattern
    }

    fun apply(line: ArticleLine, candidate: String?, confidence: Double) {
        if (!eligible(line)) return
        val original = punctuation(line.text)
        line.text = original
        if (candidate.isNullOrBlank() || confidence < .90) return
        val proposed = punctuation(candidate.trim())
        val pattern = structure(proposed)
        // A page border can be read as an extra vertical bar at the start of a line.
        val border = original.startsWith('|') && original.count { it == '|' } == 1 &&
            original.getOrNull(1)?.isHan() == true && proposed.firstOrNull()?.isHan() == true &&
            proposed.count { it.isHan() } >= 12 && confidence >= .99 && line.confidence < .70 &&
            line.readings.none { it.count > 1 && it.text.startsWith('|') }
        val base = sentenceEnd(if (border) original.drop(1) else original, proposed)
        val pageVotes = line.readings.filter { it.weight >= line.sourceQuality * .5 }
        val readings = pageVotes.map { punctuation(it.text) }
        // A truncated row can lack a prefix or suffix. Require a second frame with
        // the same literal tokens as the independent model before restoring them.
        val template = when {
            structure(base) == pattern -> base
            confidence >= .985 && confirmedNotation(base, proposed, pageVotes) -> proposed
            else -> readings.map { sentenceEnd(it, proposed) }.firstOrNull {
                structure(it) == pattern && it.count(Char::isLetterOrDigit) > original.count(Char::isLetterOrDigit) &&
                    similarity(normalizedText(original), normalizedText(it)) >= .70 && preservesLiterals(original, it)
            }
        }
        if (template == null) {
            if (confidence >= .97 && similarity(normalizedText(original), normalizedText(proposed)) >= .80 &&
                proposed !in readings) line.readings.add(0, Reading(proposed, confidence, 1))
            line.needsReview = true
            return
        }
        val words = han.findAll(proposed).iterator()
        var corrected = han.replace(template) { words.next().value }
        val conflict = readings.any { structure(sentenceEnd(it, proposed)) != pattern }
        if (original == corrected) {
            line.needsReview = conflict
            return
        }
        // A narrow line image can drop characters. Prefer a full-length page
        // reading if it matches the surviving glyphs better than the current text.
        if (corrected.count { it.isHan() } < original.count { it.isHan() } && corrected !in readings &&
            confidence < .995) {
            val target = normalizedText(corrected)
            val best = readings.filter { structure(it) == pattern && it.count { c -> c.isHan() } >= original.count { c -> c.isHan() } }
                .maxByOrNull { similarity(normalizedText(it), target) }
            if (best != null && similarity(normalizedText(best), target) > similarity(normalizedText(original), target)) {
                corrected = best
            } else if (confidence < .99) {
                line.needsReview = true
                return
            }
        }
        val agreement = similarity(normalizedText(original), normalizedText(corrected))
        val supported = corrected in readings
        val strong = line.confidence >= .80 || line.readings.any { it.count >= 2 && punctuation(it.text) == original }
        val threshold = if (supported) .91 else if (strong || template != base) .97 else .94
        if (agreement >= (if (border) .74 else .80) && confidence >= threshold) {
            if (!supported) line.readings.add(0, Reading(corrected, confidence, 1))
            line.text = corrected
            line.confidence = confidence
            line.needsReview = conflict || (!supported && corrected != base)
            return
        }
        line.needsReview = true
    }
}
