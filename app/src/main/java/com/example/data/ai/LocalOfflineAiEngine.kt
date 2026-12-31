package com.example.data.ai

import com.example.core.FinanceCategories
import com.example.core.FinanceFormat
import com.example.core.GroceryItemsCodec
import com.example.data.local.BillEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.DebtEntity
import com.example.data.local.PriceHistoryEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TxType
import com.example.viewmodel.AccountBalance
import com.example.viewmodel.FinanceCalculator

/**
 * Deterministic, zero-latency offline Q&A engine grounded strictly in local app data.
 * Never fabricates live market/internet facts when offline.
 */
object LocalOfflineAiEngine {

    private val LIVE_MARKET_PATTERNS = listOf(
        // Bengali live/market/internet price patterns
        "বর্তমানে", "বর্তমান", "এখন", "আজকে", "আজকের", "বাজারে", "বাজারদর", "বাজার দর",
        "বিক্রি হচ্ছে", "বিক্রি", "দর কত", "দাম কত", "কেজি কত", "কেজি করে", "লিটার কত",
        "ডজন কত", "পিস কত", "অনলাইন", "ইন্টারনেট", "গুগল", "খবর", "নিউজ", "আপডেট",
        "রেট কত", "চলছে", "দাম যাচ্ছে", "কত করে", "সর্বশেষ বাজার",
        // English live/market/internet patterns
        "currently", "right now", "today's price", "today price", "market price",
        "selling price", "online", "internet", "google", "latest market", "current price",
        "current rate", "how much is", "news", "weather"
    )

    private val PRODUCT_STOP_WORDS = setOf(
        "বর্তমানে", "বর্তমান", "এখন", "আজ", "আজকে", "আজকের", "বাজারে", "বাজার", "দাম", "দর",
        "কত", "টাকা", "কেজি", "করে", "বিক্রি", "হচ্ছে", "যাচ্ছে", "আছে", "ছিল", "কিনেছি",
        "কিনলাম", "খরচ", "হয়েছে", "হয়েছে", "মোট", "সব", "আমার", "আমাদের", "এপস", "অ্যাপ",
        "অ্যাপে", "কি", "কী", "কেন", "কবে", "কতবার", "তার", "এর", "ও", "এবং", "হয়", "হয়",
        "লিটার", "ডজন", "পিস", "গ্রাম", "প্যাকেট", "প্রতি", "একক", "রেট", "দাও", "বলো", "জানাও",
        "current", "currently", "price", "rate", "today", "now", "market", "selling", "per",
        "kg", "liter", "dozen", "piece", "how", "much", "is", "are", "was", "were", "the",
        "in", "of", "for", "at", "my", "our", "app", "bought", "spend", "spent", "total", "what"
    )

    fun isLiveMarketOrWebQuestion(question: String): Boolean {
        val q = question.trim().lowercase()
        if (q.isEmpty()) return false
        return LIVE_MARKET_PATTERNS.any { it in q }
    }

