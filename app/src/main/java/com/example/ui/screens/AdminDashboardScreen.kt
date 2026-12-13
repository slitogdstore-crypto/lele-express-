package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.formatRupiah
import com.example.core.formatTimestamp
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.ProductCategory
import com.example.data.model.UiState
import com.example.ui.theme.AquaSecondary
import com.example.ui.theme.AquaSecondaryContainer
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.viewmodel.AdminViewModel

private enum class AdminTab(val label: String, val icon: ImageVector) {
    ANALYTICS("Analitik", Icons.Rounded.Analytics),
    ORDERS("Pesanan", Icons.Rounded.ReceiptLong),
    PRODUCTS("Produk", Icons.Rounded.Inventory2),
    CASHFLOW("Keuangan", Icons.Rounded.AccountBalanceWallet)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminWorkspaceScreen(
    adminViewModel: AdminViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onExitAdmin: () -> Unit
) {
    BackHandler { onExitAdmin() }

    var activeTab by remember { mutableStateOf(AdminTab.ANALYTICS) }
    var showStoreConfigDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val storeConfig by adminViewModel.storeConfig.collectAsStateWithLifecycle()
    val productsState by adminViewModel.productsState.collectAsStateWithLifecycle()
    val ordersState by adminViewModel.ordersState.collectAsStateWithLifecycle()
    val cashflowState by adminViewModel.cashflowState.collectAsStateWithLifecycle()
    val analyticsSummary by adminViewModel.analyticsSummary.collectAsStateWithLifecycle()

    LaunchedEffect(adminViewModel) {
        adminViewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Panel Penjual",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "LeleKu Express Admin",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    ThemeQuickToggleButton(
                        isDarkTheme = isDarkTheme,
                        onToggle = onToggleTheme,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    TextButton(
                        onClick = onExitAdmin,
                        modifier = Modifier.testTag("exit_admin_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = "Keluar Panel Admin",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Toko Pembeli")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                AdminTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
            ) {
                when (activeTab) {
                    AdminTab.ANALYTICS -> AdminAnalyticsTab(
                        summary = analyticsSummary,
                        storeConfig = storeConfig,
                        onOpenStoreConfig = { showStoreConfigDialog = true }
                    )
                    AdminTab.ORDERS -> AdminOrdersTab(
                        ordersState = ordersState,
                        onUpdateStatus = adminViewModel::updateOrderStatus,
                        onMoveCourier = adminViewModel::moveCourierAlongRoute
                    )
                    AdminTab.PRODUCTS -> AdminProductsTab(
                        productsState = productsState,
                        onSaveProduct = adminViewModel::saveProduct,
                        onDeleteProduct = adminViewModel::deleteProduct
                    )
                    AdminTab.CASHFLOW -> AdminCashflowTab(
                        summary = analyticsSummary,
                        cashflowState = cashflowState,
                        onOpenStoreConfig = { showStoreConfigDialog = true },
                        onAddEntry = adminViewModel::addCashflowEntry,
                        onDeleteEntry = adminViewModel::deleteCashflowEntry
                    )
                }
            }
        }
    }

    if (showStoreConfigDialog) {
        StoreConfigEditorDialog(
            currentConfig = storeConfig,
            onDismiss = { showStoreConfigDialog = false },
            onSave = { updated ->
                adminViewModel.saveStoreConfig(updated)
                showStoreConfigDialog = false
            }
        )
    }
}

