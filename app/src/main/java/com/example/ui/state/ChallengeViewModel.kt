package com.example.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppConfigEntity
import com.example.data.AppDatabase
import com.example.data.AutoContentBank
import com.example.data.BibleReadingPlan
import com.example.data.ChallengeRepository
import com.example.data.ChallengeTask
import com.example.data.ExcelExporter
import com.example.data.FastDate
import com.example.data.InactivityEngine
import com.example.data.LeaderboardEntry
import com.example.data.OfficialReadingPlan
import com.example.data.PreferencesManager
import com.example.data.ReferralEngine
import com.example.data.ReminderSettings
import com.example.data.SubmissionStatus
import com.example.data.SupabaseClient
import com.example.data.TaskSubmission
import com.example.data.UserInactivityStatus
import com.example.data.UserReferralSummary
import com.example.data.YouthUser
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class YouthTab(val titleAr: String) {
    DAILY("المهام"),
    READING_PLAN("خطة القراءة"),
    MY_LOG("سجلي"),
    MY_RANK("مركزي وبياناتي")
}

data class AppUiState(
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    val isSupabaseLive: Boolean = false,
    val activeUser: YouthUser? = null,
    val allUsers: List<YouthUser> = emptyList(),
    val allTasks: List<ChallengeTask> = emptyList(),
    val allSubmissions: List<TaskSubmission> = emptyList(),
    val userSubmissions: List<TaskSubmission> = emptyList(),
    val pendingSubmissions: List<TaskSubmission> = emptyList(),
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    val activeUserRankEntry: LeaderboardEntry? = null,
    val referralCodeByUserId: Map<String, String> = emptyMap(),
    val activeUserReferralSummary: UserReferralSummary? = null,
    val activeUserInactivityStatus: UserInactivityStatus? = null,
    val appConfig: AppConfigEntity = AppConfigEntity(),
    val deletedUsers: List<OfficialReadingPlan.DeletedUserRecord> = emptyList(),
    val activeAdminReminder: OfficialReadingPlan.AdminReminderBroadcast? = null,
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val selectedTab: YouthTab = YouthTab.DAILY,
    val isAdminOpen: Boolean = false,
    val isAdminUnlocked: Boolean = false,
    val hasSeenWelcome: Boolean = true
)

class ChallengeViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val preferences = PreferencesManager(appContext)
    private val database = AppDatabase.getInstance(appContext)
    private val supabase = SupabaseClient()
    private val repository = ChallengeRepository(database, preferences, supabase)

    private val _selectedTab = MutableStateFlow(YouthTab.DAILY)
    private val _isAdminOpen = MutableStateFlow(false)
    private val _isAdminUnlocked = MutableStateFlow(false)
    private val _isSyncing = MutableStateFlow(false)
    private val _hasSeenWelcome = MutableStateFlow(false)

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val dataFlow = combine(
        repository.allUsers,
        repository.allTasks,
        repository.allSubmissions,
        repository.appConfig,
        repository.activeUserId
    ) { users, tasks, submissions, config, activeId ->
        DataSnapshot(users, tasks, submissions, config, activeId)
    }

    private val uiControlsFlow = combine(
        _selectedTab,
        _isAdminOpen,
        _isAdminUnlocked,
        _isSyncing
    ) { tab, adminOpen, adminUnlocked, syncing ->
        UiControls(tab, adminOpen, adminUnlocked, syncing)
    }

    val uiState: StateFlow<AppUiState> = combine(
        dataFlow,
        repository.reminderSettings,
        _hasSeenWelcome,
        uiControlsFlow,
        preferences.dismissedAdminRemindersFlow
    ) { data, reminders, seenWelcome, controls, dismissedMap ->
        val activeUser = data.users.firstOrNull { it.id == data.activeId }
        val leaderboard = repository.computeLeaderboard(data.users, data.submissions)
        val activeRank = activeUser?.let { u -> leaderboard.firstOrNull { it.user.id == u.id } }
        val userSubs = activeUser?.let { u ->
            data.submissions.filter {
                it.userId == u.id && !ReferralEngine.isReferralLinkSubmission(it)
            }
        }.orEmpty()
        val (referralCodeByUserId, _) = ReferralEngine.buildReferralCodeMaps(data.users)
        val activeReferralSummary = activeUser?.let { u ->
            ReferralEngine.getUserReferralSummary(u.id, data.users, data.submissions)
        }
        val activeInactivityStatus = activeUser?.let { u ->
            InactivityEngine.evaluateUserInactivity(u, data.submissions)
        }
        val isTrialNow = com.example.data.FastCalendar.isTrialMode()
        val pendingSubs = data.submissions
            .filter {
                it.status == SubmissionStatus.PENDING.key &&
                    (isTrialNow || com.example.data.FastCalendar.isOfficialSubmission(it))
            }
            .sortedBy { it.submittedAt }

        val activeAdminReminder = activeUser?.let { u ->
            val ar = OfficialReadingPlan.getAdminReminder(data.config)
            val maxAgeMs = 72L * 60L * 60L * 1000L
            if (ar != null &&
                u.id in ar.targetUserIds &&
                System.currentTimeMillis() - ar.sentAt <= maxAgeMs &&
                dismissedMap[u.id] != ar.id
            ) {
                val (missingDaily, missingWeekly) = OfficialReadingPlan.getUserMissingTaskTitles(
                    userId = u.id,
                    allTasks = data.tasks,
                    allSubmissions = data.submissions,
                    selectedTaskIds = ar.selectedTaskIds
                )
                val resolvedMessage = OfficialReadingPlan.resolvePersonalizedReminderMessage(
                    baseMessage = ar.message,
                    userFullName = u.fullName,
                    scope = ar.scope,
                    missingDailyTitles = missingDaily,
                    missingWeeklyTitles = missingWeekly,
                    includeMissingTasks = ar.includeMissingTasks
                )
                ar.copy(message = resolvedMessage)
            } else {
                null
            }
        }

        AppUiState(
            isLoading = false,
            isSyncing = controls.isSyncing,
            isSupabaseLive = repository.isSupabaseLive,
            activeUser = activeUser,
            allUsers = data.users,
            allTasks = data.tasks,
            allSubmissions = data.submissions,
            userSubmissions = userSubs,
            pendingSubmissions = pendingSubs,
            leaderboard = leaderboard,
            activeUserRankEntry = activeRank,
            referralCodeByUserId = referralCodeByUserId,
            activeUserReferralSummary = activeReferralSummary,
            activeUserInactivityStatus = activeInactivityStatus,
            appConfig = data.config,
            deletedUsers = OfficialReadingPlan.getDeletedUsers(data.config),
            activeAdminReminder = activeAdminReminder,
            reminderSettings = reminders,
            selectedTab = controls.selectedTab,
            isAdminOpen = controls.isAdminOpen,
            isAdminUnlocked = controls.isAdminUnlocked,
            hasSeenWelcome = seenWelcome
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppUiState(isLoading = true, isSupabaseLive = repository.isSupabaseLive)
    )

    init {
        viewModelScope.launch {
            _isSyncing.value = true
            repository.initializeAndSync()
            _isSyncing.value = false
            preferences.ensureOptInRemindersMigration()
            val settings = preferences.getReminderSettingsSnapshot()
            ReminderScheduler.applyAllReminders(appContext, settings)
        }

        // Listen for newly approved points from Supabase and alert the user immediately
        viewModelScope.launch {
            repository.pointsApprovalEvents.collect { notice ->
                ReminderScheduler.showPointsApprovedNotification(
                    context = appContext,
                    title = notice.title,
                    message = notice.body
                )
                emitMessage("🎉 ${notice.body}")
            }
        }

        // Listen for direct encouraging reminders sent by servants to targeted youth
        viewModelScope.launch {
            repository.adminReminderEvents.collect { reminder ->
                ReminderScheduler.showPointsApprovedNotification(
                    context = appContext,
                    title = reminder.title,
                    message = reminder.message
                )
                emitMessage("🔔 ${reminder.title}")
            }
        }

        // Listen for automatic Day 4 & Day 5 inactivity warnings
        viewModelScope.launch {
            repository.inactivityWarningEvents.collect { (title, body) ->
                ReminderScheduler.showNotificationNow(
                    context = appContext,
                    notificationId = ReminderScheduler.ID_INACTIVITY_DAY_5,
                    title = title,
                    message = body
                )
                emitMessage("$title — $body")
            }
        }

        // Listen for automatic end-of-Day-5 removal notices
        viewModelScope.launch {
            repository.inactivityRemovalEvents.collect { msg ->
                ReminderScheduler.scheduleInactivityWarnings(appContext, null, null)
                emitMessage(msg)
            }
        }

        // Keep background Day 4 & Day 5 alarms automatically aligned with latest user activity
        viewModelScope.launch {
            var lastScheduledKey = ""
            uiState.collect { state ->
                if (state.isLoading) return@collect
                val key = "${state.activeUser?.id.orEmpty()}|${state.activeUserInactivityStatus?.lastActivityIso.orEmpty()}"
                if (key != lastScheduledKey) {
                    lastScheduledKey = key
                    ReminderScheduler.scheduleInactivityWarnings(
                        context = appContext,
                        user = state.activeUser,
                        lastActivityDate = state.activeUserInactivityStatus?.lastActivityDate
                    )
                }
            }
        }

        // Background real-time polling when Supabase is configured
        if (repository.isSupabaseLive) {
            viewModelScope.launch {
                while (isActive) {
                    delay(15_000L)
                    repository.syncFromSupabase()
                }
            }
        }
    }

    fun selectTab(tab: YouthTab) {
        _selectedTab.value = tab
    }

    fun completeWelcome() {
        _hasSeenWelcome.value = true
    }

    fun refreshNow() {
        viewModelScope.launch {
            _isSyncing.value = true
            val res = repository.syncFromSupabase()
            _isSyncing.value = false
            res.onSuccess {
                if (repository.isSupabaseLive) emitMessage("تم تحديث البيانات من Supabase")
            }.onFailure {
                emitMessage("تعذر التحديث: ${it.message}")
            }
        }
    }

    fun loginOrRegister(
        fullName: String,
        pin: String,
        phone: String,
        referralCode: String = ""
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.loginOrRegisterYouth(fullName, pin, phone, referralCode)
            _isSyncing.value = false
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر تسجيل الدخول") }
        }
    }

    fun linkReferralCode(
        code: String,
        joinDateIso: String,
        onComplete: (Boolean, String) -> Unit
    ) {
        val user = uiState.value.activeUser ?: run {
            onComplete(false, "يرجى تسجيل الدخول أولاً.")
            return
        }
        viewModelScope.launch {
            val result = repository.linkReferralCode(user.id, code, joinDateIso)
            result.onSuccess { msg ->
                emitMessage(msg)
                onComplete(true, msg)
            }.onFailure { err ->
                val msg = err.message ?: "تعذر ربط كود الدعوة"
                onComplete(false, msg)
            }
        }
    }

    fun adminUnlinkReferral(linkSubmissionId: String) {
        viewModelScope.launch {
            val result = repository.adminUnlinkReferral(linkSubmissionId)
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر إلغاء ربط الدعوة") }
        }
    }

    fun logoutYouth() {
        viewModelScope.launch {
            repository.logoutYouth()
            _isAdminUnlocked.value = false
            _isAdminOpen.value = false
            _selectedTab.value = YouthTab.DAILY
            emitMessage("تم تسجيل الخروج بنجاح")
        }
    }

    fun submitTask(task: ChallengeTask, note: String) {
        val user = uiState.value.activeUser ?: return
        viewModelScope.launch {
            val result = repository.submitTask(user, task, note, FastDate.today())
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر تسجيل الإنجاز") }
        }
    }

    fun submitAutoQuizResult(
        weekNumber: Int,
        correctCount: Int,
        totalItems: Int,
        earnedPoints: Int,
        attemptNumber: Int = 1,
        timedOut: Boolean = false,
        preferredTaskId: String = "task_weekly_exam_incarnation",
        onComplete: (Boolean) -> Unit = {}
    ) {
        val user = uiState.value.activeUser ?: return
        val quiz = AutoContentBank.getAutoWeeklyQuiz(appContext, weekNumber)
        val today = FastDate.today()
        val quizState = AutoContentBank.getUserAutoQuizState(
            context = appContext,
            submissions = uiState.value.allSubmissions,
            userId = user.id,
            weekNumber = weekNumber,
            today = today
        )
        val updatedAttempt = AutoContentBank.recordAttemptScore(
            context = appContext,
            userId = user.id,
            weekNumber = weekNumber,
            earnedPoints = earnedPoints,
            attemptNumber = attemptNumber,
            today = today,
            effectiveMaxAttempts = maxOf(quizState.maxAttempts, attemptNumber)
        )
        val submittedDraft = AutoContentBank.loadDraft(appContext, user.id, weekNumber)
        val hasDraftAnswers = submittedDraft.mcqAnswers.isNotEmpty() || submittedDraft.tfAnswers.isNotEmpty()
        val answersTag = if (hasDraftAnswers) {
            AutoContentBank.encodeAutoQuizAnswersTag(quiz, submittedDraft)
        } else {
            null
        }
        viewModelScope.launch {
            val result = repository.submitAutoQuizResult(
                user = user,
                weekNumber = weekNumber,
                quizTitle = quiz.titleAr,
                correctCount = correctCount,
                totalItems = totalItems,
                earnedPoints = earnedPoints,
                maxPoints = quiz.maxPoints,
                attemptNumber = attemptNumber,
                timedOut = timedOut,
                localScores = updatedAttempt.scores,
                preferredTaskId = preferredTaskId,
                date = today,
                answersTag = answersTag
            )
            result.onSuccess { msg ->
                AutoContentBank.clearDraft(appContext, user.id, weekNumber)
                emitMessage(msg)
                onComplete(true)
            }.onFailure { err ->
                emitMessage(err.message ?: "تعذر حفظ نتيجة المسابقة")
                onComplete(false)
            }
        }
    }

    fun requestQuizRetry(
        weekNumber: Int,
        reason: String,
        preferredTaskId: String = "task_weekly_exam_incarnation",
        onComplete: (Boolean) -> Unit = {}
    ) {
        val user = uiState.value.activeUser ?: return
        val quiz = AutoContentBank.getAutoWeeklyQuiz(appContext, weekNumber)
        viewModelScope.launch {
            val result = repository.requestQuizRetry(
                user = user,
                weekNumber = weekNumber,
                quizTitle = quiz.titleAr,
                maxPoints = quiz.maxPoints,
                reason = reason,
                preferredTaskId = preferredTaskId,
                date = FastDate.today()
            )
            result.onSuccess { msg ->
                emitMessage(msg)
                onComplete(true)
            }.onFailure { err ->
                emitMessage(err.message ?: "تعذر إرسال طلب الإعادة")
                onComplete(false)
            }
        }
    }

    fun approveQuizRetry(
        userId: String,
        weekNumber: Int,
        reason: String,
        submissionId: String? = null,
        targetAttempt: Int? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val quiz = AutoContentBank.getAutoWeeklyQuiz(appContext, weekNumber)
        viewModelScope.launch {
            val result = repository.approveQuizRetry(
                userId = userId,
                weekNumber = weekNumber,
                quizTitle = quiz.titleAr,
                reason = reason,
                submissionId = submissionId,
                targetAttempt = targetAttempt,
                date = FastDate.today()
            )
            result.onSuccess { msg ->
                emitMessage(msg)
                onComplete(true)
            }.onFailure { err ->
                emitMessage(err.message ?: "تعذر فتح المحاولة الإضافية")
                onComplete(false)
            }
        }
    }

    fun setQuizReviewVisibility(
        submissionId: String,
        allowed: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.setQuizReviewVisibility(submissionId, allowed)
            result.onSuccess { msg ->
                emitMessage(msg)
                onComplete(true)
            }.onFailure { err ->
                emitMessage(err.message ?: "تعذر تحديث صلاحية مراجعة الإجابات")
                onComplete(false)
            }
        }
    }

    fun openAdmin() {
        _isAdminOpen.value = true
    }

    fun closeAdmin() {
        _isAdminOpen.value = false
    }

    fun unlockAdmin(pin: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            val res = repository.verifyAdminPin(pin)
            res.onSuccess { ok ->
                if (ok) {
                    _isAdminUnlocked.value = true
                    emitMessage("أهلاً بك في لوحة تحكم خدام التحدي")
                    if (repository.isSupabaseLive) refreshNow()
                } else {
                    onError("كلمة مرور الأدمن غير صحيحة")
                }
            }.onFailure { err ->
                val msg = err.message.orEmpty()
                onError(
                    if (msg.contains("404")) "لم يتم تفعيل كلمة مرور الأدمن في قاعدة البيانات بعد — شغّل كود SQL في Supabase أولاً"
                    else "تعذر التحقق من كلمة المرور عبر قاعدة البيانات"
                )
            }
        }
    }

    fun lockAdmin() {
        _isAdminUnlocked.value = false
        _isAdminOpen.value = false
    }

    fun reviewSubmission(
        submissionId: String,
        approve: Boolean,
        note: String = "",
        overridePoints: Int? = null,
        selectedAttemptNumber: Int? = null
    ) {
        viewModelScope.launch {
            val result = repository.reviewSubmission(
                submissionId = submissionId,
                approve = approve,
                adminNote = note,
                overridePoints = overridePoints,
                selectedAttemptNumber = selectedAttemptNumber
            )
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "حدث خطأ أثناء المراجعة") }
        }
    }

    fun updateSubmissionStatus(
        submissionId: String,
        newStatus: SubmissionStatus,
        note: String = "",
        overridePoints: Int? = null,
        selectedAttemptNumber: Int? = null
    ) {
        viewModelScope.launch {
            val result = repository.updateSubmissionStatus(
                submissionId = submissionId,
                newStatus = newStatus,
                adminNote = note,
                overridePoints = overridePoints,
                selectedAttemptNumber = selectedAttemptNumber
            )
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر تعديل حالة الاعتماد") }
        }
    }

    fun approveAllPending() {
        viewModelScope.launch {
            val result = repository.approveAllPending()
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر تنفيذ الموافقة الجماعية") }
        }
    }

    fun approveSelectedPending(submissionIds: List<String>) {
        viewModelScope.launch {
            val result = repository.approveSelectedPending(submissionIds)
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر اعتماد المهام المحددة") }
        }
    }

    fun adjustUserBonus(userId: String, delta: Int, reason: String) {
        if (delta == 0) {
            emitMessage("يرجى إدخال عدد نقاط أكبر أو أقل من صفر")
            return
        }
        viewModelScope.launch {
            val result = repository.adjustUserBonusPoints(userId, delta, reason)
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر تعديل النقاط") }
        }
    }

    fun updateBonusRecord(
        submissionId: String,
        userId: String,
        oldDelta: Int,
        newDelta: Int,
        newReason: String
    ) {
        if (newDelta == 0) {
            emitMessage("يرجى إدخال عدد نقاط أكبر أو أقل من صفر (أو استخدم حذف لإلغاء البونص)")
            return
        }
        viewModelScope.launch {
            val result = repository.updateBonusRecord(
                submissionId = submissionId,
                userId = userId,
                oldDelta = oldDelta,
                newDelta = newDelta,
                newReason = newReason
            )
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر تعديل سجل البونص") }
        }
    }

    fun deleteBonusRecord(submissionId: String, userId: String, oldDelta: Int) {
        viewModelScope.launch {
            val result = repository.deleteBonusRecord(
                submissionId = submissionId,
                userId = userId,
                oldDelta = oldDelta
            )
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر إلغاء سجل البونص") }
        }
    }

    fun resetUserPin(userId: String, newPin: String) {
        viewModelScope.launch {
            val result = repository.resetUserPin(userId, newPin)
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر إعادة تعيين الرقم السري") }
        }
    }

    fun adminAddUser(fullName: String, phone: String, pin: String, initialBonus: Int) {
        viewModelScope.launch {
            val result = repository.adminAddUser(fullName, phone, pin, initialBonus)
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر إضافة المشارك") }
        }
    }

    fun updateOwnProfile(
        fullName: String,
        phone: String,
        currentPin: String,
        newPin: String,
        onComplete: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val currentUid = uiState.value.activeUser?.id
        if (currentUid == null) {
            onComplete(false, "يرجى تسجيل الدخول أولاً.")
            return
        }
        viewModelScope.launch {
            val result = repository.updateOwnProfile(
                userId = currentUid,
                fullName = fullName,
                phone = phone,
                currentPin = currentPin,
                newPin = newPin
            )
            result.onSuccess { msg ->
                emitMessage(msg)
                onComplete(true, null)
            }.onFailure { err ->
                onComplete(false, err.message ?: "تعذر تحديث بيانات حسابك")
            }
        }
    }

    fun adminUpdateUser(userId: String, fullName: String, phone: String, newPinOptional: String) {
        viewModelScope.launch {
            val result = repository.adminUpdateUser(userId, fullName, phone, newPinOptional)
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر تحديث بيانات المشارك") }
        }
    }

    fun adminDeleteUser(userId: String) {
        viewModelScope.launch {
            val result = repository.adminDeleteUser(userId)
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر حذف المشارك") }
        }
    }

    fun adminRestoreDeletedUser(
        record: OfficialReadingPlan.DeletedUserRecord,
        overridePin: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.adminRestoreDeletedUser(record, overridePin)
            result.onSuccess { msg ->
                emitMessage(msg)
                onComplete(true)
            }.onFailure { err ->
                emitMessage(err.message ?: "تعذر استرجاع المشترك للسجل")
                onComplete(false)
            }
        }
    }

    fun updateTask(task: ChallengeTask) {
        viewModelScope.launch {
            val result = repository.saveTask(task)
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر حفظ المهمة") }
        }
    }

    fun updateAppConfig(config: AppConfigEntity) {
        viewModelScope.launch {
            val result = repository.saveAppConfig(config)
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر حفظ إعدادات المسابقة والآية") }
        }
    }

    fun toggleQuizWeek(weekNumber: Int, enabled: Boolean) {
        val nextConfig = OfficialReadingPlan.withToggledQuizWeek(
            config = uiState.value.appConfig,
            weekNumber = weekNumber,
            enabled = enabled
        )
        val quiz = AutoContentBank.getAutoWeeklyQuiz(appContext, weekNumber)
        viewModelScope.launch {
            val result = repository.saveAppConfig(nextConfig)
            result.onSuccess {
                emitMessage(
                    if (enabled) "تم تفعيل «${quiz.titleAr}» وظهورها للمشاركين الآن ✅"
                    else "تم إيقاف «${quiz.titleAr}» وإخفاؤها عن المشاركين"
                )
            }.onFailure {
                emitMessage(it.message ?: "تعذر حفظ حالة المسابقة")
            }
        }
    }

    fun sendAdminReminder(
        scope: OfficialReadingPlan.AdminReminderScope,
        targetUserIds: List<String>,
        title: String,
        message: String,
        includeMissingTasks: Boolean = false,
        selectedTaskIds: List<String> = emptyList(),
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.sendAdminReminder(
                scope = scope,
                targetUserIds = targetUserIds,
                title = title,
                message = message,
                includeMissingTasks = includeMissingTasks,
                selectedTaskIds = selectedTaskIds
            )
            result.onSuccess {
                emitMessage(it)
                onComplete(true)
            }.onFailure {
                emitMessage(it.message ?: "تعذر إرسال التذكير")
                onComplete(false)
            }
        }
    }

    fun dismissAdminReminder(reminderId: String) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            repository.dismissAdminReminder(uid, reminderId)
        }
    }

    fun changeAdminPin(currentPin: String, newPin: String) {
        if (!_isAdminUnlocked.value) {
            emitMessage("غير مسموح — يجب تسجيل الدخول كأدمن أولاً")
            return
        }
        viewModelScope.launch {
            val result = repository.updateAdminPin(currentPin, newPin)
            result.onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "تعذر تغيير كلمة المرور") }
        }
    }

    fun exportLeaderboardCsv(excludeInactiveZeroPoints: Boolean = false) {
        val state = uiState.value
        if (state.leaderboard.isEmpty() && state.allSubmissions.isEmpty() && state.deletedUsers.isEmpty()) {
            emitMessage("لا يوجد مشاركون لتصدير التقرير بعد")
            return
        }
        val result = ExcelExporter.exportAndShareFullAdminExcel(
            context = appContext,
            input = com.example.data.AdminExcelReportInput(
                leaderboard = state.leaderboard,
                users = state.allUsers,
                tasks = state.allTasks,
                submissions = state.allSubmissions,
                appConfig = state.appConfig,
                lastReminder = state.activeAdminReminder,
                deletedUsers = state.deletedUsers,
                excludeInactiveZeroPoints = excludeInactiveZeroPoints
            )
        )
        result.onSuccess { emitMessage(it) }
            .onFailure { emitMessage("تعذر تصدير ملف التقرير: ${it.message}") }
    }

    fun exportDeletedUsersExcel(records: List<OfficialReadingPlan.DeletedUserRecord>? = null) {
        val target = records ?: uiState.value.deletedUsers
        if (target.isEmpty()) {
            emitMessage("لا يوجد مشتركين محذوفين لتصديرهم حالياً")
            return
        }
        val result = ExcelExporter.exportAndShareDeletedUsersExcel(
            context = appContext,
            records = target
        )
        result.onSuccess { emitMessage(it) }
            .onFailure { emitMessage("تعذر تصدير سجل المحذوفين: ${it.message}") }
    }

    fun updateReminders(settings: ReminderSettings) {
        viewModelScope.launch {
            val prev = uiState.value.reminderSettings
            val todayIso = FastDate.today().toIsoString()
            val normalized = if (settings.bibleBookId != prev.bibleBookId || settings.bibleStartDateIso.isBlank()) {
                settings.copy(bibleStartDateIso = todayIso)
            } else {
                settings
            }
            repository.saveReminderSettings(normalized)
            ReminderScheduler.applyAllReminders(appContext, normalized)
            emitMessage("تم حفظ مواعيد الإشعارات وورد الكتاب المقدس ✅")
        }
    }

    fun sendTestBibleReminder() {
        val settings = uiState.value.reminderSettings
        val reading = BibleReadingPlan.getTodayReading(
            startBookId = settings.bibleBookId,
            startDateIso = settings.bibleStartDateIso
        )
        val (title, body) = BibleReadingPlan.formatReminderNotification(reading)
        val ok = ReminderScheduler.showNotificationNow(
            context = appContext,
            notificationId = ReminderScheduler.ID_INSTANT_BIBLE_TEST,
            title = title,
            message = body
        )
        emitMessage(
            if (ok) "تم إرسال إشعار ورد اليوم (${reading.bookNameAr} - إصحاح ${reading.chapterNumber})"
            else "يرجى تفعيل صلاحية الإشعارات أولاً"
        )
    }

    fun sendTestEncouragement() {
        val devotion = AutoContentBank.getTodayAutoDevotion(appContext)
        val ok = ReminderScheduler.showNotificationNow(
            context = appContext,
            notificationId = ReminderScheduler.ID_INSTANT_TEST,
            title = "آية اليوم • ${devotion.verseRef} ✨",
            message = "${devotion.verseText} — ${devotion.fatherQuote} (${devotion.fatherName})"
        )
        emitMessage(
            if (ok) "تم إرسال إشعار آية اليوم وقول الآباء الآن!"
            else "يرجى تفعيل صلاحية الإشعارات أولاً"
        )
    }

    private fun emitMessage(msg: String) {
        _snackbarMessages.tryEmit(msg)
    }

    private data class DataSnapshot(
        val users: List<YouthUser>,
        val tasks: List<ChallengeTask>,
        val submissions: List<TaskSubmission>,
        val config: AppConfigEntity,
        val activeId: String?
    )

    private data class UiControls(
        val selectedTab: YouthTab,
        val isAdminOpen: Boolean,
        val isAdminUnlocked: Boolean,
        val isSyncing: Boolean
    )
}
