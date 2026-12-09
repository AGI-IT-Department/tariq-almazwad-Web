import type {
  ChallengeTask,
  ReminderSettings,
  TaskSubmission,
  YouthUser,
} from '../types';
import { FastCalendar, todayFastDate, toIsoString } from './fastCalendar';
import {
  formatBibleReminderNotification,
  getTodayBibleReading,
} from './bibleReadingPlan';
import { getTodayAutoDevotion } from './autoContent';
import { getActiveSyllabusWeek } from './weeklySyllabus';
import { formatFastingAndMetaniasReminderAr } from './spiritualGuides';
import { localStore } from './storage';

export interface PointsApprovalNotice {
  title: string;
  body: string;
  toastText: string;
  addedPoints: number;
  tag: string;
}

export function isNotificationSupported(): boolean {
  return typeof window !== 'undefined' && 'Notification' in window;
}

export function getNotificationPermission(): NotificationPermission {
  if (!isNotificationSupported()) return 'denied';
  return Notification.permission;
}

export async function requestBrowserNotificationPermission(): Promise<NotificationPermission> {
  if (!isNotificationSupported()) return 'denied';
  try {
    return await Notification.requestPermission();
  } catch {
    return 'denied';
  }
}

export async function showLocalOrSwNotification(
  title: string,
  body: string,
  tag = 'tariq-almazwad-notif'
): Promise<boolean> {
  if (!isNotificationSupported() || Notification.permission !== 'granted') {
    return false;
  }

  // Prefer ServiceWorkerRegistration.showNotification (required on mobile Chrome & iOS installed PWAs)
  if (typeof navigator !== 'undefined' && 'serviceWorker' in navigator) {
    try {
      const reg = await navigator.serviceWorker.ready;
      if (reg && typeof reg.showNotification === 'function') {
        await reg.showNotification(title, {
          body,
          icon: '/icon-192.png',
          badge: '/icon-192.png',
          dir: 'rtl',
          lang: 'ar',
          tag,
        });
        return true;
      }
    } catch {
      // Fall through to Window Notification constructor
    }
  }

  try {
    new Notification(title, {
      body,
      icon: '/icon-192.png',
      dir: 'rtl',
      lang: 'ar',
      tag,
    });
    return true;
  } catch {
    return false;
  }
}

