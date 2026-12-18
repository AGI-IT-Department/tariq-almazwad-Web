import React, { useMemo, useState } from 'react';
import {
  BellRing,
  Check,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  MessageCircle,
  Send,
  SkipForward,
  Smartphone,
  Sparkles,
  Users,
  X,
} from 'lucide-react';
import {
  type AdminReminderBroadcast,
  type AdminReminderScope,
  type ChallengeTask,
  type TaskSubmission,
  type YouthUser,
} from '../types';
import { FastCalendar, formatTimestampArabic, todayFastDate } from '../lib/fastCalendar';
import { resolvePersonalizedReminderMessage } from '../lib/readingPlan';
import { normalizeWhatsAppPhone, openWhatsAppChat } from '../lib/securityAndExport';

interface AdminReminderModalProps {
  allUsers: YouthUser[];
  allTasks: ChallengeTask[];
  allSubmissions: TaskSubmission[];
  lastReminder?: AdminReminderBroadcast | null;
  onSend: (
    scope: AdminReminderScope,
    targetUserIds: string[],
    title: string,
    message: string,
    includeMissingTasks?: boolean,
    selectedTaskIds?: string[]
  ) => Promise<boolean>;
  onClose: () => void;
}

type MissingFilterMode = 'partial_missing' | 'zero_sent' | 'never_participated';
type WhatsAppItemStatus = 'pending' | 'sent' | 'no_whatsapp';

interface MissingYouthInfo {
  user: YouthUser;
  normalizedPhone: string | null;
  hasEverParticipated: boolean;
  missingDailyCount: number;
  totalDailyCount: number;
  missingDailyTitles: string[];
  missingWeeklyCount: number;
  totalWeeklyCount: number;
  missingWeeklyTitles: string[];
}

const DEFAULT_TITLES: Record<AdminReminderScope, string> = {
  daily: 'تذكير لطيف بمهام اليوم ✨',
  weekly: 'تذكير لطيف بالمهام الأسبوعية ⛪',
  both: 'وحشتنا مشاركتك في طريق المزود 💛',
};

const DEFAULT_MESSAGES: Record<AdminReminderScope, string> = {
  daily:
    'سلام ونعمة يا بطل ✨ وحشتنا مشاركتك اليوم في «تحدي طريق المزود»! ما تنساش تسجّل مهامك اليومية قبل نهاية اليوم — كل خطوة صغيرة تقربك للمزود 💛',
  weekly:
    'سلام ونعمة ✨ تذكير لطيف بمهام الأسبوع الحالي في «تحدي طريق المزود» (القداس، تسبحة كيهك، الاجتماع، قراءة كتاب تجسد الكلمة والمسابقة). ربنا يبارك جهادك ويفرح قلبك! ⛪💛',
  both:
    'سلام ونعمة يا بطل ✨ مفتقدين وجودك معنا في «تحدي طريق المزود»! لسه قدامك فرصة تسجّل مهامك اليومية والأسبوعية وتكمل رحلتك للمزود بفرح 💛🌟',
};

const PARTIAL_DEFAULT_TITLES: Record<AdminReminderScope, string> = {
  daily: 'عاش يا بطل! كمّل باقي مهام اليوم ✨',
  weekly: 'عاش يا بطل! كمّل باقي مهام الأسبوع ⛪',
  both: 'عاش يا بطل! كمّل باقي مهامك في طريق المزود ✨',
};

const PARTIAL_DEFAULT_MESSAGES: Record<AdminReminderScope, string> = {
  daily:
    'سلام ونعمة يا بطل ✨ عاش على المهام اللي سجّلتها النهارده في «تحدي طريق المزود»! باقيلك مهام بسيطة وتكمّل يومك بالكامل — شد حيلك قبل نهاية اليوم 💛',
  weekly:
    'سلام ونعمة يا بطل ⛪ فخورين بالمهام اللي أنجزتها هذا الأسبوع في «تحدي طريق المزود»! باقيلك مهام بسيطة وتكمّل أسبوعك بالكامل — ربنا معاك 💛',
  both:
    'سلام ونعمة يا بطل ✨ فخورين بمجهودك في «تحدي طريق المزود»! باقيلك مهام بسيطة وتكمّل يومك وأسبوعك بالكامل — كل خطوة تقربك للمزود 💛',
};

const NEVER_PARTICIPATED_TITLE = 'وحشتنا جداً في طريق المزود 💛';
const NEVER_PARTICIPATED_MESSAGE =
  'سلام ونعمة يا بطل ✨ وحشتنا جداً في «تحدي طريق المزود»! لاحظنا إنك اشتركت معنا ولسه ما بدأتش تسجّل مهامك — ابدأ النهارده ولو بمهمة واحدة بسيطة وربنا يبارك جهادك ويفرح قلبك 💛⛪';

function getDefaultCopyForFilter(
  targetScope: AdminReminderScope,
  mode: MissingFilterMode
): { title: string; message: string } {
  if (mode === 'partial_missing') {
    return {
      title: PARTIAL_DEFAULT_TITLES[targetScope],
      message: PARTIAL_DEFAULT_MESSAGES[targetScope],
    };
  }
  if (mode === 'never_participated') {
    return {
      title: NEVER_PARTICIPATED_TITLE,
      message: NEVER_PARTICIPATED_MESSAGE,
    };
  }
  return {
    title: DEFAULT_TITLES[targetScope],
    message: DEFAULT_MESSAGES[targetScope],
  };
}

const QUICK_PRESETS: Array<{ label: string; title: string; message: string }> = [
  {
    label: 'تشجيع لطيف 💛',
    title: 'رسالة تشجيع من خدام التحدي 💛',
    message:
      'سلام ونعمة يا بطل 💛 ربنا يفرح قلبك ويقويك! ما تنساش تسجّل إنجازاتك الروحية النهارده في «طريق المزود» — فخورين بجهادك!',
  },
  {
    label: 'تذكير مسائي 🌙',
    title: 'تذكير مسائي قبل نهاية اليوم 🌙',
    message:
      'مساء الخير والنعمة 🌙 قبل ما اليوم يخلص، خُد دقيقتين وسجّل مهامك اليومية في «تحدي طريق المزود» علشان تحافظ على استمراريتك الروحية ✨',
  },
  {
    label: 'تحفيز أسبوعي ⛪',
    title: 'تذكير بالمهام الأسبوعية ⛪',
    message:
      'سلام ونعمة ⛪ فاضل وقت قليل على نهاية الأسبوع! شجّع نفسك وكمّل مهامك الأسبوعية (القداس، تسبحة كيهك، كتاب تجسد الكلمة والمسابقة) — ربنا معاك! 🌟',
  },
];

const MISSING_BY_NAME_TITLES: Record<AdminReminderScope, string> = {
  daily: 'باقي لك مهام بسيطة اليوم ✨',
  weekly: 'باقي لك مهام أسبوعية بسيطة ⛪',
  both: 'باقي لك مهام بسيطة في طريق المزود ✨',
};

const MISSING_BY_NAME_MESSAGES: Record<AdminReminderScope, string> = {
  daily:
    'سلام ونعمة يا {الاسم} ✨ فخورين بمجهودك في «تحدي طريق المزود»!\nباقي لك النهارده بس:\n{المهام_الناقصة}\nشد حيلك وكمّلهم قبل نهاية اليوم — ربنا يفرح قلبك 💛',
  weekly:
    'سلام ونعمة يا {الاسم} ⛪ فخورين بجهادك في «تحدي طريق المزود»!\nباقي لك هذا الأسبوع بس:\n{المهام_الناقصة}\nشجّع نفسك وكمّلهم قبل نهاية الأسبوع — ربنا معاك 💛',
  both:
    'سلام ونعمة يا {الاسم} ✨ وحشتنا تكملتك في «تحدي طريق المزود»!\nباقي لك دلوقتي:\n{المهام_الناقصة}\nكمّل الباقي وسجّله على التطبيق — كل خطوة تقربك للمزود 💛',
};

