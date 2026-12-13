package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CustomerLoyaltyCard
import com.example.model.EmployeeRole
import com.example.model.LoyaltyTransaction
import com.example.model.User

@Composable
fun EmployeeScreen(
    currentUser: User,
    customerCards: List<CustomerLoyaltyCard>,
    transactions: List<LoyaltyTransaction>,
    onAddPointsOrStamp: (String, Int, Boolean, String) -> Unit,
    onRedeemReward: (String, String) -> Unit,
    onCancelTransaction: (String, String) -> Unit,
    getCardTypeName: (com.example.model.CardType) -> String
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) } // 0: Scanner/POS, 1: Transactions
    var selectedCustomerCard by remember { mutableStateOf<CustomerLoyaltyCard?>(null) }
    var operationReason by remember { mutableStateOf("") }
    var cancelReason by remember { mutableStateOf("") }
    var selectedTransForCancel by remember { mutableStateOf<LoyaltyTransaction?>(null) }

    val isReadOnly = currentUser.employeeRole == EmployeeRole.READ_ONLY
    val filteredCards = customerCards.filter { it.customerName.contains(searchQuery) || it.qrCodeToken.contains(searchQuery) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("نقاط البيع والمسح (POS)") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("سجل المعاملات") })
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Column {
                        Text(
                            text = "واجهة الموظف: ${currentUser.name}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isReadOnly) "صلاحية عرض فقط (لا يمكنك تنفيذ عمليات)" else "الصلاحية: مسموح بإضافة النقاط والزيارات واستبدال المكافآت",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isReadOnly) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("بحث باسم الزبون أو رمز QR الخاص بالبطاقة...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(text = "مسح رمز QR للزبون", fontWeight = FontWeight.Bold)
                                Text(text = "محاكاة مسح الكاميرا لبطاقة الولاء", style = MaterialTheme.typography.bodySmall)
                            }
                            Button(onClick = {
                                if (customerCards.isNotEmpty()) selectedCustomerCard = customerCards.first()
                            }) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("محاكاة مسح")
                            }
                        }
                    }
                }

                item {
                    Text(text = "اختر زبوناً لتنفيذ العمليات", fontWeight = FontWeight.Bold)
                }

                items(filteredCards) { card ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = card.customerName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Text(
                                        text = getCardTypeName(card.cardType),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Text(text = "النقاط: ${card.currentPoints} | الأختام: ${card.currentStamps}/${card.maxGoal} | الزيارات: ${card.totalVisits}", style = MaterialTheme.typography.bodySmall)
                            Text(text = "المكافأة المتاحة: ${card.rewardDescription}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)

                            if (!isReadOnly) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { selectedCustomerCard = card },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("إدارة الأختام/النقاط")
                                    }
                                    OutlinedButton(
                                        onClick = { onRedeemReward(card.id, "استبدال مكافأة في الفرع") },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("استبدال المكافأة")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Text(text = "سجل المعاملات والعمليات الذرية", fontWeight = FontWeight.Bold, fontSize = 16.sp) }

                items(transactions) { trans ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = trans.customerName, fontWeight = FontWeight.Bold)
                                Text(text = trans.timestamp, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(text = "العملية: ${trans.type} | القيمة: ${trans.value}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            Text(text = "بواسطة: ${trans.actor}", style = MaterialTheme.typography.bodySmall)
                            if (trans.reason != null) {
                                Text(text = "السبب: ${trans.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!isReadOnly && trans.type != "CANCEL") {
                                TextButton(onClick = { selectedTransForCancel = trans }) {
                                    Text("إلغاء العملية", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedCustomerCard != null) {
        val card = selectedCustomerCard!!
        AlertDialog(
            onDismissRequest = { selectedCustomerCard = null },
            title = { Text("تنفيذ عملية ولاء للزبون: ${card.customerName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("نوع البطاقة: ${getCardTypeName(card.cardType)}")
                    Text("النقاط الحالية: ${card.currentPoints} | الأختام: ${card.currentStamps}/${card.maxGoal}")
                    OutlinedTextField(
                        value = operationReason,
                        onValueChange = { operationReason = it },
                        label = { Text("سبب العملية / رقم الفاتورة") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        onAddPointsOrStamp(card.id, 1, true, operationReason.ifBlank { "إضافة ختم زيارة" })
                        selectedCustomerCard = null
                        operationReason = ""
                    }) {
                        Text("إضافة ختم (+1 زيارة)")
                    }
                    Button(onClick = {
                        onAddPointsOrStamp(card.id, 10, false, operationReason.ifBlank { "إضافة نقاط الشراء" })
                        selectedCustomerCard = null
                        operationReason = ""
                    }) {
                        Text("إضافة نقاط (+10)")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedCustomerCard = null }) { Text("إلغاء") }
            }
        )
    }

    if (selectedTransForCancel != null) {
        AlertDialog(
            onDismissRequest = { selectedTransForCancel = null },
            title = { Text("إلغاء المعاملة وتسجيل السبب") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("المعاملة للزبون: ${selectedTransForCancel!!.customerName}")
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text("سبب الإلغاء الإجباري") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (cancelReason.isNotBlank()) {
                        onCancelTransaction(selectedTransForCancel!!.id, cancelReason)
                        selectedTransForCancel = null
                        cancelReason = ""
                    }
                }) {
                    Text("تأكيد الإلغاء")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedTransForCancel = null }) { Text("تراجع") }
            }
        )
    }
}
