package com.farazjz.labassist.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import com.farazjz.labassist.AppViewModel
import com.farazjz.labassist.BuildConfig
import com.farazjz.labassist.R
import com.farazjz.labassist.data.AppLang
import com.farazjz.labassist.data.Protocol
import com.farazjz.labassist.data.SettingsStore

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(appVm: AppViewModel) {
    val context = LocalContext.current
    val protocols by appVm.repo.protocols.collectAsState()
    var deleteTarget by remember { mutableStateOf<Protocol?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(appVm.repo.export().toByteArray())
                }
                Toast.makeText(
                    context,
                    context.getString(R.string.home_backup_saved),
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure {
                Toast.makeText(
                    context,
                    context.getString(R.string.home_backup_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)
                    ?.use { it.readBytes().decodeToString() }
                    .orEmpty()
                val n = appVm.repo.import(text)
                val msg = if (n > 0) context.getString(R.string.home_imported_n, n)
                else context.getString(R.string.home_import_failed)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(
                    context,
                    context.getString(R.string.home_import_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_title), fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { appVm.openHistory() }) {
                        Icon(
                            LabIcons.History,
                            contentDescription = stringResource(R.string.home_history_cd)
                        )
                    }
                    IconButton(onClick = { appVm.openTimers() }) {
                        Icon(
                            LabIcons.Timer,
                            contentDescription = stringResource(R.string.home_timers_cd)
                        )
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.home_settings_cd)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ExtendedFloatingActionButton(
                    onClick = { appVm.openLibrary() }
                ) { Text(stringResource(R.string.home_library_fab)) }
                ExtendedFloatingActionButton(
                    onClick = { appVm.openEditor(null) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.home_new_protocol)) }
                )
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Text(
                stringResource(R.string.home_your_protocols),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(protocols, key = { it.id }) { p ->
                    ProtocolCard(
                        p = p,
                        onRun = {
                            if (p.materials.isNotEmpty()) appVm.openChecklist(p.id)
                            else appVm.openRun(p.id)
                        },
                        onEdit = { appVm.openEditor(p.id) },
                        onDelete = { deleteTarget = p }
                    )
                }
            }
        }
    }

    val target = deleteTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.home_delete_title)) },
            text = { Text(stringResource(R.string.home_delete_text, target.name)) },
            confirmButton = {
                Button(onClick = {
                    appVm.repo.delete(target.id)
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

    if (showSettings) {
        val ttsEnabled by SettingsStore.ttsEnabled.collectAsState()
        val darkTheme by SettingsStore.darkTheme.collectAsState()
        val micRestartMs by SettingsStore.micRestartMs.collectAsState()
        val language by SettingsStore.language.collectAsState()
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text(stringResource(R.string.settings_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SettingRow(
                        label = stringResource(R.string.settings_tts_label),
                        subtitle = stringResource(R.string.settings_tts_subtitle),
                        checked = ttsEnabled,
                        onChange = { SettingsStore.setTtsEnabled(it) }
                    )
                    SettingRow(
                        label = stringResource(R.string.settings_dark_label),
                        subtitle = stringResource(R.string.settings_dark_subtitle),
                        checked = darkTheme,
                        onChange = { SettingsStore.setDarkTheme(it) }
                    )
                    Spacer(Modifier.height(10.dp))
                    Divider()
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.settings_language_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LanguageChip(
                            label = stringResource(R.string.settings_language_system),
                            value = AppLang.SYSTEM,
                            current = language
                        )
                        LanguageChip(
                            label = stringResource(R.string.settings_language_en),
                            value = AppLang.EN,
                            current = language
                        )
                        LanguageChip(
                            label = stringResource(R.string.settings_language_fa),
                            value = AppLang.FA,
                            current = language
                        )
                    }
                    if (language == AppLang.FA) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.settings_fa_voice_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Divider()
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.settings_mic_delay),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    // FlowRow: "Relaxed 2 s" wraps to its own line on narrow
                    // screens instead of being squeezed into one letter per
                    // line past the margin.
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MicDelayChip(
                            label = stringResource(R.string.settings_mic_fast),
                            value = 400L,
                            current = micRestartMs
                        )
                        MicDelayChip(
                            label = stringResource(R.string.settings_mic_balanced),
                            value = 900L,
                            current = micRestartMs
                        )
                        MicDelayChip(
                            label = stringResource(R.string.settings_mic_relaxed),
                            value = 2_000L,
                            current = micRestartMs
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.settings_mic_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Divider()
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.settings_backup_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { exportLauncher.launch("lab_assist_backup.json") },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.settings_export)) }
                    TextButton(
                        onClick = {
                            importLauncher.launch(
                                arrayOf("application/json", "text/plain", "application/octet-stream")
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.settings_import)) }
                    Text(
                        stringResource(R.string.settings_import_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Divider()
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.settings_developer),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettings = false }) {
                    Text(stringResource(R.string.settings_done))
                }
            }
        )
    }
}

/** Switching the language recreates the activity with the new locale. */
@Composable
private fun LanguageChip(label: String, value: String, current: String) {
    val context = LocalContext.current
    FilterChip(
        selected = current == value,
        onClick = {
            if (current != value) {
                SettingsStore.setLanguage(value)
                (context as? Activity)?.recreate()
            }
        },
        label = { Text(label) }
    )
}

@Composable
private fun MicDelayChip(label: String, value: Long, current: Long) {
    FilterChip(
        selected = current == value,
        onClick = { SettingsStore.setMicRestartMs(value) },
        label = { Text(label) }
    )
}

@Composable
private fun SettingRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ProtocolCard(
    p: Protocol,
    onRun: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onRun),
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
                        stringResource(R.string.home_card_subtitle, p.steps.size, p.totalSeconds / 60),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.home_edit_cd)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.home_delete_cd),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            if (p.steps.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    p.steps.take(3).mapIndexed { i, s -> "${i + 1}. ${s.title}" }
                        .joinToString("\n") +
                        if (p.steps.size > 3) "\n" + stringResource(R.string.home_more, p.steps.size - 3) else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
