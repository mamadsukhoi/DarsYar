package ir.darsyar.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.work.Worker
import androidx.work.WorkerParameters

class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val title = inputData.getString("title") ?: "یادآوری درس‌یار"
        val subject = inputData.getString("subject").orEmpty()
        val message = inputData.getString("message") ?: if (subject.isBlank()) title else "$title · $subject"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "darsyar_reminders"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(channelId, "یادآورهای درسی", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "یادآوری کلاس‌ها، امتحان‌ها، تکالیف و مرور درس"
            })
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.app.Notification.Builder(applicationContext, channelId)
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(applicationContext)
        }
        val notification = builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("درس‌یار · وقتشه برنامه‌ات رو انجام بدی")
            .setContentText(message)
            .setStyle(android.app.Notification.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .build()
        return try {
            manager.notify((System.currentTimeMillis() + id.hashCode()).toInt(), notification)
            Result.success()
        } catch (_: SecurityException) {
            Result.success()
        }
    }
}