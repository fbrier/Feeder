package com.nononsenseapps.feeder.model

import com.nononsenseapps.feeder.db.room.GroupMember
import com.nononsenseapps.feeder.db.room.GroupingCandidate
import com.nononsenseapps.feeder.model.WireStoryGrouping.findPrimaries
import com.nononsenseapps.feeder.model.WireStoryGrouping.headlineKey
import com.nononsenseapps.feeder.model.gofeed.FeederGoItem
import com.nononsenseapps.feeder.model.gofeed.makeGoItem
import org.junit.Test
import java.net.URL
import java.time.ZonedDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WireStoryGroupingTest {
    @Test
    fun sameStoryHeadlinesGetTheSameKey() {
        val pairs =
            listOf(
                googleNews("Fed holds interest rates steady, signals two cuts later this year", "Reuters") to
                    googleNews("Fed Holds Interest Rates Steady; Signals Two Cuts Later This Year", "AP News"),
                googleNews("U.S. Supreme Court rejects challenge to abortion pill access", "CNN") to
                    googleNews("US Supreme Court rejects challenge to abortion pill access", "The Washington Post"),
                googleNews("Boeing's Starliner capsule returns to Earth without its crew", "NPR") to
                    googleNews("Boeing’s Starliner capsule returns to Earth without its crew", "BBC News"),
                googleNews("Apple unveils iPhone 16 with new camera button", "The Verge") to
                    googleNews("Apple Unveils iPhone 16 With New Camera Button", "9to5Mac"),
                googleNews("Wildfire forces thousands to evacuate in Southern California", "Los Angeles Times") to
                    googleNews("Wildfire forces thousands to evacuate in Southern California", "The New York Times"),
                googleNews("Israel, Hamas agree to Gaza ceasefire deal, officials say", "Reuters") to
                    googleNews("Israel-Hamas agree to Gaza ceasefire deal: officials say", "Al Jazeera English"),
                // The same story straight from the publisher's own feed
                googleNews("Nvidia shares hit record high ahead of earnings", "Bloomberg") to
                    publisher(
                        "Nvidia Shares Hit Record High Ahead of Earnings",
                        "The chipmaker's stock rose 3% in early trading as investors bet on another strong quarter.",
                    ),
            )
        for ((a, b) in pairs) {
            val key = headlineKey(a.first, a.second)
            assertNotNull(key, "'${a.first}' should have a key")
            assertEquals(key, headlineKey(b.first, b.second), "'${a.first}' and '${b.first}' are the same story")
        }
    }

    @Test
    fun differentStoryHeadlinesNeverShareAKey() {
        val pairs =
            listOf(
                // Publisher feeds whose headlines end in a place, product, weekday or service
                publisher("Storm knocks out power to thousands - Ohio", "Thousands lost power across Ohio on Tuesday.") to
                    publisher("Storm knocks out power to thousands - Texas", "Thousands lost power across Texas on Tuesday."),
                publisher("Two killed in plane crash - Alaska", "A small plane went down near Anchorage.") to
                    publisher("Two killed in plane crash - Florida", "A small plane went down near Tampa."),
                publisher("Tesla recalls vehicles over faulty steering - Model Y", "The recall covers 2023 models.") to
                    publisher("Tesla recalls vehicles over faulty steering - Cybertruck", "The recall covers 2024 models."),
                publisher("Your morning briefing: what you need to know - Tuesday", "Good morning.") to
                    publisher("Your morning briefing: what you need to know - Wednesday", "Good morning."),
                publisher("What to watch this weekend - Netflix", "Our picks for the weekend.") to
                    publisher("What to watch this weekend - Hulu", "Our picks for the weekend."),
                publisher("Recap: Lakers vs Celtics - Game 1", "Boston took the opener.") to
                    publisher("Recap: Lakers vs Celtics - Game 2", "Los Angeles evened the series."),
                // Publisher feeds whose description repeats the headline
                publisher("Storm knocks out power to thousands - Ohio", "Storm knocks out power to thousands - Ohio") to
                    publisher("Storm knocks out power to thousands - Texas", "Storm knocks out power to thousands - Texas"),
                publisher(
                    "Tesla recalls vehicles over faulty steering - Model Y",
                    "Tesla recalls vehicles over faulty steering - Model Y Officials said the fix is a software update.",
                ) to
                    publisher(
                        "Tesla recalls vehicles over faulty steering - Cybertruck",
                        "Tesla recalls vehicles over faulty steering - Cybertruck Officials said the fix is a software update.",
                    ),
                publisher(
                    "Your morning briefing: what you need to know - Tuesday",
                    "Your morning briefing: what you need to know - Tuesday",
                ) to
                    publisher(
                        "Your morning briefing: what you need to know - Wednesday",
                        "Your morning briefing: what you need to know - Wednesday",
                    ),
                // Google News items that look alike
                googleNews("Apple shares rise after Google search deal", "Reuters") to
                    googleNews("Apple shares rise after Microsoft AI deal", "Reuters"),
                googleNews("Recap: Lakers vs Celtics - Game 1", "ESPN") to
                    googleNews("Recap: Lakers vs Celtics - Game 2", "ESPN"),
                googleNews("Earthquake of magnitude 6.1 strikes off coast of Japan", "Reuters") to
                    googleNews("Earthquake of magnitude 5.4 strikes off coast of Japan", "Reuters"),
                googleNews("Biden to visit Ohio train derailment site", "AP News") to
                    googleNews("Trump to visit Ohio train derailment site", "AP News"),
                googleNews("Stocks rise as investors weigh inflation data", "CNBC") to
                    googleNews("Stocks fall as investors weigh inflation data", "CNBC"),
                googleNews("Hurricane Milton makes landfall in Florida", "CNN") to
                    googleNews("Hurricane Helene makes landfall in Florida", "CNN"),
                googleNews("Man arrested", "BBC News") to googleNews("Man arrested", "CNN"),
            )
        for ((a, b) in pairs) {
            val keyA = headlineKey(a.first, a.second)
            val keyB = headlineKey(b.first, b.second)
            assertTrue(keyA == null || keyB == null || keyA != keyB, "'${a.first}' and '${b.first}' are different stories")
        }
    }

    @Test
    fun headlineKeyNormalizes() {
        val rows =
            listOf(
                Triple("Fed Holds Rates Steady Again", "", "fed holds rates steady again"),
                Triple("Boeing’s jet is ‘safe,’ says FAA", "", "boeings jet is safe says faa"),
                Triple("U.S. economy adds 200,000 jobs", "", "us economy adds 200 000 jobs"),
                // A tail the snippet names after the headline is the source
                Triple(
                    "  Markets   rally on rate cut hopes - Financial Times ",
                    "Markets rally on rate cut hopes  Financial Times",
                    "markets rally on rate cut hopes",
                ),
                Triple(
                    "Apple M5 MacBook Pro review roundup - 9to5Mac",
                    "Apple M5 MacBook Pro review roundup 9to5Mac",
                    "apple m5 macbook pro review roundup",
                ),
                // Any other tail is part of the headline
                Triple(
                    "Storm knocks out power to thousands - Ohio",
                    "Thousands lost power across Ohio on Tuesday.",
                    "storm knocks out power to thousands ohio",
                ),
                Triple("Storm knocks out power to thousands - Ohio", "", "storm knocks out power to thousands ohio"),
                // Only the last separator counts
                Triple(
                    "Apple - Google search deal under review - Reuters",
                    "Apple - Google search deal under review Reuters",
                    "apple google search deal under review",
                ),
            )
        for ((title, snippet, key) in rows) {
            assertEquals(key, headlineKey(title, snippet), title)
        }
    }

    @Test
    fun shortHeadlinesHaveNoKey() {
        val rows =
            listOf(
                "" to "",
                "  " to "",
                "Breaking news update" to "",
                "Man arrested - CNN" to "Man arrested CNN",
                "Live: - Reuters" to "Live: Reuters",
            )
        for ((title, snippet) in rows) {
            assertEquals(null, headlineKey(title, snippet), title)
        }
    }

    @Test
    fun linksToEarlierItemInAnotherFeed() {
        val primary = candidate(id = 1, feedId = 1)
        val duplicate = candidate(id = 2, feedId = 2, source = "AP News")
        assertEquals(mapOf(2L to 1L), findPrimaries(listOf(duplicate), listOf(primary)))
    }

    @Test
    fun neverLinksWithinTheSameFeed() {
        val first = candidate(id = 1, feedId = 1)
        val second = candidate(id = 2, feedId = 1)
        assertEquals(emptyMap(), findPrimaries(listOf(second), listOf(first)))
    }

    @Test
    fun linksAtExactlyTheWindowButNotBeyond() {
        val primary = candidate(id = 1, feedId = 1, pubDate = T0)
        val atWindow = candidate(id = 2, feedId = 2, pubDate = T0.plusHours(48))
        val beyondWindow = candidate(id = 3, feedId = 3, pubDate = T0.minusHours(48).minusSeconds(1))
        assertEquals(
            mapOf(2L to 1L),
            findPrimaries(listOf(atWindow, beyondWindow), listOf(primary)),
        )
    }

    @Test
    fun picksTheLowestEarlierId() {
        val targets =
            listOf(
                candidate(id = 5, feedId = 2),
                candidate(id = 3, feedId = 3),
                candidate(id = 9, feedId = 4),
            )
        val source = candidate(id = 7, feedId = 1)
        assertEquals(mapOf(7L to 3L), findPrimaries(listOf(source), targets))
    }

    @Test
    fun neverLinksToALaterItem() {
        val later = candidate(id = 8, feedId = 2)
        val source = candidate(id = 7, feedId = 1)
        assertEquals(emptyMap(), findPrimaries(listOf(source), listOf(later)))
    }

    @Test
    fun missingPubDateNeverLinks() {
        val primary = candidate(id = 1, feedId = 1)
        val noDateSource = candidate(id = 2, feedId = 2, pubDate = null)
        assertEquals(emptyMap(), findPrimaries(listOf(noDateSource), listOf(primary)))

        val noDatePrimary = candidate(id = 1, feedId = 1, pubDate = null)
        val source = candidate(id = 2, feedId = 2)
        assertEquals(emptyMap(), findPrimaries(listOf(source), listOf(noDatePrimary)))
    }

    @Test
    fun differentStoriesNeverLink() {
        val primary = candidate(id = 1, feedId = 1, headline = "Stocks rise as investors weigh inflation data")
        val source = candidate(id = 2, feedId = 2, headline = "Stocks fall as investors weigh inflation data")
        assertEquals(emptyMap(), findPrimaries(listOf(source), listOf(primary)))
    }

    @Test
    fun headlinesWithoutKeyNeverLink() {
        val primary = candidate(id = 1, feedId = 1, headline = "Weather warning issued")
        val source = candidate(id = 2, feedId = 2, headline = "Man arrested", source = "CNN")
        assertEquals(emptyMap(), findPrimaries(listOf(source), listOf(primary)))
    }

    /**
     * A Google News item as Feeder stores it: the description is the headline
     * linked to the article, then the source name.
     */
    @Test
    fun hiddenPrimaryHandsItsStoryToTheFirstVisibleCopy() {
        // Primary 1 is hidden; group 1 is {1, 2, 3, 4}
        val cases =
            listOf(
                // Two visible copies: the lower id is promoted, the others follow it
                listOf(member(1, blocked = true), member(2, primary = 1), member(3, primary = 1)) to
                    listOf(2L to null, 1L to 2L, 3L to 2L),
                // A hidden copy moves too, so the group stays one group
                listOf(member(1, blocked = true), member(4, primary = 1), member(2, primary = 1, blocked = true)) to
                    listOf(4L to null, 1L to 4L, 2L to 4L),
                // One visible copy
                listOf(member(1, blocked = true), member(2, primary = 1)) to
                    listOf(2L to null, 1L to 2L),
                // Every copy hidden: the story stays hidden as it is
                listOf(member(1, blocked = true), member(2, primary = 1, blocked = true)) to
                    emptyList(),
                // Visible primary: nothing moves, even when a copy is hidden
                listOf(member(1), member(2, primary = 1, blocked = true), member(3, primary = 1)) to
                    emptyList(),
                // Two groups, only the one with a hidden primary moves
                listOf(
                    member(1, blocked = true),
                    member(3, primary = 1),
                    member(5),
                    member(6, primary = 5),
                    member(10, blocked = true),
                    member(12, primary = 10),
                    member(11, primary = 10),
                ) to listOf(3L to null, 1L to 3L, 11L to null, 10L to 11L, 12L to 11L),
            )
        for ((members, expected) in cases) {
            assertEquals(expected, WireStoryGrouping.promotions(members).toList(), "members=$members")
        }
    }

    private fun member(
        id: Long,
        primary: Long? = null,
        blocked: Boolean = false,
    ) = GroupMember(id = id, primaryItemId = primary, blocked = blocked)

    private fun googleNews(
        headline: String,
        source: String,
    ): Pair<String, String> {
        val item =
            FeederGoItem(
                goItem =
                    makeGoItem(
                        title = "$headline - $source",
                        description =
                            "<a href=\"https://news.google.com/rss/articles/CBMiX2h0dHBz?oc=5\" target=\"_blank\">" +
                                "$headline</a>&nbsp;&nbsp;<font color=\"#6f6f6f\">$source</font>",
                    ),
                feedAuthor = null,
                feedBaseUrl = URL("https://news.google.com/rss"),
            )
        return item.title!! to item.snippet
    }

    private fun publisher(
        title: String,
        snippet: String,
    ) = title to snippet

    private fun candidate(
        id: Long,
        feedId: Long,
        headline: String = HEADLINE,
        source: String = "Reuters",
        pubDate: ZonedDateTime? = T0,
    ): GroupingCandidate {
        val (title, snippet) = googleNews(headline, source)
        return GroupingCandidate(id = id, feedId = feedId, title = title, snippet = snippet, pubDate = pubDate)
    }

    companion object {
        private const val HEADLINE = "Fed holds interest rates steady, signals two cuts later this year"
        private val T0: ZonedDateTime = ZonedDateTime.parse("2026-11-30T12:00:00Z")
    }
}
