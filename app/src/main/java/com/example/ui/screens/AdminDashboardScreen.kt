package com.example.ui.screens

import android.app.DatePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WorkspacePremium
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppConfigEntity
import com.example.data.AutoContentBank
import com.example.data.AutoWeeklyQuiz
import com.example.data.ChallengeTask
import com.example.data.ExcelExporter
import com.example.data.FastCalendar
import com.example.data.InactivityEngine
import com.example.data.InactivityStage
import com.example.data.LeaderboardEntry
import com.example.data.LeaderboardShareFormatter
import com.example.data.OfficialReadingPlan
import com.example.data.ParticipantExcelReportInput
import com.example.data.ReferralEngine
import com.example.data.SubmissionStatus
import com.example.data.TaskFrequency
import com.example.data.TaskSubmission
import com.example.data.YouthUser
import com.example.ui.components.APP_PUBLIC_SHARE_URL
import com.example.ui.components.AutoWeeklyQuizDialog
import com.example.ui.components.formatTimestampArabic
import com.example.ui.components.openWhatsAppChat
import com.example.ui.state.AppUiState
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.ApprovedEmerald
import com.example.ui.theme.ApprovedEmeraldBg
import com.example.ui.theme.BrightGold
import com.example.ui.theme.MedalBronze
import com.example.ui.theme.MedalGold
import com.example.ui.theme.MedalSilver
import com.example.ui.theme.MidnightTeal
import com.example.ui.theme.MidnightTealDark
import com.example.ui.theme.NativityBurgundy
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberBg
import com.example.ui.theme.RejectedRed
import com.example.ui.theme.RejectedRedBg
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WhatsAppGreen
import java.util.Calendar
import java.util.Locale

