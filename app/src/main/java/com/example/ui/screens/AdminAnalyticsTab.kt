package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChallengeTask
import com.example.data.FastCalendar
import com.example.data.FastDate
import com.example.data.OfficialReadingPlan
import com.example.data.SubmissionStatus
import com.example.data.TaskFrequency
import com.example.data.TaskSubmission
import com.example.data.YouthUser
import com.example.ui.theme.ApprovedEmerald
import com.example.ui.theme.ApprovedEmeraldBg
import com.example.ui.theme.BrightGold
import com.example.ui.theme.MidnightTeal
import com.example.ui.theme.MidnightTealDark
import com.example.ui.theme.NativityBurgundy
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.RejectedRed
import com.example.ui.theme.RejectedRedBg
import com.example.ui.theme.WarmGold
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

private enum class AnalyticsInclusionMode { ALL_VALID, APPROVED_ONLY }
private enum class AnalyticsTaskFilter(val labelAr: String) {
    ALL("الكل"),
    DAILY("يومي"),
    WEEKLY("أسبوعي")
}

private data class DailyChartPoint(
    val iso: String,
    val label: String,
    val commitmentPct: Int,
    val userParticipationPct: Int,
    val completedTasks: Int,
    val activeYouth: Int
)

private data class FullFastChartPoint(
    val dayNum: Int,
    val iso: String,
    val shortLabel: String,
    val fullArabicLabel: String,
    val participationPct: Int?,
    val completionPct: Int?,
    val registeredUsers: Int?,
    val newRegistrations: Int,
    val activeYouth: Int,
    val completedTasks: Int,
    val isFuture: Boolean
)

private data class WeeklyChartPoint(
    val key: String,
    val label: String,
    val weeklyPct: Int,
    val dailyAvgPct: Int,
    val weeklyCompleted: Int,
    val activeYouth: Int
)

private data class PerTaskChartRow(
    val id: String,
    val fullTitle: String,
    val shortTitle: String,
    val frequency: TaskFrequency,
    val isKiahkTask: Boolean = false,
    val pct: Int,
    val completedCount: Int,
    val expectedTotal: Int,
    val expectedPeriodsPerUser: Int
)

private data class DonutSlice(
    val label: String,
    val count: Int,
    val pct: Int,
    val color: Color
)

private fun addDaysToDate(base: FastDate, deltaDays: Int): FastDate {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, base.year)
        set(Calendar.MONTH, base.month - 1)
        set(Calendar.DAY_OF_MONTH, base.day)
        add(Calendar.DAY_OF_YEAR, deltaDays)
    }
    return FastDate(
        year = cal.get(Calendar.YEAR),
        month = cal.get(Calendar.MONTH) + 1,
        day = cal.get(Calendar.DAY_OF_MONTH)
    )
}

private fun parseIsoFastDate(iso: String): FastDate? {
    val parts = iso.trim().split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    return FastDate(y, m, d)
}

