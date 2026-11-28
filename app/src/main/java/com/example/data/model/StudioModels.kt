package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.net.URLEncoder
import kotlin.math.roundToLong

enum class ServiceCategory(
    val displayName: String,
    val hindiLabel: String
) {
    PHOTO_FRAMES("Photo Frames", "फोटो फ्रेम"),
    PASSPORT_PHOTO("Passport Photography", "पासपोर्ट फोटो"),
    PHOTOGRAPHY_SERVICES("Photography Services", "फोटोग्राफी सेवाएं"),
    PHOTO_PRINTING("Photo Printing", "फोटो प्रिंटिंग"),
    MUG_PRINTING("Mug Printing", "मग प्रिंटिंग");

    companion object {
        fun fromRaw(raw: String?): ServiceCategory =
            entries.firstOrNull { it.name == raw } ?: PHOTO_FRAMES
    }
}

enum class OrderStatus(
    val displayName: String,
    val hindiLabel: String
) {
    PENDING("Pending", "प्रतीक्षारत"),
    CONFIRMED("Confirmed", "कन्फर्म"),
    PROCESSING("Processing", "प्रोसेसिंग"),
    READY_FOR_DELIVERY("Ready for Delivery", "डिलीवरी के लिए तैयार"),
    COMPLETED("Completed", "पूर्ण"),
    CANCELLED("Cancelled", "रद्द");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentMethod(
    val displayName: String,
    val hindiLabel: String
) {
    UPI_QR("UPI QR / App", "यूपीआई क्यूआर / ऐप"),
    CASH("Cash at Studio", "नकद भुगतान");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: UPI_QR
    }
}

