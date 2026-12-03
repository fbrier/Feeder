package com.nononsenseapps.feeder.db.room

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.nononsenseapps.feeder.ui.TestDatabaseRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@MediumTest
class DailyCountDaoTest {
    @get:Rule
    val testDb = TestDatabaseRule(ApplicationProvider.getApplicationContext())

    @Test
    fun addsSumWithinADayAndDaysStaySeparate() =
        runBlocking {
            val dao = testDb.db.dailyCountDao()

            dao.add(day = "2026-12-01", opened = 0, collapsed = 2, hidden = 1, incoming = 10)
            dao.add(day = "2026-12-02", opened = 1, collapsed = 0, hidden = 0, incoming = 0)
            dao.add(day = "2026-12-02", opened = 1, collapsed = 3, hidden = 2, incoming = 7)

            assertEquals(DailyCount(day = "2026-12-01", opened = 0, collapsed = 2, hidden = 1, incoming = 10), dao.get("2026-12-01"))
            assertEquals(DailyCount(day = "2026-12-02", opened = 2, collapsed = 3, hidden = 2, incoming = 7), dao.get("2026-12-02"))
        }
}
