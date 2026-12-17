package com.example.data

import java.util.Calendar
import java.util.Locale

data class ParsedReferralLink(
    val submissionId: String,
    val inviteeId: String,
    val inviteeName: String,
    val referrerId: String,
    val referrerCode: String,
    val joinDateIso: String,
    val linkedAt: Long
)

data class InvitedFriendProgress(
    val link: ParsedReferralLink,
    val invitee: YouthUser?,
    val inviteeName: String,
    val joinDateIso: String,
    val activeDaysCount: Int,
    val requiredDays: Int,
    val isEligible: Boolean,
    val bonusAwarded: Boolean,
    val bonusRejectedByAdmin: Boolean,
    val bonusSubmissionId: String?
)

data class ReferredByInfo(
    val link: ParsedReferralLink,
    val referrerName: String,
    val referrerCode: String,
    val joinDateIso: String,
    val myActiveDaysCount: Int,
    val bonusAwardedToReferrer: Boolean
)

data class UserReferralSummary(
    val myCode: String,
    val referredBy: ReferredByInfo?,
    val invitedFriends: List<InvitedFriendProgress>,
    val totalInvitedCount: Int,
    val completedInvitesCount: Int,
    val totalEarnedReferralBonus: Int
)

object ReferralEngine {
    const val REFERRAL_BONUS_POINTS: Int = 150
    const val REFERRAL_REQUIRED_ACTIVE_DAYS: Int = 7
    const val REFERRAL_LINK_PERIOD_KEY: String = "REF_LINK"
    const val REFERRAL_BONUS_PERIOD_PREFIX: String = "REF_BONUS_"
    const val REFERRAL_ANCHOR_TASK_ID: String = "task_weekly_exam_incarnation"

    private val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val REF_TAG_REGEX =
        Regex("""\[REF:referrerId=([^|\]]+)\|code=([^|\]]+)\|join=([0-9]{4}-[0-9]{2}-[0-9]{2})]""")

    fun normalizeReferralDigits(raw: String): String {
        val sb = StringBuilder()
        raw.trim().forEach { ch ->
            val mapped = when (ch) {
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                else -> ch
            }
            if (mapped in '0'..'9') sb.append(mapped)
        }
        return sb.toString().take(6)
    }

    /**
     * Deterministic 32-bit FNV-1a hash matching the Web TypeScript implementation bit-for-bit.
     */
    private fun fnv1a32(input: String): UInt {
        var h: UInt = 2166136261u
        for (ch in input) {
            h = (h xor ch.code.toUInt()) * 16777619u
        }
        return h
    }

    fun baseReferralCodeForUserId(userId: String): String {
        val slot = (fnv1a32(userId) % 90000u).toInt()
        return (10000 + slot).toString()
    }

    fun buildReferralCodeMaps(
        users: List<YouthUser>
    ): Pair<Map<String, String>, Map<String, YouthUser>> {
        val sorted = users.sortedWith(compareBy<YouthUser> { it.createdAt }.thenBy { it.id })
        val codeByUserId = LinkedHashMap<String, String>(sorted.size)
        val userByCode = LinkedHashMap<String, YouthUser>(sorted.size)

        for (user in sorted) {
            val baseSlot = (fnv1a32(user.id) % 90000u).toInt()
            var assigned = (10000 + baseSlot).toString()
            for (probe in 0 until 90000) {
                val candidate = (10000 + ((baseSlot + probe) % 90000)).toString()
                if (!userByCode.containsKey(candidate)) {
                    assigned = candidate
                    break
                }
            }
            codeByUserId[user.id] = assigned
            userByCode[assigned] = user
        }
        return codeByUserId to userByCode
    }

    fun getReferralCodeForUser(userId: String, users: List<YouthUser>): String {
        val (codeByUserId, _) = buildReferralCodeMaps(users)
        return codeByUserId[userId] ?: baseReferralCodeForUserId(userId)
    }

    fun findUserByReferralCode(rawCode: String, users: List<YouthUser>): YouthUser? {
        val clean = normalizeReferralDigits(rawCode)
        if (clean.length != 5) return null
        val (_, userByCode) = buildReferralCodeMaps(users)
        return userByCode[clean]
    }

