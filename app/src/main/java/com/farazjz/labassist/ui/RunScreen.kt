package com.farazjz.labassist.ui

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farazjz.labassist.AppViewModel
import com.farazjz.labassist.R
import com.farazjz.labassist.data.Protocol
import com.farazjz.labassist.run.RunPhase
import com.farazjz.labassist.run.RunViewModel
import com.farazjz.labassist.ui.theme.AmberWarn
import com.farazjz.labassist.ui.theme.GreenOk
import com.farazjz.labassist.ui.theme.OutlineGrey
import com.farazjz.labassist.ui.theme.Teal

@Composable
fun RunScreen(appVm: AppViewModel, protocolId: String) {
    val vm: RunViewModel = viewModel()
    val context = LocalContext.current

    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> micGranted = granted }

    LaunchedEffect(micGranted, protocolId) {
        if (micGranted && vm.phase == RunPhase.IDLE) {
            vm.attach(appVm.repo, appVm.runsRepo)
            vm.start(protocolId)
        }
    }

    // The run screen is a navigation root: back always leaves to Home.
    BackHandler { appVm.openHome() }

    DisposableEffect(Unit) {
        val act = context as? Activity
        act?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            act?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            vm.reset()
        }
    }

    if (micGranted) {
        RunContent(appVm, protocolId, vm)
    } else {
        PermissionContent(appVm) { permLauncher.launch(android.Manifest.permission.RECORD_AUDIO) }
    }
}

@Composable
private fun RunContent(appVm: AppViewModel, protocolId: String, vm: RunViewModel) {
    val p = vm.protocol
    if (p == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            var menuOpen by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        p.name.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        stringResource(R.string.run_step_counter, vm.stepIndex + 1, p.steps.size),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.run_menu_cd)
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.run_menu_pause)) },
                            onClick = { menuOpen = false; vm.pause() },
                            enabled = vm.phase == RunPhase.RUNNING
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.run_menu_resume)) },
                            onClick = { menuOpen = false; vm.resume() },
                            enabled = vm.phase == RunPhase.PAUSED
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.run_menu_skip)) },
                            onClick = { menuOpen = false; vm.next() },
                            enabled = vm.phase == RunPhase.RUNNING || vm.phase == RunPhase.PAUSED
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.run_menu_stop)) },
                            onClick = { menuOpen = false; vm.stopRun() },
                            enabled = vm.phase == RunPhase.RUNNING || vm.phase == RunPhase.PAUSED
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            val progress = if (vm.stepTotalMs > 0) {
                (1f - vm.remainingMs.toFloat() / vm.stepTotalMs).coerceIn(0f, 1f)
            } else 0f
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(14.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        vm.stepTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    if (vm.stepDetail.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            vm.stepDetail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (vm.alarmRinging) {
                        Text(
                            stringResource(R.string.run_step_complete),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    val clockColor = when {
                        vm.alarmRinging -> MaterialTheme.colorScheme.error
                        vm.phase == RunPhase.PAUSED -> AmberWarn
                        vm.phase == RunPhase.RUNNING && vm.remainingMs <= 30_000 -> AmberWarn
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Text(
                        formatClock(vm.remainingMs),
                        fontSize = 72.sp,
                        fontWeight = FontWeight.Bold,
                        color = clockColor,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Spacer(Modifier.weight(1f))
                    PhaseChip(vm)
                    Spacer(Modifier.height(16.dp))
                    StepDots(p.steps.size, vm.stepIndex)
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(12.dp))

            // Manual controls — usable with gloved hands or when the mic
            // cannot hear well. Same actions as the voice commands.
            // Tight padding + one-line labels: on narrow screens the default
            // padding wraps "Pause"/"Repeat" mid-word past the margin.
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (vm.phase == RunPhase.PAUSED) {
                    Button(
                        onClick = { vm.resume() },
                        contentPadding = ControlButtonPadding,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            stringResource(R.string.run_btn_resume),
                            fontSize = 13.sp, maxLines = 1, softWrap = false
                        )
                    }
                } else {
                    Button(
                        onClick = { vm.pause() },
                        enabled = vm.phase == RunPhase.RUNNING,
                        contentPadding = ControlButtonPadding,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            stringResource(R.string.run_btn_pause),
                            fontSize = 13.sp, maxLines = 1, softWrap = false
                        )
                    }
                }
                OutlinedButton(
                    onClick = { vm.next() },
                    enabled = vm.phase == RunPhase.RUNNING || vm.phase == RunPhase.PAUSED,
                    contentPadding = ControlButtonPadding,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        stringResource(R.string.run_btn_skip),
                        fontSize = 13.sp, maxLines = 1, softWrap = false
                    )
                }
                OutlinedButton(
                    onClick = { vm.repeatStep() },
                    enabled = vm.phase == RunPhase.RUNNING || vm.phase == RunPhase.PAUSED,
                    contentPadding = ControlButtonPadding,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        stringResource(R.string.run_btn_repeat),
                        fontSize = 13.sp, maxLines = 1, softWrap = false
                    )
                }
                OutlinedButton(
                    onClick = { vm.stopRun() },
                    enabled = vm.phase == RunPhase.RUNNING || vm.phase == RunPhase.PAUSED,
                    contentPadding = ControlButtonPadding,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        stringResource(R.string.run_btn_stop),
                        fontSize = 13.sp, maxLines = 1, softWrap = false
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            MicBanner(vm)
            Spacer(Modifier.height(10.dp))
            CommandHelpBar()
        }

        if (vm.phase == RunPhase.FINISHED || vm.phase == RunPhase.STOPPED) {
            ResultOverlay(appVm, protocolId, vm, p)
        }
    }
}