@Composable
private fun AdminOrdersTab(
    ordersState: UiState<List<Order>>,
    onUpdateStatus: (Order, OrderStatus, PaymentStatus?) -> Unit,
    onMoveCourier: (Order, Double) -> Unit
) {
    var selectedFilter by remember { mutableStateOf<OrderStatus?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("Semua") }
                )
            }
            items(OrderStatus.entries) { status ->
                FilterChip(
                    selected = selectedFilter == status,
                    onClick = { selectedFilter = if (selectedFilter == status) null else status },
                    label = { Text(status.label) }
                )
            }
        }

        when (ordersState) {
            is UiState.Loading -> LoadingStateView("Memuat pesanan masuk…")
            is UiState.Error -> ErrorStateView(ordersState.message)
            is UiState.Success -> {
                val filtered = ordersState.data.filter {
                    selectedFilter == null || it.statusEnum() == selectedFilter
                }
                if (filtered.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "Tidak ada pesanan",
                        subtitle = "Pesanan pembeli yang masuk akan tampil real-time di sini."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { order ->
                            AdminOrderCard(
                                order = order,
                                onUpdateStatus = onUpdateStatus,
                                onMoveCourier = onMoveCourier
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminOrderCard(
    order: Order,
    onUpdateStatus: (Order, OrderStatus, PaymentStatus?) -> Unit,
    onMoveCourier: (Order, Double) -> Unit
) {
    val code = order.id.takeLast(6).uppercase()
    val status = order.statusEnum()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_order_card_${order.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "#$code • ${order.buyerName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${order.buyerPhone} • ${formatTimestamp(order.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OrderStatusChip(status = status)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentStatusBadge(status = order.paymentStatusEnum())
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(50)) {
                    Text(
                        text = "${order.paymentMethodEnum().label} • ${order.distanceKm} km",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = order.items.joinToString("\n") { "• ${it.quantity}x ${it.productName} (${formatRupiah(it.quantity * it.unitPrice)})" },
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                text = "Alamat: ${order.deliveryAddress}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!order.notes.isNullOrBlank()) {
                Text(
                    text = "Catatan: ${order.notes}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (!order.aiSummary.isNullOrBlank()) {
                Surface(
                    color = AquaSecondaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AquaSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Audit AI (${order.aiConfidence ?: 0}%): ${formatRupiah(order.aiDetectedAmount ?: 0L)} via ${order.aiBankName ?: "-"}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = AquaSecondary
                            )
                        }
                        Text(
                            text = "Pengirim: ${order.aiSenderName ?: "-"} • Ref: ${order.aiReferenceCode ?: "-"}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(order.aiSummary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Total Tagihan", style = MaterialTheme.typography.labelMedium)
                Text(
                    text = formatRupiah(order.totalAmount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider()

            when (status) {
                OrderStatus.MENUNGGU_PEMBAYARAN -> {
                    val nextPay = if (order.paymentMethodEnum() == PaymentMethod.COD) PaymentStatus.COD_PENDING else PaymentStatus.CONFIRMED
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onUpdateStatus(order, OrderStatus.DIBATALKAN, PaymentStatus.REJECTED) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tolak")
                        }
                        Button(
                            onClick = { onUpdateStatus(order, OrderStatus.TERKONFIRMASI, nextPay) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Konfirmasi")
                        }
                    }
                }
                OrderStatus.TERKONFIRMASI -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onUpdateStatus(order, OrderStatus.DIBATALKAN, null) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Batalkan")
                        }
                        Button(
                            onClick = { onUpdateStatus(order, OrderStatus.DIPROSES, null) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Proses Pesanan")
                        }
                    }
                }
                OrderStatus.DIPROSES -> {
                    Button(
                        onClick = { onUpdateStatus(order, OrderStatus.DIKIRIM, null) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Kirim Kurir Sekarang")
                    }
                }
                OrderStatus.DIKIRIM -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Kontrol Posisi Kurir Live (Peta Pembeli):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf(0.25 to "25%", 0.50 to "50%", 0.75 to "75%", 0.95 to "95%").forEach { (frac, label) ->
                                OutlinedButton(
                                    onClick = { onMoveCourier(order, frac) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Button(
                            onClick = { onUpdateStatus(order, OrderStatus.SELESAI, PaymentStatus.CONFIRMED) },
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tandai Tiba & Lunas")
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun AdminProductsTab(
    productsState: UiState<List<Product>>,
    onSaveProduct: (String?, String, ProductCategory, String, Long, String, Long, String, Boolean) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var deletingProduct by remember { mutableStateOf<Product?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        when (productsState) {
            is UiState.Loading -> LoadingStateView("Memuat produk toko…")
            is UiState.Error -> ErrorStateView(productsState.message)
            is UiState.Success -> {
                val list = productsState.data
                if (list.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.Inventory2,
                        title = "Belum ada produk",
                        subtitle = "Tambahkan varian lele segar atau olahan untuk mulai berjualan."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(list, key = { it.id }) { product ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        painter = painterResource(id = productDrawableRes(product.imageKey)),
                                        contentDescription = product.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = product.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                color = if (product.available) SuccessGreenContainer else MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = if (product.available) "Aktif" else "Arsip",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (product.available) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${formatRupiah(product.pricePerUnit)} / ${product.unitLabel}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Stok: ${product.stock} • ${product.categoryEnum().label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column {
                                        IconButton(onClick = { editingProduct = product }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit ${product.name}")
                                        }
                                        IconButton(onClick = { deletingProduct = product }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus ${product.name}", tint = DangerRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_product_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Tambah Produk Lele")
        }
    }

    if (showCreateDialog || editingProduct != null) {
        val current = editingProduct
        ProductEditorDialog(
            initial = current,
            onDismiss = {
                showCreateDialog = false
                editingProduct = null
            },
            onSave = { name, category, desc, price, unit, stock, imageKey, available ->
                onSaveProduct(current?.id, name, category, desc, price, unit, stock, imageKey, available)
                showCreateDialog = false
                editingProduct = null
            }
        )
    }

    if (deletingProduct != null) {
        val target = deletingProduct!!
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            title = { Text("Hapus Produk?") },
            text = { Text("Yakin ingin menghapus '${target.name}' dari katalog toko?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(target.id)
                        deletingProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    initial: Product?,
    onDismiss: () -> Unit,
    onSave: (String, ProductCategory, String, Long, String, Long, String, Boolean) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var category by remember(initial) { mutableStateOf(initial?.categoryEnum() ?: ProductCategory.SEGAR_HIDUP) }
    var description by remember(initial) { mutableStateOf(initial?.description ?: "") }
    var priceText by remember(initial) { mutableStateOf(initial?.pricePerUnit?.toString() ?: "28000") }
    var unitLabel by remember(initial) { mutableStateOf(initial?.unitLabel ?: "1 kg") }
    var stockText by remember(initial) { mutableStateOf(initial?.stock?.toString() ?: "50") }
    var imageKey by remember(initial) { mutableStateOf(initial?.imageKey ?: "lele_hidup") }
    var available by remember(initial) { mutableStateOf(initial?.available ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Produk Baru" else "Edit Produk") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Nama Produk") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Kategori", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ProductCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi Produk") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Harga (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Stok") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.75f)
                    )
                }
                OutlinedTextField(
                    value = unitLabel,
                    onValueChange = { unitLabel = it },
                    label = { Text("Satuan (mis. 1 kg, 500 gr)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Foto Produk", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("lele_hidup" to "Hidup", "lele_bersih" to "Bersih", "lele_bumbu" to "Bumbu").forEach { (k, label) ->
                        FilterChip(
                            selected = imageKey == k,
                            onClick = { imageKey = k },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tampilkan di Katalog Pembeli", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = available, onCheckedChange = { available = it })
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val price = priceText.toLongOrNull() ?: 0L
                val stock = stockText.toLongOrNull() ?: 0L
                if (name.trim().length < 2) {
                    errorMsg = "Nama produk minimal 2 karakter."
                } else if (price <= 0L) {
                    errorMsg = "Harga harus lebih dari Rp 0."
                } else {
                    onSave(
                        name.trim(),
                        category,
                        description.trim().ifBlank { "Lele segar kualitas terbaik dari LeleKu Express." },
                        price,
                        unitLabel.trim().ifBlank { "1 kg" },
                        stock,
                        imageKey,
                        available
                    )
                }
            }) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
