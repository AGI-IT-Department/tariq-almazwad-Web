package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ChallengeTask
import com.example.data.FastCalendar
import com.example.data.FastDate
import com.example.data.OfficialReadingPlan
import com.example.data.OfficialReadingPlan.AdminReminderBroadcast
import com.example.data.OfficialReadingPlan.AdminReminderScope
import com.example.data.SubmissionStatus
import com.example.data.TaskFrequency
import com.example.data.TaskSubmission
import com.example.data.YouthUser
import com.example.ui.components.formatTimestampArabic
import com.example.ui.components.normalizeWhatsAppPhone
import com.example.ui.components.openWhatsAppChat
import com.example.ui.theme.ApprovedEmerald
import com.example.ui.theme.ApprovedEmeraldBg
import com.example.ui.theme.BrightGold
import com.example.ui.theme.MidnightTeal
import com.example.ui.theme.MidnightTealDark
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WhatsAppGreen

private enum class MissingFilterMode { PARTIAL_MISSING, ZERO_SENT, NEVER_PARTICIPATED }
private enum class WhatsAppItemStatus { PENDING, SENT, NO_WHATSAPP }

private data class MissingYouthInfo(
    val user: YouthUser,
    val normalizedPhone: String?,
    val hasEverParticipated: Boolean,
    val missingDailyCount: Int,
    val totalDailyCount: Int,
    val missingDailyTitles: List<String>,
    val missingWeeklyCount: Int,
    val totalWeeklyCount: Int,
    val missingWeeklyTitles: List<String>
)

private data class ReminderPreset(
    val label: String,
    val title: String,
    val message: String
)

private val DEFAULT_REMINDER_TITLES = mapOf(
    AdminReminderScope.DAILY to "تذكير لطيف بمهام اليوم ✨",
    AdminReminderScope.WEEKLY to "تذكير لطيف بالمهام الأسبوعية ⛪",
    AdminReminderScope.BOTH to "وحشتنا مشاركتك في طريق المزود 💛"
)

private val DEFAULT_REMINDER_MESSAGES = mapOf(
    AdminReminderScope.DAILY to
        "سلام ونعمة يا بطل ✨ وحشتنا مشاركتك اليوم في «تحدي طريق المزود»! ما تنساش تسجّل مهامك اليومية قبل نهاية اليوم — كل خطوة صغيرة تقربك للمزود 💛",
    AdminReminderScope.WEEKLY to
        "سلام ونعمة ✨ تذكير لطيف بمهام الأسبوع الحالي في «تحدي طريق المزود» (القداس، تسبحة كيهك، الاجتماع، قراءة كتاب تجسد الكلمة والمسابقة). ربنا يبارك جهادك ويفرح قلبك! ⛪💛",
    AdminReminderScope.BOTH to
        "سلام ونعمة يا بطل ✨ مفتقدين وجودك معنا في «تحدي طريق المزود»! لسه قدامك فرصة تسجّل مهامك اليومية والأسبوعية وتكمل رحلتك للمزود بفرح 💛🌟"
)

private val PARTIAL_REMINDER_TITLES = mapOf(
    AdminReminderScope.DAILY to "عاش يا بطل! كمّل باقي مهام اليوم ✨",
    AdminReminderScope.WEEKLY to "عاش يا بطل! كمّل باقي مهام الأسبوع ⛪",
    AdminReminderScope.BOTH to "عاش يا بطل! كمّل باقي مهامك في طريق المزود ✨"
)

private val PARTIAL_REMINDER_MESSAGES = mapOf(
    AdminReminderScope.DAILY to
        "سلام ونعمة يا بطل ✨ عاش على المهام اللي سجّلتها النهارده في «تحدي طريق المزود»! باقيلك مهام بسيطة وتكمّل يومك بالكامل — شد حيلك قبل نهاية اليوم 💛",
    AdminReminderScope.WEEKLY to
        "سلام ونعمة يا بطل ⛪ فخورين بالمهام اللي أنجزتها هذا الأسبوع في «تحدي طريق المزود»! باقيلك مهام بسيطة وتكمّل أسبوعك بالكامل — ربنا معاك 💛",
    AdminReminderScope.BOTH to
        "سلام ونعمة يا بطل ✨ فخورين بمجهودك في «تحدي طريق المزود»! باقيلك مهام بسيطة وتكمّل يومك وأسبوعك بالكامل — كل خطوة تقربك للمزود 💛"
)

private const val NEVER_PARTICIPATED_TITLE = "وحشتنا جداً في طريق المزود 💛"
private const val NEVER_PARTICIPATED_MESSAGE =
    "سلام ونعمة يا بطل ✨ وحشتنا جداً في «تحدي طريق المزود»! لاحظنا إنك اشتركت معنا ولسه ما بدأتش تسجّل مهامك — ابدأ النهارده ولو بمهمة واحدة بسيطة وربنا يبارك جهادك ويفرح قلبك 💛⛪"

private fun defaultReminderCopy(
    scope: AdminReminderScope,
    mode: MissingFilterMode
): Pair<String, String> = when (mode) {
    MissingFilterMode.PARTIAL_MISSING ->
        PARTIAL_REMINDER_TITLES[scope].orEmpty() to PARTIAL_REMINDER_MESSAGES[scope].orEmpty()
    MissingFilterMode.ZERO_SENT ->
        DEFAULT_REMINDER_TITLES[scope].orEmpty() to DEFAULT_REMINDER_MESSAGES[scope].orEmpty()
    MissingFilterMode.NEVER_PARTICIPATED ->
        NEVER_PARTICIPATED_TITLE to NEVER_PARTICIPATED_MESSAGE
}

