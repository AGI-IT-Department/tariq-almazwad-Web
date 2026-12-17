import type { FastDate, TaskSubmission, YouthUser } from '../types';
import { FastCalendar, todayFastDate, toIsoString } from './fastCalendar';

export const REFERRAL_BONUS_POINTS = 150;
export const REFERRAL_REQUIRED_ACTIVE_DAYS = 7;
export const REFERRAL_LINK_PERIOD_KEY = 'REF_LINK';
export const REFERRAL_BONUS_PERIOD_PREFIX = 'REF_BONUS_';
export const REFERRAL_ANCHOR_TASK_ID = 'task_weekly_exam_incarnation';

export interface ParsedReferralLink {
  submissionId: string;
  inviteeId: string;
  inviteeName: string;
  referrerId: string;
  referrerCode: string;
  joinDateIso: string; // yyyy-MM-dd
  linkedAt: number;
}

export interface InvitedFriendProgress {
  link: ParsedReferralLink;
  invitee: YouthUser | null;
  inviteeName: string;
  joinDateIso: string;
  activeDaysCount: number;
  requiredDays: number;
  isEligible: boolean;
  bonusAwarded: boolean;
  bonusRejectedByAdmin: boolean;
  bonusSubmissionId: string | null;
}

export interface UserReferralSummary {
  myCode: string;
  referredBy: {
    link: ParsedReferralLink;
    referrerName: string;
    referrerCode: string;
    joinDateIso: string;
    myActiveDaysCount: number;
    bonusAwardedToReferrer: boolean;
  } | null;
  invitedFriends: InvitedFriendProgress[];
  totalInvitedCount: number;
  completedInvitesCount: number;
  totalEarnedReferralBonus: number;
}

export function normalizeReferralDigits(raw: string): string {
  return (raw || '')
    .trim()
    .replace(/[٠-٩]/g, (d) => String(d.charCodeAt(0) - 0x0660))
    .replace(/[۰-۹]/g, (d) => String(d.charCodeAt(0) - 0x06f0))
    .replace(/\D/g, '')
    .slice(0, 6);
}

/**
 * Deterministic 32-bit FNV-1a hash (matches Kotlin UInt implementation identically).
 */
function fnv1a32(input: string): number {
  let h = 2166136261 >>> 0;
  for (let i = 0; i < input.length; i += 1) {
    h = Math.imul(h ^ input.charCodeAt(i), 16777619) >>> 0;
  }
  return h >>> 0;
}

export function baseReferralCodeForUserId(userId: string): string {
  const slot = fnv1a32(userId) % 90000;
  return String(10000 + slot);
}

/**
 * Builds a deterministic, collision-free 1-to-1 map between userId <-> 5-digit referral code.
 * Sorted stably by (createdAt, id ASCII) so Web and Android always assign identical codes.
 */
export function buildReferralCodeMaps(users: YouthUser[]): {
  codeByUserId: Map<string, string>;
  userByCode: Map<string, YouthUser>;
} {
  const sorted = [...users].sort((a, b) => {
    if (a.createdAt !== b.createdAt) return a.createdAt - b.createdAt;
    return a.id < b.id ? -1 : a.id > b.id ? 1 : 0;
  });
  const codeByUserId = new Map<string, string>();
  const userByCode = new Map<string, YouthUser>();

  for (const user of sorted) {
    const baseSlot = fnv1a32(user.id) % 90000;
    let assigned = String(10000 + baseSlot);
    for (let probe = 0; probe < 90000; probe += 1) {
      const candidate = String(10000 + ((baseSlot + probe) % 90000));
      if (!userByCode.has(candidate)) {
        assigned = candidate;
        break;
      }
    }
    codeByUserId.set(user.id, assigned);
    userByCode.set(assigned, user);
  }

  return { codeByUserId, userByCode };
}

export function getReferralCodeForUser(userId: string, users: YouthUser[]): string {
  const { codeByUserId } = buildReferralCodeMaps(users);
  return codeByUserId.get(userId) ?? baseReferralCodeForUserId(userId);
}

export function findUserByReferralCode(rawCode: string, users: YouthUser[]): YouthUser | null {
  const clean = normalizeReferralDigits(rawCode);
  if (clean.length !== 5) return null;
  const { userByCode } = buildReferralCodeMaps(users);
  return userByCode.get(clean) ?? null;
}

