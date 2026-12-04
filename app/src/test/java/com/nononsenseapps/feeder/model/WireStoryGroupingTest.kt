package com.nononsenseapps.feeder.model

import com.nononsenseapps.feeder.db.room.GroupMember
import com.nononsenseapps.feeder.db.room.GroupingCandidate
import com.nononsenseapps.feeder.model.WireStoryGrouping.articleId
import com.nononsenseapps.feeder.model.WireStoryGrouping.coverageArticleIds
import com.nononsenseapps.feeder.model.WireStoryGrouping.findPrimaries
import com.nononsenseapps.feeder.model.WireStoryGrouping.headlineKey
import com.nononsenseapps.feeder.model.gofeed.FeederGoItem
import com.nononsenseapps.feeder.model.gofeed.makeGoItem
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import org.junit.Test
import java.net.URL
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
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

    @Test
    fun articleIdIsTheGoogleNewsArticleWithoutQuery() {
        val rows =
            listOf(
                "https://news.google.com/rss/articles/CBMia0FVX3lxTE5V?oc=5" to "CBMia0FVX3lxTE5V",
                "https://news.google.com/rss/articles/CBMia0FVX3lxTE5V" to "CBMia0FVX3lxTE5V",
                "http://news.google.com/rss/articles/CBMia0FVX3lxTE5V?oc=5&hl=en-US#top" to "CBMia0FVX3lxTE5V",
                " https://news.google.com/rss/articles/CBMia0FVX3lxTE5V?oc=5 " to "CBMia0FVX3lxTE5V",
                "https://news.google.com/articles/CBMia0FVX3lxTE5V?oc=5" to null,
                "https://news.google.com/rss/articles/" to null,
                "https://www.reuters.com/rss/articles/CBMia0FVX3lxTE5V" to null,
                "https://www.cbsnews.com/news/trump-pardons-commutations/" to null,
                "" to null,
                null to null,
            )
        for ((link, id) in rows) {
            assertEquals(id, articleId(link), "$link")
        }
    }

    @Test
    fun coverageArticleIdsListsTheDescriptionsGoogleNewsArticles() {
        val rows =
            listOf(
                // Google's coverage list: the item itself first, then related coverage
                "<ol><li><a href=\"https://news.google.com/rss/articles/CBMiaaa?oc=5\" target=\"_blank\">" +
                    "Trump issues more than 60 pardons and commutations</a>&nbsp;&nbsp;<font color=\"#6f6f6f\">CBS News</font></li>" +
                    "<li><a href=\"https://news.google.com/rss/articles/CBMibbb?oc=5\" target=\"_blank\">" +
                    "Trump Pardons Clean Air Act Violators, Drug Offenders</a>&nbsp;&nbsp;<font color=\"#6f6f6f\">The New York Times</font></li>" +
                    "<li><a href=\"https://news.google.com/rss/articles/CBMiaaa?oc=5\" target=\"_blank\">" +
                    "Trump issues more than 60 pardons and commutations</a>&nbsp;&nbsp;<font color=\"#6f6f6f\">CBS News</font></li></ol>"
                    to "CBMiaaa CBMibbb",
                // An item without related coverage
                "<a href=\"https://news.google.com/rss/articles/CBMiaaa?oc=5\" target=\"_blank\">Headline</a>" +
                    "&nbsp;&nbsp;<font color=\"#6f6f6f\">Reuters</font>" to "CBMiaaa",
                // Not Google News
                "<p>Read <a href=\"https://www.reuters.com/world/\">more</a></p>" to null,
                "" to null,
            )
        for ((html, ids) in rows) {
            assertEquals(ids, coverageArticleIds(html), html)
        }
    }

    @Test
    fun googleNewsItemsThatListEachOtherAreOneStory() {
        val items = fixtureItems()
        val links = findPrimaries(items, items)

        // Real pairs from the captured feeds: different headlines, each listing the other
        val cbs = items.byTitle("Trump issues more than 60 pardons and commutations - CBS News")
        val guardian = items.byTitle("Trump grants pardons and commutations to more than 60 people - The Guardian")
        assertEquals(cbs.id, links[guardian.id], "Pardons story across Top stories and U.S.")
        val verge = items.byTitle("Xbox’s next Halo game is being built by Fortnite and Call of Duty veterans - The Verge")
        val variety = items.byTitle("Xbox Acquires Methodical Games to Develop New ‘Halo’ Game; Halo Studios to Continue Work on Current Titles - Variety")
        assertEquals(verge.id, links[variety.id], "Halo story across Top stories and Technology")
        // They share "google" only once the possessive 's of "Google’s" is dropped
        val techCrunch = items.byTitle("Google’s newest app is a collaborative game builder, Pillowfort - TechCrunch")
        val vergeGoogle = items.byTitle("Google has a new game-making tool for ‘co-creation’ with AI - The Verge")
        assertEquals(techCrunch.id, links[vergeGoogle.id], "Google game builder across Top stories and Technology")

        // The same pair in one feed, as Top stories often carries two items from one cluster
        val sameFeed = listOf(cbs, guardian.copy(feedId = cbs.feedId))
        assertEquals(mapOf(guardian.id to cbs.id), findPrimaries(sameFeed, sameFeed))
    }

    @Test
    fun googleNewsItemsListedOneWayOrWithFewSharedWordsStayApart() {
        val items = fixtureItems()

        // The pardons pair shares four words, but with the CBS article removed from
        // the Guardian's coverage list (an edit) only CBS lists the Guardian
        val cbs = items.byTitle("Trump issues more than 60 pardons and commutations - CBS News")
        val guardian = items.byTitle("Trump grants pardons and commutations to more than 60 people - The Guardian")
        val oneWay =
            guardian.copy(
                coverageArticleIds =
                    guardian.coverageArticleIds!!
                        .split(' ')
                        .filter { it != articleId(cbs.link) }
                        .joinToString(" "),
            )
        assertTrue(oneWay.listedBy(cbs) && !cbs.listedBy(oneWay))
        assertEquals(emptyMap(), findPrimaries(listOf(oneWay), listOf(cbs)))
        assertEquals(emptyMap(), findPrimaries(listOf(cbs.copy(id = oneWay.id + 1)), listOf(oneWay)))

        // They list each other, but with "Google" edited out of The Verge's headline
        // they share only "game"
        val techCrunch = items.byTitle("Google’s newest app is a collaborative game builder, Pillowfort - TechCrunch")
        val verge = items.byTitle("Google has a new game-making tool for ‘co-creation’ with AI - The Verge")
        val fewShared =
            verge.copy(
                title = verge.title.replace("Google has", "Alphabet has"),
                snippet = verge.snippet.replace("Google has", "Alphabet has"),
            )
        assertTrue(fewShared.listedBy(techCrunch) && techCrunch.listedBy(fewShared))
        assertEquals(emptyMap(), findPrimaries(listOf(fewShared), listOf(techCrunch)))
    }

    @Test
    fun googleNewsCoverageNeverChainsThroughAThirdItem() {
        val items = fixtureItems()
        val verge = items.byTitle("Xbox’s next Halo game is being built by Fortnite and Call of Duty veterans - The Verge")
        val variety = items.byTitle("Xbox Acquires Methodical Games to Develop New ‘Halo’ Game; Halo Studios to Continue Work on Current Titles - Variety")
        val xboxWire = items.byTitle("State of Decay 3 is Coming to XBOX PC Game Preview on March 2, 2027 - XBOX Wire")
        // The capture has no real chain, so Variety's and XBOX Wire's coverage lists
        // are edited to list each other. The Verge's and XBOX Wire's don't. XBOX
        // Wire's headline is edited too, to share "halo" and "game" with The Verge's,
        // so only the missing listing keeps them apart.
        val a = verge
        val b = variety.copy(coverageArticleIds = "${variety.coverageArticleIds} ${articleId(xboxWire.link)}")
        val c =
            xboxWire.copy(
                title = xboxWire.title.replace("State of Decay 3", "Halo Infinite"),
                snippet = xboxWire.snippet.replace("State of Decay 3", "Halo Infinite"),
                coverageArticleIds = "${xboxWire.coverageArticleIds} ${articleId(variety.link)}",
            )
        assertTrue(b.listedBy(a) && a.listedBy(b) && c.listedBy(b) && b.listedBy(c))
        assertTrue(!c.listedBy(a) && !a.listedBy(c))

        // B ungrouped: C groups under B, the item it matched, never under A
        val ungrouped = listOf(a, b, c)
        assertEquals(mapOf(b.id to a.id, c.id to b.id), findPrimaries(ungrouped, ungrouped))
        // B already grouped under A, so no longer a target: C stays apart
        assertEquals(emptyMap(), findPrimaries(listOf(c), listOf(a)))
    }

    @Test
    fun googleNewsCoverageMatchesStayWithinTheWindow() {
        val items = fixtureItems()
        val cbs = items.byTitle("Trump issues more than 60 pardons and commutations - CBS News")
        val guardian = items.byTitle("Trump grants pardons and commutations to more than 60 people - The Guardian")
        val muchLater = guardian.copy(pubDate = cbs.pubDate!!.plusHours(48).plusSeconds(1))
        assertEquals(emptyMap(), findPrimaries(listOf(muchLater), listOf(cbs)))
        // Never under a later item
        assertEquals(emptyMap(), findPrimaries(listOf(cbs), listOf(guardian)))
    }

    /**
     * The items of three Google News feeds captured on 2026-12-03 (Top stories,
     * Technology and U.S.), as sync stores them: ids in file order, one feed
     * per file.
     */
    private fun fixtureItems(): List<GroupingCandidate> {
        var id = 0L
        return listOf("google_news_top.xml", "google_news_tech.xml", "google_news_us.xml").flatMapIndexed { feed, file ->
            val xml = Jsoup.parse(javaClass.getResourceAsStream(file)!!, "UTF-8", "", Parser.xmlParser())
            xml.select("item").map { item ->
                val description = item.selectFirst("description")!!.text()
                val link = item.selectFirst("link")!!.text()
                val goItem =
                    FeederGoItem(
                        goItem = makeGoItem(title = item.selectFirst("title")!!.text(), description = description, link = link),
                        feedAuthor = null,
                        feedBaseUrl = URL("https://news.google.com/rss"),
                    )
                GroupingCandidate(
                    id = ++id,
                    feedId = feed + 1L,
                    title = goItem.title!!,
                    snippet = goItem.snippet,
                    pubDate = ZonedDateTime.parse(item.selectFirst("pubDate")!!.text(), DateTimeFormatter.RFC_1123_DATE_TIME),
                    link = link,
                    coverageArticleIds = coverageArticleIds(description),
                )
            }
        }
    }

    private fun List<GroupingCandidate>.byTitle(title: String) = single { it.title == title }

    private fun GroupingCandidate.listedBy(other: GroupingCandidate) =
        other.coverageArticleIds
            .orEmpty()
            .split(' ')
            .contains(articleId(link))

    @Test
    fun hiddenPrimaryHandsItsStoryToTheFirstVisibleCopy() {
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

    /**
     * A Google News item as Feeder stores it: the description is the headline
     * linked to the article, then the source name.
     */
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
        return GroupingCandidate(
            id = id,
            feedId = feedId,
            title = title,
            snippet = snippet,
            pubDate = pubDate,
            link = null,
            coverageArticleIds = null,
        )
    }

    companion object {
        private const val HEADLINE = "Fed holds interest rates steady, signals two cuts later this year"
        private val T0: ZonedDateTime = ZonedDateTime.parse("2026-11-30T12:00:00Z")
    }
}
