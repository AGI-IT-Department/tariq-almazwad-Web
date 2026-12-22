package com.example.data

import java.util.Calendar

enum class InactivityStage {
    ACTIVE,
    WARNING_DAY_6,
    WARNING_DAY_7,
    EXPIRED_REMOVE
}

data class UserInactivityStatus(
    val user: YouthUser,
    val lastActivityDate: FastDate,
    val lastActivityIso: String,
    val hasAnyRealTask: Boolean,
    val inactiveDays: Int,
    val stage: InactivityStage,
    val daysRemainingBeforeRemoval: Int
)

object InactivityEngine {
    const val INACTIVITY_WARNING_DAY_1 = 6
    const val INACTIVITY_WARNING_DAY_2 = 7
    const val INACTIVITY_DELETE_AFTER_DAYS = 7

    private val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")

    fun parseIsoFastDate(iso: String?): FastDate? {
        val clean = iso?.trim().orEmpty()
        if (!ISO_DATE_REGEX.matches(clean)) return null
        val parts = clean.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
        val d = parts.getOrNull(2)?.toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return FastDate(y, m, d)
    }

    fun fastDateFromMillis(millis: Long): FastDate {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return FastDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun isPolicyActive(today: FastDate = FastDate.today()): Boolean =
        FastCalendar.isWithinChallengeWindow(today)

    /**
     * Evaluates a participant's consecutive inactive days since their latest real
     * (non-rejected, non-system) task or registration date (clamped to challenge start).
     */
    fun evaluateUserInactivity(
        user: YouthUser,
        allSubmissions: List<TaskSubmission>,
        today: FastDate = FastDate.today()
    ): UserInactivityStatus {
        val createdDate = fastDateFromMillis(user.createdAt)
        var anchor = if (createdDate < FastCalendar.START_DATE) FastCalendar.START_DATE else createdDate

        val isTrialNow = FastCalendar.isTrialMode(today)
        var hasAnyRealTask = false

        for (sub in allSubmissions) {
            if (sub.userId != user.id) continue
            if (sub.status == SubmissionStatus.REJECTED.key) continue
            if (sub.periodKey.startsWith("BONUS_RESTORE_")) {
                val fromIso = parseIsoFastDate(sub.submissionDate)
                if (fromIso != null && fromIso > anchor) {
                    anchor = fromIso
                }
                if (sub.submittedAt > 0L) {
                    val fromTs = fastDateFromMillis(sub.submittedAt)
                    if (fromTs <= today && fromTs > anchor) {
                        anchor = fromTs
                    }
                }
                continue
            }
            if (ReferralEngine.isSystemOrBonusSubmission(sub)) continue
            if (!isTrialNow && FastCalendar.isTrialSubmission(sub)) continue

            hasAnyRealTask = true
            val fromIso = parseIsoFastDate(sub.submissionDate)
            if (fromIso != null && fromIso > anchor) {
                anchor = fromIso
            }
            if (sub.submittedAt > 0L) {
                val fromTs = fastDateFromMillis(sub.submittedAt)
                if (fromTs <= today && fromTs > anchor) {
                    anchor = fromTs
                }
            }
        }

        val inactiveDays = FastDate.daysBetween(anchor, today).toInt().coerceAtLeast(0)
        val policyActive = isPolicyActive(today)

        val stage = when {
            !policyActive -> InactivityStage.ACTIVE
            inactiveDays > INACTIVITY_DELETE_AFTER_DAYS -> InactivityStage.EXPIRED_REMOVE
            inactiveDays == INACTIVITY_WARNING_DAY_2 -> InactivityStage.WARNING_DAY_7
            inactiveDays == INACTIVITY_WARNING_DAY_1 -> InactivityStage.WARNING_DAY_6
            else -> InactivityStage.ACTIVE
        }

        return UserInactivityStatus(
            user = user,
            lastActivityDate = anchor,
            lastActivityIso = anchor.toIsoString(),
            hasAnyRealTask = hasAnyRealTask,
            inactiveDays = inactiveDays,
            stage = stage,
            daysRemainingBeforeRemoval = (INACTIVITY_DELETE_AFTER_DAYS - inactiveDays).coerceAtLeast(0)
        )
    }

    /**
     * Guardrail before automatic database removal: only run when inside the official
     * challenge window and when both users and submissions datasets are non-empty.
     */
    fun canRunAutomaticInactivityCleanup(
        users: List<YouthUser>,
        submissions: List<TaskSubmission>,
        today: FastDate = FastDate.today()
    ): Boolean = isPolicyActive(today) && users.isNotEmpty() && submissions.isNotEmpty()

    fun findExpiredInactiveUsers(
        users: List<YouthUser>,
        submissions: List<TaskSubmission>,
        today: FastDate = FastDate.today()
    ): List<UserInactivityStatus> {
        if (!canRunAutomaticInactivityCleanup(users, submissions, today)) return emptyList()
        return users
            .map { evaluateUserInactivity(it, submissions, today) }
            .filter { it.stage == InactivityStage.EXPIRED_REMOVE }
    }

    fun findAtRiskInactiveUsers(
        users: List<YouthUser>,
        submissions: List<TaskSubmission>,
        today: FastDate = FastDate.today()
    ): List<UserInactivityStatus> {
        if (!isPolicyActive(today)) return emptyList()
        return users
            .map { evaluateUserInactivity(it, submissions, today) }
            .filter { it.stage == InactivityStage.WARNING_DAY_6 || it.stage == InactivityStage.WARNING_DAY_7 }
            .sortedByDescending { it.inactiveDays }
    }

    fun buildWarningNotificationContent(
        stage: InactivityStage,
        userFullName: String
    ): Pair<String, String> {
        val firstName = userFullName.trim().split(Regex("""\s+""")).firstOrNull().orEmpty().ifEmpty { "بطل" }
        return if (stage == InactivityStage.WARNING_DAY_7) {
            "🚨 إنذار أخير — اليوم الـ 7 بدون تفاعل!" to
                "يا $firstName، اليوم هو اليوم الـ 7 والأخير بدون إكمال أي مهمة في تحدي طريق المزود! لازم تبدأ وتسجّل أي مهمة قبل نهاية اليوم، وإلا هيتم حذف حسابك تلقائياً من قاعدة بيانات البرنامج آخر اليوم وهتحتاج تسجّل من جديد."
        } else {
            "⏰ تنبيه هام — مرّ 6 أيام بدون تفاعل!" to
                "يا $firstName، مرّ 6 أيام متواصلة بدون تفاعل أو إكمال أي مهمة في تحدي طريق المزود. لازم تبدأ وتسجّل مهمة النهاردة أو بكرة، وإلا هيتم حذف حسابك تلقائياً من قاعدة بيانات البرنامج بنهاية اليوم الـ 7 وهتحتاج تسجّل من جديد."
        }
    }

    fun buildWhatsAppWarningMessage(status: UserInactivityStatus, publicUrl: String): String {
        val name = status.user.fullName.trim()
        val cleanUrl = publicUrl.trimEnd('/')
        return if (status.stage == InactivityStage.WARNING_DAY_7) {
            buildString {
                appendLine("سلام ونعمة يا $name ⛪✨")
                appendLine()
                appendLine("🚨 *إنذار أخير (اليوم الـ 7 بدون تفاعل)* في *تحدي طريق المزود*:")
                appendLine("مرّ 7 أيام متواصلة بدون إكمال أي مهمة على التطبيق. لازم تبدأ وتسجّل أي مهمة النهاردة قبل نهاية اليوم، وإلا هيتم حذف حسابك تلقائياً من قاعدة بيانات البرنامج آخر اليوم وهتحتاج تسجّل من جديد.")
                appendLine()
                appendLine("مستنيينك تبدأ معانا النهاردة 🙌🏻🔥")
                append(cleanUrl)
            }
        } else {
            buildString {
                appendLine("سلام ونعمة يا $name ⛪✨")
                appendLine()
                appendLine("⏰ *تنبيه هام (اليوم الـ 6 بدون تفاعل)* في *تحدي طريق المزود*:")
                appendLine("مرّ 6 أيام متواصلة بدون إكمال أي مهمة على التطبيق. لازم تبدأ وتسجّل أول مهمة النهاردة أو بكرة، وإلا هيتم حذف حسابك تلقائياً من قاعدة بيانات البرنامج بنهاية اليوم الـ 7 وهتحتاج تسجّل من جديد.")
                appendLine()
                appendLine("يلا ابدأ معانا النهاردة وربنا يبارك جهادك 🙌🏻✨")
                append(cleanUrl)
            }
        }
    }
}