    fun answerOffline(
        question: String,
        isBn: Boolean,
        useBnNum: Boolean,
        currency: String,
        transactions: List<TransactionEntity>,
        priceHistory: List<PriceHistoryEntity>,
        accountBalances: List<AccountBalance>,
        budgets: List<BudgetEntity>,
        savingsGoals: List<SavingsGoalEntity>,
        debts: List<DebtEntity>,
        bills: List<BillEntity>
    ): String {
        val greeting = FamilyAiRepository.bangladeshGreeting(isBn)
        val q = question.trim().lowercase()
        val activeTx = transactions.filter { !it.deleted }
            .sortedWith(compareByDescending<TransactionEntity> { it.dateMs }.thenByDescending { it.updatedAtMs })
        val thisMonthTx = FinanceCalculator.filterByDate(
            activeTx, FinanceFormat.startOfMonthMs(0), FinanceFormat.endOfTodayMs()
        )
        val lastMonthTx = FinanceCalculator.filterByDate(
            activeTx, FinanceFormat.startOfMonthMs(-1), FinanceFormat.endOfMonthMs(-1)
        )
        val todayTx = FinanceCalculator.filterByDate(
            activeTx, FinanceFormat.startOfTodayMs(), FinanceFormat.endOfTodayMs()
        )

        fun money(poisha: Long) = FinanceFormat.formatMoney(poisha, currency, useBnNum)
        fun date(ms: Long) = FinanceFormat.formatShortDate(ms, isBn, useBnNum)

        val matchedProducts = findMatchingProducts(question, priceHistory, activeTx, isBn, useBnNum, currency)
        val isLiveQuery = isLiveMarketOrWebQuestion(question)

        // 1. Live market / internet question while offline -> explicit "No internet connection" notice
        if (isLiveQuery) {
            val sb = StringBuilder()
            sb.appendLine(
                if (isBn) {
                    "$greeting! বর্তমানে ইন্টারনেট কানেকশন নেই, তাই অনলাইন থেকে আজকের সর্বশেষ বাজারদর বা লাইভ তথ্য আনা যাচ্ছে না।"
                } else {
                    "$greeting! There is no internet connection right now, so I cannot fetch today's live market prices or online info."
                }
            )
            if (matchedProducts.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine(
                    if (isBn) "তবে আপনার অ্যাপে সংরক্ষিত সর্বশেষ হিসাব:"
                    else "However, based on your saved app records:"
                )
                matchedProducts.take(4).forEach { sb.appendLine("• $it") }
            } else {
                sb.appendLine()
                sb.appendLine(
                    if (isBn) "• এই পণ্যের কোনো তথ্য অ্যাপেও সংরক্ষিত নেই।"
                    else "• No saved record for this product was found in the app either."
                )
            }
            sb.appendLine()
            sb.append(
                if (isBn) "ইন্টারনেট চালু করে আবার জিজ্ঞেস করলে আমি অনলাইন থেকে আজকের বর্তমান দাম জানিয়ে দেব।"
                else "Please turn on your internet and ask again to get today's live online price."
            )
            return sb.toString().trim()
        }

        // 2. Specific product query in local app data
        val asksAboutPriceOrProduct = q.containsAny(
            "দাম", "দর", "কতবার", "কবে", "কিনেছি", "কিনলাম", "price", "bought", "cost", "rate", "product", "পণ্য"
        ) || matchedProducts.isNotEmpty()
        if (matchedProducts.isNotEmpty() && asksAboutPriceOrProduct && !q.containsAny("মোট খরচ", "এই মাসে মোট", "সবচেয়ে বেশি")) {
            val sb = StringBuilder()
            sb.appendLine(
                if (isBn) "$greeting! অফলাইন মোডে আপনার অ্যাপের সংরক্ষিত হিসাব অনুযায়ী:"
                else "$greeting! In offline mode, from your saved app data:"
            )
            matchedProducts.take(5).forEach { sb.appendLine("• $it") }
            sb.appendLine()
            sb.append(
                if (isBn) "বর্তমান বাজারদর জানতে ইন্টারনেট চালু করে প্রশ্ন করুন।"
                else "Turn on internet to check current live market prices."
            )
            return sb.toString().trim()
        }

        // 3. Highest spending category
        if (q.containsAny("কোন খাতে", "সবচেয়ে বেশি", "বেশি খরচ", "highest", "top category", "most spent")) {
            val byCat = FinanceCalculator.expenseByCategory(thisMonthTx)
            return if (byCat.isEmpty()) {
                if (isBn) "$greeting! এই মাসে এখনো কোনো খরচ রেকর্ড করা হয়নি।"
                else "$greeting! No expenses have been recorded this month yet."
            } else {
                val sb = StringBuilder()
                sb.appendLine(
                    if (isBn) "$greeting! এই মাসে খাতভিত্তিক সর্বোচ্চ খরচ (অ্যাপের ডেটা):"
                    else "$greeting! Highest spending categories this month (app data):"
                )
                byCat.take(5).forEach { (catId, amt) ->
                    val label = FinanceCategories.findById(catId).label(isBn)
                    sb.appendLine("• $label: ${money(amt)}")
                }
                sb.toString().trim()
            }
        }

        // 4. Compare this month vs last month
        if (q.containsAny("গত মাস", "তুলনা", "বেড়েছে", "কমেছে", "last month", "compare")) {
            val thisExp = FinanceCalculator.totalExpense(thisMonthTx)
            val lastExp = FinanceCalculator.totalExpense(lastMonthTx)
            val thisInc = FinanceCalculator.totalIncome(thisMonthTx)
            val lastInc = FinanceCalculator.totalIncome(lastMonthTx)
            val diff = thisExp - lastExp
            val diffText = when {
                isBn && diff > 0 -> "গত মাসের তুলনায় খরচ ${money(diff)} বেড়েছে"
                isBn && diff < 0 -> "গত মাসের তুলনায় খরচ ${money(-diff)} কমেছে"
                isBn -> "গত মাসের ও এই মাসের খরচ সমান"
                diff > 0 -> "Spending increased by ${money(diff)} vs last month"
                diff < 0 -> "Spending decreased by ${money(-diff)} vs last month"
                else -> "Spending is the same as last month"
            }
            return if (isBn) {
                """
                $greeting! মাসভিত্তিক তুলনা (অ্যাপের ডেটা):
                • এই মাস: আয় ${money(thisInc)} | খরচ ${money(thisExp)}
                • গত মাস: আয় ${money(lastInc)} | খরচ ${money(lastExp)}
                • সারসংক্ষেপ: $diffText
                """.trimIndent()
            } else {
                """
                $greeting! Monthly comparison (app data):
                • This month: Income ${money(thisInc)} | Expense ${money(thisExp)}
                • Last month: Income ${money(lastInc)} | Expense ${money(lastExp)}
                • Summary: $diffText
                """.trimIndent()
            }
        }

        // 5. Today's summary
        if (q.containsAny("আজকের", "আজকে", "আজ ", "today")) {
            val inc = FinanceCalculator.totalIncome(todayTx)
            val exp = FinanceCalculator.totalExpense(todayTx)
            val sb = StringBuilder()
            sb.appendLine(
                if (isBn) "$greeting! আজকের হিসাব (অ্যাপের ডেটা):"
                else "$greeting! Today's summary (app data):"
            )
            sb.appendLine(if (isBn) "• মোট আয়: ${money(inc)}" else "• Income: ${money(inc)}")
            sb.appendLine(if (isBn) "• মোট খরচ: ${money(exp)}" else "• Expense: ${money(exp)}")
            todayTx.take(5).forEach { tx ->
                val sign = if (tx.type == TxType.INCOME) "+" else "-"
                sb.appendLine("• ${tx.title}: $sign${money(tx.amountPoisha)}")
            }
            return sb.toString().trim()
        }

        // 6. Accounts / Balance
        if (q.containsAny("ব্যালেন্স", "অ্যাকাউন্ট", "কত টাকা আছে", "বিকাশ", "নগদ", "ব্যাংক", "balance", "account", "wallet")) {
            val totalBal = FinanceCalculator.familyBalance(accountBalances)
            val sb = StringBuilder()
            sb.appendLine(
                if (isBn) "$greeting! আপনার অ্যাকাউন্টভিত্তিক ব্যালেন্স: (মোট ${money(totalBal)})"
                else "$greeting! Your account balances (Total ${money(totalBal)}):"
            )
            accountBalances.forEach { ab ->
                sb.appendLine("• ${ab.account.name}: ${money(ab.balancePoisha)}")
            }
            return sb.toString().trim()
        }

        // 7. Debts / Loans
        if (q.containsAny("ঋণ", "দেনা", "পাওনা", "ধার", "debt", "loan", "borrowed", "lent")) {
            val (borrowed, lent, net) = FinanceCalculator.debtTotals(debts)
            return if (isBn) {
                """
                $greeting! ঋণ ও পাওনার হিসাব (অ্যাপের ডেটা):
                • দেনা (নেওয়া হয়েছে): ${money(borrowed)}
                • পাওনা (দেওয়া হয়েছে): ${money(lent)}
                • নিট অবস্থান: ${money(net)}
                """.trimIndent()
            } else {
                """
                $greeting! Debts & loans summary (app data):
                • Borrowed: ${money(borrowed)}
                • Lent: ${money(lent)}
                • Net: ${money(net)}
                """.trimIndent()
            }
        }

        // 8. Savings / Budgets / Bills
        if (q.containsAny("সঞ্চয়", "সঞ্চয়", "জমা", "savings", "goal")) {
            val activeGoals = savingsGoals.filter { !it.deleted }
            if (activeGoals.isEmpty()) {
                return if (isBn) "$greeting! বর্তমানে কোনো সঞ্চয় লক্ষ্য সেট করা নেই।"
                else "$greeting! No savings goals are currently set."
            }
            val sb = StringBuilder()
            sb.appendLine(if (isBn) "$greeting! আপনার সঞ্চয় লক্ষ্যসমূহ:" else "$greeting! Your savings goals:")
            activeGoals.forEach { g ->
                sb.appendLine("• ${g.name}: ${money(g.currentPoisha)} / ${money(g.targetPoisha)}")
            }
            return sb.toString().trim()
        }

        if (q.containsAny("বিল", "বকেয়া", "bill", "due")) {
            val unpaid = bills.filter { !it.deleted && !it.paid }
            if (unpaid.isEmpty()) {
                return if (isBn) "$greeting! কোনো বকেয়া বিল নেই।"
                else "$greeting! You have no unpaid bills."
            }
            val sb = StringBuilder()
            sb.appendLine(if (isBn) "$greeting! বকেয়া বিলসমূহ:" else "$greeting! Unpaid bills:")
            unpaid.forEach { b ->
                sb.appendLine("• ${b.title}: ${money(b.amountPoisha)} (${date(b.dueDateMs)})")
            }
            return sb.toString().trim()
        }

        if (q.containsAny("বাজেট", "পরামর্শ", "budget", "suggestion", "advice")) {
            val thisInc = FinanceCalculator.totalIncome(thisMonthTx)
            val thisExp = FinanceCalculator.totalExpense(thisMonthTx)
            val statuses = FinanceCalculator.computeBudgetStatuses(budgets, activeTx, FinanceFormat.monthKey())
            val sb = StringBuilder()
            sb.appendLine(
                if (isBn) "$greeting! অফলাইন বাজেট সারসংক্ষেপ:"
                else "$greeting! Offline budget summary:"
            )
            sb.appendLine(if (isBn) "• এই মাসে আয়: ${money(thisInc)}, খরচ: ${money(thisExp)}" else "• This month: Income ${money(thisInc)}, Expense ${money(thisExp)}")
            if (thisExp > thisInc && thisInc > 0L) {
                sb.appendLine(if (isBn) "• সতর্কতা: আপনার খরচ আয়ের চেয়ে ${money(thisExp - thisInc)} বেশি।" else "• Alert: Expenses exceed income by ${money(thisExp - thisInc)}.")
            }
            val byCat = FinanceCalculator.expenseByCategory(thisMonthTx)
            if (byCat.isNotEmpty()) {
                val (topCatId, topAmt) = byCat.first()
                val label = FinanceCategories.findById(topCatId).label(isBn)
                sb.appendLine(if (isBn) "• সবচেয়ে বেশি খরচ হয়েছে '$label' খাতে (${money(topAmt)})।" else "• Top spending category: $label (${money(topAmt)}).")
            }
            statuses.take(4).forEach { st ->
                val label = if (st.budget.categoryId == "overall") (if (isBn) "সামগ্রিক" else "Overall")
                else FinanceCategories.findById(st.budget.categoryId).label(isBn)
                sb.appendLine("• $label: ${money(st.spentPoisha)} / ${money(st.budget.limitPoisha)}")
            }
            return sb.toString().trim()
        }

        // 9. This month income / expense summary
        if (q.containsAny("আয়", "আয়", "খরচ", "ব্যয়", "ব্যয়", "হিসাব", "income", "expense", "spend", "summary", "this month")) {
            val thisInc = FinanceCalculator.totalIncome(thisMonthTx)
            val thisExp = FinanceCalculator.totalExpense(thisMonthTx)
            val totalBal = FinanceCalculator.familyBalance(accountBalances)
            val topCat = FinanceCalculator.expenseByCategory(thisMonthTx).firstOrNull()
            val sb = StringBuilder()
            sb.appendLine(
                if (isBn) "$greeting! এই মাসের হিসাব (অফলাইন • অ্যাপের ডেটা):"
                else "$greeting! This month's summary (Offline • App data):"
            )
            sb.appendLine(if (isBn) "• মোট আয়: ${money(thisInc)}" else "• Total Income: ${money(thisInc)}")
            sb.appendLine(if (isBn) "• মোট খরচ: ${money(thisExp)}" else "• Total Expense: ${money(thisExp)}")
            sb.appendLine(if (isBn) "• বর্তমান ব্যালেন্স: ${money(totalBal)}" else "• Current Balance: ${money(totalBal)}")
            if (topCat != null) {
                val label = FinanceCategories.findById(topCat.first).label(isBn)
                sb.appendLine(if (isBn) "• সর্বোচ্চ খরচের খাত: $label (${money(topCat.second)})" else "• Top expense category: $label (${money(topCat.second)})")
            }
            return sb.toString().trim()
        }

        // 10. General offline fallback (clearly states offline mode + quick app snapshot)
        val thisInc = FinanceCalculator.totalIncome(thisMonthTx)
        val thisExp = FinanceCalculator.totalExpense(thisMonthTx)
        val totalBal = FinanceCalculator.familyBalance(accountBalances)
        return if (isBn) {
            """
            $greeting! আপনি এখন অফলাইন মোডে আছেন, তাই আমি শুধুমাত্র অ্যাপে সংরক্ষিত ডেটা ব্যবহার করতে পারছি।
            • এই মাসে আয়: ${money(thisInc)} | খরচ: ${money(thisExp)}
            • বর্তমান মোট ব্যালেন্স: ${money(totalBal)}
            • মোট লেনদেন: ${FinanceFormat.toLocalizedDigits(activeTx.size.toString(), useBnNum)} টি
            ইন্টারনেট বা বর্তমান বাজারদর সংক্রান্ত প্রশ্নের উত্তর পেতে ইন্টারনেট সংযোগ চালু করুন।
            """.trimIndent()
        } else {
            """
            $greeting! You are currently offline, so I can only answer using data stored in the app.
            • This month: Income ${money(thisInc)} | Expense ${money(thisExp)}
            • Current balance: ${money(totalBal)}
            • Saved transactions: ${activeTx.size}
            Connect to the internet for live market prices or general product questions.
            """.trimIndent()
        }
    }

