package com.nononsenseapps.feeder.db.room

import androidx.room.ColumnInfo
import com.nononsenseapps.feeder.db.COL_FEEDID
import com.nononsenseapps.feeder.db.COL_ID
import com.nononsenseapps.feeder.db.COL_PLAINSNIPPET
import com.nononsenseapps.feeder.db.COL_PLAINTITLE
import com.nononsenseapps.feeder.db.COL_PUBDATE
import java.time.ZonedDateTime

/**
 * What wire-story grouping needs to know about a feed item.
 */
data class GroupingCandidate(
    @ColumnInfo(name = COL_ID) val id: Long,
    @ColumnInfo(name = COL_FEEDID) val feedId: Long,
    @ColumnInfo(name = COL_PLAINTITLE) val title: String,
    @ColumnInfo(name = COL_PLAINSNIPPET) val snippet: String,
    @ColumnInfo(name = COL_PUBDATE) val pubDate: ZonedDateTime?,
)
