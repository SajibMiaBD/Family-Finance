package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.FinanceCategories
import com.example.core.FinanceFormat
import com.example.data.ai.ParsedTransactionDraft
import com.example.data.local.AccountEntity
import com.example.data.local.UserPrefs
import com.example.ui.components.FinanceCard
import com.example.ui.theme.financeColors
import com.example.viewmodel.AiUiState

@Composable
fun AiAssistantScreen(
    prefs: UserPrefs,
    aiState: AiUiState,
    accounts: List<AccountEntity>,
    isOnline: Boolean = true,
    onAskQuestion: (String) -> Unit,
    onParseTransaction: (String) -> Unit,
    onConfirmDraft: (ParsedTransactionDraft, String) -> Unit,
    onCancelDraft: () -> Unit
) {
    val isBn = prefs.language == "bn"
    val useBnNum = prefs.bengaliNumerals
    val currency = prefs.currency

    var tabIndex by remember { mutableIntStateOf(0) }
    var inputText by remember { mutableStateOf("") }
    var voiceEntryText by remember { mutableStateOf("") }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                voiceEntryText = spoken
                onParseTransaction(spoken)
            }
        }
    }

    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_ai_assistant_1798393756297) else null

    val quickPrompts = if (isBn) listOf(
        "বর্তমানে আলু কত টাকা কেজি?",
        "এই মাসে মোট কত টাকা খরচ হয়েছে?",
        "কোন খাতে সবচেয়ে বেশি টাকা খরচ হয়েছে?",
        "গত মাসের তুলনায় খরচ কত বেড়েছে বা কমেছে?",
        "আমার পরিবারের জন্য বাজেট পরামর্শ দাও"
    ) else listOf(
        "Current potato price per kg?",
        "How much did we spend this month?",
        "Which category has the highest spending?",
        "Compare this month vs last month expenses",
        "Give me budget & savings suggestions"
    )
    val uriHandler = LocalUriHandler.current

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text(if (isBn) "AI পরামর্শ" else "Financial Q&A") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text(if (isBn) "ভয়েস এন্ট্রি" else "Voice Entry") })
        }

        if (tabIndex == 0) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                // Header card
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = R.drawable.img_ai_assistant_1798393756297,
                        contentDescription = "AI Assistant",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(46.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                if (isBn) "AI আর্থিক সহায়ক" else "AI Financial Assistant",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isOnline) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.testTag("ai_mode_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isOnline) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                        tint = if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (isOnline) {
                                            if (isBn) "অনলাইন" else "Online"
                                        } else {
                                            if (isBn) "অফলাইন" else "Offline"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (isOnline) {
                                if (isBn) "অ্যাপের হিসাব + ইন্টারনেট বাজারদর থেকে উত্তর দেয়" else "Grounded in app ledger + live web search"
                            } else {
                                if (isBn) "শুধু অ্যাপে থাকা ডেটা থেকে উত্তর দেয়" else "Answering from saved app data only"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    items(quickPrompts) { prompt ->
                        SuggestionChip(onClick = { onAskQuestion(prompt) }, label = { Text(prompt, style = MaterialTheme.typography.labelSmall) })
                    }
                }

                val listState = rememberLazyListState()
                LaunchedEffect(aiState.messages.size, aiState.streamingText.length, aiState.isLoading) {
                    val lastIdx = aiState.messages.size +
                        (if (aiState.streamingText.isNotBlank()) 1 else 0) +
                        (if (aiState.isLoading) 1 else 0) - 1
                    if (lastIdx >= 0) {
                        listState.animateScrollToItem(lastIdx)
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(aiState.messages) { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth(0.88f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (msg.isUser) AnnotatedString(msg.text) else formatAiText(msg.text),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (!msg.isUser && msg.isOffline) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (isBn) "অফলাইন • অ্যাপের ডেটা থেকে উত্তর" else "Offline • Answered from app data",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!msg.isUser && msg.sources.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = if (isBn) "অনলাইন সূত্র:" else "Sources:",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(msg.sources) { src ->
                                                SuggestionChip(
                                                    onClick = { runCatching { uriHandler.openUri(src.url) } },
                                                    icon = {
                                                        Icon(
                                                            Icons.Outlined.Public,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            src.title.take(28),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            maxLines = 1
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (aiState.streamingText.isNotBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth(0.88f)
                            ) {
                                Text(
                                    text = formatAiText(aiState.streamingText),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                    if (aiState.isLoading) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.CenterStart) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isBn) "বিশ্লেষণ করা হচ্ছে..." else "Analyzing...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    if (aiState.error != null) {
                        item {
                            Text(aiState.error, color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text(if (isBn) "আপনার প্রশ্ন লিখুন..." else "Ask about your finances...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("ai_question_input")
                    )
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onAskQuestion(inputText.trim())
                                inputText = ""
                            }
                        },
                        enabled = !aiState.isLoading && inputText.isNotBlank(),
                        modifier = Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary, CircleShape).testTag("ai_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        } else {
            // Voice & Natural Language Transaction Entry with mandatory Confirmation Card
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    FinanceCard {
                        Text(if (isBn) "ভয়েস বা বাক্য দিয়ে হিসাব লিখুন" else "Voice or Natural Language Entry", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (isBn) "উদাহরণ: \"আজ বাজারে ৫ কেজি চাল কিনেছি ৩২৫ টাকায়।\"" else "Example: \"Bought 5 kg rice today for 325 taka.\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = voiceEntryText,
                            onValueChange = { voiceEntryText = it },
                            label = { Text(if (isBn) "এখানে লিখুন বা বলুন" else "Type or speak") },
                            modifier = Modifier.fillMaxWidth().testTag("ai_voice_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isBn) "bn-BD" else "en-US")
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, if (isBn) "লেনদেনের কথা বলুন..." else "Speak your transaction...")
                                    }
                                    runCatching { voiceLauncher.launch(intent) }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Mic, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBn) "কণ্ঠে বলুন" else "Speak")
                            }
                            Button(
                                onClick = { onParseTransaction(voiceEntryText.trim()) },
                                enabled = !aiState.isExtracting && voiceEntryText.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (aiState.isExtracting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                else Text(if (isBn) "বিশ্লেষণ করুন" else "Extract")
                            }
                        }
                    }
                }

                aiState.error?.let { err ->
                    item {
                        Text(err, color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall)
                    }
                }

                aiState.pendingDraft?.let { draft ->
                    item {
                        FinanceCard {
                            Text(if (isBn) "সংরক্ষণের আগে নিশ্চিত করুন" else "Confirm Before Saving", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp))
                            Text("${if (isBn) "ধরন" else "Type"}: ${draft.type}", style = MaterialTheme.typography.bodyMedium)
                            Text("${if (isBn) "শিরোনাম" else "Title"}: ${draft.title}", style = MaterialTheme.typography.bodyMedium)
                            Text("${if (isBn) "খাত" else "Category"}: ${FinanceCategories.findById(draft.categoryId).label(isBn)}", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${if (isBn) "পরিমাণ" else "Amount"}: ${FinanceFormat.formatMoney((draft.amountTaka * 100).toLong(), currency, useBnNum)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (draft.type == "INCOME") MaterialTheme.financeColors.income else MaterialTheme.financeColors.expense
                            )
                            if (draft.productName.isNotBlank()) {
                                val unitPrice = if (draft.quantity > 0) (draft.amountTaka / draft.quantity) else draft.amountTaka
                                Text(
                                    "${if (isBn) "পণ্য" else "Product"}: ${draft.productName} • ${draft.quantity} ${FinanceCategories.unitLabel(draft.unit, isBn)} • ${if (isBn) "একক দর" else "Unit"}: ${FinanceFormat.formatMoney((unitPrice * 100).toLong(), currency, useBnNum)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = onCancelDraft, modifier = Modifier.weight(1f)) {
                                    Text(if (isBn) "বাতিল" else "Cancel")
                                }
                                Button(
                                    onClick = {
                                        onConfirmDraft(draft, accounts.firstOrNull()?.id.orEmpty())
                                        voiceEntryText = ""
                                    },
                                    enabled = draft.amountTaka > 0.0,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isBn) "নিশ্চিত ও সংরক্ষণ" else "Confirm & Save")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatAiText(raw: String): AnnotatedString = buildAnnotatedString {
    val lines = raw.lines()
    lines.forEachIndexed { lineIdx, rawLine ->
        val normalizedLine = rawLine.trimStart().let { trimmed ->
            when {
                trimmed.startsWith("* ") -> "• " + trimmed.drop(2)
                trimmed.startsWith("- ") -> "• " + trimmed.drop(2)
                trimmed.startsWith("### ") -> trimmed.drop(4)
                trimmed.startsWith("## ") -> trimmed.drop(3)
                trimmed.startsWith("# ") -> trimmed.drop(2)
                else -> rawLine
            }
        }
        var idx = 0
        while (idx < normalizedLine.length) {
            val boldStart = normalizedLine.indexOf("**", idx)
            if (boldStart < 0) {
                append(normalizedLine.substring(idx).replace("*", ""))
                break
            }
            val boldEnd = normalizedLine.indexOf("**", boldStart + 2)
            if (boldEnd < 0) {
                append(normalizedLine.substring(idx).replace("**", ""))
                break
            }
            if (boldStart > idx) {
                append(normalizedLine.substring(idx, boldStart))
            }
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(normalizedLine.substring(boldStart + 2, boldEnd))
            }
            idx = boldEnd + 2
        }
        if (lineIdx < lines.lastIndex) append('\n')
    }
}