private val REMINDER_PRESETS = listOf(
    ReminderPreset(
        label = "تشجيع لطيف 💛",
        title = "رسالة تشجيع من خدام التحدي 💛",
        message = "سلام ونعمة يا بطل 💛 ربنا يفرح قلبك ويقويك! ما تنساش تسجّل إنجازاتك الروحية النهارده في «طريق المزود» — فخورين بجهادك!"
    ),
    ReminderPreset(
        label = "تذكير مسائي 🌙",
        title = "تذكير مسائي قبل نهاية اليوم 🌙",
        message = "مساء الخير والنعمة 🌙 قبل ما اليوم يخلص، خُد دقيقتين وسجّل مهامك اليومية في «تحدي طريق المزود» علشان تحافظ على استمراريتك الروحية ✨"
    ),
    ReminderPreset(
        label = "تحفيز أسبوعي ⛪",
        title = "تذكير بالمهام الأسبوعية ⛪",
        message = "سلام ونعمة ⛪ فاضل وقت قليل على نهاية الأسبوع! شجّع نفسك وكمّل مهامك الأسبوعية (القداس، تسبحة كيهك، كتاب تجسد الكلمة والمسابقة) — ربنا معاك! 🌟"
    )
)

private val MISSING_BY_NAME_TITLES = mapOf(
    AdminReminderScope.DAILY to "باقي لك مهام بسيطة اليوم ✨",
    AdminReminderScope.WEEKLY to "باقي لك مهام أسبوعية بسيطة ⛪",
    AdminReminderScope.BOTH to "باقي لك مهام بسيطة في طريق المزود ✨"
)

private val MISSING_BY_NAME_MESSAGES = mapOf(
    AdminReminderScope.DAILY to
        "سلام ونعمة يا {الاسم} ✨ فخورين بمجهودك في «تحدي طريق المزود»!\nباقي لك النهارده بس:\n{المهام_الناقصة}\nشد حيلك وكمّلهم قبل نهاية اليوم — ربنا يفرح قلبك 💛",
    AdminReminderScope.WEEKLY to
        "سلام ونعمة يا {الاسم} ⛪ فخورين بجهادك في «تحدي طريق المزود»!\nباقي لك هذا الأسبوع بس:\n{المهام_الناقصة}\nشجّع نفسك وكمّلهم قبل نهاية الأسبوع — ربنا معاك 💛",
    AdminReminderScope.BOTH to
        "سلام ونعمة يا {الاسم} ✨ وحشتنا تكملتك في «تحدي طريق المزود»!\nباقي لك دلوقتي:\n{المهام_الناقصة}\nكمّل الباقي وسجّله على التطبيق — كل خطوة تقربك للمزود 💛"
)

private fun compactReminderTaskLabel(task: ChallengeTask): String {
    return when (task.id) {
        "task_daily_bible" -> "الإنجيل اليومي"
        "task_agpeya" -> "صلاة الأجبية"
        "task_jesus_prayer" -> "صلاة يسوع"
        "task_fasting_metanoias" ->
            if (task.title.contains("الميطانيات") || task.title.contains("المطانيات")) {
                "الصوم والميطانيات"
            } else {
                "الصوم الانقطاعي"
            }
        "task_metanoias" -> "المطانيات"
        "task_liturgy" -> "القداس والتناول"
        "task_kiahk_tasbeha" -> "تسبحة كيهك"
        "task_meeting" -> "الاجتماع"
        "task_book_reading" -> "كتاب تجسد الكلمة"
        "task_weekly_quiz" -> "المسابقة الأسبوعية"
        else -> task.title
    }
}

