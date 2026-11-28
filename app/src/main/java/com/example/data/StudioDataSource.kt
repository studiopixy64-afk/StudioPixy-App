package com.example.data

import com.example.data.model.BusinessConfig
import com.example.data.model.CartItem
import com.example.data.model.CustomerProfile
import com.example.data.model.OrderLineItem
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentCalculator
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStage
import com.example.data.model.PaymentStatus
import com.example.data.model.StudioOrder
import com.example.data.model.StudioPayment
import com.example.data.model.StudioReview
import com.example.data.model.StudioService
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

interface StudioDataSource {
    suspend fun checkIsAdmin(): Boolean
    fun observeServices(): Flow<List<StudioService>>
    suspend fun seedStarterServicesIfEmpty(): Result<Int>
    suspend fun seedMissingMugStartersIfNeeded(): Result<Int> = Result.success(0)
    suspend fun forceRestoreStarterServices(): Result<Int>
    suspend fun saveService(service: StudioService): Result<Unit>
    suspend fun deleteService(serviceId: String): Result<Unit>
    fun observeBusinessConfig(): Flow<BusinessConfig>
    suspend fun saveBusinessConfig(config: BusinessConfig): Result<Unit>
    fun observeMyOrders(userId: String): Flow<List<StudioOrder>>
    fun observeAllOrdersAdmin(): Flow<List<StudioOrder>>
    suspend fun placeOrder(
        customerName: String,
        customerPhone: String,
        deliveryDetails: String = "",
        requirements: String,
        cartItems: List<CartItem>,
        paymentMethod: PaymentMethod = PaymentMethod.UPI_QR,
        payFullAmount: Boolean = false,
        advancePercentageOverride: Int? = null
    ): Result<StudioOrder>

    suspend fun updateOrderStatus(
        orderId: String,
        newStatus: OrderStatus,
        adminNotes: String
    ): Result<Unit>

    fun observeMyPayments(userId: String): Flow<List<StudioPayment>>
    fun observeAllPaymentsAdmin(): Flow<List<StudioPayment>>
    suspend fun createPaymentForOrder(
        order: StudioOrder,
        method: PaymentMethod,
        stage: PaymentStage,
        amountInr: Long
    ): Result<StudioPayment>

    suspend fun submitManualUpiReference(
        paymentId: String,
        upiApp: String,
        upiReference: String,
        screenshotUrl: String = ""
    ): Result<Unit>

    suspend fun markCashPaymentRequested(
        paymentId: String
    ): Result<Unit>

    suspend fun updatePaymentStatusAdmin(
        paymentId: String,
        newStatus: PaymentStatus,
        adminNotes: String
    ): Result<Unit>

    fun observeCustomersAdmin(): Flow<List<CustomerProfile>>
    suspend fun updateCustomerAdmin(
        customerId: String,
        displayName: String,
        phone: String,
        notes: String
    ): Result<Unit>

    fun observeReviews(): Flow<List<StudioReview>>
    suspend fun submitReview(
        authorName: String,
        rating: Int,
        serviceUsed: String,
        comment: String
    ): Result<Unit>
}

/**
 * Device-local fallback repository used when Firebase is not configured in the APK
 * or during local Robolectric/unit tests.
 */
class LocalStudioRepository : StudioDataSource {

    private val servicesFlow = MutableStateFlow(
        DefaultStudioSeed.starterServices().map { (id, service) -> service.copy(id = id) }
    )
    private val configFlow = MutableStateFlow(DefaultStudioSeed.defaultBusinessConfig)
    private val ordersFlow = MutableStateFlow<List<StudioOrder>>(emptyList())
    private val paymentsFlow = MutableStateFlow<List<StudioPayment>>(emptyList())
    private val customersFlow = MutableStateFlow<List<CustomerProfile>>(emptyList())
    private val reviewsFlow = MutableStateFlow<List<StudioReview>>(emptyList())

    override suspend fun checkIsAdmin(): Boolean = true

    override fun observeServices(): Flow<List<StudioService>> =
        servicesFlow.map { list -> list.sortedBy { it.sortOrder } }

    override suspend fun seedStarterServicesIfEmpty(): Result<Int> {
        if (servicesFlow.value.isNotEmpty()) return Result.success(0)
        val seeded = DefaultStudioSeed.starterServices().map { (id, service) -> service.copy(id = id) }
        servicesFlow.value = seeded
        return Result.success(seeded.size)
    }

