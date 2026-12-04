package com.nononsenseapps.feeder.ui.compose.settings

import androidx.lifecycle.viewModelScope
import com.nononsenseapps.feeder.archmodel.Repository
import com.nononsenseapps.feeder.base.DIAwareViewModel
import com.nononsenseapps.feeder.db.room.IgnoredSiteWithCount
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import org.kodein.di.DI
import org.kodein.di.instance

class IgnoredSitesViewModel(
    di: DI,
) : DIAwareViewModel(di) {
    private val repository: Repository by instance()

    /** The ignored sites, newest first. Null until first loaded, so the empty state never flashes. */
    val ignoredSites: StateFlow<List<IgnoredSiteWithCount>?> =
        repository.ignoredSites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    suspend fun unignoreSite(host: String) = repository.unignoreSite(host)
}
