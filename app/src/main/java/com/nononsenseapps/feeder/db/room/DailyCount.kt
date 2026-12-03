package com.nononsenseapps.feeder.db.room

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * How many articles arrived, were hidden or collapsed when they arrived, and were
 * opened on one day. [day] is an ISO date (YYYY-MM-DD) in the phone's time zone.
 * Read by `scripts/stats.sh`.
 */
@Entity(tableName = "daily_counts")
data class DailyCount(
    @PrimaryKey val day: String,
    @ColumnInfo(defaultValue = "0") val opened: Int = 0,
    @ColumnInfo(defaultValue = "0") val collapsed: Int = 0,
    @ColumnInfo(defaultValue = "0") val hidden: Int = 0,
    @ColumnInfo(defaultValue = "0") val incoming: Int = 0,
)
