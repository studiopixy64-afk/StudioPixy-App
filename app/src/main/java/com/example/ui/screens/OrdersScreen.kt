package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCart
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BusinessConfig
import com.example.data.model.CartItem
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStage
import com.example.data.model.StudioOrder
import com.example.data.model.StudioPayment
import com.example.ui.components.PaymentBookingPlanSelector
import com.example.ui.components.StudioServiceImage
import com.example.ui.components.badgeColor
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

@Composable
fun OrdersScreen(
    cartItems: List<CartItem>,
    myOrdersState: UiState<List<StudioOrder>>,
    myPaymentsState: UiState<List<StudioPayment>> = UiState.Success(emptyList()),
    activeCheckoutOrderId: String? = null,
    businessConfig: BusinessConfig,
    defaultCustomerName: String,
    hindiMode: Boolean,
    isSubmitting: Boolean,
    onUpdateCartQty: (serviceId: String, newQty: Int) -> Unit,
    onRemoveCartItem: (serviceId: String) -> Unit,
    onBrowseServices: () -> Unit,
    onOpenOrderPayment: (orderId: String) -> Unit = {},
    onCloseOrderPayment: () -> Unit = {},
    onSubmitUpiReference: (
        order: StudioOrder,
        existingPending: StudioPayment?,
        stage: PaymentStage,
        amountInr: Long,
        upiApp: String,
        upiReference: String,
        screenshotUrl: String
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onRequestCash: (
        order: StudioOrder,
        existingPending: StudioPayment?,
        stage: PaymentStage,
        amountInr: Long
    ) -> Unit = { _, _, _, _ -> },
    onPlaceCartOrder: (
        name: String,
        phone: String,
        deliveryDetails: String,
        requirements: String,
        paymentMethod: PaymentMethod,
        payFullAmount: Boolean,
        launchWhatsApp: Boolean,
        openPaymentAfterOrder: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val allOrders = (myOrdersState as? UiState.Success)?.data ?: emptyList()
    val allPayments = (myPaymentsState as? UiState.Success)?.data ?: emptyList()
    val selectedPaymentOrder = activeCheckoutOrderId?.let { targetId ->
        allOrders.firstOrNull { it.id == targetId }
    }

    if (selectedPaymentOrder != null) {
        CustomerPaymentScreen(
            order = selectedPaymentOrder,
            paymentsForOrder = allPayments.filter { it.orderId == selectedPaymentOrder.id },
            businessConfig = businessConfig,
            hindiMode = hindiMode,
            isActionLoading = isSubmitting,
            onBack = onCloseOrderPayment,
            onSubmitUpiReference = { existingPending, stage, amountInr, upiApp, utr, screenshotUrl ->
                onSubmitUpiReference(
                    selectedPaymentOrder,
                    existingPending,
                    stage,
                    amountInr,
                    upiApp,
                    utr,
                    screenshotUrl
                )
            },
            onRequestCash = { existingPending, stage, amountInr ->
                onRequestCash(selectedPaymentOrder, existingPending, stage, amountInr)
            },
            onSendWhatsAppOrder = { order ->
                val msg = IntentHelpers.buildExistingOrderMessage(businessConfig.businessName, order)
                IntentHelpers.openWhatsApp(context, businessConfig.whatsappNumber, msg)
            }
        )
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = if (hindiMode) "कार्ट, ऑर्डर व भुगतान • Orders & Payments" else "Cart, Orders & Payments",
                style = MaterialTheme.typography.headlineMedium,
                color = WarmGold
            )
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = AtelierCharcoal,
            contentColor = WarmGold,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = ChampagneGold
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Cart (${cartItems.sumOf { it.quantity }})") },
                modifier = Modifier.testTag("tab_cart")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Orders (${allOrders.size})") },
                modifier = Modifier.testTag("tab_my_orders")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Payments (${allPayments.size})") },
                modifier = Modifier.testTag("tab_my_payments")
            )
        }

        when (selectedTab) {
            0 -> CartCheckoutTab(
                cartItems = cartItems,
                businessConfig = businessConfig,
                defaultCustomerName = defaultCustomerName,
                hindiMode = hindiMode,
                isSubmitting = isSubmitting,
                onUpdateCartQty = onUpdateCartQty,
                onRemoveCartItem = onRemoveCartItem,
                onBrowseServices = onBrowseServices,
                onPlaceOrder = { name, phone, delivery, req, method, payFull, launchWa, openPay ->
                    onPlaceCartOrder(name, phone, delivery, req, method, payFull, launchWa, openPay)
                    selectedTab = 1
                }
            )
            1 -> MyOrdersHistoryTab(
                myOrdersState = myOrdersState,
                onPayOrReceipt = onOpenOrderPayment,
                onResendWhatsApp = { order ->
                    val msg = IntentHelpers.buildExistingOrderMessage(businessConfig.businessName, order)
                    IntentHelpers.openWhatsApp(context, businessConfig.whatsappNumber, msg)
                }
            )
            2 -> MyPaymentsHistoryTab(
                myPaymentsState = myPaymentsState,
                orders = allOrders,
                businessConfig = businessConfig,
                onOpenOrderPayment = onOpenOrderPayment
            )
        }
    }
}

