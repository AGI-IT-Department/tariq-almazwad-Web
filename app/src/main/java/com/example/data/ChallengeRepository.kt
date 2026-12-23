package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

data class PointsApprovalNotice(
    val title: String,
    val body: String,
    val addedPoints: Int
)

data class LeaderboardEntry(
    val rank: Int,
    val isTied: Boolean = false,
    val tiedCount: Int = 1,
    val user: YouthUser,
    val approvedTaskPoints: Int,
    val totalApprovedPoints: Int, // approvedTaskPoints + user.bonusPoints
    val pendingPoints: Int,
    val approvedTasksCount: Int,
    val pendingTasksCount: Int
)

class ChallengeRepository(
    private val database: AppDatabase,
    private val preferences: PreferencesManager,
    private val supabase: SupabaseClient
) {
    private val userDao = database.youthUserDao()
    private val taskDao = database.challengeTaskDao()
    private val submissionDao = database.taskSubmissionDao()
    private val configDao = database.appConfigDao()

    val isSupabaseLive: Boolean get() = supabase.isConfigured

    val allUsers: Flow<List<YouthUser>> = userDao.observeAllUsers()
    val allTasks: Flow<List<ChallengeTask>> = taskDao.observeAllTasks()
    val allSubmissions: Flow<List<TaskSubmission>> = submissionDao.observeAllSubmissions()
    val appConfig: Flow<AppConfigEntity> = configDao.observeConfig().map { it ?: AppConfigEntity() }
    val activeUserId: Flow<String?> = preferences.activeUserIdFlow
    val hasSeenWelcome: Flow<Boolean> = preferences.hasSeenWelcomeFlow
    val reminderSettings: Flow<ReminderSettings> = preferences.reminderSettingsFlow

    private val _pointsApprovalEvents = MutableSharedFlow<PointsApprovalNotice>(extraBufferCapacity = 6)
    val pointsApprovalEvents: SharedFlow<PointsApprovalNotice> = _pointsApprovalEvents.asSharedFlow()

    private val _adminReminderEvents = MutableSharedFlow<OfficialReadingPlan.AdminReminderBroadcast>(extraBufferCapacity = 4)
    val adminReminderEvents: SharedFlow<OfficialReadingPlan.AdminReminderBroadcast> = _adminReminderEvents.asSharedFlow()

    private val _inactivityWarningEvents = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 4)
    val inactivityWarningEvents: SharedFlow<Pair<String, String>> = _inactivityWarningEvents.asSharedFlow()

    private val _inactivityRemovalEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val inactivityRemovalEvents: SharedFlow<String> = _inactivityRemovalEvents.asSharedFlow()

    private val attemptedAutoDeleteIds = HashSet<String>()

    companion object {
        private const val DUPLICATE_TASK_ID = "task_incarnation_reading"
        private const val LEGACY_WEEKLY_QUIZ_ID = "task_weekly_quiz"
    }

    suspend fun initializeAndSync(): Result<Unit> {
        taskDao.deleteById(DUPLICATE_TASK_ID)
        taskDao.deleteById(LEGACY_WEEKLY_QUIZ_ID)
        val splitActive = FastCalendar.isFastingMetanoiasSplitActive()
        if (taskDao.countTasks() == 0) {
            val seeded = if (splitActive) {
                DefaultChallengeTasks.allWithAddons.map { t ->
                    if (t.id == "task_fasting_metanoias") {
                        t.copy(
                            title = DefaultChallengeTasks.SPLIT_FASTING_TASK_TITLE,
                            description = DefaultChallengeTasks.SPLIT_FASTING_TASK_DESCRIPTION,
                            points = 100,
                            iconKey = "clock"
                        )
                    } else t
                } + DefaultChallengeTasks.splitMetanoiasTask
            } else {
                DefaultChallengeTasks.allWithAddons
            }
            taskDao.upsertAll(seeded)
        } else {
            val localTasks = taskDao.observeAllTasks().first()
            val localIds = localTasks.map { it.id }.toSet()
            val missingLocal = buildList {
                addAll(DefaultChallengeTasks.addonWeeklyTasks.filter { it.id !in localIds })
                if (splitActive && DefaultChallengeTasks.splitMetanoiasTask.id !in localIds) {
                    add(DefaultChallengeTasks.splitMetanoiasTask)
                }
                if (splitActive) {
                    val combinedFasting = localTasks.firstOrNull {
                        it.id == "task_fasting_metanoias" &&
                            (it.title.contains("ميطان") || it.title.contains("مطان"))
                    }
                    if (combinedFasting != null) {
                        add(
                            combinedFasting.copy(
                                title = DefaultChallengeTasks.SPLIT_FASTING_TASK_TITLE,
                                description = DefaultChallengeTasks.SPLIT_FASTING_TASK_DESCRIPTION,
                                points = 100,
                                iconKey = "clock"
                            )
                        )
                    }
                }
            }
            if (missingLocal.isNotEmpty()) {
                taskDao.upsertAll(missingLocal)
            }
            if (!splitActive && DefaultChallengeTasks.splitMetanoiasTask.id in localIds) {
                taskDao.deleteById(DefaultChallengeTasks.splitMetanoiasTask.id)
            }
        }
        if (configDao.getConfig() == null) {
            configDao.upsert(AppConfigEntity())
        }
        return if (supabase.isConfigured) {
            syncFromSupabase()
        } else {
            Result.success(Unit)
        }
    }

    suspend fun syncFromSupabase(): Result<Unit> {
        if (!supabase.isConfigured) return Result.success(Unit)
        return runCatching {
            val splitActive = FastCalendar.isFastingMetanoiasSplitActive()
            val rawRemoteTasks = supabase.fetchTasks().getOrThrow()
            if (rawRemoteTasks.any { it.id == DUPLICATE_TASK_ID }) {
                supabase.deleteTask(DUPLICATE_TASK_ID)
            }
            // Safely deactivate legacy duplicate quiz in Supabase (avoid DELETE CASCADE on historical rows)
            val legacyQuiz = rawRemoteTasks.firstOrNull { it.id == LEGACY_WEEKLY_QUIZ_ID }
            if (legacyQuiz != null && legacyQuiz.isActive) {
                supabase.upsertTask(legacyQuiz.copy(isActive = false))
            }
            taskDao.deleteById(DUPLICATE_TASK_ID)
            taskDao.deleteById(LEGACY_WEEKLY_QUIZ_ID)
            val remoteTasks = rawRemoteTasks.filterNot {
                it.id == DUPLICATE_TASK_ID ||
                    it.id == LEGACY_WEEKLY_QUIZ_ID ||
                    (!splitActive && it.id == DefaultChallengeTasks.splitMetanoiasTask.id)
            }
            if (remoteTasks.isNotEmpty()) {
                taskDao.upsertAll(remoteTasks)
                val remoteIds = remoteTasks.map { it.id }.toSet()
                val pendingUpserts = buildList {
                    addAll(DefaultChallengeTasks.addonWeeklyTasks.filter { it.id !in remoteIds })
                    if (splitActive && DefaultChallengeTasks.splitMetanoiasTask.id !in remoteIds) {
                        add(DefaultChallengeTasks.splitMetanoiasTask)
                    }
                    if (splitActive) {
                        val combinedFasting = remoteTasks.firstOrNull {
                            it.id == "task_fasting_metanoias" &&
                                (it.title.contains("ميطان") || it.title.contains("مطان"))
                        }
                        if (combinedFasting != null) {
                            add(
                                combinedFasting.copy(
                                    title = DefaultChallengeTasks.SPLIT_FASTING_TASK_TITLE,
                                    description = DefaultChallengeTasks.SPLIT_FASTING_TASK_DESCRIPTION,
                                    points = 100,
                                    iconKey = "clock"
                                )
                            )
                        }
                    }
                }
                if (pendingUpserts.isNotEmpty()) {
                    pendingUpserts.forEach { item ->
                        supabase.upsertTask(item)
                    }
                    taskDao.upsertAll(pendingUpserts)
                }
            }
            val rawRemoteUsers = supabase.fetchUsers().getOrThrow()
            val rawRemoteSubs = supabase.fetchSubmissions().getOrThrow()
            val cleanupResult = reconcileExpiredInactiveUsers(rawRemoteUsers, rawRemoteSubs)
            val remoteUsers = cleanupResult.remainingUsers
            val cleanedRemoteSubs = cleanupResult.remainingSubs
            if (remoteUsers.isNotEmpty() || rawRemoteUsers.isNotEmpty()) {
                userDao.replaceAll(remoteUsers)
            }
            val mergedRemoteSubs = reconcilePendingReferralBonuses(remoteUsers, cleanedRemoteSubs)
            submissionDao.replaceAll(mergedRemoteSubs)
            val fetchedConfig = supabase.fetchAppConfig().getOrNull()
            val finalConfig = if (cleanupResult.archivedDeleted.isNotEmpty()) {
                val baseConfig = fetchedConfig ?: configDao.getConfig() ?: AppConfigEntity()
                val mergedDeleted = OfficialReadingPlan.mergeDeletedUserRecords(
                    existing = OfficialReadingPlan.getDeletedUsers(baseConfig),
                    additions = cleanupResult.archivedDeleted
                )
                val updated = OfficialReadingPlan.withDeletedUsers(baseConfig, mergedDeleted)
                supabase.upsertAppConfig(updated)
                updated
            } else {
                fetchedConfig
            }
            if (finalConfig != null) {
                configDao.upsert(finalConfig)
                checkAndEmitAdminReminder(finalConfig)
            }
            checkAndEmitPointsApproval(remoteUsers, mergedRemoteSubs)
            checkAndEmitInactivityWarning(remoteUsers, mergedRemoteSubs)
        }
    }

    private data class InactivityCleanupResult(
        val remainingUsers: List<YouthUser>,
        val remainingSubs: List<TaskSubmission>,
        val archivedDeleted: List<OfficialReadingPlan.DeletedUserRecord>
    )

    private fun buildDeletedUserRecord(
        user: YouthUser,
        allUsers: List<YouthUser>,
        allSubs: List<TaskSubmission>,
        reason: OfficialReadingPlan.DeletionReason,
        deletedAt: Long = System.currentTimeMillis(),
        inactivityStatus: UserInactivityStatus? = null
    ): OfficialReadingPlan.DeletedUserRecord {
        val status = inactivityStatus ?: InactivityEngine.evaluateUserInactivity(user, allSubs)
        val (codeByUserId, _) = ReferralEngine.buildReferralCodeMaps(allUsers)
        val referralCode = codeByUserId[user.id].orEmpty()
        val isTrialNow = FastCalendar.isTrialMode()

        var approvedTaskPoints = 0
        var approvedTasksCount = 0
        var pendingTasksCount = 0
        for (sub in allSubs) {
            if (sub.userId != user.id) continue
            if (ReferralEngine.isReferralLinkSubmission(sub)) continue
            if (sub.periodKey.startsWith("BONUS_")) continue
            if (!isTrialNow && !FastCalendar.isOfficialSubmission(sub)) continue
            when (SubmissionStatus.fromKey(sub.status)) {
                SubmissionStatus.APPROVED -> {
                    approvedTaskPoints += sub.points
                    if (!ReferralEngine.isSystemOrBonusSubmission(sub)) approvedTasksCount += 1
                }
                SubmissionStatus.PENDING -> {
                    if (!ReferralEngine.isSystemOrBonusSubmission(sub)) pendingTasksCount += 1
                }
                SubmissionStatus.REJECTED -> Unit
            }
        }
        val totalApprovedPoints = approvedTaskPoints + user.bonusPoints
        val reasonText = if (reason == OfficialReadingPlan.DeletionReason.AUTO_INACTIVITY) {
            "حذف تلقائي (مرور ${status.inactiveDays} يوم بدون تفاعل)"
        } else {
            "حذف يدوي من لوحة الأدمن"
        }

        return OfficialReadingPlan.DeletedUserRecord(
            id = "del_${user.id}_$deletedAt",
            userId = user.id,
            fullName = user.fullName,
            phone = user.phone,
            referralCode = referralCode,
            createdAt = user.createdAt,
            deletedAt = deletedAt,
            reason = reason,
            reasonText = reasonText,
            inactiveDays = status.inactiveDays,
            totalApprovedPoints = totalApprovedPoints,
            approvedTasksCount = approvedTasksCount,
            pendingTasksCount = pendingTasksCount,
            bonusPoints = user.bonusPoints,
            lastActivityDate = if (status.hasAnyRealTask) status.lastActivityIso else "",
            pinHash = user.pinHash
        )
    }

    private suspend fun reconcileExpiredInactiveUsers(
        remoteUsers: List<YouthUser>,
        remoteSubs: List<TaskSubmission>,
        today: FastDate = FastDate.today()
    ): InactivityCleanupResult {
        val expired = InactivityEngine.findExpiredInactiveUsers(remoteUsers, remoteSubs, today)
            .filter { it.user.id !in attemptedAutoDeleteIds }
        if (expired.isEmpty()) {
            return InactivityCleanupResult(remoteUsers, remoteSubs, emptyList())
        }

        val deletedIds = HashSet<String>()
        val archived = mutableListOf<OfficialReadingPlan.DeletedUserRecord>()
        for (item in expired) {
            attemptedAutoDeleteIds.add(item.user.id)
            val delRes = supabase.deleteUser(item.user.id)
            if (delRes.isSuccess) {
                deletedIds.add(item.user.id)
                archived.add(
                    buildDeletedUserRecord(
                        user = item.user,
                        allUsers = remoteUsers,
                        allSubs = remoteSubs,
                        reason = OfficialReadingPlan.DeletionReason.AUTO_INACTIVITY,
                        inactivityStatus = item
                    )
                )
            } else {
                attemptedAutoDeleteIds.remove(item.user.id)
            }
        }
        if (deletedIds.isEmpty()) {
            return InactivityCleanupResult(remoteUsers, remoteSubs, emptyList())
        }

        val remainingUsers = remoteUsers.filterNot { it.id in deletedIds }
        val remainingSubs = remoteSubs.filterNot { it.userId in deletedIds }
        val activeUid = preferences.activeUserIdFlow.first()
        if (activeUid != null && activeUid in deletedIds) {
            preferences.setActiveUserId(null)
            _inactivityRemovalEvents.tryEmit(
                "تم حذف حسابك تلقائياً لمرور أكثر من 5 أيام متواصلة بدون تفاعل أو إكمال أي مهمة — يمكنك التسجيل من جديد والبدء الآن!"
            )
        }
        return InactivityCleanupResult(remainingUsers, remainingSubs, archived)
    }

    private suspend fun checkAndEmitInactivityWarning(
        users: List<YouthUser>,
        submissions: List<TaskSubmission>,
        today: FastDate = FastDate.today()
    ) {
        val activeUid = preferences.activeUserIdFlow.first() ?: return
        val user = users.firstOrNull { it.id == activeUid } ?: return
        val status = InactivityEngine.evaluateUserInactivity(user, submissions, today)
        if (status.stage != InactivityStage.WARNING_DAY_4 && status.stage != InactivityStage.WARNING_DAY_5) {
            return
        }
        val warningKey = "${today.toIsoString()}_${status.stage.name}"
        if (preferences.getLastNotifiedInactivityKey(activeUid) == warningKey) return
        preferences.markInactivityNotified(activeUid, warningKey)
        _inactivityWarningEvents.tryEmit(
            InactivityEngine.buildWarningNotificationContent(status.stage, user.fullName)
        )
    }

    private suspend fun reconcilePendingReferralBonuses(
        users: List<YouthUser>,
        submissions: List<TaskSubmission>,
        today: FastDate = FastDate.today()
    ): List<TaskSubmission> {
        val pendingBonuses = ReferralEngine.findPendingAutoReferralBonuses(users, submissions, today)
        if (pendingBonuses.isEmpty()) return submissions
        val awarded = mutableListOf<TaskSubmission>()
        for (bonusSub in pendingBonuses) {
            if (supabase.isConfigured) {
                if (supabase.upsertSubmission(bonusSub).isSuccess) {
                    awarded.add(bonusSub)
                }
            } else {
                awarded.add(bonusSub)
            }
        }
        if (awarded.isEmpty()) return submissions
        awarded.forEach { submissionDao.upsert(it) }
        val awardedIds = awarded.mapTo(HashSet()) { it.id }
        return awarded + submissions.filterNot { it.id in awardedIds }
    }

    private suspend fun checkAndEmitAdminReminder(config: AppConfigEntity) {
        val activeUid = preferences.activeUserIdFlow.first() ?: return
        val reminder = OfficialReadingPlan.getAdminReminder(config) ?: return
        val maxAgeMs = 72L * 60L * 60L * 1000L
        if (System.currentTimeMillis() - reminder.sentAt > maxAgeMs) return
        if (activeUid !in reminder.targetUserIds) return
        if (preferences.getLastNotifiedAdminReminderId(activeUid) == reminder.id) return
        preferences.markAdminReminderNotified(activeUid, reminder.id)
        val users = userDao.observeAllUsers().first()
        val tasks = taskDao.observeAllTasks().first()
        val subs = submissionDao.observeAllSubmissions().first()
        val activeUser = users.firstOrNull { it.id == activeUid }
        val (missingDaily, missingWeekly) = OfficialReadingPlan.getUserMissingTaskTitles(
            userId = activeUid,
            allTasks = tasks,
            allSubmissions = subs,
            selectedTaskIds = reminder.selectedTaskIds
        )
        val resolvedMsg = OfficialReadingPlan.resolvePersonalizedReminderMessage(
            baseMessage = reminder.message,
            userFullName = activeUser?.fullName.orEmpty(),
            scope = reminder.scope,
            missingDailyTitles = missingDaily,
            missingWeeklyTitles = missingWeekly,
            includeMissingTasks = reminder.includeMissingTasks
        )
        _adminReminderEvents.tryEmit(reminder.copy(message = resolvedMsg))
    }

    suspend fun sendAdminReminder(
        scope: OfficialReadingPlan.AdminReminderScope,
        targetUserIds: List<String>,
        title: String,
        message: String,
        includeMissingTasks: Boolean = false,
        selectedTaskIds: List<String> = emptyList()
    ): Result<String> {
        val cleanTargets = targetUserIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val cleanTaskIds = selectedTaskIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val cleanMsg = message.trim()
        val cleanTitle = title.trim().ifEmpty { "تذكير لطيف من خدام تحدي طريق المزود ✨" }
        if (cleanTargets.isEmpty()) {
            return Result.failure(IllegalArgumentException("رائع! كل الشباب أتموا هذه المهام بالفعل 🎉"))
        }
        if (cleanMsg.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى كتابة رسالة التذكير المشجعة أولاً"))
        }
        val currentConfig = configDao.getConfig() ?: AppConfigEntity()
        val broadcast = OfficialReadingPlan.AdminReminderBroadcast(
            id = UUID.randomUUID().toString(),
            scope = scope,
            title = cleanTitle,
            message = cleanMsg,
            targetUserIds = cleanTargets,
            sentAt = System.currentTimeMillis(),
            includeMissingTasks = includeMissingTasks,
            selectedTaskIds = cleanTaskIds
        )
        val nextConfig = OfficialReadingPlan.withAdminReminder(currentConfig, broadcast)
        if (supabase.isConfigured) {
            supabase.upsertAppConfig(nextConfig).onFailure {
                return Result.failure(IllegalStateException("تعذر إرسال التذكير عبر Supabase — حاول مجدداً"))
            }
        }
        configDao.upsert(nextConfig)
        checkAndEmitAdminReminder(nextConfig)
        return Result.success("تم إرسال التذكير المشجع مباشرة إلى ${cleanTargets.size} شاب بنجاح 🔔✨")
    }

    suspend fun dismissAdminReminder(userId: String, reminderId: String) {
        preferences.dismissAdminReminder(userId, reminderId)
    }

    private suspend fun checkAndEmitPointsApproval(
        remoteUsers: List<YouthUser>,
        remoteSubs: List<TaskSubmission>
    ) {
        val activeUid = preferences.activeUserIdFlow.first() ?: return
        val user = remoteUsers.firstOrNull { it.id == activeUid } ?: return
        val userApproved = remoteSubs.filter {
            it.userId == activeUid && it.status == SubmissionStatus.APPROVED.key
        }
        val currentApprovedIds = userApproved.map { it.id }.toSet()
        val prev = preferences.getApprovalSnapshot(activeUid)

        // First sync for this user on this device: establish baseline silently
        if (prev == null) {
            preferences.saveApprovalSnapshot(
                activeUid,
                ApprovalSnapshot(currentApprovedIds, user.bonusPoints)
            )
            return
        }

        val newlyApprovedTasks = userApproved.filter {
            it.id !in prev.seenApprovedIds && it.points > 0
        }
        val taskPointsAdded = newlyApprovedTasks.sumOf { it.points }
        val bonusDelta = (user.bonusPoints - prev.lastBonusPoints).coerceAtLeast(0)
        val totalAddedPoints = taskPointsAdded + bonusDelta

        // Always update stored snapshot so approvals never notify twice
        preferences.saveApprovalSnapshot(
            activeUid,
            ApprovalSnapshot(currentApprovedIds, user.bonusPoints)
        )

        if (totalAddedPoints <= 0) return
        if (!preferences.getReminderSettingsSnapshot().pointsApprovalEnabled) return

        val today = FastDate.today()
        val isTrialNow = FastCalendar.isTrialMode(today)
        val countedApproved = if (isTrialNow) {
            userApproved
        } else {
            userApproved.filter { FastCalendar.isOfficialSubmission(it) }
        }
        val totalPointsNow = (countedApproved.sumOf { it.points } + user.bonusPoints).coerceAtLeast(0)

        val (title, body) = when {
            newlyApprovedTasks.size == 1 && bonusDelta == 0 -> {
                val task = newlyApprovedTasks.first()
                "مبروك! تم اعتماد نقاطك ✨" to
                    "تم اعتماد «${task.taskTitle}» وإضافة +${task.points} نقطة لرصيدك (الإجمالي: $totalPointsNow نقطة)"
            }
            newlyApprovedTasks.size > 1 && bonusDelta == 0 -> {
                "مبروك! تم اعتماد ${newlyApprovedTasks.size} مهام جديدة 🎉" to
                    "تمت إضافة +$taskPointsAdded نقطة جديدة إلى رصيدك (الإجمالي: $totalPointsNow نقطة)"
            }
            newlyApprovedTasks.isEmpty() && bonusDelta > 0 -> {
                "مكافأة نقاط جديدة من خدام التحدي 🎁" to
                    "تمت إضافة +$bonusDelta نقطة بونص إلى رصيدك! (الإجمالي: $totalPointsNow نقطة)"
            }
            else -> {
                "مبروك! نقاط جديدة معتمدة 🎉" to
                    "تمت إضافة +$totalAddedPoints نقطة جديدة إلى رصيدك في تحدي طريق المزود (الإجمالي: $totalPointsNow نقطة)"
            }
        }

        _pointsApprovalEvents.tryEmit(
            PointsApprovalNotice(
                title = title,
                body = body,
                addedPoints = totalAddedPoints
            )
        )
    }

    private fun normalizeDigitsToAscii(raw: String): String {
        val sb = StringBuilder(raw.length)
        raw.trim().forEach { ch ->
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun canonicalPhoneKey(raw: String): String {
        var digits = normalizeDigitsToAscii(raw).filter { it in '0'..'9' }
        if (digits.startsWith("00")) {
            digits = digits.drop(2)
        }
        val national = when {
            digits.startsWith("971") && digits.length >= 11 -> digits.drop(3).trimStart('0')
            digits.startsWith("20") && digits.length >= 11 -> digits.drop(2).trimStart('0')
            else -> digits.trimStart('0')
        }
        return if (national.length >= 7) national else ""
    }

    suspend fun loginOrRegisterYouth(
        fullName: String,
        pin: String,
        phone: String,
        referralCode: String = ""
    ): Result<String> {
        val cleanName = fullName.trim()
        val cleanPin = normalizeDigitsToAscii(pin)
        val cleanPhone = normalizeDigitsToAscii(phone)
        val cleanRefCode = ReferralEngine.normalizeReferralDigits(referralCode)
        val phoneDigitsCount = cleanPhone.count { it in '0'..'9' }
        val newPhoneKey = canonicalPhoneKey(cleanPhone)

        if (cleanName.length < 3) {
            return Result.failure(IllegalArgumentException("يرجى كتابة الاسم بالكامل (3 أحرف على الأقل)"))
        }
        if (cleanPin.length != 4 || !cleanPin.all { it in '0'..'9' }) {
            return Result.failure(IllegalArgumentException("الرقم السري (PIN) يجب أن يتكون من 4 أرقام فقط"))
        }

        if (supabase.isConfigured) {
            syncFromSupabase()
        }

        val allUsers = userDao.getAllUsersOnce()
        val allSubs = submissionDao.observeAllSubmissions().first()
        val existing = userDao.findByName(cleanName)
        return if (existing != null) {
            if (PinHasher.matches(cleanPin, existing.pinHash)) {
                val phoneTakenByOther = newPhoneKey.isNotEmpty() && allUsers.any {
                    it.id != existing.id && canonicalPhoneKey(it.phone) == newPhoneKey
                }
                if (existing.phone.isBlank() && phoneDigitsCount >= 8 && cleanPhone.length <= 20 && !phoneTakenByOther) {
                    val updatedExisting = existing.copy(phone = cleanPhone)
                    if (supabase.isConfigured) {
                        supabase.upsertUser(updatedExisting)
                    }
                    userDao.upsert(updatedExisting)
                }

                var linkedMsg = ""
                if (cleanRefCode.length == 5) {
                    val alreadyLinked = allSubs.any {
                        it.userId == existing.id && ReferralEngine.parseReferralLink(it) != null
                    }
                    val referrer = ReferralEngine.findUserByReferralCode(cleanRefCode, allUsers)
                    val isMutual = referrer != null && allSubs.any {
                        val parsed = ReferralEngine.parseReferralLink(it)
                        parsed?.inviteeId == referrer.id && parsed.referrerId == existing.id
                    }
                    if (!alreadyLinked && referrer != null && referrer.id != existing.id && !isMutual) {
                        val joinIso = ReferralEngine.defaultJoinDateForUser(existing, allSubs)
                        val linkSub = ReferralEngine.buildReferralLinkSubmission(
                            invitee = existing,
                            referrer = referrer,
                            referrerCode = cleanRefCode,
                            joinDateIso = joinIso
                        )
                        val okRemote = !supabase.isConfigured || supabase.upsertSubmission(linkSub).isSuccess
                        if (okRemote) {
                            submissionDao.upsert(linkSub)
                            val nextSubs = listOf(linkSub) + allSubs.filterNot { it.id == linkSub.id }
                            reconcilePendingReferralBonuses(allUsers, nextSubs)
                            linkedMsg = " • تم ربط دعوة ${referrer.fullName} 🎁"
                        }
                    }
                }

                preferences.setActiveUserId(existing.id)
                Result.success("مرحباً بعودتك يا ${existing.fullName}!$linkedMsg")
            } else {
                Result.failure(IllegalArgumentException("الرقم السري غير صحيح لهذا الاسم. تواصل مع الخادم لإعادة تعيينه."))
            }
        } else {
            if (cleanPhone.isEmpty()) {
                return Result.failure(IllegalArgumentException("رقم الموبايل / واتساب إلزامي لإتمام الاشتراك"))
            }
            if (phoneDigitsCount < 8 || cleanPhone.length > 20) {
                return Result.failure(IllegalArgumentException("يرجى إدخال رقم موبايل / واتساب صحيح (8 أرقام على الأقل)"))
            }
            if (newPhoneKey.isNotEmpty()) {
                val phoneOwner = allUsers.firstOrNull { canonicalPhoneKey(it.phone) == newPhoneKey }
                if (phoneOwner != null) {
                    return Result.failure(
                        IllegalArgumentException(
                            "رقم الموبايل مسجل بالفعل باسم «${phoneOwner.fullName}». يرجى تسجيل الدخول بنفس الاسم والرقم السري لعدم تكرار الحساب."
                        )
                    )
                }
            }

            var resolvedReferrer: YouthUser? = null
            if (cleanRefCode.isNotEmpty()) {
                if (cleanRefCode.length != 5) {
                    return Result.failure(IllegalArgumentException("كود الدعوة يجب أن يتكون من 5 أرقام فقط (أو اتركه فارغاً)"))
                }
                resolvedReferrer = ReferralEngine.findUserByReferralCode(cleanRefCode, allUsers)
                if (resolvedReferrer == null) {
                    return Result.failure(IllegalArgumentException("كود الدعوة غير موجود — تأكد من الرقم من الشخص الذي دعاك أو اتركه فارغاً"))
                }
            }

            val now = System.currentTimeMillis()
            val newUser = YouthUser(
                id = UUID.randomUUID().toString(),
                fullName = cleanName,
                phone = cleanPhone,
                pinHash = PinHasher.hashPin(cleanPin),
                bonusPoints = 0,
                createdAt = now
            )
            if (supabase.isConfigured) {
                supabase.upsertUser(newUser).onFailure {
                    return Result.failure(IllegalStateException("تعذر الاتصال بقاعدة البيانات: ${it.message}"))
                }
            }
            userDao.upsert(newUser)

            if (resolvedReferrer != null) {
                val linkSub = ReferralEngine.buildReferralLinkSubmission(
                    invitee = newUser,
                    referrer = resolvedReferrer,
                    referrerCode = cleanRefCode,
                    joinDateIso = FastDate.today().toIsoString(),
                    now = now
                )
                if (!supabase.isConfigured || supabase.upsertSubmission(linkSub).isSuccess) {
                    submissionDao.upsert(linkSub)
                }
            }

            preferences.setActiveUserId(newUser.id)
            preferences.saveApprovalSnapshot(
                newUser.id,
                ApprovalSnapshot(emptySet(), 0)
            )
            Result.success(
                if (resolvedReferrer != null) {
                    "تم تسجيلك بنجاح يا $cleanName! وتم ربط دعوتك بـ «${resolvedReferrer.fullName}» 🎁"
                } else {
                    "تم تسجيلك بنجاح يا $cleanName! أهلاً بك في تحدي طريق المزود"
                }
            )
        }
    }

    suspend fun linkReferralCode(
        userId: String,
        rawCode: String,
        joinDateIso: String
    ): Result<String> {
        val cleanCode = ReferralEngine.normalizeReferralDigits(rawCode)
        if (cleanCode.length != 5) {
            return Result.failure(IllegalArgumentException("يرجى إدخال كود الدعوة المكوّن من 5 أرقام."))
        }
        val cleanJoin = joinDateIso.trim()
        val todayIso = FastDate.today().toIsoString()
        if (!Regex("""^\d{4}-\d{2}-\d{2}$""").matches(cleanJoin)) {
            return Result.failure(IllegalArgumentException("يرجى إدخال تاريخ الدخول بصيغة صحيحة (YYYY-MM-DD)."))
        }
        if (cleanJoin > todayIso) {
            return Result.failure(IllegalArgumentException("تاريخ الدخول لا يمكن أن يكون بعد تاريخ اليوم."))
        }

        if (supabase.isConfigured) {
            syncFromSupabase()
        }

        val allUsers = userDao.getAllUsersOnce()
        val allSubs = submissionDao.observeAllSubmissions().first()
        val activeUser = allUsers.firstOrNull { it.id == userId }
            ?: return Result.failure(IllegalStateException("تعذر العثور على بيانات حسابك حالياً."))

        if (allSubs.any { it.userId == activeUser.id && ReferralEngine.parseReferralLink(it) != null }) {
            return Result.failure(IllegalStateException("تم ربط حسابك بكود دعوة بالفعل ولا يمكن تغييره إلا من خلال الخادم."))
        }

        val referrer = ReferralEngine.findUserByReferralCode(cleanCode, allUsers)
            ?: return Result.failure(IllegalArgumentException("كود الدعوة غير موجود — تأكد من الرقم الصحيح من الشخص الذي دعاك."))

        if (referrer.id == activeUser.id) {
            return Result.failure(IllegalArgumentException("لا يمكنك إدخال كود الدعوة الخاص بك لنفسك."))
        }

        val isMutual = allSubs.any {
            val parsed = ReferralEngine.parseReferralLink(it)
            parsed?.inviteeId == referrer.id && parsed.referrerId == activeUser.id
        }
        if (isMutual) {
            return Result.failure(IllegalArgumentException("لا يمكن الربط المتبادل — «${referrer.fullName}» مسجّل بدعوة منك بالفعل."))
        }

        val linkSub = ReferralEngine.buildReferralLinkSubmission(
            invitee = activeUser,
            referrer = referrer,
            referrerCode = cleanCode,
            joinDateIso = cleanJoin
        )
        if (supabase.isConfigured) {
            supabase.upsertSubmission(linkSub).onFailure {
                return Result.failure(IllegalStateException("تعذر حفظ ربط الدعوة على الخادم: ${it.message}"))
            }
        }
        submissionDao.upsert(linkSub)

        val nextSubs = listOf(linkSub) + allSubs.filterNot { it.id == linkSub.id }
        val reconciled = reconcilePendingReferralBonuses(allUsers, nextSubs)
        val bonusAwarded = reconciled.any {
            it.userId == referrer.id &&
                it.periodKey == "${ReferralEngine.REFERRAL_BONUS_PERIOD_PREFIX}${activeUser.id}" &&
                it.status == SubmissionStatus.APPROVED.key
        }
        val activeDays = ReferralEngine.countActiveDaysForInvitee(activeUser.id, cleanJoin, reconciled)
        return Result.success(
            if (bonusAwarded) {
                "تم الربط بدعوة «${referrer.fullName}» وإضافة +${ReferralEngine.REFERRAL_BONUS_POINTS} نقطة بونص له تلقائياً لإكمالك $activeDays أيام نشاط! 🎉"
            } else {
                "تم ربط حسابك بدعوة «${referrer.fullName}» بنجاح! أيام نشاطك حالياً $activeDays/${ReferralEngine.REFERRAL_REQUIRED_ACTIVE_DAYS} — عند إكمال 7 أيام تُضاف +${ReferralEngine.REFERRAL_BONUS_POINTS} نقطة له تلقائياً ✨"
            }
        )
    }

    suspend fun adminUnlinkReferral(linkSubmissionId: String): Result<String> {
        if (supabase.isConfigured) {
            supabase.deleteSubmission(linkSubmissionId).onFailure {
                return Result.failure(IllegalStateException("تعذر إلغاء ربط الدعوة: ${it.message}"))
            }
        }
        submissionDao.deleteById(linkSubmissionId)
        return Result.success("تم إلغاء ربط كود الدعوة بنجاح")
    }

    suspend fun logoutYouth() {
        preferences.setActiveUserId(null)
    }

    suspend fun updateOwnProfile(
        userId: String,
        fullName: String,
        phone: String,
        currentPin: String,
        newPin: String
    ): Result<String> {
        val cleanName = fullName.trim()
        val cleanPhone = normalizeDigitsToAscii(phone)
        val cleanCurrentPin = normalizeDigitsToAscii(currentPin)
        val cleanNewPin = normalizeDigitsToAscii(newPin)

        if (cleanName.length < 3 || cleanName.length > 80) {
            return Result.failure(IllegalArgumentException("الاسم بالكامل يجب أن يكون بين 3 و 80 حرفاً."))
        }
        val digitsCount = cleanPhone.count { it in '0'..'9' }
        if (digitsCount < 8 || cleanPhone.length > 20) {
            return Result.failure(IllegalArgumentException("يرجى إدخال رقم موبايل / واتساب صحيح (8 أرقام على الأقل)."))
        }

        if (supabase.isConfigured) {
            syncFromSupabase()
        }

        val existing = userDao.findById(userId)
            ?: return Result.failure(IllegalStateException("تعذر العثور على بيانات حسابك حالياً."))

        val conflict = userDao.findByName(cleanName)
        if (conflict != null && conflict.id != existing.id) {
            return Result.failure(
                IllegalArgumentException("هذا الاسم مسجل لمشارك آخر بالفعل، يرجى اختيار اسم مختلف.")
            )
        }

        val newPhoneKey = canonicalPhoneKey(cleanPhone)
        if (newPhoneKey.isNotEmpty()) {
            val phoneConflict = userDao.getAllUsersOnce().firstOrNull {
                it.id != existing.id && canonicalPhoneKey(it.phone) == newPhoneKey
            }
            if (phoneConflict != null) {
                return Result.failure(
                    IllegalArgumentException("رقم الموبايل مسجل بالفعل لمشارك آخر، يرجى استخدام رقم مختلف.")
                )
            }
        }

        val nextPinHash = if (cleanNewPin.isNotEmpty()) {
            if (cleanCurrentPin.length != 4 || !cleanCurrentPin.all { it.isDigit() }) {
                return Result.failure(IllegalArgumentException("يرجى إدخال الرقم السري الحالي (4 أرقام)."))
            }
            if (cleanNewPin.length != 4 || !cleanNewPin.all { it.isDigit() }) {
                return Result.failure(IllegalArgumentException("الرقم السري الجديد يجب أن يكون 4 أرقام فقط."))
            }
            if (!PinHasher.matches(cleanCurrentPin, existing.pinHash)) {
                return Result.failure(IllegalArgumentException("الرقم السري الحالي غير صحيح."))
            }
            PinHasher.hashPin(cleanNewPin)
        } else {
            existing.pinHash
        }

        // Strictly preserve id, bonusPoints, and createdAt; only update allowed personal fields
        val updated = existing.copy(
            fullName = cleanName,
            phone = cleanPhone,
            pinHash = nextPinHash
        )

        if (supabase.isConfigured) {
            supabase.upsertUser(updated).onFailure {
                return Result.failure(
                    IllegalStateException("تعذر حفظ التعديلات على السحابة: ${it.message}")
                )
            }
            if (existing.fullName != cleanName) {
                supabase.updateSubmissionUserName(existing.id, cleanName)
            }
        }
        userDao.upsert(updated)
        if (existing.fullName != cleanName) {
            submissionDao.updateUserName(existing.id, cleanName)
        }
        val msg = if (cleanNewPin.isNotEmpty()) {
            "تم تحديث بياناتك وتغيير الرقم السري بنجاح ✅"
        } else {
            "تم تحديث بيانات حسابك بنجاح ✅"
        }
        return Result.success(msg)
    }

    suspend fun markWelcomeSeen() {
        preferences.markWelcomeSeen()
    }

    suspend fun submitTask(
        user: YouthUser,
        task: ChallengeTask,
        note: String,
        date: FastDate = FastDate.today()
    ): Result<String> {
        if (FastCalendar.isAfterEnd(date)) {
            return Result.failure(
                IllegalStateException("انتهت فترة التحدي يوم 5 يناير 2027 — تم إغلاق تسجيل المهام")
            )
        }
        if (FastCalendar.isTaskLiturgicallySuspended(task, date)) {
            return Result.failure(
                IllegalStateException(FastCalendar.WEEKEND_FASTING_SUSPENDED_NOTICE_AR)
            )
        }

        val isTrial = FastCalendar.isTrialMode(date)
        val freq = TaskFrequency.fromKey(task.frequency)
        val periodKey = FastCalendar.periodKeyForTask(freq, date)
        val existing = submissionDao.findForPeriod(user.id, task.id, periodKey)

        if (existing != null && existing.status != SubmissionStatus.REJECTED.key) {
            val existingStatus = SubmissionStatus.fromKey(existing.status)
            return Result.failure(
                IllegalStateException(FastCalendar.lockedTaskNoticeAr(freq, existingStatus, date))
            )
        }

        val submission = TaskSubmission(
            id = if (existing?.status == SubmissionStatus.REJECTED.key) existing.id else UUID.randomUUID().toString(),
            userId = user.id,
            userName = user.fullName,
            taskId = task.id,
            taskTitle = task.title,
            points = task.points,
            periodKey = periodKey,
            submissionDate = date.toIsoString(),
            note = note.trim(),
            status = SubmissionStatus.PENDING.key,
            adminNote = "",
            submittedAt = System.currentTimeMillis(),
            reviewedAt = null
        )

        if (supabase.isConfigured) {
            if (DefaultChallengeTasks.addonWeeklyTasks.any { it.id == task.id }) {
                supabase.upsertTask(task)
            }
            supabase.upsertSubmission(submission).onFailure {
                return Result.failure(IllegalStateException("تعذر إرسال المشاركة لـ Supabase: ${it.message}"))
            }
        }
        submissionDao.upsert(submission)
        reconcilePendingReferralBonuses(
            users = userDao.getAllUsersOnce(),
            submissions = submissionDao.observeAllSubmissions().first(),
            today = date
        )
        return Result.success(
            if (isTrial) {
                "تم إرسال «${task.title}» (وضع تجريبي 🧪 — النتيجة الرسمية تبدأ 30/11/2026)"
            } else {
                "تم إرسال «${task.title}» للمراجعة ⏳ (+${task.points} نقطة بعد موافقة الخادم)"
            }
        )
    }

    suspend fun submitAutoQuizResult(
        user: YouthUser,
        weekNumber: Int,
        quizTitle: String,
        correctCount: Int,
        totalItems: Int,
        earnedPoints: Int,
        maxPoints: Int,
        attemptNumber: Int = 1,
        timedOut: Boolean = false,
        localScores: List<Int> = emptyList(),
        preferredTaskId: String = "task_weekly_exam_incarnation",
        date: FastDate = FastDate.today(),
        answersTag: String? = null
    ): Result<String> {
        if (FastCalendar.isAfterEnd(date)) {
            return Result.failure(
                IllegalStateException("انتهت فترة التحدي يوم 5 يناير 2027 — تم إغلاق المسابقات")
            )
        }
        val baseMaxAttempts = AutoContentBank.getMaxQuizAttempts(weekNumber)
        val needsAdminGate = AutoContentBank.requiresAdminRetryApproval(weekNumber)
        val periodKey = AutoContentBank.autoQuizPeriodKey(weekNumber, date)
        val allSubs = submissionDao.observeAllSubmissions().first()
        var existing = AutoContentBank.findUserAutoQuizSubmission(allSubs, user.id, weekNumber, date)
        if (supabase.isConfigured) {
            val localApproval = AutoContentBank.parseQuizRetryApprovalFromAdminNote(existing?.adminNote)
            if (existing == null || !localApproval.approved) {
                supabase.fetchUserQuizSubmission(user.id, periodKey).getOrNull()?.let { remoteSub ->
                    if (remoteSub.status != SubmissionStatus.REJECTED.key) {
                        existing = remoteSub
                    }
                }
            }
        }
        if (existing?.status == SubmissionStatus.APPROVED.key) {
            return Result.failure(
                IllegalStateException("تم اعتماد نتيجتك في هذه المسابقة بالفعل (${existing?.points ?: 0} نقطة ✅)")
            )
        }

        val retryApproval = AutoContentBank.parseQuizRetryApprovalFromAdminNote(existing?.adminNote)
        val retryReqReason = AutoContentBank.parseQuizRetryRequestFromNote(existing?.note)
        val parsedPrev = AutoContentBank.parseQuizAttemptsFromNote(existing?.note)
        val prevAttemptsUsed = if (existing != null) maxOf(1, parsedPrev.attemptsUsed) else 0
        val approvedMaxTarget = if (retryApproval.approved) {
            maxOf(retryApproval.grantedAttempt ?: 2, prevAttemptsUsed + 1)
        } else {
            0
        }
        val maxAttempts = maxOf(
            baseMaxAttempts,
            prevAttemptsUsed + (if (retryApproval.approved) 1 else 0),
            approvedMaxTarget
        ).coerceAtMost(AutoContentBank.MAX_ADMIN_GRANTED_ATTEMPTS)

        if (needsAdminGate && prevAttemptsUsed >= 1 && !retryApproval.approved) {
            return Result.failure(
                IllegalStateException("المحاولة الإضافية غير متاحة إلا بعد موافقة الأدمن وتوضيح سبب الإعادة 🔒")
            )
        }
        if (!needsAdminGate && prevAttemptsUsed >= baseMaxAttempts && !retryApproval.approved) {
            return Result.failure(
                IllegalStateException("استنفدت جميع المحاولات المتاحة — تواصل مع الأدمن إذا كنت بحاجة لمحاولة إضافية 🔒")
            )
        }

        val allTasksList = taskDao.observeAllTasks().first()
        val targetTask = allTasksList.firstOrNull { it.id == preferredTaskId }
            ?: allTasksList.firstOrNull { it.id == "task_weekly_exam_incarnation" }
            ?: allTasksList.firstOrNull { it.id == "task_weekly_quiz" }
        val resolvedTaskId = targetTask?.id ?: "task_weekly_exam_incarnation"
        val isTrial = FastCalendar.isTrialMode(date)
        val now = System.currentTimeMillis()
        val safePoints = earnedPoints.coerceIn(0, maxPoints.coerceAtLeast(0))

        val prevScores = when {
            parsedPrev.scores.isNotEmpty() -> parsedPrev.scores
            existing != null && prevAttemptsUsed >= 1 -> listOf(existing!!.points)
            else -> emptyList()
        }
        val mergedScores = (prevScores + safePoints).takeLast(maxAttempts)
        val mergedAttemptCount = maxOf(
            attemptNumber,
            prevAttemptsUsed + 1,
            mergedScores.size
        ).coerceIn(1, maxAttempts)

        val bestPoints = maxOf(
            existing?.points ?: 0,
            safePoints,
            mergedScores.maxOrNull() ?: 0
        )
        val pointsPerItem = if (totalItems > 0 && maxPoints > 0) {
            (maxPoints / totalItems).coerceAtLeast(1)
        } else {
            2
        }
        val bestCorrect = (bestPoints / pointsPerItem).coerceIn(0, totalItems)
        val timeoutLabel = if (timedOut) " • انتهى وقت التايمر وأُرسلت الإجابات تلقائياً" else ""
        val remaining = (maxAttempts - mergedAttemptCount).coerceAtLeast(0)
        val usedAdminExtraAttempt =
            (mergedAttemptCount >= 2 && needsAdminGate) ||
                (mergedAttemptCount > baseMaxAttempts) ||
                retryApproval.approved
        val retryReasonUsed = if (usedAdminExtraAttempt && mergedAttemptCount >= 2) {
            retryApproval.reason ?: retryReqReason ?: "بموافقة الأدمن"
        } else {
            null
        }
        val retryReasonNote = if (retryReasonUsed != null) {
            val attemptTitle = if (mergedAttemptCount <= 2) "المحاولة الثانية" else "المحاولة $mergedAttemptCount"
            " • سبب $attemptTitle (بموافقة الأدمن): «${AutoContentBank.sanitizeQuizReason(retryReasonUsed)}»"
        } else {
            ""
        }
        val nextAdminNote = when {
            retryApproval.approved && mergedAttemptCount < maxAttempts ->
                AutoContentBank.buildRetryApprovalAdminNote(
                    retryApproval.reason ?: retryReqReason ?: "بموافقة الأدمن",
                    maxAttempts
                )
            retryReasonUsed != null ->
                AutoContentBank.buildRetryUsedAdminNote(retryReasonUsed, mergedAttemptCount)
            else -> ""
        }

        val prevAnswersTag = AutoContentBank.extractRawAutoQuizAnswersTag(existing?.note)
        val cleanCurrentTag = answersTag?.trim()?.takeIf { it.isNotEmpty() }
        val shouldUseNewAnswers = existing == null || safePoints >= existing!!.points || prevAnswersTag == null
        val finalAnswersTag = if (shouldUseNewAnswers) {
            cleanCurrentTag ?: prevAnswersTag
        } else {
            prevAnswersTag
        }
        val answersSuffix = if (finalAnswersTag != null) " • $finalAnswersTag" else ""

        val submission = TaskSubmission(
            id = existing?.id ?: UUID.randomUUID().toString(),
            userId = user.id,
            userName = user.fullName,
            taskId = resolvedTaskId,
            taskTitle = "$quizTitle (أعلى نتيجة: $bestCorrect/$totalItems)",
            points = bestPoints,
            periodKey = periodKey,
            submissionDate = date.toIsoString(),
            note = "المحاولة $mergedAttemptCount/$maxAttempts: $correctCount/$totalItems (+$safePoints نقطة) • أعلى نتيجة: $bestPoints/$maxPoints • المحاولات: [${mergedScores.joinToString(", ")}]$retryReasonNote$timeoutLabel — بانتظار اعتماد الأدمن$answersSuffix",
            status = SubmissionStatus.PENDING.key,
            adminNote = nextAdminNote,
            submittedAt = now,
            reviewedAt = null
        )

        if (supabase.isConfigured) {
            if (targetTask != null && DefaultChallengeTasks.addonWeeklyTasks.any { it.id == targetTask.id }) {
                supabase.upsertTask(targetTask)
            }
            supabase.upsertSubmission(submission).onFailure {
                return Result.failure(IllegalStateException("تعذر إرسال نتيجة المسابقة لـ Supabase: ${it.message}"))
            }
        }
        submissionDao.upsert(submission)
        reconcilePendingReferralBonuses(
            users = userDao.getAllUsersOnce(),
            submissions = submissionDao.observeAllSubmissions().first(),
            today = date
        )

        val remText = when {
            remaining > 0 && needsAdminGate -> " • المحاولة الثانية تتطلب موافقة الأدمن"
            remaining > 0 -> " • متبقي لك $remaining محاولة لتحسين نتيجتك"
            else -> ""
        }
        return Result.success(
            if (isTrial) {
                "تم إرسال المحاولة $mergedAttemptCount (${safePoints}/$maxPoints • الأعلى: $bestPoints) بانتظار اعتماد الأدمن ⏳ (تجريبي 🧪)$remText"
            } else {
                "تم إرسال المحاولة $mergedAttemptCount (${safePoints}/$maxPoints • أعلى نتيجة محفوظة: $bestPoints) بانتظار اعتماد الأدمن ⏳$remText"
            }
        )
    }

    suspend fun requestQuizRetry(
        user: YouthUser,
        weekNumber: Int,
        quizTitle: String,
        maxPoints: Int,
        reason: String,
        preferredTaskId: String = "task_weekly_exam_incarnation",
        date: FastDate = FastDate.today()
    ): Result<String> {
        val cleanReason = AutoContentBank.sanitizeQuizReason(reason)
        if (cleanReason.length < 3) {
            return Result.failure(IllegalArgumentException("يرجى كتابة سبب واضح لطلب المحاولة الثانية (3 أحرف على الأقل)"))
        }
        val periodKey = AutoContentBank.autoQuizPeriodKey(weekNumber, date)
        val maxAttempts = AutoContentBank.getMaxQuizAttempts(weekNumber)
        val allSubs = submissionDao.observeAllSubmissions().first()
        val existing = AutoContentBank.findUserAutoQuizSubmission(allSubs, user.id, weekNumber, date)
        if (existing?.status == SubmissionStatus.APPROVED.key) {
            return Result.failure(
                IllegalStateException("تم اعتماد نتيجتك في هذه المسابقة بالفعل — تواصل مع الأدمن إذا احتجت إعادة")
            )
        }
        val allTasksList = taskDao.observeAllTasks().first()
        val targetTask = allTasksList.firstOrNull { it.id == preferredTaskId }
            ?: allTasksList.firstOrNull { it.id == "task_weekly_exam_incarnation" }
            ?: allTasksList.firstOrNull { it.id == "task_weekly_quiz" }
        val resolvedTaskId = targetTask?.id ?: "task_weekly_exam_incarnation"
        val now = System.currentTimeMillis()
        val reqTag = AutoContentBank.buildRetryRequestTag(cleanReason)
        val baseNote = existing?.note
            ?.replace(Regex("""\s*•\s*🔁\s*طلب محاولة ثانية\s*:\s*«[^»]*»"""), "")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "المحاولة 1/$maxAttempts • انقطع الامتحان قبل التسليم (0/$maxPoints)"

        val submission = existing?.copy(
            note = "$baseNote • $reqTag",
            status = SubmissionStatus.PENDING.key,
            submittedAt = now
        ) ?: TaskSubmission(
            id = UUID.randomUUID().toString(),
            userId = user.id,
            userName = user.fullName,
            taskId = resolvedTaskId,
            taskTitle = "$quizTitle (طلب محاولة ثانية)",
            points = 0,
            periodKey = periodKey,
            submissionDate = date.toIsoString(),
            note = "$baseNote • $reqTag",
            status = SubmissionStatus.PENDING.key,
            adminNote = "",
            submittedAt = now,
            reviewedAt = null
        )

        if (supabase.isConfigured) {
            if (targetTask != null && DefaultChallengeTasks.addonWeeklyTasks.any { it.id == targetTask.id }) {
                supabase.upsertTask(targetTask)
            }
            supabase.upsertSubmission(submission).onFailure {
                return Result.failure(IllegalStateException("تعذر إرسال طلب الإعادة للأدمن: ${it.message}"))
            }
        }
        submissionDao.upsert(submission)
        return Result.success("تم إرسال طلب المحاولة الثانية للأدمن بنجاح ⏳ — ستُفتح لك فور موافقته")
    }

    suspend fun approveQuizRetry(
        userId: String,
        weekNumber: Int,
        quizTitle: String,
        reason: String,
        submissionId: String? = null,
        targetAttempt: Int? = null,
        date: FastDate = FastDate.today()
    ): Result<String> {
        val cleanReason = AutoContentBank.sanitizeQuizReason(reason)
        if (cleanReason.length < 3) {
            return Result.failure(IllegalArgumentException("يرجى كتابة سبب السماح بالمحاولة الإضافية (إلزامي للتوثيق)"))
        }
        val periodKey = AutoContentBank.autoQuizPeriodKey(weekNumber, date)
        val baseMaxAttempts = AutoContentBank.getMaxQuizAttempts(weekNumber)
        val allSubs = submissionDao.observeAllSubmissions().first()
        val existing = (if (!submissionId.isNullOrBlank()) allSubs.firstOrNull { it.id == submissionId } else null)
            ?: allSubs.firstOrNull { it.userId == userId && it.periodKey == periodKey && it.status != SubmissionStatus.REJECTED.key }
            ?: allSubs.firstOrNull { it.userId == userId && it.periodKey == periodKey }
        val targetUser = userDao.findById(userId)
        val allTasksList = taskDao.observeAllTasks().first()
        val targetTask = allTasksList.firstOrNull { it.id == "task_weekly_exam_incarnation" }
            ?: allTasksList.firstOrNull { it.id == "task_weekly_quiz" }
        val resolvedTaskId = existing?.taskId ?: targetTask?.id ?: "task_weekly_exam_incarnation"
        val now = System.currentTimeMillis()

        val prevParsed = AutoContentBank.parseQuizAttemptsFromNote(existing?.note)
        val prevAttemptsUsed = if (existing != null) maxOf(1, prevParsed.attemptsUsed) else 0
        val prevApproval = AutoContentBank.parseQuizRetryApprovalFromAdminNote(existing?.adminNote)
        val currentGranted = if (prevApproval.approved) (prevApproval.grantedAttempt ?: 2) else 0
        val defaultTarget = maxOf(prevAttemptsUsed + 1, currentGranted + 1, 2)
        val resolvedTargetAttempt = (if (targetAttempt != null) {
            maxOf(targetAttempt, prevAttemptsUsed + 1, 2)
        } else {
            defaultTarget
        }).coerceAtMost(AutoContentBank.MAX_ADMIN_GRANTED_ATTEMPTS)

        val approvalNote = AutoContentBank.buildRetryApprovalAdminNote(cleanReason, resolvedTargetAttempt)
        val effectiveMaxForNote = maxOf(baseMaxAttempts, resolvedTargetAttempt)

        val submission = existing?.copy(
            status = SubmissionStatus.PENDING.key,
            adminNote = approvalNote,
            reviewedAt = now
        ) ?: TaskSubmission(
            id = UUID.randomUUID().toString(),
            userId = userId,
            userName = targetUser?.fullName ?: "مشارك",
            taskId = resolvedTaskId,
            taskTitle = if (resolvedTargetAttempt <= 2) {
                "$quizTitle (بانتظار المحاولة الثانية)"
            } else {
                "$quizTitle (بانتظار المحاولة $resolvedTargetAttempt)"
            },
            points = 0,
            periodKey = periodKey,
            submissionDate = date.toIsoString(),
            note = "المحاولة 1/$effectiveMaxForNote • فتح محاولة إضافية بموافقة الأدمن",
            status = SubmissionStatus.PENDING.key,
            adminNote = approvalNote,
            submittedAt = now,
            reviewedAt = now
        )

        if (supabase.isConfigured) {
            if (targetTask != null && DefaultChallengeTasks.addonWeeklyTasks.any { it.id == targetTask.id }) {
                supabase.upsertTask(targetTask)
            }
            supabase.upsertSubmission(submission).onFailure {
                return Result.failure(IllegalStateException("تعذر حفظ موافقة المحاولة الإضافية: ${it.message}"))
            }
        }
        submissionDao.upsert(submission)
        val successMsg = if (resolvedTargetAttempt <= 2) {
            "تم فتح المحاولة الثانية لـ ${submission.userName} ($quizTitle) 🔓"
        } else {
            "تم رفع حد المحاولات حتى $resolvedTargetAttempt محاولات لـ ${submission.userName} ($quizTitle) 🔓"
        }
        return Result.success(successMsg)
    }

    suspend fun setQuizReviewVisibility(
        submissionId: String,
        allowed: Boolean
    ): Result<String> {
        val existing = submissionDao.findById(submissionId)
            ?: return Result.failure(IllegalStateException("المشاركة غير موجودة"))
        if (existing.status != SubmissionStatus.APPROVED.key) {
            return Result.failure(
                IllegalStateException("يجب اعتماد المسابقة أولاً قبل إظهار مراجعة الإجابات للمشترك")
            )
        }
        val nextAdminNote = AutoContentBank.withQuizReviewAllowedInAdminNote(
            existing.adminNote,
            allowed
        )
        val updated = existing.copy(adminNote = nextAdminNote)
        if (supabase.isConfigured) {
            supabase.upsertSubmission(updated).onFailure {
                return Result.failure(
                    IllegalStateException("تعذر تحديث صلاحية مراجعة الإجابات في Supabase")
                )
            }
        }
        submissionDao.upsert(updated)
        val msg = if (allowed) {
            "تم إظهار مراجعة إجابات «${existing.taskTitle}» للمشارك ${existing.userName} 👁️"
        } else {
            "تم إخفاء مراجعة إجابات «${existing.taskTitle}» عن المشارك ${existing.userName} 🙈"
        }
        return Result.success(msg)
    }

    suspend fun reviewSubmission(
        submissionId: String,
        approve: Boolean,
        adminNote: String,
        overridePoints: Int? = null,
        selectedAttemptNumber: Int? = null
    ): Result<String> {
        val existing = submissionDao.findById(submissionId)
            ?: return Result.failure(IllegalStateException("المشاركة غير موجودة"))
        val nextPoints = if (approve && overridePoints != null) {
            overridePoints.coerceAtLeast(0)
        } else {
            existing.points
        }
        val updatedTitle = if (
            approve && overridePoints != null &&
            AutoContentBank.extractQuizWeekFromPeriodKey(existing.periodKey) != null
        ) {
            existing.taskTitle.replace(Regex("""\((?:أعلى نتيجة:\s*)?\d+/(\d+)\)""")) { mr ->
                "(${(nextPoints + 1) / 2}/${mr.groupValues[1]})"
            }
        } else {
            existing.taskTitle
        }
        val attemptNote = if (approve && selectedAttemptNumber != null && selectedAttemptNumber >= 1) {
            "تم اعتماد المحاولة $selectedAttemptNumber ($nextPoints نقطة) بواسطة الأدمن ✅"
        } else {
            ""
        }
        val wasReviewAllowed = AutoContentBank.isQuizReviewAllowedFromAdminNote(existing.adminNote)
        val baseAdminNote = adminNote.trim().ifEmpty {
            attemptNote.ifEmpty {
                if (approve) "أحسنت! ربنا يبارك تعبك" else "يرجى مراجعة المهمة وإعادة الإرسال"
            }
        }
        val updated = existing.copy(
            taskTitle = updatedTitle,
            points = nextPoints,
            status = if (approve) SubmissionStatus.APPROVED.key else SubmissionStatus.REJECTED.key,
            adminNote = AutoContentBank.withQuizReviewAllowedInAdminNote(
                baseAdminNote,
                approve && wasReviewAllowed
            ),
            reviewedAt = System.currentTimeMillis()
        )
        if (supabase.isConfigured) {
            supabase.upsertSubmission(updated).onFailure {
                return Result.failure(IllegalStateException("تعذر تحديث حالة المشاركة في Supabase"))
            }
        }
        submissionDao.upsert(updated)
        return Result.success(
            if (approve) {
                if (selectedAttemptNumber != null) {
                    "تم اعتماد المحاولة $selectedAttemptNumber وإضافة ${updated.points} نقطة ✅"
                } else {
                    "تم الاعتماد وإضافة ${updated.points} نقطة!"
                }
            } else {
                "تم رفض المشاركة"
            }
        )
    }

    suspend fun updateSubmissionStatus(
        submissionId: String,
        newStatus: SubmissionStatus,
        adminNote: String = "",
        overridePoints: Int? = null,
        selectedAttemptNumber: Int? = null
    ): Result<String> {
        val existing = submissionDao.findById(submissionId)
            ?: return Result.failure(IllegalStateException("المشاركة غير موجودة"))
        val nextPoints = if (newStatus == SubmissionStatus.APPROVED && overridePoints != null) {
            overridePoints.coerceAtLeast(0)
        } else {
            existing.points
        }
        if (existing.status == newStatus.key && nextPoints == existing.points) {
            return Result.success("لا يوجد تغيير في حالة المهمة")
        }
        val updatedTitle = if (
            newStatus == SubmissionStatus.APPROVED && overridePoints != null &&
            AutoContentBank.extractQuizWeekFromPeriodKey(existing.periodKey) != null
        ) {
            existing.taskTitle.replace(Regex("""\((?:أعلى نتيجة:\s*)?\d+/(\d+)\)""")) { mr ->
                "(${(nextPoints + 1) / 2}/${mr.groupValues[1]})"
            }
        } else {
            existing.taskTitle
        }
        val attemptNote = if (
            newStatus == SubmissionStatus.APPROVED &&
            selectedAttemptNumber != null &&
            selectedAttemptNumber >= 1
        ) {
            "تم اعتماد المحاولة $selectedAttemptNumber ($nextPoints نقطة) بواسطة الأدمن ✅"
        } else {
            ""
        }
        val wasReviewAllowed = AutoContentBank.isQuizReviewAllowedFromAdminNote(existing.adminNote)
        val baseAdminNote = adminNote.trim().ifEmpty {
            attemptNote.ifEmpty {
                when (newStatus) {
                    SubmissionStatus.APPROVED -> "أحسنت! ربنا يبارك تعبك"
                    SubmissionStatus.PENDING -> "تمت إعادة المهمة لحالة قيد المراجعة بواسطة الخادم"
                    SubmissionStatus.REJECTED -> "يرجى مراجعة المهمة وإعادة الإرسال"
                }
            }
        }
        val updated = existing.copy(
            taskTitle = updatedTitle,
            points = nextPoints,
            status = newStatus.key,
            adminNote = AutoContentBank.withQuizReviewAllowedInAdminNote(
                baseAdminNote,
                newStatus == SubmissionStatus.APPROVED && wasReviewAllowed
            ),
            reviewedAt = if (newStatus == SubmissionStatus.PENDING) null else System.currentTimeMillis()
        )
        if (supabase.isConfigured) {
            supabase.upsertSubmission(updated).onFailure {
                return Result.failure(IllegalStateException("تعذر تحديث حالة المشاركة في Supabase"))
            }
        }
        submissionDao.upsert(updated)
        val message = when (newStatus) {
            SubmissionStatus.APPROVED -> if (selectedAttemptNumber != null) {
                "تم اعتماد المحاولة $selectedAttemptNumber لـ «${updated.taskTitle}» (+${updated.points} نقطة) ✅"
            } else {
                "تم اعتماد «${updated.taskTitle}» (+${updated.points} نقطة) ✅"
            }
            SubmissionStatus.PENDING -> if (existing.status == SubmissionStatus.APPROVED.key) {
                "تم إرجاع «${updated.taskTitle}» إلى معلق ⏳ (خُصم ${updated.points} نقطة من المعتمد)"
            } else {
                "تم إرجاع «${updated.taskTitle}» إلى معلق ⏳"
            }
            SubmissionStatus.REJECTED -> "تم تغيير حالة «${updated.taskTitle}» إلى مرفوض ❌"
        }
        return Result.success(message)
    }

    suspend fun approveAllPending(): Result<String> {
        val now = System.currentTimeMillis()
        if (supabase.isConfigured) {
            supabase.approveAllPendingRemote(now).onFailure {
                return Result.failure(IllegalStateException("تعذر تنفيذ الموافقة الجماعية على Supabase"))
            }
        }
        submissionDao.approveAllPendingLocal(now)
        return Result.success("تمت الموافقة على جميع الطلبات المعلقة وإضافة النقاط!")
    }

    suspend fun approveSelectedPending(submissionIds: List<String>): Result<String> {
        val uniqueIds = submissionIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (uniqueIds.isEmpty()) {
            return Result.failure(IllegalArgumentException("لم يتم تحديد أي طلبات معلقة للاعتماد"))
        }
        val targets = uniqueIds.mapNotNull { id ->
            submissionDao.findById(id)?.takeIf { it.status == SubmissionStatus.PENDING.key }
        }
        if (targets.isEmpty()) {
            return Result.failure(IllegalStateException("الطلبات المحددة تمت مراجعتها بالفعل"))
        }
        val now = System.currentTimeMillis()
        if (supabase.isConfigured) {
            supabase.approveSelectedPendingRemote(targets.map { it.id }, now).onFailure {
                return Result.failure(IllegalStateException("تعذر اعتماد المهام المحددة على Supabase"))
            }
        }
        val updatedList = targets.map { sub ->
            sub.copy(
                status = SubmissionStatus.APPROVED.key,
                adminNote = "تمت الموافقة من الخادم",
                reviewedAt = now
            )
        }
        submissionDao.upsertAll(updatedList)
        val totalPoints = updatedList.sumOf { it.points }
        return Result.success("تم اعتماد ${updatedList.size} مهام بنجاح وإضافة +$totalPoints نقطة!")
    }

    suspend fun adjustUserBonusPoints(userId: String, delta: Int, reason: String): Result<String> {
        val user = userDao.findById(userId)
            ?: return Result.failure(IllegalStateException("المستخدم غير موجود"))
        val updatedUser = user.copy(bonusPoints = (user.bonusPoints + delta).coerceAtLeast(-5000))

        if (supabase.isConfigured) {
            supabase.upsertUser(updatedUser).onFailure {
                return Result.failure(IllegalStateException("تعذر تعديل النقاط على Supabase"))
            }
        }
        userDao.upsert(updatedUser)

        // Also record a transparent approved log entry for the user's activity history
        val noteText = reason.trim().ifEmpty {
            if (delta >= 0) "نقاط مكافأة إضافية من الخادم" else "خصم نقاط من الخادم"
        }
        val adjustmentRecord = TaskSubmission(
            id = UUID.randomUUID().toString(),
            userId = user.id,
            userName = user.fullName,
            taskId = "task_weekly_exam_incarnation",
            taskTitle = if (delta >= 0) "مكافأة من الخادم (+$delta)" else "تعديل نقاط من الخادم ($delta)",
            points = 0, // Bonus already counted in user.bonusPoints so we don't double-count
            periodKey = "BONUS_${System.currentTimeMillis()}",
            submissionDate = FastDate.today().toIsoString(),
            note = noteText,
            status = SubmissionStatus.APPROVED.key,
            adminNote = "تعديل يدوي بواسطة الخادم ($delta نقطة)",
            submittedAt = System.currentTimeMillis(),
            reviewedAt = System.currentTimeMillis()
        )
        if (supabase.isConfigured) {
            supabase.upsertSubmission(adjustmentRecord)
        }
        submissionDao.upsert(adjustmentRecord)

        return Result.success("تم تحديث نقاط ${user.fullName} بمقدار ${if (delta >= 0) "+$delta" else "$delta"} نقطة")
    }

    suspend fun resetUserPin(userId: String, newPin: String): Result<String> {
        val cleanPin = newPin.trim()
        if (cleanPin.length != 4 || !cleanPin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("الرقم السري الجديد يجب أن يكون 4 أرقام"))
        }
        val user = userDao.findById(userId)
            ?: return Result.failure(IllegalStateException("المستخدم غير موجود"))
        val updated = user.copy(pinHash = PinHasher.hashPin(cleanPin))
        if (supabase.isConfigured) {
            supabase.upsertUser(updated).onFailure {
                return Result.failure(IllegalStateException("تعذر تحديث الرقم السري على Supabase"))
            }
        }
        userDao.upsert(updated)
        return Result.success("تم إعادة تعيين الرقم السري لـ ${user.fullName} بنجاح")
    }

    suspend fun updateBonusRecord(
        submissionId: String,
        userId: String,
        oldDelta: Int,
        newDelta: Int,
        newReason: String
    ): Result<String> {
        if (newDelta == 0) {
            return Result.failure(
                IllegalArgumentException("يرجى إدخال عدد نقاط أكبر أو أقل من صفر (أو استخدم حذف لإلغاء البونص)")
            )
        }
        val user = userDao.findById(userId)
            ?: return Result.failure(IllegalStateException("المستخدم غير موجود"))
        val existingSub = submissionDao.findById(submissionId)
            ?: return Result.failure(IllegalStateException("تعذر العثور على سجل البونص"))
        val diff = newDelta - oldDelta
        val updatedUser = user.copy(bonusPoints = (user.bonusPoints + diff).coerceAtLeast(-5000))
        val cleanReason = newReason.trim().ifBlank {
            if (newDelta >= 0) "نقاط مكافأة إضافية من الخادم" else "خصم نقاط من الخادم"
        }
        val updatedSub = existingSub.copy(
            taskTitle = if (newDelta >= 0) "مكافأة من الخادم (+$newDelta)" else "تعديل نقاط من الخادم ($newDelta)",
            note = cleanReason,
            adminNote = "تعديل يدوي بواسطة الخادم ($newDelta نقطة)",
            reviewedAt = System.currentTimeMillis()
        )
        if (supabase.isConfigured) {
            supabase.upsertUser(updatedUser).onFailure {
                return Result.failure(IllegalStateException("تعذر تحديث رصيد البونص على Supabase"))
            }
            supabase.upsertSubmission(updatedSub).onFailure {
                return Result.failure(IllegalStateException("تعذر تحديث سجل البونص على Supabase"))
            }
        }
        userDao.upsert(updatedUser)
        submissionDao.upsert(updatedSub)
        val sign = if (newDelta >= 0) "+" else ""
        return Result.success("تم تعديل سجل ${user.fullName} إلى $sign$newDelta نقطة")
    }

    suspend fun deleteBonusRecord(
        submissionId: String,
        userId: String,
        oldDelta: Int
    ): Result<String> {
        val user = userDao.findById(userId)
            ?: return Result.failure(IllegalStateException("المستخدم غير موجود"))
        val existingSub = submissionDao.findById(submissionId)
            ?: return Result.failure(IllegalStateException("تعذر العثور على سجل البونص"))
        val updatedUser = user.copy(bonusPoints = (user.bonusPoints - oldDelta).coerceAtLeast(-5000))
        if (supabase.isConfigured) {
            supabase.upsertUser(updatedUser).onFailure {
                return Result.failure(IllegalStateException("تعذر تحديث رصيد البونص على Supabase"))
            }
            supabase.deleteSubmission(existingSub.id).onFailure {
                return Result.failure(IllegalStateException("تعذر حذف سجل البونص من Supabase"))
            }
        }
        userDao.upsert(updatedUser)
        submissionDao.deleteById(existingSub.id)
        val sign = if (oldDelta >= 0) "+" else ""
        return Result.success("تم إلغاء سجل البونص ($sign$oldDelta نقطة) لـ ${user.fullName}")
    }

    suspend fun adminAddUser(
        fullName: String,
        phone: String,
        pin: String,
        initialBonus: Int
    ): Result<String> {
        val cleanName = fullName.trim()
        val cleanPin = normalizeDigitsToAscii(pin)
        val cleanPhone = normalizeDigitsToAscii(phone)
        if (cleanName.length < 3) {
            return Result.failure(IllegalArgumentException("يرجى إدخال الاسم بالكامل (3 أحرف على الأقل)"))
        }
        if (cleanPin.length != 4 || !cleanPin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("الرقم السري (PIN) يجب أن يتكون من 4 أرقام"))
        }
        if (supabase.isConfigured) {
            syncFromSupabase()
        }
        if (userDao.findByName(cleanName) != null) {
            return Result.failure(IllegalArgumentException("يوجد مشارك مسجل بنفس الاسم بالفعل"))
        }
        val newPhoneKey = canonicalPhoneKey(cleanPhone)
        if (newPhoneKey.isNotEmpty()) {
            val phoneOwner = userDao.getAllUsersOnce().firstOrNull {
                canonicalPhoneKey(it.phone) == newPhoneKey
            }
            if (phoneOwner != null) {
                return Result.failure(
                    IllegalArgumentException("رقم الموبايل مسجل بالفعل باسم «${phoneOwner.fullName}» لعدم تكرار الحساب")
                )
            }
        }
        val now = System.currentTimeMillis()
        val newUser = YouthUser(
            id = UUID.randomUUID().toString(),
            fullName = cleanName,
            phone = cleanPhone,
            pinHash = PinHasher.hashPin(cleanPin),
            bonusPoints = initialBonus,
            createdAt = now
        )
        val initialBonusRecord = if (initialBonus != 0) {
            TaskSubmission(
                id = UUID.randomUUID().toString(),
                userId = newUser.id,
                userName = newUser.fullName,
                taskId = "task_weekly_exam_incarnation",
                taskTitle = if (initialBonus >= 0) "مكافأة من الخادم (+$initialBonus)" else "تعديل نقاط من الخادم ($initialBonus)",
                points = 0,
                periodKey = "BONUS_$now",
                submissionDate = FastDate.today().toIsoString(),
                note = "نقاط بداية / بونص عند إضافة المشارك",
                status = SubmissionStatus.APPROVED.key,
                adminNote = "تعديل يدوي بواسطة الخادم ($initialBonus نقطة)",
                submittedAt = now,
                reviewedAt = now
            )
        } else null
        if (supabase.isConfigured) {
            supabase.upsertUser(newUser).onFailure {
                return Result.failure(IllegalStateException("تعذر إضافة المشارك على Supabase: ${it.message}"))
            }
            if (initialBonusRecord != null) {
                supabase.upsertSubmission(initialBonusRecord)
            }
        }
        userDao.upsert(newUser)
        if (initialBonusRecord != null) {
            submissionDao.upsert(initialBonusRecord)
        }
        return Result.success("تمت إضافة «$cleanName» إلى تحدي طريق المزود بنجاح")
    }

    suspend fun adminUpdateUser(
        userId: String,
        fullName: String,
        phone: String,
        newPinOptional: String
    ): Result<String> {
        val cleanName = fullName.trim()
        val cleanPhone = normalizeDigitsToAscii(phone)
        val cleanPin = normalizeDigitsToAscii(newPinOptional)
        if (cleanName.length < 3) {
            return Result.failure(IllegalArgumentException("الاسم بالكامل يجب أن يكون 3 أحرف على الأقل"))
        }
        if (cleanPin.isNotEmpty() && (cleanPin.length != 4 || !cleanPin.all { it.isDigit() })) {
            return Result.failure(IllegalArgumentException("الرقم السري الجديد يجب أن يكون 4 أرقام"))
        }
        if (supabase.isConfigured) {
            syncFromSupabase()
        }
        val existing = userDao.findById(userId)
            ?: return Result.failure(IllegalStateException("المستخدم غير موجود"))

        val newPhoneKey = canonicalPhoneKey(cleanPhone)
        if (newPhoneKey.isNotEmpty()) {
            val phoneOwner = userDao.getAllUsersOnce().firstOrNull {
                it.id != existing.id && canonicalPhoneKey(it.phone) == newPhoneKey
            }
            if (phoneOwner != null) {
                return Result.failure(
                    IllegalArgumentException("رقم الموبايل مسجل بالفعل باسم «${phoneOwner.fullName}»")
                )
            }
        }

        val updated = existing.copy(
            fullName = cleanName,
            phone = cleanPhone,
            pinHash = if (cleanPin.isNotEmpty()) PinHasher.hashPin(cleanPin) else existing.pinHash
        )
        if (supabase.isConfigured) {
            supabase.upsertUser(updated).onFailure {
                return Result.failure(IllegalStateException("تعذر تحديث البيانات على Supabase: ${it.message}"))
            }
            if (existing.fullName != cleanName) {
                supabase.updateSubmissionUserName(userId, cleanName)
            }
        }
        userDao.upsert(updated)
        if (existing.fullName != cleanName) {
            submissionDao.updateUserName(userId, cleanName)
        }
        return Result.success("تم تحديث بيانات «$cleanName» بنجاح")
    }

    suspend fun adminDeleteUser(userId: String): Result<String> {
        val existing = userDao.findById(userId)
            ?: return Result.failure(IllegalStateException("المستخدم غير موجود"))
        val allUsersSnapshot = userDao.getAllUsersOnce()
        val allSubsSnapshot = submissionDao.observeAllSubmissions().first()
        val archiveRecord = buildDeletedUserRecord(
            user = existing,
            allUsers = allUsersSnapshot,
            allSubs = allSubsSnapshot,
            reason = OfficialReadingPlan.DeletionReason.ADMIN_MANUAL
        )
        if (supabase.isConfigured) {
            supabase.deleteUser(userId).onFailure {
                return Result.failure(IllegalStateException("تعذر حذف المشارك من Supabase: ${it.message}"))
            }
        }
        submissionDao.deleteByUserId(userId)
        userDao.deleteById(userId)

        // Archive deleted participant details into shared app_config metadata
        val baseConfig = if (supabase.isConfigured) {
            supabase.fetchAppConfig().getOrNull() ?: configDao.getConfig() ?: AppConfigEntity()
        } else {
            configDao.getConfig() ?: AppConfigEntity()
        }
        val mergedDeleted = OfficialReadingPlan.mergeDeletedUserRecords(
            existing = OfficialReadingPlan.getDeletedUsers(baseConfig),
            additions = listOf(archiveRecord)
        )
        val updatedConfig = OfficialReadingPlan.withDeletedUsers(baseConfig, mergedDeleted)
        if (supabase.isConfigured) {
            supabase.upsertAppConfig(updatedConfig)
        }
        configDao.upsert(updatedConfig)

        return Result.success("تم حذف المشارك «${existing.fullName}» وتوثيقه في سجل المحذوفين")
    }

    suspend fun adminRestoreDeletedUser(
        record: OfficialReadingPlan.DeletedUserRecord,
        overridePin: String? = null
    ): Result<String> {
        val cleanName = record.fullName.trim()
        val cleanPhone = normalizeDigitsToAscii(record.phone)
        val cleanOverridePin = normalizeDigitsToAscii(overridePin.orEmpty())
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("بيانات المشترك غير مكتملة للاسترجاع"))
        }
        if (cleanOverridePin.isNotEmpty() && (cleanOverridePin.length != 4 || !cleanOverridePin.all { it.isDigit() })) {
            return Result.failure(IllegalArgumentException("الرقم السري (PIN) يجب أن يتكون من 4 أرقام"))
        }

        if (supabase.isConfigured) {
            syncFromSupabase()
        }

        val targetUserId = record.userId.trim().ifBlank { UUID.randomUUID().toString() }
        val latestUsers = userDao.getAllUsersOnce()
        if (latestUsers.any { it.id == targetUserId }) {
            return Result.failure(IllegalArgumentException("المشترك «$cleanName» موجود بالفعل في القائمة النشطة"))
        }
        val sameNameOwner = latestUsers.firstOrNull {
            it.fullName.trim().equals(cleanName, ignoreCase = true)
        }
        if (sameNameOwner != null) {
            return Result.failure(
                IllegalArgumentException("يوجد مشترك نشط بنفس الاسم «${sameNameOwner.fullName}» بالفعل")
            )
        }
        val phoneKey = canonicalPhoneKey(cleanPhone)
        if (phoneKey.isNotEmpty()) {
            val phoneOwner = latestUsers.firstOrNull {
                canonicalPhoneKey(it.phone) == phoneKey
            }
            if (phoneOwner != null) {
                return Result.failure(
                    IllegalArgumentException("رقم الموبايل مسجل بالفعل لحساب نشط باسم «${phoneOwner.fullName}»")
                )
            }
        }

        val resolvedPinHash: String
        val assignedPinNote: String
        when {
            cleanOverridePin.isNotEmpty() -> {
                resolvedPinHash = PinHasher.hashPin(cleanOverridePin)
                assignedPinNote = " • الرقم السري: $cleanOverridePin"
            }
            record.pinHash.isNotBlank() -> {
                resolvedPinHash = record.pinHash.trim()
                assignedPinNote = ""
            }
            else -> {
                val phoneDigits = cleanPhone.filter { it.isDigit() }
                val fallbackPin = if (phoneDigits.length >= 4) phoneDigits.takeLast(4) else "1234"
                resolvedPinHash = PinHasher.hashPin(fallbackPin)
                assignedPinNote = " • الرقم السري: $fallbackPin"
            }
        }

        val now = System.currentTimeMillis()
        val restoredPoints = record.totalApprovedPoints
        val signedPts = if (restoredPoints >= 0) "+$restoredPoints" else "$restoredPoints"
        val restoredUser = YouthUser(
            id = targetUserId,
            fullName = cleanName,
            phone = cleanPhone,
            pinHash = resolvedPinHash,
            bonusPoints = restoredPoints,
            createdAt = if (record.createdAt > 0L) record.createdAt else now
        )
        val restoreSubmission = TaskSubmission(
            id = UUID.randomUUID().toString(),
            userId = restoredUser.id,
            userName = restoredUser.fullName,
            taskId = "task_weekly_exam_incarnation",
            taskTitle = if (restoredPoints != 0) {
                "استرجاع رصيد سابق من سجل المحذوفين ($signedPts)"
            } else {
                "استرجاع حساب من سجل المحذوفين"
            },
            points = 0, // Counted in user.bonusPoints so we never double-count
            periodKey = "BONUS_RESTORE_$now",
            submissionDate = FastDate.today().toIsoString(),
            note = "تم استرجاع الحساب بنفس الرصيد ($restoredPoints نقطة) وكود الشير مع منح مهلة 5 أيام جديدة للتفاعل",
            status = SubmissionStatus.APPROVED.key,
            adminNote = if (restoredPoints != 0) {
                "استرجاع من سجل المحذوفين ($signedPts نقطة) مع مهلة 5 أيام جديدة"
            } else {
                "استرجاع من سجل المحذوفين مع مهلة 5 أيام جديدة"
            },
            submittedAt = now,
            reviewedAt = now
        )

        if (supabase.isConfigured) {
            supabase.upsertUser(restoredUser).onFailure {
                return Result.failure(IllegalStateException("تعذر استرجاع المشترك على Supabase: ${it.message}"))
            }
            supabase.upsertSubmission(restoreSubmission).onFailure {
                return Result.failure(IllegalStateException("تعذر حفظ سجل الاسترجاع على Supabase: ${it.message}"))
            }
        }

        attemptedAutoDeleteIds.remove(restoredUser.id)
        userDao.upsert(restoredUser)
        submissionDao.upsert(restoreSubmission)

        // Remove restored participant from shared deletedUsers archive
        val baseConfig = if (supabase.isConfigured) {
            supabase.fetchAppConfig().getOrNull() ?: configDao.getConfig() ?: AppConfigEntity()
        } else {
            configDao.getConfig() ?: AppConfigEntity()
        }
        val remainingDeleted = OfficialReadingPlan.getDeletedUsers(baseConfig)
            .filterNot { it.id == record.id || it.userId == record.userId }
        val updatedConfig = OfficialReadingPlan.withDeletedUsers(baseConfig, remainingDeleted)
        if (supabase.isConfigured) {
            supabase.upsertAppConfig(updatedConfig)
        }
        configDao.upsert(updatedConfig)

        return Result.success("تم استرجاع «$cleanName» للسجل برصيد $restoredPoints نقطة ومهلة 5 أيام جديدة ✅$assignedPinNote")
    }

    suspend fun saveTask(task: ChallengeTask): Result<String> {
        if (supabase.isConfigured) {
            supabase.upsertTask(task).onFailure {
                return Result.failure(IllegalStateException("تعذر حفظ المهمة على Supabase"))
            }
        }
        taskDao.upsert(task)
        return Result.success("تم حفظ تحديثات المهمة «${task.title}»")
    }

    suspend fun saveAppConfig(config: AppConfigEntity): Result<String> {
        if (config.weeklyQuizUrl.isNotBlank() && !UrlValidator.isSafeHttpUrl(config.weeklyQuizUrl)) {
            return Result.failure(IllegalArgumentException("رابط المسابقة يجب أن يبدأ بـ https:// أو http://"))
        }
        val existingLocal = configDao.getConfig()
        val mergedDeleted = OfficialReadingPlan.mergeDeletedUserRecords(
            existing = existingLocal?.let { OfficialReadingPlan.getDeletedUsers(it) }.orEmpty(),
            additions = OfficialReadingPlan.getDeletedUsers(config)
        )
        val preservedConfig = if (mergedDeleted.isNotEmpty()) {
            OfficialReadingPlan.withDeletedUsers(config, mergedDeleted)
        } else {
            config
        }
        if (supabase.isConfigured) {
            supabase.upsertAppConfig(preservedConfig).onFailure {
                return Result.failure(IllegalStateException("تعذر حفظ الإعدادات على Supabase"))
            }
        }
        configDao.upsert(preservedConfig)
        return Result.success("تم تحديث المسابقة الأسبوعية وآية اليوم بنجاح")
    }

    suspend fun verifyAdminPin(pin: String): Result<Boolean> {
        val cleanPin = pin.trim()
        if (cleanPin.isEmpty()) return Result.success(false)
        if (supabase.isConfigured) {
            return supabase.verifyAdminPin(cleanPin)
        }
        return Result.success(preferences.verifyAdminPin(cleanPin))
    }

    suspend fun updateAdminPin(currentPin: String, newPin: String): Result<String> {
        val cleanCurrent = currentPin.trim()
        val cleanNew = newPin.trim()
        if (cleanNew.length < 4) {
            return Result.failure(IllegalArgumentException("كلمة المرور الجديدة يجب أن تكون 4 أحرف أو أرقام على الأقل"))
        }
        if (supabase.isConfigured) {
            val updated = supabase.updateAdminPin(cleanCurrent, cleanNew).getOrElse {
                val msg = it.message.orEmpty()
                return Result.failure(
                    IllegalStateException(
                        if (msg.contains("404")) "يرجى تشغيل كود SQL لتفعيل حفظ كلمة مرور الأدمن في Supabase أولاً"
                        else "تعذر تحديث كلمة المرور في قاعدة البيانات"
                    )
                )
            }
            if (!updated) {
                return Result.failure(IllegalArgumentException("كلمة المرور الحالية غير صحيحة"))
            }
            preferences.updateAdminPin(cleanNew)
            return Result.success("تم تحديث كلمة مرور الأدمن في قاعدة البيانات بنجاح ✅")
        }
        if (!preferences.verifyAdminPin(cleanCurrent)) {
            return Result.failure(IllegalArgumentException("كلمة المرور الحالية غير صحيحة"))
        }
        preferences.updateAdminPin(cleanNew)
        return Result.success("تم تغيير كلمة مرور الأدمن بنجاح")
    }

    suspend fun saveReminderSettings(settings: ReminderSettings) {
        preferences.saveReminderSettings(settings)
    }

    fun computeLeaderboard(
        users: List<YouthUser>,
        submissions: List<TaskSubmission>,
        today: FastDate = FastDate.today()
    ): List<LeaderboardEntry> {
        val isTrialNow = FastCalendar.isTrialMode(today)
        // Before 30/11/2026: show trial points so users & admin can practice end-to-end.
        // Starting 30/11/2026: automatically count ONLY official submissions (30/11/2026 - 5/1/2027).
        val countedSubmissions = if (isTrialNow) {
            submissions
        } else {
            submissions.filter { FastCalendar.isOfficialSubmission(it) }
        }
        val grouped = countedSubmissions.groupBy { it.userId }
        val unsorted = users.map { user ->
            val userSubs = grouped[user.id].orEmpty()
            val approvedSubs = userSubs.filter { it.status == SubmissionStatus.APPROVED.key }
            val pendingSubs = userSubs.filter { it.status == SubmissionStatus.PENDING.key }
            val approvedTaskPts = approvedSubs.sumOf { it.points }
            val totalApproved = (approvedTaskPts + user.bonusPoints).coerceAtLeast(0)
            LeaderboardEntry(
                rank = 0,
                user = user,
                approvedTaskPoints = approvedTaskPts,
                totalApprovedPoints = totalApproved,
                pendingPoints = pendingSubs.sumOf { it.points },
                approvedTasksCount = approvedSubs.count {
                    it.points > 0 &&
                        !ReferralEngine.isReferralBonusSubmission(it) &&
                        !ReferralEngine.isReferralLinkSubmission(it)
                },
                pendingTasksCount = pendingSubs.size
            )
        }.sortedWith(
            compareByDescending<LeaderboardEntry> { it.totalApprovedPoints }
                .thenByDescending { it.approvedTasksCount }
                .thenBy { it.user.fullName }
        )
        val scoreCounts = unsorted.groupingBy { it.totalApprovedPoints }.eachCount()
        var currentRank = 0
        var lastScore: Int? = null
        return unsorted.map { entry ->
            if (lastScore == null || entry.totalApprovedPoints != lastScore) {
                currentRank += 1
                lastScore = entry.totalApprovedPoints
            }
            val tiedCount = scoreCounts[entry.totalApprovedPoints] ?: 1
            entry.copy(
                rank = currentRank,
                isTied = tiedCount > 1,
                tiedCount = tiedCount
            )
        }
    }
}
