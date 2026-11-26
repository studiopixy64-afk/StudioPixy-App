package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminPaymentSummary
import com.example.data.model.BusinessConfig
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStage
import com.example.data.model.PaymentStatus
import com.example.data.model.StudioOrder
import com.example.data.model.StudioPayment
import com.example.ui.components.StudioServiceImage
import com.example.ui.components.badgeColor
import com.example.ui.theme.AmberPending
import com.example.ui.theme.AtelierCharcoal
import com.example.ui.theme.CardBorderGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldCompleted
import com.example.ui.theme.IvoryCream
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SlateVelvet
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.viewmodel.UiState
import com.example.util.IntentHelpers

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPaymentsTab(
    adminPaymentsState: UiState<List<StudioPayment>>,
    adminOrdersState: UiState<List<StudioOrder>>,
    filteredPayments: List<StudioPayment>,
    paymentSummary: AdminPaymentSummary,
    searchQuery: String,
    statusFilter: PaymentStatus?,
    businessConfig: BusinessConfig,
    isActionLoading: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onStatusFilterChange: (PaymentStatus?) -> Unit,
    onUpdatePaymentStatus: (paymentId: String, newStatus: PaymentStatus, adminNotes: String) -> Unit,
    onSaveAdvanceSettings: (advancePercentage: Int, upiId: String, upiPayeeName: String, upiQrImageUrl: String) -> Unit
) {
    val context = LocalContext.current
    var advancePctText by remember(businessConfig.advancePercentage) {
        mutableStateOf(businessConfig.advancePercentageInt.toString())
    }
    var upiIdText by remember(businessConfig.upiId) { mutableStateOf(businessConfig.upiId) }
    var upiPayeeText by remember(businessConfig.upiPayeeName) { mutableStateOf(businessConfig.upiPayeeName) }
    var upiQrUrlText by remember(businessConfig.upiQrImageUrl) { mutableStateOf(businessConfig.upiQrImageUrl) }
    var settingsError by remember { mutableStateOf<String?>(null) }
    var receiptPreview by remember { mutableStateOf<Pair<StudioOrder, StudioPayment>?>(null) }
    var zoomedScreenshotUrl by remember { mutableStateOf<String?>(null) }

    val qrPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                val compressed = IntentHelpers.uriToCompressedDataUrl(context, uri)
                if (compressed != null) {
                    upiQrUrlText = compressed
                    settingsError = null
                } else {
                    settingsError = "Could not compress selected QR image; please pick a smaller image."
                }
            }
        }
    )

    val allOrders = (adminOrdersState as? UiState.Success)?.data ?: emptyList()

    when (adminPaymentsState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ChampagneGold)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = adminPaymentsState.message, color = CrimsonAlert)
            }
        }
        is UiState.Success -> {
            val allPayments = adminPaymentsState.data
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("admin_payments_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Collected & Remaining Balance Overview
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_payment_summary_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "PAYMENT COLLECTIONS & BALANCES",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = EmeraldCompleted.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, EmeraldCompleted.copy(alpha = 0.5f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("Collected", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                                        Text(
                                            text = IntentHelpers.formatInr(paymentSummary.totalCollectedInr),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = EmeraldCompleted,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Surface(
                                    color = AmberPending.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, AmberPending.copy(alpha = 0.5f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("Pending Balance", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                                        Text(
                                            text = IntentHelpers.formatInr(paymentSummary.totalRemainingBalanceInr),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = AmberPending,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Total: ${paymentSummary.totalPayments} • Pending: ${paymentSummary.pendingCount} • Advance: ${paymentSummary.advancePaidCount} • Partial: ${paymentSummary.partiallyPaidCount} • Full: ${paymentSummary.fullyPaidCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSilver
                            )
                        }
                    }
                }

                // 2. Admin Advance % & Studio UPI Settings
                item {
                    val tfColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ChampagneGold,
                        unfocusedBorderColor = SubtleDivider,
                        focusedLabelColor = WarmGold,
                        unfocusedLabelColor = MutedSilver,
                        focusedTextColor = IvoryCream,
                        unfocusedTextColor = IvoryCream
                    )
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
                        border = BorderStroke(1.dp, CardBorderGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Advance Percentage & UPI Settings",
                                style = MaterialTheme.typography.titleMedium,
                                color = WarmGold,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(20, 30, 50, 100).forEach { pct ->
                                    FilterChip(
                                        selected = advancePctText == pct.toString(),
                                        onClick = { advancePctText = pct.toString(); settingsError = null },
                                        label = { Text("$pct%") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ChampagneGold,
                                            selectedLabelColor = ObsidianBlack,
                                            containerColor = SlateVelvet,
                                            labelColor = IvoryCream
                                        )
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = advancePctText,
                                onValueChange = { advancePctText = it.filter { ch -> ch.isDigit() }; settingsError = null },
                                label = { Text("Advance Booking Percentage (0–100%)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_advance_percentage_input")
                            )
                            OutlinedTextField(
                                value = upiIdText,
                                onValueChange = { upiIdText = it; settingsError = null },
                                label = { Text("Studio UPI ID (for QR & Apps)") },
                                singleLine = true,
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_upi_id_input")
                            )
                            OutlinedTextField(
                                value = upiPayeeText,
                                onValueChange = { upiPayeeText = it },
                                label = { Text("UPI Payee Name") },
                                singleLine = true,
                                colors = tfColors,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Surface(
                                color = SlateVelvet,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CardBorderGold),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Studio UPI QR Code Image",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ChampagneGold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        if (upiQrUrlText.isNotBlank()) {
                                            StudioServiceImage(
                                                imageKey = upiQrUrlText,
                                                contentDescription = "Uploaded Studio UPI QR",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .size(72.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .testTag("admin_upi_qr_preview")
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (upiQrUrlText.isNotBlank()) {
                                                    "Custom studio QR image attached"
                                                } else {
                                                    "No custom QR uploaded (auto QR from UPI ID active)"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MutedSilver
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        qrPickerLauncher.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                        )
                                                    },
                                                    border = BorderStroke(1.dp, ChampagneGold),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGold),
                                                    modifier = Modifier.testTag("admin_upload_upi_qr_button")
                                                ) {
                                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(if (upiQrUrlText.isBlank()) "Upload UPI QR" else "Replace QR")
                                                }
                                                if (upiQrUrlText.isNotBlank()) {
                                                    IconButton(
                                                        onClick = { upiQrUrlText = "" },
                                                        modifier = Modifier.testTag("admin_remove_upi_qr_button")
                                                    ) {
                                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove QR image", tint = CrimsonAlert)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (settingsError != null) {
                                Text(text = settingsError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
                            }
                            Button(
                                onClick = {
                                    val parsedPct = advancePctText.toIntOrNull()
                                    when {
                                        parsedPct == null || parsedPct !in 0..100 -> {
                                            settingsError = "Advance percentage must be between 0 and 100."
                                        }
                                        upiIdText.trim().length < 5 || !upiIdText.contains("@") -> {
                                            settingsError = "Enter a valid Studio UPI ID (e.g. studiopixy@okaxis)."
                                        }
                                        else -> onSaveAdvanceSettings(
                                            parsedPct,
                                            upiIdText.trim(),
                                            upiPayeeText.trim(),
                                            upiQrUrlText
                                        )
                                    }
                                },
                                enabled = !isActionLoading,
                                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_save_payment_settings_button")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Advance & UPI Settings", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 3. Search & 6-Status Filter Chips
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Search Order ID, mobile, receipt, or UTR...") },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = "Search payments", tint = ChampagneGold)
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear", tint = MutedSilver)
                                    }
                                }
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ChampagneGold,
                                unfocusedBorderColor = SubtleDivider,
                                focusedTextColor = IvoryCream,
                                unfocusedTextColor = IvoryCream
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_payments_search_input")
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("admin_payment_filters_row")
                        ) {
                            item {
                                FilterChip(
                                    selected = statusFilter == null,
                                    onClick = { onStatusFilterChange(null) },
                                    label = { Text("All (${allPayments.size})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChampagneGold,
                                        selectedLabelColor = ObsidianBlack,
                                        containerColor = SlateVelvet,
                                        labelColor = IvoryCream
                                    ),
                                    modifier = Modifier.testTag("admin_payment_filter_ALL")
                                )
                            }
                            items(PaymentStatus.entries) { st ->
                                val count = allPayments.count { it.statusEnum == st }
                                FilterChip(
                                    selected = statusFilter == st,
                                    onClick = { onStatusFilterChange(if (statusFilter == st) null else st) },
                                    label = { Text("${st.displayName} ($count)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChampagneGold,
                                        selectedLabelColor = ObsidianBlack,
                                        containerColor = SlateVelvet,
                                        labelColor = IvoryCream
                                    ),
                                    modifier = Modifier.testTag("admin_payment_filter_${st.name}")
                                )
                            }
                        }
                    }
                }

                // 4. Customer Payments List
                if (filteredPayments.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
                            border = BorderStroke(1.dp, SubtleDivider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Filled.Payments, contentDescription = null, tint = ChampagneGold.copy(alpha = 0.6f), modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (allPayments.isEmpty()) "No payment records yet" else "No matching payments",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = IvoryCream
                                )
                            }
                        }
                    }
                } else {
                    items(filteredPayments, key = { it.id }) { payment ->
                        val linkedOrder = allOrders.firstOrNull { it.id == payment.orderId }
                        AdminPaymentItemCard(
                            payment = payment,
                            linkedOrder = linkedOrder,
                            isActionLoading = isActionLoading,
                            onUpdateStatus = { newStatus, notes ->
                                onUpdatePaymentStatus(payment.id, newStatus, notes)
                            },
                            onOpenReceipt = {
                                if (linkedOrder != null) {
                                    receiptPreview = linkedOrder to payment
                                } else {
                                    IntentHelpers.copyToClipboard(context, "Receipt Number", payment.receiptNumber)
                                }
                            },
                            onPreviewScreenshot = { url -> zoomedScreenshotUrl = url },
                            onWhatsAppCustomer = {
                                val balanceMsg = linkedOrder?.let {
                                    "Order Total: ${IntentHelpers.formatInr(it.totalAmountInr)}, Paid: ${IntentHelpers.formatInr(it.paidAmountInr)}, Remaining Balance: ${IntentHelpers.formatInr(it.remainingBalanceInr)}."
                                }.orEmpty()
                                IntentHelpers.openWhatsApp(
                                    context,
                                    payment.customerPhone,
                                    "Hello ${payment.customerName}, Studio Pixy payment update for Order #${payment.orderId} (${payment.receiptNumber}): ${IntentHelpers.formatInr(payment.amountInr)} is ${payment.statusEnum.displayName}. $balanceMsg"
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    receiptPreview?.let { (order, payment) ->
        PaymentReceiptDialog(
            businessConfig = businessConfig,
            order = order,
            payment = payment,
            onDismiss = { receiptPreview = null }
        )
    }

    zoomedScreenshotUrl?.let { imgUrl ->
        AlertDialog(
            onDismissRequest = { zoomedScreenshotUrl = null },
            containerColor = AtelierCharcoal,
            titleContentColor = WarmGold,
            title = { Text("Customer Payment Screenshot") },
            text = {
                StudioServiceImage(
                    imageKey = imgUrl,
                    contentDescription = "Customer payment screenshot preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            },
            confirmButton = {
                TextButton(onClick = { zoomedScreenshotUrl = null }) {
                    Text("Close", color = WarmGold)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminPaymentItemCard(
    payment: StudioPayment,
    linkedOrder: StudioOrder?,
    isActionLoading: Boolean,
    onUpdateStatus: (PaymentStatus, String) -> Unit,
    onOpenReceipt: () -> Unit,
    onPreviewScreenshot: (String) -> Unit,
    onWhatsAppCustomer: () -> Unit
) {
    var noteText by remember(payment.id, payment.adminNotes) { mutableStateOf(payment.adminNotes) }
    val statusColor = payment.statusEnum.badgeColor()
    val recommendedVerifiedStatus = when {
        payment.stageEnum == PaymentStage.FULL -> PaymentStatus.FULLY_PAID
        linkedOrder != null && (linkedOrder.paidAmountInr + payment.amountInr) >= linkedOrder.totalAmountInr ->
            PaymentStatus.FULLY_PAID
        linkedOrder != null && linkedOrder.paidAmountInr > 0L -> PaymentStatus.PARTIALLY_PAID
        else -> PaymentStatus.ADVANCE_PAID
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
        border = BorderStroke(1.dp, CardBorderGold),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_payment_card_${payment.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${payment.customerName} • ${payment.customerPhone}",
                        style = MaterialTheme.typography.titleSmall,
                        color = IvoryCream
                    )
                    Text(
                        text = "Order #${payment.orderId} • ${payment.receiptNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmGold,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${payment.stageEnum.displayName} • ${payment.methodEnum.displayName} • ${IntentHelpers.formatOrderTimestamp(payment.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSilver
                    )
                }
                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, statusColor)
                ) {
                    Text(
                        text = payment.statusEnum.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Amount: ${IntentHelpers.formatInr(payment.amountInr)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmGold,
                    fontWeight = FontWeight.Bold
                )
                if (linkedOrder != null) {
                    Text(
                        text = "Order Paid: ${IntentHelpers.formatInr(linkedOrder.paidAmountInr)} / Balance: ${IntentHelpers.formatInr(linkedOrder.remainingBalanceInr)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSilver
                    )
                }
            }

            if (payment.upiReference.isNotBlank()) {
                Text(
                    text = "Manual UPI (${payment.upiApp.ifBlank { "UPI" }}) UTR: ${payment.upiReference}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChampagneGold
                )
            }
            if (payment.screenshotUrl.isNotBlank()) {
                Surface(
                    color = SlateVelvet,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CardBorderGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPreviewScreenshot(payment.screenshotUrl) }
                        .testTag("admin_payment_screenshot_${payment.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudioServiceImage(
                            imageKey = payment.screenshotUrl,
                            contentDescription = "Customer payment proof",
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Payment Screenshot Uploaded",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldCompleted,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Tap to enlarge & verify transaction",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSilver
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Verification / Admin Note") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ChampagneGold,
                    unfocusedBorderColor = SubtleDivider,
                    focusedTextColor = IvoryCream,
                    unfocusedTextColor = IvoryCream,
                    focusedLabelColor = WarmGold,
                    unfocusedLabelColor = MutedSilver
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Quick Verify button for Pending Manual UPI & Cash payments
            if (payment.statusEnum == PaymentStatus.PENDING &&
                (payment.methodEnum == PaymentMethod.UPI_QR || payment.methodEnum == PaymentMethod.CASH)
            ) {
                Button(
                    onClick = {
                        val defaultNote = noteText.ifBlank {
                            if (payment.methodEnum == PaymentMethod.CASH) "Cash received at studio" else "UPI UTR verified"
                        }
                        onUpdateStatus(recommendedVerifiedStatus, defaultNote)
                    },
                    enabled = !isActionLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldCompleted, contentColor = ObsidianBlack),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_verify_payment_${payment.id}")
                ) {
                    Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Verify & Mark ${recommendedVerifiedStatus.displayName}",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = "Update Payment Status",
                style = MaterialTheme.typography.labelMedium,
                color = ChampagneGold
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PaymentStatus.entries.forEach { targetStatus ->
                    val isCurrent = payment.statusEnum == targetStatus
                    val targetColor = targetStatus.badgeColor()
                    OutlinedButton(
                        onClick = { onUpdateStatus(targetStatus, noteText) },
                        enabled = !isActionLoading,
                        border = BorderStroke(1.dp, if (isCurrent) targetColor else SubtleDivider),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isCurrent) targetColor.copy(alpha = 0.2f) else ObsidianBlack,
                            contentColor = if (isCurrent) targetColor else MutedSilver
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_payment_${payment.id}_status_${targetStatus.name}")
                    ) {
                        Text(
                            text = targetStatus.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenReceipt,
                    border = BorderStroke(1.dp, ChampagneGold),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGold),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Receipt")
                }
                Button(
                    onClick = onWhatsAppCustomer,
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = ObsidianBlack),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("WhatsApp", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
