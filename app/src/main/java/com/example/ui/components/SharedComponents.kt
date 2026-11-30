package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Church
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ChallengeTask
import com.example.data.FastCalendar
import com.example.data.FastDate
import com.example.data.SubmissionStatus
import com.example.data.TaskFrequency
import com.example.data.UrlValidator
import com.example.ui.theme.AmiriFontFamily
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun taskIconForKey(key: String): ImageVector = when (key) {
    "book" -> Icons.Filled.MenuBook
    "quiz" -> Icons.Filled.Quiz
    "confession" -> Icons.Filled.VerifiedUser
    "church" -> Icons.Filled.Church
    "music" -> Icons.Filled.MusicNote
    "groups" -> Icons.Filled.Groups
    "prayer" -> Icons.Filled.SelfImprovement
    "heart" -> Icons.Filled.Favorite
    "flame" -> Icons.Filled.LocalFireDepartment
    else -> Icons.Filled.Star
}

fun normalizeWhatsAppPhone(rawPhone: String): String? {
    val digits = rawPhone.filter { it.isDigit() }
    if (digits.isEmpty()) return null
    val normalized = when {
        digits.startsWith("00") -> digits.removePrefix("00")
        digits.startsWith("05") && digits.length == 10 -> "971${digits.removePrefix("0")}"
        digits.startsWith("5") && digits.length == 9 -> "971$digits"
        digits.startsWith("01") && digits.length == 11 -> "20${digits.removePrefix("0")}"
        digits.startsWith("1") && digits.length == 10 -> "20$digits"
        else -> digits
    }
    return normalized.takeIf { it.length >= 8 }
}

fun openWhatsAppChat(context: Context, rawPhone: String, message: String = ""): Boolean {
    val normalized = normalizeWhatsAppPhone(rawPhone) ?: return false

    val encodedMsg = if (message.isBlank()) "" else "&text=${Uri.encode(message)}"

    // 1. Direct deep-link into regular personal WhatsApp (com.whatsapp) — NEVER WhatsApp Business (com.whatsapp.w4b)
    val schemeUri = Uri.parse("whatsapp://send?phone=$normalized$encodedMsg")
    val schemeIntent = Intent(Intent.ACTION_VIEW, schemeUri).apply {
        setPackage("com.whatsapp")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(schemeIntent); true }.getOrDefault(false)) {
        return true
    }

    // 2. HTTPS WhatsApp API link pinned explicitly to regular WhatsApp (com.whatsapp)
    val directUri = Uri.parse("https://api.whatsapp.com/send?phone=$normalized$encodedMsg")
    val regularWhatsAppIntent = Intent(Intent.ACTION_VIEW, directUri).apply {
        setPackage("com.whatsapp")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(regularWhatsAppIntent); true }.getOrDefault(false)) {
        return true
    }

    // 3. Last-resort web fallback only if regular WhatsApp is not installed on the device
    val fallbackUri = Uri.parse(
        if (message.isBlank()) "https://api.whatsapp.com/send?phone=$normalized"
        else "https://api.whatsapp.com/send?phone=$normalized$encodedMsg"
    )
    return runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, fallbackUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        true
    }.getOrDefault(false)
}

fun openSafeExternalUrl(context: Context, url: String) {
    if (!UrlValidator.isSafeHttpUrl(url)) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}

fun sharePlainText(context: Context, text: String, title: String = "مشاركة") {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}

fun formatTimestampArabic(epochMillis: Long): String {
    val sdf = SimpleDateFormat("dd/MM/yyyy • hh:mm a", Locale("ar"))
    return sdf.format(Date(epochMillis))
}

fun formatTimeArabic(hour: Int, minute: Int): String {
    val period = if (hour < 12) "ص" else "م"
    val h12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return String.format(Locale.US, "%02d:%02d %s", h12, minute, period)
}