private fun extractSubIso(sub: TaskSubmission): String {
    val raw = sub.submissionDate.trim()
    if (raw.length == 10 && raw[4] == '-' && raw[7] == '-') return raw
    val cal = Calendar.getInstance().apply { timeInMillis = sub.submittedAt }
    return String.format(
        Locale.US,
        "%04d-%02d-%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
}

private fun timestampToIsoDate(epochMillis: Long): String {
    if (epochMillis <= 0L) return FastCalendar.START_DATE.toIsoString()
    val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    return String.format(
        Locale.US,
        "%04d-%02d-%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
}

private fun niceCountAxisMax(maxCount: Int): Int {
    val target = kotlin.math.ceil(maxCount * 1.08).toInt().coerceAtLeast(4)
    return when {
        target <= 12 -> ((target + 3) / 4) * 4
        target <= 40 -> ((target + 7) / 8) * 8
        else -> ((target + 19) / 20) * 20
    }
}

private fun inferSubFrequency(sub: TaskSubmission, taskById: Map<String, ChallengeTask>): TaskFrequency {
    taskById[sub.taskId]?.let { return TaskFrequency.fromKey(it.frequency) }
    val pk = sub.periodKey.uppercase(Locale.US)
    return when {
        pk.startsWith("WEEK_") || pk.startsWith("TRIAL_WEEK") -> TaskFrequency.WEEKLY
        pk == "FAST_2026" || pk.startsWith("TRIAL_ONCE") -> TaskFrequency.ONCE
        else -> TaskFrequency.DAILY
    }
}

private fun shortTaskName(title: String): String = when {
    title.contains("قراءة الإنجيل") -> "الإنجيل اليومي"
    title.contains("الأجبية") -> "صلاة الأجبية"
    title.contains("صلاة يسوع") -> "صلاة يسوع"
    title.contains("الصوم الانقطاعي") && (title.contains("ميطان") || title.contains("مطان")) -> "الصوم والميطانيات"
    title.contains("الصوم الانقطاعي") -> "الصوم الانقطاعي"
    title.contains("ميطان") || title.contains("مطان") -> "المطانيات"
    title.contains("القداس") -> "القداس والتناول"
    title.contains("كيهك") -> "تسبحة كيهك"
    title.contains("الاجتماع") -> "الاجتماع/التلمذة"
    title.contains("تجسد الكلمة") && title.contains("قراءة") -> "كتاب تجسد الكلمة"
    title.contains("المسابقة") -> "المسابقة الأسبوعية"
    title.contains("الاعتراف") -> "سر الاعتراف"
    title.length > 20 -> title.take(19) + "…"
    else -> title
}

private fun isKiahkTasbehaTask(task: ChallengeTask): Boolean =
    task.id == "task_kiahk_tasbeha" || task.title.contains("كيهك")

@Composable
fun AdminSpiritualAnalyticsTab(
    allSubmissions: List<TaskSubmission>,
    allTasks: List<ChallengeTask>,
    allUsers: List<YouthUser>,
    deletedUsers: List<OfficialReadingPlan.DeletedUserRecord> = emptyList()
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val primaryChartColor = if (isDark) Color(0xFF43B5C4) else MidnightTeal
    val goldChartColor = if (isDark) BrightGold else WarmGold
    val burgundyChartColor = if (isDark) Color(0xFFE57385) else NativityBurgundy
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    var inclusionMode by remember { mutableStateOf(AnalyticsInclusionMode.ALL_VALID) }
    var excludeInactiveZeroPoints by remember { mutableStateOf(false) }
    var taskFilter by remember { mutableStateOf(AnalyticsTaskFilter.ALL) }

    val today = remember { FastDate.today() }
    val todayIso = remember(today) { today.toIsoString() }
    val currentWeek = remember(today) { FastCalendar.weekIndexForDate(today) }
    val isTrialNow = remember(today) { FastCalendar.isTrialMode(today) }

    val activeTasks = remember(allTasks) {
        allTasks.filter { it.isActive }.sortedBy { it.sortOrder }
    }
    val taskById = remember(allTasks) { allTasks.associateBy { it.id } }
    val dailyTasks = remember(activeTasks) {
        activeTasks.filter { TaskFrequency.fromKey(it.frequency) == TaskFrequency.DAILY }
    }
    val weeklyTasks = remember(activeTasks) {
        activeTasks.filter { TaskFrequency.fromKey(it.frequency) == TaskFrequency.WEEKLY }
    }

    val validSubmissions = remember(allSubmissions, inclusionMode) {
        allSubmissions.filter { s ->
            if (com.example.data.ReferralEngine.isSystemOrBonusSubmission(s)) return@filter false
            if (s.status == SubmissionStatus.REJECTED.key) return@filter false
            when (inclusionMode) {
                AnalyticsInclusionMode.APPROVED_ONLY -> s.status == SubmissionStatus.APPROVED.key
                AnalyticsInclusionMode.ALL_VALID ->
                    s.status == SubmissionStatus.APPROVED.key || s.status == SubmissionStatus.PENDING.key
            }
        }
    }

    val activeUsersList = remember(allUsers, validSubmissions, isTrialNow) {
        val subUserIds = HashSet<String>()
        validSubmissions.forEach { s ->
            if (!isTrialNow && !FastCalendar.isOfficialSubmission(s)) return@forEach
            subUserIds.add(s.userId)
        }
        allUsers.filter { it.id in subUserIds || it.bonusPoints > 0 }
    }
    val totalRegisteredCount = allUsers.size
    val inactiveZeroCount = (totalRegisteredCount - activeUsersList.size).coerceAtLeast(0)
    val effectiveUsers = remember(excludeInactiveZeroPoints, activeUsersList, allUsers) {
        if (excludeInactiveZeroPoints) activeUsersList else allUsers
    }
    val usersCount = effectiveUsers.size
    val safeUsers = usersCount.coerceAtLeast(1)
    val safeDaily = dailyTasks.size.coerceAtLeast(1)
    val safeWeekly = weeklyTasks.size.coerceAtLeast(1)

    // 1) Last 7 Days Trend
    val dailyTrend = remember(today, validSubmissions, taskById, safeUsers, dailyTasks) {
        (-6..0).map { offset ->
            val d = addDaysToDate(today, offset)
            val iso = d.toIsoString()
            val pairs = HashSet<String>()
            val users = HashSet<String>()
            validSubmissions.forEach { s ->
                if (inferSubFrequency(s, taskById) != TaskFrequency.DAILY) return@forEach
                val sIso = extractSubIso(s)
                if (sIso == iso || s.periodKey == iso || s.periodKey == "TRIAL_$iso") {
                    pairs.add("${s.userId}::${s.taskId}")
                    users.add(s.userId)
                }
            }
            val dayActiveDaily = dailyTasks.count { !FastCalendar.isTaskLiturgicallySuspended(it, d) }.coerceAtLeast(1)
            val pct = min(100, ((pairs.size.toDouble() / (safeUsers * dayActiveDaily)) * 100.0).roundToInt())
            val userPct = min(100, ((users.size.toDouble() / safeUsers) * 100.0).roundToInt())
            DailyChartPoint(
                iso = iso,
                label = "${d.day}/${d.month}",
                commitmentPct = pct,
                userParticipationPct = userPct,
                completedTasks = pairs.size,
                activeYouth = users.size
            )
        }
    }

    val userCreatedIsos = remember(effectiveUsers) {
        effectiveUsers.map { timestampToIsoDate(it.createdAt) }
    }

    // 1B) Full-Fast 37 Days (30 Nov 2026 -> 5 Jan 2027)
    val fullFastPoints = remember(todayIso, validSubmissions, taskById, safeUsers, dailyTasks, userCreatedIsos) {
        (0 until FastCalendar.FAST_DAYS_COUNT).map { offset ->
            val d = addDaysToDate(FastCalendar.START_DATE, offset)
            val iso = d.toIsoString()
            val pairs = HashSet<String>()
            val users = HashSet<String>()
            validSubmissions.forEach { s ->
                if (inferSubFrequency(s, taskById) != TaskFrequency.DAILY) return@forEach
                val sIso = extractSubIso(s)
                if (sIso == iso || s.periodKey == iso || s.periodKey == "TRIAL_$iso") {
                    pairs.add("${s.userId}::${s.taskId}")
                    users.add(s.userId)
                }
            }
            var registeredCount = 0
            var newRegsCount = 0
            userCreatedIsos.forEach { cIso ->
                if (cIso <= iso) registeredCount++
                if (cIso == iso) newRegsCount++
            }
            val dayActiveDaily = dailyTasks.count { !FastCalendar.isTaskLiturgicallySuspended(it, d) }.coerceAtLeast(1)
            val isFuture = iso > todayIso && users.isEmpty() && newRegsCount == 0
            val partPct = if (isFuture) null else min(100, ((users.size.toDouble() / safeUsers) * 100.0).roundToInt())
            val compPct = if (isFuture) null else min(100, ((pairs.size.toDouble() / (safeUsers * dayActiveDaily)) * 100.0).roundToInt())
            FullFastChartPoint(
                dayNum = offset + 1,
                iso = iso,
                shortLabel = "${d.day}/${d.month}",
                fullArabicLabel = d.toShortArabicLabel(),
                participationPct = partPct,
                completionPct = compPct,
                registeredUsers = if (isFuture) null else registeredCount,
                newRegistrations = newRegsCount,
                activeYouth = users.size,
                completedTasks = pairs.size,
                isFuture = isFuture
            )
        }
    }
    val elapsedFullFast = remember(fullFastPoints) { fullFastPoints.filter { !it.isFuture } }
    val avgFullParticipation = remember(elapsedFullFast) {
        if (elapsedFullFast.isEmpty()) 0
        else elapsedFullFast.map { it.participationPct ?: 0 }.average().roundToInt()
    }
    val avgFullCompletion = remember(elapsedFullFast) {
        if (elapsedFullFast.isEmpty()) 0
        else elapsedFullFast.map { it.completionPct ?: 0 }.average().roundToInt()
    }
    val usersAxisMax = remember(elapsedFullFast, usersCount) {
        val maxReg = maxOf(usersCount, elapsedFullFast.maxOfOrNull { it.registeredUsers ?: 0 } ?: 0, 1)
        niceCountAxisMax(maxReg)
    }
    val defaultSelectedFullDayIdx = remember(fullFastPoints, todayIso) {
        val todayIdx = fullFastPoints.indexOfFirst { it.iso == todayIso }
        if (todayIdx >= 0) todayIdx
        else fullFastPoints.indexOfLast { !it.isFuture }.coerceAtLeast(0)
    }
    var selectedFullDayIdx by remember(defaultSelectedFullDayIdx) {
        mutableStateOf(defaultSelectedFullDayIdx)
    }

    // 2) Weekly Progression (Trial if active/present + Weeks 1..5)
    val weeklyProgression = remember(
        validSubmissions,
        taskById,
        isTrialNow,
        currentWeek,
        today,
        safeUsers,
        safeWeekly,
        weeklyTasks,
        safeDaily
    ) {
        val rows = mutableListOf<WeeklyChartPoint>()

        val trialWeeklyPairs = HashSet<String>()
        val trialDailyPairs = HashSet<String>()
        val trialDays = HashSet<String>()
        val trialUsers = HashSet<String>()
        validSubmissions.forEach { s ->
            if (!FastCalendar.isTrialSubmission(s)) return@forEach
            trialUsers.add(s.userId)
            when (inferSubFrequency(s, taskById)) {
                TaskFrequency.WEEKLY -> trialWeeklyPairs.add("${s.userId}::${s.taskId}")
                TaskFrequency.DAILY -> {
                    val iso = extractSubIso(s)
                    trialDays.add(iso)
                    trialDailyPairs.add("$iso::${s.userId}::${s.taskId}")
                }
                else -> Unit
            }
        }
        if (isTrialNow || trialUsers.isNotEmpty()) {
            val daysDenom = trialDays.size.coerceAtLeast(1)
            rows.add(
                WeeklyChartPoint(
                    key = "TRIAL",
                    label = "تجريبي",
                    weeklyPct = min(100, ((trialWeeklyPairs.size.toDouble() / (safeUsers * safeWeekly)) * 100.0).roundToInt()),
                    dailyAvgPct = min(100, ((trialDailyPairs.size.toDouble() / (safeUsers * safeDaily * daysDenom)) * 100.0).roundToInt()),
                    weeklyCompleted = trialWeeklyPairs.size,
                    activeYouth = trialUsers.size
                )
            )
        }

        for (w in 1..FastCalendar.TOTAL_WEEKS) {
            val weekKey = "WEEK_$w"
            val weeklyPairs = HashSet<String>()
            val dailyPairs = HashSet<String>()
            val activeDays = HashSet<String>()
            val weekUsers = HashSet<String>()

            validSubmissions.forEach { s ->
                if (FastCalendar.isTrialSubmission(s)) return@forEach
                when (inferSubFrequency(s, taskById)) {
                    TaskFrequency.WEEKLY -> {
                        val matches = s.periodKey == weekKey ||
                            (parseIsoFastDate(extractSubIso(s))?.let { FastCalendar.weekIndexForDate(it) == w } == true)
                        if (matches) {
                            weeklyPairs.add("${s.userId}::${s.taskId}")
                            weekUsers.add(s.userId)
                        }
                    }
                    TaskFrequency.DAILY -> {
                        val iso = extractSubIso(s)
                        val parsed = parseIsoFastDate(iso)
                        if (parsed != null && FastCalendar.weekIndexForDate(parsed) == w) {
                            activeDays.add(iso)
                            dailyPairs.add("$iso::${s.userId}::${s.taskId}")
                            weekUsers.add(s.userId)
                        }
                    }
                    else -> Unit
                }
            }

            val daysInWeek = if (w == 5) 9 else 7
            val elapsed = if (!isTrialNow && w == currentWeek) {
                (((FastCalendar.currentFastDayIndex(today) - 1) % 7) + 1).coerceIn(1, daysInWeek)
            } else {
                activeDays.size.coerceAtLeast(1)
            }

            val weekWeeklyDenom = weeklyTasks.count { !(w == 1 && isKiahkTasbehaTask(it)) }.coerceAtLeast(1)

            rows.add(
                WeeklyChartPoint(
                    key = weekKey,
                    label = "أ$w",
                    weeklyPct = min(100, ((weeklyPairs.size.toDouble() / (safeUsers * weekWeeklyDenom)) * 100.0).roundToInt()),
                    dailyAvgPct = min(100, ((dailyPairs.size.toDouble() / (safeUsers * safeDaily * elapsed)) * 100.0).roundToInt()),
                    weeklyCompleted = weeklyPairs.size,
                    activeYouth = weekUsers.size
                )
            )
        }
        rows
    }

    // 3) Per-Task Cumulative Adherence (Challenge Start Date -> Today)
    val elapsedFastDays = remember(isTrialNow, today) {
        if (isTrialNow) 1 else FastCalendar.currentFastDayIndex(today).coerceAtLeast(1)
    }
    val elapsedWeeks = remember(isTrialNow, currentWeek) {
        if (isTrialNow) 1 else currentWeek.coerceAtLeast(1)
    }

    val perTaskRows = remember(activeTasks, validSubmissions, isTrialNow, elapsedFastDays, elapsedWeeks, usersCount) {
        activeTasks.map { task ->
            val freq = TaskFrequency.fromKey(task.frequency)
            var completedCount = 0
            validSubmissions.forEach { s ->
                if (s.taskId != task.id) return@forEach
                if (!isTrialNow && !FastCalendar.isOfficialSubmission(s)) return@forEach
                completedCount++
            }
            val isKiahkTask = isKiahkTasbehaTask(task)
            val expectedPeriodsPerUser = when (freq) {
                TaskFrequency.DAILY -> {
                    if (isTrialNow) {
                        1
                    } else {
                        var activeDays = 0
                        for (dayOffset in 0 until elapsedFastDays) {
                            val d = addDaysToDate(FastCalendar.START_DATE, dayOffset)
                            if (!FastCalendar.isTaskLiturgicallySuspended(task, d)) {
                                activeDays++
                            }
                        }
                        activeDays.coerceAtLeast(1)
                    }
                }
                TaskFrequency.WEEKLY -> {
                    // Kiahk Tasbeha begins in Week 2 and runs through Week 5 (4 weeks max)
                    if (isKiahkTask) {
                        if (isTrialNow) 0 else min(4, (elapsedWeeks - 1).coerceAtLeast(0))
                    } else {
                        elapsedWeeks
                    }
                }
                TaskFrequency.ONCE -> 1
            }
            val expectedTotal = usersCount * expectedPeriodsPerUser
            val pct = if (expectedTotal > 0) {
                min(100, ((completedCount.toDouble() / expectedTotal) * 100.0).roundToInt())
            } else {
                0
            }
            PerTaskChartRow(
                id = task.id,
                fullTitle = task.title,
                shortTitle = shortTaskName(task.title),
                frequency = freq,
                isKiahkTask = isKiahkTask,
                pct = pct,
                completedCount = completedCount,
                expectedTotal = expectedTotal,
                expectedPeriodsPerUser = expectedPeriodsPerUser
            )
        }
    }

    val topHabit = remember(perTaskRows) {
        perTaskRows.maxWithOrNull(compareBy<PerTaskChartRow> { it.pct }.thenBy { it.completedCount })
    }

    val filteredPerTaskRows = remember(perTaskRows, taskFilter) {
        when (taskFilter) {
            AnalyticsTaskFilter.ALL -> perTaskRows
            AnalyticsTaskFilter.DAILY -> perTaskRows.filter { it.frequency == TaskFrequency.DAILY }
            AnalyticsTaskFilter.WEEKLY -> perTaskRows.filter { it.frequency == TaskFrequency.WEEKLY }
        }
    }

    // 4) Frequency Donut Slices
    val donutSlices = remember(validSubmissions, taskById, primaryChartColor, goldChartColor, burgundyChartColor) {
        var daily = 0
        var weekly = 0
        var once = 0
        validSubmissions.forEach { s ->
            when (inferSubFrequency(s, taskById)) {
                TaskFrequency.DAILY -> daily++
                TaskFrequency.WEEKLY -> weekly++
                TaskFrequency.ONCE -> once++
            }
        }
        val total = daily + weekly + once
        listOf(
            DonutSlice("يومي", daily, if (total > 0) ((daily * 100.0) / total).roundToInt() else 0, primaryChartColor),
            DonutSlice("أسبوعي", weekly, if (total > 0) ((weekly * 100.0) / total).roundToInt() else 0, goldChartColor),
            DonutSlice("مرة خلال الصوم", once, if (total > 0) ((once * 100.0) / total).roundToInt() else 0, burgundyChartColor)
        )
    }

    val approvedTotal = remember(allSubmissions) {
        allSubmissions.count {
            it.status == SubmissionStatus.APPROVED.key &&
                !com.example.data.ReferralEngine.isSystemOrBonusSubmission(it)
        }
    }
    val pendingTotal = remember(allSubmissions) {
        allSubmissions.count {
            it.status == SubmissionStatus.PENDING.key &&
                !com.example.data.ReferralEngine.isSystemOrBonusSubmission(it)
        }
    }
    val todayPoint = dailyTrend.lastOrNull()
    val currentWeekRow = if (isTrialNow) {
        weeklyProgression.firstOrNull { it.key == "TRIAL" }
    } else {
        weeklyProgression.firstOrNull { it.key == "WEEK_$currentWeek" }
    }
    val distinctActiveYouth = remember(validSubmissions) { validSubmissions.map { it.userId }.distinct().size }
    val activeYouthPct = min(100, ((distinctActiveYouth.toDouble() / safeUsers) * 100.0).roundToInt())

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize()
            .testTag("admin_analytics_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Inclusion Mode Toggle
        item(key = "analytics_header") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MidnightTeal),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BarChart,
                                contentDescription = null,
                                tint = BrightGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "متابعة التطور الروحي للشباب",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = BrightGold
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = today.toShortArabicLabel(),
                                style = MaterialTheme.typography.labelSmall,
                                color = BrightGold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = if (isTrialNow) {
                            "إحصائيات حية للوضع التجريبي • تتحدث تلقائياً مع كل مشاركة واعتماد"
                        } else if (excludeInactiveZeroPoints) {
                            "الأسبوع $currentWeek من صوم الميلاد • المتفاعلون فقط ($usersCount شاب • تم عزل $inactiveZeroCount بصفر نقاط)"
                        } else {
                            "الأسبوع $currentWeek من صوم الميلاد • نسب الالتزام اليومي والأسبوعي ($totalRegisteredCount شاب)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AnalyticsToggleChip(
                            text = "المعتمد + المعلق (${approvedTotal + pendingTotal})",
                            selected = inclusionMode == AnalyticsInclusionMode.ALL_VALID,
                            onClick = { inclusionMode = AnalyticsInclusionMode.ALL_VALID },
                            modifier = Modifier.weight(1f).testTag("analytics_mode_all")
                        )
                        AnalyticsToggleChip(
                            text = "المعتمد فقط ($approvedTotal)",
                            selected = inclusionMode == AnalyticsInclusionMode.APPROVED_ONLY,
                            onClick = { inclusionMode = AnalyticsInclusionMode.APPROVED_ONLY },
                            modifier = Modifier.weight(1f).testTag("analytics_mode_approved")
                        )
                    }

                    // Compact Toggle: Exclude Inactive 0-Point Registered Users
                    Surface(
                        color = if (excludeInactiveZeroPoints) WarmGold.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.09f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (excludeInactiveZeroPoints) BrightGold.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { excludeInactiveZeroPoints = !excludeInactiveZeroPoints }
                            .testTag("analytics_exclude_zero_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = if (excludeInactiveZeroPoints) BrightGold else Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (excludeInactiveZeroPoints) {
                                        "معزول: غير المتفاعلين (0 نقطة) — الحساب على $usersCount متفاعل فقط"
                                    } else {
                                        "عزل غير المتفاعلين (0 نقطة) — $inactiveZeroCount شاب"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (excludeInactiveZeroPoints) BrightGold else Color.White.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = if (excludeInactiveZeroPoints) WarmGold else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (excludeInactiveZeroPoints) "مفعّل ✓" else "تفعيل",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (excludeInactiveZeroPoints) MidnightTealDark else Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4 KPI Cards (2x2)
        item(key = "analytics_kpis") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnalyticsKpiCard(
                        title = "الالتزام اليومي (اليوم)",
                        value = "${todayPoint?.commitmentPct ?: 0}%",
                        subtitle = if (excludeInactiveZeroPoints) {
                            "${todayPoint?.activeYouth ?: 0} من $usersCount متفاعل اليوم"
                        } else {
                            "${todayPoint?.activeYouth ?: 0} من $usersCount شاب اليوم"
                        },
                        accent = primaryChartColor,
                        icon = Icons.Filled.LocalFireDepartment,
                        modifier = Modifier.weight(1f)
                    )
                    val currentWeekApplicableWeekly = if (isTrialNow) {
                        weeklyTasks.size
                    } else {
                        weeklyTasks.count { !(currentWeek == 1 && isKiahkTasbehaTask(it)) }
                    }
                    AnalyticsKpiCard(
                        title = if (isTrialNow) "الالتزام الأسبوعي (تجريبي)" else "الالتزام الأسبوعي (أ$currentWeek)",
                        value = "${currentWeekRow?.weeklyPct ?: 0}%",
                        subtitle = "من $currentWeekApplicableWeekly مهام أسبوعية",
                        accent = burgundyChartColor,
                        icon = Icons.Filled.CalendarMonth,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnalyticsKpiCard(
                        title = "الشباب المتفاعلون",
                        value = "$activeYouthPct%",
                        subtitle = if (excludeInactiveZeroPoints) {
                            "$usersCount متفاعل (عُزل $inactiveZeroCount بصفر)"
                        } else {
                            "$distinctActiveYouth من $usersCount مشترك"
                        },
                        accent = ApprovedEmerald,
                        icon = Icons.Filled.Groups,
                        modifier = Modifier.weight(1f)
                    )
                    AnalyticsKpiCard(
                        title = "إجمالي المشاركات",
                        value = "${validSubmissions.size}",
                        subtitle = "$approvedTotal معتمد • $pendingTotal معلق",
                        accent = goldChartColor,
                        icon = Icons.Filled.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Chart 0: Full-Fast Daily Participation & Completion (30 Nov – 5 Jan, All 37 Days)
        item(key = "analytics_full_fast_chart") {
            val selectedPoint = fullFastPoints.getOrNull(selectedFullDayIdx)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("full_fast_daily_chart_section")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = goldChartColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "تطور المشاركة والإنجاز وعدد المشتركين (30 نوفمبر – 5 يناير)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "جميع أيام الصوم الـ 37 مع خط عدد المشتركين يومياً • مُدرج في الإكسيل",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = WarmGold.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "37 يوم",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = primaryChartColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // 4 Summary Chips (2x2)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "الأيام المنقضية",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${elapsedFullFast.size} / ${FastCalendar.FAST_DAYS_COUNT}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryChartColor
                                    )
                                }
                            }
                            Surface(
                                color = burgundyChartColor.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (excludeInactiveZeroPoints) "المتفاعلون فقط" else "إجمالي المشتركين",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (excludeInactiveZeroPoints) "$usersCount متفاعل" else "$usersCount مشترك",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = burgundyChartColor
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = WarmGold.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "متوسط المشاركة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "$avgFullParticipation%",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = goldChartColor
                                    )
                                }
                            }
                            Surface(
                                color = primaryChartColor.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "متوسط الإنجاز",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "$avgFullCompletion%",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryChartColor
                                    )
                                }
                            }
                        }
                    }

                    // Selected Day Detail Pill
                    if (selectedPoint != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.8.dp, WarmGold.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "اليوم ${selectedPoint.dayNum} • ${selectedPoint.fullArabicLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryChartColor
                                    )
                                    if (!selectedPoint.isFuture) {
                                        val newBadge = if (selectedPoint.newRegistrations > 0) {
                                            " (+${selectedPoint.newRegistrations} جدد)"
                                        } else {
                                            ""
                                        }
                                        Text(
                                            text = "${selectedPoint.registeredUsers ?: 0} مشترك$newBadge",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = burgundyChartColor
                                        )
                                    }
                                }
                                if (selectedPoint.isFuture) {
                                    Text(
                                        text = "يوم قادم في الصوم",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        text = "مشاركة ${selectedPoint.participationPct ?: 0}% (${selectedPoint.activeYouth}) • إنجاز ${selectedPoint.completionPct ?: 0}% (${selectedPoint.completedTasks} مهمة)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Horizontally Scrollable 37-Day Triple-Line Canvas Chart with Dual Y-Axis Labels
                    val dayColWidth = 36.dp
                    val totalChartWidth = dayColWidth * fullFastPoints.size
                    val scrollState = rememberScrollState()
                    val chartHeight = 180.dp

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Start Y-Axis: Percentage (100% -> 0%)
                        Column(
                            modifier = Modifier
                                .height(chartHeight)
                                .padding(top = 6.dp, bottom = 4.dp, end = 4.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End
                        ) {
                            listOf("100%", "75%", "50%", "25%", "0%").forEach { lbl ->
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(scrollState)
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .width(totalChartWidth)
                                    .height(chartHeight)
                            ) {
                                val topPad = 12.dp.toPx()
                                val bottomPad = 10.dp.toPx()
                                val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                                val colW = size.width / fullFastPoints.size.coerceAtLeast(1)

                                listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                                    val y = topPad + chartH * (1f - frac)
                                    drawLine(
                                        color = gridLineColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }

                                // Highlight selected day column
                                val selX = colW * selectedFullDayIdx + colW / 2f
                                drawLine(
                                    color = goldChartColor.copy(alpha = 0.45f),
                                    start = Offset(selX, topPad),
                                    end = Offset(selX, topPad + chartH),
                                    strokeWidth = 2.dp.toPx()
                                )

                                val partPts = fullFastPoints.mapIndexedNotNull { idx, pt ->
                                    val v = pt.participationPct ?: return@mapIndexedNotNull null
                                    Offset(
                                        x = colW * idx + colW / 2f,
                                        y = topPad + chartH * (1f - (v.coerceIn(0, 100) / 100f))
                                    )
                                }
                                val compPts = fullFastPoints.mapIndexedNotNull { idx, pt ->
                                    val v = pt.completionPct ?: return@mapIndexedNotNull null
                                    Offset(
                                        x = colW * idx + colW / 2f,
                                        y = topPad + chartH * (1f - (v.coerceIn(0, 100) / 100f))
                                    )
                                }
                                val regPts = fullFastPoints.mapIndexedNotNull { idx, pt ->
                                    val v = pt.registeredUsers ?: return@mapIndexedNotNull null
                                    val frac = (v.toFloat() / usersAxisMax.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    Offset(
                                        x = colW * idx + colW / 2f,
                                        y = topPad + chartH * (1f - frac)
                                    )
                                }

                                if (compPts.size >= 2) {
                                    val compArea = Path().apply {
                                        moveTo(compPts.first().x, topPad + chartH)
                                        compPts.forEach { lineTo(it.x, it.y) }
                                        lineTo(compPts.last().x, topPad + chartH)
                                        close()
                                    }
                                    drawPath(
                                        path = compArea,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                primaryChartColor.copy(alpha = 0.28f),
                                                primaryChartColor.copy(alpha = 0.02f)
                                            ),
                                            startY = topPad,
                                            endY = topPad + chartH
                                        )
                                    )
                                    val compLine = Path().apply {
                                        compPts.forEachIndexed { idx, p ->
                                            if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                                        }
                                    }
                                    drawPath(
                                        path = compLine,
                                        color = primaryChartColor,
                                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }

                                if (partPts.size >= 2) {
                                    val partLine = Path().apply {
                                        partPts.forEachIndexed { idx, p ->
                                            if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                                        }
                                    }
                                    drawPath(
                                        path = partLine,
                                        color = goldChartColor,
                                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }

                                if (regPts.size >= 2) {
                                    val regLine = Path().apply {
                                        regPts.forEachIndexed { idx, p ->
                                            if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                                        }
                                    }
                                    drawPath(
                                        path = regLine,
                                        color = burgundyChartColor,
                                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }

                                partPts.forEach { p ->
                                    drawCircle(color = goldChartColor, radius = 3.5.dp.toPx(), center = p)
                                }
                                compPts.forEach { p ->
                                    drawCircle(color = primaryChartColor, radius = 3.5.dp.toPx(), center = p)
                                }
                                regPts.forEach { p ->
                                    drawCircle(color = Color.White, radius = 4.6.dp.toPx(), center = p)
                                    drawCircle(color = burgundyChartColor, radius = 3.4.dp.toPx(), center = p)
                                }
                            }

                            // Tappable X-axis dates (30/11 .. 5/1)
                            Row(modifier = Modifier.width(totalChartWidth)) {
                                fullFastPoints.forEachIndexed { idx, pt ->
                                    val isSel = idx == selectedFullDayIdx
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(dayColWidth)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (isSel) WarmGold.copy(alpha = 0.22f)
                                                else Color.Transparent
                                            )
                                            .clickable { selectedFullDayIdx = idx }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (pt.isFuture) "-" else "${pt.registeredUsers ?: 0}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (pt.isFuture) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f) else burgundyChartColor,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = if (pt.isFuture) "-" else "${pt.completionPct ?: 0}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (pt.isFuture) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f) else primaryChartColor,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = pt.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSel) primaryChartColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // End Y-Axis: Registered Subscribers Count (usersAxisMax -> 0)
                        Column(
                            modifier = Modifier
                                .height(chartHeight)
                                .padding(top = 6.dp, bottom = 4.dp, start = 4.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.Start
                        ) {
                            listOf(
                                usersAxisMax,
                                (usersAxisMax * 3) / 4,
                                usersAxisMax / 2,
                                usersAxisMax / 4,
                                0
                            ).forEach { countTick ->
                                Text(
                                    text = "$countTick",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = burgundyChartColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Text(
                        text = "اسحب أفقياً واضغط على أي يوم لعرض نسبته وعدد المشتركين من 30 نوفمبر حتى 5 يناير",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendDot(color = goldChartColor, label = "نسبة المشاركة %")
                            Spacer(modifier = Modifier.width(12.dp))
                            LegendDot(color = primaryChartColor, label = "نسبة الإنجاز %")
                        }
                        LegendDot(color = burgundyChartColor, label = "عدد المشتركين يومياً (المحور الجانبي)")
                    }
                }
            }
        }

        // Chart 1: Daily 7-Day Area/Line Chart
        item(key = "analytics_daily_chart") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.TrendingUp,
                                contentDescription = null,
                                tint = goldChartColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "تطور الالتزام اليومي (آخر 7 أيام)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "يومي %",
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryChartColor,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Canvas Area + Line Chart
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                    ) {
                        val leftPad = 14.dp.toPx()
                        val rightPad = 14.dp.toPx()
                        val topPad = 12.dp.toPx()
                        val bottomPad = 10.dp.toPx()
                        val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                        // Horizontal guide lines (0%, 25%, 50%, 75%, 100%)
                        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                            val y = topPad + chartH * (1f - frac)
                            drawLine(
                                color = gridLineColor,
                                start = Offset(leftPad, y),
                                end = Offset(leftPad + chartW, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        if (dailyTrend.isNotEmpty()) {
                            val stepX = if (dailyTrend.size > 1) chartW / (dailyTrend.size - 1) else 0f

                            // 1) Task Commitment Area + Line
                            val commitPoints = dailyTrend.mapIndexed { idx, pt ->
                                val x = leftPad + idx * stepX
                                val y = topPad + chartH * (1f - (pt.commitmentPct.coerceIn(0, 100) / 100f))
                                Offset(x, y)
                            }
                            val areaPath = Path().apply {
                                moveTo(commitPoints.first().x, topPad + chartH)
                                commitPoints.forEach { lineTo(it.x, it.y) }
                                lineTo(commitPoints.last().x, topPad + chartH)
                                close()
                            }
                            drawPath(
                                path = areaPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        primaryChartColor.copy(alpha = 0.34f),
                                        primaryChartColor.copy(alpha = 0.03f)
                                    ),
                                    startY = topPad,
                                    endY = topPad + chartH
                                )
                            )
                            val linePath = Path().apply {
                                commitPoints.forEachIndexed { idx, pt ->
                                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                                }
                            }
                            drawPath(
                                path = linePath,
                                color = primaryChartColor,
                                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                            )

                            // 2) Active Youth Participation Line
                            val youthPoints = dailyTrend.mapIndexed { idx, pt ->
                                val x = leftPad + idx * stepX
                                val y = topPad + chartH * (1f - (pt.userParticipationPct.coerceIn(0, 100) / 100f))
                                Offset(x, y)
                            }
                            val youthPath = Path().apply {
                                youthPoints.forEachIndexed { idx, pt ->
                                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                                }
                            }
                            drawPath(
                                path = youthPath,
                                color = goldChartColor,
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            )

                            commitPoints.forEach { pt ->
                                drawCircle(color = primaryChartColor, radius = 4.dp.toPx(), center = pt)
                            }
                            youthPoints.forEach { pt ->
                                drawCircle(color = goldChartColor, radius = 3.dp.toPx(), center = pt)
                            }
                        }
                    }

                    // X-axis date + % labels row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        dailyTrend.forEach { pt ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${pt.commitmentPct}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryChartColor
                                )
                                Text(
                                    text = pt.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(color = primaryChartColor, label = "إنجاز المهام اليومية")
                        Spacer(modifier = Modifier.width(14.dp))
                        LegendDot(color = goldChartColor, label = "مشاركة الشباب يومياً")
                    }
                }
            }
        }

        // Chart 2: Weekly Grouped Bar Chart across Weeks 1..5
        item(key = "analytics_weekly_chart") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "مقارنة الالتزام عبر أسابيع الصوم",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "المهام الأسبوعية مقابل متوسط الالتزام اليومي لكل أسبوع",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(165.dp)
                    ) {
                        val topPad = 10.dp.toPx()
                        val bottomPad = 6.dp.toPx()
                        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                            val y = topPad + chartH * (1f - frac)
                            drawLine(
                                color = gridLineColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        if (weeklyProgression.isNotEmpty()) {
                            val groupWidth = size.width / weeklyProgression.size
                            val barWidth = (groupWidth * 0.26f).coerceIn(8.dp.toPx(), 18.dp.toPx())
                            val gap = 4.dp.toPx()
                            val corner = CornerRadius(5.dp.toPx(), 5.dp.toPx())

                            weeklyProgression.forEachIndexed { idx, row ->
                                val centerX = groupWidth * idx + groupWidth / 2f
                                val weeklyH = (chartH * (row.weeklyPct.coerceIn(0, 100) / 100f)).coerceAtLeast(3.dp.toPx())
                                val dailyH = (chartH * (row.dailyAvgPct.coerceIn(0, 100) / 100f)).coerceAtLeast(3.dp.toPx())

                                drawRoundRect(
                                    color = primaryChartColor,
                                    topLeft = Offset(centerX - barWidth - gap / 2f, topPad + chartH - weeklyH),
                                    size = Size(barWidth, weeklyH),
                                    cornerRadius = corner
                                )
                                drawRoundRect(
                                    color = goldChartColor,
                                    topLeft = Offset(centerX + gap / 2f, topPad + chartH - dailyH),
                                    size = Size(barWidth, dailyH),
                                    cornerRadius = corner
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        weeklyProgression.forEach { row ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = row.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${row.weeklyPct}% / ${row.dailyAvgPct}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(color = primaryChartColor, label = "المهام الأسبوعية")
                        Spacer(modifier = Modifier.width(14.dp))
                        LegendDot(color = goldChartColor, label = "متوسط اليومي")
                    }
                }
            }
        }

        // Chart 3: Per-Task Horizontal Adherence Bars
        item(key = "analytics_per_task_chart") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                tint = ApprovedEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "نسبة الالتزام بكل مهمة روحية",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (isTrialNow) {
                                "الوضع التجريبي • الإنجاز التراكمي مقارنة بالمستهدف لكل مهمة"
                            } else {
                                "تراكمي منذ بداية الصوم (30 نوفمبر حتى اليوم: $elapsedFastDays يوم • $elapsedWeeks أسبوع)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AnalyticsTaskFilter.entries.forEach { filter ->
                            val selected = taskFilter == filter
                            Surface(
                                color = if (selected) MidnightTeal else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { taskFilter = filter }
                            ) {
                                Text(
                                    text = filter.labelAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    filteredPerTaskRows.forEach { row ->
                        val barColor = when (row.frequency) {
                            TaskFrequency.DAILY -> primaryChartColor
                            TaskFrequency.WEEKLY -> goldChartColor
                            TaskFrequency.ONCE -> burgundyChartColor
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val freqLabel = if (row.isKiahkTask) {
                                    "أسبوعي • أ2–أ5 (4 أسابيع)"
                                } else {
                                    row.frequency.labelAr
                                }
                                Text(
                                    text = "${row.shortTitle} ($freqLabel)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${row.pct}% (${row.completedCount} / ${row.expectedTotal})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = barColor
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction = (row.pct / 100f).coerceIn(0f, 1f))
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(barColor)
                                )
                            }
                        }
                    }

                    if (topHabit != null && topHabit.completedCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "أكثر مهمة إنجازاً منذ البداية: ${topHabit.fullTitle} بنسبة ${topHabit.pct}% (${topHabit.completedCount} من ${topHabit.expectedTotal}).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Chart 4: Category Share Donut Chart
        item(key = "analytics_donut_chart") {
            val totalCount = donutSlices.sumOf { it.count }
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "توزيع الممارسات الروحية حسب التكرار",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    if (totalCount == 0) {
                        Text(
                            text = "لم تُسجل مشاركات بعد — ستظهر نسب التوزيع تلقائياً بمجرد بدء الشباب في إرسال مهامهم.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(126.dp)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeWidth = 20.dp.toPx()
                                    val inset = strokeWidth / 2f
                                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                                    var startAngle = -90f
                                    donutSlices.filter { it.count > 0 }.forEach { slice ->
                                        val sweep = (slice.count.toFloat() / totalCount.toFloat()) * 360f
                                        drawArc(
                                            color = slice.color,
                                            startAngle = startAngle,
                                            sweepAngle = (sweep - 2f).coerceAtLeast(2f),
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = arcSize,
                                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                        )
                                        startAngle += sweep
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$totalCount",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "مشاركة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                donutSlices.forEach { slice ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LegendDot(color = slice.color, label = slice.label)
                                        Text(
                                            text = "${slice.pct}% (${slice.count})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 5: Deleted Participants & Retention Coordinator KPIs
        item(key = "analytics_deleted_kpis") {
            val activeRegistered = allUsers.size
            val totalDeleted = deletedUsers.size
            val totalHistorical = activeRegistered + totalDeleted
            val retentionPct = if (totalHistorical > 0) {
                ((activeRegistered * 100.0) / totalHistorical).roundToInt().coerceIn(0, 100)
            } else {
                100
            }
            val attritionPct = if (totalHistorical > 0) (100 - retentionPct).coerceAtLeast(0) else 0

            val delMetrics = remember(deletedUsers, activeRegistered) {
                var autoCount = 0
                var manualCount = 0
                var neverStarted = 0
                var startedThenStopped = 0
                var highEffort = 0
                var stayedDaysSum = 0L
                var stayedDaysValid = 0
                var inactiveDaysSum = 0
                var totalLostPoints = 0
                var totalLostTasks = 0
                var topDeleted: OfficialReadingPlan.DeletedUserRecord? = null
                val dateFmt = SimpleDateFormat("dd/MM/yyyy", Locale.US)
                val delDateCounts = LinkedHashMap<String, Int>()

                deletedUsers.forEach { rec ->
                    if (rec.reason == OfficialReadingPlan.DeletionReason.AUTO_INACTIVITY) {
                        autoCount += 1
                    } else {
                        manualCount += 1
                    }
                    val pts = rec.totalApprovedPoints.coerceAtLeast(0)
                    val tasks = rec.approvedTasksCount.coerceAtLeast(0)
                    if (tasks == 0 && pts == 0) {
                        neverStarted += 1
                    } else {
                        startedThenStopped += 1
                        if (pts >= 500 || tasks >= 5) highEffort += 1
                    }
                    if (rec.createdAt > 0L && rec.deletedAt >= rec.createdAt) {
                        stayedDaysSum += ((rec.deletedAt - rec.createdAt) / 86_400_000.0).roundToInt().coerceAtLeast(0)
                        stayedDaysValid += 1
                    }
                    inactiveDaysSum += rec.inactiveDays.coerceAtLeast(0)
                    totalLostPoints += pts
                    totalLostTasks += tasks

                    val curTop = topDeleted
                    if (curTop == null ||
                        pts > curTop.totalApprovedPoints ||
                        (pts == curTop.totalApprovedPoints && tasks > curTop.approvedTasksCount)
                    ) {
                        topDeleted = rec
                    }
                    if (rec.deletedAt > 0L) {
                        val key = runCatching { dateFmt.format(Date(rec.deletedAt)) }.getOrDefault("-")
                        if (key != "-") {
                            delDateCounts[key] = (delDateCounts[key] ?: 0) + 1
                        }
                    }
                }

                var peakDate = "-"
                var peakCount = 0
                delDateCounts.forEach { (k, v) ->
                    if (v > peakCount) {
                        peakCount = v
                        peakDate = k
                    }
                }
                val safeDel = totalDeleted.coerceAtLeast(1)
                val neverPct = if (totalDeleted > 0) ((neverStarted * 100.0) / safeDel).roundToInt() else 0
                val startedPct = if (totalDeleted > 0) (100 - neverPct).coerceAtLeast(0) else 0
                val avgStayed = if (stayedDaysValid > 0) (stayedDaysSum.toDouble() / stayedDaysValid).roundToInt() else 0
                val avgInactive = if (totalDeleted > 0) (inactiveDaysSum.toDouble() / safeDel).roundToInt() else 0
                val avgLostPts = if (totalDeleted > 0) (totalLostPoints.toDouble() / safeDel).roundToInt() else 0

                val recommendation = when {
                    totalDeleted == 0 ->
                        "ممتاز! نسبة الاحتفاظ 100% ولا يوجد مشتركين محذوفين حتى الآن — استمر في التشجيع اليومي."
                    highEffort > 0 ->
                        "أولوية قصوى للافتقاد: يوجد $highEffort مشتركاً حققوا مجهوداً عالياً (≥500 نقطة أو ≥5 مهام) ثم توقفوا — يمكنك التواصل معهم واسترجاع سجلهم بنفس نقاطهم من «سجل المحذوفين»."
                    neverPct >= 60 ->
                        "نسبة كبيرة من المحذوفين ($neverPct%) لم يبدأوا أي مهمة — يُنصح بإرسال رسالة ترحيب سريعة وتشجيع على أول مهمة خلال أول 24 ساعة من التسجيل."
                    startedThenStopped > 0 ->
                        "يوجد $startedThenStopped مشتركاً بدأوا التحدي ثم توقفوا — المتابعة الشخصية في اليوم 3 و 4 قبل الحذف التلقائي ترفع الاستمرار بشكل كبير."
                    else ->
                        "نسبة الاستمرار الحالية $retentionPct% — المتابعة الدورية لغير المتفاعلين تحافظ على قوة التحدي."
                }

                DeletedAnalyticsSnapshot(
                    autoCount = autoCount,
                    manualCount = manualCount,
                    neverStartedCount = neverStarted,
                    neverStartedPct = neverPct,
                    startedThenStoppedCount = startedThenStopped,
                    startedThenStoppedPct = startedPct,
                    highEffortCount = highEffort,
                    avgDaysStayed = avgStayed,
                    avgInactiveDays = avgInactive,
                    totalLostPoints = totalLostPoints,
                    avgLostPoints = avgLostPts,
                    totalLostTasks = totalLostTasks,
                    topDeleted = topDeleted,
                    peakDate = peakDate,
                    peakCount = peakCount,
                    recommendation = recommendation
                )
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, RejectedRed.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_analytics_deleted_kpis")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonRemove,
                                    contentDescription = null,
                                    tint = burgundyChartColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "مؤشرات المحذوفين والاحتفاظ بالتحدي",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) BrightGold else MidnightTeal
                                )
                            }
                            Text(
                                text = "تقييم شامل للمستمرين مقابل المحذوفين لمساعدة مسؤول التحدي في المتابعة والافتقاد",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                color = ApprovedEmeraldBg,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "الاحتفاظ $retentionPct%",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ApprovedEmerald,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Surface(
                                color = RejectedRedBg,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "$totalDeleted محذوف",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RejectedRed,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // Retention vs Attrition Stacked Bar
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "مستمرون: $activeRegistered ($retentionPct%)",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ApprovedEmerald
                                )
                                Text(
                                    text = "الإجمالي: $totalHistorical",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "محذوفون: $totalDeleted ($attritionPct%)",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RejectedRed
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            ) {
                                if (retentionPct > 0) {
                                    Box(
                                        modifier = Modifier
                                            .weight(retentionPct.toFloat())
                                            .fillMaxSize()
                                            .background(ApprovedEmerald)
                                    )
                                }
                                if (attritionPct > 0) {
                                    Box(
                                        modifier = Modifier
                                            .weight(attritionPct.toFloat())
                                            .fillMaxSize()
                                            .background(burgundyChartColor)
                                    )
                                }
                            }
                        }
                    }

                    // 2x2 Key Coordinator KPI Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnalyticsKpiCard(
                            title = "نسبة الاحتفاظ",
                            value = "$retentionPct%",
                            subtitle = "$activeRegistered من $totalHistorical مشترك",
                            accent = ApprovedEmerald,
                            icon = Icons.Filled.VerifiedUser,
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsKpiCard(
                            title = "نسبة التسرب",
                            value = "$attritionPct%",
                            subtitle = "تلقائي: ${delMetrics.autoCount} • يدوي: ${delMetrics.manualCount}",
                            accent = RejectedRed,
                            icon = Icons.Filled.PersonRemove,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnalyticsKpiCard(
                            title = "بدأوا ثم توقفوا",
                            value = "${delMetrics.startedThenStoppedCount} (${delMetrics.startedThenStoppedPct}%)",
                            subtitle = "مجهود عالٍ: ${delMetrics.highEffortCount} (أولوية استرجاع)",
                            accent = PendingAmber,
                            icon = Icons.Filled.Warning,
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsKpiCard(
                            title = "لم يبدأوا مهمة",
                            value = "${delMetrics.neverStartedCount} (${delMetrics.neverStartedPct}%)",
                            subtitle = "متوسط البقاء: ${delMetrics.avgDaysStayed} يوم",
                            accent = primaryChartColor,
                            icon = Icons.Filled.Groups,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (totalDeleted > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "النقاط والمهام المفقودة: ${delMetrics.totalLostPoints} نقطة (متوسط ${delMetrics.avgLostPoints}) • ${delMetrics.totalLostTasks} مهمة معتمدة",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "متوسط الخمول: ${delMetrics.avgInactiveDays} يوم • أكثر يوم حذفاً: ${
                                        if (delMetrics.peakCount > 0) "${delMetrics.peakDate} (${delMetrics.peakCount})" else "-"
                                    }",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                delMetrics.topDeleted?.let { top ->
                                    Text(
                                        text = "أعلى محذوف نقاطاً (للافتقاد): ${top.fullName} (${top.totalApprovedPoints} نقطة • ${top.approvedTasksCount} مهمة)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = burgundyChartColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Actionable Coordinator Recommendation
                    Surface(
                        color = WarmGold.copy(alpha = if (isDark) 0.16f else 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, WarmGold.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "توصية لمسؤول التحدي: ${delMetrics.recommendation}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) BrightGold else MidnightTeal,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class DeletedAnalyticsSnapshot(
    val autoCount: Int,
    val manualCount: Int,
    val neverStartedCount: Int,
    val neverStartedPct: Int,
    val startedThenStoppedCount: Int,
    val startedThenStoppedPct: Int,
    val highEffortCount: Int,
    val avgDaysStayed: Int,
    val avgInactiveDays: Int,
    val totalLostPoints: Int,
    val avgLostPoints: Int,
    val totalLostTasks: Int,
    val topDeleted: OfficialReadingPlan.DeletedUserRecord?,
    val peakDate: String,
    val peakCount: Int,
    val recommendation: String
)

@Composable
private fun AnalyticsToggleChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) WarmGold else Color.Transparent,
        shape = RoundedCornerShape(9.dp),
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) MidnightTealDark else Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AnalyticsKpiCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
