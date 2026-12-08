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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Quiz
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
import androidx.compose.ui.unit.dp
import com.example.data.AutoContentBank
import com.example.data.ChallengeTask
import com.example.data.FastCalendar
import com.example.data.FastDate
import com.example.data.OfficialReadingPlan
import com.example.data.SubmissionStatus
import com.example.data.TaskFrequency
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
    val activeWeekNum = uiState.appConfig.activeWeek.coerceIn(1, 5)
    val activeSyllabus = remember(activeWeekNum) { OfficialReadingPlan.getSyllabusForWeek(activeWeekNum) }
    val enabledQuizWeeks = remember(uiState.appConfig.weeklyQuizQuestion) {
        OfficialReadingPlan.getEnabledQuizWeeks(uiState.appConfig)
    }
    val activeAutoQuizData = remember(activeWeekNum) {
        AutoContentBank.getAutoWeeklyQuiz(context, activeWeekNum)
    }
    val isActiveWeekQuizEnabled = enabledQuizWeeks.contains(activeWeekNum)
    val activeWeekQuizState = AutoContentBank.getUserAutoQuizState(
        context = context,
        submissions = uiState.userSubmissions,
        userId = userId,
        weekNumber = activeWeekNum,
        today = today
    )

    var expandedWeek by remember(activeWeekNum) { mutableIntStateOf(activeWeekNum) }
    var selectedTaskForSheet by remember { mutableStateOf<ChallengeTask?>(null) }
    var sheetInitialNote by remember { mutableStateOf("") }
    var activeAutoQuiz by remember { mutableStateOf<PlanAutoQuizState?>(null) }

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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Banner
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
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
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Book,
                                contentDescription = "خطة القراءة",
                                tint = BrightGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "خطة القراءة والمسابقة الأسبوعية",
                                style = MaterialTheme.typography.labelLarge,
                                color = BrightGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "الكتاب المقدس وكتاب «في تجسد الكلمة»",
                            fontFamily = AmiriFontFamily,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "للقديس أثناسيوس الرسولي • الإثنين 30 نوفمبر 2026 حتى الثلاثاء 5 يناير 2027 (37 يوماً / 5 أسابيع)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (officialChapter.isBeforeChallenge) {
                                        "بداية الخطة: ${officialChapter.shortLabelAr}"
                                    } else {
                                        "ورد اليوم: ${officialChapter.shortLabelAr}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BrightGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                color = WarmGold,
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MidnightTealDark,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = activeSyllabus.shortLabelAr,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MidnightTealDark,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Active Week Featured Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.8.dp, WarmGold),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    color = WarmGold.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "المقرر الحالي النشط ✨",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MidnightTeal,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = activeSyllabus.titleAr,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MidnightTeal,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = null,
                                        tint = WarmGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = activeSyllabus.dateRangeAr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (isQuizToday) {
                                Surface(
                                    color = NativityBurgundy,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = "موعد المسابقة اليوم! 🎯",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        // Bible Box
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "📖 الكتاب المقدس",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MidnightTeal,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = activeSyllabus.bibleTitleAr,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = activeSyllabus.bibleDetailAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Patristic Book Box + Quick Log Button
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = PendingAmberBg.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "📚 كتاب «في تجسد الكلمة» — القديس أثناسيوس الرسولي",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarmGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = activeSyllabus.patristicTitleAr,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = activeSyllabus.patristicDetailAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (incarnationTask != null) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        color = WarmGold.copy(alpha = 0.25f)
                                    )
                                    if (incarnationStatus == SubmissionStatus.APPROVED || incarnationStatus == SubmissionStatus.PENDING) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = FastCalendar.lockedTaskBannerAr(
                                                    TaskFrequency.WEEKLY,
                                                    incarnationStatus,
                                                    today
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = accentTeal,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (incarnationStatus != null) {
                                            StatusBadge(status = incarnationStatus)
                                        } else {
                                            Text(
                                                text = "+${incarnationTask.points} نقطة أسبوعياً",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = WarmGold,
                                                fontWeight = FontWeight.Bold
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
                                                        "أتممت قراءة ورد ${activeSyllabus.titleAr} من كتاب في تجسد الكلمة (${activeSyllabus.patristicTitleAr} • ${activeSyllabus.patristicDetailAr})"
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
                                            } else {
                                                null
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("plan_log_incarnation_button")
                                        ) {
                                            Text(
                                                text = when (incarnationStatus) {
                                                    SubmissionStatus.APPROVED, SubmissionStatus.PENDING ->
                                                        FastCalendar.lockedButtonLabelAr(TaskFrequency.WEEKLY, incarnationStatus)
                                                    else -> "تسجيل قراءة الكتاب"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isIncarnationLocked) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Automatic Weekly Quiz Box
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = NativityBurgundy.copy(alpha = if (isDark) 0.2f else 0.08f),
                            border = BorderStroke(1.dp, accentBurgundy.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                        Icon(
                                            imageVector = Icons.Filled.EmojiEvents,
                                            contentDescription = null,
                                            tint = accentBurgundy,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "${activeAutoQuizData.titleAr} • ${activeSyllabus.quizDateAr}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = accentBurgundy,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Surface(
                                        color = NativityBurgundy,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "${activeAutoQuizData.totalItems} سؤال • ${activeAutoQuizData.maxPoints} نقطة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = if (activeWeekQuizState.requiresAdminRetryApproval) {
                                        "${activeAutoQuizData.subtitleAr} — 50 اختيار + 50 صح وخطأ (45 دقيقة • محاولتان فقط والثانية بموافقة الأدمن بعد توضيح السبب)."
                                    } else {
                                        "${activeAutoQuizData.subtitleAr} — 50 اختيار + 50 صح وخطأ (45 دقيقة • ${activeWeekQuizState.maxAttempts} محاولات بحد أقصى • تُحسب أعلى درجة بعد اعتماد الأدمن)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (isActiveWeekQuizEnabled && !activeWeekQuizState.isApproved) {
                                    Surface(
                                        color = if (isDark) PendingAmber.copy(alpha = 0.16f) else PendingAmberBg,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "⚠️ تنبيه: مدة الامتحان 45 دقيقة فقط من الضغط على «ابدأ» — لا تعمل Refresh ولا تغلق التطبيق. يُفضَّل الدخول من لابتوب أو كمبيوتر، ويمكن الاستعانة بالإنجيل وكتاب «في تجسد الكلمة» من خارج الجهاز." +
                                                if (activeWeekQuizState.requiresAdminRetryApproval) {
                                                    "\n🔒 من الأسبوع الثاني: محاولتان فقط (2)، والمحاولة الثانية لا تُفتح إلا بموافقة الأدمن بعد توضيح سبب الإعادة."
                                                } else {
                                                    ""
                                                },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                when {
                                    activeWeekQuizState.isApproved -> {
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
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = null,
                                                        tint = ApprovedEmerald,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Text(
                                                        text = "معتمدة: ${activeWeekQuizState.bestPoints ?: 0} / ${activeAutoQuizData.maxPoints} نقطة",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = ApprovedEmerald,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    activeAutoQuiz = PlanAutoQuizState(weekNumber = activeWeekNum)
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.45f)),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Visibility,
                                                    contentDescription = null,
                                                    tint = accentTeal,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "مراجعة الإجابات",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accentTeal,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    isActiveWeekQuizEnabled -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (activeWeekQuizState.isPending) {
                                                Surface(
                                                    color = if (isDark) PendingAmber.copy(alpha = 0.2f) else PendingAmberBg,
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                                                            text = "بانتظار اعتماد الأدمن • أعلى نتيجة: ${activeWeekQuizState.bestPoints ?: 0}/${activeAutoQuizData.maxPoints} (محاولة ${activeWeekQuizState.attemptsUsed}/${activeWeekQuizState.maxAttempts})",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (isDark) BrightGold else PendingAmber,
                                                            fontWeight = FontWeight.ExtraBold
                                                        )
                                                    }
                                                }
                                            }
                                            if (activeWeekQuizState.retryApprovedByAdmin && activeWeekQuizState.canAttempt) {
                                                Surface(
                                                    color = if (isDark) ApprovedEmerald.copy(alpha = 0.2f) else ApprovedEmeraldBg,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, ApprovedEmerald.copy(alpha = 0.55f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "🔓 تمت موافقة الأدمن على فتح المحاولة الثانية" +
                                                            (activeWeekQuizState.retryApprovalReason?.let { " — السبب: «$it»" } ?: ""),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = ApprovedEmerald,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                            if (activeWeekQuizState.needsAdminApprovalForRetry) {
                                                Surface(
                                                    color = if (isDark) PendingAmber.copy(alpha = 0.16f) else PendingAmberBg,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.5f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = if (activeWeekQuizState.retryRequested) {
                                                            "⏳ تم إرسال طلب المحاولة الثانية للأدمن — بانتظار الموافقة"
                                                        } else {
                                                            "🔒 المحاولة الثانية مغلقة — تتطلب موافقة الأدمن بعد توضيح السبب"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                            when {
                                                activeWeekQuizState.canAttempt -> {
                                                    Button(
                                                        onClick = {
                                                            activeAutoQuiz = PlanAutoQuizState(weekNumber = activeWeekNum)
                                                        },
                                                        enabled = !isAfterEnd,
                                                        colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy),
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                            .testTag(if (activeWeekQuizState.attemptsUsed > 0) "plan_retry_auto_quiz_button" else "plan_start_auto_quiz_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.PlayCircle,
                                                            contentDescription = null,
                                                            tint = BrightGold,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = when {
                                                                isAfterEnd -> "انتهت فترة التحدي"
                                                                activeWeekQuizState.retryApprovedByAdmin -> "ابدأ المحاولة الثانية (بموافقة الأدمن • 2/${activeWeekQuizState.maxAttempts})"
                                                                activeWeekQuizState.attemptsUsed > 0 -> "محاولة جديدة (${activeWeekQuizState.attemptsUsed + 1}/${activeWeekQuizState.maxAttempts}) لتحسين النتيجة"
                                                                activeWeekQuizState.requiresAdminRetryApproval -> "ابدأ ${activeAutoQuizData.titleAr} (45 د • محاولتان)"
                                                                else -> "ابدأ ${activeAutoQuizData.titleAr} (100 سؤال • 45 دقيقة)"
                                                            },
                                                            color = Color.White,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                activeWeekQuizState.needsAdminApprovalForRetry -> {
                                                    OutlinedButton(
                                                        onClick = {
                                                            activeAutoQuiz = PlanAutoQuizState(weekNumber = activeWeekNum)
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        border = BorderStroke(1.2.dp, accentBurgundy.copy(alpha = 0.6f)),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Lock,
                                                            contentDescription = null,
                                                            tint = accentBurgundy,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = if (activeWeekQuizState.retryRequested) {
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
                                                    OutlinedButton(
                                                        onClick = {
                                                            activeAutoQuiz = PlanAutoQuizState(weekNumber = activeWeekNum)
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.45f)),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Visibility,
                                                            contentDescription = null,
                                                            tint = accentTeal,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = "مراجعة الإجابات الصحيحة (${activeWeekQuizState.maxAttempts}/${activeWeekQuizState.maxAttempts})",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = accentTeal,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Lock,
                                                    contentDescription = null,
                                                    tint = WarmGold,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "بانتظار تفعيل هذه المسابقة من خدام التحدي",
                                                    style = MaterialTheme.typography.labelSmall,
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

            // Section Title for All 5 Weeks
            item {
                Text(
                    text = "جدول الأسابيع الخمسة بالكامل (30 نوفمبر – 5 يناير)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MidnightTeal,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            items(OfficialReadingPlan.weeks, key = { it.weekNumber }) { week ->
                val isActive = week.weekNumber == activeWeekNum
                val isOpen = expandedWeek == week.weekNumber
                val weekQuiz = remember(week.weekNumber) {
                    AutoContentBank.getAutoWeeklyQuiz(context, week.weekNumber)
                }
                val isWeekQuizEnabled = enabledQuizWeeks.contains(week.weekNumber)
                val weekQuizState = AutoContentBank.getUserAutoQuizState(
                    context = context,
                    submissions = uiState.userSubmissions,
                    userId = userId,
                    weekNumber = week.weekNumber,
                    today = today
                )

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        if (isActive) 1.5.dp else 1.dp,
                        if (isActive) WarmGold else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedWeek = if (isOpen) 0 else week.weekNumber }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isActive) WarmGold else accentTeal.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${week.weekNumber}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isActive) MidnightTealDark else accentTeal,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = week.titleAr,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isActive) {
                                        Surface(
                                            color = MidnightTeal,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "الحالي",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BrightGold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (weekQuizState.isApproved) {
                                        Surface(
                                            color = if (isDark) ApprovedEmerald.copy(alpha = 0.2f) else ApprovedEmeraldBg,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "${weekQuizState.bestPoints ?: 0}/200 ✓",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ApprovedEmerald,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (weekQuizState.isPending) {
                                        Surface(
                                            color = if (isDark) PendingAmber.copy(alpha = 0.2f) else PendingAmberBg,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "${weekQuizState.bestPoints ?: 0}/200 ⏳",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isDark) BrightGold else PendingAmber,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (isWeekQuizEnabled) {
                                        Surface(
                                            color = accentBurgundy.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "مفعّلة ✨",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accentBurgundy,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = week.dateRangeAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (isOpen) "إخفاء ▲" else "التفاصيل ▼",
                                style = MaterialTheme.typography.labelMedium,
                                color = accentTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (isOpen) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = accentTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "الكتاب المقدس: ${week.bibleTitleAr} — ${week.bibleDetailAr}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Book,
                                        contentDescription = null,
                                        tint = WarmGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "كتاب «في تجسد الكلمة»: ${week.patristicTitleAr} (${week.patristicDetailAr})",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Quiz,
                                        contentDescription = null,
                                        tint = accentBurgundy,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${week.quizTitleAr}: ${week.quizDateAr} (${weekQuiz.totalItems} سؤال • ${weekQuiz.maxPoints} نقطة)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = accentBurgundy,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                when {
                                    weekQuizState.isApproved -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "نتيجتك المعتمدة: ${weekQuizState.bestPoints ?: 0} / ${weekQuiz.maxPoints} نقطة ✅",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ApprovedEmerald,
                                                fontWeight = FontWeight.Bold
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    activeAutoQuiz = PlanAutoQuizState(weekNumber = week.weekNumber)
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.45f)),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = "مراجعة الإجابات",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accentTeal,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    isWeekQuizEnabled -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (weekQuizState.isPending) {
                                                Text(
                                                    text = "بانتظار اعتماد الأدمن • أعلى نتيجة: ${weekQuizState.bestPoints ?: 0}/${weekQuiz.maxPoints} نقطة (محاولة ${weekQuizState.attemptsUsed}/${weekQuizState.maxAttempts})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isDark) BrightGold else PendingAmber,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            if (weekQuizState.retryApprovedByAdmin && weekQuizState.canAttempt) {
                                                Text(
                                                    text = "🔓 المحاولة الثانية مفتوحة بموافقة الأدمن" +
                                                        (weekQuizState.retryApprovalReason?.let { " («$it»)" } ?: ""),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ApprovedEmerald,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            if (weekQuizState.needsAdminApprovalForRetry) {
                                                Text(
                                                    text = if (weekQuizState.retryRequested) {
                                                        "⏳ تم إرسال طلب المحاولة الثانية للأدمن — بانتظار الموافقة"
                                                    } else {
                                                        "🔒 المحاولة الثانية مغلقة — تتطلب موافقة الأدمن بعد توضيح السبب"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accentBurgundy,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            when {
                                                weekQuizState.canAttempt -> {
                                                    Button(
                                                        onClick = {
                                                            activeAutoQuiz = PlanAutoQuizState(weekNumber = week.weekNumber)
                                                        },
                                                        enabled = !isAfterEnd,
                                                        colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy),
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.PlayCircle,
                                                            contentDescription = null,
                                                            tint = BrightGold,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = when {
                                                                weekQuizState.retryApprovedByAdmin -> "ابدأ المحاولة الثانية (2/${weekQuizState.maxAttempts})"
                                                                weekQuizState.attemptsUsed > 0 -> "محاولة جديدة (${weekQuizState.attemptsUsed + 1}/${weekQuizState.maxAttempts}) • 45 دقيقة"
                                                                weekQuizState.requiresAdminRetryApproval -> "ابدأ ${weekQuiz.titleAr} (45 د • محاولتان)"
                                                                else -> "ابدأ ${weekQuiz.titleAr} الآن (${weekQuiz.totalItems} سؤال • 45 دقيقة)"
                                                            },
                                                            color = Color.White,
                                                            style = MaterialTheme.typography.labelMedium
                                                        )
                                                    }
                                                }
                                                weekQuizState.needsAdminApprovalForRetry -> {
                                                    OutlinedButton(
                                                        onClick = {
                                                            activeAutoQuiz = PlanAutoQuizState(weekNumber = week.weekNumber)
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.2.dp, accentBurgundy.copy(alpha = 0.6f)),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Lock,
                                                            contentDescription = null,
                                                            tint = accentBurgundy,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = if (weekQuizState.retryRequested) {
                                                                "عرض حالة طلب المحاولة الثانية"
                                                            } else {
                                                                "طلب المحاولة الثانية من الأدمن"
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = accentBurgundy,
                                                            fontWeight = FontWeight.ExtraBold
                                                        )
                                                    }
                                                }
                                                else -> {
                                                    OutlinedButton(
                                                        onClick = {
                                                            activeAutoQuiz = PlanAutoQuizState(weekNumber = week.weekNumber)
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.45f)),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            text = "مراجعة الإجابات الصحيحة (${weekQuizState.maxAttempts}/${weekQuizState.maxAttempts})",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = accentTeal,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = null,
                                                tint = WarmGold,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "المسابقة مغلقة حالياً بانتظار التفعيل من خدام التحدي",
                                                style = MaterialTheme.typography.labelSmall,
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
