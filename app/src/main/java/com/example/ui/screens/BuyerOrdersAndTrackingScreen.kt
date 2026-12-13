package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.calculateDistanceKm
import com.example.core.estimateEtaMinutes
import com.example.core.formatRupiah
import com.example.core.formatTimestamp
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.StoreConfig
import com.example.data.model.UiState
import com.example.ui.theme.AquaSecondary
import com.example.ui.theme.AquaSecondaryContainer
import com.example.ui.viewmodel.AiVerifyUiState

@Composable
fun BuyerOrdersScreen(
    ordersState: UiState<List<Order>>,
    onOpenTracking: (Order) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Pesanan & Pelacakan",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        when (ordersState) {
            is UiState.Loading -> LoadingStateView("Memuat pesanan Anda…")
            is UiState.Error -> ErrorStateView(ordersState.message)
            is UiState.Success -> {
                val orders = ordersState.data
                if (orders.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "Belum ada pesanan",
                        subtitle = "Pilih lele segar di tab Belanja untuk membuat pesanan pertama Anda."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(orders, key = { it.id }) { order ->
                            OrderSummaryCard(order = order, onOpenTracking = { onOpenTracking(order) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderSummaryCard(
    order: Order,
    onOpenTracking: () -> Unit
) {
    val code = order.id.takeLast(6).uppercase()
    Surface(
        onClick = onOpenTracking,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_card_${order.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Pesanan #$code",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatTimestamp(order.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OrderStatusChip(status = order.statusEnum())
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentStatusBadge(status = order.paymentStatusEnum())
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = order.paymentMethodEnum().label,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            val itemsPreview = order.items.joinToString(", ") { "${it.quantity}x ${it.productName}" }
            Text(
                text = itemsPreview,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2
            )

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = formatRupiah(order.totalAmount),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedButton(
                    onClick = onOpenTracking,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Lacak di Peta")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderTrackingScreen(
    order: Order,
    storeConfig: StoreConfig,
    aiVerifyState: AiVerifyUiState,
    onBack: () -> Unit,
    onUploadPendingProof: (Order, Uri) -> Unit,
    onConfirmReceived: (String) -> Unit
) {
    BackHandler { onBack() }

    val code = order.id.takeLast(6).uppercase()
    val remainingKm = remember(order.courierLat, order.courierLng, order.buyerLat, order.buyerLng) {
        calculateDistanceKm(order.courierLat, order.courierLng, order.buyerLat, order.buyerLng)
    }
    val etaMins = estimateEtaMinutes(remainingKm)

    var uploadingOrderId by remember { mutableStateOf<String?>(null) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && uploadingOrderId == order.id) {
            onUploadPendingProof(order, uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pelacakan #$code") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Google Maps Kurir
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(order.courierName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (order.statusEnum() == OrderStatus.DIKIRIM) {
                                            "Jarak tersisa $remainingKm km • Estimasi $etaMins menit"
                                        } else {
                                            "Status: ${order.statusEnum().label}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            OrderStatusChip(status = order.statusEnum())
                        }

                        DeliveryRouteMapBox(
                            storeName = storeConfig.storeName,
                            storeLat = storeConfig.storeLat,
                            storeLng = storeConfig.storeLng,
                            buyerLat = order.buyerLat,
                            buyerLng = order.buyerLng,
                            buyerSnippet = order.deliveryAddress,
                            courierLat = order.courierLat,
                            courierLng = order.courierLng,
                            courierLabel = "${order.courierName} ($remainingKm km)",
                            interactiveBuyerPin = false,
                            heightDp = 250
                        )
                    }
                }
            }

            // Timeline Progres Pesanan
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Linimasa Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val steps = listOf(
                            OrderStatus.TERKONFIRMASI to "Pesanan & pembayaran terkonfirmasi",
                            OrderStatus.DIPROSES to "Lele segar sedang disiapkan & dikemas",
                            OrderStatus.DIKIRIM to "Kurir mengantar ke lokasi GPS Anda",
                            OrderStatus.SELESAI to "Pesanan tiba & selesai"
                        )
                        val currentOrdinal = when (order.statusEnum()) {
                            OrderStatus.MENUNGGU_PEMBAYARAN -> -1
                            OrderStatus.TERKONFIRMASI -> 0
                            OrderStatus.DIPROSES -> 1
                            OrderStatus.DIKIRIM -> 2
                            OrderStatus.SELESAI -> 3
                            OrderStatus.DIBATALKAN -> -2
                        }
                        steps.forEachIndexed { idx, (status, desc) ->
                            val reached = currentOrdinal >= idx
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (reached) AquaSecondary else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = status.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (reached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Jika belum upload bukti transfer pada QRIS / Transfer Bank
            if (order.statusEnum() == OrderStatus.MENUNGGU_PEMBAYARAN &&
                order.paymentMethodEnum() != PaymentMethod.COD
            ) {
                item {
                    Surface(
                        color = AquaSecondaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AquaSecondary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Unggah Bukti Bayar untuk Verifikasi AI",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (aiVerifyState is AiVerifyUiState.Analyzing) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text("AI sedang memeriksa bukti transfer Anda…", style = MaterialTheme.typography.bodySmall)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        uploadingOrderId = order.id
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Pilih Foto Bukti Transfer")
                                }
                            }
                        }
                    }
                }
            }

            // Hasil Audit AI jika sudah ada
            if (!order.aiSummary.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Ringkasan Verifikasi AI (${order.aiConfidence ?: 0}%)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Nominal terbaca: ${formatRupiah(order.aiDetectedAmount ?: 0L)} • ${order.aiBankName ?: "-"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Pengirim: ${order.aiSenderName ?: "-"} • Ref: ${order.aiReferenceCode ?: "-"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(order.aiSummary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Tombol Konfirmasi Pesanan Diterima saat DIKIRIM
            if (order.statusEnum() == OrderStatus.DIKIRIM) {
                item {
                    Button(
                        onClick = { onConfirmReceived(order.id) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("confirm_received_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Konfirmasi Pesanan Sudah Diterima")
                    }
                }
            }

            // Ringkasan Item & Alamat
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Detail Alamat & Item", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(order.deliveryAddress, style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        order.items.forEach { item ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${item.quantity}x ${item.productName}", style = MaterialTheme.typography.bodySmall)
                                Text(formatRupiah(item.quantity * item.unitPrice), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ongkir (${order.distanceKm} km)", style = MaterialTheme.typography.bodySmall)
                            Text(formatRupiah(order.shippingFee), style = MaterialTheme.typography.bodySmall)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(formatRupiah(order.totalAmount), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
