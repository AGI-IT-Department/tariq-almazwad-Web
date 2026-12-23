import type { FastDate, TaskSubmission, YouthUser } from '../types';
import { compareFastDate, daysBetween, FastCalendar, todayFastDate, toIsoString } from './fastCalendar';
import { isSystemOrBonusSubmission } from './referral';

export const INACTIVITY_WARNING_DAY_1 = 4;
export const INACTIVITY_WARNING_DAY_2 = 5;
export const INACTIVITY_DELETE_AFTER_DAYS = 5;

export type InactivityStage =
  | 'active'
  | 'warning_day_4'
  | 'warning_day_5'
  | 'expired_remove';

export interface UserInactivityStatus {
  user: YouthUser;
  lastActivityDate: FastDate;
  lastActivityIso: string;
  hasAnyRealTask: boolean;
  inactiveDays: number;
  stage: InactivityStage;
  daysRemainingBeforeRemoval: number;
}

const ISO_DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

export function parseIsoFastDate(iso: string | null | undefined): FastDate | null {
  const clean = (iso || '').trim();
  if (!ISO_DATE_REGEX.test(clean)) return null;
  const [y, m, d] = clean.split('-').map(Number);
  if (!Number.isFinite(y) || !Number.isFinite(m) || !Number.isFinite(d)) return null;
  if (m < 1 || m > 12 || d < 1 || d > 31) return null;
  return { year: y, month: m, day: d };
}

export function fastDateFromMillis(ms: number): FastDate {
  const dt = new Date(ms);
  return {
    year: dt.getFullYear(),
    month: dt.getMonth() + 1,
    day: dt.getDate(),
  };
}

export function addDaysToFastDate(base: FastDate, days: number): FastDate {
  const dt = new Date(base.year, base.month - 1, base.day, 12, 0, 0, 0);
  dt.setDate(dt.getDate() + days);
  return {
    year: dt.getFullYear(),
    month: dt.getMonth() + 1,
    day: dt.getDate(),
  };
}

export function isInactivityPolicyActive(today: FastDate = todayFastDate()): boolean {
  return FastCalendar.isWithinChallengeWindow(today);
}

/**
 * Evaluates a participant's consecutive inactive days since their latest real
 * (non-rejected, non-system) task or registration date (clamped to challenge start).
 */
export function evaluateUserInactivity(
  user: YouthUser,
  allSubmissions: TaskSubmission[],
  today: FastDate = todayFastDate()
): UserInactivityStatus {
  const createdDate = fastDateFromMillis(user.createdAt);
  let anchor: FastDate =
    compareFastDate(createdDate, FastCalendar.START_DATE) < 0
      ? FastCalendar.START_DATE
      : createdDate;

  const isTrialNow = FastCalendar.isTrialMode(today);
  let hasAnyRealTask = false;

  for (const sub of allSubmissions) {
    if (sub.userId !== user.id) continue;
    if (sub.status === 'rejected') continue;
    if (sub.periodKey.startsWith('BONUS_RESTORE_')) {
      const fromIso = parseIsoFastDate(sub.submissionDate);
      if (fromIso && compareFastDate(fromIso, anchor) > 0) {
        anchor = fromIso;
      }
      if (sub.submittedAt > 0) {
        const fromTs = fastDateFromMillis(sub.submittedAt);
        if (compareFastDate(fromTs, today) <= 0 && compareFastDate(fromTs, anchor) > 0) {
          anchor = fromTs;
        }
      }
      continue;
    }
    if (isSystemOrBonusSubmission(sub)) continue;
    if (!isTrialNow && FastCalendar.isTrialSubmission(sub)) continue;

    hasAnyRealTask = true;
    const fromIso = parseIsoFastDate(sub.submissionDate);
    if (fromIso && compareFastDate(fromIso, anchor) > 0) {
      anchor = fromIso;
    }
    if (sub.submittedAt > 0) {
      const fromTs = fastDateFromMillis(sub.submittedAt);
      if (compareFastDate(fromTs, today) <= 0 && compareFastDate(fromTs, anchor) > 0) {
        anchor = fromTs;
      }
    }
  }

  const inactiveDays = Math.max(0, daysBetween(anchor, today));
  const policyActive = isInactivityPolicyActive(today);

  let stage: InactivityStage = 'active';
  if (policyActive) {
    if (inactiveDays > INACTIVITY_DELETE_AFTER_DAYS) {
      stage = 'expired_remove';
    } else if (inactiveDays === INACTIVITY_WARNING_DAY_2) {
      stage = 'warning_day_5';
    } else if (inactiveDays === INACTIVITY_WARNING_DAY_1) {
      stage = 'warning_day_4';
    }
  }

  return {
    user,
    lastActivityDate: anchor,
    lastActivityIso: toIsoString(anchor),
    hasAnyRealTask,
    inactiveDays,
    stage,
    daysRemainingBeforeRemoval: Math.max(0, INACTIVITY_DELETE_AFTER_DAYS - inactiveDays),
  };
}

