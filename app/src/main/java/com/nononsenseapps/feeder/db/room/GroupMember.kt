package com.nononsenseapps.feeder.db.room

import androidx.room.ColumnInfo
import com.nononsenseapps.feeder.db.COL_ID
import com.nononsenseapps.feeder.db.COL_PRIMARY_ITEM_ID

/**
 * A wire-story group's primary (no [primaryItemId]) or one of its duplicates,
 * and whether it is hidden by the blocklist or an ignored site.
 */
data class GroupMember(
    @ColumnInfo(name = COL_ID) val id: Long,
    @ColumnInfo(name = COL_PRIMARY_ITEM_ID) val primaryItemId: Long?,
    val blocked: Boolean,
)
