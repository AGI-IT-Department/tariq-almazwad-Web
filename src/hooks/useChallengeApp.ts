import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  type AdminReminderBroadcast,
  type AdminReminderScope,
  type AppConfig,
  type ChallengeTask,
  type DeletedUserRecord,
  type DeletionReason,
  type LeaderboardEntry,
  type ReminderSettings,
  type TaskSubmission,
  type YouthTab,
  type YouthUser,
  ADDON_WEEKLY_TASKS,
  SPLIT_FASTING_TASK_DESCRIPTION,
  SPLIT_FASTING_TASK_TITLE,
  SPLIT_METANOIAS_TASK,
  mergeMissingAddonTasks,
} from '../types';
import { FastCalendar, todayFastDate, toIsoString } from '../lib/fastCalendar';
import {
  getUserMissingTaskTitles,
  mergeDeletedUserRecords,
  resolvePersonalizedReminderMessage,
} from '../lib/readingPlan';
import {
  PinHasher,
  UrlValidator,
  generateUuid,
} from '../lib/securityAndExport';
import { ExcelExporter } from '../lib/excelExporter';
import { localStore } from '../lib/storage';
import { supabaseClient } from '../lib/supabaseClient';
import {
  formatBibleReminderNotification,
  getTodayBibleReading,
} from '../lib/bibleReadingPlan';
import {
  checkAndFireScheduledReminders,
  detectNewApprovedPoints,
  requestBrowserNotificationPermission,
  showLocalOrSwNotification,
  syncRemindersToServiceWorker,
} from '../lib/notifications';
import {
  MAX_ADMIN_GRANTED_ATTEMPTS,
  autoQuizPeriodKey,
  buildRetryApprovalAdminNote,
  buildRetryRequestTag,
  buildRetryUsedAdminNote,
  clearAutoQuizDraft,
  encodeAutoQuizAnswersTag,
  extractQuizWeekFromPeriodKey,
  extractRawAutoQuizAnswersTag,
  findUserAutoQuizSubmission,
  getAutoWeeklyQuiz,
  getMaxQuizAttempts,
  getTodayAutoDevotion,
  getUserAutoQuizState,
  isQuizReviewAllowedFromAdminNote,
  loadAutoQuizDraft,
  parseQuizAttemptsFromNote,
  parseQuizRetryApprovalFromAdminNote,
  parseQuizRetryRequestFromNote,
  recordAutoQuizAttemptScore,
  requiresAdminRetryApproval,
  sanitizeQuizReason,
  withQuizReviewAllowedInAdminNote,
  withToggledQuizWeek,
} from '../lib/autoContent';
import {
  type UserInactivityStatus,
  buildInactivityWarningContent,
  evaluateUserInactivity,
  findExpiredInactiveUsers,
} from '../lib/inactivityPolicy';
import {
  REFERRAL_BONUS_POINTS,
  REFERRAL_REQUIRED_ACTIVE_DAYS,
  buildReferralCodeMaps,
  buildReferralLinkSubmission,
  countActiveDaysForInvitee,
  defaultJoinDateForUser,
  findPendingAutoReferralBonuses,
  findUserByReferralCode,
  getUserReferralSummary,
  isReferralBonusSubmission,
  isReferralLinkSubmission,
  isSystemOrBonusSubmission,
  normalizeReferralDigits,
  parseReferralLink,
} from '../lib/referral';

function buildDeletedUserRecord(params: {
  user: YouthUser;
  allUsers: YouthUser[];
  allSubmissions: TaskSubmission[];
  reason: DeletionReason;
  deletedAt?: number;
  inactivityStatus?: UserInactivityStatus;
}): DeletedUserRecord {
  const { user, allUsers, allSubmissions, reason } = params;
  const deletedAt = params.deletedAt ?? Date.now();
  const inactivity =
    params.inactivityStatus ?? evaluateUserInactivity(user, allSubmissions);
  const { codeByUserId } = buildReferralCodeMaps(allUsers);
  const referralCode = codeByUserId.get(user.id) ?? '';
  const isTrialNow = FastCalendar.isTrialMode();

  let approvedTaskPoints = 0;
  let approvedTasksCount = 0;
  let pendingTasksCount = 0;
  for (const sub of allSubmissions) {
    if (sub.userId !== user.id) continue;
    if (isReferralLinkSubmission(sub)) continue;
    if ((sub.periodKey || '').startsWith('BONUS_')) continue;
    if (!isTrialNow && !FastCalendar.isOfficialSubmission(sub)) continue;
    if (sub.status === 'approved') {
      approvedTaskPoints += sub.points;
      if (!isSystemOrBonusSubmission(sub)) approvedTasksCount += 1;
    } else if (sub.status === 'pending') {
      if (!isSystemOrBonusSubmission(sub)) pendingTasksCount += 1;
    }
  }
  const totalApprovedPoints = approvedTaskPoints + (user.bonusPoints || 0);
  const reasonText =
    reason === 'auto_inactivity'
      ? `حذف تلقائي (مرور ${inactivity.inactiveDays} يوم بدون تفاعل)`
      : 'حذف يدوي من لوحة الأدمن';

  return {
    id: `del_${user.id}_${deletedAt}`,
    userId: user.id,
    fullName: user.fullName,
    phone: user.phone || '',
    referralCode,
    createdAt: user.createdAt || 0,
    deletedAt,
    reason,
    reasonText,
    inactiveDays: inactivity.inactiveDays,
    totalApprovedPoints,
    approvedTasksCount,
    pendingTasksCount,
    bonusPoints: user.bonusPoints || 0,
    lastActivityDate: inactivity.hasAnyRealTask ? inactivity.lastActivityIso : '',
    ...(user.pinHash ? { pinHash: user.pinHash } : {}),
  };
}

export interface ToastMessage {
  id: number;
  text: string;
}

function normalizeDigitsToAscii(raw: string): string {
  return raw
    .trim()
    .replace(/[٠-٩]/g, (d) => String('٠١٢٣٤٥٦٧٨٩'.indexOf(d)))
    .replace(/[۰-۹]/g, (d) => String('۰۱۲۳۴۵۶۷۸۹'.indexOf(d)));
}

function canonicalPhoneKey(raw: string): string {
  let digits = normalizeDigitsToAscii(raw).replace(/\D/g, '');
  if (digits.startsWith('00')) {
    digits = digits.slice(2);
  }
  let national: string;
  if (digits.startsWith('971') && digits.length >= 11) {
    national = digits.slice(3).replace(/^0+/, '');
  } else if (digits.startsWith('20') && digits.length >= 11) {
    national = digits.slice(2).replace(/^0+/, '');
  } else {
    national = digits.replace(/^0+/, '');
  }
  return national.length >= 7 ? national : '';
}

export function computeLeaderboard(
  users: YouthUser[],
  submissions: TaskSubmission[]
): LeaderboardEntry[] {
  const today = todayFastDate();
  const isTrialNow = FastCalendar.isTrialMode(today);
  const counted = isTrialNow
    ? submissions
    : submissions.filter((s) => FastCalendar.isOfficialSubmission(s));

  const grouped = new Map<string, TaskSubmission[]>();
  for (const sub of counted) {
    const arr = grouped.get(sub.userId);
    if (arr) arr.push(sub);
    else grouped.set(sub.userId, [sub]);
  }

  const unsorted: LeaderboardEntry[] = users.map((user) => {
    const userSubs = grouped.get(user.id) ?? [];
    const approvedSubs = userSubs.filter((s) => s.status === 'approved');
    const pendingSubs = userSubs.filter((s) => s.status === 'pending');
    const approvedTaskPoints = approvedSubs.reduce((sum, s) => sum + s.points, 0);
    const totalApprovedPoints = Math.max(approvedTaskPoints + user.bonusPoints, 0);
    return {
      rank: 0,
      user,
      approvedTaskPoints,
      totalApprovedPoints,
      pendingPoints: pendingSubs.reduce((sum, s) => sum + s.points, 0),
      approvedTasksCount: approvedSubs.filter(
        (s) => s.points > 0 && !isReferralBonusSubmission(s) && !isReferralLinkSubmission(s)
      ).length,
      pendingTasksCount: pendingSubs.length,
    };
  });

  unsorted.sort((a, b) => {
    if (b.totalApprovedPoints !== a.totalApprovedPoints) {
      return b.totalApprovedPoints - a.totalApprovedPoints;
    }
    if (b.approvedTasksCount !== a.approvedTasksCount) {
      return b.approvedTasksCount - a.approvedTasksCount;
    }
    return a.user.fullName.localeCompare(b.user.fullName, 'ar');
  });

  const scoreCounts = new Map<number, number>();
  for (const entry of unsorted) {
    scoreCounts.set(entry.totalApprovedPoints, (scoreCounts.get(entry.totalApprovedPoints) ?? 0) + 1);
  }

  let currentRank = 0;
  let lastScore: number | null = null;
  return unsorted.map((entry) => {
    if (lastScore === null || entry.totalApprovedPoints !== lastScore) {
      currentRank += 1;
      lastScore = entry.totalApprovedPoints;
    }
    const tiedCount = scoreCounts.get(entry.totalApprovedPoints) ?? 1;
    return {
      ...entry,
      rank: currentRank,
      isTied: tiedCount > 1,
      tiedCount,
    };
  });
}

