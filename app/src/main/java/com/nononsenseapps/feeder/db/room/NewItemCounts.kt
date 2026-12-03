package com.nononsenseapps.feeder.db.room

/**
 * The items one sync created in a feed, and how many of them it hid or collapsed.
 */
data class NewItemCounts(
    val incoming: Int,
    val collapsed: Int,
    val hidden: Int,
)
