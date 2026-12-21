import React, { useMemo, useState } from 'react';
import {
  AlertCircle,
  BellRing,
  BookMarked,
  BookOpen,
  Calendar,
  CheckCircle2,
  ChevronDown,
  ClipboardCheck,
  Clock,
  Eye,
  Hourglass,
  Lock,
  LogOut,
  Sparkles,
  Trophy,
  Unlock,
  X,
} from 'lucide-react';
import {
  type AdminReminderBroadcast,
  type AppConfig,
  type ChallengeTask,
  type LeaderboardEntry,
  type ReminderSettings,
  type TaskFrequency,
  type TaskSubmission,
  type YouthUser,
} from '../types';
import {
  FastCalendar,
  formatTimeArabic,
  formatTimestampArabic,
  todayFastDate,
} from '../lib/fastCalendar';
import {
  getActiveSyllabusWeek,
  getTodayOfficialBiblePlan,
} from '../lib/weeklySyllabus';
import {
  findUserAutoQuizSubmission,
  getAutoWeeklyQuiz,
  getEnabledQuizWeeks,
  getTodayAutoDevotion,
  getUserAutoQuizState,
} from '../lib/autoContent';
import { shareOrCopyText } from '../lib/securityAndExport';
import {
  DailyVerseBanner,
  StatusBadge,
  TaskIcon,
  TaskSubmissionSheet,
} from '../components/SharedUi';
import { AutoWeeklyQuizModal } from '../components/AutoWeeklyQuizModal';
import {
  InAppBibleChapterReaderModal,
  InAppBookPdfReaderModal,
} from '../components/InAppReaders';
import {
  getStoredJesusPrayerCount,
  JesusPrayerDailyPanel,
  MetaniasWeeklyPanel,
} from '../components/SpiritualTaskPanels';
import {
  formatFastingEndTimeAr,
  formatMetaniasCountAr,
  getDailyJesusPrayers,
  getJesusPrayerWeeklyTarget,
  getMetaniasWeeklyTarget,
} from '../lib/spiritualGuides';
import { APP_ASSETS } from '../lib/assets';
import {
  getNotificationPermission,
  isNotificationSupported,
  requestBrowserNotificationPermission,
} from '../lib/notifications';
import { localStore } from '../lib/storage';
import {
  type UserInactivityStatus,
  buildInactivityWarningContent,
} from '../lib/inactivityPolicy';

interface DailyTasksScreenProps {
  user: YouthUser;
  rankEntry: LeaderboardEntry | null;
  allTasks: ChallengeTask[];
  userSubmissions: TaskSubmission[];
  appConfig: AppConfig;
  reminderSettings: ReminderSettings;
  activeAdminReminder?: AdminReminderBroadcast | null;
  onDismissAdminReminder?: (reminderId: string) => void;
  onSubmitTask: (task: ChallengeTask, note: string) => void;
  onSubmitAutoQuiz: (
    weekNumber: number,
    correctCount: number,
    totalItems: number,
    earnedPoints: number,
    preferredTaskId?: string,
    options?: { attemptNumber?: number; timedOut?: boolean; answersTag?: string }
  ) => Promise<boolean>;
  onRequestQuizRetry?: (
    weekNumber: number,
    reason: string,
    preferredTaskId?: string
  ) => Promise<boolean>;
  onOpenReadingPlan?: () => void;
  onOpenMyRank: () => void;
  onOpenReminders: () => void;
  onLogout: () => void;
  onFeedback: (msg: string) => void;
  myReferralCode?: string;
  inactivityStatus?: UserInactivityStatus | null;
}

const FREQUENCY_SECTIONS: Array<{
  frequency: TaskFrequency;
  titleAr: string;
  subtitleAr: string;
}> = [
  { frequency: 'daily', titleAr: 'المهام اليومية', subtitleAr: 'تُجدَّد كل يوم' },
  { frequency: 'weekly', titleAr: 'المهام الأسبوعية', subtitleAr: 'حسب منهج كل أسبوع' },
  { frequency: 'once', titleAr: 'مهام مرة في التحدي', subtitleAr: 'مرة واحدة خلال الصوم' },
];

