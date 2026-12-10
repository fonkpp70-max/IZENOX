package com.example.feature.world

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.i18n.ChronicleStrings
import com.example.database.ArchiveSessionItem
import com.example.design.*

@Composable
fun WorldsHubScreen(
    sessions: List<ArchiveSessionItem>,
    selectedSessionId: String?,
    onSelectSession: (String) -> Unit,
    onOpenSession: (String) -> Unit,
    onCreateSession: () -> Unit,
    worldPanelViewModel: WorldPanelViewModel,
    strings: ChronicleStrings,
    modifier: Modifier = Modifier
) {
    val activeSession = remember(sessions, selectedSessionId) {
        sessions.firstOrNull { it.session.id == selectedSessionId } ?: sessions.firstOrNull()
    }

    LaunchedEffect(activeSession?.session?.id) {
        activeSession?.session?.id?.let { worldPanelViewModel.setSessionId(it) }
    }

    ChronicleLiquidBackdrop(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
                .align(Alignment.TopCenter)
        ) {
            if (sessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ChronicleSurfaceCard(modifier = Modifier.fillMaxWidth(), withAmbientGlow = true) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_izenox_world),
                                contentDescription = "IZENOX world art",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(0.75f)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Transparent,
                                                ChronicleColors.DarkPlum.copy(alpha = 0.4f),
                                                ChronicleColors.Obsidian.copy(alpha = 0.92f)
                                            )
                                        )
                                    )
                            )
                        }
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Public,
                                contentDescription = null,
                                tint = ChronicleColors.DustyRose,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Миры историй пока пусты",
                                style = MaterialTheme.typography.headlineLarge,
                                color = ChronicleColors.SoftWhite
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Создайте историю, чтобы наблюдать за развитием её событий, локаций, NPC и долговременной памяти.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChronicleColors.TextSecondary
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            ChroniclePrimaryButton(
                                text = strings.createFirstStory,
                                onClick = onCreateSession
                            )
                        }
                    }
                }
            } else {
                // World selector strip + jump to Session
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sessions, key = { it.session.id }) { item ->
                            ChronicleChip(
                                label = item.session.worldName,
                                selected = item.session.id == activeSession?.session?.id,
                                onClick = { onSelectSession(item.session.id) }
                            )
                        }
                    }
                    if (activeSession != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        ChronicleSecondaryButton(
                            text = "В чат",
                            onClick = { onOpenSession(activeSession.session.id) },
                            icon = Icons.Outlined.PlayArrow
                        )
                    }
                }

                WorldPanelContent(
                    viewModel = worldPanelViewModel,
                    strings = strings,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
