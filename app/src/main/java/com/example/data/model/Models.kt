package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

inline fun <reified T : Enum<T>> safeEnumValueOf(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ProductCategory(val label: String) {
    SEGAR_HIDUP("Lele Hidup"),
    SIAP_MASAK("Siap Masak"),
    OLAHAN_BUMBU("Bumbu Kuning"),
    PAKET_USAHA("Paket Usaha")
}

enum class PaymentMethod(val label: String) {
    QRIS("QRIS Instan"),
    BANK_TRANSFER("Transfer Bank"),
    COD("COD (GPS)")
}

enum class PaymentStatus(val label: String) {
    UNPAID("Belum Dibayar"),
    AI_VERIFIED("Terverifikasi AI"),
    NEEDS_REVIEW("Perlu Tinjauan"),
    CONFIRMED("Lunas"),
    REJECTED("Ditolak"),
    COD_PENDING("Bayar di Tempat")
}

enum class OrderStatus(val label: String) {
    MENUNGGU_PEMBAYARAN("Menunggu Bayar"),
    TERKONFIRMASI("Terkonfirmasi"),
    DIPROSES("Diproses"),
    DIKIRIM("Dalam Pengiriman"),
    SELESAI("Selesai"),
    DIBATALKAN("Dibatalkan")
}

enum class CashflowType(val label: String) {
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran"),
    LOSS("Kerugian / Susut")
}

@Keep
@IgnoreExtraProperties
data class StoreConfig(
    @DocumentId val id: String = "",
    val storeName: String = "LeleKu Express — Kolam Utama",
    val storeAddress: String = "Jl. Mina Bahari No. 88, Kec. Kemang, Jakarta Selatan",
    val storeLat: Double = -6.2615,
    val storeLng: Double = 106.8106,
    val baseShippingFee: Long = 5000L,
    val shippingFeePerKm: Long = 2500L,
    val maxDeliveryKm: Double = 35.0,
    val bankName: String = "BCA",
    val bankAccountNumber: String = "8840192837",
    val bankAccountHolder: String = "LeleKu Express Nusantara",
    val qrisMerchantName: String = "LELEKU EXPRESS OFFICIAL",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val latitude: Double = -6.2615,
    val longitude: Double = 106.8106,
    val profileCompleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = ProductCategory.SEGAR_HIDUP.name,
    val description: String = "",
    val pricePerUnit: Long = 0L,
    val unitLabel: String = "1 kg",
    val stock: Long = 0L,
    val imageKey: String = "lele_hidup",
    val available: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): ProductCategory = safeEnumValueOf(category, ProductCategory.SEGAR_HIDUP)
}

@Keep
@IgnoreExtraProperties
data class OrderItem(
    val productId: String = "",
    val productName: String = "",
    val unitLabel: String = "1 kg",
    val quantity: Long = 1L,
    val unitPrice: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName,
        "unitLabel" to unitLabel,
        "quantity" to quantity,
        "unitPrice" to unitPrice
    )
}

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val userId: String = "",
    val buyerName: String = "",
    val buyerPhone: String = "",
    val items: List<OrderItem> = emptyList(),
    val subtotal: Long = 0L,
    val shippingFee: Long = 0L,
    val distanceKm: Double = 0.0,
    val totalAmount: Long = 0L,
    val paymentMethod: String = PaymentMethod.QRIS.name,
    val paymentStatus: String = PaymentStatus.UNPAID.name,
    val orderStatus: String = OrderStatus.MENUNGGU_PEMBAYARAN.name,
    val aiDetectedAmount: Long? = null,
    val aiSenderName: String? = null,
    val aiBankName: String? = null,
    val aiReferenceCode: String? = null,
    val aiConfidence: Long? = null,
    val aiSummary: String? = null,
    val deliveryAddress: String = "",
    val buyerLat: Double = -6.2615,
    val buyerLng: Double = 106.8106,
    val courierLat: Double = -6.2615,
    val courierLng: Double = 106.8106,
    val courierName: String = "Kurir LeleKu",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun paymentMethodEnum(): PaymentMethod = safeEnumValueOf(paymentMethod, PaymentMethod.QRIS)
    fun paymentStatusEnum(): PaymentStatus = safeEnumValueOf(paymentStatus, PaymentStatus.UNPAID)
    fun statusEnum(): OrderStatus = safeEnumValueOf(orderStatus, OrderStatus.MENUNGGU_PEMBAYARAN)
}

@Keep
@IgnoreExtraProperties
data class CashflowEntry(
    @DocumentId val id: String = "",
    val type: String = CashflowType.EXPENSE.name,
    val category: String = "",
    val title: String = "",
    val amount: Long = 0L,
    val notes: String? = null,
    val recordedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): CashflowType = safeEnumValueOf(type, CashflowType.EXPENSE)
}

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderId: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "ORDER_UPDATE",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CartItem(
    val product: Product,
    val quantity: Int = 1
) {
    val lineTotal: Long get() = product.pricePerUnit * quantity
}

data class AiTransferVerificationResult(
    val validTransferProof: Boolean,
    val amountMatches: Boolean,
    val detectedAmount: Long,
    val senderName: String,
    val bankOrWallet: String,
    val referenceCode: String,
    val confidencePercent: Int,
    val summary: String
)