@Composable
fun NativityAppHeader(
    isSupabaseLive: Boolean,
    pendingAdminCount: Int,
    onOpenAdmin: () -> Unit,
    onOpenReminders: (() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null,
    onLogout: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MidnightTeal,
        shadowElevation = 4.dp
    ) {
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
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.5f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.logo_challenge_emblem),
                            contentDescription = "شعار تحدي طريق المزود",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "تحدي طريق المزود",
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "صوم الميلاد • شباب أبو سيفين",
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (onRefresh != null && isSupabaseLive) {
                        HeaderActionPill(
                            icon = Icons.Filled.Refresh,
                            contentDescription = "تحديث البيانات",
                            tint = Color.White.copy(alpha = 0.92f),
                            onClick = onRefresh,
                            testTag = "header_refresh_button"
                        )
                    }
                    if (onOpenReminders != null) {
                        HeaderActionPill(
                            icon = Icons.Filled.NotificationsActive,
                            contentDescription = "التنبيهات اليومية",
                            tint = BrightGold,
                            onClick = onOpenReminders,
                            testTag = "header_reminders_button"
                        )
                    }
                    BadgedBox(
                        badge = {
                            if (pendingAdminCount > 0) {
                                Badge(containerColor = NativityBurgundy) {
                                    Text(
                                        text = "$pendingAdminCount",
                                        color = Color.White,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    ) {
                        HeaderActionPill(
                            icon = Icons.Filled.AdminPanelSettings,
                            contentDescription = "دخول الخادم / الأدمن",
                            tint = Color.White,
                            onClick = onOpenAdmin,
                            testTag = "header_admin_login_button"
                        )
                    }
                    if (onLogout != null) {
                        HeaderActionPill(
                            icon = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "تسجيل الخروج",
                            tint = Color.White.copy(alpha = 0.92f),
                            onClick = onLogout,
                            testTag = "header_logout_button"
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(WarmGold.copy(alpha = 0.25f))
            )
        }
    }
}

@Composable
private fun HeaderActionPill(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(36.dp)
            .height(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.10f),
            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun StatusBadge(
    status: SubmissionStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon) = when (status) {
        SubmissionStatus.PENDING -> Triple(PendingAmberBg, PendingAmber, Icons.Filled.HourglassTop)
        SubmissionStatus.APPROVED -> Triple(ApprovedEmeraldBg, ApprovedEmerald, Icons.Filled.CheckCircle)
        SubmissionStatus.REJECTED -> Triple(RejectedRedBg, RejectedRed, Icons.Filled.ErrorOutline)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = status.labelAr,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = when (status) {
                    SubmissionStatus.PENDING -> "قيد المراجعة ⏳"
                    SubmissionStatus.APPROVED -> "تم الاعتماد ✅"
                    SubmissionStatus.REJECTED -> "مرفوض ❌"
                },
                style = MaterialTheme.typography.labelMedium,
                color = fg
            )
        }
    }
}

@Composable
fun DailyVerseBanner(
    verseText: String,
    reference: String,
    encouragement: String = "",
    fatherQuote: String = "",
    fatherName: String = "",
    chapterLabel: String = "",
    onShare: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (verseText.isBlank()) return
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentGold = if (isDark) BrightGold else WarmGold
    val accentPrimary = if (isDark) BrightGold else MidnightTeal
    val accentBurgundy = if (isDark) Color(0xFFF3A7B4) else NativityBurgundy
    val cardBg = if (isDark) MaterialTheme.colorScheme.surface else Color(0xFFFFFDF8)
    val quoteBoxBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
    } else {
        Color(0xFFFBF5E8)
    }

    val hasPatristic = fatherQuote.isNotBlank()
    val shareText = if (hasPatristic) {
        "$verseText\n($reference)\n\n«$fatherQuote»\n— $fatherName\n— تحدي طريق المزود • اجتماع أبو سيفين للشباب الخريجين"
    } else {
        "$verseText\n($reference)\n$encouragement\n— تحدي طريق المزود • اجتماع أبو سيفين للشباب الخريجين"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_verse_banner"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.2.dp, accentGold.copy(alpha = if (isDark) 0.42f else 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Royal Coptic top accent bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(NativityBurgundy, WarmGold, MidnightTeal)
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header Row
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
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(accentGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = accentGold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "آية وقول آبائي لليوم",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentPrimary
                            )
                            if (chapterLabel.isNotBlank()) {
                                Text(
                                    text = "من ورد اليوم: $chapterLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.6f else 0.7f),
                        border = BorderStroke(1.dp, accentGold.copy(alpha = 0.3f))
                    ) {
                        IconButton(
                            onClick = { onShare(shareText) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("share_daily_verse_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "مشاركة الآية والقول الآبائي",
                                tint = accentPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                // Prominent Bible Verse
                Text(
                    text = verseText,
                    fontFamily = AmiriFontFamily,
                    fontSize = 20.sp,
                    lineHeight = 31.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                )

                // Reference Pill
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = accentBurgundy.copy(alpha = if (isDark) 0.18f else 0.10f),
                        border = BorderStroke(1.dp, accentBurgundy.copy(alpha = 0.25f)),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MenuBook,
                                contentDescription = null,
                                tint = accentBurgundy,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = reference,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentBurgundy
                            )
                        }
                    }
                }

                // Distinct Harmonious Coptic Church Fathers Quote Box
                if (hasPatristic) {
                    Surface(
                        color = quoteBoxBg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, accentGold.copy(alpha = 0.32f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .padding(11.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(accentGold, accentBurgundy)
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "من أقوال آباء الكنيسة القبطية الأرثوذكسية",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentGold
                                )
                                Text(
                                    text = "«$fatherQuote»",
                                    style = MaterialTheme.typography.bodyMedium,
                                    lineHeight = 22.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (fatherName.isNotBlank()) {
                                    Text(
                                        text = "— $fatherName",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accentPrimary,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                } else if (encouragement.isNotBlank()) {
                    Surface(
                        color = quoteBoxBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accentGold.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = encouragement,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskSubmissionBottomSheet(
    task: ChallengeTask,
    initialNote: String = "",
    onDismiss: () -> Unit,
    onConfirmSubmit: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var note by remember(task.id, initialNote) { mutableStateOf(initialNote) }
    val freq = TaskFrequency.fromKey(task.frequency)
    val periodLabel = FastCalendar.periodLabelForTask(freq, FastDate.today())

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MidnightTeal.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = taskIconForKey(task.iconKey),
                        contentDescription = null,
                        tint = MidnightTeal,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$periodLabel • +${task.points} نقطة بعد الاعتماد",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmGold
                    )
                }
            }

            if (task.description.isNotBlank()) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("ملاحظة قصيرة للخادم (اختياري)") },
                placeholder = { Text("مثال: قرأت إنجيل لوقا الأصحاح الأول") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bottom_sheet_note_input")
            )

            Surface(
                color = PendingAmberBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "سيتم إرسال الإنجاز بحالة «قيد المراجعة ⏳» وستُضاف ${task.points} نقطة لرصيدك فور اعتماد الخادم.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MidnightTealDark,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = { onConfirmSubmit(note) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("bottom_sheet_submit_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MidnightTeal)
            ) {
                Text(
                    text = "تأكيد وإرسال الإنجاز (+${task.points} نقطة)",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
            }
        }
    }
}
