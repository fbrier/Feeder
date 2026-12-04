package com.nononsenseapps.feeder.db.room

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A site whose articles are hidden, in every feed. [host] is a feed item's
 * `source_host`, such as "politico.com". Removing the row brings them back.
 */
@Entity(tableName = "ignored_sites")
data class IgnoredSite(
    @PrimaryKey val host: String,
)

/** An ignored site and how many of its articles are hidden now. */
data class IgnoredSiteWithCount(
    val host: String,
    @ColumnInfo(name = "hidden_count") val hiddenCount: Int,
)