function compactReminderTaskLabel(task: ChallengeTask): string {
  switch (task.id) {
    case 'task_daily_bible':
      return 'الإنجيل اليومي';
    case 'task_agpeya':
      return 'صلاة الأجبية';
    case 'task_jesus_prayer':
      return 'صلاة يسوع';
    case 'task_fasting_metanoias':
      return task.title.includes('الميطانيات') || task.title.includes('المطانيات')
        ? 'الصوم والميطانيات'
        : 'الصوم الانقطاعي';
    case 'task_metanoias':
      return 'المطانيات';
    case 'task_liturgy':
      return 'القداس والتناول';
    case 'task_kiahk_tasbeha':
      return 'تسبحة كيهك';
    case 'task_meeting':
      return 'الاجتماع';
    case 'task_book_reading':
      return 'كتاب تجسد الكلمة';
    case 'task_weekly_quiz':
      return 'المسابقة الأسبوعية';
    default:
      return task.title;
  }
}

export const AdminReminderModal: React.FC<AdminReminderModalProps> = ({
  allUsers,
  allTasks,
  allSubmissions,
  lastReminder,
  onSend,
  onClose,
}) => {
  const [scope, setScope] = useState<AdminReminderScope>('daily');
  const [filterMode, setFilterMode] = useState<MissingFilterMode>('partial_missing');
  // null means all active tasks of that frequency are selected
  const [selectedDailyIds, setSelectedDailyIds] = useState<string[] | null>(null);
  const [selectedWeeklyIds, setSelectedWeeklyIds] = useState<string[] | null>(null);
  const [title, setTitle] = useState<string>(PARTIAL_DEFAULT_TITLES.daily);
  const [message, setMessage] = useState<string>(PARTIAL_DEFAULT_MESSAGES.daily);
  const [hasCustomMessage, setHasCustomMessage] = useState(false);
  const [includeMissingTasks, setIncludeMissingTasks] = useState(false);
  const [missingPresetActive, setMissingPresetActive] = useState(false);
  const [sendInApp, setSendInApp] = useState(true);
  const [sendWhatsApp, setSendWhatsApp] = useState(true);
  const [showRecipients, setShowRecipients] = useState(false);
  const [sending, setSending] = useState(false);

  // Post-broadcast Personal WhatsApp sequential queue state
  const [waQueueTargets, setWaQueueTargets] = useState<MissingYouthInfo[] | null>(null);
  const [waSentToApp, setWaSentToApp] = useState(false);
  const [waAppOnlyCount, setWaAppOnlyCount] = useState(0);
  const [waTotalAppSent, setWaTotalAppSent] = useState(0);
  const [waSnapshotMessage, setWaSnapshotMessage] = useState('');
  const [waSnapshotScope, setWaSnapshotScope] = useState<AdminReminderScope>('daily');
  const [waSnapshotIncludeMissing, setWaSnapshotIncludeMissing] = useState(false);
  const [waStatuses, setWaStatuses] = useState<Record<string, WhatsAppItemStatus>>({});

  const today = useMemo(() => todayFastDate(), []);
  const isTrialNow = useMemo(() => FastCalendar.isTrialMode(today), [today]);
  const currentWeek = useMemo(() => FastCalendar.weekIndexForDate(today), [today]);
  const dailyPeriodKey = useMemo(() => FastCalendar.periodKeyForTask('daily', today), [today]);
  const weeklyPeriodKey = useMemo(() => FastCalendar.periodKeyForTask('weekly', today), [today]);

  const activeDailyTasks = useMemo(
    () =>
      allTasks
        .filter(
          (t) =>
            t.isActive &&
            t.frequency === 'daily' &&
            FastCalendar.isTaskVisibleOnDate(t, today) &&
            !FastCalendar.isTaskLiturgicallySuspended(t, today)
        )
        .sort((a, b) => a.sortOrder - b.sortOrder),
    [allTasks, today]
  );
  const activeWeeklyTasks = useMemo(
    () =>
      allTasks
        .filter(
          (t) =>
            t.isActive &&
            t.frequency === 'weekly' &&
            FastCalendar.isTaskVisibleOnDate(t, today) &&
            !(
              !isTrialNow &&
              currentWeek === 1 &&
              (t.id === 'task_kiahk_tasbeha' || t.title.includes('كيهك'))
            )
        )
        .sort((a, b) => a.sortOrder - b.sortOrder),
    [allTasks, today, isTrialNow, currentWeek]
  );

  const effectiveSelectedDailyIds = useMemo(() => {
    const validIds = new Set(activeDailyTasks.map((t) => t.id));
    if (selectedDailyIds === null) return activeDailyTasks.map((t) => t.id);
    return selectedDailyIds.filter((id) => validIds.has(id));
  }, [activeDailyTasks, selectedDailyIds]);

  const effectiveSelectedWeeklyIds = useMemo(() => {
    const validIds = new Set(activeWeeklyTasks.map((t) => t.id));
    if (selectedWeeklyIds === null) return activeWeeklyTasks.map((t) => t.id);
    return selectedWeeklyIds.filter((id) => validIds.has(id));
  }, [activeWeeklyTasks, selectedWeeklyIds]);

  const selectedDailyTasks = useMemo(() => {
    const idSet = new Set(effectiveSelectedDailyIds);
    return activeDailyTasks.filter((t) => idSet.has(t.id));
  }, [activeDailyTasks, effectiveSelectedDailyIds]);

  const selectedWeeklyTasks = useMemo(() => {
    const idSet = new Set(effectiveSelectedWeeklyIds);
    return activeWeeklyTasks.filter((t) => idSet.has(t.id));
  }, [activeWeeklyTasks, effectiveSelectedWeeklyIds]);

  const youthMissingMap = useMemo<MissingYouthInfo[]>(() => {
    const dailySubmittedByUser = new Map<string, Set<string>>();
    const weeklySubmittedByUser = new Map<string, Set<string>>();
    const everSubmittedUserIds = new Set<string>();
    const selectedDailyIdSet = new Set(selectedDailyTasks.map((t) => t.id));
    const selectedWeeklyIdSet = new Set(selectedWeeklyTasks.map((t) => t.id));

    allSubmissions.forEach((s) => {
      const pk = s.periodKey || '';
      if (
        s.status === 'rejected' ||
        pk.startsWith('BONUS_') ||
        pk === 'REF_LINK' ||
        pk.startsWith('REF_BONUS_')
      ) {
        return;
      }
      if (isTrialNow || FastCalendar.isOfficialSubmission(s)) {
        everSubmittedUserIds.add(s.userId);
      }
      if (selectedDailyIdSet.has(s.taskId) && s.periodKey === dailyPeriodKey) {
        const set = dailySubmittedByUser.get(s.userId) ?? new Set<string>();
        set.add(s.taskId);
        dailySubmittedByUser.set(s.userId, set);
      } else if (selectedWeeklyIdSet.has(s.taskId) && s.periodKey === weeklyPeriodKey) {
        const set = weeklySubmittedByUser.get(s.userId) ?? new Set<string>();
        set.add(s.taskId);
        weeklySubmittedByUser.set(s.userId, set);
      }
    });

    return allUsers
      .map((user) => {
        const doneDailySet = dailySubmittedByUser.get(user.id) ?? new Set<string>();
        const doneWeeklySet = weeklySubmittedByUser.get(user.id) ?? new Set<string>();
        const missingDailyTitles = selectedDailyTasks
          .filter((t) => !doneDailySet.has(t.id))
          .map((t) => t.title);
        const missingWeeklyTitles = selectedWeeklyTasks
          .filter((t) => !doneWeeklySet.has(t.id))
          .map((t) => t.title);
        const hasEverParticipated = everSubmittedUserIds.has(user.id) || user.bonusPoints > 0;
        return {
          user,
          normalizedPhone: normalizeWhatsAppPhone(user.phone),
          hasEverParticipated,
          missingDailyCount: missingDailyTitles.length,
          totalDailyCount: selectedDailyTasks.length,
          missingDailyTitles,
          missingWeeklyCount: missingWeeklyTitles.length,
          totalWeeklyCount: selectedWeeklyTasks.length,
          missingWeeklyTitles,
        };
      })
      .sort((a, b) => a.user.fullName.localeCompare(b.user.fullName, 'ar'));
  }, [allUsers, selectedDailyTasks, selectedWeeklyTasks, allSubmissions, dailyPeriodKey, weeklyPeriodKey, isTrialNow]);

  const computeTargetsForScope = (
    targetScope: AdminReminderScope,
    mode: MissingFilterMode
  ): MissingYouthInfo[] => {
    return youthMissingMap.filter((info) => {
      const total =
        targetScope === 'daily'
          ? info.totalDailyCount
          : targetScope === 'weekly'
            ? info.totalWeeklyCount
            : info.totalDailyCount + info.totalWeeklyCount;
      const missing =
        targetScope === 'daily'
          ? info.missingDailyCount
          : targetScope === 'weekly'
            ? info.missingWeeklyCount
            : info.missingDailyCount + info.missingWeeklyCount;
      if (total <= 0) return false;
      const done = total - missing;

      if (mode === 'partial_missing') {
        // Only youth who sent >= 1 task in this scope AND still have remaining tasks
        return done > 0 && missing > 0;
      }
      if (mode === 'zero_sent') {
        // Active participants who sent 0 in this scope (excludes never-participated users)
        return done === 0 && info.hasEverParticipated;
      }
      // Registered users who have never sent any task since the challenge started
      return done === 0 && !info.hasEverParticipated;
    });
  };

  const dailyTargets = useMemo(
    () => computeTargetsForScope('daily', filterMode),
    [youthMissingMap, filterMode]
  );
  const weeklyTargets = useMemo(
    () => computeTargetsForScope('weekly', filterMode),
    [youthMissingMap, filterMode]
  );
  const bothTargets = useMemo(
    () => computeTargetsForScope('both', filterMode),
    [youthMissingMap, filterMode]
  );

  const partialCountForScope = useMemo(
    () => computeTargetsForScope(scope, 'partial_missing').length,
    [youthMissingMap, scope]
  );
  const zeroSentCountForScope = useMemo(
    () => computeTargetsForScope(scope, 'zero_sent').length,
    [youthMissingMap, scope]
  );
  const neverParticipatedCountForScope = useMemo(
    () => computeTargetsForScope(scope, 'never_participated').length,
    [youthMissingMap, scope]
  );

  const activeTargets =
    scope === 'daily' ? dailyTargets : scope === 'weekly' ? weeklyTargets : bothTargets;

  const targetsWithPhone = useMemo(
    () => activeTargets.filter((t) => Boolean(t.normalizedPhone)),
    [activeTargets]
  );
  const targetsAppOnly = useMemo(
    () => activeTargets.filter((t) => !t.normalizedPhone),
    [activeTargets]
  );

  const selectedCountForScope =
    scope === 'daily'
      ? selectedDailyTasks.length
      : scope === 'weekly'
        ? selectedWeeklyTasks.length
        : selectedDailyTasks.length + selectedWeeklyTasks.length;

  const effectiveSelectedTaskIdsForBroadcast = useMemo<string[] | undefined>(() => {
    if (scope === 'daily') {
      return selectedDailyTasks.length < activeDailyTasks.length
        ? selectedDailyTasks.map((t) => t.id)
        : undefined;
    }
    if (scope === 'weekly') {
      return selectedWeeklyTasks.length < activeWeeklyTasks.length
        ? selectedWeeklyTasks.map((t) => t.id)
        : undefined;
    }
    const isSubset =
      selectedDailyTasks.length < activeDailyTasks.length ||
      selectedWeeklyTasks.length < activeWeeklyTasks.length;
    return isSubset
      ? [...selectedDailyTasks.map((t) => t.id), ...selectedWeeklyTasks.map((t) => t.id)]
      : undefined;
  }, [scope, selectedDailyTasks, activeDailyTasks, selectedWeeklyTasks, activeWeeklyTasks]);

  const applyDefaultCopyIfNeeded = (nextScope: AdminReminderScope, nextMode: MissingFilterMode) => {
    if (missingPresetActive) {
      setTitle(MISSING_BY_NAME_TITLES[nextScope]);
      setMessage(MISSING_BY_NAME_MESSAGES[nextScope]);
    } else if (!hasCustomMessage) {
      const defaults = getDefaultCopyForFilter(nextScope, nextMode);
      setTitle(defaults.title);
      setMessage(defaults.message);
    }
  };

  const syncScopeAndSingleTaskMode = (
    nextScope: AdminReminderScope,
    nextDailyCount: number,
    nextWeeklyCount: number
  ) => {
    const activeCount =
      nextScope === 'daily'
        ? nextDailyCount
        : nextScope === 'weekly'
          ? nextWeeklyCount
          : nextDailyCount + nextWeeklyCount;
    const nextMode: MissingFilterMode =
      activeCount === 1 && filterMode === 'partial_missing' ? 'zero_sent' : filterMode;
    setScope(nextScope);
    if (nextMode !== filterMode) {
      setFilterMode(nextMode);
    }
    applyDefaultCopyIfNeeded(nextScope, nextMode);
  };

  const handleScopeChange = (nextScope: AdminReminderScope) => {
    syncScopeAndSingleTaskMode(
      nextScope,
      selectedDailyTasks.length,
      selectedWeeklyTasks.length
    );
  };

  const toggleDailyTask = (taskId: string) => {
    const exists = effectiveSelectedDailyIds.includes(taskId);
    const nextIds = exists
      ? effectiveSelectedDailyIds.filter((id) => id !== taskId)
      : [...effectiveSelectedDailyIds, taskId];
    setSelectedDailyIds(nextIds.length === activeDailyTasks.length ? null : nextIds);
    const nextScope: AdminReminderScope = scope === 'weekly' ? 'daily' : scope;
    syncScopeAndSingleTaskMode(nextScope, nextIds.length, selectedWeeklyTasks.length);
  };

  const toggleAllDailyTasks = () => {
    const allSelected = selectedDailyTasks.length === activeDailyTasks.length;
    const nextIds = allSelected ? [] : activeDailyTasks.map((t) => t.id);
    setSelectedDailyIds(allSelected ? [] : null);
    const nextScope: AdminReminderScope = scope === 'weekly' ? 'daily' : scope;
    syncScopeAndSingleTaskMode(nextScope, nextIds.length, selectedWeeklyTasks.length);
  };

  const toggleWeeklyTask = (taskId: string) => {
    const exists = effectiveSelectedWeeklyIds.includes(taskId);
    const nextIds = exists
      ? effectiveSelectedWeeklyIds.filter((id) => id !== taskId)
      : [...effectiveSelectedWeeklyIds, taskId];
    setSelectedWeeklyIds(nextIds.length === activeWeeklyTasks.length ? null : nextIds);
    const nextScope: AdminReminderScope = scope === 'daily' ? 'weekly' : scope;
    syncScopeAndSingleTaskMode(nextScope, selectedDailyTasks.length, nextIds.length);
  };

  const toggleAllWeeklyTasks = () => {
    const allSelected = selectedWeeklyTasks.length === activeWeeklyTasks.length;
    const nextIds = allSelected ? [] : activeWeeklyTasks.map((t) => t.id);
    setSelectedWeeklyIds(allSelected ? [] : null);
    const nextScope: AdminReminderScope = scope === 'daily' ? 'weekly' : scope;
    syncScopeAndSingleTaskMode(nextScope, selectedDailyTasks.length, nextIds.length);
  };

  const handleFilterModeChange = (nextMode: MissingFilterMode) => {
    setFilterMode(nextMode);
    if (!hasCustomMessage && !missingPresetActive) {
      const defaults = getDefaultCopyForFilter(scope, nextMode);
      setTitle(defaults.title);
      setMessage(defaults.message);
    }
  };

  const applyMissingByNamePreset = () => {
    setTitle(MISSING_BY_NAME_TITLES[scope]);
    setMessage(MISSING_BY_NAME_MESSAGES[scope]);
    setIncludeMissingTasks(true);
    setMissingPresetActive(true);
    setHasCustomMessage(true);
  };

  const buildPersonalizedWhatsAppText = (
    info: MissingYouthInfo,
    bodyText: string,
    targetScope: AdminReminderScope,
    withMissingTasks: boolean
  ) => {
    const resolved = resolvePersonalizedReminderMessage({
      baseMessage: bodyText,
      userFullName: info.user.fullName,
      scope: targetScope,
      missingDailyTitles: info.missingDailyTitles,
      missingWeeklyTitles: info.missingWeeklyTitles,
      includeMissingTasks: withMissingTasks,
    });
    const hasPersonalGreeting =
      bodyText.includes('{الاسم}') || resolved.includes(info.user.fullName.split(/\s+/)[0] || '');
    return hasPersonalGreeting
      ? resolved
      : `سلام ونعمة يا ${info.user.fullName} ✨\n${resolved}`;
  };

  const effectiveSendWhatsApp = sendWhatsApp && targetsWithPhone.length > 0;
  const effectiveSendInApp = sendInApp;
  const hasSelectedChannel = effectiveSendInApp || effectiveSendWhatsApp;

  const handleSend = async () => {
    if (sending || activeTargets.length === 0 || !hasSelectedChannel) return;

    if (effectiveSendInApp) {
      setSending(true);
      const ok = await onSend(
        scope,
        activeTargets.map((t) => t.user.id),
        title,
        message,
        includeMissingTasks,
        effectiveSelectedTaskIdsForBroadcast
      );
      setSending(false);
      if (!ok) return;
    }

    if (effectiveSendWhatsApp) {
      const initialStatuses: Record<string, WhatsAppItemStatus> = {};
      targetsWithPhone.forEach((item) => {
        initialStatuses[item.user.id] = 'pending';
      });
      setWaStatuses(initialStatuses);
      setWaSnapshotMessage(message);
      setWaSnapshotScope(scope);
      setWaSnapshotIncludeMissing(includeMissingTasks);
      setWaSentToApp(effectiveSendInApp);
      setWaTotalAppSent(effectiveSendInApp ? activeTargets.length : 0);
      setWaAppOnlyCount(targetsAppOnly.length);
      setWaQueueTargets(targetsWithPhone);
      return;
    }

    onClose();
  };

  const handleOpenNextWhatsApp = (item: MissingYouthInfo) => {
    openWhatsAppChat(
      item.user.phone,
      buildPersonalizedWhatsAppText(
        item,
        waSnapshotMessage,
        waSnapshotScope,
        waSnapshotIncludeMissing
      )
    );
    setWaStatuses((prev) => ({ ...prev, [item.user.id]: 'sent' }));
  };

  const handleSkipNoWhatsApp = (userId: string) => {
    setWaStatuses((prev) => ({ ...prev, [userId]: 'no_whatsapp' }));
  };

  // Phase 2: Sequential Personal WhatsApp Queue UI
  if (waQueueTargets) {
    const sentCount = waQueueTargets.filter((i) => waStatuses[i.user.id] === 'sent').length;
    const skippedCount = waQueueTargets.filter((i) => waStatuses[i.user.id] === 'no_whatsapp').length;
    const doneCount = sentCount + skippedCount;
    const nextPending = waQueueTargets.find((i) => (waStatuses[i.user.id] ?? 'pending') === 'pending');
    const progressPct =
      waQueueTargets.length > 0 ? Math.round((doneCount / waQueueTargets.length) * 100) : 100;

    return (
      <div
        className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-2 sm:p-3"
        onClick={onClose}
      >
        <div
          className="flex h-[92dvh] max-h-[92dvh] w-full max-w-[540px] flex-col overflow-hidden rounded-[22px] border border-gold-warm/50 bg-white p-3.5 shadow-2xl"
          onClick={(e) => e.stopPropagation()}
        >
          {/* Compact Header */}
          <div className="flex shrink-0 items-center justify-between gap-2 border-b border-parchment-border pb-2">
            <div className="flex min-w-0 items-center gap-2">
              <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-xl bg-whatsapp text-white">
                <MessageCircle className="h-4 w-4" />
              </div>
              <div className="min-w-0">
                <h3 className="truncate text-sm font-bold text-midnight">
                  إرسال التذكير عبر واتساب العادي
                </h3>
                <p className="truncate text-[10px] text-ink-muted">
                  واتساب العادي فقط (بدون واتساب بيزنس)
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={onClose}
              aria-label="إغلاق"
              className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-ink-muted hover:bg-parchment-variant"
            >
              <X className="h-4 w-4" />
            </button>
          </div>

          <div className="mt-2 flex min-h-0 flex-1 flex-col gap-2">
            {/* Compact Combined Channel + Progress Strip */}
            <div className="shrink-0 space-y-1.5 rounded-xl border border-parchment-border bg-parchment/45 px-2.5 py-2">
              <div className="flex flex-wrap items-center justify-between gap-1.5 text-[11px] font-bold">
                <span
                  className={`inline-flex items-center gap-1 ${
                    waSentToApp ? 'text-status-approved' : 'text-whatsapp'
                  }`}
                >
                  {waSentToApp ? (
                    <CheckCircle2 className="h-3.5 w-3.5 shrink-0" />
                  ) : (
                    <MessageCircle className="h-3.5 w-3.5 shrink-0" />
                  )}
                  <span>
                    {waSentToApp
                      ? `أُرسل بالتطبيق (${waTotalAppSent})`
                      : 'واتساب العادي فقط'}
                    {waAppOnlyCount > 0 ? ` • ${waAppOnlyCount} بدون رقم` : ''}
                  </span>
                </span>
                <span className="text-midnight">
                  مرسل: <strong className="text-whatsapp">{sentCount}</strong> • تخطي:{' '}
                  <strong>{skippedCount}</strong>{' '}
                  <span className="text-whatsapp">
                    ({doneCount}/{waQueueTargets.length})
                  </span>
                </span>
              </div>
              <div className="h-1.5 w-full overflow-hidden rounded-full bg-parchment-outline/50">
                <div
                  className="h-full rounded-full bg-whatsapp transition-all duration-300"
                  style={{ width: `${progressPct}%` }}
                />
              </div>
            </div>

            {/* Compact Active Next Recipient Card */}
            {nextPending ? (
              <div className="shrink-0 space-y-1.5 rounded-xl border border-whatsapp/50 bg-whatsapp/[0.06] p-2.5">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex min-w-0 items-center gap-1.5">
                    <span className="shrink-0 rounded-full bg-whatsapp/15 px-2 py-0.5 text-[10px] font-extrabold text-whatsapp">
                      التالي {doneCount + 1}/{waQueueTargets.length}
                    </span>
                    <p className="truncate text-xs font-extrabold text-ink-deep">
                      {nextPending.user.fullName}
                    </p>
                  </div>
                  <p className="shrink-0 text-[11px] font-semibold text-ink-muted" dir="ltr">
                    {nextPending.user.phone}
                  </p>
                </div>

                {waSnapshotIncludeMissing && (
                  <p className="truncate rounded-lg border border-gold-warm/40 bg-white px-2 py-1 text-[10px] text-ink-deep">
                    <span className="font-bold text-midnight">الناقص: </span>
                    <span className="text-ink-muted">
                      {(waSnapshotScope === 'daily'
                        ? nextPending.missingDailyTitles
                        : waSnapshotScope === 'weekly'
                          ? nextPending.missingWeeklyTitles
                          : [...nextPending.missingDailyTitles, ...nextPending.missingWeeklyTitles]
                      ).join(' • ') || 'لا توجد مهام ناقصة'}
                    </span>
                  </p>
                )}

                <div className="flex items-center gap-1.5">
                  <button
                    type="button"
                    data-testid="whatsapp_queue_send_next_button"
                    onClick={() => handleOpenNextWhatsApp(nextPending)}
                    className="flex min-h-[38px] min-w-0 flex-1 items-center justify-center gap-1.5 rounded-xl bg-whatsapp px-3 py-1.5 text-xs font-bold text-white shadow-xs transition hover:opacity-95 active:scale-[0.99]"
                  >
                    <MessageCircle className="h-3.5 w-3.5 shrink-0" />
                    <span className="truncate">
                      واتساب وإرسال لـ {nextPending.user.fullName}
                    </span>
                  </button>

                  <button
                    type="button"
                    data-testid="whatsapp_queue_skip_no_wa_button"
                    onClick={() => handleSkipNoWhatsApp(nextPending.user.id)}
                    title={
                      waSentToApp
                        ? 'ليس لديه واتساب — تخطي (مكتفي بتذكير التطبيق)'
                        : 'ليس لديه واتساب — تخطي'
                    }
                    className="flex min-h-[38px] shrink-0 items-center justify-center gap-1 rounded-xl border border-parchment-outline bg-white px-2.5 py-1.5 text-[11px] font-bold text-ink-muted transition hover:bg-parchment/60"
                  >
                    <SkipForward className="h-3.5 w-3.5 shrink-0" />
                    <span>تخطي</span>
                  </button>
                </div>
              </div>
            ) : (
              <div className="flex shrink-0 items-center justify-center gap-2 rounded-xl bg-status-approvedBg px-3 py-2 text-center text-status-approved">
                <CheckCircle2 className="h-4 w-4 shrink-0" />
                <p className="text-xs font-extrabold">
                  تمت متابعة جميع الأرقام بنجاح ({sentCount} مرسل) 🎉
                </p>
              </div>
            )}

            {/* Expanded Recipient Queue Checklist (takes all remaining vertical space) */}
            <div className="flex min-h-0 flex-1 flex-col gap-1">
              <div className="flex shrink-0 items-center justify-between text-[11px] font-bold text-midnight">
                <span>قائمة الأرقام ({waQueueTargets.length} شاب):</span>
                <span className="text-[10px] font-semibold text-ink-muted">
                  المتبقي: {Math.max(waQueueTargets.length - doneCount, 0)}
                </span>
              </div>
              <div className="min-h-0 flex-1 space-y-1 overflow-y-auto rounded-xl border border-parchment-border bg-parchment/25 p-1.5">
                {waQueueTargets.map((item) => {
                  const st = waStatuses[item.user.id] ?? 'pending';
                  const isCurrent = nextPending?.user.id === item.user.id;
                  return (
                    <div
                      key={item.user.id}
                      className={`flex items-center justify-between gap-2 rounded-lg px-2.5 py-1.5 ${
                        isCurrent
                          ? 'border border-whatsapp/45 bg-white shadow-2xs'
                          : 'bg-white/85'
                      }`}
                    >
                      <div className="flex min-w-0 flex-1 items-baseline gap-2">
                        <p className="truncate text-xs font-bold text-ink-deep">
                          {item.user.fullName}
                        </p>
                        <p className="shrink-0 text-[10px] text-ink-muted" dir="ltr">
                          {item.user.phone}
                        </p>
                      </div>

                      {st === 'sent' && (
                        <span className="shrink-0 rounded-full bg-status-approvedBg px-2 py-0.5 text-[10px] font-bold text-status-approved">
                          تم الفتح ✅
                        </span>
                      )}
                      {st === 'no_whatsapp' && (
                        <span className="shrink-0 rounded-full bg-parchment px-2 py-0.5 text-[10px] font-bold text-ink-muted">
                          {waSentToApp ? 'تطبيق فقط 📱' : 'بدون واتساب'}
                        </span>
                      )}

                      <button
                        type="button"
                        onClick={() => handleOpenNextWhatsApp(item)}
                        className="inline-flex min-h-[30px] shrink-0 items-center gap-1 rounded-lg bg-whatsapp/15 px-2.5 py-1 text-[11px] font-bold text-whatsapp hover:bg-whatsapp/25"
                      >
                        <MessageCircle className="h-3 w-3" />
                        <span>{st === 'sent' ? 'إعادة' : 'واتساب'}</span>
                      </button>
                    </div>
                  );
                })}
              </div>
            </div>

            <button
              type="button"
              onClick={onClose}
              className="flex h-9 w-full shrink-0 items-center justify-center rounded-xl bg-midnight text-xs font-bold text-white transition hover:bg-midnight-dark"
            >
              إنهاء وإغلاق
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4"
      onClick={onClose}
    >
      <div
        className="max-h-[90dvh] w-full max-w-[490px] overflow-y-auto rounded-[24px] border border-gold-warm/50 bg-white p-5 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-start justify-between gap-2 pb-3 border-b border-parchment-border">
          <div className="flex items-center gap-2.5">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-midnight text-gold-bright">
              <BellRing className="h-5 w-5" />
            </div>
            <div>
              <h3 className="text-base font-bold text-midnight">تذكير مباشر للشباب المتأخرين</h3>
              <p className="text-[11px] text-ink-muted">
                اختر قناة الإرسال في كل مرة: داخل التطبيق، واتساب العادي، أو بالاثنين معاً
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="إغلاق"
            className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-ink-muted hover:bg-parchment-variant"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="mt-3.5 space-y-3.5">
          {/* Last Sent Notice */}
          {lastReminder && (
            <div className="flex items-center justify-between gap-2 rounded-xl bg-parchment/80 px-3 py-2 text-[11px] text-ink-muted">
              <span>
                آخر تذكير أُرسل لـ <strong className="text-midnight">{lastReminder.targetUserIds.length}</strong> شاب
              </span>
              <span>{formatTimestampArabic(lastReminder.sentAt)}</span>
            </div>
          )}

          {/* Step 1: Choose Scope + Per-Task Selection inside Daily & Weekly Cards */}
          <div className="space-y-2">
            <label className="text-xs font-bold text-midnight">1. اختر المهام المراد التذكير بها:</label>

            <div className="grid grid-cols-2 gap-2">
              {/* Daily Card with inline small-font task checklist */}
              {(() => {
                const active = scope === 'daily';
                const allSelected = selectedDailyTasks.length === activeDailyTasks.length;
                return (
                  <div
                    role="button"
                    tabIndex={0}
                    data-testid="admin_reminder_scope_daily"
                    onClick={() => handleScopeChange('daily')}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' || e.key === ' ') {
                        e.preventDefault();
                        handleScopeChange('daily');
                      }
                    }}
                    className={`flex cursor-pointer flex-col rounded-xl border p-2 text-right transition ${
                      active
                        ? 'border-midnight bg-midnight text-white shadow-xs'
                        : 'border-parchment-outline bg-white text-ink-deep hover:bg-parchment/50'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-1">
                      <span className="text-[11px] font-extrabold leading-tight">اليومية</span>
                      <span
                        className={`shrink-0 rounded-full px-1.5 py-0.5 text-[9.5px] font-extrabold ${
                          active ? 'bg-gold-warm text-midnight-dark' : 'bg-parchment text-midnight'
                        }`}
                      >
                        {dailyTargets.length} شاب
                      </span>
                    </div>

                    <div
                      className={`mt-1.5 flex items-center justify-between border-t pt-1 ${
                        active ? 'border-white/15' : 'border-parchment-border'
                      }`}
                    >
                      <span
                        className={`text-[9px] font-semibold ${
                          active ? 'text-white/75' : 'text-ink-muted'
                        }`}
                      >
                        المحدد: {selectedDailyTasks.length}/{activeDailyTasks.length}
                      </span>
                      <button
                        type="button"
                        data-testid="admin_reminder_toggle_all_daily"
                        onClick={(e) => {
                          e.stopPropagation();
                          toggleAllDailyTasks();
                        }}
                        className={`rounded px-1 py-0.5 text-[9px] font-bold transition ${
                          active
                            ? 'text-gold-bright hover:bg-white/10'
                            : 'text-midnight hover:bg-parchment'
                        }`}
                      >
                        {allSelected ? 'إلغاء الكل' : 'الكل'}
                      </button>
                    </div>

                    <div className="mt-1 space-y-0.5">
                      {activeDailyTasks.map((task) => {
                        const checked = effectiveSelectedDailyIds.includes(task.id);
                        return (
                          <button
                            key={task.id}
                            type="button"
                            data-testid={`admin_reminder_task_${task.id}`}
                            onClick={(e) => {
                              e.stopPropagation();
                              toggleDailyTask(task.id);
                            }}
                            className={`flex w-full items-center gap-1.5 rounded-md px-1 py-0.5 text-right transition ${
                              active
                                ? checked
                                  ? 'bg-white/10 text-white'
                                  : 'text-white/55 hover:bg-white/5'
                                : checked
                                  ? 'bg-parchment/75 text-midnight'
                                  : 'text-ink-muted/70 hover:bg-parchment/40'
                            }`}
                          >
                            <span
                              className={`flex h-3 w-3 shrink-0 items-center justify-center rounded-[3px] border ${
                                checked
                                  ? active
                                    ? 'border-gold-warm bg-gold-warm text-midnight-dark'
                                    : 'border-midnight bg-midnight text-white'
                                  : active
                                    ? 'border-white/40 bg-transparent'
                                    : 'border-parchment-outline bg-white'
                              }`}
                            >
                              {checked && <Check className="h-2.5 w-2.5 stroke-[3]" />}
                            </span>
                            <span className="min-w-0 flex-1 truncate text-[10px] font-semibold leading-snug">
                              {compactReminderTaskLabel(task)}
                            </span>
                          </button>
                        );
                      })}
                    </div>
                  </div>
                );
              })()}

              {/* Weekly Card with inline small-font task checklist */}
              {(() => {
                const active = scope === 'weekly';
                const allSelected = selectedWeeklyTasks.length === activeWeeklyTasks.length;
                return (
                  <div
                    role="button"
                    tabIndex={0}
                    data-testid="admin_reminder_scope_weekly"
                    onClick={() => handleScopeChange('weekly')}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' || e.key === ' ') {
                        e.preventDefault();
                        handleScopeChange('weekly');
                      }
                    }}
                    className={`flex cursor-pointer flex-col rounded-xl border p-2 text-right transition ${
                      active
                        ? 'border-midnight bg-midnight text-white shadow-xs'
                        : 'border-parchment-outline bg-white text-ink-deep hover:bg-parchment/50'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-1">
                      <span className="text-[11px] font-extrabold leading-tight">الأسبوعية</span>
                      <span
                        className={`shrink-0 rounded-full px-1.5 py-0.5 text-[9.5px] font-extrabold ${
                          active ? 'bg-gold-warm text-midnight-dark' : 'bg-parchment text-midnight'
                        }`}
                      >
                        {weeklyTargets.length} شاب
                      </span>
                    </div>

                    <div
                      className={`mt-1.5 flex items-center justify-between border-t pt-1 ${
                        active ? 'border-white/15' : 'border-parchment-border'
                      }`}
                    >
                      <span
                        className={`text-[9px] font-semibold ${
                          active ? 'text-white/75' : 'text-ink-muted'
                        }`}
                      >
                        المحدد: {selectedWeeklyTasks.length}/{activeWeeklyTasks.length}
                      </span>
                      <button
                        type="button"
                        data-testid="admin_reminder_toggle_all_weekly"
                        onClick={(e) => {
                          e.stopPropagation();
                          toggleAllWeeklyTasks();
                        }}
                        className={`rounded px-1 py-0.5 text-[9px] font-bold transition ${
                          active
                            ? 'text-gold-bright hover:bg-white/10'
                            : 'text-midnight hover:bg-parchment'
                        }`}
                      >
                        {allSelected ? 'إلغاء الكل' : 'الكل'}
                      </button>
                    </div>

                    <div className="mt-1 space-y-0.5">
                      {activeWeeklyTasks.map((task) => {
                        const checked = effectiveSelectedWeeklyIds.includes(task.id);
                        return (
                          <button
                            key={task.id}
                            type="button"
                            data-testid={`admin_reminder_task_${task.id}`}
                            onClick={(e) => {
                              e.stopPropagation();
                              toggleWeeklyTask(task.id);
                            }}
                            className={`flex w-full items-center gap-1.5 rounded-md px-1 py-0.5 text-right transition ${
                              active
                                ? checked
                                  ? 'bg-white/10 text-white'
                                  : 'text-white/55 hover:bg-white/5'
                                : checked
                                  ? 'bg-parchment/75 text-midnight'
                                  : 'text-ink-muted/70 hover:bg-parchment/40'
                            }`}
                          >
                            <span
                              className={`flex h-3 w-3 shrink-0 items-center justify-center rounded-[3px] border ${
                                checked
                                  ? active
                                    ? 'border-gold-warm bg-gold-warm text-midnight-dark'
                                    : 'border-midnight bg-midnight text-white'
                                  : active
                                    ? 'border-white/40 bg-transparent'
                                    : 'border-parchment-outline bg-white'
                              }`}
                            >
                              {checked && <Check className="h-2.5 w-2.5 stroke-[3]" />}
                            </span>
                            <span className="min-w-0 flex-1 truncate text-[10px] font-semibold leading-snug">
                              {compactReminderTaskLabel(task)}
                            </span>
                          </button>
                        );
                      })}
                    </div>
                  </div>
                );
              })()}
            </div>

            {/* Both Card (full-width slim selector combining checked Daily + Weekly tasks) */}
            <button
              type="button"
              data-testid="admin_reminder_scope_both"
              onClick={() => handleScopeChange('both')}
              className={`flex w-full items-center justify-between gap-2 rounded-xl border px-3 py-2 text-right transition ${
                scope === 'both'
                  ? 'border-midnight bg-midnight text-white shadow-xs'
                  : 'border-parchment-outline bg-white text-ink-deep hover:bg-parchment/60'
              }`}
            >
              <div className="flex min-w-0 items-center gap-1.5">
                <span className="text-[11px] font-extrabold leading-tight">اليومية + الأسبوعية</span>
                <span
                  className={`truncate text-[9.5px] font-semibold ${
                    scope === 'both' ? 'text-white/75' : 'text-ink-muted'
                  }`}
                >
                  ({selectedDailyTasks.length} يومية + {selectedWeeklyTasks.length} أسبوعية)
                </span>
              </div>
              <span
                className={`shrink-0 rounded-full px-2 py-0.5 text-[10px] font-extrabold ${
                  scope === 'both' ? 'bg-gold-warm text-midnight-dark' : 'bg-parchment text-midnight'
                }`}
              >
                {bothTargets.length} شاب
              </span>
            </button>
          </div>

          {/* Sub-filter: 3 Mutually Exclusive Outreach Buckets */}
          <div className="space-y-1.5">
            <div className="grid grid-cols-3 gap-1 rounded-xl bg-parchment p-1">
              {(
                [
                  ['partial_missing', 'بدأ وتبقّى له', partialCountForScope],
                  ['zero_sent', 'لم يرسل بعد', zeroSentCountForScope],
                  ['never_participated', 'لم يشارك نهائياً', neverParticipatedCountForScope],
                ] as Array<[MissingFilterMode, string, number]>
              ).map(([mode, label, count]) => {
                const selected = filterMode === mode;
                return (
                  <button
                    key={mode}
                    type="button"
                    data-testid={`reminder_filter_${mode}`}
                    onClick={() => handleFilterModeChange(mode)}
                    className={`flex flex-col items-center justify-center rounded-lg px-1.5 py-1.5 text-center transition ${
                      selected
                        ? 'bg-white text-midnight shadow-2xs'
                        : 'text-ink-muted hover:text-midnight'
                    }`}
                  >
                    <span className="text-[10.5px] font-bold leading-tight">{label}</span>
                    <span
                      className={`mt-0.5 rounded-full px-1.5 py-0.5 text-[10px] font-extrabold ${
                        selected ? 'bg-midnight text-gold-bright' : 'bg-white/70 text-ink-muted'
                      }`}
                    >
                      {count}
                    </span>
                  </button>
                );
              })}
            </div>
            <p className="px-1 text-[10px] leading-relaxed text-ink-muted">
              {filterMode === 'partial_missing'
                ? 'فقط من أرسل بعض المهام وتبقّت عليه مهام أخرى (مستبعد من لم يرسل بعد ومن لم يشارك نهائياً).'
                : filterMode === 'zero_sent'
                  ? 'فقط المتفاعلون سابقاً الذين لم يرسلوا أي مهمة في هذه الفترة بعد (مستبعد من لم يشارك نهائياً).'
                  : 'فقط المسجلون الذين لم يرسلوا أي مهمة نهائياً منذ بداية التحدي (للافتقاد الخاص).'}
            </p>
          </div>

          {/* Step 2: Encouraging Presets + Editable Message */}
          <div className="space-y-2">
            <div className="flex items-center justify-between gap-2">
              <label className="text-xs font-bold text-midnight">2. رسالة التذكير المشجعة:</label>
              <Sparkles className="h-3.5 w-3.5 text-gold-warm" />
            </div>

            <div className="flex flex-wrap gap-1.5">
              <button
                type="button"
                data-testid="preset_missing_tasks_by_name"
                onClick={applyMissingByNamePreset}
                className={`rounded-full border px-2.5 py-1 text-[11px] font-bold transition ${
                  includeMissingTasks
                    ? 'border-midnight bg-midnight text-gold-bright shadow-2xs'
                    : 'border-gold-warm bg-gold-warm/20 text-midnight hover:bg-gold-warm/30'
                }`}
              >
                المهام الناقصة بالاسم 📋
              </button>
              {QUICK_PRESETS.map((preset) => (
                <button
                  key={preset.label}
                  type="button"
                  onClick={() => {
                    setTitle(preset.title);
                    setMessage(preset.message);
                    setHasCustomMessage(true);
                    setMissingPresetActive(false);
                    setIncludeMissingTasks(false);
                  }}
                  className="rounded-full border border-gold-warm/60 bg-gold-warm/10 px-2.5 py-1 text-[11px] font-bold text-midnight transition hover:bg-gold-warm/25"
                >
                  {preset.label}
                </button>
              ))}
            </div>

            <input
              type="text"
              value={title}
              onChange={(e) => {
                setTitle(e.target.value);
                setHasCustomMessage(true);
                setMissingPresetActive(false);
              }}
              placeholder="عنوان التذكير..."
              className="h-10 w-full rounded-xl border border-parchment-outline px-3 text-xs font-bold text-ink-deep outline-none focus:border-midnight"
            />
            <textarea
              rows={4}
              value={message}
              onChange={(e) => {
                setMessage(e.target.value);
                setHasCustomMessage(true);
                setMissingPresetActive(false);
              }}
              placeholder="اكتب رسالة تشجيعية لطيفة..."
              className="w-full rounded-xl border border-parchment-outline p-3 text-xs leading-relaxed text-ink-deep outline-none focus:border-midnight"
            />

            {/* Personalized Missing Tasks Toggle + Live Sample Preview */}
            <label
              className={`flex cursor-pointer items-start gap-2 rounded-xl border p-2.5 transition ${
                includeMissingTasks
                  ? 'border-gold-warm/70 bg-gold-warm/10'
                  : 'border-parchment-outline bg-parchment/30 hover:bg-parchment/60'
              }`}
            >
              <input
                type="checkbox"
                checked={includeMissingTasks}
                onChange={(e) => {
                  const next = e.target.checked;
                  setIncludeMissingTasks(next);
                  if (next && !message.includes('{المهام_الناقصة}') && !hasCustomMessage) {
                    applyMissingByNamePreset();
                  } else if (!next) {
                    setMissingPresetActive(false);
                  }
                }}
                data-testid="include_missing_tasks_by_name_toggle"
                className="mt-0.5 h-4 w-4 accent-[#13313D]"
              />
              <div className="min-w-0 flex-1">
                <p className="text-[11px] font-bold text-midnight">
                  إدراج المهام الناقصة بالاسم لكل شاب تلقائياً 📋
                </p>
                <p className="mt-0.5 text-[10px] leading-relaxed text-ink-muted">
                  تُستبدل المهام الناقصة حسب كل شاب تلقائياً (يومية أو أسبوعية وفق اختيارك بالأعلى) سواء في إشعار التطبيق أو رسائل واتساب.
                </p>
              </div>
            </label>

            {includeMissingTasks && activeTargets.length > 0 && (
              <div className="rounded-xl border border-midnight/20 bg-parchment/45 p-2.5">
                <p className="text-[10px] font-bold text-midnight">
                  معاينة الرسالة كما ستصل لـ ({activeTargets[0].user.fullName}):
                </p>
                <p className="mt-1 whitespace-pre-line text-[11px] leading-relaxed text-ink-deep">
                  {resolvePersonalizedReminderMessage({
                    baseMessage: message,
                    userFullName: activeTargets[0].user.fullName,
                    scope,
                    missingDailyTitles: activeTargets[0].missingDailyTitles,
                    missingWeeklyTitles: activeTargets[0].missingWeeklyTitles,
                    includeMissingTasks: true,
                  })}
                </p>
              </div>
            )}
          </div>

          {/* Step 3: Choose Reminder Delivery Channels (In-App and/or Personal WhatsApp) */}
          {activeTargets.length > 0 && (
            <div className="space-y-2">
              <label className="text-xs font-bold text-midnight">
                3. اختر قناة التذكير (يمكنك اختيار واحدة أو الاثنين معاً):
              </label>

              {/* Channel A: In-App Notification */}
              <label
                className={`flex cursor-pointer items-start gap-2.5 rounded-2xl border p-3 transition ${
                  sendInApp
                    ? 'border-midnight/45 bg-midnight/[0.05]'
                    : 'border-parchment-outline bg-white hover:bg-parchment/40'
                }`}
              >
                <input
                  type="checkbox"
                  checked={sendInApp}
                  onChange={(e) => setSendInApp(e.target.checked)}
                  data-testid="admin_reminder_inapp_toggle"
                  className="mt-0.5 h-4 w-4 accent-[#13313D]"
                />
                <div className="min-w-0 flex-1 space-y-1">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <Smartphone className="h-3.5 w-3.5 shrink-0 text-midnight" />
                    <span className="text-xs font-extrabold text-midnight">
                      إرسال عبر التطبيق (إشعار مباشر)
                    </span>
                    <span className="rounded-full bg-midnight/10 px-2 py-0.5 text-[10px] font-bold text-midnight">
                      {activeTargets.length} شاب
                    </span>
                  </div>
                  <p className="text-[11px] leading-relaxed text-ink-muted">
                    يظهر كإشعار وبطاقة تذكير داخل التطبيق لجميع المستهدفين فور فتحه أو في التنبيهات.
                  </p>
                </div>
              </label>

              {/* Channel B: Personal WhatsApp */}
              <label
                className={`flex items-start gap-2.5 rounded-2xl border p-3 transition ${
                  targetsWithPhone.length === 0
                    ? 'cursor-not-allowed border-parchment-outline bg-parchment/30 opacity-60'
                    : effectiveSendWhatsApp
                      ? 'cursor-pointer border-whatsapp/45 bg-whatsapp/[0.07]'
                      : 'cursor-pointer border-parchment-outline bg-white hover:bg-parchment/40'
                }`}
              >
                <input
                  type="checkbox"
                  checked={effectiveSendWhatsApp}
                  disabled={targetsWithPhone.length === 0}
                  onChange={(e) => setSendWhatsApp(e.target.checked)}
                  data-testid="admin_reminder_whatsapp_toggle"
                  className="mt-0.5 h-4 w-4 accent-[#25D366]"
                />
                <div className="min-w-0 flex-1 space-y-1">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <MessageCircle className="h-3.5 w-3.5 shrink-0 text-whatsapp" />
                    <span className="text-xs font-extrabold text-midnight">
                      إرسال عبر واتساب العادي (الشخصي)
                    </span>
                    <span className="rounded-full bg-whatsapp/15 px-2 py-0.5 text-[10px] font-bold text-whatsapp">
                      {targetsWithPhone.length} برقم مسجل
                    </span>
                    {targetsAppOnly.length > 0 && (
                      <span className="rounded-full bg-parchment px-2 py-0.5 text-[10px] font-bold text-ink-muted">
                        {targetsAppOnly.length} بدون رقم
                      </span>
                    )}
                  </div>
                  <p className="text-[11px] leading-relaxed text-ink-muted">
                    {effectiveSendInApp && effectiveSendWhatsApp
                      ? 'يفتح قائمة الإرسال السريع لواتسابك الشخصي العادي (وليس بيزنس)، ومن ليس لديه واتساب يُكتفى بتذكيره على التطبيق.'
                      : !effectiveSendInApp && effectiveSendWhatsApp
                        ? 'يفتح قائمة الإرسال السريع لواتسابك الشخصي العادي فقط (وليس بيزنس) بدون إرسال إشعار داخل التطبيق.'
                        : 'يفتح قائمة الإرسال السريع لواتسابك الشخصي العادي (وليس واتساب بيزنس) للأرقام المسجلة.'}
                  </p>
                </div>
              </label>

              {!hasSelectedChannel && (
                <p className="rounded-xl bg-burgundy/10 px-3 py-2 text-center text-[11px] font-bold text-burgundy">
                  اختر قناة إرسال واحدة على الأقل (التطبيق أو واتساب العادي)
                </p>
              )}
            </div>
          )}

          {/* Step 4: Collapsible Preview of Target Youth */}
          <div className="overflow-hidden rounded-xl border border-parchment-border bg-parchment/35">
            <button
              type="button"
              onClick={() => setShowRecipients((v) => !v)}
              className="flex min-h-[44px] w-full items-center justify-between gap-2 px-3 py-2 text-right"
            >
              <div className="flex items-center gap-2">
                <Users className="h-4 w-4 text-midnight" />
                <span className="text-xs font-bold text-midnight">
                  {selectedCountForScope === 0
                    ? 'اختر مهمة واحدة على الأقل من الكارت أعلاه'
                    : activeTargets.length === 0
                      ? 'رائع! جميع الشباب أتموا هذه المهام 🎉'
                      : `المستهدفون بالتذكير (${activeTargets.length} شاب)`}
                </span>
              </div>
              {activeTargets.length > 0 &&
                (showRecipients ? (
                  <ChevronUp className="h-4 w-4 text-ink-muted" />
                ) : (
                  <ChevronDown className="h-4 w-4 text-ink-muted" />
                ))}
            </button>

            {showRecipients && activeTargets.length > 0 && (
              <div className="max-h-44 space-y-1 overflow-y-auto border-t border-parchment-border bg-white p-2">
                {activeTargets.map((info) => {
                  const badge =
                    scope === 'daily'
                      ? info.missingDailyCount === info.totalDailyCount
                        ? 'لم يرسل اليوم'
                        : `ناقص ${info.missingDailyCount}/${info.totalDailyCount}`
                      : scope === 'weekly'
                        ? info.missingWeeklyCount === info.totalWeeklyCount
                          ? 'لم يرسل الأسبوع'
                          : `ناقص ${info.missingWeeklyCount}/${info.totalWeeklyCount}`
                        : `يومي -${info.missingDailyCount} • أسبوعي -${info.missingWeeklyCount}`;
                  return (
                    <div
                      key={info.user.id}
                      className="flex items-center justify-between gap-2 rounded-lg px-2 py-1.5 hover:bg-parchment/50"
                    >
                      <span className="min-w-0 flex-1 truncate text-xs font-bold text-ink-deep">
                        {info.user.fullName}
                      </span>
                      <span className="shrink-0 rounded-full bg-gold-warm/20 px-2 py-0.5 text-[10px] font-bold text-midnight">
                        {badge}
                      </span>
                      {info.normalizedPhone ? (
                        <button
                          type="button"
                          onClick={() =>
                            openWhatsAppChat(
                              info.user.phone,
                              buildPersonalizedWhatsAppText(
                                info,
                                message,
                                scope,
                                includeMissingTasks
                              )
                            )
                          }
                          title="إرسال عبر واتساب العادي"
                          className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-whatsapp/15 text-whatsapp hover:bg-whatsapp/25"
                        >
                          <MessageCircle className="h-3.5 w-3.5" />
                        </button>
                      ) : (
                        <span
                          title="بدون رقم — تذكير عبر التطبيق فقط"
                          className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-parchment text-ink-muted"
                        >
                          <Smartphone className="h-3.5 w-3.5" />
                        </span>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          {/* Primary Send Button */}
          {activeTargets.length === 0 ? (
            <div
              className={`flex items-center justify-center gap-2 rounded-xl py-3 text-xs font-bold ${
                selectedCountForScope === 0
                  ? 'bg-parchment text-midnight'
                  : 'bg-status-approved/15 text-status-approved'
              }`}
            >
              <CheckCircle2 className="h-4 w-4" />
              <span>
                {selectedCountForScope === 0
                  ? 'اختر مهمة واحدة على الأقل من الكارت أعلاه لعرض المتأخرين'
                  : 'الجميع ملتزم حالياً — لا يوجد متأخرون في هذا القسم!'}
              </span>
            </div>
          ) : (
            <button
              type="button"
              disabled={sending || !message.trim() || !hasSelectedChannel}
              onClick={handleSend}
              data-testid="admin_send_reminder_confirm_button"
              className={`flex h-12 w-full items-center justify-center gap-2 rounded-2xl text-sm font-bold text-white shadow transition active:scale-[0.99] disabled:opacity-50 ${
                !effectiveSendInApp && effectiveSendWhatsApp
                  ? 'bg-whatsapp hover:opacity-95'
                  : 'bg-midnight hover:bg-midnight-dark'
              }`}
            >
              {!effectiveSendInApp && effectiveSendWhatsApp ? (
                <MessageCircle className="h-4 w-4 text-white" />
              ) : (
                <Send className="h-4 w-4 text-gold-bright" />
              )}
              <span>
                {sending
                  ? 'جاري إرسال التذكير...'
                  : !hasSelectedChannel
                    ? 'اختر قناة إرسال أولاً'
                    : effectiveSendInApp && effectiveSendWhatsApp
                      ? `إرسال للتطبيق (${activeTargets.length}) + واتساب العادي (${targetsWithPhone.length})`
                      : effectiveSendInApp
                        ? `إرسال تذكير داخل التطبيق فقط (${activeTargets.length} شاب)`
                        : `بدء الإرسال عبر واتساب العادي فقط (${targetsWithPhone.length} رقم)`}
              </span>
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