@Composable
fun AdminDashboardScreen(
    uiState: AppUiState,
    onUnlock: (String, (String) -> Unit) -> Unit,
    onClose: () -> Unit,
    onLock: () -> Unit,
    onRefresh: () -> Unit,
    onReviewSubmission: (String, Boolean, String, Int?, Int?) -> Unit,
    onUpdateSubmissionStatus: (String, SubmissionStatus, String, Int?, Int?) -> Unit,
    onApproveAllPending: () -> Unit,
    onApproveSelectedPending: (List<String>) -> Unit,
    onAdjustBonus: (String, Int, String) -> Unit,
    onUpdateBonusRecord: (
        submissionId: String,
        userId: String,
        oldDelta: Int,
        newDelta: Int,
        newReason: String
    ) -> Unit,
    onDeleteBonusRecord: (submissionId: String, userId: String, oldDelta: Int) -> Unit,
    onAdminAddUser: (fullName: String, phone: String, pin: String, initialBonus: Int) -> Unit,
    onAdminUpdateUser: (userId: String, fullName: String, phone: String, newPinOptional: String) -> Unit,
    onAdminDeleteUser: (userId: String) -> Unit,
    onUpdateTask: (ChallengeTask) -> Unit,
    onUpdateConfig: (AppConfigEntity) -> Unit,
    onToggleQuizWeek: (Int, Boolean) -> Unit,
    onApproveQuizRetry: (
        userId: String,
        weekNumber: Int,
        reason: String,
        submissionId: String?,
        targetAttempt: Int,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onSetQuizReviewVisibility: (submissionId: String, allowed: Boolean) -> Unit = { _, _ -> },
    onSendAdminReminder: (
        OfficialReadingPlan.AdminReminderScope,
        List<String>,
        String,
        String,
        Boolean,
        List<String>,
        (Boolean) -> Unit
    ) -> Unit,
    onExportCsv: (Boolean) -> Unit,
    onExportDeletedUsers: (List<OfficialReadingPlan.DeletedUserRecord>?) -> Unit = {},
    onRestoreDeletedUser: (
        OfficialReadingPlan.DeletedUserRecord,
        String?,
        (Boolean) -> Unit
    ) -> Unit = { _, _, _ -> },
    onChangeAdminPin: (String, String) -> Unit,
    onAdminUnlinkReferral: (String) -> Unit = {},
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onClose() }

    if (!uiState.isAdminUnlocked) {
        AdminPinGate(
            onUnlock = onUnlock,
            onBack = onClose,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "طلبات الاعتماد (${uiState.pendingSubmissions.size})",
        "لوحة الأبطال والشباب (${uiState.allUsers.size})",
        "إحصائيات الالتزام",
        "المهام والمسابقة",
        "التصدير والإعدادات"
    )

    // Dialog states
    var rejectingSubmission by remember { mutableStateOf<TaskSubmission?>(null) }
    var bonusTargetEntry by remember { mutableStateOf<LeaderboardEntry?>(null) }
    var editingBonusRecord by remember { mutableStateOf<BonusRecordItem?>(null) }
    var deletingBonusRecord by remember { mutableStateOf<BonusRecordItem?>(null) }
    var editingUserEntry by remember { mutableStateOf<LeaderboardEntry?>(null) }
    var deletingUserEntry by remember { mutableStateOf<LeaderboardEntry?>(null) }
    var showAddUserDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<ChallengeTask?>(null) }
    var retryApprovalTarget by remember { mutableStateOf<RetryApprovalTarget?>(null) }

    // 0) Direct Encouraging Reminder Dialog
    if (showReminderDialog) {
        val lastReminder = remember(uiState.appConfig) {
            OfficialReadingPlan.getAdminReminder(uiState.appConfig)
        }
        AdminReminderDialog(
            allUsers = uiState.allUsers,
            allTasks = uiState.allTasks,
            allSubmissions = uiState.allSubmissions,
            lastReminder = lastReminder,
            onSend = onSendAdminReminder,
            onDismiss = { showReminderDialog = false }
        )
    }

    // 1) Add New Youth Dialog
    if (showAddUserDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var pin by remember { mutableStateOf("") }
        var bonusStr by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showAddUserDialog = false },
            title = { Text("إضافة مشارك جديد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("الاسم بالكامل *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_add_user_name")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("رقم الواتساب / الموبايل") },
                        placeholder = { Text("مثال: 0501234567") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_add_user_phone")
                    )
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("الرقم السري (4 أرقام PIN) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_add_user_pin")
                    )
                    OutlinedTextField(
                        value = bonusStr,
                        onValueChange = { bonusStr = it.filter { c -> c.isDigit() || c == '-' } },
                        label = { Text("نقاط بداية / بونص (اختياري)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val bonus = bonusStr.toIntOrNull() ?: 0
                        onAdminAddUser(name, phone, pin, bonus)
                        showAddUserDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                    modifier = Modifier.testTag("admin_add_user_confirm")
                ) {
                    Text("إضافة المشارك", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddUserDialog = false }) { Text("إلغاء") }
            }
        )
    }

    // 2) Edit User Info Dialog (Name + WhatsApp Phone + Optional PIN Reset)
    editingUserEntry?.let { entry ->
        var name by remember(entry) { mutableStateOf(entry.user.fullName) }
        var phone by remember(entry) { mutableStateOf(entry.user.phone) }
        var newPin by remember(entry) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { editingUserEntry = null },
            title = { Text("تعديل بيانات المشارك") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("الاسم بالكامل *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("رقم الواتساب / الموبايل") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("رقم سري جديد (اختياري - اتركه فارغاً للإبقاء)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdminUpdateUser(entry.user.id, name, phone, newPin)
                        editingUserEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal)
                ) {
                    Text("حفظ التعديلات", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingUserEntry = null }) { Text("إلغاء") }
            }
        )
    }

    // 3) Delete User Confirmation Dialog
    deletingUserEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { deletingUserEntry = null },
            title = { Text("حذف المشارك نهائياً") },
            text = {
                Text(
                    text = "هل أنت متأكد من حذف «${entry.user.fullName}» وجميع مشاركاته ونقاطه (${entry.totalApprovedPoints} نقطة)؟ لا يمكن التراجع عن هذا الإجراء.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdminDeleteUser(entry.user.id)
                        deletingUserEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RejectedRed)
                ) {
                    Text("نعم، احذف", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingUserEntry = null }) { Text("إلغاء") }
            }
        )
    }

    // 4) Reject Reason Dialog
    rejectingSubmission?.let { sub ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectingSubmission = null },
            title = { Text("رفض مشاركة ${sub.userName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "المهمة: ${sub.taskTitle} (+${sub.points} نقطة)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("سبب الرفض (اختياري)") },
                        placeholder = { Text("مثال: يرجى التأكد من إتمام المهمة وإعادة التسجيل") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewSubmission(sub.id, false, reason, null, null)
                        rejectingSubmission = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RejectedRed)
                ) {
                    Text("تأكيد الرفض", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingSubmission = null }) { Text("إلغاء") }
            }
        )
    }

    // 4b) Approve Quiz Extra Attempt Dialog (2nd, 3rd, 4th... up to 10 for a specific participant)
    retryApprovalTarget?.let { target ->
        val prevParsed = remember(target.submission.id, target.submission.note) {
            AutoContentBank.parseQuizAttemptsFromNote(target.submission.note)
        }
        val prevAttemptsUsed = maxOf(1, prevParsed.attemptsUsed)
        val prevApproval = remember(target.submission.id, target.submission.adminNote) {
            AutoContentBank.parseQuizRetryApprovalFromAdminNote(target.submission.adminNote)
        }
        val currentGranted = if (prevApproval.approved) (prevApproval.grantedAttempt ?: 2) else 0
        val minTargetAttempt = maxOf(prevAttemptsUsed + 1, currentGranted + 1, 2).coerceAtMost(10)
        var targetAttempt by remember(target.submission.id, minTargetAttempt) {
            mutableIntStateOf(minTargetAttempt)
        }
        var reasonText by remember(target.submission.id, target.requestedReason, prevApproval.reason) {
            mutableStateOf(target.requestedReason ?: prevApproval.reason ?: "")
        }
        var isSubmitting by remember(target.submission.id) { mutableStateOf(false) }
        val quickReasons = listOf(
            "فصل الإنترنت أثناء الحل",
            "إغلاق التطبيق بالخطأ",
            "مشكلة تقنية في الجهاز",
            "ظرف طارئ",
            "استثناء خاص من الأدمن"
        )
        AlertDialog(
            onDismissRequest = { if (!isSubmitting) retryApprovalTarget = null },
            title = {
                Text(
                    text = if (targetAttempt <= 2) {
                        "🔓 فتح المحاولة الثانية • مسابقة الأسبوع ${target.weekNumber}"
                    } else {
                        "🔓 فتح محاولة إضافية (حتى $targetAttempt محاولات) • أسبوع ${target.weekNumber}"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "المشارك: ${target.submission.userName} • المحاولات المنفذة: $prevAttemptsUsed" +
                            (if (currentGranted >= 2) " • المفتوح حالياً: حتى $currentGranted" else "") +
                            " — يمكنك فتح محاولة ثانية أو ثالثة أو أكثر لهذا المشارك فقط وتوثيق السبب.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "إجمالي المحاولات المسموحة للمشارك",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "سيتمكن من الدخول حتى المحاولة رقم $targetAttempt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { if (targetAttempt > minTargetAttempt) targetAttempt-- },
                                    enabled = !isSubmitting && targetAttempt > minTargetAttempt,
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("admin_quiz_retry_dec_target")
                                ) {
                                    Text("−", fontWeight = FontWeight.ExtraBold)
                                }
                                Surface(
                                    color = WarmGold.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "$targetAttempt",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                                OutlinedButton(
                                    onClick = { if (targetAttempt < 10) targetAttempt++ },
                                    enabled = !isSubmitting && targetAttempt < 10,
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("admin_quiz_retry_inc_target")
                                ) {
                                    Text("+", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                    if (!target.requestedReason.isNullOrBlank()) {
                        Surface(
                            color = PendingAmberBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "سبب طلب المشارك: «${target.requestedReason}»",
                                style = MaterialTheme.typography.labelMedium,
                                color = PendingAmber,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickReasons.forEach { preset ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.clickable(enabled = !isSubmitting) {
                                    reasonText = preset
                                }
                            ) {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = {
                            Text(
                                if (targetAttempt <= 2) {
                                    "سبب السماح بالمحاولة الثانية (إجباري)"
                                } else {
                                    "سبب السماح بالمحاولة الإضافية (إجباري)"
                                }
                            )
                        },
                        placeholder = { Text("اكتب السبب بوضوح للتوثيق والمراجعة...") },
                        enabled = !isSubmitting,
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_quiz_retry_reason_input")
                    )
                }
            },
            confirmButton = {
                val trimmed = reasonText.trim()
                Button(
                    enabled = trimmed.length >= 3 && !isSubmitting,
                    onClick = {
                        isSubmitting = true
                        onApproveQuizRetry(
                            target.submission.userId,
                            target.weekNumber,
                            trimmed,
                            target.submission.id,
                            targetAttempt
                        ) { ok ->
                            isSubmitting = false
                            if (ok) retryApprovalTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApprovedEmerald),
                    modifier = Modifier.testTag("admin_confirm_quiz_retry_button")
                ) {
                    Text(
                        text = when {
                            isSubmitting -> "جاري الفتح..."
                            targetAttempt <= 2 -> "موافقة وفتح المحاولة الثانية"
                            else -> "موافقة ورفع الحد إلى $targetAttempt محاولات"
                        },
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSubmitting,
                    onClick = { retryApprovalTarget = null }
                ) {
                    Text("إلغاء")
                }
            }
        )
    }

    // 5) Manual Bonus / Deduction Dialog
    bonusTargetEntry?.let { entry ->
        var deltaText by remember { mutableStateOf("100") }
        var reasonText by remember { mutableStateOf("فائز في المسابقة الأسبوعية") }
        AlertDialog(
            onDismissRequest = { bonusTargetEntry = null },
            title = { Text("إضافة / خصم نقاط • ${entry.user.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "استخدم رقم موجب للإضافة (مثل 100) أو رقم سالب للخصم (مثل -50).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = deltaText,
                        onValueChange = { deltaText = it },
                        label = { Text("عدد النقاط (+ أو -)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("السبب / الملاحظة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val delta = deltaText.trim().toIntOrNull() ?: 0
                        onAdjustBonus(entry.user.id, delta, reasonText)
                        bonusTargetEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal)
                ) {
                    Text("حفظ التعديل", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { bonusTargetEntry = null }) { Text("إلغاء") }
            }
        )
    }

    // 5b) Edit Bonus / Deduction Record Dialog
    editingBonusRecord?.let { rec ->
        var deltaText by remember(rec.submission.id) { mutableStateOf(rec.delta.toString()) }
        var reasonText by remember(rec.submission.id) { mutableStateOf(rec.submission.note) }
        AlertDialog(
            onDismissRequest = { editingBonusRecord = null },
            title = { Text("تعديل سجل البونص / الخصم • ${rec.entry.user.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "تاريخ التسجيل: ${formatTimestampArabic(rec.submission.submittedAt)} — يمكنك تعديل القيمة (+ للإضافة أو - للخصم) أو تعديل السبب، وسيُحدَّث رصيد المشارك تلقائياً.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = deltaText,
                        onValueChange = { deltaText = it },
                        label = { Text("عدد النقاط (+ أو -)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("السبب / الملاحظة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newDelta = deltaText.trim().toIntOrNull() ?: 0
                        onUpdateBonusRecord(
                            rec.submission.id,
                            rec.entry.user.id,
                            rec.delta,
                            newDelta,
                            reasonText
                        )
                        editingBonusRecord = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                    modifier = Modifier.testTag("admin_confirm_edit_bonus_record")
                ) {
                    Text("حفظ التعديل", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingBonusRecord = null }) { Text("إلغاء") }
            }
        )
    }

    // 5c) Delete / Undo Bonus Record Confirmation Dialog
    deletingBonusRecord?.let { rec ->
        val sign = if (rec.delta >= 0) "+" else ""
        AlertDialog(
            onDismissRequest = { deletingBonusRecord = null },
            title = { Text("إلغاء وحذف سجل البونص / الخصم") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "هل تريد إلغاء هذا السجل لـ «${rec.entry.user.fullName}» ($sign${rec.delta} نقطة)؟ سيتم عكس هذه النقاط تلقائياً من رصيد المشارك.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (rec.submission.note.isNotBlank()) {
                        Text(
                            text = "السبب: «${rec.submission.note.trim()}»",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBonusRecord(rec.submission.id, rec.entry.user.id, rec.delta)
                        deletingBonusRecord = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RejectedRed),
                    modifier = Modifier.testTag("admin_confirm_delete_bonus_record")
                ) {
                    Text("نعم، إلغاء وحذف", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingBonusRecord = null }) { Text("تراجع") }
            }
        )
    }

    // 6) Edit Task Dialog
    editingTask?.let { task ->
        var title by remember { mutableStateOf(task.title) }
        var pointsStr by remember { mutableStateOf(task.points.toString()) }
        AlertDialog(
            onDismissRequest = { editingTask = null },
            title = { Text("تعديل المهمة والنقاط") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("اسم المهمة") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pointsStr,
                        onValueChange = { pointsStr = it.filter { c -> c.isDigit() } },
                        label = { Text("قيمة النقاط") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pts = pointsStr.toIntOrNull()?.coerceIn(10, 2000) ?: task.points
                        onUpdateTask(task.copy(title = title.trim().ifEmpty { task.title }, points = pts))
                        editingTask = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal)
                ) {
                    Text("حفظ", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTask = null }) { Text("إلغاء") }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Admin Header — unified proportions & visual rhythm with NativityAppHeader
        Surface(color = MidnightTeal, shadowElevation = 4.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("admin_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "رجوع",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.5f)),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.logo_challenge_emblem),
                                contentDescription = "شعار تحدي طريق المزود",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = "لوحة خدام التحدي",
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (uiState.isSupabaseLive) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                    contentDescription = null,
                                    tint = if (uiState.isSupabaseLive) ApprovedEmeraldBg else BrightGold.copy(alpha = 0.85f),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (uiState.isSupabaseLive) "متصل بالقاعدة الحية • إدارة التحدي" else "وضع محلي • إدارة التحدي",
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = BrightGold,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (uiState.isSupabaseLive) {
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("admin_header_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "تحديث البيانات",
                                    tint = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Button(
                            onClick = { showReminderDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("admin_open_reminder_header_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = "تذكير المتأخرين",
                                tint = MidnightTealDark,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "تذكير",
                                style = MaterialTheme.typography.labelMedium,
                                color = MidnightTealDark,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        IconButton(
                            onClick = onLock,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("admin_lock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "قفل لوحة التحكم",
                                tint = BrightGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    WarmGold.copy(alpha = 0.45f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
        }

        // 4 Admin Tabs
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    text = { Text(title, style = MaterialTheme.typography.labelLarge) },
                    modifier = Modifier.testTag("admin_tab_$index")
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentAlignment = Alignment.TopCenter
        ) {
            when (selectedTab) {
                0 -> AdminPendingQueueTab(
                    pending = uiState.pendingSubmissions,
                    allUsers = uiState.allUsers,
                    allTasks = uiState.allTasks,
                    onApprove = { sub, overridePoints, attemptNum ->
                        onReviewSubmission(sub.id, true, "", overridePoints, attemptNum)
                    },
                    onReject = { sub -> rejectingSubmission = sub },
                    onApproveAll = onApproveAllPending,
                    onApproveSelected = onApproveSelectedPending,
                    onApproveQuizRetryClick = { sub, week, req ->
                        retryApprovalTarget = RetryApprovalTarget(sub, week, req)
                    }
                )
                1 -> AdminLeaderboardAndUsersTab(
                    entries = uiState.leaderboard,
                    allUsers = uiState.allUsers,
                    allTasks = uiState.allTasks,
                    allSubmissions = uiState.allSubmissions,
                    referralCodeByUserId = uiState.referralCodeByUserId,
                    onUpdateSubmissionStatus = { id, status, overridePoints, attemptNum ->
                        onUpdateSubmissionStatus(id, status, "", overridePoints, attemptNum)
                    },
                    onAddUserClick = { showAddUserDialog = true },
                    onBonusClick = { bonusTargetEntry = it },
                    onEditBonusRecordClick = { entry, sub, delta ->
                        editingBonusRecord = BonusRecordItem(entry, sub, delta)
                    },
                    onDeleteBonusRecordClick = { entry, sub, delta ->
                        deletingBonusRecord = BonusRecordItem(entry, sub, delta)
                    },
                    onEditUserClick = { editingUserEntry = it },
                    onDeleteUserClick = { deletingUserEntry = it },
                    onAdminUnlinkReferral = onAdminUnlinkReferral,
                    onNoPhoneFeedback = {
                        onFeedback("لا يوجد رقم واتساب مسجل لهذا المشارك — اضغط «تعديل» لإضافته")
                    },
                    onExportParticipantExcel = { entry ->
                        val result = ExcelExporter.exportAndShareParticipantExcel(
                            context = context,
                            input = ParticipantExcelReportInput(
                                entry = entry,
                                totalParticipants = uiState.leaderboard.size,
                                tasks = uiState.allTasks,
                                submissions = uiState.allSubmissions
                            )
                        )
                        result
                            .onSuccess { msg -> onFeedback(msg) }
                            .onFailure { err ->
                                onFeedback("تعذّر تجهيز ملف Excel: ${err.localizedMessage ?: "حاول مرة أخرى"}")
                            }
                    },
                    onApproveQuizRetryClick = { sub, week, req ->
                        retryApprovalTarget = RetryApprovalTarget(sub, week, req)
                    },
                    onSetQuizReviewVisibility = onSetQuizReviewVisibility,
                    onFeedback = onFeedback
                )
                2 -> AdminSpiritualAnalyticsTab(
                    allSubmissions = uiState.allSubmissions,
                    allTasks = uiState.allTasks,
                    allUsers = uiState.allUsers,
                    deletedUsers = uiState.deletedUsers
                )
                3 -> AdminTasksAndQuizTab(
                    tasks = uiState.allTasks,
                    config = uiState.appConfig,
                    onToggleTask = { task, active -> onUpdateTask(task.copy(isActive = active)) },
                    onEditTask = { editingTask = it },
                    onToggleQuizWeek = onToggleQuizWeek
                )
                4 -> AdminExportAndSetupTab(
                    users = uiState.allUsers,
                    leaderboard = uiState.leaderboard,
                    allSubmissions = uiState.allSubmissions,
                    usersCount = uiState.allUsers.size,
                    approvedCount = uiState.allSubmissions.count { it.status == "approved" },
                    deletedUsers = uiState.deletedUsers,
                    onExportCsv = onExportCsv,
                    onExportDeletedUsers = onExportDeletedUsers,
                    onRestoreDeletedUser = onRestoreDeletedUser,
                    onChangeAdminPin = onChangeAdminPin,
                    onFeedback = onFeedback
                )
            }
        }
    }
}

@Composable
private fun AdminPinGate(
    onUnlock: (String, (String) -> Unit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.2.dp, WarmGold.copy(alpha = 0.6f)),
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = "دخول خدام التحدي",
                    tint = NativityBurgundy,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "دخول خدام التحدي",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MidnightTeal
                )
                Text(
                    text = "هذه اللوحة خاصة بخدام التحدي فقط — أدخل كلمة مرور الأدمن للدخول",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        pin = it
                        errorMsg = null
                    },
                    label = { Text("كلمة مرور الأدمن") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_pin_input")
                )
                Button(
                    onClick = {
                        onUnlock(pin) { msg -> errorMsg = msg }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("admin_unlock_button")
                ) {
                    Text("دخول لوحة التحكم", color = Color.White)
                }
                TextButton(onClick = onBack) {
                    Text("العودة للتطبيق")
                }
            }
        }
    }
}

private data class PendingUserGroup(
    val userId: String,
    val userName: String,
    val phone: String,
    val items: List<TaskSubmission>,
    val totalPoints: Int,
    val latestSubmittedAt: Long
)

private fun normalizeSearchDigits(raw: String): String {
    val sb = StringBuilder(raw.length)
    raw.forEach { ch ->
        when (ch) {
            in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
            in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
            ' ', '-', '(', ')' -> Unit
            else -> sb.append(ch)
        }
    }
    return sb.toString().trim()
}

private data class RetryApprovalTarget(
    val submission: TaskSubmission,
    val weekNumber: Int,
    val requestedReason: String?
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminPendingQueueTab(
    pending: List<TaskSubmission>,
    allUsers: List<YouthUser>,
    allTasks: List<ChallengeTask>,
    onApprove: (TaskSubmission, Int?, Int?) -> Unit,
    onReject: (TaskSubmission) -> Unit,
    onApproveAll: () -> Unit,
    onApproveSelected: (List<String>) -> Unit,
    onApproveQuizRetryClick: (TaskSubmission, Int, String?) -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentPointsColor = if (isDark) BrightGold else MidnightTeal
    val accentCheckColor = if (isDark) WarmGold else MidnightTeal
    val accentCheckmarkColor = if (isDark) MidnightTealDark else Color.White
    val rejectAccentColor = if (isDark) Color(0xFFFF8A96) else RejectedRed

    var query by remember { mutableStateOf("") }
    var selectedTaskId by remember { mutableStateOf<String?>(null) }
    var expandedUserId by remember { mutableStateOf<String?>(null) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var selectedAttemptIdxBySub by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    val activeTasks = remember(allTasks) {
        allTasks
            .filter { it.isActive }
            .sortedWith(compareBy<ChallengeTask>({ taskFrequencySortRank(it.frequency) }, { it.sortOrder }))
    }
    val taskTitleById = remember(allTasks) { allTasks.associate { it.id to it.title } }
    val pendingCountByTaskId = remember(pending) { pending.groupingBy { it.taskId }.eachCount() }

    val filterTasks = remember(activeTasks, pending, taskTitleById) {
        val list = activeTasks.map { it.id to it.title }.toMutableList()
        val seen = list.mapTo(HashSet()) { it.first }
        pending.forEach { sub ->
            if (seen.add(sub.taskId)) {
                list.add(sub.taskId to (taskTitleById[sub.taskId] ?: sub.taskTitle))
            }
        }
        list
    }

    val selectedTask = remember(filterTasks, selectedTaskId) {
        selectedTaskId?.let { id -> filterTasks.firstOrNull { it.first == id } }
    }

    // Prune selected IDs that are no longer pending
    LaunchedEffect(pending) {
        val validIds = pending.mapTo(HashSet()) { it.id }
        val pruned = selectedIds.filterTo(HashSet()) { it in validIds }
        if (pruned.size != selectedIds.size) {
            selectedIds = pruned
        }
    }

    val userPhoneById = remember(allUsers) {
        allUsers.associate { it.id to it.phone.trim() }
    }

    val taskFilteredPending = remember(pending, selectedTaskId) {
        if (selectedTaskId != null) {
            pending.filter { it.taskId == selectedTaskId }
        } else {
            pending
        }
    }

    val groups = remember(taskFilteredPending, userPhoneById) {
        taskFilteredPending
            .groupBy { it.userId }
            .map { (userId, subs) ->
                val sortedSubs = subs.sortedByDescending { it.submittedAt }
                PendingUserGroup(
                    userId = userId,
                    userName = sortedSubs.first().userName,
                    phone = userPhoneById[userId].orEmpty(),
                    items = sortedSubs,
                    totalPoints = sortedSubs.sumOf { it.points },
                    latestSubmittedAt = sortedSubs.maxOf { it.submittedAt }
                )
            }
            .sortedByDescending { it.latestSubmittedAt }
    }

    val trimmedQuery = query.trim()
    val normalizedQuery = remember(query) { normalizeArabicSearch(query) }
    val normalizedQueryDigits = remember(trimmedQuery) { normalizeSearchDigits(trimmedQuery) }
    val queryHasDigits = remember(normalizedQueryDigits) { normalizedQueryDigits.any { it.isDigit() } }

    val filteredGroups = remember(groups, normalizedQuery, trimmedQuery, normalizedQueryDigits, taskTitleById) {
        if (normalizedQuery.isEmpty()) {
            groups
        } else {
            groups.mapNotNull { g ->
                val nameMatch = normalizeArabicSearch(g.userName).contains(normalizedQuery)
                val normalizedPhone = normalizeSearchDigits(g.phone)
                val phoneMatch = g.phone.contains(trimmedQuery) ||
                    (normalizedQueryDigits.isNotEmpty() && normalizedPhone.contains(normalizedQueryDigits))
                if (nameMatch || phoneMatch) {
                    g
                } else {
                    val matchingItems = g.items.filter { sub ->
                        val liveTitle = taskTitleById[sub.taskId].orEmpty()
                        normalizeArabicSearch(sub.taskTitle).contains(normalizedQuery) ||
                            normalizeArabicSearch(liveTitle).contains(normalizedQuery)
                    }
                    if (matchingItems.isEmpty()) {
                        null
                    } else {
                        g.copy(
                            items = matchingItems,
                            totalPoints = matchingItems.sumOf { it.points },
                            latestSubmittedAt = matchingItems.maxOf { it.submittedAt }
                        )
                    }
                }
            }
        }
    }

    val hasActiveFilter = normalizedQuery.isNotEmpty() || selectedTaskId != null

    val filteredSubIds = remember(filteredGroups) {
        filteredGroups.flatMap { g -> g.items.map { it.id } }
    }

    val selectedCount = selectedIds.size
    val selectedPoints = remember(pending, selectedIds) {
        pending.sumOf { if (it.id in selectedIds) it.points else 0 }
    }

    val allFilteredSelected = filteredSubIds.isNotEmpty() && filteredSubIds.all { it in selectedIds }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1) Slim Search Bar by Name, Phone, or Task
        item(key = "pending_search_bar") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        text = "بحث بالاسم أو الموبايل أو المهمة...",
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "بحث",
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "مسح البحث",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_pending_search_input")
            )
        }

        // 1b) Quick-Pick Task Filter Chips (Compact Wrapped FlowRow — No Horizontal Scroll)
        if (filterTasks.isNotEmpty()) {
            item(key = "pending_task_filter_chips") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val allSelected = selectedTaskId == null
                    Surface(
                        color = if (allSelected) MidnightTeal else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (allSelected) WarmGold else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { selectedTaskId = null }
                            .testTag("pending_task_filter_chip_all")
                    ) {
                        Text(
                            text = "الكل (${pending.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            color = if (allSelected) BrightGold else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    filterTasks.forEach { (taskId, taskTitle) ->
                        val active = selectedTaskId == taskId
                        val taskPendingCount = pendingCountByTaskId[taskId] ?: 0
                        val chipLabel = "${shortAdminTaskChipLabel(taskTitle)} ($taskPendingCount)"
                        Surface(
                            color = if (active) MidnightTeal else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (active) WarmGold else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { selectedTaskId = if (active) null else taskId }
                                .testTag("pending_task_filter_chip_$taskId")
                        ) {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp
                                ),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                color = if (active) BrightGold else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // 1c) Active Filter Summary Banner
        if (hasActiveFilter) {
            item(key = "pending_filter_summary") {
                Surface(
                    color = WarmGold.copy(alpha = if (isDark) 0.16f else 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, WarmGold.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectedTask != null) {
                                "معلّق في «${shortAdminTaskChipLabel(selectedTask.second)}»: ${filteredSubIds.size} مهمة (${filteredGroups.size} مشترك)"
                            } else {
                                "نتائج البحث: ${filteredSubIds.size} مهمة (${filteredGroups.size} مشترك)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accentPointsColor,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                query = ""
                                selectedTaskId = null
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "مسح",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentPointsColor
                            )
                        }
                    }
                }
            }
        }

        // 2) Bulk Actions Card (Approve Selected / Approve All + Select All Toggle)
        if (pending.isNotEmpty()) {
            item(key = "pending_bulk_actions") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (selectedCount > 0) {
                                Button(
                                    onClick = {
                                        val ids = selectedIds.toList()
                                        selectedIds = emptySet()
                                        onApproveSelected(ids)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("admin_approve_selected_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = BrightGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "اعتماد المحدد ($selectedCount)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    selectedIds = emptySet()
                                    onApproveAll()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ApprovedEmerald),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_approve_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "اعتماد الكل (${pending.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = filteredSubIds.isNotEmpty()) {
                                        selectedIds = if (allFilteredSelected) {
                                            selectedIds - filteredSubIds.toSet()
                                        } else {
                                            selectedIds + filteredSubIds
                                        }
                                    }
                                    .padding(end = 8.dp)
                                    .testTag("admin_pending_select_all_toggle")
                            ) {
                                TriStateCheckbox(
                                    state = when {
                                        allFilteredSelected -> ToggleableState.On
                                        selectedCount > 0 -> ToggleableState.Indeterminate
                                        else -> ToggleableState.Off
                                    },
                                    onClick = if (filteredSubIds.isNotEmpty()) {
                                        {
                                            selectedIds = if (allFilteredSelected) {
                                                selectedIds - filteredSubIds.toSet()
                                            } else {
                                                selectedIds + filteredSubIds
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = accentCheckColor,
                                        checkmarkColor = accentCheckmarkColor
                                    )
                                )
                                Text(
                                    text = if (allFilteredSelected) "إلغاء تحديد الكل" else "تحديد كل المهام",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accentPointsColor
                                )
                            }

                            Text(
                                text = if (selectedCount > 0) {
                                    "محدد $selectedCount (+$selectedPoints)"
                                } else {
                                    "${filteredGroups.size} مشترك • ${filteredSubIds.size} مهمة"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 3) Empty States or Grouped Slim Participant Cards
        if (pending.isEmpty()) {
            item(key = "pending_empty") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = ApprovedEmerald,
                            modifier = Modifier.size(44.dp)
                        )
                        Text("لا توجد طلبات معلقة حالياً", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "كل مشاركات الشباب تمت مراجعتها بنجاح!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (filteredGroups.isEmpty()) {
            item(key = "pending_search_empty") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            selectedTask != null && trimmedQuery.isNotEmpty() ->
                                "لا توجد طلبات معلقة في «${shortAdminTaskChipLabel(selectedTask.second)}» مطابقة للبحث «$trimmedQuery»."
                            selectedTask != null ->
                                "لا توجد طلبات معلقة حالياً لمهمة «${shortAdminTaskChipLabel(selectedTask.second)}»."
                            else ->
                                "لا توجد طلبات معلقة مطابقة للبحث «$trimmedQuery»."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(filteredGroups, key = { it.userId }) { group ->
                val isExpanded = expandedUserId == group.userId
                val groupIds = group.items.map { it.id }
                val selectedInGroup = groupIds.count { it in selectedIds }
                val groupToggleState = when {
                    selectedInGroup == groupIds.size -> ToggleableState.On
                    selectedInGroup > 0 -> ToggleableState.Indeterminate
                    else -> ToggleableState.Off
                }

                Card(
                    shape = RoundedCornerShape(15.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (isExpanded) 1.4.dp else if (selectedInGroup > 0) 1.2.dp else 0.8.dp,
                        color = when {
                            isExpanded -> WarmGold
                            selectedInGroup > 0 -> accentCheckColor.copy(alpha = 0.7f)
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isExpanded) 3.dp else 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_user_group_${group.userId}")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Slim Single-Line Participant Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .clickable {
                                    expandedUserId = if (isExpanded) null else group.userId
                                }
                                .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TriStateCheckbox(
                                state = groupToggleState,
                                onClick = {
                                    selectedIds = if (groupToggleState == ToggleableState.On) {
                                        selectedIds - groupIds.toSet()
                                    } else {
                                        selectedIds + groupIds
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = accentCheckColor,
                                    checkmarkColor = accentCheckmarkColor
                                ),
                                modifier = Modifier.testTag("pending_group_checkbox_${group.userId}")
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.userName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (queryHasDigits && group.phone.isNotBlank()) {
                                    Text(
                                        text = "📱 ${group.phone}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                color = accentPointsColor.copy(alpha = if (isDark) 0.16f else 0.10f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (group.items.size == 1) "مهمة واحدة" else "${group.items.size} مهام",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentPointsColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }

                            Surface(
                                color = WarmGold.copy(alpha = 0.20f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "+${group.totalPoints}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentPointsColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }

                            Icon(
                                imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (isExpanded) "إخفاء المهام" else "عرض المهام",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Expandable List of Pending Tasks for This Participant
                        AnimatedVisibility(visible = isExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (group.phone.isNotBlank()) "📱 ${group.phone}" else "بدون رقم مسجل",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = {
                                            selectedIds = selectedIds - groupIds.toSet()
                                            onApproveSelected(groupIds)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = ApprovedEmerald),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .height(36.dp)
                                            .testTag("approve_user_all_${group.userId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DoneAll,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "اعتماد مهام الشخص (${group.items.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                group.items.forEach { sub ->
                                    val isChecked = sub.id in selectedIds
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = if (isChecked) 1.2.dp else 0.7.dp,
                                            color = if (isChecked) accentCheckColor else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Checkbox(
                                                    checked = isChecked,
                                                    onCheckedChange = { checked ->
                                                        selectedIds = if (checked) {
                                                            selectedIds + sub.id
                                                        } else {
                                                            selectedIds - sub.id
                                                        }
                                                    },
                                                    colors = CheckboxDefaults.colors(
                                                        checkedColor = accentCheckColor,
                                                        checkmarkColor = accentCheckmarkColor
                                                    ),
                                                    modifier = Modifier.testTag("pending_task_checkbox_${sub.id}")
                                                )

                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = sub.taskTitle,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = formatTimestampArabic(sub.submittedAt),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                Surface(
                                                    color = WarmGold.copy(alpha = 0.20f),
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(
                                                        text = "+${sub.points}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = accentPointsColor,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }

                                            val cleanPendingNote = AutoContentBank.stripAutoQuizAnswersTag(sub.note).trim()
                                            if (cleanPendingNote.isNotBlank()) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "ملاحظة: $cleanPendingNote",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.padding(8.dp)
                                                    )
                                                }
                                            }

                                            val quizWeek = AutoContentBank.extractQuizWeekFromPeriodKey(sub.periodKey)
                                            val retryReq = if (quizWeek != null) AutoContentBank.parseQuizRetryRequestFromNote(sub.note) else null
                                            val retryApproval = if (quizWeek != null) AutoContentBank.parseQuizRetryApprovalFromAdminNote(sub.adminNote) else null
                                            val quizAttemptsUsed = if (quizWeek != null) maxOf(1, AutoContentBank.parseQuizAttemptsFromNote(sub.note).attemptsUsed) else 0
                                            val currentGranted = if (retryApproval?.approved == true) (retryApproval.grantedAttempt ?: 2) else 0
                                            val nextTargetAttempt = maxOf(quizAttemptsUsed + 1, currentGranted + 1, 2)
                                            val canGrantExtraAttempt = quizWeek != null && nextTargetAttempt <= 10

                                            if (retryReq != null && retryApproval != null && !retryApproval.approved && !retryApproval.used) {
                                                Surface(
                                                    color = PendingAmberBg,
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.55f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "🔁 طلب محاولة إضافية من المشارك — السبب: «$retryReq»",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = PendingAmber,
                                                        modifier = Modifier.padding(8.dp)
                                                    )
                                                }
                                            } else if (retryApproval != null && retryApproval.approved) {
                                                val grantedLabel = if ((retryApproval.grantedAttempt ?: 2) <= 2) {
                                                    "🔓 المحاولة الثانية مفتوحة للمشارك"
                                                } else {
                                                    "🔓 مفتوح حتى المحاولة ${retryApproval.grantedAttempt} (إضافية)"
                                                }
                                                Surface(
                                                    color = ApprovedEmeraldBg,
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, ApprovedEmerald.copy(alpha = 0.5f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "$grantedLabel${if (!retryApproval.reason.isNullOrBlank()) " — السبب: «${retryApproval.reason}»" else ""}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = ApprovedEmerald,
                                                        modifier = Modifier.padding(8.dp)
                                                    )
                                                }
                                            } else if (retryApproval != null && retryApproval.used) {
                                                val usedLabel = if ((retryApproval.grantedAttempt ?: 2) <= 2) {
                                                    "✓ تم استهلاك المحاولة الثانية"
                                                } else {
                                                    "✓ تم استهلاك المحاولة ${retryApproval.grantedAttempt} (إضافية)"
                                                }
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "$usedLabel${if (!retryApproval.reason.isNullOrBlank()) " — السبب: «${retryApproval.reason}»" else ""}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(8.dp)
                                                    )
                                                }
                                            }

                                            if (canGrantExtraAttempt && quizWeek != null) {
                                                val unlockButtonLabel = when {
                                                    retryApproval?.approved == true ->
                                                        "🔓 فتح محاولة إضافية أخرى (رفع الحد إلى $nextTargetAttempt محاولات)"
                                                    nextTargetAttempt <= 2 ->
                                                        "🔓 فتح المحاولة الثانية (مع تسجيل السبب)"
                                                    else ->
                                                        "🔓 فتح محاولة إضافية #$nextTargetAttempt (مع تسجيل السبب)"
                                                }
                                                OutlinedButton(
                                                    onClick = { onApproveQuizRetryClick(sub, quizWeek, retryReq) },
                                                    border = BorderStroke(1.dp, WarmGold),
                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                        containerColor = PendingAmberBg.copy(alpha = if (isDark) 0.16f else 0.75f),
                                                        contentColor = if (isDark) BrightGold else PendingAmber
                                                    ),
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(38.dp)
                                                        .testTag("pending_unlock_quiz_retry_${sub.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.LockOpen,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = unlockButtonLabel,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }

                                            val attemptScores = if (quizWeek != null) {
                                                AutoContentBank.parseQuizAttemptsFromNote(sub.note).scores
                                            } else {
                                                emptyList()
                                            }
                                            val hasMultipleAttempts = attemptScores.size >= 2
                                            val maxScoreVal = attemptScores.maxOrNull() ?: sub.points
                                            val defaultAttemptIdx = if (hasMultipleAttempts) {
                                                val matchSub = attemptScores.indexOfFirst { it == sub.points }
                                                when {
                                                    matchSub >= 0 -> matchSub
                                                    else -> attemptScores.indexOf(maxScoreVal).coerceAtLeast(0)
                                                }
                                            } else {
                                                0
                                            }
                                            val pickedAttemptIdx = if (hasMultipleAttempts) {
                                                (selectedAttemptIdxBySub[sub.id] ?: defaultAttemptIdx)
                                                    .coerceIn(0, attemptScores.lastIndex)
                                            } else {
                                                0
                                            }
                                            val pickedAttemptScore = if (hasMultipleAttempts) {
                                                attemptScores[pickedAttemptIdx]
                                            } else {
                                                sub.points
                                            }

                                            if (hasMultipleAttempts) {
                                                Surface(
                                                    color = WarmGold.copy(alpha = if (isDark) 0.14f else 0.12f),
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.5f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "🎯 اختر المحاولة المراد اعتماد نتيجتها (${attemptScores.size} محاولات):",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (isDark) BrightGold else MidnightTeal
                                                        )
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .horizontalScroll(rememberScrollState()),
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            attemptScores.forEachIndexed { idx, sc ->
                                                                val isPicked = idx == pickedAttemptIdx
                                                                val isTop = sc == maxScoreVal
                                                                Surface(
                                                                    color = if (isPicked) MidnightTeal else MaterialTheme.colorScheme.surface,
                                                                    shape = RoundedCornerShape(8.dp),
                                                                    border = BorderStroke(
                                                                        1.dp,
                                                                        if (isPicked) WarmGold else MaterialTheme.colorScheme.outlineVariant
                                                                    ),
                                                                    modifier = Modifier
                                                                        .clickable {
                                                                            selectedAttemptIdxBySub =
                                                                                selectedAttemptIdxBySub + (sub.id to idx)
                                                                        }
                                                                        .testTag("pending_pick_attempt_${sub.id}_${idx + 1}")
                                                                ) {
                                                                    Text(
                                                                        text = "محاولة ${idx + 1}: $sc ن${if (isTop) " ★" else ""}",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        fontWeight = FontWeight.ExtraBold,
                                                                        color = if (isPicked) BrightGold else MaterialTheme.colorScheme.onSurface,
                                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = {
                                                        if (hasMultipleAttempts) {
                                                            onApprove(sub, pickedAttemptScore, pickedAttemptIdx + 1)
                                                        } else {
                                                            onApprove(sub, null, null)
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = ApprovedEmerald),
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(40.dp)
                                                        .testTag("approve_sub_${sub.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Filled.CheckCircle,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (hasMultipleAttempts) {
                                                            "اعتماد م${pickedAttemptIdx + 1} (+$pickedAttemptScore)"
                                                        } else {
                                                            "اعتماد"
                                                        },
                                                        color = Color.White,
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                }
                                                OutlinedButton(
                                                    onClick = { onReject(sub) },
                                                    border = BorderStroke(1.dp, rejectAccentColor),
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(40.dp)
                                                        .testTag("reject_sub_${sub.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Cancel,
                                                        contentDescription = null,
                                                        tint = rejectAccentColor,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("رفض", color = rejectAccentColor, style = MaterialTheme.typography.labelMedium)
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

private fun normalizeArabicSearch(input: String): String {
    val sb = StringBuilder(input.length)
    input.trim().lowercase(Locale.ROOT).forEach { ch ->
        when (ch) {
            in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
            in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
            in '\u064B'..'\u065F', '\u0670' -> Unit
            'أ', 'إ', 'آ' -> sb.append('ا')
            'ة' -> sb.append('ه')
            'ى' -> sb.append('ي')
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

private val arabicMonthSearchAliases: List<Pair<Int, List<String>>> = listOf(
    1 to listOf("يناير", "جانفي", "jan", "january"),
    2 to listOf("فبراير", "فيفري", "feb", "february"),
    3 to listOf("مارس", "mar", "march"),
    4 to listOf("ابريل", "افريل", "apr", "april"),
    5 to listOf("مايو", "ماي", "may"),
    6 to listOf("يونيو", "جوان", "jun", "june"),
    7 to listOf("يوليو", "جويلية", "jul", "july"),
    8 to listOf("اغسطس", "اوت", "aug", "august"),
    9 to listOf("سبتمبر", "sep", "sept", "september"),
    10 to listOf("اكتوبر", "oct", "october"),
    11 to listOf("نوفمبر", "nov", "november"),
    12 to listOf("ديسمبر", "dec", "december")
)

private data class ParsedRegistrationDateQuery(
    val day: Int? = null,
    val month: Int? = null,
    val year: Int? = null
)

private fun formatRegistrationDateShort(epochMillis: Long): String {
    if (epochMillis <= 0L) return "—"
    val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    return String.format(
        Locale.US,
        "%02d/%02d/%04d",
        cal.get(Calendar.DAY_OF_MONTH),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.YEAR)
    )
}

private fun parseRegistrationDateQuery(rawQuery: String): ParsedRegistrationDateQuery? {
    val norm = normalizeArabicSearch(rawQuery).replace(Regex("\\s+"), " ")
    if (norm.isEmpty()) return null

    // 1) yyyy-mm-dd or yyyy/mm/dd
    Regex("^(\\d{4})[/\\-.](\\d{1,2})[/\\-.](\\d{1,2})$").matchEntire(norm)?.let { m ->
        val year = m.groupValues[1].toIntOrNull()
        val month = m.groupValues[2].toIntOrNull()
        val day = m.groupValues[3].toIntOrNull()
        if (year != null && month != null && day != null && month in 1..12 && day in 1..31) {
            return ParsedRegistrationDateQuery(day = day, month = month, year = year)
        }
    }

    // 2) d/m or d/m/yy or d/m/yyyy
    Regex("^(\\d{1,2})[/\\-.](\\d{1,2})(?:[/\\-.](\\d{2,4}))?$").matchEntire(norm)?.let { m ->
        val day = m.groupValues[1].toIntOrNull()
        val month = m.groupValues[2].toIntOrNull()
        val rawYear = m.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull()
        val year = rawYear?.let { if (it < 100) it + 2000 else it }
        if (month != null && day != null && month in 1..12 && day in 1..31) {
            return ParsedRegistrationDateQuery(day = day, month = month, year = year)
        }
    }

    // 3) yyyy-mm or mm/yyyy
    Regex("^(\\d{4})[/\\-.](\\d{1,2})$").matchEntire(norm)?.let { m ->
        val year = m.groupValues[1].toIntOrNull()
        val month = m.groupValues[2].toIntOrNull()
        if (year != null && month != null && month in 1..12) {
            return ParsedRegistrationDateQuery(month = month, year = year)
        }
    }
    Regex("^(\\d{1,2})[/\\-.](\\d{4})$").matchEntire(norm)?.let { m ->
        val month = m.groupValues[1].toIntOrNull()
        val year = m.groupValues[2].toIntOrNull()
        if (year != null && month != null && month in 1..12) {
            return ParsedRegistrationDateQuery(month = month, year = year)
        }
    }

    // 4) "3 ديسمبر" or "3 ديسمبر 2026"
    Regex("^(\\d{1,2})\\s+([^\\d\\s]+)(?:\\s+(\\d{2,4}))?$").matchEntire(norm)?.let { m ->
        val day = m.groupValues[1].toIntOrNull()
        val word = m.groupValues[2]
        val rawYear = m.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull()
        val year = rawYear?.let { if (it < 100) it + 2000 else it }
        val foundMonth = arabicMonthSearchAliases.firstOrNull { (_, aliases) ->
            aliases.any { a -> a == word || (word.length >= 3 && a.startsWith(word)) }
        }?.first
        if (foundMonth != null && day != null && day in 1..31) {
            return ParsedRegistrationDateQuery(day = day, month = foundMonth, year = year)
        }
    }

    // 5) "ديسمبر" or "ديسمبر 2026"
    Regex("^([^\\d\\s]+)(?:\\s+(\\d{4}))?$").matchEntire(norm)?.let { m ->
        val word = m.groupValues[1]
        if (word.length >= 3) {
            val year = m.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull()
            val foundMonth = arabicMonthSearchAliases.firstOrNull { (_, aliases) ->
                aliases.any { a -> a == word || a.startsWith(word) }
            }?.first
            if (foundMonth != null) {
                return ParsedRegistrationDateQuery(month = foundMonth, year = year)
            }
        }
    }

    return null
}

private fun matchesRegistrationDate(epochMillis: Long, parsed: ParsedRegistrationDateQuery?): Boolean {
    if (parsed == null || epochMillis <= 0L) return false
    val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val month = cal.get(Calendar.MONTH) + 1
    val year = cal.get(Calendar.YEAR)
    if (parsed.day != null && day != parsed.day) return false
    if (parsed.month != null && month != parsed.month) return false
    if (parsed.year != null && year != parsed.year) return false
    return true
}

private val ISO_DAILY_PERIOD_REGEX = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")

private fun matchesSubmissionDate(sub: TaskSubmission, parsed: ParsedRegistrationDateQuery?): Boolean {
    if (parsed == null) return false
    // 1) Match ISO daily periodKey (YYYY-MM-DD) when present
    ISO_DAILY_PERIOD_REGEX.matchEntire(sub.periodKey.trim())?.let { m ->
        val pYear = m.groupValues[1].toIntOrNull()
        val pMonth = m.groupValues[2].toIntOrNull()
        val pDay = m.groupValues[3].toIntOrNull()
        if (pYear != null && pMonth != null && pDay != null) {
            val dayOk = parsed.day == null || pDay == parsed.day
            val monthOk = parsed.month == null || pMonth == parsed.month
            val yearOk = parsed.year == null || pYear == parsed.year
            if (dayOk && monthOk && yearOk) return true
        }
    }
    // 2) Match submission timestamp calendar date (covers weekly, once, and logged date)
    return matchesRegistrationDate(sub.submittedAt, parsed)
}

private fun taskFrequencySortRank(frequency: String): Int = when (frequency.lowercase()) {
    "daily" -> 0
    "weekly" -> 1
    "once" -> 2
    else -> 3
}

private data class LeaderboardFilteredRow(
    val entry: LeaderboardEntry,
    val matchedTaskSubs: List<TaskSubmission>,
    val matchedByDate: Boolean
)

private data class AdminLeaderboardChipCounts(
    val allCount: Int,
    val referralBonusUsersCount: Int,
    val newParticipantsCount: Int,
    val taskMatchedUsersCountById: Map<String, Int>
)

private fun shortAdminTaskChipLabel(title: String): String = when {
    title.contains("قراءة الإنجيل") -> "الإنجيل"
    title.contains("الأجبية") -> "الأجبية"
    title.contains("صلاة يسوع") -> "صلاة يسوع"
    title.contains("الصوم الانقطاعي") && (title.contains("ميطان") || title.contains("مطان")) -> "الصوم"
    title.contains("الصوم الانقطاعي") -> "الصوم"
    title.contains("ميطان") || title.contains("مطان") -> "المطانيات"
    title.contains("القداس") -> "القداس"
    title.contains("كيهك") -> "كيهك"
    title.contains("الاجتماع") -> "الاجتماع"
    title.contains("تجسد الكلمة") && title.contains("قراءة") -> "الكتاب"
    title.contains("المسابقة") -> "المسابقة"
    title.contains("الاعتراف") -> "الاعتراف"
    title.length > 14 -> title.take(13) + "…"
    else -> title
}

private data class BonusRecordItem(
    val entry: LeaderboardEntry,
    val submission: TaskSubmission,
    val delta: Int
)

private val BONUS_ADMIN_NOTE_REGEX = Regex("\\(([+-]?\\d+)\\s*نقطة\\)")
private val BONUS_TITLE_REGEX = Regex("\\(([+-]?\\d+)\\)")

private fun extractBonusDelta(sub: TaskSubmission): Int {
    BONUS_ADMIN_NOTE_REGEX.find(sub.adminNote)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
        return it
    }
    BONUS_TITLE_REGEX.find(sub.taskTitle)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
        return it
    }
    return sub.points
}

private data class QuizReviewPreviewTarget(
    val userName: String,
    val weekNumber: Int,
    val submission: TaskSubmission
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminLeaderboardAndUsersTab(
    entries: List<LeaderboardEntry>,
    allUsers: List<YouthUser>,
    allTasks: List<ChallengeTask>,
    allSubmissions: List<TaskSubmission>,
    referralCodeByUserId: Map<String, String>,
    onUpdateSubmissionStatus: (String, SubmissionStatus, Int?, Int?) -> Unit,
    onAddUserClick: () -> Unit,
    onBonusClick: (LeaderboardEntry) -> Unit,
    onEditBonusRecordClick: (LeaderboardEntry, TaskSubmission, Int) -> Unit,
    onDeleteBonusRecordClick: (LeaderboardEntry, TaskSubmission, Int) -> Unit,
    onEditUserClick: (LeaderboardEntry) -> Unit,
    onDeleteUserClick: (LeaderboardEntry) -> Unit,
    onAdminUnlinkReferral: (String) -> Unit,
    onNoPhoneFeedback: () -> Unit,
    onExportParticipantExcel: (LeaderboardEntry) -> Unit,
    onApproveQuizRetryClick: (TaskSubmission, Int, String?) -> Unit,
    onSetQuizReviewVisibility: (String, Boolean) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val pointsTextColor = if (isDark) BrightGold else MidnightTeal
    val prizeAccentColor = if (isDark) Color(0xFFF3A7B4) else NativityBurgundy
    val deleteAccentColor = if (isDark) Color(0xFFFF8A96) else RejectedRed

    var query by remember { mutableStateOf("") }
    var selectedTaskId by remember { mutableStateOf<String?>(null) }
    var expandedUserId by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf("approved") }
    var showTop50ShareDialog by remember { mutableStateOf(false) }
    var reviewPreviewTarget by remember { mutableStateOf<QuizReviewPreviewTarget?>(null) }

    val activeTasks = remember(allTasks) {
        allTasks
            .filter { it.isActive }
            .sortedWith(compareBy<ChallengeTask>({ taskFrequencySortRank(it.frequency) }, { it.sortOrder }))
    }
    val taskTitleById = remember(allTasks) { allTasks.associate { it.id to it.title } }
    val taskOrderById = remember(allTasks) { allTasks.associate { it.id to it.sortOrder } }
    fun sortSubsGroupedByTask(list: List<TaskSubmission>): List<TaskSubmission> =
        list.sortedWith(
            compareBy<TaskSubmission>(
                { taskOrderById[it.taskId] ?: Int.MAX_VALUE },
                { it.taskTitle },
                { it.taskId }
            ).thenByDescending { it.submittedAt }
        )

    val submissionsByUser = remember(allSubmissions) {
        val isTrialNow = FastCalendar.isTrialMode()
        val counted = if (isTrialNow) {
            allSubmissions
        } else {
            allSubmissions.filter { FastCalendar.isOfficialSubmission(it) }
        }
        counted
            .filterNot {
                ReferralEngine.isReferralLinkSubmission(it) ||
                    (it.points == 0 && it.periodKey.startsWith("BONUS_"))
            }
            .sortedByDescending { it.submittedAt }
            .groupBy { it.userId }
    }

    val bonusRecordsByUser = remember(allSubmissions) {
        allSubmissions
            .filter {
                it.periodKey.startsWith("BONUS_") && it.status != SubmissionStatus.REJECTED.key
            }
            .sortedByDescending { it.submittedAt }
            .groupBy { it.userId }
            .mapValues { (_, list) -> list.map { sub -> sub to extractBonusDelta(sub) } }
    }

    val referralBonusFilterId = "__REFERRAL_BONUS_150__"
    val referralBonusFilterLabel = "بونص دعوة +150"
    val newParticipantsFilterId = "__NEW_PARTICIPANTS__"
    val normalizedQuery = remember(query) { normalizeArabicSearch(query) }
    val parsedDateQuery = remember(query) { parseRegistrationDateQuery(query) }
    val todayDateQuery = remember {
        val cal = Calendar.getInstance()
        ParsedRegistrationDateQuery(
            day = cal.get(Calendar.DAY_OF_MONTH),
            month = cal.get(Calendar.MONTH) + 1,
            year = cal.get(Calendar.YEAR)
        )
    }
    val todayDateLabel = remember(todayDateQuery) {
        val dd = (todayDateQuery.day ?: 1).toString().padStart(2, '0')
        val mm = (todayDateQuery.month ?: 1).toString().padStart(2, '0')
        "$dd/$mm/${todayDateQuery.year}"
    }
    val isReferralBonusFilter = selectedTaskId == referralBonusFilterId
    val isNewParticipantsFilter = selectedTaskId == newParticipantsFilterId
    val effectiveNewDateQuery = parsedDateQuery ?: todayDateQuery
    val selectedTask = remember(activeTasks, selectedTaskId, isReferralBonusFilter, isNewParticipantsFilter) {
        if (selectedTaskId != null && !isReferralBonusFilter && !isNewParticipantsFilter) {
            activeTasks.firstOrNull { it.id == selectedTaskId }
        } else {
            null
        }
    }
    val chipCounts = remember(entries, submissionsByUser, parsedDateQuery, effectiveNewDateQuery) {
        var allCount = 0
        var refCount = 0
        var newUsersCount = 0
        val taskCounts = HashMap<String, Int>()
        entries.forEach { entry ->
            val userSubs = submissionsByUser[entry.user.id].orEmpty()
            val validTaskSubs = userSubs.filter { s ->
                s.status != SubmissionStatus.REJECTED.key &&
                    !ReferralEngine.isSystemOrBonusSubmission(s) &&
                    (parsedDateQuery == null || matchesSubmissionDate(s, parsedDateQuery))
            }
            if (parsedDateQuery == null || validTaskSubs.isNotEmpty()) {
                allCount += 1
            }
            if (userSubs.any { s ->
                    s.status == SubmissionStatus.APPROVED.key &&
                        ReferralEngine.isReferralBonusSubmission(s) &&
                        (parsedDateQuery == null || matchesSubmissionDate(s, parsedDateQuery))
                }
            ) {
                refCount += 1
            }
            if (matchesRegistrationDate(entry.user.createdAt, effectiveNewDateQuery)) {
                newUsersCount += 1
            }
            val seenForUser = HashSet<String>()
            validTaskSubs.forEach { s ->
                if (seenForUser.add(s.taskId)) {
                    taskCounts[s.taskId] = (taskCounts[s.taskId] ?: 0) + 1
                }
            }
        }
        AdminLeaderboardChipCounts(
            allCount = allCount,
            referralBonusUsersCount = refCount,
            newParticipantsCount = newUsersCount,
            taskMatchedUsersCountById = taskCounts
        )
    }
    val allChipCount = chipCounts.allCount
    val referralBonusUsersCount = chipCounts.referralBonusUsersCount
    val newParticipantsCount = chipCounts.newParticipantsCount
    val taskMatchedUsersCountById = chipCounts.taskMatchedUsersCountById

    val filteredWithMatches = remember(
        entries,
        submissionsByUser,
        referralCodeByUserId,
        selectedTaskId,
        isReferralBonusFilter,
        isNewParticipantsFilter,
        effectiveNewDateQuery,
        normalizedQuery,
        parsedDateQuery,
        query,
        taskTitleById
    ) {
        val rawQ = query.trim()
        val digitsQ = normalizeSearchDigits(rawQ)
        val mapped = entries.mapNotNull { entry ->
            val userSubs = submissionsByUser[entry.user.id].orEmpty()
            val validTaskSubs = userSubs.filter {
                it.status != SubmissionStatus.REJECTED.key && !ReferralEngine.isSystemOrBonusSubmission(it)
            }

            // New Participants filter: strictly matches registration date (createdAt),
            // showing BOTH those who completed tasks on that date and those who didn't.
            if (isNewParticipantsFilter) {
                if (!matchesRegistrationDate(entry.user.createdAt, effectiveNewDateQuery)) {
                    return@mapNotNull null
                }
                val sameDateTaskSubs = validTaskSubs.filter {
                    matchesSubmissionDate(it, effectiveNewDateQuery)
                }

                if (normalizedQuery.isNotEmpty() && parsedDateQuery == null) {
                    val refCode = referralCodeByUserId[entry.user.id].orEmpty()
                    val nameOrPhoneOrCodeMatch =
                        normalizeArabicSearch(entry.user.fullName).contains(normalizedQuery) ||
                            entry.user.phone.contains(rawQ) ||
                            (digitsQ.isNotEmpty() && (
                                normalizeSearchDigits(entry.user.phone).contains(digitsQ) ||
                                    (refCode.isNotEmpty() && refCode.contains(digitsQ))
                                ))

                    val queryTaskSubs = sameDateTaskSubs.filter { s ->
                        val liveTitle = taskTitleById[s.taskId].orEmpty()
                        normalizeArabicSearch(s.taskTitle).contains(normalizedQuery) ||
                            normalizeArabicSearch(liveTitle).contains(normalizedQuery)
                    }

                    if (!nameOrPhoneOrCodeMatch && queryTaskSubs.isEmpty()) return@mapNotNull null

                    return@mapNotNull LeaderboardFilteredRow(
                        entry = entry,
                        matchedTaskSubs = if (queryTaskSubs.isNotEmpty()) queryTaskSubs else sameDateTaskSubs,
                        matchedByDate = true
                    )
                }

                return@mapNotNull LeaderboardFilteredRow(
                    entry = entry,
                    matchedTaskSubs = sameDateTaskSubs,
                    matchedByDate = true
                )
            }

            val chipMatchedSubs = when {
                isReferralBonusFilter -> userSubs.filter {
                    it.status == SubmissionStatus.APPROVED.key &&
                        ReferralEngine.isReferralBonusSubmission(it)
                }
                selectedTaskId != null -> validTaskSubs.filter { it.taskId == selectedTaskId }
                else -> emptyList()
            }
            if (selectedTaskId != null && chipMatchedSubs.isEmpty()) return@mapNotNull null

            if (normalizedQuery.isEmpty()) {
                return@mapNotNull LeaderboardFilteredRow(
                    entry = entry,
                    matchedTaskSubs = chipMatchedSubs,
                    matchedByDate = false
                )
            }

            // Date query filters strictly by task execution date (NOT registration date)
            if (parsedDateQuery != null) {
                val datePool = if (selectedTaskId != null) chipMatchedSubs else validTaskSubs
                val dateMatchedSubs = datePool.filter { matchesSubmissionDate(it, parsedDateQuery) }
                if (dateMatchedSubs.isEmpty()) return@mapNotNull null
                return@mapNotNull LeaderboardFilteredRow(
                    entry = entry,
                    matchedTaskSubs = dateMatchedSubs,
                    matchedByDate = true
                )
            }

            val refCode = referralCodeByUserId[entry.user.id].orEmpty()
            val nameOrPhoneOrCodeMatch =
                normalizeArabicSearch(entry.user.fullName).contains(normalizedQuery) ||
                    entry.user.phone.contains(rawQ) ||
                    (digitsQ.isNotEmpty() && (
                        normalizeSearchDigits(entry.user.phone).contains(digitsQ) ||
                            (refCode.isNotEmpty() && refCode.contains(digitsQ))
                        ))

            val queryPool = if (selectedTaskId != null) chipMatchedSubs else validTaskSubs
            val queryTaskSubs = queryPool.filter { s ->
                val isRefBonus = ReferralEngine.isReferralBonusSubmission(s)
                val liveTitle = if (isRefBonus) referralBonusFilterLabel else taskTitleById[s.taskId].orEmpty()
                normalizeArabicSearch(s.taskTitle).contains(normalizedQuery) ||
                    normalizeArabicSearch(liveTitle).contains(normalizedQuery) ||
                    (isRefBonus && normalizeArabicSearch(s.note).contains(normalizedQuery))
            }

            if (!nameOrPhoneOrCodeMatch && queryTaskSubs.isEmpty()) return@mapNotNull null

            LeaderboardFilteredRow(
                entry = entry,
                matchedTaskSubs = if (queryTaskSubs.isNotEmpty()) queryTaskSubs else chipMatchedSubs,
                matchedByDate = false
            )
        }

        if (isNewParticipantsFilter) {
            mapped.sortedWith(
                compareByDescending<LeaderboardFilteredRow> { it.matchedTaskSubs.isNotEmpty() }
                    .thenByDescending { it.entry.totalApprovedPoints }
                    .thenByDescending { it.matchedTaskSubs.size }
                    .thenByDescending { it.entry.user.createdAt }
            )
        } else {
            mapped
        }
    }
    val newParticipantsDoneCount = remember(isNewParticipantsFilter, filteredWithMatches) {
        if (isNewParticipantsFilter) filteredWithMatches.count { it.matchedTaskSubs.isNotEmpty() } else 0
    }
    val newParticipantsNotDoneCount = if (isNewParticipantsFilter) {
        filteredWithMatches.size - newParticipantsDoneCount
    } else {
        0
    }
    val hasActiveFilter = normalizedQuery.isNotEmpty() || selectedTaskId != null

    var showInactivityPanel by remember { mutableStateOf(false) }

    val atRiskInactiveUsers = remember(allUsers, allSubmissions) {
        InactivityEngine.findAtRiskInactiveUsers(allUsers, allSubmissions)
    }
    val inactivityByUserId = remember(allUsers, allSubmissions) {
        allUsers.associate { u -> u.id to InactivityEngine.evaluateUserInactivity(u, allSubmissions) }
    }

    reviewPreviewTarget?.let { preview ->
        val previewQuiz = remember(preview.weekNumber) {
            AutoContentBank.getAutoWeeklyQuiz(context, preview.weekNumber)
        }
        AutoWeeklyQuizDialog(
            quiz = previewQuiz,
            userId = preview.submission.userId,
            adminPreview = true,
            reviewParticipantName = preview.userName,
            reviewSubmissionNote = preview.submission.note,
            completedPoints = preview.submission.points,
            onDismiss = { reviewPreviewTarget = null }
        )
    }

    if (showTop50ShareDialog) {
        val shareMessage = remember(entries) {
            LeaderboardShareFormatter.buildTop50Message(entries)
        }
        AlertDialog(
            onDismissRequest = { showTop50ShareDialog = false },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "مشاركة قائمة الأبطال الكاملة 🏆",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) BrightGold else MidnightTeal
                    )
                    Text(
                        text = "الترتيب الكامل مع إجمالي النقاط — جاهزة لجروب المتحدين",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "عدد الأبطال في القائمة: ${entries.size} بطل",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = ApprovedEmeraldBg,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "شامل إجمالي النقاط ✓",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ApprovedEmerald,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp)
                        ) {
                            Text(
                                text = shareMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareMessage)
                        }
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(sendIntent, "مشاركة قائمة الأبطال الكاملة")
                            )
                        }.onFailure {
                            onFeedback("تعذّر فتح نافذة المشاركة — استخدم زر النسخ")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApprovedEmerald),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("share_top50_whatsapp_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "مشاركة على واتساب",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Full Leaderboard", shareMessage))
                        onFeedback("تم نسخ قائمة الأبطال الكاملة بإجمالي النقاط — جاهزة للصق على الجروب 📋")
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("copy_top50_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "نسخ القائمة",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Exclusive Admin Leaderboard Header + Action Buttons (1:1:2 proportions)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MidnightTeal),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "لوحة الأبطال الحصرية وإدارة الشباب 🏆",
                        style = MaterialTheme.typography.titleMedium,
                        color = BrightGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (FastCalendar.isTrialMode()) {
                            "الوضع التجريبي مفعل حالياً 🧪 • اضغط على أي اسم لفتح التفاصيل والإجراءات."
                        } else {
                            "الترتيب الرسمي الحصري (30/11/2026 — 5/1/2027) • يُحذف تلقائياً من يتجاوز 5 أيام بدون تفاعل بعد تنبيه يوم 4 و 5."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Button 1 (1f): Add Participant
                        Button(
                            onClick = onAddUserClick,
                            colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("admin_add_new_user_button")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    Icons.Filled.PersonAdd,
                                    contentDescription = null,
                                    tint = MidnightTealDark,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "إضافة مشترك",
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    color = MidnightTealDark,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                        }

                        // Button 2 (1f): Toggle Inactive Youth List (closed by default)
                        val hasAtRisk = atRiskInactiveUsers.isNotEmpty()
                        OutlinedButton(
                            onClick = { showInactivityPanel = !showInactivityPanel },
                            border = BorderStroke(
                                width = 1.dp,
                                color = when {
                                    showInactivityPanel -> RejectedRed
                                    hasAtRisk -> RejectedRed.copy(alpha = 0.85f)
                                    else -> Color.White.copy(alpha = 0.3f)
                                }
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = when {
                                    showInactivityPanel -> RejectedRed
                                    hasAtRisk -> RejectedRed.copy(alpha = 0.28f)
                                    else -> Color.White.copy(alpha = 0.10f)
                                },
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("admin_inactivity_toggle_button")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Surface(
                                        color = if (hasAtRisk) RejectedRed else Color.White.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "${atRiskInactiveUsers.size}",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 0.5.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "غير متفاعلين",
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                        }

                        // Button 3 (1f): Share Top 50 Leaderboard (No Scores)
                        OutlinedButton(
                            onClick = { showTop50ShareDialog = true },
                            border = BorderStroke(1.dp, ApprovedEmerald.copy(alpha = 0.85f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = ApprovedEmerald.copy(alpha = 0.28f),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("admin_share_top50_button")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Share,
                                    contentDescription = "مشاركة الترتيب",
                                    tint = Color(0xFFA7F3D0),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "مشاركة الترتيب",
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    color = Color(0xFFECFDF5),
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }

        // Automatic Day 4 & Day 5 Inactivity Alert Panel (closed by default; opens only when button is tapped)
        if (showInactivityPanel) {
            item(key = "admin_inactivity_risk_panel") {
                val hasAtRisk = atRiskInactiveUsers.isNotEmpty()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (hasAtRisk) RejectedRedBg else ApprovedEmeraldBg,
                    border = BorderStroke(
                        1.dp,
                        if (hasAtRisk) RejectedRed.copy(alpha = 0.55f) else ApprovedEmerald.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_inactivity_risk_panel")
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
                            Text(
                                text = if (hasAtRisk) {
                                    "🚨 غير المتفاعلين (يوم 4 و 5) — ${atRiskInactiveUsers.size} مشارك قبل الحذف التلقائي"
                                } else {
                                    "✅ قائمة غير المتفاعلين (يوم 4 و 5)"
                                },
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (hasAtRisk) RejectedRed else ApprovedEmerald,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { showInactivityPanel = false }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "إغلاق قائمة غير المتفاعلين",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (!hasAtRisk) {
                            Text(
                                text = "لا يوجد مشاركون في مرحلة الخمول (يوم 4 أو 5 بدون تفاعل) حالياً — الجميع نشط! 🎉",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ApprovedEmerald
                            )
                        } else {
                            atRiskInactiveUsers.forEach { st ->
                                val isDay5 = st.stage == InactivityStage.WARNING_DAY_5
                                val stageColor = if (isDay5) RejectedRed else PendingAmber
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(0.8.dp, stageColor.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = st.user.fullName,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Surface(
                                                    color = stageColor,
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(
                                                        text = if (isDay5) "يوم 5 • يُحذف آخر اليوم" else "يوم 4 خمول",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color.White,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "آخر نشاط: ${st.lastActivityIso}",
                                                fontSize = 9.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Button(
                                            onClick = {
                                                if (st.user.phone.isBlank()) {
                                                    onNoPhoneFeedback()
                                                } else {
                                                    openWhatsAppChat(
                                                        context,
                                                        st.user.phone,
                                                        InactivityEngine.buildWhatsAppWarningMessage(st, APP_PUBLIC_SHARE_URL)
                                                    )
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                                            shape = RoundedCornerShape(9.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("admin_inactivity_wa_${st.user.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Chat,
                                                contentDescription = "تذكير واتساب",
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "تذكير واتساب",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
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

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("بحث بالاسم أو الموبايل أو كود الشير أو المهمة أو التاريخ...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                            }
                        }
                        IconButton(
                            onClick = {
                                val cal = Calendar.getInstance()
                                val initYear = parsedDateQuery?.year ?: cal.get(Calendar.YEAR)
                                val initMonth = (parsedDateQuery?.month?.minus(1)) ?: cal.get(Calendar.MONTH)
                                val initDay = parsedDateQuery?.day ?: cal.get(Calendar.DAY_OF_MONTH)
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        val dd = d.toString().padStart(2, '0')
                                        val mm = (m + 1).toString().padStart(2, '0')
                                        query = "$dd/$mm/$y"
                                    },
                                    initYear,
                                    initMonth,
                                    initDay
                                ).show()
                            },
                            modifier = Modifier.testTag("admin_search_date_picker_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = "اختيار تاريخ تنفيذ المهام",
                                tint = if (parsedDateQuery != null) {
                                    if (isDark) BrightGold else MidnightTeal
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_search_users_input")
            )
        }

        if (activeTasks.isNotEmpty() || referralBonusUsersCount > 0 || newParticipantsCount > 0) {
            item(key = "admin_task_filter_chips") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val allSelected = selectedTaskId == null
                    Surface(
                        color = if (allSelected) MidnightTeal else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (allSelected) WarmGold else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { selectedTaskId = null }
                    ) {
                        Text(
                            text = "الكل ($allChipCount)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            color = if (allSelected) BrightGold else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = if (isReferralBonusFilter) MidnightTeal else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isReferralBonusFilter) WarmGold else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                selectedTaskId = if (isReferralBonusFilter) null else referralBonusFilterId
                            }
                            .testTag("task_filter_chip_referral_bonus_150")
                    ) {
                        Text(
                            text = "دعوة ($referralBonusUsersCount)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            color = if (isReferralBonusFilter) BrightGold else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    activeTasks.forEach { task ->
                        val active = selectedTaskId == task.id
                        val taskCount = taskMatchedUsersCountById[task.id] ?: 0
                        Surface(
                            color = if (active) MidnightTeal else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (active) WarmGold else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { selectedTaskId = if (active) null else task.id }
                                .testTag("task_filter_chip_${task.id}")
                        ) {
                            Text(
                                text = "${shortAdminTaskChipLabel(task.title)} ($taskCount)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp
                                ),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                color = if (active) BrightGold else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Surface(
                        color = if (isNewParticipantsFilter) MidnightTeal else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isNewParticipantsFilter) WarmGold else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                selectedTaskId = if (isNewParticipantsFilter) null else newParticipantsFilterId
                            }
                            .testTag("task_filter_chip_new_participants")
                    ) {
                        Text(
                            text = "الجدد ($newParticipantsCount)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            color = if (isNewParticipantsFilter) BrightGold else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        if (hasActiveFilter) {
            item(key = "admin_search_summary") {
                Surface(
                    color = WarmGold.copy(alpha = if (isDark) 0.16f else 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, WarmGold.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                isNewParticipantsFilter && parsedDateQuery != null ->
                                    "المشتركون الجدد بتاريخ «${query.trim()}»: ${filteredWithMatches.size} مشترك (نفّذوا مهام: $newParticipantsDoneCount • لم ينفذوا: $newParticipantsNotDoneCount)"
                                isNewParticipantsFilter ->
                                    "المشتركون الجدد اليوم ($todayDateLabel): ${filteredWithMatches.size} مشترك (نفّذوا مهام: $newParticipantsDoneCount • لم ينفذوا: $newParticipantsNotDoneCount)"
                                parsedDateQuery != null && isReferralBonusFilter ->
                                    "حاصلون على «$referralBonusFilterLabel» بتاريخ «${query.trim()}»: ${filteredWithMatches.size} من ${entries.size} مشارك"
                                parsedDateQuery != null && selectedTask != null ->
                                    "نفّذوا «${shortAdminTaskChipLabel(selectedTask.title)}» بتاريخ «${query.trim()}»: ${filteredWithMatches.size} من ${entries.size} مشارك"
                                parsedDateQuery != null ->
                                    "نفّذوا مهام بتاريخ «${query.trim()}»: ${filteredWithMatches.size} من ${entries.size} مشارك"
                                isReferralBonusFilter ->
                                    "حاصلون على «$referralBonusFilterLabel»: ${filteredWithMatches.size} من ${entries.size} مشارك"
                                selectedTask != null ->
                                    "أتمّوا «${shortAdminTaskChipLabel(selectedTask.title)}»: ${filteredWithMatches.size} من ${entries.size} مشارك"
                                else ->
                                    "نتائج البحث: ${filteredWithMatches.size} من ${entries.size} مشارك"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = pointsTextColor,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                query = ""
                                selectedTaskId = null
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "مسح",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = pointsTextColor
                            )
                        }
                    }
                }
            }
        }

        if (filteredWithMatches.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isNewParticipantsFilter) {
                            "لا يوجد مشتركون جدد مسجّلون في هذا التاريخ — يمكنك اختيار تاريخ آخر من أيقونة التقويم أعلاه."
                        } else {
                            "لا يوجد مشاركون مطابقون للبحث."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(filteredWithMatches, key = { it.entry.user.id }) { row ->
                val entry = row.entry
                val matchedTaskSubs = row.matchedTaskSubs
                val matchedByDate = row.matchedByDate
                val isTop10 = entry.rank in 1..FastCalendar.TOP_PRIZE_RANKS
                val isExpanded = expandedUserId == entry.user.id
                val medalColor = when (entry.rank) {
                    1 -> MedalGold
                    2 -> MedalSilver
                    3 -> MedalBronze
                    else -> if (isTop10) MidnightTeal else MaterialTheme.colorScheme.outline
                }
                val matchedTaskSummary = remember(matchedTaskSubs, taskTitleById) {
                    if (matchedTaskSubs.isEmpty()) null
                    else {
                        val counts = LinkedHashMap<String, Int>()
                        matchedTaskSubs.forEach { s ->
                            val title = if (ReferralEngine.isReferralBonusSubmission(s)) {
                                referralBonusFilterLabel
                            } else {
                                shortAdminTaskChipLabel(taskTitleById[s.taskId] ?: s.taskTitle)
                            }
                            counts[title] = (counts[title] ?: 0) + 1
                        }
                        counts.entries.joinToString(" • ") { (t, c) -> if (c > 1) "$t (${c}×)" else t }
                    }
                }
                val joinedShortDate = remember(entry.user.createdAt) {
                    formatRegistrationDateShort(entry.user.createdAt)
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (isExpanded) 1.5.dp else if (entry.rank <= 3) 1.2.dp else 0.8.dp,
                        color = if (isExpanded) {
                            WarmGold
                        } else if (entry.rank <= 3) {
                            medalColor
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isExpanded) 3.dp else 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            if (isExpanded) {
                                expandedUserId = null
                            } else {
                                expandedUserId = entry.user.id
                                val rawSubs = submissionsByUser[entry.user.id].orEmpty()
                                val activeDateScope = parsedDateQuery ?: if (isNewParticipantsFilter) todayDateQuery else null
                                val dateScopedRaw = if (activeDateScope != null) {
                                    rawSubs.filter { matchesSubmissionDate(it, activeDateScope) }
                                } else {
                                    rawSubs
                                }
                                val scopedSubs = when {
                                    isNewParticipantsFilter ->
                                        dateScopedRaw.filter { !ReferralEngine.isSystemOrBonusSubmission(it) }
                                    isReferralBonusFilter ->
                                        dateScopedRaw.filter { ReferralEngine.isReferralBonusSubmission(it) }
                                    selectedTaskId != null ->
                                        dateScopedRaw.filter {
                                            it.taskId == selectedTaskId &&
                                                !ReferralEngine.isSystemOrBonusSubmission(it)
                                        }
                                    parsedDateQuery != null ->
                                        dateScopedRaw.filter { !ReferralEngine.isSystemOrBonusSubmission(it) }
                                    matchedTaskSubs.isNotEmpty() -> {
                                        val ids = matchedTaskSubs.map { it.taskId }.toSet()
                                        dateScopedRaw.filter {
                                            it.taskId in ids &&
                                                !ReferralEngine.isSystemOrBonusSubmission(it)
                                        }
                                    }
                                    else -> dateScopedRaw
                                }
                                statusFilter = if (scopedSubs.any { it.status == SubmissionStatus.APPROVED.key }) {
                                    "approved"
                                } else {
                                    "all"
                                }
                            }
                        }
                        .testTag("admin_user_row_${entry.user.id}")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Compact Summary Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(medalColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "#${entry.rank}",
                                    fontSize = 10.5.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = entry.user.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (entry.isTied) {
                                        Surface(
                                            color = WarmGold.copy(alpha = if (isDark) 0.24f else 0.16f),
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(0.8.dp, WarmGold.copy(alpha = 0.65f)),
                                            modifier = Modifier.testTag("tied_rank_badge_${entry.user.id}")
                                        ) {
                                            Text(
                                                text = "مكرر",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = pointsTextColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "اشتراك: $joinedShortDate",
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("user_joined_date_${entry.user.id}")
                                    )
                                    val userShareCode = referralCodeByUserId[entry.user.id]
                                    if (!userShareCode.isNullOrBlank()) {
                                        Surface(
                                            color = MidnightTeal.copy(alpha = if (isDark) 0.35f else 0.10f),
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.testTag("admin_user_ref_code_${entry.user.id}")
                                        ) {
                                            Text(
                                                text = "🎁 #$userShareCode",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDark) BrightGold else MidnightTeal,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    val userInact = inactivityByUserId[entry.user.id]
                                    if (userInact != null &&
                                        (userInact.stage == InactivityStage.WARNING_DAY_4 ||
                                            userInact.stage == InactivityStage.WARNING_DAY_5)
                                    ) {
                                        val isDay5 = userInact.stage == InactivityStage.WARNING_DAY_5
                                        Surface(
                                            color = if (isDay5) RejectedRed else PendingAmber,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = if (isDay5) "🚨 يوم 5" else "⏰ 4 أيام",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    if (matchedTaskSummary != null) {
                                        Text(
                                            text = if (matchedByDate) {
                                                "• 📅 (${matchedTaskSubs.size}) $matchedTaskSummary"
                                            } else {
                                                "• ✓ $matchedTaskSummary"
                                            },
                                            fontSize = 10.sp,
                                            lineHeight = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ApprovedEmerald,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    } else if (isNewParticipantsFilter) {
                                        Text(
                                            text = if (parsedDateQuery != null) {
                                                "• لم ينفذ مهام بهذا التاريخ"
                                            } else {
                                                "• لم ينفذ مهام اليوم"
                                            },
                                            fontSize = 10.sp,
                                            lineHeight = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PendingAmber,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = WarmGold.copy(alpha = if (isDark) 0.22f else 0.18f),
                                shape = RoundedCornerShape(7.dp)
                            ) {
                                Text(
                                    text = "${entry.totalApprovedPoints} نقطة",
                                    fontSize = 11.sp,
                                    color = pointsTextColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }

                            Icon(
                                imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (isExpanded) "إخفاء التفاصيل" else "عرض التفاصيل",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Expandable Details & Actions
                        AnimatedVisibility(visible = isExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                                // Ultra-compact Metadata + Single-Row Action Bar
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.35f else 0.45f),
                                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(1.dp)
                                            ) {
                                                Text(
                                                    text = "${if (entry.user.phone.isNotBlank()) "📱 ${entry.user.phone}" else "بدون رقم"} • ${formatTimestampArabic(entry.user.createdAt)}",
                                                    fontSize = 10.5.sp,
                                                    lineHeight = 13.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "بونص: ${entry.user.bonusPoints} • معلق: ${entry.pendingPoints} • معتمد: ${entry.approvedTasksCount}",
                                                    fontSize = 10.sp,
                                                    lineHeight = 13.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            if (isTop10 && entry.totalApprovedPoints > 0) {
                                                Surface(
                                                    color = prizeAccentColor.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.CardGiftcard,
                                                            contentDescription = null,
                                                            tint = prizeAccentColor,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                        Text(
                                                            text = "مؤهل",
                                                            fontSize = 9.5.sp,
                                                            color = prizeAccentColor,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // Compact Action Strip: Row 1 (WhatsApp, Bonus, Edit) + Row 2 (Delete + Export & Share Excel)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    if (entry.user.phone.isBlank()) {
                                                        onNoPhoneFeedback()
                                                    } else {
                                                        openWhatsAppChat(
                                                            context,
                                                            entry.user.phone,
                                                            "سلام ونعمة يا ${entry.user.fullName} ✨\nربنا يبارك جهادك في تحدي طريق المزود (مركزك الحالي #${entry.rank}${if (entry.isTied) " مكرر" else ""} برصيد ${entry.totalApprovedPoints} نقطة) — اجتماع أبو سيفين للشباب الخريجين"
                                                        )
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(34.dp)
                                                    .testTag("admin_whatsapp_${entry.user.id}")
                                            ) {
                                                Icon(Icons.Filled.Chat, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("واتساب", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                                            }

                                            Button(
                                                onClick = { onBonusClick(entry) },
                                                colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(34.dp)
                                                    .testTag("admin_bonus_${entry.user.id}")
                                            ) {
                                                Icon(Icons.Filled.AddCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("بونص / خصم", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                                            }

                                            OutlinedButton(
                                                onClick = { onEditUserClick(entry) },
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(34.dp)
                                                    .testTag("admin_edit_user_${entry.user.id}")
                                            ) {
                                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(13.dp))
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("تعديل / PIN", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { onDeleteUserClick(entry) },
                                                border = BorderStroke(1.dp, deleteAccentColor.copy(alpha = 0.7f)),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .weight(0.85f)
                                                    .height(34.dp)
                                                    .testTag("admin_delete_user_${entry.user.id}")
                                            ) {
                                                Icon(Icons.Filled.Delete, contentDescription = null, tint = deleteAccentColor, modifier = Modifier.size(13.dp))
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("حذف", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = deleteAccentColor, maxLines = 1)
                                            }

                                            val excelAccent = if (isDark) Color(0xFF4ADE80) else ApprovedEmerald
                                            OutlinedButton(
                                                onClick = { onExportParticipantExcel(entry) },
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    containerColor = if (isDark) ApprovedEmerald.copy(alpha = 0.16f) else ApprovedEmeraldBg,
                                                    contentColor = excelAccent
                                                ),
                                                border = BorderStroke(1.dp, excelAccent.copy(alpha = 0.55f)),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .weight(1.75f)
                                                    .height(34.dp)
                                                    .testTag("admin_export_user_excel_${entry.user.id}")
                                            ) {
                                                Icon(Icons.Filled.Download, contentDescription = null, tint = excelAccent, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "تصدير Excel ومشاركة",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = excelAccent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                // Bonus & Deduction Audit Log Section (Compact Single-Row Items)
                                val userBonusRecords = bonusRecordsByUser[entry.user.id].orEmpty()
                                val loggedBonusSum = userBonusRecords.sumOf { it.second }
                                val unloggedBonus = entry.user.bonusPoints - loggedBonusSum
                                if (userBonusRecords.isNotEmpty() || entry.user.bonusPoints != 0) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isDark) {
                                            WarmGold.copy(alpha = 0.12f)
                                        } else {
                                            Color(0xFFFFF8E6)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            WarmGold.copy(alpha = if (isDark) 0.45f else 0.55f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_user_bonus_history_${entry.user.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = WarmGold,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = "سجل البونص والخصم (${userBonusRecords.size})",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (isDark) BrightGold else MidnightTeal
                                                    )
                                                }
                                                val netSign = if (entry.user.bonusPoints > 0) "+" else ""
                                                val netBg = when {
                                                    entry.user.bonusPoints > 0 -> ApprovedEmeraldBg
                                                    entry.user.bonusPoints < 0 -> RejectedRedBg
                                                    else -> MaterialTheme.colorScheme.surface
                                                }
                                                val netFg = when {
                                                    entry.user.bonusPoints > 0 -> ApprovedEmerald
                                                    entry.user.bonusPoints < 0 -> RejectedRed
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                                Surface(
                                                    color = netBg,
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(
                                                        text = "الصافي: $netSign${entry.user.bonusPoints}",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = netFg,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }

                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                userBonusRecords.forEach { (bSub, delta) ->
                                                    val isPositive = delta >= 0
                                                    val deltaSign = if (isPositive) "+" else ""
                                                    Surface(
                                                        shape = RoundedCornerShape(9.dp),
                                                        color = MaterialTheme.colorScheme.surface,
                                                        border = BorderStroke(
                                                            0.7.dp,
                                                            MaterialTheme.colorScheme.outlineVariant
                                                        ),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("admin_user_bonus_row_${bSub.id}")
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 7.dp, vertical = 5.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Column(
                                                                modifier = Modifier.weight(1f),
                                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                ) {
                                                                    Text(
                                                                        text = if (isPositive) "بونص" else "خصم",
                                                                        fontSize = 11.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = MaterialTheme.colorScheme.onSurface
                                                                    )
                                                                    Surface(
                                                                        color = if (isPositive) ApprovedEmeraldBg else RejectedRedBg,
                                                                        shape = RoundedCornerShape(5.dp)
                                                                    ) {
                                                                        Text(
                                                                            text = "$deltaSign$delta",
                                                                            fontSize = 9.5.sp,
                                                                            fontWeight = FontWeight.ExtraBold,
                                                                            color = if (isPositive) ApprovedEmerald else RejectedRed,
                                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                                        )
                                                                    }
                                                                    Text(
                                                                        text = formatTimestampArabic(bSub.submittedAt),
                                                                        fontSize = 9.5.sp,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                                if (bSub.note.isNotBlank()) {
                                                                    Text(
                                                                        text = "«${bSub.note.trim()}»",
                                                                        fontSize = 10.sp,
                                                                        lineHeight = 12.sp,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                            }

                                                            Row(
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                OutlinedButton(
                                                                    onClick = {
                                                                        onEditBonusRecordClick(entry, bSub, delta)
                                                                    },
                                                                    shape = RoundedCornerShape(7.dp),
                                                                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                                                                    modifier = Modifier
                                                                        .height(30.dp)
                                                                        .testTag("admin_bonus_edit_${bSub.id}")
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.Edit,
                                                                        contentDescription = "تعديل سجل البونص",
                                                                        modifier = Modifier.size(12.dp)
                                                                    )
                                                                    Spacer(modifier = Modifier.width(2.dp))
                                                                    Text("تعديل", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                                }

                                                                OutlinedButton(
                                                                    onClick = {
                                                                        onDeleteBonusRecordClick(entry, bSub, delta)
                                                                    },
                                                                    border = BorderStroke(1.dp, deleteAccentColor.copy(alpha = 0.7f)),
                                                                    shape = RoundedCornerShape(7.dp),
                                                                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                                                                    modifier = Modifier
                                                                        .height(30.dp)
                                                                        .testTag("admin_bonus_delete_${bSub.id}")
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.Delete,
                                                                        contentDescription = "إلغاء وحذف سجل البونص",
                                                                        tint = deleteAccentColor,
                                                                        modifier = Modifier.size(12.dp)
                                                                    )
                                                                    Spacer(modifier = Modifier.width(2.dp))
                                                                    Text(
                                                                        text = "حذف",
                                                                        fontSize = 10.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = deleteAccentColor
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                                if (unloggedBonus != 0) {
                                                    val uSign = if (unloggedBonus > 0) "+" else ""
                                                    Surface(
                                                        shape = RoundedCornerShape(9.dp),
                                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                                        border = BorderStroke(
                                                            0.7.dp,
                                                            WarmGold.copy(alpha = 0.55f)
                                                        ),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("admin_user_bonus_unlogged_${entry.user.id}")
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 8.dp, vertical = 5.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "بونص سابق ($uSign$unloggedBonus) • قبل السجل التفصيلي",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            TextButton(
                                                                onClick = { onBonusClick(entry) },
                                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                                modifier = Modifier.height(28.dp)
                                                            ) {
                                                                Text(
                                                                    text = "بونص/خصم",
                                                                    fontSize = 10.sp,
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

                                // Referral & Share Details Card (Code, Referrer + Unlink, Invited Friends)
                                val userRefSummary = remember(entry.user.id, allUsers, allSubmissions) {
                                    ReferralEngine.getUserReferralSummary(
                                        userId = entry.user.id,
                                        users = allUsers,
                                        submissions = allSubmissions
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = WarmGold.copy(alpha = if (isDark) 0.14f else 0.10f),
                                    border = BorderStroke(0.8.dp, WarmGold.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_user_referral_card_${entry.user.id}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 9.dp, vertical = 7.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "🎁 كود الشير: #${userRefSummary.myCode}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDark) BrightGold else MidnightTeal
                                            )
                                            if (userRefSummary.totalEarnedReferralBonus > 0) {
                                                Surface(
                                                    color = ApprovedEmeraldBg,
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(
                                                        text = "بونص شير: +${userRefSummary.totalEarnedReferralBonus}",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = ApprovedEmerald,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }

                                        userRefSummary.referredBy?.let { refBy ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "بدعوة من: ${refBy.referrerName} (#${refBy.referrerCode}) • دخول: ${refBy.joinDateIso} • ${refBy.myActiveDaysCount}/7 أيام",
                                                    fontSize = 10.sp,
                                                    lineHeight = 13.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                OutlinedButton(
                                                    onClick = { onAdminUnlinkReferral(refBy.link.submissionId) },
                                                    border = BorderStroke(0.9.dp, deleteAccentColor.copy(alpha = 0.7f)),
                                                    shape = RoundedCornerShape(7.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .testTag("admin_unlink_referral_${entry.user.id}")
                                                ) {
                                                    Text(
                                                        text = "إلغاء الربط",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = deleteAccentColor
                                                    )
                                                }
                                            }
                                        }

                                        if (userRefSummary.invitedFriends.isNotEmpty()) {
                                            Text(
                                                text = "المشتركون المدعوّون برقمه (${userRefSummary.invitedFriends.size}):",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                userRefSummary.invitedFriends.forEach { friend ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "• ${friend.inviteeName} (دخول ${friend.joinDateIso})",
                                                            fontSize = 10.sp,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = if (friend.bonusAwarded) {
                                                                "✅ +150"
                                                            } else {
                                                                "${friend.activeDaysCount.coerceAtMost(friend.requiredDays)}/${friend.requiredDays} أيام"
                                                            },
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (friend.bonusAwarded) ApprovedEmerald else PendingAmber
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Participant Submissions Breakdown & Single-Row Status Controls
                                val rawUserSubs = submissionsByUser[entry.user.id].orEmpty()
                                val activeDateScope = parsedDateQuery ?: if (isNewParticipantsFilter) todayDateQuery else null
                                val dateScopedRaw = if (activeDateScope != null) {
                                    rawUserSubs.filter { matchesSubmissionDate(it, activeDateScope) }
                                } else {
                                    rawUserSubs
                                }
                                val activeTaskFilterIds = when {
                                    isReferralBonusFilter || isNewParticipantsFilter -> null
                                    selectedTaskId != null -> setOf(selectedTaskId!!)
                                    parsedDateQuery == null && matchedTaskSubs.isNotEmpty() ->
                                        matchedTaskSubs.map { it.taskId }.toSet()
                                    else -> null
                                }
                                val activeTaskFilterLabel = when {
                                    isNewParticipantsFilter && parsedDateQuery != null ->
                                        "الجدد بتاريخ ${query.trim()} • مهام نفس التاريخ"
                                    isNewParticipantsFilter ->
                                        "الجدد اليوم ($todayDateLabel) • مهام اليوم"
                                    parsedDateQuery != null && isReferralBonusFilter ->
                                        "تاريخ ${query.trim()} • $referralBonusFilterLabel"
                                    parsedDateQuery != null && selectedTask != null ->
                                        "تاريخ ${query.trim()} • ${shortAdminTaskChipLabel(selectedTask.title)}"
                                    parsedDateQuery != null ->
                                        "مهام تاريخ ${query.trim()} فقط"
                                    isReferralBonusFilter -> referralBonusFilterLabel
                                    selectedTask != null -> shortAdminTaskChipLabel(selectedTask.title)
                                    activeTaskFilterIds != null && matchedTaskSummary != null -> matchedTaskSummary
                                    else -> null
                                }
                                val userSubs = sortSubsGroupedByTask(
                                    when {
                                        isNewParticipantsFilter ->
                                            dateScopedRaw.filter { !ReferralEngine.isSystemOrBonusSubmission(it) }
                                        isReferralBonusFilter ->
                                            dateScopedRaw.filter { ReferralEngine.isReferralBonusSubmission(it) }
                                        activeTaskFilterIds != null ->
                                            dateScopedRaw.filter {
                                                it.taskId in activeTaskFilterIds &&
                                                    !ReferralEngine.isSystemOrBonusSubmission(it)
                                            }
                                        parsedDateQuery != null ->
                                            dateScopedRaw.filter { !ReferralEngine.isSystemOrBonusSubmission(it) }
                                        else -> dateScopedRaw
                                    }
                                )
                                val approvedSubs = userSubs.filter { it.status == SubmissionStatus.APPROVED.key }
                                val pendingSubs = userSubs.filter { it.status == SubmissionStatus.PENDING.key }
                                val rejectedSubs = userSubs.filter { it.status == SubmissionStatus.REJECTED.key }
                                val visibleSubs = when (statusFilter) {
                                    "approved" -> approvedSubs
                                    "pending" -> pendingSubs
                                    "rejected" -> rejectedSubs
                                    else -> userSubs
                                }

                                // Approved Weekly Quizzes — Admin Per-User & Per-Week Review Visibility
                                val approvedQuizzes = remember(rawUserSubs) {
                                    rawUserSubs
                                        .filter {
                                            it.status == SubmissionStatus.APPROVED.key &&
                                                AutoContentBank.extractQuizWeekFromPeriodKey(it.periodKey) != null
                                        }
                                        .sortedBy { AutoContentBank.extractQuizWeekFromPeriodKey(it.periodKey) ?: 0 }
                                }
                                if (approvedQuizzes.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            (if (isDark) BrightGold else MidnightTeal).copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "👁️ مراجعة إجابات المسابقات المعتمدة (${approvedQuizzes.size})",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDark) BrightGold else MidnightTeal
                                            )
                                            Text(
                                                text = "تحكم بإظهار أو إخفاء إجابات الصح والخطأ لهذا المشترك بعد الاعتماد",
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            approvedQuizzes.forEach { qSub ->
                                                val weekNum = AutoContentBank.extractQuizWeekFromPeriodKey(qSub.periodKey) ?: 1
                                                val quizMeta = remember(weekNum) {
                                                    AutoContentBank.getAutoWeeklyQuiz(context, weekNum)
                                                }
                                                val reviewAllowed = AutoContentBank.isQuizReviewAllowedFromAdminNote(qSub.adminNote)
                                                Surface(
                                                    shape = RoundedCornerShape(9.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("quiz_review_control_${qSub.id}")
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(5.dp)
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
                                                                Text(
                                                                    text = quizMeta.titleAr,
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = MaterialTheme.colorScheme.onSurface,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Surface(
                                                                    color = WarmGold.copy(alpha = 0.22f),
                                                                    shape = RoundedCornerShape(5.dp)
                                                                ) {
                                                                    Text(
                                                                        text = "${qSub.points}/${quizMeta.maxPoints}",
                                                                        fontSize = 9.5.sp,
                                                                        fontWeight = FontWeight.ExtraBold,
                                                                        color = pointsTextColor,
                                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                                    )
                                                                }
                                                            }
                                                            Surface(
                                                                color = if (reviewAllowed) ApprovedEmeraldBg else MaterialTheme.colorScheme.surfaceVariant,
                                                                shape = RoundedCornerShape(50)
                                                            ) {
                                                                Text(
                                                                    text = if (reviewAllowed) "ظاهرة للمشترك 👁️" else "مخفية 🙈",
                                                                    fontSize = 9.5.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = if (reviewAllowed) ApprovedEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                                )
                                                            }
                                                        }
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            if (reviewAllowed) {
                                                                OutlinedButton(
                                                                    onClick = { onSetQuizReviewVisibility(qSub.id, false) },
                                                                    border = BorderStroke(1.dp, deleteAccentColor.copy(alpha = 0.65f)),
                                                                    shape = RoundedCornerShape(8.dp),
                                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .heightIn(min = 48.dp)
                                                                        .testTag("toggle_quiz_review_${qSub.id}")
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.VisibilityOff,
                                                                        contentDescription = null,
                                                                        tint = deleteAccentColor,
                                                                        modifier = Modifier.size(14.dp)
                                                                    )
                                                                    Spacer(modifier = Modifier.width(4.dp))
                                                                    Text(
                                                                        text = "إخفاء الإجابات",
                                                                        fontSize = 10.5.sp,
                                                                        fontWeight = FontWeight.ExtraBold,
                                                                        color = deleteAccentColor
                                                                    )
                                                                }
                                                            } else {
                                                                Button(
                                                                    onClick = { onSetQuizReviewVisibility(qSub.id, true) },
                                                                    colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                                                                    shape = RoundedCornerShape(8.dp),
                                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .heightIn(min = 48.dp)
                                                                        .testTag("toggle_quiz_review_${qSub.id}")
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.Visibility,
                                                                        contentDescription = null,
                                                                        tint = BrightGold,
                                                                        modifier = Modifier.size(14.dp)
                                                                    )
                                                                    Spacer(modifier = Modifier.width(4.dp))
                                                                    Text(
                                                                        text = "إظهار للمشترك",
                                                                        fontSize = 10.5.sp,
                                                                        fontWeight = FontWeight.ExtraBold,
                                                                        color = BrightGold
                                                                    )
                                                                }
                                                            }
                                                            OutlinedButton(
                                                                onClick = {
                                                                    reviewPreviewTarget = QuizReviewPreviewTarget(
                                                                        userName = entry.user.fullName,
                                                                        weekNumber = weekNum,
                                                                        submission = qSub
                                                                    )
                                                                },
                                                                shape = RoundedCornerShape(8.dp),
                                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                                modifier = Modifier
                                                                    .heightIn(min = 48.dp)
                                                                    .testTag("preview_user_quiz_${qSub.id}")
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.MenuBook,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                Text(
                                                                    text = "معاينة",
                                                                    fontSize = 10.5.sp,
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

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isDark) {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    } else {
                                        Color(0xFFFAF6EC)
                                    },
                                    border = BorderStroke(
                                        0.8.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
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
                                                Text(
                                                    text = "تفاصيل المهام (${userSubs.size})",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isDark) BrightGold else MidnightTeal
                                                )
                                                if (activeTaskFilterLabel != null) {
                                                    Surface(
                                                        color = ApprovedEmeraldBg,
                                                        shape = RoundedCornerShape(50),
                                                        modifier = Modifier.testTag("admin_active_task_scope_badge_${entry.user.id}")
                                                    ) {
                                                        Text(
                                                            text = "فلتر: $activeTaskFilterLabel",
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = ApprovedEmerald,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (entry.user.bonusPoints != 0) {
                                                Surface(
                                                    color = WarmGold.copy(alpha = 0.22f),
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    val sign = if (entry.user.bonusPoints > 0) "+" else ""
                                                    Text(
                                                        text = "بونص: $sign${entry.user.bonusPoints}",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = pointsTextColor,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }

                                        // Slim Filter Chips Row
                                        val filterOptions = listOf(
                                            "approved" to "معتمد (${approvedSubs.size})",
                                            "pending" to "معلق (${pendingSubs.size})",
                                            "rejected" to "مرفوض (${rejectedSubs.size})",
                                            "all" to "الكل (${userSubs.size})"
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            filterOptions.forEach { (key, label) ->
                                                val selected = statusFilter == key
                                                Surface(
                                                    color = if (selected) {
                                                        if (isDark) WarmGold else MidnightTeal
                                                    } else {
                                                        MaterialTheme.colorScheme.surface
                                                    },
                                                    border = if (selected) null else BorderStroke(
                                                        0.8.dp,
                                                        MaterialTheme.colorScheme.outlineVariant
                                                    ),
                                                    shape = RoundedCornerShape(7.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(28.dp)
                                                        .clip(RoundedCornerShape(7.dp))
                                                        .clickable { statusFilter = key }
                                                        .testTag("admin_user_subs_filter_$key")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = label,
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            color = if (selected) {
                                                                if (isDark) MidnightTealDark else Color.White
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurfaceVariant
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (visibleSubs.isEmpty()) {
                                            Text(
                                                text = when (statusFilter) {
                                                    "approved" -> "لا توجد مهام معتمدة لهذا المشارك بعد."
                                                    "pending" -> "لا توجد مهام معلقة حالياً."
                                                    "rejected" -> "لا توجد مهام مرفوضة."
                                                    else -> "لم يسجل هذا المشارك أي مهام بعد."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(vertical = 6.dp)
                                            )
                                        } else {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                visibleSubs.forEachIndexed { subIdx, sub ->
                                                    val isNewTaskGroup =
                                                        subIdx > 0 && visibleSubs[subIdx - 1].taskId != sub.taskId
                                                    if (isNewTaskGroup) {
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                    }
                                                    val isApproved = sub.status == SubmissionStatus.APPROVED.key
                                                    val isPending = sub.status == SubmissionStatus.PENDING.key
                                                    val isRejected = sub.status == SubmissionStatus.REJECTED.key
                                                    val profileQuizWeek = AutoContentBank.extractQuizWeekFromPeriodKey(sub.periodKey)
                                                    val profileRetryReq = if (profileQuizWeek != null) AutoContentBank.parseQuizRetryRequestFromNote(sub.note) else null
                                                    val profileRetryApproval = if (profileQuizWeek != null) AutoContentBank.parseQuizRetryApprovalFromAdminNote(sub.adminNote) else null
                                                    val profileAttemptsUsed = if (profileQuizWeek != null) maxOf(1, AutoContentBank.parseQuizAttemptsFromNote(sub.note).attemptsUsed) else 0
                                                    val profileCurrentGranted = if (profileRetryApproval?.approved == true) (profileRetryApproval.grantedAttempt ?: 2) else 0
                                                    val profileNextTargetAttempt = maxOf(profileAttemptsUsed + 1, profileCurrentGranted + 1, 2)
                                                    val profileCanUnlockRetry =
                                                        profileQuizWeek != null && profileNextTargetAttempt <= 10

                                                    Surface(
                                                        shape = RoundedCornerShape(9.dp),
                                                        color = MaterialTheme.colorScheme.surface,
                                                        border = BorderStroke(
                                                            0.7.dp,
                                                            if (isNewTaskGroup) WarmGold.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
                                                        ),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("admin_user_sub_${sub.id}")
                                                    ) {
                                                        Column(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 7.dp, vertical = 5.dp),
                                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            // Single Horizontal Row: Task Details (Start) + Compact Action Buttons (End)
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Column(
                                                                    modifier = Modifier.weight(1f),
                                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                                ) {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                    ) {
                                                                        Text(
                                                                            text = sub.taskTitle,
                                                                            fontSize = 11.5.sp,
                                                                            lineHeight = 14.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = MaterialTheme.colorScheme.onSurface,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis,
                                                                            modifier = Modifier.weight(1f, fill = false)
                                                                        )
                                                                        Surface(
                                                                            color = WarmGold.copy(alpha = if (isDark) 0.22f else 0.18f),
                                                                            shape = RoundedCornerShape(5.dp)
                                                                        ) {
                                                                            Text(
                                                                                text = "+${sub.points}",
                                                                                fontSize = 9.5.sp,
                                                                                fontWeight = FontWeight.ExtraBold,
                                                                                color = pointsTextColor,
                                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                                            )
                                                                        }
                                                                        Surface(
                                                                            color = when {
                                                                                isApproved -> ApprovedEmeraldBg
                                                                                isPending -> PendingAmberBg
                                                                                else -> RejectedRedBg
                                                                            },
                                                                            shape = RoundedCornerShape(5.dp)
                                                                        ) {
                                                                            Text(
                                                                                text = when {
                                                                                    isApproved -> "✅"
                                                                                    isPending -> "⏳"
                                                                                    else -> "❌"
                                                                                },
                                                                                fontSize = 9.sp,
                                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                                            )
                                                                        }
                                                                    }

                                                                    val cleanSubNote = AutoContentBank.stripAutoQuizAnswersTag(sub.note).trim()
                                                                    val timeAndNote = buildString {
                                                                        append(formatTimestampArabic(sub.submittedAt))
                                                                        if (cleanSubNote.isNotBlank()) {
                                                                            append(" • «")
                                                                            append(cleanSubNote)
                                                                            append("»")
                                                                        }
                                                                    }
                                                                    Text(
                                                                        text = timeAndNote,
                                                                        fontSize = 9.5.sp,
                                                                        lineHeight = 12.sp,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }

                                                                Row(
                                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    if (!isApproved) {
                                                                        Button(
                                                                            onClick = {
                                                                                onUpdateSubmissionStatus(
                                                                                    sub.id,
                                                                                    SubmissionStatus.APPROVED,
                                                                                    null,
                                                                                    null
                                                                                )
                                                                            },
                                                                            colors = ButtonDefaults.buttonColors(
                                                                                containerColor = ApprovedEmerald
                                                                            ),
                                                                            shape = RoundedCornerShape(7.dp),
                                                                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                                                                            modifier = Modifier
                                                                                .height(30.dp)
                                                                                .testTag("admin_sub_approve_${sub.id}")
                                                                        ) {
                                                                            Icon(
                                                                                Icons.Filled.CheckCircle,
                                                                                contentDescription = "اعتماد المهمة",
                                                                                tint = Color.White,
                                                                                modifier = Modifier.size(12.dp)
                                                                            )
                                                                            Spacer(modifier = Modifier.width(2.dp))
                                                                            Text(
                                                                                text = "اعتماد",
                                                                                fontSize = 10.sp,
                                                                                fontWeight = FontWeight.Bold,
                                                                                color = Color.White,
                                                                                maxLines = 1
                                                                            )
                                                                        }
                                                                    }
                                                                    if (!isPending) {
                                                                        OutlinedButton(
                                                                            onClick = {
                                                                                onUpdateSubmissionStatus(
                                                                                    sub.id,
                                                                                    SubmissionStatus.PENDING,
                                                                                    null,
                                                                                    null
                                                                                )
                                                                            },
                                                                            border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.7f)),
                                                                            colors = ButtonDefaults.outlinedButtonColors(
                                                                                containerColor = PendingAmberBg.copy(alpha = if (isDark) 0.16f else 0.75f),
                                                                                contentColor = if (isDark) BrightGold else PendingAmber
                                                                            ),
                                                                            shape = RoundedCornerShape(7.dp),
                                                                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                                                                            modifier = Modifier
                                                                                .height(30.dp)
                                                                                .testTag("admin_sub_pending_${sub.id}")
                                                                        ) {
                                                                            Icon(
                                                                                Icons.Filled.Restore,
                                                                                contentDescription = "إرجاع لمعلق",
                                                                                modifier = Modifier.size(12.dp)
                                                                            )
                                                                            Spacer(modifier = Modifier.width(2.dp))
                                                                            Text(
                                                                                text = "لمعلق",
                                                                                fontSize = 10.sp,
                                                                                fontWeight = FontWeight.Bold,
                                                                                maxLines = 1
                                                                            )
                                                                        }
                                                                    }
                                                                    if (!isRejected) {
                                                                        OutlinedButton(
                                                                            onClick = {
                                                                                onUpdateSubmissionStatus(
                                                                                    sub.id,
                                                                                    SubmissionStatus.REJECTED,
                                                                                    null,
                                                                                    null
                                                                                )
                                                                            },
                                                                            border = BorderStroke(1.dp, deleteAccentColor.copy(alpha = 0.6f)),
                                                                            shape = RoundedCornerShape(7.dp),
                                                                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                                                                            modifier = Modifier
                                                                                .height(30.dp)
                                                                                .testTag("admin_sub_reject_${sub.id}")
                                                                        ) {
                                                                            Icon(
                                                                                Icons.Filled.Cancel,
                                                                                contentDescription = "رفض المهمة",
                                                                                tint = deleteAccentColor,
                                                                                modifier = Modifier.size(12.dp)
                                                                            )
                                                                            Spacer(modifier = Modifier.width(2.dp))
                                                                            Text(
                                                                                text = "رفض",
                                                                                fontSize = 10.sp,
                                                                                fontWeight = FontWeight.Bold,
                                                                                color = deleteAccentColor,
                                                                                maxLines = 1
                                                                            )
                                                                        }
                                                                    }
                                                                    if (profileCanUnlockRetry && profileQuizWeek != null) {
                                                                        OutlinedButton(
                                                                            onClick = {
                                                                                onApproveQuizRetryClick(sub, profileQuizWeek, profileRetryReq)
                                                                            },
                                                                            border = BorderStroke(1.dp, WarmGold),
                                                                            colors = ButtonDefaults.outlinedButtonColors(
                                                                                containerColor = PendingAmberBg.copy(alpha = if (isDark) 0.16f else 0.75f),
                                                                                contentColor = if (isDark) BrightGold else PendingAmber
                                                                            ),
                                                                            shape = RoundedCornerShape(7.dp),
                                                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                                            modifier = Modifier
                                                                                .height(30.dp)
                                                                                .testTag("profile_unlock_quiz_retry_${sub.id}")
                                                                        ) {
                                                                            Icon(
                                                                                imageVector = Icons.Filled.LockOpen,
                                                                                contentDescription = "فتح محاولة إضافية #$profileNextTargetAttempt",
                                                                                modifier = Modifier.size(12.dp)
                                                                            )
                                                                            Spacer(modifier = Modifier.width(2.dp))
                                                                            Text(
                                                                                text = "+م$profileNextTargetAttempt",
                                                                                fontSize = 9.5.sp,
                                                                                fontWeight = FontWeight.Bold,
                                                                                maxLines = 1
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }

                                                            if (profileRetryReq != null && profileRetryApproval != null && !profileRetryApproval.approved && !profileRetryApproval.used) {
                                                                Surface(
                                                                    color = PendingAmberBg,
                                                                    shape = RoundedCornerShape(6.dp),
                                                                    border = BorderStroke(0.8.dp, PendingAmber.copy(alpha = 0.55f)),
                                                                    modifier = Modifier.fillMaxWidth()
                                                                ) {
                                                                    Text(
                                                                        text = "🔁 طلب محاولة إضافية — السبب: «$profileRetryReq»",
                                                                        fontSize = 10.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = PendingAmber,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                                    )
                                                                }
                                                            } else if (profileRetryApproval != null && profileRetryApproval.approved) {
                                                                val grantedLabel = if ((profileRetryApproval.grantedAttempt ?: 2) <= 2) {
                                                                    "🔓 المحاولة الثانية مفتوحة"
                                                                } else {
                                                                    "🔓 مفتوح حتى المحاولة ${profileRetryApproval.grantedAttempt} (إضافية)"
                                                                }
                                                                Surface(
                                                                    color = ApprovedEmeraldBg,
                                                                    shape = RoundedCornerShape(6.dp),
                                                                    border = BorderStroke(0.8.dp, ApprovedEmerald.copy(alpha = 0.5f)),
                                                                    modifier = Modifier.fillMaxWidth()
                                                                ) {
                                                                    Text(
                                                                        text = "$grantedLabel${if (!profileRetryApproval.reason.isNullOrBlank()) " — السبب: «${profileRetryApproval.reason}»" else ""}",
                                                                        fontSize = 10.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = ApprovedEmerald,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                                    )
                                                                }
                                                            } else if (profileRetryApproval != null && profileRetryApproval.used) {
                                                                val usedLabel = if ((profileRetryApproval.grantedAttempt ?: 2) <= 2) {
                                                                    "✓ تم استهلاك المحاولة الثانية"
                                                                } else {
                                                                    "✓ تم استهلاك المحاولة ${profileRetryApproval.grantedAttempt} (إضافية)"
                                                                }
                                                                Surface(
                                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                                                    shape = RoundedCornerShape(6.dp),
                                                                    modifier = Modifier.fillMaxWidth()
                                                                ) {
                                                                    Text(
                                                                        text = "$usedLabel${if (!profileRetryApproval.reason.isNullOrBlank()) " — السبب: «${profileRetryApproval.reason}»" else ""}",
                                                                        fontSize = 10.sp,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                                    )
                                                                }
                                                            }

                                                            val profileAttemptScores = if (profileQuizWeek != null) {
                                                                AutoContentBank.parseQuizAttemptsFromNote(sub.note).scores
                                                            } else {
                                                                emptyList()
                                                            }
                                                            if (profileAttemptScores.size >= 2) {
                                                                val maxScoreVal = profileAttemptScores.maxOrNull() ?: sub.points
                                                                Surface(
                                                                    color = WarmGold.copy(alpha = if (isDark) 0.14f else 0.12f),
                                                                    shape = RoundedCornerShape(7.dp),
                                                                    border = BorderStroke(0.8.dp, WarmGold.copy(alpha = 0.45f)),
                                                                    modifier = Modifier.fillMaxWidth()
                                                                ) {
                                                                    Row(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .horizontalScroll(rememberScrollState())
                                                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                                    ) {
                                                                        Text(
                                                                            text = "🎯 اختر المحاولة:",
                                                                            fontSize = 9.5.sp,
                                                                            fontWeight = FontWeight.ExtraBold,
                                                                            color = if (isDark) BrightGold else MidnightTeal
                                                                        )
                                                                        profileAttemptScores.forEachIndexed { idx, sc ->
                                                                            val isCurrentApproved = isApproved && sub.points == sc
                                                                            val isTop = sc == maxScoreVal
                                                                            Surface(
                                                                                color = if (isCurrentApproved) ApprovedEmerald else MaterialTheme.colorScheme.surface,
                                                                                shape = RoundedCornerShape(6.dp),
                                                                                border = BorderStroke(
                                                                                    0.8.dp,
                                                                                    if (isCurrentApproved) ApprovedEmerald else MidnightTeal.copy(alpha = 0.35f)
                                                                                ),
                                                                                modifier = Modifier
                                                                                    .clickable {
                                                                                        onUpdateSubmissionStatus(
                                                                                            sub.id,
                                                                                            SubmissionStatus.APPROVED,
                                                                                            sc,
                                                                                            idx + 1
                                                                                        )
                                                                                    }
                                                                                    .testTag("profile_pick_attempt_${sub.id}_${idx + 1}")
                                                                            ) {
                                                                                Text(
                                                                                    text = "م${idx + 1}: $sc ن${if (isTop) " ★" else ""}${if (isCurrentApproved) " ✓" else ""}",
                                                                                    fontSize = 9.5.sp,
                                                                                    fontWeight = FontWeight.ExtraBold,
                                                                                    color = if (isCurrentApproved) Color.White else MaterialTheme.colorScheme.onSurface,
                                                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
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
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminTasksAndQuizTab(
    tasks: List<ChallengeTask>,
    config: AppConfigEntity,
    onToggleTask: (ChallengeTask, Boolean) -> Unit,
    onEditTask: (ChallengeTask) -> Unit,
    onToggleQuizWeek: (Int, Boolean) -> Unit
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentTeal = if (isDark) BrightGold else MidnightTeal
    val accentBurgundy = if (isDark) Color(0xFFF3A7B4) else NativityBurgundy

    val allQuizzes = remember { AutoContentBank.getAllAutoWeeklyQuizzes(context) }
    val enabledWeeks = remember(config.weeklyQuizQuestion) {
        OfficialReadingPlan.getEnabledQuizWeeks(config)
    }
    val todayDevotion = remember { AutoContentBank.getTodayAutoDevotion(context) }
    var previewQuiz by remember { mutableStateOf<AutoWeeklyQuiz?>(null) }

    previewQuiz?.let { quiz ->
        AutoWeeklyQuizDialog(
            quiz = quiz,
            userId = "admin_preview",
            adminPreview = true,
            onDismiss = { previewQuiz = null }
        )
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Automatic Weekly Quizzes Control Panel
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.2.dp, WarmGold.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = WarmGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "المسابقات الأسبوعية الأوتوماتيكية",
                                style = MaterialTheme.typography.titleMedium,
                                color = accentTeal,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Surface(
                            color = accentTeal.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "مفعّل: ${enabledWeeks.size} / ${allQuizzes.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentTeal,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "جميع المسابقات جاهزة تلقائياً (100 سؤال لكل أسبوع: 50 اختيار من متعدد + 50 صح وخطأ × 2 نقطة = 200 نقطة • تايمر 45 دقيقة). الأسبوع الأول: 3 محاولات، ومن الأسبوع الثاني فصاعداً: محاولتان فقط بحد أقصى، ولا تُفتح المحاولة الثانية إلا بموافقة الأدمن وتوثيق سبب الإعادة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    allQuizzes.forEach { quiz ->
                        val isEnabled = enabledWeeks.contains(quiz.weekNumber)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isEnabled) {
                                ApprovedEmerald.copy(alpha = if (isDark) 0.16f else 0.08f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isEnabled) ApprovedEmerald.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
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
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = quiz.titleAr,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(
                                                color = if (isEnabled) ApprovedEmerald else MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = if (isEnabled) "مفعّلة ✓" else "موقوفة",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = quiz.subtitleAr,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${quiz.mcq.size} اختيار • ${quiz.tf.size} صح وخطأ = ${quiz.totalItems} سؤال (${quiz.maxPoints} نقطة • 45 دقيقة)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accentBurgundy,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Switch(
                                        checked = isEnabled,
                                        onCheckedChange = { checked ->
                                            onToggleQuizWeek(quiz.weekNumber, checked)
                                        },
                                        modifier = Modifier.testTag("admin_toggle_quiz_week_${quiz.weekNumber}")
                                    )
                                }

                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isEnabled) {
                                            if (AutoContentBank.requiresAdminRetryApproval(quiz.weekNumber)) {
                                                "ظاهرة للشباب • تايمر 45 د • محاولتان (الثانية بموافقة الأدمن + سبب)"
                                            } else {
                                                "ظاهرة للشباب • تايمر 45 د • 3 محاولات • اعتماد الأدمن"
                                            }
                                        } else {
                                            "مخفية حتى التفعيل"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { previewQuiz = quiz },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.45f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("admin_preview_quiz_week_${quiz.weekNumber}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Visibility,
                                            contentDescription = null,
                                            tint = accentTeal,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "معاينة الأسئلة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accentTeal,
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

        // Automatic Daily Verse + Coptic Orthodox Church Fathers Quote Live Preview
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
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
                        .padding(16.dp),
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
                                imageVector = Icons.Filled.MenuBook,
                                contentDescription = null,
                                tint = BrightGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "آية اليوم وأقوال آباء الكنيسة (تلقائي 100%)",
                                style = MaterialTheme.typography.titleSmall,
                                color = BrightGold,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "يتجدد يومياً ✨",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrightGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "تُختار آية اليوم تلقائياً من منهج الإنجيل اليومي مع قول لآباء الكنيسة القبطية الأرثوذكسية عن صوم الميلاد والتجسد، وتظهر فوراً للشباب وفي إشعارات التشجيع.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )

                    Surface(
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = WarmGold.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "منهج اليوم: ${todayDevotion.chapterLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrightGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = todayDevotion.verseText,
                                fontFamily = AmiriFontFamily,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "— ${todayDevotion.verseRef}",
                                style = MaterialTheme.typography.labelMedium,
                                color = BrightGold,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "«${todayDevotion.fatherQuote}»",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.95f)
                                    )
                                    Text(
                                        text = "— ${todayDevotion.fatherName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrightGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "إدارة المهام الـ ${tasks.size} وقيمة النقاط",
                style = MaterialTheme.typography.titleMedium,
                color = accentTeal,
                fontWeight = FontWeight.Bold
            )
        }

        items(tasks, key = { it.id }) { task ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${TaskFrequency.fromKey(task.frequency).labelAr} • ${task.points} نقطة",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmGold
                        )
                    }
                    TextButton(onClick = { onEditTask(task) }) {
                        Text("تعديل")
                    }
                    Switch(
                        checked = task.isActive,
                        onCheckedChange = { onToggleTask(task, it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminExportAndSetupTab(
    users: List<YouthUser>,
    leaderboard: List<LeaderboardEntry>,
    allSubmissions: List<TaskSubmission>,
    usersCount: Int,
    approvedCount: Int,
    deletedUsers: List<OfficialReadingPlan.DeletedUserRecord>,
    onExportCsv: (Boolean) -> Unit,
    onExportDeletedUsers: (List<OfficialReadingPlan.DeletedUserRecord>?) -> Unit,
    onRestoreDeletedUser: (
        OfficialReadingPlan.DeletedUserRecord,
        String?,
        (Boolean) -> Unit
    ) -> Unit,
    onChangeAdminPin: (String, String) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var exportCardOpen by remember { mutableStateOf(false) }
    var deletedCardOpen by remember { mutableStateOf(false) }
    var pinCardOpen by remember { mutableStateOf(false) }

    var excludeInactiveZeroPoints by remember { mutableStateOf(false) }
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }

    var deletedReasonFilter by remember { mutableStateOf("all") }
    var deletedQuery by remember { mutableStateOf("") }
    var restoreTarget by remember { mutableStateOf<OfficialReadingPlan.DeletedUserRecord?>(null) }
    var restorePin by remember { mutableStateOf("") }
    var isRestoring by remember { mutableStateOf(false) }

    fun openRestoreDialog(rec: OfficialReadingPlan.DeletedUserRecord) {
        restoreTarget = rec
        restorePin = if (rec.pinHash.isNotBlank()) {
            ""
        } else {
            val digits = rec.phone.filter { it.isDigit() }
            if (digits.length >= 4) digits.takeLast(4) else "1234"
        }
    }

    restoreTarget?.let { target ->
        val hasSavedPin = target.pinHash.isNotBlank()
        AlertDialog(
            onDismissRequest = { if (!isRestoring) restoreTarget = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restore,
                        contentDescription = null,
                        tint = ApprovedEmerald
                    )
                    Text(
                        text = "استرجاع المشترك للسجل",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MidnightTeal
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "الاسم: ${target.fullName}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MidnightTeal
                            )
                            Text(
                                text = "النقاط التي ستعود لحسابه: ${target.totalApprovedPoints} نقطة",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ApprovedEmerald
                            )
                            Text(
                                text = "الموبايل: ${target.phone.ifBlank { "غير مسجل" }}" +
                                    if (target.referralCode.isNotBlank()) " • كود الشير: #${target.referralCode}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "سيعود المشترك فوراً إلى لوحة الأبطال والشباب بنفس رصيده (${target.totalApprovedPoints} نقطة) وكود الشير الخاص به، مع منحه مهلة 5 أيام جديدة للتفاعل حتى لا يُحذف تلقائياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = restorePin,
                        onValueChange = { next -> restorePin = next.take(4) },
                        label = {
                            Text(
                                if (hasSavedPin) "الرقم السري للدخول (اختياري لتغييره — 4 أرقام)"
                                else "الرقم السري للدخول (4 أرقام)"
                            )
                        },
                        placeholder = {
                            Text(
                                if (hasSavedPin) "اتركه فارغاً للإبقاء على كلمة السر الأصلية"
                                else "مثال: 1234"
                            )
                        },
                        supportingText = {
                            Text(
                                if (hasSavedPin) "كلمة السر الأصلية محفوظة — اترك الخانة فارغة لو عايز يدخل بنفس رقمه السري القديم."
                                else "هذا الحساب حُذف قبل حفظ كلمة السر الأصلية — يمكنك تعديل الرقم السري وإرساله للمشترك ليدخل به فوراً."
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_restore_pin_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isRestoring,
                    onClick = {
                        val cleanPin = restorePin.trim().map { ch ->
                            when (ch) {
                                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                                in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                                else -> ch
                            }
                        }.joinToString("")
                        if (!hasSavedPin && (cleanPin.length != 4 || !cleanPin.all { it.isDigit() })) {
                            onFeedback("يرجى إدخال رقم سري مكوّن من 4 أرقام للمشترك")
                            return@Button
                        }
                        if (cleanPin.isNotEmpty() && (cleanPin.length != 4 || !cleanPin.all { it.isDigit() })) {
                            onFeedback("الرقم السري يجب أن يتكون من 4 أرقام")
                            return@Button
                        }
                        isRestoring = true
                        onRestoreDeletedUser(target, cleanPin.ifBlank { null }) { ok ->
                            isRestoring = false
                            if (ok) {
                                restoreTarget = null
                                restorePin = ""
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                    modifier = Modifier.testTag("admin_confirm_restore_user_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restore,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isRestoring) "جارٍ الاسترجاع..." else "تأكيد الاسترجاع للسجل",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isRestoring,
                    onClick = { restoreTarget = null }
                ) {
                    Text("إلغاء")
                }
            }
        )
    }

    val activeCount = remember(users, leaderboard, allSubmissions) {
        val isTrialNow = FastCalendar.isTrialMode()
        val activeIds = HashSet<String>()
        allSubmissions.forEach { s ->
            if (s.periodKey.startsWith("BONUS_") || s.periodKey == "REF_LINK" || s.periodKey.startsWith("REF_BONUS_")) {
                return@forEach
            }
            val st = SubmissionStatus.fromKey(s.status)
            if (st != SubmissionStatus.APPROVED && st != SubmissionStatus.PENDING) return@forEach
            if (!isTrialNow && !FastCalendar.isOfficialSubmission(s)) return@forEach
            activeIds.add(s.userId)
        }
        leaderboard.forEach { e ->
            if (e.totalApprovedPoints > 0 || e.user.bonusPoints > 0) activeIds.add(e.user.id)
        }
        users.forEach { u ->
            if (u.bonusPoints > 0) activeIds.add(u.id)
        }
        users.count { it.id in activeIds }
    }
    val inactiveZeroCount = (users.size - activeCount).coerceAtLeast(0)

    val sortedDeletedUsers = remember(deletedUsers) {
        deletedUsers.sortedByDescending { it.deletedAt }
    }
    val autoDeletedCount = remember(sortedDeletedUsers) {
        sortedDeletedUsers.count { it.reason == OfficialReadingPlan.DeletionReason.AUTO_INACTIVITY }
    }
    val manualDeletedCount = (sortedDeletedUsers.size - autoDeletedCount).coerceAtLeast(0)

    val filteredDeletedUsers = remember(sortedDeletedUsers, deletedReasonFilter, deletedQuery) {
        val q = deletedQuery.trim().lowercase()
        sortedDeletedUsers.filter { rec ->
            when (deletedReasonFilter) {
                "auto" -> if (rec.reason != OfficialReadingPlan.DeletionReason.AUTO_INACTIVITY) return@filter false
                "manual" -> if (rec.reason != OfficialReadingPlan.DeletionReason.ADMIN_MANUAL) return@filter false
            }
            if (q.isEmpty()) true
            else {
                val hay = "${rec.fullName} ${rec.phone} ${rec.referralCode} ${rec.reasonText} ${formatTimestampArabic(rec.deletedAt)}".lowercase()
                hay.contains(q)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Card 1: Export Management Report (Collapsed by Default)
        item(key = "settings_export_card") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.2.dp, WarmGold.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { exportCardOpen = !exportCardOpen }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("admin_export_card_toggle"),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = NativityBurgundy.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = null,
                                    tint = NativityBurgundy,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "تصدير تقرير التقييم للإدارة 🎁",
                                style = MaterialTheme.typography.titleSmall,
                                color = MidnightTeal,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$usersCount مشارك ($activeCount متفاعل) • ${deletedUsers.size} محذوف • Excel (7 صفحات)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (exportCardOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (exportCardOpen) "طي البطاقة" else "فتح البطاقة",
                            tint = MidnightTeal
                        )
                    }

                    AnimatedVisibility(visible = exportCardOpen) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = "عدد المشاركين: $usersCount ($activeCount متفاعل • $inactiveZeroCount بصفر نقاط) • المحذوفون: ${deletedUsers.size} • المهام المعتمدة: $approvedCount.\nيُصدّر ملف Excel (.xlsx) مبسّط ومنسّق بالألوان ومؤشرات التقدم يضم 7 صفحات واضحة للتقييم: الملخص والمؤشرات، لوحة الأبطال، تطور الالتزام اليومي، مقارنة الأسابيع، الالتزام بكل مهمة، الرسم البياني اليومي، وصفحة مخصصة للمحذوفين ومؤشراتهم.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Surface(
                                color = if (excludeInactiveZeroPoints) {
                                    MidnightTeal.copy(alpha = 0.08f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (excludeInactiveZeroPoints) MidnightTeal else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { excludeInactiveZeroPoints = !excludeInactiveZeroPoints }
                                    .testTag("admin_export_exclude_zero_toggle")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "عزل غير المتفاعلين (نقاطهم صفر) من التقرير",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MidnightTeal
                                        )
                                        Text(
                                            text = if (excludeInactiveZeroPoints) {
                                                "مفعّل: سيتم استبعاد $inactiveZeroCount مشتركاً بصفر نقاط وحساب جميع النسب والصفحات على $activeCount متفاعلاً فقط."
                                            } else {
                                                "استبعاد $inactiveZeroCount مشتركاً لم ينجزوا أي مهمة لإظهار النسب الحقيقية للمتفاعلين ($activeCount شاب)."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = excludeInactiveZeroPoints,
                                        onCheckedChange = { excludeInactiveZeroPoints = it }
                                    )
                                }
                            }

                            Button(
                                onClick = { onExportCsv(excludeInactiveZeroPoints) },
                                colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("admin_export_csv_button")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (excludeInactiveZeroPoints) {
                                        "تصدير تقرير المتفاعلين فقط ($activeCount شاب — 7 صفحات)"
                                    } else {
                                        "تصدير تقرير التقييم (Excel — 7 صفحات + المحذوفين)"
                                    },
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Card 2: Deleted Participants Archive & Excel Export (Collapsed by Default)
        item(key = "settings_deleted_users_card") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.2.dp, RejectedRed.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { deletedCardOpen = !deletedCardOpen }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("admin_deleted_users_card_toggle"),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = RejectedRedBg,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = RejectedRed,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "سجل المشتركين المحذوفين",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MidnightTeal,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = if (sortedDeletedUsers.isNotEmpty()) RejectedRedBg else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "${sortedDeletedUsers.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (sortedDeletedUsers.isNotEmpty()) RejectedRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (sortedDeletedUsers.isNotEmpty()) {
                                    "تلقائي: $autoDeletedCount • يدوي: $manualDeletedCount • التواريخ والتفاصيل + Excel"
                                } else {
                                    "عرض كل المحذوفين تلقائياً أو يدوياً بتفاصيلهم وتصديرهم Excel"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (deletedCardOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (deletedCardOpen) "طي البطاقة" else "فتح البطاقة",
                            tint = RejectedRed
                        )
                    }

                    AnimatedVisibility(visible = deletedCardOpen) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(color = RejectedRed.copy(alpha = 0.2f))
                            Text(
                                text = "يُحفظ هنا تلقائياً كل مشترك يتم حذفه (سواءً حذف تلقائي بعد 5 أيام بدون تفاعل أو حذف يدوي من الأدمن) مع تاريخ ووقت الحذف وكامل بياناته ونقاطه وقت الحذف.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = { onExportDeletedUsers(filteredDeletedUsers) },
                                enabled = filteredDeletedUsers.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = RejectedRed),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_export_deleted_users_excel_button")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (filteredDeletedUsers.isNotEmpty()) {
                                        "تصدير سجل المحذوفين في شيت Excel (${filteredDeletedUsers.size} مشترك)"
                                    } else {
                                        "تصدير سجل المحذوفين (Excel)"
                                    },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (sortedDeletedUsers.isEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "لا يوجد مشتركين محذوفين مسجلين حتى الآن",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MidnightTeal
                                        )
                                        Text(
                                            text = "بمجرد حذف أي مشترك تلقائياً أو يدوياً سيظهر هنا فوراً بتاريخه وتفاصيله الكاملة.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val chips = listOf(
                                        Triple("all", "الكل (${sortedDeletedUsers.size})", MidnightTeal),
                                        Triple("auto", "تلقائي ($autoDeletedCount)", RejectedRed),
                                        Triple("manual", "يدوي ($manualDeletedCount)", PendingAmber)
                                    )
                                    chips.forEach { (key, label, activeBg) ->
                                        val selected = deletedReasonFilter == key
                                        Surface(
                                            color = if (selected) activeBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = if (selected) activeBg else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .clickable { deletedReasonFilter = key }
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = deletedQuery,
                                    onValueChange = { deletedQuery = it },
                                    placeholder = { Text("ابحث بالاسم أو الموبايل أو كود الشير...") },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    trailingIcon = if (deletedQuery.isNotBlank()) {
                                        {
                                            IconButton(onClick = { deletedQuery = "" }) {
                                                Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                                            }
                                        }
                                    } else null,
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_deleted_users_search_input")
                                )

                                if (filteredDeletedUsers.isEmpty()) {
                                    Text(
                                        text = "لا توجد نتائج مطابقة للبحث.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                } else {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        filteredDeletedUsers.forEach { rec ->
                                            val isAuto = rec.reason == OfficialReadingPlan.DeletionReason.AUTO_INACTIVITY
                                            val createdDateLabel = if (rec.createdAt > 0L) {
                                                formatTimestampArabic(rec.createdAt).substringBefore("•").trim()
                                            } else "غير مسجل"
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Row(
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    text = rec.fullName,
                                                                    style = MaterialTheme.typography.labelLarge,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = MidnightTeal
                                                                )
                                                                Surface(
                                                                    color = if (isAuto) RejectedRedBg else PendingAmberBg,
                                                                    shape = RoundedCornerShape(50)
                                                                ) {
                                                                    Text(
                                                                        text = if (isAuto) "حذف تلقائي" else "حذف يدوي",
                                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = if (isAuto) RejectedRed else PendingAmber,
                                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                                    )
                                                                }
                                                                if (rec.referralCode.isNotBlank()) {
                                                                    Text(
                                                                        text = "#${rec.referralCode}",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                            }
                                                            Text(
                                                                text = "تاريخ الحذف: ${formatTimestampArabic(rec.deletedAt)}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = RejectedRed
                                                            )
                                                        }
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Surface(
                                                                color = MidnightTeal,
                                                                shape = RoundedCornerShape(50),
                                                                modifier = Modifier
                                                                    .minimumInteractiveComponentSize()
                                                                    .clip(RoundedCornerShape(50))
                                                                    .clickable { openRestoreDialog(rec) }
                                                                    .testTag("admin_restore_deleted_user_${rec.id}")
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.Restore,
                                                                        contentDescription = "استرجاع للسجل",
                                                                        tint = Color.White,
                                                                        modifier = Modifier.size(14.dp)
                                                                    )
                                                                    Text(
                                                                        text = "استرجاع للسجل",
                                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = Color.White,
                                                                        maxLines = 1,
                                                                        softWrap = false
                                                                    )
                                                                }
                                                            }
                                                            if (rec.phone.isNotBlank()) {
                                                                IconButton(
                                                                    onClick = {
                                                                        val ok = openWhatsAppChat(
                                                                            context,
                                                                            rec.phone,
                                                                            "سلام ونعمة يا ${rec.fullName} ✝️✨\nنفتقدك جداً في «تحدي طريق المزود»! تقدر ترجع تكمل معنا الرحلة بنفس نقاطك دلوقتي 💛"
                                                                        )
                                                                        if (!ok) onFeedback("رقم الموبايل غير صالح للواتساب")
                                                                    }
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Filled.Chat,
                                                                        contentDescription = "مراسلة عبر واتساب",
                                                                        tint = WhatsAppGreen
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }

                                                    Surface(
                                                        color = MaterialTheme.colorScheme.surface,
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                                        ) {
                                                            Text(
                                                                text = "الموبايل: ${rec.phone.ifBlank { "غير مسجل" }} • الاشتراك: $createdDateLabel",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurface
                                                            )
                                                            Text(
                                                                text = "النقاط وقت الحذف: ${rec.totalApprovedPoints} نقطة • المهام المعتمدة: ${rec.approvedTasksCount}" +
                                                                    if (rec.bonusPoints != 0) " • بونص: ${rec.bonusPoints}" else "",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MidnightTeal,
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                            Text(
                                                                text = "عدم التفاعل: ${rec.inactiveDays} يوم • آخر نشاط: ${rec.lastActivityDate.ifBlank { "لم يسجل مهمة" }}",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            Text(
                                                                text = "السبب: ${rec.reasonText}",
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
            }
        }

        // Card 3: Change Admin Password (Collapsed by Default)
        item(key = "settings_change_pin_card") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { pinCardOpen = !pinCardOpen }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("admin_change_pin_card_toggle"),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MidnightTeal.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MidnightTeal,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "تغيير كلمة مرور الأدمن",
                                style = MaterialTheme.typography.titleSmall,
                                color = MidnightTeal,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "تحديث كلمة المرور في قاعدة البيانات وتطبيقها فوراً على جميع الأجهزة",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (pinCardOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (pinCardOpen) "طي البطاقة" else "فتح البطاقة",
                            tint = MidnightTeal
                        )
                    }

                    AnimatedVisibility(visible = pinCardOpen) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = "يتم تحديث كلمة المرور مباشرة في قاعدة البيانات وتُطبّق فوراً على جميع الأجهزة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = currentPin,
                                onValueChange = { currentPin = it },
                                label = { Text("كلمة المرور الحالية") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newPin,
                                onValueChange = { newPin = it },
                                label = { Text("كلمة المرور الجديدة (4 أحرف أو أرقام فأكثر)") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onChangeAdminPin(currentPin, newPin)
                                    currentPin = ""
                                    newPin = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("تحديث كلمة مرور الأدمن", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
