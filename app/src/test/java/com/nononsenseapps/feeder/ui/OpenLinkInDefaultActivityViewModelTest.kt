package com.nononsenseapps.feeder.ui

import android.app.Application
import com.nononsenseapps.feeder.ApplicationCoroutineScope
import com.nononsenseapps.feeder.archmodel.Repository
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Test
import org.kodein.di.DI
import org.kodein.di.bind
import org.kodein.di.instance
import org.kodein.di.singleton

class OpenLinkInDefaultActivityViewModelTest {
    private val repository: Repository = mockk(relaxed = true)

    private val di =
        DI {
            bind<Application>() with instance(mockk<Application>(relaxed = true))
            bind<Repository>() with instance(repository)
            bind<ApplicationCoroutineScope>() with singleton { ApplicationCoroutineScope() }
        }

    @Test
    fun openingFromANotificationCountsAnOpen() {
        OpenLinkInDefaultActivityViewModel(di).markAsOpenedInBackground(5L)

        coVerify(timeout = 1000L, exactly = 1) { repository.markAsOpened(5L) }
    }
}
