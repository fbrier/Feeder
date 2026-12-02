package com.nononsenseapps.feeder.model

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
    private const val MAX_SOURCE_WORDS = 5

    private val whitespace = "\\s+".toRegex()
    private val sourceSeparator = " [-–—] ".toRegex()
    private val dropped = "['’‘.]".toRegex()
    private val notLetterOrDigit = "[^\\p{L}\\p{N}]+".toRegex()

    /**
     * Normalizes a headline: lowercase, punctuation removed and a trailing
     * " - Source name" removed. Returns null when the result is too short to be
     * distinctive, so such headlines never group.
     */
    fun headlineKey(title: String): String? {
        val trimmed = title.trim().replace(whitespace, " ")
        val withoutSource =
            sourceSeparator.findAll(trimmed).lastOrNull()?.let { separator ->
                val head = trimmed.substring(0, separator.range.first)
                val tail = trimmed.substring(separator.range.last + 1)
                val tailWords = tail.split(' ').count { it.isNotEmpty() }
                if (tailWords in 1..MAX_SOURCE_WORDS &&
                    tail.none { it.isDigit() } &&
                    normalize(head).wordCount() >= MIN_KEY_WORDS
                ) {
                    head
                } else {
                    null
                }
            } ?: trimmed

        return normalize(withoutSource).takeIf { it.wordCount() >= MIN_KEY_WORDS }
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
        val targetsByKey = targets.groupBy { headlineKey(it.title) }
        return buildMap {
            for (source in sources) {
                val pubDate = source.pubDate ?: continue
                val key = headlineKey(source.title) ?: continue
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

    private fun normalize(text: String): String =
        text
            .lowercase(Locale.ROOT)
            .replace(dropped, "")
            .replace(notLetterOrDigit, " ")
            .trim()

    private fun String.wordCount(): Int = if (isEmpty()) 0 else split(' ').size
}
