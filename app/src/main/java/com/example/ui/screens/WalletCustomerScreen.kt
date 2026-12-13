package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.wallet.WalletCard
import com.example.wallet.WalletProgram
import com.example.wallet.WalletTransaction
import coil.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter

@Composable
fun WalletCustomerScreen(
    customerName: String,
    cards: List<WalletCard>,
    programs: List<WalletProgram>,
    transactions: Map<String, List<WalletTransaction>>,
    loading: Boolean,
    busy: Boolean,
    message: String?,
    onRefresh: () -> Unit,
    onEnroll: (WalletProgram) -> Unit,
    onGoogleAdd: (WalletCard) -> Unit,
    onAppleShare: (WalletCard) -> Unit,
    onLoadTransactions: (WalletCard) -> Unit
) {
    var expandedCard by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val googleDeviceSupported = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo("com.google.android.apps.walletnfcrel", 0)
            true
        }.getOrDefault(false)
    }
    LaunchedEffect(Unit) { onRefresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("محفظة بطاقات الولاء", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("بطاقاتك وسجل النقاط المرتبطان بحسابك الحقيقي.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = onRefresh, enabled = !busy) {
                    androidx.compose.material3.Icon(Icons.Default.Refresh, contentDescription = "تحديث")
                }
            }
        }

        if (!message.isNullOrBlank()) {
            item {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp)) {
                    Text(message, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }

        if (loading) {
            item { CircularProgressIndicator() }
        } else if (cards.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("لا توجد بطاقة مرتبطة بهذا الحساب بعد.", fontWeight = FontWeight.Bold)
                        Text("اختر برنامجاً نشطاً أدناه للانضمام. لا ننشئ بطاقات تجريبية.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        items(cards, key = { it.id }) { card ->
            WalletCardView(
                customerName = customerName.ifBlank { card.customerName },
                card = card,
                expanded = expandedCard == card.id,
                transactions = transactions[card.id].orEmpty(),
                busy = busy,
                onGoogleAdd = { onGoogleAdd(card) },
                onAppleShare = { onAppleShare(card) },
                onTransactions = {
                    val wasExpanded = expandedCard == card.id
                    expandedCard = if (wasExpanded) null else card.id
                    if (!wasExpanded && transactions[card.id] == null) onLoadTransactions(card)
                },
                googleDeviceSupported = googleDeviceSupported
            )
        }

        val availablePrograms = programs.filterNot { program -> cards.any { it.programId == program.id } }
        if (availablePrograms.isNotEmpty()) {
            item {
                Text("برامج الولاء المتاحة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            }
            items(availablePrograms, key = { it.id }) { program ->
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(program.merchantName, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(program.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (program.description.isNotBlank()) Text(program.description, style = MaterialTheme.typography.bodySmall)
                        Text("المكافأة: ${program.rewardDescription} • الهدف: ${program.requiredGoal}", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { onEnroll(program) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text(if (busy) "جارٍ المعالجة…" else "الانضمام إلى البرنامج")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletCardView(
    customerName: String,
    card: WalletCard,
    expanded: Boolean,
    transactions: List<WalletTransaction>,
    busy: Boolean,
    onGoogleAdd: () -> Unit,
    onAppleShare: () -> Unit,
    onTransactions: () -> Unit,
    googleDeviceSupported: Boolean
) {
    val background = remember(card.brandColor) {
        runCatching { Color(AndroidColor.parseColor(card.brandColor)) }.getOrDefault(Color(0xFF176B5B))
    }
    val goal = card.maxGoal.coerceAtLeast(1)
    val progress = (card.currentStamps.toFloat() / goal).coerceIn(0f, 1f)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = background),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(12.dp), color = Color.White.copy(alpha = 0.18f), modifier = Modifier.size(42.dp)) {
                    if (!card.merchantLogoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = card.merchantLogoUrl,
                            contentDescription = "شعار ${card.merchantName}",
                            modifier = Modifier.padding(4.dp)
                        )
                    } else {
                        androidx.compose.material3.Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = Color.White, modifier = Modifier.padding(9.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(card.merchantName, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(card.programName, color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.bodySmall)
                }
                Text("SMART LOYALTY", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
            Text(customerName, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                WalletBalance("النقاط", card.currentPoints.toString(), Modifier.weight(1f))
                WalletBalance("الزيارات", card.totalVisits.toString(), Modifier.weight(1f))
                WalletBalance("الأختام", "${card.currentStamps}/$goal", Modifier.weight(1f))
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.25f)
            )
            Text("المكافأة القادمة: ${card.rewardDescription}", color = Color.White, style = MaterialTheme.typography.bodySmall)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QrCode(token = card.qrCodeToken, modifier = Modifier.size(104.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("معرّف العضوية", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                    Text(card.id.take(8).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                    Text(card.merchantPhone ?: card.merchantEmail.orEmpty(), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelSmall)
                    Text(card.merchantAddress.orEmpty(), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (card.googleAvailable && googleDeviceSupported) {
            Button(onClick = onGoogleAdd, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Add to Google Wallet")
            }
        } else if (card.googleReviewStatus == "UNDER_REVIEW") {
            ProviderUnavailable("فئة Google Wallet قيد المراجعة؛ لم يظهر رابط الإضافة بعد.")
        } else if (card.googleReviewStatus == "REJECTED") {
            ProviderUnavailable("رفضت Google فئة البرنامج؛ راجع سبب الرفض في لوحة المسؤول.")
        } else if (!card.googleAvailable) {
            ProviderUnavailable("Google Wallet غير مفعّل أو لم تُنشأ فئة معتمدة؛ لم تُضف البطاقة.")
        } else {
            ProviderUnavailable("تطبيق Google Wallet غير متاح على هذا الجهاز؛ لم تُضف البطاقة.")
        }
        if (card.appleAvailable) {
            OutlinedButton(onClick = onAppleShare, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("مشاركة رابط Apple Wallet مع iPhone")
            }
        } else {
            ProviderUnavailable("Apple Wallet غير مفعّل؛ لم تُنشأ بطاقة pkpass.")
        }
        OutlinedButton(onClick = onTransactions, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            androidx.compose.material3.Icon(Icons.Default.History, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(if (expanded) "إخفاء سجل العمليات" else "عرض سجل العمليات")
        }
        if (expanded) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("سجل العمليات", fontWeight = FontWeight.Bold)
                    if (transactions.isEmpty()) Text("لا توجد عمليات مسجلة لهذه البطاقة.", style = MaterialTheme.typography.bodySmall)
                    transactions.forEach { transaction ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${transaction.type} • ${transaction.value}", style = MaterialTheme.typography.bodyMedium)
                            if (transaction.reason.isNotBlank()) Text(transaction.reason, style = MaterialTheme.typography.bodySmall)
                            Text("${transaction.actor} • ${transaction.createdAt}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletBalance(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
        Text(value, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ProviderUnavailable(text: String) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Text(text, modifier = Modifier.padding(11.dp), color = MaterialTheme.colorScheme.onTertiaryContainer, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun QrCode(token: String, modifier: Modifier = Modifier) {
    val bitmap = remember(token) {
        runCatching {
            val matrix = MultiFormatWriter().encode(token, BarcodeFormat.QR_CODE, 240, 240)
            Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888).apply {
                for (x in 0 until 240) {
                    for (y in 0 until 240) {
                        setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
                    }
                }
            }
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), contentDescription = "رمز QR لبطاقة الولاء", modifier = modifier)
    }
}
