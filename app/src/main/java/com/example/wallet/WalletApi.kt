package com.example.wallet

import com.example.BuildConfig
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import java.io.IOException
import java.util.concurrent.TimeUnit

object WalletFirebase {
    fun isConfigured(): Boolean =
        BuildConfig.FIREBASE_API_KEY.isNotBlank() &&
            BuildConfig.FIREBASE_APPLICATION_ID.isNotBlank() &&
            BuildConfig.FIREBASE_PROJECT_ID.isNotBlank() &&
            BuildConfig.FIREBASE_MESSAGING_SENDER_ID.isNotBlank()

    fun initialize(app: android.app.Application) {
        if (!isConfigured() || FirebaseApp.getApps(app).isNotEmpty()) return
        val options = FirebaseOptions.Builder()
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setApplicationId(BuildConfig.FIREBASE_APPLICATION_ID)
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
            .setGcmSenderId(BuildConfig.FIREBASE_MESSAGING_SENDER_ID)
            .build()
        FirebaseApp.initializeApp(app, options)
    }
}

private interface WalletService {
    @GET("api/auth/me") suspend fun me(): WalletUser
    @GET("api/programs") suspend fun programs(): List<WalletProgram>
    @GET("api/cards") suspend fun cards(): List<WalletCard>
    @POST("api/programs/{programId}/enroll") suspend fun enroll(@Path("programId") programId: String): WalletCard
    @GET("api/cards/{cardId}/transactions") suspend fun transactions(@Path("cardId") cardId: String): List<WalletTransaction>
    @POST("api/cards/{cardId}/google-save-link") suspend fun googleSaveLink(@Path("cardId") cardId: String): GoogleSaveLink
    @POST("api/cards/{cardId}/apple-share-link") suspend fun appleShareLink(@Path("cardId") cardId: String): AppleShareLink
    @GET("api/admin/wallet/status") suspend fun walletStatus(): ProviderErrors
    @PUT("api/admin/wallet/settings") suspend fun saveWalletSettings(@Body settings: WalletSettingsRequest): ProviderErrors
    @GET("api/admin/merchants") suspend fun merchants(): List<MerchantSummary>
    @GET("api/admin/cards") suspend fun adminCards(): List<WalletCard>
    @POST("api/admin/merchants") suspend fun createMerchant(@Body merchant: CreateMerchantRequest): MerchantSummary
    @POST("api/admin/programs") suspend fun createProgram(@Body program: CreateProgramRequest): Map<String, Any>
    @POST("api/admin/wallet/google/sync-classes") suspend fun syncGoogleClasses(): Map<String, Any>
    @POST("api/admin/wallet/google/test") suspend fun testGoogle(): Map<String, Any>
    @POST("api/admin/cards/{cardId}/adjust") suspend fun adjustCard(@Path("cardId") cardId: String, @Body adjustment: AdjustCardRequest): WalletCard
    @POST("api/admin/cards/{cardId}/refresh-qr") suspend fun refreshQr(@Path("cardId") cardId: String): WalletCard
}

object WalletApi {
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    private val client by lazy {
        val authInterceptor = Interceptor { chain ->
            val user = FirebaseAuth.getInstance().currentUser
                ?: throw IOException("Sign in is required.")
            val token = try {
                Tasks.await(user.getIdToken(false)).token
            } catch (error: Exception) {
                throw IOException("Could not refresh your sign-in token.", error)
            } ?: throw IOException("Could not refresh your sign-in token.")
            val request: Request = chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
            chain.proceed(request)
        }
        OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val service by lazy {
        val baseUrl = BuildConfig.WALLET_API_BASE_URL.trim()
        require(baseUrl.startsWith("https://") && baseUrl.endsWith("/")) {
            "Set WALLET_API_BASE_URL to the HTTPS Wallet API URL in the Android environment configuration."
        }
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WalletService::class.java)
    }

    suspend fun me() = service.me()
    suspend fun programs() = service.programs()
    suspend fun cards() = service.cards()
    suspend fun enroll(programId: String) = service.enroll(programId)
    suspend fun transactions(cardId: String) = service.transactions(cardId)
    suspend fun googleSaveLink(cardId: String) = service.googleSaveLink(cardId)
    suspend fun appleShareLink(cardId: String) = service.appleShareLink(cardId)
    suspend fun walletStatus() = service.walletStatus()
    suspend fun saveWalletSettings(settings: WalletSettingsRequest) = service.saveWalletSettings(settings)
    suspend fun merchants() = service.merchants()
    suspend fun adminCards() = service.adminCards()
    suspend fun createMerchant(merchant: CreateMerchantRequest) = service.createMerchant(merchant)
    suspend fun createProgram(program: CreateProgramRequest) = service.createProgram(program)
    suspend fun syncGoogleClasses() = service.syncGoogleClasses()
    suspend fun testGoogle() = service.testGoogle()
    suspend fun adjustCard(cardId: String, adjustment: AdjustCardRequest) = service.adjustCard(cardId, adjustment)
    suspend fun refreshQr(cardId: String) = service.refreshQr(cardId)
}

suspend fun <T> walletRequest(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }
