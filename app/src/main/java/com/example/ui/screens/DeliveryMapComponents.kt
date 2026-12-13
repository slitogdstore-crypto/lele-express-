package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SunTertiary
import com.example.ui.theme.SunTertiaryContainer
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlin.math.max

fun isConfiguredGoogleMapsKey(): Boolean {
    val key = BuildConfig.MAPS_API_KEY.trim()
    return key.startsWith("AIza") && key.length >= 30
}

@Composable
fun DeliveryRouteMapBox(
    storeName: String,
    storeLat: Double,
    storeLng: Double,
    buyerLat: Double,
    buyerLng: Double,
    buyerSnippet: String,
    courierLat: Double? = null,
    courierLng: Double? = null,
    courierLabel: String? = null,
    interactiveBuyerPin: Boolean = false,
    onBuyerPinChanged: ((Double, Double) -> Unit)? = null,
    heightDp: Int = 210,
    modifier: Modifier = Modifier
) {
    if (isConfiguredGoogleMapsKey()) {
        val storeLatLng = LatLng(storeLat, storeLng)
        val buyerLatLng = LatLng(buyerLat, buyerLng)
        val courierLatLng = if (courierLat != null && courierLng != null) {
            LatLng(courierLat, courierLng)
        } else null

        val focusTarget = courierLatLng ?: buyerLatLng
        val cameraPositionState = rememberCameraPositionState {
            position = CameraPosition.fromLatLngZoom(focusTarget, 13.5f)
        }
        val storeMarkerState = remember(storeLatLng) { MarkerState(position = storeLatLng) }
        val buyerMarkerState = remember { MarkerState(position = buyerLatLng) }
        val courierMarkerState = remember { MarkerState(position = focusTarget) }

        LaunchedEffect(buyerLatLng, courierLatLng) {
            buyerMarkerState.position = buyerLatLng
            if (courierLatLng != null) {
                courierMarkerState.position = courierLatLng
            }
            cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(focusTarget, 13.6f))
        }

        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .clip(RoundedCornerShape(16.dp))
        ) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                uiSettings = MapUiSettings(zoomControlsEnabled = true, myLocationButtonEnabled = false),
                onMapClick = { latLng ->
                    if (interactiveBuyerPin) {
                        onBuyerPinChanged?.invoke(latLng.latitude, latLng.longitude)
                    }
                }
            ) {
                Marker(
                    state = storeMarkerState,
                    title = storeName,
                    snippet = "Lokasi Kolam LeleKu",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                )
                Marker(
                    state = buyerMarkerState,
                    title = "Titik Antar Pembeli",
                    snippet = buyerSnippet,
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)
                )
                if (courierLatLng != null) {
                    Marker(
                        state = courierMarkerState,
                        title = courierLabel ?: "Kurir LeleKu",
                        snippet = "Posisi Kurir Live",
                        icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE)
                    )
                }
                val points = if (courierLatLng != null) {
                    listOf(storeLatLng, courierLatLng, buyerLatLng)
                } else {
                    listOf(storeLatLng, buyerLatLng)
                }
                Polyline(
                    points = points,
                    color = MaterialTheme.colorScheme.primary,
                    width = 9f
                )
            }
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = SunTertiaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = SunTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Radar GPS Aktif. Untuk ubin Google Maps, gunakan API Key Maps SDK for Android (awalan AIza...) di panel Secrets.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SunTertiary
                    )
                }
            }

            InteractiveGpsRouteCanvas(
                storeLat = storeLat,
                storeLng = storeLng,
                buyerLat = buyerLat,
                buyerLng = buyerLng,
                courierLat = courierLat,
                courierLng = courierLng,
                interactiveBuyerPin = interactiveBuyerPin,
                onBuyerPinChanged = onBuyerPinChanged,
                heightDp = heightDp
            )
        }
    }
}

