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
     * Builds an exciting, WhatsApp-ready Arabic full leaderboard share message
     * showing ranks, names, and total approved points for all participants.
     */
    fun buildTop50Message(
        entries: List<LeaderboardEntry>,
        limit: Int? = null
    ): String {
        val listedEntries = if (limit != null && limit > 0) entries.take(limit) else entries
        val stamp = formatNowArabic()
        val lines = mutableListOf(
            "🔥🏆 *تحديث أبطال تحدي طريق المذود (القائمة الكاملة)* 🏆🔥",
            "✨ *اجتماع أبو سيفين للشباب الخريجين* ✨",
            "📅 لقطة لحظية: $stamp",
            "",
            "⚡ *خليكم مستعدين ومصحصحين!*",
            "الترتيب مولّع 🔥 وبيتغيّر *كذا مرة في اليوم الواحد* مع كل مهمة يومية أو أسبوعية بتتعتمد!",
            "🎯 المنافسة مشتعلة بين الكل — كل مهمة بتعملها النهاردة ممكن ترفعك كذا مركز لفوق وتقرّبك من القمة! 💪✨",
            ""
        )

        if (listedEntries.isEmpty()) {
            lines.add("لا يوجد مشاركون في القائمة بعد — كن أول بطل يبدأ اليوم! 🌟")
        } else {
            lines.add("🏅 *ترتيب جميع الأبطال (${listedEntries.size} بطل) بإجمالي النقاط:*")
            lines.add("━━━━━━━━━━━━━━━")
            for (entry in listedEntries) {
                val badge = rankBadge(entry.rank)
                val tieTag = if (entry.isTied) " (مكرر)" else ""
                val name = entry.user.fullName.trim()
                val pts = entry.totalApprovedPoints
                if (entry.rank <= 3) {
                    lines.add("$badge *المركز ${entry.rank}$tieTag: $name* — *$pts نقطة*")
                } else {
                    lines.add("$badge ${entry.rank}.$tieTag $name — $pts نقطة")
                }
            }
            lines.add("━━━━━━━━━━━━━━━")
        }

        lines.add("")
        lines.add("🚀 *يلا يا أبطال — محدش يقف!*")
        lines.add("اللي في المقدمة يحافظ على مكانه ويطلع للقمة، واللي لسه تحت شوية الفرصة قدامه كبيرة جداً ومفيش حاجة مستحيلة! 🙌🔥")
        lines.add("شدّوا حيلكم، كمّلوا مهامكم اليومية والأسبوعية، واجمعوا نقاط أكتر — التحديث الجاي ممكن يكون اسمك فوق! 🌟")
        lines.add("")
        lines.add("📖 *«كُلُّ شَيْءٍ أَسْتَطِيعُهُ فِي الْمَسِيحِ الَّذِي يُقَوِّينِي»*")

        return lines.joinToString("\n")
    }
}