    private fun findMatchingProducts(
        question: String,
        priceHistory: List<PriceHistoryEntity>,
        activeTx: List<TransactionEntity>,
        isBn: Boolean,
        useBnNum: Boolean,
        currency: String
    ): List<String> {
        val tokens = question.lowercase()
            .replace(Regex("""[?,।!.:;'"()\-/]+"""), " ")
            .split(Regex("""\s+"""))
            .map { it.trim() }
            .filter { it.length >= 2 && it !in PRODUCT_STOP_WORDS }
        if (tokens.isEmpty()) return emptyList()

        val results = mutableListOf<String>()
        val money = { p: Long -> FinanceFormat.formatMoney(p, currency, useBnNum) }
        val fmtDate = { ms: Long -> FinanceFormat.formatShortDate(ms, isBn, useBnNum) }

        val groupedPrices = priceHistory.groupBy { it.productName.trim().lowercase() }
        groupedPrices.forEach { (key, entries) ->
            if (tokens.any { t -> key.contains(t) || t.contains(key) }) {
                val sorted = entries.sortedByDescending { it.dateMs }
                val latest = sorted.first()
                val unitLbl = FinanceCategories.unitLabel(latest.unit, isBn)
                val qtyStr = GroceryItemsCodec.formatQuantity(latest.quantity, useBnNum)
                val countStr = FinanceFormat.toLocalizedDigits(sorted.size.toString(), useBnNum)
                val line = if (isBn) {
                    "${latest.productName}: সর্বশেষ ${money(latest.unitPricePoisha)} / $unitLbl ($qtyStr $unitLbl, ${fmtDate(latest.dateMs)}, মোট ${countStr}বার)"
                } else {
                    "${latest.productName}: Latest ${money(latest.unitPricePoisha)} / $unitLbl ($qtyStr $unitLbl, ${fmtDate(latest.dateMs)}, ${sorted.size}x)"
                }
                results.add(line)
            }
        }

        if (results.isEmpty()) {
            activeTx.filter { it.type == TxType.EXPENSE }.forEach { tx ->
                val titleLower = tx.title.trim().lowercase()
                val summaryLower = tx.itemsSummary.trim().lowercase()
                if (tokens.any { t -> titleLower.contains(t) || summaryLower.contains(t) }) {
                    val line = if (isBn) {
                        "${tx.title}: ${money(tx.amountPoisha)} (${fmtDate(tx.dateMs)})"
                    } else {
                        "${tx.title}: ${money(tx.amountPoisha)} (${fmtDate(tx.dateMs)})"
                    }
                    results.add(line)
                }
            }
        }
        return results.distinct()
    }

    private fun String.containsAny(vararg keywords: String): Boolean = keywords.any { this.contains(it) }
}
