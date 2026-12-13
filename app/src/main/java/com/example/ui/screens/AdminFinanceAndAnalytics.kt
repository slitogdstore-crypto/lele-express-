package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatRupiah
import com.example.core.formatTimestamp
import com.example.data.model.CashflowEntry
import com.example.data.model.CashflowType
import com.example.data.model.StoreConfig
import com.example.data.model.UiState
import com.example.ui.theme.AquaSecondary
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.SunTertiary
import com.example.ui.theme.SunTertiaryContainer
import com.example.ui.viewmodel.AdminAnalyticsSummary
import com.example.ui.viewmodel.DailySalesBar

@Composable
fun AdminAnalyticsTab(
    summary: AdminAnalyticsSummary,
    storeConfig: StoreConfig,
    onOpenStoreConfig: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Analitik Penjualan", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = storeConfig.storeName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = onOpenStoreConfig) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Toko & Ongkir")
                }
            }
        }

        // KPI Harian
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricBox(
                    title = "Omzet Hari Ini",
                    value = formatRupiah(summary.todayRevenue),
                    subtitle = "${summary.todayOrders} pesanan",
                    highlight = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    title = "Pesanan Aktif",
                    value = "${summary.activeOrders}",
                    subtitle = "Perlu diproses/kirim",
                    highlight = AquaSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Grafik Penjualan Harian 7 Hari
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Grafik Penjualan Harian (7 Hari Terakhir)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    DailySalesBarChart(bars = summary.dailyBars)
                }
            }
        }

        // Laporan Bulanan
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Laporan Bulanan (${summary.monthLabel})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider()
                    ReportRow("Total Pendapatan Bulan Ini", formatRupiah(summary.monthlyRevenue), bold = true)
                    ReportRow("Pesanan Tervalidasi / Selesai", "${summary.monthlyCompletedOrders} transaksi")
                    ReportRow("Total Unit Terjual", "${summary.monthlyUnitsSold} item")
                    ReportRow("Produk Terlaris", summary.topProductName)
                    ReportRow("Metode Pembayaran Terfavorit", summary.popularPaymentMethod)
                }
            }
        }
    }
}

