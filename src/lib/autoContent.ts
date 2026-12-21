import dailyDevotionsRaw from '../data/daily_devotions.json';
import quizWeek1Raw from '../data/quiz_week_1.json';
import quizWeek2Raw from '../data/quiz_week_2.json';
import quizWeek3Raw from '../data/quiz_week_3.json';
import quizWeek4Raw from '../data/quiz_week_4.json';
import quizWeek5Raw from '../data/quiz_week_5.json';
import type { AppConfig, FastDate, TaskSubmission } from '../types';
import { compareFastDate, daysBetween, FastCalendar, todayFastDate } from './fastCalendar';

export const QUIZ_DURATION_SECONDS = 45 * 60;
export const MAX_QUIZ_ATTEMPTS = 3;
export const MAX_QUIZ_ATTEMPTS_FROM_WEEK_2 = 2;
export const MAX_ADMIN_GRANTED_ATTEMPTS = 20;

export function getMaxQuizAttempts(weekNumber: number): number {
  return weekNumber <= 1 ? MAX_QUIZ_ATTEMPTS : MAX_QUIZ_ATTEMPTS_FROM_WEEK_2;
}

export function requiresAdminRetryApproval(weekNumber: number): boolean {
  return weekNumber >= 2;
}

export function extractQuizWeekFromPeriodKey(periodKey: string): number | null {
  const match = periodKey.trim().match(/^(?:TRIAL_)?QUIZ_WEEK_([1-5])$/i);
  if (!match) return null;
  const num = Number(match[1]);
  return Number.isFinite(num) && num >= 1 && num <= 5 ? num : null;
}

export function sanitizeQuizReason(raw: string): string {
  return raw.replace(/[«»]/g, '"').replace(/\s+/g, ' ').trim();
}

export function buildRetryRequestTag(reason: string): string {
  return `🔁 طلب محاولة ثانية: «${sanitizeQuizReason(reason)}»`;
}

export function buildRetryApprovalAdminNote(reason: string, grantedAttempt = 2): string {
  const clean = sanitizeQuizReason(reason);
  if (grantedAttempt <= 2) {
    return `🔓 موافقة الأدمن على المحاولة الثانية — السبب: «${clean}»`;
  }
  return `🔓 موافقة الأدمن حتى المحاولة ${grantedAttempt} (إضافية) — السبب: «${clean}»`;
}

export function buildRetryUsedAdminNote(reason: string, usedAttempt = 2): string {
  const clean = sanitizeQuizReason(reason);
  if (usedAttempt <= 2) {
    return `تم استهلاك المحاولة الثانية — السبب: «${clean}»`;
  }
  return `تم استهلاك المحاولة ${usedAttempt} (إضافية) — السبب: «${clean}»`;
}

export function parseQuizRetryRequestFromNote(note?: string): string | null {
  if (!note) return null;
  const match = note.match(/طلب محاولة (?:ثانية|إضافية)\s*:\s*«([^»]+)»/);
  return match?.[1]?.trim() || null;
}