export function isReferralLinkSubmission(sub: TaskSubmission): boolean {
  return (sub.periodKey || '') === REFERRAL_LINK_PERIOD_KEY;
}

export function isReferralBonusSubmission(sub: TaskSubmission): boolean {
  return (sub.periodKey || '').startsWith(REFERRAL_BONUS_PERIOD_PREFIX);
}

export function isManualBonusSubmission(sub: TaskSubmission): boolean {
  return (sub.periodKey || '').startsWith('BONUS_');
}

export function isSystemOrBonusSubmission(sub: TaskSubmission): boolean {
  return (
    isManualBonusSubmission(sub) ||
    isReferralLinkSubmission(sub) ||
    isReferralBonusSubmission(sub)
  );
}

const REF_TAG_REGEX =
  /\[REF:referrerId=([^|\]]+)\|code=([^|\]]+)\|join=([0-9]{4}-[0-9]{2}-[0-9]{2})\]/;

export function parseReferralLink(sub: TaskSubmission): ParsedReferralLink | null {
  if (!isReferralLinkSubmission(sub) || sub.status === 'rejected') return null;
  const match = (sub.note || '').match(REF_TAG_REGEX);
  if (!match) return null;
  return {
    submissionId: sub.id,
    inviteeId: sub.userId,
    inviteeName: sub.userName,
    referrerId: match[1].trim(),
    referrerCode: match[2].trim(),
    joinDateIso: match[3].trim() || sub.submissionDate,
    linkedAt: sub.submittedAt,
  };
}

export function formatIsoDateFromMillis(millis: number): string {
  const d = new Date(millis);
  if (Number.isNaN(d.getTime())) return toIsoString(todayFastDate());
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function defaultJoinDateForUser(
  user: YouthUser,
  submissions: TaskSubmission[]
): string {
  const createdIso = formatIsoDateFromMillis(user.createdAt);
  let earliest = createdIso;
  for (const sub of submissions) {
    if (sub.userId !== user.id) continue;
    if (sub.status === 'rejected' || isSystemOrBonusSubmission(sub)) continue;
    const iso = (sub.submissionDate || '').trim();
    if (/^\d{4}-\d{2}-\d{2}$/.test(iso) && iso < earliest) {
      earliest = iso;
    }
  }
  return earliest;
}

export function buildReferralLinkSubmission(params: {
  invitee: YouthUser;
  referrer: YouthUser;
  referrerCode: string;
  joinDateIso: string;
  now?: number;
}): TaskSubmission {
  const now = params.now ?? Date.now();
  const safeJoinDate = /^\d{4}-\d{2}-\d{2}$/.test(params.joinDateIso.trim())
    ? params.joinDateIso.trim()
    : formatIsoDateFromMillis(params.invitee.createdAt);

  return {
    id: `ref-link-${params.invitee.id}`,
    userId: params.invitee.id,
    userName: params.invitee.fullName,
    taskId: REFERRAL_ANCHOR_TASK_ID,
    taskTitle: `دعوة مشترك — كود #${params.referrerCode}`,
    points: 0,
    periodKey: REFERRAL_LINK_PERIOD_KEY,
    submissionDate: safeJoinDate,
    note: `بدعوة من: ${params.referrer.fullName} (كود #${params.referrerCode}) • تاريخ الدخول: ${safeJoinDate} [REF:referrerId=${params.referrer.id}|code=${params.referrerCode}|join=${safeJoinDate}]`,
    status: 'approved',
    adminNote: 'ربط كود دعوة مشترك',
    submittedAt: now,
    reviewedAt: now,
  };
}

/**
 * Counts distinct calendar days (non-consecutive allowed) where the invitee
 * logged at least one non-rejected real task on or after joinDateIso.
 */
export function countActiveDaysForInvitee(
  inviteeId: string,
  joinDateIso: string,
  allSubmissions: TaskSubmission[],
  today: FastDate = todayFastDate()
): number {
  const isTrialNow = FastCalendar.isTrialMode(today);
  const cleanJoin = /^\d{4}-\d{2}-\d{2}$/.test((joinDateIso || '').trim())
    ? joinDateIso.trim()
    : '';
  const uniqueDates = new Set<string>();

  for (const sub of allSubmissions) {
    if (sub.userId !== inviteeId) continue;
    if (sub.status === 'rejected') continue;
    if (isSystemOrBonusSubmission(sub)) continue;
    if (!isTrialNow && FastCalendar.isTrialSubmission(sub)) continue;

    const iso = (sub.submissionDate || '').trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(iso)) continue;
    if (cleanJoin && iso < cleanJoin) continue;
    uniqueDates.add(iso);
  }

  return uniqueDates.size;
}

