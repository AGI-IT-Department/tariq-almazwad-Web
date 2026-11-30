import React, { useEffect, useState } from 'react';
import {
  Anchor,
  BookOpen,
  CheckCircle2,
  Clock,
  Crown,
  Droplets,
  Eye,
  Feather,
  Flame,
  Flower2,
  Gift,
  HandHeart,
  Handshake,
  Heart,
  HeartHandshake,
  Hourglass,
  Leaf,
  Lightbulb,
  Minus,
  Plus,
  RotateCcw,
  Scale,
  ShieldCheck,
  Smile,
  Sparkles,
  Sun,
  Sunrise,
  Users,
} from 'lucide-react';
import type { WeeklySyllabusItem } from '../lib/weeklySyllabus';
import {
  FASTING_WEEKLY_PLAN,
  formatMetaniasCountAr,
  getFastingWeeklyTarget,
  getJesusPrayerWeeklyTarget,
  getMetaniasWeeklyTarget,
  JESUS_PRAYER_WEEKLY_PLAN,
  METANIAS_WEEKLY_PLAN,
  type JesusPrayerIconKey,
  type JesusPrayerItem,
} from '../lib/spiritualGuides';

const ICON_TONE_CLASSES: Record<JesusPrayerIconKey, string> = {
  feather: 'bg-midnight/10 text-midnight',
  prayer: 'bg-gold-warm/18 text-gold-warm',
  sunrise: 'bg-status-pendingBg text-gold-warm',
  droplet: 'bg-burgundy/12 text-burgundy',
  book: 'bg-midnight/10 text-midnight',
  sparkles: 'bg-gold-warm/18 text-gold-warm',
  hourglass: 'bg-midnight/10 text-midnight',
  gift: 'bg-status-approved/15 text-status-approved',
  anchor: 'bg-midnight/10 text-midnight',
  lightbulb: 'bg-gold-warm/18 text-gold-warm',
  humility: 'bg-burgundy/12 text-burgundy',
  scale: 'bg-status-approved/15 text-status-approved',
  shield: 'bg-midnight/10 text-midnight',
  heart: 'bg-burgundy/12 text-burgundy',
  users: 'bg-status-approved/15 text-status-approved',
  smile: 'bg-gold-warm/18 text-gold-warm',
  peace: 'bg-midnight/10 text-midnight',
  patience: 'bg-gold-warm/18 text-gold-warm',
  kindness: 'bg-status-approved/15 text-status-approved',
  sun: 'bg-gold-warm/18 text-gold-warm',
  flame: 'bg-burgundy/12 text-burgundy',
  leaf: 'bg-status-approved/15 text-status-approved',
  eye: 'bg-midnight/10 text-midnight',
  crown: 'bg-gold-warm/18 text-gold-warm',
};

const JesusPrayerIcon: React.FC<{ iconKey: JesusPrayerIconKey; className?: string }> = ({
  iconKey,
  className = 'h-4 w-4',
}) => {
  switch (iconKey) {
    case 'feather':
      return <Feather className={className} />;
    case 'prayer':
      return <HandHeart className={className} />;
    case 'sunrise':
      return <Sunrise className={className} />;
    case 'droplet':
      return <Droplets className={className} />;
    case 'book':
      return <BookOpen className={className} />;
    case 'sparkles':
      return <Sparkles className={className} />;
    case 'hourglass':
      return <Hourglass className={className} />;
    case 'gift':
      return <Gift className={className} />;
    case 'anchor':
      return <Anchor className={className} />;
    case 'lightbulb':
      return <Lightbulb className={className} />;
    case 'humility':
      return <HeartHandshake className={className} />;
    case 'scale':
      return <Scale className={className} />;
    case 'shield':
      return <ShieldCheck className={className} />;
    case 'heart':
      return <Heart className={className} />;
    case 'users':
      return <Users className={className} />;
    case 'smile':
      return <Smile className={className} />;
    case 'peace':
      return <Flower2 className={className} />;
    case 'patience':
      return <Clock className={className} />;
    case 'kindness':
      return <Handshake className={className} />;
    case 'sun':
      return <Sun className={className} />;
    case 'flame':
      return <Flame className={className} />;
    case 'leaf':
      return <Leaf className={className} />;
    case 'eye':
      return <Eye className={className} />;
    case 'crown':
      return <Crown className={className} />;
  }
};

