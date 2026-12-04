package com.nononsenseapps.feeder.model

import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.io.ByteArrayInputStream
import java.util.Locale

private const val GOOGLE_NEWS_HOST = "news.google.com"

/**
 * The site an article comes from, as a lowercase host without a leading "www.",
 * such as "politico.com". This is what "Ignore this source" ignores.
 *
 * A Google News item links to news.google.com, so its site is the publisher the
 * item names in `<source url="...">`. Without one, a Google News item has no
 * site. Every other item's site is its link's host.
 */
fun sourceHost(
    link: String?,
    sourceUrl: String?,
): String? =
    link.siteHost().let { linkHost ->
        when (linkHost) {
            GOOGLE_NEWS_HOST -> sourceUrl.siteHost()
            else -> linkHost
        }
    }

private fun String?.siteHost(): String? =
    host()
        ?.lowercase(Locale.ROOT)
        ?.removePrefix("www.")
        ?.takeIf { it.isNotBlank() }

/**
 * Maps each RSS item's link to the URL of the publisher it names in
 * `<source url="...">`. The feed parser (gofeed) drops that element, so it is
 * read here with a second pass over the feed, only for feeds that contain one.
 */
fun rssItemSourceUrls(body: ByteArray): Map<String, String> {
    // Latin-1 maps each byte to one char, so this finds the ASCII tag in any ASCII-compatible encoding
    if (!String(body, Charsets.ISO_8859_1).contains("<source")) {
        return emptyMap()
    }
    val doc = Jsoup.parse(ByteArrayInputStream(body), null, "", Parser.xmlParser())
    return buildMap {
        for (item in doc.select("item")) {
            val link = item.selectFirst("> link")?.text()?.trim() ?: continue
            val sourceUrl = item.selectFirst("> source[url]")?.attr("url") ?: continue
            put(link, sourceUrl)
        }
    }
}
