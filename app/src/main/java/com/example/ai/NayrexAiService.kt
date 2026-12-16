package com.example.ai

import android.util.Log
import com.example.model.GameState
import com.example.model.formatRupiah
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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

private const val TAG = "NayrexAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class NayrexAiService {

    private val systemPrompt = content {
        text(
            """
            Kamu adalah Nayrex AI Assistant, asisten operasional cerdas di dalam game simulasi bisnis ISP "Nayrex Network Simulator" milik Derrex.
            Berikan saran strategis singkat, jelas, dan langsung bisa diterapkan dalam Bahasa Indonesia yang natural dan profesional.
            Analisis saldo, stok router/kabel/konektor, tagihan jatuh tempo, event ekonomi mendatang, kapasitas bandwidth, kepuasan pelanggan, dan jumlah teknisi.
            Jangan gunakan markdown berlebihan. Gunakan poin ringkas maksimal 4 kalimat/baris agar mudah dibaca di monitor komputer game.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun askAdvisor(
        userQuestion: String,
        state: GameState,
        onStreamChunk: (String) -> Unit
    ): Result<String> {
        return try {
            val contextPrompt = buildString {
                appendLine("=== STATUS BISNIS NAYREX NETWORK ===")
                appendLine("Hari ke-${state.day} (${state.timeFormatted}), Cuaca: ${state.weather.label}")
                appendLine("Saldo: ${formatRupiah(state.balance)} | Reputasi: ${state.reputation}/100 | Kantor Level ${state.officeLevel.level}")
                appendLine("Pelanggan aktif: ${state.activeCustomersCount} | Bandwidth terpakai: ${state.usedBandwidthMbps}/${state.bandwidthCapacityMbps} Mbps")
                appendLine("Stok: Router=${state.inventory.routers}, Kabel=${state.inventory.fiberCables}, Konektor=${state.inventory.connectors}, Modem=${state.inventory.modems}")
                appendLine("Pekerjaan menunggu: ${state.jobs.count { it.status.name != "COMPLETED" }} | Karyawan: ${state.employees.size}")
                appendLine("Tier AI Aktif: ${state.aiTier.displayName} | Tagihan belum dibayar: ${state.bills.count { !it.isPaid }}")
                val upcoming = state.events.firstOrNull { it.endDay >= state.day }
                if (upcoming != null) {
                    appendLine("Event pasar: ${upcoming.title} (Hari ${upcoming.startDay}-${upcoming.endDay}: harga ${upcoming.priceDeltaPct}%, permintaan ${upcoming.demandDeltaPct}%)")
                }
                appendLine("Pertanyaan Derrex: $userQuestion")
            }

            val fullText = runWithFallback { model ->
                val acc = StringBuilder()
                model.generateContentStream(contextPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        onStreamChunk(acc.toString())
                    }
                }
                acc.toString()
            }

            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("Model mengembalikan respons kosong."))
            } else {
                Result.success(fullText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI advisor timed out", e)
            Result.failure(Exception("Waktu tunggu Nayrex AI habis. Coba lagi sebentar.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI advisor failed", e)
            Result.failure(e)
        }
    }
}
