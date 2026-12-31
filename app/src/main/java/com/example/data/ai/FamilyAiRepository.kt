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
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val TAG = "FamilyAiRepository"
private const val PRIMARY_TIMEOUT_MS = 18_000L
private const val FALLBACK_TIMEOUT_MS = 28_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class NetworkUnavailableException(message: String, cause: Throwable? = null) : IOException(message, cause)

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

data class AiWebSource(
    val title: String,
    val url: String
)

data class AiReplyResult(
    val text: String,
    val sources: List<AiWebSource> = emptyList(),
    val usedWebSearch: Boolean = false
)

data class AiChatTurn(
    val isUser: Boolean,
    val text: String,
    val sources: List<AiWebSource> = emptyList(),
    val isOffline: Boolean = false
)

class FamilyAiRepository {
    private val systemPrompt = content {
        text(
            """
            You are Family Finance Assistant (পারিবারিক অর্থ সহায়ক), a fast, accurate Bangladeshi household finance advisor with Google Search enabled when online.
            Data rules:
            1. For personal ledger questions (income, expense, balance, budget, debts, bills, savings, what the user spent/bought), answer strictly using the Ledger Snapshot provided in the prompt. Never invent personal transactions or claim you modified database records directly.
            2. For product/market/general questions (e.g., current market selling price of potato/rice/oil/fish today, or anything not in the Ledger Snapshot), use Google Search to answer with up-to-date online information for today's date in Bangladesh (in Bangladeshi Taka ৳). If the product ALSO appears in the Ledger Snapshot, briefly compare/mention both: first what the app recorded, then today's online market price. Clearly label what comes from the app vs online market info.
            Greeting rule: NEVER say "নমস্কার" or "আসসালামু আলাইকুম". Start briefly using the exact Time-Based Greeting supplied in the prompt (e.g., শুভ সকাল / শুভ দুপুর / শুভ বিকেল / শুভ সন্ধ্যা / শুভ রাত্রি in Bengali, or Good morning/afternoon/evening in English).
            Formatting & speed rule: Keep answers concise, direct, and easy to scan in Bengali by default (unless the user writes in English). Use plain text with "•" bullets and Bangladeshi Taka (৳). Do NOT use markdown asterisks (**), hashtags (#), or unnecessary preamble.
            """.trimIndent()
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel, withSearch: Boolean): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            tools = if (withSearch) listOf(Tool.googleSearch()) else null,
            generationConfig = generationConfig {
                maxOutputTokens = 900
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primarySearchChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, withSearch = true)
    }

    private val fallbackSearchChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, withSearch = true)
    }

    private val primaryPlainChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, withSearch = false)
    }

    private val fallbackPlainChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, withSearch = false)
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

    private fun isSearchToolUnsupported(e: Exception): Boolean {
        val msg = e.message.orEmpty().lowercase()
        val has400 = "400" in msg || "invalid" in msg || "not supported" in msg || "unsupported" in msg
        val mentionsTool = "search" in msg || "grounding" in msg || "tool" in msg
        return has400 && mentionsTool
    }

    private fun isNetworkException(e: Throwable): Boolean {
        val chain = generateSequence(e) { it.cause }
        return chain.any { err ->
            err is UnknownHostException ||
                err is ConnectException ||
                err is SocketTimeoutException ||
                err.message.orEmpty().lowercase().let { m ->
                    "unable to resolve host" in m ||
                        "network is unreachable" in m ||
                        "failed to connect" in m ||
                        "no address associated" in m ||
                        "connection reset" in m ||
                        "offline" in m
                }
        }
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
            Log.w(TAG, "Primary model timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun askFinancialQuestionStream(
        question: String,
        financialContext: String,
        onChunk: (String) -> Unit
    ): Result<AiReplyResult> {
        val bnGreeting = bangladeshGreeting(isBn = true)
        val enGreeting = bangladeshGreeting(isBn = false)
        val todayStr = bangladeshDateString()
        val isMarketQuery = LocalOfflineAiEngine.isLiveMarketOrWebQuestion(question)
        val modeHint = if (isMarketQuery) {
            "LIVE MARKET/PRODUCT QUERY DETECTED: Search Google for today's ($todayStr) current market price/info in Bangladesh (BDT/৳). Mention the user's app record first if present, then the live online price/info."
        } else {
            "Answer from Ledger Snapshot first; if the user asks about a product/topic not found in the Ledger Snapshot, search Google for up-to-date info."
        }
        val prompt = """
            Today's Date (Asia/Dhaka): $todayStr
            Time-Based Greeting (use matching language): BN="$bnGreeting" | EN="$enGreeting"
            Instruction: $modeHint
            Ledger Snapshot:
            $financialContext

            Question: $question
        """.trimIndent()

        suspend fun streamFromModel(model: GenerativeModel): AiReplyResult {
            val sb = StringBuilder()
            val sources = linkedMapOf<String, AiWebSource>()
            var usedSearch = false
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
                val meta = chunk.candidates.firstOrNull()?.groundingMetadata
                if (meta != null) {
                    if (meta.webSearchQueries.isNotEmpty() || meta.groundingChunks.isNotEmpty()) {
                        usedSearch = true
                    }
                    meta.groundingChunks.forEach { gChunk ->
                        val web = gChunk.web
                        val url = web?.uri?.trim().orEmpty()
                        val title = web?.title?.trim().orEmpty().ifBlank { url }
                        if (url.isNotEmpty() && !sources.containsKey(url) && sources.size < 4) {
                            sources[url] = AiWebSource(title = title, url = url)
                        }
                    }
                }
            }
            return AiReplyResult(
                text = sb.toString(),
                sources = sources.values.toList(),
                usedWebSearch = usedSearch
            )
        }

        return try {
            val result = try {
                runWithFallback(primarySearchChatModel, fallbackSearchChatModel) { model ->
                    streamFromModel(model)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isSearchToolUnsupported(e)) {
                    Log.w(TAG, "Google Search tool unsupported on backend/model; retrying plain chat", e)
                    runWithFallback(primaryPlainChatModel, fallbackPlainChatModel) { model ->
                        streamFromModel(model)
                    }
                } else {
                    throw e
                }
            }
            if (result.text.isBlank()) {
                Result.failure(IllegalStateException("AI returned an empty response."))
            } else {
                Result.success(result)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI chat timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isNetworkException(e)) {
                Log.w(TAG, "AI chat failed due to network error", e)
                Result.failure(NetworkUnavailableException("No internet connection", e))
            } else {
                Log.e(TAG, "AI chat failed", e)
                Result.failure(e)
            }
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
            if (isNetworkException(e)) {
                Result.failure(NetworkUnavailableException("No internet connection", e))
            } else {
                Log.e(TAG, "AI extraction failed", e)
                Result.failure(e)
            }
        }
    }

    companion object {
        fun bangladeshDateString(nowMs: Long = System.currentTimeMillis()): String {
            val fmt = SimpleDateFormat("dd MMMM yyyy", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("Asia/Dhaka")
            return fmt.format(Date(nowMs))
        }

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
