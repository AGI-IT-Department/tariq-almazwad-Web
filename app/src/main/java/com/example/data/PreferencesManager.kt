package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tariq_almazwad_prefs"
)

data class ApprovalSnapshot(
    val seenApprovedIds: Set<String>,
    val lastBonusPoints: Int
)

data class ReminderSettings(
    val pointsApprovalEnabled: Boolean = true,
    val dailyTasksReminderEnabled: Boolean = false,
    val dailyTasksReminderHour: Int = 20,
    val dailyTasksReminderMinute: Int = 0,
    val bibleReadingReminderEnabled: Boolean = false,
    val bibleBookId: String = BibleReadingPlan.DEFAULT_BOOK_ID,
    val bibleReadingHour: Int = 8,
    val bibleReadingMinute: Int = 0,
    val bibleStartDateIso: String = "",
    val morningPrayerEnabled: Boolean = false,
    val morningPrayerHour: Int = 7,
    val morningPrayerMinute: Int = 30,
    val nightPrayerEnabled: Boolean = false,
    val nightPrayerHour: Int = 22,
    val nightPrayerMinute: Int = 0,
    val liturgyEnabled: Boolean = false,
    val liturgyDayOfWeek: Int = java.util.Calendar.FRIDAY,
    val liturgyHour: Int = 7,
    val liturgyMinute: Int = 0,
    val meetingEnabled: Boolean = false,
    val meetingDayOfWeek: Int = java.util.Calendar.THURSDAY,
    val meetingHour: Int = 18,
    val meetingMinute: Int = 0,
    val dailyEncouragementEnabled: Boolean = false,
    val dailyEncouragementHour: Int = 14,
    val dailyEncouragementMinute: Int = 0
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val ACTIVE_USER_ID = stringPreferencesKey("active_user_id")
        val ADMIN_PIN_HASH = stringPreferencesKey("admin_pin_hash")
        val HAS_SEEN_WELCOME = booleanPreferencesKey("has_seen_welcome")

        val POINTS_APPROVAL_ENABLED = booleanPreferencesKey("points_approval_enabled")
        val DAILY_TASKS_ENABLED = booleanPreferencesKey("daily_tasks_reminder_enabled")
        val DAILY_TASKS_HOUR = intPreferencesKey("daily_tasks_reminder_hour")
        val DAILY_TASKS_MIN = intPreferencesKey("daily_tasks_reminder_min")
        val BIBLE_READING_ENABLED = booleanPreferencesKey("bible_reading_reminder_enabled")
        val BIBLE_BOOK_ID = stringPreferencesKey("bible_book_id")
        val BIBLE_READING_HOUR = intPreferencesKey("bible_reading_hour")
        val BIBLE_READING_MIN = intPreferencesKey("bible_reading_min")
        val BIBLE_START_DATE_ISO = stringPreferencesKey("bible_start_date_iso")
        val MORNING_ENABLED = booleanPreferencesKey("morning_enabled")
        val MORNING_HOUR = intPreferencesKey("morning_hour")
        val MORNING_MIN = intPreferencesKey("morning_min")
        val NIGHT_ENABLED = booleanPreferencesKey("night_enabled")
        val NIGHT_HOUR = intPreferencesKey("night_hour")
        val NIGHT_MIN = intPreferencesKey("night_min")
        val LITURGY_ENABLED = booleanPreferencesKey("liturgy_enabled")
        val LITURGY_DOW = intPreferencesKey("liturgy_dow")
        val LITURGY_HOUR = intPreferencesKey("liturgy_hour")
        val LITURGY_MIN = intPreferencesKey("liturgy_min")
        val MEETING_ENABLED = booleanPreferencesKey("meeting_enabled")
        val MEETING_DOW = intPreferencesKey("meeting_dow")
        val MEETING_HOUR = intPreferencesKey("meeting_hour")
        val MEETING_MIN = intPreferencesKey("meeting_min")
        val ENCOURAGEMENT_ENABLED = booleanPreferencesKey("encouragement_enabled")
        val ENCOURAGEMENT_HOUR = intPreferencesKey("encouragement_hour")
        val ENCOURAGEMENT_MIN = intPreferencesKey("encouragement_min")
        val OPT_IN_REMINDERS_MIGRATED_V2 = booleanPreferencesKey("opt_in_reminders_migrated_v2")
    }

    val activeUserIdFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_USER_ID]?.takeIf { it.isNotBlank() }
    }

    val hasSeenWelcomeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HAS_SEEN_WELCOME] ?: false
    }

    val reminderSettingsFlow: Flow<ReminderSettings> = context.dataStore.data.map { prefs ->
        val migrated = prefs[Keys.OPT_IN_REMINDERS_MIGRATED_V2] == true
        ReminderSettings(
            pointsApprovalEnabled = prefs[Keys.POINTS_APPROVAL_ENABLED] ?: true,
            dailyTasksReminderEnabled = if (migrated) (prefs[Keys.DAILY_TASKS_ENABLED] ?: false) else false,
            dailyTasksReminderHour = prefs[Keys.DAILY_TASKS_HOUR] ?: 20,
            dailyTasksReminderMinute = prefs[Keys.DAILY_TASKS_MIN] ?: 0,
            bibleReadingReminderEnabled = if (migrated) (prefs[Keys.BIBLE_READING_ENABLED] ?: false) else false,
            bibleBookId = prefs[Keys.BIBLE_BOOK_ID]?.takeIf { it.isNotBlank() }
                ?: BibleReadingPlan.DEFAULT_BOOK_ID,
            bibleReadingHour = prefs[Keys.BIBLE_READING_HOUR] ?: 8,
            bibleReadingMinute = prefs[Keys.BIBLE_READING_MIN] ?: 0,
            bibleStartDateIso = prefs[Keys.BIBLE_START_DATE_ISO] ?: "",
            morningPrayerEnabled = if (migrated) (prefs[Keys.MORNING_ENABLED] ?: false) else false,
            morningPrayerHour = prefs[Keys.MORNING_HOUR] ?: 7,
            morningPrayerMinute = prefs[Keys.MORNING_MIN] ?: 30,
            nightPrayerEnabled = if (migrated) (prefs[Keys.NIGHT_ENABLED] ?: false) else false,
            nightPrayerHour = prefs[Keys.NIGHT_HOUR] ?: 22,
            nightPrayerMinute = prefs[Keys.NIGHT_MIN] ?: 0,
            liturgyEnabled = if (migrated) (prefs[Keys.LITURGY_ENABLED] ?: false) else false,
            liturgyDayOfWeek = prefs[Keys.LITURGY_DOW] ?: java.util.Calendar.FRIDAY,
            liturgyHour = prefs[Keys.LITURGY_HOUR] ?: 7,
            liturgyMinute = prefs[Keys.LITURGY_MIN] ?: 0,
            meetingEnabled = if (migrated) (prefs[Keys.MEETING_ENABLED] ?: false) else false,
            meetingDayOfWeek = prefs[Keys.MEETING_DOW] ?: java.util.Calendar.THURSDAY,
            meetingHour = prefs[Keys.MEETING_HOUR] ?: 18,
            meetingMinute = prefs[Keys.MEETING_MIN] ?: 0,
            dailyEncouragementEnabled = if (migrated) (prefs[Keys.ENCOURAGEMENT_ENABLED] ?: false) else false,
            dailyEncouragementHour = prefs[Keys.ENCOURAGEMENT_HOUR] ?: 14,
            dailyEncouragementMinute = prefs[Keys.ENCOURAGEMENT_MIN] ?: 0
        )
    }

    /**
     * One-time migration for existing installs: disables all legacy auto-enabled fixed reminders
     * so the app only sends Admin reminders/approvals and personal reminders explicitly enabled by the user.
     */
    suspend fun ensureOptInRemindersMigration() {
        val current = context.dataStore.data.first()
        if (current[Keys.OPT_IN_REMINDERS_MIGRATED_V2] == true) return
        context.dataStore.edit { prefs ->
            prefs[Keys.DAILY_TASKS_ENABLED] = false
            prefs[Keys.BIBLE_READING_ENABLED] = false
            prefs[Keys.MORNING_ENABLED] = false
            prefs[Keys.NIGHT_ENABLED] = false
            prefs[Keys.LITURGY_ENABLED] = false
            prefs[Keys.MEETING_ENABLED] = false
            prefs[Keys.ENCOURAGEMENT_ENABLED] = false
            prefs[Keys.OPT_IN_REMINDERS_MIGRATED_V2] = true
        }
    }

    suspend fun getReminderSettingsSnapshot(): ReminderSettings = reminderSettingsFlow.first()

    suspend fun setActiveUserId(userId: String?) {
        context.dataStore.edit { prefs ->
            if (userId.isNullOrBlank()) prefs.remove(Keys.ACTIVE_USER_ID)
            else prefs[Keys.ACTIVE_USER_ID] = userId
        }
    }

    suspend fun markWelcomeSeen() {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_WELCOME] = true
        }
    }

    suspend fun verifyAdminPin(pin: String): Boolean {
        val storedHash = context.dataStore.data.first()[Keys.ADMIN_PIN_HASH]
            ?: PinHasher.hashPin(DEFAULT_ADMIN_PIN)
        return PinHasher.matches(pin, storedHash)
    }

    suspend fun updateAdminPin(newPin: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ADMIN_PIN_HASH] = PinHasher.hashPin(newPin)
        }
    }

    suspend fun saveReminderSettings(settings: ReminderSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.POINTS_APPROVAL_ENABLED] = settings.pointsApprovalEnabled
            prefs[Keys.DAILY_TASKS_ENABLED] = settings.dailyTasksReminderEnabled
            prefs[Keys.DAILY_TASKS_HOUR] = settings.dailyTasksReminderHour
            prefs[Keys.DAILY_TASKS_MIN] = settings.dailyTasksReminderMinute
            prefs[Keys.BIBLE_READING_ENABLED] = settings.bibleReadingReminderEnabled
            prefs[Keys.BIBLE_BOOK_ID] = settings.bibleBookId
            prefs[Keys.BIBLE_READING_HOUR] = settings.bibleReadingHour
            prefs[Keys.BIBLE_READING_MIN] = settings.bibleReadingMinute
            prefs[Keys.BIBLE_START_DATE_ISO] = settings.bibleStartDateIso
            prefs[Keys.MORNING_ENABLED] = settings.morningPrayerEnabled
            prefs[Keys.MORNING_HOUR] = settings.morningPrayerHour
            prefs[Keys.MORNING_MIN] = settings.morningPrayerMinute
            prefs[Keys.NIGHT_ENABLED] = settings.nightPrayerEnabled
            prefs[Keys.NIGHT_HOUR] = settings.nightPrayerHour
            prefs[Keys.NIGHT_MIN] = settings.nightPrayerMinute
            prefs[Keys.LITURGY_ENABLED] = settings.liturgyEnabled
            prefs[Keys.LITURGY_DOW] = settings.liturgyDayOfWeek
            prefs[Keys.LITURGY_HOUR] = settings.liturgyHour
            prefs[Keys.LITURGY_MIN] = settings.liturgyMinute
            prefs[Keys.MEETING_ENABLED] = settings.meetingEnabled
            prefs[Keys.MEETING_DOW] = settings.meetingDayOfWeek
            prefs[Keys.MEETING_HOUR] = settings.meetingHour
            prefs[Keys.MEETING_MIN] = settings.meetingMinute
            prefs[Keys.ENCOURAGEMENT_ENABLED] = settings.dailyEncouragementEnabled
            prefs[Keys.ENCOURAGEMENT_HOUR] = settings.dailyEncouragementHour
            prefs[Keys.ENCOURAGEMENT_MIN] = settings.dailyEncouragementMinute
            prefs[Keys.OPT_IN_REMINDERS_MIGRATED_V2] = true
        }
    }

    suspend fun getApprovalSnapshot(userId: String): ApprovalSnapshot? {
        val key = stringPreferencesKey("approval_snapshot_$userId")
        val raw = context.dataStore.data.first()[key] ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val idsArr = obj.optJSONArray("ids") ?: JSONArray()
            val ids = buildSet {
                for (i in 0 until idsArr.length()) {
                    val id = idsArr.optString(i)
                    if (id.isNotBlank()) add(id)
                }
            }
            ApprovalSnapshot(
                seenApprovedIds = ids,
                lastBonusPoints = obj.optInt("bonus", 0)
            )
        }.getOrNull()
    }

    suspend fun saveApprovalSnapshot(userId: String, snapshot: ApprovalSnapshot) {
        val key = stringPreferencesKey("approval_snapshot_$userId")
        val arr = JSONArray()
        snapshot.seenApprovedIds.forEach { arr.put(it) }
        val payload = JSONObject().apply {
            put("ids", arr)
            put("bonus", snapshot.lastBonusPoints)
        }.toString()
        context.dataStore.edit { prefs ->
            prefs[key] = payload
        }
    }

    suspend fun getLastNotifiedAdminReminderId(userId: String): String? {
        val key = stringPreferencesKey("admin_reminder_notified_$userId")
        return context.dataStore.data.first()[key]?.takeIf { it.isNotBlank() }
    }

    suspend fun markAdminReminderNotified(userId: String, reminderId: String) {
        val key = stringPreferencesKey("admin_reminder_notified_$userId")
        context.dataStore.edit { prefs ->
            prefs[key] = reminderId
        }
    }

    suspend fun getLastNotifiedInactivityKey(userId: String): String? {
        val key = stringPreferencesKey("inactivity_warn_notified_$userId")
        return context.dataStore.data.first()[key]?.takeIf { it.isNotBlank() }
    }

    suspend fun markInactivityNotified(userId: String, warningKey: String) {
        val key = stringPreferencesKey("inactivity_warn_notified_$userId")
        context.dataStore.edit { prefs ->
            prefs[key] = warningKey
        }
    }

    val dismissedAdminRemindersFlow: Flow<Map<String, String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[stringPreferencesKey("admin_reminder_dismissed_map")] ?: return@map emptyMap()
        runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { uid ->
                    val rid = obj.optString(uid, "")
                    if (uid.isNotBlank() && rid.isNotBlank()) put(uid, rid)
                }
            }
        }.getOrDefault(emptyMap())
    }

    suspend fun dismissAdminReminder(userId: String, reminderId: String) {
        val mapKey = stringPreferencesKey("admin_reminder_dismissed_map")
        context.dataStore.edit { prefs ->
            val current = runCatching {
                JSONObject(prefs[mapKey] ?: "{}")
            }.getOrDefault(JSONObject())
            current.put(userId, reminderId)
            prefs[mapKey] = current.toString()
        }
    }

    companion object {
        const val DEFAULT_ADMIN_PIN = "2026"
    }
}
