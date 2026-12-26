package co.glp1prices.app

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
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

/** Refill reminders, five days before and on the day. The words name no medicine and no seller, since a lock screen is read by others. */
object Reminders {
    const val CHANNEL = "refills"
    private val daysBefore = listOf(5, 0)

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Refill reminders", NotificationManager.IMPORTANCE_DEFAULT)
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
        NotificationManagerCompat.from(context).createNotificationChannel(NotificationChannel(DoseReminders.CHANNEL, "Daily and weekly reminders", NotificationManager.IMPORTANCE_DEFAULT))
    }

    fun allowed(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun set(context: Context, id: String, refill: LocalDate) {
        cancel(context, id)
        val now = ZonedDateTime.now()
        for (days in daysBefore) {
            val at = refill.minusDays(days.toLong()).atTime(10, 0).atZone(now.zone)
            if (!at.isAfter(now)) continue
            val work = OneTimeWorkRequestBuilder<RefillWorker>()
                .setInitialDelay(Duration.between(now, at))
                .setInputData(workDataOf("days" to days, "id" to id))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(name(id, days), ExistingWorkPolicy.REPLACE, work)
        }
    }

    fun cancel(context: Context, id: String) = daysBefore.forEach { WorkManager.getInstance(context).cancelUniqueWork(name(id, it)) }

    private fun name(id: String, days: Int) = "refill-$id-$days"
}

class RefillWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    override fun doWork(): Result {
        val context = applicationContext
        if (!Reminders.allowed(context)) return Result.success()
        val days = inputData.getInt("days", 0)
        val words = if (days == 0) "A refill you saved is due today." else "A refill you saved is due in $days days."
        context.remind(Reminders.CHANNEL, inputData.getString("id").hashCode(), "Refill reminder", words)
        return Result.success()
    }
}

/** The reminder for today's pill or this week's shot, at the time the reader chose. Its words name no medicine either. */
object DoseReminders {
    const val CHANNEL = "doses"
    private const val TAG = "dose"

    fun set(context: Context, plan: Plan?) {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
        if (plan?.remind == true) next(context, plan)
    }

    fun next(context: Context, plan: Plan) {
        val now = ZonedDateTime.now()
        val at = plan.nextReminder(now)
        val work = OneTimeWorkRequestBuilder<DoseWorker>().setInitialDelay(Duration.between(now, at)).addTag(TAG).build()
        WorkManager.getInstance(context).enqueueUniqueWork("dose-${at.toLocalDate()}-${plan.time}", ExistingWorkPolicy.KEEP, work)
    }
}

class DoseWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    override fun doWork(): Result {
        val context = applicationContext
        val record = TrackStore.read(context)
        val plan = record.plan?.takeIf { it.remind } ?: return Result.success()
        if (Reminders.allowed(context)) {
            if (record.taken(LocalDate.now()) == null) context.remind(DoseReminders.CHANNEL, 1, "Your reminder", if (plan.daily) "Time for today's check-in." else "Time for this week's check-in.")
            if (plan.isLow) context.remind(Reminders.CHANNEL, 2, "Refill reminder", if (plan.daily) "You have ${plan.left} days left. See what the next refill costs." else "Your next refill is close. See what it costs.")
        }
        DoseReminders.next(context, plan)
        return Result.success()
    }
}

private fun Context.remind(channel: String, id: Int, title: String, words: String) {
    val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    val note = NotificationCompat.Builder(this, channel)
        .setSmallIcon(R.drawable.ic_reminder)
        .setColor(getColor(R.color.icon_green))
        .setContentTitle(title)
        .setContentText(words)
        .setContentIntent(open)
        .setAutoCancel(true)
        .build()
    getSystemService(NotificationManager::class.java).notify(id, note)
}
