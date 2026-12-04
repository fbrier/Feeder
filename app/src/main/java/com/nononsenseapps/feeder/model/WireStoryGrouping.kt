package com.nononsenseapps.feeder.model

import com.nononsenseapps.feeder.db.room.GroupMember
import com.nononsenseapps.feeder.db.room.GroupingCandidate
import org.jsoup.Jsoup
import java.time.Duration
import java.util.Locale

/**
 * The one rule deciding whether two feed items carry the same wire story.
 *
 * Two items are the same story when they have the same normalized headline
 * and come from different feeds, or when they are Google News items whose
 * coverage lists (the description's list of related articles) list each other
 * and whose headlines share at least [MIN_SHARED_WORDS] words.
 *
 * When unsure it doesn't group: a missed duplicate beats a wrong grouping.
 */
object WireStoryGrouping {
    val WINDOW: Duration = Duration.ofHours(48)

    private const val MIN_KEY_WORDS = 4
    private const val MIN_SHARED_WORDS = 2

    private const val GOOGLE_ARTICLES = "news.google.com/rss/articles/"
    private val googleArticleId = "^https?://news\\.google\\.com/rss/articles/([^/?#]+)".toRegex()

    // Words too common to show two headlines tell the same story
    private val STOP_WORDS =
        (
            "a an the and or but of to in on at for from by with as into about over up down out before " +
                "after is are was were be been has have had will would can could not no it its this that " +
                "these those says say said more than new"
        ).split(' ').toSet()

    private val whitespace = "\\s+".toRegex()
    private val sourceSeparator = " [-–—] ".toRegex()
    private val dropped = "['’‘.]".toRegex()
    private val possessive = "(?<=\\p{L})['’‘]s\\b".toRegex(RegexOption.IGNORE_CASE)
    private val notLetterOrDigit = "[^\\p{L}\\p{N}]+".toRegex()

    /**
     * Normalizes a headline: lowercase, punctuation removed and a trailing
     * " - Source name" removed. Returns null when the result is too short to be
     * distinctive, so such headlines never group.
     *
     * A trailing " - tail" counts as a source name only when the item's own
     * snippet names it right after the headline, as Google News items do
     * ("Headline&nbsp;&nbsp;Reuters"). A snippet that repeats the title's own
     * " - tail" is only echoing the headline, so it is no evidence. Any other
     * tail, such as a place or a product, is part of the headline.
     */
    fun headlineKey(
        title: String,
        snippet: String,
    ): String? = headline(title, snippet).takeIf { it.wordCount() >= MIN_KEY_WORDS }

    /**
     * The Google News article id of a link: the path segment after
     * `news.google.com/rss/articles/`, without query string or fragment.
     * Null for any other link.
     */
    fun articleId(link: String?): String? = link?.let { googleArticleId.find(it.trim())?.groupValues?.get(1) }

    /**
     * The Google News article ids an item's description links to, in order and
     * space-separated. Google lists the item itself first, then its related
     * coverage. Null when the description links to no Google News article.
     */
    fun coverageArticleIds(html: String): String? {
        if (!html.contains(GOOGLE_ARTICLES)) {
            return null
        }
        return Jsoup
            .parse(html)
            .select("a[href]")
            .mapNotNull { articleId(it.attr("href")) }
            .distinct()
            .joinToString(" ")
            .ifEmpty { null }
    }

