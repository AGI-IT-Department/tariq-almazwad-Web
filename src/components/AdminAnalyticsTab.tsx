import React, { useMemo, useState } from 'react';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  ComposedChart,
  Line,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import {
  Activity,
  AlertTriangle,
  Award,
  BarChart3,
  CalendarDays,
  CheckCircle2,
  Flame,
  ShieldCheck,
  TrendingUp,
  UserMinus,
  Users,
} from 'lucide-react';
import {
  type ChallengeTask,
  type DeletedUserRecord,
  type FastDate,
  type TaskFrequency,
  type TaskSubmission,
  type YouthUser,
  FREQUENCY_LABELS,
} from '../types';
import {
  FastCalendar,
  toIsoString,
  toShortArabicLabel,
  todayFastDate,
} from '../lib/fastCalendar';

interface AdminAnalyticsTabProps {
  allSubmissions: TaskSubmission[];
  allTasks: ChallengeTask[];
  allUsers?: YouthUser[];
  allUsersCount: number;
  deletedUsers?: DeletedUserRecord[];
}

type InclusionMode = 'all_valid' | 'approved_only';
type TaskFreqFilter = 'all' | TaskFrequency;

const COLORS = {
  midnight: '#0E3B43',
  midnightLight: '#1B5E6A',
  gold: '#C9933B',
  goldSoft: '#E6B85C',
  burgundy: '#7A1F2E',
  emerald: '#1E7A4D',
  slateMuted: '#64748B',
  gridStroke: '#E7DFCF',
};

function addDaysToFastDate(base: FastDate, deltaDays: number): FastDate {
  const dt = new Date(Date.UTC(base.year, base.month - 1, base.day + deltaDays, 12, 0, 0));
  return {
    year: dt.getUTCFullYear(),
    month: dt.getUTCMonth() + 1,
    day: dt.getUTCDate(),
  };
}

function parseIsoDate(iso: string): FastDate | null {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec((iso || '').trim());
  if (!m) return null;
  return {
    year: Number(m[1]),
    month: Number(m[2]),
    day: Number(m[3]),
  };
}

function extractSubmissionIsoDate(sub: TaskSubmission): string {
  const raw = (sub.submissionDate || '').trim();
  if (/^\d{4}-\d{2}-\d{2}$/.test(raw)) return raw;
  const dt = new Date(sub.submittedAt);
  return toIsoString({
    year: dt.getFullYear(),
    month: dt.getMonth() + 1,
    day: dt.getDate(),
  });
}

function shortenTaskTitle(title: string): string {
  if (title.includes('قراءة الإنجيل')) return 'الإنجيل اليومي';
  if (title.includes('الأجبية')) return 'صلاة الأجبية';
  if (title.includes('صلاة يسوع')) return 'صلاة يسوع';
  if (title.includes('الصوم الانقطاعي') && (title.includes('ميطان') || title.includes('مطان'))) {
    return 'الصوم والميطانيات';
  }
  if (title.includes('الصوم الانقطاعي')) return 'الصوم الانقطاعي';
  if (title.includes('ميطان') || title.includes('مطان')) return 'المطانيات';
  if (title.includes('القداس')) return 'القداس والتناول';
  if (title.includes('كيهك')) return 'تسبحة كيهك';
  if (title.includes('الاجتماع')) return 'الاجتماع/التلمذة';
  if (title.includes('تجسد الكلمة') && title.includes('قراءة')) return 'كتاب تجسد الكلمة';
  if (title.includes('المسابقة')) return 'المسابقة الأسبوعية';
  if (title.includes('الاعتراف')) return 'سر الاعتراف';
  return title.length > 18 ? `${title.slice(0, 17)}…` : title;
}

function isKiahkTasbehaTask(task: ChallengeTask): boolean {
  return task.id === 'task_kiahk_tasbeha' || task.title.includes('كيهك');
}

function inferFrequency(sub: TaskSubmission, taskById: Map<string, ChallengeTask>): TaskFrequency {
  const task = taskById.get(sub.taskId);
  if (task) return task.frequency;
  const pk = (sub.periodKey || '').toUpperCase();
  if (pk.startsWith('WEEK_') || pk.startsWith('TRIAL_WEEK')) return 'weekly';
  if (pk === 'FAST_2026' || pk.startsWith('TRIAL_ONCE')) return 'once';
  return 'daily';
}

function timestampToIsoDate(epochMillis: number): string {
  if (!epochMillis || epochMillis <= 0) return toIsoString(FastCalendar.START_DATE);
  const dt = new Date(epochMillis);
  return toIsoString({
    year: dt.getFullYear(),
    month: dt.getMonth() + 1,
    day: dt.getDate(),
  });
}

function niceCountAxisMax(maxCount: number): number {
  const target = Math.max(4, Math.ceil(maxCount * 1.08));
  if (target <= 12) return Math.ceil(target / 4) * 4;
  if (target <= 40) return Math.ceil(target / 8) * 8;
  return Math.ceil(target / 20) * 20;
}

