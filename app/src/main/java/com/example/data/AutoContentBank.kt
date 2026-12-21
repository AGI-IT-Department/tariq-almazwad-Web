package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class DailyDevotion(
    val dayNumber: Int,
    val chapterLabel: String,
    val verseText: String,
    val verseRef: String,
    val fatherQuote: String,
    val fatherName: String
)

data class AutoMcqQuestion(
    val id: String,
    val q: String,
    val options: List<String>,
    val correctIndex: Int
)

data class AutoTfQuestion(
    val id: String,
    val q: String,
    val correctAnswer: Boolean
)

data class AutoMatchPair(
    val left: String,
    val right: String
)

data class AutoMatchGroup(
    val id: String,
    val title: String,
    val pairs: List<AutoMatchPair>
)

data class AutoWeeklyQuiz(
    val weekNumber: Int,
    val titleAr: String,
    val subtitleAr: String,
    val pointsPerItem: Int,
    val totalItems: Int,
    val maxPoints: Int,
    val mcq: List<AutoMcqQuestion>,
    val tf: List<AutoTfQuestion>,
    val match: List<AutoMatchGroup> = emptyList()
)

data class AutoQuizDraft(
    val mcqAnswers: Map<String, Int> = emptyMap(),
    val tfAnswers: Map<String, Boolean> = emptyMap(),
    /** Kept for backward compatibility; matching section is no longer used. */
    val matchAnswers: Map<String, Int> = emptyMap()
)

data class AutoQuizGradeResult(
    val mcqCorrect: Int,
    val mcqTotal: Int,
    val tfCorrect: Int,
    val tfTotal: Int,
    val matchCorrect: Int,
    val matchTotal: Int,
    val correctCount: Int,
    val totalItems: Int,
    val answeredCount: Int,
    val earnedPoints: Int,
    val maxPoints: Int,
    val percent: Int
)

data class AutoQuizAttemptRecord(
    val attemptsUsed: Int = 0,
    val scores: List<Int> = emptyList(),
    val bestPoints: Int = 0
)

data class QuizRetryApprovalInfo(
    val approved: Boolean = false,
    val used: Boolean = false,
    val reason: String? = null,
    val grantedAttempt: Int? = null
)

data class UserAutoQuizState(
    val submission: TaskSubmission?,
    val maxAttempts: Int,
    val requiresAdminRetryApproval: Boolean,
    val attemptsUsed: Int,
    val remainingAttempts: Int,
    val bestPoints: Int?,
    val scores: List<Int>,
    val isApproved: Boolean,
    val isPending: Boolean,
    val retryRequested: Boolean,
    val retryRequestReason: String?,
    val retryApprovedByAdmin: Boolean,
    val retryApprovalReason: String?,
    val needsAdminApprovalForRetry: Boolean,
    val canAttempt: Boolean,
    val reviewAllowedByAdmin: Boolean = false,
    val canReviewAnswers: Boolean
)

object AutoContentBank {
    val DEFAULT_ENABLED_QUIZ_WEEKS: List<Int> = listOf(1)
    const val QUIZ_DURATION_SECONDS: Int = 45 * 60
    const val MAX_QUIZ_ATTEMPTS: Int = 3
    const val MAX_QUIZ_ATTEMPTS_FROM_WEEK_2: Int = 2
    const val MAX_ADMIN_GRANTED_ATTEMPTS: Int = 20

    fun getMaxQuizAttempts(weekNumber: Int): Int =
        if (weekNumber <= 1) MAX_QUIZ_ATTEMPTS else MAX_QUIZ_ATTEMPTS_FROM_WEEK_2

    fun requiresAdminRetryApproval(weekNumber: Int): Boolean = weekNumber >= 2