export function detectNewApprovedPoints(
  activeUserId: string | null,
  users: YouthUser[],
  submissions: TaskSubmission[]
): PointsApprovalNotice | null {
  if (!activeUserId) return null;
  const user = users.find((u) => u.id === activeUserId);
  if (!user) return null;

  const userApproved = submissions.filter(
    (s) => s.userId === activeUserId && s.status === 'approved'
  );
  const currentApprovedIds = userApproved.map((s) => s.id);
  const prev = localStore.getApprovalSnapshot(activeUserId);

  // First time tracking this user on this device: record baseline without firing historical alerts
  if (!prev) {
    localStore.saveApprovalSnapshot(activeUserId, {
      seenApprovedIds: currentApprovedIds,
      lastBonusPoints: user.bonusPoints,
    });
    return null;
  }

  const seenSet = new Set(prev.seenApprovedIds);
  const newlyApprovedTasks = userApproved.filter(
    (s) => !seenSet.has(s.id) && s.points > 0
  );
  const taskPointsAdded = newlyApprovedTasks.reduce((sum, s) => sum + s.points, 0);
  const bonusDelta = Math.max(user.bonusPoints - prev.lastBonusPoints, 0);
  const totalAddedPoints = taskPointsAdded + bonusDelta;

  // Always persist latest snapshot so approvals never notify twice
  localStore.saveApprovalSnapshot(activeUserId, {
    seenApprovedIds: currentApprovedIds,
    lastBonusPoints: user.bonusPoints,
  });

  if (totalAddedPoints <= 0) {
    return null;
  }

  const today = todayFastDate();
  const isTrialNow = FastCalendar.isTrialMode(today);
  const countedApproved = isTrialNow
    ? userApproved
    : userApproved.filter((s) => FastCalendar.isOfficialSubmission(s));
  const approvedTaskPoints = countedApproved.reduce((sum, s) => sum + s.points, 0);
  const totalPointsNow = Math.max(approvedTaskPoints + user.bonusPoints, 0);

  let title: string;
  let body: string;

  if (newlyApprovedTasks.length === 1 && bonusDelta === 0) {
    const task = newlyApprovedTasks[0];
    title = 'مبروك! تم اعتماد نقاطك ✨';
    body = `تم اعتماد «${task.taskTitle}» وإضافة +${task.points} نقطة لرصيدك (الإجمالي: ${totalPointsNow} نقطة)`;
  } else if (newlyApprovedTasks.length > 1 && bonusDelta === 0) {
    title = `مبروك! تم اعتماد ${newlyApprovedTasks.length} مهام جديدة 🎉`;
    body = `تمت إضافة +${taskPointsAdded} نقطة جديدة إلى رصيدك (الإجمالي: ${totalPointsNow} نقطة)`;
  } else if (newlyApprovedTasks.length === 0 && bonusDelta > 0) {
    title = 'مكافأة نقاط جديدة من خدام التحدي 🎁';
    body = `تمت إضافة +${bonusDelta} نقطة بونص إلى رصيدك! (الإجمالي: ${totalPointsNow} نقطة)`;
  } else {
    title = 'مبروك! نقاط جديدة معتمدة 🎉';
    body = `تمت إضافة +${totalAddedPoints} نقطة جديدة إلى رصيدك في تحدي طريق المزود (الإجمالي: ${totalPointsNow} نقطة)`;
  }

  return {
    title,
    body,
    toastText: `🎉 ${body}`,
    addedPoints: totalAddedPoints,
    tag: `points-approved-${Date.now()}`,
  };
}

export interface ScheduledReminderFired {
  title: string;
  body: string;
  tag: string;
}

const REMINDER_CATCHUP_WINDOW_MINUTES = 120;

export interface SwReminderItem {
  key: string;
  title: string;
  body: string;
  hour: number;
  minute: number;
  /** Optional weekday matching Java Calendar.DAY_OF_WEEK (1=Sun .. 7=Sat) */
  dayOfWeek?: number;
}

