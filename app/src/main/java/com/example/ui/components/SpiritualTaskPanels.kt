package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.JesusPrayerItem
import com.example.data.SpiritualGuides
import com.example.data.WeeklySyllabusItem
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.ApprovedEmerald
import com.example.ui.theme.BrightGold
import com.example.ui.theme.MidnightTeal
import com.example.ui.theme.NativityBurgundy
import com.example.ui.theme.WarmGold

private fun jesusPrayerIcon(iconKey: String): ImageVector = when (iconKey) {
    "feather" -> Icons.Filled.VolunteerActivism
    "prayer" -> Icons.Filled.SelfImprovement
    "sunrise" -> Icons.Filled.WbTwilight
    "droplet" -> Icons.Filled.WaterDrop
    "book" -> Icons.Filled.MenuBook
    "sparkles" -> Icons.Filled.AutoAwesome
    "hourglass" -> Icons.Filled.HourglassTop
    "gift" -> Icons.Filled.CardGiftcard
    "anchor" -> Icons.Filled.Anchor
    "lightbulb" -> Icons.Filled.Lightbulb
    "humility" -> Icons.Filled.FavoriteBorder
    "scale" -> Icons.Filled.Balance
    "shield" -> Icons.Filled.Shield
    "heart" -> Icons.Filled.Favorite
    "users" -> Icons.Filled.Groups
    "smile" -> Icons.Filled.SentimentVerySatisfied
    "peace" -> Icons.Filled.Spa
    "patience" -> Icons.Filled.Timer
    "kindness" -> Icons.Filled.Handshake
    "sun" -> Icons.Filled.WbSunny
    "flame" -> Icons.Filled.LocalFireDepartment
    "leaf" -> Icons.Filled.Eco
    "eye" -> Icons.Filled.Visibility
    "crown" -> Icons.Filled.WorkspacePremium
    else -> Icons.Filled.AutoAwesome
}

private fun jesusPrayerToneColor(iconKey: String, isDark: Boolean): Color {
    val teal = if (isDark) BrightGold else MidnightTeal
    val gold = if (isDark) BrightGold else WarmGold
    val burgundy = if (isDark) Color(0xFFF3A7B4) else NativityBurgundy
    val emerald = ApprovedEmerald

    return when (iconKey) {
        "droplet", "humility", "heart", "flame" -> burgundy
        "prayer", "sunrise", "sparkles", "lightbulb", "smile", "patience", "sun", "crown" -> gold
        "gift", "scale", "users", "kindness", "leaf" -> emerald
        else -> teal
    }
}

