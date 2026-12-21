package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AutoContentBank
import com.example.data.ChallengeTask
import com.example.data.FastCalendar
import com.example.data.FastDate
import com.example.data.InactivityEngine
import com.example.data.InactivityStage
import com.example.data.JesusPrayerItem
import com.example.data.OfficialBibleDayPlan
import com.example.data.OfficialReadingPlan
import com.example.data.SpiritualGuides
import com.example.data.SubmissionStatus
import com.example.data.TaskFrequency
import com.example.data.TaskSubmission
import com.example.data.WeeklySyllabusItem
import com.example.data.WeeklySyllabusSchedule
import com.example.ui.components.AutoWeeklyQuizDialog
import com.example.ui.components.DailyVerseBanner
import com.example.ui.components.InAppBibleChapterReaderDialog
import com.example.ui.components.InAppBookPdfReaderDialog
import com.example.ui.components.JesusPrayerDailyPanel
import com.example.ui.components.MetaniasWeeklyPanel
import com.example.ui.components.StatusBadge
import com.example.ui.components.TaskSubmissionBottomSheet
import com.example.ui.components.formatTimeArabic
import com.example.ui.components.formatTimestampArabic
import com.example.ui.components.getStoredJesusPrayerCount
import com.example.ui.components.sharePlainText
import com.example.ui.components.taskIconForKey
import com.example.ui.state.AppUiState
import com.example.ui.theme.ApprovedEmerald
import com.example.ui.theme.ApprovedEmeraldBg
import com.example.ui.theme.BrightGold
import com.example.ui.theme.MidnightTeal
import com.example.ui.theme.MidnightTealDark
import com.example.ui.theme.NativityBurgundy
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberBg
import com.example.ui.theme.RejectedRed
import com.example.ui.theme.RejectedRedBg
import com.example.ui.theme.WarmGold

private data class TaskGroupSection(
    val frequency: TaskFrequency,
    val titleAr: String,
    val subtitleAr: String,
    val tasks: List<ChallengeTask>
)

private data class ActiveAutoQuizDialogState(
    val weekNumber: Int,
    val taskId: String
)