export function parseQuizRetryApprovalFromAdminNote(adminNote?: string): {
  approved: boolean;
  used: boolean;
  reason: string | null;
  grantedAttempt: number | null;
} {
  if (!adminNote) return { approved: false, used: false, reason: null, grantedAttempt: null };
  const usedNumMatch = adminNote.match(
    /تم استهلاك المحاولة\s+(\d+)(?:\s*\(إضافية\))?(?:\s*—\s*السبب\s*:\s*«([^»]+)»)?/
  );
  if (usedNumMatch) {
    const num = Number(usedNumMatch[1]);
    return {
      approved: false,
      used: true,
      grantedAttempt: Number.isFinite(num) && num >= 2 ? num : 2,
      reason: usedNumMatch[2]?.trim() || null,
    };
  }
  const usedMatch = adminNote.match(/تم استهلاك المحاولة الثانية(?:\s*—\s*السبب\s*:\s*«([^»]+)»)?/);
  if (usedMatch) {
    return { approved: false, used: true, grantedAttempt: 2, reason: usedMatch[1]?.trim() || null };
  }
  const approvedNumMatch = adminNote.match(
    /موافقة الأدمن\s+(?:حتى|على)\s+المحاولة\s+(\d+)(?:\s*\(إضافية\))?(?:\s*—\s*السبب\s*:\s*«([^»]+)»)?/
  );
  if (approvedNumMatch) {
    const num = Number(approvedNumMatch[1]);
    return {
      approved: true,
      used: false,
      grantedAttempt: Number.isFinite(num) && num >= 2 ? num : 2,
      reason: approvedNumMatch[2]?.trim() || null,
    };
  }
  const approvedMatch = adminNote.match(/موافقة الأدمن على المحاولة الثانية(?:\s*—\s*السبب\s*:\s*«([^»]+)»)?/);
  if (approvedMatch) {
    return { approved: true, used: false, grantedAttempt: 2, reason: approvedMatch[1]?.trim() || null };
  }
  return { approved: false, used: false, reason: null, grantedAttempt: null };
}

export const QUIZ_REVIEW_ALLOWED_TAG = '👁️ السماح بمراجعة الإجابات';

export function isQuizReviewAllowedFromAdminNote(adminNote?: string | null): boolean {
  if (!adminNote) return false;
  return (
    adminNote.includes(QUIZ_REVIEW_ALLOWED_TAG) ||
    adminNote.includes('[[QUIZ_REVIEW_ON]]') ||
    /السماح بمراجعة الإجابات/.test(adminNote)
  );
}

export function stripQuizReviewTagFromAdminNote(adminNote?: string | null): string {
  if (!adminNote) return '';
  return adminNote
    .replace(/\s*(?:•|\|)?\s*👁️?\s*السماح بمراجعة الإجابات/g, '')
    .replace(/\s*\[\[QUIZ_REVIEW_ON\]\]/g, '')
    .replace(/^\s*•\s*/, '')
    .replace(/\s*•\s*$/, '')
    .trim();
}

export function withQuizReviewAllowedInAdminNote(
  adminNote: string | null | undefined,
  allowed: boolean
): string {
  const clean = stripQuizReviewTagFromAdminNote(adminNote);
  if (!allowed) return clean;
  return clean ? `${clean} • ${QUIZ_REVIEW_ALLOWED_TAG}` : QUIZ_REVIEW_ALLOWED_TAG;
}

const QUIZ_ANSWERS_TAG_REGEX = /\s*(?:•\s*)?\[\[QA:([0-9-]*)\|([01-]*)\]\]/g;

export function encodeAutoQuizAnswersTag(quiz: AutoWeeklyQuiz, draft: AutoQuizDraft): string {
  const mcqPart = quiz.mcq
    .map((q) => {
      const picked = draft.mcqAnswers[q.id];
      return typeof picked === 'number' && picked >= 0 && picked <= 9 ? String(picked) : '-';
    })
    .join('');
  const tfPart = quiz.tf
    .map((q) => {
      const picked = draft.tfAnswers[q.id];
      return typeof picked === 'boolean' ? (picked ? '1' : '0') : '-';
    })
    .join('');
  return `[[QA:${mcqPart}|${tfPart}]]`;
}

export function extractRawAutoQuizAnswersTag(note?: string | null): string | null {
  if (!note) return null;
  const match = note.match(/\[\[QA:[0-9-]*\|[01-]*\]\]/);
  return match ? match[0] : null;
}

export function stripAutoQuizAnswersTag(note?: string | null): string {
  if (!note) return '';
  return note.replace(QUIZ_ANSWERS_TAG_REGEX, '').trim();
}

