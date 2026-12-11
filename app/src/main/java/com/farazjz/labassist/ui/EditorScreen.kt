package com.farazjz.labassist.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.farazjz.labassist.AppViewModel
import com.farazjz.labassist.R
import com.farazjz.labassist.data.LabStep
import com.farazjz.labassist.data.Protocol
import java.util.UUID
import kotlin.math.roundToInt

/** Unit the user chose for a step duration. */
private enum class DurationUnit { MIN, SEC }

private data class StepDraft(
    val id: String,
    val title: String,
    val detail: String,
    val value: String,
    val unit: DurationUnit
)

/** Digits with at most one decimal point and two fraction digits. */
private fun sanitizeDuration(v: String): String {
    val cleaned = v.filter { it.isDigit() || it == '.' }
    val dot = cleaned.indexOf('.')
    if (dot == -1) return cleaned.take(6)
    return cleaned.substring(0, dot + 1) +
        cleaned.substring(dot + 1).filter { it.isDigit() }.take(2)
}

private fun draftSeconds(d: StepDraft): Int = when (d.unit) {
    DurationUnit.MIN -> ((d.value.toDoubleOrNull() ?: 0.0) * 60).roundToInt()
    DurationUnit.SEC -> (d.value.toDoubleOrNull() ?: 0.0).roundToInt()
}.coerceIn(1, 86_399)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(appVm: AppViewModel, protocolId: String?) {
    val existing = protocolId?.let { appVm.repo.byId(it) }

    val initialName = existing?.name ?: ""
    val initialMaterials = existing?.materials ?: emptyList()
    val initialSteps = existing?.steps?.map {
        // Existing protocols were stored as min+sec; show whole minutes as
        // minutes, anything else as seconds.
        if (it.seconds % 60 == 0) {
            StepDraft(it.id, it.title, it.detail, (it.seconds / 60).toString(), DurationUnit.MIN)
        } else {
            StepDraft(it.id, it.title, it.detail, it.seconds.toString(), DurationUnit.SEC)
        }
    } ?: listOf(StepDraft(UUID.randomUUID().toString(), "", "", "5", DurationUnit.MIN))

    var name by rememberSaveable { mutableStateOf(initialName) }
    var materials by remember { mutableStateOf(initialMaterials) }
    var steps by remember { mutableStateOf(initialSteps) }
    var dirty by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }

    fun markDirty() {
        dirty = true
    }

    fun updateMaterial(i: Int, text: String) {
        materials = materials.toMutableList().also { it[i] = text }
        markDirty()
    }

    fun addMaterial() {
        materials = materials + ""
        markDirty()
    }

    fun removeMaterial(i: Int) {
        materials = materials.filterIndexed { idx, _ -> idx != i }
        markDirty()
    }

    fun update(i: Int, d: StepDraft) {
        steps = steps.toMutableList().also { it[i] = d }
        markDirty()
    }

    fun move(i: Int, dir: Int) {
        val j = i + dir
        if (j < 0 || j >= steps.size) return
        steps = steps.toMutableList().also {
            val tmp = it[i]
            it[i] = it[j]
            it[j] = tmp
        }
        markDirty()
    }

    fun remove(i: Int) {
        steps = steps.filterIndexed { idx, _ -> idx != i }
        markDirty()
    }

    fun add() {
        steps = steps + StepDraft(UUID.randomUUID().toString(), "", "", "5", DurationUnit.MIN)
        markDirty()
    }

    val canSave = name.isNotBlank() && steps.isNotEmpty()

    fun save() {
        if (!canSave) return
        val built = Protocol(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = name.trim(),
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            materials = materials.map { it.trim() }.filter { it.isNotEmpty() },
            steps = steps.mapIndexed { i, d ->
                LabStep(
                    id = d.id,
                    title = d.title.trim().ifBlank { "Step ${i + 1}" },
                    detail = d.detail.trim(),
                    seconds = draftSeconds(d)
                )
            }
        )
        appVm.repo.save(built)
        appVm.openHome()
    }

    BackHandler(enabled = dirty) { confirmDiscard = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (existing == null) stringResource(R.string.editor_new_title)
                        else stringResource(R.string.editor_edit_title)
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (dirty) confirmDiscard = true else appVm.back()
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.editor_back_cd)
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { save() }, enabled = canSave) {
                        Text(stringResource(R.string.editor_save), fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; markDirty() },
                label = { Text(stringResource(R.string.editor_name_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Text(
                stringResource(R.string.editor_materials_heading),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            Column(Modifier.padding(horizontal = 16.dp)) {
                materials.forEachIndexed { i, m ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        OutlinedTextField(
                            value = m,
                            onValueChange = { updateMaterial(i, it) },
                            placeholder = { Text(stringResource(R.string.editor_material_hint)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { removeMaterial(i) }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.editor_remove_cd),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                OutlinedButton(onClick = { addMaterial() }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.padding(start = 4.dp))
                    Text(stringResource(R.string.editor_add_material))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.editor_steps_heading),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(steps) { i, d ->
                    StepEditorCard(
                        index = i,
                        total = steps.size,
                        draft = d,
                        onChange = { update(i, it) },
                        onMoveUp = { move(i, -1) },
                        onMoveDown = { move(i, 1) },
                        onRemove = { remove(i) }
                    )
                }
            }
            Button(
                onClick = { add() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(stringResource(R.string.editor_add_step))
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.editor_discard_text)) },
            confirmButton = {
                Button(onClick = {
                    confirmDiscard = false
                    appVm.back()
                }) { Text(stringResource(R.string.editor_discard)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text(stringResource(R.string.editor_keep_editing))
                }
            }
        )
    }
}

@Composable
private fun StepEditorCard(
    index: Int,
    total: Int,
    draft: StepDraft,
    onChange: (StepDraft) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.editor_step_label, index + 1),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onMoveUp, enabled = index > 0) {
                    Icon(
                        Icons.Filled.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.editor_move_up_cd)
                    )
                }
                IconButton(onClick = onMoveDown, enabled = index < total - 1) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.editor_move_down_cd)
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.editor_remove_cd)
                    )
                }
            }
            OutlinedTextField(
                value = draft.title,
                onValueChange = { onChange(draft.copy(title = it)) },
                label = { Text(stringResource(R.string.editor_step_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft.value,
                    onValueChange = { v -> onChange(draft.copy(value = sanitizeDuration(v))) },
                    label = { Text(stringResource(R.string.editor_duration)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = draft.unit == DurationUnit.MIN,
                    onClick = { onChange(draft.copy(unit = DurationUnit.MIN)) },
                    label = { Text(stringResource(R.string.editor_min)) }
                )
                FilterChip(
                    selected = draft.unit == DurationUnit.SEC,
                    onClick = { onChange(draft.copy(unit = DurationUnit.SEC)) },
                    label = { Text(stringResource(R.string.editor_sec)) }
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.editor_equals_seconds, draftSeconds(draft)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = draft.detail,
                onValueChange = { onChange(draft.copy(detail = it)) },
                label = { Text(stringResource(R.string.editor_spoken_label)) },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