    fun isReferralLinkSubmission(sub: TaskSubmission): Boolean =
        sub.periodKey == REFERRAL_LINK_PERIOD_KEY

    fun isReferralBonusSubmission(sub: TaskSubmission): Boolean =
        sub.periodKey.startsWith(REFERRAL_BONUS_PERIOD_PREFIX)

    fun isManualBonusSubmission(sub: TaskSubmission): Boolean =
        sub.periodKey.startsWith("BONUS_")

    fun isSystemOrBonusSubmission(sub: TaskSubmission): Boolean =
        isManualBonusSubmission(sub) ||
            isReferralLinkSubmission(sub) ||
            isReferralBonusSubmission(sub)

    fun parseReferralLink(sub: TaskSubmission): ParsedReferralLink? {
        if (!isReferralLinkSubmission(sub) || sub.status == SubmissionStatus.REJECTED.key) return null
        val match = REF_TAG_REGEX.find(sub.note) ?: return null
        return ParsedReferralLink(
            submissionId = sub.id,
            inviteeId = sub.userId,
            inviteeName = sub.userName,
            referrerId = match.groupValues[1].trim(),
            referrerCode = match.groupValues[2].trim(),
            joinDateIso = match.groupValues[3].trim().ifEmpty { sub.submissionDate },
            linkedAt = sub.submittedAt
        )
    }

