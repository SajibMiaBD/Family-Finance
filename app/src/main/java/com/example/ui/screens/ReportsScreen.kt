package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ExportHelper
import com.example.core.FinanceCategories
import com.example.core.FinanceFormat
import com.example.data.local.AccountEntity
import com.example.data.local.PriceHistoryEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.ui.components.DateFilterRow
import com.example.ui.components.ExpenseCategoryPieChart
import com.example.ui.components.FinanceCard
import com.example.ui.components.IncomeExpenseBarChart
import com.example.ui.components.SmoothTrendLineChart
import com.example.ui.theme.financeColors
import com.example.viewmodel.AccountBalance
import com.example.viewmodel.DateRangeFilter
import com.example.viewmodel.FinanceCalculator

@Composable
fun ReportsScreen(
    prefs: UserPrefs,
    transactions: List<TransactionEntity>,
    accounts: List<AccountEntity>,
    accountBalances: List<AccountBalance>,
    savingsGoals: List<SavingsGoalEntity>,
    priceHistory: List<PriceHistoryEntity>
) {
    val context = LocalContext.current
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals
    val currency = prefs.currency

    var dateFilter by remember { mutableStateOf(DateRangeFilter.MONTH) }
    val (startMs, endMs) = remember(dateFilter) { FinanceCalculator.dateRangeBounds(dateFilter) }
    val filtered = remember(transactions, startMs, endMs) { FinanceCalculator.filterByDate(transactions, startMs, endMs) }

    val totalIncome = remember(filtered) { FinanceCalculator.totalIncome(filtered) }
    val totalExpense = remember(filtered) { FinanceCalculator.totalExpense(filtered) }
    val netFlow = totalIncome - totalExpense
    val totalSavings = remember(accountBalances) { FinanceCalculator.familyBalance(accountBalances) }
    val openingTotal = remember(accountBalances) { accountBalances.sumOf { it.account.openingBalancePoisha } }
    val byCat = remember(filtered) { FinanceCalculator.expenseByCategory(filtered) }
    val byMemberInc = remember(filtered) { FinanceCalculator.incomeByMember(filtered) }
    val byMemberExp = remember(filtered) { FinanceCalculator.expenseByMember(filtered) }
    val peakDay = remember(filtered) { FinanceCalculator.mostExpensiveDay(filtered) }
    val trend = remember(transactions, savingsGoals, openingTotal) { FinanceCalculator.computeMonthlyTrend(transactions, savingsGoals, 6, openingTotal) }
    val productComps = remember(priceHistory) { FinanceCalculator.compareProductPrices(priceHistory) }
    val accMap = remember(accounts) { accounts.associate { it.id to it.name } }

    val daysInRange = ((endMs - startMs) / 86_400_000L).coerceAtLeast(1L)
    val avgDailyExpense = totalExpense / daysInRange

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(if (isBn) "রিপোর্ট ও বিশ্লেষণ" else "Reports & Analytics", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            DateFilterRow(selected = dateFilter, isBn = isBn, onSelect = { dateFilter = it })
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportStatCard(if (isBn) "মোট আয়" else "Income", FinanceFormat.formatMoney(totalIncome, currency, useBnNum), MaterialTheme.financeColors.income, Modifier.weight(1f))
                ReportStatCard(if (isBn) "মোট খরচ" else "Expense", FinanceFormat.formatMoney(totalExpense, currency, useBnNum), MaterialTheme.financeColors.expense, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportStatCard(if (isBn) "নেট ক্যাশ ফ্লো" else "Net Cash Flow", FinanceFormat.formatMoney(netFlow, currency, useBnNum, showSign = true), MaterialTheme.financeColors.balance, Modifier.weight(1f))
                ReportStatCard(if (isBn) "দৈনিক গড় খরচ" else "Avg Daily", FinanceFormat.formatMoney(avgDailyExpense, currency, useBnNum), MaterialTheme.financeColors.warning, Modifier.weight(1f))
            }
        }

        // Highlights
        item {
            FinanceCard {
                Text(if (isBn) "গুরুত্বপূর্ণ তথ্য" else "Key Highlights", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                val topCat = byCat.firstOrNull()
                Text(
                    "${if (isBn) "সর্বোচ্চ খরচের খাত" else "Highest Category"}: ${topCat?.let { "${FinanceCategories.findById(it.first).label(isBn)} (${FinanceFormat.formatMoney(it.second, currency, useBnNum)})" } ?: "-"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "${if (isBn) "সবচেয়ে ব্যয়বহুল দিন" else "Most Expensive Day"}: ${peakDay?.let { "${FinanceFormat.formatShortDate(it.first, isBn, useBnNum)} (${FinanceFormat.formatMoney(it.second, currency, useBnNum)})" } ?: "-"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "${if (isBn) "মোট সঞ্চয়" else "Total Savings"}: ${FinanceFormat.formatMoney(totalSavings, currency, useBnNum)}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        // Export Actions (PDF with Bengali support, Excel, CSV)
        item {
            FinanceCard {
                Text(if (isBn) "রিপোর্ট এক্সপোর্ট করুন" else "Export Reports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val file = ExportHelper.exportPdf(
                                context,
                                prefs.activeFamilyName.ifBlank { "Family" },
                                dateFilter.label(isBn),
                                totalIncome, totalExpense, totalSavings,
                                filtered, accMap, isBn, useBnNum, currency
                            )
                            ExportHelper.shareFile(context, file, "application/pdf", if (isBn) "PDF শেয়ার করুন" else "Share PDF")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            val file = ExportHelper.exportExcelXml(context, filtered, accMap, isBn, useBnNum, currency)
                            ExportHelper.shareFile(context, file, "application/vnd.ms-excel", "Share Excel")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Excel", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            val file = ExportHelper.exportCsv(context, filtered, accMap, isBn, useBnNum, currency)
                            ExportHelper.shareFile(context, file, "text/csv", "Share CSV")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        item {
            FinanceCard {
                Text(if (isBn) "আয় বনাম খরচ চার্ট" else "Income vs Expense", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                IncomeExpenseBarChart(trend, isBn, useBnNum)
            }
        }

        item {
            FinanceCard {
                Text(if (isBn) "খাতভিত্তিক খরচ (Pie)" else "Category Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                ExpenseCategoryPieChart(byCat, isBn, useBnNum, currency)
            }
        }

        item {
            FinanceCard {
                Text(if (isBn) "মাসিক খরচের রেখাচিত্র" else "Monthly Expense Trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                SmoothTrendLineChart(
                    labels = trend.map { FinanceFormat.monthLabelShort(it.monthKey, isBn) },
                    values = trend.map { it.expensePoisha },
                    lineColor = MaterialTheme.financeColors.expense,
                    isBn = isBn
                )
            }
        }

        // Member-wise report
        if (byMemberInc.isNotEmpty() || byMemberExp.isNotEmpty()) {
            item {
                FinanceCard {
                    Text(if (isBn) "সদস্যভিত্তিক রিপোর্ট" else "Member-wise Report", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    val allNames = (byMemberInc.keys + byMemberExp.keys).distinct()
                    allNames.forEachIndexed { idx, mName ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(mName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "+${FinanceFormat.formatMoney(byMemberInc[mName] ?: 0L, currency, useBnNum)} / -${FinanceFormat.formatMoney(byMemberExp[mName] ?: 0L, currency, useBnNum)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (idx < allNames.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    }
                }
            }
        }

        // Account-wise report
        if (accountBalances.isNotEmpty()) {
            item {
                FinanceCard {
                    Text(if (isBn) "অ্যাকাউন্টভিত্তিক ব্যালেন্স" else "Account-wise Balances", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    accountBalances.forEachIndexed { idx, ab ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ab.account.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                FinanceFormat.formatMoney(ab.balancePoisha, currency, useBnNum),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.financeColors.balance
                            )
                        }
                        if (idx < accountBalances.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    }
                }
            }
        }

        if (productComps.isNotEmpty()) {
            item {
                FinanceCard {
                    Text(if (isBn) "পণ্যভিত্তিক সর্বশেষ দর" else "Product Price Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    productComps.take(10).forEach { p ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${p.productName} (${FinanceCategories.unitLabel(p.unit, isBn)})", style = MaterialTheme.typography.bodySmall)
                            Text(FinanceFormat.formatMoney(p.latestPricePoisha, currency, useBnNum), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun ReportStatCard(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    FinanceCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
    }
}
