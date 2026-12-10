package com.example.feature.session

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.context_engine.CompiledContext
import com.example.core.i18n.ChronicleStrings
import com.example.core.model.SessionSnapshot
import com.example.design.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ContextInspectorDialog(
    compiled: CompiledContext,
    strings: ChronicleStrings,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChronicleColors.ObsidianElevated,
        titleContentColor = ChronicleColors.SoftWhite,
        title = {
            Column {
                Text(strings.contextInspector, style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "${compiled.totalEstimatedTokens} / ${compiled.configuredContextLimit} tok (окно модели: ${compiled.modelContextWindow / 1000}K)",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChronicleColors.DustyRose
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (compiled.warnings.isNotEmpty()) {
                    item {
                        ChronicleSurfaceCard(
                            containerColor = ChronicleColors.DarkPlum,
                            borderColor = ChronicleColors.RumorEventAccent
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = ChronicleColors.RumorEventAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Предупреждения согласованности",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ChronicleColors.RumorEventAccent
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                compiled.warnings.forEach { w ->
                                    Text("• ${w.title}: ${w.detail}", style = MaterialTheme.typography.bodySmall, color = ChronicleColors.SoftWhite)
                                }
                            }
                        }
                    }
                }

                items(compiled.layers) { layer ->
                    ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(layer.title, style = MaterialTheme.typography.labelLarge, color = ChronicleColors.DustyRose)
                                Text("~${layer.tokens} tok", style = MaterialTheme.typography.labelSmall, color = ChronicleColors.TextMuted)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = layer.content.take(500) + if (layer.content.length > 500) "..." else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChronicleColors.TextSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = ChronicleColors.DustyRose)
            }
        }
    )
}

@Composable
fun SnapshotsDialog(
    snapshots: List<SessionSnapshot>,
    currentBranchName: String,
    strings: ChronicleStrings,
    onCreateSnapshot: (name: String, desc: String) -> Unit,
    onBranchFromSnapshot: (String) -> Unit,
    onDeleteSnapshot: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var snapName by remember { mutableStateOf("") }
    var snapDesc by remember { mutableStateOf("") }
    val formatter = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChronicleColors.ObsidianElevated,
        titleContentColor = ChronicleColors.SoftWhite,
        title = {
            Column {
                Text(strings.snapshotsTitle, style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Текущая ветка: $currentBranchName",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChronicleColors.DustyRose
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ChronicleTextField(
                    value = snapName,
                    onValueChange = { snapName = it },
                    label = "Новый снимок состояния",
                    placeholder = "Например: Перед входом в замок",
                    singleLine = true,
                    modifier = Modifier.testTag("snapshot_name_input")
                )
                Spacer(modifier = Modifier.height(6.dp))
                ChronicleTextField(
                    value = snapDesc,
                    onValueChange = { snapDesc = it },
                    label = "",
                    placeholder = "Заметка к снимку (необязательно)",
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                ChroniclePrimaryButton(
                    text = strings.createSnapshot,
                    onClick = {
                        onCreateSnapshot(snapName, snapDesc)
                        snapName = ""
                        snapDesc = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_snapshot_button")
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChronicleDivider()
                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (snapshots.isEmpty()) {
                        item {
                            Text(
                                text = "Снимков пока нет. Снимок сохраняет сообщения, персонажа, память, мир, события и статы для безопасного ветвления.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChronicleColors.TextMuted
                            )
                        }
                    } else {
                        items(snapshots, key = { it.id }) { snap ->
                            ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(snap.name, style = MaterialTheme.typography.titleMedium, color = ChronicleColors.SoftWhite, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { onDeleteSnapshot(snap.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Outlined.DeleteOutline, "Удалить", tint = ChronicleColors.DangerRose, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(
                                        text = "${snap.messageCount} сообщ. • ${snap.worldTime} • ${formatter.format(Date(snap.createdAt))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChronicleColors.TextMuted
                                    )
                                    if (snap.description.isNotBlank()) {
                                        Text(snap.description, style = MaterialTheme.typography.bodySmall, color = ChronicleColors.TextSecondary)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    ChronicleSecondaryButton(
                                        text = strings.branchFromSnapshot,
                                        onClick = { onBranchFromSnapshot(snap.id) },
                                        icon = Icons.Outlined.AccountTree,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = ChronicleColors.SoftWhite)
            }
        }
    )
}
