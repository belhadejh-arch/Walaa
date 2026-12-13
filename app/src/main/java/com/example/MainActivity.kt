package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.model.UserRole
import com.example.ui.screens.CustomerScreen
import com.example.ui.screens.EmployeeScreen
import com.example.ui.screens.MerchantOwnerScreen
import com.example.ui.screens.SuperAdminScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LoyaltyViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: LoyaltyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            @OptIn(ExperimentalMaterial3Api::class)
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val currentRole by viewModel.currentRole.collectAsState()
                    val currentUser by viewModel.currentUser.collectAsState()
                    val stats by viewModel.stats.collectAsState()
                    val merchants by viewModel.merchants.collectAsState()
                    val branches by viewModel.branches.collectAsState()
                    val employees by viewModel.employees.collectAsState()
                    val loyaltyPrograms by viewModel.loyaltyPrograms.collectAsState()
                    val transactions by viewModel.transactions.collectAsState()
                    val customerCards by viewModel.customerCards.collectAsState()
                    val auditLogs by viewModel.auditLogs.collectAsState()

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        topBar = {
                            TopAppBar(
                                title = {
                                    Column {
                                        Text(text = "منصة Smart Loyalty للولاء والتسويق الذكي")
                                        Text(
                                            text = "المستخدم الحالي: ${currentUser.name} (${getRoleTitle(currentRole)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        },
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(
                                    icon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null) },
                                    label = { Text("المسؤول") },
                                    selected = currentRole == UserRole.SUPER_ADMIN,
                                    onClick = { viewModel.switchRole(UserRole.SUPER_ADMIN) }
                                )
                                NavigationBarItem(
                                    icon = { Icon(Icons.Default.Store, contentDescription = null) },
                                    label = { Text("التاجر") },
                                    selected = currentRole == UserRole.MERCHANT_OWNER,
                                    onClick = { viewModel.switchRole(UserRole.MERCHANT_OWNER) }
                                )
                                NavigationBarItem(
                                    icon = { Icon(Icons.Default.PointOfSale, contentDescription = null) },
                                    label = { Text("الموظف") },
                                    selected = currentRole == UserRole.MERCHANT_EMPLOYEE,
                                    onClick = { viewModel.switchRole(UserRole.MERCHANT_EMPLOYEE) }
                                )
                                NavigationBarItem(
                                    icon = { Icon(Icons.Default.CardGiftcard, contentDescription = null) },
                                    label = { Text("الزبون") },
                                    selected = currentRole == UserRole.CUSTOMER,
                                    onClick = { viewModel.switchRole(UserRole.CUSTOMER) }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.padding(innerPadding)) {
                            when (currentRole) {
                                UserRole.SUPER_ADMIN -> SuperAdminScreen(
                                    stats = stats,
                                    merchants = merchants,
                                    auditLogs = auditLogs,
                                    onAddMerchant = { name, category, phone, address ->
                                        viewModel.addNewMerchant(name, category, phone, address)
                                    },
                                    onToggleStatus = { merchantId -> viewModel.toggleMerchantStatus(merchantId) },
                                    onUpdateSub = { merchantId, plan, endDate -> viewModel.updateSubscription(merchantId, plan, endDate) }
                                )
                                UserRole.MERCHANT_OWNER -> MerchantOwnerScreen(
                                    merchant = merchants.firstOrNull { it.id == currentUser.merchantId } ?: merchants.first(),
                                    branches = branches,
                                    employees = employees,
                                    loyaltyPrograms = loyaltyPrograms,
                                    onUpdateProfile = { id, name, desc, phone, email, address, hours, social ->
                                        viewModel.updateMerchantProfile(id, name, desc, phone, email, address, hours, social)
                                    },
                                    onAddBranch = { merchantId, name, address, phone, hours ->
                                        viewModel.addBranch(merchantId, name, address, phone, hours)
                                    },
                                    onAddEmployee = { merchantId, branchId, name, email, role ->
                                        viewModel.addEmployee(merchantId, branchId, name, email, role)
                                    },
                                    onAddLoyaltyProgram = { merchantId, name, desc, type, reward, goal ->
                                        viewModel.addLoyaltyProgram(merchantId, name, desc, type, reward, goal)
                                    },
                                    getRoleName = { role -> viewModel.getRoleName(role) },
                                    getCardTypeName = { type -> viewModel.getCardTypeName(type) }
                                )
                                UserRole.MERCHANT_EMPLOYEE -> EmployeeScreen(
                                    currentUser = currentUser,
                                    customerCards = customerCards,
                                    transactions = transactions,
                                    onAddPointsOrStamp = { cardId, valAdd, isStamp, reason ->
                                        viewModel.addPointsOrStamp(cardId, valAdd, isStamp, reason)
                                    },
                                    onRedeemReward = { cardId, reason ->
                                        viewModel.redeemReward(cardId, reason)
                                    },
                                    onCancelTransaction = { transId, reason ->
                                        viewModel.cancelTransaction(transId, reason)
                                    },
                                    getCardTypeName = { type -> viewModel.getCardTypeName(type) }
                                )
                                UserRole.CUSTOMER -> CustomerScreen(
                                    cards = customerCards
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun getRoleTitle(role: UserRole): String {
        return when (role) {
            UserRole.SUPER_ADMIN -> "المسؤول الرئيسي"
            UserRole.MERCHANT_OWNER -> "صاحب المتجر"
            UserRole.MERCHANT_EMPLOYEE -> "موظف المتجر"
            UserRole.CUSTOMER -> "الزبون"
        }
    }
}
