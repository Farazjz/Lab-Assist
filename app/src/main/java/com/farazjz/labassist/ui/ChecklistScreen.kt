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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.farazjz.labassist.AppViewModel
import com.farazjz.labassist.R

/**
 * Pre-run materials checklist (v1.4.0 F-3). Checked states are EPHEMERAL by
 * design — they exist for the seconds before a run and are never persisted.
 * Start is always available: the checklist reminds, it never blocks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChecklistScreen(appVm: AppViewModel, protocolId: String) {
    BackHandler { appVm.back() }

    val protocol = appVm.repo.byId(protocolId)
    val materials = protocol?.materials ?: emptyList()
    // Plain remember: the ticks are ephemeral by design — they exist for the
    // seconds before a run and are never persisted anywhere.
    val checked = remember(protocolId) {
        mutableStateListOf(*Array(materials.size) { false })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.checklist_title), fontWeight = FontWeight.Bold)
                },
                navigationIcon = {
                    IconButton(onClick = { appVm.back() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.editor_back_cd)
                        )
                    }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text(
                stringResource(R.string.checklist_subtitle, protocol?.name ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(14.dp))
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(materials) { i, m ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp)),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = checked.getOrElse(i) { false },
                                onCheckedChange = { v ->
                                    if (i < checked.size) checked[i] = v
                                }
                            )
                            Text(
                                m,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val done = checked.count { it }
            Text(
                "$done / ${materials.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { appVm.openRun(protocolId) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.checklist_start)) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { appVm.openRun(protocolId) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.checklist_skip)) }
            Spacer(Modifier.height(12.dp))
        }
    }
}
