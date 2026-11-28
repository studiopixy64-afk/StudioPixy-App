package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
import com.example.data.model.BusinessConfig
import com.example.data.model.ServiceCategory
import com.example.data.model.StudioService
import com.example.ui.components.ServiceOrderBottomSheet
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProductPreviewScreen
import com.example.ui.screens.ServicesScreen
import com.example.ui.theme.StudioPixyTheme
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.UiState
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
import org.junit.Assert.assertFalse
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
class ProductPreviewAndMugTest {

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
    fun `starter catalog preserves all 27 original products and adds mug printing category`() {
        val starter = DefaultStudioSeed.starterServices()
        assertEquals(30, starter.size)
        val ids = starter.map { it.first }.toSet()
        assertTrue(ids.contains("frame_4x6"))
        assertTrue(ids.contains("passport_standard"))
        assertTrue(ids.contains("photo_wedding"))
        assertTrue(ids.contains("print_restoration"))
        assertTrue(ids.contains("mug_classic_photo"))
        assertTrue(ids.contains("mug_magic_heat"))
        assertTrue(ids.contains("mug_couple_combo"))

        val mugs = starter.map { it.second }.filter { it.categoryEnum == ServiceCategory.MUG_PRINTING }
        assertEquals(3, mugs.size)
        assertTrue(mugs.all { it.parsedAvailableSizes().isNotEmpty() })
    }

