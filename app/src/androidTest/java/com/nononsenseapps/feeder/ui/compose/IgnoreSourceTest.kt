package com.nononsenseapps.feeder.ui.compose

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nononsenseapps.feeder.archmodel.FeedItemStyle
import com.nononsenseapps.feeder.archmodel.SwipeAsRead
import com.nononsenseapps.feeder.db.room.ID_UNSET
import com.nononsenseapps.feeder.ui.compose.feed.FeedListItem
import com.nononsenseapps.feeder.ui.compose.feed.SwipeableFeedItemPreview
import com.nononsenseapps.feeder.ui.compose.feedarticle.emptyFeedListFilter
import com.nononsenseapps.feeder.ui.compose.theme.PreviewTheme
import com.nononsenseapps.feeder.ui.compose.utils.rememberIgnoreSource
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class IgnoreSourceTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun listMenuIgnoresTheSiteAndUndoBringsItBack() {
        val ignored = mutableListOf<String>()
        val unignored = mutableListOf<String>()
        // Not shown in a SnackbarHost, so no timeout dismisses it before the test taps Undo
        val snackbarHostState = SnackbarHostState()

        composeTestRule.setContent {
            PreviewTheme {
                SwipeableFeedItemPreview(
                    onSwipe = {},
                    filter = emptyFeedListFilter,
                    item =
                        FeedListItem(
                            id = ID_UNSET,
                            title = "Senate passes the annual defense spending bill",
                            snippet = "Politico",
                            feedTitle = "Google News",
                            unread = true,
                            pubDate = "Dec 3, 2026",
                            image = null,
                            link = null,
                            bookmarked = false,
                            feedImageUrl = null,
                            primarySortTime = Instant.EPOCH,
                            rawPubDate = null,
                            wordCount = 0,
                            sourceHost = "politico.com",
                        ),
                    showThumbnail = false,
                    feedItemStyle = FeedItemStyle.CARD,
                    swipeAsRead = SwipeAsRead.DISABLED,
                    bookmarkIndicator = true,
                    maxLines = 2,
                    showOnlyTitle = false,
                    showReadingTime = false,
                    onMarkAboveAsRead = {},
                    onMarkBelowAsRead = {},
                    onToggleBookmark = {},
                    onShareItem = {},
                    onIgnoreSource =
                        rememberIgnoreSource(
                            snackbarHostState = snackbarHostState,
                            ignoreSite = { ignored += it },
                            unignoreSite = { unignored += it },
                        ),
                    onItemClick = {},
                    onOpenFeedItemInReader = {},
                    onOpenFeedItemInCustomTab = {},
                    onOpenFeedItemInBrowser = {},
                )
            }
        }

        composeTestRule
            .onNodeWithText("Senate passes the annual defense spending bill", substring = true)
            .performTouchInput { longClick() }
        composeTestRule.onNodeWithText("Ignore politico.com").performClick()

        composeTestRule.waitUntil(5_000L) { snackbarHostState.currentSnackbarData != null }
        assertEquals(listOf("politico.com"), ignored)
        val snackbar = snackbarHostState.currentSnackbarData!!
        assertEquals("Ignored politico.com", snackbar.visuals.message)
        assertEquals("Undo", snackbar.visuals.actionLabel)

        composeTestRule.runOnIdle { snackbar.performAction() }

        composeTestRule.waitUntil(5_000L) { unignored.isNotEmpty() }
        assertEquals(listOf("politico.com"), unignored)
    }
}
