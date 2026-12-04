package com.nononsenseapps.feeder.ui.compose

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nononsenseapps.feeder.archmodel.FeedItemStyle
import com.nononsenseapps.feeder.archmodel.SwipeAsRead
import com.nononsenseapps.feeder.db.room.ID_UNSET
import com.nononsenseapps.feeder.ui.compose.feed.FeedListItem
import com.nononsenseapps.feeder.ui.compose.feed.SwipeableFeedItemPreview
import com.nononsenseapps.feeder.ui.compose.feedarticle.emptyFeedListFilter
import com.nononsenseapps.feeder.ui.compose.theme.PreviewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class MoreSourcesBadgeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun cardShowsBadge() = assertBadge(FeedItemStyle.CARD)

    @Test
    fun compactCardShowsBadge() = assertBadge(FeedItemStyle.COMPACT_CARD)

    @Test
    fun compactShowsBadge() = assertBadge(FeedItemStyle.COMPACT)

    @Test
    fun superCompactShowsBadge() = assertBadge(FeedItemStyle.SUPER_COMPACT)

    @Test
    fun ungroupedItemHasNoBadge() {
        setItem(FeedItemStyle.CARD, duplicateCount = 0)

        composeTestRule.onNodeWithTag("more_sources", useUnmergedTree = true).assertDoesNotExist()
    }

    private fun assertBadge(style: FeedItemStyle) {
        setItem(style, duplicateCount = 2)

        // Super compact shows "+2", and screen readers hear the full label in every style
        composeTestRule
            .onNodeWithTag("more_sources", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertContentDescriptionEquals("+2 sources")
    }

    private fun setItem(
        style: FeedItemStyle,
        duplicateCount: Int,
    ) {
        composeTestRule.setContent {
            PreviewTheme {
                SwipeableFeedItemPreview(
                    onSwipe = {},
                    filter = emptyFeedListFilter,
                    item =
                        FeedListItem(
                            id = ID_UNSET,
                            title = "Fed holds interest rates steady",
                            snippet = "The decision was widely expected.",
                            feedTitle = "Google News",
                            unread = true,
                            pubDate = "Jun 9, 2021",
                            image = null,
                            link = null,
                            bookmarked = false,
                            feedImageUrl = null,
                            primarySortTime = Instant.EPOCH,
                            rawPubDate = null,
                            wordCount = 0,
                            duplicateCount = duplicateCount,
                        ),
                    showThumbnail = false,
                    feedItemStyle = style,
                    swipeAsRead = SwipeAsRead.DISABLED,
                    bookmarkIndicator = true,
                    maxLines = 2,
                    showOnlyTitle = false,
                    showReadingTime = false,
                    onMarkAboveAsRead = {},
                    onMarkBelowAsRead = {},
                    onToggleBookmark = {},
                    onShareItem = {},
                    onIgnoreSource = {},
                    onItemClick = {},
                    onOpenFeedItemInReader = {},
                    onOpenFeedItemInCustomTab = {},
                    onOpenFeedItemInBrowser = {},
                )
            }
        }
    }
}
