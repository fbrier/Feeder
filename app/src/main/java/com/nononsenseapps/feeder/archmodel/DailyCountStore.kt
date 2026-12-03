package com.nononsenseapps.feeder.archmodel

import com.nononsenseapps.feeder.db.room.DailyCountDao
import org.kodein.di.DI
import org.kodein.di.DIAware
import org.kodein.di.instance
import java.time.LocalDate

class DailyCountStore(
    override val di: DI,
) : DIAware {
    private val dao: DailyCountDao by instance()

    suspend fun add(
        opened: Int = 0,
        collapsed: Int = 0,
        hidden: Int = 0,
        incoming: Int = 0,
        day: LocalDate = LocalDate.now(),
    ) {
        dao.add(
            day = day.toString(),
            opened = opened,
            collapsed = collapsed,
            hidden = hidden,
            incoming = incoming,
        )
    }
}
