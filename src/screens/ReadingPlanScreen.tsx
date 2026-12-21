import React, { useMemo, useState } from 'react';
import {
  AlertCircle,
  BookMarked,
  BookOpen,
  CalendarDays,
  CheckCircle2,
  Eye,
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
import { getActiveSyllabusWeek } from '../lib/weeklySyllabus';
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
    options?: { attemptNumber?: number; timedOut?: boolean; answersTag?: string }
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
  // Always compute the real active calendar week from today (fixes stuck Week 1 issue)
  const activeWeekNum = useMemo(
    () => getActiveSyllabusWeek(today).activeWeek.weekNumber,
    [today]
  );
  const activeSyllabus = useMemo(() => getSyllabusForWeek(activeWeekNum), [activeWeekNum]);
  const enabledQuizWeeks = useMemo(() => getEnabledQuizWeeks(appConfig), [appConfig]);

  const [selectedWeek, setSelectedWeek] = useState<number>(activeWeekNum);
  const [selectedTaskForSheet, setSelectedTaskForSheet] = useState<ChallengeTask | null>(null);
  const [sheetInitialNote, setSheetInitialNote] = useState('');
  const [activeAutoQuizWeek, setActiveAutoQuizWeek] = useState<number | null>(null);

  const selectedSyllabus = useMemo(() => getSyllabusForWeek(selectedWeek), [selectedWeek]);
  const isViewingActiveWeek = selectedWeek === activeWeekNum;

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

  const selectedQuizData = useMemo(() => getAutoWeeklyQuiz(selectedWeek), [selectedWeek]);
  const isSelectedWeekQuizEnabled = enabledQuizWeeks.includes(selectedWeek);
  const selectedQuizState = useMemo(
    () => getUserAutoQuizState(userSubmissions, userId, selectedWeek, today),
    [userSubmissions, userId, selectedWeek, today]
  );

  return (
    <div className="mx-auto max-w-[640px] space-y-2.5 px-3.5 pt-2.5 pb-24">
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

      {/* Slim Executive Header Banner */}
      <section className="rounded-[20px] bg-gradient-to-br from-midnight-dark via-midnight to-midnight-dark px-3.5 py-3 text-white shadow-md">
        <div className="flex items-start justify-between gap-2">
          <div className="min-w-0">
            <div className="flex items-center gap-1.5 text-gold-bright">
              <BookMarked className="h-3.5 w-3.5 shrink-0" />
              <span className="text-[11px] font-bold">خطة القراءة والمسابقة الأسبوعية</span>
            </div>
            <h2 className="font-amiri mt-0.5 text-lg font-bold leading-snug text-white">
              الكتاب المقدس وكتاب «في تجسد الكلمة»
            </h2>
            <p className="text-[10.5px] text-white/75">
              للقديس أثناسيوس الرسولي • 30 نوفمبر 2026 – 5 يناير 2027 (5 أسابيع)
            </p>
          </div>
          <span className="inline-flex shrink-0 items-center gap-1 rounded-full bg-gold-warm px-2.5 py-1 text-[10.5px] font-extrabold text-midnight-dark shadow-xs">
            <Sparkles className="h-3 w-3" />
            <span>{activeSyllabus.shortLabelAr}</span>
          </span>
        </div>

        <div className="mt-2 flex flex-wrap items-center gap-1.5 border-t border-white/12 pt-2">
          <span className="inline-flex items-center gap-1.5 rounded-full border border-gold-bright/40 bg-white/10 px-2.5 py-0.5 text-[11px] font-bold text-gold-bright">
            <BookOpen className="h-3 w-3" />
            <span>
              {officialChapter.isBeforeChallenge
                ? `بداية الخطة (اليوم 1): ${officialChapter.shortLabelAr}`
                : `ورد اليوم: ${officialChapter.fullLabelAr}`}
            </span>
          </span>
          {isQuizToday && (
            <span className="inline-flex items-center rounded-full bg-burgundy px-2.5 py-0.5 text-[10.5px] font-bold text-white">
              موعد المسابقة اليوم 🎯
            </span>
          )}
        </div>
      </section>

      {/* Interactive 5-Week Selector Bar (Replaces Duplicate Stacked Accordions) */}
      <div
        role="tablist"
        aria-label="أسابيع خطة القراءة"
        className="grid grid-cols-5 gap-1.5 rounded-2xl border border-parchment-border bg-white p-1.5 shadow-2xs"
      >
        {WEEKLY_SYLLABUS.map((week) => {
          const isSelected = week.weekNumber === selectedWeek;
          const isCurrent = week.weekNumber === activeWeekNum;
          const wState = getUserAutoQuizState(userSubmissions, userId, week.weekNumber, today);
          const wEnabled = enabledQuizWeeks.includes(week.weekNumber);

          return (
            <button
              key={week.weekNumber}
              type="button"
              role="tab"
              aria-selected={isSelected}
              data-testid={`reading_plan_week_tab_${week.weekNumber}`}
              onClick={() => setSelectedWeek(week.weekNumber)}
              className={`relative flex flex-col items-center justify-center rounded-xl px-1 py-1.5 text-center transition ${
                isSelected
                  ? 'bg-midnight text-white shadow-xs'
                  : isCurrent
                    ? 'border border-gold-warm/70 bg-status-pendingBg/65 text-midnight hover:bg-status-pendingBg'
                    : 'bg-parchment/45 text-ink-deep hover:bg-parchment'
              }`}
            >
              <span
                className={`text-[10.5px] font-extrabold leading-tight ${
                  isSelected ? 'text-gold-bright' : 'text-midnight'
                }`}
              >
                أسبوع {week.weekNumber}
              </span>
              <span
                className={`mt-0.5 text-[9px] font-semibold leading-none ${
                  isSelected ? 'text-white/85' : 'text-ink-muted'
                }`}
              >
                {isCurrent ? 'الحالي ✨' : wState.isApproved ? 'تم ✓' : wEnabled ? 'مفتوحة' : 'مقرر'}
              </span>
              {/* Subtle status dot */}
              {(wState.isApproved || wState.isPending || wEnabled) && (
                <span
                  className={`absolute top-1 left-1 h-1.5 w-1.5 rounded-full ${
                    wState.isApproved
                      ? 'bg-status-approved'
                      : wState.isPending
                        ? 'bg-gold-warm'
                        : 'bg-burgundy'
                  }`}
                />
              )}
            </button>
          );
        })}
      </div>

      {/* Unified Compact Selected-Week Workspace Card */}
      <section className="space-y-2.5 rounded-[20px] border border-gold-warm/70 bg-white p-3.5 shadow-sm">
        {/* Selected Week Title & Date Row */}
        <div className="flex items-center justify-between gap-2 border-b border-parchment-border pb-2">
          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-1.5">
              <h3 className="text-base font-extrabold text-midnight">{selectedSyllabus.titleAr}</h3>
              {isViewingActiveWeek && (
                <span className="rounded-full bg-gold-warm/25 px-2 py-0.5 text-[10px] font-extrabold text-midnight">
                  الأسبوع الحالي النشط ✨
                </span>
              )}
            </div>
            <p className="mt-0.5 flex items-center gap-1 text-[11px] font-semibold text-ink-muted">
              <CalendarDays className="h-3 w-3 text-gold-warm" />
              <span>{selectedSyllabus.dateRangeAr}</span>
            </p>
          </div>
          {!isViewingActiveWeek && (
            <button
              type="button"
              onClick={() => setSelectedWeek(activeWeekNum)}
              className="shrink-0 rounded-full border border-midnight/20 bg-parchment/70 px-2.5 py-1 text-[10.5px] font-bold text-midnight transition hover:bg-midnight hover:text-white"
            >
              العودة للأسبوع الحالي
            </button>
          )}
        </div>

        {/* Reading Syllabus Compact Grid (Bible + Patristic Book) */}
        <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
          {/* Bible Reading Box */}
          <div className="flex flex-col justify-between rounded-2xl border border-midnight/15 bg-parchment/45 p-2.5">
            <div>
              <span className="text-[10.5px] font-extrabold text-midnight">📖 الكتاب المقدس</span>
              <p className="mt-0.5 text-[13px] font-extrabold text-ink-deep">
                {selectedSyllabus.bibleTitleAr}
              </p>
              <p className="mt-0.5 text-[11px] leading-snug text-ink-muted">
                {selectedSyllabus.bibleDetailAr}
              </p>
            </div>
          </div>

          {/* Patristic Book Box */}
          <div className="flex flex-col justify-between rounded-2xl border border-gold-warm/45 bg-status-pendingBg/50 p-2.5">
            <div>
              <span className="text-[10.5px] font-extrabold text-gold-warm">
                📚 كتاب «في تجسد الكلمة»
              </span>
              <p className="mt-0.5 text-[13px] font-extrabold text-ink-deep">
                {selectedSyllabus.patristicTitleAr}
              </p>
              <p className="mt-0.5 text-[11px] font-semibold text-ink-muted">
                {selectedSyllabus.patristicDetailAr}
              </p>
            </div>

            {isViewingActiveWeek && incarnationTask && (
              <div className="mt-2 flex items-center justify-between gap-2 border-t border-gold-warm/25 pt-2">
                {incarnationSub ? (
                  <StatusBadge status={incarnationSub.status} />
                ) : (
                  <span className="text-[11px] font-extrabold text-gold-warm">
                    +{incarnationTask.points} نقطة
                  </span>
                )}
                <button
                  type="button"
                  data-testid="plan_log_incarnation_button"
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
                      `أتممت قراءة ورد ${selectedSyllabus.titleAr} من كتاب في تجسد الكلمة (${selectedSyllabus.patristicTitleAr} • ${selectedSyllabus.patristicDetailAr})`
                    );
                    setSelectedTaskForSheet(incarnationTask);
                  }}
                  className={`h-8 rounded-xl px-2.5 text-[11px] font-bold transition ${
                    isIncarnationLocked
                      ? 'border border-parchment-outline bg-white/85 text-ink-muted'
                      : 'bg-midnight text-white shadow-2xs hover:bg-midnight-dark active:scale-95'
                  }`}
                >
                  {incarnationSub?.status === 'approved' || incarnationSub?.status === 'pending'
                    ? FastCalendar.lockedButtonLabelAr('weekly', incarnationSub.status)
                    : 'تسجيل القراءة'}
                </button>
              </div>
            )}
          </div>
        </div>

        {/* Compact Weekly Quiz Box */}
        <div className="space-y-2 rounded-2xl border border-burgundy/30 bg-burgundy/6 p-3">
          <div className="flex flex-wrap items-center justify-between gap-1.5">
            <div className="flex items-center gap-1.5 text-burgundy">
              <Trophy className="h-4 w-4 shrink-0" />
              <p className="text-xs font-extrabold">
                {selectedQuizData.titleAr} • {selectedSyllabus.quizDateAr}
              </p>
            </div>
            <span className="rounded-full bg-burgundy px-2 py-0.5 text-[10px] font-bold text-white">
              100 سؤال • {selectedQuizData.maxPoints} نقطة • 45 د
            </span>
          </div>

          <p className="text-[11px] leading-snug text-ink-muted">
            {selectedQuizData.subtitleAr} •{' '}
            {selectedQuizState.requiresAdminRetryApproval
              ? 'محاولتان فقط (الثانية بموافقة الأدمن)'
              : `حتى ${selectedQuizState.maxAttempts} محاولات وتُحتسب أعلى درجة`}
          </p>

          {isSelectedWeekQuizEnabled && !selectedQuizState.isApproved && (
            <div className="flex items-start gap-1.5 rounded-xl border border-amber-300/85 bg-amber-50/90 px-2.5 py-1.5 text-[10.5px] leading-snug text-amber-950">
              <AlertCircle className="mt-0.5 h-3.5 w-3.5 shrink-0 text-amber-700" />
              <span>
                <strong>تنبيه:</strong> مدة الامتحان 45 دقيقة بدون عمل Refresh، يُفضَّل لابتوب أو كمبيوتر، ويمكن الاستعانة بالإنجيل والكتاب من خارج الجهاز.
                {selectedQuizState.requiresAdminRetryApproval
                  ? ' (المحاولة الثانية بموافقة الأدمن بعد توضيح السبب).'
                  : ''}
              </span>
            </div>
          )}

          <div>
            {selectedQuizState.isApproved ? (
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="inline-flex items-center gap-1 rounded-full bg-status-approvedBg px-2.5 py-1 text-[11px] font-extrabold text-status-approved">
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  <span>
                    معتمدة: {selectedQuizState.bestPoints ?? 0} / {selectedQuizData.maxPoints} نقطة
                  </span>
                </span>
                {selectedQuizState.canReviewAnswers ? (
                  <button
                    type="button"
                    data-testid={`plan_review_auto_quiz_w${selectedWeek}`}
                    onClick={() => setActiveAutoQuizWeek(selectedWeek)}
                    className="inline-flex h-10 items-center gap-1.5 rounded-xl border border-midnight/25 bg-midnight px-3 text-[11px] font-bold text-white shadow-2xs transition hover:opacity-95"
                  >
                    <Eye className="h-3.5 w-3.5 text-gold-bright" />
                    <span>مراجعة إجاباتك النهائية</span>
                  </button>
                ) : (
                  <span className="inline-flex items-center gap-1 rounded-xl border border-parchment-outline bg-white/85 px-2.5 py-1.5 text-[10.5px] font-semibold text-ink-muted">
                    <Lock className="h-3 w-3 text-gold-warm" />
                    <span>مراجعة الإجابات مغلقة من الأدمن</span>
                  </span>
                )}
              </div>
            ) : isSelectedWeekQuizEnabled ? (
              <div className="space-y-1.5">
                {selectedQuizState.isPending && (
                  <div className="flex flex-wrap items-center justify-between gap-1 rounded-xl bg-status-pendingBg px-2.5 py-1 text-[10.5px] font-extrabold text-status-pending">
                    <span className="inline-flex items-center gap-1">
                      <Hourglass className="h-3 w-3" />
                      <span>
                        بانتظار الاعتماد • الأعلى: {selectedQuizState.bestPoints ?? 0}/
                        {selectedQuizData.maxPoints}
                      </span>
                    </span>
                    <span>
                      محاولة {selectedQuizState.attemptsUsed}/{selectedQuizState.maxAttempts}
                    </span>
                  </div>
                )}
                {selectedQuizState.retryApprovedByAdmin && selectedQuizState.canAttempt && (
                  <div className="flex items-center gap-1.5 rounded-xl border border-emerald-300 bg-emerald-50 px-2.5 py-1 text-[10.5px] font-bold text-emerald-900">
                    <Unlock className="h-3.5 w-3.5 shrink-0 text-emerald-700" />
                    <span>
                      {selectedQuizState.maxAttempts <= 2
                        ? 'تمت موافقة الأدمن على فتح المحاولة الثانية'
                        : `تمت موافقة الأدمن على فتح محاولة إضافية (حتى ${selectedQuizState.maxAttempts} محاولات)`}
                      {selectedQuizState.retryApprovalReason
                        ? ` («${selectedQuizState.retryApprovalReason}»)`
                        : ''}
                    </span>
                  </div>
                )}
                {selectedQuizState.needsAdminApprovalForRetry && (
                  <div className="rounded-xl border border-amber-300 bg-amber-50 px-2.5 py-1 text-[10.5px] font-bold text-amber-950">
                    {selectedQuizState.retryRequested
                      ? '⏳ تم إرسال طلب المحاولة الثانية للأدمن — بانتظار الموافقة'
                      : '🔒 المحاولة الثانية تتطلب موافقة الأدمن بعد توضيح السبب'}
                  </div>
                )}

                {selectedQuizState.canAttempt ? (
                  <button
                    type="button"
                    data-testid={
                      selectedQuizState.attemptsUsed > 0
                        ? 'plan_retry_auto_quiz_button'
                        : 'plan_start_auto_quiz_button'
                    }
                    disabled={isAfterEnd}
                    onClick={() => setActiveAutoQuizWeek(selectedWeek)}
                    className="inline-flex h-10 w-full items-center justify-center gap-1.5 rounded-xl bg-burgundy px-3 text-xs font-bold text-white shadow-xs transition hover:opacity-95 disabled:opacity-50"
                  >
                    <PlayCircle className="h-4 w-4 text-gold-bright" />
                    <span>
                      {isAfterEnd
                        ? 'انتهت فترة التحدي'
                        : selectedQuizState.retryApprovedByAdmin
                          ? `ابدأ المحاولة ${selectedQuizState.attemptsUsed + 1} (${selectedQuizState.attemptsUsed + 1}/${selectedQuizState.maxAttempts})`
                          : selectedQuizState.attemptsUsed > 0
                            ? `محاولة إضافية لتحسين الدرجة (متبقي ${selectedQuizState.remainingAttempts} من ${selectedQuizState.maxAttempts})`
                            : `ابدأ ${selectedQuizData.titleAr} الآن (45 دقيقة)`}
                    </span>
                  </button>
                ) : selectedQuizState.needsAdminApprovalForRetry ? (
                  <button
                    type="button"
                    onClick={() => setActiveAutoQuizWeek(selectedWeek)}
                    className="inline-flex h-9 w-full items-center justify-center gap-1.5 rounded-xl border border-burgundy/40 bg-burgundy/10 px-3 text-xs font-extrabold text-burgundy transition hover:bg-burgundy hover:text-white"
                  >
                    <Lock className="h-3.5 w-3.5" />
                    <span>
                      {selectedQuizState.retryRequested
                        ? 'عرض حالة طلب المحاولة الثانية'
                        : 'طلب المحاولة الثانية من الأدمن'}
                    </span>
                  </button>
                ) : (
                  <div className="flex items-center justify-center gap-1.5 rounded-xl border border-parchment-outline bg-white/85 px-3 py-2 text-[11px] font-bold text-ink-muted">
                    <Hourglass className="h-3.5 w-3.5 shrink-0 text-gold-warm" />
                    <span>
                      استُخدمت الـ {selectedQuizState.maxAttempts} محاولات — بانتظار اعتماد الأدمن
                    </span>
                  </div>
                )}
              </div>
            ) : (
              <div className="flex items-center gap-2 rounded-xl border border-parchment-outline bg-white/85 px-2.5 py-2 text-[11px] font-semibold text-ink-muted">
                <Lock className="h-3.5 w-3.5 shrink-0 text-gold-warm" />
                <span>المسابقة مغلقة حالياً بانتظار تفعيلها من خدام التحدي</span>
              </div>
            )}
          </div>
        </div>
      </section>
    </div>
  );
};
