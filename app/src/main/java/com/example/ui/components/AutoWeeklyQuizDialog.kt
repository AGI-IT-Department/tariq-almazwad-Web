package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AutoContentBank
import com.example.data.AutoQuizDraft
import com.example.data.AutoQuizGradeResult
import com.example.data.AutoWeeklyQuiz
import com.example.data.FastDate
import com.example.data.UserAutoQuizState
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
import kotlinx.coroutines.delay

private enum class AutoQuizSectionTab(val labelAr: String) {
    MCQ("اختيار من متعدد"),
    TF("صح وخطأ")
}

private enum class AutoQuizPhase {
    BRIEFING,
    ACTIVE,
    SUBMITTED,
    REVIEW,
    LOCKED_RETRY
}

private val ARABIC_LETTERS = listOf("أ", "ب", "ج", "د")

private val RETRY_REASON_QUICK_CHIPS = listOf(
    "فصل الإنترنت أثناء الحل",
    "إغلاق التطبيق أو Refresh بالخطأ",
    "مشكلة تقنية في الجهاز",
    "ظرف طارئ أثناء الامتحان"
)

@Composable
fun AutoWeeklyQuizDialog(
    quiz: AutoWeeklyQuiz,
    userId: String,
    adminPreview: Boolean = false,
    reviewParticipantName: String? = null,
    reviewSubmissionNote: String? = null,
    quizState: UserAutoQuizState? = null,
    completedPoints: Int? = null,
    onSubmitResult: ((
        weekNumber: Int,
        correctCount: Int,
        totalItems: Int,
        earnedPoints: Int,
        attemptNumber: Int,
        timedOut: Boolean,
        onDone: (Boolean) -> Unit
    ) -> Unit)? = null,
    onRequestRetry: ((
        weekNumber: Int,
        reason: String,
        onDone: (Boolean) -> Unit
    ) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val today = remember { FastDate.today() }

    val resolvedState = quizState ?: remember(quiz.weekNumber, userId, completedPoints) {
        val local = AutoContentBank.loadAttempts(context, userId, quiz.weekNumber, today)
        val maxAttempts = AutoContentBank.getMaxQuizAttempts(quiz.weekNumber)
        val requiresAdminGate = AutoContentBank.requiresAdminRetryApproval(quiz.weekNumber)
        val isApproved = completedPoints != null
        val used = if (isApproved) maxOf(1, local.attemptsUsed) else local.attemptsUsed
        val rem = if (isApproved) 0 else (maxAttempts - used).coerceAtLeast(0)
        val needsAdminApproval = requiresAdminGate && !isApproved && used >= 1 && rem > 0
        UserAutoQuizState(
            submission = null,
            maxAttempts = maxAttempts,
            requiresAdminRetryApproval = requiresAdminGate,
            attemptsUsed = used,
            remainingAttempts = rem,
            bestPoints = completedPoints ?: if (local.scores.isNotEmpty()) local.bestPoints else null,
            scores = local.scores,
            isApproved = isApproved,
            isPending = false,
            retryRequested = false,
            retryRequestReason = null,
            retryApprovedByAdmin = false,
            retryApprovalReason = null,
            needsAdminApprovalForRetry = needsAdminApproval,
            canAttempt = !isApproved && rem > 0 && !needsAdminApproval,
            reviewAllowedByAdmin = false,
            canReviewAnswers = false
        )
    }

    val maxAttempts = resolvedState.maxAttempts
    val needsAdminGate = resolvedState.requiresAdminRetryApproval

    var localAttemptsUsed by remember(quiz.weekNumber, userId) {
        mutableIntStateOf(resolvedState.attemptsUsed)
    }
    var localBestPoints by remember(quiz.weekNumber, userId) {
        mutableStateOf(resolvedState.bestPoints)
    }
    var localScores by remember(quiz.weekNumber, userId) {
        mutableStateOf(resolvedState.scores)
    }

    LaunchedEffect(resolvedState) {
        if (resolvedState.attemptsUsed > localAttemptsUsed) {
            localAttemptsUsed = resolvedState.attemptsUsed
        }
        val remoteBest = resolvedState.bestPoints
        if (remoteBest != null && (localBestPoints == null || remoteBest > (localBestPoints ?: 0))) {
            localBestPoints = remoteBest
        }
        if (resolvedState.scores.size > localScores.size) {
            localScores = resolvedState.scores
        }
    }

    val effectiveRemaining = if (resolvedState.isApproved) {
        0
    } else {
        (maxAttempts - localAttemptsUsed).coerceAtLeast(0)
    }

    val initialCanReview = adminPreview || resolvedState.canReviewAnswers
    val initialReviewDraft = remember(quiz.weekNumber, userId, reviewSubmissionNote, resolvedState.submission?.note, initialCanReview) {
        val noteSource = reviewSubmissionNote ?: resolvedState.submission?.note
        AutoContentBank.parseAutoQuizAnswersFromNote(quiz, noteSource)
            ?: if (!adminPreview && initialCanReview && userId.isNotBlank()) {
                AutoContentBank.loadDraft(context, userId, quiz.weekNumber)
            } else {
                AutoQuizDraft()
            }
    }

    var phase by remember(quiz.weekNumber, userId, adminPreview) {
        mutableStateOf(
            when {
                initialCanReview -> AutoQuizPhase.REVIEW
                resolvedState.needsAdminApprovalForRetry -> AutoQuizPhase.LOCKED_RETRY
                else -> AutoQuizPhase.BRIEFING
            }
        )
    }

    var ackChecked by remember { mutableStateOf(false) }
    var section by remember { mutableStateOf(AutoQuizSectionTab.MCQ) }
    var onlyUnanswered by remember { mutableStateOf(false) }
    var reviewFilter by remember { mutableStateOf("all") } // "all" | "wrong" | "correct"
    var draft by remember(quiz.weekNumber, userId, initialReviewDraft) {
        mutableStateOf(if (initialCanReview) initialReviewDraft else AutoQuizDraft())
    }
    var activeAttemptNumber by remember { mutableIntStateOf((localAttemptsUsed + 1).coerceAtMost(maxAttempts)) }
    var endsAtMs by remember { mutableLongStateOf(0L) }
    var remainingSeconds by remember { mutableIntStateOf(AutoContentBank.QUIZ_DURATION_SECONDS) }
    var hasAutoSubmitted by remember { mutableStateOf(false) }
    var wasTimedOut by remember { mutableStateOf(false) }
    var submittedResult by remember { mutableStateOf<AutoQuizGradeResult?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var showIncompleteConfirm by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }

    var retryReason by remember(quiz.weekNumber, userId) {
        mutableStateOf(resolvedState.retryRequestReason.orEmpty())
    }
    var isSendingRetryRequest by remember { mutableStateOf(false) }
    var retryRequestedLocal by remember(quiz.weekNumber, userId) {
        mutableStateOf(resolvedState.retryRequested)
    }
    var retryReasonSentLocal by remember(quiz.weekNumber, userId) {
        mutableStateOf(resolvedState.retryRequestReason)
    }
    var editingRetryRequest by remember { mutableStateOf(false) }

    val effectiveRetryRequested = retryRequestedLocal || resolvedState.retryRequested
    val effectiveRetryReason = retryReasonSentLocal ?: resolvedState.retryRequestReason

    val showAnswers = phase == AutoQuizPhase.REVIEW

    val mcqAnswered = remember(draft.mcqAnswers, quiz.mcq) {
        quiz.mcq.count { draft.mcqAnswers.containsKey(it.id) }
    }
    val tfAnswered = remember(draft.tfAnswers, quiz.tf) {
        quiz.tf.count { draft.tfAnswers.containsKey(it.id) }
    }
    val totalItems = quiz.mcq.size + quiz.tf.size
    val totalAnswered = mcqAnswered + tfAnswered
    val progressFraction = if (totalItems > 0) totalAnswered.toFloat() / totalItems.toFloat() else 0f

    fun startNewAttempt() {
        if (effectiveRemaining <= 0) return
        val updated = AutoContentBank.recordAttemptStart(
            context = context,
            userId = userId,
            weekNumber = quiz.weekNumber,
            knownRemoteAttempts = localAttemptsUsed,
            today = today,
            effectiveMaxAttempts = maxAttempts
        )
        AutoContentBank.clearDraft(context, userId, quiz.weekNumber)
        localAttemptsUsed = updated.attemptsUsed
        activeAttemptNumber = updated.attemptsUsed
        draft = AutoQuizDraft()
        section = AutoQuizSectionTab.MCQ
        onlyUnanswered = false
        submittedResult = null
        wasTimedOut = false
        hasAutoSubmitted = false
        endsAtMs = System.currentTimeMillis() + AutoContentBank.QUIZ_DURATION_SECONDS * 1000L
        remainingSeconds = AutoContentBank.QUIZ_DURATION_SECONDS
        phase = AutoQuizPhase.ACTIVE
    }

    fun finalizeSubmit(timedOut: Boolean) {
        val submitCb = onSubmitResult ?: return
        if (isSubmitting) return
        isSubmitting = true
        submitError = null
        showIncompleteConfirm = false
        showExitConfirm = false
        wasTimedOut = timedOut
        AutoContentBank.saveDraft(context, userId, quiz.weekNumber, draft)
        val grade = AutoContentBank.gradeAutoQuiz(quiz, draft)
        submitCb(
            quiz.weekNumber,
            grade.correctCount,
            grade.totalItems,
            grade.earnedPoints,
            activeAttemptNumber,
            timedOut
        ) { ok ->
            isSubmitting = false
            if (ok) {
                submitError = null
                val updatedBest = maxOf(localBestPoints ?: 0, grade.earnedPoints)
                localBestPoints = updatedBest
                localScores = (localScores + grade.earnedPoints).takeLast(maxAttempts)
                submittedResult = grade
                phase = AutoQuizPhase.SUBMITTED
            } else {
                submitError = "تعذّر إرسال إجاباتك الآن — تأكد من الاتصال بالإنترنت واضغط «إعادة محاولة الإرسال» (إجاباتك محفوظة)."
            }
        }
    }

    // Wall-clock 45-minute countdown during ACTIVE phase
    LaunchedEffect(phase, endsAtMs) {
        if (phase != AutoQuizPhase.ACTIVE || endsAtMs <= 0L) return@LaunchedEffect
        while (true) {
            val secsLeft = ((endsAtMs - System.currentTimeMillis() + 999L) / 1000L)
                .toInt()
                .coerceAtLeast(0)
            remainingSeconds = secsLeft
            if (secsLeft <= 0) {
                if (!hasAutoSubmitted) {
                    hasAutoSubmitted = true
                    finalizeSubmit(timedOut = true)
                }
                break
            }
            delay(500L)
        }
    }

    // Persist draft while active in case of transient UI recomposition
    LaunchedEffect(draft, phase) {
        if (phase == AutoQuizPhase.ACTIVE && userId.isNotBlank()) {
            AutoContentBank.saveDraft(context, userId, quiz.weekNumber, draft)
        }
    }

    fun handleRequestClose() {
        if (phase == AutoQuizPhase.ACTIVE) {
            showExitConfirm = true
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = { handleRequestClose() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = phase != AutoQuizPhase.ACTIVE,
            dismissOnClickOutside = false
        )
    ) {
        BackHandler(enabled = phase == AutoQuizPhase.ACTIVE) {
            showExitConfirm = true
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Compact Sticky Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(MidnightTealDark, MidnightTeal)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    if (phase == AutoQuizPhase.ACTIVE || phase == AutoQuizPhase.REVIEW) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Single compact title + attempt/score + timer + close row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = quiz.titleAr,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )

                                when {
                                    adminPreview -> {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = Color.White.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "معاينة",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    phase == AutoQuizPhase.ACTIVE -> {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = Color.White.copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = "$activeAttemptNumber/$maxAttempts",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BrightGold,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    resolvedState.isApproved -> {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = ApprovedEmerald.copy(alpha = 0.35f),
                                            border = BorderStroke(1.dp, ApprovedEmerald)
                                        ) {
                                            Text(
                                                text = "${localBestPoints ?: 0}/${quiz.maxPoints} ✅",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                if (phase == AutoQuizPhase.ACTIVE) {
                                    val timerBg = when {
                                        remainingSeconds <= 5 * 60 -> RejectedRed
                                        remainingSeconds <= 10 * 60 -> PendingAmber
                                        else -> WarmGold
                                    }
                                    val timerTextColor = when {
                                        remainingSeconds <= 10 * 60 -> Color.White
                                        else -> MidnightTealDark
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = timerBg,
                                        modifier = Modifier.testTag("auto_quiz_countdown_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Timer,
                                                contentDescription = "الوقت المتبقي",
                                                tint = timerTextColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = AutoContentBank.formatCountdown(remainingSeconds),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = timerTextColor,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { handleRequestClose() },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("close_auto_quiz_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "إغلاق المسابقة",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // Slim single-row progress bar during ACTIVE phase
                            if (phase == AutoQuizPhase.ACTIVE) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LinearProgressIndicator(
                                        progress = { progressFraction },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = if (remainingSeconds <= 5 * 60) RejectedRed else BrightGold,
                                        trackColor = Color.White.copy(alpha = 0.2f)
                                    )
                                    Text(
                                        text = "$totalAnswered/$totalItems (${(progressFraction * 100).toInt()}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrightGold,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            // Compact 2-Section Tabs
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AutoQuizSectionTab.entries.forEach { tab ->
                                    val selected = section == tab
                                    val countLabel = when (tab) {
                                        AutoQuizSectionTab.MCQ ->
                                            if (showAnswers) "${quiz.mcq.size}" else "$mcqAnswered/${quiz.mcq.size}"
                                        AutoQuizSectionTab.TF ->
                                            if (showAnswers) "${quiz.tf.size}" else "$tfAnswered/${quiz.tf.size}"
                                    }
                                    Surface(
                                        onClick = { section = tab },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) WarmGold else Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 36.dp)
                                            .testTag("quiz_tab_${tab.name.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${tab.labelAr} ($countLabel)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) MidnightTealDark else Color.White,
                                                fontWeight = FontWeight.ExtraBold,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Briefing / Submitted compact header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = quiz.titleAr,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = WarmGold.copy(alpha = 0.24f),
                                        border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.55f))
                                    ) {
                                        Text(
                                            text = "100 سؤال • ${quiz.maxPoints} ن",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrightGold,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = quiz.subtitleAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = { handleRequestClose() },
                                modifier = Modifier.testTag("close_auto_quiz_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "إغلاق المسابقة",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                // Body by Phase
                when (phase) {
                    AutoQuizPhase.BRIEFING -> {
                        val nextAttemptNum = (localAttemptsUsed + 1).coerceAtMost(maxAttempts)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (resolvedState.retryApprovedByAdmin) {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = ApprovedEmeraldBg),
                                    border = BorderStroke(1.2.dp, ApprovedEmerald)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.LockOpen,
                                            contentDescription = null,
                                            tint = ApprovedEmerald,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = if (maxAttempts <= 2) {
                                                    "تمت موافقة الأدمن على فتح المحاولة الثانية لك 🔓"
                                                } else {
                                                    "تمت موافقة الأدمن على فتح محاولة إضافية (حتى $maxAttempts محاولات) 🔓"
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                color = ApprovedEmerald,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            if (!resolvedState.retryApprovalReason.isNullOrBlank()) {
                                                Text(
                                                    text = "السبب الموثّق: «${resolvedState.retryApprovalReason}»",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MidnightTealDark,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (localAttemptsUsed > 0) {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = PendingAmberBg),
                                    border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.55f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.HourglassTop,
                                                contentDescription = null,
                                                tint = PendingAmber,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "المحاولة التالية: $nextAttemptNum من $maxAttempts (متبقي $effectiveRemaining محاولة)",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = PendingAmber,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        if (localBestPoints != null) {
                                            Text(
                                                text = "أعلى نتيجة محفوظة لك حتى الآن: ${localBestPoints} / ${quiz.maxPoints} نقطة (بانتظار اعتماد الأدمن). سيتم الاحتفاظ بأعلى درجة بين محاولاتك تلقائياً.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MidnightTealDark
                                            )
                                        }
                                        if (localScores.isNotEmpty()) {
                                            Text(
                                                text = "نتائج محاولاتك السابقة: ${localScores.joinToString(" • ") { "$it نقطة" }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MidnightTeal,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.5.dp, WarmGold.copy(alpha = 0.65f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = NativityBurgundy,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = "تعليمات وشروط هامة قبل بدء المسابقة",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = NativityBurgundy,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }

                                    RuleBulletRow(
                                        icon = Icons.Filled.Timer,
                                        tint = NativityBurgundy,
                                        title = "مدة المسابقة 45 دقيقة فقط (${quiz.mcq.size} اختيار + ${quiz.tf.size} صح وخطأ)",
                                        body = "يبدأ التايمر بمجرد الضغط على «ابدأ المسابقة الآن». لو انتهى الوقت قبل الانتهاء تُغلق المسابقة وتُرسل إجاباتك التي أكملتها تلقائياً."
                                    )
                                    RuleBulletRow(
                                        icon = Icons.Filled.Refresh,
                                        tint = PendingAmber,
                                        title = "ممنوع عمل Refresh أو إغلاق التطبيق",
                                        body = "لا تُحدّث الصفحة ولا تغلق التطبيق أو تنتقل لتطبيقات أخرى أثناء الحل حتى لا يفصل الامتحان وتُحتسب المحاولة وتعيد من البداية."
                                    )
                                    RuleBulletRow(
                                        icon = Icons.Filled.Computer,
                                        tint = MidnightTeal,
                                        title = "الأفضل فتح المسابقة من لابتوب أو كمبيوتر",
                                        body = "يُفضَّل الدخول على لينك المسابقة من متصفح على لابتوب أو كمبيوتر لضمان ثبات الاتصال وعدم فصل التطبيق أثناء الحل."
                                    )
                                    RuleBulletRow(
                                        icon = Icons.Filled.MenuBook,
                                        tint = ApprovedEmerald,
                                        title = "امتحان مفتوح الكتاب (Open Book) — من خارج الجهاز",
                                        body = "مسموح بالاستعانة بالكتاب المقدس وكتاب «في تجسد الكلمة» ورقياً أو من جهاز آخر (خارج الجهاز الذي تمتحن عليه) حتى لا يفصل منك، مع ضبط السرعة والوقت."
                                    )
                                    if (needsAdminGate) {
                                        RuleBulletRow(
                                            icon = Icons.Filled.Lock,
                                            tint = NativityBurgundy,
                                            title = "تنبيه هام (من الأسبوع الثاني): محاولتان فقط — والثانية بموافقة الأدمن!",
                                            body = "الحد الأقصى للمسابقة محاولتان فقط (2). المحاولة الأولى متاحة مباشرة، أما المحاولة الثانية فتظل مغلقة ولا يُسمح بها إلا بعد الرجوع للأدمن وتوضيح سبب الإعادة للحصول على موافقته. تُحتسب أعلى درجة بعد اعتماد الأدمن."
                                        )
                                    } else {
                                        RuleBulletRow(
                                            icon = Icons.Filled.Security,
                                            tint = WarmGold,
                                            title = "حد أقصى $maxAttempts محاولات واحتساب أعلى نتيجة بعد اعتماد الأدمن",
                                            body = "إذا فصل منك أو لم تُكمل، متاح لك محاولتان إضافيتان (إجمالي $maxAttempts محاولات)، ويتم احتساب أعلى درجة فقط وتُضاف لرصيدك بعد اعتماد الأدمن."
                                        )
                                    }
                                }
                            }

                            // Acknowledgment Checkbox
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (ackChecked) ApprovedEmeraldBg else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (ackChecked) ApprovedEmerald else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { ackChecked = !ackChecked }
                                    .testTag("quiz_rules_ack_checkbox")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = ackChecked,
                                        onCheckedChange = { ackChecked = it },
                                        colors = CheckboxDefaults.colors(checkedColor = ApprovedEmerald)
                                    )
                                    Text(
                                        text = if (needsAdminGate) {
                                            "قرأت التعليمات وأعلم أن الحد الأقصى محاولتان فقط وأن المحاولة الثانية لا تُفتح إلا بموافقة الأدمن بعد توضيح السبب، ولن أغلق التطبيق أثناء الحل."
                                        } else {
                                            "قرأت التعليمات وأعلم أن المدة 45 دقيقة فقط ولن أغلق التطبيق أثناء الحل، وستُضاف أعلى نتيجة بعد اعتماد الأدمن."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Briefing Footer
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("رجوع")
                                }
                                Button(
                                    onClick = { startNewAttempt() },
                                    enabled = ackChecked && effectiveRemaining > 0,
                                    colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("start_timed_quiz_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = BrightGold,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "ابدأ المسابقة الآن — المحاولة $nextAttemptNum/$maxAttempts (45:00)",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    AutoQuizPhase.LOCKED_RETRY -> {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Card(
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = MidnightTeal),
                                border = BorderStroke(1.5.dp, WarmGold)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = PendingAmber.copy(alpha = 0.25f),
                                            border = BorderStroke(1.dp, WarmGold)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = null,
                                                tint = BrightGold,
                                                modifier = Modifier
                                                    .padding(10.dp)
                                                    .size(26.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = "المحاولة الثانية مغلقة بانتظار موافقة الأدمن",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = BrightGold,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = "أتممت المحاولة 1 من $maxAttempts",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            if (localBestPoints != null) {
                                                Text(
                                                    text = "نتيجتك المسجلة حتى الآن: $localBestPoints / ${quiz.maxPoints} نقطة (بانتظار اعتماد الأدمن)",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.White.copy(alpha = 0.88f)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "من الأسبوع الثاني: الحد الأقصى للمسابقة محاولتان فقط، ولا يُسمح ببدء المحاولة الثانية إلا بعد موافقة الأدمن وتوضيح سبب الإعادة. تبقى الإجابات الصحيحة مخفية لحين الاعتماد أو إتمام المحاولة الثانية.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                            }

                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (effectiveRetryRequested && !editingRetryRequest) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = PendingAmberBg,
                                            border = BorderStroke(1.dp, PendingAmber)
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "⏳ تم إرسال طلب المحاولة الثانية للأدمن",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = PendingAmber,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                                if (!effectiveRetryReason.isNullOrBlank()) {
                                                    Text(
                                                        text = "السبب المُرسل: «$effectiveRetryReason»",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MidnightTealDark,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Text(
                                                    text = "فور موافقة الأدمن وفتح المحاولة الثانية سيظهر لك زر البدء مباشرة في التطبيق.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MidnightTealDark
                                                )
                                            }
                                        }
                                        if (onRequestRetry != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    retryReason = effectiveRetryReason.orEmpty()
                                                    editingRetryRequest = true
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Text("تعديل سبب الطلب", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    } else if (onRequestRetry != null) {
                                        Text(
                                            text = "طلب فتح المحاولة الثانية من الأدمن",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MidnightTeal,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "اذكر بوضوح سبب الحاجة لإعادة المحاولة ليتمكن الأدمن من مراجعته وفتح المحاولة الثانية لك:",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            RETRY_REASON_QUICK_CHIPS.chunked(2).forEach { rowChips ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    rowChips.forEach { chip ->
                                                        val picked = retryReason.trim() == chip
                                                        Surface(
                                                            onClick = { retryReason = chip },
                                                            shape = RoundedCornerShape(50),
                                                            color = if (picked) MidnightTeal else PendingAmberBg,
                                                            border = BorderStroke(
                                                                1.dp,
                                                                if (picked) MidnightTeal else WarmGold
                                                            ),
                                                            modifier = Modifier.weight(1f)
                                                        ) {
                                                            Text(
                                                                text = chip,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (picked) Color.White else MidnightTealDark,
                                                                fontWeight = FontWeight.Bold,
                                                                textAlign = TextAlign.Center,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = retryReason,
                                            onValueChange = { if (it.length <= 140) retryReason = it },
                                            label = { Text("سبب طلب المحاولة الثانية (إلزامي)") },
                                            placeholder = { Text("مثال: فصل النت أثناء الحل...") },
                                            minLines = 2,
                                            maxLines = 3,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("quiz_retry_reason_input")
                                        )

                                        Button(
                                            onClick = {
                                                val trimmed = retryReason.trim()
                                                if (trimmed.length >= 3 && !isSendingRetryRequest) {
                                                    isSendingRetryRequest = true
                                                    onRequestRetry(quiz.weekNumber, trimmed) { ok ->
                                                        isSendingRetryRequest = false
                                                        if (ok) {
                                                            retryRequestedLocal = true
                                                            retryReasonSentLocal = trimmed
                                                            editingRetryRequest = false
                                                        }
                                                    }
                                                }
                                            },
                                            enabled = !isSendingRetryRequest && retryReason.trim().length >= 3,
                                            colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("quiz_request_retry_submit")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = null,
                                                tint = BrightGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (isSendingRetryRequest) {
                                                    "جارٍ إرسال الطلب للأدمن..."
                                                } else {
                                                    "إرسال طلب المحاولة الثانية للأدمن"
                                                },
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 6.dp
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Button(
                                    onClick = onDismiss,
                                    colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("العودة إلى التطبيق", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    AutoQuizPhase.SUBMITTED -> {
                        val grade = submittedResult
                        val bestSaved = maxOf(localBestPoints ?: 0, grade?.earnedPoints ?: 0)
                        val remainingAfter = (maxAttempts - localAttemptsUsed).coerceAtLeast(0)
                        val needsAdminApprovalAfter =
                            needsAdminGate && !resolvedState.isApproved && remainingAfter > 0 && !resolvedState.retryApprovedByAdmin

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Card(
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = MidnightTeal),
                                border = BorderStroke(1.5.dp, WarmGold)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = WarmGold.copy(alpha = 0.22f),
                                            border = BorderStroke(1.dp, WarmGold)
                                        ) {
                                            Icon(
                                                imageVector = if (wasTimedOut) Icons.Filled.Timer else Icons.Filled.HourglassTop,
                                                contentDescription = null,
                                                tint = BrightGold,
                                                modifier = Modifier
                                                    .padding(10.dp)
                                                    .size(28.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = if (wasTimedOut) {
                                                    "انتهى وقت الـ 45 دقيقة وأُرسلت إجاباتك تلقائياً ⏱️"
                                                } else {
                                                    "تم إرسال المحاولة $activeAttemptNumber/$maxAttempts بنجاح ⏳"
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = BrightGold,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            if (grade != null) {
                                                Text(
                                                    text = "${grade.earnedPoints} / ${grade.maxPoints} نقطة",
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                                Text(
                                                    text = "${grade.correctCount} إجابة صحيحة من ${grade.totalItems} (${grade.percent}%)",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.White.copy(alpha = 0.85f)
                                                )
                                            }
                                        }
                                    }

                                    if (grade != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ScoreChip("اختيار متعدد", "${grade.mcqCorrect}/${grade.mcqTotal}", Modifier.weight(1f))
                                            ScoreChip("صح وخطأ", "${grade.tfCorrect}/${grade.tfTotal}", Modifier.weight(1f))
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = WarmGold.copy(alpha = 0.18f),
                                        border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.55f))
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.EmojiEvents,
                                                    contentDescription = null,
                                                    tint = BrightGold,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "أعلى نتيجة محفوظة: $bestSaved / ${quiz.maxPoints} نقطة",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                            Text(
                                                text = "تم إرسال نتيجتك كـ «معلقة» وستُضاف رسمياً لرصيدك في لوحة الأبطال فور اعتمادها من خدام التحدي.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.88f)
                                            )
                                        }
                                    }
                                }
                            }

                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = when {
                                            needsAdminApprovalAfter -> "المحاولة الثانية مغلقة — تتطلب موافقة الأدمن"
                                            remainingAfter > 0 -> "متبقي لك $remainingAfter محاولة إضافية لتحسين نتيجتك"
                                            else -> "استخدمت جميع المحاولات المتاحة ($maxAttempts/$maxAttempts)"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (needsAdminApprovalAfter) NativityBurgundy else MidnightTeal,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = when {
                                            needsAdminApprovalAfter -> "لإعادة المحاولة الثانية في مسابقة الأسبوع ${quiz.weekNumber} يجب الرجوع للأدمن وتوضيح سبب الإعادة للحصول على موافقته. تظل الإجابات الصحيحة مخفية لحين الاعتماد وإتاحتها للمراجعة من الأدمن."
                                            remainingAfter > 0 -> "تظل الإجابات الصحيحة مخفية لحين اعتماد الأدمن وإتاحتها للمراجعة من لوحة التحكم، وسيتم الاحتفاظ بأعلى درجة تحققها في أي محاولة."
                                            else -> "تم حفظ أعلى درجة حققتها ($bestSaved نقطة) للمراجعة والاعتماد من الأدمن. ستُتاح مراجعة الإجابات (الصح والخطأ) بعد الاعتماد عند إتاحتها من الأدمن."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("إغلاق")
                                }
                                if (needsAdminApprovalAfter) {
                                    if (onRequestRetry != null) {
                                        Button(
                                            onClick = { phase = AutoQuizPhase.LOCKED_RETRY },
                                            colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1.4f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = null,
                                                tint = BrightGold,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "طلب المحاولة الثانية",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                } else if (remainingAfter > 0) {
                                    Button(
                                        onClick = {
                                            ackChecked = false
                                            phase = AutoQuizPhase.BRIEFING
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = "محاولة جديدة (${localAttemptsUsed + 1}/$maxAttempts)",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AutoQuizPhase.ACTIVE, AutoQuizPhase.REVIEW -> {
                        val hasRecordedAnswers = remember(draft) {
                            draft.mcqAnswers.isNotEmpty() || draft.tfAnswers.isNotEmpty()
                        }
                        val reviewStats = remember(quiz, draft) {
                            var correct = 0
                            var wrong = 0
                            var unanswered = 0
                            quiz.mcq.forEach { q ->
                                val p = draft.mcqAnswers[q.id]
                                when {
                                    p == null -> unanswered++
                                    p == q.correctIndex -> correct++
                                    else -> wrong++
                                }
                            }
                            quiz.tf.forEach { q ->
                                val p = draft.tfAnswers[q.id]
                                when {
                                    p == null -> unanswered++
                                    p == q.correctAnswer -> correct++
                                    else -> wrong++
                                }
                            }
                            Triple(correct, wrong, unanswered)
                        }
                        val filteredMcq = remember(quiz.mcq, draft.mcqAnswers, onlyUnanswered, showAnswers, hasRecordedAnswers, reviewFilter) {
                            when {
                                onlyUnanswered && !showAnswers -> quiz.mcq.filter { !draft.mcqAnswers.containsKey(it.id) }
                                showAnswers && hasRecordedAnswers && reviewFilter != "all" -> quiz.mcq.filter {
                                    val isRight = draft.mcqAnswers[it.id] == it.correctIndex
                                    if (reviewFilter == "correct") isRight else !isRight
                                }
                                else -> quiz.mcq
                            }
                        }
                        val filteredTf = remember(quiz.tf, draft.tfAnswers, onlyUnanswered, showAnswers, hasRecordedAnswers, reviewFilter) {
                            when {
                                onlyUnanswered && !showAnswers -> quiz.tf.filter { !draft.tfAnswers.containsKey(it.id) }
                                showAnswers && hasRecordedAnswers && reviewFilter != "all" -> quiz.tf.filter {
                                    val isRight = draft.tfAnswers[it.id] == it.correctAnswer
                                    if (reviewFilter == "correct") isRight else !isRight
                                }
                                else -> quiz.tf
                            }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (showAnswers) {
                                item(key = "review_banner") {
                                    val (revCorrect, revWrong, revUnanswered) = reviewStats
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (adminPreview && reviewParticipantName.isNullOrBlank()) MidnightTeal else ApprovedEmeraldBg,
                                            border = BorderStroke(
                                                1.dp,
                                                if (adminPreview && reviewParticipantName.isNullOrBlank()) WarmGold else ApprovedEmerald
                                            )
                                        ) {
                                            Text(
                                                text = when {
                                                    adminPreview && !reviewParticipantName.isNullOrBlank() -> {
                                                        val statsPart = if (hasRecordedAnswers) {
                                                            " ($revCorrect صح ✅ • $revWrong خطأ ❌" +
                                                                (if (revUnanswered > 0) " • $revUnanswered بدون إجابة" else "") + ")"
                                                        } else {
                                                            " — مسابقة سابقة بدون سجل إجابات فردي محفوظ (يظهر نموذج الإجابات الصحيحة)."
                                                        }
                                                        "👁️ مراجعة إجابات المشترك $reviewParticipantName — المعتمدة: ${localBestPoints ?: 0}/${quiz.maxPoints} نقطة$statsPart"
                                                    }
                                                    adminPreview -> "وضع معاينة الخدام: جميع الأسئلة (${quiz.mcq.size} اختيار + ${quiz.tf.size} صح وخطأ) والإجابات الصحيحة معروضة للمراجعة."
                                                    hasRecordedAnswers -> "✅ تم اعتماد نتيجتك النهائية (${localBestPoints ?: 0}/${quiz.maxPoints} نقطة) وأتاح الأدمن لك مراجعة إجاباتك: $revCorrect صح ✅ • $revWrong خطأ ❌" +
                                                        (if (revUnanswered > 0) " • $revUnanswered بدون إجابة." else ".")
                                                    else -> "✅ تم اعتماد نتيجتك النهائية (${localBestPoints ?: 0}/${quiz.maxPoints} نقطة) وأتاح الأدمن لك مراجعة نموذج الإجابات الصحيحة أدناه."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (adminPreview && reviewParticipantName.isNullOrBlank()) Color.White else ApprovedEmerald,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp)
                                            )
                                        }

                                        if (hasRecordedAnswers) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                listOf(
                                                    "all" to "الكل (${quiz.totalItems})",
                                                    "wrong" to "الأخطاء ❌ (${revWrong + revUnanswered})",
                                                    "correct" to "الصحيحة ✅ ($revCorrect)"
                                                ).forEach { (key, label) ->
                                                    val selected = reviewFilter == key
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = if (selected) MidnightTeal else MaterialTheme.colorScheme.surface,
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (selected) MidnightTeal else MaterialTheme.colorScheme.outlineVariant
                                                        ),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(50))
                                                            .clickable { reviewFilter = key }
                                                    ) {
                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
                                                        ) {
                                                            Text(
                                                                text = label,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = if (selected) BrightGold else MidnightTeal,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (!showAnswers) {
                                item(key = "anti_refresh_tip") {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = PendingAmberBg,
                                        border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "⚠️ لا تغلق التطبيق أثناء الحل — تُرسل إجاباتك تلقائياً عند انتهاء الـ 45 دقيقة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MidnightTealDark,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                item(key = "unanswered_filter") {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.FilterList,
                                                    contentDescription = null,
                                                    tint = WarmGold,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "عرض غير المجاب عليها فقط",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Surface(
                                                onClick = { onlyUnanswered = !onlyUnanswered },
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (onlyUnanswered) MidnightTeal else MaterialTheme.colorScheme.surfaceVariant
                                            ) {
                                                Text(
                                                    text = if (onlyUnanswered) "مفعّل ✓" else "الكل",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (onlyUnanswered) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            when (section) {
                                AutoQuizSectionTab.MCQ -> {
                                    if (filteredMcq.isEmpty()) {
                                        item(key = "mcq_done") {
                                            AllAnsweredCard(
                                                if (showAnswers) {
                                                    if (reviewFilter == "wrong") "ممتاز! لا توجد أي أخطاء في قسم الاختيار من متعدد 🎉"
                                                    else "لا توجد أسئلة مطابقة لهذا الفلتر في قسم الاختيار من متعدد."
                                                } else {
                                                    "أحسنت! أجبت على جميع أسئلة الاختيار من متعدد (${quiz.mcq.size}/${quiz.mcq.size}) ✅"
                                                }
                                            )
                                        }
                                    } else {
                                        items(filteredMcq, key = { it.id }) { item ->
                                            val originalNum = quiz.mcq.indexOfFirst { it.id == item.id } + 1
                                            val picked = draft.mcqAnswers[item.id]
                                            val answeredThis = picked != null
                                            val gotRight = answeredThis && picked == item.correctIndex
                                            Card(
                                                shape = RoundedCornerShape(16.dp),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                                border = BorderStroke(
                                                    1.dp,
                                                    when {
                                                        showAnswers && hasRecordedAnswers && gotRight -> ApprovedEmerald.copy(alpha = 0.6f)
                                                        showAnswers && hasRecordedAnswers -> RejectedRed.copy(alpha = 0.55f)
                                                        else -> MaterialTheme.colorScheme.outlineVariant
                                                    }
                                                )
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(11.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.Top,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Surface(
                                                            shape = RoundedCornerShape(8.dp),
                                                            color = MidnightTeal
                                                        ) {
                                                            Text(
                                                                text = "$originalNum",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = BrightGold,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                            )
                                                        }
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Text(
                                                                text = "${item.q}  (${quiz.pointsPerItem} نقطتان)",
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                            if (showAnswers && hasRecordedAnswers) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(50),
                                                                    color = when {
                                                                        gotRight -> ApprovedEmeraldBg
                                                                        answeredThis -> RejectedRedBg
                                                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                                                    }
                                                                ) {
                                                                    Text(
                                                                        text = when {
                                                                            gotRight -> "✅ إجابتك صحيحة"
                                                                            answeredThis -> "❌ إجابتك خاطئة"
                                                                            else -> "⚪ لم تُجب على هذا السؤال"
                                                                        },
                                                                        fontSize = 10.sp,
                                                                        fontWeight = FontWeight.ExtraBold,
                                                                        color = when {
                                                                            gotRight -> ApprovedEmerald
                                                                            answeredThis -> RejectedRed
                                                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                                        },
                                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        item.options.forEachIndexed { optIdx, optText ->
                                                            val isPicked = picked == optIdx
                                                            val isCorrect = item.correctIndex == optIdx
                                                            val bgColor = when {
                                                                showAnswers && isCorrect -> ApprovedEmeraldBg
                                                                showAnswers && isPicked && !isCorrect -> RejectedRedBg
                                                                !showAnswers && isPicked -> MidnightTeal
                                                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                                            }
                                                            val borderColor = when {
                                                                showAnswers && isCorrect -> ApprovedEmerald
                                                                showAnswers && isPicked && !isCorrect -> RejectedRed
                                                                !showAnswers && isPicked -> MidnightTeal
                                                                else -> MaterialTheme.colorScheme.outlineVariant
                                                            }
                                                            val textColor = when {
                                                                showAnswers && isCorrect -> ApprovedEmerald
                                                                showAnswers && isPicked && !isCorrect -> RejectedRed
                                                                !showAnswers && isPicked -> Color.White
                                                                else -> MaterialTheme.colorScheme.onSurface
                                                            }
                                                            Surface(
                                                                shape = RoundedCornerShape(12.dp),
                                                                color = bgColor,
                                                                border = BorderStroke(1.dp, borderColor),
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .heightIn(min = 48.dp)
                                                                    .clickable(enabled = !showAnswers) {
                                                                        draft = draft.copy(
                                                                            mcqAnswers = draft.mcqAnswers + (item.id to optIdx)
                                                                        )
                                                                    }
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                                ) {
                                                                    Surface(
                                                                        shape = RoundedCornerShape(8.dp),
                                                                        color = when {
                                                                            !showAnswers && isPicked -> WarmGold
                                                                            showAnswers && isCorrect -> ApprovedEmerald
                                                                            showAnswers && isPicked && !isCorrect -> RejectedRed
                                                                            else -> MaterialTheme.colorScheme.surface
                                                                        }
                                                                    ) {
                                                                        Text(
                                                                            text = ARABIC_LETTERS.getOrElse(optIdx) { "${optIdx + 1}" },
                                                                            style = MaterialTheme.typography.labelMedium,
                                                                            color = when {
                                                                                !showAnswers && isPicked -> MidnightTealDark
                                                                                showAnswers && (isCorrect || isPicked) -> Color.White
                                                                                else -> MaterialTheme.colorScheme.onSurface
                                                                            },
                                                                            fontWeight = FontWeight.ExtraBold,
                                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                                        )
                                                                    }
                                                                    Text(
                                                                        text = optText,
                                                                        style = MaterialTheme.typography.bodyMedium,
                                                                        color = textColor,
                                                                        fontWeight = if (isPicked || (showAnswers && isCorrect)) FontWeight.Bold else FontWeight.Normal,
                                                                        modifier = Modifier.weight(1f)
                                                                    )
                                                                    if (showAnswers && isPicked && isCorrect) {
                                                                        Surface(color = ApprovedEmerald, shape = RoundedCornerShape(50)) {
                                                                            Text(
                                                                                text = "إجابتك ✓",
                                                                                fontSize = 9.5.sp,
                                                                                fontWeight = FontWeight.ExtraBold,
                                                                                color = Color.White,
                                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                                            )
                                                                        }
                                                                    } else if (showAnswers && !isPicked && isCorrect) {
                                                                        Icon(
                                                                            imageVector = Icons.Filled.CheckCircle,
                                                                            contentDescription = "إجابة صحيحة",
                                                                            tint = ApprovedEmerald,
                                                                            modifier = Modifier.size(18.dp)
                                                                        )
                                                                    } else if (showAnswers && isPicked && !isCorrect) {
                                                                        Surface(color = RejectedRed, shape = RoundedCornerShape(50)) {
                                                                            Text(
                                                                                text = "إجابتك ✗",
                                                                                fontSize = 9.5.sp,
                                                                                fontWeight = FontWeight.ExtraBold,
                                                                                color = Color.White,
                                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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

                                AutoQuizSectionTab.TF -> {
                                    if (filteredTf.isEmpty()) {
                                        item(key = "tf_done") {
                                            AllAnsweredCard(
                                                if (showAnswers) {
                                                    if (reviewFilter == "wrong") "ممتاز! لا توجد أي أخطاء في قسم الصح والخطأ 🎉"
                                                    else "لا توجد أسئلة مطابقة لهذا الفلتر في قسم الصح والخطأ."
                                                } else {
                                                    "أحسنت! أجبت على جميع أسئلة الصح والخطأ (${quiz.tf.size}/${quiz.tf.size}) ✅"
                                                }
                                            )
                                        }
                                    } else {
                                        items(filteredTf, key = { it.id }) { item ->
                                            val originalNum = quiz.mcq.size + quiz.tf.indexOfFirst { it.id == item.id } + 1
                                            val picked = draft.tfAnswers[item.id]
                                            val answeredThis = picked != null
                                            val gotRight = answeredThis && picked == item.correctAnswer
                                            Card(
                                                shape = RoundedCornerShape(18.dp),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                                border = BorderStroke(
                                                    1.dp,
                                                    when {
                                                        showAnswers && hasRecordedAnswers && gotRight -> ApprovedEmerald.copy(alpha = 0.6f)
                                                        showAnswers && hasRecordedAnswers -> RejectedRed.copy(alpha = 0.55f)
                                                        else -> MaterialTheme.colorScheme.outlineVariant
                                                    }
                                                )
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.Top,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Surface(
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = NativityBurgundy
                                                        ) {
                                                            Text(
                                                                text = "$originalNum",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = Color.White,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                            )
                                                        }
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                                        ) {
                                                            Text(
                                                                text = item.q,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Text(
                                                                    text = "(${quiz.pointsPerItem} نقطتان)",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = WarmGold,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                                if (showAnswers && hasRecordedAnswers) {
                                                                    Surface(
                                                                        shape = RoundedCornerShape(50),
                                                                        color = when {
                                                                            gotRight -> ApprovedEmeraldBg
                                                                            answeredThis -> RejectedRedBg
                                                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                                                        }
                                                                    ) {
                                                                        Text(
                                                                            text = when {
                                                                                gotRight -> "✅ إجابتك صحيحة"
                                                                                answeredThis -> "❌ إجابتك خاطئة"
                                                                                else -> "⚪ بدون إجابة"
                                                                            },
                                                                            fontSize = 9.5.sp,
                                                                            fontWeight = FontWeight.ExtraBold,
                                                                            color = when {
                                                                                gotRight -> ApprovedEmerald
                                                                                answeredThis -> RejectedRed
                                                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                                            },
                                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        listOf(true to "صح ✓", false to "خطأ ✗").forEach { (choiceVal, label) ->
                                                            val isPicked = picked == choiceVal
                                                            val isCorrect = item.correctAnswer == choiceVal
                                                            val bgColor = when {
                                                                showAnswers && isCorrect -> ApprovedEmeraldBg
                                                                showAnswers && isPicked && !isCorrect -> RejectedRedBg
                                                                !showAnswers && isPicked -> MidnightTeal
                                                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                                            }
                                                            val borderColor = when {
                                                                showAnswers && isCorrect -> ApprovedEmerald
                                                                showAnswers && isPicked && !isCorrect -> RejectedRed
                                                                !showAnswers && isPicked -> MidnightTeal
                                                                else -> MaterialTheme.colorScheme.outlineVariant
                                                            }
                                                            val textColor = when {
                                                                showAnswers && isCorrect -> ApprovedEmerald
                                                                showAnswers && isPicked && !isCorrect -> RejectedRed
                                                                !showAnswers && isPicked -> Color.White
                                                                else -> MaterialTheme.colorScheme.onSurface
                                                            }
                                                            Surface(
                                                                shape = RoundedCornerShape(12.dp),
                                                                color = bgColor,
                                                                border = BorderStroke(1.dp, borderColor),
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .heightIn(min = 48.dp)
                                                                    .clickable(enabled = !showAnswers) {
                                                                        draft = draft.copy(
                                                                            tfAnswers = draft.tfAnswers + (item.id to choiceVal)
                                                                        )
                                                                    }
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                                                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    Text(
                                                                        text = label,
                                                                        style = MaterialTheme.typography.labelLarge,
                                                                        color = textColor,
                                                                        fontWeight = FontWeight.ExtraBold
                                                                    )
                                                                    if (showAnswers && isPicked && isCorrect) {
                                                                        Surface(color = ApprovedEmerald, shape = RoundedCornerShape(50)) {
                                                                            Text(
                                                                                text = "إجابتك",
                                                                                fontSize = 9.sp,
                                                                                fontWeight = FontWeight.ExtraBold,
                                                                                color = Color.White,
                                                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                                            )
                                                                        }
                                                                    } else if (showAnswers && isPicked && !isCorrect) {
                                                                        Surface(color = RejectedRed, shape = RoundedCornerShape(50)) {
                                                                            Text(
                                                                                text = "إجابتك",
                                                                                fontSize = 9.sp,
                                                                                fontWeight = FontWeight.ExtraBold,
                                                                                color = Color.White,
                                                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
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

                        // Compact Sticky Footer for ACTIVE or REVIEW
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 6.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!showAnswers && !submitError.isNullOrBlank()) {
                                    Surface(
                                        color = RejectedRedBg,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, RejectedRed.copy(alpha = 0.55f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Warning,
                                                contentDescription = null,
                                                tint = RejectedRed,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = submitError.orEmpty(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RejectedRed,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (showAnswers) {
                                        Button(
                                            onClick = onDismiss,
                                            colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(
                                                text = "إغلاق المراجعة",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    } else {
                                        val nextSection = if (section == AutoQuizSectionTab.MCQ) {
                                            AutoQuizSectionTab.TF
                                        } else {
                                            AutoQuizSectionTab.MCQ
                                        }
                                        OutlinedButton(
                                            onClick = { section = nextSection },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(
                                                text = if (section == AutoQuizSectionTab.MCQ) "قسم صح وخطأ" else "قسم الاختيار",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                if (totalAnswered < totalItems) {
                                                    showIncompleteConfirm = true
                                                } else {
                                                    finalizeSubmit(timedOut = false)
                                                }
                                            },
                                            enabled = !isSubmitting,
                                            colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("submit_auto_quiz_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = BrightGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = when {
                                                    isSubmitting -> "جاري الإرسال..."
                                                    !submitError.isNullOrBlank() -> "إعادة محاولة الإرسال"
                                                    else -> "إرسال الإجابات ($totalAnswered/$totalItems)"
                                                },
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold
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

    if (showIncompleteConfirm) {
        val unanswered = (totalItems - totalAnswered).coerceAtLeast(0)
        AlertDialog(
            onDismissRequest = { showIncompleteConfirm = false },
            title = {
                Text(
                    text = "تأكيد إرسال المسابقة",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = "يتبقى $unanswered سؤال لم تُجب عليه بعد (أجبت على $totalAnswered من $totalItems). هل تريد إرسال إجاباتك الحالية الآن لرفعها للأدمن للاعتماد؟"
                )
            },
            confirmButton = {
                Button(
                    onClick = { finalizeSubmit(timedOut = false) },
                    colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy)
                ) {
                    Text("نعم، أرسل الآن", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showIncompleteConfirm = false }) {
                    Text("العودة لإكمال الأسئلة")
                }
            }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = {
                Text(
                    text = "تحذير قبل الخروج من المسابقة ⚠️",
                    fontWeight = FontWeight.ExtraBold,
                    color = NativityBurgundy
                )
            },
            text = {
                Text(
                    text = "لقد بدأت المحاولة $activeAttemptNumber من $maxAttempts والتايمر يعمل الآن (${AutoContentBank.formatCountdown(remainingSeconds)} متبقية). الخروج بدون إرسال سيُنهي هذه المحاولة دون حفظ درجتها." +
                        if (needsAdminGate && activeAttemptNumber < maxAttempts) {
                            " وتذكّر أن المحاولة الثانية لا تُفتح إلا بموافقة الأدمن بعد توضيح السبب."
                        } else {
                            " يُفضَّل إكمال الحل أو إرسال إجاباتك الحالية ($totalAnswered/$totalItems)."
                        }
                )
            },
            confirmButton = {
                Button(
                    onClick = { showExitConfirm = false },
                    colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal)
                ) {
                    Text("إكمال المسابقة", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            showExitConfirm = false
                            finalizeSubmit(timedOut = false)
                        }
                    ) {
                        Text("إرسال إجاباتي الآن", color = ApprovedEmerald, fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = {
                            showExitConfirm = false
                            onDismiss()
                        }
                    ) {
                        Text("خروج بدون حفظ", color = RejectedRed)
                    }
                }
            }
        )
    }
}

@Composable
private fun RuleBulletRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tint.copy(alpha = 0.14f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .padding(7.dp)
                    .size(18.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ScoreChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = BrightGold,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun AllAnsweredCard(message: String) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ApprovedEmeraldBg),
        border = BorderStroke(1.dp, ApprovedEmerald)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = ApprovedEmerald,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = ApprovedEmerald,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
