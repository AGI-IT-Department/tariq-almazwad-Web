import { FastCalendar, todayFastDate } from './fastCalendar';
import type { FastDate } from '../types';

export type JesusPrayerIconKey =
  | 'feather'
  | 'prayer'
  | 'sunrise'
  | 'droplet'
  | 'book'
  | 'sparkles'
  | 'hourglass'
  | 'gift'
  | 'anchor'
  | 'lightbulb'
  | 'humility'
  | 'scale'
  | 'shield'
  | 'heart'
  | 'users'
  | 'smile'
  | 'peace'
  | 'patience'
  | 'kindness'
  | 'sun'
  | 'flame'
  | 'leaf'
  | 'eye'
  | 'crown';

export interface JesusPrayerItem {
  id: number;
  text: string;
  iconKey: JesusPrayerIconKey;
}

export interface WeeklyProgressionTarget {
  weekNumber: number;
  shortLabelAr: string;
  targetCount: number;
}

export interface FastingProgressionTarget {
  weekNumber: number;
  shortLabelAr: string;
  endHour24: number;
  shortTimeAr: string;
  fullTimeAr: string;
}

/**
 * Progressive weekly minimum for Abstinence Fasting (الصوم الانقطاعي):
 * Week 1: 9 AM | Week 2: 10 AM | Week 3: 11 AM | Week 4: 12 PM | Week 5: 1 PM (+1 hour each week).
 */
export const FASTING_WEEKLY_PLAN: FastingProgressionTarget[] = [
  { weekNumber: 1, shortLabelAr: 'أ1', endHour24: 9, shortTimeAr: '9 ص', fullTimeAr: '9 صباحاً' },
  { weekNumber: 2, shortLabelAr: 'أ2', endHour24: 10, shortTimeAr: '10 ص', fullTimeAr: '10 صباحاً' },
  { weekNumber: 3, shortLabelAr: 'أ3', endHour24: 11, shortTimeAr: '11 ص', fullTimeAr: '11 صباحاً' },
  { weekNumber: 4, shortLabelAr: 'أ4', endHour24: 12, shortTimeAr: '12 ظ', fullTimeAr: '12 ظهراً' },
  { weekNumber: 5, shortLabelAr: 'أ5', endHour24: 13, shortTimeAr: '1 ظ', fullTimeAr: '1 ظهراً' },
];

export function getFastingWeeklyTarget(weekNumber: number): FastingProgressionTarget {
  const clamped = Math.min(Math.max(weekNumber, 1), 5);
  return FASTING_WEEKLY_PLAN[clamped - 1];
}

export function formatFastingEndTimeAr(weekNumber: number): string {
  return getFastingWeeklyTarget(weekNumber).fullTimeAr;
}

/**
 * Progressive weekly minimum for Metanias (المطانيات):
 * Week 1: 5 | Week 2: 10 | Week 3: 15 | Week 4: 20 | Week 5: 25 (+5 each week).
 */
export const METANIAS_WEEKLY_PLAN: WeeklyProgressionTarget[] = [
  { weekNumber: 1, shortLabelAr: 'أ1', targetCount: 5 },
  { weekNumber: 2, shortLabelAr: 'أ2', targetCount: 10 },
  { weekNumber: 3, shortLabelAr: 'أ3', targetCount: 15 },
  { weekNumber: 4, shortLabelAr: 'أ4', targetCount: 20 },
  { weekNumber: 5, shortLabelAr: 'أ5', targetCount: 25 },
];

export function getMetaniasWeeklyTarget(weekNumber: number): number {
  const clamped = Math.min(Math.max(weekNumber, 1), 5);
  return clamped * 5;
}

export function formatMetaniasCountAr(count: number): string {
  return count <= 10 ? `${count} مطانيات` : `${count} مطانية`;
}

export function formatFastingAndMetaniasReminderAr(weekNumber: number): string {
  const fastingTime = formatFastingEndTimeAr(weekNumber);
  const metaniasCount = formatMetaniasCountAr(getMetaniasWeeklyTarget(weekNumber));
  return `صوم انقطاعي حتى ${fastingTime} على الأقل + ${metaniasCount} يومياً`;
}

/**
 * Progressive weekly minimum for Jesus Prayer (صلاة يسوع):
 * Week 1: 50 | Week 2: 75 | Week 3: 100 | Week 4: 125 | Week 5: 150 (+25 each week).
 */
