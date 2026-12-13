package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AiTransferVerificationResult
import com.example.data.model.CashflowEntry
import com.example.data.model.CashflowType
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.ProductCategory
import com.example.data.model.StoreConfig
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val ADMIN_EMAIL = "slitogdstore@gmail.com"

class StoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    fun isCurrentUserBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    suspend fun checkIsAdmin(uid: String): Boolean {
        if (isCurrentUserBootstrappedAdmin()) return true
        return try {
            val doc = db.collection("admins").document(uid).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    // --- STORE CONFIG ---

    fun observeStoreConfig(): Flow<StoreConfig> = flow {
        val uid = requireUserId()
        val path = "store_config/main"
        emitAll(
            db.collection("store_config").document("main")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(StoreConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: StoreConfig(id = "main")
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    emit(StoreConfig(id = "main"))
                }
        )
    }

    suspend fun saveStoreConfig(config: StoreConfig): Result<Unit> {
        val path = "store_config/main"
        return try {
            requireUserId()
            val payload = mapOf(
                "storeName" to config.storeName.trim().take(80),
                "storeAddress" to config.storeAddress.trim().take(250),
                "storeLat" to config.storeLat,
                "storeLng" to config.storeLng,
                "baseShippingFee" to config.baseShippingFee.coerceAtLeast(0L),
                "shippingFeePerKm" to config.shippingFeePerKm.coerceAtLeast(0L),
                "maxDeliveryKm" to config.maxDeliveryKm.coerceIn(1.0, 200.0),
                "bankName" to config.bankName.trim().take(40),
                "bankAccountNumber" to config.bankAccountNumber.trim().take(40),
                "bankAccountHolder" to config.bankAccountHolder.trim().take(80),
                "qrisMerchantName" to config.qrisMerchantName.trim().take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("store_config").document("main").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- USER PROFILE ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(
        existingProfile: UserProfile?,
        name: String,
        email: String,
        phone: String,
        address: String,
        latitude: Double,
        longitude: Double
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val path = "users/$uid"
        return try {
            val cleanName = name.trim().take(80)
            val cleanEmail = email.trim().ifBlank { auth.currentUser?.email ?: "pembeli@leleku.id" }.take(160)
            val cleanPhone = phone.trim().take(25)
            val cleanAddress = address.trim().take(300)
            require(cleanName.length >= 2) { "Nama minimal 2 karakter." }
            require(cleanPhone.length >= 6) { "Nomor telepon minimal 6 digit." }
            require(cleanAddress.length >= 5) { "Alamat lengkap minimal 5 karakter." }

            if (existingProfile == null) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "email" to cleanEmail,
                    "phone" to cleanPhone,
                    "address" to cleanAddress,
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "profileCompleted" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("users").document(uid).set(payload).await()
            } else {
                val updates = mapOf(
                    "name" to cleanName,
                    "email" to cleanEmail,
                    "phone" to cleanPhone,
                    "address" to cleanAddress,
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "profileCompleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("users").document(uid).update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- PRODUCTS ---

    fun observeAvailableProducts(): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val path = "products"
        emitAll(
            db.collection("products")
                .whereEqualTo("available", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllProductsAdmin(): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val path = "products"
        emitAll(
            db.collection("products")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProduct(
        productId: String?,
        name: String,
        category: ProductCategory,
        description: String,
        pricePerUnit: Long,
        unitLabel: String,
        stock: Long,
        imageKey: String,
        available: Boolean
    ): Result<Unit> {
        val isCreate = productId.isNullOrBlank()
        val docRef = if (isCreate) {
            db.collection("products").document()
        } else {
            db.collection("products").document(productId!!)
        }
        return try {
            requireUserId()
            require(name.trim().length >= 2) { "Nama produk minimal 2 karakter." }
            require(pricePerUnit >= 1000L) { "Harga minimal Rp 1.000." }
            require(stock >= 0L) { "Stok tidak boleh negatif." }

            if (isCreate) {
                val payload = mapOf(
                    "name" to name.trim().take(100),
                    "category" to category.name,
                    "description" to description.trim().ifBlank { "Lele segar pilihan berkualitas." }.take(500),
                    "pricePerUnit" to pricePerUnit,
                    "unitLabel" to unitLabel.trim().ifBlank { "1 kg" }.take(30),
                    "stock" to stock,
                    "imageKey" to imageKey.ifBlank { "lele_hidup" }.take(80),
                    "available" to available,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "name" to name.trim().take(100),
                    "category" to category.name,
                    "description" to description.trim().ifBlank { "Lele segar pilihan berkualitas." }.take(500),
                    "pricePerUnit" to pricePerUnit,
                    "unitLabel" to unitLabel.trim().ifBlank { "1 kg" }.take(30),
                    "stock" to stock,
                    "imageKey" to imageKey.ifBlank { "lele_hidup" }.take(80),
                    "available" to available,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedStarterStoreIfNeeded(): Result<Unit> {
        return try {
            requireUserId()
            val configSnap = db.collection("store_config").document("main").get().await()
            if (!configSnap.exists()) {
                saveStoreConfig(StoreConfig(id = "main"))
            }
            val productsSnap = db.collection("products").limit(1).get().await()
            if (productsSnap.isEmpty) {
                val starters = listOf(
                    Product(
                        name = "Lele Sangkuriang Segar Hidup",
                        category = ProductCategory.SEGAR_HIDUP.name,
                        description = "Lele konsumsi segar ukuran 7–9 ekor/kg langsung dari kolam bioflok beroksigen, bebas bau lumpur.",
                        pricePerUnit = 26000L,
                        unitLabel = "1 kg",
                        stock = 65L,
                        imageKey = "lele_hidup",
                        available = true
                    ),
                    Product(
                        name = "Lele Bersih Siap Goreng (Isi 8)",
                        category = ProductCategory.SIAP_MASAK.name,
                        description = "Sudah dibersihkan isi perut & insangnya, dicuci higienis dengan jeruk nipis, dikemas vakum dingin.",
                        pricePerUnit = 31000L,
                        unitLabel = "1 kg",
                        stock = 42L,
                        imageKey = "lele_bersih",
                        available = true
                    ),
                    Product(
                        name = "Lele Marinasi Bumbu Kuning",
                        category = ProductCategory.OLAHAN_BUMBU.name,
                        description = "Lele bersih sudah dimarinasi kunyit, ketumbar, bawang putih, dan serai. Tinggal goreng renyah!",
                        pricePerUnit = 35000L,
                        unitLabel = "1 pack (800g)",
                        stock = 28L,
                        imageKey = "lele_bumbu",
                        available = true
                    ),
                    Product(
                        name = "Paket Usaha Pecel Lele",
                        category = ProductCategory.PAKET_USAHA.name,
                        description = "Paket grosir 5 kg lele segar kualitas resto dengan ukuran seragam dan harga spesial mitra.",
                        pricePerUnit = 120000L,
                        unitLabel = "5 kg",
                        stock = 15L,
                        imageKey = "lele_hidup",
                        available = true
                    )
                )
                starters.forEach { prod ->
                    saveProduct(
                        productId = null,
                        name = prod.name,
                        category = prod.categoryEnum(),
                        description = prod.description,
                        pricePerUnit = prod.pricePerUnit,
                        unitLabel = prod.unitLabel,
                        stock = prod.stock,
                        imageKey = prod.imageKey,
                        available = true
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- ORDERS ---

    fun observeBuyerOrders(userId: String): Flow<List<Order>> = flow {
        val path = "orders"
        emitAll(
            db.collection("orders")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllOrdersAdmin(): Flow<List<Order>> = flow {
        val uid = requireUserId()
        val path = "orders"
        emitAll(
            db.collection("orders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createOrder(
        buyerProfile: UserProfile,
        items: List<OrderItem>,
        productStocks: Map<String, Long>,
        subtotal: Long,
        shippingFee: Long,
        distanceKm: Double,
        totalAmount: Long,
        paymentMethod: PaymentMethod,
        aiResult: AiTransferVerificationResult?,
        deliveryAddress: String,
        buyerLat: Double,
        buyerLng: Double,
        storeConfig: StoreConfig,
        notes: String?
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val orderDoc = db.collection("orders").document()
        return try {
            require(items.isNotEmpty() && items.size <= 20) { "Keranjang minimal 1 produk." }
            require(deliveryAddress.trim().length >= 5) { "Alamat pengantaran minimal 5 karakter." }

            val paymentStatus: PaymentStatus
            val orderStatus: OrderStatus
            when (paymentMethod) {
                PaymentMethod.COD -> {
                    paymentStatus = PaymentStatus.COD_PENDING
                    orderStatus = OrderStatus.MENUNGGU_PEMBAYARAN
                }
                PaymentMethod.QRIS, PaymentMethod.BANK_TRANSFER -> {
                    if (aiResult == null) {
                        paymentStatus = PaymentStatus.UNPAID
                        orderStatus = OrderStatus.MENUNGGU_PEMBAYARAN
                    } else if (aiResult.validTransferProof && aiResult.amountMatches && aiResult.confidencePercent >= 75) {
                        paymentStatus = PaymentStatus.AI_VERIFIED
                        orderStatus = OrderStatus.TERKONFIRMASI
                    } else {
                        paymentStatus = PaymentStatus.NEEDS_REVIEW
                        orderStatus = OrderStatus.MENUNGGU_PEMBAYARAN
                    }
                }
            }

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "buyerName" to buyerProfile.name.trim().ifBlank { "Pembeli LeleKu" }.take(80),
                "buyerPhone" to buyerProfile.phone.trim().ifBlank { "0812000000" }.take(25),
                "items" to items.map { it.toMap() },
                "subtotal" to subtotal,
                "shippingFee" to shippingFee,
                "distanceKm" to distanceKm,
                "totalAmount" to totalAmount,
                "paymentMethod" to paymentMethod.name,
                "paymentStatus" to paymentStatus.name,
                "orderStatus" to orderStatus.name,
                "aiDetectedAmount" to aiResult?.detectedAmount,
                "aiSenderName" to aiResult?.senderName,
                "aiBankName" to aiResult?.bankOrWallet,
                "aiReferenceCode" to aiResult?.referenceCode,
                "aiConfidence" to aiResult?.confidencePercent?.toLong(),
                "aiSummary" to aiResult?.summary,
                "deliveryAddress" to deliveryAddress.trim().take(300),
                "buyerLat" to buyerLat,
                "buyerLng" to buyerLng,
                "courierLat" to storeConfig.storeLat,
                "courierLng" to storeConfig.storeLng,
                "courierName" to "Kurir LeleKu Express",
                "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            orderDoc.set(payload).await()

            // Decrement stock safely for each ordered product
            items.forEach { item ->
                val currentStock = productStocks[item.productId]
                if (currentStock != null && currentStock > 0L) {
                    val newStock = (currentStock - item.quantity).coerceAtLeast(0L)
                    if (newStock < currentStock) {
                        runCatching {
                            db.collection("products").document(item.productId)
                                .update(
                                    mapOf(
                                        "stock" to newStock,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                        }
                    }
                }
            }

            // Record initial in-app notification
            val notifTitle = if (orderStatus == OrderStatus.TERKONFIRMASI) {
                "Pembayaran Terverifikasi AI & Dikonfirmasi!"
            } else if (paymentMethod == PaymentMethod.COD) {
                "Pesanan COD Diterima"
            } else {
                "Menunggu Verifikasi Pembayaran"
            }
            val notifBody = if (orderStatus == OrderStatus.TERKONFIRMASI) {
                "Pesanan #${orderDoc.id.takeLast(6).uppercase()} otomatis terkonfirmasi oleh AI (${aiResult?.bankOrWallet ?: "Transfer"}) dan segera disiapkan."
            } else if (paymentMethod == PaymentMethod.COD) {
                "Pesanan COD #${orderDoc.id.takeLast(6).uppercase()} sedang menunggu konfirmasi penjual."
            } else {
                "Bukti pembayaran untuk #${orderDoc.id.takeLast(6).uppercase()} sedang ditinjau."
            }
            addBuyerNotification(uid, orderDoc.id, notifTitle, notifBody, "ORDER_CREATED")

            Result.success(orderDoc.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, orderDoc.path)
            Result.failure(e)
        }
    }

    suspend fun submitOrderAiProof(
        orderId: String,
        aiResult: AiTransferVerificationResult
    ): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            val uid = requireUserId()
            val isAutoOk = aiResult.validTransferProof && aiResult.amountMatches && aiResult.confidencePercent >= 75
            val newPaymentStatus = if (isAutoOk) PaymentStatus.AI_VERIFIED else PaymentStatus.NEEDS_REVIEW
            val newOrderStatus = if (isAutoOk) OrderStatus.TERKONFIRMASI else OrderStatus.MENUNGGU_PEMBAYARAN

            val updates = mapOf(
                "paymentStatus" to newPaymentStatus.name,
                "orderStatus" to newOrderStatus.name,
                "aiDetectedAmount" to aiResult.detectedAmount,
                "aiSenderName" to aiResult.senderName,
                "aiBankName" to aiResult.bankOrWallet,
                "aiReferenceCode" to aiResult.referenceCode,
                "aiConfidence" to aiResult.confidencePercent.toLong(),
                "aiSummary" to aiResult.summary,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("orders").document(orderId).update(updates).await()

            if (isAutoOk) {
                addBuyerNotification(
                    uid,
                    orderId,
                    "Pembayaran Dikonfirmasi Otomatis oleh AI",
                    "Pesanan #${orderId.takeLast(6).uppercase()} terverifikasi otomatis (${aiResult.bankOrWallet}). Tim kami mulai menyiapkan lele segar Anda.",
                    "ORDER_CONFIRMED"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun confirmOrderReceivedByBuyer(orderId: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            val uid = requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "orderStatus" to OrderStatus.SELESAI.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            addBuyerNotification(
                uid,
                orderId,
                "Pesanan Selesai — Terima Kasih!",
                "Pesanan #${orderId.takeLast(6).uppercase()} telah Anda terima. Selamat menikmati lele segar LeleKu Express.",
                "ORDER_COMPLETED"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderAdmin(
        orderId: String,
        newStatus: OrderStatus,
        newPaymentStatus: PaymentStatus? = null,
        courierLat: Double? = null,
        courierLng: Double? = null,
        courierName: String? = null
    ): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any?>(
                "orderStatus" to newStatus.name,
                "paymentStatus" to newPaymentStatus?.name,
                "courierLat" to courierLat,
                "courierLng" to courierLng,
                "courierName" to courierName?.trim()?.take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("orders").document(orderId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---

    fun observeNotifications(userId: String): Flow<List<UserNotification>> = flow {
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addBuyerNotification(
        userId: String,
        orderId: String,
        title: String,
        body: String,
        type: String
    ): Result<Unit> {
        val docRef = db.collection("users").document(userId).collection("notifications").document()
        return try {
            val payload = mapOf(
                "userId" to userId,
                "orderId" to orderId,
                "title" to title.take(120),
                "body" to body.take(400),
                "type" to type.take(40),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            db.document(path).update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CASHFLOW (ADMIN) ---

    fun observeCashflowAdmin(): Flow<List<CashflowEntry>> = flow {
        val uid = requireUserId()
        val path = "cashflow"
        emitAll(
            db.collection("cashflow")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CashflowEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addCashflowEntry(
        type: CashflowType,
        category: String,
        title: String,
        amount: Long,
        notes: String?
    ): Result<Unit> {
        val docRef = db.collection("cashflow").document()
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "Judul transaksi minimal 2 karakter." }
            require(amount >= 1L) { "Nominal harus lebih dari 0." }
            val payload = mutableMapOf<String, Any?>(
                "type" to type.name,
                "category" to category.trim().ifBlank { type.label }.take(50),
                "title" to title.trim().take(120),
                "amount" to amount,
                "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(300),
                "recordedBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCashflowEntry(entryId: String): Result<Unit> {
        val path = "cashflow/$entryId"
        return try {
            requireUserId()
            db.collection("cashflow").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