export function parseAutoQuizAnswersFromNote(
  quiz: AutoWeeklyQuiz,
  note?: string | null
): AutoQuizDraft | null {
  if (!note) return null;
  const match = note.match(/\[\[QA:([0-9-]*)\|([01-]*)\]\]/);
  if (!match) return null;
  const mcqStr = match[1] ?? '';
  const tfStr = match[2] ?? '';
  const mcqAnswers: Record<string, number> = {};
  const tfAnswers: Record<string, boolean> = {};
  quiz.mcq.forEach((q, idx) => {
    const ch = mcqStr[idx];
    if (ch && ch >= '0' && ch <= '9') {
      const n = Number(ch);
      if (n < q.o.length) {
        mcqAnswers[q.id] = n;
      }
    }
  });
  quiz.tf.forEach((q, idx) => {
    const ch = tfStr[idx];
    if (ch === '1') tfAnswers[q.id] = true;
    else if (ch === '0') tfAnswers[q.id] = false;
  });
  return {
    mcqAnswers,
    tfAnswers,
    matchAnswers: {},
    updatedAt: Date.now(),
  };
}

export interface DailyDevotion {
  dayNumber: number;
  chapterLabel: string;
  verseText: string;
  verseRef: string;
  fatherQuote: string;
  fatherName: string;
}

export interface AutoMcqQuestion {
  id: string;
  q: string;
  o: string[];
  a: number;
}

export interface AutoTfQuestion {
  id: string;
  q: string;
  a: boolean;
}

export interface AutoMatchPair {
  l: string;
  r: string;
}

export interface AutoMatchGroup {
  id: string;
  title: string;
  pairs: AutoMatchPair[];
}

export interface AutoWeeklyQuiz {
  weekNumber: number;
  titleAr: string;
  subtitleAr: string;
  pointsPerItem: number;
  totalItems: number;
  maxPoints: number;
  mcq: AutoMcqQuestion[];
  tf: AutoTfQuestion[];
  match: AutoMatchGroup[];
}

export interface AutoQuizDraft {
  mcqAnswers: Record<string, number>;
  tfAnswers: Record<string, boolean>;
  matchAnswers: Record<string, number>;
  updatedAt: number;
}

export interface AutoQuizGradeResult {
  mcqCorrect: number;
  mcqTotal: number;
  tfCorrect: number;
  tfTotal: number;
  matchCorrect: number;
  matchTotal: number;
  correctCount: number;
  totalItems: number;
  answeredCount: number;
  earnedPoints: number;
  maxPoints: number;
  percent: number;
}

export interface AutoQuizAttemptRecord {
  attemptsUsed: number;
  scores: number[];
  bestPoints: number;
  lastSubmittedAt?: number;
}

export interface UserAutoQuizState {
  submission: TaskSubmission | undefined;
  maxAttempts: number;
  requiresAdminRetryApproval: boolean;
  attemptsUsed: number;
  remainingAttempts: number;
  bestPoints: number | null;
  scores: number[];
  isApproved: boolean;
  isPending: boolean;
  retryRequested: boolean;
  retryRequestReason: string | null;
  retryApprovedByAdmin: boolean;
  retryApprovalReason: string | null;
  needsAdminApprovalForRetry: boolean;
  canAttempt: boolean;
  reviewAllowedByAdmin: boolean;
  canReviewAnswers: boolean;
}

export const DEFAULT_ENABLED_QUIZ_WEEKS: number[] = [1];

const DAILY_DEVOTIONS: DailyDevotion[] = dailyDevotionsRaw as DailyDevotion[];

const AUTO_WEEKLY_QUIZZES: AutoWeeklyQuiz[] = [
  quizWeek1Raw as AutoWeeklyQuiz,
  quizWeek2Raw as AutoWeeklyQuiz,
  quizWeek3Raw as AutoWeeklyQuiz,
  quizWeek4Raw as AutoWeeklyQuiz,
  quizWeek5Raw as AutoWeeklyQuiz,
];

function utcEpochDay(date: FastDate): number {
  return Math.floor(Date.UTC(date.year, date.month - 1, date.day) / 86_400_000);
}

/**
 * Returns today's automatic Bible verse (from the official daily syllabus) +
 * Coptic Orthodox Church Father quote aligned with Nativity Fast & the Incarnation.
 */
