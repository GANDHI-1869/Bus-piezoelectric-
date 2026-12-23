package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlertLogEntry
import com.example.model.AlertSeverity
import com.example.model.ConnectionMode
import com.example.ui.components.SeverityBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PiezoCyan
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Dedicated slide-over Alerts History Drawer showing timestamped system warnings,
 * severity filter chips, mute/clear actions, and quick critical alert triggers in Simulation mode.
 */
@Composable
fun AlertsHistoryDrawer(
    visible: Boolean,
    alerts: List<AlertLogEntry>,
    selectedFilter: AlertSeverity?,
    isMuted: Boolean,
    connectionMode: ConnectionMode,
    onSelectFilter: (AlertSeverity?) -> Unit,
    onDismiss: () -> Unit,
    onRemoveAlert: (Long) -> Unit,
    onSaveAlertToCloud: (AlertLogEntry) -> Unit = {},
    onClearAll: () -> Unit,
    onToggleMute: () -> Unit,
    onTriggerOverTemp: () -> Unit,
    onTriggerLowSoc: () -> Unit,
    onTriggerOverload: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Scrim backdrop
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF102218).copy(alpha = 0.35f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onDismiss() }
            )
        }

        // Right slide-over drawer sheet
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
            ),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            val filtered = remember(alerts, selectedFilter) {
                if (selectedFilter == null) alerts else alerts.filter { it.severity == selectedFilter }
            }
            val critCount = alerts.count { it.severity == AlertSeverity.CRITICAL }
            val warnCount = alerts.count { it.severity == AlertSeverity.WARNING }
            val infoCount = alerts.count { it.severity == AlertSeverity.INFO }

            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 420.dp)
                    .testTag("alerts_history_drawer"),
                color = ObsidianBg,
                border = BorderStroke(1.dp, SlateBorder),
                shadowElevation = 20.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    // Drawer Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Alerts & Event Log",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "${alerts.size} recorded • $critCount critical",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (critCount > 0) StatusCritical else TextSecondary
                            )
                        }
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier.testTag("drawer_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Toggle alert sound",
                                tint = if (isMuted) TextMuted else PiezoCyan
                            )
                        }
                        IconButton(
                            onClick = onClearAll,
                            enabled = alerts.isNotEmpty(),
                            modifier = Modifier.testTag("drawer_clear_alerts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear all alerts",
                                tint = if (alerts.isNotEmpty()) StatusWarning else TextMuted
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("drawer_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close alerts drawer",
                                tint = TextSecondary
                            )
                        }
                    }

                    HorizontalDivider(color = SlateBorder)

                    // Severity filter chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SeverityFilterChip(
                            label = "All (${alerts.size})",
                            selected = selectedFilter == null,
                            accent = PiezoCyan,
                            onClick = { onSelectFilter(null) }
                        )
                        SeverityFilterChip(
                            label = "Crit ($critCount)",
                            selected = selectedFilter == AlertSeverity.CRITICAL,
                            accent = StatusCritical,
                            onClick = { onSelectFilter(AlertSeverity.CRITICAL) }
                        )
                        SeverityFilterChip(
                            label = "Warn ($warnCount)",
                            selected = selectedFilter == AlertSeverity.WARNING,
                            accent = StatusWarning,
                            onClick = { onSelectFilter(AlertSeverity.WARNING) }
                        )
                        SeverityFilterChip(
                            label = "Info ($infoCount)",
                            selected = selectedFilter == AlertSeverity.INFO,
                            accent = PiezoCyan,
                            onClick = { onSelectFilter(AlertSeverity.INFO) }
                        )
                    }

                    // Demo Toast Triggers when in Simulation mode
                    if (connectionMode == ConnectionMode.SIMULATION) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SlateSurface)
                                .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "TEST CRITICAL POPUPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onTriggerOverTemp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("test_overtemp_alert"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                    border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.5f))
                                ) {
                                    Icon(Icons.Rounded.DeviceThermostat, contentDescription = null, tint = StatusCritical, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Temp", fontSize = 11.sp, color = TextPrimary, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onTriggerLowSoc,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("test_lowsoc_alert"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.5f))
                                ) {
                                    Icon(Icons.Rounded.BatteryAlert, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("SoC", fontSize = 11.sp, color = TextPrimary, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onTriggerOverload,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("test_overload_alert"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                    border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.5f))
                                ) {
                                    Icon(Icons.Rounded.Group, contentDescription = null, tint = StatusCritical, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Load", fontSize = 11.sp, color = TextPrimary, maxLines = 1)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    // Alerts timeline list
                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsNone,
                                    contentDescription = "No alerts",
                                    tint = TextMuted,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No matching events",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Critical threshold warnings and system logs will appear here with timestamps.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { entry ->
                                AlertLogCard(
                                    entry = entry,
                                    onSaveCloud = { onSaveAlertToCloud(entry) },
                                    onDismiss = { onRemoveAlert(entry.id) }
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
private fun SeverityFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = SlateSurfaceElevated,
            labelColor = TextSecondary,
            selectedContainerColor = accent.copy(alpha = 0.18f),
            selectedLabelColor = accent
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = SlateBorder,
            selectedBorderColor = accent.copy(alpha = 0.65f)
        )
    )
}

@Composable
private fun AlertLogCard(
    entry: AlertLogEntry,
    onSaveCloud: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = when (entry.severity) {
        AlertSeverity.CRITICAL -> StatusCritical
        AlertSeverity.WARNING -> StatusWarning
        AlertSeverity.INFO -> PiezoCyan
    }
    val icon = when (entry.severity) {
        AlertSeverity.CRITICAL -> Icons.Rounded.ErrorOutline
        AlertSeverity.WARNING -> Icons.Rounded.WarningAmber
        AlertSeverity.INFO -> Icons.Rounded.Info
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f))
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = entry.severity.name,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SeverityBadge(severity = entry.severity)
                    Text(
                        text = entry.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = entry.timestamp,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = entry.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Column {
                IconButton(onClick = onSaveCloud) {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = "Save alert to cloud",
                        tint = PiezoCyan,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove alert entry",
                        tint = TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
