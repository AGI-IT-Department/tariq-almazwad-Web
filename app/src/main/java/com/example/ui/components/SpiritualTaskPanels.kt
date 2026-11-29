package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentTeal = if (isDark) BrightGold else MidnightTeal
    val accentGold = if (isDark) BrightGold else WarmGold
    val accentBurgundy = if (isDark) Color(0xFFF3A7B4) else NativityBurgundy
    val fastingTarget = SpiritualGuides.getFastingWeeklyTarget(activeWeek.weekNumber)
    val metaniasTarget = SpiritualGuides.getMetaniasWeeklyTarget(activeWeek.weekNumber)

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

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            )

            // 2. Metanias Weekly Progression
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
                            text = "الميطانيات (${activeWeek.titleAr}): على الأقل ${SpiritualGuides.formatMetaniasCountAr(metaniasTarget)} يومياً",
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

            Text(
                text = "التدرّج الأسبوعي: نبدأ في الأسبوع الأول بصوم انقطاعي على الأقل حتى 9 صباحاً (+1 ساعة كل أسبوع حتى 1 ظهراً) مع 5 مطانيات يومياً (+5 كل أسبوع حتى 25 مطانية) — ويصلك تنبيه يومي بها تلقائياً.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun JesusPrayerDailyPanel(
    activeWeek: WeeklySyllabusItem,
    dailyPrayers: List<JesusPrayerItem>,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentTeal = if (isDark) BrightGold else MidnightTeal
    val accentGold = if (isDark) BrightGold else WarmGold
    val accentBurgundy = if (isDark) Color(0xFFF3A7B4) else NativityBurgundy
    val target = SpiritualGuides.getJesusPrayerWeeklyTarget(activeWeek.weekNumber)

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

        // Daily 15 Rotating Jesus Prayer Petitions with Expressive Icons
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

                // Header Invocation
                Surface(
                    color = accentBurgundy.copy(alpha = if (isDark) 0.18f else 0.09f),
                    border = BorderStroke(1.dp, accentBurgundy.copy(alpha = 0.25f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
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
