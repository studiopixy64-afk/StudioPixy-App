package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalStudioRepository
import com.example.data.PreferencesManager
import com.example.data.StudioDataSource
import com.example.data.model.BusinessConfig
import com.example.data.model.ServiceCategory
import com.example.data.model.StudioService
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.SignInFailure
import com.example.ui.auth.classifySignInFailure
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ServicesScreen
import com.example.ui.theme.StudioPixyTheme
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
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
class StudioAuthAndSyncTest {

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

    private class FakeSyncRepository(
        private val isAdmin: Boolean,
        private val delegate: LocalStudioRepository = LocalStudioRepository()
    ) : StudioDataSource by delegate {
        var seedCalls = 0
        var observeCalls = 0
        var failNextObserve = false
        val liveServices = MutableStateFlow<List<StudioService>>(emptyList())

        override suspend fun checkIsAdmin(): Boolean = isAdmin

        override suspend fun seedStarterServicesIfEmpty(): Result<Int> {
            seedCalls += 1
            return Result.success(0)
        }

        override fun observeServices(): Flow<List<StudioService>> = flow {
            observeCalls += 1
            if (failNextObserve) {
                failNextObserve = false
                throw IllegalStateException("Temporary Firestore network failure")
            }
            liveServices.collect { emit(it) }
        }
    }

    @Test
    fun `app root without signed in user shows auth screen and never enters guest mode`() {
        FirebaseApp.clearInstancesForTest()

        composeRule.setContent {
            StudioPixyTheme {
                StudioPixyAppRoot(auth = null)
            }
        }

        composeRule.mainClock.advanceTimeBy(700L)
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("auth_screen_root").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("auth_screen_root").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsEnabled()
        composeRule.onNodeWithTag("home_admin_button").assertDoesNotExist()
    }

    @Test
    fun `auth screen with firebaseUnavailable shows error banner and disables sign in`() {
        composeRule.setContent {
            StudioPixyTheme {
                AuthScreen(
                    onAuthSuccess = {},
                    firebaseUnavailable = true
                )
            }
        }

        composeRule.onNodeWithTag("auth_screen_root").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_error_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsNotEnabled()
    }

    @Test
    fun `customer viewmodel never calls seedStarterServicesIfEmpty while admin viewmodel does`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesManager(context)

        val customerRepo = FakeSyncRepository(isAdmin = false)
        val customerVm = StudioViewModel(
            repository = customerRepo,
            preferences = prefs,
            currentUserId = "customer_uid_1",
            currentUserName = "Customer",
            currentUserEmail = "customer@example.com"
        )
        advanceUntilIdle()
        assertFalse(customerVm.isAdminUser.value)
        assertEquals(0, customerRepo.seedCalls)

