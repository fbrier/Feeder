package com.nononsenseapps.feeder.ui.compose.utils

import android.util.Log
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.nononsenseapps.feeder.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val LOG_TAG = "FEEDER_IGNORE_SOURCE"

/**
 * What tapping "Ignore this source" does: ignores the site, then offers to undo
 * it in a snackbar. A failure to ignore or to undo shows in the snackbar too.
 */
@Composable
fun rememberIgnoreSource(
    snackbarHostState: SnackbarHostState,
    ignoreSite: suspend (host: String) -> Unit,
    unignoreSite: suspend (host: String) -> Unit,
): (host: String) -> Unit {
    val resources = LocalContext.current.resources
    val coroutineScope = rememberCoroutineScope()
    val currentIgnoreSite by rememberUpdatedState(ignoreSite)
    val currentUnignoreSite by rememberUpdatedState(unignoreSite)

    suspend fun tryOrShow(
        failedMessage: Int,
        host: String,
        block: suspend () -> Unit,
    ): Boolean =
        try {
            block()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(LOG_TAG, "Failed to change whether $host is ignored", e)
            snackbarHostState.showSnackbar(resources.getString(failedMessage, host))
            false
        }

    return remember(snackbarHostState, coroutineScope, resources) {
        { host ->
            coroutineScope.launch {
                if (!tryOrShow(R.string.failed_to_ignore_source, host) { currentIgnoreSite(host) }) {
                    return@launch
                }
                val result =
                    snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.ignored_source, host),
                        actionLabel = resources.getString(R.string.undo),
                        duration = SnackbarDuration.Long,
                    )
                if (result == SnackbarResult.ActionPerformed) {
                    tryOrShow(R.string.failed_to_unignore_source, host) { currentUnignoreSite(host) }
                }
            }
        }
    }
}