    /**
     * Maps each source item to the primary it duplicates: the lowest-id target,
     * stored earlier and published within [WINDOW] of it, that either has the
     * same headline key and comes from a different feed, or lists the source in
     * its coverage while the source lists it (see [listEachOther]). Only direct
     * matches count: two items that both list a third are not linked through it.
     * Sources without a match are left out.
     */
    fun findPrimaries(
        sources: List<GroupingCandidate>,
        targets: List<GroupingCandidate>,
    ): Map<Long, Long> {
        val targetsByKey = targets.groupBy { headlineKey(it.title, it.snippet) }
        val targetsByArticle = targets.groupBy { articleId(it.link) }
        return buildMap {
            for (source in sources) {
                val pubDate = source.pubDate ?: continue
                val sameHeadline =
                    headlineKey(source.title, source.snippet)
                        ?.let { targetsByKey[it] }
                        .orEmpty()
                        .filter { it.feedId != source.feedId }
                val listed =
                    source
                        .coverage()
                        .flatMap { targetsByArticle[it].orEmpty() }
                        .filter { listEachOther(source, it) }
                (sameHeadline + listed)
                    .filter { target ->
                        target.id < source.id &&
                            target.pubDate?.let { Duration.between(it, pubDate).abs() <= WINDOW } == true
                    }.minByOrNull { it.id }
                    ?.let { put(source.id, it.id) }
            }
        }
    }

    /**
     * Two different Google News articles whose coverage lists contain each
     * other, with headlines sharing at least [MIN_SHARED_WORDS] words that
     * aren't stop words. Google's coverage is broad related coverage, so one
     * item listing another is not enough.
     */
    private fun listEachOther(
        a: GroupingCandidate,
        b: GroupingCandidate,
    ): Boolean {
        val idA = articleId(a.link) ?: return false
        val idB = articleId(b.link) ?: return false
        return idA != idB &&
            idB in a.coverage() &&
            idA in b.coverage() &&
            (headlineWords(a) intersect headlineWords(b)).size >= MIN_SHARED_WORDS
    }

    private fun GroupingCandidate.coverage(): Set<String> = coverageArticleIds?.split(' ')?.toSet().orEmpty()

    /**
     * The headline's words for [listEachOther], without stop words or a
     * possessive 's (straight or curly), so "Google’s" counts as "google".
     */
    private fun headlineWords(candidate: GroupingCandidate): Set<String> =
        headline(candidate.title.replace(possessive, ""), candidate.snippet.replace(possessive, ""))
            .split(' ')
            .filter { it.isNotEmpty() && it !in STOP_WORDS }
            .toSet()

    /**
     * The normalized headline with a trailing source name removed, as
     * described on [headlineKey].
     */
    private fun headline(
        title: String,
        snippet: String,
    ): String {
        val trimmed = title.trim().replace(whitespace, " ")
        return sourceSeparator.findAll(trimmed).lastOrNull()?.let { separator ->
            val head = normalize(trimmed.substring(0, separator.range.first))
            val rawTail = trimmed.substring(separator.range.last + 1)
            val tail = normalize(rawTail)
            val echoesTitle = Regex(sourceSeparator.pattern + Regex.escape(rawTail)).containsMatchIn(snippet.replace(whitespace, " "))
            head.takeIf {
                head.isNotEmpty() &&
                    tail.isNotEmpty() &&
                    !echoesTitle &&
                    " ${normalize(snippet)} ".contains(" $head $tail ")
            }
        } ?: normalize(trimmed)
    }

    /**
     * When a group's primary is hidden, its lowest-id copy that isn't becomes the
     * primary, so the story still shows once, counting only its visible copies.
     *
     * Maps each member to move to its new primary: the promoted copy to null,
     * first, then every other member of its group, the old primary included.
     * Groups whose primary is visible, or whose every copy is hidden, stay as
     * they are.
     */
    fun promotions(members: List<GroupMember>): Map<Long, Long?> =
        buildMap {
            for ((primaryId, group) in members.groupBy { it.primaryItemId ?: it.id }) {
                if (group.none { it.id == primaryId && it.blocked }) continue
                val promoted = group.filter { !it.blocked }.minByOrNull { it.id } ?: continue
                put(promoted.id, null)
                for (member in group) {
                    if (member.id != promoted.id) put(member.id, promoted.id)
                }
            }
        }

    private fun normalize(text: String): String =
        text
            .lowercase(Locale.ROOT)
            .replace(dropped, "")
            .replace(notLetterOrDigit, " ")
            .trim()

    private fun String.wordCount(): Int = if (isEmpty()) 0 else split(' ').size
}
