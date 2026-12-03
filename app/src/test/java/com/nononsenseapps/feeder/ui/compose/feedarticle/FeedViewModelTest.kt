package com.nononsenseapps.feeder.ui.compose.feedarticle

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import com.nononsenseapps.feeder.ApplicationCoroutineScope
import com.nononsenseapps.feeder.archmodel.ItemOpener
import com.nononsenseapps.feeder.archmodel.Repository
import com.nononsenseapps.feeder.localtranslation.BergamotModelManager
import com.nononsenseapps.feeder.model.PodcastPlayerStateHolder
import com.nononsenseapps.feeder.model.TTSStateHolder
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.kodein.di.DI
import org.kodein.di.bind
import org.kodein.di.instance
import org.kodein.di.singleton
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelTest {
    private val repository: Repository = mockk(relaxed = true)
    private val mainDispatcher = StandardTestDispatcher()

    private val di =
        DI {
            bind<Application>() with instance(mockk<Application>(relaxed = true))
            bind<Repository>() with instance(repository)
            bind<TTSStateHolder>() with instance(mockk<TTSStateHolder>(relaxed = true))
            bind<PodcastPlayerStateHolder>() with instance(mockk<PodcastPlayerStateHolder>(relaxed = true))
            bind<BergamotModelManager>() with instance(mockk<BergamotModelManager>(relaxed = true))
            bind<ApplicationCoroutineScope>() with singleton { ApplicationCoroutineScope() }
        }

    @Before
    fun setup() {
        Dispatchers.setMain(mainDispatcher)
        coEvery { repository.getLink(5L) } returns "https://example.com/story"
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun open(opener: ItemOpener): List<String> {
        coEvery { repository.getArticleOpener(5L) } returns opener
        val opened = mutableListOf<String>()
        FeedViewModel(di, SavedStateHandle()).openArticle(
            itemId = 5L,
            openInCustomTab = { opened += "custom tab" },
            openInBrowser = { opened += "browser" },
            navigateToArticle = { opened += "reader" },
        )
        // Runs only what the test queued, the open, not the screen's own collectors
        mainDispatcher.scheduler.runCurrent()
        return opened
    }

    @Test
    fun openingALinkFromTheListCountsAnOpen() {
        assertEquals(listOf("custom tab"), open(ItemOpener.CUSTOM_TAB))

        coVerify(timeout = 1000L, exactly = 1) { repository.markAsOpened(5L) }
    }

    @Test
    fun openingTheReaderFromTheListLeavesTheCountToTheReader() {
        assertEquals(listOf("reader"), open(ItemOpener.READER))

        Thread.sleep(200)
        coVerify(exactly = 0) { repository.markAsOpened(any()) }
    }
}
