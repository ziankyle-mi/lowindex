package com.lowindex.parser

import com.lowindex.data.Article
import com.lowindex.data.ArticleSection
import com.lowindex.data.InfoboxRow
import com.lowindex.data.OutlineItem
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Deterministic, zero-AI local cleaner and zlib codec for Wikipedia articles.
 * Strips images, SVGs, references, citations, edit markers, and script/style tags.
 */
object WikiArticleCleaner {

    private val json = Json { ignoreUnknownKeys = true }

    private val skipSections = setOf(
        "see also",
        "references",
        "notes",
        "further reading",
        "external links",
        "bibliography",
        "sources",
        "citations",
        "explanatory notes",
        "gallery",
        "works cited",
        "footnotes",
    )

    private val noiseBlockRegex = Regex(
        pattern = "(?is)<(script|style|noscript|figure|svg|audio|video|picture)[^>]*>.*?</\\1>",
    )
    private val shortDescRegex = Regex(
        pattern = "(?is)<div[^>]*class=\"[^\"]*shortdescription[^\"]*\"[^>]*>(.*?)</div>",
    )
    private val navOrRefDivRegex = Regex(
        pattern = "(?is)<div[^>]*class=\"[^\"]*(?:navbox|reflist|hatnote|shortdescription|toc|thumb|gallery|sistersitebox|noprint)[^\"]*\"[^>]*>.*?</div>",
    )
    private val noiseTableRegex = Regex(
        pattern = "(?is)<table[^>]*class=\"[^\"]*(?:navbox|sidebar|metadata|ambox|mbox-small)[^\"]*\"[^>]*>.*?</table>",
    )
    private val imgTagRegex = Regex("(?is)<img[^>]*>")
    private val refSupRegex = Regex("(?is)<sup[^>]*class=\"[^\"]*(?:reference|noprint|Inline-Template)[^\"]*\"[^>]*>.*?</sup>")
    private val editSpanRegex = Regex("(?is)<span[^>]*class=\"[^\"]*mw-editsection[^\"]*\"[^>]*>.*?</span>")
    private val citationBracketRegex = Regex("\\[\\s*(?:\\d+|[a-z]|citation needed|note \\d+)\\s*]", RegexOption.IGNORE_CASE)
    private val editTextRegex = Regex("\\[\\s*edit\\s*]", RegexOption.IGNORE_CASE)
    private val htmlTagRegex = Regex("(?is)<[^>]+>")
    private val whitespaceRegex = Regex("\\s+")
    private val punctSpaceRegex = Regex("\\s+([,.;:!?])")
    private val openParenRegex = Regex("([(\\[{])\\s+")
    private val closeParenRegex = Regex("\\s+([)\\]}])")
    private val isoDupDateRegex = Regex("\\s*\\(\\s*\\d{4}-\\d{2}-\\d{2}\\s*\\)")
    private val sentenceSplitRegex = Regex("(?<=[.!?])\\s+(?=[A-Z0-9\"'(])")

    private val headingRegex = Regex("(?is)<(h[23])[^>]*>(.*?)</\\1>")
    private val infoboxRegex = Regex("(?is)<table[^>]*class=\"[^\"]*infobox[^\"]*\"[^>]*>(.*?)</table>")
    private val tableRowRegex = Regex("(?is)<tr[^>]*>(.*?)</tr>")
    private val thRegex = Regex("(?is)<th[^>]*>(.*?)</th>")
    private val tdRegex = Regex("(?is)<td[^>]*>(.*?)</td>")
    private val paragraphRegex = Regex("(?is)<p[^>]*>(.*?)</p>")

    fun decodeHtmlEntities(input: String): String {
        var out = input
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
            .replace("&minus;", "−")
        out = Regex("&#(\\d+);").replace(out) { match ->
            match.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: ""
        }
        out = Regex("&#x([0-9a-fA-F]+);").replace(out) { match ->
            match.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: ""
        }
        return out
    }

    fun cleanText(rawHtmlOrText: String): String {
        val noTags = htmlTagRegex.replace(rawHtmlOrText, " ")
        val decoded = decodeHtmlEntities(noTags)
        val noCitations = citationBracketRegex.replace(decoded, "")
        val noEdit = editTextRegex.replace(noCitations, "")
        var out = whitespaceRegex.replace(noEdit.replace("\u00a0", " ").replace("\u200b", ""), " ").trim()
        out = isoDupDateRegex.replace(out, "")
        out = punctSpaceRegex.replace(out, "$1")
        out = openParenRegex.replace(out, "$1")
        out = closeParenRegex.replace(out, "$1")
        return whitespaceRegex.replace(out, " ").trim()
    }

    fun firstSentence(text: String, maxLen: Int = 240): String {
        val cleaned = cleanText(text)
        if (cleaned.isEmpty()) return ""
        val first = sentenceSplitRegex.split(cleaned).firstOrNull().orEmpty()
        if (first.length <= maxLen) return first
        val cut = first.lastIndexOf(' ', maxLen - 1)
        val base = if (cut > 40) first.substring(0, cut) else first.substring(0, maxLen - 1)
        return base.trimEnd(' ', ',', ';', ':') + "…"
    }

    fun sanitizeFtsQuery(raw: String): String =
        raw.split(whitespaceRegex)
            .map { it.replace(Regex("[^\\p{L}\\p{N}]"), "") }
            .filter { it.isNotBlank() && it.uppercase(Locale.ROOT) !in setOf("AND", "OR", "NOT", "NEAR") }
            .joinToString(" ") { "${it.lowercase(Locale.ROOT)}*" }

