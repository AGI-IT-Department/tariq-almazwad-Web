package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LeaderboardShareFormatter {
    const val TOP_SHARE_LIMIT: Int = 50

    private fun formatNowArabic(): String {
        return runCatching {
            val arLocale = Locale("ar", "EG")
            val dateFmt = SimpleDateFormat("d MMMM yyyy", arLocale)
            val timeFmt = SimpleDateFormat("h:mm a", arLocale)
            val now = Date()
            "${dateFmt.format(now)} • الساعة ${timeFmt.format(now)}"
        }.getOrElse {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date())
        }
    }

    private fun rankBadge(rank: Int): String = when {
        rank == 1 -> "🥇"
        rank == 2 -> "🥈"
        rank == 3 -> "🥉"
        rank <= 10 -> "⭐"
        else -> "▫️"
    }

    /**
     * Builds an exciting, WhatsApp-ready Arabic Top-50 leaderboard share message
     * strictly WITHOUT showing any scores/points — only ranks 1..50 and names.
     */
    fun buildTop50Message(
        entries: List<LeaderboardEntry>,
        limit: Int = TOP_SHARE_LIMIT
    ): String {
        val topEntries = entries.take(limit)
        val stamp = formatNowArabic()
        val lines = mutableListOf(
            "🔥🏆 *تحديث أبطال تحدي طريق المذود (أفضل 50 مركز)* 🏆🔥",
            "✨ *اجتماع أبو سيفين للشباب الخريجين* ✨",
            "📅 لقطة لحظية: $stamp",
            "",
            "⚡ *خليكم مستعدين ومصحصحين!*",
            "الترتيب مولّع 🔥 وبيتغيّر *كذا مرة في اليوم الواحد* مع كل مهمة يومية أو أسبوعية بتتعتمد!",
            "🎯 الدرجات سرّية والمنافسة مفتوحة للجميع — كل مهمة بتعملها النهاردة ممكن ترفعك كذا مركز لفوق! 💪✨",
            ""
        )

        if (topEntries.isEmpty()) {
            lines.add("لا يوجد مشاركون في القائمة بعد — كن أول بطل يبدأ اليوم! 🌟")
        } else {
            lines.add("🏅 *ترتيب المراكز (1 — ${topEntries.size}) بدون درجات:*")
            lines.add("━━━━━━━━━━━━━━━")
            for (entry in topEntries) {
                val badge = rankBadge(entry.rank)
                val tieTag = if (entry.isTied) " (مكرر)" else ""
                val name = entry.user.fullName.trim()
                if (entry.rank <= 3) {
                    lines.add("$badge *المركز ${entry.rank}$tieTag: $name*")
                } else {
                    lines.add("$badge ${entry.rank}.$tieTag $name")
                }
            }
            lines.add("━━━━━━━━━━━━━━━")
        }

        lines.add("")
        lines.add("🚀 *يلا يا أبطال — محدش يقف!*")
        lines.add("اللي جوه الـ 50 يحافظ على مكانه ويطلع للقمة، واللي لسه برّه الفرصة قدامه كبيرة جداً ومفيش حاجة مستحيلة! 🙌🔥")
        lines.add("شدّوا حيلكم، كمّلوا مهامكم اليومية والأسبوعية، واجمعوا نقاط أكتر — التحديث الجاي ممكن يكون اسمك فوق! 🌟")
        lines.add("")
        lines.add("📖 *«كُلُّ شَيْءٍ أَسْتَطِيعُهُ فِي الْمَسِيحِ الَّذِي يُقَوِّينِي»*")

        return lines.joinToString("\n")
    }
}
