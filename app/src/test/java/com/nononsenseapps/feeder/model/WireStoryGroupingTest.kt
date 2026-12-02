package com.nononsenseapps.feeder.model

import com.nononsenseapps.feeder.db.room.GroupingCandidate
import com.nononsenseapps.feeder.model.WireStoryGrouping.findPrimaries
import com.nononsenseapps.feeder.model.WireStoryGrouping.headlineKey
import org.junit.Test
import java.time.ZonedDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WireStoryGroupingTest {
    @Test
    fun sameStoryHeadlinesGetTheSameKey() {
        val pairs =
            listOf(
                "Fed holds interest rates steady, signals two cuts later this year - Reuters" to
                    "Fed Holds Interest Rates Steady; Signals Two Cuts Later This Year - AP News",
                "U.S. Supreme Court rejects challenge to abortion pill access - CNN" to
                    "US Supreme Court rejects challenge to abortion pill access - The Washington Post",
                "Boeing's Starliner capsule returns to Earth without its crew - NPR" to
                    "Boeing’s Starliner capsule returns to Earth without its crew – BBC News",
                "Apple unveils iPhone 16 with new camera button - The Verge" to
                    "Apple Unveils iPhone 16 With New Camera Button - CNBC",
                "Wildfire forces thousands to evacuate in Southern California - Los Angeles Times" to
                    "Wildfire forces thousands to evacuate in Southern California — The New York Times",
                "Nvidia shares hit record high ahead of earnings" to
                    "Nvidia Shares Hit Record High Ahead of Earnings - Bloomberg",
                "Israel, Hamas agree to Gaza ceasefire deal, officials say - Reuters" to
                    "Israel-Hamas agree to Gaza ceasefire deal: officials say - Al Jazeera English",
            )
        for ((a, b) in pairs) {
            val key = headlineKey(a)
            assertNotNull(key, "'$a' should have a key")
            assertEquals(key, headlineKey(b), "'$a' and '$b' are the same story")
        }
    }

    @Test
    fun differentStoryHeadlinesNeverShareAKey() {
        val pairs =
            listOf(
                "Apple - Google deal" to "Apple - Microsoft deal",
                "Apple shares rise after Google search deal - Reuters" to
                    "Apple shares rise after Microsoft AI deal - Reuters",
                "Recap: Lakers vs Celtics - Game 1" to "Recap: Lakers vs Celtics - Game 2",
                "Fed holds interest rates steady - Reuters" to "Fed raises interest rates - Reuters",
                "Earthquake of magnitude 6.1 strikes off coast of Japan - Reuters" to
                    "Earthquake of magnitude 5.4 strikes off coast of Japan - Reuters",
                "Biden to visit Ohio train derailment site - AP News" to
                    "Trump to visit Ohio train derailment site - AP News",
                "Stocks rise as investors weigh inflation data - CNBC" to
                    "Stocks fall as investors weigh inflation data - CNBC",
                "Man arrested - BBC News" to "Man arrested - CNN",
                "Hurricane Milton makes landfall in Florida - CNN" to
                    "Hurricane Helene makes landfall in Florida - CNN",
                "Election results: Senate - Live updates" to "Election results: House - Live updates",
            )
        for ((a, b) in pairs) {
            val keyA = headlineKey(a)
            val keyB = headlineKey(b)
            assertTrue(keyA == null || keyB == null || keyA != keyB, "'$a' and '$b' are different stories")
        }
    }

    @Test
    fun headlineKeyNormalizes() {
        val rows =
            listOf(
                "Fed Holds Rates Steady Again" to "fed holds rates steady again",
                "Boeing’s jet is ‘safe,’ says FAA" to "boeings jet is safe says faa",
                "U.S. economy adds 200,000 jobs" to "us economy adds 200 000 jobs",
                "  Markets   rally on rate cut hopes - Financial Times " to "markets rally on rate cut hopes",
                // Tail of more than five words is part of the headline
                "Markets rally on rate cut hopes - what this means for you now" to
                    "markets rally on rate cut hopes what this means for you now",
                // Tail with digits is part of the headline
                "Recap: Lakers vs Celtics - Game 1" to "recap lakers vs celtics game 1",
                // Head of three words is too short to strip a source from
                "Fed cuts rates - Reuters" to "fed cuts rates reuters",
                // Only the last separator counts
                "Apple - Google search deal under review - Reuters" to "apple google search deal under review",
            )
        for ((title, key) in rows) {
            assertEquals(key, headlineKey(title), title)
        }
    }

    @Test
    fun shortHeadlinesHaveNoKey() {
        for (title in listOf("", "  ", "Breaking news update", "Man arrested - CNN", "Live: - Reuters")) {
            assertEquals(null, headlineKey(title), title)
        }
    }

    @Test
    fun linksToEarlierItemInAnotherFeed() {
        val primary = candidate(id = 1, feedId = 1)
        val duplicate = candidate(id = 2, feedId = 2, title = "$TITLE - AP News")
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
        val primary = candidate(id = 1, feedId = 1, title = "Stocks rise as investors weigh inflation data - CNBC")
        val source = candidate(id = 2, feedId = 2, title = "Stocks fall as investors weigh inflation data - CNBC")
        assertEquals(emptyMap(), findPrimaries(listOf(source), listOf(primary)))
    }

    @Test
    fun headlinesWithoutKeyNeverLink() {
        val primary = candidate(id = 1, feedId = 1, title = "Weather warning issued")
        val source = candidate(id = 2, feedId = 2, title = "Man arrested - CNN")
        assertEquals(emptyMap(), findPrimaries(listOf(source), listOf(primary)))
    }

    private fun candidate(
        id: Long,
        feedId: Long,
        title: String = "$TITLE - Reuters",
        pubDate: ZonedDateTime? = T0,
    ) = GroupingCandidate(id = id, feedId = feedId, title = title, pubDate = pubDate)

    companion object {
        private const val TITLE = "Fed holds interest rates steady, signals two cuts later this year"
        private val T0: ZonedDateTime = ZonedDateTime.parse("2026-11-30T12:00:00Z")
    }
}