export function useChallengeApp() {
  const isSupabaseLive = supabaseClient.isConfigured;

  const [isLoading, setIsLoading] = useState(true);
  const [isSyncing, setIsSyncing] = useState(false);
  const [users, setUsers] = useState<YouthUser[]>(() => localStore.getUsers());
  const [tasks, setTasks] = useState<ChallengeTask[]>(() => localStore.getTasks());
  const [submissions, setSubmissions] = useState<TaskSubmission[]>(() => localStore.getSubmissions());
  const [appConfig, setAppConfig] = useState<AppConfig>(() => localStore.getAppConfig());
  const [activeUserId, setActiveUserId] = useState<string | null>(() => localStore.getActiveUserId());
  // Always show WelcomeScreen on every app launch before Login / Dashboard
  const [hasSeenWelcome, setHasSeenWelcome] = useState<boolean>(false);
  const [reminderSettings, setReminderSettings] = useState<ReminderSettings>(() =>
    localStore.getReminderSettings()
  );

  const [selectedTab, setSelectedTab] = useState<YouthTab>('daily');
  const [isAdminOpen, setIsAdminOpen] = useState(false);
  const [isAdminUnlocked, setIsAdminUnlocked] = useState(false);
  const [lastSyncError, setLastSyncError] = useState<string | null>(null);
  const [toast, setToast] = useState<ToastMessage | null>(null);
  const [dismissedReminderTick, setDismissedReminderTick] = useState(0);
  const [initialReferralCode, setInitialReferralCode] = useState<string>(() => {
    try {
      const params = new URLSearchParams(window.location.search);
      const fromUrl = normalizeReferralDigits(params.get('ref') || '');
      if (fromUrl.length === 5) {
        window.sessionStorage.setItem('tariq_pending_ref_code', fromUrl);
        return fromUrl;
      }
      const saved = normalizeReferralDigits(
        window.sessionStorage.getItem('tariq_pending_ref_code') || ''
      );
      return saved.length === 5 ? saved : '';
    } catch {
      return '';
    }
  });
  const toastTimerRef = useRef<number | null>(null);
  const activeUserIdRef = useRef<string | null>(activeUserId);
  const isAdminUnlockedRef = useRef<boolean>(isAdminUnlocked);
  const attemptedAutoDeleteIdsRef = useRef<Set<string>>(new Set());
  const reminderSettingsRef = useRef<ReminderSettings>(reminderSettings);
  const tasksRef = useRef<ChallengeTask[]>(tasks);
  const submissionsRef = useRef<TaskSubmission[]>(submissions);

  useEffect(() => {
    activeUserIdRef.current = activeUserId;
  }, [activeUserId]);

  useEffect(() => {
    isAdminUnlockedRef.current = isAdminUnlocked;
  }, [isAdminUnlocked]);

  useEffect(() => {
    reminderSettingsRef.current = reminderSettings;
  }, [reminderSettings]);

  useEffect(() => {
    tasksRef.current = tasks;
  }, [tasks]);

  useEffect(() => {
    submissionsRef.current = submissions;
  }, [submissions]);

  const showToast = useCallback((text: string) => {
    if (toastTimerRef.current) window.clearTimeout(toastTimerRef.current);
    setToast({ id: Date.now(), text });
    const durationMs = text.length > 85 ? 5800 : 4200;
    toastTimerRef.current = window.setTimeout(() => {
      setToast(null);
    }, durationMs);
  }, []);

  const syncFromSupabase = useCallback(async (silent = true): Promise<boolean> => {
    if (!supabaseClient.isConfigured) return true;
    try {
      const [remoteTasks, remoteUsers, remoteSubs, remoteConfig] = await Promise.all([
        supabaseClient.fetchTasks(),
        supabaseClient.fetchUsers(),
        supabaseClient.fetchSubmissions(),
        supabaseClient.fetchAppConfig().catch(() => null),
      ]);

      let latestTasks = tasks;
      if (remoteTasks.length > 0) {
        if (remoteTasks.some((t) => t.id === 'task_incarnation_reading')) {
          await supabaseClient.deleteTask('task_incarnation_reading').catch(() => {});
        }
        // Safely deactivate legacy duplicate quiz in Supabase (avoid DELETE CASCADE on historical rows)
        const legacyQuiz = remoteTasks.find((t) => t.id === 'task_weekly_quiz');
        if (legacyQuiz && legacyQuiz.isActive) {
          await supabaseClient.upsertTask({ ...legacyQuiz, isActive: false }).catch(() => {});
        }
        const splitActive = FastCalendar.isFastingMetanoiasSplitActive();
        const cleanedRemoteTasks = remoteTasks.filter(
          (t) => t.id !== 'task_incarnation_reading' && t.id !== 'task_weekly_quiz'
        );
        const remoteIds = new Set(cleanedRemoteTasks.map((t) => t.id));
        const missingAddons = ADDON_WEEKLY_TASKS.filter((t) => !remoteIds.has(t.id));
        const pendingUpserts: ChallengeTask[] = [...missingAddons];
        if (splitActive) {
          if (!remoteIds.has(SPLIT_METANOIAS_TASK.id)) {
            pendingUpserts.push(SPLIT_METANOIAS_TASK);
          }
          const combinedFasting = cleanedRemoteTasks.find(
            (t) =>
              t.id === 'task_fasting_metanoias' &&
              (t.title.includes('ميطان') || t.title.includes('مطان'))
          );
          if (combinedFasting) {
            pendingUpserts.push({
              ...combinedFasting,
              title: SPLIT_FASTING_TASK_TITLE,
              description: SPLIT_FASTING_TASK_DESCRIPTION,
              points: 100,
              iconKey: 'clock',
            });
          }
        }
        if (pendingUpserts.length > 0) {
          await Promise.all(
            pendingUpserts.map((item) => supabaseClient.upsertTask(item).catch(() => {}))
          );
        }
        const mergedTasks = mergeMissingAddonTasks(cleanedRemoteTasks, splitActive);
        latestTasks = mergedTasks;
        setTasks(mergedTasks);
        localStore.saveTasks(mergedTasks);
      }
      // Automatic end-of-Day-10 inactivity cleanup (strictly guarded: active fast window + non-empty users & submissions)
      let effectiveUsers = remoteUsers;
      let effectiveSubs = remoteSubs;
      const newlyArchivedDeleted: DeletedUserRecord[] = [];
      const expiredStatuses = findExpiredInactiveUsers(remoteUsers, remoteSubs).filter(
        (s) => !attemptedAutoDeleteIdsRef.current.has(s.user.id)
      );
      if (expiredStatuses.length > 0) {
        const deletedIds = new Set<string>();
        for (const item of expiredStatuses) {
          attemptedAutoDeleteIdsRef.current.add(item.user.id);
          try {
            await supabaseClient.deleteUser(item.user.id);
            deletedIds.add(item.user.id);
            newlyArchivedDeleted.push(
              buildDeletedUserRecord({
                user: item.user,
                allUsers: remoteUsers,
                allSubmissions: remoteSubs,
                reason: 'auto_inactivity',
                inactivityStatus: item,
              })
            );
          } catch {
            // Transient network error; allow retry on a future session/refresh
            attemptedAutoDeleteIdsRef.current.delete(item.user.id);
          }
        }
        if (deletedIds.size > 0) {
          effectiveUsers = remoteUsers.filter((u) => !deletedIds.has(u.id));
          effectiveSubs = remoteSubs.filter((s) => !deletedIds.has(s.userId));
          const currentUid = activeUserIdRef.current;
          if (currentUid && deletedIds.has(currentUid)) {
            activeUserIdRef.current = null;
            setActiveUserId(null);
            localStore.setActiveUserId(null);
            showToast(
              'تم حذف حسابك تلقائياً لمرور أكثر من 5 أيام متواصلة بدون تفاعل أو إكمال أي مهمة — يمكنك التسجيل من جديد والبدء الآن!'
            );
          } else if (isAdminUnlockedRef.current) {
            showToast(
              `تم حذف ${deletedIds.size} حساب غير نشط تلقائياً لمرور أكثر من 5 أيام بدون تفاعل`
            );
          }
        }
      }

      setUsers(effectiveUsers);
      localStore.saveUsers(effectiveUsers);

      // Automatically evaluate and award any newly eligible +150 referral bonuses (7+ active days)
      let mergedRemoteSubs = effectiveSubs;
      const pendingBonuses = findPendingAutoReferralBonuses(effectiveUsers, effectiveSubs);
      if (pendingBonuses.length > 0) {
        const awarded: TaskSubmission[] = [];
        for (const bonusSub of pendingBonuses) {
          try {
            await supabaseClient.upsertSubmission(bonusSub);
            awarded.push(bonusSub);
          } catch {
            // Skip if concurrent upsert or transient failure; next sync will reconcile
          }
        }
        if (awarded.length > 0) {
          const awardedIds = new Set(awarded.map((a) => a.id));
          mergedRemoteSubs = [...awarded, ...effectiveSubs.filter((s) => !awardedIds.has(s.id))];
        }
      }

      setSubmissions(mergedRemoteSubs);
      localStore.saveSubmissions(mergedRemoteSubs);

      let finalConfig = remoteConfig;
      if (newlyArchivedDeleted.length > 0) {
        const baseConfig = remoteConfig ?? localStore.getAppConfig();
        const mergedDeleted = mergeDeletedUserRecords(
          baseConfig.deletedUsers ?? [],
          newlyArchivedDeleted
        );
        finalConfig = {
          ...baseConfig,
          deletedUsers: mergedDeleted,
        };
        try {
          await supabaseClient.upsertAppConfig(finalConfig);
        } catch {
          // Non-fatal: still persisted locally and will retry on next config write
        }
      }

      if (finalConfig) {
        setAppConfig(finalConfig);
        localStore.saveAppConfig(finalConfig);

        const uid = activeUserIdRef.current;
        const ar = finalConfig.adminReminder;
        const maxAgeMs = 72 * 60 * 60 * 1000;
        if (
          uid &&
          ar &&
          ar.targetUserIds.includes(uid) &&
          Date.now() - ar.sentAt <= maxAgeMs &&
          localStore.getLastNotifiedAdminReminderId(uid) !== ar.id
        ) {
          localStore.markAdminReminderNotified(uid, ar.id);
          const matchedUser = remoteUsers.find((u) => u.id === uid);
          const missing = getUserMissingTaskTitles(
            uid,
            latestTasks,
            remoteSubs,
            undefined,
            ar.selectedTaskIds
          );
          const resolvedMsg = resolvePersonalizedReminderMessage({
            baseMessage: ar.message,
            userFullName: matchedUser?.fullName ?? '',
            scope: ar.scope,
            missingDailyTitles: missing.daily,
            missingWeeklyTitles: missing.weekly,
            includeMissingTasks: Boolean(ar.includeMissingTasks),
          });
          showToast(`🔔 ${ar.title}: ${resolvedMsg}`);
          void showLocalOrSwNotification(ar.title, resolvedMsg, `tariq-admin-reminder-${ar.id}`);
        }
      }

      const approvalNotice = detectNewApprovedPoints(
        activeUserIdRef.current,
        remoteUsers,
        remoteSubs
      );
      if (approvalNotice && reminderSettingsRef.current.pointsApprovalEnabled) {
        showToast(approvalNotice.toastText);
        void showLocalOrSwNotification(
          approvalNotice.title,
          approvalNotice.body,
          approvalNotice.tag
        );
      }

      setLastSyncError(null);
      return true;
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'تعذر الاتصال بالخادم';
      setLastSyncError(msg);
      if (!silent) {
        showToast(`تعذر التحديث: ${msg}`);
      }
      return false;
    }
  }, [showToast]);

  // Initial load + 15s polling + immediate sync when returning to the app
  useEffect(() => {
    let mounted = true;
    (async () => {
      setIsSyncing(true);
      await syncFromSupabase(true);
      if (mounted) {
        setIsSyncing(false);
        setIsLoading(false);
      }
    })();

    if (!supabaseClient.isConfigured) return () => { mounted = false; };
    const interval = window.setInterval(() => {
      void syncFromSupabase(true);
    }, 15000);

    const handleVisibility = () => {
      if (document.visibilityState === 'visible') {
        void syncFromSupabase(true);
      }
    };
    const handleFocus = () => {
      void syncFromSupabase(true);
    };

    document.addEventListener('visibilitychange', handleVisibility);
    window.addEventListener('focus', handleFocus);

    return () => {
      mounted = false;
      window.clearInterval(interval);
      document.removeEventListener('visibilitychange', handleVisibility);
      window.removeEventListener('focus', handleFocus);
    };
  }, [syncFromSupabase]);

  // Scheduled user-time reminders engine (fires ONLY for personal reminders the participant explicitly enabled)
  useEffect(() => {
    if (isLoading) return;

    void syncRemindersToServiceWorker(reminderSettingsRef.current, activeUserIdRef.current);
    if (!activeUserId) return;

    const runCheck = () => {
      void checkAndFireScheduledReminders(
        reminderSettingsRef.current,
        activeUserIdRef.current,
        tasksRef.current,
        submissionsRef.current,
        (fired) => {
          showToast(`${fired.title} — ${fired.body}`);
        }
      );
    };

    runCheck();
    const timer = window.setInterval(runCheck, 30000);
    const onVisible = () => {
      if (document.visibilityState === 'visible') runCheck();
    };
    document.addEventListener('visibilitychange', onVisible);

    return () => {
      window.clearInterval(timer);
      document.removeEventListener('visibilitychange', onVisible);
    };
  }, [isLoading, activeUserId, showToast]);

  const refreshNow = useCallback(async () => {
    setIsSyncing(true);
    const ok = await syncFromSupabase(false);
    setIsSyncing(false);
    if (ok && supabaseClient.isConfigured) {
      showToast('تم تحديث البيانات من Supabase');
    }
  }, [syncFromSupabase, showToast]);

  const activeUser = useMemo(
    () => users.find((u) => u.id === activeUserId) ?? null,
    [users, activeUserId]
  );

  const leaderboard = useMemo(
    () => computeLeaderboard(users, submissions),
    [users, submissions]
  );

  const activeUserRankEntry = useMemo(
    () => (activeUser ? leaderboard.find((e) => e.user.id === activeUser.id) ?? null : null),
    [activeUser, leaderboard]
  );

  const userSubmissions = useMemo(
    () =>
      activeUser
        ? submissions
            .filter((s) => s.userId === activeUser.id && !isReferralLinkSubmission(s))
            .sort((a, b) => b.submittedAt - a.submittedAt)
        : [],
    [activeUser, submissions]
  );

  const referralCodeByUserId = useMemo(
    () => buildReferralCodeMaps(users).codeByUserId,
    [users]
  );

  const activeUserReferralSummary = useMemo(
    () => (activeUser ? getUserReferralSummary(activeUser.id, users, submissions) : null),
    [activeUser, users, submissions]
  );

  const reconcileReferralBonuses = useCallback(
    async (
      currentUsers: YouthUser[],
      currentSubmissions: TaskSubmission[]
    ): Promise<{ nextSubmissions: TaskSubmission[]; awarded: TaskSubmission[] }> => {
      const pendingBonuses = findPendingAutoReferralBonuses(currentUsers, currentSubmissions);
      if (pendingBonuses.length === 0) {
        return { nextSubmissions: currentSubmissions, awarded: [] };
      }
      const awarded: TaskSubmission[] = [];
      for (const bonusSub of pendingBonuses) {
        if (supabaseClient.isConfigured) {
          try {
            await supabaseClient.upsertSubmission(bonusSub);
            awarded.push(bonusSub);
          } catch {
            // transient failure — retry on next sync
          }
        } else {
          awarded.push(bonusSub);
        }
      }
      if (awarded.length === 0) {
        return { nextSubmissions: currentSubmissions, awarded: [] };
      }
      const awardedIds = new Set(awarded.map((a) => a.id));
      const nextSubmissions = [
        ...awarded,
        ...currentSubmissions.filter((s) => !awardedIds.has(s.id)),
      ];
      setSubmissions(nextSubmissions);
      localStore.saveSubmissions(nextSubmissions);
      return { nextSubmissions, awarded };
    },
    []
  );

  const pendingSubmissions = useMemo(() => {
    const isTrialNow = FastCalendar.isTrialMode();
    return submissions
      .filter(
        (s) =>
          s.status === 'pending' &&
          (isTrialNow || FastCalendar.isOfficialSubmission(s))
      )
      .sort((a, b) => a.submittedAt - b.submittedAt);
  }, [submissions]);

  const activeAdminReminder = useMemo<AdminReminderBroadcast | null>(() => {
    void dismissedReminderTick;
    if (!activeUser) return null;
    const ar = appConfig.adminReminder;
    if (!ar) return null;
    const maxAgeMs = 72 * 60 * 60 * 1000;
    if (Date.now() - ar.sentAt > maxAgeMs) return null;
    if (!ar.targetUserIds.includes(activeUser.id)) return null;
    if (localStore.getDismissedAdminReminderId(activeUser.id) === ar.id) return null;
    const missing = getUserMissingTaskTitles(
      activeUser.id,
      tasks,
      submissions,
      undefined,
      ar.selectedTaskIds
    );
    const resolvedMessage = resolvePersonalizedReminderMessage({
      baseMessage: ar.message,
      userFullName: activeUser.fullName,
      scope: ar.scope,
      missingDailyTitles: missing.daily,
      missingWeeklyTitles: missing.weekly,
      includeMissingTasks: Boolean(ar.includeMissingTasks),
    });
    return {
      ...ar,
      message: resolvedMessage,
    };
  }, [activeUser, appConfig.adminReminder, dismissedReminderTick, tasks, submissions]);

  // Also alert locally when user logs in or switches account while an unread admin reminder targets them
  useEffect(() => {
    if (!activeUser || !activeAdminReminder) return;
    if (localStore.getLastNotifiedAdminReminderId(activeUser.id) === activeAdminReminder.id) return;
    localStore.markAdminReminderNotified(activeUser.id, activeAdminReminder.id);
    void showLocalOrSwNotification(
      activeAdminReminder.title,
      activeAdminReminder.message,
      `tariq-admin-reminder-${activeAdminReminder.id}`
    );
  }, [activeUser, activeAdminReminder]);

  const activeUserInactivityStatus = useMemo<UserInactivityStatus | null>(() => {
    if (!activeUser) return null;
    return evaluateUserInactivity(activeUser, submissions);
  }, [activeUser, submissions]);

  // Automatically notify the participant once on Day 4 and once on Day 5 of consecutive inactivity
  useEffect(() => {
    if (!activeUser || !activeUserInactivityStatus) return;
    const { stage } = activeUserInactivityStatus;
    if (stage !== 'warning_day_4' && stage !== 'warning_day_5') return;
    const todayIso = toIsoString(todayFastDate());
    const key = `inactivity_${stage}_${activeUser.id}`;
    if (localStore.hasFiredReminderToday(todayIso, key)) return;
    localStore.markReminderFiredToday(todayIso, key);
    const { title, body } = buildInactivityWarningContent(stage, activeUser.fullName);
    showToast(`${title} — ${body}`);
    void showLocalOrSwNotification(title, body, `tariq-${key}-${todayIso}`);
  }, [activeUser, activeUserInactivityStatus, showToast]);

  const dismissAdminReminder = useCallback(
    (reminderId: string) => {
      if (!activeUser) return;
      localStore.dismissAdminReminder(activeUser.id, reminderId);
      setDismissedReminderTick((t) => t + 1);
    },
    [activeUser]
  );

  const completeWelcome = useCallback(() => {
    setHasSeenWelcome(true);
  }, []);

  const loginOrRegister = useCallback(
    async (fullName: string, pin: string, phone: string, referralCode = '') => {
      const cleanName = fullName.trim();
      const cleanPin = normalizeDigitsToAscii(pin);
      const cleanPhone = normalizeDigitsToAscii(phone);
      const cleanRefCode = normalizeReferralDigits(referralCode);
      const phoneDigits = cleanPhone.replace(/\D/g, '');
      const newPhoneKey = canonicalPhoneKey(cleanPhone);

      if (cleanName.length < 3) {
        showToast('يرجى كتابة الاسم بالكامل (3 أحرف على الأقل)');
        return;
      }
      if (!/^\d{4}$/.test(cleanPin)) {
        showToast('الرقم السري (PIN) يجب أن يتكون من 4 أرقام فقط');
        return;
      }

      setIsSyncing(true);
      let currentUsers = users;
      let currentSubs = submissions;
      if (supabaseClient.isConfigured) {
        try {
          const [remoteUsers, remoteSubs] = await Promise.all([
            supabaseClient.fetchUsers(),
            supabaseClient.fetchSubmissions(),
          ]);
          currentUsers = remoteUsers;
          currentSubs = remoteSubs;
          setUsers(remoteUsers);
          localStore.saveUsers(remoteUsers);
          setSubmissions(remoteSubs);
          localStore.saveSubmissions(remoteSubs);
        } catch {
          // continue with cached users
        }
      }

      const existing = currentUsers.find(
        (u) => u.fullName.trim().toLowerCase() === cleanName.toLowerCase()
      );

      if (existing) {
        const matched = await PinHasher.matches(cleanPin, existing.pinHash);
        if (matched) {
          // If an existing user previously had no phone and just provided a valid unique one, save it
          const phoneTakenByOther =
            Boolean(newPhoneKey) &&
            currentUsers.some(
              (u) => u.id !== existing.id && canonicalPhoneKey(u.phone) === newPhoneKey
            );
          if (
            !existing.phone.trim() &&
            phoneDigits.length >= 8 &&
            cleanPhone.length <= 20 &&
            !phoneTakenByOther
          ) {
            const updatedExisting: YouthUser = { ...existing, phone: cleanPhone };
            if (supabaseClient.isConfigured) {
              try {
                await supabaseClient.upsertUser(updatedExisting);
              } catch {
                // non-blocking backfill
              }
            }
            const nextUsers = currentUsers.map((u) =>
              u.id === existing.id ? updatedExisting : u
            );
            currentUsers = nextUsers;
            setUsers(nextUsers);
            localStore.saveUsers(nextUsers);
          }

          // If existing user provided a valid referral code and has not linked a referrer yet
          let linkedReferrerMsg = '';
          if (cleanRefCode.length === 5) {
            const alreadyLinked = currentSubs.some(
              (s) => s.userId === existing.id && parseReferralLink(s) !== null
            );
            const referrer = findUserByReferralCode(cleanRefCode, currentUsers);
            const isMutual =
              referrer !== null &&
              currentSubs.some((s) => {
                const parsed = parseReferralLink(s);
                return parsed?.inviteeId === referrer.id && parsed?.referrerId === existing.id;
              });
            if (!alreadyLinked && referrer && referrer.id !== existing.id && !isMutual) {
              const joinIso = defaultJoinDateForUser(existing, currentSubs);
              const linkSub = buildReferralLinkSubmission({
                invitee: existing,
                referrer,
                referrerCode: cleanRefCode,
                joinDateIso: joinIso,
              });
              try {
                if (supabaseClient.isConfigured) {
                  await supabaseClient.upsertSubmission(linkSub);
                }
                const nextSubs = [linkSub, ...currentSubs.filter((s) => s.id !== linkSub.id)];
                setSubmissions(nextSubs);
                localStore.saveSubmissions(nextSubs);
                await reconcileReferralBonuses(currentUsers, nextSubs);
                linkedReferrerMsg = ` • تم ربط دعوة ${referrer.fullName} 🎁`;
              } catch {
                // non-blocking
              }
            }
          }

          try {
            window.sessionStorage.removeItem('tariq_pending_ref_code');
          } catch {
            // ignore
          }
          setInitialReferralCode('');
          setIsSyncing(false);
          localStore.setActiveUserId(existing.id);
          activeUserIdRef.current = existing.id;
          setActiveUserId(existing.id);
          showToast(`مرحباً بعودتك يا ${existing.fullName}!${linkedReferrerMsg}`);
          if (supabaseClient.isConfigured) void syncFromSupabase(true);
        } else {
          setIsSyncing(false);
          showToast('الرقم السري غير صحيح لهذا الاسم. تواصل مع الخادم لإعادة تعيينه.');
        }
      } else {
        if (!cleanPhone) {
          setIsSyncing(false);
          showToast('رقم الموبايل / واتساب إلزامي لإتمام الاشتراك');
          return;
        }
        if (phoneDigits.length < 8 || cleanPhone.length > 20) {
          setIsSyncing(false);
          showToast('يرجى إدخال رقم موبايل / واتساب صحيح (8 أرقام على الأقل)');
          return;
        }
        if (newPhoneKey) {
          const phoneOwner = currentUsers.find(
            (u) => canonicalPhoneKey(u.phone) === newPhoneKey
          );
          if (phoneOwner) {
            setIsSyncing(false);
            showToast(
              `رقم الموبايل مسجل بالفعل باسم «${phoneOwner.fullName}». يرجى تسجيل الدخول بنفس الاسم والرقم السري لعدم تكرار الحساب.`
            );
            return;
          }
        }

        // Validate optional referral code for new registration
        let resolvedReferrer: YouthUser | null = null;
        if (cleanRefCode.length > 0) {
          if (cleanRefCode.length !== 5) {
            setIsSyncing(false);
            showToast('كود الدعوة يجب أن يتكون من 5 أرقام فقط (أو اتركه فارغاً)');
            return;
          }
          resolvedReferrer = findUserByReferralCode(cleanRefCode, currentUsers);
          if (!resolvedReferrer) {
            setIsSyncing(false);
            showToast('كود الدعوة غير موجود — تأكد من الرقم من الشخص الذي دعاك أو اتركه فارغاً');
            return;
          }
        }

        const pinHash = await PinHasher.hashPin(cleanPin);
        const now = Date.now();
        const newUser: YouthUser = {
          id: generateUuid(),
          fullName: cleanName,
          phone: cleanPhone,
          pinHash,
          bonusPoints: 0,
          createdAt: now,
        };
        if (supabaseClient.isConfigured) {
          try {
            await supabaseClient.upsertUser(newUser);
          } catch (err) {
            setIsSyncing(false);
            showToast(`تعذر الاتصال بقاعدة البيانات: ${err instanceof Error ? err.message : ''}`);
            return;
          }
        }
        const nextUsers = [...currentUsers, newUser];
        setUsers(nextUsers);
        localStore.saveUsers(nextUsers);

        if (resolvedReferrer) {
          const linkSub = buildReferralLinkSubmission({
            invitee: newUser,
            referrer: resolvedReferrer,
            referrerCode: cleanRefCode,
            joinDateIso: toIsoString(todayFastDate()),
            now,
          });
          try {
            if (supabaseClient.isConfigured) {
              await supabaseClient.upsertSubmission(linkSub);
            }
            const nextSubs = [linkSub, ...currentSubs.filter((s) => s.id !== linkSub.id)];
            setSubmissions(nextSubs);
            localStore.saveSubmissions(nextSubs);
          } catch {
            // User account was created; they can re-link from Profile if offline
          }
        }

        try {
          window.sessionStorage.removeItem('tariq_pending_ref_code');
          if (window.location.search.includes('ref=')) {
            const url = new URL(window.location.href);
            url.searchParams.delete('ref');
            window.history.replaceState({}, '', url.toString());
          }
        } catch {
          // ignore
        }
        setInitialReferralCode('');
        localStore.setActiveUserId(newUser.id);
        activeUserIdRef.current = newUser.id;
        setActiveUserId(newUser.id);
        localStore.saveApprovalSnapshot(newUser.id, {
          seenApprovedIds: [],
          lastBonusPoints: 0,
        });
        setIsSyncing(false);
        showToast(
          resolvedReferrer
            ? `تم تسجيلك بنجاح يا ${cleanName}! وتم ربط دعوتك بـ «${resolvedReferrer.fullName}» 🎁`
            : `تم تسجيلك بنجاح يا ${cleanName}! أهلاً بك في تحدي طريق المزود`
        );
      }
    },
    [users, submissions, showToast, syncFromSupabase, reconcileReferralBonuses]
  );

  const linkReferralCode = useCallback(
    async (
      rawCode: string,
      joinDateIso: string
    ): Promise<{ ok: boolean; message: string }> => {
      if (!activeUser) {
        return { ok: false, message: 'يرجى تسجيل الدخول أولاً.' };
      }
      const cleanCode = normalizeReferralDigits(rawCode);
      if (cleanCode.length !== 5) {
        return { ok: false, message: 'يرجى إدخال كود الدعوة المكوّن من 5 أرقام.' };
      }

      const cleanJoinDate = joinDateIso.trim();
      const todayIso = toIsoString(todayFastDate());
      if (!/^\d{4}-\d{2}-\d{2}$/.test(cleanJoinDate)) {
        return { ok: false, message: 'يرجى اختيار تاريخ الدخول بشكل صحيح.' };
      }
      if (cleanJoinDate > todayIso) {
        return { ok: false, message: 'تاريخ الدخول لا يمكن أن يكون بعد تاريخ اليوم.' };
      }

      let currentUsers = users;
      let currentSubs = submissions;
      if (supabaseClient.isConfigured) {
        try {
          const [remoteUsers, remoteSubs] = await Promise.all([
            supabaseClient.fetchUsers(),
            supabaseClient.fetchSubmissions(),
          ]);
          currentUsers = remoteUsers;
          currentSubs = remoteSubs;
          setUsers(remoteUsers);
          localStore.saveUsers(remoteUsers);
          setSubmissions(remoteSubs);
          localStore.saveSubmissions(remoteSubs);
        } catch {
          // fall back to cached state
        }
      }

      const existingLink = currentSubs.find(
        (s) => s.userId === activeUser.id && parseReferralLink(s) !== null
      );
      if (existingLink) {
        return {
          ok: false,
          message: 'تم ربط حسابك بكود دعوة بالفعل ولا يمكن تغييره إلا من خلال الخادم.',
        };
      }

      const referrer = findUserByReferralCode(cleanCode, currentUsers);
      if (!referrer) {
        return {
          ok: false,
          message: 'كود الدعوة غير موجود — تأكد من الرقم الصحيح من الشخص الذي دعاك.',
        };
      }
      if (referrer.id === activeUser.id) {
        return { ok: false, message: 'لا يمكنك إدخال كود الدعوة الخاص بك لنفسك.' };
      }

      const isMutual = currentSubs.some((s) => {
        const parsed = parseReferralLink(s);
        return parsed?.inviteeId === referrer.id && parsed?.referrerId === activeUser.id;
      });
      if (isMutual) {
        return {
          ok: false,
          message: `لا يمكن الربط المتبادل — «${referrer.fullName}» مسجّل بدعوة منك بالفعل.`,
        };
      }

      const linkSub = buildReferralLinkSubmission({
        invitee: activeUser,
        referrer,
        referrerCode: cleanCode,
        joinDateIso: cleanJoinDate,
      });

      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertSubmission(linkSub);
        } catch (err) {
          return {
            ok: false,
            message: `تعذر حفظ ربط الدعوة على الخادم: ${err instanceof Error ? err.message : ''}`,
          };
        }
      }

      const nextSubs = [linkSub, ...currentSubs.filter((s) => s.id !== linkSub.id)];
      setSubmissions(nextSubs);
      localStore.saveSubmissions(nextSubs);

      const { awarded } = await reconcileReferralBonuses(currentUsers, nextSubs);
      const bonusJustAwarded = awarded.some(
        (b) => b.userId === referrer.id && b.periodKey === `REF_BONUS_${activeUser.id}`
      );
      const activeDays = countActiveDaysForInvitee(activeUser.id, cleanJoinDate, nextSubs);

      try {
        window.sessionStorage.removeItem('tariq_pending_ref_code');
      } catch {
        // ignore
      }
      setInitialReferralCode('');

      const msg = bonusJustAwarded
        ? `تم الربط بدعوة «${referrer.fullName}» وإضافة +${REFERRAL_BONUS_POINTS} نقطة بونص له تلقائياً لإكمالك ${activeDays} أيام نشاط! 🎉`
        : `تم ربط حسابك بدعوة «${referrer.fullName}» بنجاح! أيام نشاطك حالياً ${activeDays}/${REFERRAL_REQUIRED_ACTIVE_DAYS} — عند إكمال 7 أيام تُضاف +${REFERRAL_BONUS_POINTS} نقطة له تلقائياً ✨`;
      showToast(msg);
      return { ok: true, message: msg };
    },
    [activeUser, users, submissions, showToast, reconcileReferralBonuses]
  );

  const adminUnlinkReferral = useCallback(
    async (linkSubmissionId: string) => {
      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.deleteSubmission(linkSubmissionId);
        } catch (err) {
          showToast(`تعذر إلغاء ربط الدعوة: ${err instanceof Error ? err.message : ''}`);
          return;
        }
      }
      const nextSubs = submissions.filter((s) => s.id !== linkSubmissionId);
      setSubmissions(nextSubs);
      localStore.saveSubmissions(nextSubs);
      showToast('تم إلغاء ربط كود الدعوة بنجاح');
    },
    [submissions, showToast]
  );

  const logoutYouth = useCallback(() => {
    localStore.setActiveUserId(null);
    setActiveUserId(null);
    setIsAdminUnlocked(false);
    setIsAdminOpen(false);
    setSelectedTab('daily');
    showToast('تم تسجيل الخروج بنجاح');
  }, [showToast]);

  const updateOwnProfile = useCallback(
    async (
      fullName: string,
      phone: string,
      currentPin: string,
      newPin: string
    ): Promise<{ ok: boolean; message: string }> => {
      const currentUid = activeUserIdRef.current ?? activeUserId;
      if (!currentUid) {
        return { ok: false, message: 'يرجى تسجيل الدخول أولاً.' };
      }

      const cleanName = fullName.trim();
      const cleanPhone = phone
        .trim()
        .replace(/[٠-٩]/g, (d) => String('٠١٢٣٤٥٦٧٨٩'.indexOf(d)))
        .replace(/[۰-۹]/g, (d) => String('۰۱۲۳۴۵۶۷۸۹'.indexOf(d)));
      const cleanCurrentPin = currentPin.trim();
      const cleanNewPin = newPin.trim();

      if (cleanName.length < 3 || cleanName.length > 80) {
        return { ok: false, message: 'الاسم بالكامل يجب أن يكون بين 3 و 80 حرفاً.' };
      }
      const digitsOnly = cleanPhone.replace(/\D/g, '');
      if (digitsOnly.length < 8 || cleanPhone.length > 20) {
        return { ok: false, message: 'يرجى إدخال رقم موبايل / واتساب صحيح (8 أرقام على الأقل).' };
      }

      let latestUsers = users;
      if (supabaseClient.isConfigured) {
        try {
          const remoteUsers = await supabaseClient.fetchUsers();
          latestUsers = remoteUsers;
          setUsers(remoteUsers);
          localStore.saveUsers(remoteUsers);
        } catch {
          // fallback to cached users
        }
      }

      const existing = latestUsers.find((u) => u.id === currentUid);
      if (!existing) {
        return { ok: false, message: 'تعذر العثور على بيانات حسابك حالياً.' };
      }

      const nameConflict = latestUsers.find(
        (u) =>
          u.id !== existing.id &&
          u.fullName.trim().toLowerCase() === cleanName.toLowerCase()
      );
      if (nameConflict) {
        return {
          ok: false,
          message: 'هذا الاسم مسجل لمشارك آخر بالفعل، يرجى اختيار اسم مختلف.',
        };
      }

      const newPhoneKey = canonicalPhoneKey(cleanPhone);
      if (newPhoneKey) {
        const phoneConflict = latestUsers.find(
          (u) => u.id !== existing.id && canonicalPhoneKey(u.phone) === newPhoneKey
        );
        if (phoneConflict) {
          return {
            ok: false,
            message: 'رقم الموبايل مسجل بالفعل لمشارك آخر، يرجى استخدام رقم مختلف.',
          };
        }
      }

      let nextPinHash = existing.pinHash;
      if (cleanNewPin.length > 0) {
        if (!/^\d{4}$/.test(cleanCurrentPin)) {
          return { ok: false, message: 'يرجى إدخال الرقم السري الحالي (4 أرقام).' };
        }
        if (!/^\d{4}$/.test(cleanNewPin)) {
          return { ok: false, message: 'الرقم السري الجديد يجب أن يكون 4 أرقام فقط.' };
        }
        const currentMatches = await PinHasher.matches(cleanCurrentPin, existing.pinHash);
        if (!currentMatches) {
          return { ok: false, message: 'الرقم السري الحالي غير صحيح.' };
        }
        nextPinHash = await PinHasher.hashPin(cleanNewPin);
      }

      // Strictly preserve id, bonusPoints, and createdAt; only update allowed personal fields
      const updated: YouthUser = {
        ...existing,
        fullName: cleanName,
        phone: cleanPhone,
        pinHash: nextPinHash,
      };

      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertUser(updated);
          if (existing.fullName !== cleanName) {
            await supabaseClient.updateSubmissionUserName(existing.id, cleanName);
          }
        } catch (err) {
          return {
            ok: false,
            message: `تعذر حفظ التعديلات على السحابة: ${err instanceof Error ? err.message : ''}`,
          };
        }
      }

      const nextUsers = latestUsers.map((u) => (u.id === existing.id ? updated : u));
      setUsers(nextUsers);
      localStore.saveUsers(nextUsers);
      if (existing.fullName !== cleanName) {
        const nextSubs = submissions.map((s) =>
          s.userId === existing.id ? { ...s, userName: cleanName } : s
        );
        setSubmissions(nextSubs);
        localStore.saveSubmissions(nextSubs);
      }

      const successMsg =
        cleanNewPin.length > 0
          ? 'تم تحديث بياناتك وتغيير الرقم السري بنجاح ✅'
          : 'تم تحديث بيانات حسابك بنجاح ✅';
      showToast(successMsg);
      return { ok: true, message: successMsg };
    },
    [activeUserId, users, submissions, showToast]
  );

  const submitTask = useCallback(
    async (task: ChallengeTask, note: string) => {
      if (!activeUser) return;
      const today = todayFastDate();
      if (FastCalendar.isAfterEnd(today)) {
        showToast('انتهت فترة التحدي يوم 5 يناير 2027 — تم إغلاق تسجيل المهام');
        return;
      }
      if (FastCalendar.isTaskLiturgicallySuspended(task, today)) {
        showToast(FastCalendar.WEEKEND_FASTING_SUSPENDED_NOTICE_AR);
        return;
      }

      const isTrial = FastCalendar.isTrialMode(today);
      const periodKey = FastCalendar.periodKeyForTask(task.frequency, today);
      const existing = submissions.find(
        (s) => s.userId === activeUser.id && s.taskId === task.id && s.periodKey === periodKey
      );

      if (existing && existing.status !== 'rejected') {
        showToast(FastCalendar.lockedTaskNoticeAr(task.frequency, existing.status, today));
        return;
      }

      const submission: TaskSubmission = {
        id: existing?.status === 'rejected' ? existing.id : generateUuid(),
        userId: activeUser.id,
        userName: activeUser.fullName,
        taskId: task.id,
        taskTitle: task.title,
        points: task.points,
        periodKey,
        submissionDate: toIsoString(today),
        note: note.trim(),
        status: 'pending',
        adminNote: '',
        submittedAt: Date.now(),
        reviewedAt: null,
      };

      if (supabaseClient.isConfigured) {
        try {
          if (ADDON_WEEKLY_TASKS.some((a) => a.id === task.id)) {
            await supabaseClient.upsertTask(task).catch(() => {});
          }
          await supabaseClient.upsertSubmission(submission);
        } catch (err) {
          showToast(`تعذر إرسال المشاركة لـ Supabase: ${err instanceof Error ? err.message : ''}`);
          return;
        }
      }

      const nextSubs = [
        submission,
        ...submissions.filter((s) => s.id !== submission.id),
      ];
      setSubmissions(nextSubs);
      localStore.saveSubmissions(nextSubs);

      // Reconcile automatic +150 referral bonus if this completes the 7th active day
      void reconcileReferralBonuses(users, nextSubs);

      showToast(
        isTrial
          ? `تم إرسال «${task.title}» (وضع تجريبي 🧪 — النتيجة الرسمية تبدأ 30/11/2026)`
          : `تم إرسال «${task.title}» للمراجعة ⏳ (+${task.points} نقطة بعد موافقة الخادم)`
      );
    },
    [activeUser, users, submissions, showToast, reconcileReferralBonuses]
  );

  const submitAutoQuizResult = useCallback(
    async (
      weekNumber: number,
      correctCount: number,
      totalItems: number,
      earnedPoints: number,
      preferredTaskId = 'task_weekly_exam_incarnation',
      options?: { attemptNumber?: number; timedOut?: boolean; answersTag?: string }
    ): Promise<boolean> => {
      if (!activeUser) return false;
      const today = todayFastDate();
      if (FastCalendar.isAfterEnd(today)) {
        showToast('انتهت فترة التحدي يوم 5 يناير 2027 — تم إغلاق المسابقات');
        return false;
      }

      const isTrial = FastCalendar.isTrialMode(today);
      const quiz = getAutoWeeklyQuiz(weekNumber);
      const baseMaxAttempts = getMaxQuizAttempts(weekNumber);
      const needsAdminGate = requiresAdminRetryApproval(weekNumber);
      const periodKey = autoQuizPeriodKey(weekNumber, today);

      let existing = findUserAutoQuizSubmission(submissions, activeUser.id, weekNumber, today);
      if (supabaseClient.isConfigured) {
        const localApproval = parseQuizRetryApprovalFromAdminNote(existing?.adminNote);
        if (!existing || !localApproval.approved) {
          try {
            const remoteExisting = await supabaseClient.fetchUserQuizSubmission(
              activeUser.id,
              periodKey
            );
            if (remoteExisting && remoteExisting.status !== 'rejected') {
              existing = remoteExisting;
            }
          } catch {
            // Fall back to in-memory submission if offline
          }
        }
      }

      if (existing && existing.status === 'approved') {
        showToast(`تم اعتماد نتيجتك في هذه المسابقة بالفعل (${existing.points} نقطة) ✅`);
        return false;
      }

      const targetTask =
        tasks.find((t) => t.id === preferredTaskId) ??
        tasks.find((t) => t.id === 'task_weekly_exam_incarnation') ??
        tasks.find((t) => t.id === 'task_weekly_quiz');
      const resolvedTaskId = targetTask?.id ?? 'task_weekly_exam_incarnation';
      const now = Date.now();
      const safePoints = Math.min(Math.max(Math.round(earnedPoints), 0), quiz.maxPoints);

      // Gate strictly on authoritative submission record (NEVER on localStorage attemptsUsed,
      // which was incremented when the participant clicked "Start Attempt")
      const retryApproval = parseQuizRetryApprovalFromAdminNote(existing?.adminNote);
      const retryRequestReason = parseQuizRetryRequestFromNote(existing?.note);
      const prevNoteParsed = parseQuizAttemptsFromNote(existing?.note);
      const subPrevAttempts = existing ? Math.max(1, prevNoteParsed.attemptsUsed) : 0;

      if (needsAdminGate && subPrevAttempts >= 1 && !retryApproval.approved) {
        showToast('إعادة المحاولة غير متاحة إلا بعد موافقة الأدمن وتوضيح سبب الإعادة 🔒');
        return false;
      }
      if (!needsAdminGate && subPrevAttempts >= baseMaxAttempts && !retryApproval.approved) {
        showToast('استنفدت جميع المحاولات المتاحة — تواصل مع الأدمن إذا كنت بحاجة لمحاولة إضافية 🔒');
        return false;
      }

      const approvedMaxTarget = retryApproval.approved
        ? Math.max(retryApproval.grantedAttempt ?? 2, subPrevAttempts + 1)
        : 0;
      const maxAttempts = Math.min(
        MAX_ADMIN_GRANTED_ATTEMPTS,
        Math.max(
          baseMaxAttempts,
          subPrevAttempts + (retryApproval.approved ? 1 : 0),
          approvedMaxTarget
        )
      );

      const attemptNum = Math.min(
        maxAttempts,
        Math.max(subPrevAttempts + 1, options?.attemptNumber ?? 1)
      );

      recordAutoQuizAttemptScore(
        activeUser.id,
        weekNumber,
        safePoints,
        attemptNum,
        today,
        maxAttempts
      );

      const prevScores =
        prevNoteParsed.scores.length > 0
          ? prevNoteParsed.scores
          : existing && subPrevAttempts >= 1
            ? [existing.points]
            : [];
      const combinedScores = [...prevScores, safePoints].slice(-maxAttempts);

      const bestPoints = Math.max(
        existing ? existing.points : 0,
        safePoints,
        ...combinedScores
      );
      const bestCorrect =
        !existing || safePoints >= bestPoints
          ? correctCount
          : Math.round(bestPoints / Math.max(quiz.pointsPerItem, 1));
      const remaining = Math.max(0, maxAttempts - attemptNum);
      const timeoutLabel = options?.timedOut ? ' • انتهى وقت الـ 45 دقيقة وأُرسلت تلقائياً' : '';
      const scoresSummary =
        combinedScores.length > 0 ? ` • المحاولات: [${combinedScores.join('، ')}]` : '';
      const usedAdminExtraAttempt =
        (attemptNum >= 2 && needsAdminGate) ||
        attemptNum > baseMaxAttempts ||
        retryApproval.approved;
      const retryReasonUsed =
        usedAdminExtraAttempt && attemptNum >= 2
          ? retryApproval.reason || retryRequestReason || 'بموافقة الأدمن'
          : null;
      const retryReasonNote = retryReasonUsed
        ? attemptNum <= 2
          ? ` • سبب المحاولة الثانية (بموافقة الأدمن): «${sanitizeQuizReason(retryReasonUsed)}»`
          : ` • سبب المحاولة ${attemptNum} (إضافية بموافقة الأدمن): «${sanitizeQuizReason(retryReasonUsed)}»`
        : '';

      const nextAdminNote =
        retryApproval.approved && attemptNum < maxAttempts
          ? buildRetryApprovalAdminNote(
              retryApproval.reason || retryRequestReason || 'بموافقة الأدمن',
              maxAttempts
            )
          : retryReasonUsed
            ? buildRetryUsedAdminNote(retryReasonUsed, attemptNum)
            : '';

      const prevAnswersTag = extractRawAutoQuizAnswersTag(existing?.note);
      const localDraft = loadAutoQuizDraft(activeUser.id, weekNumber);
      const hasLocalDraftAnswers =
        Object.keys(localDraft.mcqAnswers).length > 0 ||
        Object.keys(localDraft.tfAnswers).length > 0;
      const currentAnswersTag =
        options?.answersTag?.trim() ||
        (hasLocalDraftAnswers ? encodeAutoQuizAnswersTag(quiz, localDraft) : null);
      const shouldUseNewAnswers = !existing || safePoints >= existing.points || !prevAnswersTag;
      const finalAnswersTag = shouldUseNewAnswers
        ? (currentAnswersTag ?? prevAnswersTag)
        : prevAnswersTag;
      const answersSuffix = finalAnswersTag ? ` • ${finalAnswersTag}` : '';

      const submission: TaskSubmission = {
        id: existing?.id ?? generateUuid(),
        userId: activeUser.id,
        userName: activeUser.fullName,
        taskId: resolvedTaskId,
        taskTitle: `${quiz.titleAr} (${bestCorrect}/${totalItems})`,
        points: bestPoints,
        periodKey,
        submissionDate: toIsoString(today),
        note: `المحاولة ${attemptNum}/${maxAttempts} • أعلى نتيجة: ${bestPoints}/${quiz.maxPoints} (${bestCorrect}/${totalItems} صحيح) • هذه المحاولة: ${safePoints} نقطة${scoresSummary}${retryReasonNote}${timeoutLabel} • بانتظار اعتماد الأدمن${answersSuffix}`,
        status: 'pending',
        adminNote: nextAdminNote,
        submittedAt: now,
        reviewedAt: null,
      };

      if (supabaseClient.isConfigured) {
        try {
          if (targetTask && ADDON_WEEKLY_TASKS.some((a) => a.id === targetTask.id)) {
            await supabaseClient.upsertTask(targetTask).catch(() => {});
          }
          await supabaseClient.upsertSubmission(submission);
        } catch (err) {
          showToast(`تعذر حفظ نتيجة المسابقة في Supabase: ${err instanceof Error ? err.message : ''}`);
          return false;
        }
      }

      const nextSubs = [submission, ...submissions.filter((s) => s.id !== submission.id)];
      setSubmissions(nextSubs);
      localStore.saveSubmissions(nextSubs);
      clearAutoQuizDraft(activeUser.id, weekNumber);
      void reconcileReferralBonuses(users, nextSubs);

      const remainText =
        remaining > 0
          ? needsAdminGate && !retryApproval.approved
            ? ' (المحاولة الثانية تتطلب موافقة الأدمن)'
            : ` (متبقي ${remaining} محاولة لتحسين الدرجة)`
          : ` (استُخدمت المحاولات الـ ${maxAttempts})`;
      showToast(
        isTrial
          ? `تم إرسال نتيجتك ${safePoints}/${quiz.maxPoints} (الأعلى: ${bestPoints}) لاعتماد الأدمن ⏳${remainText} (تجريبي 🧪)`
          : `تم إرسال نتيجتك ${safePoints}/${quiz.maxPoints} (الأعلى: ${bestPoints}) لاعتماد الأدمن ⏳${remainText}`
      );
      return true;
    },
    [activeUser, users, submissions, tasks, showToast, reconcileReferralBonuses]
  );

  const requestQuizRetry = useCallback(
    async (
      weekNumber: number,
      reason: string,
      preferredTaskId = 'task_weekly_exam_incarnation'
    ): Promise<boolean> => {
      if (!activeUser) return false;
      const cleanReason = sanitizeQuizReason(reason);
      if (cleanReason.length < 3) {
        showToast('يرجى كتابة سبب واضح لطلب المحاولة الثانية (3 أحرف على الأقل)');
        return false;
      }
      const today = todayFastDate();
      const quiz = getAutoWeeklyQuiz(weekNumber);
      const maxAttempts = getMaxQuizAttempts(weekNumber);
      const periodKey = autoQuizPeriodKey(weekNumber, today);
      const existing = findUserAutoQuizSubmission(submissions, activeUser.id, weekNumber, today);
      if (existing?.status === 'approved') {
        showToast('تم اعتماد نتيجتك في هذه المسابقة بالفعل — تواصل مع الأدمن إذا احتجت إعادة');
        return false;
      }

      const targetTask =
        tasks.find((t) => t.id === preferredTaskId) ??
        tasks.find((t) => t.id === 'task_weekly_exam_incarnation') ??
        tasks.find((t) => t.id === 'task_weekly_quiz');
      const resolvedTaskId = targetTask?.id ?? 'task_weekly_exam_incarnation';
      const now = Date.now();
      const reqTag = buildRetryRequestTag(cleanReason);

      const baseNote = existing?.note
        ? existing.note.replace(/\s*•\s*🔁\s*طلب محاولة ثانية\s*:\s*«[^»]*»/g, '').trim()
        : `المحاولة 1/${maxAttempts} • انقطع الامتحان قبل التسليم (0/${quiz.maxPoints})`;

      const submission: TaskSubmission = existing
        ? {
            ...existing,
            note: `${baseNote} • ${reqTag}`,
            status: 'pending',
            submittedAt: now,
          }
        : {
            id: generateUuid(),
            userId: activeUser.id,
            userName: activeUser.fullName,
            taskId: resolvedTaskId,
            taskTitle: `${quiz.titleAr} (طلب محاولة ثانية)`,
            points: 0,
            periodKey,
            submissionDate: toIsoString(today),
            note: `${baseNote} • ${reqTag}`,
            status: 'pending',
            adminNote: '',
            submittedAt: now,
            reviewedAt: null,
          };

      if (supabaseClient.isConfigured) {
        try {
          if (targetTask && ADDON_WEEKLY_TASKS.some((a) => a.id === targetTask.id)) {
            await supabaseClient.upsertTask(targetTask).catch(() => {});
          }
          await supabaseClient.upsertSubmission(submission);
        } catch (err) {
          showToast(`تعذر إرسال طلب الإعادة للأدمن: ${err instanceof Error ? err.message : ''}`);
          return false;
        }
      }

      const nextSubs = [submission, ...submissions.filter((s) => s.id !== submission.id)];
      setSubmissions(nextSubs);
      localStore.saveSubmissions(nextSubs);
      showToast('تم إرسال طلب المحاولة الثانية للأدمن بنجاح ⏳ — ستُفتح لك فور موافقته');
      return true;
    },
    [activeUser, submissions, tasks, showToast]
  );

  const approveQuizRetry = useCallback(
    async (
      userId: string,
      weekNumber: number,
      reason: string,
      submissionId?: string,
      targetAttempt?: number
    ): Promise<boolean> => {
      const cleanReason = sanitizeQuizReason(reason);
      if (cleanReason.length < 3) {
        showToast('يرجى كتابة سبب السماح بالمحاولة الإضافية (إلزامي للتوثيق)');
        return false;
      }
      const today = todayFastDate();
      const quiz = getAutoWeeklyQuiz(weekNumber);
      const periodKey = autoQuizPeriodKey(weekNumber, today);
      const targetUser = users.find((u) => u.id === userId);
      const existing =
        (submissionId ? submissions.find((s) => s.id === submissionId) : undefined) ??
        submissions.find(
          (s) => s.userId === userId && s.periodKey === periodKey && s.status !== 'rejected'
        ) ??
        submissions.find((s) => s.userId === userId && s.periodKey === periodKey);

      const prevUsed = existing ? Math.max(1, parseQuizAttemptsFromNote(existing.note).attemptsUsed) : 1;
      const grantedAttempt = Math.min(
        20,
        Math.max(targetAttempt ?? prevUsed + 1, prevUsed + 1, 2)
      );

      const targetTask =
        tasks.find((t) => t.id === 'task_weekly_exam_incarnation') ??
        tasks.find((t) => t.id === 'task_weekly_quiz');
      const resolvedTaskId = existing?.taskId ?? targetTask?.id ?? 'task_weekly_exam_incarnation';
      const now = Date.now();
      const approvalNote = buildRetryApprovalAdminNote(cleanReason, grantedAttempt);

      const submission: TaskSubmission = existing
        ? {
            ...existing,
            status: 'pending',
            adminNote: approvalNote,
            reviewedAt: now,
          }
        : {
            id: generateUuid(),
            userId,
            userName: targetUser?.fullName ?? 'مشارك',
            taskId: resolvedTaskId,
            taskTitle: `${quiz.titleAr} (بانتظار المحاولة ${grantedAttempt})`,
            points: 0,
            periodKey,
            submissionDate: toIsoString(today),
            note: `المحاولة 1/${grantedAttempt} • فتح محاولة إضافية بموافقة الأدمن`,
            status: 'pending',
            adminNote: approvalNote,
            submittedAt: now,
            reviewedAt: now,
          };

      if (supabaseClient.isConfigured) {
        try {
          if (targetTask && ADDON_WEEKLY_TASKS.some((a) => a.id === targetTask.id)) {
            await supabaseClient.upsertTask(targetTask).catch(() => {});
          }
          await supabaseClient.upsertSubmission(submission);
        } catch (err) {
          showToast(`تعذر حفظ موافقة المحاولة الإضافية: ${err instanceof Error ? err.message : ''}`);
          return false;
        }
      }

      const nextSubs = [submission, ...submissions.filter((s) => s.id !== submission.id)];
      setSubmissions(nextSubs);
      localStore.saveSubmissions(nextSubs);
      const label =
        grantedAttempt <= 2
          ? 'المحاولة الثانية'
          : `محاولة إضافية (حتى ${grantedAttempt} محاولات)`;
      showToast(`تم فتح ${label} لـ ${submission.userName} (${quiz.titleAr}) 🔓`);
      return true;
    },
    [users, submissions, tasks, showToast]
  );

  const setQuizReviewVisibility = useCallback(
    async (submissionId: string, allowed: boolean): Promise<boolean> => {
      const existing = submissions.find((s) => s.id === submissionId);
      if (!existing) {
        showToast('المشاركة غير موجودة');
        return false;
      }
      if (existing.status !== 'approved') {
        showToast('يجب اعتماد المسابقة أولاً قبل إظهار مراجعة الإجابات للمشترك');
        return false;
      }
      const nextAdminNote = withQuizReviewAllowedInAdminNote(existing.adminNote, allowed);
      const updated: TaskSubmission = {
        ...existing,
        adminNote: nextAdminNote,
      };

      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertSubmission(updated);
        } catch (err) {
          showToast(
            `تعذر تحديث صلاحية مراجعة الإجابات في Supabase: ${err instanceof Error ? err.message : ''}`
          );
          return false;
        }
      }

      const nextSubs = submissions.map((s) => (s.id === submissionId ? updated : s));
      setSubmissions(nextSubs);
      localStore.saveSubmissions(nextSubs);
      showToast(
        allowed
          ? `تم إظهار مراجعة إجابات «${existing.taskTitle}» للمشارك ${existing.userName} 👁️`
          : `تم إخفاء مراجعة إجابات «${existing.taskTitle}» عن المشارك ${existing.userName} 🙈`
      );
      return true;
    },
    [submissions, showToast]
  );

  // Admin actions
  const openAdmin = useCallback(() => setIsAdminOpen(true), []);
  const closeAdmin = useCallback(() => setIsAdminOpen(false), []);
  const lockAdmin = useCallback(() => {
    setIsAdminUnlocked(false);
    setIsAdminOpen(false);
  }, []);

  const unlockAdmin = useCallback(
    async (pin: string): Promise<{ ok: boolean; error?: string }> => {
      const cleanPin = pin.trim();
      if (!cleanPin) {
        return { ok: false, error: 'يرجى إدخال كلمة مرور الأدمن' };
      }

      if (supabaseClient.isConfigured) {
        try {
          const ok = await supabaseClient.verifyAdminPin(cleanPin);
          if (ok) {
            setIsAdminUnlocked(true);
            showToast('أهلاً بك في لوحة تحكم خدام التحدي');
            void refreshNow();
            return { ok: true };
          }
          return { ok: false, error: 'كلمة مرور الأدمن غير صحيحة' };
        } catch (err) {
          const msg = err instanceof Error ? err.message : '';
          if (msg.includes('404')) {
            return {
              ok: false,
              error: 'لم يتم تفعيل كلمة مرور الأدمن في قاعدة البيانات بعد — شغّل كود SQL في Supabase أولاً',
            };
          }
          return { ok: false, error: 'تعذر التحقق من كلمة المرور عبر قاعدة البيانات، حاول مجدداً' };
        }
      }

      const ok = await localStore.verifyAdminPin(cleanPin);
      if (ok) {
        setIsAdminUnlocked(true);
        showToast('أهلاً بك في لوحة تحكم خدام التحدي');
        return { ok: true };
      }
      return { ok: false, error: 'كلمة مرور الأدمن غير صحيحة' };
    },
    [showToast, refreshNow]
  );

  const reviewSubmission = useCallback(
    async (
      submissionId: string,
      approve: boolean,
      adminNote = '',
      overridePoints?: number,
      selectedAttemptNumber?: number
    ) => {
      const existing = submissions.find((s) => s.id === submissionId);
      if (!existing) {
        showToast('المشاركة غير موجودة');
        return;
      }
      const nextPoints =
        approve && typeof overridePoints === 'number' && Number.isFinite(overridePoints)
          ? Math.max(0, Math.round(overridePoints))
          : existing.points;
      const attemptNote =
        approve && selectedAttemptNumber && selectedAttemptNumber >= 1
          ? `تم اعتماد المحاولة ${selectedAttemptNumber} (${nextPoints} نقطة) بواسطة الأدمن ✅`
          : '';
      const updatedTitle =
        approve &&
        typeof overridePoints === 'number' &&
        Number.isFinite(overridePoints) &&
        extractQuizWeekFromPeriodKey(existing.periodKey) !== null
          ? existing.taskTitle.replace(
              /\((?:أعلى نتيجة:\s*)?\d+\/(\d+)\)/,
              (_m, total) => `(${Math.round(nextPoints / 2)}/${total})`
            )
          : existing.taskTitle;
      const wasReviewAllowed = isQuizReviewAllowedFromAdminNote(existing.adminNote);
      const baseAdminNote =
        adminNote.trim() ||
        attemptNote ||
        (approve ? 'أحسنت! ربنا يبارك تعبك' : 'يرجى مراجعة المهمة وإعادة الإرسال');
      const updated: TaskSubmission = {
        ...existing,
        taskTitle: updatedTitle,
        points: nextPoints,
        status: approve ? 'approved' : 'rejected',
        adminNote: withQuizReviewAllowedInAdminNote(baseAdminNote, approve && wasReviewAllowed),
        reviewedAt: Date.now(),
      };

      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertSubmission(updated);
        } catch {
          showToast('تعذر تحديث حالة المشاركة في Supabase');
          return;
        }
      }

      const nextSubs = submissions.map((s) => (s.id === submissionId ? updated : s));
      setSubmissions(nextSubs);
      localStore.saveSubmissions(nextSubs);
      showToast(
        approve
          ? selectedAttemptNumber
            ? `تم اعتماد المحاولة ${selectedAttemptNumber} وإضافة ${updated.points} نقطة ✅`
            : `تم الاعتماد وإضافة ${updated.points} نقطة!`
          : 'تم رفض المشاركة'
      );
    },
    [submissions, showToast]
  );

  const updateSubmissionStatus = useCallback(
    async (
      submissionId: string,
      newStatus: 'approved' | 'pending' | 'rejected',
      adminNote = '',
      overridePoints?: number,
      selectedAttemptNumber?: number
    ) => {
      const existing = submissions.find((s) => s.id === submissionId);
      if (!existing) {
        showToast('المشاركة غير موجودة');
        return;
      }
      const nextPoints =
        newStatus === 'approved' &&
        typeof overridePoints === 'number' &&
        Number.isFinite(overridePoints)
          ? Math.max(0, Math.round(overridePoints))
          : existing.points;
      if (existing.status === newStatus && nextPoints === existing.points) return;

      const attemptNote =
        newStatus === 'approved' && selectedAttemptNumber && selectedAttemptNumber >= 1
          ? `تم اعتماد المحاولة ${selectedAttemptNumber} (${nextPoints} نقطة) بواسطة الأدمن ✅`
          : '';
      const updatedTitle =
        newStatus === 'approved' &&
        typeof overridePoints === 'number' &&
        Number.isFinite(overridePoints) &&
        extractQuizWeekFromPeriodKey(existing.periodKey) !== null
          ? existing.taskTitle.replace(
              /\((?:أعلى نتيجة:\s*)?\d+\/(\d+)\)/,
              (_m, total) => `(${Math.round(nextPoints / 2)}/${total})`
            )
          : existing.taskTitle;

      const wasReviewAllowed = isQuizReviewAllowedFromAdminNote(existing.adminNote);
      const baseAdminNote =
        adminNote.trim() ||
        attemptNote ||
        (newStatus === 'approved'
          ? 'أحسنت! ربنا يبارك تعبك'
          : newStatus === 'pending'
            ? 'تمت إعادة المهمة لحالة قيد المراجعة بواسطة الخادم'
            : 'يرجى مراجعة المهمة وإعادة الإرسال');
      const updated: TaskSubmission = {
        ...existing,
        taskTitle: updatedTitle,
        points: nextPoints,
        status: newStatus,
        adminNote: withQuizReviewAllowedInAdminNote(
          baseAdminNote,
          newStatus === 'approved' && wasReviewAllowed
        ),
        reviewedAt: newStatus === 'pending' ? null : Date.now(),
      };

      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertSubmission(updated);
        } catch {
          showToast('تعذر تحديث حالة المشاركة في Supabase');
          return;
        }
      }

      const nextSubs = submissions.map((s) => (s.id === submissionId ? updated : s));
      setSubmissions(nextSubs);
      localStore.saveSubmissions(nextSubs);

      if (newStatus === 'approved') {
        showToast(
          selectedAttemptNumber
            ? `تم اعتماد المحاولة ${selectedAttemptNumber} لـ «${updated.taskTitle}» (+${updated.points} نقطة) ✅`
            : `تم اعتماد «${updated.taskTitle}» (+${updated.points} نقطة) ✅`
        );
      } else if (newStatus === 'pending') {
        showToast(
          existing.status === 'approved'
            ? `تم إرجاع «${updated.taskTitle}» إلى معلق ⏳ (خُصم ${updated.points} نقطة من المعتمد)`
            : `تم إرجاع «${updated.taskTitle}» إلى معلق ⏳`
        );
      } else {
        showToast(`تم تغيير حالة «${updated.taskTitle}» إلى مرفوض ❌`);
      }
    },
    [submissions, showToast]
  );

  const approveAllPending = useCallback(async () => {
    const now = Date.now();
    if (supabaseClient.isConfigured) {
      try {
        await supabaseClient.approveAllPendingRemote(now);
      } catch {
        showToast('تعذر تنفيذ الموافقة الجماعية على Supabase');
        return;
      }
    }
    const nextSubs = submissions.map((s) =>
      s.status === 'pending'
        ? {
            ...s,
            status: 'approved' as const,
            adminNote: 'تمت الموافقة الجماعية من الخادم',
            reviewedAt: now,
          }
        : s
    );
    setSubmissions(nextSubs);
    localStore.saveSubmissions(nextSubs);
    showToast('تمت الموافقة على جميع الطلبات المعلقة وإضافة النقاط!');
  }, [submissions, showToast]);

  const approveSelectedPending = useCallback(
    async (submissionIds: string[]) => {
      const idSet = new Set(submissionIds);
      const targets = submissions.filter((s) => s.status === 'pending' && idSet.has(s.id));
      if (targets.length === 0) {
        showToast('لم يتم تحديد أي طلبات معلقة للاعتماد');
        return;
      }
      const now = Date.now();
      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.approveSelectedPendingRemote(
            targets.map((t) => t.id),
            now
          );
        } catch {
          showToast('تعذر اعتماد المهام المحددة على Supabase');
          return;
        }
      }
      const approvedIds = new Set(targets.map((t) => t.id));
      const totalPoints = targets.reduce((acc, t) => acc + t.points, 0);
      const nextSubs = submissions.map((s) =>
        approvedIds.has(s.id)
          ? {
              ...s,
              status: 'approved' as const,
              adminNote: 'تمت الموافقة من الخادم',
              reviewedAt: now,
            }
          : s
      );
      setSubmissions(nextSubs);
      localStore.saveSubmissions(nextSubs);
      showToast(`تم اعتماد ${targets.length} مهام بنجاح وإضافة +${totalPoints} نقطة!`);
    },
    [submissions, showToast]
  );

  const adjustUserBonus = useCallback(
    async (userId: string, delta: number, reason: string) => {
      if (delta === 0) {
        showToast('يرجى إدخال عدد نقاط أكبر أو أقل من صفر');
        return;
      }
      const user = users.find((u) => u.id === userId);
      if (!user) {
        showToast('المستخدم غير موجود');
        return;
      }
      const updatedUser: YouthUser = {
        ...user,
        bonusPoints: Math.max(user.bonusPoints + delta, -5000),
      };
      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertUser(updatedUser);
        } catch {
          showToast('تعذر تعديل النقاط على Supabase');
          return;
        }
      }
      const nextUsers = users.map((u) => (u.id === userId ? updatedUser : u));
      setUsers(nextUsers);
      localStore.saveUsers(nextUsers);

      const now = Date.now();
      const noteText =
        reason.trim() ||
        (delta >= 0 ? 'نقاط مكافأة إضافية من الخادم' : 'خصم نقاط من الخادم');
      const adjustmentRecord: TaskSubmission = {
        id: generateUuid(),
        userId: user.id,
        userName: user.fullName,
        taskId: 'task_weekly_exam_incarnation',
        taskTitle:
          delta >= 0 ? `مكافأة من الخادم (+${delta})` : `تعديل نقاط من الخادم (${delta})`,
        points: 0,
        periodKey: `BONUS_${now}`,
        submissionDate: toIsoString(todayFastDate()),
        note: noteText,
        status: 'approved',
        adminNote: `تعديل يدوي بواسطة الخادم (${delta} نقطة)`,
        submittedAt: now,
        reviewedAt: now,
      };
      if (supabaseClient.isConfigured) {
        supabaseClient.upsertSubmission(adjustmentRecord).catch(() => {});
      }
      const nextSubs = [adjustmentRecord, ...submissions];
      setSubmissions(nextSubs);
      localStore.saveSubmissions(nextSubs);
      showToast(`تم تحديث نقاط ${user.fullName} بمقدار ${delta >= 0 ? `+${delta}` : delta} نقطة`);
    },
    [users, submissions, showToast]
  );

  const updateBonusRecord = useCallback(
    async (
      submissionId: string,
      userId: string,
      oldDelta: number,
      newDelta: number,
      newReason: string
    ) => {
      if (newDelta === 0) {
        showToast('يرجى إدخال عدد نقاط أكبر أو أقل من صفر (أو استخدم حذف لإلغاء البونص)');
        return;
      }
      const user = users.find((u) => u.id === userId);
      const existingSub = submissions.find((s) => s.id === submissionId);
      if (!user || !existingSub) {
        showToast('تعذر العثور على سجل البونص أو المشارك');
        return;
      }
      const diff = newDelta - oldDelta;
      const updatedUser: YouthUser = {
        ...user,
        bonusPoints: Math.max(user.bonusPoints + diff, -5000),
      };
      const cleanReason =
        newReason.trim() ||
        (newDelta >= 0 ? 'نقاط مكافأة إضافية من الخادم' : 'خصم نقاط من الخادم');
      const updatedSub: TaskSubmission = {
        ...existingSub,
        taskTitle:
          newDelta >= 0
            ? `مكافأة من الخادم (+${newDelta})`
            : `تعديل نقاط من الخادم (${newDelta})`,
        note: cleanReason,
        adminNote: `تعديل يدوي بواسطة الخادم (${newDelta} نقطة)`,
        reviewedAt: Date.now(),
      };
      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertUser(updatedUser);
          await supabaseClient.upsertSubmission(updatedSub);
        } catch (err) {
          showToast(
            `تعذر تحديث سجل البونص على Supabase: ${err instanceof Error ? err.message : ''}`
          );
          return;
        }
      }
      const nextUsers = users.map((u) => (u.id === userId ? updatedUser : u));
      const nextSubs = submissions.map((s) => (s.id === submissionId ? updatedSub : s));
      setUsers(nextUsers);
      setSubmissions(nextSubs);
      localStore.saveUsers(nextUsers);
      localStore.saveSubmissions(nextSubs);
      showToast(
        `تم تعديل سجل ${user.fullName} إلى ${newDelta >= 0 ? `+${newDelta}` : newDelta} نقطة`
      );
    },
    [users, submissions, showToast]
  );

  const deleteBonusRecord = useCallback(
    async (submissionId: string, userId: string, oldDelta: number) => {
      const user = users.find((u) => u.id === userId);
      const existingSub = submissions.find((s) => s.id === submissionId);
      if (!user || !existingSub) {
        showToast('تعذر العثور على سجل البونص أو المشارك');
        return;
      }
      const updatedUser: YouthUser = {
        ...user,
        bonusPoints: Math.max(user.bonusPoints - oldDelta, -5000),
      };
      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertUser(updatedUser);
          await supabaseClient.deleteSubmission(submissionId);
        } catch (err) {
          showToast(
            `تعذر حذف سجل البونص من Supabase: ${err instanceof Error ? err.message : ''}`
          );
          return;
        }
      }
      const nextUsers = users.map((u) => (u.id === userId ? updatedUser : u));
      const nextSubs = submissions.filter((s) => s.id !== submissionId);
      setUsers(nextUsers);
      setSubmissions(nextSubs);
      localStore.saveUsers(nextUsers);
      localStore.saveSubmissions(nextSubs);
      showToast(
        `تم إلغاء سجل البونص (${oldDelta >= 0 ? `+${oldDelta}` : oldDelta} نقطة) لـ ${user.fullName}`
      );
    },
    [users, submissions, showToast]
  );

  const adminAddUser = useCallback(
    async (fullName: string, phone: string, pin: string, initialBonus: number) => {
      const cleanName = fullName.trim();
      const cleanPin = normalizeDigitsToAscii(pin);
      const cleanPhone = normalizeDigitsToAscii(phone);
      if (cleanName.length < 3) {
        showToast('يرجى إدخال الاسم بالكامل (3 أحرف على الأقل)');
        return;
      }
      if (!/^\d{4}$/.test(cleanPin)) {
        showToast('الرقم السري (PIN) يجب أن يتكون من 4 أرقام');
        return;
      }
      let latestUsers = users;
      if (supabaseClient.isConfigured) {
        try {
          const remoteUsers = await supabaseClient.fetchUsers();
          latestUsers = remoteUsers;
          setUsers(remoteUsers);
          localStore.saveUsers(remoteUsers);
        } catch {
          // continue with cached users
        }
      }
      if (latestUsers.some((u) => u.fullName.trim().toLowerCase() === cleanName.toLowerCase())) {
        showToast('يوجد مشارك مسجل بنفس الاسم بالفعل');
        return;
      }
      const newPhoneKey = canonicalPhoneKey(cleanPhone);
      if (newPhoneKey) {
        const phoneOwner = latestUsers.find(
          (u) => canonicalPhoneKey(u.phone) === newPhoneKey
        );
        if (phoneOwner) {
          showToast(`رقم الموبايل مسجل بالفعل باسم «${phoneOwner.fullName}» لعدم تكرار الحساب`);
          return;
        }
      }
      const pinHash = await PinHasher.hashPin(cleanPin);
      const now = Date.now();
      const newUser: YouthUser = {
        id: generateUuid(),
        fullName: cleanName,
        phone: cleanPhone,
        pinHash,
        bonusPoints: initialBonus,
        createdAt: now,
      };
      const initialBonusRecord: TaskSubmission | null =
        initialBonus !== 0
          ? {
              id: generateUuid(),
              userId: newUser.id,
              userName: newUser.fullName,
              taskId: 'task_weekly_exam_incarnation',
              taskTitle:
                initialBonus >= 0
                  ? `مكافأة من الخادم (+${initialBonus})`
                  : `تعديل نقاط من الخادم (${initialBonus})`,
              points: 0,
              periodKey: `BONUS_${now}`,
              submissionDate: toIsoString(todayFastDate()),
              note: 'نقاط بداية / بونص عند إضافة المشارك',
              status: 'approved',
              adminNote: `تعديل يدوي بواسطة الخادم (${initialBonus} نقطة)`,
              submittedAt: now,
              reviewedAt: now,
            }
          : null;
      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertUser(newUser);
          if (initialBonusRecord) {
            await supabaseClient.upsertSubmission(initialBonusRecord).catch(() => {});
          }
        } catch (err) {
          showToast(`تعذر إضافة المشارك على Supabase: ${err instanceof Error ? err.message : ''}`);
          return;
        }
      }
      const nextUsers = [...latestUsers, newUser];
      setUsers(nextUsers);
      localStore.saveUsers(nextUsers);
      if (initialBonusRecord) {
        const nextSubs = [initialBonusRecord, ...submissions];
        setSubmissions(nextSubs);
        localStore.saveSubmissions(nextSubs);
      }
      showToast(`تمت إضافة «${cleanName}» إلى تحدي طريق المزود بنجاح`);
    },
    [users, submissions, showToast]
  );

  const adminUpdateUser = useCallback(
    async (userId: string, fullName: string, phone: string, newPinOptional: string) => {
      const cleanName = fullName.trim();
      const cleanPhone = normalizeDigitsToAscii(phone);
      const cleanPin = normalizeDigitsToAscii(newPinOptional);
      if (cleanName.length < 3) {
        showToast('الاسم بالكامل يجب أن يكون 3 أحرف على الأقل');
        return;
      }
      if (cleanPin && !/^\d{4}$/.test(cleanPin)) {
        showToast('الرقم السري الجديد يجب أن يكون 4 أرقام');
        return;
      }
      let latestUsers = users;
      if (supabaseClient.isConfigured) {
        try {
          const remoteUsers = await supabaseClient.fetchUsers();
          latestUsers = remoteUsers;
          setUsers(remoteUsers);
          localStore.saveUsers(remoteUsers);
        } catch {
          // continue with cached users
        }
      }
      const existing = latestUsers.find((u) => u.id === userId);
      if (!existing) {
        showToast('المستخدم غير موجود');
        return;
      }
      const newPhoneKey = canonicalPhoneKey(cleanPhone);
      if (newPhoneKey) {
        const phoneOwner = latestUsers.find(
          (u) => u.id !== existing.id && canonicalPhoneKey(u.phone) === newPhoneKey
        );
        if (phoneOwner) {
          showToast(`رقم الموبايل مسجل بالفعل باسم «${phoneOwner.fullName}»`);
          return;
        }
      }
      const updated: YouthUser = {
        ...existing,
        fullName: cleanName,
        phone: cleanPhone,
        pinHash: cleanPin ? await PinHasher.hashPin(cleanPin) : existing.pinHash,
      };
      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertUser(updated);
          if (existing.fullName !== cleanName) {
            await supabaseClient.updateSubmissionUserName(userId, cleanName);
          }
        } catch (err) {
          showToast(`تعذر تحديث البيانات على Supabase: ${err instanceof Error ? err.message : ''}`);
          return;
        }
      }
      const nextUsers = latestUsers.map((u) => (u.id === userId ? updated : u));
      setUsers(nextUsers);
      localStore.saveUsers(nextUsers);
      if (existing.fullName !== cleanName) {
        const nextSubs = submissions.map((s) =>
          s.userId === userId ? { ...s, userName: cleanName } : s
        );
        setSubmissions(nextSubs);
        localStore.saveSubmissions(nextSubs);
      }
      showToast(`تم تحديث بيانات «${cleanName}» بنجاح`);
    },
    [users, submissions, showToast]
  );

  const adminDeleteUser = useCallback(
    async (userId: string) => {
      const existing = users.find((u) => u.id === userId);
      if (!existing) {
        showToast('المستخدم غير موجود');
        return;
      }
      const archiveRecord = buildDeletedUserRecord({
        user: existing,
        allUsers: users,
        allSubmissions: submissions,
        reason: 'admin_manual',
      });
      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.deleteUser(userId);
        } catch (err) {
          showToast(`تعذر حذف المشارك من Supabase: ${err instanceof Error ? err.message : ''}`);
          return;
        }
      }
      const nextUsers = users.filter((u) => u.id !== userId);
      const nextSubs = submissions.filter((s) => s.userId !== userId);
      setUsers(nextUsers);
      setSubmissions(nextSubs);
      localStore.saveUsers(nextUsers);
      localStore.saveSubmissions(nextSubs);
      if (activeUserId === userId) {
        localStore.setActiveUserId(null);
        setActiveUserId(null);
      }

      // Persist deleted participant record into shared app_config archive
      try {
        const latestRemoteConfig = supabaseClient.isConfigured
          ? await supabaseClient.fetchAppConfig().catch(() => null)
          : null;
        const baseConfig = latestRemoteConfig ?? appConfig;
        const nextConfig: AppConfig = {
          ...baseConfig,
          deletedUsers: mergeDeletedUserRecords(baseConfig.deletedUsers ?? [], [archiveRecord]),
        };
        if (supabaseClient.isConfigured) {
          await supabaseClient.upsertAppConfig(nextConfig);
        }
        setAppConfig(nextConfig);
        localStore.saveAppConfig(nextConfig);
      } catch {
        // Still keep record locally even if config archive write transiently fails
        const fallbackConfig: AppConfig = {
          ...appConfig,
          deletedUsers: mergeDeletedUserRecords(appConfig.deletedUsers ?? [], [archiveRecord]),
        };
        setAppConfig(fallbackConfig);
        localStore.saveAppConfig(fallbackConfig);
      }

      showToast(`تم حذف المشارك «${existing.fullName}» وتوثيقه في سجل المحذوفين`);
    },
    [users, submissions, activeUserId, appConfig, showToast]
  );

  const adminRestoreDeletedUser = useCallback(
    async (record: DeletedUserRecord, overridePin?: string): Promise<boolean> => {
      const cleanName = record.fullName.trim();
      const cleanPhone = normalizeDigitsToAscii(record.phone || '');
      const cleanOverridePin = normalizeDigitsToAscii(overridePin || '');
      if (cleanName.length < 2) {
        showToast('بيانات المشترك غير مكتملة للاسترجاع');
        return false;
      }
      if (cleanOverridePin && !/^\d{4}$/.test(cleanOverridePin)) {
        showToast('الرقم السري (PIN) يجب أن يتكون من 4 أرقام');
        return false;
      }

      let latestUsers = users;
      if (supabaseClient.isConfigured) {
        try {
          const remoteUsers = await supabaseClient.fetchUsers();
          latestUsers = remoteUsers;
          setUsers(remoteUsers);
          localStore.saveUsers(remoteUsers);
        } catch {
          // continue with cached users
        }
      }

      const targetUserId = record.userId.trim() || generateUuid();
      if (latestUsers.some((u) => u.id === targetUserId)) {
        showToast(`المشترك «${cleanName}» موجود بالفعل في القائمة النشطة`);
        return false;
      }
      const sameNameOwner = latestUsers.find(
        (u) => u.fullName.trim().toLowerCase() === cleanName.toLowerCase()
      );
      if (sameNameOwner) {
        showToast(`يوجد مشترك نشط بنفس الاسم «${sameNameOwner.fullName}» بالفعل`);
        return false;
      }
      const phoneKey = canonicalPhoneKey(cleanPhone);
      if (phoneKey) {
        const phoneOwner = latestUsers.find(
          (u) => canonicalPhoneKey(u.phone) === phoneKey
        );
        if (phoneOwner) {
          showToast(`رقم الموبايل مسجل بالفعل لحساب نشط باسم «${phoneOwner.fullName}»`);
          return false;
        }
      }

      let resolvedPinHash = '';
      let assignedPinNote = '';
      if (cleanOverridePin) {
        resolvedPinHash = await PinHasher.hashPin(cleanOverridePin);
        assignedPinNote = ` • الرقم السري: ${cleanOverridePin}`;
      } else if (record.pinHash && record.pinHash.trim()) {
        resolvedPinHash = record.pinHash.trim();
      } else {
        const phoneDigits = cleanPhone.replace(/\D/g, '');
        const fallbackPin = phoneDigits.length >= 4 ? phoneDigits.slice(-4) : '1234';
        resolvedPinHash = await PinHasher.hashPin(fallbackPin);
        assignedPinNote = ` • الرقم السري: ${fallbackPin}`;
      }

      const now = Date.now();
      const restoredPoints = Math.round(record.totalApprovedPoints || 0);
      const restoredUser: YouthUser = {
        id: targetUserId,
        fullName: cleanName,
        phone: cleanPhone,
        pinHash: resolvedPinHash,
        bonusPoints: restoredPoints,
        createdAt: record.createdAt > 0 ? record.createdAt : now,
      };

      const restoreSubmission: TaskSubmission = {
        id: generateUuid(),
        userId: restoredUser.id,
        userName: restoredUser.fullName,
        taskId: 'task_weekly_exam_incarnation',
        taskTitle:
          restoredPoints !== 0
            ? `استرجاع رصيد سابق من سجل المحذوفين (${restoredPoints >= 0 ? `+${restoredPoints}` : restoredPoints})`
            : 'استرجاع حساب من سجل المحذوفين',
        points: 0, // Counted in user.bonusPoints so we never double-count
        periodKey: `BONUS_RESTORE_${now}`,
        submissionDate: toIsoString(todayFastDate()),
        note: `تم استرجاع الحساب بنفس الرصيد (${restoredPoints} نقطة) وكود الشير مع منح مهلة 5 أيام جديدة للتفاعل`,
        status: 'approved',
        adminNote:
          restoredPoints !== 0
            ? `استرجاع من سجل المحذوفين (${restoredPoints >= 0 ? `+${restoredPoints}` : restoredPoints} نقطة) مع مهلة 5 أيام جديدة`
            : 'استرجاع من سجل المحذوفين مع مهلة 5 أيام جديدة',
        submittedAt: now,
        reviewedAt: now,
      };

      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertUser(restoredUser);
          await supabaseClient.upsertSubmission(restoreSubmission);
        } catch (err) {
          showToast(
            `تعذر استرجاع المشترك على Supabase: ${err instanceof Error ? err.message : ''}`
          );
          return false;
        }
      }

      attemptedAutoDeleteIdsRef.current.delete(restoredUser.id);
      const nextUsers = [...latestUsers, restoredUser];
      const nextSubs = [restoreSubmission, ...submissions];
      setUsers(nextUsers);
      setSubmissions(nextSubs);
      localStore.saveUsers(nextUsers);
      localStore.saveSubmissions(nextSubs);

      // Remove restored participant from shared deletedUsers archive
      try {
        const latestRemoteConfig = supabaseClient.isConfigured
          ? await supabaseClient.fetchAppConfig().catch(() => null)
          : null;
        const baseConfig = latestRemoteConfig ?? appConfig;
        const remainingDeleted = (baseConfig.deletedUsers ?? []).filter(
          (d) => d.id !== record.id && d.userId !== record.userId
        );
        const nextConfig: AppConfig = {
          ...baseConfig,
          deletedUsers: remainingDeleted,
        };
        if (supabaseClient.isConfigured) {
          await supabaseClient.upsertAppConfig(nextConfig);
        }
        setAppConfig(nextConfig);
        localStore.saveAppConfig(nextConfig);
      } catch {
        const remainingDeleted = (appConfig.deletedUsers ?? []).filter(
          (d) => d.id !== record.id && d.userId !== record.userId
        );
        const fallbackConfig: AppConfig = {
          ...appConfig,
          deletedUsers: remainingDeleted,
        };
        setAppConfig(fallbackConfig);
        localStore.saveAppConfig(fallbackConfig);
      }

      showToast(
        `تم استرجاع «${cleanName}» للسجل برصيد ${restoredPoints} نقطة ومهلة 5 أيام جديدة ✅${assignedPinNote}`
      );
      return true;
    },
    [users, submissions, appConfig, showToast]
  );

  const updateTask = useCallback(
    async (task: ChallengeTask) => {
      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertTask(task);
        } catch {
          showToast('تعذر حفظ المهمة على Supabase');
          return;
        }
      }
      const nextTasks = tasks.map((t) => (t.id === task.id ? task : t));
      setTasks(nextTasks);
      localStore.saveTasks(nextTasks);
      showToast(`تم حفظ تحديثات المهمة «${task.title}»`);
    },
    [tasks, showToast]
  );

  const updateAppConfig = useCallback(
    async (config: AppConfig) => {
      if (config.weeklyQuizUrl.trim() && !UrlValidator.isSafeHttpUrl(config.weeklyQuizUrl)) {
        showToast('رابط المسابقة يجب أن يبدأ بـ https:// أو http://');
        return;
      }
      const preservedConfig: AppConfig = {
        ...config,
        adminReminder: config.adminReminder ?? appConfig.adminReminder ?? null,
        deletedUsers: mergeDeletedUserRecords(
          appConfig.deletedUsers ?? [],
          config.deletedUsers ?? []
        ),
      };
      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertAppConfig(preservedConfig);
        } catch {
          showToast('تعذر حفظ الإعدادات على Supabase');
          return;
        }
      }
      setAppConfig(preservedConfig);
      localStore.saveAppConfig(preservedConfig);
      showToast('تم تحديث المسابقة الأسبوعية وآية اليوم بنجاح');
    },
    [appConfig, showToast]
  );

  const toggleQuizWeek = useCallback(
    async (weekNumber: number, enabled: boolean) => {
      const nextConfig = withToggledQuizWeek(appConfig, weekNumber, enabled);
      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertAppConfig(nextConfig);
        } catch {
          showToast('تعذر حفظ حالة المسابقة على Supabase');
          return;
        }
      }
      setAppConfig(nextConfig);
      localStore.saveAppConfig(nextConfig);
      const quiz = getAutoWeeklyQuiz(weekNumber);
      showToast(
        enabled
          ? `تم تفعيل «${quiz.titleAr}» وظهورها للمشاركين الآن ✅`
          : `تم إيقاف «${quiz.titleAr}» وإخفاؤها عن المشاركين`
      );
    },
    [appConfig, showToast]
  );

  const sendAdminReminder = useCallback(
    async (
      scope: AdminReminderScope,
      targetUserIds: string[],
      title: string,
      message: string,
      includeMissingTasks = false,
      selectedTaskIds?: string[]
    ): Promise<boolean> => {
      const cleanTargets = Array.from(new Set(targetUserIds.map((id) => id.trim()).filter(Boolean)));
      const cleanSelectedTaskIds = Array.isArray(selectedTaskIds)
        ? Array.from(new Set(selectedTaskIds.map((id) => id.trim()).filter(Boolean)))
        : [];
      const cleanMsg = message.trim();
      const cleanTitle = title.trim() || 'تذكير لطيف من خدام تحدي طريق المزود ✨';
      if (cleanTargets.length === 0) {
        showToast('رائع! كل الشباب أتموا هذه المهام بالفعل 🎉');
        return false;
      }
      if (!cleanMsg) {
        showToast('يرجى كتابة رسالة التذكير المشجعة أولاً');
        return false;
      }
      const broadcast: AdminReminderBroadcast = {
        id: generateUuid(),
        scope,
        title: cleanTitle,
        message: cleanMsg,
        targetUserIds: cleanTargets,
        sentAt: Date.now(),
        includeMissingTasks,
        ...(cleanSelectedTaskIds.length > 0 ? { selectedTaskIds: cleanSelectedTaskIds } : {}),
      };
      const nextConfig: AppConfig = {
        ...appConfig,
        adminReminder: broadcast,
      };
      if (supabaseClient.isConfigured) {
        try {
          await supabaseClient.upsertAppConfig(nextConfig);
        } catch {
          showToast('تعذر إرسال التذكير عبر Supabase — حاول مجدداً');
          return false;
        }
      }
      setAppConfig(nextConfig);
      localStore.saveAppConfig(nextConfig);
      showToast(`تم إرسال التذكير المشجع مباشرة إلى ${cleanTargets.length} شاب بنجاح 🔔✨`);
      return true;
    },
    [appConfig, showToast]
  );

  const changeAdminPin = useCallback(
    async (currentPin: string, newPin: string): Promise<boolean> => {
      if (!isAdminUnlocked) {
        showToast('غير مسموح — يجب تسجيل الدخول كأدمن أولاً');
        return false;
      }
      const cleanCurrent = currentPin.trim();
      const cleanNew = newPin.trim();
      if (cleanNew.length < 4) {
        showToast('كلمة المرور الجديدة يجب أن تكون 4 أحرف أو أرقام على الأقل');
        return false;
      }

      if (supabaseClient.isConfigured) {
        try {
          const updated = await supabaseClient.updateAdminPin(cleanCurrent, cleanNew);
          if (!updated) {
            showToast('كلمة المرور الحالية غير صحيحة');
            return false;
          }
          await localStore.updateAdminPin(cleanNew);
          showToast('تم تحديث كلمة مرور الأدمن في قاعدة البيانات بنجاح ✅');
          return true;
        } catch (err) {
          const msg = err instanceof Error ? err.message : '';
          showToast(
            msg.includes('404')
              ? 'يرجى تشغيل كود SQL لتفعيل حفظ كلمة مرور الأدمن في Supabase أولاً'
              : 'تعذر تحديث كلمة المرور في قاعدة البيانات'
          );
          return false;
        }
      }

      const ok = await localStore.verifyAdminPin(cleanCurrent);
      if (!ok) {
        showToast('كلمة المرور الحالية غير صحيحة');
        return false;
      }
      await localStore.updateAdminPin(cleanNew);
      showToast('تم تغيير كلمة مرور الأدمن بنجاح');
      return true;
    },
    [isAdminUnlocked, showToast]
  );

  const exportLeaderboardCsv = useCallback((excludeInactiveZeroPoints = false) => {
    const deletedList = appConfig.deletedUsers ?? [];
    if (leaderboard.length === 0 && submissions.length === 0 && deletedList.length === 0) {
      showToast('لا يوجد مشاركون لتصدير التقرير بعد');
      return;
    }
    try {
      const msg = ExcelExporter.downloadFullAdminExcel({
        leaderboard,
        users,
        tasks,
        submissions,
        appConfig,
        deletedUsers: deletedList,
        excludeInactiveZeroPoints,
      });
      showToast(msg);
    } catch {
      showToast('تعذر تصدير ملف التقرير');
    }
  }, [leaderboard, users, tasks, submissions, appConfig, showToast]);

  const exportDeletedUsersExcel = useCallback(
    (records?: DeletedUserRecord[]) => {
      const target = records ?? appConfig.deletedUsers ?? [];
      if (target.length === 0) {
        showToast('لا يوجد مشتركين محذوفين لتصديرهم حالياً');
        return;
      }
      try {
        const msg = ExcelExporter.downloadDeletedUsersExcel(target);
        showToast(msg);
      } catch {
        showToast('تعذر تصدير سجل المحذوفين');
      }
    },
    [appConfig.deletedUsers, showToast]
  );

  const updateReminders = useCallback(
    (nextSettings: ReminderSettings) => {
      const prev = reminderSettingsRef.current;
      const todayIso = toIsoString(todayFastDate());
      const now = new Date();
      const nowMinutes = now.getHours() * 60 + now.getMinutes();

      let normalized = { ...nextSettings };
      if (normalized.bibleBookId !== prev.bibleBookId) {
        normalized.bibleStartDateIso = todayIso;
        localStore.clearFiredReminderToday(todayIso, 'bible_chapter');
      } else if (!normalized.bibleStartDateIso) {
        normalized.bibleStartDateIso = todayIso;
      }

      // If user moves any reminder to a future time today, allow it to fire at the newly chosen time
      const clearIfMovedAhead = (
        key: string,
        prevH: number,
        prevM: number,
        nextH: number,
        nextM: number
      ) => {
        if (nextH !== prevH || nextM !== prevM) {
          const target = nextH * 60 + nextM;
          if (target > nowMinutes) {
            localStore.clearFiredReminderToday(todayIso, key);
          }
        }
      };

      clearIfMovedAhead(
        'bible_chapter',
        prev.bibleReadingHour,
        prev.bibleReadingMinute,
        normalized.bibleReadingHour,
        normalized.bibleReadingMinute
      );
      clearIfMovedAhead(
        'daily_tasks',
        prev.dailyTasksReminderHour,
        prev.dailyTasksReminderMinute,
        normalized.dailyTasksReminderHour,
        normalized.dailyTasksReminderMinute
      );
      clearIfMovedAhead(
        'morning_prayer',
        prev.morningPrayerHour,
        prev.morningPrayerMinute,
        normalized.morningPrayerHour,
        normalized.morningPrayerMinute
      );
      clearIfMovedAhead(
        'night_prayer',
        prev.nightPrayerHour,
        prev.nightPrayerMinute,
        normalized.nightPrayerHour,
        normalized.nightPrayerMinute
      );
      clearIfMovedAhead(
        'daily_encouragement',
        prev.dailyEncouragementHour,
        prev.dailyEncouragementMinute,
        normalized.dailyEncouragementHour,
        normalized.dailyEncouragementMinute
      );
      clearIfMovedAhead(
        'liturgy',
        prev.liturgyHour,
        prev.liturgyMinute,
        normalized.liturgyHour,
        normalized.liturgyMinute
      );
      clearIfMovedAhead(
        'meeting',
        prev.meetingHour,
        prev.meetingMinute,
        normalized.meetingHour,
        normalized.meetingMinute
      );

      setReminderSettings(normalized);
      reminderSettingsRef.current = normalized;
      localStore.saveReminderSettings(normalized);
      void syncRemindersToServiceWorker(normalized, activeUserIdRef.current);
      showToast('تم حفظ مواعيد الإشعارات وورد الكتاب المقدس ✅');
    },
    [showToast]
  );

  const sendTestBibleReminder = useCallback(async () => {
    const reading = getTodayBibleReading(
      reminderSettingsRef.current.bibleBookId,
      reminderSettingsRef.current.bibleStartDateIso
    );
    const { title, body } = formatBibleReminderNotification(reading);
    await requestBrowserNotificationPermission();
    const sent = await showLocalOrSwNotification(title, body, 'tariq-test-bible');
    if (sent) {
      showToast(`تم إرسال إشعار ورد اليوم (${reading.bookNameAr} - إصحاح ${reading.chapterNumber})`);
      return;
    }
    showToast(`${title}: ${body}`);
  }, [showToast]);

  const sendTestEncouragement = useCallback(async () => {
    const devotion = getTodayAutoDevotion();
    const title = `آية اليوم • ${devotion.verseRef} ✨`;
    const body = `${devotion.verseText} — ${devotion.fatherQuote} (${devotion.fatherName})`;

    await requestBrowserNotificationPermission();
    const sent = await showLocalOrSwNotification(title, body, 'tariq-test-encouragement');
    if (sent) {
      showToast('تم إرسال إشعار آية اليوم وقول الآباء الآن!');
      return;
    }
    showToast(`${title}: ${devotion.verseText}`);
  }, [showToast]);

  const testSupabaseConnection = useCallback(async () => {
    const res = await supabaseClient.testConnection();
    if (res.ok) {
      setLastSyncError(null);
      await syncFromSupabase(true);
    } else {
      setLastSyncError(res.message);
    }
    showToast(res.message);
    return res;
  }, [showToast, syncFromSupabase]);

  return {
    isLoading,
    isSyncing,
    isSupabaseLive,
    supabaseHost: supabaseClient.projectHost,
    lastSyncError,
    activeUser,
    allUsers: users,
    allTasks: tasks,
    allSubmissions: submissions,
    userSubmissions,
    pendingSubmissions,
    leaderboard,
    activeUserRankEntry,
    initialReferralCode,
    referralCodeByUserId,
    activeUserReferralSummary,
    activeUserInactivityStatus,
    appConfig,
    activeAdminReminder,
    reminderSettings,
    selectedTab,
    isAdminOpen,
    isAdminUnlocked,
    hasSeenWelcome,
    toast,
    showToast,
    setSelectedTab,
    completeWelcome,
    refreshNow,
    loginOrRegister,
    linkReferralCode,
    adminUnlinkReferral,
    logoutYouth,
    updateOwnProfile,
    submitTask,
    submitAutoQuizResult,
    requestQuizRetry,
    approveQuizRetry,
    setQuizReviewVisibility,
    openAdmin,
    closeAdmin,
    unlockAdmin,
    lockAdmin,
    reviewSubmission,
    updateSubmissionStatus,
    approveAllPending,
    approveSelectedPending,
    adjustUserBonus,
    updateBonusRecord,
    deleteBonusRecord,
    adminAddUser,
    adminUpdateUser,
    adminDeleteUser,
    adminRestoreDeletedUser,
    updateTask,
    updateAppConfig,
    toggleQuizWeek,
    sendAdminReminder,
    dismissAdminReminder,
    changeAdminPin,
    exportLeaderboardCsv,
    exportDeletedUsersExcel,
    deletedUsers: appConfig.deletedUsers ?? [],
    updateReminders,
    sendTestBibleReminder,
    sendTestEncouragement,
    testSupabaseConnection,
  };
}
