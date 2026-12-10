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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.farazjz.labassist.AppViewModel
import com.farazjz.labassist.data.LabStep
import com.farazjz.labassist.data.Protocol
import java.util.UUID

private data class StepDraft(
    val id: String,
    val title: String,
    val detail: String,
    val minutes: String,
    val seconds: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(appVm: AppViewModel, protocolId: String?) {
    val existing = protocolId?.let { appVm.repo.byId(it) }

    val initialName = existing?.name ?: ""
    val initialSteps = existing?.steps?.map {
        StepDraft(it.id, it.title, it.detail, (it.seconds / 60).toString(), (it.seconds % 60).toString())
    } ?: listOf(StepDraft(UUID.randomUUID().toString(), "", "", "5", "0"))

    var name by rememberSaveable { mutableStateOf(initialName) }
    var steps by remember { mutableStateOf(initialSteps) }
    var dirty by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }

    fun markDirty() {
        dirty = true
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
        steps = steps + StepDraft(UUID.randomUUID().toString(), "", "", "5", "0")
        markDirty()
    }

    val canSave = name.isNotBlank() && steps.isNotEmpty()

    fun save() {
        if (!canSave) return
        val built = Protocol(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = name.trim(),
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            steps = steps.mapIndexed { i, d ->
                val secs = ((d.minutes.toIntOrNull() ?: 0) * 60 + (d.seconds.toIntOrNull() ?: 0))
                    .coerceIn(1, 86399)
                LabStep(
                    id = d.id,
                    title = d.title.trim().ifBlank { "Step ${i + 1}" },
                    detail = d.detail.trim(),
                    seconds = secs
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
                title = { Text(if (existing == null) "New protocol" else "Edit protocol") },
                navigationIcon = {
                    IconButton(onClick = { if (dirty) confirmDiscard = true else appVm.openHome() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { save() }, enabled = canSave) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; markDirty() },
                label = { Text("Protocol name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Text(
                "Steps — each step gets its own countdown timer",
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
                Text("Add step")
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard changes?") },
            text = { Text("Your edits to this protocol have not been saved.") },
            confirmButton = {
                Button(onClick = {
                    confirmDiscard = false
                    appVm.openHome()
                }) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") }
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
                    "Step ${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onMoveUp, enabled = index > 0) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move up")
                }
                IconButton(onClick = onMoveDown, enabled = index < total - 1) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move down")
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove step")
                }
            }
            OutlinedTextField(
                value = draft.title,
                onValueChange = { onChange(draft.copy(title = it)) },
                label = { Text("Step name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft.minutes,
                    onValueChange = { v -> onChange(draft.copy(minutes = v.filter { ch -> ch.isDigit() }.take(4))) },
                    label = { Text("Min") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(110.dp)
                )
                OutlinedTextField(
                    value = draft.seconds,
                    onValueChange = { v -> onChange(draft.copy(seconds = v.filter { ch -> ch.isDigit() }.take(2))) },
                    label = { Text("Sec") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(110.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = draft.detail,
                onValueChange = { onChange(draft.copy(detail = it)) },
                label = { Text("Spoken instructions (read aloud)") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
