package com.example.data

import android.util.Log
import com.example.model.AlertLogEntry
import com.example.model.RouteStop
import com.example.model.TelemetryPacket
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

private const val TAG = "AiAssistantRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class DiagnosticReport(
    val riskLevel: String,
    val summary: String,
    val actions: List<String>,
    val energyTip: String
)

data class SmartMatchResult(
    val itemTitle: String,
    val category: String,
    val reason: String,
    val scorePct: Int
)

/**
 * Firebase AI Logic repository — uses App Check attestation (zero API keys).
 * Routes general/diagnostic calls through `gemini-4-hydrogen` (ThinkingLevel.LOW)
 * with automatic transient failover to `gemini-3.5-flash-lite` (ThinkingLevel.MINIMAL).
 */
class AiAssistantRepository {

    private val systemPrompt = content {
        text(
            "You are the PiezoSolar Smart Bus AI Engineering Assistant. " +
                "You monitor an instrumented electric transit bus harvesting energy from roof solar panels " +
                "and floor piezoelectric tiles connected via an Arduino Uno Bluetooth/WebSocket bridge. " +
                "Give concise, accurate, practical transit-operations and IoT hardware engineering answers. " +
                "Always reference the provided live telemetry snapshot when relevant."
        )
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val diagnosticSchema = Schema.obj(
        properties = mapOf(
            "riskLevel" to Schema.enumeration(
                values = listOf("LOW", "MODERATE", "HIGH", "CRITICAL"),
                description = "Overall bus operational risk level"
            ),
            "summary" to Schema.string(description = "Concise 1-2 sentence diagnostic summary"),
            "actions" to Schema.array(
                items = Schema.string(),
                description = "2 to 5 concrete prioritized maintenance or safety actions"
            ),
            "energyTip" to Schema.string(description = "One actionable tip to optimize solar and piezo harvesting")
        )
    )

    private fun diagConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = diagnosticSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryDiagModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            systemInstruction = systemPrompt,
            generationConfig = diagConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackDiagModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = systemPrompt,
            generationConfig = diagConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val matchSchema = Schema.obj(
        properties = mapOf(
            "matches" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "itemTitle" to Schema.string(),
                        "category" to Schema.string(),
                        "reason" to Schema.string(),
                        "scorePct" to Schema.integer()
                    )
                ),
                description = "Top semantic matches ordered highest score first"
            )
        )
    )

    private val fastMatchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = matchSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val fastTranslateModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        fastOnly: Boolean = false,
        block: suspend (GenerativeModel) -> T
    ): Pair<T, String> {
        if (fastOnly) {
            val result = withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
            return result to "gemini-3.5-flash-lite"
        }
        try {
            val result = withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
            return result to "gemini-4-hydrogen"
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        val result = withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
        return result to "gemini-3.5-flash-lite"
    }

    private fun telemetrySnapshotText(packet: TelemetryPacket): String {
        return """
            Live Telemetry Snapshot (${packet.source}):
            - Piezo Floor: ${fmt(packet.piezo.powerW)} W, ${fmt(packet.piezo.voltageV)} V, ${fmt(packet.piezo.currentMa)} mA, ${packet.piezo.pulseCount} pulses, ${fmt(packet.piezo.energyWh)} Wh
            - Roof Solar: ${fmt(packet.solar.powerW)} W, ${fmt(packet.solar.voltageV)} V, ${fmt(packet.solar.currentA)} A, ${packet.solar.efficiencyPct}% eff, ${fmt(packet.solar.energyWh)} Wh
            - Battery BMS: ${packet.battery.socPct}% SoC, ${fmt(packet.battery.voltageV)} V, ${fmt(packet.battery.netPowerW)} W net, ${fmt(packet.battery.tempC)} C, status=${packet.battery.status}
            - GPS/Speed: (${String.format(Locale.US, "%.4f", packet.gps.lat)}, ${String.format(Locale.US, "%.4f", packet.gps.lng)}), ${fmt(packet.gps.speedKmh)} km/h, heading ${packet.gps.headingDeg.toInt()} deg, progress ${packet.gps.routeProgressPct}%
            - Load: ${packet.load.passengers}/${packet.load.maxCapacity} passengers, ${packet.load.weightKg}/${packet.load.maxWeightKg} kg, status=${packet.load.status}
            - Active alerts: ${if (packet.alerts.isEmpty()) "None" else packet.alerts.joinToString("; ")}
        """.trimIndent()
    }

    suspend fun streamChatReply(
        history: List<Pair<String, String>>,
        userMessage: String,
        packet: TelemetryPacket,
        fastMode: Boolean,
        onPartial: (String) -> Unit
    ): Pair<String, String> {
        val chatHistory = history.takeLast(16).map { (role, text) ->
            content(role) { text(text) }
        }
        val contextualPrompt = "${telemetrySnapshotText(packet)}\n\nOperator Question: $userMessage"

        return runWithFallback(
            primary = primaryChatModel,
            fallback = fallbackChatModel,
            fastOnly = fastMode
        ) { model ->
            val chat = model.startChat(history = chatHistory)
            val sb = StringBuilder()
            chat.sendMessageStream(contextualPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onPartial(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun runDiagnostics(
        packet: TelemetryPacket,
        recentAlerts: List<AlertLogEntry>
    ): DiagnosticReport {
        val alertsText = recentAlerts.take(8).joinToString("\n") {
            "- [${it.severity}] ${it.timestamp} ${it.title}: ${it.message}"
        }.ifBlank { "- None" }

        val prompt = """
            Analyze this smart bus telemetry and recent alert log, then return a structured safety & energy diagnostic report.
            ${telemetrySnapshotText(packet)}
            Recent Alerts:
            $alertsText
        """.trimIndent()

        val (jsonStr, _) = runWithFallback(
            primary = primaryDiagModel,
            fallback = fallbackDiagModel
        ) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val obj = JSONObject(jsonStr)
        val arr = obj.optJSONArray("actions")
        val actions = if (arr != null) {
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        } else emptyList()

        return DiagnosticReport(
            riskLevel = obj.optString("riskLevel", "LOW"),
            summary = obj.optString("summary", "Diagnostic complete."),
            actions = actions,
            energyTip = obj.optString("energyTip", "Balance auxiliary loads with solar output.")
        )
    }

    suspend fun translateText(
        sourceText: String,
        targetLanguage: String
    ): String {
        val prompt = "Translate the following smart bus alert or passenger announcement accurately and naturally into $targetLanguage. Return only the translated text.\n\n$sourceText"
        val sb = StringBuilder()
        withTimeout(FALLBACK_TIMEOUT_MS) {
            fastTranslateModel.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
        }
        return sb.toString().trim()
    }

    suspend fun smartMatch(
        query: String,
        alerts: List<AlertLogEntry>,
        stops: List<RouteStop>
    ): List<SmartMatchResult> {
        val corpus = buildString {
            appendLine("ALERTS:")
            alerts.take(25).forEach {
                appendLine("- [${it.severity} / ${it.category}] ${it.title}: ${it.message} (at ${it.timestamp})")
            }
            appendLine("STOPS:")
            stops.forEach {
                appendLine("- [STOP / ${it.code}] ${it.name} at ${it.progressPct}% route")
            }
        }
        val prompt = """
            Rank the most semantically relevant alerts or route stops matching the operator query: "$query"
            Return up to 5 ranked matches with scorePct from 0 to 100 and a short reason.
            Corpus:
            $corpus
        """.trimIndent()

        val sb = StringBuilder()
        withTimeout(FALLBACK_TIMEOUT_MS) {
            fastMatchModel.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
        }
        val obj = JSONObject(sb.toString())
        val arr = obj.optJSONArray("matches") ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val item = arr.getJSONObject(i)
            SmartMatchResult(
                itemTitle = item.optString("itemTitle", "Match"),
                category = item.optString("category", "General"),
                reason = item.optString("reason", ""),
                scorePct = item.optInt("scorePct", 0).coerceIn(0, 100)
            )
        }.sortedByDescending { it.scorePct }
    }

    private fun fmt(v: Double): String = String.format(Locale.US, "%.2f", v)
}