    fun formatIsoDateFromMillis(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun defaultJoinDateForUser(user: YouthUser, submissions: List<TaskSubmission>): String {
        var earliest = formatIsoDateFromMillis(user.createdAt)
        for (sub in submissions) {
            if (sub.userId != user.id) continue
            if (sub.status == SubmissionStatus.REJECTED.key || isSystemOrBonusSubmission(sub)) continue
            val iso = sub.submissionDate.trim()
            if (ISO_DATE_REGEX.matches(iso) && iso < earliest) {
                earliest = iso
            }
        }
        return earliest
    }

    fun buildReferralLinkSubmission(
        invitee: YouthUser,
        referrer: YouthUser,
        referrerCode: String,
        joinDateIso: String,
        now: Long = System.currentTimeMillis()
    ): TaskSubmission {
        val safeJoinDate = if (ISO_DATE_REGEX.matches(joinDateIso.trim())) {
            joinDateIso.trim()
        } else {
            formatIsoDateFromMillis(invitee.createdAt)
        }
        return TaskSubmission(
            id = "ref-link-${invitee.id}",
            userId = invitee.id,
            userName = invitee.fullName,
            taskId = REFERRAL_ANCHOR_TASK_ID,
            taskTitle = "دعوة مشترك — كود #$referrerCode",
            points = 0,
            periodKey = REFERRAL_LINK_PERIOD_KEY,
            submissionDate = safeJoinDate,
            note = "بدعوة من: ${referrer.fullName} (كود #$referrerCode) • تاريخ الدخول: $safeJoinDate [REF:referrerId=${referrer.id}|code=$referrerCode|join=$safeJoinDate]",
            status = SubmissionStatus.APPROVED.key,
            adminNote = "ربط كود دعوة مشترك",
            submittedAt = now,
            reviewedAt = now
        )
    }

    fun countActiveDaysForInvitee(
        inviteeId: String,
        joinDateIso: String,
        allSubmissions: List<TaskSubmission>,
        today: FastDate = FastDate.today()
    ): Int {
        val isTrialNow = FastCalendar.isTrialMode(today)
        val cleanJoin = if (ISO_DATE_REGEX.matches(joinDateIso.trim())) joinDateIso.trim() else ""
        val uniqueDates = HashSet<String>()

        for (sub in allSubmissions) {
            if (sub.userId != inviteeId) continue
            if (sub.status == SubmissionStatus.REJECTED.key) continue
            if (isSystemOrBonusSubmission(sub)) continue
            if (!isTrialNow && FastCalendar.isTrialSubmission(sub)) continue

            val iso = sub.submissionDate.trim()
            if (!ISO_DATE_REGEX.matches(iso)) continue
            if (cleanJoin.isNotEmpty() && iso < cleanJoin) continue
            uniqueDates.add(iso)
        }
        return uniqueDates.size
    }

    private fun clampOfficialBonusDate(today: FastDate): String {
        val iso = today.toIsoString()
        if (FastCalendar.isTrialMode(today)) return iso
        val startIso = FastCalendar.START_DATE.toIsoString()
        val endIso = FastCalendar.END_DATE.toIsoString()
        return when {
            iso < startIso -> startIso
            iso > endIso -> endIso
            else -> iso
        }
    }

    fun buildReferralBonusSubmission(
        referrer: YouthUser,
        inviteeId: String,
        inviteeName: String,
        activeDaysCount: Int,
        joinDateIso: String,
        today: FastDate = FastDate.today(),
        now: Long = System.currentTimeMillis()
    ): TaskSubmission {
        return TaskSubmission(
            id = "ref-bonus-${referrer.id}-$inviteeId",
            userId = referrer.id,
            userName = referrer.fullName,
            taskId = REFERRAL_ANCHOR_TASK_ID,
            taskTitle = "🎁 بونص دعوة مشترك: $inviteeName",
            points = REFERRAL_BONUS_POINTS,
            periodKey = "$REFERRAL_BONUS_PERIOD_PREFIX$inviteeId",
            submissionDate = clampOfficialBonusDate(today),
            note = "تفاعل $inviteeName لمدة $activeDaysCount أيام في التحدي (تاريخ الدخول: $joinDateIso) — إضافة +$REFERRAL_BONUS_POINTS نقطة تلقائياً 🎉",
            status = SubmissionStatus.APPROVED.key,
            adminNote = "بونص دعوة تلقائي (+$REFERRAL_BONUS_POINTS نقطة) بعد إكمال $REFERRAL_REQUIRED_ACTIVE_DAYS أيام نشاط ✅",
            submittedAt = now,
            reviewedAt = now
        )
    }

    fun findPendingAutoReferralBonuses(
        users: List<YouthUser>,
        submissions: List<TaskSubmission>,
        today: FastDate = FastDate.today()
    ): List<TaskSubmission> {
        val userById = users.associateBy { it.id }
        val existingBonusKeys = HashSet<String>()
        val links = mutableListOf<ParsedReferralLink>()

        for (sub in submissions) {
            when {
                isReferralBonusSubmission(sub) -> {
                    existingBonusKeys.add("${sub.userId}::${sub.periodKey}")
                }
                isReferralLinkSubmission(sub) -> {
                    parseReferralLink(sub)?.let { links.add(it) }
                }
            }
        }

        val toAward = mutableListOf<TaskSubmission>()
        val seenKeys = HashSet<String>()

        for (link in links) {
            if (link.referrerId == link.inviteeId) continue
            val referrer = userById[link.referrerId] ?: continue
            val invitee = userById[link.inviteeId] ?: continue

            val bonusPeriodKey = "$REFERRAL_BONUS_PERIOD_PREFIX${invitee.id}"
            val compositeKey = "${referrer.id}::$bonusPeriodKey"
            if (existingBonusKeys.contains(compositeKey) || seenKeys.contains(compositeKey)) continue

            val activeDays = countActiveDaysForInvitee(
                inviteeId = invitee.id,
                joinDateIso = link.joinDateIso,
                allSubmissions = submissions,
                today = today
            )
            if (activeDays >= REFERRAL_REQUIRED_ACTIVE_DAYS) {
                seenKeys.add(compositeKey)
                toAward.add(
                    buildReferralBonusSubmission(
                        referrer = referrer,
                        inviteeId = invitee.id,
                        inviteeName = invitee.fullName,
                        activeDaysCount = activeDays,
                        joinDateIso = link.joinDateIso,
                        today = today
                    )
                )
            }
        }

        return toAward
    }

    fun getUserReferralSummary(
        userId: String,
        users: List<YouthUser>,
        submissions: List<TaskSubmission>,
        today: FastDate = FastDate.today()
    ): UserReferralSummary {
        val (codeByUserId, _) = buildReferralCodeMaps(users)
        val userById = users.associateBy { it.id }
        val myCode = codeByUserId[userId] ?: baseReferralCodeForUserId(userId)

        val bonusByComposite = HashMap<String, TaskSubmission>()
        val allLinks = mutableListOf<ParsedReferralLink>()

        for (sub in submissions) {
            when {
                isReferralBonusSubmission(sub) -> {
                    bonusByComposite["${sub.userId}::${sub.periodKey}"] = sub
                }
                isReferralLinkSubmission(sub) -> {
                    parseReferralLink(sub)?.let { allLinks.add(it) }
                }
            }
        }

        val myLink = allLinks.firstOrNull { it.inviteeId == userId }
        val referredBy = myLink?.let { link ->
            val referrer = userById[link.referrerId]
            val myActiveDays = countActiveDaysForInvitee(userId, link.joinDateIso, submissions, today)
            val bonusSub = bonusByComposite["${link.referrerId}::$REFERRAL_BONUS_PERIOD_PREFIX$userId"]
            ReferredByInfo(
                link = link,
                referrerName = referrer?.fullName ?: "كود #${link.referrerCode}",
                referrerCode = referrer?.let { codeByUserId[it.id] } ?: link.referrerCode,
                joinDateIso = link.joinDateIso,
                myActiveDaysCount = myActiveDays,
                bonusAwardedToReferrer = bonusSub?.status == SubmissionStatus.APPROVED.key
            )
        }

        val invitedFriends = allLinks
            .filter { it.referrerId == userId && it.inviteeId != userId }
            .map { link ->
                val invitee = userById[link.inviteeId]
                val inviteeName = invitee?.fullName ?: link.inviteeName
                val activeDays = countActiveDaysForInvitee(link.inviteeId, link.joinDateIso, submissions, today)
                val bonusSub = bonusByComposite["$userId::$REFERRAL_BONUS_PERIOD_PREFIX${link.inviteeId}"]
                InvitedFriendProgress(
                    link = link,
                    invitee = invitee,
                    inviteeName = inviteeName,
                    joinDateIso = link.joinDateIso,
                    activeDaysCount = activeDays,
                    requiredDays = REFERRAL_REQUIRED_ACTIVE_DAYS,
                    isEligible = activeDays >= REFERRAL_REQUIRED_ACTIVE_DAYS,
                    bonusAwarded = bonusSub?.status == SubmissionStatus.APPROVED.key,
                    bonusRejectedByAdmin = bonusSub?.status == SubmissionStatus.REJECTED.key,
                    bonusSubmissionId = bonusSub?.id
                )
            }
            .sortedWith(
                compareByDescending<InvitedFriendProgress> { it.activeDaysCount }
                    .thenByDescending { it.link.linkedAt }
            )

        val completedCount = invitedFriends.count { it.bonusAwarded }
        return UserReferralSummary(
            myCode = myCode,
            referredBy = referredBy,
            invitedFriends = invitedFriends,
            totalInvitedCount = invitedFriends.size,
            completedInvitesCount = completedCount,
            totalEarnedReferralBonus = completedCount * REFERRAL_BONUS_POINTS
        )
    }

    fun buildReferralWhatsAppMessage(
        referrerName: String,
        code: String,
        publicBaseUrl: String
    ): String {
        val cleanUrl = publicBaseUrl.trimEnd('/')
        return buildString {
            appendLine("سلام ونعمة يا أبطال *تحدي طريق المزود* ⛪✨")
            appendLine()
            appendLine("شارك معايا في التحدي الروحي لصوم الميلاد المجيد (حتى لو من مصر) 🙌🏻🔥")
            appendLine("عند التسجيل — أو من صفحة «مركزي وبياناتي» لو مسجل بالفعل — أدخل رقم الدعوة الخاص بي:")
            appendLine("🎟️ *كود الدعوة:* $code")
            appendLine()
            appendLine("🔗 رابط التحدي المباشر:")
            appendLine("$cleanUrl/?ref=$code")
            appendLine()
            append("دعوة من: *$referrerName* ✝️")
        }
    }
}