    fun extractQuizWeekFromPeriodKey(periodKey: String): Int? {
        val match = Regex("""^(?:TRIAL_)?QUIZ_WEEK_([1-5])$""", RegexOption.IGNORE_CASE)
            .find(periodKey.trim())
            ?: return null
        return match.groupValues.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..5 }
    }

    fun sanitizeQuizReason(raw: String): String =
        raw.replace("«", "\"").replace("»", "\"").replace(Regex("""\s+"""), " ").trim()

    fun buildRetryRequestTag(reason: String): String =
        "🔁 طلب محاولة ثانية: «${sanitizeQuizReason(reason)}»"

    fun buildRetryApprovalAdminNote(reason: String, grantedAttempt: Int = 2): String {
        val clean = sanitizeQuizReason(reason)
        return if (grantedAttempt <= 2) {
            "🔓 موافقة الأدمن على المحاولة الثانية — السبب: «$clean»"
        } else {
            "🔓 موافقة الأدمن حتى المحاولة $grantedAttempt (إضافية) — السبب: «$clean»"
        }
    }

    fun buildRetryUsedAdminNote(reason: String, usedAttempt: Int = 2): String {
        val clean = sanitizeQuizReason(reason)
        return if (usedAttempt <= 2) {
            "تم استهلاك المحاولة الثانية — السبب: «$clean»"
        } else {
            "تم استهلاك المحاولة $usedAttempt (إضافية) — السبب: «$clean»"
        }
    }

    fun parseQuizRetryRequestFromNote(note: String?): String? {
        if (note.isNullOrBlank()) return null
        val match = Regex("""طلب محاولة (?:ثانية|إضافية)\s*:\s*«([^»]+)»""").find(note)
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun parseQuizRetryApprovalFromAdminNote(adminNote: String?): QuizRetryApprovalInfo {
        if (adminNote.isNullOrBlank()) return QuizRetryApprovalInfo()
        val usedNumMatch = Regex(
            """تم استهلاك المحاولة\s+(\d+)(?:\s*\(إضافية\))?(?:\s*—\s*السبب\s*:\s*«([^»]+)»)?"""
        ).find(adminNote)
        if (usedNumMatch != null) {
            val num = usedNumMatch.groupValues.getOrNull(1)?.toIntOrNull()?.takeIf { it >= 2 } ?: 2
            return QuizRetryApprovalInfo(
                approved = false,
                used = true,
                reason = usedNumMatch.groupValues.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() },
                grantedAttempt = num
            )
        }
        val usedMatch = Regex("""تم استهلاك المحاولة الثانية(?:\s*—\s*السبب\s*:\s*«([^»]+)»)?""").find(adminNote)
        if (usedMatch != null) {
            return QuizRetryApprovalInfo(
                approved = false,
                used = true,
                reason = usedMatch.groupValues.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() },
                grantedAttempt = 2
            )
        }
        val approvedNumMatch = Regex(
            """موافقة الأدمن\s+(?:حتى|على)\s+المحاولة\s+(\d+)(?:\s*\(إضافية\))?(?:\s*—\s*السبب\s*:\s*«([^»]+)»)?"""
        ).find(adminNote)
        if (approvedNumMatch != null) {
            val num = approvedNumMatch.groupValues.getOrNull(1)?.toIntOrNull()?.takeIf { it >= 2 } ?: 2
            return QuizRetryApprovalInfo(
                approved = true,
                used = false,
                reason = approvedNumMatch.groupValues.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() },
                grantedAttempt = num
            )
        }
        val approvedMatch = Regex("""موافقة الأدمن على المحاولة الثانية(?:\s*—\s*السبب\s*:\s*«([^»]+)»)?""").find(adminNote)
        if (approvedMatch != null) {
            return QuizRetryApprovalInfo(
                approved = true,
                used = false,
                reason = approvedMatch.groupValues.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() },
                grantedAttempt = 2
            )
        }
        return QuizRetryApprovalInfo()
    }

    const val QUIZ_REVIEW_ALLOWED_TAG: String = "👁️ السماح بمراجعة الإجابات"
    private val QUIZ_ANSWERS_TAG_REGEX = Regex("""\s*(?:•\s*)?\[\[QA:([0-9-]*)\|([01-]*)\]\]""")

    fun isQuizReviewAllowedFromAdminNote(adminNote: String?): Boolean {
        if (adminNote.isNullOrBlank()) return false
        return adminNote.contains(QUIZ_REVIEW_ALLOWED_TAG) ||
            adminNote.contains("[[QUIZ_REVIEW_ON]]") ||
            adminNote.contains("السماح بمراجعة الإجابات")
    }

    fun stripQuizReviewTagFromAdminNote(adminNote: String?): String {
        if (adminNote.isNullOrBlank()) return ""
        return adminNote
            .replace(Regex("""\s*(?:•|\|)?\s*👁️?\s*السماح بمراجعة الإجابات"""), "")
            .replace(Regex("""\s*\[\[QUIZ_REVIEW_ON\]\]"""), "")
            .replace(Regex("""^\s*•\s*"""), "")
            .replace(Regex("""\s*•\s*$"""), "")
            .trim()
    }

    fun withQuizReviewAllowedInAdminNote(adminNote: String?, allowed: Boolean): String {
        val clean = stripQuizReviewTagFromAdminNote(adminNote)
        if (!allowed) return clean
        return if (clean.isNotEmpty()) "$clean • $QUIZ_REVIEW_ALLOWED_TAG" else QUIZ_REVIEW_ALLOWED_TAG
    }

    fun encodeAutoQuizAnswersTag(quiz: AutoWeeklyQuiz, draft: AutoQuizDraft): String {
        val mcqPart = quiz.mcq.joinToString(separator = "") { q ->
            val picked = draft.mcqAnswers[q.id]
            if (picked != null && picked in 0..9) picked.toString() else "-"
        }
        val tfPart = quiz.tf.joinToString(separator = "") { q ->
            when (draft.tfAnswers[q.id]) {
                true -> "1"
                false -> "0"
                null -> "-"
            }
        }
        return "[[QA:$mcqPart|$tfPart]]"
    }

    fun extractRawAutoQuizAnswersTag(note: String?): String? {
        if (note.isNullOrBlank()) return null
        return Regex("""\[\[QA:[0-9-]*\|[01-]*\]\]""").find(note)?.value
    }

    fun stripAutoQuizAnswersTag(note: String?): String {
        if (note.isNullOrBlank()) return ""
        return note.replace(QUIZ_ANSWERS_TAG_REGEX, "").trim()
    }

    fun parseAutoQuizAnswersFromNote(quiz: AutoWeeklyQuiz, note: String?): AutoQuizDraft? {
        if (note.isNullOrBlank()) return null
        val match = Regex("""\[\[QA:([0-9-]*)\|([01-]*)\]\]""").find(note) ?: return null
        val mcqStr = match.groupValues.getOrNull(1).orEmpty()
        val tfStr = match.groupValues.getOrNull(2).orEmpty()
        val mcqMap = mutableMapOf<String, Int>()
        val tfMap = mutableMapOf<String, Boolean>()
        quiz.mcq.forEachIndexed { idx, q ->
            val ch = mcqStr.getOrNull(idx)
            if (ch != null && ch in '0'..'9') {
                val n = ch - '0'
                if (n < q.options.size) {
                    mcqMap[q.id] = n
                }
            }
        }
        quiz.tf.forEachIndexed { idx, q ->
            when (tfStr.getOrNull(idx)) {
                '1' -> tfMap[q.id] = true
                '0' -> tfMap[q.id] = false
            }
        }
        return AutoQuizDraft(mcqAnswers = mcqMap, tfAnswers = tfMap)
    }

    private const val PREFS_DRAFTS = "tariq_auto_quiz_drafts_v1"
    private const val PREFS_ATTEMPTS = "tariq_auto_quiz_attempts_v2"

    @Volatile
    private var cachedDevotions: List<DailyDevotion>? = null

    private val cachedQuizzes = mutableMapOf<Int, AutoWeeklyQuiz>()

    private fun readAsset(context: Context, fileName: String): String {
        return context.assets.open(fileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    fun getAllDevotions(context: Context): List<DailyDevotion> {
        cachedDevotions?.let { return it }
        val loaded = runCatching {
            val arr = JSONArray(readAsset(context, "daily_devotions.json"))
            List(arr.length()) { idx ->
                val o = arr.getJSONObject(idx)
                DailyDevotion(
                    dayNumber = o.optInt("dayNumber", idx + 1),
                    chapterLabel = o.optString("chapterLabel", ""),
                    verseText = o.optString("verseText", ""),
                    verseRef = o.optString("verseRef", ""),
                    fatherQuote = o.optString("fatherQuote", ""),
                    fatherName = o.optString("fatherName", "")
                )
            }
        }.getOrDefault(emptyList())
        if (loaded.isNotEmpty()) {
            cachedDevotions = loaded
        }
        return loaded
    }

    private fun utcEpochDay(date: FastDate): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(date.year, date.month - 1, date.day, 0, 0, 0)
        }
        return cal.timeInMillis / 86_400_000L
    }

    fun getTodayAutoDevotion(context: Context, today: FastDate = FastDate.today()): DailyDevotion {
        val list = getAllDevotions(context)
        if (list.isEmpty()) {
            return DailyDevotion(
                dayNumber = 1,
                chapterLabel = "إنجيل لوقا — الإصحاح 2",
                verseText = "«الْمَجْدُ للهِ فِي الأَعَالِي، وَعَلَى الأَرْضِ السَّلاَمُ، وَبِالنَّاسِ الْمَسَرَّةُ»",
                verseRef = "إنجيل لوقا 2: 14",
                fatherQuote = "أخلى الكلمة ذاته وُلد في مزود حقير ليعلمنا أن التواضع هو الطريق الملكي لمعاينة مجد الله.",
                fatherName = "القديس كيرلس عمود الدين"
            )
        }
        val isBefore = today < FastCalendar.START_DATE
        val isAfter = today > FastCalendar.END_DATE
        if (!isBefore && !isAfter) {
            val dayIdx = FastDate.daysBetween(FastCalendar.START_DATE, today)
                .toInt()
                .coerceIn(0, list.lastIndex)
            return list[dayIdx]
        }
        val epoch = utcEpochDay(today)
        val count = list.size
        val rotatedIdx = (((epoch % count) + count) % count).toInt()
        return list[rotatedIdx]
    }

    fun getAutoWeeklyQuiz(context: Context, weekNumber: Int): AutoWeeklyQuiz {
        val safeWeek = weekNumber.coerceIn(1, 5)
        synchronized(cachedQuizzes) {
            cachedQuizzes[safeWeek]?.let { return it }
        }
        val parsed = runCatching {
            val obj = JSONObject(readAsset(context, "quiz_week_$safeWeek.json"))
            val mcqArr = obj.optJSONArray("mcq") ?: JSONArray()
            val mcqList = List(mcqArr.length()) { i ->
                val item = mcqArr.getJSONObject(i)
                val optsArr = item.optJSONArray("o") ?: JSONArray()
                val opts = List(optsArr.length()) { j -> optsArr.optString(j, "") }
                AutoMcqQuestion(
                    id = item.optString("id", "w${safeWeek}_m${i + 1}"),
                    q = item.optString("q", ""),
                    options = opts,
                    correctIndex = item.optInt("a", 0).coerceIn(0, (opts.size - 1).coerceAtLeast(0))
                )
            }
            val tfArr = obj.optJSONArray("tf") ?: JSONArray()
            val tfList = List(tfArr.length()) { i ->
                val item = tfArr.getJSONObject(i)
                AutoTfQuestion(
                    id = item.optString("id", "w${safeWeek}_t${i + 1}"),
                    q = item.optString("q", ""),
                    correctAnswer = item.optBoolean("a", true)
                )
            }
            val totalItems = mcqList.size + tfList.size
            val ptsPerItem = obj.optInt("pointsPerItem", 2)
            AutoWeeklyQuiz(
                weekNumber = obj.optInt("weekNumber", safeWeek),
                titleAr = obj.optString("titleAr", "مسابقة الأسبوع $safeWeek"),
                subtitleAr = obj.optString("subtitleAr", ""),
                pointsPerItem = ptsPerItem,
                totalItems = totalItems,
                maxPoints = totalItems * ptsPerItem,
                mcq = mcqList,
                tf = tfList,
                match = emptyList()
            )
        }.getOrElse {
            AutoWeeklyQuiz(
                weekNumber = safeWeek,
                titleAr = "مسابقة الأسبوع $safeWeek",
                subtitleAr = "",
                pointsPerItem = 2,
                totalItems = 0,
                maxPoints = 0,
                mcq = emptyList(),
                tf = emptyList(),
                match = emptyList()
            )
        }
        synchronized(cachedQuizzes) {
            cachedQuizzes[safeWeek] = parsed
        }
        return parsed
    }

    fun getAllAutoWeeklyQuizzes(context: Context): List<AutoWeeklyQuiz> =
        (1..5).map { getAutoWeeklyQuiz(context, it) }

    fun autoQuizPeriodKey(weekNumber: Int, today: FastDate = FastDate.today()): String {
        val safe = weekNumber.coerceIn(1, 5)
        return if (FastCalendar.isTrialMode(today)) "TRIAL_QUIZ_WEEK_$safe" else "QUIZ_WEEK_$safe"
    }

    fun findUserAutoQuizSubmission(
        submissions: List<TaskSubmission>,
        userId: String,
        weekNumber: Int,
        today: FastDate = FastDate.today()
    ): TaskSubmission? {
        val key = autoQuizPeriodKey(weekNumber, today)
        val matching = submissions.filter {
            it.userId == userId &&
                it.periodKey == key &&
                (it.status == SubmissionStatus.APPROVED.key || it.status == SubmissionStatus.PENDING.key)
        }
        if (matching.isEmpty()) return null
        return matching.firstOrNull { it.status == SubmissionStatus.APPROVED.key }
            ?: matching.maxByOrNull { it.points }
    }

    fun parseQuizAttemptsFromNote(note: String?): AutoQuizAttemptRecord {
        if (note.isNullOrBlank()) return AutoQuizAttemptRecord()
        val attemptMatch = Regex("""المحاولة\s+(\d+)\s*/\s*(\d+)""").find(note)
        val parsedAttempts = attemptMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        val scoresMatch = Regex("""المحاولات:\s*\[([^\]]*)\]""").find(note)
        val scores = scoresMatch?.groupValues?.getOrNull(1)
            ?.split(Regex("""[,،]"""))
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?: emptyList()

        val bestFromScores = scores.maxOrNull() ?: 0
        val count = maxOf(parsedAttempts, scores.size)
        return AutoQuizAttemptRecord(
            attemptsUsed = count,
            scores = scores,
            bestPoints = bestFromScores
        )
    }

    private fun attemptKey(userId: String, weekNumber: Int, today: FastDate): String =
        "att_${userId}_${autoQuizPeriodKey(weekNumber, today)}"

    fun loadAttempts(
        context: Context,
        userId: String,
        weekNumber: Int,
        today: FastDate = FastDate.today()
    ): AutoQuizAttemptRecord {
        if (userId.isBlank()) return AutoQuizAttemptRecord()
        val raw = context.getSharedPreferences(PREFS_ATTEMPTS, Context.MODE_PRIVATE)
            .getString(attemptKey(userId, weekNumber, today), null)
            ?: return AutoQuizAttemptRecord()
        return runCatching {
            val obj = JSONObject(raw)
            val used = obj.optInt("attemptsUsed", 0).coerceIn(0, MAX_ADMIN_GRANTED_ATTEMPTS)
            val arr = obj.optJSONArray("scores") ?: JSONArray()
            val scores = List(arr.length()) { idx -> arr.optInt(idx, 0) }
            val best = maxOf(obj.optInt("bestPoints", 0), scores.maxOrNull() ?: 0)
            AutoQuizAttemptRecord(
                attemptsUsed = maxOf(used, scores.size).coerceAtMost(MAX_ADMIN_GRANTED_ATTEMPTS),
                scores = scores,
                bestPoints = best
            )
        }.getOrDefault(AutoQuizAttemptRecord())
    }

    private fun saveAttempts(
        context: Context,
        userId: String,
        weekNumber: Int,
        record: AutoQuizAttemptRecord,
        today: FastDate = FastDate.today()
    ) {
        if (userId.isBlank()) return
        runCatching {
            val obj = JSONObject().apply {
                put("attemptsUsed", record.attemptsUsed.coerceIn(0, MAX_ADMIN_GRANTED_ATTEMPTS))
                put("scores", JSONArray().apply { record.scores.forEach { put(it) } })
                put("bestPoints", record.bestPoints)
            }
            context.getSharedPreferences(PREFS_ATTEMPTS, Context.MODE_PRIVATE)
                .edit()
                .putString(attemptKey(userId, weekNumber, today), obj.toString())
                .apply()
        }
    }

    fun recordAttemptStart(
        context: Context,
        userId: String,
        weekNumber: Int,
        knownRemoteAttempts: Int = 0,
        today: FastDate = FastDate.today(),
        effectiveMaxAttempts: Int = getMaxQuizAttempts(weekNumber)
    ): AutoQuizAttemptRecord {
        val cap = effectiveMaxAttempts.coerceIn(getMaxQuizAttempts(weekNumber), MAX_ADMIN_GRANTED_ATTEMPTS)
        val current = loadAttempts(context, userId, weekNumber, today)
        val base = maxOf(current.attemptsUsed, knownRemoteAttempts)
        val nextCount = (base + 1).coerceAtMost(cap)
        val updated = current.copy(attemptsUsed = nextCount)
        saveAttempts(context, userId, weekNumber, updated, today)
        return updated
    }

    fun recordAttemptScore(
        context: Context,
        userId: String,
        weekNumber: Int,
        earnedPoints: Int,
        attemptNumber: Int,
        today: FastDate = FastDate.today(),
        effectiveMaxAttempts: Int = getMaxQuizAttempts(weekNumber)
    ): AutoQuizAttemptRecord {
        val cap = maxOf(effectiveMaxAttempts, attemptNumber)
            .coerceIn(getMaxQuizAttempts(weekNumber), MAX_ADMIN_GRANTED_ATTEMPTS)
        val current = loadAttempts(context, userId, weekNumber, today)
        val nextScores = (current.scores + earnedPoints).takeLast(cap)
        val nextBest = maxOf(current.bestPoints, earnedPoints, nextScores.maxOrNull() ?: 0)
        val nextUsed = maxOf(current.attemptsUsed, attemptNumber, nextScores.size)
            .coerceIn(1, cap)
        val updated = AutoQuizAttemptRecord(
            attemptsUsed = nextUsed,
            scores = nextScores,
            bestPoints = nextBest
        )
        saveAttempts(context, userId, weekNumber, updated, today)
        return updated
    }

    fun getUserAutoQuizState(
        context: Context,
        submissions: List<TaskSubmission>,
        userId: String,
        weekNumber: Int,
        today: FastDate = FastDate.today()
    ): UserAutoQuizState {
        val baseMaxAttempts = getMaxQuizAttempts(weekNumber)
        val needsAdminGate = requiresAdminRetryApproval(weekNumber)
        val sub = findUserAutoQuizSubmission(submissions, userId, weekNumber, today)
        val local = loadAttempts(context, userId, weekNumber, today)
        val fromNote = parseQuizAttemptsFromNote(sub?.note)

        val retryRequestReason = parseQuizRetryRequestFromNote(sub?.note)
        val retryRequested = retryRequestReason != null
        val retryApproval = parseQuizRetryApprovalFromAdminNote(sub?.adminNote)

        val isApproved = sub?.status == SubmissionStatus.APPROVED.key
        val isPending = sub?.status == SubmissionStatus.PENDING.key

        val subAttempts = if (sub != null) maxOf(1, fromNote.attemptsUsed) else 0
        val approvedMaxTarget = if (!isApproved && retryApproval.approved) {
            maxOf(retryApproval.grantedAttempt ?: 2, subAttempts + 1)
        } else {
            0
        }
        val maxAttempts = maxOf(baseMaxAttempts, subAttempts, local.attemptsUsed, approvedMaxTarget)
            .coerceAtMost(MAX_ADMIN_GRANTED_ATTEMPTS)

        var attemptsUsed = maxOf(local.attemptsUsed, subAttempts).coerceIn(0, maxAttempts)
        if (approvedMaxTarget > 0 && subAttempts < approvedMaxTarget && attemptsUsed >= approvedMaxTarget) {
            attemptsUsed = subAttempts
        }
        val remainingAttempts = if (isApproved) 0 else (maxAttempts - attemptsUsed).coerceAtLeast(0)

        val retryApprovedByAdmin =
            !isApproved && retryApproval.approved && remainingAttempts > 0
        val needsAdminApprovalForRetry =
            needsAdminGate && !isApproved && attemptsUsed >= 1 && remainingAttempts > 0 && !retryApprovedByAdmin

        val scores = when {
            fromNote.scores.size >= local.scores.size && fromNote.scores.isNotEmpty() -> fromNote.scores
            local.scores.isNotEmpty() -> local.scores
            sub != null -> listOf(sub.points)
            else -> emptyList()
        }

        val bestPoints: Int? = when {
            sub != null -> maxOf(sub.points, local.bestPoints, scores.maxOrNull() ?: 0)
            scores.isNotEmpty() -> maxOf(local.bestPoints, scores.maxOrNull() ?: 0)
            else -> null
        }

        val canAttempt = !isApproved && remainingAttempts > 0 && !needsAdminApprovalForRetry
        val reviewAllowedByAdmin = isQuizReviewAllowedFromAdminNote(sub?.adminNote)
        val canReviewAnswers = isApproved && reviewAllowedByAdmin

        return UserAutoQuizState(
            submission = sub,
            maxAttempts = maxAttempts,
            requiresAdminRetryApproval = needsAdminGate,
            attemptsUsed = attemptsUsed,
            remainingAttempts = remainingAttempts,
            bestPoints = bestPoints,
            scores = scores,
            isApproved = isApproved,
            isPending = isPending,
            retryRequested = retryRequested,
            retryRequestReason = retryRequestReason,
            retryApprovedByAdmin = retryApprovedByAdmin,
            retryApprovalReason = retryApproval.reason,
            needsAdminApprovalForRetry = needsAdminApprovalForRetry,
            canAttempt = canAttempt,
            reviewAllowedByAdmin = reviewAllowedByAdmin,
            canReviewAnswers = canReviewAnswers
        )
    }

    fun formatCountdown(totalSeconds: Int): String {
        val clamped = totalSeconds.coerceAtLeast(0)
        val mins = clamped / 60
        val secs = clamped % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun gradeAutoQuiz(quiz: AutoWeeklyQuiz, draft: AutoQuizDraft): AutoQuizGradeResult {
        var mcqCorrect = 0
        var answeredCount = 0
        for (item in quiz.mcq) {
            val picked = draft.mcqAnswers[item.id]
            if (picked != null) {
                answeredCount++
                if (picked == item.correctIndex) mcqCorrect++
            }
        }
        var tfCorrect = 0
        for (item in quiz.tf) {
            val picked = draft.tfAnswers[item.id]
            if (picked != null) {
                answeredCount++
                if (picked == item.correctAnswer) tfCorrect++
            }
        }
        val totalItems = quiz.mcq.size + quiz.tf.size
        val correctCount = mcqCorrect + tfCorrect
        val earnedPoints = correctCount * quiz.pointsPerItem
        val maxPoints = totalItems * quiz.pointsPerItem
        val percent = if (totalItems > 0) ((correctCount * 100.0) / totalItems).toInt() else 0
        return AutoQuizGradeResult(
            mcqCorrect = mcqCorrect,
            mcqTotal = quiz.mcq.size,
            tfCorrect = tfCorrect,
            tfTotal = quiz.tf.size,
            matchCorrect = 0,
            matchTotal = 0,
            correctCount = correctCount,
            totalItems = totalItems,
            answeredCount = answeredCount,
            earnedPoints = earnedPoints,
            maxPoints = maxPoints,
            percent = percent
        )
    }

    private fun draftKey(userId: String, weekNumber: Int): String = "draft_${userId}_w${weekNumber}"

    fun loadDraft(context: Context, userId: String, weekNumber: Int): AutoQuizDraft {
        val raw = context.getSharedPreferences(PREFS_DRAFTS, Context.MODE_PRIVATE)
            .getString(draftKey(userId, weekNumber), null) ?: return AutoQuizDraft()
        return runCatching {
            val root = JSONObject(raw)
            val mcqMap = mutableMapOf<String, Int>()
            root.optJSONObject("mcq")?.let { o ->
                val keys = o.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    mcqMap[k] = o.optInt(k, 0)
                }
            }
            val tfMap = mutableMapOf<String, Boolean>()
            root.optJSONObject("tf")?.let { o ->
                val keys = o.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    tfMap[k] = o.optBoolean(k, false)
                }
            }
            AutoQuizDraft(mcqMap, tfMap)
        }.getOrDefault(AutoQuizDraft())
    }

    fun saveDraft(context: Context, userId: String, weekNumber: Int, draft: AutoQuizDraft) {
        runCatching {
            val root = JSONObject().apply {
                put("mcq", JSONObject().apply {
                    draft.mcqAnswers.forEach { (k, v) -> put(k, v) }
                })
                put("tf", JSONObject().apply {
                    draft.tfAnswers.forEach { (k, v) -> put(k, v) }
                })
            }
            context.getSharedPreferences(PREFS_DRAFTS, Context.MODE_PRIVATE)
                .edit()
                .putString(draftKey(userId, weekNumber), root.toString())
                .apply()
        }
    }

    fun clearDraft(context: Context, userId: String, weekNumber: Int) {
        context.getSharedPreferences(PREFS_DRAFTS, Context.MODE_PRIVATE)
            .edit()
            .remove(draftKey(userId, weekNumber))
            .apply()
    }
}
