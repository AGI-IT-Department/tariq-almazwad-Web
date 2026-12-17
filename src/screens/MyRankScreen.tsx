import React, { useMemo, useState } from 'react';
import {
  Award,
  Calendar,
  Check,
  CheckCircle2,
  Copy,
  Gift,
  Hourglass,
  KeyRound,
  Link2,
  Loader2,
  Pencil,
  Phone,
  Share2,
  Sparkles,
  Star,
  Trophy,
  User,
  Users,
} from 'lucide-react';
import type { LeaderboardEntry, TaskSubmission, YouthUser } from '../types';
import { FastCalendar, todayFastDate, toIsoString } from '../lib/fastCalendar';
import {
  REFERRAL_BONUS_POINTS,
  REFERRAL_REQUIRED_ACTIVE_DAYS,
  type UserReferralSummary,
  buildReferralWhatsAppMessage,
  defaultJoinDateForUser,
  findUserByReferralCode,
  normalizeReferralDigits,
} from '../lib/referral';
import { shareOrCopyText } from '../lib/securityAndExport';

interface MyRankScreenProps {
  user: YouthUser;
  rankEntry: LeaderboardEntry | null;
  totalParticipants: number;
  allUsers: YouthUser[];
  allSubmissions: TaskSubmission[];
  referralSummary: UserReferralSummary | null;
  initialReferralCode?: string;
  onLinkReferralCode: (
    code: string,
    joinDateIso: string
  ) => Promise<{ ok: boolean; message: string }>;
  onOpenEditProfile: () => void;
  onFeedback: (msg: string) => void;
}

