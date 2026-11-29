package com.example.data

import kotlin.math.abs

data class JesusPrayerItem(
    val id: Int,
    val text: String,
    val iconKey: String
)

data class WeeklyProgressionTarget(
    val weekNumber: Int,
    val shortLabelAr: String,
    val targetCount: Int
)

data class FastingProgressionTarget(
    val weekNumber: Int,
    val shortLabelAr: String,
    val endHour24: Int,
    val shortTimeAr: String,
    val fullTimeAr: String
)

object SpiritualGuides {

    /**
     * Progressive weekly minimum for Abstinence Fasting (الصوم الانقطاعي):
     * Week 1: 9 AM | Week 2: 10 AM | Week 3: 11 AM | Week 4: 12 PM | Week 5: 1 PM (+1 hour each week).
     */
    val FASTING_WEEKLY_PLAN: List<FastingProgressionTarget> = listOf(
        FastingProgressionTarget(1, "أ1", 9, "9 ص", "9 صباحاً"),
        FastingProgressionTarget(2, "أ2", 10, "10 ص", "10 صباحاً"),
        FastingProgressionTarget(3, "أ3", 11, "11 ص", "11 صباحاً"),
        FastingProgressionTarget(4, "أ4", 12, "12 ظ", "12 ظهراً"),
        FastingProgressionTarget(5, "أ5", 13, "1 ظ", "1 ظهراً")
    )

    fun getFastingWeeklyTarget(weekNumber: Int): FastingProgressionTarget {
        val clamped = weekNumber.coerceIn(1, 5)
        return FASTING_WEEKLY_PLAN[clamped - 1]
    }

    fun formatFastingEndTimeAr(weekNumber: Int): String {
        return getFastingWeeklyTarget(weekNumber).fullTimeAr
    }

    /**
     * Progressive weekly minimum for Metanias (المطانيات):
     * Week 1: 5 | Week 2: 10 | Week 3: 15 | Week 4: 20 | Week 5: 25 (+5 each week).
     */
    val METANIAS_WEEKLY_PLAN: List<WeeklyProgressionTarget> = listOf(
        WeeklyProgressionTarget(1, "أ1", 5),
        WeeklyProgressionTarget(2, "أ2", 10),
        WeeklyProgressionTarget(3, "أ3", 15),
        WeeklyProgressionTarget(4, "أ4", 20),
        WeeklyProgressionTarget(5, "أ5", 25)
    )

    fun getMetaniasWeeklyTarget(weekNumber: Int): Int {
        return weekNumber.coerceIn(1, 5) * 5
    }

    fun formatMetaniasCountAr(count: Int): String {
        return if (count <= 10) "$count مطانيات" else "$count مطانية"
    }

    fun formatFastingAndMetaniasReminderAr(weekNumber: Int): String {
        val fastingTime = formatFastingEndTimeAr(weekNumber)
        val metaniasCount = formatMetaniasCountAr(getMetaniasWeeklyTarget(weekNumber))
        return "صوم انقطاعي حتى $fastingTime على الأقل + $metaniasCount يومياً"
    }

    /**
     * Progressive weekly minimum for Jesus Prayer (صلاة يسوع):
     * Week 1: 50 | Week 2: 75 | Week 3: 100 | Week 4: 125 | Week 5: 150 (+25 each week).
     */
    val JESUS_PRAYER_WEEKLY_PLAN: List<WeeklyProgressionTarget> = listOf(
        WeeklyProgressionTarget(1, "أ1", 50),
        WeeklyProgressionTarget(2, "أ2", 75),
        WeeklyProgressionTarget(3, "أ3", 100),
        WeeklyProgressionTarget(4, "أ4", 125),
        WeeklyProgressionTarget(5, "أ5", 150)
    )

    fun getJesusPrayerWeeklyTarget(weekNumber: Int): Int {
        val clamped = weekNumber.coerceIn(1, 5)
        return 50 + (clamped - 1) * 25
    }

