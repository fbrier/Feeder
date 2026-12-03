package com.nononsenseapps.feeder.archmodel

import com.nononsenseapps.feeder.db.room.DailyCountDao
import io.mockk.MockKAnnotations
import io.mockk.coVerify
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.kodein.di.DI
import org.kodein.di.DIAware
import org.kodein.di.bind
import org.kodein.di.instance
import org.kodein.di.singleton
import java.time.LocalDate

class DailyCountStoreTest : DIAware {
    private val store: DailyCountStore by instance()

    @MockK
    private lateinit var dao: DailyCountDao

    override val di by DI.lazy {
        bind<DailyCountDao>() with instance(dao)
        bind<DailyCountStore>() with singleton { DailyCountStore(di) }
    }

    @Before
    fun setup() {
        MockKAnnotations.init(this, relaxUnitFun = true, relaxed = true)
    }

    @Test
    fun addKeysTheCountsByIsoDay() {
        runBlocking {
            store.add(opened = 1, day = LocalDate.of(2026, 12, 2))
        }

        coVerify { dao.add(day = "2026-12-02", opened = 1, collapsed = 0, hidden = 0, incoming = 0) }
    }
}
