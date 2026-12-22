package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

enum class QuizQuestionType(val key: String) {
    MCQ("mcq"),
    TF("tf");

    companion object {
        fun fromKey(key: String?): QuizQuestionType =
            if (key.equals("tf", ignoreCase = true)) TF else MCQ
    }
}

data class QuizQuestion(
    val id: String,
    val prompt: String,
    val type: QuizQuestionType,
    val options: List<String>,
    val correctIndex: Int
)

data class WeeklySyllabus(
    val weekNumber: Int, // 1..5
    val titleAr: String,
    val shortLabelAr: String,
    val dateRangeAr: String,
    val bibleTitleAr: String,
    val bibleDetailAr: String,
    val patristicTitleAr: String,
    val patristicDetailAr: String,
    val quizTitleAr: String,
    val quizDateAr: String,
    val quizPoints: Int = 200
)

data class OfficialDailyChapter(
    val dayNumber: Int,
    val weekNumber: Int,
    val bookNameAr: String,
    val chapterLabelAr: String,
    val shortLabelAr: String,
    val fullLabelAr: String,
    val isBeforeChallenge: Boolean,
    val isAfterChallenge: Boolean
)

object OfficialReadingPlan {
    private const val META_START = "\n<!--TARIQ_META:"
    private const val META_END = "-->"

    val weeks: List<WeeklySyllabus> = listOf(
        WeeklySyllabus(
            weekNumber = 1,
            titleAr = "الأسبوع الأول",
            shortLabelAr = "الأسبوع 1",
            dateRangeAr = "30 نوفمبر – 6 ديسمبر",
            bibleTitleAr = "إنجيل لوقا (1 – 7)",
            bibleDetailAr = "إصحاح يومياً من إنجيل معلمنا لوقا البشير",
            patristicTitleAr = "المقدمة + التمهيد + الفصل الأول",
            patristicDetailAr = "ص 7 – ص 20 • فقرات 1 – 7",
            quizTitleAr = "مسابقة الأسبوع الأول",
            quizDateAr = "الأحد 6 ديسمبر"
        ),
        WeeklySyllabus(
            weekNumber = 2,
            titleAr = "الأسبوع الثاني",
            shortLabelAr = "الأسبوع 2",
            dateRangeAr = "7 ديسمبر – 13 ديسمبر",
            bibleTitleAr = "إنجيل لوقا (8 – 14)",
            bibleDetailAr = "إصحاح يومياً من إنجيل معلمنا لوقا البشير",
            patristicTitleAr = "الفصل الثاني + الفصل الثالث",
            patristicDetailAr = "ص 21 – ص 32 • فقرات 8 – 16",
            quizTitleAr = "مسابقة الأسبوع الثاني",
            quizDateAr = "الأحد 13 ديسمبر"
        ),
        WeeklySyllabus(
            weekNumber = 3,
            titleAr = "الأسبوع الثالث",
            shortLabelAr = "الأسبوع 3",
            dateRangeAr = "14 ديسمبر – 20 ديسمبر",
            bibleTitleAr = "إنجيل لوقا (15 – 21)",
            bibleDetailAr = "إصحاح يومياً من إنجيل معلمنا لوقا البشير",
            patristicTitleAr = "الفصل الرابع كاملاً",
            patristicDetailAr = "ص 33 – ص 53 • فقرات 17 – 32",
            quizTitleAr = "مسابقة الأسبوع الثالث",
            quizDateAr = "الأحد 20 ديسمبر"
        ),
        WeeklySyllabus(
            weekNumber = 4,
            titleAr = "الأسبوع الرابع",
            shortLabelAr = "الأسبوع 4",
            dateRangeAr = "21 ديسمبر – 27 ديسمبر",
            bibleTitleAr = "لوقا (22 – 24) + أفسس (1 – 4)",
            bibleDetailAr = "إصحاح يومياً: ختام لوقا وبداية رسالة أفسس",
            patristicTitleAr = "الفصل الخامس كاملاً",
            patristicDetailAr = "ص 55 – ص 66 • فقرات 33 – 40",
            quizTitleAr = "مسابقة الأسبوع الرابع",
            quizDateAr = "الأحد 27 ديسمبر"
        ),
        WeeklySyllabus(
            weekNumber = 5,
            titleAr = "الأسبوع الخامس والختامي",
            shortLabelAr = "الأسبوع 5 (الختامي)",
            dateRangeAr = "28 ديسمبر – 5 يناير",
            bibleTitleAr = "أفسس (5 – 6) + فيلبي (1 – 4) + كولوسي (1 – 4)",
            bibleDetailAr = "ختام رسائل الأسر وفرح الميلاد المجيد",
            patristicTitleAr = "الفصل السادس كاملاً",
            patristicDetailAr = "ص 67 – ص 87 • فقرات 41 – 57",
            quizTitleAr = "المسابقة الختامية الكبرى",
            quizDateAr = "الثلاثاء 5 يناير"
        )
    )

