package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FastCalendar
import com.example.data.ReferralEngine
import com.example.data.UserReferralSummary
import com.example.data.YouthUser
import com.example.ui.components.APP_PUBLIC_SHARE_URL
import com.example.ui.components.sharePlainText
import com.example.ui.state.AppUiState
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
fun MyRankScreen(
    uiState: AppUiState,
    onOpenEditProfile: () -> Unit,
    onLinkReferralCode: (code: String, joinDateIso: String, onComplete: (Boolean, String) -> Unit) -> Unit = { _, _, done -> done(false, "") },
    onFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val user = uiState.activeUser ?: return
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentTextColor = if (isDark) BrightGold else MidnightTeal
    val entry = uiState.activeUserRankEntry
    val totalParticipants = uiState.leaderboard.size.coerceAtLeast(1)
    val myRank = entry?.rank ?: totalParticipants
    val approvedPoints = entry?.totalApprovedPoints ?: 0
    val pendingPoints = entry?.pendingPoints ?: 0
    val bonusPoints = user.bonusPoints
    val approvedTasksCount = entry?.approvedTasksCount ?: 0

    val isTop10 = myRank in 1..FastCalendar.TOP_PRIZE_RANKS && approvedPoints > 0
    val ranksToTop10 = (myRank - FastCalendar.TOP_PRIZE_RANKS).coerceAtLeast(0)

    val animatedPoints by animateIntAsState(
        targetValue = approvedPoints,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "approved_points_anim"
    )
    val rankBadgeColor = when (myRank) {
        1 -> MedalGold
        2 -> MedalSilver
        3 -> MedalBronze
        else -> WarmGold
    }

    val fastDay = FastCalendar.currentFastDayIndex()
    val fastProgress by animateFloatAsState(
        targetValue = (fastDay.toFloat() / FastCalendar.FAST_DAYS_COUNT.toFloat()).coerceIn(0.05f, 1f),
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 200f),
        label = "fast_ring_anim"
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Horizontal Executive Rank Hero Card (fits effortlessly without scrolling)
            Card(
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(MidnightTeal, MidnightTealDark)
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    // Compact Animated Rank Ring (84dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(84.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 6.5.dp.toPx()
                            val inset = stroke / 2f
                            val arcSize = Size(size.width - stroke, size.height - stroke)
                            drawArc(
                                color = Color.White.copy(alpha = 0.14f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(BrightGold, rankBadgeColor, BrightGold)
                                ),
                                startAngle = -90f,
                                sweepAngle = 360f * fastProgress,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (myRank <= 3) Icons.Filled.WorkspacePremium else Icons.Filled.EmojiEvents,
                                contentDescription = "مركزك",
                                tint = rankBadgeColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "#$myRank",
                                fontSize = 20.sp,
                                lineHeight = 22.sp,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${if (entry?.isTied == true) "مكرر • " else ""}من $totalParticipants",
                                fontSize = 9.5.sp,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1
                            )
                        }
                    }

                    // Identity + Quick Edit + Motivational Status
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = WarmGold.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.9.dp, BrightGold.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = BrightGold,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = if (FastCalendar.isTrialMode()) "الوضع التجريبي 🧪" else "مركزك الشخصي",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrightGold
                                    )
                                }
                            }

                            Surface(
                                color = Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onOpenEditProfile)
                                    .testTag("my_rank_quick_edit_profile_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "تعديل بياناتي",
                                        tint = BrightGold,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "تعديل",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrightGold
                                    )
                                }
                            }
                        }

                        Text(
                            text = user.fullName,
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (isTop10) {
                            Surface(
                                color = NativityBurgundy,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CardGiftcard,
                                        contentDescription = null,
                                        tint = BrightGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "ضمن أفضل 10 مراكز • مؤهل للجائزة 🎁",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        } else {
                            Surface(
                                color = Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = if (approvedPoints == 0) {
                                        "سجّل أول مهمة اليوم لتبدأ رحلتك نحو أفضل 10! ✨"
                                    } else {
                                        "باقي $ranksToTop10 مركز لدخول قائمة الجوائز (أفضل 10) 💪"
                                    },
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    color = BrightGold,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Compact Horizontal 2x2 KPI Stat Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactStatCard(
                    icon = Icons.Filled.CheckCircle,
                    value = "$animatedPoints",
                    label = "نقاطك المعتمدة",
                    accent = ApprovedEmerald,
                    modifier = Modifier.weight(1f)
                )
                CompactStatCard(
                    icon = Icons.Filled.HourglassTop,
                    value = "$pendingPoints",
                    label = "قيد المراجعة ⏳",
                    accent = PendingAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactStatCard(
                    icon = Icons.Filled.Star,
                    value = "$approvedTasksCount",
                    label = "مهام معتمدة",
                    accent = MidnightTeal,
                    modifier = Modifier.weight(1f)
                )
                CompactStatCard(
                    icon = Icons.Filled.CardGiftcard,
                    value = if (bonusPoints >= 0) "+$bonusPoints" else "$bonusPoints",
                    label = "بونص الخادم",
                    accent = NativityBurgundy,
                    modifier = Modifier.weight(1f)
                )
            }

            // Share & Automatic +150 Referral Bonus Hub
            uiState.activeUserReferralSummary?.let { referralSummary ->
                val defaultJoinIso = remember(user.id, uiState.allSubmissions) {
                    ReferralEngine.defaultJoinDateForUser(user, uiState.allSubmissions)
                }
                ShareAndReferralHubCard(
                    user = user,
                    summary = referralSummary,
                    allUsers = uiState.allUsers,
                    defaultJoinDateIso = defaultJoinIso,
                    isDark = isDark,
                    accentTextColor = accentTextColor,
                    onLinkReferralCode = onLinkReferralCode,
                    onFeedback = onFeedback
                )
            }

            // Compact Personal Account & Credentials Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MidnightTeal.copy(alpha = 0.2f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = MidnightTeal.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = accentTextColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "بيانات حسابي الشخصي",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = onOpenEditProfile,
                            colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .testTag("my_rank_edit_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                tint = BrightGold,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "تعديل البيانات",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            CompactProfileRow(
                                icon = Icons.Filled.Person,
                                label = "الاسم",
                                value = user.fullName
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            CompactProfileRow(
                                icon = Icons.Filled.Phone,
                                label = "رقم الهاتف",
                                value = user.phone.ifBlank { "غير مسجل" }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            CompactProfileRow(
                                icon = Icons.Filled.Key,
                                label = "الرقم السري (PIN)",
                                value = "••••"
                            )
                        }
                    }
                }
            }

            // Ultra-Brief Privacy Note
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "المنافسة الحقيقية مع نفسك ✨ يظهر مركزك لك فقط للتركيز على نموك الروحي، بينما يتابع الخادم لوحة الأبطال لإعلان أفضل 10 في عيد الميلاد.",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactStatCard(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    fontSize = 18.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = label,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompactProfileRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = WarmGold,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShareAndReferralHubCard(
    user: YouthUser,
    summary: UserReferralSummary,
    allUsers: List<YouthUser>,
    defaultJoinDateIso: String,
    isDark: Boolean,
    accentTextColor: Color,
    onLinkReferralCode: (code: String, joinDateIso: String, onComplete: (Boolean, String) -> Unit) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var inputCode by remember { mutableStateOf("") }
    var joinDateIso by remember(defaultJoinDateIso) { mutableStateOf(defaultJoinDateIso) }
    var isLinking by remember { mutableStateOf(false) }

    val cleanCode = remember(inputCode) { ReferralEngine.normalizeReferralDigits(inputCode) }
    val matchedReferrer = remember(cleanCode, allUsers) {
        if (cleanCode.length == 5) ReferralEngine.findUserByReferralCode(cleanCode, allUsers) else null
    }
    val isSelfCode = matchedReferrer?.id == user.id || cleanCode == summary.myCode

    fun openJoinDatePicker() {
        val parts = joinDateIso.split("-")
        val cal = Calendar.getInstance()
        val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
        val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
        DatePickerDialog(
            context,
            { _, pickedYear, pickedMonth, pickedDay ->
                joinDateIso = String.format(Locale.US, "%04d-%02d-%02d", pickedYear, pickedMonth + 1, pickedDay)
            },
            y,
            m,
            d
        ).show()
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, WarmGold.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("referral_hub_card")
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Title + Earned Bonus Pill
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
                        color = MidnightTeal,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.CardGiftcard,
                                contentDescription = null,
                                tint = BrightGold,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "شارك التحدي واكسب +150 نقطة 🎁",
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "بونص تلقائي عن كل صديق يتفاعل 7 أيام (حتى لو مش متواصلة)",
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (summary.totalEarnedReferralBonus > 0) {
                    Surface(
                        color = ApprovedEmeraldBg,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, ApprovedEmerald.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "+${summary.totalEarnedReferralBonus} نقطة",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ApprovedEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // 5-Digit Share Code Box + Copy & WhatsApp Share
            Surface(
                color = MidnightTealDark,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "رقم الشير الخاص بك",
                                fontSize = 10.5.sp,
                                color = Color.White.copy(alpha = 0.8f),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "أرسله لأصدقائك لإدخاله عند التسجيل أو هنا",
                                fontSize = 9.5.sp,
                                color = BrightGold.copy(alpha = 0.85f)
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = summary.myCode,
                                fontSize = 22.sp,
                                letterSpacing = 3.sp,
                                fontWeight = FontWeight.Black,
                                color = BrightGold,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .testTag("my_referral_code_text")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(summary.myCode))
                                onFeedback("تم نسخ رقم الشير الخاص بك: ${summary.myCode} 📋")
                            },
                            border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White.copy(alpha = 0.08f),
                                contentColor = BrightGold
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("copy_referral_code_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "نسخ رقم الشير",
                                tint = BrightGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "نسخ الرقم",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrightGold,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = {
                                val msg = ReferralEngine.buildReferralWhatsAppMessage(
                                    referrerName = user.fullName,
                                    code = summary.myCode,
                                    publicBaseUrl = APP_PUBLIC_SHARE_URL
                                )
                                sharePlainText(context, msg, "دعوة إلى تحدي طريق المزود ✨")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = 48.dp)
                                .testTag("share_referral_whatsapp_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "مشاركة الدعوة عبر واتساب",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "مشاركة واتساب",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Invited Friends Progress List
            if (summary.invitedFriends.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "أصدقاؤك المسجّلون برقمك (${summary.invitedFriends.size})",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentTextColor
                    )
                    summary.invitedFriends.forEach { friend ->
                        val ratio = (friend.activeDaysCount.toFloat() / friend.requiredDays.toFloat()).coerceIn(0f, 1f)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.35f else 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                0.8.dp,
                                if (friend.bonusAwarded) ApprovedEmerald.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = friend.inviteeName,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "تاريخ الدخول: ${friend.joinDateIso}",
                                            fontSize = 9.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val (badgeBg, badgeFg, badgeText) = when {
                                        friend.bonusAwarded -> Triple(ApprovedEmeraldBg, ApprovedEmerald, "✅ +150 أُضيفت")
                                        friend.bonusRejectedByAdmin -> Triple(RejectedRedBg, RejectedRed, "مرفوض من الخادم")
                                        else -> Triple(
                                            PendingAmberBg,
                                            PendingAmber,
                                            "${friend.activeDaysCount.coerceAtMost(friend.requiredDays)} / ${friend.requiredDays} أيام نشاط"
                                        )
                                    }
                                    Surface(
                                        color = badgeBg,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = badgeText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = badgeFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = if (friend.bonusAwarded) ApprovedEmerald else WarmGold,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Existing Member Linker OR Linked Confirmation
            val referredBy = summary.referredBy
            if (referredBy != null) {
                Surface(
                    color = ApprovedEmeraldBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.9.dp, ApprovedEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("referred_by_confirmed_box")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "✓ مسجّل بدعوة من: ${referredBy.referrerName} (كود #${referredBy.referrerCode})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ApprovedEmerald
                        )
                        Text(
                            text = if (referredBy.bonusAwardedToReferrer) {
                                "تاريخ الدخول: ${referredBy.joinDateIso} • أتممت ${referredBy.myActiveDaysCount} أيام نشاط وأُضيف +150 نقطة لصديقك تلقائياً 🎉"
                            } else {
                                val rem = (ReferralEngine.REFERRAL_REQUIRED_ACTIVE_DAYS - referredBy.myActiveDaysCount).coerceAtLeast(0)
                                "تاريخ الدخول: ${referredBy.joinDateIso} • نشاطك: ${referredBy.myActiveDaysCount}/${ReferralEngine.REFERRAL_REQUIRED_ACTIVE_DAYS} أيام (متبقي $rem أيام لإضافة +150 لصديقك)"
                            },
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GroupAdd,
                            contentDescription = null,
                            tint = WarmGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "دخلت عن طريق صديق؟ أدخل رقمه وتاريخ دخولك",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentTextColor
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputCode,
                            onValueChange = { inputCode = ReferralEngine.normalizeReferralDigits(it).take(5) },
                            label = { Text("كود الصديق (5 أرقام)", fontSize = 10.5.sp, maxLines = 1) },
                            placeholder = { Text("مثال: 47382", fontSize = 11.5.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("link_referrer_code_input")
                        )

                        OutlinedButton(
                            onClick = { openJoinDatePicker() },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(0.95f)
                                .heightIn(min = 52.dp)
                                .testTag("link_referrer_join_date_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = "اختيار تاريخ الدخول",
                                tint = WarmGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Column(horizontalAlignment = Alignment.Start) {
                                Text(
                                    text = "تاريخ الدخول",
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = joinDateIso,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (cleanCode.length == 5) {
                        val (bg, fg, msg) = when {
                            isSelfCode -> Triple(RejectedRedBg, RejectedRed, "لا يمكنك إدخال رقم الشير الخاص بك")
                            matchedReferrer != null -> Triple(
                                ApprovedEmeraldBg,
                                ApprovedEmerald,
                                "✓ تم التعرف على الصديق: ${matchedReferrer.fullName}"
                            )
                            else -> Triple(PendingAmberBg, PendingAmber, "لم يتم العثور على مشارك بالكود #$cleanCode")
                        }
                        Surface(
                            color = bg,
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            isLinking = true
                            onLinkReferralCode(cleanCode, joinDateIso) { ok, msg ->
                                isLinking = false
                                if (ok) inputCode = ""
                                if (msg.isNotBlank()) onFeedback(msg)
                            }
                        },
                        enabled = !isLinking && cleanCode.length == 5 && matchedReferrer != null && !isSelfCode,
                        colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("confirm_link_referrer_button")
                    ) {
                        if (isLinking) {
                            CircularProgressIndicator(
                                color = BrightGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = "تأكيد ربط الكود وحساب أيام التفاعل ✓",
                                fontSize = 12.sp,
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

