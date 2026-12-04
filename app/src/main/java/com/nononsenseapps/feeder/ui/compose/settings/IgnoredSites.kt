package com.nononsenseapps.feeder.ui.compose.settings

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nononsenseapps.feeder.R
import com.nononsenseapps.feeder.db.room.IgnoredSiteWithCount
import com.nononsenseapps.feeder.ui.compose.theme.LocalDimens
import com.nononsenseapps.feeder.ui.compose.theme.PreviewTheme
import com.nononsenseapps.feeder.ui.compose.theme.SensibleTopAppBar
import com.nononsenseapps.feeder.ui.compose.utils.ImmutableHolder
import com.nononsenseapps.feeder.ui.compose.utils.PreviewThemes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val LOG_TAG = "FEEDER_IGNORED_SITES"

/** Settings → Ignored sites: every ignored site, newest first, each one removable. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IgnoredSitesScreen(
    onNavigateUp: () -> Unit,
    viewModel: IgnoredSitesViewModel,
    modifier: Modifier = Modifier,
) {
    val ignoredSites by viewModel.ignoredSites.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val resources = LocalContext.current.resources

    Scaffold(
        modifier =
            modifier
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal)),
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            SensibleTopAppBar(
                scrollBehavior = scrollBehavior,
                title = stringResource(R.string.ignored_sites),
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.go_back),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState, modifier = Modifier.navigationBarsPadding()) },
    ) { padding ->
        IgnoredSitesContent(
            sites = ignoredSites?.let { ImmutableHolder(it) },
            onRemove = { host ->
                coroutineScope.launch {
                    try {
                        viewModel.unignoreSite(host)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(LOG_TAG, "Failed to stop ignoring $host", e)
                        snackbarHostState.showSnackbar(resources.getString(R.string.failed_to_unignore_source, host))
                    }
                }
            },
            modifier =
                Modifier
                    .padding(padding)
                    .navigationBarsPadding(),
        )
    }
}

/** The list of ignored sites, or an empty state. Draws nothing while [sites] is still loading (null). */
@Composable
fun IgnoredSitesContent(
    sites: ImmutableHolder<List<IgnoredSiteWithCount>>?,
    onRemove: (host: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (sites == null) {
        return
    }
    val dimens = LocalDimens.current
    when {
        sites.item.isEmpty() -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier.fillMaxSize().padding(dimens.margin),
            ) {
                Text(
                    text = stringResource(R.string.no_ignored_sites),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }

        else -> {
            LazyColumn(
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(horizontal = dimens.margin, vertical = 8.dp),
                modifier = modifier.fillMaxSize(),
            ) {
                items(sites.item, key = { it.host }) { site ->
                    IgnoredSiteRow(
                        site = site,
                        onRemove = { onRemove(site.host) },
                    )
                }
            }
        }
    }
}

@Composable
private fun IgnoredSiteRow(
    site: IgnoredSiteWithCount,
    onRemove: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .widthIn(max = LocalDimens.current.maxContentWidth)
                .fillMaxWidth()
                .heightIn(min = 64.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = site.host,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(R.plurals.n_hidden_articles, site.hiddenCount, site.hiddenCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = stringResource(R.string.remove_ignored_site, site.host),
            )
        }
    }
}

@PreviewThemes
@Composable
private fun IgnoredSitesPreview() {
    PreviewTheme {
        IgnoredSitesContent(
            sites = ImmutableHolder(listOf(IgnoredSiteWithCount("apnews.com", 1), IgnoredSiteWithCount("politico.com", 12))),
            onRemove = {},
        )
    }
}
