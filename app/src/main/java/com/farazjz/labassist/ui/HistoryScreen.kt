package com.farazjz.labassist.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.core.content.FileProvider
import com.farazjz.labassist.AppViewModel
import com.farazjz.labassist.R
import com.farazjz.labassist.data.NoteRecord
import com.farazjz.labassist.data.RunRecord
import com.farazjz.labassist.data.RunStatus
import com.farazjz.labassist.ui.theme.GreenOk
import com.farazjz.labassist.ui.theme.AmberWarn
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RUN_DATE_FMT = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(appVm: AppViewModel) {
    val context = LocalContext.current
    val runs by appVm.runsRepo.runs.collectAsState()
    var detailTarget by remember { mutableStateOf<RunRecord?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<RunRecord?>(null) }

    BackHandler { appVm.back() }

    fun exportCsv() {
        runCatching {
            val dir = File(context.filesDir, "exports").apply { mkdirs() }
            val file = File(dir, "lab_assist_run_history.csv")
            file.writeText(appVm.runsRepo.csv())
            val uri = FileProvider.getUriForFile(
                context, "com.farazjz.labassist.fileprovider", file
            )
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Lab Assist run history")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(send, context.getString(R.string.history_export_cd))
            )
            Toast.makeText(
                context, context.getString(R.string.history_export_saved), Toast.LENGTH_SHORT
            ).show()
        }.onFailure {
            Toast.makeText(
                context, context.getString(R.string.history_export_failed), Toast.LENGTH_SHORT
            ).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { appVm.back() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.history_back_cd)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { exportCsv() }) {
                        Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.history_export_cd))
                    }
                    IconButton(onClick = { confirmClear = true }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.history_clear_cd),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        }
    ) { pad ->
        if (runs.isEmpty()) {
            Box(
                Modifier.padding(pad).fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.history_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(32.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(pad).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(runs, key = { it.id }) { r ->
                    RunCard(
                        r = r,
                        onClick = { detailTarget = r },
                        onDelete = { deleteTarget = r }
                    )
                }
            }
        }
    }

    val detail = detailTarget
    if (detail != null) {
        RunDetailDialog(
            r = detail,
            onClose = { detailTarget = null },
            onDelete = {
                detailTarget = null
                deleteTarget = detail
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = { Text(stringResource(R.string.history_clear_text)) },
            confirmButton = {
                Button(onClick = {
                    appVm.runsRepo.clearAll()
                    confirmClear = false
                }) { Text(stringResource(R.string.history_clear_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.home_cancel))
                }
            }
        )
    }

    val del = deleteTarget
    if (del != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.home_delete_title)) },
            text = { Text(stringResource(R.string.home_delete_text, del.protocolName)) },
            confirmButton = {
                Button(onClick = {
                    appVm.runsRepo.delete(del.id)
                    deleteTarget = null
                }) { Text(stringResource(R.string.home_delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.home_cancel))
                }
            }
        )
    }
}

@Composable
private fun RunCard(r: RunRecord, onClick: () -> Unit, onDelete: () -> Unit) {
    val completed = r.status == RunStatus.COMPLETED
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        r.protocolName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        RUN_DATE_FMT.format(Date(r.startedAt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusChip(completed)
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.home_delete_cd),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        R.string.history_card_time,
                        fmtDuration(r.actualSeconds),
                        fmtDuration(r.plannedSeconds)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (r.notes.isNotEmpty()) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        stringResource(R.string.run_notes_count, r.notes.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (r.skippedSteps.isNotEmpty()) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        stringResource(R.string.history_card_skipped, r.skippedSteps.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberWarn
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusChip(completed: Boolean) {
    val color = if (completed) GreenOk else AmberWarn
    Text(
        stringResource(
            if (completed) R.string.history_status_completed
            else R.string.history_status_stopped
        ),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable {}
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun RunDetailDialog(r: RunRecord, onClose: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.history_detail_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    r.protocolName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    RUN_DATE_FMT.format(Date(r.startedAt)) + " · " +
                        stringResource(
                            if (r.status == RunStatus.COMPLETED) R.string.history_status_completed
                            else R.string.history_status_stopped
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                DetailLine(stringResource(R.string.history_detail_planned, fmtDuration(r.plannedSeconds)))
                DetailLine(stringResource(R.string.history_detail_actual, fmtDuration(r.actualSeconds)))
                DetailLine(
                    stringResource(R.string.history_detail_steps, r.stepsCompleted, r.stepsTotal)
                )
                if (r.skippedSteps.isNotEmpty()) {
                    DetailLine(
                        stringResource(R.string.history_detail_skipped, r.skippedSteps.joinToString(", "))
                    )
                } else {
                    DetailLine(stringResource(R.string.history_detail_no_skipped))
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.history_notes_heading),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (r.notes.isEmpty()) {
                    Text(
                        stringResource(R.string.history_no_notes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    r.notes.forEach { n ->
                        NoteLine(n)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text(stringResource(R.string.history_close)) }
        },
        dismissButton = {
            TextButton(onClick = onDelete) {
                Text(
                    stringResource(R.string.history_delete_run),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    )
}

@Composable
private fun DetailLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
private fun NoteLine(n: NoteRecord) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(
            stringResource(
                R.string.history_note_line,
                n.stepTitle.ifBlank { "#" + (n.stepIndex + 1) },
                RUN_DATE_FMT.format(Date(n.at))
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            n.text,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/** "12 min" / "7.5 min" style duration used in history rows. */
private fun fmtDuration(seconds: Int): String {
    val m = seconds / 60.0
    val rounded = Math.round(m * 10.0) / 10.0
    val num = if (rounded == Math.floor(rounded)) rounded.toLong().toString() else rounded.toString()
    return "$num min"
}