export const MetaniasWeeklyPanel: React.FC<{
  activeWeek: WeeklySyllabusItem;
}> = ({ activeWeek }) => {
  const fastingTarget = getFastingWeeklyTarget(activeWeek.weekNumber);
  const metaniasTarget = getMetaniasWeeklyTarget(activeWeek.weekNumber);

  return (
    <div
      onClick={(e) => e.stopPropagation()}
      className="space-y-3 rounded-2xl border border-gold-warm/45 bg-white p-3"
    >
      {/* 1. Abstinence Fasting Weekly Progression */}
      <div className="space-y-2">
        <div className="flex flex-wrap items-center justify-between gap-1.5">
          <span className="inline-flex items-center gap-1.5 text-xs font-extrabold text-midnight">
            <Clock className="h-4 w-4 text-gold-warm" />
            <span>
              الصوم الانقطاعي ({activeWeek.titleAr}): على الأقل حتى {fastingTarget.fullTimeAr}
            </span>
          </span>
          <span className="rounded-full bg-midnight/10 px-2 py-0.5 text-[10px] font-bold text-midnight">
            +1 ساعة كل أسبوع
          </span>
        </div>

        <div className="grid grid-cols-5 gap-1.5">
          {FASTING_WEEKLY_PLAN.map((step) => {
            const isCurrent = step.weekNumber === activeWeek.weekNumber;
            return (
              <div
                key={step.weekNumber}
                className={`rounded-xl border px-1 py-1.5 text-center transition ${
                  isCurrent
                    ? 'border-midnight bg-midnight text-white shadow-xs'
                    : 'border-parchment-outline bg-parchment/50 text-ink-muted'
                }`}
              >
                <span
                  className={`block text-[9px] font-bold ${
                    isCurrent ? 'text-gold-bright' : 'text-ink-muted'
                  }`}
                >
                  {step.shortLabelAr}
                </span>
                <span
                  className={`block text-[11px] font-extrabold ${
                    isCurrent ? 'text-white' : 'text-ink-deep'
                  }`}
                >
                  {step.shortTimeAr}
                </span>
              </div>
            );
          })}
        </div>
      </div>

      <div className="h-px bg-parchment-outline/70" />

      {/* 2. Metanias Weekly Progression */}
      <div className="space-y-2">
        <div className="flex flex-wrap items-center justify-between gap-1.5">
          <span className="inline-flex items-center gap-1.5 text-xs font-extrabold text-midnight">
            <Flame className="h-4 w-4 text-burgundy" />
            <span>
              الميطانيات ({activeWeek.titleAr}): على الأقل {formatMetaniasCountAr(metaniasTarget)} يومياً
            </span>
          </span>
          <span className="rounded-full bg-burgundy/10 px-2 py-0.5 text-[10px] font-bold text-burgundy">
            +5 كل أسبوع
          </span>
        </div>

        <div className="grid grid-cols-5 gap-1.5">
          {METANIAS_WEEKLY_PLAN.map((step) => {
            const isCurrent = step.weekNumber === activeWeek.weekNumber;
            return (
              <div
                key={step.weekNumber}
                className={`rounded-xl border px-1.5 py-1.5 text-center transition ${
                  isCurrent
                    ? 'border-burgundy bg-burgundy text-white shadow-xs'
                    : 'border-parchment-outline bg-parchment/50 text-ink-muted'
                }`}
              >
                <span
                  className={`block text-[9px] font-bold ${
                    isCurrent ? 'text-gold-bright' : 'text-ink-muted'
                  }`}
                >
                  {step.shortLabelAr}
                </span>
                <span
                  className={`block text-xs font-extrabold ${
                    isCurrent ? 'text-white' : 'text-ink-deep'
                  }`}
                >
                  {step.targetCount}
                </span>
              </div>
            );
          })}
        </div>
      </div>

      <p className="text-[11px] leading-relaxed text-ink-muted">
        التدرّج الأسبوعي: نبدأ في الأسبوع الأول بصوم انقطاعي على الأقل حتى 9 صباحاً (+1 ساعة كل أسبوع حتى 1 ظهراً) مع 5 مطانيات يومياً (+5 كل أسبوع حتى 25 مطانية) — ويصلك تنبيه يومي بها تلقائياً.
      </p>
    </div>
  );
};

export function getStoredJesusPrayerCount(userId: string, todayKey: string): number {
  try {
    const raw = localStorage.getItem(`tariq_jesus_prayer_counter_${userId}_${todayKey}`);
    const parsed = raw ? Number.parseInt(raw, 10) : 0;
    return Number.isFinite(parsed) && parsed > 0 ? parsed : 0;
  } catch {
    return 0;
  }
}