export const DailyTasksScreen: React.FC<DailyTasksScreenProps> = ({
  user,
  rankEntry,
  allTasks,
  userSubmissions,
  appConfig,
  reminderSettings,
  activeAdminReminder,
  onDismissAdminReminder,
  onSubmitTask,
  onSubmitAutoQuiz,
  onRequestQuizRetry,
  onOpenMyRank,
  onOpenReminders,
  onLogout,
  onFeedback,
  myReferralCode,
  inactivityStatus,
}) => {
  const today = useMemo(() => todayFastDate(), []);
  const currentDay = FastCalendar.currentFastDayIndex(today);
  const isBeforeStart = FastCalendar.isBeforeStart(today);
  const isAfterEnd = FastCalendar.isAfterEnd(today);
  const isWithinWindow = !isBeforeStart && !isAfterEnd;
  const daysToStart = FastCalendar.daysUntilStart(today);
  const daysToEnd = FastCalendar.daysRemainingToFeast(today);
  const fastProgress = Math.min(Math.max(currentDay / FastCalendar.FAST_DAYS_COUNT, 0), 1);

  const [expandedTaskId, setExpandedTaskId] = useState<string | null>(null);
  const [selectedTaskForSheet, setSelectedTaskForSheet] = useState<ChallengeTask | null>(null);
  const [sheetInitialNote, setSheetInitialNote] = useState('');
  const [activeAutoQuiz, setActiveAutoQuiz] = useState<{
    weekNumber: number;
    taskId: string;
  } | null>(null);
  const [showBookReader, setShowBookReader] = useState(false);
  const [showBibleReader, setShowBibleReader] = useState(false);
  const [highlightMissing, setHighlightMissing] = useState(false);

  const [notifPermission, setNotifPermission] = useState<NotificationPermission>(() =>
    getNotificationPermission()
  );
  const [notifPromptDismissed, setNotifPromptDismissed] = useState<boolean>(() =>
    localStore.isNotifPromptDismissed()
  );

  const { activeWeek } = useMemo(() => getActiveSyllabusWeek(today), [today]);
  const todayOfficialBible = useMemo(() => getTodayOfficialBiblePlan(today), [today]);
  const todayDevotion = useMemo(() => getTodayAutoDevotion(today), [today]);
  const dailyJesusPrayers = useMemo(() => getDailyJesusPrayers(today, 10), [today]);
  const todayKey = useMemo(() => FastCalendar.periodKeyForTask('daily', today), [today]);
  const enabledQuizWeeks = useMemo(() => getEnabledQuizWeeks(appConfig), [appConfig]);

  const activeTasks = useMemo(
    () =>
      allTasks
        .filter((t) => FastCalendar.isTaskVisibleOnDate(t, today))
        .sort((a, b) => a.sortOrder - b.sortOrder),
    [allTasks, today]
  );

  const bibleTask = useMemo(
    () => activeTasks.find((t) => t.id === 'task_bible_reading') ?? null,
    [activeTasks]
  );
  const incarnationTask = useMemo(
    () => activeTasks.find((t) => t.id === 'task_incarnation_book') ?? null,
    [activeTasks]
  );

  const getSubmissionForTask = (task: ChallengeTask | null): TaskSubmission | null => {
    if (!task) return null;
    const pk = FastCalendar.periodKeyForTask(task.frequency, today);
    return userSubmissions.find((s) => s.taskId === task.id && s.periodKey === pk) ?? null;
  };

  const bibleSubToday = getSubmissionForTask(bibleTask);
  const isBibleLocked =
    isAfterEnd || bibleSubToday?.status === 'pending' || bibleSubToday?.status === 'approved';

  const incarnationSubThisWeek = getSubmissionForTask(incarnationTask);
  const isIncarnationLocked =
    isAfterEnd ||
    incarnationSubThisWeek?.status === 'pending' ||
    incarnationSubThisWeek?.status === 'approved';

  const showNotifPrompt =
    isNotificationSupported() && notifPermission === 'default' && !notifPromptDismissed;

  const handleEnableNotifications = async () => {
    const result = await requestBrowserNotificationPermission();
    setNotifPermission(result);
    if (result === 'granted') {
      onFeedback('تم تفعيل الإشعارات بنجاح! سيصلك تنبيه فوري عند اعتماد نقاطك 🎉');
    } else {
      onFeedback('يمكنك تفعيل الإشعارات لاحقاً من أيقونة الجرس بالأعلى');
    }
  };

  const eligibleTasks = useMemo(
    () => activeTasks.filter((t) => !FastCalendar.isTaskLiturgicallySuspended(t, today)),
    [activeTasks, today]
  );

  const isTaskCompletedNow = (task: ChallengeTask): boolean => {
    if (task.id === 'task_weekly_exam_incarnation' || task.id === 'task_weekly_quiz') {
      if (
        enabledQuizWeeks.some((w) =>
          Boolean(findUserAutoQuizSubmission(userSubmissions, user.id, w, today))
        )
      ) {
        return true;
      }
    }
    const periodKey = FastCalendar.periodKeyForTask(task.frequency, today);
    const sub = userSubmissions.find((s) => s.taskId === task.id && s.periodKey === periodKey);
    return Boolean(sub && (sub.status === 'approved' || sub.status === 'pending'));
  };

  const missingTaskIds = useMemo(() => {
    const ids = new Set<string>();
    for (const task of eligibleTasks) {
      if (!isTaskCompletedNow(task)) {
        ids.add(task.id);
      }
    }
    return ids;
  }, [eligibleTasks, userSubmissions, today, enabledQuizWeeks, user.id]);

  const completedNowCount = eligibleTasks.length - missingTaskIds.size;
  const missingDailyCount = useMemo(
    () => eligibleTasks.filter((t) => t.frequency === 'daily' && missingTaskIds.has(t.id)).length,
    [eligibleTasks, missingTaskIds]
  );
  const missingWeeklyCount = useMemo(
    () => eligibleTasks.filter((t) => t.frequency === 'weekly' && missingTaskIds.has(t.id)).length,
    [eligibleTasks, missingTaskIds]
  );
  const missingOnceCount = useMemo(
    () => eligibleTasks.filter((t) => t.frequency === 'once' && missingTaskIds.has(t.id)).length,
    [eligibleTasks, missingTaskIds]
  );

  const completionRatio = eligibleTasks.length === 0 ? 0 : completedNowCount / eligibleTasks.length;

  const handleToggleHighlightMissing = () => {
    if (missingTaskIds.size === 0) {
      setHighlightMissing(false);
      onFeedback('أحسنت! أتممت جميع المهام المتاحة حالياً 🎉');
      return;
    }
    setHighlightMissing((prev) => !prev);
  };

  // Strictly ordered task sections: Daily -> Weekly -> Once (no category filters needed)
  const visibleSections = useMemo(() => {
    const weekNumber = FastCalendar.weekIndexForDate(today);
    const weekWindowAr = FastCalendar.currentWeekDateWindowAr(today);
    return FREQUENCY_SECTIONS.map((section) => ({
      ...section,
      subtitleAr:
        section.frequency === 'weekly'
          ? `الأسبوع ${weekNumber} • ${weekWindowAr}`
          : section.frequency === 'once'
            ? FastCalendar.CHALLENGE_DATE_RANGE_SHORT_AR
            : section.subtitleAr,
      tasks: activeTasks.filter((t) => t.frequency === section.frequency),
    })).filter((section) => section.tasks.length > 0);
  }, [activeTasks, today]);

  // Compact SVG Ring geometry (56px)
  const ringRadius = 23;
  const ringCircumference = 2 * Math.PI * ringRadius;
  const ringOffset = ringCircumference * (1 - completionRatio);

  const daySubtitle = isBeforeStart
    ? `وضع تجريبي 🧪 • التحدي يبدأ خلال ${daysToStart} يوم (30/11)`
    : isAfterEnd
      ? 'انتهى التحدي يوم 5 يناير 2027 🎉'
      : `اليوم ${currentDay} من ${FastCalendar.FAST_DAYS_COUNT} • متبقي ${daysToEnd} يوم`;

  const getDefaultNoteForTask = (task: ChallengeTask): string => {
    if (task.id === 'task_bible_reading') {
      return `تمت قراءة ${todayOfficialBible.fullLabelAr}`;
    }
    if (FastCalendar.isMetanoiasOnlyTask(task)) {
      const target = getMetaniasWeeklyTarget(activeWeek.weekNumber);
      return `تمت المطانيات (${formatMetaniasCountAr(target)} على الأقل — ${activeWeek.titleAr})`;
    }
    if (FastCalendar.isAbstinenceFastingTask(task)) {
      const fastingTime = formatFastingEndTimeAr(activeWeek.weekNumber);
      if (FastCalendar.isFastingMetanoiasSplitActive(today)) {
        return `تم الصوم الانقطاعي حتى ${fastingTime} على الأقل — ${activeWeek.titleAr}`;
      }
      const target = getMetaniasWeeklyTarget(activeWeek.weekNumber);
      return `تم الصوم الانقطاعي حتى ${fastingTime} والميطانيات (${formatMetaniasCountAr(target)} على الأقل — ${activeWeek.titleAr})`;
    }
    if (task.id === 'task_jesus_prayer' || task.title.includes('صلاة يسوع')) {
      const target = getJesusPrayerWeeklyTarget(activeWeek.weekNumber);
      const counted = getStoredJesusPrayerCount(user.id, todayKey);
      return counted > 0
        ? `تمت صلاة يسوع (${counted} مرة بالعداد اليوم — هدف ${activeWeek.titleAr}: ${target})`
        : `تمت صلاة يسوع (${target} مرة على الأقل — ${activeWeek.titleAr})`;
    }
    if (task.id === 'task_incarnation_book') {
      return `تمت قراءة ورد ${activeWeek.titleAr} من كتاب «في تجسد الكلمة»`;
    }
    if (task.id === 'task_weekly_exam_incarnation' || task.id === 'task_weekly_quiz') {
      return `${activeWeek.titleAr} (${activeWeek.examDateAr}) — إنجيل + كتاب في تجسد الكلمة`;
    }
    return '';
  };

  const openTaskSubmission = (task: ChallengeTask, customNote?: string) => {
    setSheetInitialNote(customNote !== undefined ? customNote : getDefaultNoteForTask(task));
    setSelectedTaskForSheet(task);
  };

  return (
    <div className="mx-auto max-w-[640px] space-y-2.5 px-3.5 pt-2.5 pb-36">
      {selectedTaskForSheet && (
        <TaskSubmissionSheet
          task={selectedTaskForSheet}
          initialNote={sheetInitialNote}
          onDismiss={() => {
            setSelectedTaskForSheet(null);
            setSheetInitialNote('');
          }}
          onConfirmSubmit={(note) => {
            onSubmitTask(selectedTaskForSheet, note);
            setSelectedTaskForSheet(null);
            setSheetInitialNote('');
          }}
        />
      )}

      {activeAutoQuiz && (
        <AutoWeeklyQuizModal
          quiz={getAutoWeeklyQuiz(activeAutoQuiz.weekNumber)}
          userId={user.id}
          quizState={getUserAutoQuizState(
            userSubmissions,
            user.id,
            activeAutoQuiz.weekNumber,
            today
          )}
          onSubmitResult={(weekNumber, correctCount, totalItems, earnedPoints, options) =>
            onSubmitAutoQuiz(
              weekNumber,
              correctCount,
              totalItems,
              earnedPoints,
              activeAutoQuiz.taskId,
              options
            )
          }
          onRequestRetry={
            onRequestQuizRetry
              ? (weekNumber, reason) =>
                  onRequestQuizRetry(weekNumber, reason, activeAutoQuiz.taskId)
              : undefined
          }
          onClose={() => setActiveAutoQuiz(null)}
        />
      )}

      {showBookReader && (
        <InAppBookPdfReaderModal
          initialWeekNumber={activeWeek.weekNumber}
          activeWeekNumber={activeWeek.weekNumber}
          points={incarnationTask?.points ?? 200}
          isLocked={isIncarnationLocked}
          statusLabel={
            incarnationSubThisWeek?.status === 'approved' ||
            incarnationSubThisWeek?.status === 'pending'
              ? FastCalendar.lockedTaskBannerAr('weekly', incarnationSubThisWeek.status, today)
              : undefined
          }
          onDismiss={() => setShowBookReader(false)}
          onLogWeekReading={
            incarnationTask
              ? (week) => {
                  setShowBookReader(false);
                  if (
                    incarnationSubThisWeek?.status === 'approved' ||
                    incarnationSubThisWeek?.status === 'pending'
                  ) {
                    onFeedback(
                      FastCalendar.lockedTaskNoticeAr('weekly', incarnationSubThisWeek.status, today)
                    );
                    return;
                  }
                  openTaskSubmission(
                    incarnationTask,
                    `تمت قراءة ورد ${week.titleAr} من كتاب «في تجسد الكلمة»`
                  );
                }
              : undefined
          }
        />
      )}

      {showBibleReader && (
        <InAppBibleChapterReaderModal
          initialDayNumber={todayOfficialBible.dayNumber}
          todayDayNumber={todayOfficialBible.dayNumber}
          points={bibleTask?.points ?? 100}
          isLocked={isBibleLocked}
          statusLabel={
            bibleSubToday?.status === 'approved' || bibleSubToday?.status === 'pending'
              ? FastCalendar.lockedTaskBannerAr('daily', bibleSubToday.status, today)
              : undefined
          }
          onDismiss={() => setShowBibleReader(false)}
          onLogBibleReading={
            bibleTask
              ? (dayPlan) => {
                  setShowBibleReader(false);
                  openTaskSubmission(bibleTask, `تمت قراءة ${dayPlan.fullLabelAr}`);
                }
              : undefined
          }
        />
      )}

      {/* Compact Nativity Hero Welcome Card */}
      <section className="relative overflow-hidden rounded-[20px] shadow-md">
        <img
          src={APP_ASSETS.nativityHero}
          alt="نجمة بيت لحم لصوم الميلاد المجيد"
          className="absolute inset-0 h-full w-full object-cover"
        />
        <div className="absolute inset-0 bg-gradient-to-b from-midnight-dark/70 to-midnight-dark/95" />

        <div className="relative flex flex-col gap-2 px-3 py-2.5 text-white">
          <div className="flex items-center justify-between gap-2">
            <div className="min-w-0 flex-1 space-y-1">
              <div className="flex flex-wrap items-center gap-1.5">
                <h2 className="truncate text-[15px] font-extrabold text-white">
                  أهلاً يا {user.fullName} ✨
                </h2>
                {rankEntry && (
                  <button
                    type="button"
                    onClick={onOpenMyRank}
                    className="inline-flex shrink-0 items-center gap-1 rounded-full border border-gold-bright/50 bg-burgundy px-2 py-0.5 text-[10.5px] font-bold text-white shadow-xs transition hover:opacity-95 active:scale-95"
                  >
                    <Trophy className="h-3 w-3 text-gold-bright" />
                    <span>
                      #{rankEntry.rank}
                      {rankEntry.isTied ? ' مكرر' : ''}
                    </span>
                  </button>
                )}
              </div>

              {/* Compact Day Subtitle + Inline Score Pills up top */}
              <div className="flex flex-wrap items-center gap-1.5">
                <span className="inline-flex items-center gap-1 rounded-lg bg-gold-warm px-2 py-0.5 text-[10.5px] font-extrabold text-midnight-dark shadow-2xs">
                  <span>{isBeforeStart ? '🧪 تجريبي' : '✅ المعتمدة'}</span>
                  <span className="text-xs font-black">{rankEntry?.totalApprovedPoints ?? 0}</span>
                </span>
                <span className="inline-flex items-center gap-1 rounded-lg border border-gold-bright/45 bg-white/12 px-2 py-0.5 text-[10.5px] font-bold text-gold-bright backdrop-blur-xs">
                  <span>⏳ معلقة</span>
                  <span className="text-xs font-black text-white">
                    {rankEntry?.pendingPoints ?? 0}
                  </span>
                </span>
                <span className="truncate text-[10.5px] font-medium text-white/80">
                  {daySubtitle}
                </span>
              </div>
            </div>

            {/* Interactive Circular Progress Gauge — Tap to highlight missing tasks */}
            <button
              type="button"
              data-testid="toggle_missing_tasks_highlight"
              onClick={handleToggleHighlightMissing}
              title="اضغط لتمييز المهام الناقصة اليومية والأسبوعية"
              aria-pressed={highlightMissing}
              className={`relative flex h-[54px] w-[54px] shrink-0 cursor-pointer items-center justify-center rounded-full transition-all active:scale-95 ${
                highlightMissing
                  ? 'bg-rose-500/20 ring-2 ring-rose-400 shadow-sm shadow-rose-500/30'
                  : 'hover:bg-white/10'
              }`}
            >
              <svg className="h-full w-full -rotate-90" viewBox="0 0 56 56">
                <circle
                  cx="28"
                  cy="28"
                  r={ringRadius}
                  fill="none"
                  stroke="rgba(255,255,255,0.2)"
                  strokeWidth="5"
                />
                <circle
                  cx="28"
                  cy="28"
                  r={ringRadius}
                  fill="none"
                  stroke={highlightMissing ? '#FB7185' : '#E5BF70'}
                  strokeWidth="5"
                  strokeLinecap="round"
                  strokeDasharray={ringCircumference}
                  strokeDashoffset={ringOffset}
                  className="transition-all duration-500 ease-out"
                />
              </svg>
              <div className="absolute inset-0 flex flex-col items-center justify-center">
                <span className="text-[11px] font-extrabold leading-none text-white">
                  {completedNowCount}/{eligibleTasks.length}
                </span>
                <span
                  className={`mt-0.5 text-[8.5px] font-bold ${
                    highlightMissing ? 'text-rose-200' : 'text-gold-bright'
                  }`}
                >
                  {highlightMissing ? 'الناقصة' : 'مُنجَز'}
                </span>
              </div>
            </button>
          </div>

          {/* Inline Active Missing-Tasks Highlight Indicator */}
          {highlightMissing && missingTaskIds.size > 0 && (
            <div
              data-testid="missing_tasks_highlight_banner"
              className="flex items-center justify-between gap-2 rounded-xl border border-rose-400/60 bg-rose-500/20 px-2.5 py-1.5 text-[11px] font-bold text-rose-100"
            >
              <span className="truncate">
                🔴 المهام الناقصة مظلّلة ({missingTaskIds.size}):{' '}
                {[
                  missingDailyCount > 0 ? `${missingDailyCount} يومية` : null,
                  missingWeeklyCount > 0 ? `${missingWeeklyCount} أسبوعية` : null,
                  missingOnceCount > 0 ? `${missingOnceCount} مرة بالصوم` : null,
                ]
                  .filter(Boolean)
                  .join(' • ')}
              </span>
              <button
                type="button"
                onClick={() => setHighlightMissing(false)}
                className="inline-flex shrink-0 items-center gap-0.5 rounded-full bg-white/15 px-2 py-0.5 text-[10px] font-extrabold text-white transition hover:bg-white/25"
              >
                <X className="h-3 w-3" />
                <span>إلغاء</span>
              </button>
            </div>
          )}

          {/* Slim 37-day fast progress bar */}
          <div className="h-1 w-full overflow-hidden rounded-full bg-white/20">
            <div
              className="h-full rounded-full bg-gold-bright transition-all duration-500"
              style={{ width: `${Math.round(fastProgress * 100)}%` }}
            />
          </div>
        </div>
      </section>

      {/* Automatic Day 6 / Day 7 Consecutive Inactivity Warning Banner */}
      {inactivityStatus &&
        (inactivityStatus.stage === 'warning_day_6' ||
          inactivityStatus.stage === 'warning_day_7') && (() => {
          const isFinalDay = inactivityStatus.stage === 'warning_day_7';
          const { title, body } = buildInactivityWarningContent(
            inactivityStatus.stage,
            user.fullName
          );
          return (
            <section
              data-testid="inactivity_warning_banner"
              className={`rounded-[18px] border-2 p-3 shadow-sm ${
                isFinalDay
                  ? 'border-rose-500 bg-rose-50 text-rose-950'
                  : 'border-amber-500 bg-amber-50 text-amber-950'
              }`}
            >
              <div className="flex items-start gap-2.5">
                <div
                  className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-xl text-white shadow-xs ${
                    isFinalDay ? 'bg-rose-600' : 'bg-amber-600'
                  }`}
                >
                  <AlertCircle className="h-5 w-5" />
                </div>
                <div className="min-w-0 flex-1 space-y-1">
                  <div className="flex flex-wrap items-center justify-between gap-1">
                    <span
                      className={`inline-flex items-center rounded-full px-2 py-0.5 text-[10px] font-extrabold text-white ${
                        isFinalDay ? 'bg-rose-600' : 'bg-amber-600'
                      }`}
                    >
                      {isFinalDay
                        ? 'اليوم 7 والأخير • الحذف نهاية اليوم'
                        : 'اليوم 6 • متبقي يوم واحد فقط'}
                    </span>
                    <span className="text-[10px] font-bold opacity-80">
                      آخر نشاط: {inactivityStatus.lastActivityIso}
                    </span>
                  </div>
                  <h3 className="text-xs font-extrabold">{title}</h3>
                  <p className="text-[11px] leading-relaxed font-medium opacity-95">
                    {body}
                  </p>
                </div>
              </div>
            </section>
          );
        })()}

      {/* Compact Single-Row Share & Referral Bonus Shortcut */}
      {myReferralCode && (
        <button
          type="button"
          data-testid="daily_referral_shortcut_banner"
          onClick={onOpenMyRank}
          className="flex w-full items-center justify-between gap-2 rounded-[14px] border border-gold-warm/55 bg-gradient-to-l from-gold-warm/15 via-white to-parchment px-3 py-1.5 text-right shadow-2xs transition hover:border-gold-warm active:scale-[0.99]"
        >
          <span className="truncate text-[11px] font-extrabold text-midnight">
            🎁 شارك التحدي واكسب <span className="text-burgundy">+150 نقطة</span> عن كل صديق فعّال 7 أيام
          </span>
          <span
            dir="ltr"
            className="shrink-0 rounded-lg bg-midnight px-2 py-0.5 font-mono text-[11px] font-black tracking-wider text-gold-bright"
          >
            #{myReferralCode}
          </span>
        </button>
      )}

      {/* Warm Direct Encouraging Reminder from Challenge Servants */}
      {activeAdminReminder && (
        <section
          data-testid="active_admin_reminder_banner"
          className="relative overflow-hidden rounded-[20px] border-2 border-gold-warm/70 bg-gradient-to-br from-status-pendingBg via-white to-parchment p-3.5 shadow-sm"
        >
          <div className="flex items-start gap-2.5">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-midnight text-gold-bright shadow-xs">
              <BellRing className="h-5 w-5" />
            </div>
            <div className="min-w-0 flex-1 space-y-1">
              <div className="flex flex-wrap items-center justify-between gap-1.5">
                <span className="inline-flex items-center gap-1 rounded-full bg-gold-warm/25 px-2 py-0.5 text-[10px] font-extrabold text-midnight-dark">
                  <Sparkles className="h-3 w-3 text-gold-warm" />
                  <span>رسالة تشجيعية من خدام التحدي</span>
                </span>
                <span className="text-[10px] font-medium text-ink-muted">
                  {formatTimestampArabic(activeAdminReminder.sentAt)}
                </span>
              </div>
              <h3 className="text-sm font-extrabold text-midnight-dark">
                {activeAdminReminder.title}
              </h3>
              <p className="whitespace-pre-line text-xs leading-relaxed text-ink-deep">
                {activeAdminReminder.message}
              </p>
              <div className="pt-1.5">
                <button
                  type="button"
                  data-testid="dismiss_admin_reminder_button"
                  onClick={() => onDismissAdminReminder?.(activeAdminReminder.id)}
                  className="inline-flex h-9 items-center gap-1.5 rounded-xl bg-midnight px-3.5 text-xs font-bold text-white shadow-xs transition hover:bg-midnight-dark active:scale-95"
                >
                  <CheckCircle2 className="h-3.5 w-3.5 text-gold-bright" />
                  <span>شكراً! سأبدأ الآن ✓</span>
                </button>
              </div>
            </div>
          </div>
        </section>
      )}

      {/* One-tap Points Approval Notification Prompt */}
      {showNotifPrompt && (
        <section className="flex items-center gap-2.5 rounded-[18px] border border-gold-warm/45 bg-white px-3 py-2.5 shadow-xs">
          <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-xl bg-status-pendingBg text-gold-warm">
            <BellRing className="h-4 w-4" />
          </div>
          <p className="min-w-0 flex-1 text-[11px] font-bold leading-snug text-ink-deep">
            فعّل إشعارات اعتماد النقاط ليصلك تنبيه فوري عند الموافقة
          </p>
          <button
            type="button"
            onClick={handleEnableNotifications}
            className="shrink-0 rounded-xl bg-midnight px-3 py-1.5 text-[11px] font-bold text-white transition hover:bg-midnight-dark active:scale-95"
          >
            تفعيل
          </button>
          <button
            type="button"
            aria-label="إخفاء"
            onClick={() => {
              localStore.dismissNotifPrompt();
              setNotifPromptDismissed(true);
            }}
            className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-ink-muted hover:bg-parchment-variant"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        </section>
      )}

      {/* Compact Trial Mode Banner — disappears automatically on Nov 30, 2026 */}
      {!isWithinWindow && (
        <section
          className={`rounded-[16px] border px-3 py-2 ${
            isBeforeStart
              ? 'border-gold-warm/70 bg-status-pendingBg'
              : 'border-burgundy/45 bg-burgundy/10'
          }`}
        >
          <p
            className={`text-xs font-extrabold ${
              isBeforeStart ? 'text-midnight-dark' : 'text-burgundy'
            }`}
          >
            {isBeforeStart
              ? `الوضع التجريبي 🧪 (متبقي ${daysToStart} يوم على بداية التحدي الرسمي 30/11)`
              : 'انتهت فترة تحدي طريق المزود يوم 5 يناير 2027 🎉'}
          </p>
          <p className="mt-0.5 text-[11px] leading-snug text-ink-deep/85">
            {isBeforeStart
              ? 'جرّب المهام بحرية الآن؛ يختفي هذا التنويه تلقائياً يوم 30 نوفمبر وتبدأ النتائج الرسمية من الصفر.'
              : 'يمكنك متابعة مركزك وسجلك بانتظار إعلان الفائزين الـ 10!'}
          </p>
        </section>
      )}

      {/* Prominent Daily Verse + Coptic Orthodox Church Father Quote Card */}
      <DailyVerseBanner
        verseText={todayDevotion.verseText}
        reference={todayDevotion.verseRef}
        fatherQuote={todayDevotion.fatherQuote}
        fatherName={todayDevotion.fatherName}
        chapterLabel={todayDevotion.chapterLabel}
        onShare={async (text) => {
          const msg = await shareOrCopyText(text, 'تحدي طريق المزود ✨');
          if (msg) onFeedback(msg);
        }}
      />

      {/* Strictly Ordered Compact Grouped Task Sections: Daily -> Weekly -> Once */}
      <div className="space-y-3 pt-0.5">
        {visibleSections.map((section) => {
          const sectionMissingCount = section.tasks.filter((t) => missingTaskIds.has(t.id)).length;
          return (
          <div key={section.frequency} className="space-y-1.5">
            <div className="flex flex-wrap items-center justify-between gap-x-2 gap-y-0.5 px-1">
              <div className="flex items-center gap-1.5">
                <span className="h-2 w-2 rounded-full bg-gold-warm" />
                <h4 className="text-[13px] font-extrabold text-midnight">{section.titleAr}</h4>
                <span className="rounded-full bg-midnight/10 px-2 py-0.5 text-[10px] font-bold text-midnight">
                  {section.tasks.length}
                </span>
                {highlightMissing && sectionMissingCount > 0 && (
                  <span className="rounded-full border border-rose-300 bg-rose-50 px-2 py-0.5 text-[10px] font-extrabold text-rose-700">
                    {sectionMissingCount} ناقصة
                  </span>
                )}
              </div>
              <span
                data-testid={`section_window_${section.frequency}`}
                className="text-[10.5px] font-semibold text-midnight/75"
              >
                {section.subtitleAr}
              </span>
            </div>

            <div className="space-y-1.5">
              {section.tasks.map((task) => {
                const periodKey = FastCalendar.periodKeyForTask(task.frequency, today);
                const existingSub = userSubmissions.find(
                  (s) => s.taskId === task.id && s.periodKey === periodKey
                );
                const status = existingSub?.status ?? null;
                const isLiturgicallySuspended = FastCalendar.isTaskLiturgicallySuspended(task, today);
                const isLocked =
                  isAfterEnd ||
                  isLiturgicallySuspended ||
                  status === 'pending' ||
                  status === 'approved';
                const isExpanded = expandedTaskId === task.id;

                const isBibleTask = task.id === 'task_bible_reading';
                const isMetanoiasOnlyTask = FastCalendar.isMetanoiasOnlyTask(task);
                const isAbstinenceFastingTask = FastCalendar.isAbstinenceFastingTask(task);
                const isMetaniasPanelTask = isAbstinenceFastingTask || isMetanoiasOnlyTask;
                const metaniasPanelMode: 'both' | 'fasting' | 'metanias' = isMetanoiasOnlyTask
                  ? 'metanias'
                  : FastCalendar.isFastingMetanoiasSplitActive(today)
                    ? 'fasting'
                    : 'both';
                const isJesusPrayerTask =
                  task.id === 'task_jesus_prayer' || task.title.includes('صلاة يسوع');
                const isIncarnationTask = task.id === 'task_incarnation_book';
                const isWeeklyExamTask =
                  task.id === 'task_weekly_exam_incarnation' || task.id === 'task_weekly_quiz';

                const enabledQuizSubs = isWeeklyExamTask
                  ? enabledQuizWeeks
                      .map((w) => findUserAutoQuizSubmission(userSubmissions, user.id, w, today))
                      .filter((s): s is TaskSubmission => Boolean(s))
                  : [];

                const effectiveStatus = enabledQuizSubs.some((s) => s.status === 'approved')
                  ? 'approved'
                  : enabledQuizSubs.some((s) => s.status === 'pending')
                    ? 'pending'
                    : status;

                const isMissingHighlighted = highlightMissing && missingTaskIds.has(task.id);

                const borderClass = isMissingHighlighted
                  ? 'border-rose-400 bg-rose-50/70 ring-1 ring-rose-300/75'
                  : isLiturgicallySuspended
                    ? 'border-gold-warm/65 bg-status-pendingBg/25'
                    : isExpanded
                      ? 'border-midnight/50 bg-white ring-1 ring-midnight/10'
                      : effectiveStatus === 'approved'
                        ? 'border-status-approved/55 bg-white'
                        : effectiveStatus === 'pending'
                          ? 'border-gold-warm/65 bg-white'
                          : effectiveStatus === 'rejected'
                            ? 'border-burgundy/60 bg-white'
                            : 'border-parchment-border bg-white';

                const iconCircleClass = isMissingHighlighted
                  ? 'bg-rose-500/15 text-rose-600'
                  : isLiturgicallySuspended
                    ? 'bg-gold-warm/18 text-gold-warm'
                    : effectiveStatus === 'approved'
                      ? 'bg-status-approved/15 text-status-approved'
                      : effectiveStatus === 'pending'
                        ? 'bg-gold-warm/18 text-gold-warm'
                        : effectiveStatus === 'rejected'
                          ? 'bg-burgundy/15 text-burgundy'
                          : 'bg-midnight/10 text-midnight';

                return (
                  <div
                    key={task.id}
                    data-missing-highlighted={isMissingHighlighted ? 'true' : 'false'}
                    className={`overflow-hidden rounded-[16px] border transition-all ${borderClass} ${
                      isExpanded ? 'shadow-md' : 'shadow-2xs hover:border-midnight/30'
                    }`}
                  >
                    {/* Slim Single-Line Collapsed Header Row (Tap to Expand/Collapse) */}
                    <button
                      type="button"
                      onClick={() =>
                        setExpandedTaskId((prev) => (prev === task.id ? null : task.id))
                      }
                      aria-expanded={isExpanded}
                      className="flex min-h-[50px] w-full items-center gap-2.5 px-3 py-2 text-right transition hover:bg-parchment/35 active:bg-parchment/60"
                    >
                      <div
                        className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-full ${iconCircleClass}`}
                      >
                        {isLiturgicallySuspended ? (
                          <Lock className="h-[17px] w-[17px]" />
                        ) : effectiveStatus === 'approved' ? (
                          <CheckCircle2 className="h-[18px] w-[18px]" />
                        ) : effectiveStatus === 'pending' ? (
                          <Hourglass className="h-[18px] w-[18px]" />
                        ) : effectiveStatus === 'rejected' ? (
                          <AlertCircle className="h-[18px] w-[18px]" />
                        ) : (
                          <TaskIcon iconKey={task.iconKey} className="h-[18px] w-[18px]" />
                        )}
                      </div>

                      <div className="min-w-0 flex-1">
                        <h4
                          className={`line-clamp-2 text-[13.5px] font-bold leading-snug ${
                            isLiturgicallySuspended
                              ? 'text-ink-muted'
                              : isMissingHighlighted
                                ? 'text-rose-950'
                                : 'text-ink-deep'
                          }`}
                        >
                          {task.title}
                        </h4>
                        {FastCalendar.taskDateWindowBadgeAr(task.frequency, today) && (
                          <p
                            data-testid={`task_date_window_${task.id}`}
                            className="mt-0.5 flex items-center gap-1 text-[10px] font-semibold text-midnight/70"
                          >
                            <Calendar className="h-2.5 w-2.5 shrink-0 text-gold-warm" />
                            <span className="truncate">
                              {FastCalendar.taskDateWindowBadgeAr(task.frequency, today)}
                            </span>
                          </p>
                        )}
                      </div>

                      <div className="flex shrink-0 items-center gap-1.5">
                        {isLiturgicallySuspended ? (
                          <span className="rounded-full border border-gold-warm/45 bg-status-pendingBg px-2.5 py-0.5 text-[10px] font-extrabold text-midnight-dark">
                            {FastCalendar.WEEKEND_FASTING_SUSPENDED_BADGE_AR}
                          </span>
                        ) : (
                          <>
                            {isMissingHighlighted && (
                              <span className="rounded-full border border-rose-300 bg-rose-100 px-2 py-0.5 text-[10px] font-extrabold text-rose-700">
                                ناقصة
                              </span>
                            )}
                            {isWeeklyExamTask && enabledQuizWeeks.length > 0 && effectiveStatus === null && (
                              <span className="rounded-full bg-burgundy px-2 py-0.5 text-[10px] font-bold text-white">
                                مفتوحة
                              </span>
                            )}
                            <span className="rounded-full bg-status-pendingBg px-2 py-0.5 text-[11px] font-extrabold text-gold-warm">
                              +{task.points}
                            </span>
                          </>
                        )}
                        <ChevronDown
                          className={`h-4 w-4 text-ink-muted transition-transform duration-200 ${
                            isExpanded ? 'rotate-180 text-midnight' : ''
                          }`}
                        />
                      </div>
                    </button>

                    {/* Visible Coptic Orthodox Liturgical Weekend Notice (Saturday & Sunday) */}
                    {isLiturgicallySuspended && !isExpanded && (
                      <div
                        data-testid="weekend_fasting_liturgical_strip"
                        className="border-t border-gold-warm/30 bg-status-pendingBg/60 px-3 py-2 text-[11px] font-bold leading-relaxed text-midnight-dark"
                      >
                        ⛪ {FastCalendar.WEEKEND_FASTING_SUSPENDED_SHORT_AR}
                      </div>
                    )}

                    {/* Expandable Details & Actions Drawer */}
                    {isExpanded && (
                      <div className="space-y-2.5 border-t border-parchment-outline/70 bg-parchment/20 px-3 pt-2.5 pb-3">
                        {isLiturgicallySuspended && (
                          <div
                            data-testid="weekend_fasting_liturgical_notice"
                            className="space-y-1 rounded-2xl border border-gold-warm/60 bg-status-pendingBg/85 p-3 text-right"
                          >
                            <p className="text-xs font-extrabold text-midnight-dark">
                              {FastCalendar.WEEKEND_FASTING_SUSPENDED_TITLE_AR}
                            </p>
                            <p className="text-[11.5px] font-semibold leading-relaxed text-ink-deep">
                              {FastCalendar.WEEKEND_FASTING_SUSPENDED_NOTICE_AR}
                            </p>
                          </div>
                        )}

                        {(task.description.trim() ||
                          FastCalendar.taskScheduleNoteAr(task.frequency, today)) && (
                          <div className="space-y-1">
                            {task.description.trim() && (
                              <p className="text-xs leading-relaxed text-ink-muted">
                                {task.description}
                              </p>
                            )}
                            {FastCalendar.taskScheduleNoteAr(task.frequency, today) && (
                              <p
                                data-testid={`task_schedule_note_${task.id}`}
                                className="flex items-start gap-1.5 rounded-lg border border-gold-warm/35 bg-gold-warm/10 px-2.5 py-1 text-[11px] font-bold leading-snug text-midnight"
                              >
                                <Calendar className="mt-0.5 h-3 w-3 shrink-0 text-gold-warm" />
                                <span>
                                  {FastCalendar.taskScheduleNoteAr(task.frequency, today)}
                                </span>
                              </p>
                            )}
                          </div>
                        )}

                        {/* INLINE: Progressive Weekly Fasting / Metanias Goal */}
                        {isMetaniasPanelTask && (
                          <MetaniasWeeklyPanel activeWeek={activeWeek} mode={metaniasPanelMode} />
                        )}

                        {/* INLINE: Progressive Weekly Jesus Prayer Goal (50 -> 75 -> 100 -> 125 -> 150) + Tap Counter + 10 Daily Petitions */}
                        {isJesusPrayerTask && (
                          <JesusPrayerDailyPanel
                            activeWeek={activeWeek}
                            dailyPrayers={dailyJesusPrayers}
                            userId={user.id}
                            todayKey={todayKey}
                          />
                        )}

                        {/* INLINE: Daily Bible Plan + In-App Chapter Reader */}
                        {isBibleTask && (
                          <div
                            onClick={(e) => e.stopPropagation()}
                            className="space-y-2 rounded-2xl border border-midnight/20 bg-white p-3"
                          >
                            <div className="flex flex-wrap items-center justify-between gap-1.5">
                              <span className="text-[11px] font-extrabold text-midnight">
                                📖 ورد اليوم ({activeWeek.titleAr} • {todayOfficialBible.dateLabelAr})
                              </span>
                              <span className="rounded-full bg-midnight/10 px-2 py-0.5 text-[10px] font-bold text-midnight">
                                {todayOfficialBible.shortLabelAr}
                              </span>
                            </div>
                            <p className="text-xs font-bold text-ink-deep">
                              {todayOfficialBible.fullLabelAr}
                            </p>
                            <p className="text-[11px] leading-relaxed text-ink-muted">
                              منهج الأسبوع: {activeWeek.bibleRangeAr}
                            </p>
                            <div className="flex flex-wrap items-center gap-2 pt-0.5">
                              <button
                                type="button"
                                onClick={() => setShowBibleReader(true)}
                                className="inline-flex h-10 flex-1 items-center justify-center gap-1.5 rounded-xl bg-midnight px-3 text-xs font-bold text-white shadow-xs transition hover:bg-midnight-dark active:scale-[0.98]"
                              >
                                <BookOpen className="h-4 w-4 text-gold-bright" />
                                <span>اقرأ إصحاح اليوم داخل التطبيق</span>
                              </button>
                              <button
                                type="button"
                                onClick={onOpenReminders}
                                className="inline-flex h-10 items-center gap-1 rounded-xl border border-midnight/25 bg-white px-3 text-[11px] font-bold text-midnight transition hover:bg-parchment-variant"
                              >
                                <Clock className="h-3.5 w-3.5" />
                                <span>
                                  {formatTimeArabic(
                                    reminderSettings.bibleReadingHour,
                                    reminderSettings.bibleReadingMinute
                                  )}
                                </span>
                              </button>
                            </div>
                          </div>
                        )}

                        {/* INLINE: Weekly "On the Incarnation" Reading + In-App PDF Reader */}
                        {isIncarnationTask && (
                          <div
                            onClick={(e) => e.stopPropagation()}
                            className="space-y-2 rounded-2xl border border-burgundy/25 bg-status-pendingBg/50 p-3"
                          >
                            <div className="flex flex-wrap items-center justify-between gap-1.5">
                              <span className="text-[11px] font-extrabold text-burgundy">
                                📚 ورد {activeWeek.titleAr} ({activeWeek.dateRangeAr})
                              </span>
                              <span className="rounded-full bg-burgundy/12 px-2 py-0.5 text-[10px] font-bold text-burgundy">
                                ص {activeWeek.pdfStartPage} – {activeWeek.pdfEndPage} بالملف
                              </span>
                            </div>
                            <p className="text-xs font-semibold leading-relaxed text-ink-deep">
                              {activeWeek.incarnationBookAr}
                            </p>
                            <button
                              type="button"
                              onClick={() => setShowBookReader(true)}
                              className="inline-flex h-10 w-full items-center justify-center gap-1.5 rounded-xl bg-burgundy px-3 text-xs font-bold text-white shadow-xs transition hover:opacity-95 active:scale-[0.98]"
                            >
                              <BookMarked className="h-4 w-4 text-gold-bright" />
                              <span>اقرأ ورد هذا الأسبوع من الكتاب داخل التطبيق</span>
                            </button>
                          </div>
                        )}

                        {/* INLINE: Automatic 100-Question Weekly Quizzes */}
                        {isWeeklyExamTask && (
                          <div
                            onClick={(e) => e.stopPropagation()}
                            className="space-y-2.5 rounded-2xl border border-burgundy/25 bg-burgundy/5 p-3 text-xs"
                          >
                            <div className="flex flex-wrap items-center justify-between gap-1.5">
                              <span className="font-extrabold text-midnight">
                                {activeWeek.titleAr} ({activeWeek.dateRangeAr})
                              </span>
                              <span className="inline-flex items-center gap-1 rounded-full bg-burgundy/12 px-2 py-0.5 text-[10px] font-bold text-burgundy">
                                <Calendar className="h-3 w-3" />
                                {activeWeek.examLabelAr}: {activeWeek.examDateAr}
                              </span>
                            </div>
                            <p className="text-[11px] leading-relaxed text-ink-deep">
                              <span className="font-bold text-midnight">الإنجيل: </span>
                              {activeWeek.bibleRangeAr}
                            </p>
                            <p className="text-[11px] leading-relaxed text-ink-deep">
                              <span className="font-bold text-burgundy">كتاب تجسد الكلمة: </span>
                              {activeWeek.incarnationBookAr}
                            </p>

                            {(() => {
                              const reviewUnlockedWeeks = [1, 2, 3, 4, 5].filter((w) =>
                                getUserAutoQuizState(userSubmissions, user.id, w, today).canReviewAnswers
                              );
                              const displayedQuizWeeks = Array.from(
                                new Set([...enabledQuizWeeks, ...reviewUnlockedWeeks])
                              ).sort((a, b) => a - b);

                              if (displayedQuizWeeks.length === 0) {
                                return (
                                  <div className="flex items-center gap-2 rounded-xl border border-parchment-outline bg-white/90 px-3 py-2.5 text-[11px] font-semibold text-ink-muted">
                                    <Lock className="h-4 w-4 shrink-0 text-gold-warm" />
                                    <span>
                                      لا توجد مسابقة مفعّلة حالياً — ستظهر هنا تلقائياً فور تفعيلها من خدام التحدي
                                    </span>
                                  </div>
                                );
                              }

                              return (
                                <div className="space-y-2.5 pt-1">
                                  {/* Activated Quiz Rules Alert Banner */}
                                  {enabledQuizWeeks.length > 0 && (
                                    <div className="rounded-xl border border-amber-300 bg-amber-50/90 p-3 text-[11px] leading-relaxed text-amber-950 space-y-1">
                                      <div className="flex items-center gap-1.5 font-extrabold text-amber-900">
                                        <AlertCircle className="h-4 w-4 shrink-0 text-amber-700" />
                                        <span>تنبيهات هامة قبل بدء المسابقة (50 اختيار + 50 صح وخطأ):</span>
                                      </div>
                                      <p>
                                        ⏱️ المدة <strong>45 دقيقة فقط</strong> من لحظة الضغط على «ابدأ» وتُغلق وتُرسل الإجابات تلقائياً عند انتهاء الوقت.
                                      </p>
                                      <p>
                                        🚫 <strong>ممنوع عمل Refresh (تحديث)</strong> للصفحة حتى لا يغلق الامتحان وتُحتسب المحاولة. يُفضّل الفتح من رابط الويب على <strong>لابتوب أو كمبيوتر</strong>.
                                      </p>
                                      <p>
                                        📖 <strong>امتحان مفتوح</strong> (الإنجيل + كتاب في تجسد الكلمة) لكن من خارج الجهاز الذي تمتحن عليه — وتُحتسب أعلى درجة بعد اعتماد الأدمن.
                                      </p>
                                      <p className="rounded-lg bg-burgundy/10 border border-burgundy/25 px-2 py-1 font-extrabold text-burgundy">
                                        🔒 من الأسبوع الثاني: الحد الأقصى <strong>محاولتان فقط (2)</strong>، ولا يُسمح بالمحاولة الثانية إلا بعد الرجوع للأدمن وتوضيح سبب الإعادة والحصول على موافقته.
                                      </p>
                                    </div>
                                  )}

                                  {displayedQuizWeeks.map((weekNum) => {
                                    const quiz = getAutoWeeklyQuiz(weekNum);
                                    const qState = getUserAutoQuizState(
                                      userSubmissions,
                                      user.id,
                                      weekNum,
                                      today
                                    );
                                    return (
                                      <div
                                        key={weekNum}
                                        className="space-y-2 rounded-xl border border-burgundy/20 bg-white p-2.5 shadow-2xs"
                                      >
                                        <div className="flex flex-wrap items-center justify-between gap-1.5">
                                          <span className="text-xs font-extrabold text-midnight">
                                            {quiz.titleAr}
                                          </span>
                                          <span className="rounded-full bg-gold-warm/20 px-2 py-0.5 text-[10px] font-bold text-midnight">
                                            50 اختيار + 50 ص/خ • 45 د • {qState.maxAttempts} محاولات
                                          </span>
                                        </div>
                                        <p className="text-[11px] text-ink-muted">{quiz.subtitleAr}</p>

                                        {qState.isApproved ? (
                                          <div className="flex flex-wrap items-center justify-between gap-2 pt-0.5">
                                            <span className="inline-flex items-center gap-1 rounded-full bg-status-approvedBg px-2.5 py-1 text-[11px] font-extrabold text-status-approved">
                                              <CheckCircle2 className="h-3.5 w-3.5" />
                                              <span>
                                                تم الاعتماد: {qState.bestPoints ?? 0} / {quiz.maxPoints} نقطة
                                              </span>
                                            </span>
                                            {qState.canReviewAnswers ? (
                                              <button
                                                type="button"
                                                data-testid={`review_auto_quiz_w${weekNum}`}
                                                onClick={() =>
                                                  setActiveAutoQuiz({
                                                    weekNumber: weekNum,
                                                    taskId: task.id,
                                                  })
                                                }
                                                className="inline-flex h-10 items-center gap-1.5 rounded-xl border border-midnight/25 bg-midnight px-3 text-[11px] font-bold text-white shadow-2xs transition hover:opacity-95"
                                              >
                                                <Eye className="h-3.5 w-3.5 text-gold-bright" />
                                                <span>مراجعة إجاباتك النهائية</span>
                                              </button>
                                            ) : (
                                              <span className="inline-flex items-center gap-1 rounded-xl border border-parchment-outline bg-parchment/50 px-2.5 py-1.5 text-[10.5px] font-semibold text-ink-muted">
                                                <Lock className="h-3 w-3 text-gold-warm" />
                                                <span>مراجعة الإجابات مغلقة من الأدمن</span>
                                              </span>
                                            )}
                                          </div>
                                        ) : (
                                        <div className="space-y-1.5 pt-0.5">
                                          {qState.isPending && (
                                            <div className="flex flex-wrap items-center justify-between gap-1.5 rounded-lg bg-status-pendingBg/80 px-2.5 py-1.5 text-[11px] font-extrabold text-status-pending">
                                              <span className="inline-flex items-center gap-1">
                                                <Hourglass className="h-3.5 w-3.5" />
                                                <span>
                                                  بانتظار اعتماد الأدمن • أعلى درجة: {qState.bestPoints ?? 0} / {quiz.maxPoints}
                                                </span>
                                              </span>
                                              <span>
                                                المحاولات: {qState.attemptsUsed}/{qState.maxAttempts}
                                              </span>
                                            </div>
                                          )}

                                          {qState.retryApprovedByAdmin && qState.canAttempt && (
                                            <div className="flex items-start gap-1.5 rounded-lg border border-emerald-300 bg-emerald-50 px-2.5 py-1.5 text-[11px] font-bold text-emerald-900">
                                              <Unlock className="mt-0.5 h-3.5 w-3.5 shrink-0 text-emerald-700" />
                                              <span>
                                                {qState.maxAttempts <= 2
                                                  ? 'تمت موافقة الأدمن على فتح المحاولة الثانية'
                                                  : `تمت موافقة الأدمن على فتح محاولة إضافية (حتى ${qState.maxAttempts} محاولات)`}
                                                {qState.retryApprovalReason
                                                  ? ` — السبب: «${qState.retryApprovalReason}»`
                                                  : ''}
                                              </span>
                                            </div>
                                          )}

                                          {qState.needsAdminApprovalForRetry && (
                                            <div className="rounded-lg border border-amber-300 bg-amber-50/90 px-2.5 py-1.5 text-[11px] font-bold text-amber-950">
                                              {qState.retryRequested
                                                ? `⏳ تم إرسال طلب المحاولة الثانية للأدمن${
                                                    qState.retryRequestReason
                                                      ? ` («${qState.retryRequestReason}»)`
                                                      : ''
                                                  } — بانتظار الموافقة`
                                                : '🔒 المحاولة الثانية مغلقة — تتطلب موافقة الأدمن بعد توضيح سبب الإعادة'}
                                            </div>
                                          )}

                                          {qState.canAttempt ? (
                                            <button
                                              type="button"
                                              disabled={isAfterEnd}
                                              onClick={() =>
                                                setActiveAutoQuiz({
                                                  weekNumber: weekNum,
                                                  taskId: task.id,
                                                })
                                              }
                                              className="inline-flex h-11 w-full items-center justify-center gap-1.5 rounded-xl bg-burgundy px-3 text-xs font-bold text-white shadow-xs transition hover:opacity-95 active:scale-[0.98] disabled:opacity-50"
                                            >
                                              <ClipboardCheck className="h-4 w-4 text-gold-bright" />
                                              <span>
                                                {isAfterEnd
                                                  ? 'انتهت فترة التحدي'
                                                  : qState.retryApprovedByAdmin
                                                    ? `ابدأ المحاولة ${qState.attemptsUsed + 1} (مفتوحة بموافقة الأدمن • ${qState.attemptsUsed + 1}/${qState.maxAttempts})`
                                                    : qState.attemptsUsed > 0
                                                      ? `محاولة إضافية لتحسين الدرجة (متبقي ${qState.remainingAttempts} من ${qState.maxAttempts})`
                                                      : `ابدأ ${quiz.titleAr} (45 دقيقة • ${
                                                          qState.requiresAdminRetryApproval
                                                            ? 'محاولتان — الثانية بموافقة الأدمن'
                                                            : `${qState.maxAttempts} محاولات`
                                                        })`}
                                              </span>
                                            </button>
                                          ) : qState.needsAdminApprovalForRetry ? (
                                            <button
                                              type="button"
                                              onClick={() =>
                                                setActiveAutoQuiz({
                                                  weekNumber: weekNum,
                                                  taskId: task.id,
                                                })
                                              }
                                              className="inline-flex h-10 w-full items-center justify-center gap-1.5 rounded-xl border border-burgundy/40 bg-burgundy/10 px-3 text-xs font-extrabold text-burgundy transition hover:bg-burgundy hover:text-white"
                                            >
                                              <Lock className="h-3.5 w-3.5" />
                                              <span>
                                                {qState.retryRequested
                                                  ? 'عرض حالة طلب المحاولة الثانية'
                                                  : 'طلب المحاولة الثانية من الأدمن (مع توضيح السبب)'}
                                              </span>
                                            </button>
                                          ) : (
                                            <div className="flex items-center justify-center gap-1.5 rounded-xl border border-parchment-outline bg-parchment/50 px-3 py-2 text-[11px] font-bold text-ink-muted">
                                              <Hourglass className="h-3.5 w-3.5 shrink-0 text-gold-warm" />
                                              <span>
                                                استُخدمت الـ {qState.maxAttempts} محاولات — بانتظار اعتماد الأدمن
                                              </span>
                                            </div>
                                          )}
                                        </div>
                                      )}
                                    </div>
                                  );
                                })}
                              </div>
                            );
                          })()}
                          </div>
                        )}

                        {status === 'rejected' && existingSub?.adminNote?.trim() && (
                          <p className="rounded-xl bg-status-rejectedBg px-3 py-1.5 text-xs font-medium text-burgundy">
                            ملاحظة الخادم: {existingSub.adminNote}
                          </p>
                        )}

                        {isWeeklyExamTask ? (
                          <div className="flex items-center gap-1.5 rounded-xl bg-white px-3 py-2 border border-parchment-outline/70">
                            <Sparkles className="h-3.5 w-3.5 shrink-0 text-gold-warm" />
                            <span className="text-[11px] font-bold text-midnight">
                              تُحتسب أعلى درجة وتُضاف للرصيد بعد اعتماد الأدمن (من الأسبوع الثاني: محاولتان فقط والثانية بموافقة الأدمن)
                            </span>
                          </div>
                        ) : (
                          <div className="space-y-2 pt-0.5">
                            {(status === 'approved' || status === 'pending') && (
                              <div
                                className={`flex items-start gap-2 rounded-xl border px-3 py-2 text-[11px] font-bold leading-relaxed ${
                                  status === 'approved'
                                    ? 'border-status-approved/30 bg-status-approvedBg/70 text-status-approved'
                                    : 'border-gold-warm/35 bg-status-pendingBg/70 text-status-pending'
                                }`}
                              >
                                {status === 'approved' ? (
                                  <CheckCircle2 className="mt-0.5 h-3.5 w-3.5 shrink-0" />
                                ) : (
                                  <Hourglass className="mt-0.5 h-3.5 w-3.5 shrink-0" />
                                )}
                                <span>
                                  {FastCalendar.lockedTaskBannerAr(task.frequency, status, today)}
                                </span>
                              </div>
                            )}

                            <div className="flex items-center justify-between gap-2">
                              {isLiturgicallySuspended ? (
                                <span className="text-[11px] font-bold text-midnight-dark">
                                  موقوفة تلقائياً يومَي السبت والأحد
                                </span>
                              ) : status ? (
                                <StatusBadge status={status} />
                              ) : (
                                <span className="text-[11px] text-ink-muted">
                                  {isAfterEnd
                                    ? 'انتهت فترة التحدي (5/1/2027)'
                                    : isBeforeStart
                                      ? 'اضغط للتجربة في الوضع التجريبي 🧪'
                                      : 'اضغط لتسجيل إنجازك الآن'}
                                </span>
                              )}

                              <button
                                type="button"
                                disabled={isAfterEnd}
                                aria-disabled={isLocked}
                                onClick={(e) => {
                                  e.stopPropagation();
                                  if (isAfterEnd) return;
                                  if (isLiturgicallySuspended) {
                                    onFeedback(FastCalendar.WEEKEND_FASTING_SUSPENDED_NOTICE_AR);
                                    return;
                                  }
                                  if (status === 'approved' || status === 'pending') {
                                    onFeedback(
                                      FastCalendar.lockedTaskNoticeAr(task.frequency, status, today)
                                    );
                                    return;
                                  }
                                  openTaskSubmission(task);
                                }}
                                className={`inline-flex h-11 shrink-0 items-center gap-1.5 rounded-2xl px-4 text-xs font-bold transition ${
                                  isLocked
                                    ? 'border border-parchment-outline bg-parchment-variant/80 text-ink-muted hover:bg-parchment-variant'
                                    : 'bg-midnight text-white shadow-sm hover:bg-midnight-dark active:scale-95'
                                }`}
                              >
                                {isLocked && !isAfterEnd && <Lock className="h-3.5 w-3.5" />}
                                <span>
                                  {isLiturgicallySuspended
                                    ? FastCalendar.WEEKEND_FASTING_SUSPENDED_BUTTON_AR
                                    : status === 'approved' || status === 'pending'
                                      ? FastCalendar.lockedButtonLabelAr(task.frequency, status)
                                      : isAfterEnd
                                        ? 'انتهى التحدي'
                                        : status === 'rejected'
                                          ? 'إعادة التسجيل'
                                          : isBeforeStart
                                            ? 'تجربة التسجيل 🧪'
                                            : 'تسجيل الإنجاز'}
                                </span>
                              </button>
                            </div>
                          </div>
                        )}
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          </div>
          );
        })}
      </div>

      {/* Logout Footer */}
      <div className="flex justify-center pt-1">
        <button
          type="button"
          onClick={onLogout}
          className="inline-flex min-h-[44px] items-center gap-1.5 rounded-xl px-4 text-xs font-semibold text-ink-muted transition hover:bg-parchment-variant hover:text-ink-deep"
        >
          <LogOut className="h-4 w-4" />
          <span>تسجيل الخروج / التبديل لحساب آخر</span>
        </button>
      </div>
    </div>
  );
};