    private data class DayChapterEntry(
        val bookNameAr: String,
        val chapterLabelAr: String,
        val shortBook: String
    )

    private val dailySchedule: List<DayChapterEntry> = buildList {
        // Luke 1..24 (Days 1..24)
        for (ch in 1..24) {
            add(DayChapterEntry("إنجيل لوقا", "الإصحاح $ch", "لوقا $ch"))
        }
        // Ephesians 1..6 (Days 25..30)
        for (ch in 1..6) {
            add(DayChapterEntry("رسالة أفسس", "الإصحاح $ch", "أفسس $ch"))
        }
        // Philippians 1..4 (Days 31..34)
        for (ch in 1..4) {
            add(DayChapterEntry("رسالة فيلبي", "الإصحاح $ch", "فيلبي $ch"))
        }
        // Colossians 1..2 + 3-4 (Days 35..37)
        add(DayChapterEntry("رسالة كولوسي", "الإصحاح 1", "كولوسي 1"))
        add(DayChapterEntry("رسالة كولوسي", "الإصحاح 2", "كولوسي 2"))
        add(DayChapterEntry("رسالة كولوسي", "الإصحاحان 3 و 4", "كولوسي 3 – 4"))
    }

    fun getSyllabusForWeek(weekNumber: Int): WeeklySyllabus {
        val safe = weekNumber.coerceIn(1, 5)
        return weeks[safe - 1]
    }

    fun getTodayChapter(today: FastDate = FastDate.today()): OfficialDailyChapter {
        val isBefore = today < FastCalendar.START_DATE
        val isAfter = today > FastCalendar.END_DATE
        val dayNum = when {
            isBefore -> 1
            isAfter -> dailySchedule.size
            else -> (FastDate.daysBetween(FastCalendar.START_DATE, today).toInt() + 1)
                .coerceIn(1, dailySchedule.size)
        }
        val entry = dailySchedule[dayNum - 1]
        val weekNum = ((dayNum - 1) / 7 + 1).coerceIn(1, 5)
        return OfficialDailyChapter(
            dayNumber = dayNum,
            weekNumber = weekNum,
            bookNameAr = entry.bookNameAr,
            chapterLabelAr = entry.chapterLabelAr,
            shortLabelAr = entry.shortBook,
            fullLabelAr = "${entry.bookNameAr} — ${entry.chapterLabelAr}",
            isBeforeChallenge = isBefore,
            isAfterChallenge = isAfter
        )
    }