    /**
     * Complete bank of 24 short Jesus Prayer petitions ("يا ربي يسوع المسيح...").
     */
    val ALL_JESUS_PRAYERS: List<JesusPrayerItem> = listOf(
        JesusPrayerItem(1, "في يديك أستودع روحي", "feather"),
        JesusPrayerItem(2, "علمني كيف أصلي", "prayer"),
        JesusPrayerItem(3, "ساعدني أبدأ معاك اليوم", "sunrise"),
        JesusPrayerItem(4, "ارحمني أنا الخاطئ وطهرني بدمك", "droplet"),
        JesusPrayerItem(5, "أعني واسندني بوصاياك", "book"),
        JesusPrayerItem(6, "نقِّ قلبي وفكري من كل ما لا يرضيك", "sparkles"),
        JesusPrayerItem(7, "علمني أنتظرك في كل أمور حياتي", "hourglass"),
        JesusPrayerItem(8, "ساعدني أشكرك في كل وقت وعلى كل حال", "gift"),
        JesusPrayerItem(9, "علمني أتكل عليك أنت وحدك", "anchor"),
        JesusPrayerItem(10, "أعطني حكمة في أقوالي وتصرفاتي", "lightbulb"),
        JesusPrayerItem(11, "أعطني قلباً متضعاً منكسراً أمامك", "humility"),
        JesusPrayerItem(12, "ساعدني أكتفي بما عندي", "scale"),
        JesusPrayerItem(13, "احفظني من محبة المال", "shield"),
        JesusPrayerItem(14, "علمني كيف أحبك من كل قلبي ونفسي وفكري وقدرتي", "heart"),
        JesusPrayerItem(15, "علمني أن أحب قريبي كنفسي", "users"),
        JesusPrayerItem(16, "علمني كيف أحيا فرحاً كل حين", "smile"),
        JesusPrayerItem(17, "أعطني سلامك الذي يفوق كل عقل", "peace"),
        JesusPrayerItem(18, "ساعدني لكي أكون طويل الأناة", "patience"),
        JesusPrayerItem(19, "علمني اللطف في معاملتي مع الآخرين", "kindness"),
        JesusPrayerItem(20, "ساعدني أكون إنساناً صالحاً لكل من حولي", "sun"),
        JesusPrayerItem(21, "أعن ضعف إيماني وثبتني فيك إلى النفس الأخير", "flame"),
        JesusPrayerItem(22, "علمني حياة الهدوء والوداعة", "leaf"),
        JesusPrayerItem(23, "أعطني أن أحيا عفيف النظر والسمع والكلام", "eye"),
        JesusPrayerItem(24, "افتح عيني على جمال الحياة الأبدية وساعدني أستعد له", "crown")
    )

    private fun computeDailySeed(today: FastDate): Long {
        val diffDays = FastDate.daysBetween(FastCalendar.START_DATE, today).toLong()
        return abs(diffDays + 1000L) + 1L
    }

    /**
     * Deterministically picks 15 varied Jesus Prayer petitions for a given day
     * (synchronized identically between Android and Web).
     */
    fun getDailyJesusPrayers(
        today: FastDate = FastDate.today(),
        count: Int = 15
    ): List<JesusPrayerItem> {
        val items = ALL_JESUS_PRAYERS.toMutableList()
        var seed = ((computeDailySeed(today) * 1103515245L + 12345L) and 0x7fffffffL)
        if (seed == 0L) seed = 1L

        fun nextRand(): Int {
            seed = (seed * 48271L) % 2147483647L
            return seed.toInt()
        }

        for (i in items.size - 1 downTo 1) {
            val j = nextRand() % (i + 1)
            val tmp = items[i]
            items[i] = items[j]
            items[j] = tmp
        }

        return items.take(count.coerceAtMost(items.size))
    }
}