export function getTodayAutoDevotion(today: FastDate = todayFastDate()): DailyDevotion {
  const count = DAILY_DEVOTIONS.length;
  if (count === 0) {
    return {
      dayNumber: 1,
      chapterLabel: 'إنجيل لوقا — الإصحاح 2',
      verseText: '«الْمَجْدُ للهِ فِي الأَعَالِي، وَعَلَى الأَرْضِ السَّلاَمُ، وَبِالنَّاسِ الْمَسَرَّةُ»',
      verseRef: 'إنجيل لوقا 2: 14',
      fatherQuote: 'أخلى الكلمة ذاته وُلد في مزود حقير ليعلمنا أن التواضع هو الطريق الملكي لمعاينة مجد الله.',
      fatherName: 'القديس كيرلس عمود الدين',
    };
  }

  const isBefore = compareFastDate(today, FastCalendar.START_DATE) < 0;
  const isAfter = compareFastDate(today, FastCalendar.END_DATE) > 0;

  if (!isBefore && !isAfter) {
    const dayIdx = Math.min(Math.max(daysBetween(FastCalendar.START_DATE, today), 0), count - 1);
    return DAILY_DEVOTIONS[dayIdx];
  }

  const epoch = utcEpochDay(today);
  const rotatedIdx = ((epoch % count) + count) % count;
  return DAILY_DEVOTIONS[rotatedIdx];
}

export function getAllAutoWeeklyQuizzes(): AutoWeeklyQuiz[] {
  return AUTO_WEEKLY_QUIZZES;
}

export function getAutoWeeklyQuiz(weekNumber: number): AutoWeeklyQuiz {
  const safe = Math.min(Math.max(Math.round(weekNumber || 1), 1), AUTO_WEEKLY_QUIZZES.length);
  return AUTO_WEEKLY_QUIZZES[safe - 1] ?? AUTO_WEEKLY_QUIZZES[0];
}

export function sanitizeEnabledQuizWeeks(raw: unknown): number[] {
  if (!Array.isArray(raw)) return [...DEFAULT_ENABLED_QUIZ_WEEKS];
  const unique = new Set<number>();
  for (const item of raw) {
    const num = Number(item);
    if (Number.isFinite(num) && num >= 1 && num <= 5) {
      unique.add(Math.round(num));
    }
  }
  return Array.from(unique).sort((a, b) => a - b);
}

export function getEnabledQuizWeeks(config: AppConfig | null | undefined): number[] {
  if (!config || !Array.isArray(config.enabledQuizWeeks)) {
    return [...DEFAULT_ENABLED_QUIZ_WEEKS];
  }
  return sanitizeEnabledQuizWeeks(config.enabledQuizWeeks);
}

export function withToggledQuizWeek(config: AppConfig, weekNumber: number, enabled: boolean): AppConfig {
  const current = new Set(getEnabledQuizWeeks(config));
  const safeWeek = Math.min(Math.max(Math.round(weekNumber), 1), 5);
  if (enabled) current.add(safeWeek);
  else current.delete(safeWeek);
  const nextWeeks = Array.from(current).sort((a, b) => a - b);
  return {
    ...config,
    activeWeek: enabled ? safeWeek : (nextWeeks[nextWeeks.length - 1] ?? config.activeWeek),
    enabledQuizWeeks: nextWeeks,
  };
}

export function autoQuizPeriodKey(weekNumber: number, today: FastDate = todayFastDate()): string {
  const safe = Math.min(Math.max(Math.round(weekNumber), 1), 5);
  return FastCalendar.isTrialMode(today) ? `TRIAL_QUIZ_WEEK_${safe}` : `QUIZ_WEEK_${safe}`;
}

/**
 * Finds the participant's active quiz submission for a given week (approved or pending).
 * Prefers an approved record if multiple exist.
 */
