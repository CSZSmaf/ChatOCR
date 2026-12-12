package dev.scrolltext.core

object ArticleExport {
    const val gapText = "回看录屏，补全这段内容。"
    fun displayText(line: ArticleLine): String = when {
        line.edited -> line.text
        line.kind == BlockKind.GAP && line.text == "此处画面无法可靠衔接，请回看录屏补充。" -> gapText
        line.kind == BlockKind.FORMULA && line.text == "\\text{公式识别失败，请校对原图}" -> "\\text{对照原图校对公式}"
        else -> line.text
    }

    fun escapeHtml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")

    /** Join wrapped prose geometrically; explicit gaps, equations and larger paragraph spaces remain. */
    fun paragraphs(lines: List<ArticleLine>): List<String> {
        val sorted = lines.sortedWith(compareBy<ArticleLine> { it.box.top }.thenBy { it.box.left })
        val heights = sorted.filter { it.kind == BlockKind.TEXT && !it.clipped }.map { it.box.height }.sorted()
        val bodyHeight = if (heights.size >= 5) heights[heights.size / 2] else 0.0
        val result = mutableListOf<String>()
        var paragraph = StringBuilder()
        var previous: ArticleLine? = null
        fun flush() { if (paragraph.isNotEmpty()) { result += paragraph.toString(); paragraph = StringBuilder() } }
        for (line in sorted) {
            if (line.kind != BlockKind.TEXT) {
                flush()
                result += if (line.kind == BlockKind.FORMULA) "\$\$\n${displayText(line)}\n\$\$" else "> [待补充 · ${timeLabel(line.timeMs)}] ${displayText(line)}"
                previous = null; continue
            }
            val p = previous
            val gap = if (p != null) line.box.top - p.box.bottom else 0.0
            // Short English lines without ascenders or descenders have a smaller
            // bounding box. Measure their spacing against the normal line pitch.
            val uniformPitch = p != null && bodyHeight > 0 &&
                line.box.centerY - p.box.centerY <= bodyHeight * 2.0 &&
                minOf(line.box.height, p.box.height) >= bodyHeight * .7
            val newParagraph = p == null || (gap > maxOf(line.box.height, p.box.height) * .95 && !uniformPitch) ||
                (line.edited && '\n' in line.text) || (p.edited && '\n' in p.text) ||
                line.box.left - p.box.left > line.box.height * 1.3 ||
                Regex("^(第.{1,8}[章节]|[一二三四五六七八九十]+[、.]|[0-9]+[.、]\\s|[•●◆])").containsMatchIn(line.text) ||
                line.box.height > p.box.height * 1.35 || p.box.height > line.box.height * 1.35
            if (newParagraph) flush()
            if (paragraph.isNotEmpty() && paragraph.last().isAsciiWord() && line.text.firstOrNull()?.isAsciiWord() == true) paragraph.append(' ')
            paragraph.append(line.text.trim()); previous = line
        }
        flush(); return result
    }

    private fun Char.isAsciiWord() = code < 128 && (isLetterOrDigit() || this in ",.;:?!")
    fun timeLabel(ms: Long) = "%02d:%02d".format(ms / 60000, ms / 1000 % 60)
    fun hasMath(line: ArticleLine) = line.kind == BlockKind.FORMULA || line.formulaParts.isNotEmpty() || Regex("\\$[^$]+\\$").containsMatchIn(line.text)
    fun markdown(title: String, lines: List<ArticleLine>) = "# $title\n\n" +
        (if (lines.any { it.needsReview && hasMath(it) }) "> 公式待校对，可对照原图修改。\n\n" else "") +
        paragraphs(lines).joinToString("\n\n") + "\n"

    fun html(title: String, lines: List<ArticleLine>, fontSize: Int = 18, dark: Boolean = false, showHeader: Boolean = true, sourceUrl: (ArticleLine) -> String? = { null }): String {
        val body = buildString {
            val group = mutableListOf<ArticleLine>()
            fun flush() {
                for (p in paragraphs(group)) {
                    if (p.startsWith("\$\$\n")) append("<div class=equation>" + escapeHtml(p) + "</div>")
                    else append("<p>" + escapeHtml(p).replace("\n", "<br>") + "</p>")
                }
                group.clear()
            }
            for (line in lines) {
                val source = if (line.needsReview && hasMath(line)) sourceUrl(line) else null
                if (source == null) group += line else {
                    flush()
                    append("<figure><img src=\"${escapeHtml(source)}\" alt=\"含公式内容的原始画面\"><figcaption>公式待校对 · 显示原图</figcaption>")
                    append("<details class=candidate><summary>查看公式识别结果</summary><pre>${escapeHtml(displayText(line))}</pre></details></figure>")
                }
            }
            flush()
        }
        return """<!doctype html><html lang="zh-CN"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${escapeHtml(title)}</title>
<link rel="stylesheet" href="katex/katex.min.css"><style>body{margin:0;background:${if(dark) "#121521" else "#f8f9fd"};color:${if(dark) "#dadff0" else "#1b2035"};font:${fontSize.coerceIn(14,26)}px/1.95 system-ui,sans-serif}main{max-width:700px;margin:auto;padding:${if (showHeader) 30 else 2}px 24px 60px}h1{font-size:1.5em;line-height:1.5;letter-spacing:-.025em;font-weight:650;margin:14px 0 26px;padding-bottom:24px;border-bottom:1px solid ${if(dark) "#404862" else "#e5e9ff"}}p{overflow-wrap:anywhere;margin:1.1em 0}.equation{overflow-x:auto;padding:14px 12px;background:${if(dark) "#232b48" else "#eef0ff"};border-radius:12px;margin:24px 0}.katex{font-size:1.1em}small{color:${if(dark) "#dadff0" else "#1b2035"};font-size:14px}img{max-width:100%}@media print{body{background:white;color:black}main{max-width:none}}</style></head><body><main>${if (showHeader) "<h1>${escapeHtml(title)}</h1>" else ""}$body</main>
<style>figure{margin:24px 0;padding:14px;background:${if(dark) "#232b48" else "#eef0ff"};border-radius:12px}figure img{display:block;max-height:240px;object-fit:contain;margin:auto;border-radius:4px}figcaption,summary{font-size:14px;color:${if(dark) "#dadff0" else "#1b2035"};margin-top:12px}pre{white-space:pre-wrap;font-size:14px;overflow-wrap:anywhere}summary{cursor:pointer}</style><script src="katex/katex.min.js"></script><script src="katex/contrib/auto-render.min.js"></script><script>if(window.renderMathInElement)renderMathInElement(document.querySelector('main'),{delimiters:[{left:'$$$$',right:'$$$$',display:true},{left:'$',right:'$',display:false}],throwOnError:false,trust:false,strict:'ignore',ignoredClasses:['candidate']});</script></body></html>""".replace("'$$$$'", "'\$\$'")
    }
}
