package com.nononsenseapps.feeder.model

import org.junit.Test
import kotlin.test.assertEquals

class SourceHostTest {
    @Test
    fun siteIsTheLinksHostWithoutWww() {
        val cases =
            listOf(
                Triple("https://www.politico.com/news/2026/12/03/story", null, "politico.com"),
                Triple("https://WWW.Politico.COM/a", null, "politico.com"),
                Triple("https://edition.cnn.com/2026/12/03/world/story", null, "edition.cnn.com"),
                Triple("http://thehill.com/policy/123", null, "thehill.com"),
                Triple("https://www2.example.org/a", null, "www2.example.org"),
                // Only the publisher Google News names replaces the link's host
                Triple("https://www.politico.com/a", "https://www.politico.eu", "politico.com"),
                Triple(null, null, null),
                Triple("", null, null),
                Triple("not a link", null, null),
                Triple("/relative/path", null, null),
            )
        for ((link, sourceUrl, expected) in cases) {
            assertEquals(expected, sourceHost(link, sourceUrl), "link=$link sourceUrl=$sourceUrl")
        }
    }

    @Test
    fun googleNewsItemsComeFromThePublisherTheyName() {
        val link = "https://news.google.com/rss/articles/CBMiggFBVV95cUxN?oc=5"
        val cases =
            listOf(
                "https://www.politico.com" to "politico.com",
                "https://thehill.com" to "thehill.com",
                "https://subscriber.politicopro.com" to "subscriber.politicopro.com",
                // Without a publisher, the item has no site rather than news.google.com
                null to null,
                "" to null,
            )
        for ((sourceUrl, expected) in cases) {
            assertEquals(expected, sourceHost(link, sourceUrl), "sourceUrl=$sourceUrl")
        }
    }

    @Test
    fun savedGoogleNewsFeedNamesEachItemsPublisher() {
        val body = javaClass.getResourceAsStream("google_news_item.xml")!!.use { it.readBytes() }

        val sourceUrls = rssItemSourceUrls(body)

        val hosts = sourceUrls.map { (link, sourceUrl) -> sourceHost(link, sourceUrl) }
        assertEquals(listOf("politico.com", "thehill.com"), hosts)
        // Matched by the same link the parser reports for the item
        assertEquals(
            "https://www.politico.com",
            sourceUrls[
                "https://news.google.com/rss/articles/CBMiggFBVV95cUxNTDBlM2VkcWtlcjdMeml4RGlHVlhKaG5jdVg5dy13T0txY19MRkhnMlBuVGgyclBaV2FJa2Zvd1NsNDlXbHAyT1JNRGx2cTBsYnVnVUJweHpsYWxzYmNWUlhFUldPZmJwRzF2NUZxQmg5MnRwQW56X2IybEhLMnJ4Umh3?oc=5",
            ],
        )
    }

    @Test
    fun feedsWithoutSourceElementsNameNoPublisher() {
        val body =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel><title>Foo</title>
            <item><title>A</title><link>https://www.politico.com/a</link></item>
            </channel></rss>
            """.trimIndent().toByteArray()

        assertEquals(emptyMap(), rssItemSourceUrls(body))
    }
}
