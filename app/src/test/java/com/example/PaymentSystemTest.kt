package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.DefaultStudioSeed
import com.example.data.LocalStudioRepository
import com.example.data.PreferencesManager
import com.example.data.model.AdminOrderSummary
import com.example.data.model.AdminPaymentSummary
import com.example.data.model.BusinessConfig
import com.example.data.model.CartItem
import com.example.data.model.OrderLineItem
import com.example.data.model.PaymentCalculator
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStage
import com.example.data.model.PaymentStatus
import com.example.data.model.StudioOrder
import com.example.data.model.StudioPayment
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.CustomerPaymentScreen
import com.example.ui.theme.StudioPixyTheme
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.QrCodeGenerator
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
import org.junit.Assert.assertNotNull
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
class PaymentSystemTest {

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
    fun `advance percentage calculator builds 30-70 split, UPI URI, and valid QR bitmap`() {
        val breakdown30 = PaymentCalculator.computeBreakdown(
            totalAmountInr = 1000L,
            advancePercentage = 30,
            paidAmountInr = 0L,
            payFullAmount = false
        )
        assertEquals(300L, breakdown30.advanceAmountInr)
        assertEquals(300L, breakdown30.dueNowInr)
        assertEquals(1000L, breakdown30.remainingBalanceInr)
        assertEquals(PaymentStage.ADVANCE, breakdown30.nextStage)

        val balanceAfterAdvance = PaymentCalculator.computeBreakdown(
            totalAmountInr = 1000L,
            advancePercentage = 30,
            paidAmountInr = 300L,
            payFullAmount = false
        )
        assertEquals(700L, balanceAfterAdvance.remainingBalanceInr)
        assertEquals(700L, balanceAfterAdvance.dueNowInr)
        assertEquals(PaymentStage.BALANCE, balanceAfterAdvance.nextStage)

        val fullPlan = PaymentCalculator.computeBreakdown(
            totalAmountInr = 1000L,
            advancePercentage = 30,
            paidAmountInr = 0L,
            payFullAmount = true
        )
        assertEquals(1000L, fullPlan.dueNowInr)
        assertEquals(PaymentStage.FULL, fullPlan.nextStage)

        val upiUri = PaymentCalculator.buildUpiPaymentUri(
            upiId = "studiopixy@okaxis",
            payeeName = "Studio Pixy",
            amountInr = 300L,
            transactionRef = "PIXY-01",
            note = "Advance"
        )
        assertTrue(upiUri.startsWith("upi://pay?"))
        assertTrue(upiUri.contains("pa=studiopixy@okaxis"))
        assertTrue(upiUri.contains("am=300.00"))
        assertTrue(upiUri.contains("cu=INR"))

        val bitmap = QrCodeGenerator.generateQrBitmap(upiUri, 256)
        assertNotNull(bitmap)
        assertEquals(256, bitmap!!.width)
    }

    @Test
    fun `manual UPI UTR and screenshot stay pending until admin verifies, then balance cash completes full payment and admin can update advance percentage and UPI QR`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalStudioRepository()
        val prefs = PreferencesManager(context)
        val viewModel = StudioViewModel(
            repository = repo,
            preferences = prefs,
            currentUserId = "local_guest",
            currentUserName = "Kavya Mehta",
            currentUserEmail = "kavya@example.com"
        )

        val jobs = listOf(
            launch { viewModel.businessConfig.collect {} },
            launch { viewModel.myOrdersState.collect {} },
            launch { viewModel.myPaymentsState.collect {} },
            launch { viewModel.adminOrdersState.collect {} },
            launch { viewModel.adminPaymentsState.collect {} },
            launch { viewModel.adminPaymentSummary.collect {} }
        )
        advanceUntilIdle()

        val services = repo.observeServices().first()
        val service1000 = services.first().copy(id = "svc_test_1000", name = "Luxury Gold Frame", priceInr = 1000L)

        // 1. Place order with 30% advance via UPI QR
        var createdOrder: StudioOrder? = null
        viewModel.placeOrderAndLaunchWhatsApp(
            customerName = "Kavya Mehta",
            customerPhone = "9876501234",
            deliveryDetails = "Studio Pickup",
            requirements = "Gold Matte",
            items = listOf(CartItem(service1000, 1)),
            clearCartOnSuccess = false,
            paymentMethod = PaymentMethod.UPI_QR,
            payFullAmount = false,
            launchWhatsApp = false,
            openPaymentAfterOrder = true,
            buildMessage = { _, _ -> "" },
            onComplete = { createdOrder = it }
        )
        advanceUntilIdle()

