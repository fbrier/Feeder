package com.nononsenseapps.feeder.ui.compose.settings

import android.app.Application
import com.nononsenseapps.feeder.archmodel.Repository
import com.nononsenseapps.feeder.db.room.IgnoredSiteWithCount
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.kodein.di.DI
import org.kodein.di.bind
import org.kodein.di.instance
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class IgnoredSitesViewModelTest {
    private val repository: Repository = mockk(relaxed = true)

    private val di =
        DI {
            bind<Application>() with instance(mockk<Application>(relaxed = true))
            bind<Repository>() with instance(repository)
        }

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun theListIsUnknownUntilLoadedSoTheEmptyStateNeverFlashes() =
        runTest(UnconfinedTestDispatcher()) {
            val fromDatabase = MutableSharedFlow<List<IgnoredSiteWithCount>>()
            every { repository.ignoredSites } returns fromDatabase
            val viewModel = IgnoredSitesViewModel(di)
            val screen = launch { viewModel.ignoredSites.collect {} }

            assertNull(viewModel.ignoredSites.value, "Not loaded yet, so not empty")

            val sites = listOf(IgnoredSiteWithCount("politico.com", 2), IgnoredSiteWithCount("apnews.com", 1))
            fromDatabase.emit(sites)

            assertEquals(sites, viewModel.ignoredSites.value, "The sites in the order the database gave")
            screen.cancel()
        }
}
