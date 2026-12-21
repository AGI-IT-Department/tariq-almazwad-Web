import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  Award,
  BookOpen,
  Check,
  CheckCircle2,
  Clock,
  Eye,
  Filter,
  HelpCircle,
  Hourglass,
  Laptop,
  Lock,
  Play,
  RefreshCw,
  Send,
  ShieldCheck,
  Sparkles,
  Trophy,
  Unlock,
  X,
  XCircle,
} from 'lucide-react';
import {
  type AutoQuizDraft,
  type AutoQuizGradeResult,
  type AutoWeeklyQuiz,
  type UserAutoQuizState,
  emptyAutoQuizDraft,
  encodeAutoQuizAnswersTag,
  formatQuizCountdown,
  getMaxQuizAttempts,
  gradeAutoQuiz,
  loadAutoQuizDraft,
  parseAutoQuizAnswersFromNote,
  QUIZ_DURATION_SECONDS,
  recordAutoQuizAttemptStart,
  requiresAdminRetryApproval,
  saveAutoQuizDraft,
} from '../lib/autoContent';

type QuizSectionTab = 'mcq' | 'tf';
type QuizPhase = 'briefing' | 'active' | 'submitted' | 'review' | 'locked_retry';
type ReviewFilter = 'all' | 'wrong' | 'correct';

const RETRY_REASON_QUICK_CHIPS = [
  'فصل الإنترنت أثناء الحل',
  'إغلاق التطبيق أو تحديث الصفحة بالخطأ',
  'مشكلة تقنية في الجهاز',
  'ظرف طارئ أثناء الامتحان',
];

interface AutoWeeklyQuizModalProps {
  quiz: AutoWeeklyQuiz;
  userId: string;
  adminPreview?: boolean;
  reviewParticipantName?: string | null;
  reviewSubmissionNote?: string | null;
  quizState?: UserAutoQuizState | null;
  completedPoints?: number | null;
  onSubmitResult?: (
    weekNumber: number,
    correctCount: number,
    totalItems: number,
    earnedPoints: number,
    options?: { attemptNumber?: number; timedOut?: boolean; answersTag?: string }
  ) => Promise<boolean>;
  onRequestRetry?: (weekNumber: number, reason: string) => Promise<boolean>;
  onClose: () => void;
}

const ARABIC_OPTION_LETTERS = ['أ', 'ب', 'ج', 'د'];

