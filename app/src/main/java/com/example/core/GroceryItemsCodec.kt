package com.example.core

import org.json.JSONArray
import org.json.JSONObject

data class GroceryLineDetail(
    val name: String,
    val categoryId: String = "",
    val quantity: Double = 0.0,
    val unit: String = "",
    val unitPricePoisha: Long = 0L,
    val totalPoisha: Long = 0L,
    val dateMs: Long = 0L,
    val accountId: String = "",
    val shopName: String = "",
    val notes: String = ""
)

object GroceryItemsCodec {
    private const val MAX_FIRESTORE_SUMMARY_CHARS = 980

    fun formatQuantity(qty: Double, useBnNum: Boolean): String {
        val raw = if (qty % 1.0 == 0.0) {
            qty.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", qty).trimEnd('0').trimEnd('.')
        }
        return FinanceFormat.toLocalizedDigits(raw, useBnNum)
    }

    /**
     * Encodes grocery items into compact JSON so up to ~15 items fit within
     * Firestore's 1000-character limit on Transaction.itemsSummary.
     * Falls back cleanly to a readable plain-text summary if larger.
     */
    fun encodeForTxSummary(
        items: List<GroceryLineDetail>,
        parentDateMs: Long = 0L,
        parentAccountId: String = ""
    ): String {
        if (items.isEmpty()) return ""
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("n", item.name.trim())
                if (item.categoryId.isNotBlank()) put("c", item.categoryId)
                if (item.quantity > 0.0) {
                    if (item.quantity % 1.0 == 0.0) put("q", item.quantity.toLong())
                    else put("q", item.quantity)
                }
                if (item.unit.isNotBlank()) put("u", item.unit)
                if (item.unitPricePoisha > 0L) put("p", item.unitPricePoisha)
                if (item.totalPoisha > 0L) put("t", item.totalPoisha)
                if (item.dateMs > 0L && (parentDateMs <= 0L || FinanceFormat.dayKey(item.dateMs) != FinanceFormat.dayKey(parentDateMs))) {
                    put("d", item.dateMs)
                }
                if (item.accountId.isNotBlank() && item.accountId != parentAccountId) {
                    put("a", item.accountId)
                }
            }
            arr.put(obj)
        }
        val compact = arr.toString()
        if (compact.length <= MAX_FIRESTORE_SUMMARY_CHARS) return compact

        // Safe plain-text fallback that stays within Firestore limit
        val readable = items.joinToString(", ") { item ->
            val qStr = if (item.quantity % 1.0 == 0.0) item.quantity.toLong().toString() else item.quantity.toString()
            if (item.quantity > 0.0 && item.unit.isNotBlank()) "${item.name.trim()} ($qStr ${item.unit})"
            else item.name.trim()
        }
        return readable.take(MAX_FIRESTORE_SUMMARY_CHARS)
    }

    /**
     * Parses both compact JSON (tx.itemsSummary), full JSON (grocerySession.itemsJson),
     * and legacy plain-text summaries like "চাল (2.0 KG), ডাল (1.0 KG)".
     */
    fun parse(raw: String): List<GroceryLineDetail> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.startsWith("[")) {
            val parsedJson = runCatching {
                val arr = JSONArray(trimmed)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val name = o.optString("n").ifBlank { o.optString("name") }.trim()
                        if (name.isEmpty()) continue
                        val qty = if (o.has("q")) o.optDouble("q", 0.0) else o.optDouble("quantity", 0.0)
                        val unitPrice = if (o.has("p")) o.optLong("p", 0L) else o.optLong("unitPricePoisha", 0L)
                        val total = if (o.has("t")) o.optLong("t", 0L)
                        else if (o.has("totalPoisha")) o.optLong("totalPoisha", 0L)
                        else if (qty > 0.0 && unitPrice > 0L) Math.round(qty * unitPrice)
                        else 0L
                        add(
                            GroceryLineDetail(
                                name = name,
                                categoryId = o.optString("c").ifBlank { o.optString("category") }.trim(),
                                quantity = qty,
                                unit = o.optString("u").ifBlank { o.optString("unit") }.trim(),
                                unitPricePoisha = unitPrice,
                                totalPoisha = total,
                                dateMs = if (o.has("d")) o.optLong("d", 0L) else o.optLong("dateMs", 0L),
                                accountId = o.optString("a").ifBlank { o.optString("accountId") }.trim(),
                                shopName = o.optString("shopName").trim(),
                                notes = o.optString("notes").trim()
                            )
                        )
                    }
                }
            }.getOrNull()
            if (parsedJson != null) return parsedJson
        }

        // Legacy comma-separated format: "চাল (2.0 KG), ডাল (1.0 KG)"
        val itemPattern = Regex("""^(.+?)\s*\(([0-9]+(?:\.[0-9]+)?)\s*([^)]*)\)\s*$""")
        return trimmed.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { token ->
                val m = itemPattern.matchEntire(token)
                if (m != null) {
                    val name = m.groupValues[1].trim()
                    val qty = m.groupValues[2].toDoubleOrNull() ?: 0.0
                    val unit = m.groupValues[3].trim()
                    GroceryLineDetail(name = name, quantity = qty, unit = unit)
                } else {
                    GroceryLineDetail(name = token)
                }
            }
    }
}
