package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.screens.WalletAdminScreen
import com.example.ui.screens.WalletCustomerScreen
import com.example.ui.screens.SuperAdminScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.wallet.WalletApi
import com.example.wallet.WalletAuthScreen
import com.example.wallet.WalletCard
import com.example.wallet.WalletFirebase
import com.example.wallet.WalletProgram
import com.example.wallet.WalletTransaction
import com.example.wallet.walletRequest
import com.example.viewmodel.LoyaltyViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    private val viewModel: LoyaltyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WalletFirebase.initialize(application)
        enableEdgeToEdge()
        setContent {
            @OptIn(ExperimentalMaterial3Api::class)
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val stats by viewModel.stats.collectAsState()
                    val merchants by viewModel.merchants.collectAsState()
                    val auditLogs by viewModel.auditLogs.collectAsState()
                    val firebaseConfigured = WalletFirebase.isConfigured()
                    val apiConfigured = BuildConfig.WALLET_API_BASE_URL.startsWith("https://")
                    var firebaseUser by remember { mutableStateOf<FirebaseUser?>(null) }
                    var account by remember { mutableStateOf<com.example.wallet.WalletUser?>(null) }
                    var profileLoading by remember { mutableStateOf(false) }
                    var profileError by remember { mutableStateOf<String?>(null) }
                    var adminTab by remember { mutableIntStateOf(1) }
                    var cards by remember { mutableStateOf<List<WalletCard>>(emptyList()) }
                    var programs by remember { mutableStateOf<List<WalletProgram>>(emptyList()) }
                    var cardTransactions by remember { mutableStateOf<Map<String, List<WalletTransaction>>>(emptyMap()) }
                    var walletBusy by remember { mutableStateOf(false) }
                    var walletMessage by remember { mutableStateOf<String?>(null) }
                    val scope = rememberCoroutineScope()

                    DisposableEffect(firebaseConfigured) {
                        if (!firebaseConfigured) {
                            onDispose { }
                        } else {
                            val auth = FirebaseAuth.getInstance()
                            val listener = FirebaseAuth.AuthStateListener { current ->
                                val signedIn = current.currentUser
                                if (signedIn != null && !signedIn.isEmailVerified) {
                                    current.signOut()
                                    firebaseUser = null
                                } else {
                                    firebaseUser = signedIn
                                }
                            }
                            auth.addAuthStateListener(listener)
                            firebaseUser = auth.currentUser?.takeIf { it.isEmailVerified }
                            onDispose { auth.removeAuthStateListener(listener) }
                        }
                    }

                    LaunchedEffect(firebaseUser?.uid) {
                        account = null
                        profileError = null
                        if (firebaseUser != null) {
                            profileLoading = true
                            try {
                                account = walletRequest { WalletApi.me() }
                            } catch (error: Exception) {
                                profileError = walletError(error)
                            } finally {
                                profileLoading = false
                            }
                        }
                    }

                    fun refreshCards() {
                        scope.launch {
                            walletBusy = true
                            try {
                                cards = walletRequest { WalletApi.cards() }
                                programs = walletRequest { WalletApi.programs() }
                                walletMessage = null
                            } catch (error: Exception) {
                                walletMessage = walletError(error)
                            } finally {
                                walletBusy = false
                            }
                        }
                    }

                    fun openUrl(url: String) {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        topBar = {
                            if (account != null) TopAppBar(
                                title = {
                                    Column {
                                        Text("منصة Smart Loyalty")
                                        Text(
                                            "${account?.displayName ?: account?.email} (${if (account?.role == "super_admin") "المسؤول الرئيسي" else "الزبون"})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                },
                                actions = {
                                    TextButton(onClick = {
                                        FirebaseAuth.getInstance().signOut()
                                        account = null
                                        cards = emptyList()
                                        programs = emptyList()
                                    }) { Text("تسجيل الخروج") }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        },
                        bottomBar = {
                            if (account?.role == "super_admin") NavigationBar {
                                NavigationBarItem(
                                    icon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null) },
                                    label = { Text("نظرة توضيحية") },
                                    selected = adminTab == 0,
                                    onClick = { adminTab = 0 }
                                )
                                NavigationBarItem(
                                    icon = { Icon(Icons.Default.CreditCard, contentDescription = null) },
                                    label = { Text("إعدادات Wallet") },
                                    selected = adminTab == 1,
                                    onClick = { adminTab = 1 }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.padding(innerPadding)) {
                            when {
                                !firebaseConfigured || !apiConfigured || firebaseUser == null -> WalletAuthScreen(
                                    firebaseConfigured = firebaseConfigured,
                                    apiConfigured = apiConfigured,
                                    onSignedIn = { firebaseUser = FirebaseAuth.getInstance().currentUser }
                                )
                                profileLoading || (firebaseUser != null && account == null && profileError == null) -> Column(
                                    Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) { CircularProgressIndicator() }
                                profileError != null -> Column(
                                    Modifier.fillMaxSize().padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(profileError!!, color = MaterialTheme.colorScheme.error)
                                    Button(onClick = { firebaseUser = FirebaseAuth.getInstance().currentUser }) { Text("إعادة المحاولة") }
                                }
                                account?.role == "super_admin" && adminTab == 0 -> SuperAdminScreen(
                                    stats = stats,
                                    merchants = merchants,
                                    auditLogs = auditLogs,
                                    onAddMerchant = { name, category, phone, address ->
                                        viewModel.addNewMerchant(name, category, phone, address)
                                    },
                                    onToggleStatus = { merchantId -> viewModel.toggleMerchantStatus(merchantId) },
                                    onUpdateSub = { merchantId, plan, endDate -> viewModel.updateSubscription(merchantId, plan, endDate) }
                                )
                                account?.role == "super_admin" -> WalletAdminScreen()
                                account?.role == "customer" -> WalletCustomerScreen(
                                    customerName = account?.displayName.orEmpty(),
                                    cards = cards,
                                    programs = programs,
                                    transactions = cardTransactions,
                                    loading = walletBusy,
                                    busy = walletBusy,
                                    message = walletMessage,
                                    onRefresh = { refreshCards() },
                                    onEnroll = { program ->
                                        scope.launch {
                                            walletBusy = true
                                            try {
                                                walletRequest { WalletApi.enroll(program.id) }
                                                cards = walletRequest { WalletApi.cards() }
                                                walletMessage = "تم تسجيل البطاقة في حسابك. لم تُضف تلقائياً إلى أي محفظة."
                                            } catch (error: Exception) {
                                                walletMessage = walletError(error)
                                            } finally {
                                                walletBusy = false
                                            }
                                        }
                                    },
                                    onGoogleAdd = { card ->
                                        scope.launch {
                                            walletBusy = true
                                            try {
                                                val link = walletRequest { WalletApi.googleSaveLink(card.id) }
                                                openUrl(link.saveUrl)
                                                walletMessage = "فتحنا رابط Google الرسمي. أكّد الإضافة داخل Google Wallet؛ لم نعتبر البطاقة مضافة بعد."
                                            } catch (error: Exception) {
                                                walletMessage = walletError(error)
                                            } finally {
                                                walletBusy = false
                                            }
                                        }
                                    },
                                    onAppleShare = { card ->
                                        scope.launch {
                                            walletBusy = true
                                            try {
                                                val link = walletRequest { WalletApi.appleShareLink(card.id) }
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, link.url)
                                                }
                                                startActivity(Intent.createChooser(share, "أرسل الرابط إلى جهاز iPhone"))
                                                walletMessage = "الرابط صالح لعشر دقائق. افتحه على iPhone لإضافة البطاقة إلى Apple Wallet."
                                            } catch (error: Exception) {
                                                walletMessage = walletError(error)
                                            } finally {
                                                walletBusy = false
                                            }
                                        }
                                    },
                                    onLoadTransactions = { card ->
                                        scope.launch {
                                            try {
                                                cardTransactions = cardTransactions + (card.id to walletRequest { WalletApi.transactions(card.id) })
                                            } catch (error: Exception) {
                                                walletMessage = walletError(error)
                                            }
                                        }
                                    }
                                )
                                else -> Column(
                                    Modifier.fillMaxSize().padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("لا يملك هذا الحساب دوراً مدعوماً في تطبيق Wallet.")
                                    Button(onClick = { FirebaseAuth.getInstance().signOut() }) { Text("تسجيل الخروج") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun walletError(error: Exception): String {
        val body = (error as? retrofit2.HttpException)?.response()?.errorBody()?.string()
        val serverMessage = runCatching { JSONObject(body.orEmpty()).optString("error") }.getOrNull()
        return when {
            !serverMessage.isNullOrBlank() -> serverMessage
            error is IllegalArgumentException -> error.message ?: "تحقق من إعدادات التطبيق."
            else -> "تعذر الاتصال بخادم Wallet. تحقق من الرابط والإعدادات ثم أعد المحاولة."
        }
    }
}
