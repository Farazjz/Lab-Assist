package com.farazjz.labassist.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.farazjz.labassist.AppViewModel
import com.farazjz.labassist.R
import com.farazjz.labassist.data.ProtocolLibrary

/** UI state of the library screen. */
private sealed class LibraryUiState {
    data object Loading : LibraryUiState()
    data class Ready(val entries: List<ProtocolLibrary.Entry>, val skipped: Int) : LibraryUiState()
    data class Empty(val code: String) : LibraryUiState()
    data class Error(
        val code: String,
        val httpCode: Int,
        val skipped: Int
    ) : LibraryUiState()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(appVm: AppViewModel) {
    val context = LocalContext.current
    val myProtocols by appVm.repo.protocols.collectAsState()
    var state by remember { mutableStateOf<LibraryUiState>(LibraryUiState.Loading) }
    var reloadKey by remember { mutableIntStateOf(0) }

    BackHandler { appVm.back() }

    LaunchedEffect(reloadKey) {
        state = LibraryUiState.Loading
        state = when (val r = ProtocolLibrary.fetch()) {
            is ProtocolLibrary.Result.Ok -> LibraryUiState.Ready(r.entries, r.skipped)
            is ProtocolLibrary.Result.Empty -> LibraryUiState.Empty(r.code)
            is ProtocolLibrary.Result.Error -> LibraryUiState.Error(r.code, r.httpCode, r.skipped)
        }
    }

    @Composable
    fun stateMessage(s: LibraryUiState): String = when (s) {
        is LibraryUiState.Empty -> when (s.code) {
            ProtocolLibrary.Code.REPO_UNREACHABLE ->
                stringResource(R.string.library_empty_repo)
            else -> stringResource(R.string.library_empty_none)
        }
        is LibraryUiState.Error -> when (s.code) {
            ProtocolLibrary.Code.RATE_LIMIT -> stringResource(R.string.library_err_rate)
            ProtocolLibrary.Code.HTTP ->
                stringResource(R.string.library_err_http, s.httpCode)
            ProtocolLibrary.Code.LISTING -> stringResource(R.string.library_err_listing)
            ProtocolLibrary.Code.OFFLINE -> stringResource(R.string.library_err_offline)
            ProtocolLibrary.Code.TIMEOUT -> stringResource(R.string.library_err_timeout)
            ProtocolLibrary.Code.NETWORK -> stringResource(R.string.library_err_network)
            ProtocolLibrary.Code.NONE_READABLE ->
                stringResource(R.string.library_err_none_readable, s.skipped)
            else -> stringResource(R.string.library_err_unexpected)
        }
        else -> ""
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.library_title), fontWeight = FontWeight.Bold)
                },
                navigationIcon = {
                    IconButton(onClick = { appVm.back() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.library_back_cd)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { reloadKey++ }) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.library_refresh_cd)
                        )
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Text(
                stringResource(R.string.library_subtitle, ProtocolLibrary.REPO_URL),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            when (val s = state) {
                LibraryUiState.Loading -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                is LibraryUiState.Error -> LibraryMessage(
                    stateMessage(s),
                    actionLabel = stringResource(R.string.library_retry),
                    onAction = { reloadKey++ }
                )

                is LibraryUiState.Empty -> LibraryMessage(stateMessage(s))

                is LibraryUiState.Ready -> {
                    // A protocol whose name already exists locally counts as
                    // added, so a second tap cannot create silent duplicates.
                    val existingNames = remember(myProtocols) {
                        myProtocols.map { it.name.trim().lowercase() }.toSet()
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(s.entries) { entry ->
                            LibraryCard(
                                entry = entry,
                                alreadyAdded =
                                    entry.protocol.name.trim().lowercase() in existingNames,
                                onAdd = {
                                    appVm.repo.addImported(entry.protocol)
                                    Toast.makeText(
                                        context,
                                        context.getString(
                                            R.string.library_added_toast, entry.protocol.name
                                        ),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        }
                        if (s.skipped > 0) {
                            item {
                                Text(
                                    stringResource(R.string.library_skipped, s.skipped),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryMessage(message: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Box(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

@Composable
private fun LibraryCard(
    entry: ProtocolLibrary.Entry,
    alreadyAdded: Boolean,
    onAdd: () -> Unit
) {
    val p = entry.protocol
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        p.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(
                            R.string.library_card_subtitle,
                            p.steps.size, p.totalSeconds / 60, entry.fileName
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (alreadyAdded) {
                    FilledTonalButton(onClick = {}, enabled = false) {
                        Text(stringResource(R.string.library_added))
                    }
                } else {
                    Button(onClick = onAdd) { Text(stringResource(R.string.library_add)) }
                }
            }
            if (p.steps.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    p.steps.take(3).mapIndexed { i, step -> "${i + 1}. ${step.title}" }
                        .joinToString("\n") +
                        if (p.steps.size > 3) "\n" + stringResource(R.string.library_more, p.steps.size - 3)
                        else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
