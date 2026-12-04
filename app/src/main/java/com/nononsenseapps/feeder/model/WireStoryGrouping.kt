package com.nononsenseapps.feeder.model

import com.nononsenseapps.feeder.db.room.GroupMember
import com.nononsenseapps.feeder.db.room.GroupingCandidate
import java.time.Duration
import java.util.Locale

/**
 * The one rule deciding whether two feed items carry the same wire story.
 *
 * When unsure it doesn't group: a missed duplicate beats a wrong grouping.
 */
object WireStoryGrouping {
    val WINDOW: Duration = Duration.ofHours(48)

    private const val MIN_KEY_WORDS = 4

    private val whitespace = "\\s+".toRegex()
    private val sourceSeparator = " [-–—] ".toRegex()
    private val dropped = "['’‘.]".toRegex()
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
    ): String? {
        val trimmed = title.trim().replace(whitespace, " ")
        val withoutSource =
            sourceSeparator.findAll(trimmed).lastOrNull()?.let { separator ->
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

        return withoutSource.takeIf { it.wordCount() >= MIN_KEY_WORDS }
    }

    /**
     * Maps each source item to the primary it duplicates: the lowest-id target
     * from a different feed, stored earlier, with the same headline key and
     * published within [WINDOW] of it. Sources without a match are left out.
     */
    fun findPrimaries(
        sources: List<GroupingCandidate>,
        targets: List<GroupingCandidate>,
    ): Map<Long, Long> {
        val targetsByKey = targets.groupBy { headlineKey(it.title, it.snippet) }
        return buildMap {
            for (source in sources) {
                val pubDate = source.pubDate ?: continue
                val key = headlineKey(source.title, source.snippet) ?: continue
                targetsByKey[key]
                    ?.filter { target ->
                        target.feedId != source.feedId &&
                            target.id < source.id &&
                            target.pubDate?.let { Duration.between(it, pubDate).abs() <= WINDOW } == true
                    }?.minByOrNull { it.id }
                    ?.let { put(source.id, it.id) }
            }
        }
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
