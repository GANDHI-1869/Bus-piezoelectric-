package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiInsightDoc
import com.example.data.ChatMessageDoc
import com.example.data.DiagnosticReport
import com.example.data.SmartMatchResult
import com.example.model.TelemetryUiState
import com.example.ui.AiTaskState
import com.example.ui.CloudAiViewModel
import com.example.ui.CloudUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.BatteryEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PiezoCyan
import com.example.ui.theme.RouteIndigo
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class AiSubTab(val label: String, val icon: ImageVector) {
    CHAT("Chat", Icons.Rounded.AutoAwesome),
    DIAGNOSE("Diagnose", Icons.Rounded.Psychology),
    TRANSLATE("Translate", Icons.Rounded.Translate),
    MATCH("Match", Icons.Rounded.Hub)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantSheet(
    telemetryState: TelemetryUiState,
    cloudAiVm: CloudAiViewModel,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableStateOf(AiSubTab.CHAT) }

    val chatState by cloudAiVm.chatMessagesState.collectAsStateWithLifecycle()
    val streamingReply by cloudAiVm.streamingReply.collectAsStateWithLifecycle()
    val isStreaming by cloudAiVm.isChatStreaming.collectAsStateWithLifecycle()
    val chatError by cloudAiVm.chatError.collectAsStateWithLifecycle()
    val fastMode by cloudAiVm.fastMode.collectAsStateWithLifecycle()
    val diagnosticState by cloudAiVm.diagnosticState.collectAsStateWithLifecycle()
    val insightsState by cloudAiVm.aiInsightsState.collectAsStateWithLifecycle()
    val translationState by cloudAiVm.translationState.collectAsStateWithLifecycle()
    val smartMatchState by cloudAiVm.smartMatchState.collectAsStateWithLifecycle()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianBg,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PiezoCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "Gemini AI", tint = PiezoCyan)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Gemini Bus Copilot", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text(
                        text = if (fastMode) "Fast Mode • gemini-3.5-flash-lite" else "Balanced • gemini-4-hydrogen",
                        style = MaterialTheme.typography.labelSmall,
                        color = PiezoCyan
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (fastMode) SolarAmber.copy(alpha = 0.2f) else SlateSurfaceElevated,
                    border = BorderStroke(1.dp, if (fastMode) SolarAmber else SlateBorder),
                    modifier = Modifier
                        .testTag("ai_fast_mode_toggle")
                        .clickable { cloudAiVm.toggleFastMode() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = "Fast mode",
                            tint = if (fastMode) SolarAmber else TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "FAST",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (fastMode) SolarAmber else TextSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close AI Copilot", tint = TextSecondary)
                }
            }

            // Sub-tab selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AiSubTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ai_tab_${tab.name.lowercase()}")
                            .clickable { activeTab = tab },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) PiezoCyan.copy(alpha = 0.18f) else SlateSurface,
                        border = BorderStroke(1.dp, if (selected) PiezoCyan else SlateBorder)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Icon(
                                tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) PiezoCyan else TextMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                tab.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) PiezoCyan else TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = SlateBorder)

            when (activeTab) {
                AiSubTab.CHAT -> AiChatTab(
                    chatState = chatState,
                    streamingReply = streamingReply,
                    isStreaming = isStreaming,
                    chatError = chatError,
                    onSend = { msg -> cloudAiVm.sendChatMessage(msg, telemetryState.packet) }
                )
                AiSubTab.DIAGNOSE -> AiDiagnoseTab(
                    diagnosticState = diagnosticState,
                    insightsState = insightsState,
                    onRun = { cloudAiVm.runDiagnostics(telemetryState.packet, telemetryState.alertLog) }
                )
                AiSubTab.TRANSLATE -> AiTranslateTab(
                    defaultText = telemetryState.alertLog.firstOrNull()?.let { "${it.title}: ${it.message}" }
                        ?: "Attention passengers: please step away from the doors.",
                    translationState = translationState,
                    onTranslate = cloudAiVm::translateAlert
                )
                AiSubTab.MATCH -> AiSmartMatchTab(
                    matchState = smartMatchState,
                    onSearch = { q -> cloudAiVm.runSmartMatch(q, telemetryState.alertLog, telemetryState.routeStops) }
                )
            }
        }
    }
}

