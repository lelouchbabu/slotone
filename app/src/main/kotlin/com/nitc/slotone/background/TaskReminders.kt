package com.nitc.slotone.background

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.nitc.slotone.MainActivity
import com.nitc.slotone.R
import com.nitc.slotone.data.WorkspaceRepository
import com.nitc.slotone.engine.TaskTimes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

fun shortcut(context: Context, tasks: Boolean): PendingIntent = PendingIntent.getActivity(
    context, 0, Intent(context, MainActivity::class.java).apply {
        action = if (tasks) MainActivity.OPEN_TASKS else MainActivity.OPEN_TODAY
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

class RefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                DeviceUpdates.refresh(context)
            } finally {
                pending.finish()
            }
        }
    }
}

object DeviceUpdates {
    private val mutex = Mutex()
    const val CHANNEL = "task_reminders"
    private const val ID = 1

    fun canNotify(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun precise(context: Context) = Build.VERSION.SDK_INT < 31 ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    // One alarm covers all tasks, including multiple reminders at the same minute.
    // Reload after acquiring the lock so old broadcasts cannot resurrect edited tasks.
    suspend fun refresh(context: Context): Unit = mutex.withLock {
        val snapshot = runCatching { WorkspaceRepository(context).load() }.getOrNull() ?: return
        val manager = context.getSystemService(NotificationManager::class.java)
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(context, 0, Intent(context, RefreshReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val prefs = context.getSharedPreferences("delivered_tasks", Context.MODE_PRIVATE)
        val reminders = snapshot.tasks.mapNotNull { task -> TaskTimes.reminderAt(task)?.let { task to it } }
        val now = System.currentTimeMillis()
        val changes = prefs.edit()
        val active = reminders.associate { (task, at) -> task.id to at }
        prefs.all.forEach { (key, value) ->
            if (active[key] != value) {
                manager.cancel(key, ID)
                changes.remove(key)
            }
        }
        if (reminders.isNotEmpty()) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Task reminders", NotificationManager.IMPORTANCE_HIGH))
        }
        val allowed = canNotify(context)
        var next = Long.MAX_VALUE
        for ((task, at) in reminders) {
            if (prefs.getLong(task.id, -1L) == at) continue
            if (at > now) {
                next = minOf(next, at)
            } else if (allowed && now - at < 24 * 60 * 60_000L) {
                val notification = Notification.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_task_reminder)
                    .setContentTitle(task.title)
                    .setContentText("Due ${com.nitc.slotone.engine.TimetableEngine.formatShortDate(task.dueDate!!)} at ${task.dueTime}")
                    .setContentIntent(shortcut(context, tasks = true))
                    .setCategory(Notification.CATEGORY_REMINDER)
                    .setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setAutoCancel(true)
                    .build()
                try {
                    manager.notify(task.id, ID, notification)
                    changes.putLong(task.id, at)
                } catch (_: SecurityException) {
                    // Permission may have been revoked since the check.
                }
            }
        }
        changes.apply()
        if (next == Long.MAX_VALUE) alarms.cancel(pending)
        else {
            val exact = precise(context) && try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
                true
            } catch (_: SecurityException) { false }
            if (!exact) alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
        }
        HomeWidgets.update(context, snapshot)
    }
}