function buildScheduledReminderEntries(
  settings: ReminderSettings,
  today = todayFastDate()
): SwReminderItem[] {
  const items: SwReminderItem[] = [];
  const { activeWeek } = getActiveSyllabusWeek(today);
  const fastingMetanias = formatFastingAndMetaniasReminderAr(activeWeek.weekNumber);

  if (settings.bibleReadingReminderEnabled) {
    const reading = getTodayBibleReading(
      settings.bibleBookId,
      settings.bibleStartDateIso,
      today
    );
    const { title, body } = formatBibleReminderNotification(reading);
    items.push({
      key: 'bible_chapter',
      title,
      body,
      hour: settings.bibleReadingHour,
      minute: settings.bibleReadingMinute,
    });
  }

  const isWeekendLiturgical = FastCalendar.isSaturdayOrSunday(today);

  if (settings.dailyTasksReminderEnabled) {
    items.push({
      key: 'daily_tasks',
      title: 'تذكير بإنجازاتك اليومية ✨',
      body: isWeekendLiturgical
        ? 'سجّل إنجازاتك اليومية ونقاطك في تحدي طريق المزود (لا يوجد صوم انقطاعي أو مطانيات يومَي السبت والأحد بحسب طقس الكنيسة).'
        : `تذكير ${activeWeek.titleAr}: ${fastingMetanias} — سجّل إنجازاتك اليومية ونقاطك في تحدي طريق المزود.`,
      hour: settings.dailyTasksReminderHour,
      minute: settings.dailyTasksReminderMinute,
    });
  }

  if (settings.morningPrayerEnabled) {
    items.push({
      key: 'morning_prayer',
      title: isWeekendLiturgical
        ? 'صباح الخير • صلاة باكر ☀️'
        : 'صباح الخير • صلاة باكر والصوم الانقطاعي ☀️',
      body: isWeekendLiturgical
        ? 'ابدأ يومك في صوم الميلاد بصلاة باكر (لا يوجد صوم انقطاعي أو مطانيات يومَي السبت والأحد بحسب طقس الكنيسة القبطية الأرثوذكسية).'
        : `ابدأ يومك في صوم الميلاد بصلاة باكر — تذكير ${activeWeek.titleAr}: ${fastingMetanias}.`,
      hour: settings.morningPrayerHour,
      minute: settings.morningPrayerMinute,
    });
  }

  if (settings.nightPrayerEnabled) {
    items.push({
      key: 'night_prayer',
      title: 'تذكير صلاة النوم والأجبية 🌙',
      body: 'قبل ما تنام، اختم يومك بصلاة النوم وسجّل إنجازاتك اليومية للمراجعة.',
      hour: settings.nightPrayerHour,
      minute: settings.nightPrayerMinute,
    });
  }

  if (settings.dailyEncouragementEnabled) {
    const devotion = getTodayAutoDevotion(today);
    items.push({
      key: 'daily_encouragement',
      title: `آية اليوم • ${devotion.verseRef} ✨`,
      body: `${devotion.verseText} — ${devotion.fatherQuote} (${devotion.fatherName})`,
      hour: settings.dailyEncouragementHour,
      minute: settings.dailyEncouragementMinute,
    });
  }

  if (settings.liturgyEnabled) {
    items.push({
      key: 'liturgy',
      title: 'تذكير القداس الإلهي والتناول ⛪',
      body: 'لا تنسَ حضور القداس والتناول الأسبوعي وتوثيق حضورك في تحدي طريق المزود.',
      hour: settings.liturgyHour,
      minute: settings.liturgyMinute,
      dayOfWeek: settings.liturgyDayOfWeek,
    });
  }

  if (settings.meetingEnabled) {
    items.push({
      key: 'meeting',
      title: 'تذكير اجتماع الخريجين والتسبحة ✨',
      body: 'موعد اجتماع الخريجين والتسبحة اليوم — ننتظرك لتسجيل حضورك ومشاركتك!',
      hour: settings.meetingHour,
      minute: settings.meetingMinute,
      dayOfWeek: settings.meetingDayOfWeek,
    });
  }

  return items;
}

async function notifyServiceWorkerReminderFired(todayIso: string, key: string): Promise<void> {
  if (typeof navigator === 'undefined' || !('serviceWorker' in navigator)) return;
  try {
    const reg = await navigator.serviceWorker.ready;
    reg.active?.postMessage({
      type: 'MARK_REMINDER_FIRED',
      todayIso,
      key,
    });
  } catch {
    // Ignore SW messaging failures
  }
}

/**
 * Syncs enabled reminder schedules into the Service Worker cache and registers
 * Periodic Background Sync (where supported on installed PWAs) so reminders
 * can fire in the background even when the tab is closed.
 */
export async function syncRemindersToServiceWorker(
  settings: ReminderSettings,
  activeUserId: string | null
): Promise<void> {
  if (typeof navigator === 'undefined' || !('serviceWorker' in navigator)) return;
  try {
    const reg = await navigator.serviceWorker.ready;
    const items = activeUserId ? buildScheduledReminderEntries(settings) : [];
    const payload = {
      type: 'SYNC_REMINDERS',
      enabled: Boolean(activeUserId) && items.length > 0,
      items,
    };
    reg.active?.postMessage(payload);
    if (navigator.serviceWorker.controller && navigator.serviceWorker.controller !== reg.active) {
      navigator.serviceWorker.controller.postMessage(payload);
    }

    const periodicSync = (
      reg as ServiceWorkerRegistration & {
        periodicSync?: {
          register: (tag: string, options?: { minInterval?: number }) => Promise<void>;
          unregister: (tag: string) => Promise<void>;
        };
      }
    ).periodicSync;

    if (periodicSync) {
      if (payload.enabled) {
        await periodicSync
          .register('tariq-reminder-check', { minInterval: 15 * 60 * 1000 })
          .catch(() => {});
      } else {
        await periodicSync.unregister('tariq-reminder-check').catch(() => {});
      }
    }
  } catch {
    // Periodic Background Sync is optional and not supported on all browsers
  }
}

