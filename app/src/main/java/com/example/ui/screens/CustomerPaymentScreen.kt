package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BusinessConfig
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentCalculator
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
import com.example.util.IntentHelpers
import com.example.util.QrCodeGenerator

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomerPaymentScreen(
    order: StudioOrder,
    paymentsForOrder: List<StudioPayment>,
    businessConfig: BusinessConfig,
    hindiMode: Boolean,
    isActionLoading: Boolean,
    onBack: () -> Unit,
    onSubmitUpiReference: (
        existingPending: StudioPayment?,
        stage: PaymentStage,
        amountInr: Long,
        upiApp: String,
        upiReference: String,
        screenshotUrl: String
    ) -> Unit,
    onRequestCash: (
        existingPending: StudioPayment?,
        stage: PaymentStage,
        amountInr: Long
    ) -> Unit,
    onSendWhatsAppOrder: (StudioOrder) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val remaining = order.remainingBalanceInr
    val advAmount = order.effectiveAdvanceAmountInr
    val defaultPayFull = order.paidAmountInr >= advAmount || order.advancePercentage >= 100L

    var payFullOrBalance by remember(order.id, order.paidAmountInr) {
        mutableStateOf(defaultPayFull)
    }
    var selectedMethod by remember(order.id, order.paymentMethod) {
        mutableStateOf(order.paymentMethodEnum)
    }
    var selectedUpiApp by remember { mutableStateOf("Google Pay") }
    var upiUtrInput by remember(order.id) { mutableStateOf("") }
    var screenshotDataUrl by remember(order.id) { mutableStateOf("") }
    var screenshotError by remember { mutableStateOf<String?>(null) }
    var utrError by remember { mutableStateOf<String?>(null) }
    var receiptToShow by remember { mutableStateOf<StudioPayment?>(null) }

    val screenshotPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                val compressed = IntentHelpers.uriToCompressedDataUrl(context, uri)
                if (compressed != null) {
                    screenshotDataUrl = compressed
                    screenshotError = null
                } else {
                    screenshotError = "Could not compress screenshot; please select a smaller image."
                }
            }
        }
    )

    val breakdown = PaymentCalculator.computeBreakdown(
        totalAmountInr = order.totalAmountInr,
        advancePercentage = order.advancePercentage.toInt(),
        paidAmountInr = order.paidAmountInr,
        payFullAmount = payFullOrBalance
    )
    val dueNow = breakdown.dueNowInr
    val activePending = paymentsForOrder.firstOrNull { it.statusEnum == PaymentStatus.PENDING }

    val upiUri = remember(businessConfig.upiId, businessConfig.upiPayeeName, dueNow, order.id, activePending?.receiptNumber) {
        PaymentCalculator.buildUpiPaymentUri(
            upiId = businessConfig.upiId,
            payeeName = businessConfig.upiPayeeName,
            amountInr = dueNow.coerceAtLeast(1L),
            transactionRef = activePending?.receiptNumber ?: "PIXY${order.id.takeLast(8).uppercase()}",
            note = "Studio Pixy Order #${order.id}"
        )
    }
    val qrBitmap = remember(upiUri) {
        QrCodeGenerator.generateQrBitmap(upiUri, 480)
    }
    val payStatusColor = order.paymentStatusEnum.badgeColor()

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (hindiMode) "भुगतान व रसीद • Payment" else "Order Payment & Receipt",
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmGold
                        )
                        Text(
                            text = "Order #${order.id}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to orders",
                            tint = IvoryCream
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AtelierCharcoal)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Order Payment Breakdown Summary Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PAYMENT SUMMARY",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                            Surface(
                                color = payStatusColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, payStatusColor),
                                modifier = Modifier.testTag("customer_payment_status_badge")
                            ) {
                                Text(
                                    text = order.paymentStatusEnum.displayName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = payStatusColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        SummaryAmountRow(
                            label = "Total Order Amount",
                            amountText = IntentHelpers.formatInr(order.totalAmountInr),
                            valueColor = IvoryCream,
                            tag = "payment_total_amount"
                        )
                        SummaryAmountRow(
                            label = "Advance Booking (${order.advancePercentage}%)",
                            amountText = IntentHelpers.formatInr(advAmount),
                            valueColor = ChampagneGold,
                            tag = "payment_advance_amount"
                        )
                        SummaryAmountRow(
                            label = "Paid & Verified",
                            amountText = IntentHelpers.formatInr(order.paidAmountInr),
                            valueColor = EmeraldCompleted,
                            tag = "payment_paid_amount"
                        )
                        HorizontalDivider(color = SubtleDivider)
                        SummaryAmountRow(
                            label = "Remaining Balance",
                            amountText = IntentHelpers.formatInr(remaining),
                            valueColor = if (remaining > 0L) WarmGold else EmeraldCompleted,
                            bold = true,
                            tag = "payment_remaining_balance"
                        )
                        Text(
                            text = "Preferred Method: ${order.paymentMethodEnum.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSilver
                        )
                    }
                }
            }

            // 2. Payment Checkout Options (if balance remains)
            if (remaining > 0L && order.statusEnum != OrderStatus.CANCELLED) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
                        border = BorderStroke(1.dp, CardBorderGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Choose Amount to Pay Now",
                                style = MaterialTheme.typography.titleMedium,
                                color = WarmGold,
                                fontWeight = FontWeight.SemiBold
                            )

                            if (order.paidAmountInr == 0L && order.advancePercentage in 1L..99L) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = !payFullOrBalance,
                                        onClick = { payFullOrBalance = false },
                                        label = {
                                            Text("Advance ${order.advancePercentage}% (${IntentHelpers.formatInr(advAmount)})")
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ChampagneGold,
                                            selectedLabelColor = ObsidianBlack,
                                            containerColor = SlateVelvet,
                                            labelColor = IvoryCream
                                        ),
                                        modifier = Modifier.testTag("pay_plan_advance_chip")
                                    )
                                    FilterChip(
                                        selected = payFullOrBalance,
                                        onClick = { payFullOrBalance = true },
                                        label = {
                                            Text("Full 100% (${IntentHelpers.formatInr(remaining)})")
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ChampagneGold,
                                            selectedLabelColor = ObsidianBlack,
                                            containerColor = SlateVelvet,
                                            labelColor = IvoryCream
                                        ),
                                        modifier = Modifier.testTag("pay_plan_full_chip")
                                    )
                                }
                            } else {
                                Surface(
                                    color = SlateVelvet,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, CardBorderGold),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (order.paidAmountInr > 0L) "Remaining Balance Due" else "Full Payment Due",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = IvoryCream
                                        )
                                        Text(
                                            text = IntentHelpers.formatInr(dueNow),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = WarmGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            if (activePending != null) {
                                Surface(
                                    color = AmberPending.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, AmberPending.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "Active Pending Request • ${activePending.receiptNumber} (${IntentHelpers.formatInr(activePending.amountInr)})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AmberPending,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (activePending.upiReference.isNotBlank()) {
                                            Text(
                                                text = "Submitted UTR: ${activePending.upiReference} (Awaiting Admin Verification)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = IvoryCream
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "Select Payment Method",
                                style = MaterialTheme.typography.labelLarge,
                                color = ChampagneGold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PaymentMethod.entries.forEach { method ->
                                    FilterChip(
                                        selected = selectedMethod == method,
                                        onClick = { selectedMethod = method },
                                        label = { Text(method.displayName) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = when (method) {
                                                    PaymentMethod.UPI_QR -> Icons.Filled.QrCode2
                                                    PaymentMethod.CASH -> Icons.Filled.Payments
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ChampagneGold,
                                            selectedLabelColor = ObsidianBlack,
                                            selectedLeadingIconColor = ObsidianBlack,
                                            containerColor = SlateVelvet,
                                            labelColor = IvoryCream
                                        ),
                                        modifier = Modifier.testTag("payment_method_chip_${method.name}")
                                    )
                                }
                            }

                            HorizontalDivider(color = SubtleDivider)

                            when (selectedMethod) {
                                PaymentMethod.UPI_QR -> {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Scan & Pay ${IntentHelpers.formatInr(dueNow)} via Google Pay, PhonePe, or Paytm",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = IvoryCream
                                        )

                                        if (businessConfig.upiQrImageUrl.isNotBlank()) {
                                            Surface(
                                                color = Color.White,
                                                shape = RoundedCornerShape(16.dp),
                                                border = BorderStroke(2.dp, ChampagneGold)
                                            ) {
                                                StudioServiceImage(
                                                    imageKey = businessConfig.upiQrImageUrl,
                                                    contentDescription = "Studio Pixy UPI QR Code",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier
                                                        .size(210.dp)
                                                        .padding(10.dp)
                                                        .testTag("upi_qr_image")
                                                )
                                            }
                                        } else if (qrBitmap != null) {
                                            Surface(
                                                color = Color.White,
                                                shape = RoundedCornerShape(16.dp),
                                                border = BorderStroke(2.dp, ChampagneGold)
                                            ) {
                                                Image(
                                                    bitmap = qrBitmap.asImageBitmap(),
                                                    contentDescription = "Studio Pixy UPI QR Code",
                                                    modifier = Modifier
                                                        .size(200.dp)
                                                        .padding(10.dp)
                                                        .testTag("upi_qr_image")
                                                )
                                            }
                                        }

                                        Surface(
                                            color = SlateVelvet,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("UPI ID", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                                                    Text(
                                                        text = businessConfig.upiId,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = WarmGold,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                TextButton(
                                                    onClick = {
                                                        IntentHelpers.copyToClipboard(context, "UPI ID", businessConfig.upiId)
                                                    }
                                                ) {
                                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = ChampagneGold)
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Copy", color = WarmGold)
                                                }
                                            }
                                        }

                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            val apps = listOf(
                                                Triple("Google Pay", "com.google.android.apps.nbu.paisa.user", "upi_app_gpay"),
                                                Triple("PhonePe", "com.phonepe.app", "upi_app_phonepe"),
                                                Triple("Paytm", "net.one97.paytm", "upi_app_paytm"),
                                                Triple("Other UPI", null, "upi_app_other")
                                            )
                                            apps.forEach { (label, pkg, tag) ->
                                                OutlinedButton(
                                                    onClick = {
                                                        selectedUpiApp = label
                                                        // Security invariant: launching UPI app NEVER marks payment paid
                                                        IntentHelpers.openUpiApp(context, upiUri, pkg, label)
                                                    },
                                                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.7f)),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGold),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag(tag)
                                                ) {
                                                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }

                                        Surface(
                                            color = AmberPending.copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Opening a UPI app never auto-marks payment as paid. Upload your payment screenshot and enter your UPI Transaction ID / UTR below for Studio Admin verification.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AmberPending,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                screenshotPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            border = BorderStroke(1.dp, ChampagneGold),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGold),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("upload_payment_screenshot_button")
                                        ) {
                                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (screenshotDataUrl.isBlank()) "Upload Payment Screenshot" else "Replace Payment Screenshot",
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }

                                        if (screenshotDataUrl.isNotBlank()) {
                                            Surface(
                                                color = SlateVelvet,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, EmeraldCompleted.copy(alpha = 0.5f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    StudioServiceImage(
                                                        imageKey = screenshotDataUrl,
                                                        contentDescription = "Selected payment screenshot",
                                                        modifier = Modifier
                                                            .size(56.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .testTag("payment_screenshot_preview")
                                                    )
                                                    Text(
                                                        text = "Payment screenshot attached",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = EmeraldCompleted,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    IconButton(onClick = { screenshotDataUrl = "" }) {
                                                        Icon(
                                                            imageVector = Icons.Filled.DeleteOutline,
                                                            contentDescription = "Remove screenshot",
                                                            tint = CrimsonAlert
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (screenshotError != null) {
                                            Text(
                                                text = screenshotError.orEmpty(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = CrimsonAlert
                                            )
                                        }

                                        OutlinedTextField(
                                            value = upiUtrInput,
                                            onValueChange = { upiUtrInput = it; utrError = null },
                                            label = { Text("UPI Transaction ID / UTR *") },
                                            placeholder = { Text("e.g. 412345678901") },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = ChampagneGold,
                                                unfocusedBorderColor = SubtleDivider,
                                                focusedLabelColor = WarmGold,
                                                unfocusedLabelColor = MutedSilver,
                                                focusedTextColor = IvoryCream,
                                                unfocusedTextColor = IvoryCream
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("upi_utr_input")
                                        )
                                        if (utrError != null) {
                                            Text(
                                                text = utrError.orEmpty(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = CrimsonAlert
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                if (upiUtrInput.trim().length < 6) {
                                                    utrError = "Please enter at least 6 characters from your UPI UTR / Ref ID."
                                                } else {
                                                    onSubmitUpiReference(
                                                        activePending,
                                                        breakdown.nextStage,
                                                        dueNow,
                                                        selectedUpiApp,
                                                        upiUtrInput.trim(),
                                                        screenshotDataUrl
                                                    )
                                                    upiUtrInput = ""
                                                    screenshotDataUrl = ""
                                                }
                                            },
                                            enabled = !isActionLoading,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = ChampagneGold,
                                                contentColor = ObsidianBlack
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("submit_upi_utr_button")
                                        ) {
                                            Text(
                                                text = if (isActionLoading) "Submitting..." else "Submit UPI Transaction ID & Proof",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                PaymentMethod.CASH -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = "Pay ${IntentHelpers.formatInr(dueNow)} in cash at Studio Pixy counter or on delivery. Payment status stays Pending until collected and verified by Studio Admin.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedSilver
                                        )
                                        Button(
                                            onClick = {
                                                onRequestCash(activePending, breakdown.nextStage, dueNow)
                                            },
                                            enabled = !isActionLoading,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = ChampagneGold,
                                                contentColor = ObsidianBlack
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("confirm_cash_payment_button")
                                        ) {
                                            Icon(Icons.Filled.Payments, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Confirm Cash Payment Plan (${IntentHelpers.formatInr(dueNow)})",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (remaining == 0L) {
                item {
                    Surface(
                        color = EmeraldCompleted.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, EmeraldCompleted),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldCompleted)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Order is fully paid! View or share any receipt below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldCompleted,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // 3. WhatsApp Order & Receipt Quick Support
            item {
                OutlinedButton(
                    onClick = { onSendWhatsAppOrder(order) },
                    border = BorderStroke(1.dp, WhatsAppGreen),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WhatsAppGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send Order & Payment Details on WhatsApp", fontWeight = FontWeight.SemiBold)
                }
            }

            // 4. Payment History & Receipts
            item {
                Text(
                    text = "Payment History & Receipts (${paymentsForOrder.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmGold,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (paymentsForOrder.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
                        border = BorderStroke(1.dp, SubtleDivider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No payment transactions recorded yet for this order.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSilver,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(paymentsForOrder, key = { it.id }) { payment ->
                    PaymentHistoryReceiptCard(
                        payment = payment,
                        onViewReceipt = { receiptToShow = payment }
                    )
                }
            }
        }
    }

    receiptToShow?.let { payment ->
        PaymentReceiptDialog(
            businessConfig = businessConfig,
            order = order,
            payment = payment,
            onDismiss = { receiptToShow = null }
        )
    }
}

@Composable
private fun SummaryAmountRow(
    label: String,
    amountText: String,
    valueColor: Color,
    bold: Boolean = false,
    tag: String = ""
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (bold) IvoryCream else MutedSilver,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = amountText,
            style = if (bold) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
            color = valueColor,
            fontWeight = FontWeight.Bold,
            modifier = if (tag.isNotBlank()) Modifier.testTag(tag) else Modifier
        )
    }
}

@Composable
fun PaymentHistoryReceiptCard(
    payment: StudioPayment,
    onViewReceipt: () -> Unit
) {
    val statusColor = payment.statusEnum.badgeColor()
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
        border = BorderStroke(1.dp, CardBorderGold),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_history_card_${payment.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${payment.receiptNumber} • ${payment.stageEnum.displayName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = IvoryCream
                    )
                    Text(
                        text = "${payment.methodEnum.displayName} • ${IntentHelpers.formatOrderTimestamp(payment.createdAt)}",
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

            if (payment.upiReference.isNotBlank()) {
                Text(
                    text = "UPI Ref (${payment.upiApp.ifBlank { "UPI" }}): ${payment.upiReference}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChampagneGold
                )
            }
            if (payment.screenshotUrl.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioServiceImage(
                        imageKey = payment.screenshotUrl,
                        contentDescription = "Uploaded payment screenshot",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Text(
                        text = "Screenshot proof attached",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldCompleted
                    )
                }
            }
            if (payment.adminNotes.isNotBlank()) {
                Text(
                    text = "Studio Note: ${payment.adminNotes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSilver
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = IntentHelpers.formatInr(payment.amountInr),
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmGold,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = onViewReceipt,
                    border = BorderStroke(1.dp, ChampagneGold),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGold),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("view_receipt_${payment.id}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Receipt")
                }
            }
        }
    }
}

@Composable
fun PaymentReceiptDialog(
    businessConfig: BusinessConfig,
    order: StudioOrder,
    payment: StudioPayment,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val statusColor = payment.statusEnum.badgeColor()
    val receiptText = remember(businessConfig.businessName, order, payment) {
        IntentHelpers.buildPaymentReceiptShareText(businessConfig.businessName, order, payment)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtelierCharcoal,
        titleContentColor = WarmGold,
        textContentColor = IvoryCream,
        title = {
            Column {
                Text("${businessConfig.businessName} Receipt", color = WarmGold)
                Text(
                    text = payment.receiptNumber,
                    style = MaterialTheme.typography.labelMedium,
                    color = ChampagneGold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, statusColor)
                ) {
                    Text(
                        text = payment.statusEnum.displayName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text("Order ID: #${order.id}", style = MaterialTheme.typography.bodySmall, color = WarmGold)
                Text("Date: ${IntentHelpers.formatOrderTimestamp(payment.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MutedSilver)
                Text("Customer: ${payment.customerName} (${payment.customerPhone})", style = MaterialTheme.typography.bodySmall, color = IvoryCream)
                Text("Method: ${payment.methodEnum.displayName} • ${payment.stageEnum.displayName}", style = MaterialTheme.typography.bodySmall, color = IvoryCream)
                if (payment.upiReference.isNotBlank()) {
                    Text("UPI UTR: ${payment.upiReference}", style = MaterialTheme.typography.bodySmall, color = ChampagneGold)
                }
                if (payment.screenshotUrl.isNotBlank()) {
                    Text("Payment Screenshot Proof Attached", style = MaterialTheme.typography.labelSmall, color = EmeraldCompleted)
                }
                HorizontalDivider(color = SubtleDivider)
                order.items.forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${item.serviceName} × ${item.quantity}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(IntentHelpers.formatInr(item.lineTotalInr), style = MaterialTheme.typography.bodySmall, color = WarmGold)
                    }
                }
                HorizontalDivider(color = SubtleDivider)
                SummaryAmountRow("Receipt Amount", IntentHelpers.formatInr(payment.amountInr), WarmGold, bold = true)
                SummaryAmountRow("Order Total", IntentHelpers.formatInr(order.totalAmountInr), IvoryCream)
                SummaryAmountRow("Total Paid", IntentHelpers.formatInr(order.paidAmountInr), EmeraldCompleted)
                SummaryAmountRow("Remaining Balance", IntentHelpers.formatInr(order.remainingBalanceInr), AmberPending)

                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { IntentHelpers.copyToClipboard(context, "Payment Receipt", receiptText) },
                        border = BorderStroke(1.dp, ChampagneGold),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGold),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy")
                    }
                    Button(
                        onClick = { IntentHelpers.shareText(context, "Receipt ${payment.receiptNumber}", receiptText) },
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = WarmGold)
            }
        }
    )
}
