package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AutoContentBank
import com.example.data.FastCalendar
import com.example.data.SubmissionStatus
import com.example.ui.components.formatTimestampArabic
import com.example.ui.state.AppUiState
import com.example.ui.theme.ApprovedEmerald
import com.example.ui.theme.ApprovedEmeraldBg
import com.example.ui.theme.MidnightTeal
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberBg
import com.example.ui.theme.RejectedRed
import com.example.ui.theme.RejectedRedBg
import com.example.ui.theme.WarmGold

private enum class LogFilter(val label: String) {
    ALL("الكل"),
    APPROVED("معتمد"),
    PENDING("معلق"),
    REJECTED("مرفوض")
}

@Composable
fun MyLogScreen(
    uiState: AppUiState,
    modifier: Modifier = Modifier
) {
    val submissions = uiState.userSubmissions
    val approvedCount = submissions.count { it.status == SubmissionStatus.APPROVED.key }
    val pendingCount = submissions.count { it.status == SubmissionStatus.PENDING.key }
    val rejectedCount = submissions.count { it.status == SubmissionStatus.REJECTED.key }

    var selectedFilterIdx by remember { mutableIntStateOf(0) }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(submissions, selectedFilterIdx) {
        when (LogFilter.entries[selectedFilterIdx]) {
            LogFilter.ALL -> submissions
            LogFilter.APPROVED -> submissions.filter { it.status == SubmissionStatus.APPROVED.key }
            LogFilter.PENDING -> submissions.filter { it.status == SubmissionStatus.PENDING.key }
            LogFilter.REJECTED -> submissions.filter { it.status == SubmissionStatus.REJECTED.key }
        }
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
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Compact Header + Inline Summary Pills
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "سجلي الروحي",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "متابعة المهام وحالة الاعتماد",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        CompactStatPill("معتمد", approvedCount, ApprovedEmeraldBg, ApprovedEmerald)
                        CompactStatPill("معلق", pendingCount, PendingAmberBg, PendingAmber)
                        CompactStatPill("مرفوض", rejectedCount, RejectedRedBg, RejectedRed)
                    }
                }
            }

            // Slim Filter Pills Row
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LogFilter.entries.indices.toList()) { idx ->
                        val item = LogFilter.entries[idx]
                        val selected = selectedFilterIdx == idx
                        val count = when (item) {
                            LogFilter.ALL -> submissions.size
                            LogFilter.APPROVED -> approvedCount
                            LogFilter.PENDING -> pendingCount
                            LogFilter.REJECTED -> rejectedCount
                        }
                        Surface(
                            color = if (selected) MidnightTeal else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.dp,
                                if (selected) MidnightTeal else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { selectedFilterIdx = idx }
                        ) {
                            Text(
                                text = "${item.label} ($count)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = WarmGold,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "لا توجد مشاركات في هذا التصنيف",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "سجّل مهامك من تبويب «المهام» وستظهر هنا مباشرة مع حالة الاعتماد.",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { sub ->
                    val status = SubmissionStatus.fromKey(sub.status)
                    val isTrialSub = FastCalendar.isTrialSubmission(sub)
                    val userNote = AutoContentBank.stripAutoQuizAnswersTag(sub.note).trim()
                    val adminNote = sub.adminNote.trim()
                    val combinedNote = buildList {
                        if (userNote.isNotEmpty()) add(userNote)
                        if (adminNote.isNotEmpty()) add("رد الخادم: $adminNote")
                    }.joinToString(" • ")
                    val isExpanded = expandedId == sub.id

                    val (statusLabel, statusBg, statusFg) = when (status) {
                        SubmissionStatus.APPROVED -> Triple("معتمد ✅", ApprovedEmeraldBg, ApprovedEmerald)
                        SubmissionStatus.REJECTED -> Triple("مرفوض ❌", RejectedRedBg, RejectedRed)
                        SubmissionStatus.PENDING -> Triple("معلق ⏳", PendingAmberBg, PendingAmber)
                    }

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (combinedNote.isNotEmpty()) {
                                    Modifier.clickable {
                                        expandedId = if (isExpanded) null else sub.id
                                    }
                                } else Modifier
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            // Line 1: Task Title + Trial + Points + Compact Status Badge
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = sub.taskTitle,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isTrialSub) {
                                        Surface(
                                            color = PendingAmberBg,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "تجريبي",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PendingAmber,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (sub.points > 0) {
                                        Surface(
                                            color = PendingAmberBg.copy(alpha = 0.8f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "+${sub.points}",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = WarmGold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        color = statusBg,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = statusLabel,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = statusFg,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp)
                                        )
                                    }
                                }
                            }

                            // Line 2: Compact Timestamp + Truncated Note / Servant Reply
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = formatTimestampArabic(sub.submittedAt),
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                if (combinedNote.isNotEmpty()) {
                                    Text(
                                        text = "•",
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                                    Text(
                                        text = combinedNote,
                                        fontSize = 11.sp,
                                        color = when {
                                            adminNote.isNotEmpty() && status == SubmissionStatus.REJECTED -> RejectedRed
                                            adminNote.isNotEmpty() -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        fontWeight = if (adminNote.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = if (isExpanded) Int.MAX_VALUE else 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun CompactStatPill(
    label: String,
    count: Int,
    bg: Color,
    fg: Color
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text(
                text = "$count",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Black,
                color = fg
            )
        }
    }
}
