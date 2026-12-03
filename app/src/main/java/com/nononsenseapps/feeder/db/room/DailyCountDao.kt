package com.nononsenseapps.feeder.db.room

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface DailyCountDao {
    // minSdk's SQLite has no UPSERT, so add() creates the day's row and then adds to it
    @Query("INSERT OR IGNORE INTO daily_counts (day) VALUES (:day)")
    suspend fun insertDay(day: String)

    @Query(
        """
            UPDATE daily_counts
            SET opened = opened + :opened,
                collapsed = collapsed + :collapsed,
                hidden = hidden + :hidden,
                incoming = incoming + :incoming
            WHERE day = :day
        """,
    )
    suspend fun increment(
        day: String,
        opened: Int,
        collapsed: Int,
        hidden: Int,
        incoming: Int,
    )

    @Transaction
    suspend fun add(
        day: String,
        opened: Int,
        collapsed: Int,
        hidden: Int,
        incoming: Int,
    ) {
        insertDay(day)
        increment(day = day, opened = opened, collapsed = collapsed, hidden = hidden, incoming = incoming)
    }

    @Query("SELECT * FROM daily_counts WHERE day = :day")
    suspend fun get(day: String): DailyCount?
}