function clampOfficialBonusDate(today: FastDate): string {
  const iso = toIsoString(today);
  if (FastCalendar.isTrialMode(today)) return iso;
  const startIso = toIsoString(FastCalendar.START_DATE);
  const endIso = toIsoString(FastCalendar.END_DATE);
  if (iso < startIso) return startIso;
  if (iso > endIso) return endIso;
  return iso;
}

export function buildReferralBonusSubmission(params: {
  referrer: YouthUser;
  inviteeName: string;
  inviteeId: string;
  activeDaysCount: number;
  joinDateIso: string;
  today?: FastDate;
  now?: number;
}): TaskSubmission {
  const now = params.now ?? Date.now();
  const today = params.today ?? todayFastDate();
  return {
    id: `ref-bonus-${params.referrer.id}-${params.inviteeId}`,
    userId: params.referrer.id,
    userName: params.referrer.fullName,
    taskId: REFERRAL_ANCHOR_TASK_ID,
    taskTitle: `🎁 بونص دعوة مشترك: ${params.inviteeName}`,
    points: REFERRAL_BONUS_POINTS,
    periodKey: `${REFERRAL_BONUS_PERIOD_PREFIX}${params.inviteeId}`,
    submissionDate: clampOfficialBonusDate(today),
    note: `تفاعل ${params.inviteeName} لمدة ${params.activeDaysCount} أيام في التحدي (تاريخ الدخول: ${params.joinDateIso}) — إضافة +${REFERRAL_BONUS_POINTS} نقطة تلقائياً 🎉`,
    status: 'approved',
    adminNote: `بونص دعوة تلقائي (+${REFERRAL_BONUS_POINTS} نقطة) بعد إكمال ${REFERRAL_REQUIRED_ACTIVE_DAYS} أيام نشاط ✅`,
    submittedAt: now,
    reviewedAt: now,
  };
}

/**
 * Finds all eligible referral bonuses (>= 7 active days) that have NOT been
 * created yet (and have not been explicitly rejected by the admin).
 */
export function findPendingAutoReferralBonuses(
  users: YouthUser[],
  submissions: TaskSubmission[],
  today: FastDate = todayFastDate()
): TaskSubmission[] {
  const userById = new Map<string, YouthUser>();
  users.forEach((u) => userById.set(u.id, u));

  const existingBonusKeys = new Set<string>();
  const links: ParsedReferralLink[] = [];

  for (const sub of submissions) {
    if (isReferralBonusSubmission(sub)) {
      // Remember both approved/pending AND rejected so admin-revoked bonuses aren't re-awarded
      existingBonusKeys.add(`${sub.userId}::${sub.periodKey}`);
    } else if (isReferralLinkSubmission(sub)) {
      const parsed = parseReferralLink(sub);
      if (parsed) links.push(parsed);
    }
  }

  const toAward: TaskSubmission[] = [];
  const seenKeys = new Set<string>();

  for (const link of links) {
    if (link.referrerId === link.inviteeId) continue;
    const referrer = userById.get(link.referrerId);
    const invitee = userById.get(link.inviteeId);
    if (!referrer || !invitee) continue;

    const bonusPeriodKey = `${REFERRAL_BONUS_PERIOD_PREFIX}${invitee.id}`;
    const compositeKey = `${referrer.id}::${bonusPeriodKey}`;
    if (existingBonusKeys.has(compositeKey) || seenKeys.has(compositeKey)) continue;

    const activeDays = countActiveDaysForInvitee(
      invitee.id,
      link.joinDateIso,
      submissions,
      today
    );
    if (activeDays >= REFERRAL_REQUIRED_ACTIVE_DAYS) {
      seenKeys.add(compositeKey);
      toAward.push(
        buildReferralBonusSubmission({
          referrer,
          inviteeId: invitee.id,
          inviteeName: invitee.fullName,
          activeDaysCount: activeDays,
          joinDateIso: link.joinDateIso,
          today,
        })
      );
    }
  }

  return toAward;
}

