package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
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
import com.example.MainActivity
import com.example.R
import com.example.data.FastCalendar
import com.example.data.FastDate
import com.example.data.InactivityEngine
import com.example.data.InactivityStage
import com.example.data.ReminderSettings
import com.example.data.YouthUser
import java.util.Calendar

object ReminderScheduler {
    // Fresh v2 channel ID ensures IMPORTANCE_HIGH + lockscreen heads-up alerts on all existing installs
    const val CHANNEL_ID = "nativity_fast_reminders_channel_v2"
    const val CHANNEL_POINTS_APPROVAL = "nativity_points_approval_channel"

    const val EXTRA_TITLE = "extra_reminder_title"
    const val EXTRA_MESSAGE = "extra_reminder_message"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_REMINDER_TYPE = "extra_reminder_type"
    const val EXTRA_SCHEDULE_KIND = "extra_schedule_kind"
    const val EXTRA_HOUR = "extra_hour"
    const val EXTRA_MINUTE = "extra_minute"
    const val EXTRA_DAY_OF_WEEK = "extra_day_of_week"

    const val SCHEDULE_DAILY = "daily"
    const val SCHEDULE_WEEKLY = "weekly"

    const val TYPE_STATIC = "static"
    const val TYPE_DAILY_TASKS = "daily_tasks"
    const val TYPE_BIBLE_CHAPTER = "bible_chapter"
    const val TYPE_INACTIVITY_WARNING = "inactivity_warning"

