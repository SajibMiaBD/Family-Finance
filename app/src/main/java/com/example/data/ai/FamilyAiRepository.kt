package com.example.data.ai

import android.util.Log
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
import java.util.Calendar
import java.util.TimeZone

private const val TAG = "FamilyAiRepository"
private const val PRIMARY_TIMEOUT_MS = 12_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class ParsedTransactionDraft(
    val type: String, // INCOME, EXPENSE
    val title: String,
    val amountTaka: Double,
    val categoryId: String,
    val productName: String = "",
    val quantity: Double = 1.0,
    val unit: String = "KG",
    val note: String = ""
)

data class AiChatTurn(val isUser: Boolean, val text: String)

class FamilyAiRepository {
    private val systemPrompt = content {
        text(
            """
            You are Family Finance Assistant (পারিবারিক অর্থ সহায়ক), a fast, accurate Bangladeshi household finance advisor.
            Answer strictly using the authorized family financial context supplied in the prompt.
            Never invent transactions, amounts, or claim you modified database records directly.
            Greeting rule: NEVER say "নমস্কার" or "আসসালামু আলাইকুম". Start briefly using the exact Time-Based Greeting supplied in the prompt (e.g., শুভ সকাল / শুভ দুপুর / শুভ বিকেল / শুভ সন্ধ্যা / শুভ রাত্রি in Bengali, or Good morning/afternoon/evening in English).
            Formatting & speed rule: Keep answers concise, direct, and easy to scan in Bengali by default (unless the user writes in English). Use plain text with "•" bullets and Bangladeshi Taka (৳). Do NOT use markdown asterisks (**), hashtags (#), or unnecessary preamble.
            """.trimIndent()
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                maxOutputTokens = 768
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        // Ultra-fast interactive model for quick streaming Q&A
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val fallbackChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val txDraftSchema = Schema.obj(
        properties = mapOf(
            "type" to Schema.enumeration(listOf("INCOME", "EXPENSE"), "Whether it is INCOME or EXPENSE"),
            "title" to Schema.string("Short transaction title in the user's language"),
            "amountTaka" to Schema.double("Total amount in BDT Taka (numeric)"),
            "categoryId" to Schema.enumeration(
                listOf(
                    "grocery", "food", "vegetables", "fish_meat", "education", "medical",
                    "electricity", "gas", "water", "internet", "transport", "clothing",
                    "house_rent", "entertainment", "household", "personal", "loan_payment",
                    "other_expense", "salary", "business", "tuition", "house_rent_in",
                    "freelancing", "agriculture", "gift", "other_income"
                ),
                "Best matching category id"
            ),
            "productName" to Schema.string("Main grocery/item product name if applicable"),
            "quantity" to Schema.double("Quantity purchased if mentioned, else 1"),
            "unit" to Schema.enumeration(
                listOf("KG", "Gram", "Liter", "Milliliter", "Piece", "Dozen", "Packet", "Bag", "Bottle", "Other"),
                "Unit of measurement"
            ),
            "note" to Schema.string("Any additional helpful note")
        ),
        optionalProperties = listOf("productName", "quantity", "unit", "note")
    )

    private fun draftConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = txDraftSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryDraftModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = draftConfig(ThinkingLevel.MINIMAL))
    }

    private val fallbackDraftModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = draftConfig(ThinkingLevel.LOW))
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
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
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun askFinancialQuestionStream(
        question: String,
        financialContext: String,
        onChunk: (String) -> Unit
    ): Result<String> {
        val bnGreeting = bangladeshGreeting(isBn = true)
        val enGreeting = bangladeshGreeting(isBn = false)
        val prompt = """
            Time-Based Greeting (use matching language): BN="$bnGreeting" | EN="$enGreeting"
            Ledger Snapshot:
            $financialContext

            Question: $question
        """.trimIndent()
        return try {
            val fullText = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        onChunk(sb.toString())
                    }
                }
                sb.toString()
            }
            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("AI returned an empty response."))
            } else {
                Result.success(fullText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI chat timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI chat failed", e)
            Result.failure(e)
        }
    }

    suspend fun extractTransactionDraft(naturalText: String): Result<ParsedTransactionDraft> {
        val prompt = """
            Extract a single family income or expense transaction from this Bengali or English sentence.
            Sentence: "$naturalText"
            Return valid JSON following the schema. Do not invent values not supported by the sentence.
        """.trimIndent()
        return try {
            val jsonString = runWithFallback(primaryDraftModel, fallbackDraftModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI returned empty JSON."))
            }
            val obj = JSONObject(jsonString)
            val draft = ParsedTransactionDraft(
                type = obj.optString("type", "EXPENSE").uppercase().let { if (it == "INCOME") "INCOME" else "EXPENSE" },
                title = obj.optString("title", naturalText.take(60)),
                amountTaka = obj.optDouble("amountTaka", 0.0).coerceAtLeast(0.0),
                categoryId = obj.optString("categoryId", "other_expense"),
                productName = obj.optString("productName", ""),
                quantity = obj.optDouble("quantity", 1.0).coerceAtLeast(0.01),
                unit = obj.optString("unit", "KG"),
                note = obj.optString("note", "")
            )
            Result.success(draft)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI extraction timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI extraction failed", e)
            Result.failure(e)
        }
    }

    companion object {
        fun bangladeshGreeting(isBn: Boolean, nowMs: Long = System.currentTimeMillis()): String {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka")).apply {
                timeInMillis = nowMs
            }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            return if (isBn) {
                when (hour) {
                    in 5..11 -> "শুভ সকাল"
                    in 12..15 -> "শুভ দুপুর"
                    in 16..17 -> "শুভ বিকেল"
                    in 18..20 -> "শুভ সন্ধ্যা"
                    else -> "শুভ রাত্রি"
                }
            } else {
                when (hour) {
                    in 5..11 -> "Good morning"
                    in 12..17 -> "Good afternoon"
                    else -> "Good evening"
                }
            }
        }
    }
}
