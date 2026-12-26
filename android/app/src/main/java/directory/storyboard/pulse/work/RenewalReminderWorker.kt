package directory.storyboard.pulse.work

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
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import directory.storyboard.pulse.MainActivity
import directory.storyboard.pulse.data.RenewalMath
import directory.storyboard.pulse.data.SubscriptionStore
import directory.storyboard.pulse.widget.PulseWidget
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class RenewalReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = SubscriptionStore(applicationContext)
        // Refresh widgets daily so "in X days" stays accurate
        PulseWidget().updateAll(applicationContext)

        if (!store.remindersEnabled) return Result.success()
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        val tomorrowKey = tomorrow.toString()
        if (store.lastNotifiedDate == tomorrowKey) return Result.success()

        val dueTomorrow = RenewalMath.upcomingCharges(store.loadSubscriptions(), today)
            .filter { it.daysUntil == 1L }
        if (dueTomorrow.isEmpty()) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        ensureChannel(applicationContext)
        val summary = dueTomorrow.joinToString(", ") {
            it.subscription.service + " (" + RenewalMath.formatNative(it.subscription.amount, it.subscription.currency) + ")"
        }
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_SELECTED_DATE, tomorrowKey)
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle("Renewing tomorrow")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(NOTIF_ID, notif)
        store.lastNotifiedDate = tomorrowKey
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "pulse_renewal_reminder"
        private const val CHANNEL_ID = "pulse_renewals"
        private const val NOTIF_ID = 4201

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Renewal reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Day-before alerts for upcoming subscription charges"
            }
            nm.createNotificationChannel(channel)
        }

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<RenewalReminderWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