enum class PaymentStatus(
    val displayName: String,
    val hindiLabel: String
) {
    PENDING("Pending", "प्रतीक्षारत"),
    ADVANCE_PAID("Advance Paid", "अग्रिम भुगतान"),
    PARTIALLY_PAID("Partially Paid", "आंशिक भुगतान"),
    FULLY_PAID("Fully Paid", "पूर्ण भुगतान"),
    FAILED("Failed", "असफल"),
    REFUNDED("Refunded", "रिफंड");

    val countsAsCollected: Boolean
        get() = this == ADVANCE_PAID || this == PARTIALLY_PAID || this == FULLY_PAID

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentStage(
    val displayName: String,
    val hindiLabel: String
) {
    ADVANCE("Advance Payment", "अग्रिम राशि"),
    BALANCE("Remaining Balance", "शेष राशि"),
    FULL("Full Payment", "पूर्ण भुगतान");

    companion object {
        fun fromRaw(raw: String?): PaymentStage =
            entries.firstOrNull { it.name == raw } ?: ADVANCE
    }
}

data class PaymentBreakdown(
    val totalAmountInr: Long,
    val advancePercentage: Int,
    val advanceAmountInr: Long,
    val paidAmountInr: Long,
    val remainingBalanceInr: Long,
    val dueNowInr: Long,
    val nextStage: PaymentStage
)

object PaymentCalculator {

    fun computeAdvanceAmount(totalAmountInr: Long, advancePercentage: Int): Long {
        if (totalAmountInr <= 0L) return 0L
        val pct = advancePercentage.coerceIn(0, 100)
        if (pct == 0) return 0L
        if (pct == 100) return totalAmountInr
        return (totalAmountInr * (pct / 100.0)).roundToLong().coerceIn(1L, totalAmountInr)
    }

    fun computeBreakdown(
        totalAmountInr: Long,
        advancePercentage: Int,
        paidAmountInr: Long = 0L,
        payFullAmount: Boolean = false
    ): PaymentBreakdown {
        val safeTotal = totalAmountInr.coerceAtLeast(0L)
        val pct = advancePercentage.coerceIn(0, 100)
        val advanceAmount = computeAdvanceAmount(safeTotal, pct)
        val safePaid = paidAmountInr.coerceIn(0L, safeTotal)
        val remaining = (safeTotal - safePaid).coerceAtLeast(0L)
        val stage = when {
            payFullAmount || pct == 100 -> PaymentStage.FULL
            safePaid > 0L && remaining > 0L -> PaymentStage.BALANCE
            else -> PaymentStage.ADVANCE
        }
        val dueNow = when {
            remaining == 0L -> 0L
            payFullAmount || pct == 100 -> remaining
            safePaid == 0L -> advanceAmount.coerceAtLeast(if (safeTotal > 0L) 1L else 0L)
            else -> remaining
        }
        return PaymentBreakdown(
            totalAmountInr = safeTotal,
            advancePercentage = pct,
            advanceAmountInr = advanceAmount,
            paidAmountInr = safePaid,
            remainingBalanceInr = remaining,
            dueNowInr = dueNow,
            nextStage = stage
        )
    }

    fun deriveOrderPaymentStatus(
        totalAmountInr: Long,
        advanceAmountInr: Long,
        payments: List<StudioPayment>,
        fallbackPaidAmountInr: Long = 0L
    ): PaymentStatus {
        val collectedSum = if (payments.isNotEmpty()) {
            payments.filter { it.statusEnum.countsAsCollected }.sumOf { it.amountInr }
        } else {
            fallbackPaidAmountInr.coerceAtLeast(0L)
        }
        return when {
            totalAmountInr > 0L && collectedSum >= totalAmountInr -> PaymentStatus.FULLY_PAID
            collectedSum > 0L -> {
                if (advanceAmountInr > 0L && collectedSum <= advanceAmountInr) {
                    PaymentStatus.ADVANCE_PAID
                } else {
                    PaymentStatus.PARTIALLY_PAID
                }
            }
            payments.any { it.statusEnum == PaymentStatus.REFUNDED } -> PaymentStatus.REFUNDED
            payments.any { it.statusEnum == PaymentStatus.PENDING } -> PaymentStatus.PENDING
            payments.any { it.statusEnum == PaymentStatus.FAILED } -> PaymentStatus.FAILED
            else -> PaymentStatus.PENDING
        }
    }

    fun buildUpiPaymentUri(
        upiId: String,
        payeeName: String,
        amountInr: Long,
        transactionRef: String,
        note: String
    ): String {
        val cleanPa = upiId.trim().ifBlank { "studiopixy@okaxis" }
        val cleanPn = encodeParam(payeeName.trim().ifBlank { "Studio Pixy" })
        val cleanTr = encodeParam(transactionRef.trim().ifBlank { "PIXYORDER" })
        val cleanTn = encodeParam(note.trim().ifBlank { "Studio Pixy Payment" })
        val formattedAmt = "${amountInr.coerceAtLeast(1L)}.00"
        return "upi://pay?pa=$cleanPa&pn=$cleanPn&tr=$cleanTr&tn=$cleanTn&am=$formattedAmt&cu=INR"
    }

    private fun encodeParam(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}

@Keep
@IgnoreExtraProperties
data class StudioService(
    @DocumentId val id: String = "",
    val name: String = "",
    val nameHindi: String = "",
    val category: String = ServiceCategory.PHOTO_FRAMES.name,
    val priceInr: Long = 0L,
    val unitLabel: String = "per item",
    val description: String = "",
    val availableSizes: String = "",
    val imageKey: String = "drawable:img_frames_showcase",
    val popular: Boolean = false,
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ServiceCategory
        get() = ServiceCategory.fromRaw(category)

    fun parsedAvailableSizes(): List<String> =
        availableSizes.split(',', '|')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    fun toCreateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(80),
        "nameHindi" to nameHindi.trim().take(100),
        "category" to ServiceCategory.fromRaw(category).name,
        "priceInr" to priceInr.coerceIn(0L, 10_000_000L),
        "unitLabel" to unitLabel.trim().ifBlank { "per item" }.take(40),
        "description" to description.trim().take(400),
        "availableSizes" to availableSizes.trim().take(200),
        "imageKey" to imageKey.take(250_000),
        "popular" to popular,
        "active" to active,
        "sortOrder" to sortOrder.coerceIn(0L, 10_000L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(80),
        "nameHindi" to nameHindi.trim().take(100),
        "category" to ServiceCategory.fromRaw(category).name,
        "priceInr" to priceInr.coerceIn(0L, 10_000_000L),
        "unitLabel" to unitLabel.trim().ifBlank { "per item" }.take(40),
        "description" to description.trim().take(400),
        "availableSizes" to availableSizes.trim().take(200),
        "imageKey" to imageKey.take(250_000),
        "popular" to popular,
        "active" to active,
        "sortOrder" to sortOrder.coerceIn(0L, 10_000L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class BusinessConfig(
    @DocumentId val id: String = "studio_profile",
    val businessName: String = "Studio Pixy",
    val tagline: String = "Luxury Photography, Framing & Fine Prints",
    val whatsappNumber: String = "+919876543210",
    val phoneNumber: String = "+919876543210",
    val address: String = "Shop No. 12, Main Market Road, Near City Square, New Delhi 110001",
    val email: String = "studiopixy64@gmail.com",
    val openingHours: String = "Mon–Sat: 9:30 AM – 8:30 PM | Sun: 10:30 AM – 6:00 PM",
    val googleMapsQuery: String = "Studio Pixy Photography Studio, New Delhi",
    val offerBadge: String = "FESTIVE SPECIAL • 15% OFF",
    val offerDescription: String = "15% off on Wedding Photography & Custom 16x20 Gold Frames this season!",
    val aboutDescription: String = "Studio Pixy is your trusted neighbourhood photography studio and fine printing atelier. From crisp 5-minute passport & visa portraits to bespoke luxury frames, wedding cinematography, and heirloom photo restoration, we craft every memory with precision.",
    val advancePercentage: Long = 30L,
    val upiId: String = "studiopixy@okaxis",
    val upiPayeeName: String = "Studio Pixy",
    val upiQrImageUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val advancePercentageInt: Int
        get() = advancePercentage.toInt().coerceIn(0, 100)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "businessName" to businessName.trim().ifBlank { "Studio Pixy" }.take(60),
        "tagline" to tagline.trim().take(140),
        "whatsappNumber" to whatsappNumber.trim().take(20),
        "phoneNumber" to phoneNumber.trim().take(20),
        "address" to address.trim().take(240),
        "email" to email.trim().take(120),
        "openingHours" to openingHours.trim().take(160),
        "googleMapsQuery" to googleMapsQuery.trim().take(200),
        "offerBadge" to offerBadge.trim().take(60),
        "offerDescription" to offerDescription.trim().take(240),
        "aboutDescription" to aboutDescription.trim().take(1200),
        "advancePercentage" to advancePercentage.coerceIn(0L, 100L),
        "upiId" to upiId.trim().ifBlank { "studiopixy@okaxis" }.take(100),
        "upiPayeeName" to upiPayeeName.trim().ifBlank { "Studio Pixy" }.take(80),
        "upiQrImageUrl" to upiQrImageUrl.take(250_000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "businessName" to businessName.trim().ifBlank { "Studio Pixy" }.take(60),
        "tagline" to tagline.trim().take(140),
        "whatsappNumber" to whatsappNumber.trim().take(20),
        "phoneNumber" to phoneNumber.trim().take(20),
        "address" to address.trim().take(240),
        "email" to email.trim().take(120),
        "openingHours" to openingHours.trim().take(160),
        "googleMapsQuery" to googleMapsQuery.trim().take(200),
        "offerBadge" to offerBadge.trim().take(60),
        "offerDescription" to offerDescription.trim().take(240),
        "aboutDescription" to aboutDescription.trim().take(1200),
        "advancePercentage" to advancePercentage.coerceIn(0L, 100L),
        "upiId" to upiId.trim().ifBlank { "studiopixy@okaxis" }.take(100),
        "upiPayeeName" to upiPayeeName.trim().ifBlank { "Studio Pixy" }.take(80),
        "upiQrImageUrl" to upiQrImageUrl.take(250_000),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class OrderLineItem(
    val serviceId: String = "",
    val serviceName: String = "",
    val unitPriceInr: Long = 0L,
    val quantity: Long = 1L,
    val lineTotalInr: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "serviceId" to serviceId,
        "serviceName" to serviceName,
        "unitPriceInr" to unitPriceInr,
        "quantity" to quantity,
        "lineTotalInr" to lineTotalInr
    )
}

@Keep
@IgnoreExtraProperties
data class StudioOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerEmail: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val deliveryDetails: String = "",
    val requirements: String = "",
    val items: List<OrderLineItem> = emptyList(),
    val totalQuantity: Long = 1L,
    val totalAmountInr: Long = 0L,
    val status: String = OrderStatus.PENDING.name,
    val adminNotes: String = "",
    val advancePercentage: Long = 30L,
    val advanceAmountInr: Long = 0L,
    val paidAmountInr: Long = 0L,
    val paymentMethod: String = PaymentMethod.UPI_QR.name,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: OrderStatus
        get() = OrderStatus.fromRaw(status)

    val paymentMethodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(paymentMethod)

    val paymentStatusEnum: PaymentStatus
        get() = PaymentStatus.fromRaw(paymentStatus)

    val effectiveAdvanceAmountInr: Long
        get() = if (advanceAmountInr > 0L) {
            advanceAmountInr
        } else {
            PaymentCalculator.computeAdvanceAmount(totalAmountInr, advancePercentage.toInt())
        }

    val remainingBalanceInr: Long
        get() = (totalAmountInr - paidAmountInr).coerceAtLeast(0L)

    fun matchesSearch(query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        val lower = trimmed.lowercase()
        val digitsQuery = trimmed.filter { it.isDigit() }
        val normalizedPhone = customerPhone.filter { it.isDigit() }
        return id.lowercase().contains(lower) ||
            customerPhone.lowercase().contains(lower) ||
            (digitsQuery.isNotEmpty() && normalizedPhone.contains(digitsQuery)) ||
            customerName.lowercase().contains(lower)
    }
}

@Keep
@IgnoreExtraProperties
data class StudioPayment(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val receiptNumber: String = "",
    val stage: String = PaymentStage.ADVANCE.name,
    val method: String = PaymentMethod.UPI_QR.name,
    val status: String = PaymentStatus.PENDING.name,
    val amountInr: Long = 0L,
    val orderTotalInr: Long = 0L,
    val advancePercentage: Long = 30L,
    val upiApp: String = "",
    val upiReference: String = "",
    val screenshotUrl: String = "",
    val verifiedByAdmin: Boolean = false,
    val adminNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val stageEnum: PaymentStage
        get() = PaymentStage.fromRaw(stage)

    val methodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(method)

    val statusEnum: PaymentStatus
        get() = PaymentStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "orderId" to orderId.trim().take(128),
        "userId" to userId.trim().take(128),
        "customerName" to customerName.trim().take(80),
        "customerPhone" to customerPhone.trim().take(20),
        "receiptNumber" to receiptNumber.trim().take(40),
        "stage" to PaymentStage.fromRaw(stage).name,
        "method" to PaymentMethod.fromRaw(method).name,
        "status" to PaymentStatus.PENDING.name,
        "amountInr" to amountInr.coerceIn(1L, 50_000_000L),
        "orderTotalInr" to orderTotalInr.coerceIn(0L, 50_000_000L),
        "advancePercentage" to advancePercentage.coerceIn(0L, 100L),
        "upiApp" to upiApp.trim().take(40),
        "upiReference" to upiReference.trim().take(80),
        "screenshotUrl" to screenshotUrl.take(250_000),
        "verifiedByAdmin" to false,
        "adminNotes" to "",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun matchesSearch(query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        val lower = trimmed.lowercase()
        val digitsQuery = trimmed.filter { it.isDigit() }
        val normalizedPhone = customerPhone.filter { it.isDigit() }
        return id.lowercase().contains(lower) ||
            orderId.lowercase().contains(lower) ||
            receiptNumber.lowercase().contains(lower) ||
            customerName.lowercase().contains(lower) ||
            customerPhone.lowercase().contains(lower) ||
            (digitsQuery.isNotEmpty() && normalizedPhone.contains(digitsQuery)) ||
            upiReference.lowercase().contains(lower)
    }
}

data class AdminPaymentSummary(
    val totalPayments: Int = 0,
    val pendingCount: Int = 0,
    val advancePaidCount: Int = 0,
    val partiallyPaidCount: Int = 0,
    val fullyPaidCount: Int = 0,
    val failedCount: Int = 0,
    val refundedCount: Int = 0,
    val totalCollectedInr: Long = 0L,
    val totalRemainingBalanceInr: Long = 0L
) {
    companion object {
        fun from(payments: List<StudioPayment>, orders: List<StudioOrder>): AdminPaymentSummary {
            val activeOrders = orders.filter { it.statusEnum != OrderStatus.CANCELLED }
            return AdminPaymentSummary(
                totalPayments = payments.size,
                pendingCount = payments.count { it.statusEnum == PaymentStatus.PENDING },
                advancePaidCount = payments.count { it.statusEnum == PaymentStatus.ADVANCE_PAID },
                partiallyPaidCount = payments.count { it.statusEnum == PaymentStatus.PARTIALLY_PAID },
                fullyPaidCount = payments.count { it.statusEnum == PaymentStatus.FULLY_PAID },
                failedCount = payments.count { it.statusEnum == PaymentStatus.FAILED },
                refundedCount = payments.count { it.statusEnum == PaymentStatus.REFUNDED },
                totalCollectedInr = payments
                    .filter { it.statusEnum.countsAsCollected }
                    .sumOf { it.amountInr },
                totalRemainingBalanceInr = activeOrders.sumOf { it.remainingBalanceInr }
            )
        }
    }
}

data class AdminOrderSummary(
    val totalOrders: Int = 0,
    val pendingCount: Int = 0,
    val confirmedCount: Int = 0,
    val processingCount: Int = 0,
    val readyForDeliveryCount: Int = 0,
    val completedCount: Int = 0,
    val cancelledCount: Int = 0,
    val totalRevenueInr: Long = 0L
) {
    companion object {
        fun fromOrders(orders: List<StudioOrder>): AdminOrderSummary = AdminOrderSummary(
            totalOrders = orders.size,
            pendingCount = orders.count { it.statusEnum == OrderStatus.PENDING },
            confirmedCount = orders.count { it.statusEnum == OrderStatus.CONFIRMED },
            processingCount = orders.count { it.statusEnum == OrderStatus.PROCESSING },
            readyForDeliveryCount = orders.count { it.statusEnum == OrderStatus.READY_FOR_DELIVERY },
            completedCount = orders.count { it.statusEnum == OrderStatus.COMPLETED },
            cancelledCount = orders.count { it.statusEnum == OrderStatus.CANCELLED },
            totalRevenueInr = orders
                .filter { it.statusEnum != OrderStatus.CANCELLED }
                .sumOf { it.totalAmountInr }
        )
    }
}

@Keep
@IgnoreExtraProperties
data class StudioReview(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val rating: Long = 5L,
    val serviceUsed: String = "",
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val notes: String = "",
    val orderCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CartItem(
    val service: StudioService,
    val quantity: Int = 1
) {
    val lineTotalInr: Long
        get() = service.priceInr * quantity.toLong()
}