export const AdminAnalyticsTab: React.FC<AdminAnalyticsTabProps> = ({
  allSubmissions,
  allTasks,
  allUsers = [],
  allUsersCount,
  deletedUsers = [],
}) => {
  const [inclusionMode, setInclusionMode] = useState<InclusionMode>('all_valid');
  const [excludeInactiveZeroPoints, setExcludeInactiveZeroPoints] = useState(false);
  const [taskFreqFilter, setTaskFreqFilter] = useState<TaskFreqFilter>('all');

  const today = useMemo(() => todayFastDate(), []);
  const todayIso = useMemo(() => toIsoString(today), [today]);
  const currentWeek = useMemo(() => FastCalendar.weekIndexForDate(today), [today]);
  const isTrialNow = useMemo(() => FastCalendar.isTrialMode(today), [today]);

  const activeTasks = useMemo(
    () => allTasks.filter((t) => t.isActive).sort((a, b) => a.sortOrder - b.sortOrder),
    [allTasks]
  );

  const taskById = useMemo(() => {
    const map = new Map<string, ChallengeTask>();
    allTasks.forEach((t) => map.set(t.id, t));
    return map;
  }, [allTasks]);

  const dailyTasks = useMemo(
    () => activeTasks.filter((t) => t.frequency === 'daily'),
    [activeTasks]
  );
  const weeklyTasks = useMemo(
    () => activeTasks.filter((t) => t.frequency === 'weekly'),
    [activeTasks]
  );

  // Valid non-bonus submissions according to selected inclusion mode
  const validSubmissions = useMemo(() => {
    return allSubmissions.filter((s) => {
      const pk = s.periodKey || '';
      if (pk.startsWith('BONUS_') || pk === 'REF_LINK' || pk.startsWith('REF_BONUS_')) return false;
      if (s.status === 'rejected') return false;
      if (inclusionMode === 'approved_only') return s.status === 'approved';
      return s.status === 'approved' || s.status === 'pending';
    });
  }, [allSubmissions, inclusionMode]);

  // Identify users who have done at least 1 task OR have > 0 points (vs registered with 0 tasks & 0 points)
  const activeParticipantStats = useMemo(() => {
    const subUserIds = new Set<string>();
    validSubmissions.forEach((s) => {
      if (!isTrialNow && !FastCalendar.isOfficialSubmission(s)) return;
      subUserIds.add(s.userId);
    });
    const activeUsers = allUsers.filter((u) => subUserIds.has(u.id) || u.bonusPoints > 0);
    const totalCount = allUsers.length > 0 ? allUsers.length : allUsersCount;
    const activeCount = allUsers.length > 0 ? activeUsers.length : subUserIds.size;
    const inactiveZeroCount = Math.max(totalCount - activeCount, 0);
    return {
      activeUsers,
      activeCount,
      inactiveZeroCount,
    };
  }, [allUsers, allUsersCount, validSubmissions, isTrialNow]);

  const effectiveUsers = useMemo(
    () => (excludeInactiveZeroPoints ? activeParticipantStats.activeUsers : allUsers),
    [excludeInactiveZeroPoints, activeParticipantStats.activeUsers, allUsers]
  );
  const effectiveUsersCount = excludeInactiveZeroPoints
    ? activeParticipantStats.activeCount
    : allUsersCount;
  const safeUsersCount = Math.max(effectiveUsersCount, 1);
  const safeDailyCount = Math.max(dailyTasks.length, 1);
  const safeWeeklyCount = Math.max(weeklyTasks.length, 1);

  // 1) Daily Trend (Last 7 days ending today)
  const dailyTrendData = useMemo(() => {
    const days: FastDate[] = [];
    for (let offset = -6; offset <= 0; offset += 1) {
      days.push(addDaysToFastDate(today, offset));
    }

    return days.map((d) => {
      const iso = toIsoString(d);
      const uniquePairs = new Set<string>();
      const activeUsers = new Set<string>();

      validSubmissions.forEach((s) => {
        if (inferFrequency(s, taskById) !== 'daily') return;
        const sIso = extractSubmissionIsoDate(s);
        if (sIso === iso || s.periodKey === iso || s.periodKey === `TRIAL_${iso}`) {
          uniquePairs.add(`${s.userId}::${s.taskId}`);
          activeUsers.add(s.userId);
        }
      });

      const dayActiveDailyCount = Math.max(
        dailyTasks.filter((t) => !FastCalendar.isTaskLiturgicallySuspended(t, d)).length,
        1
      );
      const pct = Math.min(
        100,
        Math.round((uniquePairs.size / (safeUsersCount * dayActiveDailyCount)) * 100)
      );
      const userParticipationPct = Math.min(
        100,
        Math.round((activeUsers.size / safeUsersCount) * 100)
      );

      return {
        iso,
        label: toShortArabicLabel(d),
        commitmentPct: pct,
        userParticipationPct,
        completedTasks: uniquePairs.size,
        activeYouth: activeUsers.size,
      };
    });
  }, [today, validSubmissions, taskById, safeUsersCount, dailyTasks]);

  const userCreatedIsos = useMemo(
    () => effectiveUsers.map((u) => timestampToIsoDate(u.createdAt)),
    [effectiveUsers]
  );

  // 1B) Full-Fast Daily Progress (30 Nov 2026 -> 5 Jan 2027, all 37 days)
  const fullFastDailyData = useMemo(() => {
    const start = FastCalendar.START_DATE;
    const rows: Array<{
      dayNum: number;
      iso: string;
      label: string;
      shortLabel: string;
      participationPct: number | null;
      completionPct: number | null;
      registeredUsers: number | null;
      newRegistrations: number;
      activeYouth: number;
      completedTasks: number;
      isFuture: boolean;
    }> = [];

    for (let offset = 0; offset < FastCalendar.FAST_DAYS_COUNT; offset += 1) {
      const d = addDaysToFastDate(start, offset);
      const iso = toIsoString(d);
      const uniquePairs = new Set<string>();
      const activeUsers = new Set<string>();

      validSubmissions.forEach((s) => {
        if (inferFrequency(s, taskById) !== 'daily') return;
        const sIso = extractSubmissionIsoDate(s);
        if (sIso === iso || s.periodKey === iso || s.periodKey === `TRIAL_${iso}`) {
          uniquePairs.add(`${s.userId}::${s.taskId}`);
          activeUsers.add(s.userId);
        }
      });

      let registeredCount = 0;
      let newRegsCount = 0;
      if (userCreatedIsos.length > 0) {
        for (const cIso of userCreatedIsos) {
          if (cIso <= iso) registeredCount += 1;
          if (cIso === iso) newRegsCount += 1;
        }
      } else {
        registeredCount = effectiveUsersCount;
      }

      const isFuture = iso > todayIso && activeUsers.size === 0 && newRegsCount === 0;
      const participationPct = isFuture
        ? null
        : Math.min(100, Math.round((activeUsers.size / safeUsersCount) * 100));
      const dayActiveDailyCount = Math.max(
        dailyTasks.filter((t) => !FastCalendar.isTaskLiturgicallySuspended(t, d)).length,
        1
      );
      const completionPct = isFuture
        ? null
        : Math.min(100, Math.round((uniquePairs.size / (safeUsersCount * dayActiveDailyCount)) * 100));

      rows.push({
        dayNum: offset + 1,
        iso,
        label: toShortArabicLabel(d),
        shortLabel: `${d.day}/${d.month}`,
        participationPct,
        completionPct,
        registeredUsers: isFuture ? null : registeredCount,
        newRegistrations: newRegsCount,
        activeYouth: activeUsers.size,
        completedTasks: uniquePairs.size,
        isFuture,
      });
    }
    return rows;
  }, [validSubmissions, taskById, todayIso, safeUsersCount, dailyTasks, userCreatedIsos, effectiveUsersCount]);

  const fullFastStats = useMemo(() => {
    const elapsed = fullFastDailyData.filter((r) => !r.isFuture);
    const avgParticipation =
      elapsed.length > 0
        ? Math.round(
            elapsed.reduce((acc, r) => acc + (r.participationPct ?? 0), 0) / elapsed.length
          )
        : 0;
    const avgCompletion =
      elapsed.length > 0
        ? Math.round(
            elapsed.reduce((acc, r) => acc + (r.completionPct ?? 0), 0) / elapsed.length
          )
        : 0;
    const maxRegistered = Math.max(
      effectiveUsersCount,
      ...elapsed.map((r) => r.registeredUsers ?? 0),
      1
    );
    const usersAxisMax = niceCountAxisMax(maxRegistered);
    return {
      elapsedCount: elapsed.length,
      avgParticipation,
      avgCompletion,
      usersAxisMax,
      usersAxisTicks: [
        0,
        Math.round(usersAxisMax / 4),
        Math.round(usersAxisMax / 2),
        Math.round((usersAxisMax * 3) / 4),
        usersAxisMax,
      ],
    };
  }, [fullFastDailyData, effectiveUsersCount]);

  // 2) Weekly Progression across Weeks 1..5 (+ Trial if trial submissions exist)
  const weeklyProgressionData = useMemo(() => {
    const rows: Array<{
      key: string;
      label: string;
      weeklyPct: number;
      dailyAvgPct: number;
      weeklyCompleted: number;
      activeYouth: number;
    }> = [];

    // Check if there are trial submissions
    const trialWeeklyPairs = new Set<string>();
    const trialDailyPairs = new Set<string>();
    const trialDays = new Set<string>();
    const trialUsers = new Set<string>();

    validSubmissions.forEach((s) => {
      if (!FastCalendar.isTrialSubmission(s)) return;
      const freq = inferFrequency(s, taskById);
      trialUsers.add(s.userId);
      if (freq === 'weekly') {
        trialWeeklyPairs.add(`${s.userId}::${s.taskId}`);
      } else if (freq === 'daily') {
        const iso = extractSubmissionIsoDate(s);
        trialDays.add(iso);
        trialDailyPairs.add(`${iso}::${s.userId}::${s.taskId}`);
      }
    });

    if (isTrialNow || trialUsers.size > 0) {
      const daysDenominator = Math.max(trialDays.size, 1);
      rows.push({
        key: 'TRIAL',
        label: 'تجريبي',
        weeklyPct: Math.min(
          100,
          Math.round((trialWeeklyPairs.size / (safeUsersCount * safeWeeklyCount)) * 100)
        ),
        dailyAvgPct: Math.min(
          100,
          Math.round(
            (trialDailyPairs.size / (safeUsersCount * safeDailyCount * daysDenominator)) * 100
          )
        ),
        weeklyCompleted: trialWeeklyPairs.size,
        activeYouth: trialUsers.size,
      });
    }

    for (let w = 1; w <= FastCalendar.TOTAL_WEEKS; w += 1) {
      const weekKey = `WEEK_${w}`;
      const weeklyPairs = new Set<string>();
      const dailyPairs = new Set<string>();
      const activeDaysInWeek = new Set<string>();
      const weekUsers = new Set<string>();

      validSubmissions.forEach((s) => {
        if (FastCalendar.isTrialSubmission(s)) return;
        const freq = inferFrequency(s, taskById);
        if (freq === 'weekly') {
          const matchesWeek =
            s.periodKey === weekKey ||
            (() => {
              const parsed = parseIsoDate(extractSubmissionIsoDate(s));
              return parsed ? FastCalendar.weekIndexForDate(parsed) === w : false;
            })();
          if (matchesWeek) {
            weeklyPairs.add(`${s.userId}::${s.taskId}`);
            weekUsers.add(s.userId);
          }
        } else if (freq === 'daily') {
          const iso = extractSubmissionIsoDate(s);
          const parsed = parseIsoDate(iso);
          if (parsed && FastCalendar.weekIndexForDate(parsed) === w) {
            activeDaysInWeek.add(iso);
            dailyPairs.add(`${iso}::${s.userId}::${s.taskId}`);
            weekUsers.add(s.userId);
          }
        }
      });

      const daysInWeek = w === 5 ? 9 : 7;
      const elapsedDays =
        !isTrialNow && w === currentWeek
          ? Math.max(
              1,
              Math.min(daysInWeek, ((FastCalendar.currentFastDayIndex(today) - 1) % 7) + 1)
            )
          : Math.max(activeDaysInWeek.size, 1);

      const weekWeeklyDenom = Math.max(
        weeklyTasks.filter((t) => !(w === 1 && isKiahkTasbehaTask(t))).length,
        1
      );

      rows.push({
        key: weekKey,
        label: `أسبوع ${w}`,
        weeklyPct: Math.min(
          100,
          Math.round((weeklyPairs.size / (safeUsersCount * weekWeeklyDenom)) * 100)
        ),
        dailyAvgPct: Math.min(
          100,
          Math.round(
            (dailyPairs.size / (safeUsersCount * safeDailyCount * elapsedDays)) * 100
          )
        ),
        weeklyCompleted: weeklyPairs.size,
        activeYouth: weekUsers.size,
      });
    }

    return rows;
  }, [
    validSubmissions,
    taskById,
    isTrialNow,
    currentWeek,
    today,
    safeUsersCount,
    safeWeeklyCount,
    weeklyTasks,
    safeDailyCount,
  ]);

  // 3) Per-Task Cumulative Spiritual Commitment % (Challenge Start Date -> Today)
  const elapsedFastDays = useMemo(
    () => (isTrialNow ? 1 : Math.max(1, FastCalendar.currentFastDayIndex(today))),
    [isTrialNow, today]
  );
  const elapsedWeeks = useMemo(
    () => (isTrialNow ? 1 : Math.max(1, currentWeek)),
    [isTrialNow, currentWeek]
  );

  const perTaskData = useMemo(() => {
    return activeTasks.map((task) => {
      let completedCount = 0;

      validSubmissions.forEach((s) => {
        if (s.taskId !== task.id) return;
        if (!isTrialNow && !FastCalendar.isOfficialSubmission(s)) return;
        completedCount += 1;
      });

      const isKiahkTask = isKiahkTasbehaTask(task);
      let expectedPeriodsPerUser = 1;
      if (task.frequency === 'daily') {
        if (isTrialNow) {
          expectedPeriodsPerUser = 1;
        } else {
          let activeDays = 0;
          for (let dayOffset = 0; dayOffset < elapsedFastDays; dayOffset += 1) {
            const d = addDaysToFastDate(FastCalendar.START_DATE, dayOffset);
            if (!FastCalendar.isTaskLiturgicallySuspended(task, d)) {
              activeDays += 1;
            }
          }
          expectedPeriodsPerUser = Math.max(activeDays, 1);
        }
      } else if (task.frequency === 'weekly') {
        // Kiahk Tasbeha begins in Week 2 and runs through Week 5 (4 weeks max)
        expectedPeriodsPerUser = isKiahkTask
          ? isTrialNow
            ? 0
            : Math.min(4, Math.max(0, elapsedWeeks - 1))
          : elapsedWeeks;
      } else {
        expectedPeriodsPerUser = 1;
      }

      const expectedTotal = effectiveUsersCount * expectedPeriodsPerUser;
      const pct =
        expectedTotal > 0 ? Math.min(100, Math.round((completedCount / expectedTotal) * 100)) : 0;

      return {
        id: task.id,
        fullTitle: task.title,
        shortTitle: shortenTaskTitle(task.title),
        frequency: task.frequency,
        isKiahkTask,
        pct,
        completedCount,
        expectedTotal,
        expectedPeriodsPerUser,
      };
    });
  }, [activeTasks, validSubmissions, isTrialNow, elapsedFastDays, elapsedWeeks, effectiveUsersCount]);

  const filteredPerTaskData = useMemo(() => {
    if (taskFreqFilter === 'all') return perTaskData;
    return perTaskData.filter((d) => d.frequency === taskFreqFilter);
  }, [perTaskData, taskFreqFilter]);

  // 4) Frequency Distribution Donut Chart
  const frequencyDistribution = useMemo(() => {
    let daily = 0;
    let weekly = 0;
    let once = 0;
    validSubmissions.forEach((s) => {
      const freq = inferFrequency(s, taskById);
      if (freq === 'daily') daily += 1;
      else if (freq === 'weekly') weekly += 1;
      else once += 1;
    });
    const total = daily + weekly + once;
    return {
      total,
      items: [
        {
          name: FREQUENCY_LABELS.daily,
          key: 'daily',
          value: daily,
          pct: total > 0 ? Math.round((daily / total) * 100) : 0,
          color: COLORS.midnight,
        },
        {
          name: FREQUENCY_LABELS.weekly,
          key: 'weekly',
          value: weekly,
          pct: total > 0 ? Math.round((weekly / total) * 100) : 0,
          color: COLORS.gold,
        },
        {
          name: FREQUENCY_LABELS.once,
          key: 'once',
          value: once,
          pct: total > 0 ? Math.round((once / total) * 100) : 0,
          color: COLORS.burgundy,
        },
      ],
    };
  }, [validSubmissions, taskById]);

  // KPI Metrics
  const kpis = useMemo(() => {
    const todayEntry = dailyTrendData[dailyTrendData.length - 1];
    const todayDailyPct = todayEntry?.commitmentPct ?? 0;

    const currentWeekRow = isTrialNow
      ? weeklyProgressionData.find((w) => w.key === 'TRIAL')
      : weeklyProgressionData.find((w) => w.key === `WEEK_${currentWeek}`);
    const currentWeeklyPct = currentWeekRow?.weeklyPct ?? 0;

    const distinctActiveYouth = new Set(validSubmissions.map((s) => s.userId)).size;
    const activeYouthPct = Math.min(
      100,
      Math.round((distinctActiveYouth / safeUsersCount) * 100)
    );

    const approvedTotal = allSubmissions.filter((s) => {
      const pk = s.periodKey || '';
      return (
        s.status === 'approved' &&
        !pk.startsWith('BONUS_') &&
        pk !== 'REF_LINK' &&
        !pk.startsWith('REF_BONUS_')
      );
    }).length;
    const pendingTotal = allSubmissions.filter((s) => {
      const pk = s.periodKey || '';
      return (
        s.status === 'pending' &&
        !pk.startsWith('BONUS_') &&
        pk !== 'REF_LINK' &&
        !pk.startsWith('REF_BONUS_')
      );
    }).length;

    return {
      todayDailyPct,
      todayActiveYouth: todayEntry?.activeYouth ?? 0,
      currentWeeklyPct,
      distinctActiveYouth,
      activeYouthPct,
      approvedTotal,
      pendingTotal,
    };
  }, [
    dailyTrendData,
    weeklyProgressionData,
    isTrialNow,
    currentWeek,
    validSubmissions,
    safeUsersCount,
    allSubmissions,
  ]);

  const topHabit = useMemo(() => {
    if (perTaskData.length === 0) return null;
    return [...perTaskData].sort((a, b) => b.pct - a.pct || b.completedCount - a.completedCount)[0];
  }, [perTaskData]);

  return (
    <div className="space-y-3.5" data-testid="admin_analytics_tab">
      {/* Header Banner + Inclusion Filter */}
      <div className="rounded-[20px] bg-midnight p-4 text-white shadow-sm">
        <div className="flex items-start justify-between gap-2">
          <div>
            <div className="flex items-center gap-2">
              <BarChart3 className="h-5 w-5 text-gold-bright" />
              <h2 className="text-base font-bold text-gold-bright">
                متابعة التطور الروحي للشباب
              </h2>
            </div>
            <p className="mt-1 text-xs leading-relaxed text-white/85">
              {isTrialNow
                ? 'إحصائيات حية للوضع التجريبي • تتحدث تلقائياً مع كل مشاركة واعتماد'
                : excludeInactiveZeroPoints
                  ? `الأسبوع ${currentWeek} من صوم الميلاد • المتفاعلون فقط (${effectiveUsersCount} شاب • تم عزل ${activeParticipantStats.inactiveZeroCount} بصفر نقاط)`
                  : `الأسبوع ${currentWeek} من صوم الميلاد • نسب الالتزام اليومي والأسبوعي (${allUsersCount} شاب)`}
            </p>
          </div>
          <span className="shrink-0 rounded-full bg-white/10 px-2.5 py-1 text-[11px] font-bold text-gold-bright">
            {toShortArabicLabel(today)}
          </span>
        </div>

        {/* Filter Toggle: Approved+Pending vs Approved Only */}
        <div className="mt-3 grid grid-cols-2 gap-1.5 rounded-xl bg-white/10 p-1">
          <button
            type="button"
            onClick={() => setInclusionMode('all_valid')}
            className={`h-9 rounded-lg text-xs font-bold transition ${
              inclusionMode === 'all_valid'
                ? 'bg-gold-warm text-midnight-dark shadow-xs'
                : 'text-white/85 hover:bg-white/10'
            }`}
          >
            المعتمد + قيد المراجعة ({kpis.approvedTotal + kpis.pendingTotal})
          </button>
          <button
            type="button"
            onClick={() => setInclusionMode('approved_only')}
            className={`h-9 rounded-lg text-xs font-bold transition ${
              inclusionMode === 'approved_only'
                ? 'bg-gold-warm text-midnight-dark shadow-xs'
                : 'text-white/85 hover:bg-white/10'
            }`}
          >
            المعتمد فقط ({kpis.approvedTotal})
          </button>
        </div>

        {/* Compact Toggle: Exclude Inactive 0-Point Registered Users */}
        <button
          type="button"
          onClick={() => setExcludeInactiveZeroPoints((prev) => !prev)}
          data-testid="analytics_exclude_zero_toggle"
          aria-pressed={excludeInactiveZeroPoints}
          className={`mt-2 flex w-full items-center justify-between gap-2 rounded-xl border px-3 py-2 text-xs font-bold transition ${
            excludeInactiveZeroPoints
              ? 'border-gold-bright/80 bg-gold-warm/20 text-gold-bright shadow-2xs'
              : 'border-white/15 bg-white/8 text-white/90 hover:bg-white/14'
          }`}
        >
          <span className="flex min-w-0 items-center gap-1.5">
            <Users className="h-3.5 w-3.5 shrink-0" />
            <span className="truncate">
              {excludeInactiveZeroPoints
                ? `معزول: غير المتفاعلين (0 نقطة) — الحساب على ${effectiveUsersCount} متفاعل فقط`
                : `عزل غير المتفاعلين (0 نقطة) — ${activeParticipantStats.inactiveZeroCount} شاب`}
            </span>
          </span>
          <span
            className={`shrink-0 rounded-full px-2 py-0.5 text-[10px] font-extrabold ${
              excludeInactiveZeroPoints
                ? 'bg-gold-warm text-midnight-dark'
                : 'bg-white/15 text-white/85'
            }`}
          >
            {excludeInactiveZeroPoints ? 'مفعّل ✓' : 'تفعيل'}
          </span>
        </button>
      </div>

      {/* 4 Compact KPI Cards */}
      <div className="grid grid-cols-2 gap-2.5">
        <div className="rounded-2xl border border-parchment-border bg-white p-3.5 shadow-2xs">
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-ink-muted">الالتزام اليومي (اليوم)</span>
            <Flame className="h-4 w-4 text-gold-warm" />
          </div>
          <p className="mt-1.5 text-2xl font-extrabold text-midnight">{kpis.todayDailyPct}%</p>
          <p className="mt-0.5 text-[11px] text-ink-muted">
            {kpis.todayActiveYouth} من {effectiveUsersCount}{' '}
            {excludeInactiveZeroPoints ? 'متفاعل اليوم' : 'شاب اليوم'}
          </p>
        </div>

        <div className="rounded-2xl border border-parchment-border bg-white p-3.5 shadow-2xs">
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-ink-muted">
              {isTrialNow ? 'الالتزام الأسبوعي (تجريبي)' : `الالتزام الأسبوعي (أ${currentWeek})`}
            </span>
            <CalendarDays className="h-4 w-4 text-burgundy" />
          </div>
          <p className="mt-1.5 text-2xl font-extrabold text-burgundy">{kpis.currentWeeklyPct}%</p>
          <p className="mt-0.5 text-[11px] text-ink-muted">
            من{' '}
            {isTrialNow
              ? weeklyTasks.length
              : weeklyTasks.filter((t) => !(currentWeek === 1 && isKiahkTasbehaTask(t))).length}{' '}
            مهام أسبوعية
          </p>
        </div>

        <div className="rounded-2xl border border-parchment-border bg-white p-3.5 shadow-2xs">
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-ink-muted">الشباب المتفاعلون</span>
            <Users className="h-4 w-4 text-status-approved" />
          </div>
          <p className="mt-1.5 text-2xl font-extrabold text-status-approved">
            {kpis.activeYouthPct}%
          </p>
          <p className="mt-0.5 text-[11px] text-ink-muted">
            {excludeInactiveZeroPoints
              ? `${effectiveUsersCount} متفاعل (عُزل ${activeParticipantStats.inactiveZeroCount} بصفر)`
              : `${kpis.distinctActiveYouth} من ${allUsersCount} مشترك`}
          </p>
        </div>

        <div className="rounded-2xl border border-parchment-border bg-white p-3.5 shadow-2xs">
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-ink-muted">إجمالي المشاركات</span>
            <CheckCircle2 className="h-4 w-4 text-midnight" />
          </div>
          <p className="mt-1.5 text-2xl font-extrabold text-ink-deep">
            {validSubmissions.length}
          </p>
          <p className="mt-0.5 text-[11px] text-ink-muted">
            {kpis.approvedTotal} معتمد • {kpis.pendingTotal} معلق
          </p>
        </div>
      </div>

      {/* Chart 0: Full-Fast Daily Participation & Completion (30 Nov – 5 Jan, All 37 Days) */}
      <section
        className="rounded-[20px] border border-gold-warm/45 bg-white p-4 shadow-2xs"
        data-testid="full_fast_daily_chart_section"
      >
        <div className="mb-2.5 flex items-start justify-between gap-2">
          <div>
            <h3 className="flex items-center gap-1.5 text-sm font-bold text-midnight">
              <CalendarDays className="h-4 w-4 text-gold-warm" />
              <span>تطور المشاركة والإنجاز وعدد المشتركين (30 نوفمبر – 5 يناير)</span>
            </h3>
            <p className="mt-0.5 text-[11px] text-ink-muted">
              جميع أيام الصوم (37 يوماً) مع متابعة عدد المشتركين يومياً • يُصدَّر في شيت مستقل بالتقرير الإكسيل
            </p>
          </div>
          <span className="shrink-0 rounded-full bg-gold-warm/20 px-2.5 py-1 text-[11px] font-bold text-midnight">
            37 يوم
          </span>
        </div>

        {/* Elapsed Summary Chips */}
        <div className="mb-3 grid grid-cols-2 gap-2 sm:grid-cols-4">
          <div className="rounded-xl bg-parchment/70 px-2.5 py-2 text-center">
            <p className="text-[10px] font-bold text-ink-muted">الأيام المنقضية</p>
            <p className="mt-0.5 text-sm font-extrabold text-midnight">
              {fullFastStats.elapsedCount} / {FastCalendar.FAST_DAYS_COUNT}
            </p>
          </div>
          <div className="rounded-xl bg-burgundy/10 px-2.5 py-2 text-center">
            <p className="text-[10px] font-bold text-ink-muted">
              {excludeInactiveZeroPoints ? 'المتفاعلون فقط' : 'إجمالي المشتركين'}
            </p>
            <p className="mt-0.5 text-sm font-extrabold text-burgundy">
              {effectiveUsersCount} {excludeInactiveZeroPoints ? 'متفاعل' : 'مشترك'}
            </p>
          </div>
          <div className="rounded-xl bg-gold-warm/15 px-2.5 py-2 text-center">
            <p className="text-[10px] font-bold text-ink-muted">متوسط المشاركة</p>
            <p className="mt-0.5 text-sm font-extrabold text-gold-warm">
              {fullFastStats.avgParticipation}%
            </p>
          </div>
          <div className="rounded-xl bg-midnight/10 px-2.5 py-2 text-center">
            <p className="text-[10px] font-bold text-ink-muted">متوسط الإنجاز</p>
            <p className="mt-0.5 text-sm font-extrabold text-midnight">
              {fullFastStats.avgCompletion}%
            </p>
          </div>
        </div>

        <div className="overflow-x-auto pb-1">
          <div dir="ltr" className="h-[255px] min-w-[1140px]">
            <ResponsiveContainer width="100%" height="100%" minWidth={0}>
              <ComposedChart
                data={fullFastDailyData}
                margin={{ top: 10, right: 8, left: -16, bottom: 2 }}
              >
                <defs>
                  <linearGradient id="fullFastPartGrad" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor={COLORS.gold} stopOpacity={0.32} />
                    <stop offset="95%" stopColor={COLORS.gold} stopOpacity={0.02} />
                  </linearGradient>
                  <linearGradient id="fullFastCompGrad" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor={COLORS.midnight} stopOpacity={0.34} />
                    <stop offset="95%" stopColor={COLORS.midnight} stopOpacity={0.03} />
                  </linearGradient>
                </defs>
                <CartesianGrid strokeDasharray="3 3" stroke={COLORS.gridStroke} vertical={false} />
                <XAxis
                  dataKey="shortLabel"
                  interval={0}
                  tick={{ fontSize: 10, fill: COLORS.slateMuted }}
                  axisLine={{ stroke: COLORS.gridStroke }}
                  tickLine={false}
                />
                <YAxis
                  yAxisId="pct"
                  domain={[0, 100]}
                  ticks={[0, 25, 50, 75, 100]}
                  tickFormatter={(v: number) => `${v}%`}
                  tick={{ fontSize: 10, fill: COLORS.slateMuted }}
                  axisLine={false}
                  tickLine={false}
                />
                <YAxis
                  yAxisId="users"
                  orientation="right"
                  domain={[0, fullFastStats.usersAxisMax]}
                  ticks={fullFastStats.usersAxisTicks}
                  allowDecimals={false}
                  tick={{ fontSize: 10, fill: COLORS.burgundy, fontWeight: 700 }}
                  axisLine={false}
                  tickLine={false}
                  width={34}
                />
                <Tooltip
                  content={(props: {
                    active?: boolean;
                    payload?: ReadonlyArray<{ payload?: (typeof fullFastDailyData)[number] }>;
                  }) => {
                    const { active, payload } = props;
                    if (!active || !payload?.length || !payload[0]?.payload) return null;
                    const row = payload[0].payload;
                    return (
                      <div
                        dir="rtl"
                        className="rounded-xl border border-gold-warm/60 bg-white px-3 py-2 text-right shadow-md"
                      >
                        <p className="text-xs font-bold text-midnight">
                          اليوم {row.dayNum} • {row.label}
                        </p>
                        {row.isFuture ? (
                          <p className="mt-1 text-[11px] text-ink-muted">يوم قادم في رحلة الصوم</p>
                        ) : (
                          <>
                            <p className="mt-1 text-[11px] font-bold text-burgundy">
                              عدد المشتركين: {row.registeredUsers ?? 0} مشترك
                              {row.newRegistrations > 0 ? ` (+${row.newRegistrations} جدد)` : ''}
                            </p>
                            <p className="text-[11px] font-semibold text-gold-warm">
                              نسبة المشاركة: {row.participationPct ?? 0}% ({row.activeYouth} من {effectiveUsersCount} شاب)
                            </p>
                            <p className="text-[11px] font-semibold text-midnight">
                              نسبة الإنجاز: {row.completionPct ?? 0}% ({row.completedTasks} مهمة يومية)
                            </p>
                          </>
                        )}
                      </div>
                    );
                  }}
                />
                <Area
                  yAxisId="pct"
                  type="monotone"
                  dataKey="participationPct"
                  name="نسبة المشاركة %"
                  stroke={COLORS.gold}
                  strokeWidth={2.5}
                  fill="url(#fullFastPartGrad)"
                  dot={{ r: 3, fill: COLORS.gold }}
                  activeDot={{ r: 5, fill: COLORS.gold }}
                  connectNulls={false}
                />
                <Area
                  yAxisId="pct"
                  type="monotone"
                  dataKey="completionPct"
                  name="نسبة الإنجاز %"
                  stroke={COLORS.midnight}
                  strokeWidth={2.5}
                  fill="url(#fullFastCompGrad)"
                  dot={{ r: 3, fill: COLORS.midnight }}
                  activeDot={{ r: 5, fill: COLORS.midnight }}
                  connectNulls={false}
                />
                <Line
                  yAxisId="users"
                  type="monotone"
                  dataKey="registeredUsers"
                  name="عدد المشتركين"
                  stroke={COLORS.burgundy}
                  strokeWidth={2.5}
                  dot={{ r: 3.5, fill: COLORS.burgundy, stroke: '#FFFFFF', strokeWidth: 1.2 }}
                  activeDot={{ r: 5.5, fill: COLORS.burgundy }}
                  connectNulls={false}
                />
              </ComposedChart>
            </ResponsiveContainer>
          </div>
        </div>

        <p className="mt-1 text-center text-[10px] text-ink-muted">
          اسحب أفقياً لعرض كامل الأيام من 30 نوفمبر (30/11) حتى 5 يناير (5/1)
        </p>

        <div className="mt-2 flex flex-wrap items-center justify-center gap-3.5 text-[11px] font-semibold text-ink-muted">
          <span className="inline-flex items-center gap-1.5">
            <span className="h-2.5 w-2.5 rounded-full bg-gold-warm" />
            <span>نسبة المشاركة اليومية %</span>
          </span>
          <span className="inline-flex items-center gap-1.5">
            <span className="h-2.5 w-2.5 rounded-full bg-midnight" />
            <span>نسبة إنجاز المهام اليومية %</span>
          </span>
          <span className="inline-flex items-center gap-1.5">
            <span className="h-2.5 w-2.5 rounded-full bg-burgundy" />
            <span>عدد المشتركين يومياً</span>
          </span>
        </div>
      </section>

      {/* Chart 1: Daily Spiritual Commitment Trend (Last 7 Days - Recharts AreaChart) */}
      <section className="rounded-[20px] border border-parchment-border bg-white p-4 shadow-2xs">
        <div className="mb-3 flex items-center justify-between gap-2">
          <div>
            <h3 className="flex items-center gap-1.5 text-sm font-bold text-midnight">
              <TrendingUp className="h-4 w-4 text-gold-warm" />
              <span>تطور الالتزام اليومي (آخر 7 أيام)</span>
            </h3>
            <p className="mt-0.5 text-[11px] text-ink-muted">
              نسبة إنجاز المهام اليومية الأربعة مقارنة بعدد الشباب المسجلين
            </p>
          </div>
          <span className="rounded-full bg-midnight/10 px-2.5 py-1 text-[11px] font-bold text-midnight">
            يومي %
          </span>
        </div>

        <div dir="ltr" className="h-[220px] w-full">
          <ResponsiveContainer width="100%" height="100%" minWidth={0}>
            <AreaChart data={dailyTrendData} margin={{ top: 10, right: 12, left: -18, bottom: 0 }}>
              <defs>
                <linearGradient id="dailyCommitmentGrad" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%" stopColor={COLORS.midnight} stopOpacity={0.35} />
                  <stop offset="95%" stopColor={COLORS.midnight} stopOpacity={0.03} />
                </linearGradient>
                <linearGradient id="youthParticipationGrad" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%" stopColor={COLORS.gold} stopOpacity={0.3} />
                  <stop offset="95%" stopColor={COLORS.gold} stopOpacity={0.02} />
                </linearGradient>
              </defs>
              <CartesianGrid strokeDasharray="3 3" stroke={COLORS.gridStroke} vertical={false} />
              <XAxis
                dataKey="label"
                tick={{ fontSize: 11, fill: COLORS.slateMuted }}
                axisLine={{ stroke: COLORS.gridStroke }}
                tickLine={false}
              />
              <YAxis
                domain={[0, 100]}
                tickFormatter={(v: number) => `${v}%`}
                tick={{ fontSize: 10, fill: COLORS.slateMuted }}
                axisLine={false}
                tickLine={false}
              />
              <Tooltip
                content={(props: {
                  active?: boolean;
                  payload?: ReadonlyArray<{ payload?: (typeof dailyTrendData)[number] }>;
                  label?: string | number;
                }) => {
                  const { active, payload, label } = props;
                  if (!active || !payload?.length || !payload[0]?.payload) return null;
                  const row = payload[0].payload;
                  return (
                    <div
                      dir="rtl"
                      className="rounded-xl border border-gold-warm/60 bg-white px-3 py-2 text-right shadow-md"
                    >
                      <p className="text-xs font-bold text-midnight">{label}</p>
                      <p className="mt-1 text-[11px] font-semibold text-midnight">
                        التزام المهام اليومية: {row.commitmentPct}% ({row.completedTasks} مهمة)
                      </p>
                      <p className="text-[11px] font-semibold text-gold-warm">
                        مشاركة الشباب: {row.userParticipationPct}% ({row.activeYouth} شاب)
                      </p>
                    </div>
                  );
                }}
              />
              <Area
                type="monotone"
                dataKey="commitmentPct"
                name="التزام المهام"
                stroke={COLORS.midnight}
                strokeWidth={2.5}
                fill="url(#dailyCommitmentGrad)"
                activeDot={{ r: 5, fill: COLORS.midnight }}
              />
              <Area
                type="monotone"
                dataKey="userParticipationPct"
                name="مشاركة الشباب"
                stroke={COLORS.gold}
                strokeWidth={2}
                strokeDasharray="4 3"
                fill="url(#youthParticipationGrad)"
                activeDot={{ r: 4, fill: COLORS.gold }}
              />
            </AreaChart>
          </ResponsiveContainer>
        </div>

        <div className="mt-2 flex flex-wrap items-center justify-center gap-4 text-[11px] font-semibold text-ink-muted">
          <span className="inline-flex items-center gap-1.5">
            <span className="h-2.5 w-2.5 rounded-full bg-midnight" />
            <span>نسبة إنجاز المهام اليومية</span>
          </span>
          <span className="inline-flex items-center gap-1.5">
            <span className="h-2.5 w-2.5 rounded-full bg-gold-warm" />
            <span>نسبة الشباب المتفاعلين يومياً</span>
          </span>
        </div>
      </section>

      {/* Chart 2: Weekly vs Daily Progression Across Fast Weeks (Recharts BarChart) */}
      <section className="rounded-[20px] border border-parchment-border bg-white p-4 shadow-2xs">
        <div className="mb-3 flex items-center justify-between gap-2">
          <div>
            <h3 className="flex items-center gap-1.5 text-sm font-bold text-midnight">
              <Activity className="h-4 w-4 text-burgundy" />
              <span>مقارنة الالتزام عبر أسابيع الصوم</span>
            </h3>
            <p className="mt-0.5 text-[11px] text-ink-muted">
              متوسط الالتزام اليومي مقابل إتمام المهام الأسبوعية لكل أسبوع
            </p>
          </div>
          <span className="rounded-full bg-gold-warm/20 px-2.5 py-1 text-[11px] font-bold text-midnight">
            5 أسابيع
          </span>
        </div>

        <div dir="ltr" className="h-[230px] w-full">
          <ResponsiveContainer width="100%" height="100%" minWidth={0}>
            <BarChart
              data={weeklyProgressionData}
              margin={{ top: 10, right: 8, left: -18, bottom: 0 }}
              barGap={4}
            >
              <CartesianGrid strokeDasharray="3 3" stroke={COLORS.gridStroke} vertical={false} />
              <XAxis
                dataKey="label"
                tick={{ fontSize: 11, fill: COLORS.slateMuted }}
                axisLine={{ stroke: COLORS.gridStroke }}
                tickLine={false}
              />
              <YAxis
                domain={[0, 100]}
                tickFormatter={(v: number) => `${v}%`}
                tick={{ fontSize: 10, fill: COLORS.slateMuted }}
                axisLine={false}
                tickLine={false}
              />
              <Tooltip
                content={(props: {
                  active?: boolean;
                  payload?: ReadonlyArray<{ payload?: (typeof weeklyProgressionData)[number] }>;
                  label?: string | number;
                }) => {
                  const { active, payload, label } = props;
                  if (!active || !payload?.length || !payload[0]?.payload) return null;
                  const row = payload[0].payload;
                  return (
                    <div
                      dir="rtl"
                      className="rounded-xl border border-gold-warm/60 bg-white px-3 py-2 text-right shadow-md"
                    >
                      <p className="text-xs font-bold text-midnight">{label}</p>
                      <p className="mt-1 text-[11px] font-semibold text-midnight">
                        المهام الأسبوعية: {row.weeklyPct}% ({row.weeklyCompleted} مهمة)
                      </p>
                      <p className="text-[11px] font-semibold text-gold-warm">
                        متوسط الالتزام اليومي: {row.dailyAvgPct}%
                      </p>
                      <p className="text-[10px] text-ink-muted">
                        عدد الشباب المتفاعلين: {row.activeYouth} شاب
                      </p>
                    </div>
                  );
                }}
              />
              <Bar
                dataKey="weeklyPct"
                name="المهام الأسبوعية"
                fill={COLORS.midnight}
                radius={[6, 6, 0, 0]}
                maxBarSize={22}
              />
              <Bar
                dataKey="dailyAvgPct"
                name="متوسط اليومي"
                fill={COLORS.gold}
                radius={[6, 6, 0, 0]}
                maxBarSize={22}
              />
            </BarChart>
          </ResponsiveContainer>
        </div>

        <div className="mt-2 flex flex-wrap items-center justify-center gap-4 text-[11px] font-semibold text-ink-muted">
          <span className="inline-flex items-center gap-1.5">
            <span className="h-2.5 w-2.5 rounded-sm bg-midnight" />
            <span>نسبة المهام الأسبوعية</span>
          </span>
          <span className="inline-flex items-center gap-1.5">
            <span className="h-2.5 w-2.5 rounded-sm bg-gold-warm" />
            <span>متوسط الالتزام اليومي</span>
          </span>
        </div>
      </section>

      {/* Chart 3: Per-Task Cumulative Spiritual Adherence (Count + Percentage Bars) */}
      <section className="rounded-[20px] border border-parchment-border bg-white p-4 shadow-2xs">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
          <div>
            <h3 className="flex items-center gap-1.5 text-sm font-bold text-midnight">
              <Award className="h-4 w-4 text-status-approved" />
              <span>نسبة الالتزام بكل مهمة روحية</span>
            </h3>
            <p className="mt-0.5 text-[11px] text-ink-muted">
              {isTrialNow
                ? 'الوضع التجريبي • الإنجاز التراكمي مقارنة بالمستهدف لكل مهمة'
                : `تراكمي منذ بداية الصوم (30 نوفمبر حتى اليوم: ${elapsedFastDays} يوم • ${elapsedWeeks} أسبوع)`}
            </p>
          </div>
          <div className="flex items-center gap-1 rounded-xl bg-parchment p-1">
            {(
              [
                ['all', 'الكل'],
                ['daily', 'يومي'],
                ['weekly', 'أسبوعي'],
              ] as Array<[TaskFreqFilter, string]>
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setTaskFreqFilter(key)}
                className={`rounded-lg px-2.5 py-1 text-[11px] font-bold transition ${
                  taskFreqFilter === key
                    ? 'bg-midnight text-white'
                    : 'text-ink-muted hover:text-midnight'
                }`}
              >
                {label}
              </button>
            ))}
          </div>
        </div>

        {filteredPerTaskData.length === 0 ? (
          <p className="py-6 text-center text-xs text-ink-muted">لا توجد مهام مفعلة في هذا القسم.</p>
        ) : (
          <div className="space-y-2.5">
            {filteredPerTaskData.map((row) => {
              const barColor =
                row.frequency === 'daily'
                  ? COLORS.midnight
                  : row.frequency === 'weekly'
                    ? COLORS.gold
                    : COLORS.burgundy;
              return (
                <div key={row.id} className="space-y-1">
                  <div className="flex items-center justify-between gap-2 text-xs">
                    <div className="flex min-w-0 items-center gap-1.5">
                      <span className="truncate font-bold text-ink-deep" title={row.fullTitle}>
                        {row.shortTitle}
                      </span>
                      <span className="shrink-0 rounded-md bg-parchment px-1.5 py-0.5 text-[10px] font-semibold text-ink-muted">
                        {row.isKiahkTask ? 'أسبوعي • أ2–أ5 (4 أسابيع)' : FREQUENCY_LABELS[row.frequency]}
                      </span>
                    </div>
                    <span
                      className="shrink-0 text-[11px] font-extrabold tabular-nums"
                      style={{ color: barColor }}
                    >
                      {row.pct}%{' '}
                      <span className="font-semibold text-ink-muted">
                        ({row.completedCount} / {row.expectedTotal})
                      </span>
                    </span>
                  </div>
                  <div className="relative h-2.5 w-full overflow-hidden rounded-full bg-parchment-variant/85">
                    <div
                      className="h-full rounded-full transition-all duration-300"
                      style={{
                        width: `${Math.max(0, Math.min(100, row.pct))}%`,
                        backgroundColor: barColor,
                      }}
                    />
                  </div>
                </div>
              );
            })}
            <div className="flex items-center justify-between pt-1 text-[10px] font-medium text-ink-muted">
              <span>0%</span>
              <span>25%</span>
              <span>50%</span>
              <span>75%</span>
              <span>100%</span>
            </div>
          </div>
        )}

        {topHabit && topHabit.completedCount > 0 && (
          <div className="mt-2.5 rounded-xl bg-parchment/70 px-3 py-2 text-[11px] text-ink-deep">
            أكثر مهمة إنجازاً منذ البداية:{' '}
            <strong className="text-midnight">{topHabit.fullTitle}</strong> بنسبة{' '}
            <strong className="text-status-approved">{topHabit.pct}%</strong> ({topHabit.completedCount}{' '}
            من {topHabit.expectedTotal}).
          </div>
        )}
      </section>

      {/* Chart 4: Category Share Donut Chart (Recharts PieChart) */}
      <section className="rounded-[20px] border border-parchment-border bg-white p-4 shadow-2xs">
        <div className="mb-2">
          <h3 className="text-sm font-bold text-midnight">توزيع الممارسات الروحية حسب التكرار</h3>
          <p className="mt-0.5 text-[11px] text-ink-muted">
            حصة المهام اليومية والأسبوعية وسر الاعتراف من إجمالي النشاط الروحي
          </p>
        </div>

        {frequencyDistribution.total === 0 ? (
          <div className="py-8 text-center text-xs text-ink-muted">
            لم تُسجل مشاركات بعد — ستظهر نسب التوزيع تلقائياً بمجرد بدء الشباب في إرسال مهامهم.
          </div>
        ) : (
          <div className="grid grid-cols-1 items-center gap-3 sm:grid-cols-2">
            <div dir="ltr" className="h-[190px] w-full">
              <ResponsiveContainer width="100%" height="100%" minWidth={0}>
                <PieChart>
                  <Pie
                    data={frequencyDistribution.items.filter((i) => i.value > 0)}
                    dataKey="value"
                    nameKey="name"
                    cx="50%"
                    cy="50%"
                    innerRadius={46}
                    outerRadius={74}
                    paddingAngle={3}
                  >
                    {frequencyDistribution.items
                      .filter((i) => i.value > 0)
                      .map((entry) => (
                        <Cell key={entry.key} fill={entry.color} />
                      ))}
                  </Pie>
                  <Tooltip
                    content={(props: {
                      active?: boolean;
                      payload?: ReadonlyArray<{ payload?: (typeof frequencyDistribution.items)[number] }>;
                    }) => {
                      const { active, payload } = props;
                      if (!active || !payload?.length || !payload[0]?.payload) return null;
                      const item = payload[0].payload;
                      return (
                        <div
                          dir="rtl"
                          className="rounded-xl border border-gold-warm/60 bg-white px-3 py-2 text-right shadow-md"
                        >
                          <p className="text-xs font-bold text-midnight">{item.name}</p>
                          <p className="text-[11px] text-ink-deep">
                            {item.value} مشاركة ({item.pct}%)
                          </p>
                        </div>
                      );
                    }}
                  />
                </PieChart>
              </ResponsiveContainer>
            </div>

            <div className="space-y-2">
              {frequencyDistribution.items.map((item) => (
                <div
                  key={item.key}
                  className="flex items-center justify-between rounded-xl border border-parchment-border bg-parchment/35 px-3 py-2"
                >
                  <div className="flex items-center gap-2">
                    <span
                      className="h-3 w-3 shrink-0 rounded-full"
                      style={{ backgroundColor: item.color }}
                    />
                    <span className="text-xs font-bold text-ink-deep">{item.name}</span>
                  </div>
                  <div className="text-left">
                    <span className="text-xs font-extrabold text-midnight">{item.pct}%</span>
                    <span className="mr-1.5 text-[11px] text-ink-muted">({item.value})</span>
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}
      </section>
      {/* Section 5: Deleted Participants & Retention Coordinator KPIs */}
      {(() => {
        const activeRegistered = allUsers.length > 0 ? allUsers.length : allUsersCount;
        const totalDeleted = deletedUsers.length;
        const totalHistorical = activeRegistered + totalDeleted;
        const retentionPct =
          totalHistorical > 0 ? Math.round((activeRegistered / totalHistorical) * 100) : 100;
        const attritionPct = totalHistorical > 0 ? Math.max(0, 100 - retentionPct) : 0;

        let autoCount = 0;
        let manualCount = 0;
        let neverStartedCount = 0;
        let startedThenStoppedCount = 0;
        let highEffortDropOffCount = 0;
        let stayedDaysSum = 0;
        let stayedDaysValid = 0;
        let inactiveDaysSum = 0;
        let totalLostPoints = 0;
        let totalLostTasks = 0;
        let topDeleted: DeletedUserRecord | null = null;
        const delDateCounts = new Map<string, number>();

        for (const rec of deletedUsers) {
          if (rec.reason === 'auto_inactivity') autoCount += 1;
          else manualCount += 1;

          const pts = Math.max(0, rec.totalApprovedPoints || 0);
          const tasks = Math.max(0, rec.approvedTasksCount || 0);
          if (tasks === 0 && pts === 0) {
            neverStartedCount += 1;
          } else {
            startedThenStoppedCount += 1;
            if (pts >= 500 || tasks >= 5) highEffortDropOffCount += 1;
          }

          if (rec.createdAt > 0 && rec.deletedAt >= rec.createdAt) {
            stayedDaysSum += Math.max(0, Math.round((rec.deletedAt - rec.createdAt) / 86_400_000));
            stayedDaysValid += 1;
          }
          inactiveDaysSum += Math.max(0, rec.inactiveDays || 0);
          totalLostPoints += pts;
          totalLostTasks += tasks;

          if (
            !topDeleted ||
            pts > (topDeleted.totalApprovedPoints || 0) ||
            (pts === (topDeleted.totalApprovedPoints || 0) &&
              tasks > (topDeleted.approvedTasksCount || 0))
          ) {
            topDeleted = rec;
          }

          if (rec.deletedAt > 0) {
            const dt = new Date(rec.deletedAt);
            const key = `${String(dt.getDate()).padStart(2, '0')}/${String(dt.getMonth() + 1).padStart(2, '0')}/${dt.getFullYear()}`;
            delDateCounts.set(key, (delDateCounts.get(key) ?? 0) + 1);
          }
        }

        let peakDate = '-';
        let peakDateCount = 0;
        for (const [k, v] of delDateCounts.entries()) {
          if (v > peakDateCount) {
            peakDateCount = v;
            peakDate = k;
          }
        }

        const safeDel = Math.max(totalDeleted, 1);
        const neverStartedPct = totalDeleted > 0 ? Math.round((neverStartedCount / safeDel) * 100) : 0;
        const startedThenStoppedPct = totalDeleted > 0 ? Math.max(0, 100 - neverStartedPct) : 0;
        const avgDaysStayed = stayedDaysValid > 0 ? Math.round(stayedDaysSum / stayedDaysValid) : 0;
        const avgInactiveDays = totalDeleted > 0 ? Math.round(inactiveDaysSum / safeDel) : 0;
        const avgLostPoints = totalDeleted > 0 ? Math.round(totalLostPoints / safeDel) : 0;

        let recommendation =
          'ممتاز! نسبة الاحتفاظ 100% ولا يوجد مشتركين محذوفين حتى الآن — استمر في التشجيع اليومي.';
        if (totalDeleted > 0) {
          if (highEffortDropOffCount > 0) {
            recommendation = `أولوية قصوى للافتقاد: يوجد ${highEffortDropOffCount} مشتركاً حققوا مجهوداً عالياً (≥500 نقطة أو ≥5 مهام) ثم توقفوا — يمكنك التواصل معهم واسترجاع سجلهم بنفس نقاطهم من «سجل المحذوفين».`;
          } else if (neverStartedPct >= 60) {
            recommendation = `نسبة كبيرة من المحذوفين (${neverStartedPct}%) لم يبدأوا أي مهمة — يُنصح بإرسال رسالة ترحيب سريعة وتشجيع على أول مهمة خلال أول 24 ساعة من التسجيل.`;
          } else if (startedThenStoppedCount > 0) {
            recommendation = `يوجد ${startedThenStoppedCount} مشتركاً بدأوا التحدي ثم توقفوا — المتابعة الشخصية في اليوم 3 و 4 قبل الحذف التلقائي ترفع الاستمرار بشكل كبير.`;
          } else {
            recommendation = `نسبة الاستمرار الحالية ${retentionPct}% — المتابعة الدورية لغير المتفاعلين تحافظ على قوة التحدي.`;
          }
        }

        return (
          <section
            data-testid="admin_analytics_deleted_kpis"
            className="space-y-3 rounded-[20px] border border-rose-200/80 bg-white p-4 shadow-2xs"
          >
            <div className="flex flex-wrap items-start justify-between gap-2">
              <div>
                <h3 className="flex items-center gap-1.5 text-sm font-extrabold text-midnight">
                  <UserMinus className="h-4 w-4 text-burgundy" />
                  <span>مؤشرات المحذوفين والاحتفاظ بالتحدي</span>
                </h3>
                <p className="mt-0.5 text-[11px] text-ink-muted">
                  تقييم شامل للمستمرين مقابل المحذوفين لمساعدة مسؤول التحدي في المتابعة والافتقاد
                </p>
              </div>
              <div className="flex items-center gap-1.5">
                <span className="rounded-full bg-status-approvedBg px-2.5 py-0.5 text-[10.5px] font-extrabold text-status-approved">
                  الاحتفاظ {retentionPct}%
                </span>
                <span className="rounded-full bg-rose-100 px-2.5 py-0.5 text-[10.5px] font-extrabold text-rose-700">
                  {totalDeleted} محذوف
                </span>
              </div>
            </div>

            {/* Retention vs Attrition Stacked Bar */}
            <div className="space-y-1.5 rounded-2xl border border-parchment-border bg-parchment/35 p-3">
              <div className="flex items-center justify-between text-[11px] font-bold">
                <span className="text-status-approved">
                  مستمرون: {activeRegistered} ({retentionPct}%)
                </span>
                <span className="text-ink-muted">الإجمالي: {totalHistorical}</span>
                <span className="text-rose-700">
                  محذوفون: {totalDeleted} ({attritionPct}%)
                </span>
              </div>
              <div className="flex h-3 w-full overflow-hidden rounded-full bg-parchment-variant">
                <div
                  className="h-full bg-status-approved transition-all duration-300"
                  style={{ width: `${retentionPct}%` }}
                />
                {attritionPct > 0 && (
                  <div
                    className="h-full bg-burgundy transition-all duration-300"
                    style={{ width: `${attritionPct}%` }}
                  />
                )}
              </div>
            </div>

            {/* 4 Key Coordinator KPI Cards */}
            <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-4">
              <div className="rounded-2xl border border-emerald-200/80 bg-emerald-50/50 p-3">
                <div className="flex items-center justify-between text-[10.5px] font-bold text-emerald-800">
                  <span>نسبة الاحتفاظ</span>
                  <ShieldCheck className="h-3.5 w-3.5 text-status-approved" />
                </div>
                <p className="mt-1 text-xl font-extrabold text-status-approved tabular-nums">
                  {retentionPct}%
                </p>
                <p className="mt-0.5 text-[10px] text-ink-muted">
                  {activeRegistered} من {totalHistorical} مشترك
                </p>
              </div>

              <div className="rounded-2xl border border-rose-200/80 bg-rose-50/50 p-3">
                <div className="flex items-center justify-between text-[10.5px] font-bold text-rose-800">
                  <span>نسبة التسرب</span>
                  <UserMinus className="h-3.5 w-3.5 text-rose-700" />
                </div>
                <p className="mt-1 text-xl font-extrabold text-rose-700 tabular-nums">
                  {attritionPct}%
                </p>
                <p className="mt-0.5 text-[10px] text-ink-muted">
                  تلقائي: {autoCount} • يدوي: {manualCount}
                </p>
              </div>

              <div className="rounded-2xl border border-amber-200/90 bg-amber-50/55 p-3">
                <div className="flex items-center justify-between text-[10.5px] font-bold text-amber-900">
                  <span>بدأوا ثم توقفوا</span>
                  <AlertTriangle className="h-3.5 w-3.5 text-amber-700" />
                </div>
                <p className="mt-1 text-xl font-extrabold text-amber-700 tabular-nums">
                  {startedThenStoppedCount}
                  <span className="mr-1 text-[11px] font-bold">({startedThenStoppedPct}%)</span>
                </p>
                <p className="mt-0.5 text-[10px] text-ink-muted">
                  بمجهود عالٍ: {highEffortDropOffCount} (أولوية استرجاع)
                </p>
              </div>

              <div className="rounded-2xl border border-parchment-border bg-parchment/45 p-3">
                <div className="flex items-center justify-between text-[10.5px] font-bold text-midnight">
                  <span>لم يبدأوا مهمة</span>
                  <Users className="h-3.5 w-3.5 text-midnight" />
                </div>
                <p className="mt-1 text-xl font-extrabold text-midnight tabular-nums">
                  {neverStartedCount}
                  <span className="mr-1 text-[11px] font-bold">({neverStartedPct}%)</span>
                </p>
                <p className="mt-0.5 text-[10px] text-ink-muted">
                  متوسط البقاء: {avgDaysStayed} يوم
                </p>
              </div>
            </div>

            {totalDeleted > 0 && (
              <div className="grid grid-cols-1 gap-2 sm:grid-cols-3">
                <div className="rounded-xl border border-parchment-border bg-parchment/30 px-3 py-2 text-[11px]">
                  <span className="font-bold text-ink-muted">النقاط والمهام المفقودة:</span>
                  <p className="mt-0.5 font-extrabold text-midnight">
                    {totalLostPoints} نقطة ({avgLostPoints} متوسط) • {totalLostTasks} مهمة
                  </p>
                </div>
                <div className="rounded-xl border border-parchment-border bg-parchment/30 px-3 py-2 text-[11px]">
                  <span className="font-bold text-ink-muted">متوسط الخمول • أكثر يوم حذفاً:</span>
                  <p className="mt-0.5 font-extrabold text-midnight">
                    {avgInactiveDays} يوم خمول • {peakDateCount > 0 ? `${peakDate} (${peakDateCount})` : '-'}
                  </p>
                </div>
                <div className="rounded-xl border border-parchment-border bg-parchment/30 px-3 py-2 text-[11px]">
                  <span className="font-bold text-ink-muted">أعلى محذوف نقاطاً (للافتقاد):</span>
                  <p className="mt-0.5 truncate font-extrabold text-burgundy">
                    {topDeleted
                      ? `${topDeleted.fullName} (${topDeleted.totalApprovedPoints} نقطة)`
                      : '-'}
                  </p>
                </div>
              </div>
            )}

            {/* Actionable Coordinator Recommendation */}
            <div className="rounded-xl border border-gold-warm/45 bg-gold-warm/10 px-3 py-2.5 text-[11.5px] leading-relaxed text-midnight">
              <strong className="font-extrabold text-burgundy">توصية لمسؤول التحدي: </strong>
              {recommendation}
            </div>
          </section>
        );
      })()}
    </div>
  );
};
