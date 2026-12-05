package com.xiaomi.moneymanager.ai

import android.util.Log
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.domain.AiCoreAvailability
import com.xiaomi.moneymanager.domain.Creditor
import com.xiaomi.moneymanager.domain.PaymentAppTarget
import com.xiaomi.moneymanager.domain.QuickChatDraft
import com.xiaomi.moneymanager.domain.QuickChatParseOutcome
import com.xiaomi.moneymanager.domain.QuickChatParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.time.LocalDate

sealed interface AiCoreDownloadEvent {
    data class Progress(val bytesDownloaded: Long?) : AiCoreDownloadEvent
    data object Completed : AiCoreDownloadEvent
    data class Failed(val reason: String) : AiCoreDownloadEvent
}

/**
 * Safe wrapper around Android AICore (ML Kit GenAI Prompt / Gemini Nano).
 * Guards against unsupported ROMs, unprovisioned AICore models, and timeouts.
 */
class AiCoreQuickChatService {

    companion object {
        private const val TAG = "QuickChatAI"
        private const val STATUS_TIMEOUT_MS = 5_000L
        private const val INFERENCE_TIMEOUT_MS = 25_000L
    }

    @Volatile
    private var model: GenerativeModel? = null

    private fun getOrCreateModel(): GenerativeModel? {
        model?.let { return it }
        return runCatching {
            Generation.getClient().also { model = it }
        }.getOrNull()
    }

    suspend fun checkAvailability(): AiCoreAvailability = withContext(Dispatchers.IO) {
        val client = getOrCreateModel() ?: return@withContext AiCoreAvailability.UNAVAILABLE
        runCatching {
            withTimeout(STATUS_TIMEOUT_MS) {
                when (client.checkStatus()) {
                    FeatureStatus.AVAILABLE -> AiCoreAvailability.AVAILABLE
                    FeatureStatus.DOWNLOADABLE -> AiCoreAvailability.DOWNLOADABLE
                    FeatureStatus.DOWNLOADING -> AiCoreAvailability.DOWNLOADING
                    else -> AiCoreAvailability.UNAVAILABLE
                }
            }
        }.getOrDefault(AiCoreAvailability.UNAVAILABLE)
    }

    suspend fun warmup() = withContext(Dispatchers.IO) {
        val client = getOrCreateModel() ?: return@withContext
        runCatching {
            withTimeout(10_000L) {
                if (client.checkStatus() == FeatureStatus.AVAILABLE) {
                    client.warmup()
                    Log.d(TAG, "Gemini Nano warmed up")
                }
            }
        }
    }

    fun downloadModel(): Flow<AiCoreDownloadEvent> = flow {
        val client = getOrCreateModel()
        if (client == null) {
            emit(AiCoreDownloadEvent.Failed("AICore service is not available on this device"))
            return@flow
        }
        client.download().collect { status ->
            when (status) {
                is DownloadStatus.DownloadStarted -> emit(AiCoreDownloadEvent.Progress(0L))
                is DownloadStatus.DownloadProgress -> emit(AiCoreDownloadEvent.Progress(status.totalBytesDownloaded))
                is DownloadStatus.DownloadCompleted -> emit(AiCoreDownloadEvent.Completed)
                is DownloadStatus.DownloadFailed -> emit(
                    AiCoreDownloadEvent.Failed(status.e.message ?: "Download failed (code ${status.e.errorCode})")
                )
            }
        }
    }.catch { throwable ->
        emit(AiCoreDownloadEvent.Failed(throwable.message ?: "AICore download failed"))
    }.flowOn(Dispatchers.IO)

    suspend fun extractStructured(
        userMessage: String,
        pendingDraft: QuickChatDraft?,
        today: LocalDate,
        currency: CurrencyConfig,
        categories: List<ExpenseCategory>,
        creditors: List<Creditor>,
        installedPaymentApps: List<PaymentAppTarget> = emptyList()
    ): QuickChatParseOutcome? = withContext(Dispatchers.IO) {
        val client = getOrCreateModel() ?: return@withContext null
        val prompt = QuickChatParser.buildAiCorePrompt(
            userMessage = userMessage,
            pendingDraft = pendingDraft,
            today = today,
            currency = currency,
            categories = categories,
            creditors = creditors,
            installedPaymentApps = installedPaymentApps
        )
        val startedAt = System.currentTimeMillis()
        runCatching {
            withTimeout(INFERENCE_TIMEOUT_MS) {
                val status = client.checkStatus()
                if (status != FeatureStatus.AVAILABLE) {
                    Log.d(TAG, "AICore skipped, status=$status")
                    return@withTimeout null
                }
                val request = generateContentRequest(TextPart(prompt)) {
                    temperature = 0.0f
                    topK = 1
                    candidateCount = 1
                    maxOutputTokens = 256
                }
                val response = client.generateContent(request)
                val rawText = response.candidates.firstOrNull()?.text.orEmpty()
                val outcome = QuickChatParser.parseAiJsonResponse(
                    rawText = rawText,
                    today = today,
                    categories = categories,
                    installedPaymentApps = installedPaymentApps
                )
                val elapsed = System.currentTimeMillis() - startedAt
                Log.d(
                    TAG,
                    "AICore parsed in ${elapsed}ms -> kind=${outcome?.draft?.kind}, cat=${outcome?.draft?.categoryId}, payApp=${outcome?.draft?.paymentAppId}, payAction=${outcome?.draft?.shouldOpenPaymentApp}, wallet=${outcome?.draft?.walletId}"
                )
                outcome
            }
        }.onFailure { err ->
            Log.w(TAG, "AICore inference failed after ${System.currentTimeMillis() - startedAt}ms: ${err.message}")
        }.getOrNull()
    }

    fun close() {
        runCatching {
            model?.close()
            model = null
        }
    }
}