    @Test
    fun `product preview displays image, name, price, available sizes, zoom controls, enlargement, and Order Now carries selected size`() {
        val sampleMug = StudioService(
            id = "mug_magic_heat",
            name = "Magic Heat-Reveal Photo Mug",
            nameHindi = "मैजिक फोटो मग",
            category = ServiceCategory.MUG_PRINTING.name,
            priceInr = 449L,
            unitLabel = "per mug",
            availableSizes = "11 oz Classic, 15 oz Large, Heart Handle",
            description = "Matte black heat-sensitive mug.",
            imageKey = "drawable:img_mug_printing",
            popular = true,
            active = true
        )

        var orderedService: StudioService? = null
        var orderedSize = ""

        composeRule.setContent {
            StudioPixyTheme {
                ProductPreviewScreen(
                    service = sampleMug,
                    hindiMode = false,
                    onBack = {},
                    onAddToCart = {},
                    onOrderNow = { svc, size ->
                        orderedService = svc
                        orderedSize = size
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("product_preview_image").assertIsDisplayed()
        composeRule.onNodeWithTag("product_preview_name").performScrollTo().assertTextContains("Magic Heat-Reveal Photo Mug")
        composeRule.onNodeWithTag("product_preview_price").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("product_preview_sizes_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("preview_size_chip_0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("preview_size_chip_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("preview_size_chip_2").performScrollTo().assertIsDisplayed()

        // Zoom controls increase zoom and reset back to 100%
        composeRule.onNodeWithTag("product_preview_zoom_badge").assertTextContains("100%")
        composeRule.onNodeWithTag("product_preview_zoom_in_button").performClick()
        composeRule.onNodeWithTag("product_preview_zoom_badge").assertTextContains("150%")
        composeRule.onNodeWithTag("product_preview_zoom_reset_button").performClick()
        composeRule.onNodeWithTag("product_preview_zoom_badge").assertTextContains("100%")

        // Enlarge toggles full-screen viewer overlay and exits cleanly
        composeRule.onNodeWithTag("product_preview_enlarge_button").performClick()
        composeRule.onNodeWithTag("product_preview_enlarged_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("enlarged_order_now_button").assertIsDisplayed()
        composeRule.onNodeWithTag("product_preview_enlarge_button").performClick()

        // Select second size and tap Order Now
        composeRule.onNodeWithTag("preview_size_chip_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("product_preview_order_now_button").performClick()

        assertEquals("mug_magic_heat", orderedService?.id)
        assertEquals("15 oz Large", orderedSize)
    }

    @Test
    fun `order bottom sheet carries selected size from preview into requirements on submit`() {
        val sampleMug = StudioService(
            id = "mug_classic_photo",
            name = "Classic Ceramic Photo Mug",
            category = ServiceCategory.MUG_PRINTING.name,
            priceInr = 299L,
            unitLabel = "per mug",
            availableSizes = "11 oz Classic, 15 oz Large",
            imageKey = "drawable:img_mug_printing"
        )
        var capturedRequirements = ""

        composeRule.setContent {
            StudioPixyTheme {
                ServiceOrderBottomSheet(
                    service = sampleMug,
                    defaultCustomerName = "Riya Sharma",
                    advancePercentage = 30,
                    initialSelectedSize = "15 oz Large",
                    hindiMode = false,
                    isSubmitting = false,
                    onDismiss = {},
                    onAddToCart = {},
                    onConfirmWhatsAppOrder = { _, _, _, req, _, _, _, _, _ ->
                        capturedRequirements = req
                    }
                )
            }
        }

        composeRule.onNodeWithTag("order_customer_phone_input").performScrollTo().performTextInput("9876543210")
        composeRule.onNodeWithTag("sheet_save_pay_now_button").performScrollTo().performClick()
        assertEquals("Size: 15 oz Large", capturedRequirements)
    }

    @Test
    fun `tapping product card on ServicesScreen opens preview instead of skipping directly`() {
        val mug = DefaultStudioSeed.mugStarterServices().first().let { (id, svc) -> svc.copy(id = id) }
        var previewedFromServices: StudioService? = null

        composeRule.setContent {
            StudioPixyTheme {
                ServicesScreen(
                    servicesState = UiState.Success(listOf(mug)),
                    filteredServices = listOf(mug),
                    searchQuery = "",
                    selectedCategory = null,
                    hindiMode = false,
                    onSearchQueryChange = {},
                    onSelectCategory = {},
                    onAddToCart = {},
                    onOrderService = {},
                    onPreviewService = { previewedFromServices = it }
                )
            }
        }

        composeRule.onNodeWithTag("filter_chip_MUG_PRINTING").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("service_card_mug_classic_photo").performClick()
        assertEquals("mug_classic_photo", previewedFromServices?.id)
    }

    @Test
    fun `tapping product card on HomeScreen opens preview and displays Mug Printing category`() {
        val mug = DefaultStudioSeed.mugStarterServices().first().let { (id, svc) -> svc.copy(id = id) }
        var previewedFromHome: StudioService? = null

        composeRule.setContent {
            StudioPixyTheme {
                HomeScreen(
                    servicesState = UiState.Success(listOf(mug)),
                    businessConfig = BusinessConfig(),
                    hindiMode = false,
                    cartCount = 0,
                    onToggleHindiMode = {},
                    onOpenCart = {},
                    onOpenAdmin = {},
                    onSelectCategory = {},
                    onOrderService = {},
                    onPreviewService = { previewedFromHome = it },
                    onAddToCart = {},
                    onOpenStudioTab = {}
                )
            }
        }

        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_category_MUG_PRINTING"))
        composeRule.onNodeWithTag("home_category_MUG_PRINTING").assertIsDisplayed()

        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_mug_printing_section"))
        composeRule.onNodeWithTag("home_product_card_mug_classic_photo").performClick()
        assertEquals("mug_classic_photo", previewedFromHome?.id)
    }

    @Test
    fun `admin can add, edit, and delete mug printing product with custom sizes and uploaded image syncing live to customer catalog`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalStudioRepository()
        val vm = StudioViewModel(
            repository = repo,
            preferences = PreferencesManager(context),
            currentUserId = "admin_1",
            currentUserName = "Admin",
            currentUserEmail = DefaultStudioSeed.ADMIN_EMAIL
        )

        val jobs = listOf(
            launch { vm.servicesState.collect {} },
            launch { vm.filteredServices.collect {} }
        )
        advanceUntilIdle()

        val uploadedDataUrl = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/"
        val newMug = StudioService(
            name = "Gold Handle Travel Mug",
            nameHindi = "गोल्ड हैंडल ट्रैवल मग",
            category = ServiceCategory.MUG_PRINTING.name,
            priceInr = 599L,
            unitLabel = "per mug",
            availableSizes = "350 ml, 450 ml",
            imageKey = uploadedDataUrl,
            popular = true,
            active = true
        )
        var savedDone = false
        vm.saveService(newMug) { savedDone = true }
        advanceUntilIdle()
        assertTrue(savedDone)

        vm.selectCategory(ServiceCategory.MUG_PRINTING)
        advanceUntilIdle()

        val createdMug = vm.filteredServices.value.first { it.name == "Gold Handle Travel Mug" }
        assertEquals(599L, createdMug.priceInr)
        assertEquals("350 ml, 450 ml", createdMug.availableSizes)
        assertEquals(uploadedDataUrl, createdMug.imageKey)

        // Edit price and sizes
        vm.saveService(createdMug.copy(priceInr = 649L, availableSizes = "350 ml, 450 ml, Gift Box")) {}
        advanceUntilIdle()
        val updatedMug = repo.observeServices().first().first { it.id == createdMug.id }
        assertEquals(649L, updatedMug.priceInr)
        assertEquals("350 ml, 450 ml, Gift Box", updatedMug.availableSizes)

        // Delete mug
        vm.deleteService(updatedMug)
        advanceUntilIdle()
        assertFalse(repo.observeServices().first().any { it.id == createdMug.id })

        jobs.forEach { it.cancel() }
    }

    @Test
    fun `admin services tab creates mug product with availableSizes via editor dialog`() {
        var savedService: StudioService? = null

        composeRule.setContent {
            StudioPixyTheme {
                AdminScreen(
                    isAdminUser = true,
                    isAdminUnlocked = true,
                    currentUserEmail = DefaultStudioSeed.ADMIN_EMAIL,
                    servicesState = UiState.Success(emptyList()),
                    adminOrdersState = UiState.Success(emptyList()),
                    filteredAdminOrders = emptyList(),
                    adminOrderSummary = AdminOrderSummary(),
                    adminOrderSearchQuery = "",
                    adminOrderStatusFilter = null,
                    adminCustomersState = UiState.Success(emptyList()),
                    businessConfig = BusinessConfig(),
                    isActionLoading = false,
                    onVerifyPasscode = { true },
                    onLockAdmin = {},
                    onBack = {},
                    onAdminOrderSearchChange = {},
                    onAdminOrderStatusFilterChange = {},
                    onRestoreCatalog = {},
                    onSaveService = { svc, done ->
                        savedService = svc
                        done()
                    },
                    onDeleteService = {},
                    onUpdateOrderStatus = { _, _, _ -> },
                    onUpdateCustomer = { _, _, _, _, _ -> },
                    onSaveBusinessConfig = {},
                    onUpdateAdminPasscode = {},
                    onSignOutToSwitchAccount = {}
                )
            }
        }

        // Open Services & Prices tab (index 3)
        composeRule.onNodeWithTag("admin_tab_3").performClick()
        composeRule.onNodeWithTag("admin_filter_MUG_PRINTING").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_add_service_button").performClick()

        composeRule.onNodeWithTag("admin_editor_category_MUG_PRINTING").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_upload_service_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_service_name_input").performTextInput("Steel Photo Mug")
        composeRule.onNodeWithTag("admin_service_price_input").performTextClearance()
        composeRule.onNodeWithTag("admin_service_price_input").performTextInput("499")
        composeRule.onNodeWithTag("admin_service_sizes_input").performTextClearance()
        composeRule.onNodeWithTag("admin_service_sizes_input").performTextInput("12 oz, 16 oz")
        composeRule.onNodeWithTag("admin_save_service_button").performClick()

        assertEquals("Steel Photo Mug", savedService?.name)
        assertEquals(ServiceCategory.MUG_PRINTING.name, savedService?.category)
        assertEquals(499L, savedService?.priceInr)
        assertEquals("12 oz, 16 oz", savedService?.availableSizes)
        assertEquals("drawable:img_mug_printing", savedService?.imageKey)
    }
}