export function findUserAutoQuizSubmission(
  submissions: TaskSubmission[],
  userId: string,
  weekNumber: number,
  today: FastDate = todayFastDate()
): TaskSubmission | undefined {
  const key = autoQuizPeriodKey(weekNumber, today);
  const matching = submissions.filter(
    (s) =>
      s.userId === userId &&
      s.periodKey === key &&
      (s.status === 'approved' || s.status === 'pending')
  );
  return matching.find((s) => s.status === 'approved') ?? matching[0];
}

export function parseQuizAttemptsFromNote(note?: string): { attemptsUsed: number; scores: number[] } {
  if (!note) return { attemptsUsed: 0, scores: [] };
  let attemptsUsed = 0;
  const scores: number[] = [];

  const attemptMatch = note.match(/المحاولة\s*(\d+)\s*\/\s*\d+/);
  if (attemptMatch) {
    attemptsUsed = Math.min(MAX_ADMIN_GRANTED_ATTEMPTS, Math.max(0, Number(attemptMatch[1]) || 0));
  }

  const scoresMatch = note.match(/المحاولات\s*:\s*\[([^\]]+)\]/);
  if (scoresMatch) {
    const parts = scoresMatch[1]
      .split(/[،,]/)
      .map((s) => Number(s.trim()))
      .filter((n) => Number.isFinite(n) && n >= 0);
    scores.push(...parts);
  }

  return {
    attemptsUsed: Math.max(attemptsUsed, scores.length),
    scores,
  };
}

function attemptsStorageKey(userId: string, weekNumber: number, today: FastDate = todayFastDate()): string {
  return `tariq_auto_quiz_attempts_v2_${userId}_${autoQuizPeriodKey(weekNumber, today)}`;
}

export function loadAutoQuizAttempts(
  userId: string,
  weekNumber: number,
  today: FastDate = todayFastDate()
): AutoQuizAttemptRecord {
  try {
    const raw = localStorage.getItem(attemptsStorageKey(userId, weekNumber, today));
    if (!raw) return { attemptsUsed: 0, scores: [], bestPoints: 0 };
    const parsed = JSON.parse(raw) as Partial<AutoQuizAttemptRecord>;
    const scores = Array.isArray(parsed.scores)
      ? parsed.scores.filter((n): n is number => typeof n === 'number' && Number.isFinite(n))
      : [];
    const attemptsUsed = Math.min(
      MAX_ADMIN_GRANTED_ATTEMPTS,
      Math.max(typeof parsed.attemptsUsed === 'number' ? parsed.attemptsUsed : 0, scores.length)
    );
    const bestPoints =
      typeof parsed.bestPoints === 'number' && Number.isFinite(parsed.bestPoints)
        ? parsed.bestPoints
        : scores.length > 0
          ? Math.max(...scores)
          : 0;
    return {
      attemptsUsed,
      scores,
      bestPoints,
      lastSubmittedAt: parsed.lastSubmittedAt,
    };
  } catch {
    return { attemptsUsed: 0, scores: [], bestPoints: 0 };
  }
}

function saveAutoQuizAttempts(
  userId: string,
  weekNumber: number,
  record: AutoQuizAttemptRecord,
  today: FastDate = todayFastDate()
): void {
  try {
    localStorage.setItem(attemptsStorageKey(userId, weekNumber, today), JSON.stringify(record));
  } catch {
    // ignore storage quota errors
  }
}

/**
 * Increments attemptsUsed immediately when the participant starts an attempt,
 * ensuring refreshes or early exits still count against the attempt cap.
 */
export function recordAutoQuizAttemptStart(
  userId: string,
  weekNumber: number,
  today: FastDate = todayFastDate(),
  effectiveMaxAttempts?: number
): AutoQuizAttemptRecord {
  const maxAttempts = Math.min(
    MAX_ADMIN_GRANTED_ATTEMPTS,
    Math.max(getMaxQuizAttempts(weekNumber), effectiveMaxAttempts ?? 0)
  );
  const current = loadAutoQuizAttempts(userId, weekNumber, today);
  const next: AutoQuizAttemptRecord = {
    ...current,
    attemptsUsed: Math.min(maxAttempts, current.attemptsUsed + 1),
  };
  saveAutoQuizAttempts(userId, weekNumber, next, today);
  return next;
}