    fun isQuizHighlightDay(today: FastDate = FastDate.today()): Boolean {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, today.year)
            set(Calendar.MONTH, today.month - 1)
            set(Calendar.DAY_OF_MONTH, today.day)
        }
        val isSunday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
        val isFinale = today.year == 2027 && today.month == 1 && today.day == 5
        return isSunday || isFinale
    }

    fun parseQuizQuestionsJson(jsonStr: String?): List<QuizQuestion> {
        if (jsonStr.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(jsonStr)
            parseQuizQuestionsArray(arr)
        }.getOrDefault(emptyList())
    }

    private fun parseQuizQuestionsArray(arr: JSONArray): List<QuizQuestion> {
        val list = mutableListOf<QuizQuestion>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val prompt = o.optString("prompt", "").trim()
            if (prompt.isEmpty()) continue
            val type = QuizQuestionType.fromKey(o.optString("type", "mcq"))
            val optionsArr = o.optJSONArray("options")
            val rawOptions = buildList {
                if (optionsArr != null) {
                    for (j in 0 until optionsArr.length()) {
                        val opt = optionsArr.optString(j, "").trim()
                        if (opt.isNotEmpty()) add(opt)
                    }
                }
            }
            val options = if (type == QuizQuestionType.TF) {
                listOf("صح", "خطأ")
            } else if (rawOptions.size >= 2) {
                rawOptions.take(4)
            } else {
                listOf("الإجابة الأولى", "الإجابة الثانية")
            }
            val correctIdx = o.optInt("correctIndex", 0).coerceIn(0, options.lastIndex)
            list.add(
                QuizQuestion(
                    id = o.optString("id", "q_${i + 1}").ifBlank { "q_${i + 1}" },
                    prompt = prompt,
                    type = type,
                    options = options,
                    correctIndex = correctIdx
                )
            )
        }
        return list
    }

    fun serializeQuizQuestionsJson(questions: List<QuizQuestion>): String {
        val arr = JSONArray()
        questions.forEach { q ->
            val obj = JSONObject().apply {
                put("id", q.id)
                put("prompt", q.prompt)
                put("type", q.type.key)
                put("options", JSONArray(q.options))
                put("correctIndex", q.correctIndex.coerceIn(0, (q.options.size - 1).coerceAtLeast(0)))
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun stripMetaFromQuestion(rawQuestion: String): String {
        val idx = rawQuestion.indexOf(META_START)
        return if (idx >= 0) rawQuestion.substring(0, idx).trim() else rawQuestion
    }

    enum class AdminReminderScope(val key: String, val labelAr: String) {
        DAILY("daily", "المهام اليومية"),
        WEEKLY("weekly", "المهام الأسبوعية"),
        BOTH("both", "اليومية والأسبوعية");

        companion object {
            fun fromKey(key: String?): AdminReminderScope = when (key?.lowercase()) {
                "weekly" -> WEEKLY
                "both" -> BOTH
                else -> DAILY
            }
        }
    }

    data class AdminReminderBroadcast(
        val id: String,
        val scope: AdminReminderScope,
        val title: String,
        val message: String,
        val targetUserIds: List<String>,
        val sentAt: Long,
        val includeMissingTasks: Boolean = false,
        val selectedTaskIds: List<String> = emptyList()
    )

    enum class DeletionReason(val key: String) {
        AUTO_INACTIVITY("auto"),
        ADMIN_MANUAL("manual");

        companion object {
            fun fromKey(raw: String?): DeletionReason = when (raw?.trim()?.lowercase()) {
                "auto", "auto_inactivity" -> AUTO_INACTIVITY
                else -> ADMIN_MANUAL
            }
        }
    }

    data class DeletedUserRecord(
        val id: String,
        val userId: String,
        val fullName: String,
        val phone: String,
        val referralCode: String,
        val createdAt: Long,
        val deletedAt: Long,
        val reason: DeletionReason,
        val reasonText: String,
        val inactiveDays: Int,
        val totalApprovedPoints: Int,
        val approvedTasksCount: Int,
        val pendingTasksCount: Int,
        val bonusPoints: Int,
        val lastActivityDate: String,
        val pinHash: String = ""
    )

    fun mergeDeletedUserRecords(
        existing: List<DeletedUserRecord>,
        additions: List<DeletedUserRecord>
    ): List<DeletedUserRecord> {
        val combined = (additions + existing)
            .filter { it.userId.isNotBlank() && it.fullName.isNotBlank() }
            .sortedByDescending { it.deletedAt }
        val result = mutableListOf<DeletedUserRecord>()
        val seenIds = HashSet<String>()
        for (item in combined) {
            if (item.id.isNotBlank() && item.id in seenIds) continue
            val isNearDup = result.any {
                it.userId == item.userId && kotlin.math.abs(it.deletedAt - item.deletedAt) < 120_000L
            }
            if (isNearDup) continue
            if (item.id.isNotBlank()) seenIds.add(item.id)
            result.add(item)
            if (result.size >= 500) break
        }
        return result
    }

    fun encodeQuestionWithMeta(
        cleanQuestion: String,
        activeWeek: Int,
        questionsJson: String,
        enabledQuizWeeks: List<Int>? = null,
        adminReminder: AdminReminderBroadcast? = null,
        deletedUsers: List<DeletedUserRecord>? = null
    ): String {
        val base = stripMetaFromQuestion(cleanQuestion).trim()
        val questions = parseQuizQuestionsJson(questionsJson)
        val payload = JSONObject().apply {
            put("w", activeWeek.coerceIn(1, 5))
            put("q", JSONArray(serializeQuizQuestionsJson(questions)))
            if (enabledQuizWeeks != null) {
                val cleanWeeks = enabledQuizWeeks
                    .map { it.coerceIn(1, 5) }
                    .distinct()
                    .sorted()
                put("ew", JSONArray(cleanWeeks))
            }
            if (adminReminder != null && adminReminder.id.isNotBlank() && adminReminder.message.isNotBlank()) {
                val arObj = JSONObject().apply {
                    put("id", adminReminder.id)
                    put("sc", adminReminder.scope.key)
                    put("t", adminReminder.title)
                    put("m", adminReminder.message)
                    put("u", JSONArray(adminReminder.targetUserIds.distinct().filter { it.isNotBlank() }))
                    put("at", adminReminder.sentAt)
                    if (adminReminder.includeMissingTasks) {
                        put("mt", true)
                    }
                    val cleanTaskIds = adminReminder.selectedTaskIds
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                    if (cleanTaskIds.isNotEmpty()) {
                        put("tids", JSONArray(cleanTaskIds))
                    }
                }
                put("ar", arObj)
            }
            if (!deletedUsers.isNullOrEmpty()) {
                val merged = mergeDeletedUserRecords(deletedUsers, emptyList())
                if (merged.isNotEmpty()) {
                    val duArr = JSONArray()
                    merged.forEach { d ->
                        duArr.put(
                            JSONObject().apply {
                                put("id", d.id)
                                put("uid", d.userId)
                                put("n", d.fullName)
                                put("p", d.phone)
                                put("rc", d.referralCode)
                                put("ca", d.createdAt)
                                put("da", d.deletedAt)
                                put("r", d.reason.key)
                                put("rt", d.reasonText)
                                put("idys", d.inactiveDays.coerceAtLeast(0))
                                put("pts", d.totalApprovedPoints)
                                put("ac", d.approvedTasksCount.coerceAtLeast(0))
                                put("pc", d.pendingTasksCount.coerceAtLeast(0))
                                put("bp", d.bonusPoints)
                                put("la", d.lastActivityDate)
                                if (d.pinHash.isNotBlank()) put("ph", d.pinHash)
                            }
                        )
                    }
                    put("du", duArr)
                }
            }
        }
        return "$base$META_START$payload$META_END"
    }

    data class ExtractedQuizMeta(
        val cleanQuestion: String,
        val activeWeek: Int?,
        val questionsJson: String?,
        val enabledQuizWeeks: List<Int>?,
        val adminReminder: AdminReminderBroadcast? = null,
        val deletedUsers: List<DeletedUserRecord> = emptyList()
    )

    private fun parseAdminReminder(obj: JSONObject?): AdminReminderBroadcast? {
        if (obj == null) return null
        val id = obj.optString("id", "").trim()
        val msg = obj.optString("m", "").trim()
        if (id.isEmpty() || msg.isEmpty()) return null
        val scope = AdminReminderScope.fromKey(obj.optString("sc", "daily"))
        val title = obj.optString("t", "").trim().ifEmpty { "تذكير لطيف من خدام التحدي ✨" }
        val uArr = obj.optJSONArray("u")
        val users = buildList {
            if (uArr != null) {
                for (i in 0 until uArr.length()) {
                    val uid = uArr.optString(i, "").trim()
                    if (uid.isNotEmpty()) add(uid)
                }
            }
        }.distinct()
        val sentAt = obj.optLong("at", System.currentTimeMillis()).takeIf { it > 0L }
            ?: System.currentTimeMillis()
        val includeMissing = obj.optBoolean("mt", false) || obj.optInt("mt", 0) == 1
        val tidsArr = obj.optJSONArray("tids")
        val selectedTaskIds = buildList {
            if (tidsArr != null) {
                for (i in 0 until tidsArr.length()) {
                    val tid = tidsArr.optString(i, "").trim()
                    if (tid.isNotEmpty()) add(tid)
                }
            }
        }.distinct()
        return AdminReminderBroadcast(
            id = id,
            scope = scope,
            title = title,
            message = msg,
            targetUserIds = users,
            sentAt = sentAt,
            includeMissingTasks = includeMissing,
            selectedTaskIds = selectedTaskIds
        )
    }

    fun getUserMissingTaskTitles(
        userId: String,
        allTasks: List<ChallengeTask>,
        allSubmissions: List<TaskSubmission>,
        date: FastDate = FastDate.today(),
        selectedTaskIds: List<String> = emptyList()
    ): Pair<List<String>, List<String>> {
        val dailyKey = FastCalendar.periodKeyForTask(TaskFrequency.DAILY, date)
        val weeklyKey = FastCalendar.periodKeyForTask(TaskFrequency.WEEKLY, date)
        val restrictSet = selectedTaskIds.takeIf { it.isNotEmpty() }?.toHashSet()
        val activeDaily = allTasks
            .filter {
                it.isActive &&
                    TaskFrequency.fromKey(it.frequency) == TaskFrequency.DAILY &&
                    FastCalendar.isTaskVisibleOnDate(it, date) &&
                    !FastCalendar.isTaskLiturgicallySuspended(it, date) &&
                    (restrictSet == null || it.id in restrictSet)
            }
            .sortedBy { it.sortOrder }
        val activeWeekly = allTasks
            .filter {
                it.isActive &&
                    TaskFrequency.fromKey(it.frequency) == TaskFrequency.WEEKLY &&
                    FastCalendar.isTaskVisibleOnDate(it, date) &&
                    (restrictSet == null || it.id in restrictSet)
            }
            .sortedBy { it.sortOrder }

        val doneDaily = HashSet<String>()
        val doneWeekly = HashSet<String>()
        allSubmissions.forEach { s ->
            if (s.userId != userId) return@forEach
            if (s.status == SubmissionStatus.REJECTED.key || ReferralEngine.isSystemOrBonusSubmission(s)) return@forEach
            if (s.periodKey == dailyKey) doneDaily.add(s.taskId)
            if (s.periodKey == weeklyKey) doneWeekly.add(s.taskId)
        }

        val missingDaily = activeDaily.filter { it.id !in doneDaily }.map { it.title }
        val missingWeekly = activeWeekly.filter { it.id !in doneWeekly }.map { it.title }
        return missingDaily to missingWeekly
    }

    fun resolvePersonalizedReminderMessage(
        baseMessage: String,
        userFullName: String,
        scope: AdminReminderScope,
        missingDailyTitles: List<String>,
        missingWeeklyTitles: List<String>,
        includeMissingTasks: Boolean = false
    ): String {
        val trimmedFull = userFullName.trim()
        val firstName = trimmedFull.split(Regex("\\s+")).firstOrNull()?.takeIf { it.isNotBlank() }
            ?: trimmedFull.ifBlank { "بطل" }

        val missingBlock = when (scope) {
            AdminReminderScope.DAILY -> missingDailyTitles.joinToString("\n") { "• $it" }
            AdminReminderScope.WEEKLY -> missingWeeklyTitles.joinToString("\n") { "• $it" }
            AdminReminderScope.BOTH -> buildList {
                if (missingDailyTitles.isNotEmpty()) {
                    add("📅 المهام اليومية:\n" + missingDailyTitles.joinToString("\n") { "• $it" })
                }
                if (missingWeeklyTitles.isNotEmpty()) {
                    add("⛪ المهام الأسبوعية:\n" + missingWeeklyTitles.joinToString("\n") { "• $it" })
                }
            }.joinToString("\n")
        }

        var resolved = baseMessage.trim()
        if (resolved.contains("{الاسم}")) {
            resolved = resolved.replace("{الاسم}", firstName)
        }
        if (resolved.contains("{المهام_الناقصة}")) {
            resolved = resolved.replace(
                "{المهام_الناقصة}",
                missingBlock.ifBlank { "• راجع مهامك المتبقية في التطبيق" }
            )
        } else if (includeMissingTasks && missingBlock.isNotBlank()) {
            resolved = "$resolved\n\n📋 المهام المتبقية لك:\n$missingBlock"
        }
        return resolved.trim()
    }

    fun extractMetaFromQuestion(rawQuestion: String): ExtractedQuizMeta {
        val startIdx = rawQuestion.indexOf(META_START)
        if (startIdx < 0) return ExtractedQuizMeta(rawQuestion, null, null, null, null)
        val clean = rawQuestion.substring(0, startIdx).trim()
        val endIdx = rawQuestion.indexOf(META_END, startIdx + META_START.length)
        if (endIdx < 0) return ExtractedQuizMeta(clean, null, null, null, null)
        val jsonPart = rawQuestion.substring(startIdx + META_START.length, endIdx)
        return runCatching {
            val obj = JSONObject(jsonPart)
            val w = if (obj.has("w")) obj.optInt("w", 1).coerceIn(1, 5) else null
            val qArr = obj.optJSONArray("q")
            val qJson = if (qArr != null) serializeQuizQuestionsJson(parseQuizQuestionsArray(qArr)) else null
            val ewArr = obj.optJSONArray("ew")
            val ewList = if (ewArr != null) {
                buildList {
                    for (i in 0 until ewArr.length()) {
                        val wk = ewArr.optInt(i, -1)
                        if (wk in 1..5) add(wk)
                    }
                }.distinct().sorted()
            } else {
                null
            }
            val ar = parseAdminReminder(obj.optJSONObject("ar"))
            val du = parseDeletedUsers(obj.optJSONArray("du"))
            ExtractedQuizMeta(clean, w, qJson, ewList, ar, du)
        }.getOrDefault(ExtractedQuizMeta(clean, null, null, null, null, emptyList()))
    }

    private fun parseDeletedUsers(arr: JSONArray?): List<DeletedUserRecord> {
        if (arr == null) return emptyList()
        val list = mutableListOf<DeletedUserRecord>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val uid = o.optString("uid", "").trim()
            val name = o.optString("n", "").trim()
            if (uid.isEmpty() || name.isEmpty()) continue
            val deletedAt = o.optLong("da", 0L).let { if (it > 0L) it else System.currentTimeMillis() }
            val id = o.optString("id", "").trim().ifEmpty { "del_${uid}_$deletedAt" }
            val reason = DeletionReason.fromKey(o.optString("r", "manual"))
            val inactiveDays = o.optInt("idys", 0).coerceAtLeast(0)
            val defaultReason = if (reason == DeletionReason.AUTO_INACTIVITY) {
                "حذف تلقائي (مرور $inactiveDays يوم بدون تفاعل)"
            } else {
                "حذف يدوي من لوحة الأدمن"
            }
            list.add(
                DeletedUserRecord(
                    id = id,
                    userId = uid,
                    fullName = name,
                    phone = o.optString("p", "").trim(),
                    referralCode = o.optString("rc", "").trim(),
                    createdAt = o.optLong("ca", 0L),
                    deletedAt = deletedAt,
                    reason = reason,
                    reasonText = o.optString("rt", "").trim().ifEmpty { defaultReason },
                    inactiveDays = inactiveDays,
                    totalApprovedPoints = o.optInt("pts", 0),
                    approvedTasksCount = o.optInt("ac", 0).coerceAtLeast(0),
                    pendingTasksCount = o.optInt("pc", 0).coerceAtLeast(0),
                    bonusPoints = o.optInt("bp", 0),
                    lastActivityDate = o.optString("la", "").trim(),
                    pinHash = o.optString("ph", "").trim()
                )
            )
        }
        return mergeDeletedUserRecords(list, emptyList())
    }

    fun getEnabledQuizWeeks(config: AppConfigEntity): List<Int> {
        val meta = extractMetaFromQuestion(config.weeklyQuizQuestion)
        return meta.enabledQuizWeeks ?: AutoContentBank.DEFAULT_ENABLED_QUIZ_WEEKS
    }

    fun getAdminReminder(config: AppConfigEntity): AdminReminderBroadcast? {
        return extractMetaFromQuestion(config.weeklyQuizQuestion).adminReminder
    }

    fun getDeletedUsers(config: AppConfigEntity): List<DeletedUserRecord> {
        return extractMetaFromQuestion(config.weeklyQuizQuestion).deletedUsers
    }

    fun withDeletedUsers(
        config: AppConfigEntity,
        deletedUsers: List<DeletedUserRecord>
    ): AppConfigEntity {
        val cleanQ = stripMetaFromQuestion(config.weeklyQuizQuestion)
        val enabledWeeks = getEnabledQuizWeeks(config)
        val existingReminder = getAdminReminder(config)
        val encoded = encodeQuestionWithMeta(
            cleanQuestion = cleanQ,
            activeWeek = config.activeWeek,
            questionsJson = config.weeklyQuizQuestionsJson,
            enabledQuizWeeks = enabledWeeks,
            adminReminder = existingReminder,
            deletedUsers = deletedUsers
        )
        return config.copy(weeklyQuizQuestion = encoded)
    }

    fun withAdminReminder(
        config: AppConfigEntity,
        reminder: AdminReminderBroadcast?
    ): AppConfigEntity {
        val cleanQ = stripMetaFromQuestion(config.weeklyQuizQuestion)
        val enabledWeeks = getEnabledQuizWeeks(config)
        val existingDeleted = getDeletedUsers(config)
        val encoded = encodeQuestionWithMeta(
            cleanQuestion = cleanQ,
            activeWeek = config.activeWeek,
            questionsJson = config.weeklyQuizQuestionsJson,
            enabledQuizWeeks = enabledWeeks,
            adminReminder = reminder,
            deletedUsers = existingDeleted
        )
        return config.copy(weeklyQuizQuestion = encoded)
    }

    fun withToggledQuizWeek(
        config: AppConfigEntity,
        weekNumber: Int,
        enabled: Boolean
    ): AppConfigEntity {
        val safeWeek = weekNumber.coerceIn(1, 5)
        val current = getEnabledQuizWeeks(config).toMutableSet()
        if (enabled) current.add(safeWeek) else current.remove(safeWeek)
        val nextWeeks = current.sorted()
        val nextActiveWeek = if (enabled) safeWeek else (nextWeeks.lastOrNull() ?: config.activeWeek)
        val cleanQ = stripMetaFromQuestion(config.weeklyQuizQuestion)
        val existingReminder = getAdminReminder(config)
        val existingDeleted = getDeletedUsers(config)
        val encoded = encodeQuestionWithMeta(
            cleanQuestion = cleanQ,
            activeWeek = nextActiveWeek,
            questionsJson = config.weeklyQuizQuestionsJson,
            enabledQuizWeeks = nextWeeks,
            adminReminder = existingReminder,
            deletedUsers = existingDeleted
        )
        return config.copy(
            activeWeek = nextActiveWeek,
            weeklyQuizQuestion = encoded
        )
    }
}
