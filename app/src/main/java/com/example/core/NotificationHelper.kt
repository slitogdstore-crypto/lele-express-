package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

object NotificationHelper {
    const val CHANNEL_ORDER_UPDATES = "leleku_order_updates"
    private const val CHANNEL_NAME = "Status Pesanan & Pengiriman"
    private const val CHANNEL_DESC = "Notifikasi konfirmasi pesanan, verifikasi AI, dan pelacakan kurir berkala"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ORDER_UPDATES)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ORDER_UPDATES,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CHANNEL_DESC
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showOrderNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ORDER_UPDATES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
        }
    }

    fun schedulePeriodicTracking(context: Context, userId: String) {
        val request = PeriodicWorkRequestBuilder<DeliveryTrackingWorker>(15, TimeUnit.MINUTES)
            .setInputData(workDataOf("userId" to userId))
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            "leleku_periodic_tracking_$userId",
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelPeriodicTracking(context: Context, userId: String) {
        WorkManager.getInstance(context.applicationContext)
            .cancelUniqueWork("leleku_periodic_tracking_$userId")
    }
}

class DeliveryTrackingWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val currentUser = FirebaseAuth.getInstance().currentUser ?: return Result.success()
        val uid = inputData.getString("userId") ?: currentUser.uid
        if (uid != currentUser.uid) return Result.success()

        return try {
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)
            val snapshot = db.collection("orders")
                .whereEqualTo("userId", uid)
                .get()
                .await()

            val activeOrders = snapshot.toObjects(
                Order::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).filter { order ->
                val status = order.statusEnum()
                status == OrderStatus.TERKONFIRMASI ||
                    status == OrderStatus.DIPROSES ||
                    status == OrderStatus.DIKIRIM
            }

            activeOrders.forEach { order ->
                val status = order.statusEnum()
                val remainingKm = calculateDistanceKm(
                    order.courierLat,
                    order.courierLng,
                    order.buyerLat,
                    order.buyerLng
                )
                val body = when (status) {
                    OrderStatus.DIKIRIM ->
                        "Kurir ${order.courierName} berjarak $remainingKm km dari lokasi Anda (estimasi ${estimateEtaMinutes(remainingKm)} menit)."
                    OrderStatus.DIPROSES ->
                        "Pesanan #${order.id.takeLast(6).uppercase()} sedang dikemas segar oleh tim LeleKu Express."
                    else ->
                        "Pesanan #${order.id.takeLast(6).uppercase()} sudah terkonfirmasi dan menunggu penyiapan."
                }
                NotificationHelper.showOrderNotification(
                    context = applicationContext,
                    notificationId = order.id.hashCode(),
                    title = "Pembaruan Status LeleKu Express",
                    body = body
                )
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