@Composable
fun DailyTasksScreen(
    uiState: AppUiState,
    onSubmitTask: (ChallengeTask, String) -> Unit,
    onSubmitAutoQuiz: (
        weekNumber: Int,
        correctCount: Int,
        totalItems: Int,
        earnedPoints: Int,
        attemptNumber: Int,
        timedOut: Boolean,
        preferredTaskId: String,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onRequestQuizRetry: (
        weekNumber: Int,
        reason: String,
        preferredTaskId: String,
        onDone: (Boolean) -> Unit
    ) -> Unit = { _, _, _, onDone -> onDone(false) },
    onOpenReadingPlan: () -> Unit = {},
    onOpenMyRank: () -> Unit,
    onOpenReminders: () -> Unit,
    onLogout: () -> Unit,
    onDismissAdminReminder: (String) -> Unit = {},
    onFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val user = uiState.activeUser ?: return
    val rankEntry = uiState.activeUserRankEntry
    val today = remember { FastDate.today() }
    val currentDay = remember(today) { FastCalendar.currentFastDayIndex(today) }
    val isBeforeStart = remember(today) { FastCalendar.isBeforeStart(today) }
    val isAfterEnd = remember(today) { FastCalendar.isAfterEnd(today) }
    val isWithinWindow = !isBeforeStart && !isAfterEnd
    val daysToStart = remember(today) { FastCalendar.daysUntilStart(today) }
    val daysToEnd = remember(today) { FastCalendar.daysRemainingToFeast(today) }
    val fastProgress = (currentDay.toFloat() / FastCalendar.FAST_DAYS_COUNT.toFloat()).coerceIn(0f, 1f)

    var expandedTaskId by remember { mutableStateOf<String?>(null) }
    var selectedTaskForSheet by remember { mutableStateOf<ChallengeTask?>(null) }
    var sheetInitialNote by remember { mutableStateOf("") }
    var activeAutoQuiz by remember { mutableStateOf<ActiveAutoQuizDialogState?>(null) }
    var showBookReader by remember { mutableStateOf(false) }
    var showBibleReader by remember { mutableStateOf(false) }
    var highlightMissing by remember { mutableStateOf(false) }

    val activeWeek = remember(today) { WeeklySyllabusSchedule.getActiveWeek(today).activeWeek }
    val todayOfficialBible = remember(today) { WeeklySyllabusSchedule.getTodayOfficialBiblePlan(today) }
    val todayDevotion = remember(today) { AutoContentBank.getTodayAutoDevotion(context, today) }
    val dailyJesusPrayers = remember(today) { SpiritualGuides.getDailyJesusPrayers(today, 10) }
    val todayKey = remember(today) { FastCalendar.periodKeyForTask(TaskFrequency.DAILY, today) }
    val enabledQuizWeeks = remember(uiState.appConfig.weeklyQuizQuestion) {
        OfficialReadingPlan.getEnabledQuizWeeks(uiState.appConfig)
    }

    val activeTasks = remember(uiState.allTasks, today) {
        uiState.allTasks
            .filter { FastCalendar.isTaskVisibleOnDate(it, today) }
            .sortedBy { it.sortOrder }
    }

    val bibleTask = remember(activeTasks) { activeTasks.firstOrNull { it.id == "task_bible_reading" } }
    val incarnationTask = remember(activeTasks) { activeTasks.firstOrNull { it.id == "task_incarnation_book" } }

    fun submissionForTask(task: ChallengeTask?): TaskSubmission? {
        if (task == null) return null
        val pk = FastCalendar.periodKeyForTask(TaskFrequency.fromKey(task.frequency), today)
        return uiState.userSubmissions.firstOrNull { it.taskId == task.id && it.periodKey == pk }
    }

    val bibleSubToday = submissionForTask(bibleTask)
    val isBibleLocked = isAfterEnd ||
        bibleSubToday?.status == SubmissionStatus.PENDING.key ||
        bibleSubToday?.status == SubmissionStatus.APPROVED.key

    val incarnationSubThisWeek = submissionForTask(incarnationTask)
    val isIncarnationLocked = isAfterEnd ||
        incarnationSubThisWeek?.status == SubmissionStatus.PENDING.key ||
        incarnationSubThisWeek?.status == SubmissionStatus.APPROVED.key

    fun defaultNoteForTask(task: ChallengeTask): String = when {
        task.id == "task_bible_reading" -> "تمت قراءة ${todayOfficialBible.fullLabelAr}"
        FastCalendar.isMetanoiasOnlyTask(task) -> {
            val target = SpiritualGuides.getMetaniasWeeklyTarget(activeWeek.weekNumber)
            "تمت المطانيات (${SpiritualGuides.formatMetaniasCountAr(target)} على الأقل — ${activeWeek.titleAr})"
        }
        FastCalendar.isAbstinenceFastingTask(task) -> {
            val fastingTime = SpiritualGuides.formatFastingEndTimeAr(activeWeek.weekNumber)
            if (FastCalendar.isFastingMetanoiasSplitActive(today)) {
                "تم الصوم الانقطاعي حتى $fastingTime على الأقل — ${activeWeek.titleAr}"
            } else {
                val target = SpiritualGuides.getMetaniasWeeklyTarget(activeWeek.weekNumber)
                "تم الصوم الانقطاعي حتى $fastingTime والميطانيات (${SpiritualGuides.formatMetaniasCountAr(target)} على الأقل — ${activeWeek.titleAr})"
            }
        }
        task.id == "task_jesus_prayer" || task.title.contains("صلاة يسوع") -> {
            val target = SpiritualGuides.getJesusPrayerWeeklyTarget(activeWeek.weekNumber)
            val counted = getStoredJesusPrayerCount(context, user.id, todayKey)
            if (counted > 0) {
                "تمت صلاة يسوع ($counted مرة بالعداد اليوم — هدف ${activeWeek.titleAr}: $target)"
            } else {
                "تمت صلاة يسوع ($target مرة على الأقل — ${activeWeek.titleAr})"
            }
        }
        task.id == "task_incarnation_book" -> "تمت قراءة ورد ${activeWeek.titleAr} من كتاب «في تجسد الكلمة»"
        task.id == "task_weekly_exam_incarnation" || task.id == "task_weekly_quiz" ->
            "${activeWeek.titleAr} (${activeWeek.examDateAr}) — إنجيل + كتاب في تجسد الكلمة"
        else -> ""
    }

    fun openTaskSheet(task: ChallengeTask, customNote: String? = null) {
        sheetInitialNote = customNote ?: defaultNoteForTask(task)
        selectedTaskForSheet = task
    }

    selectedTaskForSheet?.let { task ->
        TaskSubmissionBottomSheet(
            task = task,
            initialNote = sheetInitialNote,
            onDismiss = {
                selectedTaskForSheet = null
                sheetInitialNote = ""
            },
            onConfirmSubmit = { note ->
                onSubmitTask(task, note)
                selectedTaskForSheet = null
                sheetInitialNote = ""
            }
        )
    }

    activeAutoQuiz?.let { dialogState ->
        val quiz = remember(dialogState.weekNumber) {
            AutoContentBank.getAutoWeeklyQuiz(context, dialogState.weekNumber)
        }
        val userQuizState = AutoContentBank.getUserAutoQuizState(
            context = context,
            submissions = uiState.userSubmissions,
            userId = user.id,
            weekNumber = dialogState.weekNumber,
            today = today
        )
        AutoWeeklyQuizDialog(
            quiz = quiz,
            userId = user.id,
            quizState = userQuizState,
            onSubmitResult = { weekNum, correct, total, points, attemptNum, timedOut, onDone ->
                onSubmitAutoQuiz(weekNum, correct, total, points, attemptNum, timedOut, dialogState.taskId, onDone)
            },
            onRequestRetry = { weekNum, reason, onDone ->
                onRequestQuizRetry(weekNum, reason, dialogState.taskId, onDone)
            },
            onDismiss = { activeAutoQuiz = null }
        )
    }

    if (showBookReader) {
        val incStatus = incarnationSubThisWeek?.let { SubmissionStatus.fromKey(it.status) }
        InAppBookPdfReaderDialog(
            initialWeekNumber = activeWeek.weekNumber,
            activeWeekNumber = activeWeek.weekNumber,
            points = incarnationTask?.points ?: 200,
            isLocked = isIncarnationLocked,
            statusLabel = when (incStatus) {
                SubmissionStatus.APPROVED, SubmissionStatus.PENDING ->
                    FastCalendar.lockedTaskBannerAr(TaskFrequency.WEEKLY, incStatus, today)
                else -> null
            },
            onDismiss = { showBookReader = false },
            onLogWeekReading = incarnationTask?.let { task ->
                { week ->
                    showBookReader = false
                    if (incStatus == SubmissionStatus.APPROVED || incStatus == SubmissionStatus.PENDING) {
                        onFeedback(FastCalendar.lockedTaskNoticeAr(TaskFrequency.WEEKLY, incStatus, today))
                    } else {
                        openTaskSheet(task, "تمت قراءة ورد ${week.titleAr} من كتاب «في تجسد الكلمة»")
                    }
                }
            }
        )
    }

    if (showBibleReader) {
        val bStatus = bibleSubToday?.let { SubmissionStatus.fromKey(it.status) }
        InAppBibleChapterReaderDialog(
            initialDayNumber = todayOfficialBible.dayNumber,
            todayDayNumber = todayOfficialBible.dayNumber,
            points = bibleTask?.points ?: 100,
            isLocked = isBibleLocked,
            statusLabel = when (bStatus) {
                SubmissionStatus.APPROVED, SubmissionStatus.PENDING ->
                    FastCalendar.lockedTaskBannerAr(TaskFrequency.DAILY, bStatus, today)
                else -> null
            },
            onDismiss = { showBibleReader = false },
            onLogBibleReading = bibleTask?.let { task ->
                { dayPlan ->
                    showBibleReader = false
                    if (bStatus == SubmissionStatus.APPROVED || bStatus == SubmissionStatus.PENDING) {
                        onFeedback(FastCalendar.lockedTaskNoticeAr(TaskFrequency.DAILY, bStatus, today))
                    } else {
                        openTaskSheet(task, "تمت قراءة ${dayPlan.fullLabelAr}")
                    }
                }
            }
        )
    }

    val eligibleTasks = remember(activeTasks, today) {
        activeTasks.filter { !FastCalendar.isTaskLiturgicallySuspended(it, today) }
    }

    val missingTaskIds = remember(eligibleTasks, uiState.userSubmissions, today, enabledQuizWeeks, user.id) {
        eligibleTasks.filter { task ->
            val solvedAnyEnabledQuiz = (task.id == "task_weekly_exam_incarnation" || task.id == "task_weekly_quiz") &&
                enabledQuizWeeks.any { w ->
                    AutoContentBank.findUserAutoQuizSubmission(uiState.userSubmissions, user.id, w, today) != null
                }
            if (solvedAnyEnabledQuiz) {
                false
            } else {
                val periodKey = FastCalendar.periodKeyForTask(TaskFrequency.fromKey(task.frequency), today)
                val sub = uiState.userSubmissions.firstOrNull { it.taskId == task.id && it.periodKey == periodKey }
                !(sub != null && (sub.status == SubmissionStatus.APPROVED.key || sub.status == SubmissionStatus.PENDING.key))
            }
        }.map { it.id }.toSet()
    }
    val completedNowCount = eligibleTasks.size - missingTaskIds.size
    val missingDailyCount = remember(eligibleTasks, missingTaskIds) {
        eligibleTasks.count { TaskFrequency.fromKey(it.frequency) == TaskFrequency.DAILY && it.id in missingTaskIds }
    }
    val missingWeeklyCount = remember(eligibleTasks, missingTaskIds) {
        eligibleTasks.count { TaskFrequency.fromKey(it.frequency) == TaskFrequency.WEEKLY && it.id in missingTaskIds }
    }
    val missingOnceCount = remember(eligibleTasks, missingTaskIds) {
        eligibleTasks.count { TaskFrequency.fromKey(it.frequency) == TaskFrequency.ONCE && it.id in missingTaskIds }
    }
    val completionRatio by animateFloatAsState(
        targetValue = if (eligibleTasks.isEmpty()) 0f else completedNowCount.toFloat() / eligibleTasks.size.toFloat(),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 220f),
        label = "today_completion_ring"
    )
    val animatedApproved by animateIntAsState(
        targetValue = rankEntry?.totalApprovedPoints ?: 0,
        animationSpec = tween(500),
        label = "approved_pts"
    )
    val animatedPending by animateIntAsState(
        targetValue = rankEntry?.pendingPoints ?: 0,
        animationSpec = tween(500),
        label = "pending_pts"
    )

    // Strictly ordered sections: Daily -> Weekly -> Once (no category filter chips)
    val visibleSections = remember(activeTasks, today) {
        val weekNum = FastCalendar.weekIndexForDate(today)
        val weekWindowAr = FastCalendar.currentWeekDateWindowAr(today)
        listOf(
            TaskGroupSection(
                frequency = TaskFrequency.DAILY,
                titleAr = "المهام اليومية",
                subtitleAr = "تُجدَّد كل يوم",
                tasks = activeTasks.filter { TaskFrequency.fromKey(it.frequency) == TaskFrequency.DAILY }
            ),
            TaskGroupSection(
                frequency = TaskFrequency.WEEKLY,
                titleAr = "المهام الأسبوعية",
                subtitleAr = "الأسبوع $weekNum • $weekWindowAr",
                tasks = activeTasks.filter { TaskFrequency.fromKey(it.frequency) == TaskFrequency.WEEKLY }
            ),
            TaskGroupSection(
                frequency = TaskFrequency.ONCE,
                titleAr = "مهام مرة في التحدي",
                subtitleAr = FastCalendar.CHALLENGE_DATE_RANGE_SHORT_AR,
                tasks = activeTasks.filter { TaskFrequency.fromKey(it.frequency) == TaskFrequency.ONCE }
            )
        ).filter { it.tasks.isNotEmpty() }
    }

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact Nativity Hero Welcome Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_nativity_hero),
                            contentDescription = "نجمة بيت لحم لصوم الميلاد المجيد",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            MidnightTealDark.copy(alpha = 0.72f),
                                            MidnightTealDark.copy(alpha = 0.96f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "أهلاً يا ${user.fullName}",
                                            fontSize = 15.5.sp,
                                            lineHeight = 20.sp,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (rankEntry != null) {
                                            Surface(
                                                color = NativityBurgundy,
                                                shape = RoundedCornerShape(50),
                                                border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.55f)),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .clickable { onOpenMyRank() }
                                                    .testTag("hero_my_rank_pill")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.EmojiEvents,
                                                        contentDescription = "مركزك الحالي",
                                                        tint = BrightGold,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                    Text(
                                                        text = "#${rankEntry.rank}${if (rankEntry.isTied) " مكرر" else ""}",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Compact Inline Score Pills up top
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            color = WarmGold,
                                            shape = RoundedCornerShape(9.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MidnightTealDark,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = if (isBeforeStart) "تجريبي" else "المعتمدة",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MidnightTealDark
                                                )
                                                Text(
                                                    text = "$animatedApproved",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = MidnightTealDark
                                                )
                                            }
                                        }

                                        Surface(
                                            color = Color.White.copy(alpha = 0.13f),
                                            border = BorderStroke(0.9.dp, BrightGold.copy(alpha = 0.45f)),
                                            shape = RoundedCornerShape(9.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.HourglassTop,
                                                    contentDescription = null,
                                                    tint = BrightGold,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = "معلقة",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = BrightGold
                                                )
                                                Text(
                                                    text = "$animatedPending",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }

                                    val daySubtitle = when {
                                        isBeforeStart -> "وضع تجريبي • يبدأ خلال $daysToStart يوم"
                                        isAfterEnd -> "انتهى التحدي يوم 5 يناير 2027 🎉"
                                        else -> "اليوم $currentDay من ${FastCalendar.FAST_DAYS_COUNT} • متبقي $daysToEnd يوم"
                                    }
                                    Text(
                                        text = daySubtitle,
                                        fontSize = 10.5.sp,
                                        color = Color.White.copy(alpha = 0.82f),
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                // Interactive Circular Completion Gauge — Tap to highlight missing tasks
                                val roseAccent = Color(0xFFFB7185)
                                Surface(
                                    color = if (highlightMissing) roseAccent.copy(alpha = 0.22f) else Color.Transparent,
                                    shape = CircleShape,
                                    border = if (highlightMissing) BorderStroke(1.5.dp, roseAccent) else null,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            if (missingTaskIds.isEmpty()) {
                                                highlightMissing = false
                                                onFeedback("أحسنت! أتممت جميع المهام المتاحة حالياً 🎉")
                                            } else {
                                                highlightMissing = !highlightMissing
                                            }
                                        }
                                        .testTag("toggle_missing_tasks_highlight")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
                                            val stroke = 4.2.dp.toPx()
                                            val inset = stroke / 2f
                                            val arcSize = Size(size.width - stroke, size.height - stroke)
                                            drawArc(
                                                color = Color.White.copy(alpha = 0.22f),
                                                startAngle = -90f,
                                                sweepAngle = 360f,
                                                useCenter = false,
                                                topLeft = Offset(inset, inset),
                                                size = arcSize,
                                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                                            )
                                            drawArc(
                                                color = if (highlightMissing) roseAccent else BrightGold,
                                                startAngle = -90f,
                                                sweepAngle = 360f * completionRatio,
                                                useCenter = false,
                                                topLeft = Offset(inset, inset),
                                                size = arcSize,
                                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "$completedNowCount/${eligibleTasks.size}",
                                                fontSize = 11.5.sp,
                                                lineHeight = 12.sp,
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = if (highlightMissing) "الناقصة" else "مُنجَز",
                                                fontSize = 8.5.sp,
                                                lineHeight = 10.sp,
                                                color = if (highlightMissing) Color(0xFFFFCBD4) else BrightGold,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            // Inline Missing-Tasks Highlight Indicator Strip
                            AnimatedVisibility(visible = highlightMissing && missingTaskIds.isNotEmpty()) {
                                val parts = buildList {
                                    if (missingDailyCount > 0) add("$missingDailyCount يومية")
                                    if (missingWeeklyCount > 0) add("$missingWeeklyCount أسبوعية")
                                    if (missingOnceCount > 0) add("$missingOnceCount مرة بالصوم")
                                }.joinToString(" • ")
                                Surface(
                                    color = Color(0xFFF43F5E).copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("missing_tasks_highlight_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "🔴 المهام الناقصة مظلّلة (${missingTaskIds.size}): $parts",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFFFE4E6),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = Color.White.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .clickable { highlightMissing = false }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "إلغاء التمييز",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = "إلغاء",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            LinearProgressIndicator(
                                progress = { fastProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = BrightGold,
                                trackColor = Color.White.copy(alpha = 0.22f),
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            // Automatic Day 6 / Day 7 Consecutive Inactivity Warning Banner
            uiState.activeUserInactivityStatus?.let { inact ->
                if (inact.stage == InactivityStage.WARNING_DAY_6 ||
                    inact.stage == InactivityStage.WARNING_DAY_7
                ) {
                    val isFinalDay = inact.stage == InactivityStage.WARNING_DAY_7
                    val (warnTitle, warnBody) = InactivityEngine.buildWarningNotificationContent(
                        inact.stage,
                        user.fullName
                    )
                    val accent = if (isFinalDay) RejectedRed else PendingAmber
                    val bgTint = if (isFinalDay) RejectedRedBg else PendingAmberBg
                    item(key = "inactivity_warning_banner") {
                        Surface(
                            color = bgTint,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inactivity_warning_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = accent,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.ErrorOutline,
                                            contentDescription = "تنبيه عدم التفاعل",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = accent,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = if (isFinalDay) {
                                                    "اليوم 7 والأخير • الحذف نهاية اليوم"
                                                } else {
                                                    "اليوم 6 • متبقي يوم واحد فقط"
                                                },
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = "آخر نشاط: ${inact.lastActivityIso}",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accent
                                        )
                                    }
                                    Text(
                                        text = warnTitle,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accent
                                    )
                                    Text(
                                        text = warnBody,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Slim Referral Shortcut Banner -> opens MyRankScreen Share & Bonus Hub
            uiState.activeUserReferralSummary?.let { refSummary ->
                item(key = "daily_referral_shortcut") {
                    Surface(
                        color = WarmGold.copy(alpha = if (isDark) 0.16f else 0.13f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenMyRank)
                            .testTag("daily_referral_shortcut_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = MidnightTeal,
                                    shape = RoundedCornerShape(9.dp),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.CardGiftcard,
                                            contentDescription = "مشاركة كود الدعوة",
                                            tint = BrightGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "شارك التحدي واكسب +150 نقطة تلقائياً",
                                        fontSize = 12.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) BrightGold else MidnightTealDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (refSummary.totalInvitedCount > 0) {
                                            "دعوت ${refSummary.totalInvitedCount} • مكتمل ${refSummary.completedInvitesCount} • اضغط للمشاركة أو ربط كود"
                                        } else {
                                            "عن كل صديق فعّال 7 أيام (حتى لو مش متواصلة)"
                                        },
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = MidnightTeal,
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(0.8.dp, BrightGold.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = "#${refSummary.myCode}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BrightGold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Warm Direct Encouraging Reminder from Challenge Servants
            uiState.activeAdminReminder?.let { reminder ->
                item(key = "admin_reminder_${reminder.id}") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) WarmGold.copy(alpha = 0.14f) else PendingAmberBg
                        ),
                        border = BorderStroke(1.5.dp, WarmGold.copy(alpha = 0.78f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("active_admin_reminder_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(13.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MidnightTeal),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = "رسالة تشجيعية من خدام التحدي",
                                    tint = BrightGold,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = WarmGold.copy(alpha = if (isDark) 0.25f else 0.30f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AutoAwesome,
                                                contentDescription = null,
                                                tint = if (isDark) BrightGold else MidnightTealDark,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "رسالة تشجيعية من خدام التحدي",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDark) BrightGold else MidnightTealDark
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatTimestampArabic(reminder.sentAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    text = reminder.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) BrightGold else MidnightTealDark
                                )
                                Text(
                                    text = reminder.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Button(
                                    onClick = { onDismissAdminReminder(reminder.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isDark) WarmGold else MidnightTeal
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(38.dp)
                                        .testTag("dismiss_admin_reminder_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = if (isDark) MidnightTealDark else BrightGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "شكراً! سأبدأ الآن ✓",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) MidnightTealDark else Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Compact Trial Mode Banner — automatically hidden starting Nov 30, 2026
            if (!isWithinWindow) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                isBeforeStart && isDark -> WarmGold.copy(alpha = 0.16f)
                                isBeforeStart -> PendingAmberBg
                                else -> NativityBurgundy.copy(alpha = 0.14f)
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isBeforeStart) WarmGold.copy(alpha = 0.7f) else NativityBurgundy.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("challenge_window_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (isBeforeStart) {
                                    "الوضع التجريبي 🧪 (متبقي $daysToStart يوم على بداية التحدي 30/11)"
                                } else {
                                    "انتهت فترة تحدي طريق المزود يوم 5 يناير 2027 🎉"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isBeforeStart) {
                                    if (isDark) BrightGold else MidnightTealDark
                                } else {
                                    if (isDark) Color(0xFFF3A7B4) else NativityBurgundy
                                },
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (isBeforeStart) {
                                    "جرّب المهام بحرية الآن؛ يختفي هذا التنويه تلقائياً يوم 30 نوفمبر وتبدأ النتائج الرسمية من الصفر."
                                } else {
                                    "يمكنك متابعة مركزك وسجلك بانتظار إعلان الفائزين الـ 10!"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            // Prominent Automatic Daily Verse + Coptic Orthodox Church Fathers Quote Banner
            item {
                DailyVerseBanner(
                    verseText = todayDevotion.verseText,
                    reference = todayDevotion.verseRef,
                    fatherQuote = todayDevotion.fatherQuote,
                    fatherName = todayDevotion.fatherName,
                    chapterLabel = todayDevotion.chapterLabel,
                    onShare = { text -> sharePlainText(context, text, "مشاركة آية وقول آبائي لليوم") }
                )
            }

            // Strictly Ordered Sections: Daily -> Weekly -> Once (Compact Slim Accordion Cards)
            visibleSections.forEach { section ->
                val sectionMissingCount = section.tasks.count { it.id in missingTaskIds }
                item(key = "header_${section.frequency.key}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(WarmGold)
                            )
                            Text(
                                text = section.titleAr,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) BrightGold else MidnightTeal
                            )
                            Surface(
                                color = (if (isDark) BrightGold else MidnightTeal).copy(alpha = 0.14f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "${section.tasks.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) BrightGold else MidnightTeal,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                )
                            }
                            if (highlightMissing && sectionMissingCount > 0) {
                                Surface(
                                    color = if (isDark) Color(0xFF4C1120) else Color(0xFFFFF1F2),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.7f))
                                ) {
                                    Text(
                                        text = "$sectionMissingCount ناقصة",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) Color(0xFFFDA4AF) else Color(0xFFBE123C),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = section.subtitleAr,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) BrightGold.copy(alpha = 0.85f) else MidnightTeal.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .testTag("section_window_${section.frequency.key}")
                        )
                    }
                }

                items(section.tasks, key = { it.id }) { task ->
                    val freq = TaskFrequency.fromKey(task.frequency)
                    val periodKey = FastCalendar.periodKeyForTask(freq, today)
                    val existingSub = uiState.userSubmissions.firstOrNull {
                        it.taskId == task.id && it.periodKey == periodKey
                    }

                    InteractiveTaskCard(
                        task = task,
                        existingSubmission = existingSub,
                        isExpanded = expandedTaskId == task.id,
                        isMissingHighlighted = highlightMissing && task.id in missingTaskIds,
                        onToggleExpand = {
                            expandedTaskId = if (expandedTaskId == task.id) null else task.id
                        },
                        isBeforeStart = isBeforeStart,
                        isAfterEnd = isAfterEnd,
                        activeWeek = activeWeek,
                        todayOfficialBible = todayOfficialBible,
                        dailyJesusPrayers = dailyJesusPrayers,
                        bibleReminderTimeLabel = formatTimeArabic(
                            uiState.reminderSettings.bibleReadingHour,
                            uiState.reminderSettings.bibleReadingMinute
                        ),
                        enabledQuizWeeks = enabledQuizWeeks,
                        userId = user.id,
                        userSubmissions = uiState.userSubmissions,
                        today = today,
                        onOpenBibleReader = { showBibleReader = true },
                        onOpenReminders = onOpenReminders,
                        onOpenBookReader = { showBookReader = true },
                        onOpenAutoQuiz = { weekNum ->
                            activeAutoQuiz = ActiveAutoQuizDialogState(
                                weekNumber = weekNum,
                                taskId = task.id
                            )
                        },
                        onSubmitClick = { openTaskSheet(task) },
                        onLockedClick = { msg -> onFeedback(msg) }
                    )
                }
            }

            // Clean Logout Footer
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(
                        onClick = onLogout,
                        modifier = Modifier.testTag("logout_youth_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "تسجيل الخروج",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تسجيل الخروج / التبديل لحساب آخر",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveTaskCard(
    task: ChallengeTask,
    existingSubmission: TaskSubmission?,
    isExpanded: Boolean,
    isMissingHighlighted: Boolean,
    onToggleExpand: () -> Unit,
    isBeforeStart: Boolean,
    isAfterEnd: Boolean,
    activeWeek: WeeklySyllabusItem,
    todayOfficialBible: OfficialBibleDayPlan,
    dailyJesusPrayers: List<JesusPrayerItem>,
    bibleReminderTimeLabel: String,
    enabledQuizWeeks: List<Int>,
    userId: String,
    userSubmissions: List<TaskSubmission>,
    today: FastDate,
    onOpenBibleReader: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenBookReader: () -> Unit,
    onOpenAutoQuiz: (weekNumber: Int) -> Unit,
    onSubmitClick: () -> Unit,
    onLockedClick: (String) -> Unit
) {
    val context = LocalContext.current
    val status = existingSubmission?.let { SubmissionStatus.fromKey(it.status) }
    val isLiturgicallySuspended = FastCalendar.isTaskLiturgicallySuspended(task, today)
    val isLocked = isAfterEnd || isLiturgicallySuspended || status == SubmissionStatus.PENDING || status == SubmissionStatus.APPROVED

    val isBibleTask = task.id == "task_bible_reading"
    val isMetanoiasOnlyTask = FastCalendar.isMetanoiasOnlyTask(task)
    val isAbstinenceFastingTask = FastCalendar.isAbstinenceFastingTask(task)
    val isMetaniasPanelTask = isAbstinenceFastingTask || isMetanoiasOnlyTask
    val metaniasPanelMode = when {
        isMetanoiasOnlyTask -> "metanias"
        FastCalendar.isFastingMetanoiasSplitActive(today) -> "fasting"
        else -> "both"
    }
    val isJesusPrayerTask =
        task.id == "task_jesus_prayer" || task.title.contains("صلاة يسوع")
    val isIncarnationTask = task.id == "task_incarnation_book"
    val isWeeklyExamTask =
        task.id == "task_weekly_exam_incarnation" || task.id == "task_weekly_quiz"

    val autoQuizEffectiveStatus = remember(isWeeklyExamTask, enabledQuizWeeks, userSubmissions, userId, today) {
        if (!isWeeklyExamTask) null
        else {
            val subs = enabledQuizWeeks.mapNotNull { w ->
                AutoContentBank.findUserAutoQuizSubmission(userSubmissions, userId, w, today)
            }
            when {
                subs.any { it.status == SubmissionStatus.APPROVED.key } -> SubmissionStatus.APPROVED
                subs.any { it.status == SubmissionStatus.PENDING.key } -> SubmissionStatus.PENDING
                else -> null
            }
        }
    }
    val effectiveStatus = autoQuizEffectiveStatus ?: status

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentTeal = if (isDark) BrightGold else MidnightTeal
    val accentBurgundy = if (isDark) Color(0xFFF3A7B4) else NativityBurgundy
    val pointsBg = if (isDark) WarmGold.copy(alpha = 0.22f) else PendingAmberBg
    val pointsFg = if (isDark) BrightGold else WarmGold
    val roseBorder = Color(0xFFE11D48)

    val cardContainerColor by animateColorAsState(
        targetValue = if (isMissingHighlighted) {
            if (isDark) Color(0xFF3A1220) else Color(0xFFFFF1F2)
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "task_card_container"
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            isMissingHighlighted -> roseBorder.copy(alpha = 0.85f)
            isLiturgicallySuspended -> WarmGold.copy(alpha = 0.72f)
            isExpanded -> accentTeal.copy(alpha = 0.65f)
            effectiveStatus == SubmissionStatus.APPROVED -> ApprovedEmerald.copy(alpha = 0.6f)
            effectiveStatus == SubmissionStatus.PENDING -> WarmGold.copy(alpha = 0.7f)
            effectiveStatus == SubmissionStatus.REJECTED -> NativityBurgundy.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        label = "task_card_border"
    )

    val iconBg by animateColorAsState(
        targetValue = when {
            isMissingHighlighted -> roseBorder.copy(alpha = 0.16f)
            isLiturgicallySuspended -> WarmGold.copy(alpha = 0.18f)
            effectiveStatus == SubmissionStatus.APPROVED -> ApprovedEmerald.copy(alpha = 0.16f)
            effectiveStatus == SubmissionStatus.PENDING -> WarmGold.copy(alpha = 0.18f)
            effectiveStatus == SubmissionStatus.REJECTED -> NativityBurgundy.copy(alpha = 0.18f)
            else -> accentTeal.copy(alpha = 0.14f)
        },
        label = "task_icon_bg"
    )

    val iconTint by animateColorAsState(
        targetValue = when {
            isMissingHighlighted -> if (isDark) Color(0xFFFDA4AF) else roseBorder
            isLiturgicallySuspended -> if (isDark) BrightGold else WarmGold
            effectiveStatus == SubmissionStatus.APPROVED -> ApprovedEmerald
            effectiveStatus == SubmissionStatus.PENDING -> if (isDark) BrightGold else WarmGold
            effectiveStatus == SubmissionStatus.REJECTED -> accentBurgundy
            else -> accentTeal
        },
        label = "task_icon_tint"
    )

    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(220),
        label = "task_chevron_rotation"
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = BorderStroke(
            width = when {
                isMissingHighlighted -> 1.8.dp
                isExpanded || effectiveStatus != null || isLiturgicallySuspended -> 1.2.dp
                else -> 1.dp
            },
            color = borderColor
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isExpanded) 4.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Slim Single-Line Collapsed Header Row (Min 50dp touch target)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("task_header_${task.id}"),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isLiturgicallySuspended -> Icons.Filled.Lock
                            effectiveStatus == SubmissionStatus.APPROVED -> Icons.Filled.CheckCircle
                            effectiveStatus == SubmissionStatus.PENDING -> Icons.Filled.HourglassTop
                            effectiveStatus == SubmissionStatus.REJECTED -> Icons.Filled.ErrorOutline
                            else -> taskIconForKey(task.iconKey)
                        },
                        contentDescription = task.title,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }

                val taskFreq = TaskFrequency.fromKey(task.frequency)
                val dateWindowBadge = FastCalendar.taskDateWindowBadgeAr(taskFreq, today)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isLiturgicallySuspended -> MaterialTheme.colorScheme.onSurfaceVariant
                            isMissingHighlighted -> if (isDark) Color(0xFFFFE4E6) else Color(0xFF881337)
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (dateWindowBadge != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.testTag("task_date_window_${task.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = null,
                                tint = WarmGold,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = dateWindowBadge,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDark) BrightGold.copy(alpha = 0.82f) else MidnightTeal.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (isLiturgicallySuspended) {
                    Surface(
                        color = if (isDark) WarmGold.copy(alpha = 0.22f) else PendingAmberBg,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = FastCalendar.WEEKEND_FASTING_SUSPENDED_BADGE_AR,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) BrightGold else MidnightTealDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    if (isMissingHighlighted) {
                        Surface(
                            color = if (isDark) Color(0xFF881337) else Color(0xFFFFE4E6),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, roseBorder.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "ناقصة",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) Color(0xFFFFE4E6) else Color(0xFFBE123C),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (isWeeklyExamTask && enabledQuizWeeks.isNotEmpty() && autoQuizEffectiveStatus == null) {
                        Surface(
                            color = NativityBurgundy,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "مفتوحة",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Surface(
                        color = pointsBg,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "+${task.points}",
                            style = MaterialTheme.typography.labelMedium,
                            color = pointsFg,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) "إغلاق التفاصيل" else "فتح التفاصيل",
                    tint = if (isExpanded) accentTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }

            // Always-visible Coptic Orthodox Liturgical Weekend Notice (Saturday & Sunday)
            if (isLiturgicallySuspended && !isExpanded) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = WarmGold.copy(alpha = 0.35f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) WarmGold.copy(alpha = 0.12f) else PendingAmberBg.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("weekend_fasting_liturgical_strip")
                ) {
                    Text(
                        text = "⛪ ${FastCalendar.WEEKEND_FASTING_SUSPENDED_SHORT_AR}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) BrightGold else MidnightTealDark
                    )
                }
            }

            // Smooth Expandable Details & Action Controls
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(animationSpec = tween(140))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.2f else 0.28f))
                ) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isLiturgicallySuspended) {
                            Surface(
                                color = if (isDark) WarmGold.copy(alpha = 0.16f) else PendingAmberBg,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("weekend_fasting_liturgical_notice")
                            ) {
                                Column(
                                    modifier = Modifier.padding(11.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = FastCalendar.WEEKEND_FASTING_SUSPENDED_TITLE_AR,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) BrightGold else MidnightTealDark
                                    )
                                    Text(
                                        text = FastCalendar.WEEKEND_FASTING_SUSPENDED_NOTICE_AR,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        val scheduleNote = FastCalendar.taskScheduleNoteAr(
                            TaskFrequency.fromKey(task.frequency),
                            today
                        )
                        if (task.description.isNotBlank() || scheduleNote != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                if (task.description.isNotBlank()) {
                                    Text(
                                        text = task.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (scheduleNote != null) {
                                    Surface(
                                        color = WarmGold.copy(alpha = if (isDark) 0.16f else 0.12f),
                                        shape = RoundedCornerShape(9.dp),
                                        border = BorderStroke(0.8.dp, WarmGold.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("task_schedule_note_${task.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CalendarToday,
                                                contentDescription = null,
                                                tint = WarmGold,
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .size(12.dp)
                                            )
                                            Text(
                                                text = scheduleNote,
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDark) BrightGold else MidnightTeal
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // INLINE: Progressive Weekly Fasting / Metanias Goal
                        if (isMetaniasPanelTask) {
                            MetaniasWeeklyPanel(activeWeek = activeWeek, mode = metaniasPanelMode)
                        }

                        // INLINE: Progressive Weekly Jesus Prayer Goal (50 -> 75 -> 100 -> 125 -> 150) + Tap Counter + 10 Daily Petitions
                        if (isJesusPrayerTask) {
                            JesusPrayerDailyPanel(
                                activeWeek = activeWeek,
                                dailyPrayers = dailyJesusPrayers,
                                userId = userId,
                                todayKey = FastCalendar.periodKeyForTask(TaskFrequency.DAILY, today)
                            )
                        }

                        // INLINE: Daily Bible Plan + In-App Chapter Reader
                        if (isBibleTask) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(11.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "📖 ورد اليوم (${activeWeek.titleAr} • ${todayOfficialBible.dateLabelAr})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = accentTeal
                                        )
                                        Surface(
                                            color = accentTeal.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = todayOfficialBible.shortLabelAr,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = accentTeal,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = todayOfficialBible.fullLabelAr,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "منهج الأسبوع: ${activeWeek.bibleRangeAr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = onOpenBibleReader,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("open_inapp_bible_reader_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.MenuBook,
                                                contentDescription = null,
                                                tint = BrightGold,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "اقرأ إصحاح اليوم",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = onOpenReminders,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.4f)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier.testTag("inline_bible_reminder_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AccessTime,
                                                contentDescription = "وقت التذكير",
                                                tint = accentTeal,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = bibleReminderTimeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accentTeal
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // INLINE: Weekly "On the Incarnation" Reading + In-App PDF Reader
                        if (isIncarnationTask) {
                            Surface(
                                color = if (isDark) NativityBurgundy.copy(alpha = 0.22f) else PendingAmberBg.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, accentBurgundy.copy(alpha = 0.34f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(11.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "📚 ورد ${activeWeek.titleAr} (${activeWeek.dateRangeAr})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = accentBurgundy
                                        )
                                        Surface(
                                            color = accentBurgundy.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "ص ${activeWeek.pdfStartPage} – ${activeWeek.pdfEndPage}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = accentBurgundy,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = activeWeek.incarnationBookAr,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Button(
                                        onClick = onOpenBookReader,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("open_inapp_book_reader_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Book,
                                            contentDescription = null,
                                            tint = BrightGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "اقرأ ورد هذا الأسبوع من الكتاب داخل التطبيق",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // INLINE: Automatic 100-Question Weekly Quizzes
                        if (isWeeklyExamTask) {
                            Surface(
                                color = if (isDark) NativityBurgundy.copy(alpha = 0.2f) else NativityBurgundy.copy(alpha = 0.06f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, accentBurgundy.copy(alpha = 0.34f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(11.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${activeWeek.titleAr} (${activeWeek.dateRangeAr})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = accentTeal
                                        )
                                        Surface(
                                            color = accentBurgundy.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.CalendarToday,
                                                    contentDescription = null,
                                                    tint = accentBurgundy,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = "${activeWeek.examLabelAr}: ${activeWeek.examDateAr}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accentBurgundy
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "الإنجيل: ${activeWeek.bibleRangeAr}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "كتاب تجسد الكلمة: ${activeWeek.incarnationBookAr}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    val reviewUnlockedWeeks = remember(userSubmissions, userId, today) {
                                        (1..5).filter { w ->
                                            AutoContentBank.getUserAutoQuizState(
                                                context = context,
                                                submissions = userSubmissions,
                                                userId = userId,
                                                weekNumber = w,
                                                today = today
                                            ).canReviewAnswers
                                        }
                                    }
                                    val displayedQuizWeeks = remember(enabledQuizWeeks, reviewUnlockedWeeks) {
                                        (enabledQuizWeeks + reviewUnlockedWeeks).distinct().sorted()
                                    }

                                    if (displayedQuizWeeks.isEmpty()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Lock,
                                                    contentDescription = null,
                                                    tint = WarmGold,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "لا توجد مسابقة مفعّلة حالياً — ستظهر هنا تلقائياً فور تفعيلها من خدام التحدي",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    } else {
                                        if (enabledQuizWeeks.isNotEmpty()) {
                                            // Activated Quiz Rules Notice Banner
                                            Surface(
                                                color = if (isDark) PendingAmber.copy(alpha = 0.16f) else PendingAmberBg,
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.5f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = "⚠️ تنبيه هام للمسابقة المفعّلة:",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (isDark) BrightGold else PendingAmber,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                    Text(
                                                        text = "• 50 سؤال اختيار + 50 صح وخطأ (45 دقيقة فقط من بدء الامتحان، وتُرسل الإجابات تلقائياً عند انتهاء الوقت).\n• ممنوع عمل Refresh أو إغلاق التطبيق أثناء الحل — ويُفضَّل الدخول من لينك الويب على لابتوب أو كمبيوتر.\n• امتحان مفتوح (الإنجيل وكتاب «في تجسد الكلمة» من خارج الجهاز) وتُحتسب أعلى درجة بعد اعتماد الأدمن.\n• 🔒 من الأسبوع الثاني: الحد الأقصى محاولتان فقط (2)، ولا يُسمح بالمحاولة الثانية إلا بعد الرجوع للأدمن وتوضيح سبب الإعادة والحصول على موافقته.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }

                                        displayedQuizWeeks.forEach { weekNum ->
                                            val quiz = remember(weekNum) {
                                                AutoContentBank.getAutoWeeklyQuiz(context, weekNum)
                                            }
                                            val qState = AutoContentBank.getUserAutoQuizState(
                                                context = context,
                                                submissions = userSubmissions,
                                                userId = userId,
                                                weekNumber = weekNum,
                                                today = today
                                            )
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(1.dp, accentBurgundy.copy(alpha = 0.25f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = quiz.titleAr,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = accentTeal,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Surface(
                                                            color = WarmGold.copy(alpha = 0.2f),
                                                            shape = RoundedCornerShape(50)
                                                        ) {
                                                            Text(
                                                                text = "${quiz.totalItems} سؤال • 45 د • ${qState.maxAttempts} محاولات",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = accentTeal,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = quiz.subtitleAr,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    when {
                                                        qState.isApproved -> {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Surface(
                                                                    color = if (isDark) ApprovedEmerald.copy(alpha = 0.2f) else ApprovedEmeraldBg,
                                                                    shape = RoundedCornerShape(50)
                                                                ) {
                                                                    Row(
                                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Filled.CheckCircle,
                                                                            contentDescription = null,
                                                                            tint = ApprovedEmerald,
                                                                            modifier = Modifier.size(14.dp)
                                                                        )
                                                                        Text(
                                                                            text = "معتمدة: ${qState.bestPoints ?: 0}/${quiz.maxPoints} نقطة",
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            color = ApprovedEmerald,
                                                                            fontWeight = FontWeight.ExtraBold
                                                                        )
                                                                    }
                                                                }
                                                                if (qState.canReviewAnswers) {
                                                                    Button(
                                                                        onClick = { onOpenAutoQuiz(weekNum) },
                                                                        shape = RoundedCornerShape(10.dp),
                                                                        colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                                        modifier = Modifier
                                                                            .heightIn(min = 48.dp)
                                                                            .testTag("review_auto_quiz_w$weekNum")
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Filled.Visibility,
                                                                            contentDescription = null,
                                                                            tint = BrightGold,
                                                                            modifier = Modifier.size(14.dp)
                                                                        )
                                                                        Spacer(modifier = Modifier.width(4.dp))
                                                                        Text(
                                                                            text = "مراجعة إجاباتك النهائية",
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            color = Color.White,
                                                                            fontWeight = FontWeight.Bold
                                                                        )
                                                                    }
                                                                } else {
                                                                    Surface(
                                                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                                                        shape = RoundedCornerShape(10.dp),
                                                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                                                                    ) {
                                                                        Row(
                                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                                            verticalAlignment = Alignment.CenterVertically,
                                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                        ) {
                                                                            Icon(
                                                                                imageVector = Icons.Filled.Lock,
                                                                                contentDescription = null,
                                                                                tint = WarmGold,
                                                                                modifier = Modifier.size(13.dp)
                                                                            )
                                                                            Text(
                                                                                text = "مراجعة الإجابات مغلقة",
                                                                                style = MaterialTheme.typography.labelSmall,
                                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                                fontWeight = FontWeight.SemiBold
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        else -> {
                                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                                if (qState.isPending) {
                                                                    Surface(
                                                                        color = if (isDark) PendingAmber.copy(alpha = 0.2f) else PendingAmberBg,
                                                                        shape = RoundedCornerShape(10.dp),
                                                                        modifier = Modifier.fillMaxWidth()
                                                                    ) {
                                                                        Row(
                                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                                            verticalAlignment = Alignment.CenterVertically,
                                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                                        ) {
                                                                            Icon(
                                                                                imageVector = Icons.Filled.HourglassTop,
                                                                                contentDescription = null,
                                                                                tint = if (isDark) BrightGold else PendingAmber,
                                                                                modifier = Modifier.size(15.dp)
                                                                            )
                                                                            Text(
                                                                                text = "بانتظار اعتماد الأدمن • أعلى نتيجة: ${qState.bestPoints ?: 0}/${quiz.maxPoints} (محاولة ${qState.attemptsUsed}/${qState.maxAttempts})",
                                                                                style = MaterialTheme.typography.labelSmall,
                                                                                color = if (isDark) BrightGold else PendingAmber,
                                                                                fontWeight = FontWeight.ExtraBold
                                                                            )
                                                                        }
                                                                    }
                                                                }

                                                                if (qState.retryApprovedByAdmin && qState.canAttempt) {
                                                                    Surface(
                                                                        color = if (isDark) ApprovedEmerald.copy(alpha = 0.2f) else ApprovedEmeraldBg,
                                                                        shape = RoundedCornerShape(10.dp),
                                                                        border = BorderStroke(1.dp, ApprovedEmerald.copy(alpha = 0.55f)),
                                                                        modifier = Modifier.fillMaxWidth()
                                                                    ) {
                                                                        val approvalHeader = if (qState.maxAttempts <= 2) {
                                                                            "🔓 تمت موافقة الأدمن على فتح المحاولة الثانية"
                                                                        } else {
                                                                            "🔓 تمت موافقة الأدمن على محاولة إضافية (حتى ${qState.maxAttempts} محاولات)"
                                                                        }
                                                                        Text(
                                                                            text = approvalHeader +
                                                                                (qState.retryApprovalReason?.let { " — السبب: «$it»" } ?: ""),
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            color = ApprovedEmerald,
                                                                            fontWeight = FontWeight.Bold,
                                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                                                        )
                                                                    }
                                                                }

                                                                if (qState.needsAdminApprovalForRetry) {
                                                                    Surface(
                                                                        color = if (isDark) PendingAmber.copy(alpha = 0.16f) else PendingAmberBg,
                                                                        shape = RoundedCornerShape(10.dp),
                                                                        border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.5f)),
                                                                        modifier = Modifier.fillMaxWidth()
                                                                    ) {
                                                                        Text(
                                                                            text = if (qState.retryRequested) {
                                                                                "⏳ تم إرسال طلب المحاولة الثانية للأدمن" +
                                                                                    (qState.retryRequestReason?.let { " («$it»)" } ?: "") +
                                                                                    " — بانتظار الموافقة"
                                                                            } else {
                                                                                "🔒 المحاولة الثانية مغلقة — تتطلب موافقة الأدمن بعد توضيح سبب الإعادة"
                                                                            },
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            color = MaterialTheme.colorScheme.onSurface,
                                                                            fontWeight = FontWeight.Bold,
                                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                                                        )
                                                                    }
                                                                }

                                                                when {
                                                                    qState.canAttempt -> {
                                                                        Button(
                                                                            onClick = { onOpenAutoQuiz(weekNum) },
                                                                            enabled = !isAfterEnd,
                                                                            shape = RoundedCornerShape(12.dp),
                                                                            colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy),
                                                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .heightIn(min = 48.dp)
                                                                                .testTag(if (qState.attemptsUsed > 0) "retry_auto_quiz_w$weekNum" else "start_auto_quiz_w$weekNum")
                                                                        ) {
                                                                            Icon(
                                                                                imageVector = Icons.Filled.Quiz,
                                                                                contentDescription = null,
                                                                                tint = BrightGold,
                                                                                modifier = Modifier.size(16.dp)
                                                                            )
                                                                            Spacer(modifier = Modifier.width(6.dp))
                                                                            Text(
                                                                                text = when {
                                                                                    isAfterEnd -> "انتهت فترة التحدي"
                                                                                    qState.retryApprovedByAdmin -> "ابدأ المحاولة ${qState.attemptsUsed + 1} (مفتوحة بموافقة الأدمن • ${qState.attemptsUsed + 1}/${qState.maxAttempts})"
                                                                                    qState.attemptsUsed > 0 -> "محاولة جديدة (${qState.attemptsUsed + 1}/${qState.maxAttempts}) • متبقي ${qState.remainingAttempts}"
                                                                                    qState.requiresAdminRetryApproval -> "ابدأ ${quiz.titleAr} (45 د • محاولتان والثانية بموافقة الأدمن)"
                                                                                    else -> "ابدأ ${quiz.titleAr} (100 سؤال • 45 دقيقة)"
                                                                                },
                                                                                style = MaterialTheme.typography.labelMedium,
                                                                                color = Color.White
                                                                            )
                                                                        }
                                                                    }
                                                                    qState.needsAdminApprovalForRetry -> {
                                                                        OutlinedButton(
                                                                            onClick = { onOpenAutoQuiz(weekNum) },
                                                                            shape = RoundedCornerShape(12.dp),
                                                                            border = BorderStroke(1.2.dp, accentBurgundy.copy(alpha = 0.6f)),
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .heightIn(min = 48.dp)
                                                                                .testTag("request_retry_auto_quiz_w$weekNum")
                                                                        ) {
                                                                            Icon(
                                                                                imageVector = Icons.Filled.Lock,
                                                                                contentDescription = null,
                                                                                tint = accentBurgundy,
                                                                                modifier = Modifier.size(15.dp)
                                                                            )
                                                                            Spacer(modifier = Modifier.width(6.dp))
                                                                            Text(
                                                                                text = if (qState.retryRequested) {
                                                                                    "عرض حالة طلب المحاولة الثانية"
                                                                                } else {
                                                                                    "طلب المحاولة الثانية من الأدمن (توضيح السبب)"
                                                                                },
                                                                                style = MaterialTheme.typography.labelSmall,
                                                                                color = accentBurgundy,
                                                                                fontWeight = FontWeight.ExtraBold
                                                                            )
                                                                        }
                                                                    }
                                                                    else -> {
                                                                        Surface(
                                                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                                                            shape = RoundedCornerShape(10.dp),
                                                                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                                                                            modifier = Modifier.fillMaxWidth()
                                                                        ) {
                                                                            Row(
                                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                                                                verticalAlignment = Alignment.CenterVertically,
                                                                                horizontalArrangement = Arrangement.Center
                                                                            ) {
                                                                                Icon(
                                                                                    imageVector = Icons.Filled.HourglassTop,
                                                                                    contentDescription = null,
                                                                                    tint = WarmGold,
                                                                                    modifier = Modifier.size(15.dp)
                                                                                )
                                                                                Spacer(modifier = Modifier.width(6.dp))
                                                                                Text(
                                                                                    text = "استُخدمت الـ ${qState.maxAttempts} محاولات — بانتظار اعتماد الأدمن",
                                                                                    style = MaterialTheme.typography.labelSmall,
                                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (status == SubmissionStatus.REJECTED && !existingSubmission?.adminNote.isNullOrBlank()) {
                            Text(
                                text = "ملاحظة الخادم: ${existingSubmission?.adminNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = accentBurgundy
                            )
                        }

                        if (isWeeklyExamTask) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = WarmGold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "تُحفظ أعلى درجة وتُضاف لرصيدك بعد اعتماد الأدمن (من الأسبوع الثاني: محاولتان فقط والثانية بموافقة الأدمن)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentTeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            val taskFreq = TaskFrequency.fromKey(task.frequency)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (status == SubmissionStatus.APPROVED || status == SubmissionStatus.PENDING) {
                                    val isApproved = status == SubmissionStatus.APPROVED
                                    val bannerBg = if (isApproved) {
                                        if (isDark) ApprovedEmerald.copy(alpha = 0.18f) else ApprovedEmeraldBg.copy(alpha = 0.85f)
                                    } else {
                                        if (isDark) WarmGold.copy(alpha = 0.18f) else PendingAmberBg.copy(alpha = 0.85f)
                                    }
                                    val bannerFg = if (isApproved) {
                                        ApprovedEmerald
                                    } else {
                                        if (isDark) BrightGold else WarmGold
                                    }
                                    Surface(
                                        color = bannerBg,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, bannerFg.copy(alpha = 0.32f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isApproved) Icons.Filled.CheckCircle else Icons.Filled.HourglassTop,
                                                contentDescription = null,
                                                tint = bannerFg,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = FastCalendar.lockedTaskBannerAr(taskFreq, status, today),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = bannerFg
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isLiturgicallySuspended) {
                                        Text(
                                            text = "موقوفة تلقائياً يومَي السبت والأحد",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDark) BrightGold else MidnightTealDark
                                        )
                                    } else if (status != null) {
                                        StatusBadge(status = status)
                                    } else {
                                        Text(
                                            text = when {
                                                isAfterEnd -> "انتهت فترة التحدي (5/1/2027)"
                                                isBeforeStart -> "اضغط للتجربة في الوضع التجريبي 🧪"
                                                else -> "اضغط لتسجيل إنجازك الآن"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            if (isAfterEnd) return@Button
                                            if (isLiturgicallySuspended) {
                                                onLockedClick(FastCalendar.WEEKEND_FASTING_SUSPENDED_NOTICE_AR)
                                            } else if (status == SubmissionStatus.APPROVED || status == SubmissionStatus.PENDING) {
                                                onLockedClick(FastCalendar.lockedTaskNoticeAr(taskFreq, status, today))
                                            } else {
                                                onSubmitClick()
                                            }
                                        },
                                        enabled = !isAfterEnd,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isLocked) MaterialTheme.colorScheme.surfaceVariant else MidnightTeal,
                                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                        border = if (isLocked && !isAfterEnd) {
                                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        } else {
                                            null
                                        },
                                        modifier = Modifier
                                            .height(44.dp)
                                            .testTag("submit_task_${task.id}")
                                    ) {
                                        if (isLocked && !isAfterEnd) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                        }
                                        Text(
                                            text = when {
                                                isLiturgicallySuspended -> FastCalendar.WEEKEND_FASTING_SUSPENDED_BUTTON_AR
                                                status == SubmissionStatus.APPROVED || status == SubmissionStatus.PENDING ->
                                                    FastCalendar.lockedButtonLabelAr(taskFreq, status)
                                                isAfterEnd -> "انتهى التحدي"
                                                status == SubmissionStatus.REJECTED -> "إعادة التسجيل"
                                                isBeforeStart -> "تجربة التسجيل 🧪"
                                                else -> "تسجيل الإنجاز"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isLocked) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
