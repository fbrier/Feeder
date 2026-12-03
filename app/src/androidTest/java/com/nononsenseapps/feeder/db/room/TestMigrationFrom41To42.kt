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
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@LargeTest
class TestMigrationFrom41To42 {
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
        @Suppress("SimpleRedundantLet")
        testHelper.createDatabase(dbName, FROM_VERSION).let { oldDB ->
            oldDB.execSQL(
                """
                INSERT INTO feeds(id, title, url, custom_title, tag, notify, image_url, last_sync, response_hash, fulltext_by_default, open_articles_with, alternate_id, currently_syncing, when_modified, site_fetched, skip_duplicates, retry_after, summarize_on_open, fetch_og_images, block_rules, allow_rules, trust_all_certificates)
                VALUES(1, 'feed', 'http://url', '', '', 0, null, 0, 666, 0, '', 0, 0, 0, 0, 0, 0, 0, 0, '', '', 0)
                """.trimIndent(),
            )
            for (id in 1..2) {
                oldDB.execSQL(
                    """
                    INSERT INTO feed_items(id, guid, title, plain_title, plain_snippet, notified, feed_id, first_synced_time, primary_sort_time, unread, image_from_body, pinned, bookmarked, fulltext_downloaded, word_count, word_count_full)
                    VALUES($id, 'guid$id', 'title', 'title', 'snippet', 0, 1, 0, $id, 1, 0, 0, 0, 0, 0, 0)
                    """.trimIndent(),
                )
            }
        }
        val db =
            testHelper.runMigrationsAndValidate(
                dbName,
                TO_VERSION,
                true,
                MIGRATION_41_42,
            )

        db.query("SELECT primary_item_id FROM feed_items").use {
            assertEquals(2, it.count)
            while (it.moveToNext()) {
                assertTrue(it.isNull(0))
            }
        }

        // Deleting a primary ungroups its duplicate instead of deleting it
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("UPDATE feed_items SET primary_item_id = 1 WHERE id = 2")
        db.execSQL("DELETE FROM feed_items WHERE id = 1")
        db.query("SELECT id, primary_item_id FROM feed_items").use {
            assertEquals(1, it.count)
            assertTrue(it.moveToFirst())
            assertEquals(2, it.getLong(0))
            assertTrue(it.isNull(1))
        }
    }

    companion object {
        private const val FROM_VERSION = 41
        private const val TO_VERSION = 42
    }
}
