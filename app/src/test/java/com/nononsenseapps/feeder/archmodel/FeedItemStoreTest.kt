package com.nononsenseapps.feeder.archmodel

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteProgram
import com.nononsenseapps.feeder.db.room.AppDatabase
import com.nononsenseapps.feeder.db.room.FeedItemCursor
import com.nononsenseapps.feeder.db.room.FeedItemDao
import com.nononsenseapps.feeder.db.room.FeedItemIdWithLink
import com.nononsenseapps.feeder.db.room.FeedItemWithFeed
import com.nononsenseapps.feeder.db.room.GroupingCandidate
import com.nononsenseapps.feeder.db.room.ID_ALL_FEEDS
import com.nononsenseapps.feeder.db.room.ID_SAVED_ARTICLES
import com.nononsenseapps.feeder.db.room.ID_UNSET
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.kodein.di.DI
import org.kodein.di.DIAware
import org.kodein.di.bind
import org.kodein.di.instance
import org.kodein.di.singleton
import java.net.URL
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FeedItemStoreTest : DIAware {
    private val store: FeedItemStore by instance()

    @MockK
    private lateinit var dao: FeedItemDao

    @MockK
    private lateinit var settingsStore: SettingsStore

    @MockK
    private lateinit var appDatabase: AppDatabase

    override val di by DI.lazy {
        bind<FeedItemDao>() with instance(dao)
        bind<AppDatabase>() with instance(appDatabase)
        bind<SettingsStore>() with instance(settingsStore)
        bind<FeedItemStore>() with singleton { FeedItemStore(di, Clock.fixed(NOW, ZoneOffset.UTC)) }
    }

    @Before
    fun setup() {
        MockKAnnotations.init(this, relaxUnitFun = true, relaxed = true)
    }

    @Test
    fun markAsNotified() {
        runBlocking {
            store.markAsNotified(listOf(1L, 2L))
        }

        coVerify {
            dao.markAsNotified(listOf(1L, 2L), true)
        }
    }

    @Test
    fun markAsReadAndNotifiedMarksGroupedDuplicatesRead() {
        val readTime = Instant.parse("2026-12-01T10:00:00Z")
        runBlocking {
            store.markAsReadAndNotified(5L, readTime)
        }

        coVerify {
            dao.markAsReadAndNotified(5L, readTime)
            dao.markDuplicatesAsReadAndNotified(5L, readTime)
        }
    }

    @Test
    fun markAsReadAndNotifiedAndOverwriteReadTimeMarksGroupedDuplicatesRead() {
        val readTime = Instant.parse("2026-12-01T10:00:00Z")
        runBlocking {
            store.markAsReadAndNotifiedAndOverwriteReadTime(5L, readTime)
        }

        coVerify {
            dao.markAsReadAndNotifiedAndOverwriteReadTime(5L, readTime)
            dao.markDuplicatesAsReadAndNotified(5L, readTime)
        }
    }

    @Test
    fun markAsUnread() {
        runBlocking {
            store.markAsUnread(5L)
        }

        coVerify {
            dao.markAsUnread(5L)
        }
    }

    @Test
    fun getFullTextByDefault() {
        coEvery { dao.getFullTextByDefault(5L) } returns true

        assertTrue {
            runBlocking {
                store.getFullTextByDefault(5L)
            }
        }
    }

    @Test
    fun getFeedItem() {
        coEvery { dao.getFeedItemFlow(5L) } returns flowOf(FeedItemWithFeed(id = 5L))

        val feedItem =
            runBlocking {
                store.getFeedItem(5L).toList().first()
            }

        assertEquals(5L, feedItem?.id)
    }

    @Test
    fun getLink() {
        coEvery { dao.getLink(5L) } returns "foo"

        val link =
            runBlocking {
                store.getLink(5L)
            }

        assertEquals("foo", link)
    }

    @Test
    fun getArticleOpener() {
        coEvery { dao.getOpenArticleWith(5L) } returns "foo"

        val result =
            runBlocking {
                store.getArticleOpener(5L)
            }

        assertEquals("foo", result)
    }

    @Test
    fun markAllAsReadInFeedMarksDuplicatesOfReadItemsRead() {
        runBlocking {
            store.markAllAsReadInFeed(5L)
        }

        coVerifyOrder {
            dao.markAllAsRead(5L, NOW)
            dao.markDuplicatesOfItemsReadAt(NOW)
        }
    }

    @Test
    fun markAllAsReadInTagMarksDuplicatesOfReadItemsRead() {
        runBlocking {
            store.markAllAsReadInTag("sfz")
        }

        coVerifyOrder {
            dao.markAllAsRead("sfz", NOW)
            dao.markDuplicatesOfItemsReadAt(NOW)
        }
    }

    @Test
    fun markAsReadMarksDuplicatesOfReadItemsRead() {
        runBlocking {
            store.markAsRead(listOf(1L, 2L))
        }

        coVerifyOrder {
            dao.markAsRead(listOf(1L, 2L), NOW)
            dao.markDuplicatesOfItemsReadAt(NOW)
        }
    }

    @Test
    fun markAsReadRawMarksDuplicatesOfReadItemsRead() {
        val cursor =
            object : FeedItemCursor {
                override val primarySortTime = Instant.parse("2026-12-01T10:00:00Z")
                override val pubDate = null
                override val id = 7L
            }
        runBlocking {
            store.markAsReadRaw(
                feedId = ID_ALL_FEEDS,
                tag = "",
                filter = PrefsFeedListFilter(saved = false, recentlyRead = true, read = true),
                search = "",
                minReadTime = Instant.EPOCH,
                descending = true,
                cursor = cursor,
            )
        }

        val sqlArgs = slot<Array<Any?>>()
        verify { appDatabase.openHelper.writableDatabase.execSQL(any(), capture(sqlArgs)) }
        assertEquals<Any?>(NOW.toEpochMilli(), sqlArgs.captured.first(), "The UPDATE writes the store's read time")
        coVerify { dao.markDuplicatesOfItemsReadAt(NOW) }
    }

    @Test
    fun searchHidesDuplicateOnlyWhenItsPrimaryAlsoMatches() {
        val minReadTime = Instant.parse("2026-12-01T10:00:00Z")
        val query =
            store.feedItemsQuery(
                feedId = ID_ALL_FEEDS,
                tag = "",
                minReadTime = minReadTime,
                newestFirst = true,
                filter = PrefsFeedListFilter(saved = false, recentlyRead = true, read = false),
                search = "fed",
            )

        assertTrue("p.plain_title LIKE ?" in query.sql, query.sql)
        assertTrue("feed_items.plain_title LIKE ?" in query.sql, query.sql)
        assertEquals(
            listOf("%fed%", "%fed%", minReadTime.toEpochMilli(), "%fed%", "%fed%"),
            query.boundArgs(),
            "The primary's search arguments, then the read window, then the row's own",
        )
    }

    @Test
    fun searchTreatsPercentUnderscoreAndBackslashLiterally() {
        val minReadTime = Instant.parse("2026-12-01T10:00:00Z")
        val cases =
            listOf(
                "50%" to "%50\\%%",
                "a_b" to "%a\\_b%",
                "a\\b" to "%a\\\\b%",
            )
        for ((search, like) in cases) {
            val query =
                store.feedItemsQuery(
                    feedId = ID_ALL_FEEDS,
                    tag = "",
                    minReadTime = minReadTime,
                    newestFirst = true,
                    filter = PrefsFeedListFilter(saved = false, recentlyRead = true, read = false),
                    search = search,
                )

            for (alias in listOf("p", "feed_items")) {
                for (column in listOf("plain_title", "plain_snippet")) {
                    assertTrue("$alias.$column LIKE ? ESCAPE '\\'" in query.sql, query.sql)
                }
            }
            assertEquals(
                listOf(like, like, minReadTime.toEpochMilli(), like, like),
                query.boundArgs(),
                "Search for $search",
            )
        }
    }

    @Test
    fun everyListButSavedHidesCopiesWhosePrimaryIsShownWhereverItIs() {
        for ((feedId, tag) in listOf(5L to "", ID_UNSET to "news", ID_ALL_FEEDS to "")) {
            val query =
                store.feedItemsQuery(
                    feedId = feedId,
                    tag = tag,
                    minReadTime = Instant.EPOCH,
                    newestFirst = true,
                    filter = PrefsFeedListFilter(saved = false, recentlyRead = true, read = true),
                    search = "",
                )

            assertTrue("AND ${FeedItemDao.NOT_HIDDEN_BY_PRIMARY}\n" in query.sql, "feedId=$feedId tag=$tag: ${query.sql}")
        }
    }

    @Test
    fun savedArticlesShowEveryCopy() {
        val query =
            store.feedItemsQuery(
                feedId = ID_SAVED_ARTICLES,
                tag = "",
                minReadTime = Instant.EPOCH,
                newestFirst = true,
                filter = PrefsFeedListFilter(saved = false, recentlyRead = true, read = true),
                search = "",
            )

        assertFalse("= feed_items.primary_item_id" in query.sql, query.sql)
    }

    @Test
    fun markAllAsRead() {
        runBlocking {
            store.markAllAsRead()
        }

        coVerify {
            dao.markAllAsRead(readTime = any())
        }
    }

    @Test
    fun getFeedsItemsWithDefaultFullTextParse() {
        val expected =
            listOf(
                FeedItemIdWithLink(5L, "google.com"),
                FeedItemIdWithLink(6L, "cowboy.com"),
            )
        every { dao.getFeedsItemsWithDefaultFullTextNeedingDownload() } returns flowOf(expected)

        val items =
            runBlocking {
                store.getFeedsItemsWithDefaultFullTextNeedingDownload().first()
            }

        assertEquals(
            expected.size,
            items.size,
        )

        expected.zip(items) { expectedItem, actualItem ->
            assertEquals(
                expectedItem,
                actualItem,
            )
        }
    }

    @Test
    fun getFeedItemsNeedingNotifying() {
        val expected = listOf(1L, 2L)
        every { dao.getFeedItemsNeedingNotifying() } returns flowOf(expected)

        val items =
            runBlocking {
                store.getFeedItemsNeedingNotifying().first()
            }

        assertEquals(
            expected.size,
            items.size,
        )

        expected.zip(items) { expectedItem, actualItem ->
            assertEquals(
                expectedItem,
                actualItem,
            )
        }
    }

    @Test
    fun getFeedItemIdUrlAndGuid() {
        val url = URL("https://foo.bar")
        val guid = "foobar"
        coEvery { dao.getItemWith(url, guid) } returns 5L

        val id =
            runBlocking {
                store.getFeedItemId(url, guid)
            }

        assertEquals(5L, id)
    }

    @Test
    fun loadFeedItem() {
        coEvery { dao.loadFeedItem(any(), any()) } returns null

        val result =
            runBlocking {
                store.loadFeedItem("foo", 5L)
            }

        assertNull(result)

        coVerify { dao.loadFeedItem("foo", 5L) }
    }

    @Test
    fun getItemsToBeCleanedFromFeed() {
        coEvery { dao.getItemsToBeCleanedFromFeed(any(), any()) } returns listOf(5L)

        val result =
            runBlocking {
                store.getItemsToBeCleanedFromFeed(6L, 50)
            }

        assertEquals(5L, result.first())

        coVerify { dao.getItemsToBeCleanedFromFeed(6L, 50) }
    }

    @Test
    fun deleteFeedItems() {
        coEvery { dao.deleteFeedItems(any()) } returns 5

        runBlocking {
            store.deleteFeedItems(listOf(3L, 5L))
        }

        coVerify { dao.deleteFeedItems(listOf(3L, 5L)) }
    }

    @Test
    fun linkWireDuplicatesInFeedLinksSameStoryFromOtherFeed() {
        every { settingsStore.groupWireStories } returns MutableStateFlow(true)
        val published = ZonedDateTime.parse("2026-11-30T12:00:00Z")
        coEvery { dao.loadWireGroupingSources(2L, any()) } returns
            listOf(GroupingCandidate(id = 5L, feedId = 2L, title = "$WIRE_TITLE - AP News", snippet = "$WIRE_TITLE AP News", pubDate = published, link = null, coverageArticleIds = null))
        coEvery { dao.loadWireGroupingTargets(any()) } returns
            listOf(GroupingCandidate(id = 3L, feedId = 1L, title = "$WIRE_TITLE - Reuters", snippet = "$WIRE_TITLE Reuters", pubDate = published, link = null, coverageArticleIds = null))
        coEvery { dao.setPrimaryItemIds(any()) } returns 1

        val linked = runBlocking { store.linkWireDuplicatesInFeed(2L, Instant.parse("2026-12-01T12:00:00Z")) }

        assertEquals(1, linked)
        coVerifyOrder {
            dao.setPrimaryItemIds(mapOf(5L to 3L))
            // A copy linked to a story that was already read is read too
            dao.markDuplicatesOfReadPrimariesRead(listOf(5L))
        }
    }

    @Test
    fun linkWireDuplicatesInFeedDoesNothingWhenGroupingIsOff() {
        every { settingsStore.groupWireStories } returns MutableStateFlow(false)

        val linked = runBlocking { store.linkWireDuplicatesInFeed(2L) }

        assertEquals(0, linked)
        coVerify(exactly = 0) {
            dao.loadWireGroupingSources(any(), any())
            dao.setPrimaryItemIds(any())
        }
    }

    private fun SimpleSQLiteQuery.boundArgs(): List<Any?> {
        val bound = sortedMapOf<Int, Any?>()
        bindTo(
            object : SupportSQLiteProgram {
                override fun bindNull(index: Int) {
                    bound[index] = null
                }

                override fun bindLong(
                    index: Int,
                    value: Long,
                ) {
                    bound[index] = value
                }

                override fun bindDouble(
                    index: Int,
                    value: Double,
                ) {
                    bound[index] = value
                }

                override fun bindString(
                    index: Int,
                    value: String,
                ) {
                    bound[index] = value
                }

                override fun bindBlob(
                    index: Int,
                    value: ByteArray,
                ) {
                    bound[index] = value
                }

                override fun clearBindings() = bound.clear()

                override fun close() {}
            },
        )
        return bound.values.toList()
    }

    companion object {
        // Far from the real clock, so a statement that reads the clock itself can't match
        private val NOW = Instant.parse("2001-02-03T04:05:06.789Z")
        private const val WIRE_TITLE = "Fed holds interest rates steady, signals two cuts later this year"
    }
}
