package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.rememberAsyncImagePainter
import com.example.core.calculateDistanceKm
import com.example.core.calculateShippingFee
import com.example.core.formatRupiah
import com.example.data.model.CartItem
import com.example.data.model.PaymentMethod
import com.example.data.model.StoreConfig
import com.example.data.model.UserProfile
import com.example.ui.theme.AquaSecondary
import com.example.ui.theme.AquaSecondaryContainer
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.SunTertiary
import com.example.ui.theme.SunTertiaryContainer
import com.example.ui.viewmodel.AiVerifyUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    profile: UserProfile,
    cart: List<CartItem>,
    storeConfig: StoreConfig,
    buyerLocation: Pair<Double, Double>,
    gpsAccuracyLabel: String?,
    gpsBusy: Boolean,
    aiVerifyState: AiVerifyUiState,
    checkoutBusy: Boolean,
    onBack: () -> Unit,
    onFetchGps: () -> Unit,
    onSetCoordinates: (Double, Double) -> Unit,
    onVerifyImage: (Uri, Long, PaymentMethod) -> Unit,
    onResetAi: () -> Unit,
    onPlaceOrder: (PaymentMethod, String, String) -> Unit,
    onCopyFeedback: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var selectedMethod by remember { mutableStateOf(PaymentMethod.QRIS) }
    var deliveryAddress by remember(profile) { mutableStateOf(profile.address) }
    var notes by remember { mutableStateOf("") }

    val distanceKm = remember(storeConfig, buyerLocation) {
        calculateDistanceKm(
            storeConfig.storeLat,
            storeConfig.storeLng,
            buyerLocation.first,
            buyerLocation.second
        )
    }
    val shippingFee = remember(distanceKm, storeConfig) {
        calculateShippingFee(distanceKm, storeConfig.baseShippingFee, storeConfig.shippingFeePerKm)
    }
    val withinRange = distanceKm <= storeConfig.maxDeliveryKm
    val subtotal = cart.sumOf { it.lineTotal }
    val totalAmount = subtotal + shippingFee

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onVerifyImage(uri, totalAmount, selectedMethod)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) onFetchGps()
    }

    LaunchedEffect(selectedMethod) {
        if (selectedMethod == PaymentMethod.COD) {
            val hasFine = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (hasFine) {
                onFetchGps()
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Checkout Pesanan") },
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
            // 1. Lokasi Pengantaran & Google Maps GPS
            item {
                DeliveryGpsMapCard(
                    storeConfig = storeConfig,
                    buyerLocation = buyerLocation,
                    gpsAccuracyLabel = gpsAccuracyLabel,
                    gpsBusy = gpsBusy,
                    distanceKm = distanceKm,
                    shippingFee = shippingFee,
                    withinRange = withinRange,
                    deliveryAddress = deliveryAddress,
                    onAddressChange = { deliveryAddress = it },
                    onFetchGps = {
                        val hasFine = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasFine) {
                            onFetchGps()
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    onMapPinChange = onSetCoordinates
                )
            }

            // 2. Ringkasan Biaya
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Rincian Belanja", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        cart.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${item.quantity}x ${item.product.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(formatRupiah(item.lineTotal), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Subtotal", style = MaterialTheme.typography.bodyMedium)
                            Text(formatRupiah(subtotal), style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ongkir GPS ($distanceKm km)", style = MaterialTheme.typography.bodyMedium)
                            Text(formatRupiah(shippingFee), style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Tagihan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                formatRupiah(totalAmount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 3. Metode Pembayaran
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
                        Text("Metode Pembayaran", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        PaymentMethodOption(
                            selected = selectedMethod == PaymentMethod.QRIS,
                            title = "QRIS Instan (Verifikasi AI)",
                            subtitle = "Pindai QRIS & unggah bukti agar AI konfirmasi otomatis",
                            icon = Icons.Rounded.QrCode2,
                            onClick = {
                                selectedMethod = PaymentMethod.QRIS
                                onResetAi()
                            }
                        )
                        PaymentMethodOption(
                            selected = selectedMethod == PaymentMethod.BANK_TRANSFER,
                            title = "Transfer Bank Manual (Verifikasi AI)",
                            subtitle = "Transfer ke rekening toko, AI membaca nominal struk otomatis",
                            icon = Icons.Rounded.AccountBalance,
                            onClick = {
                                selectedMethod = PaymentMethod.BANK_TRANSFER
                                onResetAi()
                            }
                        )
                        PaymentMethodOption(
                            selected = selectedMethod == PaymentMethod.COD,
                            title = "COD — Bayar di Tempat (GPS Akurat)",
                            subtitle = "Kurir mengantar ke titik GPS dengan ongkir otomatis",
                            icon = Icons.Rounded.LocalShipping,
                            onClick = {
                                selectedMethod = PaymentMethod.COD
                                onResetAi()
                            }
                        )
                    }
                }
            }

            // 4. Panel Pembayaran Digital + AI Verifier
            if (selectedMethod == PaymentMethod.QRIS || selectedMethod == PaymentMethod.BANK_TRANSFER) {
                item {
                    DigitalPaymentAndAiSection(
                        method = selectedMethod,
                        storeConfig = storeConfig,
                        totalAmount = totalAmount,
                        aiVerifyState = aiVerifyState,
                        onCopyAccount = { acc ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Rekening LeleKu", acc))
                            onCopyFeedback("Nomor rekening disalin: $acc")
                        },
                        onPickProof = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }
            }

            // 5. Catatan & Tombol Buat Pesanan
            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Catatan untuk penjual / kurir (opsional)") },
                    placeholder = { Text("Contoh: Tolong bersihkan ekstra, pagar warna biru") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                val canSubmit = cart.isNotEmpty() &&
                    deliveryAddress.trim().length >= 5 &&
                    (selectedMethod != PaymentMethod.COD || withinRange) &&
                    aiVerifyState !is AiVerifyUiState.Analyzing

                Button(
                    onClick = { onPlaceOrder(selectedMethod, deliveryAddress, notes) },
                    enabled = canSubmit && !checkoutBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("submit_order_button")
                ) {
                    if (checkoutBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Memproses Pesanan…")
                    } else {
                        Text(
                            text = when (selectedMethod) {
                                PaymentMethod.COD -> "Pesan COD Sekarang (${formatRupiah(totalAmount)})"
                                else -> if (aiVerifyState is AiVerifyUiState.Verified) {
                                    "Kirim Pesanan Terverifikasi (${formatRupiah(totalAmount)})"
                                } else {
                                    "Buat Pesanan & Bayar Nanti (${formatRupiah(totalAmount)})"
                                }
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun DeliveryGpsMapCard(
    storeConfig: StoreConfig,
    buyerLocation: Pair<Double, Double>,
    gpsAccuracyLabel: String?,
    gpsBusy: Boolean,
    distanceKm: Double,
    shippingFee: Long,
    withinRange: Boolean,
    deliveryAddress: String,
    onAddressChange: (String) -> Unit,
    onFetchGps: () -> Unit,
    onMapPinChange: (Double, Double) -> Unit
) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Lokasi GPS & Ongkir Otomatis", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Ketuk peta untuk geser pin atau gunakan GPS akurat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onFetchGps,
                    enabled = !gpsBusy,
                    modifier = Modifier.testTag("checkout_gps_button")
                ) {
                    if (gpsBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("GPS")
                    }
                }
            }

            DeliveryRouteMapBox(
                storeName = storeConfig.storeName,
                storeLat = storeConfig.storeLat,
                storeLng = storeConfig.storeLng,
                buyerLat = buyerLocation.first,
                buyerLng = buyerLocation.second,
                buyerSnippet = "Jarak $distanceKm km",
                interactiveBuyerPin = true,
                onBuyerPinChanged = onMapPinChange,
                heightDp = 200
            )

            Surface(
                color = if (withinRange) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else DangerRedContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (withinRange) "Jarak GPS: $distanceKm km" else "Di luar jangkauan ($distanceKm km > ${storeConfig.maxDeliveryKm} km)",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (withinRange) MaterialTheme.colorScheme.primary else DangerRed
                        )
                        Text(
                            text = gpsAccuracyLabel ?: "${"%.5f".format(buyerLocation.first)}, ${"%.5f".format(buyerLocation.second)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = formatRupiah(shippingFee),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (withinRange) MaterialTheme.colorScheme.primary else DangerRed
                    )
                }
            }

            OutlinedTextField(
                value = deliveryAddress,
                onValueChange = onAddressChange,
                label = { Text("Alamat Pengantaran Lengkap") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_address_input")
            )
        }
    }
}

@Composable
private fun PaymentMethodOption(
    selected: Boolean,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            RadioButton(selected = selected, onClick = onClick)
        }
    }
}

@Composable
private fun DigitalPaymentAndAiSection(
    method: PaymentMethod,
    storeConfig: StoreConfig,
    totalAmount: Long,
    aiVerifyState: AiVerifyUiState,
    onCopyAccount: (String) -> Unit,
    onPickProof: () -> Unit
) {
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
            if (method == PaymentMethod.QRIS) {
                Text("Scan QRIS ${storeConfig.qrisMerchantName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White, RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        QrisVectorMatrix(
                            seed = "${storeConfig.qrisMerchantName}:$totalAmount",
                            modifier = Modifier.size(150.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Nominal: ${formatRupiah(totalAmount)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Text("Instruksi Transfer Bank", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${storeConfig.bankName} • a.n. ${storeConfig.bankAccountHolder}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                storeConfig.bankAccountNumber,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text("Nominal tepat: ${formatRupiah(totalAmount)}", style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(onClick = { onCopyAccount(storeConfig.bankAccountNumber) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin nomor rekening")
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AquaSecondary)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Verifikasi Otomatis AI Bukti Pembayaran",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                "Unggah screenshot bukti transfer atau QRIS. AI akan membaca nominal, pengirim, dan kode referensi secara otomatis agar pesanan langsung terkonfirmasi.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
                onClick = onPickProof,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("upload_transfer_proof_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Unggah Bukti Transfer / QRIS")
            }

            when (aiVerifyState) {
                is AiVerifyUiState.Idle -> Unit
                is AiVerifyUiState.Analyzing -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "AI sedang membaca struk transfer dan mencocokkan nominal ${formatRupiah(totalAmount)}…",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                is AiVerifyUiState.Error -> {
                    Surface(
                        color = DangerRedContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiVerifyState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = DangerRed,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                is AiVerifyUiState.Verified -> {
                    val res = aiVerifyState.result
                    val autoOk = res.validTransferProof && res.amountMatches && res.confidencePercent >= 75
                    Surface(
                        color = if (autoOk) AquaSecondaryContainer else SunTertiaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = rememberAsyncImagePainter(aiVerifyState.imageUri),
                                    contentDescription = "Bukti transfer",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (autoOk) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = if (autoOk) AquaSecondary else SunTertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (autoOk) "Terverifikasi Otomatis (${res.confidencePercent}%)" else "Perlu Tinjauan Penjual (${res.confidencePercent}%)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (autoOk) AquaSecondary else SunTertiary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Terbaca: ${formatRupiah(res.detectedAmount)} • ${res.bankOrWallet}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "Pengirim: ${res.senderName} • Ref: ${res.referenceCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = res.summary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QrisVectorMatrix(seed: String, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val grid = 15
        val cell = size.width / grid
        val hashSeed = seed.hashCode()
        for (r in 0 until grid) {
            for (c in 0 until grid) {
                val isFinder = (r < 4 && c < 4) || (r < 4 && c >= grid - 4) || (r >= grid - 4 && c < 4)
                val isFinderBorder = isFinder && (
                    r == 0 || r == 3 || r == grid - 1 || r == grid - 4 ||
                        c == 0 || c == 3 || c == grid - 1 || c == grid - 4
                    )
                val isFinderCenter = (r in 1..2 && c in 1..2) ||
                    (r in 1..2 && c in (grid - 3)..(grid - 2)) ||
                    (r in (grid - 3)..(grid - 2) && c in 1..2)
                val pseudo = ((r * 31 + c * 17 + hashSeed) and 1) == 0
                if (isFinderBorder || isFinderCenter || (!isFinder && pseudo)) {
                    drawRect(
                        color = Color(0xFF0F172A),
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell * 0.9f, cell * 0.9f)
                    )
                }
            }
        }
    }
}