@Composable
fun AdminReminderDialog(
    allUsers: List<YouthUser>,
    allTasks: List<ChallengeTask>,
    allSubmissions: List<TaskSubmission>,
    lastReminder: AdminReminderBroadcast?,
    onSend: (
        scope: AdminReminderScope,
        targetUserIds: List<String>,
        title: String,
        message: String,
        includeMissingTasks: Boolean,
        selectedTaskIds: List<String>,
        onComplete: (Boolean) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentTextColor = if (isDark) BrightGold else MidnightTeal

    var scope by remember { mutableStateOf(AdminReminderScope.DAILY) }
    var filterMode by remember { mutableStateOf(MissingFilterMode.PARTIAL_MISSING) }
    // null means all active tasks of that frequency are selected
    var selectedDailyIds by remember { mutableStateOf<Set<String>?>(null) }
    var selectedWeeklyIds by remember { mutableStateOf<Set<String>?>(null) }
    var title by remember { mutableStateOf(PARTIAL_REMINDER_TITLES[AdminReminderScope.DAILY].orEmpty()) }
    var message by remember { mutableStateOf(PARTIAL_REMINDER_MESSAGES[AdminReminderScope.DAILY].orEmpty()) }
    var hasCustomMessage by remember { mutableStateOf(false) }
    var includeMissingTasks by remember { mutableStateOf(false) }
    var missingPresetActive by remember { mutableStateOf(false) }
    var sendInApp by remember { mutableStateOf(true) }
    var sendWhatsApp by remember { mutableStateOf(true) }
    var showRecipients by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }

    // Post-broadcast Personal WhatsApp sequential queue state
    var waQueueTargets by remember { mutableStateOf<List<MissingYouthInfo>?>(null) }
    var waSentToApp by remember { mutableStateOf(false) }
    var waAppOnlyCount by remember { mutableIntStateOf(0) }
    var waTotalAppSent by remember { mutableIntStateOf(0) }
    var waSnapshotMessage by remember { mutableStateOf("") }
    var waSnapshotScope by remember { mutableStateOf(AdminReminderScope.DAILY) }
    var waSnapshotIncludeMissing by remember { mutableStateOf(false) }
    var waStatuses by remember { mutableStateOf<Map<String, WhatsAppItemStatus>>(emptyMap()) }

    val today = remember { FastDate.today() }
    val isTrialNow = remember(today) { FastCalendar.isTrialMode(today) }
    val currentWeek = remember(today) { FastCalendar.weekIndexForDate(today) }
    val dailyPeriodKey = remember(today) { FastCalendar.periodKeyForTask(TaskFrequency.DAILY, today) }
    val weeklyPeriodKey = remember(today) { FastCalendar.periodKeyForTask(TaskFrequency.WEEKLY, today) }

    val activeDailyTasks = remember(allTasks, today) {
        allTasks
            .filter {
                it.isActive &&
                    TaskFrequency.fromKey(it.frequency) == TaskFrequency.DAILY &&
                    FastCalendar.isTaskVisibleOnDate(it, today) &&
                    !FastCalendar.isTaskLiturgicallySuspended(it, today)
            }
            .sortedBy { it.sortOrder }
    }
    val activeWeeklyTasks = remember(allTasks, today, isTrialNow, currentWeek) {
        allTasks
            .filter {
                it.isActive &&
                    TaskFrequency.fromKey(it.frequency) == TaskFrequency.WEEKLY &&
                    FastCalendar.isTaskVisibleOnDate(it, today) &&
                    !(!isTrialNow && currentWeek == 1 && (it.id == "task_kiahk_tasbeha" || it.title.contains("كيهك")))
            }
            .sortedBy { it.sortOrder }
    }

    val effectiveSelectedDailyIds = remember(activeDailyTasks, selectedDailyIds) {
        val valid = activeDailyTasks.mapTo(HashSet()) { it.id }
        selectedDailyIds?.filterTo(LinkedHashSet()) { it in valid } ?: valid
    }
    val effectiveSelectedWeeklyIds = remember(activeWeeklyTasks, selectedWeeklyIds) {
        val valid = activeWeeklyTasks.mapTo(HashSet()) { it.id }
        selectedWeeklyIds?.filterTo(LinkedHashSet()) { it in valid } ?: valid
    }
    val selectedDailyTasks = remember(activeDailyTasks, effectiveSelectedDailyIds) {
        activeDailyTasks.filter { it.id in effectiveSelectedDailyIds }
    }
    val selectedWeeklyTasks = remember(activeWeeklyTasks, effectiveSelectedWeeklyIds) {
        activeWeeklyTasks.filter { it.id in effectiveSelectedWeeklyIds }
    }

    val youthMissingList = remember(
        allUsers,
        selectedDailyTasks,
        selectedWeeklyTasks,
        allSubmissions,
        dailyPeriodKey,
        weeklyPeriodKey,
        isTrialNow
    ) {
        val dailyDoneByUser = HashMap<String, HashSet<String>>()
        val weeklyDoneByUser = HashMap<String, HashSet<String>>()
        val everSubmittedUsers = HashSet<String>()
        val dailyIds = selectedDailyTasks.mapTo(HashSet()) { it.id }
        val weeklyIds = selectedWeeklyTasks.mapTo(HashSet()) { it.id }

        allSubmissions.forEach { s ->
            if (s.status == SubmissionStatus.REJECTED.key || com.example.data.ReferralEngine.isSystemOrBonusSubmission(s)) return@forEach
            if (isTrialNow || FastCalendar.isOfficialSubmission(s)) {
                everSubmittedUsers.add(s.userId)
            }
            if (s.taskId in dailyIds && s.periodKey == dailyPeriodKey) {
                dailyDoneByUser.getOrPut(s.userId) { HashSet() }.add(s.taskId)
            } else if (s.taskId in weeklyIds && s.periodKey == weeklyPeriodKey) {
                weeklyDoneByUser.getOrPut(s.userId) { HashSet() }.add(s.taskId)
            }
        }

        allUsers.map { user ->
            val doneDailySet = dailyDoneByUser[user.id].orEmpty()
            val doneWeeklySet = weeklyDoneByUser[user.id].orEmpty()
            val missingDailyTitles = selectedDailyTasks.filter { it.id !in doneDailySet }.map { it.title }
            val missingWeeklyTitles = selectedWeeklyTasks.filter { it.id !in doneWeeklySet }.map { it.title }
            val hasEverParticipated = user.id in everSubmittedUsers || user.bonusPoints > 0
            MissingYouthInfo(
                user = user,
                normalizedPhone = normalizeWhatsAppPhone(user.phone),
                hasEverParticipated = hasEverParticipated,
                missingDailyCount = missingDailyTitles.size,
                totalDailyCount = selectedDailyTasks.size,
                missingDailyTitles = missingDailyTitles,
                missingWeeklyCount = missingWeeklyTitles.size,
                totalWeeklyCount = selectedWeeklyTasks.size,
                missingWeeklyTitles = missingWeeklyTitles
            )
        }.sortedBy { it.user.fullName }
    }

    fun targetsFor(targetScope: AdminReminderScope, mode: MissingFilterMode): List<MissingYouthInfo> {
        return youthMissingList.filter { info ->
            val total = when (targetScope) {
                AdminReminderScope.DAILY -> info.totalDailyCount
                AdminReminderScope.WEEKLY -> info.totalWeeklyCount
                AdminReminderScope.BOTH -> info.totalDailyCount + info.totalWeeklyCount
            }
            val missing = when (targetScope) {
                AdminReminderScope.DAILY -> info.missingDailyCount
                AdminReminderScope.WEEKLY -> info.missingWeeklyCount
                AdminReminderScope.BOTH -> info.missingDailyCount + info.missingWeeklyCount
            }
            if (total <= 0) return@filter false
            val done = total - missing
            when (mode) {
                MissingFilterMode.PARTIAL_MISSING -> done > 0 && missing > 0
                MissingFilterMode.ZERO_SENT -> done == 0 && info.hasEverParticipated
                MissingFilterMode.NEVER_PARTICIPATED -> done == 0 && !info.hasEverParticipated
            }
        }
    }

    val dailyTargets = remember(youthMissingList, filterMode) { targetsFor(AdminReminderScope.DAILY, filterMode) }
    val weeklyTargets = remember(youthMissingList, filterMode) { targetsFor(AdminReminderScope.WEEKLY, filterMode) }
    val bothTargets = remember(youthMissingList, filterMode) { targetsFor(AdminReminderScope.BOTH, filterMode) }

    val partialCountForScope = remember(youthMissingList, scope) {
        targetsFor(scope, MissingFilterMode.PARTIAL_MISSING).size
    }
    val zeroSentCountForScope = remember(youthMissingList, scope) {
        targetsFor(scope, MissingFilterMode.ZERO_SENT).size
    }
    val neverParticipatedCountForScope = remember(youthMissingList, scope) {
        targetsFor(scope, MissingFilterMode.NEVER_PARTICIPATED).size
    }

    val activeTargets = when (scope) {
        AdminReminderScope.DAILY -> dailyTargets
        AdminReminderScope.WEEKLY -> weeklyTargets
        AdminReminderScope.BOTH -> bothTargets
    }

    val targetsWithPhone = remember(activeTargets) {
        activeTargets.filter { it.normalizedPhone != null }
    }
    val targetsAppOnly = remember(activeTargets) {
        activeTargets.filter { it.normalizedPhone == null }
    }
    val effectiveSendInApp = sendInApp
    val effectiveSendWhatsApp = sendWhatsApp && targetsWithPhone.isNotEmpty()
    val hasSelectedChannel = effectiveSendInApp || effectiveSendWhatsApp

    val selectedCountForScope = when (scope) {
        AdminReminderScope.DAILY -> selectedDailyTasks.size
        AdminReminderScope.WEEKLY -> selectedWeeklyTasks.size
        AdminReminderScope.BOTH -> selectedDailyTasks.size + selectedWeeklyTasks.size
    }

    val effectiveSelectedTaskIdsForBroadcast = remember(
        scope,
        selectedDailyTasks,
        activeDailyTasks,
        selectedWeeklyTasks,
        activeWeeklyTasks
    ) {
        when (scope) {
            AdminReminderScope.DAILY ->
                if (selectedDailyTasks.size < activeDailyTasks.size) selectedDailyTasks.map { it.id } else emptyList()
            AdminReminderScope.WEEKLY ->
                if (selectedWeeklyTasks.size < activeWeeklyTasks.size) selectedWeeklyTasks.map { it.id } else emptyList()
            AdminReminderScope.BOTH -> {
                val isSubset =
                    selectedDailyTasks.size < activeDailyTasks.size ||
                        selectedWeeklyTasks.size < activeWeeklyTasks.size
                if (isSubset) {
                    selectedDailyTasks.map { it.id } + selectedWeeklyTasks.map { it.id }
                } else {
                    emptyList()
                }
            }
        }
    }

    fun applyDefaultCopyIfNeeded(nextScope: AdminReminderScope, nextMode: MissingFilterMode) {
        if (missingPresetActive) {
            title = MISSING_BY_NAME_TITLES[nextScope].orEmpty()
            message = MISSING_BY_NAME_MESSAGES[nextScope].orEmpty()
        } else if (!hasCustomMessage) {
            val (defTitle, defMsg) = defaultReminderCopy(nextScope, nextMode)
            title = defTitle
            message = defMsg
        }
    }

    fun syncScopeAndSingleTaskMode(
        nextScope: AdminReminderScope,
        nextDailyCount: Int,
        nextWeeklyCount: Int
    ) {
        val activeCount = when (nextScope) {
            AdminReminderScope.DAILY -> nextDailyCount
            AdminReminderScope.WEEKLY -> nextWeeklyCount
            AdminReminderScope.BOTH -> nextDailyCount + nextWeeklyCount
        }
        val nextMode =
            if (activeCount == 1 && filterMode == MissingFilterMode.PARTIAL_MISSING) {
                MissingFilterMode.ZERO_SENT
            } else {
                filterMode
            }
        scope = nextScope
        if (nextMode != filterMode) {
            filterMode = nextMode
        }
        applyDefaultCopyIfNeeded(nextScope, nextMode)
    }

    fun toggleDailyTask(taskId: String) {
        val nextSet = if (taskId in effectiveSelectedDailyIds) {
            effectiveSelectedDailyIds - taskId
        } else {
            effectiveSelectedDailyIds + taskId
        }
        selectedDailyIds = if (nextSet.size == activeDailyTasks.size) null else nextSet
        val nextScope = if (scope == AdminReminderScope.WEEKLY) AdminReminderScope.DAILY else scope
        syncScopeAndSingleTaskMode(nextScope, nextSet.size, selectedWeeklyTasks.size)
    }

    fun toggleAllDailyTasks() {
        val allSelected = selectedDailyTasks.size == activeDailyTasks.size
        val nextCount = if (allSelected) 0 else activeDailyTasks.size
        selectedDailyIds = if (allSelected) emptySet() else null
        val nextScope = if (scope == AdminReminderScope.WEEKLY) AdminReminderScope.DAILY else scope
        syncScopeAndSingleTaskMode(nextScope, nextCount, selectedWeeklyTasks.size)
    }

    fun toggleWeeklyTask(taskId: String) {
        val nextSet = if (taskId in effectiveSelectedWeeklyIds) {
            effectiveSelectedWeeklyIds - taskId
        } else {
            effectiveSelectedWeeklyIds + taskId
        }
        selectedWeeklyIds = if (nextSet.size == activeWeeklyTasks.size) null else nextSet
        val nextScope = if (scope == AdminReminderScope.DAILY) AdminReminderScope.WEEKLY else scope
        syncScopeAndSingleTaskMode(nextScope, selectedDailyTasks.size, nextSet.size)
    }

    fun toggleAllWeeklyTasks() {
        val allSelected = selectedWeeklyTasks.size == activeWeeklyTasks.size
        val nextCount = if (allSelected) 0 else activeWeeklyTasks.size
        selectedWeeklyIds = if (allSelected) emptySet() else null
        val nextScope = if (scope == AdminReminderScope.DAILY) AdminReminderScope.WEEKLY else scope
        syncScopeAndSingleTaskMode(nextScope, selectedDailyTasks.size, nextCount)
    }

    fun applyMissingByNamePreset(targetScope: AdminReminderScope = scope) {
        title = MISSING_BY_NAME_TITLES[targetScope].orEmpty()
        message = MISSING_BY_NAME_MESSAGES[targetScope].orEmpty()
        includeMissingTasks = true
        missingPresetActive = true
        hasCustomMessage = true
    }

    fun personalizedWhatsAppText(
        info: MissingYouthInfo,
        bodyText: String,
        targetScope: AdminReminderScope,
        withMissingTasks: Boolean
    ): String {
        val resolved = OfficialReadingPlan.resolvePersonalizedReminderMessage(
            baseMessage = bodyText,
            userFullName = info.user.fullName,
            scope = targetScope,
            missingDailyTitles = info.missingDailyTitles,
            missingWeeklyTitles = info.missingWeeklyTitles,
            includeMissingTasks = withMissingTasks
        )
        val firstName = info.user.fullName.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        val hasPersonalGreeting =
            bodyText.contains("{الاسم}") || (firstName.isNotBlank() && resolved.contains(firstName))
        return if (hasPersonalGreeting) resolved else "سلام ونعمة يا ${info.user.fullName} ✨\n$resolved"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val activeWaQueue = waQueueTargets
        if (activeWaQueue != null) {
            val sentCount = activeWaQueue.count { waStatuses[it.user.id] == WhatsAppItemStatus.SENT }
            val skippedCount = activeWaQueue.count { waStatuses[it.user.id] == WhatsAppItemStatus.NO_WHATSAPP }
            val doneCount = sentCount + skippedCount
            val nextPending = activeWaQueue.firstOrNull {
                (waStatuses[it.user.id] ?: WhatsAppItemStatus.PENDING) == WhatsAppItemStatus.PENDING
            }
            val progress = if (activeWaQueue.isNotEmpty()) {
                doneCount.toFloat() / activeWaQueue.size.toFloat()
            } else {
                1f
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = WhatsAppGreen,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Chat,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "إرسال التذكير عبر واتساب العادي",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "واتساب العادي فقط (بدون بيزنس)",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "إغلاق",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                    // Compact Combined Channel + Progress Strip
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (waSentToApp) Icons.Filled.CheckCircle else Icons.Filled.Chat,
                                        contentDescription = null,
                                        tint = if (waSentToApp) ApprovedEmerald else WhatsAppGreen,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = buildString {
                                            append(
                                                if (waSentToApp) "أُرسل بالتطبيق ($waTotalAppSent)"
                                                else "واتساب العادي فقط"
                                            )
                                            if (waAppOnlyCount > 0) append(" • $waAppOnlyCount بدون رقم")
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (waSentToApp) ApprovedEmerald else WhatsAppGreen,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "مرسل: $sentCount • تخطي: $skippedCount ($doneCount/${activeWaQueue.size})",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentTextColor,
                                    maxLines = 1
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = WhatsAppGreen,
                                trackColor = MaterialTheme.colorScheme.outlineVariant,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }

                    // Compact Active Next Recipient Card
                    if (nextPending != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = WhatsAppGreen.copy(alpha = if (isDark) 0.14f else 0.08f),
                            border = BorderStroke(1.dp, WhatsAppGreen.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            color = WhatsAppGreen.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "التالي ${doneCount + 1}/${activeWaQueue.size}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = WhatsAppGreen,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = nextPending.user.fullName,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = nextPending.user.phone,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }

                                if (waSnapshotIncludeMissing) {
                                    val missingList = when (waSnapshotScope) {
                                        AdminReminderScope.DAILY -> nextPending.missingDailyTitles
                                        AdminReminderScope.WEEKLY -> nextPending.missingWeeklyTitles
                                        AdminReminderScope.BOTH -> nextPending.missingDailyTitles + nextPending.missingWeeklyTitles
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(0.7.dp, WarmGold.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "الناقص: ${missingList.joinToString(" • ").ifBlank { "لا توجد مهام ناقصة" }}",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            openWhatsAppChat(
                                                context = context,
                                                rawPhone = nextPending.user.phone,
                                                message = personalizedWhatsAppText(
                                                    info = nextPending,
                                                    bodyText = waSnapshotMessage,
                                                    targetScope = waSnapshotScope,
                                                    withMissingTasks = waSnapshotIncludeMissing
                                                )
                                            )
                                            waStatuses = waStatuses + (nextPending.user.id to WhatsAppItemStatus.SENT)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .testTag("whatsapp_queue_send_next_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Chat,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "واتساب لـ ${nextPending.user.fullName}",
                                            fontSize = 11.sp,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            waStatuses = waStatuses + (nextPending.user.id to WhatsAppItemStatus.NO_WHATSAPP)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .height(38.dp)
                                            .testTag("whatsapp_queue_skip_no_wa_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.SkipNext,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "تخطي",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = ApprovedEmeraldBg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = ApprovedEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "تمت متابعة جميع الأرقام بنجاح ($sentCount مرسل) 🎉",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ApprovedEmerald
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "قائمة الأرقام (${activeWaQueue.size} شاب):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accentTextColor
                        )
                        Text(
                            text = "المتبقي: ${(activeWaQueue.size - doneCount).coerceAtLeast(0)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Expanded LazyColumn taking all remaining height
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)),
                        contentPadding = PaddingValues(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        items(activeWaQueue, key = { it.user.id }) { item ->
                            val st = waStatuses[item.user.id] ?: WhatsAppItemStatus.PENDING
                            val isCurrent = nextPending?.user?.id == item.user.id
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = if (isCurrent) {
                                    BorderStroke(1.dp, WhatsAppGreen.copy(alpha = 0.65f))
                                } else {
                                    BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.user.fullName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Text(
                                            text = item.user.phone,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }

                                    when (st) {
                                        WhatsAppItemStatus.SENT -> Surface(
                                            color = ApprovedEmeraldBg,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "تم الفتح ✅",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ApprovedEmerald,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        WhatsAppItemStatus.NO_WHATSAPP -> Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = if (waSentToApp) "تطبيق فقط 📱" else "بدون واتساب",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        WhatsAppItemStatus.PENDING -> Unit
                                    }

                                    Surface(
                                        color = WhatsAppGreen.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                openWhatsAppChat(
                                                    context = context,
                                                    rawPhone = item.user.phone,
                                                    message = personalizedWhatsAppText(
                                                        info = item,
                                                        bodyText = waSnapshotMessage,
                                                        targetScope = waSnapshotScope,
                                                        withMissingTasks = waSnapshotIncludeMissing
                                                    )
                                                )
                                                waStatuses = waStatuses + (item.user.id to WhatsAppItemStatus.SENT)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Chat,
                                                contentDescription = "فتح واتساب العادي",
                                                tint = WhatsAppGreen,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = if (st == WhatsAppItemStatus.SENT) "إعادة" else "واتساب",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = WhatsAppGreen
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                    ) {
                        Text(
                            text = "إنهاء وإغلاق",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            return@Dialog
        }

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = MidnightTeal,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = BrightGold,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "تذكير مباشر للشباب المتأخرين",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "اختر قناة الإرسال في كل مرة: داخل التطبيق، واتساب العادي، أو بالاثنين معاً",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                if (lastReminder != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "آخر تذكير أُرسل لـ ${lastReminder.targetUserIds.size} شاب",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentTextColor
                            )
                            Text(
                                text = formatTimestampArabic(lastReminder.sentAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 1) Scope Selector + Inline Compact Per-Task Checklist Cards
                Text(
                    text = "1. اختر المهام المراد التذكير بها:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentTextColor
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScopeTaskChecklistCard(
                        title = "اليومية",
                        targetCount = dailyTargets.size,
                        tasks = activeDailyTasks,
                        selectedTaskIds = effectiveSelectedDailyIds,
                        isScopeActive = scope == AdminReminderScope.DAILY,
                        accentTextColor = accentTextColor,
                        scopeTestTag = "admin_reminder_scope_daily",
                        toggleAllTestTag = "admin_reminder_toggle_all_daily",
                        onSelectScope = {
                            syncScopeAndSingleTaskMode(
                                AdminReminderScope.DAILY,
                                selectedDailyTasks.size,
                                selectedWeeklyTasks.size
                            )
                        },
                        onToggleAll = { toggleAllDailyTasks() },
                        onToggleTask = { toggleDailyTask(it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    ScopeTaskChecklistCard(
                        title = "الأسبوعية",
                        targetCount = weeklyTargets.size,
                        tasks = activeWeeklyTasks,
                        selectedTaskIds = effectiveSelectedWeeklyIds,
                        isScopeActive = scope == AdminReminderScope.WEEKLY,
                        accentTextColor = accentTextColor,
                        scopeTestTag = "admin_reminder_scope_weekly",
                        toggleAllTestTag = "admin_reminder_toggle_all_weekly",
                        onSelectScope = {
                            syncScopeAndSingleTaskMode(
                                AdminReminderScope.WEEKLY,
                                selectedDailyTasks.size,
                                selectedWeeklyTasks.size
                            )
                        },
                        onToggleAll = { toggleAllWeeklyTasks() },
                        onToggleTask = { toggleWeeklyTask(it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }

                // Slim full-width "Daily + Weekly" card combining checked tasks from both cards
                val bothSelected = scope == AdminReminderScope.BOTH
                Surface(
                    color = if (bothSelected) MidnightTeal else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (bothSelected) 1.2.dp else 0.8.dp,
                        color = if (bothSelected) WarmGold else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            syncScopeAndSingleTaskMode(
                                AdminReminderScope.BOTH,
                                selectedDailyTasks.size,
                                selectedWeeklyTasks.size
                            )
                        }
                        .testTag("admin_reminder_scope_both")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "اليومية + الأسبوعية",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (bothSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = "(${selectedDailyTasks.size} يومية + ${selectedWeeklyTasks.size} أسبوعية)",
                                fontSize = 10.sp,
                                color = if (bothSelected) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = if (bothSelected) WarmGold else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "${bothTargets.size} شاب",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (bothSelected) MidnightTealDark else accentTextColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Sub-filter mode: 3 mutually exclusive outreach buckets
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            Triple(MissingFilterMode.PARTIAL_MISSING, "بدأ وتبقّى له", partialCountForScope),
                            Triple(MissingFilterMode.ZERO_SENT, "لم يرسل بعد", zeroSentCountForScope),
                            Triple(MissingFilterMode.NEVER_PARTICIPATED, "لم يشارك نهائياً", neverParticipatedCountForScope)
                        ).forEach { (mode, label, count) ->
                            val selected = filterMode == mode
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable {
                                        filterMode = mode
                                        if (!hasCustomMessage && !missingPresetActive) {
                                            val (defTitle, defMsg) = defaultReminderCopy(scope, mode)
                                            title = defTitle
                                            message = defMsg
                                        }
                                    }
                                    .testTag("reminder_filter_${mode.name.lowercase()}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 3.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) accentTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        color = if (selected) MidnightTeal else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "$count",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (selected) BrightGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = when (filterMode) {
                            MissingFilterMode.PARTIAL_MISSING ->
                                "فقط من أرسل بعض المهام وتبقّت عليه مهام أخرى (مستبعد من لم يرسل بعد ومن لم يشارك نهائياً)."
                            MissingFilterMode.ZERO_SENT ->
                                "فقط المتفاعلون سابقاً الذين لم يرسلوا أي مهمة في هذه الفترة بعد (مستبعد من لم يشارك نهائياً)."
                            MissingFilterMode.NEVER_PARTICIPATED ->
                                "فقط المسجلون الذين لم يرسلوا أي مهمة نهائياً منذ بداية التحدي (للافتقاد الخاص)."
                        },
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 2) Encouraging Message Presets + Inputs
                Text(
                    text = "2. رسالة التذكير المشجعة:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentTextColor
                )

                // Featured Preset: Personalized Missing Tasks By Name
                Surface(
                    color = if (includeMissingTasks) MidnightTeal else WarmGold.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (includeMissingTasks) 1.2.dp else 1.dp,
                        color = if (includeMissingTasks) WarmGold else WarmGold.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { applyMissingByNamePreset() }
                        .testTag("preset_missing_tasks_by_name")
                ) {
                    Text(
                        text = "المهام الناقصة بالاسم لكل شاب 📋",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (includeMissingTasks) BrightGold else accentTextColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    REMINDER_PRESETS.forEach { preset ->
                        Surface(
                            color = WarmGold.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.8.dp, WarmGold.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    title = preset.title
                                    message = preset.message
                                    hasCustomMessage = true
                                    missingPresetActive = false
                                    includeMissingTasks = false
                                }
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        hasCustomMessage = true
                        missingPresetActive = false
                    },
                    label = { Text("عنوان التذكير") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = {
                        message = it
                        hasCustomMessage = true
                        missingPresetActive = false
                    },
                    label = { Text("نص الرسالة التشجيعية") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_reminder_message_input")
                )

                // Personalized Missing Tasks Toggle
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (includeMissingTasks) WarmGold.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(
                        width = 0.9.dp,
                        color = if (includeMissingTasks) WarmGold.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val next = !includeMissingTasks
                            includeMissingTasks = next
                            if (next && !message.contains("{المهام_الناقصة}") && !hasCustomMessage) {
                                applyMissingByNamePreset()
                            } else if (!next) {
                                missingPresetActive = false
                            }
                        }
                        .testTag("include_missing_tasks_by_name_toggle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Checkbox(
                            checked = includeMissingTasks,
                            onCheckedChange = { next ->
                                includeMissingTasks = next
                                if (next && !message.contains("{المهام_الناقصة}") && !hasCustomMessage) {
                                    applyMissingByNamePreset()
                                } else if (!next) {
                                    missingPresetActive = false
                                }
                            },
                            colors = CheckboxDefaults.colors(checkedColor = MidnightTeal)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = 6.dp, end = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "إدراج المهام الناقصة بالاسم لكل شاب تلقائياً 📋",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentTextColor
                            )
                            Text(
                                text = "تُستبدل المهام الناقصة حسب كل شاب تلقائياً (يومية أو أسبوعية) في التطبيق وواتساب.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Live Preview for first target when enabled
                if (includeMissingTasks && activeTargets.isNotEmpty()) {
                    val sample = activeTargets.first()
                    val previewText = OfficialReadingPlan.resolvePersonalizedReminderMessage(
                        baseMessage = message,
                        userFullName = sample.user.fullName,
                        scope = scope,
                        missingDailyTitles = sample.missingDailyTitles,
                        missingWeeklyTitles = sample.missingWeeklyTitles,
                        includeMissingTasks = true
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(0.8.dp, MidnightTeal.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "معاينة الرسالة كما ستصل لـ (${sample.user.fullName}):",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentTextColor
                            )
                            Text(
                                text = previewText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // 3) Reminder Delivery Channels (In-App and/or Personal WhatsApp)
                if (activeTargets.isNotEmpty()) {
                    Text(
                        text = "3. اختر قناة التذكير (يمكنك اختيار واحدة أو الاثنين معاً):",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = accentTextColor
                    )

                    // Channel A: In-App Notification
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (effectiveSendInApp) {
                            MidnightTeal.copy(alpha = if (isDark) 0.22f else 0.07f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (effectiveSendInApp) {
                                MidnightTeal.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { sendInApp = !sendInApp }
                            .testTag("admin_reminder_inapp_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Checkbox(
                                checked = effectiveSendInApp,
                                onCheckedChange = { sendInApp = it },
                                colors = CheckboxDefaults.colors(checkedColor = MidnightTeal)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(top = 6.dp, end = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhoneAndroid,
                                        contentDescription = null,
                                        tint = accentTextColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "إرسال عبر التطبيق (إشعار مباشر)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accentTextColor
                                    )
                                    Surface(
                                        color = MidnightTeal.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "${activeTargets.size} شاب",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accentTextColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "يظهر كإشعار وبطاقة تذكير داخل التطبيق لجميع المستهدفين فور فتحه أو في التنبيهات.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Channel B: Personal WhatsApp
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (effectiveSendWhatsApp) {
                            WhatsAppGreen.copy(alpha = if (isDark) 0.14f else 0.08f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (effectiveSendWhatsApp) {
                                WhatsAppGreen.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = targetsWithPhone.isNotEmpty()) {
                                sendWhatsApp = !sendWhatsApp
                            }
                            .testTag("admin_reminder_whatsapp_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Checkbox(
                                checked = effectiveSendWhatsApp,
                                enabled = targetsWithPhone.isNotEmpty(),
                                onCheckedChange = { sendWhatsApp = it },
                                colors = CheckboxDefaults.colors(checkedColor = WhatsAppGreen)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(top = 6.dp, end = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Chat,
                                        contentDescription = null,
                                        tint = WhatsAppGreen,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "إرسال عبر واتساب العادي (الشخصي)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accentTextColor
                                    )
                                    Surface(
                                        color = WhatsAppGreen.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "${targetsWithPhone.size} برقم",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WhatsAppGreen,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = when {
                                        effectiveSendInApp && effectiveSendWhatsApp ->
                                            "يفتح قائمة الإرسال السريع لواتسابك الشخصي العادي (وليس بيزنس)، ومن ليس لديه واتساب يُكتفى بتذكيره بالتطبيق."
                                        !effectiveSendInApp && effectiveSendWhatsApp ->
                                            "يفتح قائمة الإرسال السريع لواتسابك الشخصي العادي فقط (وليس بيزنس) بدون إرسال إشعار داخل التطبيق."
                                        else ->
                                            "يفتح قائمة الإرسال السريع لواتسابك الشخصي العادي (وليس واتساب بيزنس) للأرقام المسجلة."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (!hasSelectedChannel) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "اختر قناة إرسال واحدة على الأقل (التطبيق أو واتساب العادي)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // 4) Expandable Recipients Preview
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .clickable(enabled = activeTargets.isNotEmpty()) {
                                    showRecipients = !showRecipients
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = accentTextColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = when {
                                        selectedCountForScope == 0 ->
                                            "اختر مهمة واحدة على الأقل من الكارت أعلاه"
                                        activeTargets.isEmpty() ->
                                            "رائع! جميع الشباب أتموا هذه المهام 🎉"
                                        else ->
                                            "المستهدفون بالتذكير (${activeTargets.size} شاب)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accentTextColor
                                )
                            }
                            if (activeTargets.isNotEmpty()) {
                                Icon(
                                    imageVector = if (showRecipients) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        AnimatedVisibility(visible = showRecipients && activeTargets.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activeTargets.forEach { info ->
                                    val badge = when (scope) {
                                        AdminReminderScope.DAILY ->
                                            if (info.missingDailyCount == info.totalDailyCount) "لم يرسل اليوم"
                                            else "ناقص ${info.missingDailyCount}/${info.totalDailyCount}"
                                        AdminReminderScope.WEEKLY ->
                                            if (info.missingWeeklyCount == info.totalWeeklyCount) "لم يرسل الأسبوع"
                                            else "ناقص ${info.missingWeeklyCount}/${info.totalWeeklyCount}"
                                        AdminReminderScope.BOTH ->
                                            "يومي -${info.missingDailyCount} • أسبوعي -${info.missingWeeklyCount}"
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = info.user.fullName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = WarmGold.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accentTextColor,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (info.normalizedPhone != null) {
                                            IconButton(
                                                onClick = {
                                                    openWhatsAppChat(
                                                        context = context,
                                                        rawPhone = info.user.phone,
                                                        message = personalizedWhatsAppText(
                                                            info = info,
                                                            bodyText = message,
                                                            targetScope = scope,
                                                            withMissingTasks = includeMissingTasks
                                                        )
                                                    )
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Chat,
                                                    contentDescription = "إرسال واتساب عادي",
                                                    tint = WhatsAppGreen,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.PhoneAndroid,
                                                contentDescription = "تذكير بالتطبيق فقط",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Send Button
                if (activeTargets.isEmpty()) {
                    Surface(
                        color = if (selectedCountForScope == 0) {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        } else {
                            ApprovedEmerald.copy(alpha = 0.14f)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (selectedCountForScope == 0) accentTextColor else ApprovedEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (selectedCountForScope == 0) {
                                    "اختر مهمة واحدة على الأقل من الكارت أعلاه"
                                } else {
                                    "الجميع ملتزم حالياً — لا يوجد متأخرون!"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedCountForScope == 0) accentTextColor else ApprovedEmerald
                            )
                        }
                    }
                } else {
                    val isWhatsAppOnly = !effectiveSendInApp && effectiveSendWhatsApp
                    Button(
                        enabled = !sending && message.isNotBlank() && hasSelectedChannel,
                        onClick = {
                            val snapshotTargets = targetsWithPhone
                            val snapshotAppOnly = targetsAppOnly.size
                            val snapshotTotal = activeTargets.size
                            val snapshotMsg = message
                            val snapshotScope = scope
                            val snapshotIncludeMissing = includeMissingTasks
                            val openWaAfter = effectiveSendWhatsApp

                            if (!effectiveSendInApp) {
                                if (openWaAfter) {
                                    waStatuses = snapshotTargets.associate {
                                        it.user.id to WhatsAppItemStatus.PENDING
                                    }
                                    waSnapshotMessage = snapshotMsg
                                    waSnapshotScope = snapshotScope
                                    waSnapshotIncludeMissing = snapshotIncludeMissing
                                    waSentToApp = false
                                    waTotalAppSent = 0
                                    waAppOnlyCount = snapshotAppOnly
                                    waQueueTargets = snapshotTargets
                                }
                                return@Button
                            }

                            sending = true
                            onSend(
                                scope,
                                activeTargets.map { it.user.id },
                                title,
                                message,
                                includeMissingTasks,
                                effectiveSelectedTaskIdsForBroadcast
                            ) { ok ->
                                sending = false
                                if (ok) {
                                    if (openWaAfter) {
                                        waStatuses = snapshotTargets.associate {
                                            it.user.id to WhatsAppItemStatus.PENDING
                                        }
                                        waSnapshotMessage = snapshotMsg
                                        waSnapshotScope = snapshotScope
                                        waSnapshotIncludeMissing = snapshotIncludeMissing
                                        waSentToApp = true
                                        waTotalAppSent = snapshotTotal
                                        waAppOnlyCount = snapshotAppOnly
                                        waQueueTargets = snapshotTargets
                                    } else {
                                        onDismiss()
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isWhatsAppOnly) WhatsAppGreen else MidnightTeal
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("admin_send_reminder_confirm_button")
                    ) {
                        Icon(
                            imageVector = if (isWhatsAppOnly) Icons.Filled.Chat else Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = if (isWhatsAppOnly) Color.White else BrightGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                sending -> "جاري الإرسال..."
                                !hasSelectedChannel -> "اختر قناة إرسال أولاً"
                                effectiveSendInApp && effectiveSendWhatsApp ->
                                    "إرسال للتطبيق (${activeTargets.size}) + واتساب العادي (${targetsWithPhone.size})"
                                effectiveSendInApp ->
                                    "إرسال تذكير داخل التطبيق فقط (${activeTargets.size} شاب)"
                                else ->
                                    "بدء الإرسال عبر واتساب العادي فقط (${targetsWithPhone.size} رقم)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeTaskChecklistCard(
    title: String,
    targetCount: Int,
    tasks: List<ChallengeTask>,
    selectedTaskIds: Set<String>,
    isScopeActive: Boolean,
    accentTextColor: Color,
    scopeTestTag: String,
    toggleAllTestTag: String,
    onSelectScope: () -> Unit,
    onToggleAll: () -> Unit,
    onToggleTask: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val allSelected = tasks.isNotEmpty() && tasks.all { it.id in selectedTaskIds }
    val selectedCount = tasks.count { it.id in selectedTaskIds }

    Surface(
        color = if (isScopeActive) MidnightTeal else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (isScopeActive) 1.2.dp else 0.8.dp,
            color = if (isScopeActive) WarmGold else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onSelectScope() }
            .testTag(scopeTestTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isScopeActive) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Surface(
                    color = if (isScopeActive) WarmGold else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "$targetCount شاب",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isScopeActive) MidnightTealDark else accentTextColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }

            HorizontalDivider(
                color = if (isScopeActive) Color.White.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "المحدد: $selectedCount/${tasks.size}",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isScopeActive) Color.White.copy(alpha = 0.78f)
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (allSelected) "إلغاء الكل" else "الكل",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isScopeActive) BrightGold else accentTextColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onToggleAll() }
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                        .testTag(toggleAllTestTag)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                tasks.forEach { task ->
                    val checked = task.id in selectedTaskIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    isScopeActive && checked -> Color.White.copy(alpha = 0.12f)
                                    !isScopeActive && checked -> MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                    else -> Color.Transparent
                                }
                            )
                            .clickable { onToggleTask(task.id) }
                            .padding(horizontal = 4.dp, vertical = 3.dp)
                            .testTag("admin_reminder_task_${task.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Surface(
                            color = when {
                                checked && isScopeActive -> WarmGold
                                checked -> MidnightTeal
                                else -> Color.Transparent
                            },
                            shape = RoundedCornerShape(3.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = when {
                                    checked && isScopeActive -> WarmGold
                                    checked -> MidnightTeal
                                    isScopeActive -> Color.White.copy(alpha = 0.45f)
                                    else -> MaterialTheme.colorScheme.outline
                                }
                            ),
                            modifier = Modifier.size(13.dp)
                        ) {
                            if (checked) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = if (isScopeActive) MidnightTealDark else Color.White,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = compactReminderTaskLabel(task),
                            fontSize = 10.sp,
                            fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isScopeActive && checked -> Color.White
                                isScopeActive -> Color.White.copy(alpha = 0.58f)
                                checked -> accentTextColor
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
