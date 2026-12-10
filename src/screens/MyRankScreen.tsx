import React from 'react';
import {
  Award,
  CheckCircle2,
  Gift,
  Hourglass,
  KeyRound,
  Pencil,
  Phone,
  Sparkles,
  Star,
  Trophy,
  User,
} from 'lucide-react';
import type { LeaderboardEntry, YouthUser } from '../types';
import { FastCalendar } from '../lib/fastCalendar';

interface MyRankScreenProps {
  user: YouthUser;
  rankEntry: LeaderboardEntry | null;
  totalParticipants: number;
  onOpenEditProfile: () => void;
}

export const MyRankScreen: React.FC<MyRankScreenProps> = ({
  user,
  rankEntry,
  totalParticipants,
  onOpenEditProfile,
}) => {
  const totalCount = Math.max(totalParticipants, 1);
  const myRank = rankEntry?.rank ?? totalCount;
  const approvedPoints = rankEntry?.totalApprovedPoints ?? 0;
  const pendingPoints = rankEntry?.pendingPoints ?? 0;
  const bonusPoints = user.bonusPoints;
  const approvedTasksCount = rankEntry?.approvedTasksCount ?? 0;

  const isTop10 = myRank >= 1 && myRank <= FastCalendar.TOP_PRIZE_RANKS && approvedPoints > 0;
  const ranksToTop10 = Math.max(myRank - FastCalendar.TOP_PRIZE_RANKS, 0);

  const badgeHex =
    myRank === 1
      ? '#D4AF37'
      : myRank === 2
        ? '#8C9BA5'
        : myRank === 3
          ? '#B87333'
          : '#C89D4C';

  const fastDay = FastCalendar.currentFastDayIndex();
  const fastProgress = Math.min(Math.max(fastDay / FastCalendar.FAST_DAYS_COUNT, 0.05), 1);

  const ringRadius = 37;
  const ringCircumference = 2 * Math.PI * ringRadius;
  const ringOffset = ringCircumference * (1 - fastProgress);

  return (
    <div className="mx-auto max-w-[640px] space-y-2.5 px-3.5 pt-2.5 pb-20">
      {/* Compact Horizontal Executive Rank Hero Card */}
      <section className="rounded-[22px] bg-gradient-to-br from-midnight via-midnight-dark to-midnight-dark p-3.5 text-white shadow-md">
        <div className="flex items-center gap-3.5">
          {/* Compact Animated Rank Ring (86px) */}
          <div className="relative flex h-[86px] w-[86px] shrink-0 items-center justify-center">
            <svg className="h-full w-full -rotate-90" viewBox="0 0 86 86">
              <circle
                cx="43"
                cy="43"
                r={ringRadius}
                fill="none"
                stroke="rgba(255,255,255,0.14)"
                strokeWidth="6.5"
              />
              <circle
                cx="43"
                cy="43"
                r={ringRadius}
                fill="none"
                stroke={badgeHex}
                strokeWidth="6.5"
                strokeLinecap="round"
                strokeDasharray={ringCircumference}
                strokeDashoffset={ringOffset}
                className="transition-all duration-700 ease-out"
              />
            </svg>
            <div className="absolute inset-0 flex flex-col items-center justify-center">
              {myRank <= 3 ? (
                <Award className="h-3.5 w-3.5" style={{ color: badgeHex }} />
              ) : (
                <Trophy className="h-3.5 w-3.5" style={{ color: badgeHex }} />
              )}
              <span className="text-xl font-extrabold leading-none text-white">#{myRank}</span>
              <span className="mt-0.5 text-[9.5px] font-semibold text-white/75">
                {rankEntry?.isTied ? `مكرر • ` : ''}من {totalCount}
              </span>
            </div>
          </div>

          {/* Right/Start Identity + Status + Quick Edit */}
          <div className="min-w-0 flex-1 space-y-1.5">
            <div className="flex items-center justify-between gap-1.5">
              <span className="inline-flex items-center gap-1 rounded-full border border-gold-bright/40 bg-gold-warm/15 px-2 py-0.5 text-[10px] font-bold text-gold-bright">
                <Sparkles className="h-3 w-3" />
                <span>
                  {FastCalendar.isTrialMode() ? 'الوضع التجريبي 🧪' : 'مركزك الشخصي'}
                </span>
              </span>
              <button
                type="button"
                onClick={onOpenEditProfile}
                data-testid="my_rank_quick_edit_profile_button"
                className="inline-flex items-center gap-1 rounded-full border border-white/25 bg-white/10 px-2.5 py-0.5 text-[10px] font-bold text-gold-bright transition hover:bg-white/20 active:scale-95"
              >
                <Pencil className="h-2.5 w-2.5" />
                <span>تعديل</span>
              </button>
            </div>

            <h2 className="truncate text-base font-extrabold leading-tight text-white">
              {user.fullName}
            </h2>

            {isTop10 ? (
              <div className="inline-flex items-center gap-1 rounded-xl border border-gold-bright/50 bg-burgundy px-2.5 py-1 text-[10.5px] font-bold text-white shadow-2xs">
                <Gift className="h-3.5 w-3.5 shrink-0 text-gold-bright" />
                <span>ضمن أفضل 10 مراكز • مؤهل للجائزة 🎁</span>
              </div>
            ) : (
              <p className="rounded-xl bg-white/10 px-2.5 py-1 text-[10.5px] font-semibold leading-snug text-gold-bright">
                {approvedPoints === 0
                  ? 'سجّل أول مهمة اليوم لتبدأ رحلتك نحو أفضل 10! ✨'
                  : `باقي ${ranksToTop10} مركز لدخول قائمة الجوائز (أفضل 10) 💪`}
              </p>
            )}
          </div>
        </div>
      </section>

      {/* Compact Horizontal 2x2 KPI Stat Cards */}
      <div className="grid grid-cols-2 gap-2">
        <CompactStatCard
          icon={<CheckCircle2 className="h-4 w-4 text-status-approved" />}
          iconBg="bg-status-approved/15"
          value={String(approvedPoints)}
          label="نقاطك المعتمدة"
        />
        <CompactStatCard
          icon={<Hourglass className="h-4 w-4 text-status-pending" />}
          iconBg="bg-status-pending/15"
          value={String(pendingPoints)}
          label="قيد المراجعة ⏳"
        />
        <CompactStatCard
          icon={<Star className="h-4 w-4 text-midnight" />}
          iconBg="bg-midnight/15"
          value={String(approvedTasksCount)}
          label="مهام معتمدة"
        />
        <CompactStatCard
          icon={<Gift className="h-4 w-4 text-burgundy" />}
          iconBg="bg-burgundy/15"
          value={bonusPoints >= 0 ? `+${bonusPoints}` : String(bonusPoints)}
          label="بونص الخادم"
        />
      </div>

      {/* Compact Personal Account & Credentials Card */}
      <section className="space-y-2 rounded-[18px] border border-midnight/15 bg-white p-3 shadow-2xs">
        <div className="flex items-center justify-between gap-2">
          <div className="flex min-w-0 items-center gap-2">
            <div className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-midnight/10 text-midnight">
              <User className="h-3.5 w-3.5" />
            </div>
            <h3 className="truncate text-xs font-extrabold text-midnight">بيانات حسابي الشخصي</h3>
          </div>
          <button
            type="button"
            onClick={onOpenEditProfile}
            data-testid="my_rank_edit_profile_button"
            className="inline-flex h-8 shrink-0 items-center gap-1 rounded-xl bg-midnight px-2.5 text-[11px] font-bold text-white shadow-2xs transition hover:bg-midnight-dark active:scale-95"
          >
            <Pencil className="h-3 w-3 text-gold-bright" />
            <span>تعديل البيانات</span>
          </button>
        </div>

        <div className="divide-y divide-parchment-border rounded-xl border border-parchment-border bg-parchment/35 px-2.5">
          <div className="flex items-center justify-between gap-2 py-1.5 text-[11.5px]">
            <span className="flex items-center gap-1.5 font-semibold text-ink-muted">
              <User className="h-3 w-3 text-gold-warm" />
              <span>الاسم</span>
            </span>
            <span className="truncate font-bold text-ink-deep">{user.fullName}</span>
          </div>
          <div className="flex items-center justify-between gap-2 py-1.5 text-[11.5px]">
            <span className="flex items-center gap-1.5 font-semibold text-ink-muted">
              <Phone className="h-3 w-3 text-gold-warm" />
              <span>رقم الهاتف</span>
            </span>
            <span className="font-bold text-ink-deep" dir="ltr">
              {user.phone?.trim() ? user.phone : 'غير مسجل'}
            </span>
          </div>
          <div className="flex items-center justify-between gap-2 py-1.5 text-[11.5px]">
            <span className="flex items-center gap-1.5 font-semibold text-ink-muted">
              <KeyRound className="h-3 w-3 text-gold-warm" />
              <span>الرقم السري (PIN)</span>
            </span>
            <span className="font-extrabold tracking-[0.25em] text-midnight" dir="ltr">
              ••••
            </span>
          </div>
        </div>
      </section>

      {/* Ultra-Brief Single-Row Spiritual Privacy Note */}
      <section className="rounded-[14px] border border-gold-warm/45 bg-white px-3 py-2 shadow-2xs">
        <p className="text-[11px] leading-snug text-ink-muted">
          <strong className="text-midnight">المنافسة الحقيقية مع نفسك ✨</strong> يظهر مركزك لك فقط
          للتركيز على نموك الروحي، بينما يتابع الخادم لوحة الأبطال لإعلان أفضل 10 في عيد الميلاد.
        </p>
      </section>
    </div>
  );
};

const CompactStatCard: React.FC<{
  icon: React.ReactNode;
  iconBg: string;
  value: string;
  label: string;
}> = ({ icon, iconBg, value, label }) => (
  <div className="flex items-center gap-2.5 rounded-[16px] border border-parchment-border bg-white px-3 py-2.5 shadow-2xs">
    <div className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-xl ${iconBg}`}>
      {icon}
    </div>
    <div className="min-w-0">
      <div className="text-lg font-extrabold leading-none text-ink-deep">{value}</div>
      <div className="mt-1 truncate text-[10.5px] font-semibold text-ink-muted">{label}</div>
    </div>
  </div>
);