function escapeIcsText(value: string): string {
  return value
    .replace(/\\/g, '\\\\')
    .replace(/\r?\n/g, '\\n')
    .replace(/,/g, '\\,')
    .replace(/;/g, '\\;');
}

function pad2(n: number): string {
  return String(n).padStart(2, '0');
}

function formatIcsLocalDateTime(date: Date, hour: number, minute: number): string {
  return (
    `${date.getFullYear()}${pad2(date.getMonth() + 1)}${pad2(date.getDate())}` +
    `T${pad2(hour)}${pad2(minute)}00`
  );
}

const ICS_WEEKDAYS: Record<number, string> = {
  1: 'SU',
  2: 'MO',
  3: 'TU',
  4: 'WE',
  5: 'TH',
  6: 'FR',
  7: 'SA',
};

/**
 * Generates and downloads an RFC-5545 .ics calendar file containing recurring
 * VALARM alerts for every enabled reminder. Works natively on iOS & Android
 * even when the browser/PWA is completely closed.
 */
export function downloadRemindersCalendarIcs(settings: ReminderSettings): number {
  const entries = buildScheduledReminderEntries(settings);
  if (entries.length === 0) return 0;

  const now = new Date();
  const fastEnd = new Date(2027, 0, 5, 23, 59, 59);
  const untilDate = now.getTime() <= fastEnd.getTime()
    ? fastEnd
    : new Date(now.getTime() + 40 * 24 * 60 * 60 * 1000);
  const untilStr =
    `${untilDate.getFullYear()}${pad2(untilDate.getMonth() + 1)}${pad2(untilDate.getDate())}T235959`;
  const stamp = formatIcsLocalDateTime(now, now.getHours(), now.getMinutes());

  const lines: string[] = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//Tariq Al-Mazwad//Nativity Fast Challenge Reminders//AR',
    'CALSCALE:GREGORIAN',
    'METHOD:PUBLISH',
    'X-WR-CALNAME:تنبيهات تحدي طريق المزود',
  ];

  for (const item of entries) {
    const startDate = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    let rrule = `FREQ=DAILY;UNTIL=${untilStr}`;

    if (item.dayOfWeek && item.dayOfWeek >= 1 && item.dayOfWeek <= 7) {
      const targetJsDay = item.dayOfWeek - 1; // 0=Sun..6=Sat
      const diffDays = (targetJsDay - startDate.getDay() + 7) % 7;
      startDate.setDate(startDate.getDate() + diffDays);
      const byDay = ICS_WEEKDAYS[item.dayOfWeek] ?? 'FR';
      rrule = `FREQ=WEEKLY;BYDAY=${byDay};UNTIL=${untilStr}`;
    }

    const dtStart = formatIcsLocalDateTime(startDate, item.hour, item.minute);
    const endTotalMinutes = item.hour * 60 + item.minute + 15;
    const endDate = new Date(startDate.getTime());
    if (endTotalMinutes >= 24 * 60) {
      endDate.setDate(endDate.getDate() + 1);
    }
    const dtEnd = formatIcsLocalDateTime(
      endDate,
      Math.floor((endTotalMinutes % (24 * 60)) / 60),
      endTotalMinutes % 60
    );

    const summary = escapeIcsText(item.title);
    const description = escapeIcsText(item.body);

    lines.push(
      'BEGIN:VEVENT',
      `UID:tariq-almazwad-${item.key}@nativity-fast-challenge`,
      `DTSTAMP:${stamp}`,
      `DTSTART:${dtStart}`,
      `DTEND:${dtEnd}`,
      `RRULE:${rrule}`,
      `SUMMARY:${summary}`,
      `DESCRIPTION:${description}`,
      'BEGIN:VALARM',
      'ACTION:DISPLAY',
      `DESCRIPTION:${summary}`,
      'TRIGGER:PT0M',
      'END:VALARM',
      'END:VEVENT'
    );
  }

  lines.push('END:VCALENDAR');

  const blob = new Blob([lines.join('\r\n') + '\r\n'], {
    type: 'text/calendar;charset=utf-8',
  });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = 'tariq-almazwad-reminders.ics';
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  window.setTimeout(() => URL.revokeObjectURL(url), 4000);

  return entries.length;
}

