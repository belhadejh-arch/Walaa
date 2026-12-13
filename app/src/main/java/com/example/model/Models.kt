package com.example.model

enum class UserRole {
    SUPER_ADMIN,
    MERCHANT_OWNER,
    MERCHANT_EMPLOYEE,
    CUSTOMER
}

enum class EmployeeRole {
    BRANCH_MANAGER,
    POINTS_EMPLOYEE,
    REWARDS_EMPLOYEE,
    READ_ONLY
}

enum class CardType {
    POINTS,     // بطاقة النقاط
    STAMP,      // بطاقة عدد الزيارات
    REWARDS,    // بطاقة المكافآت
    DISCOUNT,   // بطاقة الخصومات
    MEMBERSHIP  // بطاقة العضوية
}

data class User(
    val id: String,
    val name: String,
    val email: String,
    val role: UserRole,
    val merchantId: String? = null,
    val employeeRole: EmployeeRole? = null
)

data class Merchant(
    val id: String,
    val name: String,
    val category: String,
    val logoUrl: String,
    val coverUrl: String,
    val description: String,
    val phone: String,
    val email: String,
    val address: String,
    val socialLinks: String,
    val workingHours: String,
    val gpsCoordinates: String,
    val subscriptionPlan: String,
    val subscriptionStart: String,
    val subscriptionEnd: String,
    val subscriptionStatus: String,
    val branchesCount: Int,
    val customersCount: Int,
    val newCustomersCount: Int,
    val activeCards: Int,
    val totalVisits: Int,
    val pointsAwarded: Int,
    val rewardsRedeemed: Int,
    val status: String
)

data class LoyaltyProgram(
    val id: String,
    val merchantId: String,
    val name: String,
    val description: String,
    val cardType: CardType,
    val pointsPerCurrency: Int, // e.g., 1 point per 100 DZD
    val pointsPerVisit: Int,
    val requiredGoal: Int, // stamps or points required for reward
    val rewardDescription: String,
    val startDate: String,
    val endDate: String,
    val status: String // "active", "paused"
)

data class Branch(
    val id: String,
    val merchantId: String,
    val name: String,
    val address: String,
    val gpsLocation: String,
    val phone: String,
    val workingHours: String,
    val activeEmployees: Int,
    val visitsCount: Int
)

data class Employee(
    val id: String,
    val merchantId: String,
    val branchId: String,
    val name: String,
    val email: String,
    val role: EmployeeRole,
    val status: String
)

data class CustomerLoyaltyCard(
    val id: String,
    val customerName: String,
    val merchantId: String,
    val merchantName: String,
    val cardType: CardType,
    val currentPoints: Int,
    val currentStamps: Int,
    val maxGoal: Int,
    val totalVisits: Int,
    val rewardDescription: String,
    val qrCodeToken: String
)

data class LoyaltyTransaction(
    val id: String,
    val merchantId: String,
    val timestamp: String,
    val type: String, // ADD_POINTS, RECORD_VISIT, REDEEM_REWARD, CANCEL
    val customerName: String,
    val actor: String,
    val value: String,
    val reason: String? = null
)

data class AuditLog(
    val id: String,
    val timestamp: String,
    val action: String,
    val actor: String,
    val details: String,
    val merchantId: String? = null
)

data class PlatformStats(
    val totalMerchants: Int,
    val totalCustomers: Int,
    val totalBranches: Int,
    val activeAccounts: Int,
    val pendingAccounts: Int
)