@Composable
private fun DailySalesBarChart(bars: List<DailySalesBar>) {
    val maxRevenue = (bars.maxOfOrNull { it.revenue } ?: 0L).coerceAtLeast(1L)
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .padding(top = 8.dp)
        ) {
            if (bars.isEmpty()) return@Canvas
            val slotWidth = size.width / bars.size
            val barWidth = slotWidth * 0.52f
            bars.forEachIndexed { idx, bar ->
                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                val ratio = (bar.revenue.toFloat() / maxRevenue.toFloat()).coerceIn(0f, 1f)
                val barHeight = (size.height * ratio).coerceAtLeast(if (bar.revenue > 0) 10f else 0f)
                if (barHeight > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            bars.forEach { bar ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = bar.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${bar.orderCount}x",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun AdminCashflowTab(
    summary: AdminAnalyticsSummary,
    cashflowState: UiState<List<CashflowEntry>>,
    onOpenStoreConfig: () -> Unit,
    onAddEntry: (CashflowType, String, String, Long, String) -> Unit,
    onDeleteEntry: (String) -> Unit
) {
    var showAddCashflowDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Arus Kas & Laba/Rugi", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = onOpenStoreConfig) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rekening")
                    }
                }
            }

            // Ringkasan Laba / Rugi Real-Time
            item {
                val profitPositive = summary.netProfit >= 0L
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (profitPositive) SuccessGreenContainer.copy(alpha = 0.7f) else DangerRedContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (profitPositive) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                                contentDescription = null,
                                tint = if (profitPositive) SuccessGreen else DangerRed
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (profitPositive) "Laba Bersih Real-Time" else "Rugi Bersih Real-Time",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (profitPositive) SuccessGreen else DangerRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = formatRupiah(summary.netProfit),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (profitPositive) SuccessGreen else DangerRed
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        ReportRow("Pemasukan Pesanan", formatRupiah(summary.orderIncomeTotal))
                        ReportRow("Pemasukan Lainnya", formatRupiah(summary.manualIncomeTotal))
                        ReportRow("Pengeluaran Operasional", "-${formatRupiah(summary.expenseTotal)}")
                        ReportRow("Kerugian / Ikan Susut", "-${formatRupiah(summary.lossTotal)}")
                    }
                }
            }

            item {
                Text("Buku Kas & Kerugian Terbaru", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            when (cashflowState) {
                is UiState.Loading -> item { LoadingStateView("Memuat arus kas…", Modifier.height(160.dp)) }
                is UiState.Error -> item { ErrorStateView(cashflowState.message) }
                is UiState.Success -> {
                    val entries = cashflowState.data
                    if (entries.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.TrendingDown,
                                title = "Belum ada catatan kas manual",
                                subtitle = "Catat biaya pakan, bibit, listrik kolam, atau kerugian lele mati/susut dengan tombol +."
                            )
                        }
                    } else {
                        items(entries, key = { it.id }) { entry ->
                            CashflowEntryCard(entry = entry, onDelete = { onDeleteEntry(entry.id) })
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddCashflowDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_cashflow_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Catat Arus Kas atau Kerugian")
        }
    }

    if (showAddCashflowDialog) {
        AddCashflowDialog(
            onDismiss = { showAddCashflowDialog = false },
            onSave = { type, cat, title, amount, notes ->
                onAddEntry(type, cat, title, amount, notes)
                showAddCashflowDialog = false
            }
        )
    }
}

@Composable
private fun CashflowEntryCard(
    entry: CashflowEntry,
    onDelete: () -> Unit
) {
    val type = entry.typeEnum()
    val (bg, fg, sign) = when (type) {
        CashflowType.INCOME -> Triple(SuccessGreenContainer, SuccessGreen, "+")
        CashflowType.EXPENSE -> Triple(SunTertiaryContainer, SunTertiary, "-")
        CashflowType.LOSS -> Triple(DangerRedContainer, DangerRed, "-")
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(color = bg, shape = RoundedCornerShape(50)) {
                        Text(
                            text = type.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = fg,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = entry.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(entry.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (!entry.notes.isNullOrBlank()) {
                    Text(entry.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(formatTimestamp(entry.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$sign${formatRupiah(entry.amount)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = fg
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus catatan", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun AddCashflowDialog(
    onDismiss: () -> Unit,
    onSave: (CashflowType, String, String, Long, String) -> Unit
) {
    var type by remember { mutableStateOf(CashflowType.EXPENSE) }
    var category by remember { mutableStateOf("Pakan & Bibit") }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Arus Kas / Kerugian") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Jenis Pencatatan", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CashflowType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                category = when (t) {
                                    CashflowType.INCOME -> "Penjualan Kolam"
                                    CashflowType.EXPENSE -> "Pakan & Bibit"
                                    CashflowType.LOSS -> "Lele Mati / Susut"
                                }
                            },
                            label = { Text(t.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("Judul / Keterangan Singkat") },
                    placeholder = { Text("Mis. Beli pakan pelet 2 sak / Susut pengiriman") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() }; errorMsg = null },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan tambahan (opsional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountText.toLongOrNull() ?: 0L
                if (title.trim().length < 2) {
                    errorMsg = "Isi judul catatan."
                } else if (amt <= 0L) {
                    errorMsg = "Nominal harus lebih dari Rp 0."
                } else {
                    onSave(type, category.trim().ifBlank { type.label }, title.trim(), amt, notes.trim())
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

@Composable
fun StoreConfigEditorDialog(
    currentConfig: StoreConfig,
    onDismiss: () -> Unit,
    onSave: (StoreConfig) -> Unit
) {
    var storeName by remember(currentConfig) { mutableStateOf(currentConfig.storeName) }
    var storeLat by remember(currentConfig) { mutableStateOf(currentConfig.storeLat.toString()) }
    var storeLng by remember(currentConfig) { mutableStateOf(currentConfig.storeLng.toString()) }
    var baseFee by remember(currentConfig) { mutableStateOf(currentConfig.baseShippingFee.toString()) }
    var feePerKm by remember(currentConfig) { mutableStateOf(currentConfig.shippingFeePerKm.toString()) }
    var maxKm by remember(currentConfig) { mutableStateOf(currentConfig.maxDeliveryKm.toString()) }
    var bankName by remember(currentConfig) { mutableStateOf(currentConfig.bankName) }
    var bankAcc by remember(currentConfig) { mutableStateOf(currentConfig.bankAccountNumber) }
    var bankHolder by remember(currentConfig) { mutableStateOf(currentConfig.bankAccountHolder) }
    var qrisName by remember(currentConfig) { mutableStateOf(currentConfig.qrisMerchantName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pengaturan Toko & Ongkir GPS") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("Nama Toko") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = storeLat, onValueChange = { storeLat = it }, label = { Text("Lat Kolam") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = storeLng, onValueChange = { storeLng = it }, label = { Text("Lng Kolam") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = baseFee, onValueChange = { baseFee = it.filter { c -> c.isDigit() } }, label = { Text("Ongkir Dasar") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = feePerKm, onValueChange = { feePerKm = it.filter { c -> c.isDigit() } }, label = { Text("Per Km (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = maxKm, onValueChange = { maxKm = it }, label = { Text("Maks. Jarak Kirim (km)") }, singleLine = true)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Nama Bank") }, singleLine = true)
                OutlinedTextField(value = bankAcc, onValueChange = { bankAcc = it }, label = { Text("Nomor Rekening") }, singleLine = true)
                OutlinedTextField(value = bankHolder, onValueChange = { bankHolder = it }, label = { Text("Atas Nama Rekening") }, singleLine = true)
                OutlinedTextField(value = qrisName, onValueChange = { qrisName = it }, label = { Text("Nama Merchant QRIS") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    currentConfig.copy(
                        storeName = storeName.ifBlank { currentConfig.storeName },
                        storeLat = storeLat.toDoubleOrNull() ?: currentConfig.storeLat,
                        storeLng = storeLng.toDoubleOrNull() ?: currentConfig.storeLng,
                        baseShippingFee = baseFee.toLongOrNull() ?: currentConfig.baseShippingFee,
                        shippingFeePerKm = feePerKm.toLongOrNull() ?: currentConfig.shippingFeePerKm,
                        maxDeliveryKm = maxKm.toDoubleOrNull() ?: currentConfig.maxDeliveryKm,
                        bankName = bankName.ifBlank { currentConfig.bankName },
                        bankAccountNumber = bankAcc.ifBlank { currentConfig.bankAccountNumber },
                        bankAccountHolder = bankHolder.ifBlank { currentConfig.bankAccountHolder },
                        qrisMerchantName = qrisName.ifBlank { currentConfig.qrisMerchantName }
                    )
                )
            }) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun MetricBox(
    title: String,
    value: String,
    subtitle: String,
    highlight: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = highlight)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReportRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
