import React, { useMemo, useState } from 'react';
import {
  AlertCircle,
  BookMarked,
  BookOpen,
  CalendarDays,
  CheckCircle2,
  Eye,
  HelpCircle,
  Hourglass,
  Lock,
  PlayCircle,
  Sparkles,
  Trophy,
  Unlock,
} from 'lucide-react';
import type { AppConfig, ChallengeTask, TaskSubmission } from '../types';
import { FastCalendar, todayFastDate } from '../lib/fastCalendar';
import {
  WEEKLY_SYLLABUS,
  getOfficialDailyChapter,
  getSyllabusForWeek,
  isQuizHighlightDay,
} from '../lib/readingPlan';
import {
  getAutoWeeklyQuiz,
  getEnabledQuizWeeks,
  getUserAutoQuizState,
} from '../lib/autoContent';
import { StatusBadge, TaskSubmissionSheet } from '../components/SharedUi';
import { AutoWeeklyQuizModal } from '../components/AutoWeeklyQuizModal';

interface ReadingPlanScreenProps {
  userId: string;
  allTasks: ChallengeTask[];
  userSubmissions: TaskSubmission[];
  appConfig: AppConfig;
  onSubmitTask: (task: ChallengeTask, note: string) => void;
  onSubmitAutoQuiz: (
    weekNumber: number,
    correctCount: number,
    totalItems: number,
    earnedPoints: number,
    preferredTaskId?: string,
    options?: { attemptNumber?: number; timedOut?: boolean }
  ) => Promise<boolean>;
  onRequestQuizRetry?: (
    weekNumber: number,
    reason: string,
    preferredTaskId?: string
  ) => Promise<boolean>;
  onFeedback?: (msg: string) => void;
}

