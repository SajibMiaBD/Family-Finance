package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AppNotificationEntity
import com.example.data.local.BillEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.DebtEntity
import com.example.data.local.DebtPaymentEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.local.GrocerySessionEntity
import com.example.data.local.PriceHistoryEntity
import com.example.data.local.SavingsContributionEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TxType
import com.example.data.local.UserPrefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object ExportHelper {
    private fun exportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun exportCsv(
        context: Context,
        transactions: List<TransactionEntity>,
        accounts: Map<String, String>,
        isBn: Boolean,
        useBnNum: Boolean,
        currency: String
    ): File {
        val file = File(exportDir(context), "family_finance_report.csv")
        val sb = StringBuilder()
        // UTF-8 BOM ensures Excel properly decodes Bengali Unicode characters
        sb.append('\uFEFF')
        sb.append("Date,Type,Title,Category,Member,Account,Amount,Description\n")
        transactions.forEach { tx ->
            val date = FinanceFormat.formatDate(tx.dateMs, isBn, useBnNum)
            val cat = FinanceCategories.findById(tx.categoryId).label(isBn)
            val acc = accounts[tx.accountId] ?: tx.accountId
            val amount = FinanceFormat.formatMoney(tx.amountPoisha, currency, false, showDecimals = true)
            sb.append(
                listOf(date, tx.type, tx.title, cat, tx.memberName, acc, amount, tx.description)
                    .joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
            ).append('\n')
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun exportExcelXml(
        context: Context,
        transactions: List<TransactionEntity>,
        accounts: Map<String, String>,
        isBn: Boolean,
        useBnNum: Boolean,
        currency: String
    ): File {
        val file = File(exportDir(context), "family_finance_report.xls")
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.append("""<?mso-application progid="Excel.Sheet"?>""")
        sb.append("""<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">""")
        sb.append("""<Worksheet ss:Name="Family Finance"><Table>""")
        fun row(cells: List<String>) {
            sb.append("<Row>")
            cells.forEach { c ->
                val esc = c.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                sb.append("""<Cell><Data ss:Type="String">$esc</Data></Cell>""")
            }
            sb.append("</Row>")
        }
        row(listOf("Date", "Type", "Title", "Category", "Member", "Account", "Amount ($currency)", "Description"))
        transactions.forEach { tx ->
            val date = FinanceFormat.formatDate(tx.dateMs, isBn, useBnNum)
            val cat = FinanceCategories.findById(tx.categoryId).label(isBn)
            val acc = accounts[tx.accountId] ?: tx.accountId
            val amt = "%.2f".format(tx.amountPoisha / 100.0)
            row(listOf(date, tx.type, tx.title, cat, tx.memberName, acc, amt, tx.description))
        }
        sb.append("</Table></Worksheet></Workbook>")
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun exportPdf(
        context: Context,
        familyName: String,
        periodLabel: String,
        totalIncomePoisha: Long,
        totalExpensePoisha: Long,
        totalSavingsPoisha: Long,
        transactions: List<TransactionEntity>,
        accounts: Map<String, String>,
        isBn: Boolean,
        useBnNum: Boolean,
        currency: String
    ): File {
        val file = File(exportDir(context), "family_finance_report.pdf")
        val doc = PdfDocument()
        val pageW = 595 // A4 width pt
        val pageH = 842 // A4 height pt
        val margin = 36

        val bengaliTypeface: Typeface = ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.DEFAULT

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(bengaliTypeface, Typeface.BOLD)
            textSize = 18f
            color = Color.parseColor("#0B5D3F")
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bengaliTypeface
            textSize = 10.5f
            color = Color.parseColor("#13201B")
        }
        val headerBarPaint = Paint().apply { color = Color.parseColor("#D6F4E7") }
        val linePaint = Paint().apply { color = Color.parseColor("#D8E2DC"); strokeWidth = 1f }

        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas
        var y = margin.toFloat()

        fun drawTextBlock(text: String, paint: TextPaint, width: Int): Float {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.1f)
                .build()
            canvas.save()
            canvas.translate(margin.toFloat(), y)
            layout.draw(canvas)
            canvas.restore()
            return layout.height.toFloat()
        }

        val headerTitle = if (isBn) "পারিবারিক অর্থ রিপোর্ট — $familyName" else "Family Finance Report — $familyName"
        y += drawTextBlock(headerTitle, titlePaint, pageW - margin * 2) + 4f
        val subText = if (isBn) "সময়কাল: $periodLabel  |  তারিখ: ${FinanceFormat.formatDate(System.currentTimeMillis(), true, useBnNum)}"
        else "Period: $periodLabel  |  Generated: ${FinanceFormat.formatDate(System.currentTimeMillis(), false, useBnNum)}"
        y += drawTextBlock(subText, bodyPaint, pageW - margin * 2) + 12f

        // Summary bar
        canvas.drawRoundRect(margin.toFloat(), y, (pageW - margin).toFloat(), y + 48f, 8f, 8f, headerBarPaint)
        val incStr = FinanceFormat.formatMoney(totalIncomePoisha, currency, useBnNum)
        val expStr = FinanceFormat.formatMoney(totalExpensePoisha, currency, useBnNum)
        val netStr = FinanceFormat.formatMoney(totalIncomePoisha - totalExpensePoisha, currency, useBnNum)
        val savStr = FinanceFormat.formatMoney(totalSavingsPoisha, currency, useBnNum)
        val summaryLine = if (isBn) "মোট আয়: $incStr   |   মোট খরচ: $expStr   |   নেট ক্যাশ ফ্লো: $netStr   |   মোট সঞ্চয়: $savStr"
        else "Total Income: $incStr   |   Total Expense: $expStr   |   Net: $netStr   |   Savings: $savStr"
        y += 14f
        drawTextBlock(summaryLine, bodyPaint, pageW - margin * 2 - 12)
        y += 46f

        val txHeading = if (isBn) "লেনদেনের বিবরণ (${FinanceFormat.toLocalizedDigits(transactions.size.toString(), useBnNum)})"
        else "Transactions (${transactions.size})"
        y += drawTextBlock(txHeading, TextPaint(bodyPaint).apply { typeface = Typeface.create(bengaliTypeface, Typeface.BOLD) }, pageW - margin * 2) + 6f
        canvas.drawLine(margin.toFloat(), y, (pageW - margin).toFloat(), y, linePaint)
        y += 8f

        transactions.take(300).forEach { tx ->
            if (y > pageH - 60) {
                doc.finishPage(page)
                pageNum++
                pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                page = doc.startPage(pageInfo)
                canvas = page.canvas
                y = margin.toFloat()
            }
            val sign = if (tx.type == TxType.INCOME) "+" else if (tx.type == TxType.EXPENSE) "-" else ""
            val line = "${FinanceFormat.formatShortDate(tx.dateMs, isBn, useBnNum)}  •  ${tx.title}  (${FinanceCategories.findById(tx.categoryId).label(isBn)}, ${accounts[tx.accountId] ?: ""})  —  $sign${FinanceFormat.formatMoney(tx.amountPoisha, currency, useBnNum)}"
            y += drawTextBlock(line, bodyPaint, pageW - margin * 2) + 4f
            canvas.drawLine(margin.toFloat(), y, (pageW - margin).toFloat(), y, linePaint)
            y += 5f
        }

        doc.finishPage(page)
        file.outputStream().use { out -> doc.writeTo(out) }
        doc.close()
        return file
    }

    fun buildFullBackupJsonString(
        familyId: String,
        familyName: String,
        accounts: List<AccountEntity>,
        members: List<FamilyMemberEntity>,
        transactions: List<TransactionEntity>,
        groceries: List<GrocerySessionEntity>,
        priceHistory: List<PriceHistoryEntity> = emptyList(),
        budgets: List<BudgetEntity>,
        goals: List<SavingsGoalEntity>,
        savingsContributions: List<SavingsContributionEntity> = emptyList(),
        debts: List<DebtEntity>,
        debtPayments: List<DebtPaymentEntity> = emptyList(),
        bills: List<BillEntity>,
        notifications: List<AppNotificationEntity> = emptyList(),
        settings: UserPrefs? = null
    ): String {
        val root = JSONObject().apply {
            put("app", "Family Finance")
            put("version", 4)
            put("exportedAtMs", System.currentTimeMillis())
            put("familyId", familyId)
            put("familyName", familyName)
            if (settings != null) {
                // Intentionally exclude pinHash / pinRecoveryEmail from plain backup JSON for security
                put("settings", JSONObject().apply {
                    put("language", settings.language)
                    put("bengaliNumerals", settings.bengaliNumerals)
                    put("currency", settings.currency)
                    put("themeMode", settings.themeMode)
                    put("dailyReminderEnabled", settings.dailyReminderEnabled)
                    put("budgetAlertsEnabled", settings.budgetAlertsEnabled)
                    put("billAlertsEnabled", settings.billAlertsEnabled)
                    put("customCategoriesJson", settings.customCategoriesJson)
                    put("hiddenCategoryIdsJson", settings.hiddenCategoryIdsJson)
                })
            }
            put("accounts", JSONArray().apply {
                accounts.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id); put("name", a.name); put("accountType", a.accountType)
                        put("openingBalancePoisha", a.openingBalancePoisha)
                        put("deleted", a.deleted); put("updatedAtMs", a.updatedAtMs)
                    })
                }
            })
            put("members", JSONArray().apply {
                members.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id); put("userId", m.userId); put("name", m.name)
                        put("role", m.role); put("joinedAtMs", m.joinedAtMs)
                        put("deleted", m.deleted); put("updatedAtMs", m.updatedAtMs)
                    })
                }
            })
            put("transactions", JSONArray().apply {
                transactions.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id); put("userId", t.userId); put("type", t.type); put("title", t.title)
                        put("amountPoisha", t.amountPoisha); put("categoryId", t.categoryId)
                        put("subcategory", t.subcategory); put("accountId", t.accountId)
                        put("toAccountId", t.toAccountId); put("memberName", t.memberName)
                        put("paymentMethod", t.paymentMethod); put("dateMs", t.dateMs)
                        put("description", t.description); put("itemsSummary", t.itemsSummary)
                        put("receiptUri", t.receiptUri)
                        put("recurring", t.recurring); put("deleted", t.deleted)
                        put("createdBy", t.createdBy); put("updatedAtMs", t.updatedAtMs)
                    })
                }
            })
            put("grocerySessions", JSONArray().apply {
                groceries.forEach { g ->
                    put(JSONObject().apply {
                        put("id", g.id); put("title", g.title); put("shopName", g.shopName)
                        put("purchasedBy", g.purchasedBy); put("accountId", g.accountId)
                        put("dateMs", g.dateMs); put("totalPoisha", g.totalPoisha)
                        put("itemCount", g.itemCount); put("itemsJson", g.itemsJson); put("notes", g.notes)
                        put("deleted", g.deleted); put("updatedAtMs", g.updatedAtMs)
                    })
                }
            })
            put("priceHistory", JSONArray().apply {
                priceHistory.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id); put("productName", p.productName); put("category", p.category)
                        put("unit", p.unit); put("unitPricePoisha", p.unitPricePoisha)
                        put("quantity", p.quantity); put("shopName", p.shopName)
                        put("dateMs", p.dateMs); put("updatedAtMs", p.updatedAtMs)
                    })
                }
            })
            put("budgets", JSONArray().apply {
                budgets.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id); put("categoryId", b.categoryId)
                        put("monthKey", b.monthKey); put("limitPoisha", b.limitPoisha)
                        put("deleted", b.deleted); put("updatedAtMs", b.updatedAtMs)
                    })
                }
            })
            put("savingsGoals", JSONArray().apply {
                goals.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id); put("name", s.name); put("targetPoisha", s.targetPoisha)
                        put("currentPoisha", s.currentPoisha); put("targetDateMs", s.targetDateMs)
                        put("notes", s.notes); put("deleted", s.deleted); put("updatedAtMs", s.updatedAtMs)
                    })
                }
            })
            put("savingsContributions", JSONArray().apply {
                savingsContributions.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id); put("goalId", c.goalId); put("accountId", c.accountId)
                        put("amountPoisha", c.amountPoisha); put("dateMs", c.dateMs); put("note", c.note)
                    })
                }
            })
            put("debts", JSONArray().apply {
                debts.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id); put("direction", d.direction); put("personName", d.personName)
                        put("principalPoisha", d.principalPoisha); put("paidPrincipalPoisha", d.paidPrincipalPoisha)
                        put("paidInterestPoisha", d.paidInterestPoisha); put("dateMs", d.dateMs)
                        put("dueDateMs", d.dueDateMs); put("notes", d.notes)
                        put("deleted", d.deleted); put("updatedAtMs", d.updatedAtMs)
                    })
                }
            })
            put("debtPayments", JSONArray().apply {
                debtPayments.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id); put("debtId", p.debtId); put("principalPoisha", p.principalPoisha)
                        put("interestPoisha", p.interestPoisha); put("accountId", p.accountId)
                        put("dateMs", p.dateMs); put("note", p.note)
                    })
                }
            })
            put("bills", JSONArray().apply {
                bills.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id); put("title", b.title); put("category", b.category)
                        put("amountPoisha", b.amountPoisha); put("dueDateMs", b.dueDateMs)
                        put("schedule", b.schedule); put("paid", b.paid); put("lastPaidMs", b.lastPaidMs)
                        put("accountId", b.accountId); put("notes", b.notes)
                        put("deleted", b.deleted); put("updatedAtMs", b.updatedAtMs)
                    })
                }
            })
            put("notifications", JSONArray().apply {
                notifications.forEach { n ->
                    put(JSONObject().apply {
                        put("id", n.id); put("title", n.title); put("message", n.message)
                        put("type", n.type); put("createdAtMs", n.createdAtMs); put("read", n.read)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun exportFullBackupJson(
        context: Context,
        familyId: String,
        familyName: String,
        accounts: List<AccountEntity>,
        members: List<FamilyMemberEntity>,
        transactions: List<TransactionEntity>,
        groceries: List<GrocerySessionEntity>,
        budgets: List<BudgetEntity>,
        goals: List<SavingsGoalEntity>,
        debts: List<DebtEntity>,
        bills: List<BillEntity>,
        priceHistory: List<PriceHistoryEntity> = emptyList(),
        savingsContributions: List<SavingsContributionEntity> = emptyList(),
        debtPayments: List<DebtPaymentEntity> = emptyList(),
        notifications: List<AppNotificationEntity> = emptyList(),
        settings: UserPrefs? = null
    ): File {
        val file = File(exportDir(context), "family_finance_backup.json")
        val json = buildFullBackupJsonString(
            familyId, familyName, accounts, members, transactions,
            groceries, priceHistory, budgets, goals, savingsContributions,
            debts, debtPayments, bills, notifications, settings
        )
        file.writeText(json, Charsets.UTF_8)
        return file
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Unable to open destination file")
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Unable to open selected file")
    }
}