export function recordAutoQuizAttemptScore(
  userId: string,
  weekNumber: number,
  earnedPoints: number,
  attemptNumber?: number,
  today: FastDate = todayFastDate(),
  effectiveMaxAttempts?: number
): AutoQuizAttemptRecord {
  const maxAttempts = Math.min(
    MAX_ADMIN_GRANTED_ATTEMPTS,
    Math.max(getMaxQuizAttempts(weekNumber), effectiveMaxAttempts ?? 0, attemptNumber ?? 0)
  );
  const current = loadAutoQuizAttempts(userId, weekNumber, today);
  const nextScores = [...current.scores, earnedPoints].slice(-maxAttempts);
  const nextAttemptsUsed = Math.min(
    maxAttempts,
    Math.max(current.attemptsUsed, attemptNumber ?? 0, nextScores.length)
  );
  const nextBest = Math.max(current.bestPoints, earnedPoints, ...(nextScores.length ? nextScores : [0]));
  const next: AutoQuizAttemptRecord = {
    attemptsUsed: nextAttemptsUsed,
    scores: nextScores,
    bestPoints: nextBest,
    lastSubmittedAt: Date.now(),
  };
  saveAutoQuizAttempts(userId, weekNumber, next, today);
  return next;
}

export function getUserAutoQuizState(
  submissions: TaskSubmission[],
  userId: string,
  weekNumber: number,
  today: FastDate = todayFastDate()
): UserAutoQuizState {
  const baseMaxAttempts = getMaxQuizAttempts(weekNumber);
  const needsAdminGate = requiresAdminRetryApproval(weekNumber);
  const submission = findUserAutoQuizSubmission(submissions, userId, weekNumber, today);
  const local = loadAutoQuizAttempts(userId, weekNumber, today);
  const noteParsed = parseQuizAttemptsFromNote(submission?.note);

  const retryRequestReason = parseQuizRetryRequestFromNote(submission?.note);
  const retryRequested = Boolean(retryRequestReason);
  const retryApproval = parseQuizRetryApprovalFromAdminNote(submission?.adminNote);

  const isApproved = submission?.status === 'approved';
  const isPending = submission?.status === 'pending';

  const subAttempts = submission ? Math.max(1, noteParsed.attemptsUsed) : 0;
  const approvedMaxTarget =
    !isApproved && retryApproval.approved
      ? Math.max(retryApproval.grantedAttempt ?? 2, subAttempts + 1)
      : 0;

  const maxAttempts = Math.min(
    MAX_ADMIN_GRANTED_ATTEMPTS,
    Math.max(baseMaxAttempts, subAttempts, local.attemptsUsed, approvedMaxTarget)
  );

  let attemptsUsed = Math.min(maxAttempts, Math.max(local.attemptsUsed, subAttempts));
  // If admin explicitly granted an attempt higher than submitted attempts, ensure stale local count doesn't lock them out
  if (approvedMaxTarget > 0 && subAttempts < approvedMaxTarget && attemptsUsed >= approvedMaxTarget) {
    attemptsUsed = subAttempts;
  }

  const mergedScores =
    noteParsed.scores.length >= local.scores.length ? noteParsed.scores : local.scores;

  const remainingAttempts = isApproved ? 0 : Math.max(0, maxAttempts - attemptsUsed);

  const retryApprovedByAdmin =
    !isApproved && retryApproval.approved && remainingAttempts > 0;
  const needsAdminApprovalForRetry =
    needsAdminGate && !isApproved && attemptsUsed >= 1 && remainingAttempts > 0 && !retryApprovedByAdmin;

  const bestPoints = submission
    ? Math.max(submission.points, local.bestPoints)
    : local.scores.length > 0
      ? local.bestPoints
      : null;

  const canAttempt = !isApproved && remainingAttempts > 0 && !needsAdminApprovalForRetry;
  const reviewAllowedByAdmin = isQuizReviewAllowedFromAdminNote(submission?.adminNote);
  const canReviewAnswers = isApproved && reviewAllowedByAdmin;

  return {
    submission,
    maxAttempts,
    requiresAdminRetryApproval: needsAdminGate,
    attemptsUsed,
    remainingAttempts,
    bestPoints,
    scores: mergedScores,
    isApproved,
    isPending,
    retryRequested,
    retryRequestReason,
    retryApprovedByAdmin,
    retryApprovalReason: retryApproval.reason,
    needsAdminApprovalForRetry,
    canAttempt,
    reviewAllowedByAdmin,
    canReviewAnswers,
  };
}