export const JESUS_PRAYER_WEEKLY_PLAN: WeeklyProgressionTarget[] = [
  { weekNumber: 1, shortLabelAr: 'أ1', targetCount: 50 },
  { weekNumber: 2, shortLabelAr: 'أ2', targetCount: 75 },
  { weekNumber: 3, shortLabelAr: 'أ3', targetCount: 100 },
  { weekNumber: 4, shortLabelAr: 'أ4', targetCount: 125 },
  { weekNumber: 5, shortLabelAr: 'أ5', targetCount: 150 },
];

export function getJesusPrayerWeeklyTarget(weekNumber: number): number {
  const clamped = Math.min(Math.max(weekNumber, 1), 5);
  return 50 + (clamped - 1) * 25;
}

/**
 * Complete bank of 24 short Jesus Prayer petitions ("يا ربي يسوع المسيح...").
 */
export const ALL_JESUS_PRAYERS: JesusPrayerItem[] = [
  { id: 1, text: 'في يديك أستودع روحي', iconKey: 'feather' },
  { id: 2, text: 'علمني كيف أصلي', iconKey: 'prayer' },
  { id: 3, text: 'ساعدني أبدأ معاك اليوم', iconKey: 'sunrise' },
  { id: 4, text: 'ارحمني أنا الخاطئ وطهرني بدمك', iconKey: 'droplet' },
  { id: 5, text: 'أعني واسندني بوصاياك', iconKey: 'book' },
  { id: 6, text: 'نقِّ قلبي وفكري من كل ما لا يرضيك', iconKey: 'sparkles' },
  { id: 7, text: 'علمني أنتظرك في كل أمور حياتي', iconKey: 'hourglass' },
  { id: 8, text: 'ساعدني أشكرك في كل وقت وعلى كل حال', iconKey: 'gift' },
  { id: 9, text: 'علمني أتكل عليك أنت وحدك', iconKey: 'anchor' },
  { id: 10, text: 'أعطني حكمة في أقوالي وتصرفاتي', iconKey: 'lightbulb' },
  { id: 11, text: 'أعطني قلباً متضعاً منكسراً أمامك', iconKey: 'humility' },
  { id: 12, text: 'ساعدني أكتفي بما عندي', iconKey: 'scale' },
  { id: 13, text: 'احفظني من محبة المال', iconKey: 'shield' },
  { id: 14, text: 'علمني كيف أحبك من كل قلبي ونفسي وفكري وقدرتي', iconKey: 'heart' },
  { id: 15, text: 'علمني أن أحب قريبي كنفسي', iconKey: 'users' },
  { id: 16, text: 'علمني كيف أحيا فرحاً كل حين', iconKey: 'smile' },
  { id: 17, text: 'أعطني سلامك الذي يفوق كل عقل', iconKey: 'peace' },
  { id: 18, text: 'ساعدني لكي أكون طويل الأناة', iconKey: 'patience' },
  { id: 19, text: 'علمني اللطف في معاملتي مع الآخرين', iconKey: 'kindness' },
  { id: 20, text: 'ساعدني أكون إنساناً صالحاً لكل من حولي', iconKey: 'sun' },
  { id: 21, text: 'أعن ضعف إيماني وثبتني فيك إلى النفس الأخير', iconKey: 'flame' },
  { id: 22, text: 'علمني حياة الهدوء والوداعة', iconKey: 'leaf' },
  { id: 23, text: 'أعطني أن أحيا عفيف النظر والسمع والكلام', iconKey: 'eye' },
  { id: 24, text: 'افتح عيني على جمال الحياة الأبدية وساعدني أستعد له', iconKey: 'crown' },
];

function computeDailySeed(today: FastDate): number {
  const startMs = Date.UTC(
    FastCalendar.START_DATE.year,
    FastCalendar.START_DATE.month - 1,
    FastCalendar.START_DATE.day
  );
  const todayMs = Date.UTC(today.year, today.month - 1, today.day);
  const diffDays = Math.floor((todayMs - startMs) / 86_400_000);
  // Ensure positive non-zero deterministic seed for any date before, during, or after the fast
  return Math.abs(diffDays + 1000) + 1;
}

/**
 * Deterministically picks 10 varied Jesus Prayer petitions for a given day
 * (synchronized identically between Web and Android).
 */
export function getDailyJesusPrayers(
  today: FastDate = todayFastDate(),
  count = 10
): JesusPrayerItem[] {
  const items = [...ALL_JESUS_PRAYERS];
  let seed = ((computeDailySeed(today) * 1103515245 + 12345) & 0x7fffffff) || 1;
  const nextRand = () => {
    seed = (seed * 48271) % 2147483647;
    return seed;
  };

  for (let i = items.length - 1; i > 0; i--) {
    const j = nextRand() % (i + 1);
    const tmp = items[i];
    items[i] = items[j];
    items[j] = tmp;
  }

  return items.slice(0, Math.min(count, items.length));
}
