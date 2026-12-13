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
import com.example.model.*

@Composable
fun MerchantOwnerScreen(
    merchant: Merchant,
    branches: List<Branch>,
    employees: List<Employee>,
    loyaltyPrograms: List<LoyaltyProgram>,
    onUpdateProfile: (String, String, String, String, String, String, String, String) -> Unit,
    onAddBranch: (String, String, String, String, String) -> Unit,
    onAddEmployee: (String, String, String, String, EmployeeRole) -> Unit,
    onAddLoyaltyProgram: (String, String, String, CardType, String, Int) -> Unit,
    getRoleName: (EmployeeRole) -> String,
    getCardTypeName: (CardType) -> String
) {
    var selectedTab by remember { mutableStateOf(0) } // 0: Dashboard, 1: Programs, 2: Profile, 3: Branches, 4: Employees

    val merchantBranches = branches.filter { it.merchantId == merchant.id }
    val merchantEmployees = employees.filter { it.merchantId == merchant.id }
    val merchantPrograms = loyaltyPrograms.filter { it.merchantId == merchant.id }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("لوحة القيادة") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("برامج الولاء") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("ملف المحل") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("إدارة الفروع") })
            Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("إدارة الموظفين") })
        }

        when (selectedTab) {
            0 -> MerchantDashboardTab(merchant)
            1 -> MerchantProgramsTab(merchantPrograms, merchant.id, onAddLoyaltyProgram, getCardTypeName)
            2 -> MerchantProfileTab(merchant, onUpdateProfile)
            3 -> MerchantBranchesTab(merchantBranches, onAddBranch)
            4 -> MerchantEmployeesTab(merchantEmployees, merchantBranches, onAddEmployee, getRoleName)
        }
    }
}

@Composable
fun MerchantDashboardTab(merchant: Merchant) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "مرحباً بك، ${merchant.name}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(text = "الباقة الحالية: ${merchant.subscriptionPlan} (تنتهي في ${merchant.subscriptionEnd})", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(modifier = Modifier.weight(1f), title = "إجمالي الزبائن", value = merchant.customersCount.toString(), icon = Icons.Default.People, color = MaterialTheme.colorScheme.surfaceVariant)
                    StatCard(modifier = Modifier.weight(1f), title = "الزبائن الجدد", value = merchant.newCustomersCount.toString(), icon = Icons.Default.PersonAdd, color = MaterialTheme.colorScheme.surfaceVariant)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(modifier = Modifier.weight(1f), title = "البطاقات النشطة", value = merchant.activeCards.toString(), icon = Icons.Default.CreditCard, color = MaterialTheme.colorScheme.surfaceVariant)
                    StatCard(modifier = Modifier.weight(1f), title = "إجمالي الزيارات", value = merchant.totalVisits.toString(), icon = Icons.Default.ShowChart, color = MaterialTheme.colorScheme.surfaceVariant)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(modifier = Modifier.weight(1f), title = "النقاط الممنوحة", value = merchant.pointsAwarded.toString(), icon = Icons.Default.Star, color = MaterialTheme.colorScheme.surfaceVariant)
                    StatCard(modifier = Modifier.weight(1f), title = "المكافآت المستخدمة", value = merchant.rewardsRedeemed.toString(), icon = Icons.Default.CardGiftcard, color = MaterialTheme.colorScheme.surfaceVariant)
                }
            }
        }
    }
}