export const JesusPrayerDailyPanel: React.FC<{
  activeWeek: WeeklySyllabusItem;
  dailyPrayers: JesusPrayerItem[];
  userId: string;
  todayKey: string;
}> = ({ activeWeek, dailyPrayers, userId, todayKey }) => {
  const target = getJesusPrayerWeeklyTarget(activeWeek.weekNumber);
  const storageKey = `tariq_jesus_prayer_counter_${userId}_${todayKey}`;

  const [count, setCount] = useState<number>(() => getStoredJesusPrayerCount(userId, todayKey));

  useEffect(() => {
    setCount(getStoredJesusPrayerCount(userId, todayKey));
  }, [userId, todayKey]);

  const persistCount = (next: number) => {
    const clamped = Math.max(0, Math.min(9999, next));
    setCount(clamped);
    try {
      localStorage.setItem(storageKey, String(clamped));
    } catch {
      // ignore storage quota errors
    }
  };

  const handleIncrement = () => {
    persistCount(count + 1);
    if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
      navigator.vibrate(12);
    }
  };

  const progressRatio = Math.min(1, target > 0 ? count / target : 0);
  const isGoalReached = count >= target;
  const remaining = Math.max(0, target - count);
  const formattedCount = String(count).padStart(2, '0');

  return (
    <div onClick={(e) => e.stopPropagation()} className="space-y-2.5">
      {/* Weekly Target Card */}
      <div className="space-y-2.5 rounded-2xl border border-burgundy/25 bg-white p-3">
        <div className="flex flex-wrap items-center justify-between gap-1.5">
          <span className="inline-flex items-center gap-1.5 text-xs font-extrabold text-midnight">
            <Heart className="h-4 w-4 text-burgundy" />
            <span>
              هدف {activeWeek.titleAr}: على الأقل {target} مرة يومياً
            </span>
          </span>
          <span className="rounded-full bg-gold-warm/20 px-2 py-0.5 text-[10px] font-bold text-midnight">
            +25 كل أسبوع
          </span>
        </div>

        {/* 5-week progression grid */}
        <div className="grid grid-cols-5 gap-1.5">
          {JESUS_PRAYER_WEEKLY_PLAN.map((step) => {
            const isCurrent = step.weekNumber === activeWeek.weekNumber;
            return (
              <div
                key={step.weekNumber}
                className={`rounded-xl border px-1 py-1.5 text-center transition ${
                  isCurrent
                    ? 'border-burgundy bg-burgundy text-white shadow-xs'
                    : 'border-parchment-outline bg-parchment/50 text-ink-muted'
                }`}
              >
                <span
                  className={`block text-[9px] font-bold ${
                    isCurrent ? 'text-gold-bright' : 'text-ink-muted'
                  }`}
                >
                  {step.shortLabelAr}
                </span>
                <span
                  className={`block text-xs font-extrabold ${
                    isCurrent ? 'text-white' : 'text-ink-deep'
                  }`}
                >
                  {step.targetCount}
                </span>
              </div>
            );
          })}
        </div>
      </div>

      {/* Interactive Digital Tap Counter (مسبحة / عدّاد صلاة يسوع) */}
      <div
        data-testid="jesus_prayer_counter_card"
        className={`space-y-2.5 rounded-2xl border-2 p-3 shadow-xs transition ${
          isGoalReached
            ? 'border-status-approved/65 bg-gradient-to-b from-[#F0FBF6] to-white'
            : 'border-midnight/25 bg-gradient-to-b from-midnight to-midnight-dark text-white'
        }`}
      >
        <div className="flex items-center justify-between gap-2">
          <span
            className={`inline-flex items-center gap-1.5 text-xs font-extrabold ${
              isGoalReached ? 'text-status-approved' : 'text-gold-bright'
            }`}
          >
            {isGoalReached ? (
              <CheckCircle2 className="h-4 w-4" />
            ) : (
              <Sparkles className="h-4 w-4" />
            )}
            <span>عدّاد صلاة يسوع اليومي</span>
          </span>
          <span
            className={`rounded-full px-2.5 py-0.5 text-[10px] font-extrabold ${
              isGoalReached
                ? 'bg-status-approved text-white'
                : 'bg-white/12 text-gold-bright'
            }`}
          >
            {isGoalReached ? 'أتممت هدف اليوم! ✨' : `متبقي ${remaining} مرة`}
          </span>
        </div>

        {/* Digital Timer-Style Readout + Controls */}
        <div className="flex items-center justify-between gap-2.5">
          <button
            type="button"
            data-testid="jesus_prayer_decrement_button"
            disabled={count === 0}
            onClick={() => persistCount(count - 1)}
            aria-label="إنقاص مرة"
            className={`flex h-12 w-12 shrink-0 items-center justify-center rounded-xl border transition active:scale-95 disabled:opacity-35 ${
              isGoalReached
                ? 'border-status-approved/30 bg-white text-midnight hover:bg-parchment/60'
                : 'border-white/20 bg-white/10 text-white hover:bg-white/20'
            }`}
          >
            <Minus className="h-4 w-4" />
          </button>

          <div
            data-testid="jesus_prayer_counter_value"
            dir="ltr"
            className={`flex flex-1 items-baseline justify-center gap-1.5 rounded-2xl border px-3 py-2 font-mono tabular-nums ${
              isGoalReached
                ? 'border-status-approved/35 bg-white text-status-approved'
                : 'border-gold-bright/35 bg-black/25 text-gold-bright'
            }`}
          >
            <span className="text-3xl font-extrabold tracking-wider">{formattedCount}</span>
            <span
              className={`text-sm font-bold ${
                isGoalReached ? 'text-ink-muted' : 'text-white/70'
              }`}
            >
              / {target}
            </span>
          </div>

          <button
            type="button"
            data-testid="jesus_prayer_reset_button"
            disabled={count === 0}
            onClick={() => persistCount(0)}
            aria-label="تصفير العداد"
            className={`flex h-12 w-12 shrink-0 items-center justify-center rounded-xl border transition active:scale-95 disabled:opacity-35 ${
              isGoalReached
                ? 'border-status-approved/30 bg-white text-midnight hover:bg-parchment/60'
                : 'border-white/20 bg-white/10 text-white hover:bg-white/20'
            }`}
          >
            <RotateCcw className="h-4 w-4" />
          </button>
        </div>

        {/* Progress Bar */}
        <div
          className={`h-2 w-full overflow-hidden rounded-full ${
            isGoalReached ? 'bg-status-approved/15' : 'bg-white/15'
          }`}
        >
          <div
            className={`h-full rounded-full transition-all duration-200 ${
              isGoalReached ? 'bg-status-approved' : 'bg-gold-warm'
            }`}
            style={{ width: `${Math.round(progressRatio * 100)}%` }}
          />
        </div>

        {/* Big Primary +1 Tap Button */}
        <button
          type="button"
          data-testid="jesus_prayer_increment_button"
          onClick={handleIncrement}
          className={`flex h-[52px] w-full items-center justify-center gap-2 rounded-xl text-sm font-extrabold shadow-sm transition active:scale-[0.97] ${
            isGoalReached
              ? 'bg-status-approved text-white hover:opacity-95'
              : 'bg-gold-warm text-midnight-dark hover:bg-gold-bright'
          }`}
        >
          <Plus className="h-5 w-5 stroke-[2.75]" />
          <span>اضغط مع كل صلاة (+1)</span>
        </button>
      </div>

      {/* Daily 10 Rotating Jesus Prayer Petitions with Expressive Icons */}
      <div className="space-y-2 rounded-2xl border border-gold-warm/45 bg-gradient-to-b from-[#FFFDF8] to-white p-3">
        <div className="flex flex-wrap items-center justify-between gap-1.5">
          <span className="inline-flex items-center gap-1.5 text-xs font-extrabold text-midnight">
            <Sparkles className="h-3.5 w-3.5 text-gold-warm" />
            <span>صلوات مساعدة لليوم</span>
          </span>
          <span className="rounded-full bg-midnight/10 px-2 py-0.5 text-[10px] font-bold text-midnight">
            {dailyPrayers.length} صلوات تتجدد يومياً
          </span>
        </div>

        <div className="rounded-xl border border-burgundy/20 bg-burgundy/8 px-3 py-1.5 text-center">
          <p className="font-amiri text-base font-bold text-burgundy">
            «يا ربي يسوع المسيح...»
          </p>
          <p className="text-[10px] font-semibold text-ink-muted">
            ردّدها مع أي من الصلوات التالية بتركيز وخشوع خلال يومك
          </p>
        </div>

        <div className="space-y-1.5">
          {dailyPrayers.map((prayer, index) => (
            <div
              key={prayer.id}
              className="flex items-center gap-2.5 rounded-xl border border-parchment-outline/75 bg-white px-2.5 py-2 shadow-2xs"
            >
              <span
                className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-full ${ICON_TONE_CLASSES[prayer.iconKey]}`}
              >
                <JesusPrayerIcon iconKey={prayer.iconKey} className="h-3.5 w-3.5" />
              </span>
              <p className="min-w-0 flex-1 text-xs font-semibold leading-snug text-ink-deep">
                {prayer.text}
              </p>
              <span className="shrink-0 rounded-full bg-parchment-variant px-1.5 py-0.5 text-[10px] font-bold text-ink-muted">
                {index + 1}
              </span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