@Composable
private fun InteractiveGpsRouteCanvas(
    storeLat: Double,
    storeLng: Double,
    buyerLat: Double,
    buyerLng: Double,
    courierLat: Double?,
    courierLng: Double?,
    interactiveBuyerPin: Boolean,
    onBuyerPinChanged: ((Double, Double) -> Unit)?,
    heightDp: Int
) {
    val allLats = listOfNotNull(storeLat, buyerLat, courierLat)
    val allLngs = listOfNotNull(storeLng, buyerLng, courierLng)
    val minLat = (allLats.minOrNull() ?: storeLat) - 0.015
    val maxLat = (allLats.maxOrNull() ?: storeLat) + 0.015
    val minLng = (allLngs.minOrNull() ?: storeLng) - 0.015
    val maxLng = (allLngs.maxOrNull() ?: storeLng) + 0.015
    val latSpan = max(0.025, maxLat - minLat)
    val lngSpan = max(0.025, maxLng - minLng)

    val primaryColor = MaterialTheme.colorScheme.primary
    val bgTop = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val bgBottom = MaterialTheme.colorScheme.surfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(interactiveBuyerPin, minLat, minLng, latSpan, lngSpan) {
                    if (!interactiveBuyerPin || onBuyerPinChanged == null) return@pointerInput
                    detectTapGestures { offset ->
                        val pad = 36f
                        val usableW = (size.width - pad * 2).coerceAtLeast(1f)
                        val usableH = (size.height - pad * 2).coerceAtLeast(1f)
                        val normX = ((offset.x - pad) / usableW).coerceIn(0f, 1f)
                        val normY = ((offset.y - pad) / usableH).coerceIn(0f, 1f)
                        val tappedLng = minLng + normX * lngSpan
                        val tappedLat = (minLat + latSpan) - normY * latSpan
                        onBuyerPinChanged(tappedLat, tappedLng)
                    }
                }
        ) {
            val pad = 36f
            val usableW = (size.width - pad * 2).coerceAtLeast(1f)
            val usableH = (size.height - pad * 2).coerceAtLeast(1f)

            // Grid lines
            for (i in 1..4) {
                val x = size.width * (i / 5f)
                val y = size.height * (i / 5f)
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
            }

            fun toOffset(lat: Double, lng: Double): Offset {
                val nx = ((lng - minLng) / lngSpan).toFloat().coerceIn(0.05f, 0.95f)
                val ny = (1.0 - ((lat - minLat) / latSpan)).toFloat().coerceIn(0.05f, 0.95f)
                return Offset(pad + nx * usableW, pad + ny * usableH)
            }

            val storePt = toOffset(storeLat, storeLng)
            val buyerPt = toOffset(buyerLat, buyerLng)
            val courierPt = if (courierLat != null && courierLng != null) toOffset(courierLat, courierLng) else null

            // Dashed route line
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
            if (courierPt != null) {
                drawLine(
                    color = primaryColor,
                    start = storePt,
                    end = courierPt,
                    strokeWidth = 7f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = primaryColor.copy(alpha = 0.45f),
                    start = courierPt,
                    end = buyerPt,
                    strokeWidth = 6f,
                    pathEffect = dashEffect,
                    cap = StrokeCap.Round
                )
            } else {
                drawLine(
                    color = primaryColor,
                    start = storePt,
                    end = buyerPt,
                    strokeWidth = 7f,
                    pathEffect = dashEffect,
                    cap = StrokeCap.Round
                )
            }

            // Store pin (Azure)
            drawCircle(color = primaryColor.copy(alpha = 0.25f), radius = 28f, center = storePt)
            drawCircle(color = primaryColor, radius = 14f, center = storePt)
            drawCircle(color = Color.White, radius = 5f, center = storePt)

            // Buyer pin (Green)
            drawCircle(color = SuccessGreen.copy(alpha = 0.25f), radius = 28f, center = buyerPt)
            drawCircle(color = SuccessGreen, radius = 14f, center = buyerPt)
            drawCircle(color = Color.White, radius = 5f, center = buyerPt)

            // Courier pin (Amber/Orange)
            if (courierPt != null) {
                drawCircle(color = SunTertiary.copy(alpha = 0.3f), radius = 32f, center = courierPt)
                drawCircle(color = SunTertiary, radius = 15f, center = courierPt)
                drawCircle(color = Color.White, radius = 5f, center = courierPt)
            }
        }

        // Legend overlay
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("● Kolam", style = MaterialTheme.typography.labelSmall, color = primaryColor, fontWeight = FontWeight.SemiBold)
                if (courierLat != null) {
                    Text("● Kurir", style = MaterialTheme.typography.labelSmall, color = SunTertiary, fontWeight = FontWeight.SemiBold)
                }
                Text("● Pembeli", style = MaterialTheme.typography.labelSmall, color = SuccessGreen, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
