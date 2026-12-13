package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.formatDayKey
import com.example.core.formatMonthKey
import com.example.core.toReadableIndonesianError
import com.example.data.model.CashflowEntry
import com.example.data.model.CashflowType
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.ProductCategory
import com.example.data.model.StoreConfig
import com.example.data.model.UiState
import com.example.data.repository.StoreRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class DailySalesBar(
    val dayLabel: String,
    val revenue: Long,
    val orderCount: Int
)

data class AdminAnalyticsSummary(
    val todayRevenue: Long,
    val todayOrders: Int,
    val activeOrders: Int,
    val monthLabel: String,
    val monthlyRevenue: Long,
    val monthlyCompletedOrders: Int,
    val monthlyUnitsSold: Long,
    val topProductName: String,
    val popularPaymentMethod: String,
    val dailyBars: List<DailySalesBar>,
    val orderIncomeTotal: Long,
    val manualIncomeTotal: Long,
    val expenseTotal: Long,
    val lossTotal: Long,
    val netProfit: Long
)

class AdminViewModel(
    private val repository: StoreRepository,
    val adminUserId: String
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    val storeConfig: StateFlow<StoreConfig> = repository.observeStoreConfig()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = StoreConfig(id = "main")
        )

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeAllProductsAdmin()
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).toReadableIndonesianError("Gagal memuat daftar produk admin.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val ordersState: StateFlow<UiState<List<Order>>> = repository.observeAllOrdersAdmin()
        .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).toReadableIndonesianError("Gagal memuat pesanan masuk.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val cashflowState: StateFlow<UiState<List<CashflowEntry>>> = repository.observeCashflowAdmin()
        .map<List<CashflowEntry>, UiState<List<CashflowEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).toReadableIndonesianError("Gagal memuat arus kas.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val analyticsSummary: StateFlow<AdminAnalyticsSummary> = combine(
        ordersState,
        cashflowState
    ) { oState, cState ->
        val orders = (oState as? UiState.Success)?.data ?: emptyList()
        val entries = (cState as? UiState.Success)?.data ?: emptyList()
        computeAnalytics(orders, entries)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = computeAnalytics(emptyList(), emptyList())
    )

    init {
        viewModelScope.launch {
            repository.seedStarterStoreIfNeeded()
        }
    }

    private fun isRevenueOrder(order: Order): Boolean {
        val status = order.statusEnum()
        if (status == OrderStatus.DIBATALKAN) return false
        return if (order.paymentMethodEnum() == PaymentMethod.COD) {
            status == OrderStatus.SELESAI
        } else {
            status == OrderStatus.TERKONFIRMASI ||
                status == OrderStatus.DIPROSES ||
                status == OrderStatus.DIKIRIM ||
                status == OrderStatus.SELESAI
        }
    }

    private fun computeAnalytics(orders: List<Order>, entries: List<CashflowEntry>): AdminAnalyticsSummary {
        val now = Timestamp.now()
        val todayKey = formatDayKey(now)
        val currentMonthKey = formatMonthKey(now)

        val revenueOrders = orders.filter { isRevenueOrder(it) }
        val todayOrdersList = revenueOrders.filter { formatDayKey(it.createdAt ?: now) == todayKey }
        val monthlyOrdersList = revenueOrders.filter { formatMonthKey(it.createdAt ?: now) == currentMonthKey }

        val activeCount = orders.count {
            val s = it.statusEnum()
            s == OrderStatus.MENUNGGU_PEMBAYARAN ||
                s == OrderStatus.TERKONFIRMASI ||
                s == OrderStatus.DIPROSES ||
                s == OrderStatus.DIKIRIM
        }

        // Build last 7 days bars
        val cal = Calendar.getInstance()
        val dayKeys = (6 downTo 0).map { offset ->
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -offset)
            formatDayKey(Timestamp(c.time))
        }
        val dailyBars = dayKeys.map { key ->
            val dayOrders = revenueOrders.filter { formatDayKey(it.createdAt ?: now) == key }
            DailySalesBar(
                dayLabel = key,
                revenue = dayOrders.sumOf { it.totalAmount },
                orderCount = dayOrders.size
            )
        }

        val monthlyUnits = monthlyOrdersList.sumOf { o -> o.items.sumOf { it.quantity } }
        val topProduct = monthlyOrdersList
            .flatMap { it.items }
            .groupBy { it.productName }
            .maxByOrNull { (_, list) -> list.sumOf { it.quantity } }
            ?.key ?: "-"

        val popularMethod = monthlyOrdersList
            .groupBy { it.paymentMethodEnum().label }
            .maxByOrNull { it.value.size }
            ?.key ?: "-"

        val orderIncomeTotal = revenueOrders.sumOf { it.totalAmount }
        val manualIncomeTotal = entries.filter { it.typeEnum() == CashflowType.INCOME }.sumOf { it.amount }
        val expenseTotal = entries.filter { it.typeEnum() == CashflowType.EXPENSE }.sumOf { it.amount }
        val lossTotal = entries.filter { it.typeEnum() == CashflowType.LOSS }.sumOf { it.amount }
        val netProfit = (orderIncomeTotal + manualIncomeTotal) - (expenseTotal + lossTotal)

        return AdminAnalyticsSummary(
            todayRevenue = todayOrdersList.sumOf { it.totalAmount },
            todayOrders = todayOrdersList.size,
            activeOrders = activeCount,
            monthLabel = currentMonthKey,
            monthlyRevenue = monthlyOrdersList.sumOf { it.totalAmount },
            monthlyCompletedOrders = monthlyOrdersList.size,
            monthlyUnitsSold = monthlyUnits,
            topProductName = topProduct,
            popularPaymentMethod = popularMethod,
            dailyBars = dailyBars,
            orderIncomeTotal = orderIncomeTotal,
            manualIncomeTotal = manualIncomeTotal,
            expenseTotal = expenseTotal,
            lossTotal = lossTotal,
            netProfit = netProfit
        )
    }

    fun saveProduct(
        productId: String?,
        name: String,
        category: ProductCategory,
        description: String,
        pricePerUnit: Long,
        unitLabel: String,
        stock: Long,
        imageKey: String,
        available: Boolean
    ) {
        viewModelScope.launch {
            repository.saveProduct(
                productId = productId,
                name = name,
                category = category,
                description = description,
                pricePerUnit = pricePerUnit,
                unitLabel = unitLabel,
                stock = stock,
                imageKey = imageKey,
                available = available
            ).onSuccess {
                _toastMessage.tryEmit(if (productId == null) "Produk baru ditambahkan." else "Produk diperbarui.")
            }.onFailure { e ->
                _toastMessage.tryEmit(e.toReadableIndonesianError("Gagal menyimpan produk."))
            }
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            repository.deleteProduct(productId)
                .onSuccess { _toastMessage.tryEmit("Produk dihapus.") }
                .onFailure { e -> _toastMessage.tryEmit(e.toReadableIndonesianError("Gagal menghapus produk.")) }
        }
    }

    fun updateOrderStatus(
        order: Order,
        newStatus: OrderStatus,
        newPaymentStatus: PaymentStatus? = null
    ) {
        viewModelScope.launch {
            repository.updateOrderAdmin(
                orderId = order.id,
                newStatus = newStatus,
                newPaymentStatus = newPaymentStatus
            ).onSuccess {
                val code = order.id.takeLast(6).uppercase()
                val body = when (newStatus) {
                    OrderStatus.TERKONFIRMASI -> "Pesanan #$code telah dikonfirmasi oleh penjual."
                    OrderStatus.DIPROSES -> "Pesanan #$code sedang dikemas segar di kolam."
                    OrderStatus.DIKIRIM -> "Kurir ${order.courierName} sedang menuju alamat Anda!"
                    OrderStatus.SELESAI -> "Pesanan #$code telah selesai. Terima kasih!"
                    OrderStatus.DIBATALKAN -> "Pesanan #$code dibatalkan oleh penjual."
                    else -> "Status pesanan #$code diperbarui."
                }
                repository.addBuyerNotification(
                    userId = order.userId,
                    orderId = order.id,
                    title = "Status Pesanan #$code: ${newStatus.label}",
                    body = body,
                    type = "ORDER_STATUS"
                )
                _toastMessage.tryEmit("Status pesanan #$code -> ${newStatus.label}")
            }.onFailure { e ->
                _toastMessage.tryEmit(e.toReadableIndonesianError("Gagal memperbarui pesanan."))
            }
        }
    }

    fun moveCourierAlongRoute(order: Order, progressFraction: Double) {
        val config = storeConfig.value
        val f = progressFraction.coerceIn(0.05, 0.98)
        val nextLat = config.storeLat + (order.buyerLat - config.storeLat) * f
        val nextLng = config.storeLng + (order.buyerLng - config.storeLng) * f
        viewModelScope.launch {
            repository.updateOrderAdmin(
                orderId = order.id,
                newStatus = OrderStatus.DIKIRIM,
                courierLat = nextLat,
                courierLng = nextLng
            ).onSuccess {
                _toastMessage.tryEmit("Posisi kurir live diperbarui (${(f * 100).toInt()}% rute).")
            }.onFailure { e ->
                _toastMessage.tryEmit(e.toReadableIndonesianError("Gagal memperbarui posisi kurir."))
            }
        }
    }

    fun addCashflowEntry(
        type: CashflowType,
        category: String,
        title: String,
        amount: Long,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addCashflowEntry(type, category, title, amount, notes)
                .onSuccess { _toastMessage.tryEmit("Catatan ${type.label} disimpan ke buku kas.") }
                .onFailure { e -> _toastMessage.tryEmit(e.toReadableIndonesianError("Gagal mencatat arus kas.")) }
        }
    }

    fun deleteCashflowEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteCashflowEntry(entryId)
                .onSuccess { _toastMessage.tryEmit("Catatan kas dihapus.") }
                .onFailure { e -> _toastMessage.tryEmit(e.toReadableIndonesianError("Gagal menghapus catatan kas.")) }
        }
    }

    fun saveStoreConfig(config: StoreConfig) {
        viewModelScope.launch {
            repository.saveStoreConfig(config)
                .onSuccess { _toastMessage.tryEmit("Pengaturan toko & tarif ongkir disimpan.") }
                .onFailure { e -> _toastMessage.tryEmit(e.toReadableIndonesianError("Gagal menyimpan pengaturan toko.")) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }
}
