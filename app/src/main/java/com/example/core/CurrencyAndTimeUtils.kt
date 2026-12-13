package com.example.core

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

private val indoLocale = Locale("id", "ID")

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(indoLocale)
    val prefix = if (amount < 0) "-Rp " else "Rp "
    return prefix + formatter.format(kotlin.math.abs(amount))
}

fun formatTimestamp(timestamp: Timestamp?, pattern: String = "dd MMM yyyy, HH:mm"): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat(pattern, indoLocale).format(date)
}

fun formatDayKey(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat("dd/MM", indoLocale).format(date)
}

fun formatMonthKey(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat("MMMM yyyy", indoLocale).format(date)
}

/**
 * Menghitung jarak akurat antar koordinat GPS menggunakan rumus Haversine (dalam km).
 */
fun calculateDistanceKm(
    lat1: Double,
    lng1: Double,
    lat2: Double,
    lng2: Double
): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(dLng / 2) * sin(dLng / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    val rawKm = earthRadiusKm * c
    return (rawKm * 100.0).roundToInt() / 100.0
}

/**
 * Menghitung ongkir otomatis berdasarkan jarak GPS pembeli ke kolam toko.
 * Dibulatkan ke kelipatan Rp 500 terdekat.
 */
fun calculateShippingFee(
    distanceKm: Double,
    baseFee: Long,
    feePerKm: Long
): Long {
    val raw = baseFee + (distanceKm * feePerKm).roundToLong()
    val rounded = ((raw + 250L) / 500L) * 500L
    return max(baseFee, rounded)
}

fun estimateEtaMinutes(distanceKm: Double): Int {
    val travelMins = (distanceKm * 3.5).roundToInt()
    return max(5, travelMins)
}
