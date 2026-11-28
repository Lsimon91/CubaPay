package cu.cubapay.sdk

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

/** Keeps the payment process alive while the user completes the Transfermóvil operation. */
class CubaPayNotificationService : Service() {
    private val manager by lazy { getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager }
    override fun onCreate() { super.onCreate(); createChannel() }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "CubaPay"
        val message = intent?.getStringExtra(EXTRA_MESSAGE) ?: "Preparando operación de pago…"
        val terminal = intent?.getBooleanExtra(EXTRA_TERMINAL, false) ?: false
        val notification = buildNotification(title, message, !terminal)
        if (!terminal) {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else startForeground(NOTIFICATION_ID, notification)
        } else {
            manager.notify(NOTIFICATION_ID, notification)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }
    private fun buildNotification(title: String, message: String, ongoing: Boolean): Notification {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        val pending = launch?.let { PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title).setContentText(message).setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setOngoing(ongoing).setAutoCancel(!ongoing).setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS).setContentIntent(pending).build()
    }
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Estado de pagos CubaPay", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Progreso y confirmación de pagos Apklis" })
    }
    override fun onBind(intent: Intent?): IBinder? = null
    companion object {
        private const val CHANNEL_ID = "cubapay_payments"
        private const val NOTIFICATION_ID = 48120
        private const val FINAL_NOTIFICATION_ID = 48121
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_MESSAGE = "message"
        private const val EXTRA_TERMINAL = "terminal"
        fun update(context: Context, title: String, message: String, terminal: Boolean = false) {
            val i = Intent(context, CubaPayNotificationService::class.java).putExtra(EXTRA_TITLE, title).putExtra(EXTRA_MESSAGE, message).putExtra(EXTRA_TERMINAL, terminal)
            try {
                if (terminal) {
                    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Estado de pagos CubaPay", NotificationManager.IMPORTANCE_DEFAULT))
                    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
                    val pending = launch?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
                    val notification = NotificationCompat.Builder(context, CHANNEL_ID).setSmallIcon(android.R.drawable.stat_sys_download)
                        .setContentTitle(title).setContentText(message).setStyle(NotificationCompat.BigTextStyle().bigText(message))
                        .setAutoCancel(true).setContentIntent(pending).setCategory(NotificationCompat.CATEGORY_STATUS).build()
                    context.stopService(i)
                    manager.notify(FINAL_NOTIFICATION_ID, notification)
                } else if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
            } catch (e: Exception) { CubaPayLog.w(context, "No se pudo actualizar la notificación de pago", e) }
        }
    }
}
