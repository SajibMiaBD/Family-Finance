package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FiberNew
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.core.FinanceFormat
import com.example.data.local.PreferencesStore
import kotlinx.coroutines.delay
import com.example.ui.components.FinanceCard
import com.example.ui.theme.financeColors
import com.example.viewmodel.DataChoicePrompt

@Composable
fun FamilySetupScreen(
    isBusy: Boolean,
    errorMsg: String?,
    onCreateFamily: (String) -> Unit,
    onJoinFamily: (String) -> Unit
) {
    var familyName by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "আপনার পরিবার শুরু করুন",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "নতুন পরিবার তৈরি করুন অথবা আমন্ত্রণ কোড দিয়ে যুক্ত হন",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))

            FinanceCard {
                Icon(Icons.Outlined.Home, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                Spacer(Modifier.height(8.dp))
                Text("নতুন পরিবার তৈরি করুন", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = familyName,
                    onValueChange = { familyName = it },
                    label = { Text("পরিবারের নাম (যেমন: রহমান পরিবার)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("family_name_input")
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { onCreateFamily(familyName.ifBlank { "আমাদের পরিবার" }) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_family_button")
                ) {
                    if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    else Text("পরিবার তৈরি করুন")
                }
            }

            Spacer(Modifier.height(16.dp))

            FinanceCard {
                Icon(Icons.Outlined.GroupAdd, contentDescription = null, tint = MaterialTheme.financeColors.balance, modifier = Modifier.size(30.dp))
                Spacer(Modifier.height(8.dp))
                Text("বিদ্যমান পরিবারে যুক্ত হন", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = inviteCode,
                    onValueChange = { inviteCode = it.uppercase() },
                    label = { Text("আমন্ত্রণ কোড (যেমন: FF12AB34)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("invite_code_input")
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { if (inviteCode.isNotBlank()) onJoinFamily(inviteCode) },
                    enabled = !isBusy && inviteCode.length >= 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("join_family_button")
                ) {
                    Text("কোড দিয়ে যুক্ত হন")
                }
            }

            if (errorMsg != null) {
                Spacer(Modifier.height(12.dp))
                Text(errorMsg, color = MaterialTheme.financeColors.expense, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }
    }
}

private enum class PinLockStep {
    LOCKED,
    RECOVERY_VERIFY,
    RECOVERY_SET_NEW_PIN
}

@Composable
fun PinLockScreen(
    isBn: Boolean,
    recoveryEmail: String = "",
    signedInEmail: String = "",
    onVerify: (String) -> Boolean,
    onResetPinWithVerifiedEmail: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val targetRecoveryEmail = remember(recoveryEmail, signedInEmail) {
        PreferencesStore.normalizeEmail(recoveryEmail.ifBlank { signedInEmail })
    }

    var step by remember { mutableStateOf(PinLockStep.LOCKED) }
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var cooldownSeconds by remember { mutableIntStateOf(0) }

    var verifying by remember { mutableStateOf(false) }
    var recoveryError by remember { mutableStateOf<String?>(null) }

    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var resetError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds -= 1
        }
    }

    BackHandler(enabled = step != PinLockStep.LOCKED) {
        step = PinLockStep.LOCKED
        recoveryError = null
        resetError = null
        newPin = ""
        confirmPin = ""
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (step) {
                PinLockStep.LOCKED -> {
                    Icon(
                        Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (isBn) "পিন দিয়ে আনলক করুন" else "Enter PIN to Unlock",
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    OutlinedTextField(
                        value = pin,
                        onValueChange = {
                            if (it.length <= 6 && it.all(Char::isDigit)) {
                                pin = it
                                wrong = false
                            }
                        },
                        label = { Text(if (isBn) "৪-৬ ডিজিটের পিন" else "4-6 digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        isError = wrong,
                        enabled = cooldownSeconds == 0,
                        modifier = Modifier.fillMaxWidth().testTag("pin_lock_input")
                    )
                    if (cooldownSeconds > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (isBn) "অনেকবার ভুল পিন দেওয়া হয়েছে। $cooldownSeconds সেকেন্ড পর আবার চেষ্টা করুন।"
                            else "Too many wrong attempts. Try again in ${cooldownSeconds}s.",
                            color = MaterialTheme.financeColors.expense,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    } else if (wrong) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (isBn) "ভুল পিন! আবার চেষ্টা করুন।" else "Incorrect PIN. Try again.",
                            color = MaterialTheme.financeColors.expense,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = {
                            if (cooldownSeconds == 0) {
                                if (onVerify(pin)) {
                                    failedAttempts = 0
                                } else {
                                    wrong = true
                                    pin = ""
                                    failedAttempts += 1
                                    if (failedAttempts >= 5) {
                                        cooldownSeconds = 30
                                        failedAttempts = 0
                                    }
                                }
                            }
                        },
                        enabled = pin.length >= 4 && cooldownSeconds == 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pin_unlock_button")
                    ) {
                        Text(if (isBn) "আনলক করুন" else "Unlock")
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            wrong = false
                            recoveryError = null
                            step = PinLockStep.RECOVERY_VERIFY
                        },
                        modifier = Modifier.height(48.dp).testTag("forgot_pin_button")
                    ) {
                        Icon(
                            Icons.Outlined.LockReset,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isBn) "পিন ভুলে গেছেন?" else "Forgot PIN?",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                PinLockStep.RECOVERY_VERIFY -> {
                    Icon(
                        Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (isBn) "পিন পুনরুদ্ধার করুন" else "Recover Your PIN",
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    if (targetRecoveryEmail.isNotBlank()) {
                        val masked = PreferencesStore.maskEmail(targetRecoveryEmail)
                        Text(
                            text = if (isBn) {
                                "আপনার সংরক্ষিত Gmail ($masked) Google দিয়ে যাচাই করুন। যাচাই সম্পন্ন হলেই নতুন পিন সেট করতে পারবেন—আগের কোনো হিসাব বা ডেটা মুছে যাবে না।"
                            } else {
                                "Verify your saved Gmail ($masked) with Google to set a new PIN. All your existing data will stay intact."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        FinanceCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Email,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        if (isBn) "রিকভারি Gmail" else "Recovery Gmail",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        masked,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        if (recoveryError != null) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                recoveryError!!,
                                color = MaterialTheme.financeColors.expense,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = {
                                verifying = true
                                recoveryError = null
                                verifyGoogleAccountForRecovery(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onVerifiedEmail = { verified ->
                                        verifying = false
                                        if (verified == targetRecoveryEmail) {
                                            recoveryError = null
                                            resetError = null
                                            newPin = ""
                                            confirmPin = ""
                                            step = PinLockStep.RECOVERY_SET_NEW_PIN
                                        } else {
                                            recoveryError = if (isBn) {
                                                "নির্বাচিত Gmail টি সংরক্ষিত রিকভারি Gmail এর সাথে মিলছে না। অনুগ্রহ করে সঠিক Gmail নির্বাচন করুন।"
                                            } else {
                                                "Selected Gmail does not match the saved recovery Gmail."
                                            }
                                        }
                                    },
                                    onError = { err ->
                                        verifying = false
                                        recoveryError = if (isBn) {
                                            "যাচাই ব্যর্থ হয়েছে: $err"
                                        } else {
                                            "Verification failed: $err"
                                        }
                                    },
                                    onCancelled = {
                                        verifying = false
                                    }
                                )
                            },
                            enabled = !verifying,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("verify_recovery_gmail_button")
                        ) {
                            if (verifying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(if (isBn) "Google দিয়ে Gmail যাচাই করুন" else "Verify Gmail with Google")
                            }
                        }
                    } else {
                        Text(
                            text = if (isBn) {
                                "এই পিন লকের সাথে কোনো রিকভারি Gmail এখনো যুক্ত করা হয়নি। পিন দিয়ে আনলক করার পর সেটিংস থেকে রিকভারি Gmail যুক্ত করে নিন।"
                            } else {
                                "No recovery Gmail is linked to this PIN yet. Once unlocked, add a recovery Gmail in Settings."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            recoveryError = null
                            step = PinLockStep.LOCKED
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("recovery_back_button")
                    ) {
                        Text(if (isBn) "ফিরে যান" else "Back to PIN")
                    }
                }

                PinLockStep.RECOVERY_SET_NEW_PIN -> {
                    Icon(
                        Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.financeColors.income,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isBn) "Gmail যাচাই সফল হয়েছে" else "Gmail Verified",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.financeColors.income,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isBn) "নতুন পিন সেট করুন (আগের সব ডেটা অক্ষত থাকবে)" else "Set a new PIN (all data stays intact)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = {
                            if (it.length <= 6 && it.all(Char::isDigit)) {
                                newPin = it
                                resetError = null
                            }
                        },
                        label = { Text(if (isBn) "নতুন ৪-৬ ডিজিটের পিন" else "New 4-6 digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("recovery_new_pin_input")
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = {
                            if (it.length <= 6 && it.all(Char::isDigit)) {
                                confirmPin = it
                                resetError = null
                            }
                        },
                        label = { Text(if (isBn) "নতুন পিন নিশ্চিত করুন" else "Confirm new PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("recovery_confirm_pin_input")
                    )
                    if (resetError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            resetError!!,
                            color = MaterialTheme.financeColors.expense,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = {
                            when {
                                newPin.length !in 4..6 -> resetError = if (isBn) "৪ থেকে ৬ ডিজিটের সংখ্যা দিন" else "Enter a 4-6 digit PIN"
                                newPin != confirmPin -> resetError = if (isBn) "পিন দুটি মিলছে না" else "PINs do not match"
                                else -> onResetPinWithVerifiedEmail(newPin)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("recovery_save_pin_button")
                    ) {
                        Text(if (isBn) "নতুন পিন সংরক্ষণ ও আনলক করুন" else "Save New PIN & Unlock")
                    }
                }
            }
        }
    }
}

@Composable
fun DataChoiceDialog(
    prompt: DataChoicePrompt,
    isBn: Boolean,
    useBnNum: Boolean,
    onChooseOld: () -> Unit,
    onChooseNew: () -> Unit
) {
    val oldDateStr = "${FinanceFormat.formatDate(prompt.oldDataTimestampMs, isBn, useBnNum)} • ${FinanceFormat.formatTime(prompt.oldDataTimestampMs, useBnNum)}"
    val newDateStr = "${FinanceFormat.formatDate(prompt.newDataTimestampMs, isBn, useBnNum)} • ${FinanceFormat.formatTime(prompt.newDataTimestampMs, useBnNum)}"
    val oldCountStr = FinanceFormat.toLocalizedDigits(prompt.oldDataTxCount.toString(), useBnNum)
    val newCountStr = FinanceFormat.toLocalizedDigits(prompt.newDataTxCount.toString(), useBnNum)
    val newTotalStr = FinanceFormat.toLocalizedDigits(prompt.newDataTotalItems.toString(), useBnNum)

    AlertDialog(
        onDismissRequest = {},
        title = {
            Text(
                if (isBn) "কোন ডেটা ব্যবহার করবেন?" else "Choose Which Data to Keep",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (isBn) "সাইন-আউট করার আগের পুরাতন ডেটা এবং সাইন-আউট অবস্থায় সংরক্ষিত নতুন ডেটা দুটোই পাওয়া গেছে। একটি নির্বাচন করুন:"
                    else "Both your previous signed-in data and new data added while signed out were found. Select one:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Old Data card
                Card(
                    onClick = onChooseOld,
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.financeColors.balanceContainer),
                    modifier = Modifier.fillMaxWidth().testTag("choose_old_data_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.financeColors.balance)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isBn) "পুরাতন ডেটা (Old Data)" else "Old Data (Previous Backup)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.financeColors.balance
                            )
                        }
                        Text(
                            if (isBn) "তারিখ ও সময়: $oldDateStr" else "Saved: $oldDateStr",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            if (isBn) "${prompt.oldDataFamilyName} • $oldCountStr টি লেনদেন"
                            else "${prompt.oldDataFamilyName} • $oldCountStr transactions",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // New Data card
                Card(
                    onClick = onChooseNew,
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.financeColors.incomeContainer),
                    modifier = Modifier.fillMaxWidth().testTag("choose_new_data_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.FiberNew, contentDescription = null, tint = MaterialTheme.financeColors.income)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isBn) "নতুন ডেটা (New Data)" else "New Data (Added Offline)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.financeColors.income
                            )
                        }
                        Text(
                            if (isBn) "তারিখ ও সময়: $newDateStr" else "Updated: $newDateStr",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            if (isBn) "মোট $newTotalStr টি রেকর্ড ($newCountStr টি লেনদেন)"
                            else "$newTotalStr total records ($newCountStr transactions)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onChooseOld, modifier = Modifier.testTag("confirm_old_data_button")) {
                Text(if (isBn) "পুরাতন ডেটা" else "Use Old Data")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onChooseNew, modifier = Modifier.testTag("confirm_new_data_button")) {
                Text(if (isBn) "নতুন ডেটা" else "Use New Data")
            }
        }
    )
}