export function formatQuizCountdown(totalSeconds: number): string {
  const clamped = Math.max(0, Math.floor(totalSeconds));
  const mins = Math.floor(clamped / 60);
  const secs = clamped % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}

export function gradeAutoQuiz(quiz: AutoWeeklyQuiz, draft: AutoQuizDraft): AutoQuizGradeResult {
  let mcqCorrect = 0;
  let answeredCount = 0;
  for (const item of quiz.mcq) {
    const picked = draft.mcqAnswers[item.id];
    if (typeof picked === 'number') {
      answeredCount++;
      if (picked === item.a) mcqCorrect++;
    }
  }

  let tfCorrect = 0;
  for (const item of quiz.tf) {
    const picked = draft.tfAnswers[item.id];
    if (typeof picked === 'boolean') {
      answeredCount++;
      if (picked === item.a) tfCorrect++;
    }
  }

  const totalItems = quiz.mcq.length + quiz.tf.length;
  const correctCount = mcqCorrect + tfCorrect;
  const earnedPoints = correctCount * quiz.pointsPerItem;
  const maxPoints = totalItems * quiz.pointsPerItem;
  const percent = totalItems > 0 ? Math.round((correctCount / totalItems) * 100) : 0;

  return {
    mcqCorrect,
    mcqTotal: quiz.mcq.length,
    tfCorrect,
    tfTotal: quiz.tf.length,
    matchCorrect: 0,
    matchTotal: 0,
    correctCount,
    totalItems,
    answeredCount,
    earnedPoints,
    maxPoints,
    percent,
  };
}

export function emptyAutoQuizDraft(): AutoQuizDraft {
  return {
    mcqAnswers: {},
    tfAnswers: {},
    matchAnswers: {},
    updatedAt: Date.now(),
  };
}

function draftStorageKey(userId: string, weekNumber: number): string {
  return `tariq_auto_quiz_draft_v2_${userId}_w${weekNumber}`;
}

export function loadAutoQuizDraft(userId: string, weekNumber: number): AutoQuizDraft {
  try {
    const raw = localStorage.getItem(draftStorageKey(userId, weekNumber));
    if (!raw) return emptyAutoQuizDraft();
    const parsed = JSON.parse(raw) as Partial<AutoQuizDraft>;
    return {
      mcqAnswers: parsed.mcqAnswers && typeof parsed.mcqAnswers === 'object' ? parsed.mcqAnswers : {},
      tfAnswers: parsed.tfAnswers && typeof parsed.tfAnswers === 'object' ? parsed.tfAnswers : {},
      matchAnswers: {},
      updatedAt: typeof parsed.updatedAt === 'number' ? parsed.updatedAt : Date.now(),
    };
  } catch {
    return emptyAutoQuizDraft();
  }
}

export function saveAutoQuizDraft(userId: string, weekNumber: number, draft: AutoQuizDraft): void {
  try {
    localStorage.setItem(
      draftStorageKey(userId, weekNumber),
      JSON.stringify({ ...draft, updatedAt: Date.now() })
    );
  } catch {
    // ignore storage quota errors
  }
}

export function clearAutoQuizDraft(userId: string, weekNumber: number): void {
  try {
    localStorage.removeItem(draftStorageKey(userId, weekNumber));
  } catch {
    // ignore
  }
}