export const MyRankScreen: React.FC<MyRankScreenProps> = ({
  user,
  rankEntry,
  totalParticipants,
  allUsers,
  allSubmissions,
  referralSummary,
  initialReferralCode = '',
  onLinkReferralCode,
  onOpenEditProfile,
  onFeedback,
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

  const [copiedCode, setCopiedCode] = useState(false);
  const [showLinkForm, setShowLinkForm] = useState(Boolean(initialReferralCode));
  const [friendCodeInput, setFriendCodeInput] = useState(initialReferralCode);
  const defaultJoinIso = useMemo(
    () => defaultJoinDateForUser(user, allSubmissions),
    [user, allSubmissions]
  );
  const [joinDateInput, setJoinDateInput] = useState(defaultJoinIso);
  const [isLinking, setIsLinking] = useState(false);
  const [linkError, setLinkError] = useState('');

  const myShareCode = referralSummary?.myCode ?? '';
  const cleanFriendCode = normalizeReferralDigits(friendCodeInput);
  const previewReferrer = useMemo(() => {
    if (cleanFriendCode.length !== 5) return null;
    const found = findUserByReferralCode(cleanFriendCode, allUsers);
    if (!found || found.id === user.id) return null;
    return found;
  }, [cleanFriendCode, allUsers, user.id]);

  const handleCopyCode = async () => {
    if (!myShareCode) return;
    try {
      await navigator.clipboard.writeText(myShareCode);
    } catch {
      // fallback via shareOrCopyText
      await shareOrCopyText(myShareCode, 'كود الدعوة');
    }
    setCopiedCode(true);
    onFeedback(`تم نسخ رقم الدعوة الخاص بك: ${myShareCode} 📋`);
    window.setTimeout(() => setCopiedCode(false), 2200);
  };

  const handleShareWhatsApp = () => {
    if (!myShareCode) return;
    const baseUrl =
      typeof window !== 'undefined' && window.location.origin.startsWith('http')
        ? window.location.origin
        : 'https://tariq-almazwad-web.vercel.app';
    const text = buildReferralWhatsAppMessage(user.fullName, myShareCode, baseUrl);
    const waUrl = `https://wa.me/?text=${encodeURIComponent(text)}`;
    window.open(waUrl, '_blank', 'noopener,noreferrer');
  };

  const handleSubmitLinkReferral = async (e: React.FormEvent) => {
    e.preventDefault();
    if (isLinking) return;
    setLinkError('');
    setIsLinking(true);
    const res = await onLinkReferralCode(friendCodeInput, joinDateInput);
    setIsLinking(false);
    if (res.ok) {
      setFriendCodeInput('');
      setShowLinkForm(false);
    } else {
      setLinkError(res.message);
    }
  };

  const todayIso = toIsoString(todayFastDate());

  return (
    <div className="mx-auto max-w-[640px] space-y-2.5 px-3.5 pt-2.5 pb-24">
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

      {/* Share & Referral Bonus Card (+150 auto bonus after 7 active days) */}
      {referralSummary && (
        <section
          data-testid="my_rank_referral_card"
          className="space-y-2.5 rounded-[20px] border-2 border-gold-warm/55 bg-gradient-to-br from-white via-parchment/40 to-gold-warm/10 p-3.5 shadow-sm"
        >
          <div className="flex items-center justify-between gap-2">
            <div className="flex min-w-0 items-center gap-2">
              <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-xl bg-midnight text-gold-bright shadow-2xs">
                <Gift className="h-4 w-4" />
              </div>
              <div className="min-w-0">
                <h3 className="truncate text-[13px] font-extrabold text-midnight">
                  شارك التحدي واكسب +{REFERRAL_BONUS_POINTS} نقطة 🎁
                </h3>
                <p className="text-[10.5px] leading-snug text-ink-muted">
                  كل مشترك جديد يتفاعل {REFERRAL_REQUIRED_ACTIVE_DAYS} أيام (حتى لو غير متواصلة) = +{REFERRAL_BONUS_POINTS} تلقائياً
                </p>
              </div>
            </div>
            {referralSummary.totalEarnedReferralBonus > 0 && (
              <span className="shrink-0 rounded-full bg-status-approvedBg px-2.5 py-0.5 text-[11px] font-extrabold text-status-approved">
                +{referralSummary.totalEarnedReferralBonus} ن
              </span>
            )}
          </div>

          {/* Personal Share Code Box + Copy & WhatsApp Share */}
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-2xl border border-gold-warm/60 bg-midnight px-3 py-2.5 text-white">
            <div className="min-w-0">
              <div className="text-[10px] font-semibold text-gold-bright/90">
                رقم الدعوة (الشير) الخاص بك
              </div>
              <div
                dir="ltr"
                data-testid="my_referral_code_value"
                className="text-right font-mono text-xl font-black tracking-[0.22em] text-gold-bright"
              >
                {myShareCode}
              </div>
            </div>

            <div className="flex items-center gap-1.5">
              <button
                type="button"
                data-testid="copy_my_referral_code_button"
                onClick={handleCopyCode}
                className="inline-flex h-9 items-center gap-1 rounded-xl border border-gold-bright/45 bg-white/10 px-2.5 text-[11px] font-bold text-white transition hover:bg-white/20 active:scale-95"
              >
                {copiedCode ? (
                  <Check className="h-3.5 w-3.5 text-gold-bright" />
                ) : (
                  <Copy className="h-3.5 w-3.5 text-gold-bright" />
                )}
                <span>{copiedCode ? 'تم النسخ' : 'نسخ الرقم'}</span>
              </button>

              <button
                type="button"
                data-testid="share_referral_whatsapp_button"
                onClick={handleShareWhatsApp}
                className="inline-flex h-9 items-center gap-1 rounded-xl bg-whatsapp px-3 text-[11px] font-extrabold text-white shadow-2xs transition hover:opacity-95 active:scale-95"
              >
                <Share2 className="h-3.5 w-3.5" />
                <span>شير واتساب</span>
              </button>
            </div>
          </div>

          {/* Invited Friends Progress List */}
          {referralSummary.invitedFriends.length > 0 && (
            <div className="space-y-1.5 rounded-xl border border-parchment-border bg-white/90 p-2.5">
              <div className="flex items-center justify-between text-[11px] font-extrabold text-midnight">
                <span className="inline-flex items-center gap-1">
                  <Users className="h-3.5 w-3.5 text-gold-warm" />
                  <span>المشتركون بكودك ({referralSummary.totalInvitedCount})</span>
                </span>
                <span className="text-[10.5px] font-bold text-status-approved">
                  مكتمل: {referralSummary.completedInvitesCount}
                </span>
              </div>

              <div className="space-y-1.5">
                {referralSummary.invitedFriends.map((friend) => {
                  const pct = Math.min(
                    100,
                    Math.round((friend.activeDaysCount / friend.requiredDays) * 100)
                  );
                  return (
                    <div
                      key={friend.link.submissionId}
                      className="rounded-xl border border-parchment-border/80 bg-parchment/30 px-2.5 py-1.5"
                    >
                      <div className="flex items-center justify-between gap-2 text-[11.5px]">
                        <div className="min-w-0">
                          <span className="block truncate font-bold text-ink-deep">
                            {friend.inviteeName}
                          </span>
                          <span className="text-[10px] text-ink-muted">
                            دخول: {friend.joinDateIso}
                          </span>
                        </div>
                        {friend.bonusAwarded ? (
                          <span className="shrink-0 rounded-full bg-status-approvedBg px-2 py-0.5 text-[10px] font-extrabold text-status-approved">
                            ✅ +{REFERRAL_BONUS_POINTS} أُضيفت
                          </span>
                        ) : friend.bonusRejectedByAdmin ? (
                          <span className="shrink-0 rounded-full bg-status-rejectedBg px-2 py-0.5 text-[10px] font-bold text-status-rejected">
                            مرفوض من الإدارة
                          </span>
                        ) : (
                          <span className="shrink-0 rounded-full bg-status-pendingBg px-2 py-0.5 text-[10px] font-extrabold text-status-pending">
                            {friend.activeDaysCount}/{friend.requiredDays} أيام نشاط
                          </span>
                        )}
                      </div>
                      <div className="mt-1.5 h-1.5 w-full overflow-hidden rounded-full bg-parchment-outline/40">
                        <div
                          className={`h-full rounded-full transition-all duration-500 ${
                            friend.bonusAwarded ? 'bg-status-approved' : 'bg-gold-warm'
                          }`}
                          style={{ width: `${pct}%` }}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          {/* Enter Referrer Code (for participants who joined via someone else) */}
          {referralSummary.referredBy ? (
            <div
              data-testid="my_referred_by_badge"
              className="rounded-xl border border-status-approved/35 bg-status-approvedBg/70 px-3 py-2 text-[11px]"
            >
              <div className="flex flex-wrap items-center justify-between gap-1">
                <span className="font-extrabold text-status-approved">
                  ✅ مسجّل بدعوة من: {referralSummary.referredBy.referrerName} (#
                  {referralSummary.referredBy.referrerCode})
                </span>
                <span className="rounded-full bg-white px-2 py-0.5 text-[10px] font-extrabold text-midnight">
                  نشاطك: {referralSummary.referredBy.myActiveDaysCount}/
                  {REFERRAL_REQUIRED_ACTIVE_DAYS} أيام
                </span>
              </div>
              <p className="mt-0.5 text-[10.5px] text-ink-muted">
                تاريخ الدخول: {referralSummary.referredBy.joinDateIso}
                {referralSummary.referredBy.bonusAwardedToReferrer
                  ? ` • تم إضافة +${REFERRAL_BONUS_POINTS} نقطة بونص لصديقك تلقائياً 🎉`
                  : ` • عند إكمالك ${REFERRAL_REQUIRED_ACTIVE_DAYS} أيام مهام (حتى لو غير متواصلة) يُضاف له +${REFERRAL_BONUS_POINTS} نقطة تلقائياً`}
              </p>
            </div>
          ) : (
            <div className="rounded-xl border border-midnight/15 bg-white p-2.5">
              {!showLinkForm ? (
                <button
                  type="button"
                  data-testid="open_link_referrer_form_button"
                  onClick={() => setShowLinkForm(true)}
                  className="flex w-full items-center justify-between gap-2 text-right text-[11.5px] font-bold text-midnight transition hover:opacity-85"
                >
                  <span className="inline-flex items-center gap-1.5">
                    <Link2 className="h-4 w-4 text-gold-warm" />
                    <span>هل اشتركت عن طريق صديق؟ أدخل كود دعوته وتاريخ دخولك</span>
                  </span>
                  <span className="shrink-0 rounded-lg bg-midnight/10 px-2 py-0.5 text-[10.5px] font-extrabold text-midnight">
                    إدخال الكود
                  </span>
                </button>
              ) : (
                <form onSubmit={handleSubmitLinkReferral} className="space-y-2">
                  <div className="flex items-center justify-between">
                    <span className="inline-flex items-center gap-1.5 text-[11.5px] font-extrabold text-midnight">
                      <Link2 className="h-3.5 w-3.5 text-gold-warm" />
                      <span>ربط كود الشخص الذي دعاك</span>
                    </span>
                    <button
                      type="button"
                      onClick={() => {
                        setShowLinkForm(false);
                        setLinkError('');
                      }}
                      className="text-[10.5px] font-bold text-ink-muted hover:text-ink-deep"
                    >
                      إلغاء
                    </button>
                  </div>

                  <div className="grid grid-cols-2 gap-2">
                    <div>
                      <label className="mb-0.5 block text-[10.5px] font-bold text-ink-muted">
                        كود الدعوة (5 أرقام) *
                      </label>
                      <input
                        type="text"
                        inputMode="numeric"
                        dir="ltr"
                        maxLength={5}
                        data-testid="link_referrer_code_input"
                        value={friendCodeInput}
                        onChange={(e) => {
                          setLinkError('');
                          setFriendCodeInput(normalizeReferralDigits(e.target.value).slice(0, 5));
                        }}
                        placeholder="مثال: 47382"
                        required
                        className="h-9 w-full rounded-xl border border-parchment-outline bg-parchment/30 px-2.5 text-center font-mono text-sm font-extrabold tracking-widest text-midnight outline-none focus:border-midnight focus:bg-white"
                      />
                    </div>
                    <div>
                      <label className="mb-0.5 block text-[10.5px] font-bold text-ink-muted">
                        <span className="inline-flex items-center gap-1">
                          <Calendar className="h-3 w-3 text-gold-warm" />
                          <span>تاريخ دخولك التحدي *</span>
                        </span>
                      </label>
                      <input
                        type="date"
                        dir="ltr"
                        max={todayIso}
                        data-testid="link_referrer_date_input"
                        value={joinDateInput}
                        onChange={(e) => {
                          setLinkError('');
                          setJoinDateInput(e.target.value);
                        }}
                        required
                        className="h-9 w-full rounded-xl border border-parchment-outline bg-parchment/30 px-2 text-xs font-bold text-ink-deep outline-none focus:border-midnight focus:bg-white"
                      />
                    </div>
                  </div>

                  {cleanFriendCode.length === 5 && (
                    <p
                      className={`text-[11px] font-bold ${
                        previewReferrer ? 'text-status-approved' : 'text-status-pending'
                      }`}
                    >
                      {previewReferrer
                        ? `✅ صاحب الكود: ${previewReferrer.fullName}`
                        : '⚠️ كود غير مطابق لأي مشترك آخر'}
                    </p>
                  )}

                  {linkError && (
                    <p className="text-[11px] font-bold text-status-rejected">{linkError}</p>
                  )}

                  <button
                    type="submit"
                    disabled={isLinking || cleanFriendCode.length !== 5}
                    data-testid="submit_link_referrer_button"
                    className="flex h-9 w-full items-center justify-center gap-1.5 rounded-xl bg-midnight text-xs font-bold text-white transition hover:bg-midnight-dark disabled:opacity-55"
                  >
                    {isLinking ? (
                      <Loader2 className="h-4 w-4 animate-spin text-gold-bright" />
                    ) : (
                      <>
                        <CheckCircle2 className="h-4 w-4 text-gold-bright" />
                        <span>حفظ وربط كود الدعوة</span>
                      </>
                    )}
                  </button>
                </form>
              )}
            </div>
          )}
        </section>
      )}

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
