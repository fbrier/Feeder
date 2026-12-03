package com.nononsenseapps.feeder.ui.compose.feedarticle

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import com.nononsenseapps.feeder.ApplicationCoroutineScope
import com.nononsenseapps.feeder.archmodel.Repository
import com.nononsenseapps.feeder.localtranslation.BergamotModelManager
import com.nononsenseapps.feeder.model.PodcastPlayerStateHolder
import com.nononsenseapps.feeder.model.TTSStateHolder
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

@OptIn(ExperimentalCoroutinesApi::class)
class ArticleViewModelTest {
    private val repository: Repository = mockk(relaxed = true)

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
        // The screen's own coroutines are never run: only the open count matters here
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun openingTheReaderCountsOneOpen() {
        ArticleViewModel(di, SavedStateHandle(mapOf("itemId" to 5L)))

        coVerify(timeout = 1000L, exactly = 1) { repository.markAsOpened(5L) }
    }
}
