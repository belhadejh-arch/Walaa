package com.example.viewmodel

import androidx.lifecycle.ViewModel
import com.example.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class LoyaltyViewModel : ViewModel() {

    private val _currentRole = MutableStateFlow(UserRole.SUPER_ADMIN)
    val currentRole: StateFlow<UserRole> = _currentRole.asStateFlow()

    private val _currentUser = MutableStateFlow(
        User("u1", "أحمد المسؤول", "admin@smartloyalty.com", UserRole.SUPER_ADMIN)
    )
    val currentUser: StateFlow<User> = _currentUser.asStateFlow()

    private val _stats = MutableStateFlow(
        PlatformStats(
            totalMerchants = 3,
            totalCustomers = 1250,
            totalBranches = 6,
            activeAccounts = 3,
            pendingAccounts = 0
        )
    )
    val stats: StateFlow<PlatformStats> = _stats.asStateFlow()

    private val _merchants = MutableStateFlow(
        listOf(
            Merchant(
                id = "m1",
                name = "قهوة الأصالة",
                category = "مقاهي ومطاعم",
                logoUrl = "https://images.unsplash.com/photo-1501339847302-ac426a4a7cbb",
                coverUrl = "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085",
                description = "أجود أنواع القهوة المختصة والمخبوزات الطازجة يومياً.",
                phone = "0501234567",
                email = "info@alasalah.com",
                address = "الرياض، شارع التحلية",
                socialLinks = "instagram.com/alasalah_coffee",
                workingHours = "06:00 ص - 12:00 م",
                gpsCoordinates = "24.7136° N, 46.6753° E",
                subscriptionPlan = "الباقة الاحترافية",
                subscriptionStart = "2026-01-01",
                subscriptionEnd = "2027-01-01",
                subscriptionStatus = "active",
                branchesCount = 3,
                customersCount = 450,
                newCustomersCount = 45,
                activeCards = 380,
                totalVisits = 1850,
                pointsAwarded = 9200,
                rewardsRedeemed = 140,
                status = "active"
            )
        )
    )
    val merchants: StateFlow<List<Merchant>> = _merchants.asStateFlow()

    private val _loyaltyPrograms = MutableStateFlow(
        listOf(
            LoyaltyProgram(
                id = "p1",
                merchantId = "m1",
                name = "برنامج عشاق القهوة",
                description = "احصل على نقطة لكل 100 دج أو ختم لكل زيارة والمشروب الـ 10 مجاناً",
                cardType = CardType.STAMP,
                pointsPerCurrency = 1,
                pointsPerVisit = 10,
                requiredGoal = 10,
                rewardDescription = "مشروب قهوة مختصة كبير مجاناً",
                startDate = "2026-01-01",
                endDate = "2026-12-31",
                status = "active"
            ),
            LoyaltyProgram(
                id = "p2",
                merchantId = "m1",
                name = "بطاقة الخصم الذهبية",
                description = "خصم 15% على جميع المخبوزات",
                cardType = CardType.DISCOUNT,
                pointsPerCurrency = 2,
                pointsPerVisit = 5,
                requiredGoal = 100,
                rewardDescription = "خصم 15% دائم",
                startDate = "2026-01-01",
                endDate = "2026-12-31",
                status = "active"
            )
        )
    )
    val loyaltyPrograms: StateFlow<List<LoyaltyProgram>> = _loyaltyPrograms.asStateFlow()

    private val _branches = MutableStateFlow(
        listOf(
            Branch("b1", "m1", "فرع التحلية الرئيسي", "الرياض، شارع التحلية", "24.71, 46.67", "0112345678", "06:00 ص - 12:00 م", 6, 920),
            Branch("b2", "m1", "فرع النخيل مول", "الرياض، النخيل", "24.78, 46.65", "0118765432", "09:00 ص - 11:00 م", 4, 610)
        )
    )
    val branches: StateFlow<List<Branch>> = _branches.asStateFlow()

    private val _employees = MutableStateFlow(
        listOf(
            Employee("e1", "m1", "b1", "سامي المدير", "sami@alasalah.com", EmployeeRole.BRANCH_MANAGER, "active"),
            Employee("e2", "m1", "b1", "محمد النقاط", "mohammed@alasalah.com", EmployeeRole.POINTS_EMPLOYEE, "active"),
            Employee("e3", "m1", "b2", "فهد المكافآت", "fahad@alasalah.com", EmployeeRole.REWARDS_EMPLOYEE, "active")
        )
    )
    val employees: StateFlow<List<Employee>> = _employees.asStateFlow()

    private val _customerCards = MutableStateFlow(
        listOf(
            CustomerLoyaltyCard("c1", "سارة خالد", "m1", "قهوة الأصالة", CardType.STAMP, 45, 7, 10, 14, "مشروب مجاني الحجم الكبير", "QR-SECURE-9831-XYZ"),
            CustomerLoyaltyCard("c2", "فيصل عبد الله", "m1", "قهوة الأصالة", CardType.POINTS, 120, 4, 200, 8, "خصم 20% للفاتورة القادمة", "QR-SECURE-4412-ABC")
        )
    )
    val customerCards: StateFlow<List<CustomerLoyaltyCard>> = _customerCards.asStateFlow()

    private val _transactions = MutableStateFlow(
        listOf(
            LoyaltyTransaction("t1", "m1", "اليوم، 11:30 ص", "ADD_POINTS", "سارة خالد", "محمد (موظف النقاط)", "+10 نقاط", "شراء قهوة لاتيه"),
            LoyaltyTransaction("t2", "m1", "اليوم، 10:15 ص", "RECORD_VISIT", "سارة خالد", "محمد (موظف النقاط)", "1 ختم", "زيارة الفرع الرئيسي"),
            LoyaltyTransaction("t3", "m1", "أمس، 05:00 م", "REDEEM_REWARD", "فيصل عبد الله", "فهد (موظف المكافآت)", "استبدال مكافأة", "مشروب مجاني")
        )
    )
    val transactions: StateFlow<List<LoyaltyTransaction>> = _transactions.asStateFlow()

    private val _auditLogs = MutableStateFlow(
        listOf(
            AuditLog("l1", "اليوم، 11:30 ص", "إضافة نقاط", "محمد (موظف النقاط)", "إضافة 10 نقاط للزبون سارة خالد", "m1"),
            AuditLog("l2", "اليوم، 09:15 ص", "إنشاء برنامج ولاء", "خالد (صاحب المتجر)", "إنشاء برنامج (عشاق القهوة)", "m1")
        )
    )
    val auditLogs: StateFlow<List<AuditLog>> = _auditLogs.asStateFlow()

    fun switchRole(role: UserRole) {
        _currentRole.update { role }
        val newUser = when (role) {
            UserRole.SUPER_ADMIN -> User("u1", "أحمد المسؤول", "admin@smartloyalty.com", role)
            UserRole.MERCHANT_OWNER -> User("u2", "خالد التاجر", "owner@alasalah.com", role, "m1")
            UserRole.MERCHANT_EMPLOYEE -> User("u3", "محمد النقاط", "mohammed@alasalah.com", role, "m1", EmployeeRole.POINTS_EMPLOYEE)
            UserRole.CUSTOMER -> User("u4", "سارة خالد", "sara@gmail.com", role)
        }
        _currentUser.update { newUser }
    }

    fun addNewMerchant(name: String, category: String, phone: String, address: String) {
        val newM = Merchant(
            id = "m_${System.currentTimeMillis()}",
            name = name,
            category = category,
            logoUrl = "https://images.unsplash.com/photo-1555396273-367ea4eb4db5",
            coverUrl = "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4",
            description = "متجر جديد مسجل في منصة Smart Loyalty.",
            phone = phone,
            email = "contact@$name.com",
            address = address,
            socialLinks = "instagram.com/$name",
            workingHours = "09:00 ص - 10:00 م",
            gpsCoordinates = "24.71° N, 46.67° E",
            subscriptionPlan = "الباقة الأساسية",
            subscriptionStart = "2026-06-01",
            subscriptionEnd = "2027-06-01",
            subscriptionStatus = "active",
            branchesCount = 1,
            customersCount = 1,
            newCustomersCount = 1,
            activeCards = 1,
            totalVisits = 1,
            pointsAwarded = 10,
            rewardsRedeemed = 0,
            status = "active"
        )
        _merchants.update { listOf(newM) + it }
        _stats.update { it.copy(totalMerchants = it.totalMerchants + 1, activeAccounts = it.activeAccounts + 1) }
        addLog("تسجيل تاجر جديد", "تم تسجيل التاجر ($name)", newM.id)
    }

    fun toggleMerchantStatus(merchantId: String) {
        _merchants.update { list ->
            list.map { m ->
                if (m.id == merchantId) {
                    val newStatus = if (m.status == "active") "suspended" else "active"
                    m.copy(status = newStatus, subscriptionStatus = newStatus)
                } else m
            }
        }
        addLog("تغيير حالة التاجر", "تم تحديث حالة التاجر", merchantId)
    }

    fun updateSubscription(merchantId: String, plan: String, endDate: String) {
        _merchants.update { list ->
            list.map { m ->
                if (m.id == merchantId) {
                    m.copy(subscriptionPlan = plan, subscriptionEnd = endDate, subscriptionStatus = "active", status = "active")
                } else m
            }
        }
        addLog("تحديث الباقة", "تم تحديث باقة الاشتراك إلى ($plan)", merchantId)
    }

    fun updateMerchantProfile(
        merchantId: String,
        name: String,
        description: String,
        phone: String,
        email: String,
        address: String,
        workingHours: String,
        socialLinks: String
    ) {
        _merchants.update { list ->
            list.map { m ->
                if (m.id == merchantId) {
                    m.copy(
                        name = name,
                        description = description,
                        phone = phone,
                        email = email,
                        address = address,
                        workingHours = workingHours,
                        socialLinks = socialLinks
                    )
                } else m
            }
        }
        addLog("تحديث بيانات المحل", "تم تحديث ملف المحل بنجاح", merchantId)
    }

    fun addBranch(merchantId: String, name: String, address: String, phone: String, workingHours: String) {
        val newB = Branch(
            id = "b_${System.currentTimeMillis()}",
            merchantId = merchantId,
            name = name,
            address = address,
            gpsLocation = "24.71° N, 46.67° E",
            phone = phone,
            workingHours = workingHours,
            activeEmployees = 1,
            visitsCount = 0
        )
        _branches.update { listOf(newB) + it }
        _merchants.update { list ->
            list.map { m -> if (m.id == merchantId) m.copy(branchesCount = m.branchesCount + 1) else m }
        }
        addLog("إنشاء فرع جديد", "تم إضافة فرع ($name)", merchantId)
    }

    fun addEmployee(merchantId: String, branchId: String, name: String, email: String, role: EmployeeRole) {
        val newEmp = Employee(
            id = "e_${System.currentTimeMillis()}",
            merchantId = merchantId,
            branchId = branchId,
            name = name,
            email = email,
            role = role,
            status = "active"
        )
        _employees.update { listOf(newEmp) + it }
        addLog("إضافة موظف", "تمت إضافة الموظف ($name) بصلاحية ${getRoleName(role)}", merchantId)
    }

    fun addLoyaltyProgram(merchantId: String, name: String, description: String, cardType: CardType, reward: String, goal: Int) {
        val newProg = LoyaltyProgram(
            id = "p_${System.currentTimeMillis()}",
            merchantId = merchantId,
            name = name,
            description = description,
            cardType = cardType,
            pointsPerCurrency = 1,
            pointsPerVisit = 10,
            requiredGoal = goal,
            rewardDescription = reward,
            startDate = "2026-06-01",
            endDate = "2027-06-01",
            status = "active"
        )
        _loyaltyPrograms.update { listOf(newProg) + it }
        addLog("إنشاء برنامج ولاء", "تم إنشاء برنامج ($name)", merchantId)
    }

    fun addPointsOrStamp(cardId: String, valueToAdd: Int, isStamp: Boolean, reason: String) {
        val currentUserRole = _currentUser.value.employeeRole
        if (_currentUser.value.role == UserRole.MERCHANT_EMPLOYEE && currentUserRole == EmployeeRole.READ_ONLY) {
            return
        }

        _customerCards.update { list ->
            list.map { card ->
                if (card.id == cardId) {
                    if (isStamp) {
                        val newStamps = if (card.currentStamps + valueToAdd <= card.maxGoal) card.currentStamps + valueToAdd else card.maxGoal
                        card.copy(currentStamps = newStamps, totalVisits = card.totalVisits + 1)
                    } else {
                        card.copy(currentPoints = card.currentPoints + valueToAdd)
                    }
                } else card
            }
        }

        val card = _customerCards.value.firstOrNull { it.id == cardId }
        val transType = if (isStamp) "RECORD_VISIT" else "ADD_POINTS"
        val valStr = if (isStamp) "$valueToAdd ختم" else "+$valueToAdd نقطة"

        val newTrans = LoyaltyTransaction(
            id = "t_${System.currentTimeMillis()}",
            merchantId = "m1",
            timestamp = "الآن",
            type = transType,
            customerName = card?.customerName ?: "زبون",
            actor = _currentUser.value.name,
            value = valStr,
            reason = reason
        )
        _transactions.update { listOf(newTrans) + it }
        addLog(transType, "تمت العملية للزبون ${card?.customerName}: $valStr ($reason)", "m1")
    }

    fun redeemReward(cardId: String, reason: String) {
        val currentUserRole = _currentUser.value.employeeRole
        if (_currentUser.value.role == UserRole.MERCHANT_EMPLOYEE && currentUserRole == EmployeeRole.READ_ONLY) {
            return
        }

        val card = _customerCards.value.firstOrNull { it.id == cardId }
        _customerCards.update { list ->
            list.map { c ->
                if (c.id == cardId) {
                    c.copy(currentStamps = 0, currentPoints = maxOf(0, c.currentPoints - 50))
                } else c
            }
        }

        val newTrans = LoyaltyTransaction(
            id = "t_${System.currentTimeMillis()}",
            merchantId = "m1",
            timestamp = "الآن",
            type = "REDEEM_REWARD",
            customerName = card?.customerName ?: "زبون",
            actor = _currentUser.value.name,
            value = "استبدال مكافأة",
            reason = reason
        )
        _transactions.update { listOf(newTrans) + it }
        addLog("REDEEM_REWARD", "استبدال مكافأة للزبون ${card?.customerName}", "m1")
    }

    fun cancelTransaction(transactionId: String, cancelReason: String) {
        val trans = _transactions.value.firstOrNull { it.id == transactionId }
        val newTrans = LoyaltyTransaction(
            id = "t_${System.currentTimeMillis()}",
            merchantId = "m1",
            timestamp = "الآن",
            type = "CANCEL",
            customerName = trans?.customerName ?: "زبون",
            actor = _currentUser.value.name,
            value = "إلغاء معاملة",
            reason = cancelReason
        )
        _transactions.update { listOf(newTrans) + it }
        addLog("CANCEL", "إلغاء معاملة سابقة بسبب: $cancelReason", "m1")
    }

    private fun addLog(action: String, details: String, merchantId: String?) {
        val newLog = AuditLog(
            id = "l_${System.currentTimeMillis()}",
            timestamp = "الآن",
            action = action,
            actor = _currentUser.value.name,
            details = details,
            merchantId = merchantId
        )
        _auditLogs.update { listOf(newLog) + it }
    }

    fun getRoleName(role: EmployeeRole): String {
        return when (role) {
            EmployeeRole.BRANCH_MANAGER -> "مدير فرع"
            EmployeeRole.POINTS_EMPLOYEE -> "موظف نقاط"
            EmployeeRole.REWARDS_EMPLOYEE -> "موظف مكافآت"
            EmployeeRole.READ_ONLY -> "موظف عرض فقط"
        }
    }

    fun getCardTypeName(type: CardType): String {
        return when (type) {
            CardType.POINTS -> "بطاقة النقاط"
            CardType.STAMP -> "بطاقة عدد الزيارات"
            CardType.REWARDS -> "بطاقة المكافآت"
            CardType.DISCOUNT -> "بطاقة الخصومات"
            CardType.MEMBERSHIP -> "بطاقة العضوية"
        }
    }
}
