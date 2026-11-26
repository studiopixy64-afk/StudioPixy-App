package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Sync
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminOrderSummary
import com.example.data.model.AdminPaymentSummary
import com.example.data.model.BusinessConfig
import com.example.data.model.CustomerProfile
import com.example.data.model.OrderStatus
import com.example.data.model.StudioOrder
import com.example.data.model.StudioService
import com.example.ui.components.badgeColor
import com.example.ui.theme.AmberPending
import com.example.ui.theme.AtelierCharcoal
import com.example.ui.theme.BlueConfirmed
import com.example.ui.theme.CardBorderGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldCompleted
import com.example.ui.theme.IvoryCream
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SlateVelvet
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.TealProcessing
import com.example.ui.theme.VioletReady
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.viewmodel.UiState
import com.example.util.IntentHelpers

@Composable
fun AdminDashboardOverviewTab(
    businessConfig: BusinessConfig,
    orderSummary: AdminOrderSummary,
    paymentSummary: AdminPaymentSummary = AdminPaymentSummary(),
    servicesState: UiState<List<StudioService>>,
    adminOrdersState: UiState<List<StudioOrder>>,
    adminCustomersState: UiState<List<CustomerProfile>>,
    onOpenCustomerOrders: (OrderStatus?) -> Unit,
    onOpenPayments: () -> Unit = {},
    onOpenServices: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenBusinessInfo: () -> Unit
) {
    val activeServiceCount = (servicesState as? UiState.Success)?.data?.count { it.active } ?: 0
    val customerCount = (adminCustomersState as? UiState.Success)?.data?.size ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Total Orders Hero Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_stat_total_orders")
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${businessConfig.businessName} • ADMIN DASHBOARD",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${orderSummary.totalOrders} Total Orders",
                            style = MaterialTheme.typography.headlineMedium,
                            color = WarmGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Active Revenue: ${IntentHelpers.formatInr(orderSummary.totalRevenueInr)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSilver
                        )
                    }
                    Surface(
                        color = ChampagneGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ReceiptLong,
                            contentDescription = "Total orders",
                            tint = ChampagneGold,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(30.dp)
                        )
                    }
                }

                if (adminOrdersState is UiState.Error) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = adminOrdersState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonAlert
                    )
                }
            }
        }

        // Order Status Breakdown Grid (Pending, Confirmed, Processing, Completed)
        Text(
            text = "Order Status Overview",
            style = MaterialTheme.typography.titleMedium,
            color = IvoryCream,
            fontWeight = FontWeight.SemiBold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DashboardStatCard(
                title = "Pending",
                count = orderSummary.pendingCount,
                accent = AmberPending,
                icon = Icons.Filled.Schedule,
                onClick = { onOpenCustomerOrders(OrderStatus.PENDING) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("admin_stat_pending")
            )
            DashboardStatCard(
                title = "Confirmed",
                count = orderSummary.confirmedCount,
                accent = BlueConfirmed,
                icon = Icons.Filled.Verified,
                onClick = { onOpenCustomerOrders(OrderStatus.CONFIRMED) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("admin_stat_confirmed")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DashboardStatCard(
                title = "Processing",
                count = orderSummary.processingCount,
                accent = TealProcessing,
                icon = Icons.Filled.Sync,
                onClick = { onOpenCustomerOrders(OrderStatus.PROCESSING) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("admin_stat_processing")
            )
            DashboardStatCard(
                title = "Completed",
                count = orderSummary.completedCount,
                accent = EmeraldCompleted,
                icon = Icons.Filled.CheckCircle,
                onClick = { onOpenCustomerOrders(OrderStatus.COMPLETED) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("admin_stat_completed")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CompactStatusPill(
                label = "Ready for Delivery: ${orderSummary.readyForDeliveryCount}",
                accent = VioletReady,
                onClick = { onOpenCustomerOrders(OrderStatus.READY_FOR_DELIVERY) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("admin_stat_ready")
            )
            CompactStatusPill(
                label = "Cancelled: ${orderSummary.cancelledCount}",
                accent = CrimsonAlert,
                onClick = { onOpenCustomerOrders(OrderStatus.CANCELLED) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("admin_stat_cancelled")
            )
        }

        // Primary Customer Orders Button / Menu
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = ChampagneGold),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenCustomerOrders(null) }
                .testTag("admin_customer_orders_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ShoppingBag,
                        contentDescription = null,
                        tint = ObsidianBlack,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Customer Orders",
                            style = MaterialTheme.typography.titleMedium,
                            color = ObsidianBlack,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Search, view details & update order status (${orderSummary.totalOrders})",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianBlack.copy(alpha = 0.8f)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Open Customer Orders",
                    tint = ObsidianBlack
                )
            }
        }

        HorizontalDivider(color = SubtleDivider, modifier = Modifier.padding(vertical = 2.dp))

        // Studio Quick Menu
        Text(
            text = "Studio Management",
            style = MaterialTheme.typography.titleMedium,
            color = IvoryCream,
            fontWeight = FontWeight.SemiBold
        )

        DashboardMenuCard(
            title = "Payment Management",
            subtitle = "Collected: ${IntentHelpers.formatInr(paymentSummary.totalCollectedInr)} • Pending Bal: ${IntentHelpers.formatInr(paymentSummary.totalRemainingBalanceInr)} (${paymentSummary.pendingCount} pending)",
            icon = Icons.Filled.Payments,
            onClick = onOpenPayments,
            modifier = Modifier.testTag("admin_menu_payments")
        )
        DashboardMenuCard(
            title = "Services & Prices",
            subtitle = "$activeServiceCount active studio services",
            icon = Icons.Filled.GridView,
            onClick = onOpenServices,
            modifier = Modifier.testTag("admin_menu_services")
        )
        DashboardMenuCard(
            title = "Customers",
            subtitle = "$customerCount saved customer profiles",
            icon = Icons.Filled.People,
            onClick = onOpenCustomers,
            modifier = Modifier.testTag("admin_menu_customers")
        )
        DashboardMenuCard(
            title = "Business Info & Settings",
            subtitle = "WhatsApp number, address, hours & passcode",
            icon = Icons.Filled.Settings,
            onClick = onOpenBusinessInfo,
            modifier = Modifier.testTag("admin_menu_business")
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun DashboardStatCard(
    title: String,
    count: Int,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MutedSilver
                )
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun CompactStatusPill(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun DashboardMenuCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
        border = BorderStroke(1.dp, CardBorderGold),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ChampagneGold,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(text = title, style = MaterialTheme.typography.titleSmall, color = IvoryCream)
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MutedSilver)
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = WarmGold,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminOrdersTab(
    adminOrdersState: UiState<List<StudioOrder>>,
    filteredOrders: List<StudioOrder>,
    searchQuery: String,
    statusFilter: OrderStatus?,
    businessConfig: BusinessConfig,
    isActionLoading: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onStatusFilterChange: (OrderStatus?) -> Unit,
    onUpdateOrderStatus: (String, OrderStatus, String) -> Unit
) {
    val context = LocalContext.current
    var selectedOrderForDetails by remember { mutableStateOf<StudioOrder?>(null) }

    when (adminOrdersState) {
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
                Text(text = adminOrdersState.message, color = CrimsonAlert)
            }
        }
        is UiState.Success -> {
            val allOrders = adminOrdersState.data
            Column(modifier = Modifier.fillMaxSize()) {
                // Search by Order ID or Customer Mobile Number
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search by Order ID or mobile number...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search orders",
                            tint = ChampagneGold
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = MutedSilver
                                )
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ChampagneGold,
                        unfocusedBorderColor = SubtleDivider,
                        focusedTextColor = IvoryCream,
                        unfocusedTextColor = IvoryCream,
                        focusedPlaceholderColor = MutedSilver,
                        unfocusedPlaceholderColor = MutedSilver
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("admin_orders_search_input")
                )

                // Status Filter Chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { onStatusFilterChange(null) },
                            label = { Text("All (${allOrders.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChampagneGold,
                                selectedLabelColor = ObsidianBlack,
                                containerColor = SlateVelvet,
                                labelColor = IvoryCream
                            ),
                            modifier = Modifier.testTag("admin_filter_ALL")
                        )
                    }
                    items(OrderStatus.entries) { status ->
                        val count = allOrders.count { it.statusEnum == status }
                        FilterChip(
                            selected = statusFilter == status,
                            onClick = {
                                onStatusFilterChange(if (statusFilter == status) null else status)
                            },
                            label = { Text("${status.displayName} ($count)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChampagneGold,
                                selectedLabelColor = ObsidianBlack,
                                containerColor = SlateVelvet,
                                labelColor = IvoryCream
                            ),
                            modifier = Modifier.testTag("admin_filter_${status.name}")
                        )
                    }
                }

                if (filteredOrders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.ReceiptLong,
                                contentDescription = null,
                                tint = ChampagneGold.copy(alpha = 0.6f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (allOrders.isEmpty()) "No customer orders yet"
                                else "No orders match your search or filter",
                                style = MaterialTheme.typography.titleMedium,
                                color = IvoryCream
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (allOrders.isEmpty()) {
                                    "Orders placed by customers will appear here automatically."
                                } else {
                                    "Try clearing the search query or selecting 'All' statuses."
                                },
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
                        items(filteredOrders, key = { it.id }) { order ->
                            var adminNote by remember(order.id, order.adminNotes) {
                                mutableStateOf(order.adminNotes)
                            }
                            val statusColor = order.statusEnum.badgeColor()

                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = AtelierCharcoal),
                                border = BorderStroke(1.dp, CardBorderGold),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedOrderForDetails = order }
                                    .testTag("admin_order_card_${order.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${order.customerName} • ${order.customerPhone}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = IvoryCream
                                            )
                                            Text(
                                                text = "#${order.id} • ${IntentHelpers.formatInr(order.totalAmountInr)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = WarmGold,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${IntentHelpers.formatOrderTimestamp(order.createdAt)} • ${order.totalQuantity} items",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MutedSilver
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = statusColor.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, statusColor)
                                        ) {
                                            Text(
                                                text = order.statusEnum.displayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusColor,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    val payStatusColor = order.paymentStatusEnum.badgeColor()
                                    Surface(
                                        color = SlateVelvet,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, payStatusColor.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Payment: ${order.paymentStatusEnum.displayName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = payStatusColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Paid ${IntentHelpers.formatInr(order.paidAmountInr)} • Bal ${IntentHelpers.formatInr(order.remainingBalanceInr)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = WarmGold
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = SubtleDivider)

                                    order.items.forEach { item ->
                                        Text(
                                            text = "• ${item.serviceName} × ${item.quantity} (${IntentHelpers.formatInr(item.unitPriceInr)} each) = ${IntentHelpers.formatInr(item.lineTotalInr)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = IvoryCream
                                        )
                                    }

                                    if (order.deliveryDetails.isNotBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.LocalShipping,
                                                contentDescription = null,
                                                tint = ChampagneGold,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Delivery: ${order.deliveryDetails}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = WarmGold
                                            )
                                        }
                                    }
                                    if (order.requirements.isNotBlank()) {
                                        Text(
                                            text = "Customer Note: ${order.requirements}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedSilver
                                        )
                                    }

                                    OutlinedTextField(
                                        value = adminNote,
                                        onValueChange = { adminNote = it },
                                        label = { Text("Studio Admin Note (optional)") },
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

                                    Text(
                                        text = "Update Order Status",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ChampagneGold
                                    )

                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OrderStatus.entries.forEach { targetStatus ->
                                            val isCurrent = order.statusEnum == targetStatus
                                            val targetColor = targetStatus.badgeColor()
                                            OutlinedButton(
                                                onClick = {
                                                    onUpdateOrderStatus(order.id, targetStatus, adminNote)
                                                },
                                                enabled = !isActionLoading,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isCurrent) targetColor else SubtleDivider
                                                ),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    containerColor = if (isCurrent) targetColor.copy(alpha = 0.2f) else ObsidianBlack,
                                                    contentColor = if (isCurrent) targetColor else MutedSilver
                                                ),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("admin_order_${order.id}_status_${targetStatus.name}")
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
                                            onClick = { selectedOrderForDetails = order },
                                            border = BorderStroke(1.dp, ChampagneGold),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGold),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("admin_order_details_${order.id}")
                                        ) {
                                            Text("Details", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { IntentHelpers.dialPhone(context, order.customerPhone) },
                                            border = BorderStroke(1.dp, ChampagneGold),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGold),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Call", maxLines = 1)
                                        }
                                        Button(
                                            onClick = {
                                                IntentHelpers.openWhatsApp(
                                                    context,
                                                    order.customerPhone,
                                                    "Hello ${order.customerName}, update from ${businessConfig.businessName} for Order #${order.id}: Status is ${order.statusEnum.displayName}. ${adminNote}"
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = WhatsAppGreen,
                                                contentColor = ObsidianBlack
                                            ),
                                            modifier = Modifier.weight(1.2f)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("WhatsApp", fontWeight = FontWeight.Bold, maxLines = 1)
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

    selectedOrderForDetails?.let { order ->
        val latestOrder = (adminOrdersState as? UiState.Success)?.data?.firstOrNull { it.id == order.id } ?: order
        AdminOrderDetailsDialog(
            order = latestOrder,
            businessConfig = businessConfig,
            isActionLoading = isActionLoading,
            onDismiss = { selectedOrderForDetails = null },
            onUpdateOrderStatus = { newStatus, note ->
                onUpdateOrderStatus(latestOrder.id, newStatus, note)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminOrderDetailsDialog(
    order: StudioOrder,
    businessConfig: BusinessConfig,
    isActionLoading: Boolean,
    onDismiss: () -> Unit,
    onUpdateOrderStatus: (OrderStatus, String) -> Unit
) {
    val context = LocalContext.current
    var adminNote by remember(order.id, order.adminNotes) { mutableStateOf(order.adminNotes) }
    val statusColor = order.statusEnum.badgeColor()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtelierCharcoal,
        titleContentColor = WarmGold,
        textContentColor = IvoryCream,
        title = {
            Column {
                Text(
                    text = "Order #${order.id}",
                    style = MaterialTheme.typography.titleLarge,
                    color = WarmGold
                )
                Text(
                    text = IntentHelpers.formatOrderTimestamp(order.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSilver
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, statusColor)
                ) {
                    Text(
                        text = "Status: ${order.statusEnum.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Text("Customer: ${order.customerName}", style = MaterialTheme.typography.bodyMedium, color = IvoryCream)
                Text("Mobile: ${order.customerPhone}", style = MaterialTheme.typography.bodyMedium, color = WarmGold)
                if (order.customerEmail.isNotBlank()) {
                    Text("Email: ${order.customerEmail}", style = MaterialTheme.typography.bodySmall, color = MutedSilver)
                }
                if (order.deliveryDetails.isNotBlank()) {
                    Text("Delivery: ${order.deliveryDetails}", style = MaterialTheme.typography.bodySmall, color = ChampagneGold)
                }
                if (order.requirements.isNotBlank()) {
                    Text("Requirements: ${order.requirements}", style = MaterialTheme.typography.bodySmall, color = MutedSilver)
                }

                HorizontalDivider(color = SubtleDivider)
                Text("Products (${order.totalQuantity} items)", style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                order.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${item.serviceName} × ${item.quantity} (${IntentHelpers.formatInr(item.unitPriceInr)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = IvoryCream,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = IntentHelpers.formatInr(item.lineTotalInr),
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                HorizontalDivider(color = SubtleDivider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total Amount", style = MaterialTheme.typography.titleSmall, color = IvoryCream)
                    Text(
                        text = IntentHelpers.formatInr(order.totalAmountInr),
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmGold,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Payment (${order.paymentMethodEnum.displayName})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSilver
                    )
                    Text(
                        text = "${order.paymentStatusEnum.displayName} • Paid ${IntentHelpers.formatInr(order.paidAmountInr)} • Bal ${IntentHelpers.formatInr(order.remainingBalanceInr)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = order.paymentStatusEnum.badgeColor(),
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = adminNote,
                    onValueChange = { adminNote = it },
                    label = { Text("Studio Admin Note") },
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ChampagneGold,
                        unfocusedBorderColor = SubtleDivider,
                        focusedTextColor = IvoryCream,
                        unfocusedTextColor = IvoryCream,
                        focusedLabelColor = WarmGold,
                        unfocusedLabelColor = MutedSilver
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_details_note_input")
                )

                Text("Change Status", style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OrderStatus.entries.forEach { targetStatus ->
                        val isCurrent = order.statusEnum == targetStatus
                        val targetColor = targetStatus.badgeColor()
                        OutlinedButton(
                            onClick = { onUpdateOrderStatus(targetStatus, adminNote) },
                            enabled = !isActionLoading,
                            border = BorderStroke(1.dp, if (isCurrent) targetColor else SubtleDivider),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isCurrent) targetColor.copy(alpha = 0.22f) else ObsidianBlack,
                                contentColor = if (isCurrent) targetColor else MutedSilver
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("admin_details_status_${targetStatus.name}")
                        ) {
                            Text(targetStatus.displayName, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { IntentHelpers.dialPhone(context, order.customerPhone) },
                        border = BorderStroke(1.dp, ChampagneGold),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGold),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Call")
                    }
                    Button(
                        onClick = {
                            IntentHelpers.openWhatsApp(
                                context,
                                order.customerPhone,
                                "Hello ${order.customerName}, update from ${businessConfig.businessName} for Order #${order.id}: Status is ${order.statusEnum.displayName}. $adminNote"
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = ObsidianBlack),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("WhatsApp", fontWeight = FontWeight.Bold)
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
