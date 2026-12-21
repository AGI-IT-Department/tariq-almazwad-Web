package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AutoContentBank
import com.example.data.ChallengeTask
import com.example.data.FastCalendar
import com.example.data.FastDate
import com.example.data.OfficialReadingPlan
import com.example.data.SubmissionStatus
import com.example.data.TaskFrequency
import com.example.data.WeeklySyllabusSchedule
import com.example.ui.components.AutoWeeklyQuizDialog
import com.example.ui.components.StatusBadge
import com.example.ui.components.TaskSubmissionBottomSheet
import com.example.ui.state.AppUiState
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.ApprovedEmerald
import com.example.ui.theme.ApprovedEmeraldBg
import com.example.ui.theme.BrightGold
import com.example.ui.theme.MidnightTeal
import com.example.ui.theme.MidnightTealDark
import com.example.ui.theme.NativityBurgundy
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberBg
import com.example.ui.theme.WarmGold

private data class PlanAutoQuizState(
    val weekNumber: Int
)

@Composable
fun ReadingPlanScreen(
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
    onFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val userId = uiState.activeUser?.id.orEmpty()
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentTeal = if (isDark) BrightGold else MidnightTeal
    val accentBurgundy = if (isDark) Color(0xFFF3A7B4) else NativityBurgundy

    val today = remember { FastDate.today() }
    val isAfterEnd = remember(today) { FastCalendar.isAfterEnd(today) }
    val isQuizToday = remember(today) { OfficialReadingPlan.isQuizHighlightDay(today) }
    val officialChapter = remember(today) { OfficialReadingPlan.getTodayChapter(today) }
    // Derive real calendar week from today (fixes stuck Week 1 bug)
    val activeWeekNum = remember(today) {
        WeeklySyllabusSchedule.getActiveWeek(today).activeWeek.weekNumber.coerceIn(1, 5)
    }
    val activeSyllabus = remember(activeWeekNum) { OfficialReadingPlan.getSyllabusForWeek(activeWeekNum) }
    val enabledQuizWeeks = remember(uiState.appConfig.weeklyQuizQuestion) {
        OfficialReadingPlan.getEnabledQuizWeeks(uiState.appConfig)
    }

    var selectedWeek by remember(activeWeekNum) { mutableIntStateOf(activeWeekNum) }
    var selectedTaskForSheet by remember { mutableStateOf<ChallengeTask?>(null) }
    var sheetInitialNote by remember { mutableStateOf("") }
    var activeAutoQuiz by remember { mutableStateOf<PlanAutoQuizState?>(null) }

    val selectedSyllabus = remember(selectedWeek) { OfficialReadingPlan.getSyllabusForWeek(selectedWeek) }
    val isViewingActiveWeek = selectedWeek == activeWeekNum

    val selectedQuizData = remember(selectedWeek) {
        AutoContentBank.getAutoWeeklyQuiz(context, selectedWeek)
    }
    val isSelectedWeekQuizEnabled = enabledQuizWeeks.contains(selectedWeek)
    val selectedQuizState = AutoContentBank.getUserAutoQuizState(
        context = context,
        submissions = uiState.userSubmissions,
        userId = userId,
        weekNumber = selectedWeek,
        today = today
    )

    val incarnationTask = remember(uiState.allTasks) {
        uiState.allTasks.firstOrNull { it.id == "task_incarnation_book" && it.isActive }
    }

    val weeklyPeriodKey = remember(today) { FastCalendar.periodKeyForTask(TaskFrequency.WEEKLY, today) }
    val incarnationSub = remember(incarnationTask, uiState.userSubmissions, weeklyPeriodKey) {
        incarnationTask?.let { t ->
            uiState.userSubmissions.firstOrNull { it.taskId == t.id && it.periodKey == weeklyPeriodKey }
        }
    }

    val incarnationStatus = incarnationSub?.let { SubmissionStatus.fromKey(it.status) }
    val isIncarnationLocked =
        isAfterEnd || incarnationStatus == SubmissionStatus.PENDING || incarnationStatus == SubmissionStatus.APPROVED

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
            userId = userId,
            weekNumber = dialogState.weekNumber,
            today = today
        )
        AutoWeeklyQuizDialog(
            quiz = quiz,
            userId = userId,
            quizState = userQuizState,
            onSubmitResult = { weekNum, correct, total, points, attemptNum, timedOut, onDone ->
                onSubmitAutoQuiz(weekNum, correct, total, points, attemptNum, timedOut, "task_weekly_exam_incarnation", onDone)
            },
            onRequestRetry = { weekNum, reason, onDone ->
                onRequestQuizRetry(weekNum, reason, "task_weekly_exam_incarnation", onDone)
            },
            onDismiss = { activeAutoQuiz = null }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Slim Executive Header Banner
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(MidnightTealDark, MidnightTeal, MidnightTealDark)
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Book,
                                        contentDescription = "خطة القراءة",
                                        tint = BrightGold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "خطة القراءة والمسابقة الأسبوعية",
                                        fontSize = 11.sp,
                                        color = BrightGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "الكتاب المقدس وكتاب «في تجسد الكلمة»",
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 19.sp,
                                    lineHeight = 24.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "للقديس أثناسيوس الرسولي • 30 نوفمبر 2026 – 5 يناير 2027 (5 أسابيع)",
                                    fontSize = 10.5.sp,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = WarmGold,
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MidnightTealDark,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = activeSyllabus.shortLabelAr,
                                        fontSize = 10.5.sp,
                                        color = MidnightTealDark,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Text(
                                    text = if (officialChapter.isBeforeChallenge) {
                                        "بداية الخطة: ${officialChapter.shortLabelAr}"
                                    } else {
                                        "📖 ورد اليوم: ${officialChapter.fullLabelAr}"
                                    },
                                    fontSize = 11.sp,
                                    color = BrightGold,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (isQuizToday) {
                                Surface(
                                    color = NativityBurgundy,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "المسابقة اليوم 🎯",
                                        fontSize = 10.5.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Interactive 5-Week Selector Pill Bar
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        OfficialReadingPlan.weeks.forEach { week ->
                            val isSelected = week.weekNumber == selectedWeek
                            val isCurrent = week.weekNumber == activeWeekNum
                            val wEnabled = enabledQuizWeeks.contains(week.weekNumber)
                            val wState = AutoContentBank.getUserAutoQuizState(
                                context = context,
                                submissions = uiState.userSubmissions,
                                userId = userId,
                                weekNumber = week.weekNumber,
                                today = today
                            )

                            Surface(
                                color = when {
                                    isSelected -> MidnightTeal
                                    isCurrent -> if (isDark) WarmGold.copy(alpha = 0.2f) else PendingAmberBg
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = if (!isSelected && isCurrent) {
                                    BorderStroke(1.dp, WarmGold.copy(alpha = 0.7f))
                                } else null,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedWeek = week.weekNumber }
                                    .testTag("reading_plan_week_tab_${week.weekNumber}")
                            ) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 7.dp, horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "أسبوع ${week.weekNumber}",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isSelected) BrightGold else accentTeal,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = when {
                                                isCurrent -> "الحالي ✨"
                                                wState.isApproved -> "تم ✓"
                                                wEnabled -> "مفتوحة"
                                                else -> "مقرر"
                                            },
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSelected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    if (wState.isApproved || wState.isPending || wEnabled) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(4.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        wState.isApproved -> ApprovedEmerald
                                                        wState.isPending -> WarmGold
                                                        else -> NativityBurgundy
                                                    }
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Unified Compact Selected-Week Workspace Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.4.dp, WarmGold.copy(alpha = 0.72f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Selected Week Title Row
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
                                    Text(
                                        text = selectedSyllabus.titleAr,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = accentTeal,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    if (isViewingActiveWeek) {
                                        Surface(
                                            color = WarmGold.copy(alpha = 0.22f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "الحالي النشط ✨",
                                                fontSize = 10.sp,
                                                color = accentTeal,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = null,
                                        tint = WarmGold,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = selectedSyllabus.dateRangeAr,
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (!isViewingActiveWeek) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { selectedWeek = activeWeekNum }
                                ) {
                                    Text(
                                        text = "للأسبوع الحالي",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accentTeal,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                        // Bible Box (Compact)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(0.8.dp, accentTeal.copy(alpha = 0.16f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "📖 الكتاب المقدس",
                                    fontSize = 11.sp,
                                    color = accentTeal,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = selectedSyllabus.bibleTitleAr,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = selectedSyllabus.bibleDetailAr,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Patristic Book Box + Compact Inline Action Row (only live-loggable on current week)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDark) WarmGold.copy(alpha = 0.14f) else PendingAmberBg.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "📚 كتاب «في تجسد الكلمة» — القديس أثناسيوس الرسولي",
                                    fontSize = 11.sp,
                                    color = if (isDark) BrightGold else WarmGold,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = selectedSyllabus.patristicTitleAr,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = selectedSyllabus.patristicDetailAr,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (isViewingActiveWeek && incarnationTask != null) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        color = WarmGold.copy(alpha = 0.25f)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (incarnationStatus != null) {
                                            StatusBadge(status = incarnationStatus)
                                        } else {
                                            Text(
                                                text = "+${incarnationTask.points} نقطة",
                                                fontSize = 11.5.sp,
                                                color = if (isDark) BrightGold else WarmGold,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                if (isAfterEnd) return@Button
                                                if (incarnationStatus == SubmissionStatus.APPROVED || incarnationStatus == SubmissionStatus.PENDING) {
                                                    onFeedback(
                                                        FastCalendar.lockedTaskNoticeAr(
                                                            TaskFrequency.WEEKLY,
                                                            incarnationStatus,
                                                            today
                                                        )
                                                    )
                                                } else {
                                                    sheetInitialNote =
                                                        "أتممت قراءة ورد ${selectedSyllabus.titleAr} من كتاب في تجسد الكلمة (${selectedSyllabus.patristicTitleAr} • ${selectedSyllabus.patristicDetailAr})"
                                                    selectedTaskForSheet = incarnationTask
                                                }
                                            },
                                            enabled = !isAfterEnd,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isIncarnationLocked) MaterialTheme.colorScheme.surfaceVariant else MidnightTeal,
                                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                                            ),
                                            border = if (isIncarnationLocked && !isAfterEnd) {
                                                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                            } else null,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .heightIn(min = 36.dp)
                                                .testTag("plan_log_incarnation_button")
                                        ) {
                                            Text(
                                                text = when (incarnationStatus) {
                                                    SubmissionStatus.APPROVED, SubmissionStatus.PENDING ->
                                                        FastCalendar.lockedButtonLabelAr(TaskFrequency.WEEKLY, incarnationStatus)
                                                    else -> "تسجيل القراءة"
                                                },
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isIncarnationLocked) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Weekly Quiz Box
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = NativityBurgundy.copy(alpha = if (isDark) 0.18f else 0.07f),
                            border = BorderStroke(1.dp, accentBurgundy.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.EmojiEvents,
                                            contentDescription = null,
                                            tint = accentBurgundy,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "${selectedQuizData.titleAr} • ${selectedSyllabus.quizDateAr}",
                                            fontSize = 12.sp,
                                            color = accentBurgundy,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        color = NativityBurgundy,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "${selectedQuizData.totalItems} س • 45 د",
                                            fontSize = 10.sp,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = if (selectedQuizState.requiresAdminRetryApproval) {
                                        "${selectedQuizData.subtitleAr} • محاولتان فقط (الثانية بموافقة الأدمن)."
                                    } else {
                                        "${selectedQuizData.subtitleAr} • حتى ${selectedQuizState.maxAttempts} محاولات وتُحسب أعلى درجة."
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (isSelectedWeekQuizEnabled && !selectedQuizState.isApproved) {
                                    Surface(
                                        color = if (isDark) PendingAmber.copy(alpha = 0.16f) else PendingAmberBg,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(0.9.dp, PendingAmber.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "⚠️ تنبيه: 45 دقيقة بدون Refresh أو إغلاق التطبيق، يُفضَّل لابتوب/كمبيوتر، ويمكن الاستعانة بالإنجيل والكتاب من خارج الجهاز." +
                                                if (selectedQuizState.requiresAdminRetryApproval) {
                                                    " (المحاولة الثانية بموافقة الأدمن بعد توضيح السبب)."
                                                } else "",
                                            fontSize = 10.5.sp,
                                            lineHeight = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }

                                when {
                                    selectedQuizState.isApproved -> {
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
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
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
                                                        text = "معتمدة: ${selectedQuizState.bestPoints ?: 0}/${selectedQuizData.maxPoints}",
                                                        fontSize = 11.sp,
                                                        color = ApprovedEmerald,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                            if (selectedQuizState.canReviewAnswers) {
                                                Button(
                                                    onClick = { activeAutoQuiz = PlanAutoQuizState(weekNumber = selectedWeek) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("plan_review_auto_quiz_w$selectedWeek")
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
                                                        fontSize = 11.sp,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            } else {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surface,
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
                                                            fontSize = 10.5.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    isSelectedWeekQuizEnabled -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (selectedQuizState.isPending) {
                                                Surface(
                                                    color = if (isDark) PendingAmber.copy(alpha = 0.2f) else PendingAmberBg,
                                                    shape = RoundedCornerShape(9.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.HourglassTop,
                                                            contentDescription = null,
                                                            tint = if (isDark) BrightGold else PendingAmber,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = "بانتظار الاعتماد • الأعلى: ${selectedQuizState.bestPoints ?: 0}/${selectedQuizData.maxPoints} (محاولة ${selectedQuizState.attemptsUsed}/${selectedQuizState.maxAttempts})",
                                                            fontSize = 10.5.sp,
                                                            color = if (isDark) BrightGold else PendingAmber,
                                                            fontWeight = FontWeight.ExtraBold
                                                        )
                                                    }
                                                }
                                            }
                                            if (selectedQuizState.retryApprovedByAdmin && selectedQuizState.canAttempt) {
                                                val approvalHeader = if (selectedQuizState.maxAttempts <= 2) {
                                                    "🔓 تمت موافقة الأدمن على فتح المحاولة الثانية"
                                                } else {
                                                    "🔓 تمت موافقة الأدمن على محاولة إضافية (حتى ${selectedQuizState.maxAttempts} محاولات)"
                                                }
                                                Text(
                                                    text = approvalHeader +
                                                        (selectedQuizState.retryApprovalReason?.let { " («$it»)" } ?: ""),
                                                    fontSize = 10.5.sp,
                                                    color = ApprovedEmerald,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            if (selectedQuizState.needsAdminApprovalForRetry) {
                                                Text(
                                                    text = if (selectedQuizState.retryRequested) {
                                                        "⏳ تم إرسال طلب المحاولة الثانية للأدمن — بانتظار الموافقة"
                                                    } else {
                                                        "🔒 المحاولة الثانية تتطلب موافقة الأدمن بعد توضيح السبب"
                                                    },
                                                    fontSize = 10.5.sp,
                                                    color = accentBurgundy,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }

                                            when {
                                                selectedQuizState.canAttempt -> {
                                                    Button(
                                                        onClick = { activeAutoQuiz = PlanAutoQuizState(weekNumber = selectedWeek) },
                                                        enabled = !isAfterEnd,
                                                        colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy),
                                                        shape = RoundedCornerShape(11.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 42.dp)
                                                            .testTag(if (selectedQuizState.attemptsUsed > 0) "plan_retry_auto_quiz_button" else "plan_start_auto_quiz_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.PlayCircle,
                                                            contentDescription = null,
                                                            tint = BrightGold,
                                                            modifier = Modifier.size(17.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = when {
                                                                isAfterEnd -> "انتهت فترة التحدي"
                                                                selectedQuizState.retryApprovedByAdmin -> "ابدأ المحاولة ${selectedQuizState.attemptsUsed + 1} (${selectedQuizState.attemptsUsed + 1}/${selectedQuizState.maxAttempts})"
                                                                selectedQuizState.attemptsUsed > 0 -> "محاولة إضافية (${selectedQuizState.attemptsUsed + 1}/${selectedQuizState.maxAttempts})"
                                                                else -> "ابدأ ${selectedQuizData.titleAr} الآن (45 دقيقة)"
                                                            },
                                                            fontSize = 12.sp,
                                                            color = Color.White,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                selectedQuizState.needsAdminApprovalForRetry -> {
                                                    OutlinedButton(
                                                        onClick = { activeAutoQuiz = PlanAutoQuizState(weekNumber = selectedWeek) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.2.dp, accentBurgundy.copy(alpha = 0.6f)),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 42.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Lock,
                                                            contentDescription = null,
                                                            tint = accentBurgundy,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = if (selectedQuizState.retryRequested) {
                                                                "عرض حالة طلب المحاولة الثانية"
                                                            } else {
                                                                "طلب المحاولة الثانية من الأدمن"
                                                            },
                                                            fontSize = 11.5.sp,
                                                            color = accentBurgundy,
                                                            fontWeight = FontWeight.ExtraBold
                                                        )
                                                    }
                                                }
                                                else -> {
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.surface,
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
                                                                text = "استُخدمت الـ ${selectedQuizState.maxAttempts} محاولات — بانتظار اعتماد الأدمن",
                                                                fontSize = 11.sp,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Lock,
                                                    contentDescription = null,
                                                    tint = WarmGold,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "المسابقة مغلقة حالياً بانتظار تفعيلها من خدام التحدي",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