    fun parseHtmlArticle(
        title: String,
        rawHtml: String,
        category: String = "General",
    ): Article? {
        val extractedShortDesc = shortDescRegex.find(rawHtml)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { cleanText(it) }
            ?.takeIf { it.isNotBlank() && it.lowercase(Locale.ROOT) !in setOf("none", "n/a") }
            ?.let { desc ->
                if (desc.length <= 160) desc
                else {
                    val cut = desc.lastIndexOf(' ', 159)
                    (if (cut > 40) desc.substring(0, cut) else desc.substring(0, 159)).trimEnd(' ', ',', ';', ':') + "…"
                }
            }

        var html = noiseBlockRegex.replace(rawHtml, " ")
        html = navOrRefDivRegex.replace(html, " ")
        html = noiseTableRegex.replace(html, " ")
        html = imgTagRegex.replace(html, " ")
        html = refSupRegex.replace(html, "")
        html = editSpanRegex.replace(html, "")

        val infobox = mutableListOf<InfoboxRow>()
        val infoboxMatch = infoboxRegex.find(html)
        if (infoboxMatch != null) {
            for (rowMatch in tableRowRegex.findAll(infoboxMatch.groupValues[1])) {
                val rowHtml = rowMatch.groupValues[1]
                val th = thRegex.find(rowHtml)?.groupValues?.get(1) ?: continue
                val td = tdRegex.find(rowHtml)?.groupValues?.get(1) ?: continue
                val label = cleanText(th)
                val value = cleanText(td)
                if (label.isNotEmpty() && value.isNotEmpty() && label.length <= 48 && value.length <= 220) {
                    val low = label.lowercase(Locale.ROOT)
                    if (low !in setOf("signature", "website", "preceded by", "succeeded by") &&
                        infobox.none { it.label.equals(label, ignoreCase = true) }
                    ) {
                        infobox.add(InfoboxRow(label, value))
                    }
                }
                if (infobox.size >= 10) break
            }
            html = html.removeRange(infoboxMatch.range)
        }

        val headings = headingRegex.findAll(html).toList()
        val leadChunk = if (headings.isNotEmpty()) html.substring(0, headings.first().range.first) else html
        val leadParagraphs = paragraphRegex.findAll(leadChunk)
            .map { cleanText(it.groupValues[1]) }
            .filter { it.length >= 30 }
            .toList()

        if (leadParagraphs.isEmpty()) return null

        val sections = mutableListOf<ArticleSection>()
        val outline = mutableListOf<OutlineItem>()

        for (i in headings.indices) {
            val match = headings[i]
            val level = if (match.groupValues[1].lowercase(Locale.ROOT) == "h2") 2 else 3
            val headingText = cleanText(match.groupValues[2])
            if (headingText.isEmpty() || headingText.lowercase(Locale.ROOT) in skipSections) continue

            val start = match.range.last + 1
            val end = if (i + 1 < headings.size) headings[i + 1].range.first else html.length
            val chunk = html.substring(start, end)
            val paras = paragraphRegex.findAll(chunk)
                .map { cleanText(it.groupValues[1]) }
                .filter { it.length >= 20 }
                .toList()
            if (paras.isEmpty()) continue

            val body = paras.joinToString("\n\n")
            sections.add(ArticleSection(headingText, body, level))
            if (level == 2 && outline.size < 16) {
                outline.add(OutlineItem(headingText, firstSentence(body), 2))
            }
        }

        val fullSections = buildList {
            add(ArticleSection("Overview", leadParagraphs.joinToString("\n\n"), 2))
            addAll(sections)
        }
        val wordCount = fullSections.sumOf { it.body.split(whitespaceRegex).count { token -> token.isNotBlank() } }
        val slug = title.trim().replace(" ", "_")
        val timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())

        val shortDesc = extractedShortDesc ?: firstSentence(leadParagraphs.first(), maxLen = 140)

        return Article(
            slug = slug,
            title = title,
            shortDesc = shortDesc,
            category = category,
            wikiUrl = "https://en.wikipedia.org/wiki/$slug",
            leadSummary = leadParagraphs.take(2).joinToString("\n\n"),
            infobox = infobox,
            outline = outline,
            fullSections = fullSections,
            wordCount = wordCount,
            updatedAt = timestamp,
            isCachedOnline = true,
        )
    }

    fun compressSections(sections: List<ArticleSection>): ByteArray {
        val raw = json.encodeToString(sections).toByteArray(Charsets.UTF_8)
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(raw)
        deflater.finish()
        val buffer = ByteArray(4096)
        val out = ByteArrayOutputStream(raw.size / 2 + 64)
        while (!deflater.finished()) {
            val count = deflater.deflate(buffer)
            out.write(buffer, 0, count)
        }
        deflater.end()
        return out.toByteArray()
    }

    fun decompressSections(compressed: ByteArray): List<ArticleSection> {
        if (compressed.isEmpty()) return emptyList()
        return runCatching {
            val inflater = Inflater()
            inflater.setInput(compressed)
            val buffer = ByteArray(4096)
            val out = ByteArrayOutputStream(compressed.size * 3)
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0 && inflater.needsInput()) break
                out.write(buffer, 0, count)
            }
            inflater.end()
            json.decodeFromString<List<ArticleSection>>(out.toString(Charsets.UTF_8.name()))
        }.getOrDefault(emptyList())
    }

    fun decodeInfobox(rawJson: String): List<InfoboxRow> =
        runCatching { json.decodeFromString<List<InfoboxRow>>(rawJson) }.getOrDefault(emptyList())

    fun decodeOutline(rawJson: String): List<OutlineItem> =
        runCatching { json.decodeFromString<List<OutlineItem>>(rawJson) }.getOrDefault(emptyList())

    fun encodeInfobox(rows: List<InfoboxRow>): String = json.encodeToString(rows)

    fun encodeOutline(items: List<OutlineItem>): String = json.encodeToString(items)
}
