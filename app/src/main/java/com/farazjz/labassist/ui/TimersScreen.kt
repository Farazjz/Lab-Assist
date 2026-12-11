package com.farazjz.labassist.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farazjz.labassist.AppViewModel
import com.farazjz.labassist.R
import com.farazjz.labassist.data.SettingsStore
import com.farazjz.labassist.data.TimerPreset
import com.farazjz.labassist.timer.ActiveTimer
import com.farazjz.labassist.timer.TimerPhase
import com.farazjz.labassist.timer.TimerViewModel
import com.farazjz.labassist.ui.theme.AmberWarn
import com.farazjz.labassist.ui.theme.GreenOk
import com.farazjz.labassist.ui.theme.OutlineGrey
import java.util.UUID

private fun sanitizeDuration(v: String): String = v.filter { it.isDigit() }.take(5)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimersScreen(appVm: AppViewModel) {
    val vm: TimerViewModel = viewModel()
    BackHandler { appVm.back() }
    DisposableEffect(Unit) {
        onDispose { vm.clear() }
    }

    val presets by SettingsStore.timerPresets.collectAsState()
    val active = vm.active

    // Dialog state is plain local state: null = closed.
    var editorTarget by remember { mutableStateOf<TimerPreset?>(null) }
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<TimerPreset?>(null) }

    fun savePreset(p: TimerPreset) {
        val list = presets.toMutableList()
        val idx = list.indexOfFirst { it.id == p.id }
        if (idx >= 0) list[idx] = p else list.add(p)
        SettingsStore.savePresets(list)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.timers_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { appVm.back() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.timers_back_cd)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (active == null) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editorTarget = null
                        editorOpen = true
                    },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.timers_add)) }
                )
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            val current = active
            if (current != null) {
                ActiveTimerCard(vm, current)
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                ) {
                    Text(
                        stringResource(R.string.timers_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.timers_voice_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(presets, key = { it.id }) { preset ->
                        PresetCard(
                            preset = preset,
                            onStart = { vm.startPreset(preset) },
                            onEdit = {
                                editorTarget = preset
                                editorOpen = true
                            },
                            onDelete = { deleteTarget = preset }
                        )
                    }
                }
            }
        }
    }

    if (editorOpen) {
        PresetEditorDialog(
            initial = editorTarget,
            onDismiss = { editorOpen = false },
            onSave = { p ->
                editorOpen = false
                savePreset(p)
            }
        )
    }

    val del = deleteTarget
    if (del != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.timers_delete_title)) },
            text = { Text(stringResource(R.string.timers_delete_text, del.label)) },
            confirmButton = {
                Button(onClick = {
                    SettingsStore.savePresets(presets.filterNot { it.id == del.id })
                    deleteTarget = null
                }) { Text(stringResource(R.string.timers_delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.timers_dialog_cancel))
                }
            }
        )
    }
}

@Composable
private fun PresetCard(
    preset: TimerPreset,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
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
                        preset.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        formatClock(preset.seconds * 1000L),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.timers_edit_cd)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.timers_delete_cd),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.timers_start_cd))
            }
        }
    }
}

@Composable
private fun PresetEditorDialog(
    initial: TimerPreset?,
    onDismiss: () -> Unit,
    onSave: (TimerPreset) -> Unit
) {
    var label by rememberSaveable { mutableStateOf(initial?.label ?: "") }
    var minutes by rememberSaveable {
        mutableStateOf(initial?.seconds?.div(60)?.toString() ?: "")
    }
    var seconds by rememberSaveable {
        mutableStateOf(initial?.seconds?.mod(60)?.toString() ?: "")
    }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) stringResource(R.string.timers_add)
                else stringResource(R.string.timers_edit_cd)
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.timers_dialog_label)) },
                    singleLine = true,
                    isError = error && label.isBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minutes,
                        onValueChange = { minutes = sanitizeDuration(it) },
                        label = { Text(stringResource(R.string.timers_dialog_minutes)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = seconds,
                        onValueChange = { seconds = sanitizeDuration(it) },
                        label = { Text(stringResource(R.string.timers_dialog_seconds)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (error) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.timers_invalid_input),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val m = minutes.toLongOrNull() ?: 0L
                val s = seconds.toLongOrNull() ?: 0L
                val total = m * 60 + s
                if (label.isNotBlank() && total > 0) {
                    onSave(
                        TimerPreset(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            label = label.trim(),
                            seconds = total.toInt().coerceAtMost(86_399)
                        )
                    )
                } else {
                    error = true
                }
            }) { Text(stringResource(R.string.timers_dialog_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.timers_dialog_cancel)) }
        }
    )
}

@Composable
private fun ActiveTimerCard(vm: TimerViewModel, active: ActiveTimer) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                active.label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            val ringing = vm.phase == TimerPhase.RINGING
            val done = vm.phase == TimerPhase.DONE
            val clockColor = when {
                ringing || done -> MaterialTheme.colorScheme.error
                vm.phase == TimerPhase.PAUSED -> AmberWarn
                else -> MaterialTheme.colorScheme.onSurface
            }
            Text(
                formatClock(vm.remainingMs),
                fontSize = 64.sp,
                fontWeight = FontWeight.Bold,
                color = clockColor,
                textAlign = TextAlign.Center,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    ringing || done -> stringResource(R.string.timers_done_label)
                    vm.phase == TimerPhase.PAUSED -> stringResource(R.string.run_chip_paused)
                    else -> stringResource(R.string.run_chip_running)
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (ringing || done) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            if (ringing || done) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { vm.restart() }) {
                        Text(stringResource(R.string.timers_btn_restart))
                    }
                    OutlinedButton(onClick = { vm.clear() }) {
                        Text(stringResource(R.string.timers_btn_close))
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (vm.phase == TimerPhase.PAUSED) {
                        Button(onClick = { vm.resume() }) {
                            Text(stringResource(R.string.run_btn_resume))
                        }
                    } else {
                        Button(onClick = { vm.pause() }) {
                            Text(stringResource(R.string.run_btn_pause))
                        }
                    }
                    OutlinedButton(onClick = { vm.restart() }) {
                        Text(stringResource(R.string.timers_btn_restart))
                    }
                    OutlinedButton(
                        onClick = { vm.stop() },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(stringResource(R.string.timers_btn_stop_alarm))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            MicStatus(vm)
        }
    }
}

@Composable
private fun MicStatus(vm: TimerViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val color = when {
            vm.micError != null -> MaterialTheme.colorScheme.error
            vm.micPaused -> AmberWarn
            vm.listening -> GreenOk
            else -> OutlineGrey
        }
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            when {
                vm.micError != null -> (vm.micError ?: stringResource(R.string.run_mic_error)) +
                    " — " + stringResource(R.string.run_tap_retry)
                vm.micPaused -> stringResource(R.string.run_mic_speaking)
                vm.listening -> stringResource(R.string.run_mic_listening)
                else -> stringResource(R.string.run_mic_starting)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatClock(ms: Long): String {
    val totalSec = ((ms + 999) / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