export const ReadingPlanScreen: React.FC<ReadingPlanScreenProps> = ({
  userId,
  allTasks,
  userSubmissions,
  appConfig,
  onSubmitTask,
  onSubmitAutoQuiz,
  onRequestQuizRetry,
  onFeedback,
}) => {
  const today = useMemo(() => todayFastDate(), []);
  const isAfterEnd = FastCalendar.isAfterEnd(today);
  const isQuizToday = useMemo(() => isQuizHighlightDay(today), [today]);
  const officialChapter = useMemo(() => getOfficialDailyChapter(today), [today]);
  const activeWeekNum = Math.min(Math.max(appConfig.activeWeek || 1, 1), 5);
  const activeSyllabus = useMemo(() => getSyllabusForWeek(activeWeekNum), [activeWeekNum]);
  const enabledQuizWeeks = useMemo(() => getEnabledQuizWeeks(appConfig), [appConfig]);

  const [expandedWeek, setExpandedWeek] = useState<number>(activeWeekNum);
  const [selectedTaskForSheet, setSelectedTaskForSheet] = useState<ChallengeTask | null>(null);
  const [sheetInitialNote, setSheetInitialNote] = useState('');
  const [activeAutoQuizWeek, setActiveAutoQuizWeek] = useState<number | null>(null);

  const incarnationTask = useMemo(
    () => allTasks.find((t) => t.id === 'task_incarnation_book' && t.isActive) ?? null,
    [allTasks]
  );

  const weeklyPeriodKey = FastCalendar.periodKeyForTask('weekly', today);
  const incarnationSub = useMemo(
    () =>
      incarnationTask
        ? userSubmissions.find(
            (s) => s.taskId === incarnationTask.id && s.periodKey === weeklyPeriodKey
          ) ?? null
        : null,
    [incarnationTask, userSubmissions, weeklyPeriodKey]
  );

  const isIncarnationLocked =
    isAfterEnd || incarnationSub?.status === 'pending' || incarnationSub?.status === 'approved';

  const activeAutoQuizData = useMemo(() => getAutoWeeklyQuiz(activeWeekNum), [activeWeekNum]);
  const isActiveWeekQuizEnabled = enabledQuizWeeks.includes(activeWeekNum);
  const activeWeekQuizState = useMemo(
    () => getUserAutoQuizState(userSubmissions, userId, activeWeekNum, today),
    [userSubmissions, userId, activeWeekNum, today]
  );

  return (
    <div className="mx-auto max-w-[640px] space-y-4 px-4 pt-3.5 pb-40">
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

      {activeAutoQuizWeek !== null && (
        <AutoWeeklyQuizModal
          quiz={getAutoWeeklyQuiz(activeAutoQuizWeek)}
          userId={userId}
          quizState={getUserAutoQuizState(userSubmissions, userId, activeAutoQuizWeek, today)}
          onSubmitResult={(weekNumber, correctCount, totalItems, earnedPoints, options) =>
            onSubmitAutoQuiz(
              weekNumber,
              correctCount,
              totalItems,
              earnedPoints,
              'task_weekly_exam_incarnation',
              options
            )
          }
          onRequestRetry={
            onRequestQuizRetry
              ? (weekNumber, reason) =>
                  onRequestQuizRetry(weekNumber, reason, 'task_weekly_exam_incarnation')
              : undefined
          }
          onClose={() => setActiveAutoQuizWeek(null)}
        />
      )}

      {/* Header Timeline Card */}
      <section className="rounded-[24px] bg-gradient-to-br from-midnight-dark via-midnight to-midnight-dark p-5 text-white shadow-lg">
        <div className="flex items-center gap-2 text-gold-bright">
          <BookMarked className="h-5 w-5 shrink-0" />
          <span className="text-xs font-bold">خطة القراءة والمسابقة الأسبوعية</span>
        </div>
        <h2 className="font-amiri mt-1.5 text-2xl font-bold text-white">
          الكتاب المقدس وكتاب «في تجسد الكلمة»
        </h2>
        <p className="mt-1 text-xs leading-relaxed text-white/85">
          للقديس أثناسيوس الرسولي • الإثنين 30 نوفمبر 2026 حتى الثلاثاء 5 يناير 2027 (37 يوماً / 5 أسابيع)
        </p>

        {/* Today's Official Daily Chapter Chip */}
        <div className="mt-3.5 flex flex-wrap items-center gap-2">
          <span className="inline-flex items-center gap-1.5 rounded-full border border-gold-bright/45 bg-white/10 px-3 py-1 text-xs font-bold text-gold-bright">
            <BookOpen className="h-3.5 w-3.5" />
            <span>
              {officialChapter.isBeforeChallenge
                ? `بداية الخطة (اليوم 1): ${officialChapter.shortLabelAr}`
                : `ورد اليوم: ${officialChapter.fullLabelAr}`}
            </span>
          </span>
          <span className="inline-flex items-center gap-1 rounded-full bg-gold-warm px-3 py-1 text-xs font-extrabold text-midnight-dark">
            <Sparkles className="h-3.5 w-3.5" />
            <span>الأسبوع النشط: {activeSyllabus.shortLabelAr}</span>
          </span>
        </div>
      </section>

      {/* Active Week Highlight Card with Quick Submission Actions */}
      <section className="space-y-3 rounded-[24px] border-2 border-gold-warm bg-white p-4 shadow-md">
        <div className="flex items-center justify-between gap-2">
          <div>
            <span className="inline-block rounded-full bg-gold-warm/20 px-2.5 py-0.5 text-[11px] font-extrabold text-midnight">
              المقرر الحالي النشط ✨
            </span>
            <h3 className="mt-1 text-lg font-extrabold text-midnight">
              {activeSyllabus.titleAr}
            </h3>
            <p className="text-xs font-semibold text-ink-muted">
              <CalendarDays className="ml-1 inline h-3.5 w-3.5 text-gold-warm" />
              {activeSyllabus.dateRangeAr}
            </p>
          </div>
          {isQuizToday && (
            <span className="rounded-xl bg-burgundy px-2.5 py-1.5 text-center text-[11px] font-bold text-white shadow-sm">
              موعد المسابقة اليوم! 🎯
            </span>
          )}
        </div>

        {/* Syllabus Breakdown */}
        <div className="space-y-2.5">
          <div className="rounded-2xl border border-midnight/15 bg-parchment/55 p-3">
            <p className="text-[11px] font-bold text-midnight">📖 الكتاب المقدس</p>
            <p className="mt-0.5 text-sm font-extrabold text-ink-deep">
              {activeSyllabus.bibleTitleAr}
            </p>
            <p className="text-xs text-ink-muted">{activeSyllabus.bibleDetailAr}</p>
          </div>

          <div className="rounded-2xl border border-gold-warm/40 bg-status-pendingBg/65 p-3">
            <p className="text-[11px] font-bold text-gold-warm">
              📚 كتاب «في تجسد الكلمة» — القديس أثناسيوس الرسولي
            </p>
            <p className="mt-0.5 text-sm font-extrabold text-ink-deep">
              {activeSyllabus.patristicTitleAr}
            </p>
            <p className="text-xs font-semibold text-ink-muted">{activeSyllabus.patristicDetailAr}</p>

            {incarnationTask && (
              <div className="mt-2.5 space-y-2 border-t border-gold-warm/25 pt-2.5">
                {(incarnationSub?.status === 'approved' || incarnationSub?.status === 'pending') && (
                  <p className="rounded-xl bg-white/80 px-2.5 py-1.5 text-[11px] font-bold text-midnight">
                    {FastCalendar.lockedTaskBannerAr('weekly', incarnationSub.status, today)}
                  </p>
                )}
                <div className="flex items-center justify-between gap-2">
                  {incarnationSub ? (
                    <StatusBadge status={incarnationSub.status} />
                  ) : (
                    <span className="text-xs font-bold text-gold-warm">
                      +{incarnationTask.points} نقطة أسبوعياً
                    </span>
                  )}
                  <button
                    type="button"
                    disabled={isAfterEnd}
                    aria-disabled={isIncarnationLocked}
                    onClick={() => {
                      if (isAfterEnd) return;
                      if (
                        incarnationSub?.status === 'approved' ||
                        incarnationSub?.status === 'pending'
                      ) {
                        onFeedback?.(
                          FastCalendar.lockedTaskNoticeAr('weekly', incarnationSub.status, today)
                        );
                        return;
                      }
                      setSheetInitialNote(
                        `أتممت قراءة ورد ${activeSyllabus.titleAr} من كتاب في تجسد الكلمة (${activeSyllabus.patristicTitleAr} • ${activeSyllabus.patristicDetailAr})`
                      );
                      setSelectedTaskForSheet(incarnationTask);
                    }}
                    className={`h-10 rounded-xl px-3.5 text-xs font-bold transition ${
                      isIncarnationLocked
                        ? 'border border-parchment-outline bg-parchment-variant text-ink-muted'
                        : 'bg-midnight text-white shadow-sm hover:bg-midnight-dark'
                    }`}
                  >
                    {incarnationSub?.status === 'approved' || incarnationSub?.status === 'pending'
                      ? FastCalendar.lockedButtonLabelAr('weekly', incarnationSub.status)
                      : 'تسجيل قراءة الكتاب'}
                  </button>
                </div>
              </div>
            )}
          </div>

          {/* Automatic Weekly Quiz Card */}
          <div className="rounded-2xl border border-burgundy/35 bg-burgundy/8 p-3.5 space-y-2.5">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-1.5 text-burgundy">
                <Trophy className="h-4 w-4 shrink-0" />
                <p className="text-xs font-extrabold">
                  {activeAutoQuizData.titleAr} • {activeSyllabus.quizDateAr}
                </p>
              </div>
              <span className="rounded-full bg-burgundy px-2.5 py-0.5 text-[11px] font-bold text-white">
                50 اختيار + 50 ص/خ • 45 د
              </span>
            </div>

            <p className="text-xs leading-relaxed text-ink-muted">
              {activeAutoQuizData.subtitleAr} — 100 سؤال (200 نقطة) • تايمر 45 دقيقة •{' '}
              {activeWeekQuizState.requiresAdminRetryApproval
                ? `حد أقصى محاولتان (2) — والمحاولة الثانية بموافقة الأدمن بعد توضيح السبب`
                : `حتى ${activeWeekQuizState.maxAttempts} محاولات وتُحتسب أعلى درجة بعد اعتماد الأدمن`}
              .
            </p>

            {isActiveWeekQuizEnabled && !activeWeekQuizState.isApproved && (
              <div className="rounded-xl border border-amber-300 bg-amber-50/90 p-2.5 text-[11px] leading-relaxed text-amber-950 space-y-1">
                <div className="flex items-center gap-1.5 font-extrabold text-amber-900">
                  <AlertCircle className="h-3.5 w-3.5 shrink-0 text-amber-700" />
                  <span>تنبيه قبل الدخول:</span>
                </div>
                <p>
                  ممنوع عمل Refresh أثناء الحل، ويُفضّل الفتح من لابتوب أو كمبيوتر. الامتحان مفتوح (الإنجيل والكتاب من خارج الجهاز) والوقت 45 دقيقة فقط.
                </p>
                {activeWeekQuizState.requiresAdminRetryApproval && (
                  <p className="font-extrabold text-burgundy">
                    🔒 من الأسبوع الثاني: محاولتان فقط (2)، والمحاولة الثانية لا تُفتح إلا بموافقة الأدمن بعد توضيح سبب الإعادة.
                  </p>
                )}
              </div>
            )}

            <div>
              {activeWeekQuizState.isApproved ? (
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="inline-flex items-center gap-1 rounded-full bg-status-approvedBg px-3 py-1 text-xs font-extrabold text-status-approved">
                    <CheckCircle2 className="h-4 w-4" />
                    <span>
                      تم الاعتماد: {activeWeekQuizState.bestPoints ?? 0} / {activeAutoQuizData.maxPoints} نقطة
                    </span>
                  </span>
                  <button
                    type="button"
                    onClick={() => setActiveAutoQuizWeek(activeWeekNum)}
                    className="inline-flex h-10 items-center gap-1.5 rounded-xl border border-midnight/25 bg-white px-3.5 text-xs font-bold text-midnight hover:bg-midnight hover:text-white"
                  >
                    <Eye className="h-4 w-4" />
                    <span>مراجعة الإجابات</span>
                  </button>
                </div>
              ) : isActiveWeekQuizEnabled ? (
                <div className="space-y-2">
                  {activeWeekQuizState.isPending && (
                    <div className="flex flex-wrap items-center justify-between gap-1.5 rounded-xl bg-status-pendingBg px-3 py-1.5 text-[11px] font-extrabold text-status-pending">
                      <span className="inline-flex items-center gap-1">
                        <Hourglass className="h-3.5 w-3.5" />
                        <span>
                          بانتظار اعتماد الأدمن • أعلى درجة: {activeWeekQuizState.bestPoints ?? 0} / {activeAutoQuizData.maxPoints}
                        </span>
                      </span>
                      <span>
                        المحاولات: {activeWeekQuizState.attemptsUsed}/{activeWeekQuizState.maxAttempts}
                      </span>
                    </div>
                  )}
                  {activeWeekQuizState.retryApprovedByAdmin && activeWeekQuizState.canAttempt && (
                    <div className="flex items-start gap-1.5 rounded-xl border border-emerald-300 bg-emerald-50 px-3 py-1.5 text-[11px] font-bold text-emerald-900">
                      <Unlock className="mt-0.5 h-3.5 w-3.5 shrink-0 text-emerald-700" />
                      <span>
                        تمت موافقة الأدمن على فتح المحاولة الثانية
                        {activeWeekQuizState.retryApprovalReason
                          ? ` — السبب: «${activeWeekQuizState.retryApprovalReason}»`
                          : ''}
                      </span>
                    </div>
                  )}
                  {activeWeekQuizState.needsAdminApprovalForRetry && (
                    <div className="rounded-xl border border-amber-300 bg-amber-50 px-3 py-1.5 text-[11px] font-bold text-amber-950">
                      {activeWeekQuizState.retryRequested
                        ? `⏳ تم إرسال طلب المحاولة الثانية للأدمن${
                            activeWeekQuizState.retryRequestReason
                              ? ` («${activeWeekQuizState.retryRequestReason}»)`
                              : ''
                          } — بانتظار الموافقة`
                        : '🔒 المحاولة الثانية مغلقة — تتطلب موافقة الأدمن بعد توضيح سبب الإعادة'}
                    </div>
                  )}
                  {activeWeekQuizState.canAttempt ? (
                    <button
                      type="button"
                      disabled={isAfterEnd}
                      onClick={() => setActiveAutoQuizWeek(activeWeekNum)}
                      className="inline-flex h-11 w-full items-center justify-center gap-1.5 rounded-xl bg-burgundy px-3 text-xs font-bold text-white shadow-sm transition hover:opacity-95 disabled:opacity-50"
                    >
                      <PlayCircle className="h-4 w-4 text-gold-bright" />
                      <span>
                        {isAfterEnd
                          ? 'انتهت فترة التحدي'
                          : activeWeekQuizState.retryApprovedByAdmin
                            ? `ابدأ المحاولة الثانية (مفتوحة بموافقة الأدمن • 2/${activeWeekQuizState.maxAttempts})`
                            : activeWeekQuizState.attemptsUsed > 0
                              ? `محاولة إضافية لتحسين الدرجة (متبقي ${activeWeekQuizState.remainingAttempts} من ${activeWeekQuizState.maxAttempts})`
                              : `ابدأ ${activeAutoQuizData.titleAr} (45 دقيقة • ${
                                  activeWeekQuizState.requiresAdminRetryApproval
                                    ? 'محاولتان — الثانية بموافقة الأدمن'
                                    : `${activeWeekQuizState.maxAttempts} محاولات`
                                })`}
                      </span>
                    </button>
                  ) : activeWeekQuizState.needsAdminApprovalForRetry ? (
                    <button
                      type="button"
                      onClick={() => setActiveAutoQuizWeek(activeWeekNum)}
                      className="inline-flex h-10 w-full items-center justify-center gap-1.5 rounded-xl border border-burgundy/40 bg-burgundy/10 px-3.5 text-xs font-extrabold text-burgundy hover:bg-burgundy hover:text-white"
                    >
                      <Lock className="h-4 w-4" />
                      <span>
                        {activeWeekQuizState.retryRequested
                          ? 'عرض حالة طلب المحاولة الثانية'
                          : 'طلب المحاولة الثانية من الأدمن (توضيح السبب)'}
                      </span>
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() => setActiveAutoQuizWeek(activeWeekNum)}
                      className="inline-flex h-10 w-full items-center justify-center gap-1.5 rounded-xl border border-midnight/25 bg-white px-3.5 text-xs font-bold text-midnight hover:bg-midnight hover:text-white"
                    >
                      <Eye className="h-4 w-4" />
                      <span>
                        مراجعة الإجابات (استُخدمت الـ {activeWeekQuizState.maxAttempts} محاولات)
                      </span>
                    </button>
                  )}
                </div>
              ) : (
                <div className="flex items-center gap-2 rounded-xl border border-parchment-outline bg-white/85 px-3 py-2 text-xs font-semibold text-ink-muted">
                  <Lock className="h-4 w-4 shrink-0 text-gold-warm" />
                  <span>بانتظار تفعيل هذه المسابقة من خدام التحدي</span>
                </div>
              )}
            </div>
          </div>
        </div>
      </section>

      {/* Full 5-Week Syllabus Explorer */}
      <div className="space-y-2.5">
        <h3 className="text-base font-extrabold text-midnight">
          جدول الأسابيع الخمسة بالكامل (30 نوفمبر – 5 يناير)
        </h3>

        {WEEKLY_SYLLABUS.map((week) => {
          const isActive = week.weekNumber === activeWeekNum;
          const isOpen = expandedWeek === week.weekNumber;
          const weekQuiz = getAutoWeeklyQuiz(week.weekNumber);
          const isWeekQuizEnabled = enabledQuizWeeks.includes(week.weekNumber);
          const weekQuizState = getUserAutoQuizState(
            userSubmissions,
            userId,
            week.weekNumber,
            today
          );

          return (
            <div
              key={week.weekNumber}
              className={`overflow-hidden rounded-[20px] border bg-white transition ${
                isActive ? 'border-gold-warm shadow-sm' : 'border-parchment-border'
              }`}
            >
              <button
                type="button"
                onClick={() => setExpandedWeek(isOpen ? 0 : week.weekNumber)}
                className="flex w-full items-center justify-between gap-3 p-4 text-right"
              >
                <div className="flex items-center gap-3">
                  <div
                    className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl text-sm font-extrabold ${
                      isActive
                        ? 'bg-gold-warm text-midnight-dark'
                        : 'bg-midnight/10 text-midnight'
                    }`}
                  >
                    {week.weekNumber}
                  </div>
                  <div>
                    <div className="flex flex-wrap items-center gap-1.5">
                      <span className="text-sm font-extrabold text-ink-deep">
                        {week.titleAr}
                      </span>
                      {isActive && (
                        <span className="rounded-full bg-midnight px-2 py-0.5 text-[10px] font-bold text-gold-bright">
                          الأسبوع الحالي
                        </span>
                      )}
                      {weekQuizState.isApproved ? (
                        <span className="rounded-full bg-status-approvedBg px-2 py-0.5 text-[10px] font-bold text-status-approved">
                          معتمدة ({weekQuizState.bestPoints ?? 0}/200) ✓
                        </span>
                      ) : weekQuizState.isPending ? (
                        <span className="rounded-full bg-status-pendingBg px-2 py-0.5 text-[10px] font-bold text-status-pending">
                          قيد الاعتماد ({weekQuizState.bestPoints ?? 0}/200) ⏳
                        </span>
                      ) : isWeekQuizEnabled ? (
                        <span className="rounded-full bg-burgundy/12 px-2 py-0.5 text-[10px] font-bold text-burgundy">
                          المسابقة مفعّلة ✨
                        </span>
                      ) : null}
                    </div>
                    <p className="text-xs text-ink-muted">{week.dateRangeAr}</p>
                  </div>
                </div>
                <span className="text-xs font-bold text-midnight">
                  {isOpen ? 'إخفاء ▲' : 'التفاصيل ▼'}
                </span>
              </button>

              {isOpen && (
                <div className="space-y-2.5 border-t border-parchment-border bg-parchment/35 px-4 py-3 text-xs">
                  <div className="flex items-start gap-2">
                    <BookOpen className="mt-0.5 h-4 w-4 shrink-0 text-midnight" />
                    <div>
                      <span className="font-bold text-midnight">الكتاب المقدس: </span>
                      <span className="font-semibold text-ink-deep">{week.bibleTitleAr}</span>
                      <span className="text-ink-muted"> — {week.bibleDetailAr}</span>
                    </div>
                  </div>
                  <div className="flex items-start gap-2">
                    <BookMarked className="mt-0.5 h-4 w-4 shrink-0 text-gold-warm" />
                    <div>
                      <span className="font-bold text-gold-warm">كتاب «في تجسد الكلمة»: </span>
                      <span className="font-semibold text-ink-deep">{week.patristicTitleAr}</span>
                      <span className="text-ink-muted"> ({week.patristicDetailAr})</span>
                    </div>
                  </div>
                  <div className="flex items-start gap-2">
                    <HelpCircle className="mt-0.5 h-4 w-4 shrink-0 text-burgundy" />
                    <div>
                      <span className="font-bold text-burgundy">{week.quizTitleAr}: </span>
                      <span className="font-semibold text-ink-deep">
                        {week.quizDateAr} (50 اختيار + 50 ص/خ • 45 دقيقة • {weekQuiz.maxPoints} نقطة)
                      </span>
                    </div>
                  </div>

                  {weekQuizState.isApproved ? (
                    <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
                      <span className="inline-flex items-center gap-1 rounded-full bg-status-approvedBg px-2.5 py-1 text-[11px] font-bold text-status-approved">
                        <CheckCircle2 className="h-3.5 w-3.5" />
                        <span>
                          نتيجتك المعتمدة: {weekQuizState.bestPoints ?? 0} / {weekQuiz.maxPoints} نقطة
                        </span>
                      </span>
                      <button
                        type="button"
                        onClick={() => setActiveAutoQuizWeek(week.weekNumber)}
                        className="inline-flex h-9 items-center gap-1 rounded-xl border border-midnight/25 bg-white px-3 text-[11px] font-bold text-midnight hover:bg-midnight hover:text-white"
                      >
                        <Eye className="h-3.5 w-3.5" />
                        <span>مراجعة الإجابات</span>
                      </button>
                    </div>
                  ) : isWeekQuizEnabled ? (
                    <div className="space-y-2 pt-1">
                      {weekQuizState.isPending && (
                        <div className="flex flex-wrap items-center justify-between gap-1.5 rounded-xl bg-status-pendingBg px-2.5 py-1.5 text-[11px] font-bold text-status-pending">
                          <span>
                            قيد اعتماد الأدمن • الأعلى: {weekQuizState.bestPoints ?? 0}/{weekQuiz.maxPoints}
                          </span>
                          <span>
                            المحاولات: {weekQuizState.attemptsUsed}/{weekQuizState.maxAttempts}
                          </span>
                        </div>
                      )}
                      {weekQuizState.retryApprovedByAdmin && weekQuizState.canAttempt && (
                        <div className="flex items-start gap-1.5 rounded-xl border border-emerald-300 bg-emerald-50 px-2.5 py-1.5 text-[11px] font-bold text-emerald-900">
                          <Unlock className="mt-0.5 h-3.5 w-3.5 shrink-0 text-emerald-700" />
                          <span>
                            المحاولة الثانية مفتوحة بموافقة الأدمن
                            {weekQuizState.retryApprovalReason
                              ? ` («${weekQuizState.retryApprovalReason}»)`
                              : ''}
                          </span>
                        </div>
                      )}
                      {weekQuizState.needsAdminApprovalForRetry && (
                        <div className="rounded-xl border border-amber-300 bg-amber-50 px-2.5 py-1.5 text-[11px] font-bold text-amber-950">
                          {weekQuizState.retryRequested
                            ? `⏳ تم إرسال طلب المحاولة الثانية للأدمن — بانتظار الموافقة`
                            : '🔒 المحاولة الثانية مغلقة — تتطلب موافقة الأدمن بعد توضيح السبب'}
                        </div>
                      )}
                      {weekQuizState.canAttempt ? (
                        <button
                          type="button"
                          disabled={isAfterEnd}
                          onClick={() => setActiveAutoQuizWeek(week.weekNumber)}
                          className="inline-flex h-10 w-full items-center justify-center gap-1.5 rounded-xl bg-burgundy px-3 text-xs font-bold text-white shadow-xs transition hover:opacity-95 disabled:opacity-50"
                        >
                          <PlayCircle className="h-4 w-4 text-gold-bright" />
                          <span>
                            {weekQuizState.retryApprovedByAdmin
                              ? `ابدأ المحاولة الثانية (2/${weekQuizState.maxAttempts})`
                              : weekQuizState.attemptsUsed > 0
                                ? `محاولة إضافية (متبقي ${weekQuizState.remainingAttempts} من ${weekQuizState.maxAttempts})`
                                : `ابدأ ${weekQuiz.titleAr} (45 دقيقة • ${
                                    weekQuizState.requiresAdminRetryApproval
                                      ? 'محاولتان — الثانية بموافقة الأدمن'
                                      : `${weekQuizState.maxAttempts} محاولات`
                                  })`}
                          </span>
                        </button>
                      ) : weekQuizState.needsAdminApprovalForRetry ? (
                        <button
                          type="button"
                          onClick={() => setActiveAutoQuizWeek(week.weekNumber)}
                          className="inline-flex h-10 w-full items-center justify-center gap-1.5 rounded-xl border border-burgundy/40 bg-burgundy/10 px-3 text-xs font-extrabold text-burgundy hover:bg-burgundy hover:text-white"
                        >
                          <Lock className="h-3.5 w-3.5" />
                          <span>
                            {weekQuizState.retryRequested
                              ? 'عرض حالة طلب المحاولة الثانية'
                              : 'طلب المحاولة الثانية من الأدمن'}
                          </span>
                        </button>
                      ) : (
                        <button
                          type="button"
                          onClick={() => setActiveAutoQuizWeek(week.weekNumber)}
                          className="inline-flex h-10 w-full items-center justify-center gap-1.5 rounded-xl border border-midnight/25 bg-white px-3 text-xs font-bold text-midnight hover:bg-midnight hover:text-white"
                        >
                          <Eye className="h-4 w-4" />
                          <span>
                            مراجعة الإجابات (استُخدمت الـ {weekQuizState.maxAttempts} محاولات)
                          </span>
                        </button>
                      )}
                    </div>
                  ) : (
                    <div className="flex items-center gap-1.5 text-[11px] font-semibold text-ink-muted">
                      <Lock className="h-3.5 w-3.5 text-gold-warm" />
                      <span>المسابقة مغلقة حالياً بانتظار التفعيل من خدام التحدي</span>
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
};
