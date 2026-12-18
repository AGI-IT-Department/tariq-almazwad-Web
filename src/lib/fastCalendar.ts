import type { FastDate, SubmissionStatus, TaskFrequency, TaskSubmission } from '../types';

const MONTHS_AR: Record<number, string> = {
  1: 'يناير',
  2: 'فبراير',
  3: 'مارس',
  4: 'أبريل',
  5: 'مايو',
  6: 'يونيو',
  7: 'يوليو',
  8: 'أغسطس',
  9: 'سبتمبر',
  10: 'أكتوبر',
  11: 'نوفمبر',
  12: 'ديسمبر',
};

export function todayFastDate(): FastDate {
  const now = new Date();
  return {
    year: now.getFullYear(),
    month: now.getMonth() + 1,
    day: now.getDate(),
  };
}

export function toIsoString(d: FastDate): string {
  const y = String(d.year).padStart(4, '0');
  const m = String(d.month).padStart(2, '0');
  const day = String(d.day).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function toShortArabicLabel(d: FastDate): string {
  return `${d.day} ${MONTHS_AR[d.month] ?? d.month}`;
}

export function compareFastDate(a: FastDate, b: FastDate): number {
  if (a.year !== b.year) return a.year - b.year;
  if (a.month !== b.month) return a.month - b.month;
  return a.day - b.day;
}

function toEpochDayMillis(d: FastDate): number {
  return Date.UTC(d.year, d.month - 1, d.day, 12, 0, 0, 0);
}

export function daysBetween(start: FastDate, end: FastDate): number {
  const diff = toEpochDayMillis(end) - toEpochDayMillis(start);
  return Math.round(diff / (1000 * 60 * 60 * 24));
}

export const FastCalendar = {
  START_DATE: { year: 2026, month: 11, day: 30 } as FastDate,
  END_DATE: { year: 2027, month: 1, day: 5 } as FastDate,
  FAST_DAYS_COUNT: 37,
  TOTAL_WEEKS: 5,
  TOP_PRIZE_RANKS: 10,

  currentFastDayIndex(today: FastDate = todayFastDate()): number {
    if (compareFastDate(today, this.START_DATE) < 0) return 0;
    if (compareFastDate(today, this.END_DATE) > 0) return this.FAST_DAYS_COUNT;
    const raw = daysBetween(this.START_DATE, today) + 1;
    return Math.min(Math.max(raw, 1), this.FAST_DAYS_COUNT);
  },

  isBeforeStart(today: FastDate = todayFastDate()): boolean {
    return compareFastDate(today, this.START_DATE) < 0;
  },

  isTrialMode(today: FastDate = todayFastDate()): boolean {
    return compareFastDate(today, this.START_DATE) < 0;
  },

  isAfterEnd(today: FastDate = todayFastDate()): boolean {
    return compareFastDate(today, this.END_DATE) > 0;
  },

  isWithinChallengeWindow(today: FastDate = todayFastDate()): boolean {
    return (
      compareFastDate(today, this.START_DATE) >= 0 &&
      compareFastDate(today, this.END_DATE) <= 0
    );
  },

  isTrialSubmission(submission: TaskSubmission): boolean {
    if (submission.periodKey.startsWith('TRIAL_')) return true;
    const iso = (submission.submissionDate || '').trim();
    if (iso.length === 10 && iso < toIsoString(this.START_DATE)) return true;
    return false;
  },

  isOfficialSubmission(submission: TaskSubmission): boolean {
    if (this.isTrialSubmission(submission)) return false;
    const iso = (submission.submissionDate || '').trim();
    if (iso.length === 10) {
      return iso >= toIsoString(this.START_DATE) && iso <= toIsoString(this.END_DATE);
    }
    return true;
  },

  daysUntilStart(today: FastDate = todayFastDate()): number {
    return Math.max(daysBetween(today, this.START_DATE), 0);
  },

  daysRemainingToFeast(today: FastDate = todayFastDate()): number {
    return Math.max(daysBetween(today, this.END_DATE), 0);
  },

  weekIndexForDate(date: FastDate): number {
    let dayIndex = 1;
    if (compareFastDate(date, this.START_DATE) < 0) {
      dayIndex = 1;
    } else if (compareFastDate(date, this.END_DATE) > 0) {
      dayIndex = this.FAST_DAYS_COUNT;
    } else {
      dayIndex = Math.min(Math.max(daysBetween(this.START_DATE, date) + 1, 1), this.FAST_DAYS_COUNT);
    }
    return Math.min(Math.max(Math.floor((dayIndex - 1) / 7) + 1, 1), this.TOTAL_WEEKS);
  },

  periodKeyForTask(frequency: TaskFrequency, date: FastDate = todayFastDate()): string {
    if (this.isTrialMode(date)) {
      if (frequency === 'daily') return `TRIAL_${toIsoString(date)}`;
      if (frequency === 'weekly') return 'TRIAL_WEEK';
      return 'TRIAL_ONCE';
    }
    if (frequency === 'daily') return toIsoString(date);
    if (frequency === 'weekly') return `WEEK_${this.weekIndexForDate(date)}`;
    return 'FAST_2026';
  },

  CHALLENGE_DATE_RANGE_SHORT_AR: '30 نوفمبر 2026 – 5 يناير 2027',

  currentWeekDateWindowAr(date: FastDate = todayFastDate()): string {
    const week = this.weekIndexForDate(date);
    switch (week) {
      case 1:
        return 'الإثنين 30 نوفمبر – الأحد 6 ديسمبر';
      case 2:
        return 'الإثنين 7 ديسمبر – الأحد 13 ديسمبر';
      case 3:
        return 'الإثنين 14 ديسمبر – الأحد 20 ديسمبر';
      case 4:
        return 'الإثنين 21 ديسمبر – الأحد 27 ديسمبر';
      default:
        return 'الإثنين 28 ديسمبر – الثلاثاء 5 يناير';
    }
  },

  taskDateWindowBadgeAr(frequency: TaskFrequency, date: FastDate = todayFastDate()): string | null {
    if (frequency === 'weekly') {
      return this.currentWeekDateWindowAr(date);
    }
    if (frequency === 'once') {
      return this.CHALLENGE_DATE_RANGE_SHORT_AR;
    }
    return null;
  },

  taskScheduleNoteAr(frequency: TaskFrequency, date: FastDate = todayFastDate()): string | null {
    if (frequency === 'weekly') {
      const week = this.weekIndexForDate(date);
      const range = this.currentWeekDateWindowAr(date);
      if (week >= this.TOTAL_WEEKS) {
        return `تُحسب للأسبوع الختامي فقط (${range}).`;
      }
      return `تُحسب للأسبوع ${week} فقط (${range}) وتتجدد الأسبوع القادم.`;
    }
    if (frequency === 'once') {
      return 'تُحسب مرة واحدة خلال فترة التحدي فقط (الإثنين 30 نوفمبر 2026 – الثلاثاء 5 يناير 2027).';
    }
    return null;
  },

  periodLabelForTask(frequency: TaskFrequency, date: FastDate = todayFastDate()): string {
    let base = '';
    if (frequency === 'daily') {
      base = `يوم ${toShortArabicLabel(date)}`;
    } else if (frequency === 'weekly') {
      base = this.isTrialMode(date)
        ? 'أسبوع تجريبي'
        : `الأسبوع ${this.weekIndexForDate(date)} (${this.currentWeekDateWindowAr(date)})`;
    } else {
      base = `مرة خلال التحدي (${this.CHALLENGE_DATE_RANGE_SHORT_AR})`;
    }
    return this.isTrialMode(date) ? `${base} (تجريبي)` : base;
  },

  nextWeekStartLabelAr(date: FastDate = todayFastDate()): string | null {
    if (this.isTrialMode(date)) return 'الإثنين 30 نوفمبر';
    const week = this.weekIndexForDate(date);
    switch (week) {
      case 1:
        return 'الإثنين 7 ديسمبر';
      case 2:
        return 'الإثنين 14 ديسمبر';
      case 3:
        return 'الإثنين 21 ديسمبر';
      case 4:
        return 'الإثنين 28 ديسمبر';
      default:
        return null;
    }
  },

  lockedTaskNoticeAr(
    frequency: TaskFrequency,
    status: SubmissionStatus,
    date: FastDate = todayFastDate()
  ): string {
    const isApproved = status === 'approved';
    if (frequency === 'daily') {
      return isApproved
        ? 'شكراً لجهادك وحماسك! تم احتساب نقاط اليوم، وتُفعَّل غداً لنقاط جديدة. استمر حسب طاقتك بإرشاد أب اعترافك.'
        : 'شكراً لجهادك! تم إرسال المهمة اليوم للمراجعة، وتُفعَّل غداً لنقاط جديدة. استمر حسب طاقتك بإرشاد أب اعترافك.';
    }
    if (frequency === 'weekly') {
      const nextStart = this.nextWeekStartLabelAr(date);
      if (isApproved) {
        return nextStart
          ? `شكراً لجهادك وحماسك! تم احتساب نقاط هذا الأسبوع، وتُفعَّل أول الأسبوع القادم (${nextStart}). واصل حسب طاقتك بإرشاد أب اعترافك.`
          : 'شكراً لجهادك وحماسك! تم احتساب نقاط الأسبوع الختامي. واصل ممارستها حسب طاقتك بإرشاد أب اعترافك.';
      }
      return nextStart
        ? `شكراً لجهادك! تم إرسال المهمة هذا الأسبوع للمراجعة، وتُفعَّل أول الأسبوع القادم (${nextStart}). واصل حسب طاقتك بإرشاد أب اعترافك.`
        : 'شكراً لجهادك! تم إرسال المهمة للأسبوع الختامي للمراجعة. واصل حسب طاقتك بإرشاد أب اعترافك.';
    }
    return isApproved
      ? 'شكراً لجهادك وحماسك! تم احتساب نقاط المهمة (تُحسب مرة واحدة خلال الصوم). يمكنك ممارستها حسب طاقتك بإرشاد أب اعترافك.'
      : 'شكراً لجهادك! تم إرسال المهمة للمراجعة (تُحسب مرة واحدة خلال الصوم). واصل حسب طاقتك بإرشاد أب اعترافك.';
  },

  lockedTaskBannerAr(
    frequency: TaskFrequency,
    status: SubmissionStatus,
    date: FastDate = todayFastDate()
  ): string {
    const isApproved = status === 'approved';
    if (frequency === 'daily') {
      return isApproved
        ? 'تم احتساب نقاط اليوم — تُفعَّل غداً لنقاط جديدة'
        : 'تم الإرسال اليوم (قيد المراجعة) — تُفعَّل غداً لنقاط جديدة';
    }
    if (frequency === 'weekly') {
      const nextStart = this.nextWeekStartLabelAr(date);
      if (isApproved) {
        return nextStart
          ? `تم احتساب نقاط هذا الأسبوع — تُفعَّل أول الأسبوع القادم (${nextStart})`
          : 'تم احتساب نقاط الأسبوع الختامي بنجاح';
      }
      return nextStart
        ? `تم الإرسال هذا الأسبوع (قيد المراجعة) — تُفعَّل ${nextStart}`
        : 'تم الإرسال للأسبوع الختامي (قيد المراجعة)';
    }
    return isApproved
      ? 'تم احتساب نقاط المهمة (مرة واحدة خلال الصوم)'
      : 'تم الإرسال (قيد المراجعة) — تُحسب مرة واحدة خلال الصوم';
  },

  lockedButtonLabelAr(frequency: TaskFrequency, status: SubmissionStatus): string {
    if (status === 'pending') return 'قيد المراجعة ⏳';
    if (frequency === 'daily') return 'تُفعَّل غداً ✓';
    if (frequency === 'weekly') return 'الأسبوع القادم ✓';
    return 'تمت بالصوم ✓';
  },

  isSaturdayOrSunday(date: FastDate = todayFastDate()): boolean {
    const dow = new Date(date.year, date.month - 1, date.day).getDay();
    return dow === 6 || dow === 0;
  },

  FASTING_METANIAS_SPLIT_DATE: { year: 2026, month: 12, day: 19 } as FastDate,

  isFastingMetanoiasSplitActive(date: FastDate = todayFastDate()): boolean {
    return compareFastDate(date, this.FASTING_METANIAS_SPLIT_DATE) >= 0;
  },

  isAbstinenceFastingTask(task: { id: string; title: string }): boolean {
    return task.id === 'task_fasting_metanoias' || task.title.includes('الصوم الانقطاعي');
  },

  isMetanoiasOnlyTask(task: { id: string; title: string }): boolean {
    return (
      task.id === 'task_metanoias' ||
      ((task.title.includes('ميطان') || task.title.includes('مطان')) &&
        !task.title.includes('الصوم الانقطاعي'))
    );
  },

  isFastingMetanoiasTask(task: { id: string; title: string }): boolean {
    return this.isAbstinenceFastingTask(task) || this.isMetanoiasOnlyTask(task);
  },

  isTaskVisibleOnDate(
    task: { id: string; isActive: boolean },
    date: FastDate = todayFastDate()
  ): boolean {
    if (!task.isActive) return false;
    if (task.id === 'task_metanoias' && !this.isFastingMetanoiasSplitActive(date)) {
      return false;
    }
    return true;
  },

  isTaskLiturgicallySuspended(
    task: { id: string; title: string },
    date: FastDate = todayFastDate()
  ): boolean {
    return this.isFastingMetanoiasTask(task) && this.isSaturdayOrSunday(date);
  },

  WEEKEND_FASTING_SUSPENDED_BADGE_AR: 'موقوفة طقسياً',
  WEEKEND_FASTING_SUSPENDED_TITLE_AR: 'طقس يومَي السبت والأحد ⛪',
  WEEKEND_FASTING_SUSPENDED_SHORT_AR:
    'لا يوجد صوم انقطاعي أو مطانيات يومَي السبت والأحد بحسب طقس الكنيسة القبطية الأرثوذكسية — تُفعَّل تلقائياً يوم الاثنين.',
  WEEKEND_FASTING_SUSPENDED_NOTICE_AR:
    'بحسب طقس الكنيسة القبطية الأرثوذكسية، لا يوجد صوم انقطاعي أو مطانيات يومَي السبت والأحد فرحاً بيوم الرب والقيامة؛ لذلك تم إيقاف تفعيل هذه المهمة تلقائياً وستُفعَّل من جديد يوم الاثنين.',
  WEEKEND_FASTING_SUSPENDED_BUTTON_AR: 'تُفعَّل يوم الاثنين ⛪',
};

export function formatTimestampArabic(epochMillis: number): string {
  const date = new Date(epochMillis);
  const dd = String(date.getDate()).padStart(2, '0');
  const mm = String(date.getMonth() + 1).padStart(2, '0');
  const yyyy = date.getFullYear();
  const hours = date.getHours();
  const mins = String(date.getMinutes()).padStart(2, '0');
  const period = hours < 12 ? 'ص' : 'م';
  const h12 = String(hours === 0 ? 12 : hours > 12 ? hours - 12 : hours).padStart(2, '0');
  return `${dd}/${mm}/${yyyy} • ${h12}:${mins} ${period}`;
}

export function formatTimeArabic(hour: number, minute: number): string {
  const period = hour < 12 ? 'ص' : 'م';
  const h12 = hour === 0 ? 12 : hour > 12 ? hour - 12 : hour;
  return `${String(h12).padStart(2, '0')}:${String(minute).padStart(2, '0')} ${period}`;
}