@Composable
fun MerchantProgramsTab(
    programs: List<LoyaltyProgram>,
    merchantId: String,
    onAddProgram: (String, String, String, CardType, String, Int) -> Unit,
    getCardTypeName: (CardType) -> String
) {
    var showDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var reward by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("10") }
    var selectedCardType by remember { mutableStateOf(CardType.STAMP) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = "برامج الولاء والبطاقات", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Button(onClick = { showDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إنشاء برنامج جديد")
                }
            }
        }

        items(programs) { prog ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = prog.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(
                                text = getCardTypeName(prog.cardType),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    Text(text = prog.description, style = MaterialTheme.typography.bodySmall)
                    Text(text = "المكافأة: ${prog.rewardDescription} (الهدف المطلوبة: ${prog.requiredGoal})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("إنشاء برنامج ولاء جديد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم البرنامج") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("وصف البرنامج وقواعده") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = reward, onValueChange = { reward = it }, label = { Text("وصف المكافأة المستهدفة") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = goal, onValueChange = { goal = it }, label = { Text("الهدف المطلوب (نقاط أو أختام)") }, modifier = Modifier.fillMaxWidth())
                    Text("نوع البطاقة:", fontWeight = FontWeight.Bold)
                    CardType.values().forEach { type ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            RadioButton(selected = selectedCardType == type, onClick = { selectedCardType = type })
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = getCardTypeName(type))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onAddProgram(merchantId, name, description, selectedCardType, reward, goal.toIntOrNull() ?: 10)
                        showDialog = false
                        name = ""
                        description = ""
                        reward = ""
                    }
                }) {
                    Text("إنشاء البرنامج")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
fun MerchantProfileTab(merchant: Merchant, onUpdateProfile: (String, String, String, String, String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf(merchant.name) }
    var description by remember { mutableStateOf(merchant.description) }
    var phone by remember { mutableStateOf(merchant.phone) }
    var email by remember { mutableStateOf(merchant.email) }
    var address by remember { mutableStateOf(merchant.address) }
    var workingHours by remember { mutableStateOf(merchant.workingHours) }
    var socialLinks by remember { mutableStateOf(merchant.socialLinks) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text(text = "تعديل ملف المحل والبيانات الأساسية", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        item { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم المحل") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("وصف المحل") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الهاتف") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("البريد الإلكتروني") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("العنوان والمدينة") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = workingHours, onValueChange = { workingHours = it }, label = { Text("ساعات العمل") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = socialLinks, onValueChange = { socialLinks = it }, label = { Text("رابط التواصل الاجتماعي") }, modifier = Modifier.fillMaxWidth()) }
        item {
            Button(
                onClick = { onUpdateProfile(merchant.id, name, description, phone, email, address, workingHours, socialLinks) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("حفظ التغييرات")
            }
        }
    }
}

@Composable
fun MerchantBranchesTab(branches: List<Branch>, onAddBranch: (String, String, String, String, String) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = "فروع المحل", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Button(onClick = { showDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إضافة فرع")
                }
            }
        }

        items(branches) { branch ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = branch.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(text = "العنوان: ${branch.address}", style = MaterialTheme.typography.bodySmall)
                    Text(text = "الهاتف: ${branch.phone} | ساعات العمل: ${branch.workingHours}", style = MaterialTheme.typography.bodySmall)
                    Text(text = "الزيارات المستقلة: ${branch.visitsCount} زيارة | الموظفون: ${branch.activeEmployees}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("إضافة فرع جديد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم الفرع") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("العنوان") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الهاتف") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hours, onValueChange = { hours = it }, label = { Text("ساعات العمل") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onAddBranch(branches.firstOrNull()?.merchantId ?: "m1", name, address, phone, hours)
                        showDialog = false
                        name = ""
                        address = ""
                        phone = ""
                        hours = ""
                    }
                }) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
fun MerchantEmployeesTab(
    employees: List<Employee>,
    branches: List<Branch>,
    onAddEmployee: (String, String, String, String, EmployeeRole) -> Unit,
    getRoleName: (EmployeeRole) -> String
) {
    var showDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(EmployeeRole.POINTS_EMPLOYEE) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = "طاقم العمل والصلاحيات", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Button(onClick = { showDialog = true }) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إضافة موظف")
                }
            }
        }

        items(employees) { emp ->
            Card(
                modifier = Modifier.fillMaxWidth(),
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
                        Text(text = emp.name, fontWeight = FontWeight.Bold)
                        Text(text = emp.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = getRoleName(emp.role),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("إضافة موظف جديد وتحديد الصلاحية") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم الموظف") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("البريد الإلكتروني") }, modifier = Modifier.fillMaxWidth())
                    Text("الصلاحية والدور:", fontWeight = FontWeight.Bold)
                    EmployeeRole.values().forEach { role ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = selectedRole == role,
                                onClick = { selectedRole = role }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = getRoleName(role))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        val merchantId = branches.firstOrNull()?.merchantId ?: "m1"
                        val branchId = branches.firstOrNull()?.id ?: "b1"
                        onAddEmployee(merchantId, branchId, name, email, selectedRole)
                        showDialog = false
                        name = ""
                        email = ""
                    }
                }) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("إلغاء") }
            }
        )
    }
}