    const val ID_MORNING_PRAYER = 1001
    const val ID_NIGHT_PRAYER = 1002
    const val ID_WEEKLY_LITURGY = 1003
    const val ID_YOUTH_MEETING = 1004
    const val ID_DAILY_ENCOURAGEMENT = 1005
    const val ID_DAILY_TASKS_ACHIEVEMENTS = 1006
    const val ID_BIBLE_CHAPTER_DAILY = 1007
    const val ID_INACTIVITY_DAY_14 = 1088
    const val ID_INACTIVITY_DAY_15 = 1089
    const val ID_INSTANT_BIBLE_TEST = 1098
    const val ID_INSTANT_TEST = 1099
    const val ID_POINTS_APPROVED_BASE = 2000

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val remindersChannel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                enableVibration(true)
                enableLights(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(remindersChannel)

            val approvalChannel = NotificationChannel(
                CHANNEL_POINTS_APPROVAL,
                context.getString(R.string.points_approval_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.points_approval_channel_desc)
                enableVibration(true)
                enableLights(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(approvalChannel)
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

    fun canScheduleExactAlarms(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun hasAnyScheduledReminderEnabled(settings: ReminderSettings): Boolean =
        settings.morningPrayerEnabled ||
            settings.nightPrayerEnabled ||
            settings.liturgyEnabled ||
            settings.meetingEnabled ||
            settings.dailyEncouragementEnabled ||
            settings.dailyTasksReminderEnabled ||
            settings.bibleReadingReminderEnabled

    fun applyAllReminders(context: Context, settings: ReminderSettings) {
        ensureNotificationChannel(context)

        if (settings.morningPrayerEnabled) {
            scheduleDailyReminder(
                context = context,
                requestCode = ID_MORNING_PRAYER,
                hour = settings.morningPrayerHour,
                minute = settings.morningPrayerMinute,
                title = "صباح الخير • صلاة باكر والصوم الانقطاعي ☀️",
                message = "ابدأ يومك في صوم الميلاد بصلاة باكر وتذكير الصوم الانقطاعي والميطانيات في تحدي طريق المزود!"
            )
        } else {
            cancelReminder(context, ID_MORNING_PRAYER)
        }

        if (settings.nightPrayerEnabled) {
            scheduleDailyReminder(
                context = context,
                requestCode = ID_NIGHT_PRAYER,
                hour = settings.nightPrayerHour,
                minute = settings.nightPrayerMinute,
                title = "تذكير صلاة النوم والأجبية 🌙",
                message = "قبل ما تنام، اختم يومك بصلاة النوم واشكر ربنا على يومك وسجلها للمراجعة."
            )
        } else {
            cancelReminder(context, ID_NIGHT_PRAYER)
        }

        if (settings.liturgyEnabled) {
            scheduleWeeklyReminder(
                context = context,
                requestCode = ID_WEEKLY_LITURGY,
                dayOfWeek = settings.liturgyDayOfWeek,
                hour = settings.liturgyHour,
                minute = settings.liturgyMinute,
                title = "القداس الإلهي الأسبوعي ⛪",
                message = "تذكير بحضور القداس الإلهي والتناول هذا الأسبوع ضمن تحدي صوم الميلاد."
            )
        } else {
            cancelReminder(context, ID_WEEKLY_LITURGY)
        }

        if (settings.meetingEnabled) {
            scheduleWeeklyReminder(
                context = context,
                requestCode = ID_YOUTH_MEETING,
                dayOfWeek = settings.meetingDayOfWeek,
                hour = settings.meetingHour,
                minute = settings.meetingMinute,
                title = "اجتماع الشباب الجامعي • أبي سيفين ✨",
                message = "مستنيينك في اجتماع الشباب بكنيسة أبي سيفين بالشارقة! لا تنسَ تسجيل حضورك."
            )
        } else {
            cancelReminder(context, ID_YOUTH_MEETING)
        }

        if (settings.dailyEncouragementEnabled) {
            scheduleDailyReminder(
                context = context,
                requestCode = ID_DAILY_ENCOURAGEMENT,
                hour = settings.dailyEncouragementHour,
                minute = settings.dailyEncouragementMinute,
                title = "آية وتشجيع اليوم • تحدي الميلاد ✨",
                message = "افتح التطبيق واقرأ آية اليوم وتابع تقدمك في تحديات صوم الميلاد وسر الاعتراف."
            )
        } else {
            cancelReminder(context, ID_DAILY_ENCOURAGEMENT)
        }

        if (settings.dailyTasksReminderEnabled) {
            scheduleDailyReminder(
                context = context,
                requestCode = ID_DAILY_TASKS_ACHIEVEMENTS,
                hour = settings.dailyTasksReminderHour,
                minute = settings.dailyTasksReminderMinute,
                title = "تذكير بإنجازاتك اليومية ✨",
                message = "افتح التطبيق وسجّل إنجازاتك ومهامك اليومية في تحدي طريق المزود!",
                reminderType = TYPE_DAILY_TASKS
            )
        } else {
            cancelReminder(context, ID_DAILY_TASKS_ACHIEVEMENTS)
        }

        if (settings.bibleReadingReminderEnabled) {
            scheduleDailyReminder(
                context = context,
                requestCode = ID_BIBLE_CHAPTER_DAILY,
                hour = settings.bibleReadingHour,
                minute = settings.bibleReadingMinute,
                title = "ورد الكتاب المقدس اليوم 📖",
                message = "حان وقت قراءة إصحاح اليوم في تحدي طريق المزود!",
                reminderType = TYPE_BIBLE_CHAPTER
            )
        } else {
            cancelReminder(context, ID_BIBLE_CHAPTER_DAILY)
        }
    }

    /**
     * Immediately re-arms the next occurrence (tomorrow or next week) right after an alarm fires,
     * because Doze-proof alarms (setExactAndAllowWhileIdle / setAndAllowWhileIdle) are one-shot.
     */
    fun rescheduleNextOccurrence(context: Context, firedIntent: Intent) {
        val requestCode = firedIntent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val kind = firedIntent.getStringExtra(EXTRA_SCHEDULE_KIND) ?: return
        val hour = firedIntent.getIntExtra(EXTRA_HOUR, -1)
        val minute = firedIntent.getIntExtra(EXTRA_MINUTE, -1)
        if (requestCode <= 0 || hour !in 0..23 || minute !in 0..59) return

        val title = firedIntent.getStringExtra(EXTRA_TITLE) ?: "تحدي طريق المزود ✨"
        val message = firedIntent.getStringExtra(EXTRA_MESSAGE) ?: "تذكير بوردك اليومي في تحدي طريق المزود!"
        val reminderType = firedIntent.getStringExtra(EXTRA_REMINDER_TYPE) ?: TYPE_STATIC

        if (kind == SCHEDULE_WEEKLY) {
            val dayOfWeek = firedIntent.getIntExtra(EXTRA_DAY_OF_WEEK, Calendar.FRIDAY)
            scheduleWeeklyReminder(
                context = context,
                requestCode = requestCode,
                dayOfWeek = dayOfWeek,
                hour = hour,
                minute = minute,
                title = title,
                message = message,
                forceFutureOffsetMillis = 60_000L
            )
        } else {
            scheduleDailyReminder(
                context = context,
                requestCode = requestCode,
                hour = hour,
                minute = minute,
                title = title,
                message = message,
                reminderType = reminderType,
                forceFutureOffsetMillis = 60_000L
            )
        }
    }

    private fun scheduleDailyReminder(
        context: Context,
        requestCode: Int,
        hour: Int,
        minute: Int,
        title: String,
        message: String,
        reminderType: String = TYPE_STATIC,
        forceFutureOffsetMillis: Long = 0L
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val minTrigger = System.currentTimeMillis() + forceFutureOffsetMillis
        val triggerCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            while (timeInMillis <= minTrigger) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val pendingIntent = buildPendingIntent(
            context = context,
            requestCode = requestCode,
            title = title,
            message = message,
            reminderType = reminderType,
            scheduleKind = SCHEDULE_DAILY,
            hour = hour,
            minute = minute,
            dayOfWeek = -1
        )
        scheduleDozeSafeAlarm(context, alarmManager, triggerCal.timeInMillis, pendingIntent)
    }

    private fun scheduleWeeklyReminder(
        context: Context,
        requestCode: Int,
        dayOfWeek: Int,
        hour: Int,
        minute: Int,
        title: String,
        message: String,
        forceFutureOffsetMillis: Long = 0L
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val minTrigger = System.currentTimeMillis() + forceFutureOffsetMillis
        val triggerCal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, dayOfWeek)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            while (timeInMillis <= minTrigger) {
                add(Calendar.WEEK_OF_YEAR, 1)
            }
        }
        val pendingIntent = buildPendingIntent(
            context = context,
            requestCode = requestCode,
            title = title,
            message = message,
            reminderType = TYPE_STATIC,
            scheduleKind = SCHEDULE_WEEKLY,
            hour = hour,
            minute = minute,
            dayOfWeek = dayOfWeek
        )
        scheduleDozeSafeAlarm(context, alarmManager, triggerCal.timeInMillis, pendingIntent)
    }

    /**
     * Fires reliably even when the phone is locked in Doze mode and the app is closed.
     * Uses setExactAndAllowWhileIdle when exact alarms are allowed, with safe fallback to
     * setAndAllowWhileIdle (never setInexactRepeating which Doze mode blocks indefinitely).
     */
    private fun scheduleDozeSafeAlarm(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            if (canScheduleExactAlarms(context)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    fun cancelReminder(context: Context, requestCode: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    /**
     * Schedules one-shot background warnings at 10:00 AM on Day 14 and Day 15
     * after the participant's latest real activity date so they are alerted even
     * if they do not open the app. Automatically pushes forward or cancels whenever
     * they complete a task.
     */
    fun scheduleInactivityWarnings(
        context: Context,
        user: YouthUser?,
        lastActivityDate: FastDate?
    ) {
        if (user == null || lastActivityDate == null || !InactivityEngine.isPolicyActive()) {
            cancelReminder(context, ID_INACTIVITY_DAY_14)
            cancelReminder(context, ID_INACTIVITY_DAY_15)
            return
        }
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()

        fun armOneShot(requestCode: Int, targetDate: FastDate, stage: InactivityStage) {
            if (targetDate > FastCalendar.END_DATE) {
                cancelReminder(context, requestCode)
                return
            }
            val triggerCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, targetDate.year)
                set(Calendar.MONTH, targetDate.month - 1)
                set(Calendar.DAY_OF_MONTH, targetDate.day)
                set(Calendar.HOUR_OF_DAY, 10)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (triggerCal.timeInMillis <= now) {
                cancelReminder(context, requestCode)
                return
            }
            val (title, body) = InactivityEngine.buildWarningNotificationContent(stage, user.fullName)
            val pi = buildPendingIntent(
                context = context,
                requestCode = requestCode,
                title = title,
                message = body,
                reminderType = TYPE_INACTIVITY_WARNING,
                scheduleKind = "once",
                hour = 10,
                minute = 0,
                dayOfWeek = -1
            )
            scheduleDozeSafeAlarm(context, alarmManager, triggerCal.timeInMillis, pi)
        }

        armOneShot(
            requestCode = ID_INACTIVITY_DAY_14,
            targetDate = lastActivityDate.plusDays(InactivityEngine.INACTIVITY_WARNING_DAY_1),
            stage = InactivityStage.WARNING_DAY_14
        )
        armOneShot(
            requestCode = ID_INACTIVITY_DAY_15,
            targetDate = lastActivityDate.plusDays(InactivityEngine.INACTIVITY_WARNING_DAY_2),
            stage = InactivityStage.WARNING_DAY_15
        )
    }

    private fun buildPendingIntent(
        context: Context,
        requestCode: Int,
        title: String,
        message: String,
        reminderType: String = TYPE_STATIC,
        scheduleKind: String = SCHEDULE_DAILY,
        hour: Int = 8,
        minute: Int = 0,
        dayOfWeek: Int = -1
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_MESSAGE, message)
            putExtra(EXTRA_NOTIFICATION_ID, requestCode)
            putExtra(EXTRA_REMINDER_TYPE, reminderType)
            putExtra(EXTRA_SCHEDULE_KIND, scheduleKind)
            putExtra(EXTRA_HOUR, hour)
            putExtra(EXTRA_MINUTE, minute)
            putExtra(EXTRA_DAY_OF_WEEK, dayOfWeek)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showNotificationNow(
        context: Context,
        notificationId: Int,
        title: String,
        message: String
    ): Boolean {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) return false

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showPointsApprovedNotification(
        context: Context,
        title: String,
        message: String,
        notificationId: Int = ID_POINTS_APPROVED_BASE + (System.currentTimeMillis() % 1000).toInt()
    ): Boolean {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) return false

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_POINTS_APPROVAL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