@Composable
fun MetaniasWeeklyPanel(
    activeWeek: WeeklySyllabusItem,
    mode: String = "both",
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentTeal = if (isDark) BrightGold else MidnightTeal
    val accentGold = if (isDark) BrightGold else WarmGold
    val accentBurgundy = if (isDark) Color(0xFFF3A7B4) else NativityBurgundy
    val fastingTarget = SpiritualGuides.getFastingWeeklyTarget(activeWeek.weekNumber)
    val metaniasTarget = SpiritualGuides.getMetaniasWeeklyTarget(activeWeek.weekNumber)
    val showFasting = mode == "both" || mode == "fasting"
    val showMetanias = mode == "both" || mode == "metanias"

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, WarmGold.copy(alpha = if (isDark) 0.38f else 0.5f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // 1. Abstinence Fasting Weekly Progression
            if (showFasting) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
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
                                imageVector = Icons.Filled.AccessTime,
                                contentDescription = null,
                                tint = accentGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "الصوم الانقطاعي (${activeWeek.titleAr}): على الأقل حتى ${fastingTarget.fullTimeAr}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentTeal
                            )
                        }
                        Surface(
                            color = accentTeal.copy(alpha = 0.13f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "+1 ساعة كل أسبوع",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentTeal,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        SpiritualGuides.FASTING_WEEKLY_PLAN.forEach { step ->
                            val isCurrent = step.weekNumber == activeWeek.weekNumber
                            Surface(
                                color = if (isCurrent) MidnightTeal else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isCurrent) BrightGold.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = step.shortLabelAr,
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) BrightGold else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = step.shortTimeAr,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showFasting && showMetanias) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                )
            }

            // 2. Metanias Weekly Progression
            if (showMetanias) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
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
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = accentBurgundy,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "المطانيات (${activeWeek.titleAr}): على الأقل ${SpiritualGuides.formatMetaniasCountAr(metaniasTarget)} يومياً",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentTeal
                            )
                        }
                        Surface(
                            color = accentBurgundy.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "+5 كل أسبوع",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentBurgundy,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        SpiritualGuides.METANIAS_WEEKLY_PLAN.forEach { step ->
                            val isCurrent = step.weekNumber == activeWeek.weekNumber
                            Surface(
                                color = if (isCurrent) NativityBurgundy else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isCurrent) BrightGold.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = step.shortLabelAr,
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) BrightGold else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${step.targetCount}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = when (mode) {
                    "fasting" ->
                        "التدرّج الأسبوعي: نبدأ في الأسبوع الأول بصوم انقطاعي على الأقل حتى 9 صباحاً (+1 ساعة كل أسبوع حتى 1 ظهراً) — وتُوقف المهمة تلقائياً يومَي السبت والأحد بحسب طقس الكنيسة القبطية الأرثوذكسية وتُفعَّل من الاثنين للجمعة."
                    "metanias" ->
                        "التدرّج الأسبوعي: نبدأ في الأسبوع الأول بـ 5 مطانيات يومياً (+5 كل أسبوع حتى 25 مطانية) — وتُوقف المهمة تلقائياً يومَي السبت والأحد بحسب طقس الكنيسة القبطية الأرثوذكسية وتُفعَّل من الاثنين للجمعة."
                    else ->
                        "التدرّج الأسبوعي: نبدأ في الأسبوع الأول بصوم انقطاعي على الأقل حتى 9 صباحاً (+1 ساعة كل أسبوع حتى 1 ظهراً) مع 5 مطانيات يومياً (+5 كل أسبوع حتى 25 مطانية) — وتُوقف المهمة تلقائياً يومَي السبت والأحد بحسب طقس الكنيسة القبطية الأرثوذكسية وتُفعَّل من الاثنين للجمعة."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private const val JESUS_PRAYER_COUNTER_PREFS = "tariq_jesus_prayer_counter"

fun getStoredJesusPrayerCount(context: Context, userId: String, todayKey: String): Int {
    val prefs = context.getSharedPreferences(JESUS_PRAYER_COUNTER_PREFS, Context.MODE_PRIVATE)
    return prefs.getInt("count_${userId}_$todayKey", 0).coerceAtLeast(0)
}

private fun saveStoredJesusPrayerCount(
    context: Context,
    userId: String,
    todayKey: String,
    count: Int
) {
    val prefs = context.getSharedPreferences(JESUS_PRAYER_COUNTER_PREFS, Context.MODE_PRIVATE)
    prefs.edit().putInt("count_${userId}_$todayKey", count.coerceIn(0, 9999)).apply()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun JesusPrayerDailyPanel(
    activeWeek: WeeklySyllabusItem,
    dailyPrayers: List<JesusPrayerItem>,
    userId: String,
    todayKey: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentTeal = if (isDark) BrightGold else MidnightTeal
    val accentGold = if (isDark) BrightGold else WarmGold
    val accentBurgundy = if (isDark) Color(0xFFF3A7B4) else NativityBurgundy
    val target = SpiritualGuides.getJesusPrayerWeeklyTarget(activeWeek.weekNumber)

    var count by remember(userId, todayKey) {
        mutableIntStateOf(getStoredJesusPrayerCount(context, userId, todayKey))
    }

    fun updateCount(next: Int) {
        val clamped = next.coerceIn(0, 9999)
        count = clamped
        saveStoredJesusPrayerCount(context, userId, todayKey, clamped)
    }

    val isGoalReached = count >= target

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Weekly Target Card
        Surface(
            color = MaterialTheme.colorScheme.surface,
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = accentBurgundy,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "هدف ${activeWeek.titleAr}: على الأقل $target مرة يومياً",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentTeal
                        )
                    }
                    Surface(
                        color = WarmGold.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "+25 كل أسبوع",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentTeal,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                // 5-week progression grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SpiritualGuides.JESUS_PRAYER_WEEKLY_PLAN.forEach { step ->
                        val isCurrent = step.weekNumber == activeWeek.weekNumber
                        Surface(
                            color = if (isCurrent) NativityBurgundy else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isCurrent) BrightGold.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 5.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = step.shortLabelAr,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurrent) BrightGold else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${step.targetCount}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Daily 10 Rotating Jesus Prayer Petitions with Expressive Icons
        Surface(
            color = if (isDark) MaterialTheme.colorScheme.surface else Color(0xFFFFFDF8),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accentGold.copy(alpha = if (isDark) 0.36f else 0.5f)),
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
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = accentGold,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "صلوات مساعدة لليوم",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentTeal
                        )
                    }
                    Surface(
                        color = accentTeal.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${dailyPrayers.size} صلوات تتجدد يومياً",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentTeal,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                // Header Invocation with Single Compact Tap Counter Button at Start (Right in RTL)
                Surface(
                    color = accentBurgundy.copy(alpha = if (isDark) 0.18f else 0.09f),
                    border = BorderStroke(1.dp, accentBurgundy.copy(alpha = 0.25f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        // Single Compact Tap-to-Count Button (+1 on tap, reset on long-press)
                        Surface(
                            color = if (isGoalReached) ApprovedEmerald else MidnightTeal,
                            shape = RoundedCornerShape(11.dp),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 72.dp, minHeight = 50.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .combinedClickable(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        updateCount(count + 1)
                                    },
                                    onLongClick = {
                                        if (count > 0) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            updateCount(0)
                                        }
                                    }
                                )
                                .testTag("jesus_prayer_increment_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Text(
                                            text = "$count",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 18.sp,
                                            lineHeight = 20.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isGoalReached) Color.White else BrightGold
                                        )
                                        Text(
                                            text = "/$target",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            lineHeight = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White.copy(alpha = 0.78f),
                                            modifier = Modifier.padding(bottom = 1.dp)
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "زيادة عداد صلاة يسوع",
                                        tint = if (isGoalReached) Color.White else BrightGold,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = if (isGoalReached) "ممتاز ✨" else "عدّاد",
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isGoalReached) Color.White else BrightGold
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "«يا ربي يسوع المسيح...»",
                                fontFamily = AmiriFontFamily,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentBurgundy,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "ردّدها مع أي من الصلوات التالية بتركيز وخشوع خلال يومك",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // 15 Daily Petitions List
                dailyPrayers.forEachIndexed { idx, prayer ->
                    val tone = jesusPrayerToneColor(prayer.iconKey, isDark)
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(tone.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = jesusPrayerIcon(prayer.iconKey),
                                    contentDescription = null,
                                    tint = tone,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = prayer.text,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