/** Compact header — the full phrase list opens in a dialog on demand. */
@Composable
private fun CommandHelpBar() {
    var showHelp by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.run_help_bar),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                .clickable { showHelp = true },
            contentAlignment = Alignment.Center
        ) {
            Text(
                "?",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }
    }
    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text(stringResource(R.string.run_help_title)) },
            text = { CommandHelpList() },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) {
                    Text(stringResource(R.string.run_help_close))
                }
            }
        )
    }
}

@Composable
private fun CommandHelpList() {
    Column {
        CommandHelpLine(
            stringResource(R.string.run_help_next),
            stringResource(R.string.run_help_next_phrases)
        )
        CommandHelpLine(
            stringResource(R.string.run_help_pause),
            stringResource(R.string.run_help_pause_phrases)
        )
        CommandHelpLine(
            stringResource(R.string.run_help_resume),
            stringResource(R.string.run_help_resume_phrases)
        )
        CommandHelpLine(
            stringResource(R.string.run_help_repeat),
            stringResource(R.string.run_help_repeat_phrases)
        )
        CommandHelpLine(
            stringResource(R.string.run_help_time),
            stringResource(R.string.run_help_time_phrases)
        )
        CommandHelpLine(
            stringResource(R.string.run_help_note),
            stringResource(R.string.run_help_note_phrases)
        )
        CommandHelpLine(
            stringResource(R.string.run_help_stop),
            stringResource(R.string.run_help_stop_phrases)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.run_help_fillers),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CommandHelpLine(label: String, phrases: String) {
    Row {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(58.dp)
        )
        Text(
            phrases,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PhaseChip(vm: RunViewModel) {
    val dotColor: Color
    val label: String
    when {
        vm.alarmRinging -> {
            dotColor = AmberWarn
            label = stringResource(R.string.run_chip_step_complete)
        }
        vm.phase == RunPhase.PAUSED -> {
            dotColor = AmberWarn
            label = stringResource(R.string.run_chip_paused)
        }
        else -> {
            dotColor = GreenOk
            label = stringResource(R.string.run_chip_running)
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StepDots(total: Int, current: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        repeat(total) { i ->
            val color = when {
                i < current -> Teal.copy(alpha = 0.45f)
                i == current -> Teal
                else -> OutlineGrey
            }
            Box(
                Modifier
                    .size(if (i == current) 12.dp else 8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun pulseAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "mic")
    val v by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "alpha"
    )
    return v
}

@Composable
private fun MicBanner(vm: RunViewModel) {
    val hasError = vm.micError != null
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (hasError) Modifier.clickable { vm.restartMic() } else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (hasError) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val pulse = if (vm.listening && !hasError && !vm.micPaused) pulseAlpha() else 1f
                val dotColor = when {
                    hasError -> MaterialTheme.colorScheme.error
                    vm.micPaused -> AmberWarn
                    vm.listening -> GreenOk.copy(alpha = 0.35f + 0.65f * pulse)
                    else -> OutlineGrey
                }
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    val status = when {
                        hasError ->
                            (vm.micError ?: stringResource(R.string.run_mic_error)) + " — " +
                                stringResource(R.string.run_tap_retry)
                        vm.micPaused -> stringResource(R.string.run_mic_speaking)
                        vm.listening -> stringResource(R.string.run_mic_listening)
                        else -> stringResource(R.string.run_mic_starting)
                    }
                    Text(
                        status,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (vm.heardText.isNotBlank()) {
                        Text(
                            stringResource(R.string.run_heard, vm.heardText),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            // Voice-note confirmation (F-2): the note text flashes here for a
            // few seconds, with a live note counter next to it.
            val note = vm.lastNote
            if (note != null) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.run_note_saved),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (vm.noteCount > 1) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.run_notes_count, vm.noteCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ResultOverlay(appVm: AppViewModel, protocolId: String, vm: RunViewModel, p: Protocol) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                Modifier.padding(horizontal = 28.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val finished = vm.phase == RunPhase.FINISHED
                Text(
                    if (finished) stringResource(R.string.run_result_complete_title)
                    else stringResource(R.string.run_result_stopped_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (finished) {
                        stringResource(
                            R.string.run_result_complete_text,
                            p.steps.size, p.totalSeconds / 60
                        )
                    } else {
                        stringResource(
                            R.string.run_result_stopped_text,
                            vm.stepIndex + 1, p.steps.size
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { appVm.openHome() }) {
                        Text(stringResource(R.string.run_result_back))
                    }
                    Button(onClick = { vm.reset(); vm.start(protocolId) }) {
                        Text(stringResource(R.string.run_result_again))
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionContent(appVm: AppViewModel, launchPerm: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Teal.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Teal)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            stringResource(R.string.run_perm_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.run_perm_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(26.dp))
        Button(onClick = launchPerm) { Text(stringResource(R.string.run_perm_allow)) }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + context.packageName)
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }) { Text(stringResource(R.string.run_perm_open_settings)) }
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = { appVm.openHome() }) {
            Text(stringResource(R.string.run_perm_back))
        }
    }
}

private fun formatClock(ms: Long): String {
    val totalSec = ((ms + 999) / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/** One-line labels need only a sliver of horizontal padding. */
private val ControlButtonPadding = PaddingValues(horizontal = 4.dp)
