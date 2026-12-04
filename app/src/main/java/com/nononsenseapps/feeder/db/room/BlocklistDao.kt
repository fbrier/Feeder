package com.nononsenseapps.feeder.db.room

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface BlocklistDao {
    @Query(
        """
            INSERT INTO blocklist (id, glob_pattern)
            VALUES (null, '*' || :pattern || '*')
        """,
    )
    suspend fun insertSafely(pattern: String)

    @Query(
        """
            DELETE FROM blocklist
            WHERE glob_pattern = ('*' || :pattern || '*')
        """,
    )
    suspend fun deletePattern(pattern: String)

    @Query(
        """
            SELECT glob_pattern
            FROM blocklist
            ORDER BY glob_pattern
        """,
    )
    fun getGlobPatterns(): Flow<List<String>>

    @Query(
        """
            update feed_items
            set block_time = case
                when $IS_BLOCKED
                then coalesce(block_time, :blockTime)
                else null
                end
        """,
    )
    suspend fun setItemBlockStatus(
        blockTime: Instant,
        applyToSummaries: Boolean,
        applyToLinks: Boolean,
    )

    @Query(
        """
            update feed_items
            set block_time = case
                when $IS_BLOCKED
                then :blockTime
                else null
                end
            where block_time is null
        """,
    )
    suspend fun setItemBlockStatusWhereNull(
        blockTime: Instant,
        applyToSummaries: Boolean,
        applyToLinks: Boolean,
    )

    @Query(
        """
            update feed_items
            set block_time = case
                when $IS_BLOCKED
                then :blockTime
                else null
                end
            where feed_id = :feedId and block_time is null
        """,
    )
    suspend fun setItemBlockStatusForNewInFeed(
        feedId: Long,
        blockTime: Instant,
        applyToSummaries: Boolean,
        applyToLinks: Boolean,
    )

    /** Hides or shows again the articles from [host], after it was ignored or no longer is. */
    @Query(
        """
            update feed_items
            set block_time = case
                when $IS_BLOCKED
                then coalesce(block_time, :blockTime)
                else null
                end
            where source_host = :host
        """,
    )
    suspend fun setItemBlockStatusForHost(
        host: String,
        blockTime: Instant,
        applyToSummaries: Boolean,
        applyToLinks: Boolean,
    )

    @Query("INSERT OR IGNORE INTO ignored_sites (host) VALUES (:host)")
    suspend fun insertIgnoredSite(host: String)

    @Query("DELETE FROM ignored_sites WHERE host = :host")
    suspend fun deleteIgnoredSite(host: String)

    /**
     * The ignored sites, newest first, each with how many of its articles are hidden.
     * Newest first is rowid order: SQLite gives a new row a rowid above every existing
     * one, ignoring a site again after removing it inserts a new row, and the app
     * never runs VACUUM.
     */
    @Query(
        """
            SELECT host,
                (SELECT count(*) FROM feed_items
                 WHERE feed_items.source_host = ignored_sites.host
                    AND feed_items.block_time IS NOT NULL) AS hidden_count
            FROM ignored_sites
            ORDER BY ignored_sites.rowid DESC
        """,
    )
    fun getIgnoredSitesWithHiddenCount(): Flow<List<IgnoredSiteWithCount>>

    companion object {
        /**
         * The one rule for whether the outer query's feed_items row is hidden: it
         * matches a blocklist pattern, or it comes from an ignored site. Statements
         * using it declare `:applyToSummaries` and `:applyToLinks`.
         */
        const val IS_BLOCKED = """
            exists(
                select 1 from blocklist
                where lower(feed_items.plain_title) glob blocklist.glob_pattern
                    or :applyToSummaries and lower(feed_items.plain_snippet) glob blocklist.glob_pattern
                    or :applyToLinks and lower(feed_items.link) glob blocklist.glob_pattern
            )
            or exists(select 1 from ignored_sites where ignored_sites.host = feed_items.source_host)
        """
    }
}