@Composable
private fun AiChatTab(
    chatState: CloudUiState<List<ChatMessageDoc>>,
    streamingReply: String,
    isStreaming: Boolean,
    chatError: String?,
    onSend: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val messages = (chatState as? CloudUiState.Success)?.data ?: emptyList()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingReply.length) {
        val total = messages.size + (if (streamingReply.isNotEmpty()) 1 else 0)
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Quick telemetry prompt chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Analyze live battery health",
                "Why is piezo output low?",
                "Check passenger safety status",
                "Solar vs piezo ratio summary"
            ).forEach { prompt ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SlateSurfaceElevated,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.clickable { onSend(prompt) }
                ) {
                    Text(
                        prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = PiezoCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && !isStreaming) {
                item {
                    TelemetryCard {
                        Text(
                            "Ask anything about Bus #04's live telemetry, battery thermal health, solar/piezo harvesting, or Arduino Uno wiring. Every message is synced to your account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
            items(messages, key = { it.id.ifBlank { "${it.role}_${it.text.hashCode()}" } }) { msg ->
                ChatBubble(isUser = msg.role == "user", text = msg.text, modelName = msg.modelName)
            }
            if (isStreaming) {
                item {
                    ChatBubble(
                        isUser = false,
                        text = streamingReply.ifBlank { "Analyzing live telemetry..." },
                        modelName = "streaming"
                    )
                }
            }
            if (chatError != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusCritical.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(chatError, style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask Gemini about Bus #04...") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_chat_input"),
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PiezoCyan,
                    unfocusedBorderColor = SlateBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
            Button(
                onClick = {
                    val toSend = input.trim()
                    if (toSend.isNotEmpty()) {
                        onSend(toSend)
                        input = ""
                    }
                },
                enabled = !isStreaming && input.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PiezoCyan, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("ai_chat_send_button"),
                contentPadding = PaddingValues(0.dp)
            ) {
                if (isStreaming) {
                    CircularProgressIndicator(Modifier.size(20.dp), Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(isUser: Boolean, text: String, modelName: String?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.86f),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = if (isUser) PiezoCyan.copy(alpha = 0.16f) else SlateSurface,
            border = BorderStroke(1.dp, if (isUser) PiezoCyan.copy(alpha = 0.5f) else SlateBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = if (isUser) "OPERATOR" else (modelName?.uppercase() ?: "GEMINI"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) PiezoCyan else SolarAmber
                )
                Spacer(Modifier.height(4.dp))
                Text(text = text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            }
        }
    }
}

@Composable
private fun AiDiagnoseTab(
    diagnosticState: AiTaskState<DiagnosticReport>,
    insightsState: CloudUiState<List<AiInsightDoc>>,
    onRun: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = onRun,
                enabled = diagnosticState !is AiTaskState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = PiezoCyan, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("run_ai_diagnostics_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (diagnosticState is AiTaskState.Loading) {
                    CircularProgressIndicator(Modifier.size(20.dp), Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Running Gemini Analysis...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Rounded.Psychology, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Run Structured Diagnostics", fontWeight = FontWeight.Bold)
                }
            }
        }

        when (diagnosticState) {
            is AiTaskState.Error -> item {
                TelemetryCard(borderColor = StatusCritical.copy(alpha = 0.6f)) {
                    Text(diagnosticState.message, color = StatusCritical, style = MaterialTheme.typography.bodySmall)
                }
            }
            is AiTaskState.Success -> item {
                val r = diagnosticState.data
                val riskColor = when (r.riskLevel) {
                    "CRITICAL" -> StatusCritical
                    "HIGH", "MODERATE" -> StatusWarning
                    else -> BatteryEmerald
                }
                TelemetryCard(borderColor = riskColor.copy(alpha = 0.5f)) {
                    Text("RISK LEVEL: ${r.riskLevel}", style = MaterialTheme.typography.labelSmall, color = riskColor)
                    Spacer(Modifier.height(6.dp))
                    Text(r.summary, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Spacer(Modifier.height(10.dp))
                    r.actions.forEach { action ->
                        Text("• $action", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.height(3.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Energy Tip: ${r.energyTip}", style = MaterialTheme.typography.bodySmall, color = SolarAmber)
                }
            }
            else -> Unit
        }

        item { SectionHeader("Saved Cloud Reports", BatteryEmerald) }
        val saved = (insightsState as? CloudUiState.Success)?.data ?: emptyList()
        if (saved.isEmpty()) {
            item {
                Text("Run diagnostics to archive structured reports in Cloud Firestore.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
        } else {
            items(saved, key = { it.id.ifBlank { it.summary.hashCode().toString() } }) { ins ->
                TelemetryCard {
                    Text("RISK: ${ins.riskLevel}", style = MaterialTheme.typography.labelSmall, color = PiezoCyan)
                    Spacer(Modifier.height(4.dp))
                    Text(ins.summary, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(ins.energyTip, style = MaterialTheme.typography.labelSmall, color = SolarAmber)
                }
            }
        }
    }
}

@Composable
private fun AiTranslateTab(
    defaultText: String,
    translationState: AiTaskState<String>,
    onTranslate: (String, String) -> Unit
) {
    val languages = listOf("Tamil", "Hindi", "Spanish", "French", "Arabic", "Japanese")
    var sourceText by remember(defaultText) { mutableStateOf(defaultText) }
    var targetLang by remember { mutableStateOf(languages.first()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = sourceText,
                onValueChange = { sourceText = it },
                label = { Text("Alert or Passenger Announcement") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("ai_translate_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PiezoCyan,
                    unfocusedBorderColor = SlateBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
        }
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                languages.forEach { lang ->
                    val selected = lang == targetLang
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) PiezoCyan.copy(alpha = 0.2f) else SlateSurface,
                        border = BorderStroke(1.dp, if (selected) PiezoCyan else SlateBorder),
                        modifier = Modifier.height(48.dp).clickable { targetLang = lang }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(lang, color = if (selected) PiezoCyan else TextSecondary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        item {
            Button(
                onClick = { onTranslate(sourceText, targetLang) },
                enabled = translationState !is AiTaskState.Loading && sourceText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PiezoCyan, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("ai_translate_button")
            ) {
                Text("Translate to $targetLang", fontWeight = FontWeight.Bold)
            }
        }
        when (translationState) {
            is AiTaskState.Loading -> item { CircularProgressIndicator(color = PiezoCyan) }
            is AiTaskState.Error -> item {
                TelemetryCard(borderColor = StatusCritical.copy(alpha = 0.5f)) {
                    Text(translationState.message, color = StatusCritical, style = MaterialTheme.typography.bodySmall)
                }
            }
            is AiTaskState.Success -> item {
                TelemetryCard(borderColor = BatteryEmerald.copy(alpha = 0.5f)) {
                    Text(targetLang.uppercase(), style = MaterialTheme.typography.labelSmall, color = BatteryEmerald)
                    Spacer(Modifier.height(6.dp))
                    Text(translationState.data, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun AiSmartMatchTab(
    matchState: AiTaskState<List<SmartMatchResult>>,
    onSearch: (String) -> Unit
) {
    var query by remember { mutableStateOf("overheating or battery safety warning") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Semantic search across alerts & stops") },
                modifier = Modifier.fillMaxWidth().testTag("ai_match_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RouteIndigo,
                    unfocusedBorderColor = SlateBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
        }
        item {
            Button(
                onClick = { onSearch(query) },
                enabled = matchState !is AiTaskState.Loading && query.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = RouteIndigo, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("ai_match_button")
            ) {
                Icon(Icons.Rounded.Hub, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Rank Semantic Matches", fontWeight = FontWeight.Bold)
            }
        }
        when (matchState) {
            is AiTaskState.Loading -> item { CircularProgressIndicator(color = RouteIndigo) }
            is AiTaskState.Error -> item {
                TelemetryCard(borderColor = StatusCritical.copy(alpha = 0.5f)) {
                    Text(matchState.message, color = StatusCritical, style = MaterialTheme.typography.bodySmall)
                }
            }
            is AiTaskState.Success -> {
                items(matchState.data) { item ->
                    TelemetryCard(borderColor = RouteIndigo.copy(alpha = 0.35f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = RouteIndigo)
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${item.scorePct}% MATCH",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = BatteryEmerald
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(item.itemTitle, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text(item.reason, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
            else -> Unit
        }
    }
}