        val order = createdOrder!!
        assertEquals(30L, order.advancePercentage)
        assertEquals(300L, order.advanceAmountInr)
        assertEquals(0L, order.paidAmountInr)
        assertEquals(1000L, order.remainingBalanceInr)
        assertEquals(PaymentStatus.PENDING, order.paymentStatusEnum)

        val myPayments = (viewModel.myPaymentsState.value as UiState.Success).data
        assertEquals(1, myPayments.size)
        val advPayment = myPayments.first()
        assertEquals(300L, advPayment.amountInr)
        assertEquals(PaymentStage.ADVANCE, advPayment.stageEnum)
        assertEquals(PaymentStatus.PENDING, advPayment.statusEnum)

        // 2. Customer submits UTR + screenshot proof -> MUST remain PENDING (never self-marked paid)
        val proofDataUrl = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/"
        viewModel.submitManualUpiForOrder(
            order = order,
            existingPendingPayment = advPayment,
            stage = PaymentStage.ADVANCE,
            amountInr = 300L,
            upiApp = "PhonePe",
            upiReference = "412345678901",
            screenshotUrl = proofDataUrl
        )
        advanceUntilIdle()

        val afterUtrPayment = (viewModel.myPaymentsState.value as UiState.Success).data.first { it.id == advPayment.id }
        val afterUtrOrder = (viewModel.myOrdersState.value as UiState.Success).data.first { it.id == order.id }
        assertEquals(PaymentStatus.PENDING, afterUtrPayment.statusEnum)
        assertEquals("412345678901", afterUtrPayment.upiReference)
        assertEquals("PhonePe", afterUtrPayment.upiApp)
        assertEquals(proofDataUrl, afterUtrPayment.screenshotUrl)
        assertEquals(0L, afterUtrOrder.paidAmountInr)
        assertEquals(PaymentStatus.PENDING, afterUtrOrder.paymentStatusEnum)

        // 3. Admin verifies advance payment -> order updates to ADVANCE_PAID, balance 700
        viewModel.updateAdminPaymentStatus(advPayment.id, PaymentStatus.ADVANCE_PAID, "Verified screenshot on PhonePe")
        advanceUntilIdle()

        val verifiedOrder = (viewModel.myOrdersState.value as UiState.Success).data.first { it.id == order.id }
        assertEquals(PaymentStatus.ADVANCE_PAID, verifiedOrder.paymentStatusEnum)
        assertEquals(300L, verifiedOrder.paidAmountInr)
        assertEquals(700L, verifiedOrder.remainingBalanceInr)

        // 4. Customer pays remaining 700 balance via Cash -> stays PENDING until Admin verifies
        viewModel.requestCashForOrder(
            order = verifiedOrder,
            existingPendingPayment = null,
            stage = PaymentStage.BALANCE,
            amountInr = 700L
        )
        advanceUntilIdle()

        val allOrderPayments = (viewModel.myPaymentsState.value as UiState.Success).data.filter { it.orderId == order.id }
        assertEquals(2, allOrderPayments.size)
        val balancePayment = allOrderPayments.first { it.stageEnum == PaymentStage.BALANCE }
        assertEquals(700L, balancePayment.amountInr)
        assertEquals(PaymentMethod.CASH, balancePayment.methodEnum)
        assertEquals(PaymentStatus.PENDING, balancePayment.statusEnum)

        // Admin verifies Cash balance -> FULLY_PAID
        viewModel.updateAdminPaymentStatus(balancePayment.id, PaymentStatus.FULLY_PAID, "Cash collected on pickup")
        advanceUntilIdle()

        val finalOrder = (viewModel.myOrdersState.value as UiState.Success).data.first { it.id == order.id }
        assertEquals(PaymentStatus.FULLY_PAID, finalOrder.paymentStatusEnum)
        assertEquals(1000L, finalOrder.paidAmountInr)
        assertEquals(0L, finalOrder.remainingBalanceInr)

