package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.ui.components.openWhatsAppChat
import com.example.ui.theme.ApprovedEmerald
import com.example.ui.theme.BrightGold
import com.example.ui.theme.MidnightTeal
import com.example.ui.theme.MidnightTealDark
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WhatsAppGreen

private enum class MissingFilterMode { ANY_MISSING, ZERO_SENT }

private data class MissingYouthInfo(
    val user: YouthUser,
    val missingDailyCount: Int,
    val totalDailyCount: Int,
    val missingWeeklyCount: Int,
    val totalWeeklyCount: Int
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
        onComplete: (Boolean) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentTextColor = if (isDark) BrightGold else MidnightTeal

    var scope by remember { mutableStateOf(AdminReminderScope.DAILY) }
    var filterMode by remember { mutableStateOf(MissingFilterMode.ANY_MISSING) }
    var title by remember { mutableStateOf(DEFAULT_REMINDER_TITLES[AdminReminderScope.DAILY].orEmpty()) }
    var message by remember { mutableStateOf(DEFAULT_REMINDER_MESSAGES[AdminReminderScope.DAILY].orEmpty()) }
    var hasCustomMessage by remember { mutableStateOf(false) }
    var showRecipients by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }

    val today = remember { FastDate.today() }
    val dailyPeriodKey = remember(today) { FastCalendar.periodKeyForTask(TaskFrequency.DAILY, today) }
    val weeklyPeriodKey = remember(today) { FastCalendar.periodKeyForTask(TaskFrequency.WEEKLY, today) }

    val activeDailyTasks = remember(allTasks) {
        allTasks.filter { it.isActive && TaskFrequency.fromKey(it.frequency) == TaskFrequency.DAILY }
    }
    val activeWeeklyTasks = remember(allTasks) {
        allTasks.filter { it.isActive && TaskFrequency.fromKey(it.frequency) == TaskFrequency.WEEKLY }
    }

    val youthMissingList = remember(
        allUsers,
        activeDailyTasks,
        activeWeeklyTasks,
        allSubmissions,
        dailyPeriodKey,
        weeklyPeriodKey
    ) {
        val dailyDoneByUser = HashMap<String, HashSet<String>>()
        val weeklyDoneByUser = HashMap<String, HashSet<String>>()
        val dailyIds = activeDailyTasks.mapTo(HashSet()) { it.id }
        val weeklyIds = activeWeeklyTasks.mapTo(HashSet()) { it.id }

        allSubmissions.forEach { s ->
            if (s.status == SubmissionStatus.REJECTED.key || s.periodKey.startsWith("BONUS_")) return@forEach
            if (s.taskId in dailyIds && s.periodKey == dailyPeriodKey) {
                dailyDoneByUser.getOrPut(s.userId) { HashSet() }.add(s.taskId)
            } else if (s.taskId in weeklyIds && s.periodKey == weeklyPeriodKey) {
                weeklyDoneByUser.getOrPut(s.userId) { HashSet() }.add(s.taskId)
            }
        }

        allUsers.map { user ->
            val doneDaily = dailyDoneByUser[user.id]?.size ?: 0
            val doneWeekly = weeklyDoneByUser[user.id]?.size ?: 0
            MissingYouthInfo(
                user = user,
                missingDailyCount = (activeDailyTasks.size - doneDaily).coerceAtLeast(0),
                totalDailyCount = activeDailyTasks.size,
                missingWeeklyCount = (activeWeeklyTasks.size - doneWeekly).coerceAtLeast(0),
                totalWeeklyCount = activeWeeklyTasks.size
            )
        }.sortedBy { it.user.fullName }
    }

    fun targetsFor(targetScope: AdminReminderScope, mode: MissingFilterMode): List<MissingYouthInfo> {
        return youthMissingList.filter { info ->
            val dailyMissed = info.totalDailyCount > 0 && when (mode) {
                MissingFilterMode.ZERO_SENT -> info.missingDailyCount == info.totalDailyCount
                MissingFilterMode.ANY_MISSING -> info.missingDailyCount > 0
            }
            val weeklyMissed = info.totalWeeklyCount > 0 && when (mode) {
                MissingFilterMode.ZERO_SENT -> info.missingWeeklyCount == info.totalWeeklyCount
                MissingFilterMode.ANY_MISSING -> info.missingWeeklyCount > 0
            }
            when (targetScope) {
                AdminReminderScope.DAILY -> dailyMissed
                AdminReminderScope.WEEKLY -> weeklyMissed
                AdminReminderScope.BOTH -> dailyMissed || weeklyMissed
            }
        }
    }

    val dailyTargets = remember(youthMissingList, filterMode) { targetsFor(AdminReminderScope.DAILY, filterMode) }
    val weeklyTargets = remember(youthMissingList, filterMode) { targetsFor(AdminReminderScope.WEEKLY, filterMode) }
    val bothTargets = remember(youthMissingList, filterMode) { targetsFor(AdminReminderScope.BOTH, filterMode) }

    val activeTargets = when (scope) {
        AdminReminderScope.DAILY -> dailyTargets
        AdminReminderScope.WEEKLY -> weeklyTargets
        AdminReminderScope.BOTH -> bothTargets
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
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
                                text = "يصل كإشعار ورسالة تشجيعية لمن لم يُرسل مهامه",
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

                // 1) Scope Selector
                Text(
                    text = "1. اختر المهام المراد التذكير بها:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentTextColor
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple(AdminReminderScope.DAILY, "اليومية", dailyTargets.size),
                        Triple(AdminReminderScope.WEEKLY, "الأسبوعية", weeklyTargets.size),
                        Triple(AdminReminderScope.BOTH, "الاثنين معاً", bothTargets.size)
                    ).forEach { (sc, label, count) ->
                        val selected = scope == sc
                        Surface(
                            color = if (selected) MidnightTeal else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (selected) 1.2.dp else 0.8.dp,
                                color = if (selected) WarmGold else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    scope = sc
                                    if (!hasCustomMessage) {
                                        title = DEFAULT_REMINDER_TITLES[sc].orEmpty()
                                        message = DEFAULT_REMINDER_MESSAGES[sc].orEmpty()
                                    }
                                }
                                .testTag("admin_reminder_scope_${sc.key}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Surface(
                                    color = if (selected) WarmGold else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "$count شاب",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (selected) MidnightTealDark else accentTextColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Sub-filter mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        MissingFilterMode.ANY_MISSING to "من لديه مهام ناقصة",
                        MissingFilterMode.ZERO_SENT to "لم يرسل أي مهمة بعد"
                    ).forEach { (mode, label) ->
                        val selected = filterMode == mode
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { filterMode = mode }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) accentTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }

                // 2) Encouraging Message Presets + Inputs
                Text(
                    text = "2. رسالة التذكير المشجعة:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentTextColor
                )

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
                    },
                    label = { Text("نص الرسالة التشجيعية") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_reminder_message_input")
                )

                // 3) Expandable Recipients Preview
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
                                    text = if (activeTargets.isEmpty()) {
                                        "رائع! جميع الشباب أتموا هذه المهام 🎉"
                                    } else {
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
                                        if (info.user.phone.isNotBlank()) {
                                            IconButton(
                                                onClick = {
                                                    openWhatsAppChat(
                                                        context = context,
                                                        rawPhone = info.user.phone,
                                                        message = "سلام ونعمة يا ${info.user.fullName} ✨\n$message"
                                                    )
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Chat,
                                                    contentDescription = "إرسال واتساب",
                                                    tint = WhatsAppGreen,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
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
                        color = ApprovedEmerald.copy(alpha = 0.14f),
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
                                tint = ApprovedEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "الجميع ملتزم حالياً — لا يوجد متأخرون!",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = ApprovedEmerald
                            )
                        }
                    }
                } else {
                    Button(
                        enabled = !sending && message.isNotBlank(),
                        onClick = {
                            sending = true
                            onSend(
                                scope,
                                activeTargets.map { it.user.id },
                                title,
                                message
                            ) { ok ->
                                sending = false
                                if (ok) onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("admin_send_reminder_confirm_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = BrightGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (sending) "جاري الإرسال..." else "إرسال تذكير مباشر الآن إلى (${activeTargets.size}) شاب",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