/**
 * Guardrail before automatic database removal: only run when inside the official
 * challenge window and when both users and submissions datasets are non-empty.
 */
export function canRunAutomaticInactivityCleanup(
  users: YouthUser[],
  submissions: TaskSubmission[],
  today: FastDate = todayFastDate()
): boolean {
  return isInactivityPolicyActive(today) && users.length > 0 && submissions.length > 0;
}

export function findExpiredInactiveUsers(
  users: YouthUser[],
  submissions: TaskSubmission[],
  today: FastDate = todayFastDate()
): UserInactivityStatus[] {
  if (!canRunAutomaticInactivityCleanup(users, submissions, today)) return [];
  return users
    .map((u) => evaluateUserInactivity(u, submissions, today))
    .filter((s) => s.stage === 'expired_remove');
}

export function findAtRiskInactiveUsers(
  users: YouthUser[],
  submissions: TaskSubmission[],
  today: FastDate = todayFastDate()
): UserInactivityStatus[] {
  if (!isInactivityPolicyActive(today)) return [];
  return users
    .map((u) => evaluateUserInactivity(u, submissions, today))
    .filter((s) => s.stage === 'warning_day_4' || s.stage === 'warning_day_5')
    .sort((a, b) => b.inactiveDays - a.inactiveDays);
}

export function buildInactivityWarningContent(
  stage: 'warning_day_4' | 'warning_day_5',
  userFullName: string
): { title: string; body: string } {
  const firstName = userFullName.trim().split(/\s+/)[0] || 'بطل';
  if (stage === 'warning_day_5') {
    return {
      title: '🚨 إنذار أخير — اليوم الـ 5 بدون تفاعل!',
      body: `يا ${firstName}، اليوم هو اليوم الـ 5 والأخير بدون إكمال أي مهمة في تحدي طريق المزود! لازم تبدأ وتسجّل أي مهمة قبل نهاية اليوم، وإلا هيتم حذف حسابك تلقائياً من قاعدة بيانات البرنامج آخر اليوم وهتحتاج تسجّل من جديد.`,
    };
  }
  return {
    title: '⏰ تنبيه هام — مرّ 4 أيام بدون تفاعل!',
    body: `يا ${firstName}، مرّ 4 أيام متواصلة بدون تفاعل أو إكمال أي مهمة في تحدي طريق المزود. لازم تبدأ وتسجّل مهمة النهاردة أو بكرة، وإلا هيتم حذف حسابك تلقائياً من قاعدة بيانات البرنامج بنهاية اليوم الـ 5 وهتحتاج تسجّل من جديد.`,
  };
}

export function buildInactivityWhatsAppMessage(status: UserInactivityStatus): string {
  const name = status.user.fullName.trim();
  if (status.stage === 'warning_day_5') {
    return (
      `سلام ونعمة يا ${name} ⛪✨\n\n` +
      `🚨 *إنذار أخير (اليوم الـ 5 بدون تفاعل)* في *تحدي طريق المزود*:\n` +
      `مرّ 5 أيام متواصلة بدون إكمال أي مهمة على التطبيق. لازم تبدأ وتسجّل أي مهمة النهاردة قبل نهاية اليوم، وإلا هيتم حذف حسابك تلقائياً من قاعدة بيانات البرنامج آخر اليوم وهتحتاج تسجّل من جديد.\n\n` +
      `مستنيينك تبدأ معانا النهاردة 🙌🏻🔥\n` +
      `https://tariq-almazwad-web.vercel.app`
    );
  }
  return (
    `سلام ونعمة يا ${name} ⛪✨\n\n` +
    `⏰ *تنبيه هام (اليوم الـ 4 بدون تفاعل)* في *تحدي طريق المزود*:\n` +
    `مرّ 4 أيام متواصلة بدون إكمال أي مهمة على التطبيق. لازم تبدأ وتسجّل أول مهمة النهاردة أو بكرة، وإلا هيتم حذف حسابك تلقائياً من قاعدة بيانات البرنامج بنهاية اليوم الـ 5 وهتحتاج تسجّل من جديد.\n\n` +
    `يلا ابدأ معانا النهاردة وربنا يبارك جهادك 🙌🏻✨\n` +
    `https://tariq-almazwad-web.vercel.app`
  );
}