        // 5. Admin updates advance % to 40%, UPI ID, and custom QR image -> new order uses 40%
        val customQrDataUrl = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUg=="
        viewModel.updateAdvanceSettings(40, "pixystudio@okicici", "Studio Pixy Atelier", customQrDataUrl)
        advanceUntilIdle()
        assertEquals(40, viewModel.businessConfig.value.advancePercentageInt)
        assertEquals("pixystudio@okicici", viewModel.businessConfig.value.upiId)
        assertEquals(customQrDataUrl, viewModel.businessConfig.value.upiQrImageUrl)

        var order40: StudioOrder? = null
        viewModel.placeOrderAndLaunchWhatsApp(
            customerName = "Vikram",
            customerPhone = "9811122233",
            deliveryDetails = "Studio Pickup",
            requirements = "",
            items = listOf(CartItem(service1000, 1)),
            clearCartOnSuccess = false,
            paymentMethod = PaymentMethod.UPI_QR,
            payFullAmount = false,
            launchWhatsApp = false,
            openPaymentAfterOrder = false,
            buildMessage = { _, _ -> "" },
            onComplete = { order40 = it }
        )
        advanceUntilIdle()
        val createdOrder40 = order40!!
        assertEquals(40L, createdOrder40.advancePercentage)
        assertEquals(400L, createdOrder40.advanceAmountInr)

