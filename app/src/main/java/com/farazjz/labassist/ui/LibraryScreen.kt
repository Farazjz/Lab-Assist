package com.farazjz.labassist.ui

import android.widget.Toast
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
import androidx.compose.material.icons.filled.ArrowBack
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.farazjz.labassist.AppViewModel
import com.farazjz.labassist.data.ProtocolLibrary

/** UI state of the library screen. */
private sealed class LibraryUiState {
    data object Loading : LibraryUiState()
    data class Ready(val entries: List<ProtocolLibrary.Entry>, val skipped: Int) : LibraryUiState()
    data class Empty(val message: String) : LibraryUiState()
    data class Failure(val message: String) : LibraryUiState()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(appVm: AppViewModel) {
    val context = LocalContext.current
    val myProtocols by appVm.repo.protocols.collectAsState()
    var state by remember { mutableStateOf<LibraryUiState>(LibraryUiState.Loading) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        state = LibraryUiState.Loading
        state = when (val r = ProtocolLibrary.fetch()) {
            is ProtocolLibrary.Result.Ok -> LibraryUiState.Ready(r.entries, r.skipped)
            is ProtocolLibrary.Result.Empty -> LibraryUiState.Empty(r.message)
            is ProtocolLibrary.Result.Error -> LibraryUiState.Failure(r.message)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Protocol library", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { appVm.openHome() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { reloadKey++ }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Text(
                "Ready-made protocols from ${ProtocolLibrary.REPO_URL} — " +
                    "tap Add to copy one into your own library.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            when (val s = state) {
                LibraryUiState.Loading -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                is LibraryUiState.Failure -> LibraryMessage(
                    s.message,
                    actionLabel = "Retry",
                    onAction = { reloadKey++ }
                )

                is LibraryUiState.Empty -> LibraryMessage(s.message)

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
                                alreadyAdded = entry.protocol.name.trim().lowercase() in existingNames,
                                onAdd = {
                                    appVm.repo.addImported(entry.protocol)
                                    Toast.makeText(
                                        context,
                                        "Added \"${entry.protocol.name}\" to your protocols",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        }
                        if (s.skipped > 0) {
                            item {
                                Text(
                                    "${s.skipped} file(s) in the repository could not be read " +
                                        "and were hidden.",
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
                        "${p.steps.size} steps · ${p.totalSeconds / 60} min · " +
                            entry.fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (alreadyAdded) {
                    FilledTonalButton(onClick = {}, enabled = false) {
                        Text("Added")
                    }
                } else {
                    Button(onClick = onAdd) { Text("Add") }
                }
            }
            if (p.steps.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    p.steps.take(3).mapIndexed { i, step -> "${i + 1}. ${step.title}" }
                        .joinToString("\n") + if (p.steps.size > 3) "\n+${p.steps.size - 3} more" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
