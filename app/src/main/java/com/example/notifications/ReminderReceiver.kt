package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppDatabase
import com.example.data.AutoContentBank
import com.example.data.BibleReadingPlan
import com.example.data.FastCalendar
import com.example.data.FastDate
import com.example.data.InactivityEngine
import com.example.data.InactivityStage
import com.example.data.PreferencesManager
import com.example.data.ReminderSettings
import com.example.data.SpiritualGuides
import com.example.data.SubmissionStatus
import com.example.data.TaskFrequency
import com.example.data.WeeklySyllabusSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    private fun isReminderEnabledForUser(
        settings: ReminderSettings,
        reminderType: String,
        id: Int
    ): Boolean = when {
        reminderType == ReminderScheduler.TYPE_BIBLE_CHAPTER || id == ReminderScheduler.ID_BIBLE_CHAPTER_DAILY ->
            settings.bibleReadingReminderEnabled
        reminderType == ReminderScheduler.TYPE_DAILY_TASKS || id == ReminderScheduler.ID_DAILY_TASKS_ACHIEVEMENTS ->
            settings.dailyTasksReminderEnabled
        id == ReminderScheduler.ID_MORNING_PRAYER -> settings.morningPrayerEnabled
        id == ReminderScheduler.ID_NIGHT_PRAYER -> settings.nightPrayerEnabled
        id == ReminderScheduler.ID_WEEKLY_LITURGY -> settings.liturgyEnabled
        id == ReminderScheduler.ID_YOUTH_MEETING -> settings.meetingEnabled
        id == ReminderScheduler.ID_DAILY_ENCOURAGEMENT -> settings.dailyEncouragementEnabled
        else -> false
    }

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val reminderType = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_TYPE)
            ?: ReminderScheduler.TYPE_STATIC
        val id = intent.getIntExtra(
            ReminderScheduler.EXTRA_NOTIFICATION_ID,
            ReminderScheduler.ID_DAILY_ENCOURAGEMENT
        )

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            var verifiedEnabled = false
            try {
                val prefs = PreferencesManager(appContext)
                prefs.ensureOptInRemindersMigration()

                // Account-protection inactivity alerts (Day 14 & Day 15) verify live activity in Room
                if (reminderType == ReminderScheduler.TYPE_INACTIVITY_WARNING ||
                    id == ReminderScheduler.ID_INACTIVITY_DAY_14 ||
                    id == ReminderScheduler.ID_INACTIVITY_DAY_15
                ) {
                    val activeUid = prefs.activeUserIdFlow.first() ?: return@launch
                    val db = AppDatabase.getInstance(appContext)
                    val user = db.youthUserDao().observeAllUsers().first().firstOrNull { it.id == activeUid }
                        ?: return@launch
                    val allSubs = db.taskSubmissionDao().observeAllSubmissions().first()
                    val status = InactivityEngine.evaluateUserInactivity(user, allSubs)
                    if (status.stage == InactivityStage.WARNING_DAY_14 ||
                        status.stage == InactivityStage.WARNING_DAY_15
                    ) {
                        val (title, body) = InactivityEngine.buildWarningNotificationContent(
                            status.stage,
                            user.fullName
                        )
                        ReminderScheduler.showNotificationNow(appContext, id, title, body)
                    }
                    return@launch
                }

                val settings = prefs.getReminderSettingsSnapshot()

                // Strictly enforce opt-in: if the user has NOT explicitly enabled this personal
                // reminder, cancel any legacy/stale alarm immediately and do NOT notify or reschedule.
                if (!isReminderEnabledForUser(settings, reminderType, id)) {
                    ReminderScheduler.cancelReminder(appContext, id)
                    return@launch
                }
                verifiedEnabled = true

                // Re-arm next occurrence only for personal reminders explicitly enabled by the user
                ReminderScheduler.rescheduleNextOccurrence(appContext, intent)

                val today = FastDate.today()

                when {
                    reminderType == ReminderScheduler.TYPE_BIBLE_CHAPTER || id == ReminderScheduler.ID_BIBLE_CHAPTER_DAILY -> {
                        val reading = BibleReadingPlan.getTodayReading(
                            startBookId = settings.bibleBookId,
                            startDateIso = settings.bibleStartDateIso,
                            today = today
                        )
                        val (title, body) = BibleReadingPlan.formatReminderNotification(reading)
                        ReminderScheduler.showNotificationNow(appContext, id, title, body)
                    }

                    reminderType == ReminderScheduler.TYPE_DAILY_TASKS || id == ReminderScheduler.ID_DAILY_TASKS_ACHIEVEMENTS -> {
                        val activeUid = prefs.activeUserIdFlow.first()
                        val db = AppDatabase.getInstance(appContext)
                        val allTasks = db.challengeTaskDao().observeAllTasks().first()
                        val allSubs = db.taskSubmissionDao().observeAllSubmissions().first()

                        val isWeekendLiturgical = FastCalendar.isSaturdayOrSunday(today)
                        val dailyTasks = allTasks.filter {
                            it.isActive &&
                                TaskFrequency.fromKey(it.frequency) == TaskFrequency.DAILY &&
                                !FastCalendar.isTaskLiturgicallySuspended(it, today)
                        }
                        val periodKey = FastCalendar.periodKeyForTask(TaskFrequency.DAILY, today)
                        val remaining = if (activeUid != null) {
                            dailyTasks.count { task ->
                                val sub = allSubs.firstOrNull {
                                    it.userId == activeUid &&
                                        it.taskId == task.id &&
                                        it.periodKey == periodKey &&
                                        (it.status == SubmissionStatus.APPROVED.key ||
                                            it.status == SubmissionStatus.PENDING.key)
                                }
                                sub == null
                            }
                        } else {
                            dailyTasks.size
                        }

                        val (title, body) = if (remaining > 0) {
                            val activeWeek = WeeklySyllabusSchedule.getActiveWeek(today).activeWeek
                            val fastingMetanias = SpiritualGuides.formatFastingAndMetaniasReminderAr(activeWeek.weekNumber)
                            val bodyText = if (isWeekendLiturgical) {
                                "متبقي لك $remaining من المهام اليومية اليوم! سجّل إنجازاتك ونقاطك الآن في تحدي طريق المزود."
                            } else {
                                "متبقي لك $remaining من المهام اليومية اليوم! تذكير ${activeWeek.titleAr}: $fastingMetanias — سجّل إنجازاتك ونقاطك الآن."
                            }
                            "تذكير بإنجازاتك اليومية ✨" to bodyText
                        } else {
                            "أحسنت! أتممت إنجازاتك اليومية 🎉" to
                                "رائع! سجلت جميع مهامك اليومية اليوم. تابع مركزك واستعد لورد الغد في تحدي طريق المزود."
                        }
                        ReminderScheduler.showNotificationNow(appContext, id, title, body)
                    }

                    id == ReminderScheduler.ID_MORNING_PRAYER -> {
                        if (FastCalendar.isSaturdayOrSunday(today)) {
                            val title = "صباح الخير • صلاة باكر ☀️"
                            val message = "ابدأ يومك في صوم الميلاد بصلاة باكر (لا يوجد صوم انقطاعي أو مطانيات يومَي السبت والأحد بحسب طقس الكنيسة القبطية الأرثوذكسية)."
                            ReminderScheduler.showNotificationNow(appContext, id, title, message)
                        } else {
                            val activeWeek = WeeklySyllabusSchedule.getActiveWeek(today).activeWeek
                            val fastingMetanias = SpiritualGuides.formatFastingAndMetaniasReminderAr(activeWeek.weekNumber)
                            val title = "صباح الخير • صلاة باكر والصوم الانقطاعي ☀️"
                            val message = "ابدأ يومك في صوم الميلاد بصلاة باكر — تذكير ${activeWeek.titleAr}: $fastingMetanias."
                            ReminderScheduler.showNotificationNow(appContext, id, title, message)
                        }
                    }

                    id == ReminderScheduler.ID_DAILY_ENCOURAGEMENT -> {
                        val devotion = AutoContentBank.getTodayAutoDevotion(appContext)
                        val title = "آية اليوم • ${devotion.verseRef} ✨"
                        val message = "${devotion.verseText} — ${devotion.fatherQuote} (${devotion.fatherName})"
                        ReminderScheduler.showNotificationNow(appContext, id, title, message)
                    }

                    else -> {
                        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE)
                            ?: "تحدي صوم الميلاد • أبي سيفين"
                        val message = intent.getStringExtra(ReminderScheduler.EXTRA_MESSAGE)
                            ?: "تذكير بصلواتك اليومية ومتابعة سكورك في تحدي صوم الميلاد!"
                        ReminderScheduler.showNotificationNow(appContext, id, title, message)
                    }
                }
            } catch (_: Exception) {
                if (verifiedEnabled) {
                    val fallbackTitle = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE)
                        ?: "تحدي طريق المزود ✨"
                    val fallbackMsg = intent.getStringExtra(ReminderScheduler.EXTRA_MESSAGE)
                        ?: "تذكير بوردك اليومي وإنجازاتك في تحدي طريق المزود!"
                    ReminderScheduler.showNotificationNow(appContext, id, fallbackTitle, fallbackMsg)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