/**
 * Checks if any user-scheduled daily/weekly reminders (Bible chapter, daily achievements,
 * prayers, liturgy, youth meeting) have reached their chosen local time today (within the
 * smart catch-up window) and have not yet fired today.
 */
export async function checkAndFireScheduledReminders(
  settings: ReminderSettings,
  activeUserId: string | null,
  tasks: ChallengeTask[],
  submissions: TaskSubmission[],
  onFired?: (notice: ScheduledReminderFired) => void
): Promise<void> {
  if (!activeUserId) return;

  const hasAnyPersonalReminder =
    settings.bibleReadingReminderEnabled ||
    settings.dailyTasksReminderEnabled ||
    settings.morningPrayerEnabled ||
    settings.nightPrayerEnabled ||
    settings.dailyEncouragementEnabled ||
    settings.liturgyEnabled ||
    settings.meetingEnabled;
  if (!hasAnyPersonalReminder) return;

  const now = new Date();
  const nowMinutes = now.getHours() * 60 + now.getMinutes();
  const todayCalendarDayOfWeek = now.getDay() + 1; // Matches Calendar.DAY_OF_WEEK (1=Sun..7=Sat)
  const today = todayFastDate();
  const todayIso = toIsoString(today);

  const fireOnce = async (
    key: string,
    hour: number,
    minute: number,
    build: () => { title: string; body: string }
  ) => {
    const targetMinutes = hour * 60 + minute;
    const elapsedMinutes = nowMinutes - targetMinutes;
    if (elapsedMinutes < 0 || elapsedMinutes > REMINDER_CATCHUP_WINDOW_MINUTES) return;
    if (localStore.hasFiredReminderToday(todayIso, key)) return;

    localStore.markReminderFiredToday(todayIso, key);
    void notifyServiceWorkerReminderFired(todayIso, key);
    const { title, body } = build();
    const tag = `tariq-${key}-${todayIso}`;
    await showLocalOrSwNotification(title, body, tag);
    onFired?.({ title, body, tag });
  };

  // 1. Daily Bible Reading Chapter Reminder (chosen book + daily chapter progression)
  if (settings.bibleReadingReminderEnabled) {
    await fireOnce(
      'bible_chapter',
      settings.bibleReadingHour,
      settings.bibleReadingMinute,
      () => {
        const reading = getTodayBibleReading(
          settings.bibleBookId,
          settings.bibleStartDateIso,
          today
        );
        return formatBibleReminderNotification(reading);
      }
    );
  }

  // 2. Daily Achievements Reminder at user-chosen time
  if (settings.dailyTasksReminderEnabled) {
    await fireOnce(
      'daily_tasks',
      settings.dailyTasksReminderHour,
      settings.dailyTasksReminderMinute,
      () => {
        const isWeekendLiturgical = FastCalendar.isSaturdayOrSunday(today);
        const dailyTasks = tasks.filter(
          (t) =>
            t.isActive &&
            t.frequency === 'daily' &&
            !FastCalendar.isTaskLiturgicallySuspended(t, today)
        );
        const periodKey = FastCalendar.periodKeyForTask('daily', today);
        const remainingCount = dailyTasks.filter((t) => {
          const sub = submissions.find(
            (s) =>
              s.userId === activeUserId &&
              s.taskId === t.id &&
              s.periodKey === periodKey &&
              (s.status === 'approved' || s.status === 'pending')
          );
          return !sub;
        }).length;

        if (remainingCount > 0) {
          const { activeWeek } = getActiveSyllabusWeek(today);
          const fastingMetanias = formatFastingAndMetaniasReminderAr(activeWeek.weekNumber);
          return {
            title: 'تذكير بإنجازاتك اليومية ✨',
            body: isWeekendLiturgical
              ? `متبقي لك ${remainingCount} من المهام اليومية اليوم! سجّل إنجازاتك ونقاطك الآن في تحدي طريق المزود.`
              : `متبقي لك ${remainingCount} من المهام اليومية اليوم! تذكير ${activeWeek.titleAr}: ${fastingMetanias} — سجّل إنجازاتك ونقاطك الآن.`,
          };
        }
        return {
          title: 'أحسنت! أتممت إنجازاتك اليومية 🎉',
          body: 'رائع! سجلت جميع مهامك اليومية اليوم. تابع مركزك واستعد لورد الغد في تحدي طريق المزود.',
        };
      }
    );
  }

  // 3. Morning prayer + Abstinence Fasting & Metanias reminder
  if (settings.morningPrayerEnabled) {
    await fireOnce(
      'morning_prayer',
      settings.morningPrayerHour,
      settings.morningPrayerMinute,
      () => {
        const isWeekendLiturgical = FastCalendar.isSaturdayOrSunday(today);
        if (isWeekendLiturgical) {
          return {
            title: 'صباح الخير • صلاة باكر ☀️',
            body: 'ابدأ يومك في صوم الميلاد بصلاة باكر (لا يوجد صوم انقطاعي أو مطانيات يومَي السبت والأحد بحسب طقس الكنيسة القبطية الأرثوذكسية).',
          };
        }
        const { activeWeek } = getActiveSyllabusWeek(today);
        const fastingMetanias = formatFastingAndMetaniasReminderAr(activeWeek.weekNumber);
        return {
          title: 'صباح الخير • صلاة باكر والصوم الانقطاعي ☀️',
          body: `ابدأ يومك في صوم الميلاد بصلاة باكر — تذكير ${activeWeek.titleAr}: ${fastingMetanias}.`,
        };
      }
    );
  }

  // 4. Night prayer reminder
  if (settings.nightPrayerEnabled) {
    await fireOnce(
      'night_prayer',
      settings.nightPrayerHour,
      settings.nightPrayerMinute,
      () => ({
        title: 'تذكير صلاة النوم والأجبية 🌙',
        body: 'قبل ما تنام، اختم يومك بصلاة النوم وسجّل إنجازاتك اليومية للمراجعة.',
      })
    );
  }

  // 5. Daily encouragement reminder (automatic verse + Coptic Orthodox Church Father quote)
  if (settings.dailyEncouragementEnabled) {
    await fireOnce(
      'daily_encouragement',
      settings.dailyEncouragementHour,
      settings.dailyEncouragementMinute,
      () => {
        const devotion = getTodayAutoDevotion(today);
        return {
          title: `آية اليوم • ${devotion.verseRef} ✨`,
          body: `${devotion.verseText} — ${devotion.fatherQuote} (${devotion.fatherName})`,
        };
      }
    );
  }

  // 6. Weekly Liturgy & Communion reminder
  if (settings.liturgyEnabled && todayCalendarDayOfWeek === settings.liturgyDayOfWeek) {
    await fireOnce(
      'liturgy',
      settings.liturgyHour,
      settings.liturgyMinute,
      () => ({
        title: 'تذكير القداس الإلهي والتناول ⛪',
        body: 'لا تنسَ حضور القداس والتناول الأسبوعي وتوثيق حضورك في تحدي طريق المزود.',
      })
    );
  }

  // 7. Weekly Youth Meeting & Midnight Praise reminder
  if (settings.meetingEnabled && todayCalendarDayOfWeek === settings.meetingDayOfWeek) {
    await fireOnce(
      'meeting',
      settings.meetingHour,
      settings.meetingMinute,
      () => ({
        title: 'تذكير اجتماع الخريجين والتسبحة ✨',
        body: 'موعد اجتماع الخريجين والتسبحة اليوم — ننتظرك لتسجيل حضورك ومشاركتك!',
      })
    );
  }
}
