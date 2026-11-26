package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.DefaultStudioSeed
import com.example.data.LocalStudioRepository
import com.example.data.PreferencesManager
import com.example.data.model.AdminOrderSummary
import com.example.data.model.BusinessConfig
import com.example.data.model.CartItem
import com.example.data.model.OrderStatus
import com.example.data.model.StudioOrder
import com.example.ui.screens.AdminScreen
import com.example.ui.theme.StudioPixyTheme
import com.example.ui.viewmodel.StudioEvent
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.IntentHelpers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminOrderManagementTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `complete customer order saves to database first then launches whatsapp and updates admin dashboard`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalStudioRepository()
        val prefs = PreferencesManager(context)
        val viewModel = StudioViewModel(
            repository = repo,
            preferences = prefs,
            currentUserId = "local_guest",
            currentUserName = "Aarav Sharma",
            currentUserEmail = "aarav@example.com"
        )

        val collectedEvents = mutableListOf<StudioEvent>()
        val eventJob = launch {
            viewModel.events.collect { collectedEvents.add(it) }
        }
        val ordersJob = launch { viewModel.adminOrdersState.collect {} }
        val summaryJob = launch { viewModel.adminOrderSummary.collect {} }
        val filteredJob = launch { viewModel.filteredAdminOrders.collect {} }

        advanceUntilIdle()

        val services = repo.observeServices().first()
        val firstService = services.first()
        viewModel.addToCart(firstService, 2)
        advanceUntilIdle()

        val cartItems = viewModel.cartItems.value
        assertEquals(1, cartItems.size)

        var savedBeforeWhatsApp = false
        viewModel.placeOrderAndLaunchWhatsApp(
            customerName = "Aarav Sharma",
            customerPhone = "+91 98111-22233",
            deliveryDetails = "Home Delivery - Sector 14, New Delhi",
            requirements = "Matte gold border frame",
            items = cartItems,
            clearCartOnSuccess = true,
            buildMessage = { orderId, lineItems ->
                @Suppress("UNCHECKED_CAST")
                val stored = (repo.observeAllOrdersAdmin() as kotlinx.coroutines.flow.StateFlow<List<StudioOrder>>).value
                savedBeforeWhatsApp = stored.any { it.id == orderId }
                IntentHelpers.buildSingleOrCartOrderMessage(
                    businessName = "Studio Pixy",
                    orderId = orderId,
                    customerName = "Aarav Sharma",
                    customerPhone = "+91 98111-22233",
                    deliveryDetails = "Home Delivery - Sector 14, New Delhi",
                    requirements = "Matte gold border frame",
                    items = lineItems
                )
            }
        )
        advanceUntilIdle()

        assertTrue("Order must be saved in database before opening WhatsApp", savedBeforeWhatsApp)
        assertTrue("Cart should clear after checkout", viewModel.cartItems.value.isEmpty())

        val whatsAppEvent = collectedEvents.filterIsInstance<StudioEvent.LaunchWhatsAppOrder>().firstOrNull()
        assertTrue("WhatsApp launch event should be emitted", whatsAppEvent != null)
        assertTrue(whatsAppEvent!!.message.contains("Home Delivery - Sector 14, New Delhi"))
        assertTrue(whatsAppEvent.message.contains("Order ID: #ord_"))

        val adminOrders = (viewModel.adminOrdersState.value as UiState.Success).data
        assertEquals(1, adminOrders.size)
        val order = adminOrders.first()
        assertTrue(order.id.startsWith("ord_"))
        assertEquals("Aarav Sharma", order.customerName)
        assertEquals("+91 98111-22233", order.customerPhone)
        assertEquals("Home Delivery - Sector 14, New Delhi", order.deliveryDetails)
        assertEquals(2L, order.totalQuantity)
        assertEquals(firstService.priceInr * 2L, order.totalAmountInr)
        assertEquals(OrderStatus.PENDING, order.statusEnum)

        // Transition through all 6 statuses and verify summary + search/filter
        val transitions = listOf(
            OrderStatus.CONFIRMED,
            OrderStatus.PROCESSING,
            OrderStatus.READY_FOR_DELIVERY,
            OrderStatus.COMPLETED,
            OrderStatus.CANCELLED
        )
        transitions.forEach { targetStatus ->
            viewModel.updateOrderStatus(order.id, targetStatus, "Note: ${targetStatus.displayName}")
            advanceUntilIdle()
            val updated = (viewModel.adminOrdersState.value as UiState.Success).data.first()
            assertEquals(targetStatus, updated.statusEnum)
        }

        // Place second order for search and dashboard stats verification
        val secondService = services[1]
        viewModel.placeOrderAndLaunchWhatsApp(
            customerName = "Priya Verma",
            customerPhone = "9900112233",
            deliveryDetails = "Studio Pickup (5 PM)",
            requirements = "",
            items = listOf(CartItem(secondService, 1)),
            clearCartOnSuccess = false,
            buildMessage = { _, _ -> "msg" }
        )
        advanceUntilIdle()

        val summary = viewModel.adminOrderSummary.value
        assertEquals(2, summary.totalOrders)
        assertEquals(1, summary.pendingCount)
        assertEquals(1, summary.cancelledCount)

        // Search by customer mobile digits without punctuation
        viewModel.updateAdminOrderSearchQuery("9811122233")
        advanceUntilIdle()
        assertEquals(1, viewModel.filteredAdminOrders.value.size)
        assertEquals(order.id, viewModel.filteredAdminOrders.value.first().id)

        // Search by Order ID
        val secondOrderId = (viewModel.adminOrdersState.value as UiState.Success).data.first { it.customerName == "Priya Verma" }.id
        viewModel.updateAdminOrderSearchQuery(secondOrderId)
        advanceUntilIdle()
        assertEquals(1, viewModel.filteredAdminOrders.value.size)
        assertEquals("Priya Verma", viewModel.filteredAdminOrders.value.first().customerName)

        // Filter by status
        viewModel.updateAdminOrderSearchQuery("")
        viewModel.selectAdminOrderStatusFilter(OrderStatus.CANCELLED)
        advanceUntilIdle()
        assertEquals(1, viewModel.filteredAdminOrders.value.size)
        assertEquals(order.id, viewModel.filteredAdminOrders.value.first().id)

        eventJob.cancel()
        ordersJob.cancel()
        summaryJob.cancel()
        filteredJob.cancel()
    }

    @Test
    fun `admin dashboard shows stats and customer orders screen supports search and status filter`() {
        val sampleOrders = listOf(
            StudioOrder(
                id = "ord_alpha101",
                userId = "u1",
                customerName = "Rohan Gupta",
                customerPhone = "9811100001",
                deliveryDetails = "Home Delivery - Rohini",
                totalQuantity = 2L,
                totalAmountInr = 900L,
                status = OrderStatus.PENDING.name
            ),
            StudioOrder(
                id = "ord_beta202",
                userId = "u2",
                customerName = "Meera Nair",
                customerPhone = "9822200002",
                deliveryDetails = "Studio Pickup",
                totalQuantity = 1L,
                totalAmountInr = 1200L,
                status = OrderStatus.PROCESSING.name
            )
        )
        var currentSearch = ""
        var currentFilter: OrderStatus? = null
        var updatedStatus: OrderStatus? = null

        composeRule.setContent {
            StudioPixyTheme {
                AdminScreen(
                    isAdminUser = true,
                    isAdminUnlocked = true,
                    currentUserEmail = DefaultStudioSeed.ADMIN_EMAIL,
                    servicesState = UiState.Success(emptyList()),
                    adminOrdersState = UiState.Success(sampleOrders),
                    filteredAdminOrders = sampleOrders,
                    adminOrderSummary = AdminOrderSummary.fromOrders(sampleOrders),
                    adminOrderSearchQuery = currentSearch,
                    adminOrderStatusFilter = currentFilter,
                    adminCustomersState = UiState.Success(emptyList()),
                    businessConfig = BusinessConfig(),
                    isActionLoading = false,
                    onVerifyPasscode = { true },
                    onLockAdmin = {},
                    onBack = {},
                    onAdminOrderSearchChange = { currentSearch = it },
                    onAdminOrderStatusFilterChange = { currentFilter = it },
                    onRestoreCatalog = {},
                    onSaveService = { _, _ -> },
                    onDeleteService = {},
                    onUpdateOrderStatus = { _, status, _ -> updatedStatus = status },
                    onUpdateCustomer = { _, _, _, _, _ -> },
                    onSaveBusinessConfig = {},
                    onUpdateAdminPasscode = {},
                    onSignOutToSwitchAccount = {}
                )
            }
        }

        // Verify Admin Dashboard summary & Customer Orders button
        composeRule.onNodeWithTag("admin_stat_total_orders").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_stat_pending").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_stat_confirmed").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_stat_processing").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_stat_completed").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_customer_orders_button").performScrollTo().assertIsDisplayed()

        // Navigate to Customer Orders tab via dashboard button
        composeRule.onNodeWithTag("admin_customer_orders_button").performClick()

        // Verify search box, status filters, and order cards render
        composeRule.onNodeWithTag("admin_orders_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_orders_search_input").performTextInput("9811100001")
        assertEquals("9811100001", currentSearch)

        composeRule.onNodeWithTag("admin_filter_PROCESSING").performClick()
        assertEquals(OrderStatus.PROCESSING, currentFilter)

        composeRule.onNodeWithText("Rohan Gupta • 9811100001").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_order_ord_alpha101_status_READY_FOR_DELIVERY").performScrollTo().performClick()
        assertEquals(OrderStatus.READY_FOR_DELIVERY, updatedStatus)
    }
}
