package com.nononsenseapps.feeder.ui.compose

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nononsenseapps.feeder.db.room.IgnoredSiteWithCount
import com.nononsenseapps.feeder.ui.compose.settings.IgnoredSitesContent
import com.nononsenseapps.feeder.ui.compose.theme.PreviewTheme
import com.nononsenseapps.feeder.ui.compose.utils.ImmutableHolder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class IgnoredSitesScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun eachSiteShowsItsHiddenArticlesAndCanBeRemoved() {
        val removed = mutableListOf<String>()

        composeTestRule.setContent {
            PreviewTheme {
                IgnoredSitesContent(
                    sites = ImmutableHolder(listOf(IgnoredSiteWithCount("politico.com", 2), IgnoredSiteWithCount("apnews.com", 1))),
                    onRemove = { removed += it },
                )
            }
        }

        composeTestRule.onNodeWithText("politico.com").assertExists()
        composeTestRule.onNodeWithText("2 hidden articles").assertExists()
        composeTestRule.onNodeWithText("apnews.com").assertExists()
        composeTestRule.onNodeWithText("1 hidden article").assertExists()

        composeTestRule.onNodeWithContentDescription("Stop ignoring politico.com").performClick()

        composeTestRule.runOnIdle { assertEquals(listOf("politico.com"), removed) }
    }

    @Test
    fun withNothingIgnoredItSaysHowToIgnoreASite() {
        composeTestRule.setContent {
            PreviewTheme {
                IgnoredSitesContent(sites = ImmutableHolder(emptyList()), onRemove = {})
            }
        }

        composeTestRule.onNodeWithText("No ignored sites", substring = true).assertExists()
    }
}