@Composable
private fun CartCheckoutTab(
    cartItems: List<CartItem>,
    businessConfig: BusinessConfig,
    defaultCustomerName: String,
    hindiMode: Boolean,
    isSubmitting: Boolean,
    onUpdateCartQty: (String, Int) -> Unit,
    onRemoveCartItem: (String) -> Unit,
    onBrowseServices: () -> Unit,
    onPlaceOrder: (
        name: String,
        phone: String,
        deliveryDetails: String,
        requirements: String,
        paymentMethod: PaymentMethod,
        payFullAmount: Boolean,
        launchWhatsApp: Boolean,
        openPaymentAfterOrder: Boolean
    ) -> Unit
) {
    if (cartItems.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.ShoppingCart,
                    contentDescription = null,
                    tint = ChampagneGold.copy(alpha = 0.6f),
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (hindiMode) "आपका कार्ट खाली है" else "Your Studio Cart is Empty",
                    style = MaterialTheme.typography.titleLarge,
                    color = IvoryCream
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Add photo frames, passport packages, or printing services to order via WhatsApp or Pay Online.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSilver
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onBrowseServices,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChampagneGold,
                        contentColor = ObsidianBlack
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("empty_cart_browse_button")
                ) {
                    Text("Browse Services", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    var customerName by remember { mutableStateOf(defaultCustomerName) }
    var customerPhone by remember { mutableStateOf("") }
    var isHomeDelivery by remember { mutableStateOf(false) }
    var deliveryDetails by remember { mutableStateOf("") }
    var requirements by remember { mutableStateOf("") }
    var payFullAmount by remember { mutableStateOf(false) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.UPI_QR) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val totalEstimate = cartItems.sumOf { it.lineTotalInr }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(cartItems, key = { it.service.id.ifBlank { it.service.name } }) { item ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
                border = BorderStroke(1.dp, CardBorderGold),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioServiceImage(
                        imageKey = item.service.imageKey,
                        contentDescription = item.service.name,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.service.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = IvoryCream,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${IntentHelpers.formatInr(item.service.priceInr)} × ${item.quantity} = ${IntentHelpers.formatInr(item.lineTotalInr)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmGold,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = SlateVelvet,
                                border = BorderStroke(1.dp, CardBorderGold)
                            ) {
                                IconButton(
                                    onClick = { onUpdateCartQty(item.service.id, item.quantity - 1) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Filled.Remove, contentDescription = "Decrease", tint = WarmGold, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(
                                text = item.quantity.toString(),
                                style = MaterialTheme.typography.titleSmall,
                                color = IvoryCream,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            Surface(
                                shape = CircleShape,
                                color = ChampagneGold
                            ) {
                                IconButton(
                                    onClick = { onUpdateCartQty(item.service.id, item.quantity + 1) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Increase", tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = { onRemoveCartItem(item.service.id) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Remove item",
                            tint = CrimsonAlert
                        )
                    }
                }
            }
        }

        // Checkout Form Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (hindiMode) "अनुमानित कुल राशि" else "Estimated Total",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryCream
                        )
                        Text(
                            text = IntentHelpers.formatInr(totalEstimate),
                            style = MaterialTheme.typography.headlineMedium,
                            color = WarmGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    PaymentBookingPlanSelector(
                        totalAmountInr = totalEstimate,
                        advancePercentage = businessConfig.advancePercentageInt,
                        payFullAmount = payFullAmount,
                        selectedMethod = paymentMethod,
                        hindiMode = hindiMode,
                        onPayFullChange = { payFullAmount = it },
                        onMethodChange = { paymentMethod = it }
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = SubtleDivider)
                    Spacer(modifier = Modifier.height(14.dp))

                    val tfColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ChampagneGold,
                        unfocusedBorderColor = SubtleDivider,
                        focusedLabelColor = WarmGold,
                        unfocusedLabelColor = MutedSilver,
                        focusedTextColor = IvoryCream,
                        unfocusedTextColor = IvoryCream
                    )

                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it; validationError = null },
                        label = { Text("Customer Name *") },
                        singleLine = true,
                        colors = tfColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cart_customer_name_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it; validationError = null },
                        label = { Text("Phone / WhatsApp Number *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        colors = tfColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cart_customer_phone_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (hindiMode) "डिलीवरी विकल्प / Delivery Mode" else "Delivery / Pickup Mode",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChampagneGold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isHomeDelivery,
                            onClick = { isHomeDelivery = false; validationError = null },
                            label = { Text("Studio Pickup") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChampagneGold,
                                selectedLabelColor = ObsidianBlack,
                                containerColor = SlateVelvet,
                                labelColor = IvoryCream
                            )
                        )
                        FilterChip(
                            selected = isHomeDelivery,
                            onClick = { isHomeDelivery = true; validationError = null },
                            label = { Text("Home Delivery") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChampagneGold,
                                selectedLabelColor = ObsidianBlack,
                                containerColor = SlateVelvet,
                                labelColor = IvoryCream
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = deliveryDetails,
                        onValueChange = { deliveryDetails = it; validationError = null },
                        label = {
                            Text(
                                if (isHomeDelivery) "Delivery Address *"
                                else "Pickup Time or Delivery Details"
                            )
                        },
                        placeholder = {
                            Text(
                                if (isHomeDelivery) "House/Shop No., Street, Landmark"
                                else "Studio Pickup (or enter preferred pickup time)"
                            )
                        },
                        minLines = 1,
                        maxLines = 3,
                        colors = tfColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cart_delivery_details_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = requirements,
                        onValueChange = { requirements = it },
                        label = { Text("Custom Requirements (Frame color, urgent delivery, etc.)") },
                        minLines = 2,
                        maxLines = 4,
                        colors = tfColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cart_requirements_input")
                    )

                    if (validationError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonAlert
                        )
                    }

                    val validateAndSubmit: (Boolean, Boolean) -> Unit = { launchWa, openPay ->
                        val digits = customerPhone.filter { it.isDigit() }
                        val resolvedDelivery = if (isHomeDelivery) {
                            deliveryDetails.trim()
                        } else {
                            val note = deliveryDetails.trim()
                            if (note.isEmpty()) "Studio Pickup" else "Studio Pickup ($note)"
                        }
                        when {
                            customerName.trim().length < 2 -> validationError = "Please enter your name."
                            digits.length < 7 -> validationError = "Please enter a valid phone number."
                            isHomeDelivery && deliveryDetails.trim().length < 4 -> {
                                validationError = "Please enter your delivery address."
                            }
                            else -> onPlaceOrder(
                                customerName.trim(),
                                customerPhone.trim(),
                                resolvedDelivery,
                                requirements.trim(),
                                paymentMethod,
                                payFullAmount,
                                launchWa,
                                openPay
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { validateAndSubmit(false, true) },
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampagneGold,
                            contentColor = ObsidianBlack
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("place_cart_pay_order_button")
                    ) {
                        Icon(Icons.Filled.Payments, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isSubmitting) "Placing Order..." else "Place Order & Proceed to Payment",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { validateAndSubmit(true, false) },
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WhatsAppGreen,
                            contentColor = ObsidianBlack
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("place_cart_whatsapp_order_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isSubmitting) "Placing Order..." else "Place Order & Send on WhatsApp",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MyOrdersHistoryTab(
    myOrdersState: UiState<List<StudioOrder>>,
    onPayOrReceipt: (String) -> Unit,
    onResendWhatsApp: (StudioOrder) -> Unit
) {
    when (myOrdersState) {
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
                Text(text = myOrdersState.message, color = CrimsonAlert)
            }
        }
        is UiState.Success -> {
            if (myOrdersState.data.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = ChampagneGold.copy(alpha = 0.6f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No orders placed yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryCream
                        )
                        Text(
                            text = "Your confirmed & pending studio orders will appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSilver
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(myOrdersState.data, key = { it.id }) { order ->
                        val statusColor = order.statusEnum.badgeColor()
                        val payStatusColor = order.paymentStatusEnum.badgeColor()
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
                            border = BorderStroke(1.dp, CardBorderGold),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Order #${order.id}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = WarmGold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = IntentHelpers.formatOrderTimestamp(order.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSilver
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        color = statusColor.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, statusColor)
                                    ) {
                                        Text(
                                            text = order.statusEnum.displayName.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusColor,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                order.items.forEach { line ->
                                    Text(
                                        text = "• ${line.serviceName} × ${line.quantity} (${IntentHelpers.formatInr(line.lineTotalInr)})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = IvoryCream
                                    )
                                }
                                if (order.deliveryDetails.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Delivery: ${order.deliveryDetails}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSilver
                                    )
                                }
                                if (order.requirements.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Note: ${order.requirements}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSilver
                                    )
                                }
                                if (order.adminNotes.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Studio Update: ${order.adminNotes}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChampagneGold
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    color = SlateVelvet,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, payStatusColor.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "Payment: ${order.paymentStatusEnum.displayName}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = payStatusColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Paid: ${IntentHelpers.formatInr(order.paidAmountInr)} • Balance: ${IntentHelpers.formatInr(order.remainingBalanceInr)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MutedSilver
                                            )
                                        }
                                        Text(
                                            text = IntentHelpers.formatInr(order.totalAmountInr),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = WarmGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (order.statusEnum != OrderStatus.CANCELLED) {
                                        Button(
                                            onClick = { onPayOrReceipt(order.id) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = ChampagneGold,
                                                contentColor = ObsidianBlack
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("order_pay_button_${order.id}")
                                        ) {
                                            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (order.remainingBalanceInr > 0L) "Pay / Receipt" else "Receipt",
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onResendWhatsApp(order) },
                                        border = BorderStroke(1.dp, WhatsAppGreen),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = WhatsAppGreen),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("WhatsApp", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MyPaymentsHistoryTab(
    myPaymentsState: UiState<List<StudioPayment>>,
    orders: List<StudioOrder>,
    businessConfig: BusinessConfig,
    onOpenOrderPayment: (String) -> Unit
) {
    var receiptToShow by remember { mutableStateOf<Pair<StudioOrder, StudioPayment>?>(null) }

    when (myPaymentsState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ChampagneGold)
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text = myPaymentsState.message, color = CrimsonAlert)
            }
        }
        is UiState.Success -> {
            val payments = myPaymentsState.data
            if (payments.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Payments,
                            contentDescription = null,
                            tint = ChampagneGold.copy(alpha = 0.6f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No payments yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryCream
                        )
                        Text(
                            text = "Advance & balance payments and digital receipts will appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSilver
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(payments, key = { it.id }) { payment ->
                        val linkedOrder = orders.firstOrNull { it.id == payment.orderId }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PaymentHistoryReceiptCard(
                                payment = payment,
                                onViewReceipt = {
                                    if (linkedOrder != null) {
                                        receiptToShow = linkedOrder to payment
                                    } else {
                                        onOpenOrderPayment(payment.orderId)
                                    }
                                }
                            )
                            if (linkedOrder != null && linkedOrder.remainingBalanceInr > 0L) {
                                OutlinedButton(
                                    onClick = { onOpenOrderPayment(payment.orderId) },
                                    border = BorderStroke(1.dp, EmeraldCompleted),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldCompleted),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Pay Remaining ${IntentHelpers.formatInr(linkedOrder.remainingBalanceInr)} for #${linkedOrder.id}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    receiptToShow?.let { (order, payment) ->
        PaymentReceiptDialog(
            businessConfig = businessConfig,
            order = order,
            payment = payment,
            onDismiss = { receiptToShow = null }
        )
    }
}
