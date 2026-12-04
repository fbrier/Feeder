package com.nononsenseapps.feeder.db.room

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@LargeTest
class TestMigrationFrom43To44 {
    private val dbName = "testDb"

    @Rule
    @JvmField
    val testHelper: MigrationTestHelper =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            AppDatabase::class.java,
            emptyList(),
            FrameworkSQLiteOpenHelperFactory(),
        )

    @Test
    fun migrate() {
        val links =
            listOf(
                "'https://www.politico.com/news/2026/12/03/story'",
                "'https://example.org/b'",
                "'https://news.google.com/rss/articles/CBMiggFBVV95cUxN?oc=5'",
                "null",
            )
        @Suppress("SimpleRedundantLet")
        testHelper.createDatabase(dbName, FROM_VERSION).let { oldDB ->
            oldDB.execSQL(
                """
                INSERT INTO feeds(id, title, url, custom_title, tag, notify, image_url, last_sync, response_hash, fulltext_by_default, open_articles_with, alternate_id, currently_syncing, when_modified, site_fetched, skip_duplicates, retry_after, summarize_on_open, fetch_og_images, block_rules, allow_rules, trust_all_certificates)
                VALUES(1, 'feed', 'http://url', '', '', 0, null, 0, 666, 0, '', 0, 0, 0, 0, 0, 0, 0, 0, '', '', 0)
                """.trimIndent(),
            )
            links.forEachIndexed { index, link ->
                val id = index + 1
                oldDB.execSQL(
                    """
                    INSERT INTO feed_items(id, guid, title, plain_title, plain_snippet, link, notified, feed_id, first_synced_time, primary_sort_time, unread, image_from_body, pinned, bookmarked, fulltext_downloaded, word_count, word_count_full)
                    VALUES($id, 'guid$id', 'title', 'title', 'snippet', $link, 0, 1, 0, $id, 1, 0, 0, 0, 0, 0, 0)
                    """.trimIndent(),
                )
            }
        }
        val db =
            testHelper.runMigrationsAndValidate(
                dbName,
                TO_VERSION,
                true,
                MIGRATION_43_44,
            )

        val hosts =
            db.query("SELECT source_host FROM feed_items ORDER BY id").use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(if (cursor.isNull(0)) null else cursor.getString(0))
                    }
                }
            }
        // A Google News item gets its publisher on its feed's next sync
        assertEquals(listOf("politico.com", "example.org", null, null), hosts)

        db.query("SELECT * FROM ignored_sites").use {
            assertEquals(0, it.count)
        }
        db.execSQL("INSERT INTO ignored_sites(host) VALUES('politico.com')")
        db.query("SELECT host FROM ignored_sites").use {
            assertEquals(1, it.count)
        }
    }

    companion object {
        private const val FROM_VERSION = 43
        private const val TO_VERSION = 44
    }
}
