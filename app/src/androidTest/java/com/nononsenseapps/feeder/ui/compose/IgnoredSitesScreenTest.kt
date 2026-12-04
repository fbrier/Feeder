package com.nononsenseapps.feeder.ui.compose

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nononsenseapps.feeder.archmodel.Repository
import com.nononsenseapps.feeder.db.room.IgnoredSiteWithCount
import com.nononsenseapps.feeder.ui.compose.settings.IgnoredSitesContent
import com.nononsenseapps.feeder.ui.compose.settings.IgnoredSitesScreen
import com.nononsenseapps.feeder.ui.compose.settings.IgnoredSitesViewModel
import com.nononsenseapps.feeder.ui.compose.theme.PreviewTheme
import com.nononsenseapps.feeder.ui.compose.utils.ImmutableHolder
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.kodein.di.DI
import org.kodein.di.bind
import org.kodein.di.instance

@RunWith(AndroidJUnit4::class)
class IgnoredSitesScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun eachSiteShowsItsHiddenArticlesAndRemovingOneStopsIgnoringIt() {
        val repository: Repository = mockk(relaxed = true)
        every { repository.ignoredSites } returns
            flowOf(listOf(IgnoredSiteWithCount("politico.com", 2), IgnoredSiteWithCount("apnews.com", 1)))
        val di =
            DI {
                bind<Application>() with instance(getApplicationContext<Application>())
                bind<Repository>() with instance(repository)
            }
        val viewModel = IgnoredSitesViewModel(di)

        composeTestRule.setContent {
            PreviewTheme {
                IgnoredSitesScreen(onNavigateUp = {}, viewModel = viewModel)
            }
        }

        composeTestRule.onNodeWithText("politico.com").assertExists()
        composeTestRule.onNodeWithText("2 hidden articles").assertExists()
        composeTestRule.onNodeWithText("apnews.com").assertExists()
        composeTestRule.onNodeWithText("1 hidden article").assertExists()

        composeTestRule.onNodeWithContentDescription("Stop ignoring politico.com").performClick()

        // What unignoreSite then does to the articles is RssLocalSyncKtTest's to prove
        coVerify(timeout = 5_000L, exactly = 1) { repository.unignoreSite("politico.com") }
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