        jobs.forEach { it.cancel() }
    }

    @Test
    fun `customer payment screen renders QR, screenshot upload, and submits UTR without self-marking paid`() {
        val sampleOrder = StudioOrder(
            id = "ord_pay_ui1",
            userId = "u1",
            customerName = "Ananya Verma",
            customerPhone = "9811122334",
            deliveryDetails = "Studio Pickup",
            items = listOf(OrderLineItem("s1", "12x18 Frame", 1000L, 1L, 1000L)),
            totalQuantity = 1L,
            totalAmountInr = 1000L,
            advancePercentage = 30L,
            advanceAmountInr = 300L,
            paidAmountInr = 0L,
            paymentMethod = PaymentMethod.UPI_QR.name,
            paymentStatus = PaymentStatus.PENDING.name
        )
        val pendingPayment = StudioPayment(
            id = "pay_ui_01",
            orderId = sampleOrder.id,
            userId = "u1",
            customerName = sampleOrder.customerName,
            customerPhone = sampleOrder.customerPhone,
            receiptNumber = "PIXY-PAYUI1-01",
            stage = PaymentStage.ADVANCE.name,
            method = PaymentMethod.UPI_QR.name,
            status = PaymentStatus.PENDING.name,
            amountInr = 300L,
            orderTotalInr = 1000L,
            advancePercentage = 30L
        )
        var capturedUpiApp = ""
        var capturedUtr = ""

        composeRule.setContent {
            StudioPixyTheme {
                CustomerPaymentScreen(
                    order = sampleOrder,
                    paymentsForOrder = listOf(pendingPayment),
                    businessConfig = BusinessConfig(),
                    hindiMode = false,
                    isActionLoading = false,
                    onBack = {},
                    onSubmitUpiReference = { _, _, _, app, utr, _ ->
                        capturedUpiApp = app
                        capturedUtr = utr
                    },
                    onRequestCash = { _, _, _ -> },
                    onSendWhatsAppOrder = {}
                )
            }
        }

        composeRule.onNodeWithTag("payment_total_amount").assertIsDisplayed()
        composeRule.onNodeWithTag("payment_advance_amount").assertIsDisplayed()
        composeRule.onNodeWithTag("payment_remaining_balance").assertIsDisplayed()
        composeRule.onNodeWithTag("upi_qr_image").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("upi_app_phonepe").performScrollTo().performClick()
        composeRule.onNodeWithTag("upload_payment_screenshot_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("upi_utr_input").performScrollTo().performTextInput("412345678909")
        composeRule.onNodeWithTag("submit_upi_utr_button").performScrollTo().performClick()

        assertEquals("PhonePe", capturedUpiApp)
        assertEquals("412345678909", capturedUtr)
    }

    @Test
    fun `admin payment management shows customer screenshot, QR upload, filters statuses, verifies manual UPI, and updates advance percentage`() {
        val sampleOrder = StudioOrder(
            id = "ord_adm_pay1",
            userId = "u1",
            customerName = "Meera Nair",
            customerPhone = "9822200002",
            totalAmountInr = 1000L,
            advancePercentage = 30L,
            advanceAmountInr = 300L,
            paidAmountInr = 0L,
            paymentMethod = PaymentMethod.UPI_QR.name,
            paymentStatus = PaymentStatus.PENDING.name
        )
        val pendingUpi = StudioPayment(
            id = "pay_adm_01",
            orderId = sampleOrder.id,
            userId = "u1",
            customerName = "Meera Nair",
            customerPhone = "9822200002",
            receiptNumber = "PIXY-ADMP1-01",
            stage = PaymentStage.ADVANCE.name,
            method = PaymentMethod.UPI_QR.name,
            status = PaymentStatus.PENDING.name,
            amountInr = 300L,
            orderTotalInr = 1000L,
            advancePercentage = 30L,
            upiApp = "Google Pay",
            upiReference = "412345678901",
            screenshotUrl = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/"
        )

        var savedPct = 0
        var savedUpi = ""
        var filterSelected: PaymentStatus? = null
        var updatedPaymentStatus: PaymentStatus? = null

        composeRule.setContent {
            StudioPixyTheme {
                AdminScreen(
                    isAdminUser = true,
                    isAdminUnlocked = true,
                    currentUserEmail = DefaultStudioSeed.ADMIN_EMAIL,
                    servicesState = UiState.Success(emptyList()),
                    adminOrdersState = UiState.Success(listOf(sampleOrder)),
                    filteredAdminOrders = listOf(sampleOrder),
                    adminOrderSummary = AdminOrderSummary.fromOrders(listOf(sampleOrder)),
                    adminOrderSearchQuery = "",
                    adminOrderStatusFilter = null,
                    adminPaymentsState = UiState.Success(listOf(pendingUpi)),
                    filteredAdminPayments = listOf(pendingUpi),
                    adminPaymentSummary = AdminPaymentSummary.from(listOf(pendingUpi), listOf(sampleOrder)),
                    adminPaymentSearchQuery = "",
                    adminPaymentStatusFilter = null,
                    adminCustomersState = UiState.Success(emptyList()),
                    businessConfig = BusinessConfig(),
                    isActionLoading = false,
                    onVerifyPasscode = { true },
                    onLockAdmin = {},
                    onBack = {},
                    onAdminOrderSearchChange = {},
                    onAdminOrderStatusFilterChange = {},
                    onAdminPaymentSearchChange = {},
                    onAdminPaymentStatusFilterChange = { filterSelected = it },
                    onRestoreCatalog = {},
                    onSaveService = { _, _ -> },
                    onDeleteService = {},
                    onUpdateOrderStatus = { _, _, _ -> },
                    onUpdatePaymentStatus = { _, status, _ -> updatedPaymentStatus = status },
                    onSaveAdvanceSettings = { pct, upi, _, _ ->
                        savedPct = pct
                        savedUpi = upi
                    },
                    onUpdateCustomer = { _, _, _, _, _ -> },
                    onSaveBusinessConfig = {},
                    onUpdateAdminPasscode = {},
                    onSignOutToSwitchAccount = {}
                )
            }
        }

        // Open Payment Management via Dashboard menu card
        composeRule.onNodeWithTag("admin_menu_payments").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_payment_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_upload_upi_qr_button").performScrollTo().assertIsDisplayed()

        // Update Advance % setting
        composeRule.onNodeWithTag("admin_advance_percentage_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("admin_advance_percentage_input").performTextInput("40")
        composeRule.onNodeWithTag("admin_save_payment_settings_button").performScrollTo().performClick()
        assertEquals(40, savedPct)
        assertEquals("studiopixy@okaxis", savedUpi)

        // Filter chip, inspect customer screenshot & verify pending manual UPI payment
        composeRule.onNodeWithTag("admin_payments_list")
            .performScrollToNode(hasTestTag("admin_payment_filters_row"))
        composeRule.onNodeWithTag("admin_payment_filters_row")
            .performScrollToNode(hasTestTag("admin_payment_filter_REFUNDED"))
        composeRule.onNodeWithTag("admin_payment_filter_REFUNDED").performScrollTo().performClick()
        assertEquals(PaymentStatus.REFUNDED, filterSelected)

        composeRule.onNodeWithTag("admin_payments_list")
            .performScrollToNode(hasTestTag("admin_payment_card_pay_adm_01"))
        composeRule.onNodeWithTag("admin_payment_screenshot_pay_adm_01").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_verify_payment_pay_adm_01").performScrollTo().performClick()
        assertEquals(PaymentStatus.ADVANCE_PAID, updatedPaymentStatus)
    }
}