export const AutoWeeklyQuizModal: React.FC<AutoWeeklyQuizModalProps> = ({
  quiz,
  userId,
  adminPreview = false,
  reviewParticipantName = null,
  reviewSubmissionNote = null,
  quizState = null,
  completedPoints = null,
  onSubmitResult,
  onRequestRetry,
  onClose,
}) => {
  const maxAttempts = quizState?.maxAttempts ?? getMaxQuizAttempts(quiz.weekNumber);
  const needsAdminGate = requiresAdminRetryApproval(quiz.weekNumber);
  const isApproved = Boolean(quizState?.isApproved || (!quizState && completedPoints !== null));
  const initialAttemptsUsed = quizState?.attemptsUsed ?? (completedPoints !== null ? maxAttempts : 0);
  const retryApprovedByAdmin = Boolean(quizState?.retryApprovedByAdmin);
  const retryApprovalReason = quizState?.retryApprovalReason ?? null;
  const initialNeedsAdminApproval =
    !adminPreview && !isApproved && Boolean(quizState?.needsAdminApprovalForRetry);
  const initialCanReview =
    adminPreview || Boolean(quizState?.canReviewAnswers);

  const initialReviewDraft = useMemo<AutoQuizDraft>(() => {
    const noteSource = reviewSubmissionNote ?? quizState?.submission?.note ?? null;
    const fromNote = parseAutoQuizAnswersFromNote(quiz, noteSource);
    if (fromNote) return fromNote;
    if (!adminPreview && initialCanReview && userId) {
      return loadAutoQuizDraft(userId, quiz.weekNumber);
    }
    return emptyAutoQuizDraft();
  }, [quiz, reviewSubmissionNote, quizState?.submission?.note, adminPreview, initialCanReview, userId]);

  const [phase, setPhase] = useState<QuizPhase>(() => {
    if (initialCanReview) return 'review';
    if (initialNeedsAdminApproval) return 'locked_retry';
    return 'briefing';
  });
  const [acknowledgedRules, setAcknowledgedRules] = useState(false);
  const [section, setSection] = useState<QuizSectionTab>('mcq');
  const [onlyUnanswered, setOnlyUnanswered] = useState(false);
  const [reviewFilter, setReviewFilter] = useState<ReviewFilter>('all');
  const [draft, setDraft] = useState<AutoQuizDraft>(() =>
    initialCanReview ? initialReviewDraft : emptyAutoQuizDraft()
  );
  const [currentAttemptNumber, setCurrentAttemptNumber] = useState<number>(initialAttemptsUsed);
  const [endsAtMs, setEndsAtMs] = useState<number | null>(null);
  const [remainingSeconds, setRemainingSeconds] = useState<number>(QUIZ_DURATION_SECONDS);
  const [submittedResult, setSubmittedResult] = useState<AutoQuizGradeResult | null>(null);
  const [wasTimedOut, setWasTimedOut] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [confirmIncomplete, setConfirmIncomplete] = useState(false);
  const [confirmEarlyExit, setConfirmEarlyExit] = useState(false);

  const [retryReason, setRetryReason] = useState<string>(quizState?.retryRequestReason ?? '');
  const [isRequestingRetry, setIsRequestingRetry] = useState(false);
  const [retryRequestedLocal, setRetryRequestedLocal] = useState<boolean>(
    Boolean(quizState?.retryRequested)
  );
  const [retryRequestedReasonLocal, setRetryRequestedReasonLocal] = useState<string | null>(
    quizState?.retryRequestReason ?? null
  );
  const [editingRetryRequest, setEditingRetryRequest] = useState(false);

  const autoSubmitFiredRef = useRef(false);
  const submittingRef = useRef(false);
  const draftRef = useRef(draft);
  draftRef.current = draft;

  const attemptsUsedAfterRun = Math.max(initialAttemptsUsed, currentAttemptNumber);
  const remainingAfterRun = isApproved ? 0 : Math.max(0, maxAttempts - attemptsUsedAfterRun);
  const needsAdminApprovalAfterRun =
    needsAdminGate && !isApproved && remainingAfterRun > 0 && !retryApprovedByAdmin;
  const canShowAnswers = adminPreview || (phase === 'review' && initialCanReview);

  const hasRecordedAnswers = useMemo(() => {
    return (
      Object.keys(draft.mcqAnswers).length > 0 ||
      Object.keys(draft.tfAnswers).length > 0
    );
  }, [draft]);

  const reviewStats = useMemo(() => {
    let correct = 0;
    let wrong = 0;
    let unanswered = 0;
    for (const item of quiz.mcq) {
      const picked = draft.mcqAnswers[item.id];
      if (typeof picked !== 'number') unanswered++;
      else if (picked === item.a) correct++;
      else wrong++;
    }
    for (const item of quiz.tf) {
      const picked = draft.tfAnswers[item.id];
      if (typeof picked !== 'boolean') unanswered++;
      else if (picked === item.a) correct++;
      else wrong++;
    }
    return { correct, wrong, unanswered };
  }, [quiz, draft]);

  const effectiveRetryRequested = retryRequestedLocal || Boolean(quizState?.retryRequested);
  const effectiveRetryReason = retryRequestedReasonLocal ?? quizState?.retryRequestReason ?? null;

  const handleSendRetryRequest = async () => {
    if (!onRequestRetry || isRequestingRetry) return;
    const trimmed = retryReason.trim();
    if (trimmed.length < 3) return;
    setIsRequestingRetry(true);
    const ok = await onRequestRetry(quiz.weekNumber, trimmed);
    setIsRequestingRetry(false);
    if (ok) {
      setRetryRequestedLocal(true);
      setRetryRequestedReasonLocal(trimmed);
      setEditingRetryRequest(false);
    }
  };

  const progress = useMemo(() => {
    const mcqAnswered = quiz.mcq.filter((q) => typeof draft.mcqAnswers[q.id] === 'number').length;
    const tfAnswered = quiz.tf.filter((q) => typeof draft.tfAnswers[q.id] === 'boolean').length;
    const total = quiz.mcq.length + quiz.tf.length;
    const answered = mcqAnswered + tfAnswered;
    return {
      mcqAnswered,
      mcqTotal: quiz.mcq.length,
      tfAnswered,
      tfTotal: quiz.tf.length,
      answered,
      total,
      percent: total > 0 ? Math.round((answered / total) * 100) : 0,
    };
  }, [quiz, draft]);

  const finalizeSubmit = useCallback(
    async (timedOut: boolean) => {
      if (submittingRef.current || !onSubmitResult) return;
      submittingRef.current = true;
      setIsSubmitting(true);
      setSubmitError(null);
      setConfirmIncomplete(false);
      setConfirmEarlyExit(false);
      try {
        const currentDraft = draftRef.current;
        if (userId) {
          saveAutoQuizDraft(userId, quiz.weekNumber, currentDraft);
        }
        const result = gradeAutoQuiz(quiz, currentDraft);
        const answersTag = encodeAutoQuizAnswersTag(quiz, currentDraft);
        const ok = await onSubmitResult(
          quiz.weekNumber,
          result.correctCount,
          result.totalItems,
          result.earnedPoints,
          { attemptNumber: currentAttemptNumber || 1, timedOut, answersTag }
        );
        if (ok) {
          setWasTimedOut(timedOut);
          setSubmittedResult(result);
          setPhase('submitted');
          setEndsAtMs(null);
        } else {
          setSubmitError(
            'تعذّر إرسال إجاباتك الآن — تأكد من الاتصال بالإنترنت واضغط «إنهاء وإرسال للاعتماد» مرة أخرى (إجاباتك محفوظة).'
          );
        }
      } catch {
        setSubmitError(
          'حدث خطأ مؤقت أثناء الإرسال — إجاباتك محفوظة، اضغط «إنهاء وإرسال للاعتماد» لإعادة المحاولة.'
        );
      } finally {
        submittingRef.current = false;
        setIsSubmitting(false);
      }
    },
    [onSubmitResult, quiz, currentAttemptNumber]
  );

  // Persist draft while active
  useEffect(() => {
    if (phase === 'active' && userId) {
      saveAutoQuizDraft(userId, quiz.weekNumber, draft);
    }
  }, [draft, phase, userId, quiz.weekNumber]);

  // Prevent accidental page refresh / tab close while exam timer is running
  useEffect(() => {
    if (phase !== 'active') return;
    const handleBeforeUnload = (e: BeforeUnloadEvent) => {
      e.preventDefault();
      e.returnValue =
        'تحذير: المسابقة قيد التشغيل الآن! تحديث الصفحة سيؤدي لإغلاق الامتحان واحتساب المحاولة.';
      return e.returnValue;
    };
    window.addEventListener('beforeunload', handleBeforeUnload);
    return () => window.removeEventListener('beforeunload', handleBeforeUnload);
  }, [phase]);

  // 45-minute countdown timer based on real wall-clock deadline (resists background throttling)
  useEffect(() => {
    if (phase !== 'active' || !endsAtMs) return;
    const tick = () => {
      const secsLeft = Math.max(0, Math.ceil((endsAtMs - Date.now()) / 1000));
      setRemainingSeconds(secsLeft);
      if (secsLeft <= 0 && !autoSubmitFiredRef.current) {
        autoSubmitFiredRef.current = true;
        void finalizeSubmit(true);
      }
    };
    tick();
    const id = window.setInterval(tick, 1000);
    return () => window.clearInterval(id);
  }, [phase, endsAtMs, finalizeSubmit]);

  const handleStartExam = () => {
    if (!acknowledgedRules) return;
    const rec = recordAutoQuizAttemptStart(userId, quiz.weekNumber, undefined, maxAttempts);
    const nextAttempt = Math.min(maxAttempts, Math.max(rec.attemptsUsed, attemptsUsedAfterRun + 1));
    autoSubmitFiredRef.current = false;
    setCurrentAttemptNumber(nextAttempt);
    setDraft(emptyAutoQuizDraft());
    setSubmittedResult(null);
    setWasTimedOut(false);
    setSection('mcq');
    setOnlyUnanswered(false);
    setRemainingSeconds(QUIZ_DURATION_SECONDS);
    setEndsAtMs(Date.now() + QUIZ_DURATION_SECONDS * 1000);
    setPhase('active');
  };

  const handleSelectMcq = (questionId: string, optionIdx: number) => {
    if (phase !== 'active') return;
    setDraft((prev) => ({
      ...prev,
      mcqAnswers: { ...prev.mcqAnswers, [questionId]: optionIdx },
      updatedAt: Date.now(),
    }));
  };

  const handleSelectTf = (questionId: string, value: boolean) => {
    if (phase !== 'active') return;
    setDraft((prev) => ({
      ...prev,
      tfAnswers: { ...prev.tfAnswers, [questionId]: value },
      updatedAt: Date.now(),
    }));
  };

  const handleRequestClose = () => {
    if (phase === 'active') {
      setConfirmEarlyExit(true);
    } else {
      onClose();
    }
  };

  const handleRequestSubmit = () => {
    if (progress.answered < progress.total) {
      setConfirmIncomplete(true);
    } else {
      void finalizeSubmit(false);
    }
  };

  const filteredMcq = useMemo(() => {
    if (onlyUnanswered && phase === 'active') {
      return quiz.mcq.filter((q) => typeof draft.mcqAnswers[q.id] !== 'number');
    }
    if (canShowAnswers && hasRecordedAnswers && reviewFilter !== 'all') {
      return quiz.mcq.filter((q) => {
        const picked = draft.mcqAnswers[q.id];
        const isRight = typeof picked === 'number' && picked === q.a;
        return reviewFilter === 'correct' ? isRight : !isRight;
      });
    }
    return quiz.mcq;
  }, [quiz.mcq, onlyUnanswered, phase, draft.mcqAnswers, canShowAnswers, hasRecordedAnswers, reviewFilter]);

  const filteredTf = useMemo(() => {
    if (onlyUnanswered && phase === 'active') {
      return quiz.tf.filter((q) => typeof draft.tfAnswers[q.id] !== 'boolean');
    }
    if (canShowAnswers && hasRecordedAnswers && reviewFilter !== 'all') {
      return quiz.tf.filter((q) => {
        const picked = draft.tfAnswers[q.id];
        const isRight = typeof picked === 'boolean' && picked === q.a;
        return reviewFilter === 'correct' ? isRight : !isRight;
      });
    }
    return quiz.tf;
  }, [quiz.tf, onlyUnanswered, phase, draft.tfAnswers, canShowAnswers, hasRecordedAnswers, reviewFilter]);

  const bestScoreDisplay = useMemo(() => {
    const prevBest = quizState?.bestPoints ?? completedPoints ?? 0;
    return submittedResult ? Math.max(prevBest, submittedResult.earnedPoints) : prevBest;
  }, [quizState?.bestPoints, completedPoints, submittedResult]);

  const timerToneClass =
    remainingSeconds <= 300
      ? 'bg-rose-600 text-white border-rose-300 animate-pulse'
      : remainingSeconds <= 600
        ? 'bg-amber-500 text-[#10323F] border-amber-200'
        : 'bg-[#C99B3B] text-[#10323F] border-[#F3DA9E]';

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col bg-[#F9F6F0]"
      dir="rtl"
      role="dialog"
      aria-modal="true"
    >
      {/* Compact Top Sticky Header */}
      <div className="bg-gradient-to-l from-[#10323F] to-[#1A4B5C] text-white px-3 pt-2.5 pb-2 shadow-md shrink-0">
        <div className="max-w-3xl mx-auto">
          {phase === 'active' || phase === 'review' ? (
            <div className="space-y-1.5">
              {/* Single compact title + timer + close row */}
              <div className="flex items-center justify-between gap-2">
                <div className="min-w-0 flex-1 flex items-center gap-1.5">
                  <h2 className="truncate text-sm font-extrabold text-white leading-tight">
                    {quiz.titleAr}
                  </h2>
                  {adminPreview && (
                    <span className="inline-flex shrink-0 items-center gap-1 rounded-full bg-white/15 px-2 py-0.5 text-[10px] font-bold text-white">
                      <Eye className="w-3 h-3" />
                      معاينة
                    </span>
                  )}
                  {phase === 'active' && (
                    <span className="inline-flex shrink-0 items-center rounded-full bg-white/15 px-2 py-0.5 text-[10px] font-bold text-[#F3DA9E]">
                      محاولة {currentAttemptNumber}/{maxAttempts}
                    </span>
                  )}
                  {!adminPreview && phase === 'review' && (
                    <span className="inline-flex shrink-0 items-center gap-1 rounded-full bg-emerald-500/25 border border-emerald-400/50 px-2 py-0.5 text-[10px] font-bold text-emerald-100">
                      {isApproved ? <CheckCircle2 className="w-3 h-3" /> : <Hourglass className="w-3 h-3" />}
                      {bestScoreDisplay}/{quiz.maxPoints}
                    </span>
                  )}
                </div>

                <div className="flex items-center gap-1.5 shrink-0">
                  {phase === 'active' && (
                    <div
                      data-testid="quiz_timer_badge"
                      className={`flex items-center gap-1 rounded-xl border px-2.5 py-1 font-mono text-xs font-black shadow-xs ${timerToneClass}`}
                    >
                      <Clock className="w-3.5 h-3.5 shrink-0" />
                      <span>{formatQuizCountdown(remainingSeconds)}</span>
                    </div>
                  )}
                  <button
                    type="button"
                    onClick={handleRequestClose}
                    aria-label="إغلاق المسابقة"
                    data-testid="quiz_close_button"
                    className="w-8 h-8 rounded-xl bg-white/15 hover:bg-white/25 flex items-center justify-center text-white shrink-0"
                  >
                    <X className="w-4 h-4" />
                  </button>
                </div>
              </div>

              {/* Ultra-slim inline progress strip during active exam */}
              {phase === 'active' && (
                <div className="flex items-center gap-2">
                  <div className="h-1.5 flex-1 rounded-full bg-white/15 overflow-hidden">
                    <div
                      className="h-full rounded-full bg-gradient-to-l from-[#E8BF63] to-[#C99B3B] transition-all duration-300"
                      style={{ width: `${progress.percent}%` }}
                    />
                  </div>
                  <span className="shrink-0 text-[10px] font-extrabold text-[#F3DA9E]">
                    {progress.answered}/{progress.total} ({progress.percent}%)
                  </span>
                </div>
              )}

              {/* Compact 2-Section Tabs */}
              <div className="grid grid-cols-2 gap-1.5">
                <button
                  type="button"
                  onClick={() => setSection('mcq')}
                  data-testid="quiz_tab_mcq"
                  className={`rounded-lg py-1.5 px-2 text-xs font-extrabold transition min-h-[34px] ${
                    section === 'mcq'
                      ? 'bg-[#C99B3B] text-[#10323F] shadow-xs'
                      : 'bg-white/12 text-white hover:bg-white/20'
                  }`}
                >
                  اختيار من متعدد ({phase === 'active' ? `${progress.mcqAnswered}/${progress.mcqTotal}` : `${quiz.mcq.length}`})
                </button>
                <button
                  type="button"
                  onClick={() => setSection('tf')}
                  data-testid="quiz_tab_tf"
                  className={`rounded-lg py-1.5 px-2 text-xs font-extrabold transition min-h-[34px] ${
                    section === 'tf'
                      ? 'bg-[#C99B3B] text-[#10323F] shadow-xs'
                      : 'bg-white/12 text-white hover:bg-white/20'
                  }`}
                >
                  صح وخطأ ({phase === 'active' ? `${progress.tfAnswered}/${progress.tfTotal}` : `${quiz.tf.length}`})
                </button>
              </div>
            </div>
          ) : (
            /* Briefing / Submitted compact header */
            <div className="flex items-center justify-between gap-2.5">
              <div className="flex-1 min-w-0">
                <div className="flex flex-wrap items-center gap-1.5">
                  <h2 className="text-base font-extrabold text-white leading-tight truncate">
                    {quiz.titleAr}
                  </h2>
                  <span className="inline-flex items-center gap-1 rounded-full bg-[#C99B3B]/25 border border-[#C99B3B]/45 px-2 py-0.5 text-[10px] font-bold text-[#F3DA9E]">
                    <Sparkles className="w-3 h-3" />
                    100 سؤال • {quiz.maxPoints} نقطة
                  </span>
                </div>
                <p className="text-[11px] text-[#D3E5EC] mt-0.5 truncate">{quiz.subtitleAr}</p>
              </div>
              <button
                type="button"
                onClick={handleRequestClose}
                aria-label="إغلاق المسابقة"
                data-testid="quiz_close_button"
                className="w-9 h-9 rounded-xl bg-white/15 hover:bg-white/25 flex items-center justify-center text-white shrink-0"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
          )}
        </div>
      </div>

      {/* Scrollable Body */}
      <div className="flex-1 overflow-y-auto px-3 py-2.5">
        <div className="max-w-3xl mx-auto space-y-2.5 pb-16">
          {/* PHASE 1: PRE-EXAM BRIEFING & RULES */}
          {phase === 'briefing' && (
            <div className="space-y-4">
              {/* Attempts & Best Score Status */}
              <div className="rounded-3xl bg-gradient-to-l from-[#10323F] to-[#1A4B5C] p-5 text-white shadow-lg border border-[#C99B3B]/40">
                <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
                  <div className="flex items-center gap-2">
                    <Trophy className="w-5 h-5 text-[#F3DA9E]" />
                    <h3 className="text-base font-extrabold">تعليمات هامة قبل بدء المسابقة</h3>
                  </div>
                  <span className="rounded-full bg-[#C99B3B] px-3 py-1 text-xs font-black text-[#10323F]">
                    المحاولة القادمة: {attemptsUsedAfterRun + 1} من {maxAttempts}
                  </span>
                </div>
                <div className="grid grid-cols-3 gap-2 text-center">
                  <div className="rounded-2xl bg-white/10 p-2.5">
                    <div className="text-[11px] text-[#D3E5EC]">عدد الأسئلة</div>
                    <div className="text-sm font-black text-[#F3DA9E]">50 اختيار + 50 ص/خ</div>
                  </div>
                  <div className="rounded-2xl bg-white/10 p-2.5">
                    <div className="text-[11px] text-[#D3E5EC]">مدة المسابقة</div>
                    <div className="text-sm font-black text-[#F3DA9E]">45 دقيقة فقط</div>
                  </div>
                  <div className="rounded-2xl bg-white/10 p-2.5">
                    <div className="text-[11px] text-[#D3E5EC]">المحاولات المتبقية</div>
                    <div className="text-sm font-black text-[#F3DA9E]">
                      {remainingAfterRun} من {maxAttempts}
                    </div>
                  </div>
                </div>
                {retryApprovedByAdmin && (
                  <div className="mt-3 rounded-2xl bg-emerald-500/20 border border-emerald-300/60 px-3.5 py-2.5 text-xs font-bold text-emerald-100 flex items-start gap-2">
                    <Unlock className="w-4 h-4 shrink-0 text-emerald-300 mt-0.5" />
                    <div className="space-y-0.5">
                      <p className="font-extrabold text-white">
                        {maxAttempts <= 2
                          ? 'تمت موافقة الأدمن على فتح المحاولة الثانية لك 🔓'
                          : `تمت موافقة الأدمن على فتح محاولة إضافية لك (حتى ${maxAttempts} محاولات) 🔓`}
                      </p>
                      {retryApprovalReason && (
                        <p className="text-[11px] text-emerald-100">
                          السبب الموثّق: «{retryApprovalReason}»
                        </p>
                      )}
                    </div>
                  </div>
                )}
                {quizState?.bestPoints !== null && quizState?.bestPoints !== undefined && (
                  <div className="mt-3 rounded-2xl bg-white/10 border border-[#F3DA9E]/35 px-3.5 py-2 text-xs font-bold text-[#F3DA9E] flex items-center justify-between gap-2">
                    <span>أعلى درجة حققتها حتى الآن (بانتظار اعتماد الأدمن):</span>
                    <span className="text-sm font-black text-white">
                      {quizState.bestPoints} / {quiz.maxPoints} نقطة
                    </span>
                  </div>
                )}
              </div>

              {/* Detailed Warning Cards */}
              <div className="rounded-3xl bg-white border border-[#E5DEC9] p-4 shadow-sm space-y-3">
                <div className="flex items-start gap-3 rounded-2xl bg-rose-50 border border-rose-200 p-3.5">
                  <RefreshCw className="w-5 h-5 text-rose-700 shrink-0 mt-0.5" />
                  <div className="space-y-0.5">
                    <p className="text-xs font-extrabold text-rose-900">
                      تحذير مهم جداً: ممنوع عمل Refresh (تحديث للصفحة) أو إغلاق التطبيق
                    </p>
                    <p className="text-xs text-rose-800 leading-relaxed">
                      أثناء حل المسابقة لا تقم بتحديث الصفحة أو الخروج من التطبيق حتى لا يُغلق الامتحان وتُحتسب المحاولة وتضطر للبدء من الأول.
                    </p>
                  </div>
                </div>

                <div className="flex items-start gap-3 rounded-2xl bg-amber-50 border border-amber-200 p-3.5">
                  <Clock className="w-5 h-5 text-amber-700 shrink-0 mt-0.5" />
                  <div className="space-y-0.5">
                    <p className="text-xs font-extrabold text-amber-950">
                      تايمر 45 دقيقة فقط من لحظة الضغط على «ابدأ»
                    </p>
                    <p className="text-xs text-amber-900 leading-relaxed">
                      يبدأ العداد التنازلي فور ضغطك على زر البدء. لو لم تنتهِ خلال 45 دقيقة يُغلق الرابط وتُرسل إجاباتك التي أكملتها تلقائياً. حاول ضبط عامل السرعة والوقت جيداً!
                    </p>
                  </div>
                </div>

                <div className="flex items-start gap-3 rounded-2xl bg-sky-50 border border-sky-200 p-3.5">
                  <Laptop className="w-5 h-5 text-sky-800 shrink-0 mt-0.5" />
                  <div className="space-y-0.5">
                    <p className="text-xs font-extrabold text-sky-950">
                      يُفضّل فتح المسابقة من رابط الويب على لابتوب أو كمبيوتر
                    </p>
                    <p className="text-xs text-sky-900 leading-relaxed">
                      لضمان ثبات الاتصال وعدم فصل التطبيق أو إعادة تحميله تلقائياً أثناء الامتحان، يُنصح بفتح الرابط على لابتوب أو كمبيوتر.
                    </p>
                  </div>
                </div>

                <div className="flex items-start gap-3 rounded-2xl bg-emerald-50 border border-emerald-200 p-3.5">
                  <BookOpen className="w-5 h-5 text-emerald-800 shrink-0 mt-0.5" />
                  <div className="space-y-0.5">
                    <p className="text-xs font-extrabold text-emerald-950">
                      امتحان كتاب مفتوح (Open Book) — من خارج الجهاز!
                    </p>
                    <p className="text-xs text-emerald-900 leading-relaxed">
                      مسموح بالاستعانة بالكتاب المقدس وكتاب «في تجسد الكلمة» لكن <strong>من خارج الجهاز الذي تمتحن عليه</strong> (نسخة ورقية أو جهاز آخر) حتى لا يفصل الامتحان، مع الانتباه لسرعة الإجابة قبل انتهاء الـ 45 دقيقة.
                    </p>
                  </div>
                </div>

                {needsAdminGate ? (
                  <div className="flex items-start gap-3 rounded-2xl bg-burgundy/8 border-2 border-burgundy/35 p-3.5">
                    <Lock className="w-5 h-5 text-[#7A1E2C] shrink-0 mt-0.5" />
                    <div className="space-y-0.5">
                      <p className="text-xs font-extrabold text-[#7A1E2C]">
                        تنبيه هام (من الأسبوع الثاني): محاولتان فقط — والمحاولة الثانية بموافقة الأدمن!
                      </p>
                      <p className="text-xs text-[#3F4E56] leading-relaxed">
                        الحد الأقصى للمسابقة <strong>محاولتان فقط (2)</strong>. المحاولة الأولى متاحة مباشرة، أما <strong>المحاولة الثانية فتظل مغلقة</strong> ولا يُسمح بها إلا بعد الرجوع للأدمن وتوضيح <strong>سبب الإعادة</strong> للحصول على موافقته. يتم تلقائياً حفظ <strong>أعلى درجة</strong> بين محاولاتك وتُضاف لرصيدك بعد اعتمادها من الأدمن.
                      </p>
                    </div>
                  </div>
                ) : (
                  <div className="flex items-start gap-3 rounded-2xl bg-[#FAF6EC] border border-[#E5CF97] p-3.5">
                    <ShieldCheck className="w-5 h-5 text-[#8A6114] shrink-0 mt-0.5" />
                    <div className="space-y-0.5">
                      <p className="text-xs font-extrabold text-[#10323F]">
                        حتى {maxAttempts} محاولات — وتُحتسب أعلى درجة بعد اعتماد الأدمن
                      </p>
                      <p className="text-xs text-[#4A575E] leading-relaxed">
                        متاح لكل مشارك المحاولة الأولى + محاولتان إضافيتان لمن دخل ولم يكمل أو فصل منه الجهاز. يتم تلقائياً حفظ <strong>أكبر عدد نقاط</strong> بين محاولاتك وتُضاف لرصيدك بعد اعتمادها من الأدمن.
                      </p>
                    </div>
                  </div>
                )}

                {/* Acknowledgment checkbox */}
                <label className="flex items-start gap-3 rounded-2xl border-2 border-[#10323F]/20 bg-[#F9F6F0] p-3.5 cursor-pointer select-none min-h-[52px]">
                  <input
                    type="checkbox"
                    checked={acknowledgedRules}
                    onChange={(e) => setAcknowledgedRules(e.target.checked)}
                    data-testid="quiz_rules_ack_checkbox"
                    className="mt-0.5 h-5 w-5 accent-[#10323F] rounded shrink-0"
                  />
                  <span className="text-xs font-extrabold text-[#10323F] leading-relaxed">
                    {needsAdminGate
                      ? 'قرأت جميع التعليمات (وأعلم أن الحد الأقصى محاولتان وأن المحاولة الثانية لا تُفتح إلا بموافقة الأدمن بعد توضيح السبب) وأتعهد بعدم عمل Refresh، وجاهز لبدء عدّاد الـ 45 دقيقة.'
                      : 'قرأت جميع التعليمات وأتعهد بعدم عمل Refresh أثناء الحل، وجاهز الآن لبدء عدّاد الـ 45 دقيقة.'}
                  </span>
                </label>

                <button
                  type="button"
                  disabled={!acknowledgedRules}
                  onClick={handleStartExam}
                  data-testid="quiz_start_button"
                  className="w-full rounded-2xl bg-gradient-to-l from-[#7A1E2C] to-[#9B2739] hover:opacity-95 disabled:opacity-45 text-white py-3.5 px-4 text-sm font-black shadow-md flex items-center justify-center gap-2 min-h-[52px] transition"
                >
                  <Play className="w-5 h-5 text-[#F3DA9E]" />
                  <span>
                    ابدأ {quiz.titleAr} الآن (تايمر 45 دقيقة • المحاولة {attemptsUsedAfterRun + 1} من {maxAttempts})
                  </span>
                </button>
              </div>
            </div>
          )}

          {/* PHASE: LOCKED RETRY (Week 2+ after Attempt 1 before Admin approval — NEVER leaks answers) */}
          {phase === 'locked_retry' && (
            <div className="space-y-4">
              <div className="rounded-3xl bg-gradient-to-l from-[#10323F] to-[#1A4B5C] p-5 text-white shadow-lg border border-[#C99B3B]/40 space-y-3">
                <div className="flex items-center gap-3">
                  <div className="w-12 h-12 rounded-2xl bg-amber-400/20 border border-amber-300/60 flex items-center justify-center text-[#F3DA9E] shrink-0">
                    <Lock className="w-6 h-6" />
                  </div>
                  <div>
                    <div className="inline-flex items-center gap-1 rounded-full bg-amber-400/20 px-2.5 py-0.5 text-[11px] font-bold text-[#F3DA9E] mb-1">
                      <Hourglass className="w-3 h-3" />
                      <span>المحاولة الثانية مغلقة بانتظار موافقة الأدمن</span>
                    </div>
                    <h3 className="text-base font-black text-white">
                      أتممت المحاولة 1 من {maxAttempts}
                    </h3>
                    {quizState?.bestPoints !== null && quizState?.bestPoints !== undefined ? (
                      <p className="text-xs text-[#D3E5EC]">
                        نتيجتك المسجلة حتى الآن:{' '}
                        <strong className="text-[#F3DA9E]">
                          {quizState.bestPoints} / {quiz.maxPoints} نقطة
                        </strong>{' '}
                        (بانتظار اعتماد الأدمن)
                      </p>
                    ) : (
                      <p className="text-xs text-[#D3E5EC]">
                        تم احتساب المحاولة الأولى عند فتح الامتحان — إن انقطع الاتصال أو أُغلق التطبيق يمكنك طلب فتح المحاولة الثانية من الأدمن.
                      </p>
                    )}
                  </div>
                </div>

                <div className="rounded-2xl bg-white/10 border border-white/15 p-3 text-xs text-[#E4F0F4] leading-relaxed">
                  بدايةً من الأسبوع الثاني: الحد الأقصى للمسابقة <strong>محاولتان فقط</strong>، ولا يُسمح ببدء المحاولة الثانية إلا بعد موافقة الأدمن وتوضيح سبب الإعادة. تبقى الإجابات الصحيحة مخفية لحين اعتماد نتيجتك أو إتمام المحاولة الثانية.
                </div>
              </div>

              {/* Retry Request Form or Pending Confirmation */}
              <div className="rounded-3xl bg-white border border-[#E5DEC9] p-4 shadow-sm space-y-3">
                {effectiveRetryRequested && !editingRetryRequest ? (
                  <div className="space-y-3">
                    <div className="rounded-2xl bg-amber-50 border border-amber-300 p-3.5 space-y-1">
                      <div className="flex items-center gap-2 text-amber-900 font-extrabold text-xs">
                        <Hourglass className="w-4 h-4 shrink-0 text-amber-700" />
                        <span>تم إرسال طلب المحاولة الثانية للأدمن ⏳</span>
                      </div>
                      {effectiveRetryReason && (
                        <p className="text-xs font-semibold text-amber-950">
                          السبب المُرسل: «{effectiveRetryReason}»
                        </p>
                      )}
                      <p className="text-[11px] text-amber-900 leading-relaxed">
                        فور موافقة الأدمن وفتح المحاولة الثانية سيظهر لك زر البدء مباشرة في التطبيق.
                      </p>
                    </div>
                    {onRequestRetry && (
                      <button
                        type="button"
                        onClick={() => {
                          setRetryReason(effectiveRetryReason ?? '');
                          setEditingRetryRequest(true);
                        }}
                        className="w-full rounded-xl border border-[#10323F]/25 bg-[#F9F6F0] py-2.5 text-xs font-bold text-[#10323F] hover:bg-[#EFE8D8] min-h-[44px]"
                      >
                        تعديل سبب الطلب
                      </button>
                    )}
                  </div>
                ) : onRequestRetry ? (
                  <div className="space-y-3">
                    <div>
                      <h4 className="text-sm font-extrabold text-[#10323F]">
                        طلب فتح المحاولة الثانية من الأدمن
                      </h4>
                      <p className="text-xs text-[#5C6B73] mt-0.5">
                        اذكر بوضوح سبب الحاجة لإعادة المحاولة (مثال: فصل النت، خروج مفاجئ...) ليتمكن الأدمن من مراجعته وفتح المحاولة الثانية لك:
                      </p>
                    </div>

                    <div className="flex flex-wrap gap-1.5">
                      {RETRY_REASON_QUICK_CHIPS.map((chip) => (
                        <button
                          key={chip}
                          type="button"
                          onClick={() => setRetryReason(chip)}
                          className={`rounded-full px-3 py-1.5 text-[11px] font-bold border transition ${
                            retryReason.trim() === chip
                              ? 'bg-[#10323F] text-white border-[#10323F]'
                              : 'bg-[#FAF6EC] text-[#10323F] border-[#E5CF97] hover:bg-[#F3E9D2]'
                          }`}
                        >
                          {chip}
                        </button>
                      ))}
                    </div>

                    <textarea
                      value={retryReason}
                      onChange={(e) => setRetryReason(e.target.value)}
                      rows={3}
                      maxLength={140}
                      data-testid="quiz_retry_reason_input"
                      placeholder="اكتب سبب طلب المحاولة الثانية هنا (إلزامي)..."
                      className="w-full rounded-2xl border border-[#D8CEB8] bg-[#FAF8F4] px-3.5 py-2.5 text-xs font-semibold text-[#10323F] focus:border-[#10323F] focus:outline-none"
                    />

                    <button
                      type="button"
                      disabled={isRequestingRetry || retryReason.trim().length < 3}
                      onClick={() => void handleSendRetryRequest()}
                      data-testid="quiz_request_retry_submit"
                      className="w-full rounded-2xl bg-gradient-to-l from-[#7A1E2C] to-[#9B2739] hover:opacity-95 disabled:opacity-45 text-white py-3 px-4 text-xs font-black shadow-sm flex items-center justify-center gap-2 min-h-[48px]"
                    >
                      <Send className="w-4 h-4 text-[#F3DA9E]" />
                      <span>
                        {isRequestingRetry
                          ? 'جارٍ إرسال الطلب للأدمن...'
                          : 'إرسال طلب المحاولة الثانية للأدمن'}
                      </span>
                    </button>
                  </div>
                ) : null}
              </div>
            </div>
          )}

          {/* PHASE 3: SCORE RESULT CARD AFTER SUBMISSION */}
          {phase === 'submitted' && submittedResult && (
            <div className="space-y-4">
              <div className="rounded-3xl bg-gradient-to-l from-[#10323F] to-[#1A4B5C] p-5 text-white shadow-lg border border-[#C99B3B]/40">
                {wasTimedOut && (
                  <div className="mb-3 rounded-2xl bg-amber-400/20 border border-amber-300/50 px-3.5 py-2 text-xs font-bold text-amber-100 flex items-center gap-2">
                    <Clock className="w-4 h-4 shrink-0 text-amber-300" />
                    <span>انتهى وقت الـ 45 دقيقة — تم إغلاق الامتحان وإرسال إجاباتك تلقائياً.</span>
                  </div>
                )}

                <div className="flex items-center gap-3 mb-3">
                  <div className="w-12 h-12 rounded-2xl bg-[#C99B3B]/25 border border-[#C99B3B] flex items-center justify-center text-[#F3DA9E] shrink-0">
                    <Award className="w-7 h-7" />
                  </div>
                  <div>
                    <div className="inline-flex items-center gap-1 rounded-full bg-amber-400/25 px-2.5 py-0.5 text-[11px] font-bold text-[#F3DA9E] mb-1">
                      <Hourglass className="w-3 h-3" />
                      <span>تم إرسال النتيجة — بانتظار اعتماد الأدمن</span>
                    </div>
                    <div className="text-2xl font-black text-white">
                      {submittedResult.earnedPoints} / {submittedResult.maxPoints} نقطة
                    </div>
                    <div className="text-xs text-[#D3E5EC]">
                      {submittedResult.correctCount} إجابة صحيحة من {submittedResult.totalItems} سؤال ({submittedResult.percent}%) • المحاولة {attemptsUsedAfterRun} من {maxAttempts}
                    </div>
                  </div>
                </div>

                <div className="grid grid-cols-3 gap-2 text-center">
                  <div className="rounded-xl bg-white/10 p-2.5">
                    <div className="text-[11px] text-[#D3E5EC]">اختيار من متعدد</div>
                    <div className="text-sm font-extrabold text-[#F3DA9E]">
                      {submittedResult.mcqCorrect} / {submittedResult.mcqTotal}
                    </div>
                  </div>
                  <div className="rounded-xl bg-white/10 p-2.5">
                    <div className="text-[11px] text-[#D3E5EC]">صح وخطأ</div>
                    <div className="text-sm font-extrabold text-[#F3DA9E]">
                      {submittedResult.tfCorrect} / {submittedResult.tfTotal}
                    </div>
                  </div>
                  <div className="rounded-xl bg-[#C99B3B]/25 border border-[#C99B3B]/50 p-2.5">
                    <div className="text-[11px] text-[#F3DA9E]">أعلى نتيجة مسجلة</div>
                    <div className="text-sm font-black text-white">
                      {bestScoreDisplay} / {quiz.maxPoints}
                    </div>
                  </div>
                </div>

                <p className="text-xs text-[#E4F0F4] mt-3 leading-relaxed">
                  {needsAdminApprovalAfterRun
                    ? 'تم تسجيل نتيجتك في المحاولة الأولى وبانتظار اعتماد الأدمن. المحاولة الثانية مغلقة ولا تُفتح إلا بموافقة الأدمن بعد توضيح سبب الإعادة (وتبقى الإجابات الصحيحة مخفية حتى الاعتماد وإتاحتها من الأدمن).'
                    : remainingAfterRun > 0
                      ? `تُحتسب أعلى محاولة تلقائياً وتُضاف لرصيدك بعد اعتماد الأدمن. متبقي لك ${remainingAfterRun} محاولة إضافية إن أردت تحسين درجتك (تظل الإجابات مخفية حتى الاعتماد وإتاحتها للمراجعة من الأدمن).`
                      : `استنفدت جميع المحاولات (${maxAttempts}/${maxAttempts}) وتم حفظ أعلى نتيجة لك بانتظار اعتماد الأدمن. ستُتاح مراجعة الإجابات (الصح والخطأ) بعد الاعتماد عند إتاحتها من الأدمن.`}
                </p>

                {remainingAfterRun > 0 && !isApproved && !needsAdminApprovalAfterRun && (
                  <button
                    type="button"
                    onClick={() => {
                      setAcknowledgedRules(false);
                      setPhase('briefing');
                    }}
                    className="mt-3 w-full rounded-2xl bg-[#C99B3B] hover:opacity-95 text-[#10323F] py-3 px-4 text-xs font-black min-h-[48px] flex items-center justify-center gap-2"
                  >
                    <Play className="w-4 h-4" />
                    <span>
                      بدء محاولة إضافية لتحسين الدرجة (المتبقي {remainingAfterRun} من {maxAttempts})
                    </span>
                  </button>
                )}

                {needsAdminApprovalAfterRun && onRequestRetry && (
                  <button
                    type="button"
                    onClick={() => setPhase('locked_retry')}
                    className="mt-3 w-full rounded-2xl bg-[#C99B3B] hover:opacity-95 text-[#10323F] py-3 px-4 text-xs font-black min-h-[48px] flex items-center justify-center gap-2"
                  >
                    <Lock className="w-4 h-4" />
                    <span>طلب المحاولة الثانية من الأدمن (توضيح السبب)</span>
                  </button>
                )}
              </div>
            </div>
          )}

          {/* Scrollable Anti-Refresh Reminder + Unanswered Filter during active quiz */}
          {phase === 'active' && (
            <div className="space-y-1.5">
              <div className="flex items-center gap-1.5 rounded-xl bg-amber-50 border border-amber-200 px-2.5 py-1.5 text-[11px] font-bold text-amber-950">
                <AlertTriangle className="w-3.5 h-3.5 shrink-0 text-amber-600" />
                <span>لا تقم بعمل Refresh أو إغلاق التطبيق — تُرسل الإجابات تلقائياً عند انتهاء الـ 45 دقيقة</span>
              </div>
              <div className="flex items-center justify-between rounded-xl bg-white border border-[#E5DEC9] px-3 py-1.5">
                <div className="flex items-center gap-1.5 text-xs font-bold text-[#10323F]">
                  <Filter className="w-3.5 h-3.5 text-[#C99B3B]" />
                  <span>عرض غير المجاب عليها فقط</span>
                </div>
                <button
                  type="button"
                  onClick={() => setOnlyUnanswered((v) => !v)}
                  className={`px-2.5 py-1 rounded-lg text-[11px] font-bold transition min-h-[30px] ${
                    onlyUnanswered
                      ? 'bg-[#10323F] text-white'
                      : 'bg-[#F4EFE4] text-[#5C6B73]'
                  }`}
                >
                  {onlyUnanswered ? 'مفعّل ✓' : 'الكل'}
                </button>
              </div>
            </div>
          )}

          {/* REVIEW SUMMARY BANNER & FILTER CHIPS */}
          {canShowAnswers && (
            <div className="space-y-2">
              <div
                className={`rounded-2xl border p-3 text-xs font-bold leading-relaxed ${
                  adminPreview && !reviewParticipantName
                    ? 'bg-[#10323F] border-[#C99B3B] text-white'
                    : 'bg-emerald-50 border-emerald-300 text-emerald-950'
                }`}
              >
                {adminPreview && reviewParticipantName ? (
                  <span>
                    👁️ مراجعة إجابات المشترك <strong>{reviewParticipantName}</strong> — النتيجة المعتمدة:{' '}
                    <strong>
                      {bestScoreDisplay} / {quiz.maxPoints} نقطة
                    </strong>
                    {hasRecordedAnswers
                      ? ` (${reviewStats.correct} صح ✅ • ${reviewStats.wrong} خطأ ❌${
                          reviewStats.unanswered > 0 ? ` • ${reviewStats.unanswered} بدون إجابة` : ''
                        })`
                      : ' — (مسابقة سابقة بدون سجل إجابات فردي محفوظ؛ يظهر نموذج الإجابات الصحيحة)'}
                  </span>
                ) : adminPreview ? (
                  <span>
                    وضع معاينة الخدام: جميع الأسئلة ({quiz.mcq.length} اختيار + {quiz.tf.length} صح وخطأ) والإجابات الصحيحة معروضة للمراجعة.
                  </span>
                ) : hasRecordedAnswers ? (
                  <span>
                    ✅ تم اعتماد نتيجتك النهائية ({bestScoreDisplay} / {quiz.maxPoints} نقطة) وأتاح الأدمن لك مراجعة إجاباتك: {reviewStats.correct} صح ✅ • {reviewStats.wrong} خطأ ❌
                    {reviewStats.unanswered > 0 ? ` • ${reviewStats.unanswered} بدون إجابة` : ''}.
                  </span>
                ) : (
                  <span>
                    ✅ تم اعتماد نتيجتك النهائية ({bestScoreDisplay} / {quiz.maxPoints} نقطة) وأتاح الأدمن لك مراجعة نموذج الإجابات الصحيحة أدناه (إجاباتك التفصيلية تظهر تلقائياً للمسابقات المسجلة بعد التحديث أو على نفس الجهاز).
                  </span>
                )}
              </div>

              {hasRecordedAnswers && (
                <div className="flex flex-wrap items-center gap-1.5">
                  {(
                    [
                      { key: 'all', label: `الكل (${quiz.totalItems})` },
                      { key: 'wrong', label: `الأخطاء فقط ❌ (${reviewStats.wrong + reviewStats.unanswered})` },
                      { key: 'correct', label: `الصحيحة ✅ (${reviewStats.correct})` },
                    ] as const
                  ).map((chip) => {
                    const active = reviewFilter === chip.key;
                    return (
                      <button
                        key={chip.key}
                        type="button"
                        onClick={() => setReviewFilter(chip.key)}
                        className={`rounded-full border px-3 py-1 text-[11px] font-extrabold transition ${
                          active
                            ? 'bg-[#10323F] border-[#10323F] text-[#F3DA9E]'
                            : 'bg-white border-[#D8CEB8] text-[#10323F] hover:bg-[#F4EFE4]'
                        }`}
                      >
                        {chip.label}
                      </button>
                    );
                  })}
                </div>
              )}
            </div>
          )}

          {/* QUESTIONS LIST (Active OR Allowed Review) */}
          {(phase === 'active' || canShowAnswers) && (
            <>
              {/* SECTION 1: MCQ (50) */}
              {section === 'mcq' && (
                <div className="space-y-2.5">
                  {filteredMcq.length === 0 ? (
                    <div className="rounded-2xl bg-emerald-50 border border-emerald-200 p-6 text-center text-sm font-bold text-emerald-800">
                      {canShowAnswers
                        ? reviewFilter === 'wrong'
                          ? 'ممتاز! لا توجد أي أخطاء في قسم الاختيار من متعدد 🎉'
                          : 'لا توجد أسئلة مطابقة لهذا الفلتر في قسم الاختيار من متعدد.'
                        : `أحسنت! أجبت على جميع أسئلة الاختيار من متعدد (${quiz.mcq.length}/${quiz.mcq.length}) ✅`}
                    </div>
                  ) : (
                    filteredMcq.map((item) => {
                      const originalNum = quiz.mcq.findIndex((q) => q.id === item.id) + 1;
                      const picked = draft.mcqAnswers[item.id];
                      const answeredThis = typeof picked === 'number';
                      const gotRight = answeredThis && picked === item.a;
                      return (
                        <div
                          key={item.id}
                          className={`rounded-2xl bg-white border p-3 shadow-xs ${
                            canShowAnswers && hasRecordedAnswers
                              ? gotRight
                                ? 'border-emerald-300'
                                : 'border-rose-300'
                              : 'border-[#E5DEC9]'
                          }`}
                        >
                          <div className="flex items-start gap-2 mb-2">
                            <span className="w-6 h-6 rounded-lg bg-[#10323F] text-[#F3DA9E] text-[11px] font-black flex items-center justify-center shrink-0 mt-0.5">
                              {originalNum}
                            </span>
                            <div className="flex-1 min-w-0">
                              <p className="text-[13.5px] font-extrabold text-[#10323F] leading-snug">
                                {item.q}{' '}
                                <span className="text-[10.5px] font-bold text-[#A57A20] whitespace-nowrap">
                                  ({quiz.pointsPerItem} نقطتان)
                                </span>
                              </p>
                              {canShowAnswers && hasRecordedAnswers && (
                                <span
                                  className={`mt-1 inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[10px] font-extrabold ${
                                    gotRight
                                      ? 'bg-emerald-100 text-emerald-800'
                                      : answeredThis
                                        ? 'bg-rose-100 text-rose-800'
                                        : 'bg-slate-100 text-slate-700'
                                  }`}
                                >
                                  {gotRight
                                    ? '✅ إجابتك صحيحة'
                                    : answeredThis
                                      ? '❌ إجابتك خاطئة'
                                      : '⚪ لم تُجب على هذا السؤال'}
                                </span>
                              )}
                            </div>
                          </div>
                          <div className="space-y-1.5">
                            {item.o.map((opt, optIdx) => {
                              const isPicked = picked === optIdx;
                              const isCorrect = item.a === optIdx;
                              let style =
                                'bg-[#FAF8F4] border-[#E6DFCE] text-[#1D2D35] hover:border-[#C99B3B]';
                              if (canShowAnswers) {
                                if (isCorrect) {
                                  style =
                                    'bg-emerald-50 border-emerald-500 text-emerald-900 font-bold';
                                } else if (isPicked && !isCorrect) {
                                  style = 'bg-rose-50 border-rose-400 text-rose-900 font-bold';
                                }
                              } else if (isPicked) {
                                style = 'bg-[#10323F] border-[#10323F] text-white font-bold shadow-sm';
                              }
                              return (
                                <button
                                  key={optIdx}
                                  type="button"
                                  disabled={phase !== 'active'}
                                  onClick={() => handleSelectMcq(item.id, optIdx)}
                                  className={`w-full text-right rounded-xl border px-3 py-2 text-[13px] transition flex items-center justify-between gap-2 min-h-[42px] ${style}`}
                                >
                                  <div className="flex items-center gap-2">
                                    <span
                                      className={`w-6 h-6 rounded-lg text-[11px] font-extrabold flex items-center justify-center shrink-0 ${
                                        isPicked && !canShowAnswers
                                          ? 'bg-[#C99B3B] text-[#10323F]'
                                          : canShowAnswers && isCorrect
                                            ? 'bg-emerald-600 text-white'
                                            : canShowAnswers && isPicked && !isCorrect
                                              ? 'bg-rose-600 text-white'
                                              : 'bg-[#ECE6D6] text-[#10323F]'
                                      }`}
                                    >
                                      {ARABIC_OPTION_LETTERS[optIdx] ?? optIdx + 1}
                                    </span>
                                    <span className="leading-snug">{opt}</span>
                                  </div>
                                  <div className="flex items-center gap-1 shrink-0">
                                    {canShowAnswers && isPicked && isCorrect && (
                                      <span className="rounded-full bg-emerald-600 px-2 py-0.5 text-[9.5px] font-extrabold text-white">
                                        إجابتك ✓
                                      </span>
                                    )}
                                    {canShowAnswers && !isPicked && isCorrect && (
                                      <span className="rounded-full bg-emerald-100 border border-emerald-400 px-2 py-0.5 text-[9.5px] font-extrabold text-emerald-800">
                                        الإجابة الصحيحة
                                      </span>
                                    )}
                                    {canShowAnswers && isPicked && !isCorrect && (
                                      <span className="rounded-full bg-rose-600 px-2 py-0.5 text-[9.5px] font-extrabold text-white">
                                        إجابتك ✗
                                      </span>
                                    )}
                                    {canShowAnswers && isCorrect && (
                                      <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
                                    )}
                                    {canShowAnswers && isPicked && !isCorrect && (
                                      <XCircle className="w-4 h-4 text-rose-600 shrink-0" />
                                    )}
                                  </div>
                                </button>
                              );
                            })}
                          </div>
                        </div>
                      );
                    })
                  )}
                </div>
              )}

              {/* SECTION 2: TRUE / FALSE (50) */}
              {section === 'tf' && (
                <div className="space-y-2.5">
                  {filteredTf.length === 0 ? (
                    <div className="rounded-2xl bg-emerald-50 border border-emerald-200 p-6 text-center text-sm font-bold text-emerald-800">
                      {canShowAnswers
                        ? reviewFilter === 'wrong'
                          ? 'ممتاز! لا توجد أي أخطاء في قسم الصح والخطأ 🎉'
                          : 'لا توجد أسئلة مطابقة لهذا الفلتر في قسم الصح والخطأ.'
                        : `أحسنت! أجبت على جميع أسئلة الصح والخطأ (${quiz.tf.length}/${quiz.tf.length}) ✅`}
                    </div>
                  ) : (
                    filteredTf.map((item) => {
                      const originalNum =
                        quiz.mcq.length + quiz.tf.findIndex((q) => q.id === item.id) + 1;
                      const picked = draft.tfAnswers[item.id];
                      const answeredThis = typeof picked === 'boolean';
                      const gotRight = answeredThis && picked === item.a;
                      return (
                        <div
                          key={item.id}
                          className={`rounded-2xl bg-white border p-3 shadow-xs ${
                            canShowAnswers && hasRecordedAnswers
                              ? gotRight
                                ? 'border-emerald-300'
                                : 'border-rose-300'
                              : 'border-[#E5DEC9]'
                          }`}
                        >
                          <div className="flex items-start gap-2 mb-2">
                            <span className="w-6 h-6 rounded-lg bg-[#7A1E2C] text-white text-[11px] font-black flex items-center justify-center shrink-0 mt-0.5">
                              {originalNum}
                            </span>
                            <div className="flex-1 min-w-0">
                              <p className="text-[13.5px] font-extrabold text-[#10323F] leading-snug">
                                {item.q}{' '}
                                <span className="text-[10.5px] font-bold text-[#A57A20] whitespace-nowrap">
                                  ({quiz.pointsPerItem} نقطتان)
                                </span>
                              </p>
                              {canShowAnswers && hasRecordedAnswers && (
                                <span
                                  className={`mt-1 inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[10px] font-extrabold ${
                                    gotRight
                                      ? 'bg-emerald-100 text-emerald-800'
                                      : answeredThis
                                        ? 'bg-rose-100 text-rose-800'
                                        : 'bg-slate-100 text-slate-700'
                                  }`}
                                >
                                  {gotRight
                                    ? '✅ إجابتك صحيحة'
                                    : answeredThis
                                      ? '❌ إجابتك خاطئة'
                                      : '⚪ لم تُجب على هذا السؤال'}
                                </span>
                              )}
                            </div>
                          </div>
                          <div className="grid grid-cols-2 gap-2">
                            {[
                              { label: 'صح ✓', value: true },
                              { label: 'خطأ ✗', value: false },
                            ].map((choice) => {
                              const isPicked = picked === choice.value;
                              const isCorrect = item.a === choice.value;
                              let style =
                                'bg-[#FAF8F4] border-[#E6DFCE] text-[#1D2D35] hover:border-[#C99B3B]';
                              if (canShowAnswers) {
                                if (isCorrect) {
                                  style =
                                    'bg-emerald-50 border-emerald-500 text-emerald-900 font-extrabold';
                                } else if (isPicked && !isCorrect) {
                                  style =
                                    'bg-rose-50 border-rose-400 text-rose-900 font-extrabold';
                                }
                              } else if (isPicked) {
                                style =
                                  'bg-[#10323F] border-[#10323F] text-white font-extrabold shadow-sm';
                              }
                              return (
                                <button
                                  key={String(choice.value)}
                                  type="button"
                                  disabled={phase !== 'active'}
                                  onClick={() => handleSelectTf(item.id, choice.value)}
                                  className={`rounded-xl border py-2.5 px-3 text-sm transition flex flex-wrap items-center justify-center gap-1.5 min-h-[44px] ${style}`}
                                >
                                  <span>{choice.label}</span>
                                  {canShowAnswers && isPicked && isCorrect && (
                                    <span className="rounded-full bg-emerald-600 px-1.5 py-0.5 text-[9px] font-extrabold text-white">
                                      إجابتك ✓
                                    </span>
                                  )}
                                  {canShowAnswers && !isPicked && isCorrect && (
                                    <Check className="w-4 h-4 text-emerald-600" />
                                  )}
                                  {canShowAnswers && isPicked && !isCorrect && (
                                    <span className="rounded-full bg-rose-600 px-1.5 py-0.5 text-[9px] font-extrabold text-white">
                                      إجابتك ✗
                                    </span>
                                  )}
                                </button>
                              );
                            })}
                          </div>
                        </div>
                      );
                    })
                  )}
                </div>
              )}
            </>
          )}
        </div>
      </div>

      {/* Compact Bottom Sticky Action Bar */}
      <div className="bg-white border-t border-[#E5DEC9] px-3 py-2 shadow-lg shrink-0">
        <div className="max-w-3xl mx-auto space-y-1.5">
          {phase === 'active' && submitError && (
            <div
              role="alert"
              className="flex items-center gap-2 rounded-xl border border-rose-300 bg-rose-50 px-3 py-2 text-[11px] font-bold text-rose-900"
            >
              <AlertTriangle className="w-4 h-4 shrink-0 text-rose-600" />
              <span className="flex-1 leading-snug">{submitError}</span>
            </div>
          )}
          <div className="flex items-center justify-between gap-2.5">
            {phase === 'active' ? (
              <>
                <div className="text-[11px] text-[#5C6B73] leading-tight">
                  <div className="font-extrabold text-[#10323F]">
                    أجبت على {progress.answered} / {progress.total}
                  </div>
                  <div>المتبقي: {formatQuizCountdown(remainingSeconds)}</div>
                </div>
                <button
                  type="button"
                  disabled={isSubmitting || progress.answered === 0}
                  onClick={handleRequestSubmit}
                  data-testid="quiz_submit_button"
                  className="rounded-xl bg-gradient-to-l from-[#10323F] to-[#1A4B5C] hover:opacity-95 disabled:opacity-50 text-white px-4 py-2.5 text-xs font-extrabold shadow-sm flex items-center gap-1.5 min-h-[42px]"
                >
                  <CheckCircle2 className="w-4 h-4 text-[#F3DA9E]" />
                  <span>
                    {isSubmitting
                      ? 'جارٍ الإرسال...'
                      : submitError
                        ? 'إعادة محاولة الإرسال'
                        : 'إنهاء وإرسال للاعتماد'}
                  </span>
                </button>
              </>
            ) : (
              <button
                type="button"
                onClick={onClose}
                className="w-full rounded-xl bg-[#10323F] text-white py-2.5 text-sm font-extrabold min-h-[44px]"
              >
                العودة إلى التطبيق
              </button>
            )}
          </div>
        </div>
      </div>

      {/* Confirm Incomplete Modal */}
      {confirmIncomplete && (
        <div className="fixed inset-0 z-[60] bg-black/55 flex items-center justify-center p-4">
          <div className="w-full max-w-md rounded-3xl bg-white p-5 shadow-2xl space-y-4">
            <div className="flex items-center gap-2.5 text-[#10323F]">
              <HelpCircle className="w-6 h-6 text-[#C99B3B] shrink-0" />
              <h3 className="text-base font-extrabold">تأكيد إرسال المسابقة</h3>
            </div>
            <p className="text-sm text-[#3F4E56] leading-relaxed">
              أجبت على <strong>{progress.answered}</strong> سؤالاً من أصل{' '}
              <strong>{progress.total}</strong>، ومتبقي{' '}
              <strong className="text-rose-700">{progress.total - progress.answered}</strong> سؤال
              بدون إجابة. ستُرسل نتيجتك للمراجعة والاعتماد من الأدمن (ويتم الاحتفاظ دائماً بأعلى درجة بين محاولاتك الـ {maxAttempts}).
            </p>
            <div className="flex items-center gap-2.5">
              <button
                type="button"
                onClick={() => setConfirmIncomplete(false)}
                className="flex-1 rounded-2xl bg-[#F4EFE4] text-[#10323F] py-3 text-sm font-extrabold min-h-[48px]"
              >
                إكمال الأسئلة أولاً
              </button>
              <button
                type="button"
                onClick={() => void finalizeSubmit(false)}
                className="flex-1 rounded-2xl bg-[#10323F] text-white py-3 text-sm font-extrabold min-h-[48px]"
              >
                إرسال النتيجة الآن
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Confirm Early Exit Modal while Timer is Running */}
      {confirmEarlyExit && (
        <div className="fixed inset-0 z-[60] bg-black/55 flex items-center justify-center p-4">
          <div className="w-full max-w-md rounded-3xl bg-white p-5 shadow-2xl space-y-4">
            <div className="flex items-center gap-2.5 text-rose-800">
              <AlertTriangle className="w-6 h-6 text-rose-600 shrink-0" />
              <h3 className="text-base font-extrabold">تحذير: الخروج قبل تسليم المسابقة!</h3>
            </div>
            <p className="text-sm text-[#3F4E56] leading-relaxed">
              المسابقة قيد التشغيل الآن (المحاولة {currentAttemptNumber} من {maxAttempts}).
              إذا خرجت بدون تسليم ستُحتسب هذه المحاولة وتفقد إجاباتك الحالية.{' '}
              {needsAdminGate && currentAttemptNumber < maxAttempts
                ? 'وتذكّر أن المحاولة الثانية لا تُفتح إلا بموافقة الأدمن بعد توضيح السبب.'
                : 'يمكنك تسليم إجاباتك الحالية الآن أو متابعة الحل.'}
            </p>
            <div className="flex flex-col gap-2">
              <button
                type="button"
                onClick={() => setConfirmEarlyExit(false)}
                className="w-full rounded-2xl bg-[#10323F] text-white py-3 text-sm font-extrabold min-h-[48px]"
              >
                الاستمرار في حل المسابقة
              </button>
              {progress.answered > 0 && (
                <button
                  type="button"
                  onClick={() => void finalizeSubmit(false)}
                  className="w-full rounded-2xl bg-[#C99B3B] text-[#10323F] py-3 text-sm font-extrabold min-h-[48px]"
                >
                  تسليم إجاباتي الحالية ({progress.answered}/{progress.total}) للاعتماد
                </button>
              )}
              <button
                type="button"
                onClick={() => {
                  setConfirmEarlyExit(false);
                  onClose();
                }}
                className="w-full rounded-2xl bg-rose-50 border border-rose-200 text-rose-800 py-2.5 text-xs font-extrabold min-h-[44px]"
              >
                خروج بدون تسليم (تُحتسب المحاولة)
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
