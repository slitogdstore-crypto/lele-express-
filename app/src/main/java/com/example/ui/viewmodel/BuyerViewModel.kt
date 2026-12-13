package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocationHelper
import com.example.core.calculateDistanceKm
import com.example.core.calculateShippingFee
import com.example.core.estimateEtaMinutes
import com.example.core.toReadableIndonesianError
import com.example.data.model.AiTransferVerificationResult
import com.example.data.model.CartItem
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ProductCategory
import com.example.data.model.StoreConfig
import com.example.data.model.UiState
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.repository.AiTransferVerifier
import com.example.data.repository.StoreRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AiVerifyUiState {
    data object Idle : AiVerifyUiState
    data object Analyzing : AiVerifyUiState
    data class Verified(val result: AiTransferVerificationResult, val imageUri: Uri) : AiVerifyUiState
    data class Error(val message: String) : AiVerifyUiState
}

data class LocalAlertEvent(
    val id: Int,
    val title: String,
    val body: String
)

class BuyerViewModel(
    private val repository: StoreRepository,
    private val aiVerifier: AiTransferVerifier,
    val currentUserId: String,
    private val initialEmail: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow<ProductCategory?>(null)
    val selectedCategory: StateFlow<ProductCategory?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
    val cart: StateFlow<List<CartItem>> = _cart.asStateFlow()

    private val _aiVerifyState = MutableStateFlow<AiVerifyUiState>(AiVerifyUiState.Idle)
    val aiVerifyState: StateFlow<AiVerifyUiState> = _aiVerifyState.asStateFlow()

    private val _checkoutBusy = MutableStateFlow(false)
    val checkoutBusy: StateFlow<Boolean> = _checkoutBusy.asStateFlow()

    private val _gpsBusy = MutableStateFlow(false)
    val gpsBusy: StateFlow<Boolean> = _gpsBusy.asStateFlow()

    private val _buyerLocation = MutableStateFlow(-6.2615 to 106.8106)
    val buyerLocation: StateFlow<Pair<Double, Double>> = _buyerLocation.asStateFlow()

    private val _gpsAccuracyLabel = MutableStateFlow<String?>(null)
    val gpsAccuracyLabel: StateFlow<String?> = _gpsAccuracyLabel.asStateFlow()

    private val _isAdminAuthorized = MutableStateFlow(repository.isCurrentUserBootstrappedAdmin())
    val isAdminAuthorized: StateFlow<Boolean> = _isAdminAuthorized.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _localAlerts = MutableSharedFlow<LocalAlertEvent>(extraBufferCapacity = 8)
    val localAlerts: SharedFlow<LocalAlertEvent> = _localAlerts.asSharedFlow()

    private var lastOrderStates: Map<String, Pair<OrderStatus, Double>> = emptyMap()
    private var initialOrdersLoaded = false

    val storeConfig: StateFlow<StoreConfig> = repository.observeStoreConfig()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = StoreConfig(id = "main")
        )

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { profile ->
            if (profile != null && profile.latitude != 0.0 && profile.longitude != 0.0) {
                _buyerLocation.value = profile.latitude to profile.longitude
            }
            UiState.Success(profile)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).toReadableIndonesianError("Gagal memuat profil pembeli.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeAvailableProducts()
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).toReadableIndonesianError("Gagal memuat katalog produk.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val filteredProducts: StateFlow<UiState<List<Product>>> = combine(
        productsState,
        _selectedCategory,
        _searchQuery
    ) { state, category, query ->
        when (state) {
            is UiState.Success -> {
                val filtered = state.data.filter { product ->
                    val matchCat = category == null || product.categoryEnum() == category
                    val q = query.trim().lowercase()
                    val matchQuery = q.isEmpty() ||
                        product.name.lowercase().contains(q) ||
                        product.description.lowercase().contains(q)
                    matchCat && matchQuery
                }
                UiState.Success(filtered)
            }
            else -> state
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = UiState.Loading
    )

    val ordersState: StateFlow<UiState<List<Order>>> = repository.observeBuyerOrders(currentUserId)
        .map<List<Order>, UiState<List<Order>>> { orders ->
            detectOrderTransitions(orders)
            UiState.Success(orders)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).toReadableIndonesianError("Gagal memuat daftar pesanan.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val notificationsState: StateFlow<UiState<List<UserNotification>>> =
        repository.observeNotifications(currentUserId)
            .map<List<UserNotification>, UiState<List<UserNotification>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error((firestoreError ?: error).toReadableIndonesianError("Gagal memuat notifikasi.")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            val isAdmin = repository.checkIsAdmin(currentUserId)
            _isAdminAuthorized.value = isAdmin
            if (isAdmin) {
                repository.seedStarterStoreIfNeeded()
            }
        }
    }

    private fun detectOrderTransitions(orders: List<Order>) {
        if (!initialOrdersLoaded) {
            initialOrdersLoaded = true
            lastOrderStates = orders.associate { order ->
                val dist = calculateDistanceKm(order.courierLat, order.courierLng, order.buyerLat, order.buyerLng)
                order.id to (order.statusEnum() to dist)
            }
            return
        }
        orders.forEach { order ->
            val prev = lastOrderStates[order.id]
            val currentStatus = order.statusEnum()
            val currentDist = calculateDistanceKm(order.courierLat, order.courierLng, order.buyerLat, order.buyerLng)
            if (prev != null) {
                if (prev.first != currentStatus) {
                    val code = order.id.takeLast(6).uppercase()
                    val (title, body) = when (currentStatus) {
                        OrderStatus.TERKONFIRMASI ->
                            "Pesanan #$code Dikonfirmasi!" to "Pembayaran terverifikasi. Pesanan lele segar Anda segera diproses."
                        OrderStatus.DIPROSES ->
                            "Pesanan #$code Sedang Dikemas" to "Tim LeleKu Express sedang menyiapkan dan menimbang lele pesanan Anda."
                        OrderStatus.DIKIRIM ->
                            "Kurir Menuju Lokasi Anda!" to "${order.courierName} berangkat membawa pesanan #$code (estimasi ${estimateEtaMinutes(currentDist)} menit)."
                        OrderStatus.SELESAI ->
                            "Pesanan #$code Selesai" to "Terima kasih sudah berbelanja di LeleKu Express!"
                        OrderStatus.DIBATALKAN ->
                            "Pesanan #$code Dibatalkan" to "Pesanan telah dibatalkan."
                        else -> null to null
                    }
                    if (title != null && body != null) {
                        _localAlerts.tryEmit(LocalAlertEvent(order.id.hashCode(), title, body))
                    }
                } else if (currentStatus == OrderStatus.DIKIRIM && kotlin.math.abs(prev.second - currentDist) >= 0.4) {
                    val code = order.id.takeLast(6).uppercase()
                    _localAlerts.tryEmit(
                        LocalAlertEvent(
                            order.id.hashCode() + 1,
                            "Update Posisi Kurir #$code",
                            "Kurir kini berjarak $currentDist km dari titik antar (ETA ~${estimateEtaMinutes(currentDist)} menit)."
                        )
                    )
                }
            }
        }
        lastOrderStates = orders.associate { order ->
            val dist = calculateDistanceKm(order.courierLat, order.courierLng, order.buyerLat, order.buyerLng)
            order.id to (order.statusEnum() to dist)
        }
    }

    fun selectCategory(category: ProductCategory?) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun addToCart(product: Product) {
        if (product.stock <= 0L) {
            _toastMessage.tryEmit("Stok ${product.name} sedang habis.")
            return
        }
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == product.id }
        if (index >= 0) {
            val existing = current[index]
            if (existing.quantity >= product.stock) {
                _toastMessage.tryEmit("Maksimal stok tersedia (${product.stock}) tercapai.")
                return
            }
            current[index] = existing.copy(quantity = existing.quantity + 1)
        } else {
            current.add(CartItem(product = product, quantity = 1))
        }
        _cart.value = current
        _toastMessage.tryEmit("${product.name} ditambahkan ke keranjang")
    }

    fun updateCartQuantity(productId: String, delta: Int) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == productId }
        if (index < 0) return
        val item = current[index]
        val nextQty = item.quantity + delta
        if (nextQty <= 0) {
            current.removeAt(index)
        } else if (nextQty <= item.product.stock) {
            current[index] = item.copy(quantity = nextQty)
        } else {
            _toastMessage.tryEmit("Stok maksimal ${item.product.stock}.")
            return
        }
        _cart.value = current
    }

    fun clearCart() {
        _cart.value = emptyList()
    }

    fun resetAiVerification() {
        _aiVerifyState.value = AiVerifyUiState.Idle
    }

    fun setBuyerCoordinates(lat: Double, lng: Double, sourceLabel: String = "Pin Peta") {
        _buyerLocation.value = lat to lng
        _gpsAccuracyLabel.value = sourceLabel
    }

    fun fetchAccurateGpsLocation(context: Context) {
        viewModelScope.launch {
            _gpsBusy.value = true
            LocationHelper.fetchCurrentLocation(context)
                .onSuccess { coords ->
                    _buyerLocation.value = coords.latitude to coords.longitude
                    _gpsAccuracyLabel.value = "GPS Akurat (±${coords.accuracyMeters.toInt()} m)"
                    _toastMessage.tryEmit("Lokasi GPS akurat berhasil diperbarui.")
                }
                .onFailure { err ->
                    _toastMessage.tryEmit(err.localizedMessage ?: "Gagal mengambil koordinat GPS.")
                }
            _gpsBusy.value = false
        }
    }

    fun saveBuyerProfile(
        existing: UserProfile?,
        name: String,
        phone: String,
        address: String,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val (lat, lng) = _buyerLocation.value
            repository.saveUserProfile(
                existingProfile = existing,
                name = name,
                email = existing?.email?.ifBlank { initialEmail } ?: initialEmail,
                phone = phone,
                address = address,
                latitude = lat,
                longitude = lng
            ).onSuccess {
                _toastMessage.tryEmit("Profil pembeli berhasil disimpan.")
                onSaved()
            }.onFailure { e ->
                _toastMessage.tryEmit(e.toReadableIndonesianError("Gagal menyimpan profil."))
            }
        }
    }

    fun verifyTransferImage(
        context: Context,
        imageUri: Uri,
        expectedAmount: Long,
        paymentMethod: PaymentMethod
    ) {
        viewModelScope.launch {
            _aiVerifyState.value = AiVerifyUiState.Analyzing
            val config = storeConfig.value
            val targetInfo = if (paymentMethod == PaymentMethod.QRIS) {
                "QRIS ${config.qrisMerchantName}"
            } else {
                "${config.bankName} ${config.bankAccountNumber} a.n. ${config.bankAccountHolder}"
            }
            aiVerifier.verifyTransferProof(
                context = context,
                imageUri = imageUri,
                expectedAmount = expectedAmount,
                expectedMethodLabel = paymentMethod.label,
                targetAccountInfo = targetInfo
            ).onSuccess { result ->
                _aiVerifyState.value = AiVerifyUiState.Verified(result, imageUri)
            }.onFailure { err ->
                Log.e(TAG, "AI proof verification failed", err)
                _aiVerifyState.value = AiVerifyUiState.Error(
                    err.localizedMessage ?: "Verifikasi AI gagal. Pastikan gambar jelas & koneksi stabil."
                )
            }
        }
    }

    fun computeShippingSummary(): Triple<Double, Long, Boolean> {
        val config = storeConfig.value
        val (lat, lng) = _buyerLocation.value
        val distKm = calculateDistanceKm(config.storeLat, config.storeLng, lat, lng)
        val fee = calculateShippingFee(distKm, config.baseShippingFee, config.shippingFeePerKm)
        val withinRange = distKm <= config.maxDeliveryKm
        return Triple(distKm, fee, withinRange)
    }

    fun placeOrder(
        profile: UserProfile,
        paymentMethod: PaymentMethod,
        deliveryAddress: String,
        notes: String,
        onSuccess: (orderId: String, autoConfirmed: Boolean) -> Unit
    ) {
        val currentCart = _cart.value
        if (currentCart.isEmpty()) {
            _toastMessage.tryEmit("Keranjang masih kosong.")
            return
        }
        val (distKm, shippingFee, withinRange) = computeShippingSummary()
        if (paymentMethod == PaymentMethod.COD && !withinRange) {
            _toastMessage.tryEmit("Jarak lokasi (${distKm} km) melebihi batas pengiriman (${storeConfig.value.maxDeliveryKm} km).")
            return
        }

        val subtotal = currentCart.sumOf { it.lineTotal }
        val total = subtotal + shippingFee
        val aiResult = (_aiVerifyState.value as? AiVerifyUiState.Verified)?.result

        viewModelScope.launch {
            _checkoutBusy.value = true
            val (lat, lng) = _buyerLocation.value
            val orderItems = currentCart.map {
                OrderItem(
                    productId = it.product.id,
                    productName = it.product.name,
                    unitLabel = it.product.unitLabel,
                    quantity = it.quantity.toLong(),
                    unitPrice = it.product.pricePerUnit
                )
            }
            val stocks = currentCart.associate { it.product.id to it.product.stock }

            repository.createOrder(
                buyerProfile = profile,
                items = orderItems,
                productStocks = stocks,
                subtotal = subtotal,
                shippingFee = shippingFee,
                distanceKm = distKm,
                totalAmount = total,
                paymentMethod = paymentMethod,
                aiResult = aiResult,
                deliveryAddress = deliveryAddress,
                buyerLat = lat,
                buyerLng = lng,
                storeConfig = storeConfig.value,
                notes = notes
            ).onSuccess { orderId ->
                val autoConfirmed = paymentMethod != PaymentMethod.COD &&
                    aiResult != null &&
                    aiResult.validTransferProof &&
                    aiResult.amountMatches &&
                    aiResult.confidencePercent >= 75

                if (autoConfirmed) {
                    _localAlerts.tryEmit(
                        LocalAlertEvent(
                            orderId.hashCode(),
                            "Pembayaran Terverifikasi AI!",
                            "Pesanan #${orderId.takeLast(6).uppercase()} langsung dikonfirmasi otomatis dan sedang disiapkan."
                        )
                    )
                } else if (paymentMethod == PaymentMethod.COD) {
                    _localAlerts.tryEmit(
                        LocalAlertEvent(
                            orderId.hashCode(),
                            "Pesanan COD Dibuat",
                            "Pesanan COD #${orderId.takeLast(6).uppercase()} (Ongkir GPS: $distKm km) menunggu konfirmasi penjual."
                        )
                    )
                }

                _cart.value = emptyList()
                _aiVerifyState.value = AiVerifyUiState.Idle
                onSuccess(orderId, autoConfirmed)
            }.onFailure { err ->
                _toastMessage.tryEmit(err.toReadableIndonesianError("Gagal membuat pesanan."))
            }
            _checkoutBusy.value = false
        }
    }

    fun verifyAndUpdatePendingOrderProof(
        context: Context,
        order: Order,
        imageUri: Uri
    ) {
        viewModelScope.launch {
            _aiVerifyState.value = AiVerifyUiState.Analyzing
            val config = storeConfig.value
            val method = order.paymentMethodEnum()
            val targetInfo = if (method == PaymentMethod.QRIS) {
                "QRIS ${config.qrisMerchantName}"
            } else {
                "${config.bankName} ${config.bankAccountNumber} a.n. ${config.bankAccountHolder}"
            }
            aiVerifier.verifyTransferProof(
                context = context,
                imageUri = imageUri,
                expectedAmount = order.totalAmount,
                expectedMethodLabel = method.label,
                targetAccountInfo = targetInfo
            ).onSuccess { result ->
                _aiVerifyState.value = AiVerifyUiState.Verified(result, imageUri)
                repository.submitOrderAiProof(order.id, result)
                    .onSuccess {
                        val isOk = result.validTransferProof && result.amountMatches && result.confidencePercent >= 75
                        _toastMessage.tryEmit(
                            if (isOk) "Bukti transfer terverifikasi AI! Pesanan otomatis dikonfirmasi."
                            else "Bukti diunggah untuk tinjauan penjual."
                        )
                    }
                    .onFailure { e ->
                        _toastMessage.tryEmit(e.toReadableIndonesianError("Gagal memperbarui bukti bayar."))
                    }
            }.onFailure { err ->
                _aiVerifyState.value = AiVerifyUiState.Error(err.localizedMessage ?: "Gagal memindai bukti.")
            }
        }
    }

    fun confirmReceived(orderId: String) {
        viewModelScope.launch {
            repository.confirmOrderReceivedByBuyer(orderId)
                .onSuccess { _toastMessage.tryEmit("Pesanan ditandai selesai. Terima kasih!") }
                .onFailure { e -> _toastMessage.tryEmit(e.toReadableIndonesianError("Gagal menyelesaikan pesanan.")) }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(currentUserId, notificationId)
        }
    }

    fun defaultDisplayName(): String = initialDisplayName
    fun defaultEmail(): String = initialEmail

    private companion object {
        const val TAG = "BuyerViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
