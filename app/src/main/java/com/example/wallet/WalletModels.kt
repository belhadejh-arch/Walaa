package com.example.wallet

import com.squareup.moshi.Json

data class WalletUser(
    @Json(name = "firebase_uid") val firebaseUid: String,
    val email: String,
    @Json(name = "display_name") val displayName: String,
    val role: String
)

data class WalletProgram(
    val id: String,
    val name: String,
    val description: String,
    @Json(name = "card_type") val cardType: String,
    @Json(name = "reward_description") val rewardDescription: String,
    @Json(name = "required_goal") val requiredGoal: Int,
    @Json(name = "merchant_id") val merchantId: String,
    @Json(name = "merchant_name") val merchantName: String,
    @Json(name = "logo_url") val logoUrl: String?,
    val phone: String?,
    val email: String?,
    val address: String?,
    @Json(name = "brand_color") val brandColor: String
)

data class WalletCard(
    val id: String,
    @Json(name = "customerName") val customerName: String,
    @Json(name = "merchantId") val merchantId: String,
    @Json(name = "merchantName") val merchantName: String,
    @Json(name = "merchantLogoUrl") val merchantLogoUrl: String?,
    @Json(name = "merchantPhone") val merchantPhone: String?,
    @Json(name = "merchantEmail") val merchantEmail: String?,
    @Json(name = "merchantAddress") val merchantAddress: String?,
    @Json(name = "brandColor") val brandColor: String,
    @Json(name = "programId") val programId: String,
    @Json(name = "programName") val programName: String,
    @Json(name = "programDescription") val programDescription: String,
    @Json(name = "cardType") val cardType: String,
    @Json(name = "currentPoints") val currentPoints: Int,
    @Json(name = "currentStamps") val currentStamps: Int,
    @Json(name = "maxGoal") val maxGoal: Int,
    @Json(name = "totalVisits") val totalVisits: Int,
    @Json(name = "rewardDescription") val rewardDescription: String,
    @Json(name = "qrCodeToken") val qrCodeToken: String,
    @Json(name = "googleAvailable") val googleAvailable: Boolean,
    @Json(name = "appleAvailable") val appleAvailable: Boolean,
    @Json(name = "googleReviewStatus") val googleReviewStatus: String
)

data class WalletTransaction(
    val id: String,
    val type: String,
    val value: Int,
    val reason: String,
    val actor: String,
    @Json(name = "created_at") val createdAt: String
)

data class ProviderErrors(
    val google: WalletProviderStatus,
    val apple: WalletProviderStatus,
    val settings: WalletPublicSettings = WalletPublicSettings()
)

data class WalletPublicSettings(
    @Json(name = "publicBaseUrl") val publicBaseUrl: String = "",
    @Json(name = "appleTeamId") val appleTeamId: String = ""
)

data class WalletProviderStatus(
    val configured: Boolean,
    @Json(name = "issuerId") val issuerId: String? = null,
    @Json(name = "authenticationConfigured") val authenticationConfigured: Boolean? = null,
    @Json(name = "issuerConfigured") val issuerConfigured: Boolean? = null,
    @Json(name = "passTypeId") val passTypeId: String? = null,
    @Json(name = "certificateConfigured") val certificateConfigured: Boolean? = null,
    @Json(name = "certificateValid") val certificateValid: Boolean? = null,
    @Json(name = "certificateExpiresAt") val certificateExpiresAt: String? = null,
    @Json(name = "apnsConfigured") val apnsConfigured: Boolean? = null,
    @Json(name = "apnsEnvironment") val apnsEnvironment: String? = null,
    @Json(name = "signingConfigured") val signingConfigured: Boolean? = null,
    val publishing: GooglePublishingStatus? = null,
    val lastErrors: List<WalletProviderError> = emptyList()
)

data class GooglePublishingStatus(
    val total: Int = 0,
    val approved: Int = 0,
    @Json(name = "under_review") val underReview: Int = 0
)

data class WalletProviderError(
    val operation: String,
    val message: String,
    @Json(name = "created_at") val createdAt: String
)

data class WalletSettingsRequest(
    @Json(name = "googleIssuerId") val googleIssuerId: String,
    @Json(name = "applePassTypeId") val applePassTypeId: String,
    @Json(name = "appleTeamId") val appleTeamId: String,
    @Json(name = "publicBaseUrl") val publicBaseUrl: String
)

data class CreateMerchantRequest(
    val name: String,
    @Json(name = "logoUrl") val logoUrl: String,
    val phone: String,
    val email: String,
    val address: String,
    @Json(name = "brandColor") val brandColor: String
)

data class CreateProgramRequest(
    @Json(name = "merchantId") val merchantId: String,
    val name: String,
    val description: String,
    @Json(name = "cardType") val cardType: String,
    @Json(name = "rewardDescription") val rewardDescription: String,
    @Json(name = "requiredGoal") val requiredGoal: Int
)

data class AdjustCardRequest(
    val type: String,
    val value: Int,
    val reason: String
)

data class MerchantSummary(
    val id: String,
    val name: String
)

data class GoogleSaveLink(
    @Json(name = "saveUrl") val saveUrl: String,
    val status: String
)

data class AppleShareLink(val url: String)

data class WalletCapabilities(
    @Json(name = "googleAvailable") val googleAvailable: Boolean,
    @Json(name = "appleAvailable") val appleAvailable: Boolean
)