    override suspend fun forceRestoreStarterServices(): Result<Int> {
        val seeded = DefaultStudioSeed.starterServices().map { (id, service) -> service.copy(id = id) }
        servicesFlow.update { existing ->
            val seededIds = seeded.map { it.id }.toSet()
            existing.filterNot { it.id in seededIds } + seeded
        }
        return Result.success(seeded.size)
    }

    override suspend fun saveService(service: StudioService): Result<Unit> {
        if (service.name.isBlank()) return Result.failure(IllegalArgumentException("Service name cannot be empty"))
        if (service.priceInr < 0L) return Result.failure(IllegalArgumentException("Price cannot be negative"))
        val docId = if (service.id.isBlank()) {
            "svc_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        } else {
            service.id
        }
        val saved = service.copy(id = docId, updatedAt = Timestamp.now())
        servicesFlow.update { list ->
            if (list.any { it.id == docId }) {
                list.map { if (it.id == docId) saved else it }
            } else {
                list + saved
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteService(serviceId: String): Result<Unit> {
        if (serviceId.isBlank()) return Result.failure(IllegalArgumentException("Service ID required"))
        servicesFlow.update { list -> list.filterNot { it.id == serviceId } }
        return Result.success(Unit)
    }

    override fun observeBusinessConfig(): Flow<BusinessConfig> = configFlow.asStateFlow()

    override suspend fun saveBusinessConfig(config: BusinessConfig): Result<Unit> {
        if (config.businessName.isBlank()) return Result.failure(IllegalArgumentException("Business name is required"))
        if (config.whatsappNumber.trim().length < 7) return Result.failure(IllegalArgumentException("Valid WhatsApp number is required"))
        if (config.phoneNumber.trim().length < 7) return Result.failure(IllegalArgumentException("Valid phone number is required"))
        if (config.advancePercentage !in 0L..100L) return Result.failure(IllegalArgumentException("Advance percentage must be 0–100%"))
        configFlow.value = config.copy(updatedAt = Timestamp.now())
        return Result.success(Unit)
    }

    override fun observeMyOrders(userId: String): Flow<List<StudioOrder>> =
        ordersFlow.map { list -> list.filter { it.userId == userId } }

    override fun observeAllOrdersAdmin(): Flow<List<StudioOrder>> = ordersFlow.asStateFlow()

    override suspend fun placeOrder(
        customerName: String,
        customerPhone: String,
        deliveryDetails: String,
        requirements: String,
        cartItems: List<CartItem>,
        paymentMethod: PaymentMethod,
        payFullAmount: Boolean,
        advancePercentageOverride: Int?
    ): Result<StudioOrder> {
        if (customerName.trim().isEmpty()) return Result.failure(IllegalArgumentException("Please enter your name"))
        if (customerPhone.trim().length < 7) return Result.failure(IllegalArgumentException("Please enter a valid phone number"))
        if (cartItems.isEmpty()) return Result.failure(IllegalArgumentException("Select at least one service"))

        val orderId = "ord_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val lineItems = cartItems.take(30).map { cartItem ->
            OrderLineItem(
                serviceId = cartItem.service.id,
                serviceName = cartItem.service.name,
                unitPriceInr = cartItem.service.priceInr,
                quantity = cartItem.quantity.toLong().coerceIn(1L, 500L),
                lineTotalInr = cartItem.lineTotalInr
            )
        }
        val totalQty = lineItems.sumOf { it.quantity }.coerceIn(1L, 1000L)
        val totalAmt = lineItems.sumOf { it.lineTotalInr }.coerceIn(0L, 50_000_000L)
        val now = Timestamp.now()
        val sanitizedDelivery = deliveryDetails.trim().ifBlank { "Studio Pickup" }.take(400)

        val advPct = (advancePercentageOverride ?: configFlow.value.advancePercentageInt).coerceIn(0, 100)
        val breakdown = PaymentCalculator.computeBreakdown(
            totalAmountInr = totalAmt,
            advancePercentage = advPct,
            paidAmountInr = 0L,
            payFullAmount = payFullAmount
        )

        val savedOrder = StudioOrder(
            id = orderId,
            userId = "local_guest",
            customerEmail = "",
            customerName = customerName.trim().take(80),
            customerPhone = customerPhone.trim().take(20),
            deliveryDetails = sanitizedDelivery,
            requirements = requirements.trim().take(600),
            items = lineItems,
            totalQuantity = totalQty,
            totalAmountInr = totalAmt,
            status = OrderStatus.PENDING.name,
            advancePercentage = advPct.toLong(),
            advanceAmountInr = breakdown.advanceAmountInr,
            paidAmountInr = 0L,
            paymentMethod = paymentMethod.name,
            paymentStatus = PaymentStatus.PENDING.name,
            createdAt = now,
            updatedAt = now
        )
        ordersFlow.update { listOf(savedOrder) + it }

        if (breakdown.dueNowInr > 0L) {
            val initialPayment = StudioPayment(
                id = "pay_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                orderId = orderId,
                userId = "local_guest",
                customerName = savedOrder.customerName,
                customerPhone = savedOrder.customerPhone,
                receiptNumber = "PIXY-${orderId.takeLast(6).uppercase()}-01",
                stage = breakdown.nextStage.name,
                method = paymentMethod.name,
                status = PaymentStatus.PENDING.name,
                amountInr = breakdown.dueNowInr,
                orderTotalInr = totalAmt,
                advancePercentage = advPct.toLong(),
                createdAt = now,
                updatedAt = now
            )
            paymentsFlow.update { listOf(initialPayment) + it }
        }

        customersFlow.update { list ->
            val existing = list.find { it.phone == savedOrder.customerPhone }
            if (existing != null) {
                list.map {
                    if (it.id == existing.id) {
                        it.copy(
                            displayName = savedOrder.customerName,
                            orderCount = it.orderCount + 1L,
                            updatedAt = now
                        )
                    } else it
                }
            } else {
                listOf(
                    CustomerProfile(
                        id = "cust_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                        userId = "local_guest",
                        displayName = savedOrder.customerName,
                        phone = savedOrder.customerPhone,
                        orderCount = 1L,
                        createdAt = now,
                        updatedAt = now
                    )
                ) + list
            }
        }
        return Result.success(savedOrder)
    }

    override suspend fun updateOrderStatus(
        orderId: String,
        newStatus: OrderStatus,
        adminNotes: String
    ): Result<Unit> {
        if (orderId.isBlank()) return Result.failure(IllegalArgumentException("Order ID required"))
        ordersFlow.update { list ->
            list.map {
                if (it.id == orderId) {
                    it.copy(
                        status = newStatus.name,
                        adminNotes = adminNotes.trim().take(400),
                        updatedAt = Timestamp.now()
                    )
                } else it
            }
        }
        return Result.success(Unit)
    }

    // --- PAYMENTS ---
    override fun observeMyPayments(userId: String): Flow<List<StudioPayment>> =
        paymentsFlow.map { list -> list.filter { it.userId == userId } }

    override fun observeAllPaymentsAdmin(): Flow<List<StudioPayment>> = paymentsFlow.asStateFlow()

    override suspend fun createPaymentForOrder(
        order: StudioOrder,
        method: PaymentMethod,
        stage: PaymentStage,
        amountInr: Long
    ): Result<StudioPayment> {
        if (amountInr <= 0L) return Result.failure(IllegalArgumentException("Payment amount must be greater than ₹0"))
        val existingCount = paymentsFlow.value.count { it.orderId == order.id }
        val seq = (existingCount + 1).toString().padStart(2, '0')
        val now = Timestamp.now()
        val payment = StudioPayment(
            id = "pay_${UUID.randomUUID().toString().replace("-", "").take(14)}",
            orderId = order.id,
            userId = order.userId.ifBlank { "local_guest" },
            customerName = order.customerName.ifBlank { "Customer" },
            customerPhone = order.customerPhone.ifBlank { "0000000000" },
            receiptNumber = "PIXY-${order.id.takeLast(6).uppercase()}-$seq",
            stage = stage.name,
            method = method.name,
            status = PaymentStatus.PENDING.name,
            amountInr = amountInr,
            orderTotalInr = order.totalAmountInr,
            advancePercentage = order.advancePercentage,
            createdAt = now,
            updatedAt = now
        )
        paymentsFlow.update { listOf(payment) + it }
        return Result.success(payment)
    }

    override suspend fun submitManualUpiReference(
        paymentId: String,
        upiApp: String,
        upiReference: String,
        screenshotUrl: String
    ): Result<Unit> {
        val cleanRef = upiReference.trim()
        if (cleanRef.length < 6) {
            return Result.failure(IllegalArgumentException("Enter a valid 6+ character UPI Transaction ID / UTR"))
        }
        val exists = paymentsFlow.value.any { it.id == paymentId }
        if (!exists) return Result.failure(IllegalArgumentException("Payment record not found"))

        // Security rule: never mark paid just from UPI app launch, screenshot, or UTR entry; awaits Admin verification
        paymentsFlow.update { list ->
            list.map {
                if (it.id == paymentId && it.statusEnum == PaymentStatus.PENDING) {
                    it.copy(
                        method = PaymentMethod.UPI_QR.name,
                        upiApp = upiApp.trim().take(40),
                        upiReference = cleanRef.take(80),
                        screenshotUrl = if (screenshotUrl.isNotBlank()) screenshotUrl.take(250_000) else it.screenshotUrl,
                        updatedAt = Timestamp.now()
                    )
                } else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun markCashPaymentRequested(paymentId: String): Result<Unit> {
        val exists = paymentsFlow.value.any { it.id == paymentId }
        if (!exists) return Result.failure(IllegalArgumentException("Payment record not found"))
        paymentsFlow.update { list ->
            list.map {
                if (it.id == paymentId && it.statusEnum == PaymentStatus.PENDING) {
                    it.copy(
                        method = PaymentMethod.CASH.name,
                        updatedAt = Timestamp.now()
                    )
                } else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun updatePaymentStatusAdmin(
        paymentId: String,
        newStatus: PaymentStatus,
        adminNotes: String
    ): Result<Unit> {
        val target = paymentsFlow.value.find { it.id == paymentId }
            ?: return Result.failure(IllegalArgumentException("Payment record not found"))
        paymentsFlow.update { list ->
            list.map {
                if (it.id == paymentId) {
                    it.copy(
                        status = newStatus.name,
                        verifiedByAdmin = newStatus.countsAsCollected,
                        adminNotes = adminNotes.trim().take(400),
                        updatedAt = Timestamp.now()
                    )
                } else it
            }
        }
        syncOrderPaymentRollup(target.orderId)
        return Result.success(Unit)
    }

    private fun syncOrderPaymentRollup(orderId: String) {
        val orderPayments = paymentsFlow.value.filter { it.orderId == orderId }
        val collected = orderPayments.filter { it.statusEnum.countsAsCollected }.sumOf { it.amountInr }
        val latestMethod = orderPayments.firstOrNull()?.method
        ordersFlow.update { list ->
            list.map { order ->
                if (order.id == orderId) {
                    val derivedStatus = PaymentCalculator.deriveOrderPaymentStatus(
                        totalAmountInr = order.totalAmountInr,
                        advanceAmountInr = order.effectiveAdvanceAmountInr,
                        payments = orderPayments,
                        fallbackPaidAmountInr = collected
                    )
                    order.copy(
                        paidAmountInr = collected.coerceAtMost(order.totalAmountInr),
                        paymentStatus = derivedStatus.name,
                        paymentMethod = latestMethod ?: order.paymentMethod,
                        updatedAt = Timestamp.now()
                    )
                } else order
            }
        }
    }

    override fun observeCustomersAdmin(): Flow<List<CustomerProfile>> = customersFlow.asStateFlow()

    override suspend fun updateCustomerAdmin(
        customerId: String,
        displayName: String,
        phone: String,
        notes: String
    ): Result<Unit> {
        if (customerId.isBlank()) return Result.failure(IllegalArgumentException("Customer ID required"))
        if (displayName.isBlank()) return Result.failure(IllegalArgumentException("Customer name required"))
        customersFlow.update { list ->
            list.map {
                if (it.id == customerId) {
                    it.copy(
                        displayName = displayName.trim().take(80),
                        phone = phone.trim().take(20),
                        notes = notes.trim().take(400),
                        updatedAt = Timestamp.now()
                    )
                } else it
            }
        }
        return Result.success(Unit)
    }

    override fun observeReviews(): Flow<List<StudioReview>> = reviewsFlow.asStateFlow()

    override suspend fun submitReview(
        authorName: String,
        rating: Int,
        serviceUsed: String,
        comment: String
    ): Result<Unit> {
        if (authorName.trim().isEmpty()) return Result.failure(IllegalArgumentException("Name is required"))
        if (comment.trim().length < 2) return Result.failure(IllegalArgumentException("Please write a brief review"))
        val now = Timestamp.now()
        val review = StudioReview(
            id = "rev_${UUID.randomUUID().toString().replace("-", "").take(14)}",
            userId = "local_guest",
            authorName = authorName.trim().take(60),
            rating = rating.coerceIn(1, 5).toLong(),
            serviceUsed = serviceUsed.trim().ifBlank { "Studio Pixy" }.take(80),
            comment = comment.trim().take(400),
            createdAt = now,
            updatedAt = now
        )
        reviewsFlow.update { listOf(review) + it }
        return Result.success(Unit)
    }
}