export function getUserReferralSummary(
  userId: string,
  users: YouthUser[],
  submissions: TaskSubmission[],
  today: FastDate = todayFastDate()
): UserReferralSummary {
  const { codeByUserId } = buildReferralCodeMaps(users);
  const userById = new Map<string, YouthUser>();
  users.forEach((u) => userById.set(u.id, u));

  const myCode = codeByUserId.get(userId) ?? baseReferralCodeForUserId(userId);

  const bonusByComposite = new Map<string, TaskSubmission>();
  const allLinks: ParsedReferralLink[] = [];

  for (const sub of submissions) {
    if (isReferralBonusSubmission(sub)) {
      bonusByComposite.set(`${sub.userId}::${sub.periodKey}`, sub);
    } else if (isReferralLinkSubmission(sub)) {
      const parsed = parseReferralLink(sub);
      if (parsed) allLinks.push(parsed);
    }
  }

  // Who invited me?
  const myLink = allLinks.find((l) => l.inviteeId === userId) ?? null;
  let referredBy: UserReferralSummary['referredBy'] = null;
  if (myLink) {
    const referrer = userById.get(myLink.referrerId);
    const myActiveDaysCount = countActiveDaysForInvitee(
      userId,
      myLink.joinDateIso,
      submissions,
      today
    );
    const bonusSub = bonusByComposite.get(
      `${myLink.referrerId}::${REFERRAL_BONUS_PERIOD_PREFIX}${userId}`
    );
    referredBy = {
      link: myLink,
      referrerName: referrer?.fullName ?? `كود #${myLink.referrerCode}`,
      referrerCode:
        (referrer ? codeByUserId.get(referrer.id) : null) ?? myLink.referrerCode,
      joinDateIso: myLink.joinDateIso,
      myActiveDaysCount,
      bonusAwardedToReferrer: bonusSub?.status === 'approved',
    };
  }

  // Who did I invite?
  const invitedFriends: InvitedFriendProgress[] = allLinks
    .filter((l) => l.referrerId === userId && l.inviteeId !== userId)
    .map((link) => {
      const invitee = userById.get(link.inviteeId) ?? null;
      const inviteeName = invitee?.fullName ?? link.inviteeName;
      const activeDaysCount = countActiveDaysForInvitee(
        link.inviteeId,
        link.joinDateIso,
        submissions,
        today
      );
      const bonusSub = bonusByComposite.get(
        `${userId}::${REFERRAL_BONUS_PERIOD_PREFIX}${link.inviteeId}`
      );
      const bonusAwarded = bonusSub?.status === 'approved';
      const bonusRejectedByAdmin = bonusSub?.status === 'rejected';
      return {
        link,
        invitee,
        inviteeName,
        joinDateIso: link.joinDateIso,
        activeDaysCount,
        requiredDays: REFERRAL_REQUIRED_ACTIVE_DAYS,
        isEligible: activeDaysCount >= REFERRAL_REQUIRED_ACTIVE_DAYS,
        bonusAwarded,
        bonusRejectedByAdmin,
        bonusSubmissionId: bonusSub?.id ?? null,
      };
    })
    .sort((a, b) => b.activeDaysCount - a.activeDaysCount || b.link.linkedAt - a.link.linkedAt);

  const completedInvitesCount = invitedFriends.filter((f) => f.bonusAwarded).length;
  const totalEarnedReferralBonus = completedInvitesCount * REFERRAL_BONUS_POINTS;

  return {
    myCode,
    referredBy,
    invitedFriends,
    totalInvitedCount: invitedFriends.length,
    completedInvitesCount,
    totalEarnedReferralBonus,
  };
}

export function buildReferralWhatsAppMessage(
  referrerName: string,
  code: string,
  publicBaseUrl: string
): string {
  const cleanUrl = publicBaseUrl.replace(/\/+$/, '');
  return [
    'سلام ونعمة يا أبطال *تحدي طريق المزود* ⛪✨',
    '',
    'شارك معايا في التحدي الروحي لصوم الميلاد المجيد (حتى لو من مصر) 🙌🏻🔥',
    `عند التسجيل — أو من صفحة «مركزي وبياناتي» لو مسجل بالفعل — أدخل رقم الدعوة الخاص بي:`,
    `🎟️ *كود الدعوة:* ${code}`,
    '',
    `🔗 رابط التحدي المباشر:`,
    `${cleanUrl}/?ref=${code}`,
    '',
    `دعوة من: *${referrerName}* ✝️`,
  ].join('\n');
}