        val adminRepo = FakeSyncRepository(isAdmin = true)
        val adminVm = StudioViewModel(
            repository = adminRepo,
            preferences = prefs,
            currentUserId = "admin_uid_1",
            currentUserName = "Studio Admin",
            currentUserEmail = "studiopixy64@gmail.com"
        )
        advanceUntilIdle()
        assertTrue(adminVm.isAdminUser.value)
        assertEquals(1, adminRepo.seedCalls)
    }

    @Test
    fun `servicesState recovers after Firestore error on refreshServices and reflects live price updates`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = FakeSyncRepository(isAdmin = false).apply {
            failNextObserve = true
        }
        val vm = StudioViewModel(
            repository = repo,
            preferences = PreferencesManager(context),
            currentUserId = "customer_uid_2",
            currentUserName = "Customer",
            currentUserEmail = "customer@example.com"
        )

        val servicesJob = launch { vm.servicesState.collect {} }
        val filteredJob = launch { vm.filteredServices.collect {} }
        advanceUntilIdle()

        val errState = vm.servicesState.value
        assertTrue(errState is UiState.Error)
        assertEquals(1, repo.observeCalls)

        // Simulate Firestore returning updated frame_5x7 (priceInr = 200) and an inactive item
        repo.liveServices.value = listOf(
            StudioService(
                id = "frame_5x7",
                name = "5x7 Photo Frame",
                category = ServiceCategory.PHOTO_FRAMES.name,
                priceInr = 200L,
                imageKey = "https://example.com/frame_5x7_v2.jpg",
                popular = true,
                active = true
            ),
            StudioService(
                id = "hidden_frame",
                name = "Hidden Frame",
                category = ServiceCategory.PHOTO_FRAMES.name,
                priceInr = 999L,
                active = false
            )
        )
        vm.refreshServices()
        advanceUntilIdle()

        assertEquals(2, repo.observeCalls)
        val successState = vm.servicesState.value as UiState.Success
        assertEquals(2, successState.data.size)
        assertEquals(200L, successState.data.first { it.id == "frame_5x7" }.priceInr)
        assertEquals("https://example.com/frame_5x7_v2.jpg", successState.data.first { it.id == "frame_5x7" }.imageKey)

        // Customer filteredServices excludes inactive products
        assertEquals(1, vm.filteredServices.value.size)
        assertEquals("frame_5x7", vm.filteredServices.value.first().id)

        servicesJob.cancel()
        filteredJob.cancel()
    }

    @Test
    fun `home screen shows error card with retry instead of static starter fallback on error`() {
        var retried = false
        composeRule.setContent {
            StudioPixyTheme {
                HomeScreen(
                    servicesState = UiState.Error("Network unavailable"),
                    businessConfig = BusinessConfig(),
                    hindiMode = false,
                    cartCount = 0,
                    onToggleHindiMode = {},
                    onOpenCart = {},
                    onOpenAdmin = {},
                    onSelectCategory = {},
                    onOrderService = {},
                    onAddToCart = {},
                    onOpenStudioTab = {},
                    onRetryServices = { retried = true }
                )
            }
        }

        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_services_error_card"))
        composeRule.onNodeWithTag("home_services_error_card").assertIsDisplayed()
        composeRule.onNodeWithText("Network unavailable").assertIsDisplayed()
        composeRule.onNodeWithTag("home_services_retry_button").performScrollTo().performClick()
        assertTrue(retried)
    }

    @Test
    fun `services screen shows error state with retry and triggers callback`() {
        var retried = false
        composeRule.setContent {
            StudioPixyTheme {
                ServicesScreen(
                    servicesState = UiState.Error("Firestore timeout"),
                    filteredServices = emptyList(),
                    searchQuery = "",
                    selectedCategory = null,
                    hindiMode = false,
                    onSearchQueryChange = {},
                    onSelectCategory = {},
                    onAddToCart = {},
                    onOrderService = {},
                    onRetryServices = { retried = true }
                )
            }
        }

        composeRule.onNodeWithTag("services_error_state").assertIsDisplayed()
        composeRule.onNodeWithText("Firestore timeout").assertIsDisplayed()
        composeRule.onNodeWithTag("services_retry_button").performClick()
        assertTrue(retried)
    }

    @Test
    fun `default_web_client_id is bundled from google-services json`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val webClientId = context.getString(R.string.default_web_client_id)
        assertEquals(
            "472334771076-9ltuvtp4qmf01hrgu55e22sbdegq229v.apps.googleusercontent.com",
            webClientId
        )
    }

    @Test
    fun `classifySignInFailure surfaces SHA-1 or Firebase errors instead of treating all failures as user cancellation`() {
        val plainCancel = GetCredentialCancellationException("activity is cancelled by the user.")
        assertTrue(classifySignInFailure(plainCancel) is SignInFailure.Cancelled)

        val devConfigCancel = GetCredentialCancellationException("[28444] Developer console is not set up correctly.")
        val devResult = classifySignInFailure(devConfigCancel) as SignInFailure.Error
        assertTrue(devResult.message.contains("28444"))
        assertTrue(devResult.message.contains("SHA-1/SHA-256"))

        val noCred = NoCredentialException("No credentials available")
        val noCredResult = classifySignInFailure(noCred) as SignInFailure.Error
        assertTrue(noCredResult.message.contains("SHA-1"))

        val authDisabled = FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", "Disabled")
        val authResult = classifySignInFailure(authDisabled) as SignInFailure.Error
        assertTrue(authResult.message.contains("ERROR_OPERATION_NOT_ALLOWED"))
    }
}
