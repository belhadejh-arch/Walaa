package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.wallet.CreateMerchantRequest
import com.example.wallet.CreateProgramRequest
import com.example.wallet.MerchantSummary
import com.example.wallet.AdjustCardRequest
import com.example.wallet.ProviderErrors
import com.example.wallet.WalletApi
import com.example.wallet.WalletCard
import com.example.wallet.WalletSettingsRequest
import com.example.wallet.walletRequest
import kotlinx.coroutines.launch

@Composable
fun WalletAdminScreen() {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<ProviderErrors?>(null) }
    var merchants by remember { mutableStateOf<List<MerchantSummary>>(emptyList()) }
    var adminCards by remember { mutableStateOf<List<WalletCard>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    var issuerId by remember { mutableStateOf("") }
    var passTypeId by remember { mutableStateOf("") }
    var teamId by remember { mutableStateOf("") }
    var publicUrl by remember { mutableStateOf("") }
    var merchantName by remember { mutableStateOf("") }
    var logoUrl by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var brandColor by remember { mutableStateOf("#176B5B") }
    var programName by remember { mutableStateOf("") }
    var programDescription by remember { mutableStateOf("") }
    var reward by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("100") }
    var cardType by remember { mutableStateOf("POINTS") }
    var selectedMerchant by remember { mutableStateOf<MerchantSummary?>(null) }
    var merchantMenu by remember { mutableStateOf(false) }
    var adjustmentReason by remember { mutableStateOf("") }

    fun refresh() {
        scope.launch {
            busy = true
            try {
                val current = walletRequest { WalletApi.walletStatus() }
                status = current
                issuerId = current.google.issuerId.orEmpty()
                passTypeId = current.apple.passTypeId.orEmpty()
                teamId = current.settings.appleTeamId
                publicUrl = current.settings.publicBaseUrl
                merchants = walletRequest { WalletApi.merchants() }
                adminCards = walletRequest { WalletApi.adminCards() }
                if (selectedMerchant == null) selectedMerchant = merchants.firstOrNull()
                message = null
            } catch (error: Exception) {
                message = walletMessage(error)
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("إعدادات Google وApple Wallet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("لا تُدخل مفاتيح أو شهادات خاصة هنا؛ تُحفظ في Secrets على الخادم فقط.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = { refresh() }, enabled = !busy) {
                    androidx.compose.material3.Icon(Icons.Default.Refresh, contentDescription = "تحديث الحالة")
                }
            }
        }

        if (busy) item { CircularProgressIndicator() }
        if (!message.isNullOrBlank()) item { StatusMessage(message!!) }

        status?.let { providers ->
            item { ProviderCard("Google Wallet", providers.google.configured, "Issuer ID: ${providers.google.issuerId.ifBlank { "غير مضبوط" }}") {
                StatusLine("بيانات اعتماد Service Account", providers.google.authenticationConfigured == true)
                StatusLine("Issuer ID", providers.google.issuerConfigured == true)
                val publishing = providers.google.publishing
                Text(
                    if (publishing == null || publishing.total == 0) "حالة النشر: لا توجد فئات بعد."
                    else "حالة النشر: ${publishing.approved}/${publishing.total} فئة معتمدة، ${publishing.underReview} قيد المراجعة.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (providers.google.lastErrors.isNotEmpty()) {
                    Text("آخر أخطاء Google", fontWeight = FontWeight.Bold)
                    providers.google.lastErrors.take(5).forEach { Text("${it.operation}: ${it.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            } }
            item { ProviderCard("Apple Wallet", providers.apple.configured, "Pass Type ID: ${providers.apple.passTypeId.orEmpty().ifBlank { "غير مضبوط" }}") {
                StatusLine("شهادة التوقيع", providers.apple.certificateConfigured == true)
                StatusLine("الشهادة صالحة وغير منتهية", providers.apple.certificateValid == true)
                Text("انتهاء الشهادة: ${providers.apple.certificateExpiresAt ?: "غير متاحة"}", style = MaterialTheme.typography.bodySmall)
                StatusLine("بيانات APNs", providers.apple.apnsConfigured == true)
                Text("بيئة APNs: ${providers.apple.apnsEnvironment ?: "sandbox"}", style = MaterialTheme.typography.bodySmall)
                if (providers.apple.lastErrors.isNotEmpty()) {
                    Text("آخر أخطاء Apple", fontWeight = FontWeight.Bold)
                    providers.apple.lastErrors.take(5).forEach { Text("${it.operation}: ${it.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            } }
        }

        item {
            SectionCard("معرّفات التكامل العامة") {
                OutlinedTextField(issuerId, { issuerId = it }, label = { Text("Google Wallet Issuer ID") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(passTypeId, { passTypeId = it }, label = { Text("Apple Pass Type ID") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(teamId, { teamId = it }, label = { Text("Apple Team ID") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(publicUrl, { publicUrl = it }, label = { Text("رابط HTTPS العام لخادم Wallet") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                status = walletRequest {
                                    WalletApi.saveWalletSettings(
                                        WalletSettingsRequest(issuerId.trim(), passTypeId.trim(), teamId.trim(), publicUrl.trim())
                                    )
                                }
                                message = "حُفظت المعرّفات العامة. لم تُحفظ أي بيانات اعتماد خاصة داخل التطبيق."
                            } catch (error: Exception) {
                                message = walletMessage(error)
                            } finally {
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("حفظ الإعدادات العامة") }
            }
        }

        item {
            SectionCard("تحديث بطاقات الزبائن") {
                Text("تُحفظ كل عملية في قاعدة البيانات، ثم تُحدّث Google Wallet وتُرسل إشعار APNs عند توفرهما.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    adjustmentReason,
                    { adjustmentReason = it },
                    label = { Text("سبب تعديل النقاط أو الزيارة") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                if (adminCards.isEmpty()) {
                    Text("لا توجد بطاقات حقيقية بعد.")
                } else {
                    adminCards.forEach { card ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(10.dp)) {
                            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${card.merchantName} • ${card.customerName}", fontWeight = FontWeight.Bold)
                                Text("النقاط ${card.currentPoints} • الأختام ${card.currentStamps}/${card.maxGoal} • الزيارات ${card.totalVisits}", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        enabled = !busy && adjustmentReason.isNotBlank(),
                                        onClick = {
                                            scope.launch {
                                                busy = true
                                                try {
                                                    walletRequest { WalletApi.adjustCard(card.id, AdjustCardRequest("ADD_POINTS", 10, adjustmentReason.trim())) }
                                                    adminCards = walletRequest { WalletApi.adminCards() }
                                                    message = "حُدّث رصيد النقاط وسُجلت العملية."
                                                } catch (error: Exception) {
                                                    message = walletMessage(error)
                                                } finally {
                                                    busy = false
                                                }
                                            }
                                        }
                                    ) { Text("+10 نقاط") }
                                    OutlinedButton(
                                        enabled = !busy && adjustmentReason.isNotBlank(),
                                        onClick = {
                                            scope.launch {
                                                busy = true
                                                try {
                                                    walletRequest { WalletApi.adjustCard(card.id, AdjustCardRequest("RECORD_VISIT", 1, adjustmentReason.trim())) }
                                                    adminCards = walletRequest { WalletApi.adminCards() }
                                                    message = "سُجلت الزيارة. راجع حالة التكامل لأي فشل في تحديث المحافظ."
                                                } catch (error: Exception) {
                                                    message = walletMessage(error)
                                                } finally {
                                                    busy = false
                                                }
                                            }
                                        }
                                    ) { Text("+1 زيارة") }
                                    OutlinedButton(
                                        enabled = !busy,
                                        onClick = {
                                            scope.launch {
                                                busy = true
                                                try {
                                                    walletRequest { WalletApi.refreshQr(card.id) }
                                                    adminCards = walletRequest { WalletApi.adminCards() }
                                                    message = "تم إنشاء رمز QR جديد. راجع حالة التكامل إذا لم يتحدث pass مرتبط."
                                                } catch (error: Exception) {
                                                    message = walletMessage(error)
                                                } finally {
                                                    busy = false
                                                }
                                            }
                                        }
                                    ) { Text("تحديث QR") }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        try {
                            walletRequest { WalletApi.testGoogle() }
                            status = walletRequest { WalletApi.walletStatus() }
                            message = "نجح اتصال Google API والتحقق من صلاحية الـ Issuer ID."
                        } catch (error: Exception) {
                            status = runCatching { walletRequest { WalletApi.walletStatus() } }.getOrNull() ?: status
                            message = walletMessage(error)
                        } finally {
                            busy = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("اختبار اتصال Google Wallet") }
        }

        item {
            SectionCard("أسرار الخادم المطلوبة") {
                Text("أضف القيم من لوحة Secrets في Replit. لا تضعها في التطبيق أو قاعدة البيانات.", style = MaterialTheme.typography.bodySmall)
                Text("FIREBASE_SERVICE_ACCOUNT_JSON", style = MaterialTheme.typography.labelMedium)
                Text("GOOGLE_WALLET_SERVICE_ACCOUNT_JSON", style = MaterialTheme.typography.labelMedium)
                Text("APPLE_SIGNER_CERT_PEM وAPPLE_SIGNER_KEY_PEM وAPPLE_WWDR_CERT_PEM", style = MaterialTheme.typography.labelMedium)
                Text("APPLE_SIGNER_KEY_PASSPHRASE وAPPLE_APNS_KEY_P8 وAPPLE_APNS_KEY_ID", style = MaterialTheme.typography.labelMedium)
                Text("APPLE_APNS_ENVIRONMENT: sandbox للاختبار، production للنشر", style = MaterialTheme.typography.labelMedium)
                Text("لن تتاح أزرار الإضافة قبل اكتمال الإعداد. لا نعرض نجاحاً وهمياً.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }

        item {
            OutlinedButton(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        try {
                            walletRequest { WalletApi.syncGoogleClasses() }
                            message = "اكتملت محاولة مزامنة الفئات. راجع حالة المراجعة والأخطاء أعلاه."
                            status = walletRequest { WalletApi.walletStatus() }
                        } catch (error: Exception) {
                            message = walletMessage(error)
                        } finally {
                            busy = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("إنشاء أو تحديث فئات Google Wallet") }
        }

        item {
            SectionCard("تسجيل تاجر حقيقي") {
                OutlinedTextField(merchantName, { merchantName = it }, label = { Text("اسم المحل") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(logoUrl, { logoUrl = it }, label = { Text("رابط شعار المحل الحقيقي بصيغة HTTPS") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(phone, { phone = it }, label = { Text("رقم التواصل") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(email, { email = it }, label = { Text("البريد") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(address, { address = it }, label = { Text("العنوان") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(brandColor, { brandColor = it }, label = { Text("لون الهوية بصيغة #RRGGBB") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(
                    enabled = !busy && merchantName.isNotBlank() && logoUrl.startsWith("https://"),
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val merchant = walletRequest {
                                    WalletApi.createMerchant(CreateMerchantRequest(merchantName.trim(), logoUrl.trim(), phone.trim(), email.trim(), address.trim(), brandColor.trim()))
                                }
                                merchants = walletRequest { WalletApi.merchants() }
                                selectedMerchant = merchants.firstOrNull { it.id == merchant.id }
                                merchantName = ""
                                logoUrl = ""
                                phone = ""
                                email = ""
                                address = ""
                                message = "حُفظ التاجر في قاعدة البيانات."
                            } catch (error: Exception) {
                                message = walletMessage(error)
                            } finally {
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("حفظ التاجر") }
            }
        }

        item {
            SectionCard("إنشاء برنامج ولاء حقيقي") {
                if (merchants.isEmpty()) {
                    Text("سجّل تاجراً أولاً لإنشاء برنامج مرتبط به.")
                } else {
                    OutlinedButton(onClick = { merchantMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedMerchant?.name ?: "اختر تاجراً")
                    }
                    DropdownMenu(expanded = merchantMenu, onDismissRequest = { merchantMenu = false }) {
                        merchants.forEach { merchant ->
                            DropdownMenuItem(text = { Text(merchant.name) }, onClick = {
                                selectedMerchant = merchant
                                merchantMenu = false
                            })
                        }
                    }
                }
                OutlinedTextField(programName, { programName = it }, label = { Text("اسم البرنامج") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(programDescription, { programDescription = it }, label = { Text("الوصف") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(reward, { reward = it }, label = { Text("المكافأة") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(goal, { goal = it }, label = { Text("هدف النقاط أو الزيارات") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("POINTS", "STAMP").forEach { type ->
                        OutlinedButton(onClick = { cardType = type }) { Text(if (type == "POINTS") "نقاط" else "زيارات") }
                    }
                }
                Button(
                    enabled = !busy && selectedMerchant != null && programName.isNotBlank() && goal.toIntOrNull() != null,
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                walletRequest {
                                    WalletApi.createProgram(
                                        CreateProgramRequest(
                                            selectedMerchant!!.id,
                                            programName.trim(),
                                            programDescription.trim(),
                                            cardType,
                                            reward.trim(),
                                            goal.toInt()
                                        )
                                    )
                                }
                                programName = ""
                                programDescription = ""
                                reward = ""
                                message = "حُفظ البرنامج. يستطيع الزبائن الانضمام بعد تسجيل الدخول."
                            } catch (error: Exception) {
                                message = walletMessage(error)
                            } finally {
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("إنشاء البرنامج") }
            }
        }
    }
}

@Composable
private fun ProviderCard(title: String, configured: Boolean, subtitle: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
            StatusLine(if (configured) "التكامل مهيأ" else "التكامل غير مفعّل", configured)
            content()
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun StatusLine(label: String, ready: Boolean) {
    Text(
        text = "${if (ready) "✓" else "•"} $label",
        color = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun StatusMessage(message: String) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(10.dp)) {
        Text(message, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onTertiaryContainer)
    }
}

private fun walletMessage(error: Exception): String {
    val http = error as? retrofit2.HttpException
    val code = http?.code()
    val responseMessage = runCatching {
        org.json.JSONObject(http?.response()?.errorBody()?.string().orEmpty()).optString("error")
    }.getOrNull()
    return when {
        code == 401 -> "انتهت الجلسة. سجّل الدخول مرة أخرى."
        code == 403 -> "هذا الإجراء متاح للمسؤول الرئيسي فقط."
        code == 409 -> "فئة Google Wallet قيد المراجعة ولم يُصدر رابط الإضافة بعد."
        code == 503 -> responseMessage?.takeIf { it.isNotBlank() } ?: "التكامل غير مفعّل. لم تُضف أي بطاقة."
        !responseMessage.isNullOrBlank() -> responseMessage
        else -> error.message ?: "تعذر الاتصال بخادم Wallet."
    }
}
