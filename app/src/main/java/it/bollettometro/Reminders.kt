package it.bollettometro

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.work.*
import it.bollettometro.domain.BillType
import it.bollettometro.domain.Calc
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Notifica locale quando è attesa la prossima bolletta. */
class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val type = BillType.valueOf(inputData.getString("type") ?: return Result.failure())
        val context = applicationContext
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return Result.success()
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("bollette", "Promemoria bollette", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        manager.notify(
            type.ordinal,
            NotificationCompat.Builder(context, "bollette")
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("Da ricordare")
                .setContentText("Dovrebbe arrivare la bolletta ${type.ofThe}")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        )
        return Result.success()
    }

    companion object {
        fun schedule(context: Context, type: BillType, inserted: LocalDate) {
            val at = Calc.dueDate(inserted, type).atTime(10, 0)
            val delay = Duration.between(LocalDateTime.now(), at).toMillis().coerceAtLeast(0)
            WorkManager.getInstance(context).enqueueUniqueWork(
                "promemoria-${type.name}",
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf("type" to type.name))
                    .build()
            )
        }
    }
}
