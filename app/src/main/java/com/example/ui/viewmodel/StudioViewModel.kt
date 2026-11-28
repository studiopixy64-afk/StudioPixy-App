package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DefaultStudioSeed
import com.example.data.PreferencesManager
import com.example.data.StudioDataSource
import com.example.data.model.AdminOrderSummary
import com.example.data.model.AdminPaymentSummary
import com.example.data.model.BusinessConfig
import com.example.data.model.CartItem
import com.example.data.model.CustomerProfile
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStage
import com.example.data.model.PaymentStatus
import com.example.data.model.ServiceCategory
import com.example.data.model.StudioOrder
import com.example.data.model.StudioPayment
import com.example.data.model.StudioReview
import com.example.data.model.StudioService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface StudioEvent {
    data class ShowMessage(val message: String) : StudioEvent
    data class LaunchWhatsAppOrder(val phoneNumber: String, val message: String) : StudioEvent
}

class StudioViewModel(
    private val repository: StudioDataSource,
    private val preferences: PreferencesManager,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String
) : ViewModel() {

    private val _events = MutableSharedFlow<StudioEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<StudioEvent> = _events.asSharedFlow()

    private val _isAdminUser = MutableStateFlow(false)
    val isAdminUser: StateFlow<Boolean> = _isAdminUser.asStateFlow()

    private val _isAdminUnlocked = MutableStateFlow(false)
    val isAdminUnlocked: StateFlow<Boolean> = _isAdminUnlocked.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<ServiceCategory?>(null)
    val selectedCategory: StateFlow<ServiceCategory?> = _selectedCategory.asStateFlow()

    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    private val _isActionLoading = MutableStateFlow(false)
    val isActionLoading: StateFlow<Boolean> = _isActionLoading.asStateFlow()

    private val _activeCheckoutOrderId = MutableStateFlow<String?>(null)
    val activeCheckoutOrderId: StateFlow<String?> = _activeCheckoutOrderId.asStateFlow()

    val hindiFriendlyMode: StateFlow<Boolean> = preferences.hindiFriendlyMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val adminPasscode: StateFlow<String> = preferences.adminPasscode
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            DefaultStudioSeed.DEFAULT_ADMIN_PASSCODE
        )

    private val _servicesRefreshTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val servicesState: StateFlow<UiState<List<StudioService>>> = _servicesRefreshTrigger
        .flatMapLatest { attempt ->
            flow {
                if (attempt > 0) {
                    emit(UiState.Loading)
                }
                emitAll(
                    repository.observeServices()
                        .map<List<StudioService>, UiState<List<StudioService>>> { UiState.Success(it) }
                        .retryWhen { cause, retryAttempt ->
                            val firestoreError = generateSequence(cause) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && cause is CancellationException) throw cause
                            val isTransient = firestoreError?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                                firestoreError?.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
                                firestoreError?.code == FirebaseFirestoreException.Code.ABORTED ||
                                firestoreError?.code == FirebaseFirestoreException.Code.INTERNAL
                            if (isTransient && retryAttempt < 3L) {
                                Log.w(TAG, "Transient Firestore error observing services (attempt ${retryAttempt + 1}), retrying...", firestoreError)
                                delay(1500L * (retryAttempt + 1L))
                                true
                            } else {
                                false
                            }
                        }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val root = firestoreError ?: error
                            Log.w(TAG, "Error observing services", root)
                            emit(UiState.Error(root.message ?: "Unable to load studio services"))
                        }
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun refreshServices() {
        _servicesRefreshTrigger.update { it + 1 }
    }

    val filteredServices: StateFlow<List<StudioService>> = combine(
        servicesState,
        _searchQuery,
        _selectedCategory
    ) { state, query, category ->
        val all = (state as? UiState.Success)?.data ?: emptyList()
        val q = query.trim().lowercase()
        all.filter { service ->
            val matchesCat = category == null || service.categoryEnum == category
            val matchesQuery = q.isBlank() ||
                service.name.lowercase().contains(q) ||
                service.nameHindi.lowercase().contains(q) ||
                service.description.lowercase().contains(q) ||
                service.availableSizes.lowercase().contains(q)
            service.active && matchesCat && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val businessConfig: StateFlow<BusinessConfig> = repository.observeBusinessConfig()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing business config", firestoreError ?: error)
            emit(DefaultStudioSeed.defaultBusinessConfig)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            DefaultStudioSeed.defaultBusinessConfig
        )

    val myOrdersState: StateFlow<UiState<List<StudioOrder>>> = repository.observeMyOrders(currentUserId)
        .map<List<StudioOrder>, UiState<List<StudioOrder>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing my orders", root)
            emit(UiState.Error(root.message ?: "Unable to load your orders"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myPaymentsState: StateFlow<UiState<List<StudioPayment>>> = repository.observeMyPayments(currentUserId)
        .map<List<StudioPayment>, UiState<List<StudioPayment>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing my payments", root)
            emit(UiState.Error(root.message ?: "Unable to load your payments"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val reviewsState: StateFlow<UiState<List<StudioReview>>> = repository.observeReviews()
        .map<List<StudioReview>, UiState<List<StudioReview>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing reviews", root)
            emit(UiState.Error(root.message ?: "Unable to load reviews"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _adminOrdersState = MutableStateFlow<UiState<List<StudioOrder>>>(UiState.Loading)
    val adminOrdersState: StateFlow<UiState<List<StudioOrder>>> = _adminOrdersState.asStateFlow()

    private val _adminOrderSearchQuery = MutableStateFlow("")
    val adminOrderSearchQuery: StateFlow<String> = _adminOrderSearchQuery.asStateFlow()

    private val _adminOrderStatusFilter = MutableStateFlow<OrderStatus?>(null)
    val adminOrderStatusFilter: StateFlow<OrderStatus?> = _adminOrderStatusFilter.asStateFlow()

    val adminOrderSummary: StateFlow<AdminOrderSummary> = _adminOrdersState
        .map { state ->
            when (state) {
                is UiState.Success -> AdminOrderSummary.fromOrders(state.data)
                else -> AdminOrderSummary()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdminOrderSummary())

    val filteredAdminOrders: StateFlow<List<StudioOrder>> = combine(
        _adminOrdersState,
        _adminOrderSearchQuery,
        _adminOrderStatusFilter
    ) { state, query, statusFilter ->
        val orders = (state as? UiState.Success)?.data ?: emptyList()
        orders.filter { order ->
            val matchesStatus = statusFilter == null || order.statusEnum == statusFilter
            val matchesQuery = order.matchesSearch(query)
            matchesStatus && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _adminPaymentsState = MutableStateFlow<UiState<List<StudioPayment>>>(UiState.Loading)
    val adminPaymentsState: StateFlow<UiState<List<StudioPayment>>> = _adminPaymentsState.asStateFlow()

    private val _adminPaymentSearchQuery = MutableStateFlow("")
    val adminPaymentSearchQuery: StateFlow<String> = _adminPaymentSearchQuery.asStateFlow()

    private val _adminPaymentStatusFilter = MutableStateFlow<PaymentStatus?>(null)
    val adminPaymentStatusFilter: StateFlow<PaymentStatus?> = _adminPaymentStatusFilter.asStateFlow()

    val adminPaymentSummary: StateFlow<AdminPaymentSummary> = combine(
        _adminPaymentsState,
        _adminOrdersState
    ) { payState, orderState ->
        val payments = (payState as? UiState.Success)?.data ?: emptyList()
        val orders = (orderState as? UiState.Success)?.data ?: emptyList()
        AdminPaymentSummary.from(payments, orders)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdminPaymentSummary())

    val filteredAdminPayments: StateFlow<List<StudioPayment>> = combine(
        _adminPaymentsState,
        _adminPaymentSearchQuery,
        _adminPaymentStatusFilter
    ) { state, query, statusFilter ->
        val payments = (state as? UiState.Success)?.data ?: emptyList()
        payments.filter { payment ->
            val matchesStatus = statusFilter == null || payment.statusEnum == statusFilter
            val matchesQuery = payment.matchesSearch(query)
            matchesStatus && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _adminCustomersState = MutableStateFlow<UiState<List<CustomerProfile>>>(UiState.Loading)
    val adminCustomersState: StateFlow<UiState<List<CustomerProfile>>> = _adminCustomersState.asStateFlow()

    private var adminObserversStarted = false

    init {
        viewModelScope.launch {
            val isAdmin = repository.checkIsAdmin()
            _isAdminUser.value = isAdmin
            if (isAdmin) {
                startAdminStreams()
                repository.seedStarterServicesIfEmpty()
                viewModelScope.launch {
                    val alreadySeeded = try {
                        preferences.mugStarterSeeded.first()
                    } catch (_: Exception) {
                        false
                    }
                    if (!alreadySeeded) {
                        val mugSeedRes = repository.seedMissingMugStartersIfNeeded()
                        if (mugSeedRes.isSuccess) {
                            preferences.setMugStarterSeeded(true)
                        }
                    }
                }
            } else {
                _adminOrdersState.value = UiState.Error(
                    "Admin Google account (${DefaultStudioSeed.ADMIN_EMAIL}) required to view all customer orders."
                )
                _adminPaymentsState.value = UiState.Error(
                    "Admin Google account (${DefaultStudioSeed.ADMIN_EMAIL}) required to manage all payments."
                )
                _adminCustomersState.value = UiState.Error(
                    "Admin Google account (${DefaultStudioSeed.ADMIN_EMAIL}) required to view customer records."
                )
            }
        }
    }

    private fun startAdminStreams() {
        if (adminObserversStarted) return
        adminObserversStarted = true

        viewModelScope.launch {
            repository.observeAllOrdersAdmin()
                .map<List<StudioOrder>, UiState<List<StudioOrder>>> { UiState.Success(it) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(UiState.Error((fsErr ?: error).message ?: "Failed to load orders"))
                }
                .collect { _adminOrdersState.value = it }
        }

        viewModelScope.launch {
            repository.observeAllPaymentsAdmin()
                .map<List<StudioPayment>, UiState<List<StudioPayment>>> { UiState.Success(it) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(UiState.Error((fsErr ?: error).message ?: "Failed to load payments"))
                }
                .collect { _adminPaymentsState.value = it }
        }

        viewModelScope.launch {
            repository.observeCustomersAdmin()
                .map<List<CustomerProfile>, UiState<List<CustomerProfile>>> { UiState.Success(it) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(UiState.Error((fsErr ?: error).message ?: "Failed to load customers"))
                }
                .collect { _adminCustomersState.value = it }
        }
    }

    fun toggleHindiMode() {
        viewModelScope.launch {
            preferences.setHindiFriendlyMode(!hindiFriendlyMode.value)
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: ServiceCategory?) {
        _selectedCategory.value = category
    }

    // --- CART MANAGEMENT ---
    fun addToCart(service: StudioService, quantity: Int = 1) {
        val addQty = quantity.coerceIn(1, 500)
        _cartItems.update { list ->
            val existing = list.find { it.service.id == service.id && it.service.name == service.name }
            if (existing != null) {
                list.map {
                    if (it.service.id == service.id && it.service.name == service.name) {
                        it.copy(quantity = (it.quantity + addQty).coerceAtMost(500))
                    } else it
                }
            } else {
                list + CartItem(service = service, quantity = addQty)
            }
        }
        _events.tryEmit(StudioEvent.ShowMessage("${service.name} added to cart"))
    }

    fun updateCartQuantity(serviceId: String, newQuantity: Int) {
        if (newQuantity <= 0) {
            removeFromCart(serviceId)
            return
        }
        _cartItems.update { list ->
            list.map {
                if (it.service.id == serviceId) it.copy(quantity = newQuantity.coerceAtMost(500)) else it
            }
        }
    }

    fun removeFromCart(serviceId: String) {
        _cartItems.update { list -> list.filterNot { it.service.id == serviceId } }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
    }

    // --- ORDER PLACEMENT & WHATSAPP ---
    fun placeOrderAndLaunchWhatsApp(
        customerName: String,
        customerPhone: String,
        deliveryDetails: String = "",
        requirements: String,
        items: List<CartItem>,
        clearCartOnSuccess: Boolean,
        paymentMethod: PaymentMethod = PaymentMethod.UPI_QR,
        payFullAmount: Boolean = false,
        launchWhatsApp: Boolean = true,
        openPaymentAfterOrder: Boolean = false,
        buildMessage: (orderId: String, items: List<CartItem>) -> String,
        onComplete: (StudioOrder) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val result = repository.placeOrder(
                customerName = customerName,
                customerPhone = customerPhone,
                deliveryDetails = deliveryDetails,
                requirements = requirements,
                cartItems = items,
                paymentMethod = paymentMethod,
                payFullAmount = payFullAmount,
                advancePercentageOverride = businessConfig.value.advancePercentageInt
            )
            _isActionLoading.value = false
            result.onSuccess { savedOrder ->
                if (clearCartOnSuccess) {
                    clearCart()
                }
                if (openPaymentAfterOrder) {
                    _activeCheckoutOrderId.value = savedOrder.id
                }
                if (launchWhatsApp) {
                    val msg = buildMessage(savedOrder.id, items)
                    _events.tryEmit(
                        StudioEvent.LaunchWhatsAppOrder(
                            phoneNumber = businessConfig.value.whatsappNumber,
                            message = msg
                        )
                    )
                    _events.tryEmit(StudioEvent.ShowMessage("Order #${savedOrder.id} saved! Opening WhatsApp..."))
                } else {
                    _events.tryEmit(StudioEvent.ShowMessage("Order #${savedOrder.id} saved! Complete payment below."))
                }
                onComplete(savedOrder)
            }.onFailure { err ->
                _events.tryEmit(StudioEvent.ShowMessage(err.localizedMessage ?: "Failed to place order"))
            }
        }
    }

    // --- CUSTOMER PAYMENTS ---
    fun openOrderPayment(orderId: String) {
        _activeCheckoutOrderId.value = orderId
    }

    fun closeOrderPayment() {
        _activeCheckoutOrderId.value = null
    }

    fun submitManualUpiForOrder(
        order: StudioOrder,
        existingPendingPayment: StudioPayment?,
        stage: PaymentStage,
        amountInr: Long,
        upiApp: String,
        upiReference: String,
        screenshotUrl: String = ""
    ) {
        viewModelScope.launch {
            val cleanRef = upiReference.trim()
            if (cleanRef.length < 6) {
                _events.tryEmit(StudioEvent.ShowMessage("Enter a valid 6+ character UPI Transaction ID / UTR"))
                return@launch
            }
            _isActionLoading.value = true
            val targetPaymentIdResult = if (
                existingPendingPayment != null &&
                existingPendingPayment.statusEnum == PaymentStatus.PENDING &&
                existingPendingPayment.amountInr == amountInr
            ) {
                Result.success(existingPendingPayment.id)
            } else {
                repository.createPaymentForOrder(
                    order = order,
                    method = PaymentMethod.UPI_QR,
                    stage = stage,
                    amountInr = amountInr
                ).map { it.id }
            }

            val finalResult = targetPaymentIdResult.fold(
                onSuccess = { payId ->
                    repository.submitManualUpiReference(
                        paymentId = payId,
                        upiApp = upiApp,
                        upiReference = cleanRef,
                        screenshotUrl = screenshotUrl
                    )
                },
                onFailure = { Result.failure(it) }
            )
            _isActionLoading.value = false
            finalResult.onSuccess {
                _events.tryEmit(
                    StudioEvent.ShowMessage("Payment proof submitted! Status stays Pending until Studio Admin verifies it.")
                )
            }.onFailure { err ->
                _events.tryEmit(StudioEvent.ShowMessage(err.localizedMessage ?: "Failed to save payment proof"))
            }
        }
    }

    fun requestCashForOrder(
        order: StudioOrder,
        existingPendingPayment: StudioPayment?,
        stage: PaymentStage,
        amountInr: Long
    ) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val result = if (
                existingPendingPayment != null &&
                existingPendingPayment.statusEnum == PaymentStatus.PENDING &&
                existingPendingPayment.amountInr == amountInr
            ) {
                repository.markCashPaymentRequested(existingPendingPayment.id)
            } else {
                repository.createPaymentForOrder(
                    order = order,
                    method = PaymentMethod.CASH,
                    stage = stage,
                    amountInr = amountInr
                ).map { }
            }
            _isActionLoading.value = false
            result.onSuccess {
                _events.tryEmit(
                    StudioEvent.ShowMessage("Cash payment request recorded (Pending Studio confirmation).")
                )
            }.onFailure { err ->
                _events.tryEmit(StudioEvent.ShowMessage(err.localizedMessage ?: "Failed to save cash payment"))
            }
        }
    }

    // --- REVIEWS ---
    fun submitReview(authorName: String, rating: Int, serviceUsed: String, comment: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val res = repository.submitReview(authorName, rating, serviceUsed, comment)
            _isActionLoading.value = false
            res.onSuccess {
                _events.tryEmit(StudioEvent.ShowMessage("Thank you for reviewing Studio Pixy!"))
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(StudioEvent.ShowMessage(err.localizedMessage ?: "Unable to submit review"))
            }
        }
    }

    // --- ADMIN GATE & ACTIONS ---
    fun updateAdminOrderSearchQuery(query: String) {
        _adminOrderSearchQuery.value = query
    }

    fun selectAdminOrderStatusFilter(status: OrderStatus?) {
        _adminOrderStatusFilter.value = status
    }

    fun updateAdminPaymentSearchQuery(query: String) {
        _adminPaymentSearchQuery.value = query
    }

    fun selectAdminPaymentStatusFilter(status: PaymentStatus?) {
        _adminPaymentStatusFilter.value = status
    }

    fun verifyAdminPasscode(input: String): Boolean {
        val matches = input.trim() == adminPasscode.value
        if (matches) {
            _isAdminUnlocked.value = true
            if (_isAdminUser.value) {
                startAdminStreams()
            } else {
                viewModelScope.launch {
                    val isAdmin = repository.checkIsAdmin()
                    _isAdminUser.value = isAdmin
                    if (isAdmin) {
                        startAdminStreams()
                    }
                }
            }
        }
        return matches
    }

    fun lockAdminPanel() {
        _isAdminUnlocked.value = false
    }

    fun updateAdminPasscode(newPasscode: String) {
        viewModelScope.launch {
            if (newPasscode.trim().length < 4) {
                _events.tryEmit(StudioEvent.ShowMessage("Passcode must be at least 4 characters"))
                return@launch
            }
            preferences.setAdminPasscode(newPasscode)
            _events.tryEmit(StudioEvent.ShowMessage("Admin passcode updated"))
        }
    }

    fun restoreStarterCatalog() {
        viewModelScope.launch {
            _isActionLoading.value = true
            val res = repository.forceRestoreStarterServices()
            _isActionLoading.value = false
            res.onSuccess { count ->
                _events.tryEmit(StudioEvent.ShowMessage("Initialized $count studio services in Firestore"))
            }.onFailure { err ->
                _events.tryEmit(StudioEvent.ShowMessage(err.localizedMessage ?: "Admin access required to seed catalog"))
            }
        }
    }

    fun saveService(service: StudioService, onDone: () -> Unit) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val res = repository.saveService(service)
            _isActionLoading.value = false
            res.onSuccess {
                _events.tryEmit(StudioEvent.ShowMessage("Saved '${service.name}'"))
                onDone()
            }.onFailure { err ->
                _events.tryEmit(StudioEvent.ShowMessage(err.localizedMessage ?: "Failed to save service"))
            }
        }
    }

    fun deleteService(service: StudioService) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val res = repository.deleteService(service.id)
            _isActionLoading.value = false
            res.onSuccess {
                _events.tryEmit(StudioEvent.ShowMessage("Deleted '${service.name}'"))
            }.onFailure { err ->
                _events.tryEmit(StudioEvent.ShowMessage(err.localizedMessage ?: "Failed to delete service"))
            }
        }
    }

    fun saveBusinessConfig(config: BusinessConfig) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val res = repository.saveBusinessConfig(config)
            _isActionLoading.value = false
            res.onSuccess {
                _events.tryEmit(StudioEvent.ShowMessage("Studio contact & payment settings updated!"))
            }.onFailure { err ->
                _events.tryEmit(StudioEvent.ShowMessage(err.localizedMessage ?: "Failed to update business settings"))
            }
        }
    }

    fun updateAdvanceSettings(
        advancePercentage: Int,
        upiId: String,
        upiPayeeName: String,
        upiQrImageUrl: String = businessConfig.value.upiQrImageUrl
    ) {
        val current = businessConfig.value
        val updated = current.copy(
            advancePercentage = advancePercentage.coerceIn(0, 100).toLong(),
            upiId = upiId.trim().ifBlank { current.upiId },
            upiPayeeName = upiPayeeName.trim().ifBlank { current.upiPayeeName },
            upiQrImageUrl = upiQrImageUrl.take(250_000)
        )
        saveBusinessConfig(updated)
    }

    fun updateOrderStatus(orderId: String, status: OrderStatus, adminNotes: String) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val res = repository.updateOrderStatus(orderId, status, adminNotes)
            _isActionLoading.value = false
            res.onSuccess {
                _events.tryEmit(StudioEvent.ShowMessage("Order #$orderId marked ${status.displayName}"))
            }.onFailure { err ->
                _events.tryEmit(StudioEvent.ShowMessage(err.localizedMessage ?: "Failed to update order"))
            }
        }
    }

    fun updateAdminPaymentStatus(paymentId: String, status: PaymentStatus, adminNotes: String) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val res = repository.updatePaymentStatusAdmin(paymentId, status, adminNotes)
            _isActionLoading.value = false
            res.onSuccess {
                _events.tryEmit(StudioEvent.ShowMessage("Payment marked ${status.displayName}"))
            }.onFailure { err ->
                _events.tryEmit(StudioEvent.ShowMessage(err.localizedMessage ?: "Failed to update payment status"))
            }
        }
    }

    fun updateCustomer(customerId: String, displayName: String, phone: String, notes: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isActionLoading.value = true
            val res = repository.updateCustomerAdmin(customerId, displayName, phone, notes)
            _isActionLoading.value = false
            res.onSuccess {
                _events.tryEmit(StudioEvent.ShowMessage("Customer details updated"))
                onDone()
            }.onFailure { err ->
                _events.tryEmit(StudioEvent.ShowMessage(err.localizedMessage ?: "Failed to update customer"))
            }
        }
    }

    private companion object {
        const val TAG = "StudioViewModel"
    }
}
