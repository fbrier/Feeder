package com.nononsenseapps.feeder.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.nononsenseapps.feeder.ApplicationCoroutineScope
import com.nononsenseapps.feeder.archmodel.Repository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.kodein.di.DI
import org.kodein.di.bind
import org.kodein.di.instance
import org.kodein.di.singleton

@OptIn(ExperimentalCoroutinesApi::class)
class OpenLinkInDefaultActivityViewModelTest {
    private val repository: Repository = mockk(relaxed = true)

    private val di =
        DI {
            bind<Application>() with instance(mockk<Application>(relaxed = true))
            bind<Repository>() with instance(repository)
            bind<ApplicationCoroutineScope>() with singleton { ApplicationCoroutineScope() }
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
    fun openingFromANotificationIsCountedAfterTheActivityFinishes() {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val counted = CompletableDeferred<Unit>()
        coEvery { repository.markAsOpened(5L) } coAnswers {
            started.complete(Unit)
            release.await()
            counted.complete(Unit)
        }
        val store = ViewModelStore()
        val viewModel =
            ViewModelProvider(
                store,
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T = OpenLinkInDefaultActivityViewModel(di) as T
                },
            )[OpenLinkInDefaultActivityViewModel::class.java]

        viewModel.markAsOpenedInBackground(5L)
        runBlocking {
            withTimeout(1000L) { started.await() }
            // The activity finishes right after starting the count, which clears its ViewModel
            store.clear()
            release.complete(Unit)
            withTimeout(1000L) { counted.await() }
        }
    }
}
