package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.core.formatRupiah
import com.example.data.model.AiTransferVerificationResult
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "AiTransferVerifier"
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

class AiTransferVerifier {

    private val verificationSchema = Schema.obj(
        properties = mapOf(
            "validTransferProof" to Schema.boolean(
                description = "true jika gambar benar-benar merupakan bukti transfer bank atau pembayaran QRIS yang jelas dan sah."
            ),
            "amountMatches" to Schema.boolean(
                description = "true jika nominal transfer yang tertera pada bukti sama atau lebih besar dari nominal tagihan."
            ),
            "detectedAmount" to Schema.integer(
                description = "Nominal angka rupiah yang terbaca pada bukti transfer (integer tanpa titik/koma, contoh 59500). 0 jika tidak terbaca."
            ),
            "senderName" to Schema.string(
                description = "Nama pengirim / pemilik rekening asal jika tertera, atau 'Tidak tertera'."
            ),
            "bankOrWallet" to Schema.string(
                description = "Nama bank atau dompet digital asal (misal BCA, BRI, Mandiri, GoPay, DANA, QRIS)."
            ),
            "referenceCode" to Schema.string(
                description = "Nomor referensi transaksi / RRN / ID transaksi jika ada, atau 'N/A'."
            ),
            "confidencePercent" to Schema.integer(
                description = "Tingkat keyakinan pembacaan 0 sampai 100."
            ),
            "summary" to Schema.string(
                description = "Ringkasan singkat hasil verifikasi dalam bahasa Indonesia (maksimal 250 karakter)."
            )
        )
    )

    private val systemPrompt = content {
        text(
            "Anda adalah auditor pembayaran otomatis untuk toko ikan lele online LeleKu Express di Indonesia. " +
                "Tugas Anda membaca gambar bukti transfer bank atau QRIS yang diunggah pembeli secara teliti dan jujur. " +
                "Periksa apakah gambar benar-benar bukti transaksi pembayaran yang berhasil (bukan foto acak/gagal/pending), " +
                "ekstrak nominal Rupiah dengan tepat, nama bank/e-wallet, nama pengirim, nomor referensi, " +
                "dan bandingkan dengan nominal tagihan pesanan yang diberikan."
        )
    }

    private fun verificationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = verificationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = verificationConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = verificationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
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
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun verifyTransferProof(
        context: Context,
        imageUri: Uri,
        expectedAmount: Long,
        expectedMethodLabel: String,
        targetAccountInfo: String
    ): Result<AiTransferVerificationResult> {
        return try {
            val bitmap = decodeScaledBitmap(context, imageUri)
                ?: return Result.failure(IllegalArgumentException("Gagal membaca file gambar bukti transfer."))

            val prompt = content {
                image(bitmap)
                text(
                    "Verifikasi bukti pembayaran ini.\n" +
                        "- Metode yang dipilih pembeli: $expectedMethodLabel\n" +
                        "- Rekening/Merchant tujuan: $targetAccountInfo\n" +
                        "- Total tagihan pesanan: ${formatRupiah(expectedAmount)} (angka bulat: $expectedAmount)\n" +
                        "Pastikan nominal yang terbaca sesuai dengan tagihan ($expectedAmount) dan status transaksi berhasil."
                )
            }

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI tidak mengembalikan hasil pembacaan."))
            }

            val json = JSONObject(jsonString)
            val result = AiTransferVerificationResult(
                validTransferProof = json.optBoolean("validTransferProof", false),
                amountMatches = json.optBoolean("amountMatches", false),
                detectedAmount = json.optLong("detectedAmount", 0L).coerceAtLeast(0L),
                senderName = json.optString("senderName", "Tidak tertera").take(80),
                bankOrWallet = json.optString("bankOrWallet", expectedMethodLabel).take(60),
                referenceCode = json.optString("referenceCode", "N/A").take(80),
                confidencePercent = json.optInt("confidencePercent", 0).coerceIn(0, 100),
                summary = json.optString("summary", "Verifikasi selesai.").take(400)
            )
            Result.success(result)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI verification timed out", e)
            Result.failure(IllegalStateException("Verifikasi AI melebihi batas waktu. Coba unggah ulang gambar yang lebih jelas."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI verification failed", e)
            Result.failure(e)
        }
    }

    private suspend fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val resolver = context.applicationContext.contentResolver
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val maxDim = max(boundsOptions.outWidth, boundsOptions.outHeight)
        val sampleSize = if (maxDim > 1280) (maxDim / 1280f).roundToInt().coerceAtLeast(1) else 1

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }
}
