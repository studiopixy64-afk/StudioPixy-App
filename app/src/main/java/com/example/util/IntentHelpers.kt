package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import com.example.data.model.CartItem
import com.example.data.model.PaymentCalculator
import com.example.data.model.StudioOrder
import com.example.data.model.StudioPayment
import com.google.firebase.Timestamp
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

object IntentHelpers {

    fun formatInr(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(Locale.Builder().setLanguage("en").setRegion("IN").build())
        return "₹${formatter.format(amount)}"
    }

    fun formatOrderTimestamp(timestamp: Timestamp?): String {
        if (timestamp == null) return "Just now"
        val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.Builder().setLanguage("en").setRegion("IN").build())
        return formatter.format(timestamp.toDate())
    }

    fun cleanWhatsAppDigits(rawNumber: String): String {
        val digits = rawNumber.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.startsWith("0") && digits.length == 11 -> "91${digits.drop(1)}"
            else -> digits
        }
    }

    fun buildSingleOrCartOrderMessage(
        businessName: String,
        orderId: String?,
        customerName: String,
        customerPhone: String,
        deliveryDetails: String = "",
        requirements: String,
        items: List<CartItem>,
        advancePercentage: Int = 30,
        paymentMethodLabel: String = "",
        payFullAmount: Boolean = false
    ): String {
        val total = items.sumOf { it.lineTotalInr }
        val breakdown = PaymentCalculator.computeBreakdown(
            totalAmountInr = total,
            advancePercentage = advancePercentage,
            payFullAmount = payFullAmount
        )
        return buildString {
            appendLine("*$businessName — New Order*")
            if (!orderId.isNullOrBlank()) {
                appendLine("Order ID: #$orderId")
            }
            appendLine("------------------------")
            items.forEachIndexed { idx, item ->
                appendLine("${idx + 1}. ${item.service.name} × ${item.quantity} = ${formatInr(item.lineTotalInr)}")
            }
            appendLine("------------------------")
            appendLine("*Estimated Total:* ${formatInr(total)}")
            if (paymentMethodLabel.isNotBlank()) {
                val planLabel = if (payFullAmount || breakdown.advancePercentage == 100) {
                    "Full Payment (${formatInr(breakdown.dueNowInr)})"
                } else {
                    "${breakdown.advancePercentage}% Advance (${formatInr(breakdown.dueNowInr)}) • Balance ${formatInr((total - breakdown.dueNowInr).coerceAtLeast(0L))}"
                }
                appendLine("*Payment Plan:* $planLabel")
                appendLine("*Payment Method:* $paymentMethodLabel")
            }
            appendLine("*Customer:* $customerName")
            appendLine("*Phone:* $customerPhone")
            if (deliveryDetails.isNotBlank()) {
                appendLine("*Delivery:* $deliveryDetails")
            }
            if (requirements.isNotBlank()) {
                appendLine("*Requirements:* $requirements")
            }
            append("Sent via Studio Pixy Android App")
        }
    }

    fun buildExistingOrderMessage(businessName: String, order: StudioOrder): String {
        return buildString {
            appendLine("*$businessName — Order #${order.id}*")
            appendLine("Status: ${order.statusEnum.displayName}")
            appendLine("Date: ${formatOrderTimestamp(order.createdAt)}")
            appendLine("------------------------")
            order.items.forEachIndexed { idx, item ->
                appendLine("${idx + 1}. ${item.serviceName} × ${item.quantity} = ${formatInr(item.lineTotalInr)}")
            }
            appendLine("------------------------")
            appendLine("*Estimated Total:* ${formatInr(order.totalAmountInr)}")
            appendLine("*Payment Status:* ${order.paymentStatusEnum.displayName} (${order.paymentMethodEnum.displayName})")
            appendLine("*Paid:* ${formatInr(order.paidAmountInr)} | *Remaining:* ${formatInr(order.remainingBalanceInr)}")
            appendLine("*Customer:* ${order.customerName} (${order.customerPhone})")
            if (order.deliveryDetails.isNotBlank()) {
                appendLine("*Delivery:* ${order.deliveryDetails}")
            }
            if (order.requirements.isNotBlank()) {
                appendLine("*Requirements:* ${order.requirements}")
            }
        }
    }

    fun buildPaymentReceiptShareText(
        businessName: String,
        order: StudioOrder,
        payment: StudioPayment
    ): String = buildString {
        appendLine("*$businessName — Payment Receipt*")
        appendLine("Receipt No: ${payment.receiptNumber}")
        appendLine("Order ID: #${order.id}")
        appendLine("Date: ${formatOrderTimestamp(payment.createdAt)}")
        appendLine("Customer: ${payment.customerName} (${payment.customerPhone})")
        appendLine("Payment Type: ${payment.stageEnum.displayName}")
        appendLine("Method: ${payment.methodEnum.displayName}")
        appendLine("Status: ${payment.statusEnum.displayName}")
        appendLine("Amount: ${formatInr(payment.amountInr)}")
        appendLine("Order Total: ${formatInr(order.totalAmountInr)} | Paid: ${formatInr(order.paidAmountInr)} | Balance: ${formatInr(order.remainingBalanceInr)}")
        if (payment.upiReference.isNotBlank()) {
            appendLine("UPI Ref / UTR: ${payment.upiReference}")
        }
    }

    fun openUpiApp(
        context: Context,
        upiUri: String,
        packageName: String? = null,
        appDisplayName: String = "UPI App"
    ): Boolean {
        val parsed = Uri.parse(upiUri)
        val targetedIntent = Intent(Intent.ACTION_VIEW, parsed).apply {
            if (!packageName.isNullOrBlank()) {
                setPackage(packageName)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(targetedIntent)
            true
        } catch (_: Exception) {
            if (!packageName.isNullOrBlank()) {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, parsed).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return try {
                    context.startActivity(fallbackIntent)
                    true
                } catch (_: Exception) {
                    Toast.makeText(context, "$appDisplayName not found. Scan the QR code instead.", Toast.LENGTH_SHORT).show()
                    false
                }
            }
            Toast.makeText(context, "No UPI app found on this device. Scan the QR code instead.", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        manager.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    fun shareText(context: Context, subject: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, subject).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to share right now", Toast.LENGTH_SHORT).show()
        }
    }

    fun openWhatsApp(context: Context, phoneNumber: String, message: String) {
        val digits = cleanWhatsAppDigits(phoneNumber)
        if (digits.isBlank()) {
            Toast.makeText(context, "Studio WhatsApp number not configured", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open WhatsApp or browser", Toast.LENGTH_SHORT).show()
        }
    }

    fun dialPhone(context: Context, phoneNumber: String) {
        val cleaned = phoneNumber.trim()
        if (cleaned.isBlank()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "No phone dialer available", Toast.LENGTH_SHORT).show()
        }
    }

    fun openGoogleMaps(context: Context, query: String) {
        val encoded = Uri.encode(query.ifBlank { "Studio Pixy" })
        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(geoIntent)
        } catch (_: Exception) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(webIntent)
            } catch (_: Exception) {
                Toast.makeText(context, "Unable to open Maps", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun sendEmail(context: Context, email: String, subject: String) {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${email.trim()}")
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "No email app found", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareStudioApp(context: Context, businessName: String, phone: String, address: String) {
        val text = buildString {
            appendLine("Check out *$businessName* — Photography, Custom Photo Frames, Passport Photos & Printing!")
            appendLine("Address: $address")
            appendLine("Call / WhatsApp: $phone")
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, businessName)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, "Share $businessName").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to share right now", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Compresses a Photo Picker URI into a crisp JPEG data URI safely under Firestore's 250,000 char field limit.
     */
    fun uriToCompressedDataUrl(context: Context, uri: Uri): String? {
        return try {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }

            val attempts = listOf(
                900 to 82,
                720 to 75,
                560 to 68,
                420 to 60
            )
            for ((maxDim, quality) in attempts) {
                var sampleSize = 1
                while (boundsOpts.outWidth / sampleSize > maxDim || boundsOpts.outHeight / sampleSize > maxDim) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return null

                val ratio = minOf(
                    maxDim.toFloat() / decoded.width.coerceAtLeast(1),
                    maxDim.toFloat() / decoded.height.coerceAtLeast(1),
                    1f
                )
                val scaled = if (ratio < 1f) {
                    Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * ratio).toInt().coerceAtLeast(1),
                        (decoded.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    decoded
                }

                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val bytes = out.toByteArray()
                if (scaled != decoded) scaled.recycle()
                decoded.recycle()

                if (bytes.size <= 170_000) {
                    val encoded = "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
                    if (encoded.length <= 240_000) {
                        return encoded
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }
}
