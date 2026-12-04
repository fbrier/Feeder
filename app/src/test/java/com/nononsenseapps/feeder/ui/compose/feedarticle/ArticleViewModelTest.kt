package com.nononsenseapps.feeder.ui.compose.feedarticle

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.nononsenseapps.feeder.ApplicationCoroutineScope
import com.nononsenseapps.feeder.archmodel.Article
import com.nononsenseapps.feeder.archmodel.LinkOpener
import com.nononsenseapps.feeder.archmodel.OpenAISettings
import com.nononsenseapps.feeder.archmodel.Repository
import com.nononsenseapps.feeder.archmodel.TranslationApiSettings
import com.nononsenseapps.feeder.db.room.FeedItemWithFeed
import com.nononsenseapps.feeder.localtranslation.BergamotModelManager
import com.nononsenseapps.feeder.model.PlaybackStatus
import com.nononsenseapps.feeder.model.PodcastPlayerState
import com.nononsenseapps.feeder.model.PodcastPlayerStateHolder
import com.nononsenseapps.feeder.model.TTSStateHolder
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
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
class ArticleViewModelTest {
    private val repository: Repository = mockk(relaxed = true)
    private val ttsStateHolder: TTSStateHolder = mockk(relaxed = true)
    private val podcastPlayerStateHolder: PodcastPlayerStateHolder = mockk(relaxed = true)
    private val bergamotModelManager: BergamotModelManager = mockk(relaxed = true)

    private val di =
        DI {
            bind<Application>() with instance(mockk<Application>(relaxed = true))
            bind<Repository>() with instance(repository)
            bind<TTSStateHolder>() with instance(ttsStateHolder)
            bind<PodcastPlayerStateHolder>() with instance(podcastPlayerStateHolder)
            bind<BergamotModelManager>() with instance(bergamotModelManager)
            bind<ApplicationCoroutineScope>() with singleton { ApplicationCoroutineScope() }
        }

    @Before
    fun setup() {
        // The screen's own coroutines run only when a test advances them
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

    @Test
    fun theReaderKnowsTheSiteItsMenuOffersToIgnore() =
        runTest {
            every { repository.getArticleFlow(5L) } returns flowOf(Article(FeedItemWithFeed(id = 5L, sourceHost = "politico.com")))
            every { repository.linkOpener } returns MutableStateFlow(LinkOpener.CUSTOM_TAB)
            every { repository.useDetectLanguage } returns MutableStateFlow(false)
            every { repository.openAISettings } returns MutableStateFlow(OpenAISettings())
            every { repository.translationApiSettings } returns MutableStateFlow(TranslationApiSettings())
            every { repository.preferredTranslationLanguage } returns MutableStateFlow("")
            every { repository.translateArticlesByDefault } returns MutableStateFlow(false)
            every { repository.useInAppAudioPlayer } returns MutableStateFlow(true)
            every { ttsStateHolder.ttsState } returns MutableStateFlow(PlaybackStatus.STOPPED)
            every { ttsStateHolder.availableLanguages } returns MutableStateFlow(emptyList())
            every { bergamotModelManager.downloadProgress } returns MutableStateFlow(null)
            every { podcastPlayerStateHolder.playerState } returns MutableStateFlow(PodcastPlayerState())

            val viewModel = ArticleViewModel(di, SavedStateHandle(mapOf("itemId" to 5L)))
            advanceUntilIdle()

            assertEquals("politico.com", viewModel.viewState.value.sourceHost)
            // Loading the article's text runs on IO. Wait for it here, so it doesn't
            // resume on a reset Main dispatcher after the test and fail a later one.
            viewModel.viewModelScope.coroutineContext.job
                .cancelAndJoin()
        }
}
