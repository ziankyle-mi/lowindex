package com.lowindex.parser

import com.lowindex.data.ArticleSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WikiArticleCleanerTest {

    @Test
    fun parseHtmlArticle_extractsShortDescInfoboxLeadAndOutlinesWithoutClutter() {
        val sampleHtml = """
            <div class="mw-parser-output">
                <div class="shortdescription">Apparent contradiction about extraterrestrial life</div>
                <div class="hatnote">For other uses, see Fermi.</div>
                <table class="infobox">
                    <tr><th>Field</th><td>Astrobiology<sup class="reference">[1]</sup></td></tr>
                    <tr><th>Named after</th><td>Enrico Fermi</td></tr>
                    <tr><th>Website</th><td>https://example.com</td></tr>
                </table>
                <script>alert("noise")</script>
                <figure><img src="x.png" /><figcaption>Ignore me</figcaption></figure>
                <p>The Fermi paradox is the discrepancy between the lack of conclusive evidence of advanced extraterrestrial life and its apparent likelihood.<sup class="reference">[1]</sup></p>
                <p>Given the age of the universe, interstellar probes could cross the Milky Way within a few million years.[citation needed]</p>
                <h2>Basis<span class="mw-editsection">[edit]</span></h2>
                <p>The paradox rests on the scale of the observable universe. It combines astronomy with the principle of mediocrity.</p>
                <h2>Great Filter</h2>
                <p>Robin Hanson proposed that at least one evolutionary step is extraordinarily unlikely.[2]</p>
                <h2>References</h2>
                <p>Should never appear in the cleaned sections or outlines.</p>
                <div class="navbox">Navigation clutter</div>
            </div>
        """.trimIndent()

        val article = WikiArticleCleaner.parseHtmlArticle(
            title = "Fermi paradox",
            rawHtml = sampleHtml,
            category = "Science",
        )

        assertNotNull(article)
        article!!
        assertEquals("Fermi_paradox", article.slug)
        assertEquals("Apparent contradiction about extraterrestrial life", article.shortDesc)
        assertEquals("https://en.wikipedia.org/wiki/Fermi_paradox", article.wikiUrl)

        // Infobox keeps valid rows and skips Website
        assertEquals(2, article.infobox.size)
        assertEquals("Field", article.infobox[0].label)
        assertEquals("Astrobiology", article.infobox[0].value)

        // Clutter removed from lead
        assertFalse(article.leadSummary.contains("[1]"))
        assertFalse(article.leadSummary.contains("citation needed", ignoreCase = true))
        assertFalse(article.leadSummary.contains("alert"))
        assertFalse(article.leadSummary.contains("Ignore me"))

        // Outlines include h2 sections with first sentence and skip References
        assertEquals(2, article.outline.size)
        assertEquals("Basis", article.outline[0].heading)
        assertEquals("The paradox rests on the scale of the observable universe.", article.outline[0].first_sentence)
        assertEquals("Great Filter", article.outline[1].heading)
        assertFalse(article.outline[1].first_sentence.contains("[2]"))

        // Full sections include Overview + 2 cleaned sections
        assertEquals(3, article.fullSections.size)
        assertTrue(article.wordCount > 30)
    }

    @Test
    fun parseHtmlArticle_fallsBackToFirstSentenceWhenShortDescMissing() {
        val html = """
            <div class="mw-parser-output">
                <p>Kintsugi is the Japanese art of repairing broken pottery with lacquer dusted with powdered gold. It treats repair as part of an object's history.</p>
            </div>
        """.trimIndent()

        val article = WikiArticleCleaner.parseHtmlArticle("Kintsugi", html, "Arts")
        assertNotNull(article)
        assertEquals(
            "Kintsugi is the Japanese art of repairing broken pottery with lacquer dusted with powdered gold.",
            article!!.shortDesc,
        )
    }

    @Test
    fun zlibRoundTrip_preservesSectionsAndHandlesCorruptInputSafely() {
        val sections = listOf(
            ArticleSection("Overview", "Clean text with UTF-8: π, —, 日本語.", 2),
            ArticleSection("History", "Second section body paragraph.", 2),
        )
        val compressed = WikiArticleCleaner.compressSections(sections)
        assertTrue(compressed.isNotEmpty())

        val restored = WikiArticleCleaner.decompressSections(compressed)
        assertEquals(sections, restored)

        // Empty or corrupt bytes never throw
        assertEquals(emptyList<ArticleSection>(), WikiArticleCleaner.decompressSections(ByteArray(0)))
        assertEquals(emptyList<ArticleSection>(), WikiArticleCleaner.decompressSections(byteArrayOf(1, 2, 3, 4)))
    }

    @Test
    fun sanitizeFtsQuery_stripsSpecialCharsAndBooleanOperators() {
        assertEquals("fermi* paradox*", WikiArticleCleaner.sanitizeFtsQuery("Fermi paradox"))
        assertEquals("einstein* relativity*", WikiArticleCleaner.sanitizeFtsQuery("\"einstein\" OR NOT relativity!"))
        assertEquals("kintsugi*", WikiArticleCleaner.sanitizeFtsQuery("  kintsugi???  "))
        assertEquals("", WikiArticleCleaner.sanitizeFtsQuery("OR AND NOT ***"))
    }
}
