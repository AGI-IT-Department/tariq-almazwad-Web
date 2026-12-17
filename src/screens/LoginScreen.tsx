import React, { useState } from 'react';
import {
  ArrowLeft,
  BookOpen,
  Eye,
  EyeOff,
  Gift,
  HelpCircle,
  Loader2,
  Lock,
  Phone,
  ShieldCheck,
  Sparkles,
  Star,
  User,
} from 'lucide-react';
import { APP_ASSETS } from '../lib/assets';

import { findUserByReferralCode, normalizeReferralDigits } from '../lib/referral';
import type { YouthUser } from '../types';

interface LoginScreenProps {
  isSyncing: boolean;
  isSupabaseLive: boolean;
  initialReferralCode?: string;
  allUsers?: YouthUser[];
  onLoginOrRegister: (
    fullName: string,
    pin: string,
    phone: string,
    referralCode?: string
  ) => void;
  onOpenAdmin: () => void;
}

const STARS = [
  { left: '9%', top: '16%', size: 4, alt: false },
  { left: '88%', top: '18%', size: 4, alt: true },
  { left: '24%', top: '56%', size: 3, alt: false },
  { left: '76%', top: '48%', size: 4, alt: true },
  { left: '52%', top: '10%', size: 4, alt: false },
];

export const LoginScreen: React.FC<LoginScreenProps> = ({
  isSyncing,
  isSupabaseLive,
  initialReferralCode = '',
  allUsers = [],
  onLoginOrRegister,
  onOpenAdmin,
}) => {
  const [fullName, setFullName] = useState('');
  const [pin, setPin] = useState('');
  const [phone, setPhone] = useState('');
  const [referralCode, setReferralCode] = useState(initialReferralCode);
  const [showPin, setShowPin] = useState(false);

  const cleanRefCode = normalizeReferralDigits(referralCode);
  const matchedReferrer =
    cleanRefCode.length === 5 && allUsers.length > 0
      ? findUserByReferralCode(cleanRefCode, allUsers)
      : null;

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onLoginOrRegister(fullName, pin, phone, cleanRefCode);
  };

  return (
    <div className="flex min-h-[100dvh] flex-col bg-parchment pb-4">
      {/* Compact Starry Bethlehem Hero Header */}
      <div className="relative overflow-hidden bg-gradient-to-b from-midnight-dark via-midnight to-midnight-dark text-white safe-pt">
        <div className="pointer-events-none absolute inset-0 overflow-hidden" aria-hidden="true">
          {STARS.map((s, idx) => (
            <span
              key={idx}
              className={`absolute rounded-full bg-gold-bright ${
                s.alt ? 'animate-twinkle-alt' : 'animate-twinkle'
              }`}
              style={{
                left: s.left,
                top: s.top,
                width: s.size,
                height: s.size,
              }}
            />
          ))}
        </div>

        <div className="relative mx-auto max-w-[520px] px-4 pt-2.5 pb-7">
          {/* Top Bar: Church Meeting Pill + Admin Entry */}
          <div className="flex items-center justify-between gap-2">
            <div className="flex min-w-0 items-center gap-1.5 rounded-full border border-gold-warm/60 bg-white/95 py-0.5 pr-1 pl-2.5 shadow-sm">
              <img
                src={APP_ASSETS.churchLogo}
                onError={(e) => {
                  e.currentTarget.onerror = null;
                  e.currentTarget.src = APP_ASSETS.churchLogoFallback;
                }}
                alt="شعار أسرة أبو سيفين للشباب الخريجين"
                className="h-6 w-6 shrink-0 rounded-full bg-white object-contain"
              />
              <span className="truncate text-[10.5px] font-extrabold text-midnight-dark">
                أسرة أبو سيفين بالشارقة
              </span>
            </div>

            <button
              type="button"
              data-testid="login_admin_button"
              onClick={onOpenAdmin}
              className="inline-flex h-7 shrink-0 items-center gap-1 rounded-full border border-gold-bright/45 bg-white/10 px-2.5 text-[11px] font-bold text-gold-bright backdrop-blur-xs transition hover:bg-white/20"
            >
              <ShieldCheck className="h-3.5 w-3.5" />
              <span>دخول الخدام</span>
            </button>
          </div>

          {/* Compact Horizontal Emblem + Calligraphic Title */}
          <div className="mt-2.5 flex items-center justify-center gap-3">
            <div className="relative flex h-16 w-16 shrink-0 items-center justify-center">
              <div
                className="animate-halo absolute inset-0 rounded-full"
                style={{
                  background:
                    'radial-gradient(circle, rgba(229,191,112,0.5) 0%, rgba(200,157,76,0.18) 54%, transparent 74%)',
                }}
              />
              <img
                src={APP_ASSETS.challengeLogo}
                onError={(e) => {
                  e.currentTarget.onerror = null;
                  e.currentTarget.src = APP_ASSETS.challengeLogoFallback;
                }}
                alt="شعار تحدي طريق المزود صوم الميلاد 2026"
                className="relative h-[58px] w-[58px] rounded-full object-contain drop-shadow-md"
              />
            </div>

            <div className="min-w-0 text-right">
              <h1 className="font-amiri text-[24px] font-bold leading-tight text-gold-bright">
                تحدي طريق المزود
              </h1>
              <p className="mt-0.5 text-[11px] font-medium text-white/90">
                صوم الميلاد المجيد • 30 نوفمبر — 5 يناير
              </p>
            </div>
          </div>

          {/* 3 Ultra-Compact Single-Line Stat Pills */}
          <div className="mt-2.5 grid grid-cols-3 gap-1.5">
            <HeroStatPill
              icon={<Sparkles className="h-3 w-3 text-gold-bright" />}
              label="37 يوماً صوم"
            />
            <HeroStatPill
              icon={<Star className="h-3 w-3 text-gold-bright" />}
              label="10 مهام روحية"
            />
            <HeroStatPill
              icon={<Gift className="h-3 w-3 text-gold-bright" />}
              label="جوائز لأول 10"
            />
          </div>
        </div>
      </div>

      {/* Overlapping Compact Login Card + Concise Info */}
      <div className="relative z-10 mx-auto -mt-4 flex w-full max-w-[520px] flex-1 flex-col justify-between gap-2.5 px-4">
        <div className="space-y-2.5">
          <form
            onSubmit={handleSubmit}
            className="space-y-2 rounded-[20px] border border-gold-warm/35 bg-white p-3.5 shadow-md sm:p-4"
          >
            <div className="flex items-center justify-between gap-2">
              <h2 className="text-[15px] font-extrabold text-midnight">
                تسجيل الدخول أو اشتراك جديد
              </h2>
              {isSupabaseLive && (
                <span className="shrink-0 rounded-full bg-status-approvedBg px-2 py-0.5 text-[10px] font-bold text-status-approved">
                  متصل
                </span>
              )}
            </div>

            <div>
              <label className="mb-0.5 block text-[11.5px] font-bold text-ink-deep">
                الاسم بالكامل *
              </label>
              <div className="relative">
                <User className="pointer-events-none absolute right-3 top-1/2 h-4 w-4 -translate-y-1/2 text-midnight/60" />
                <input
                  type="text"
                  data-testid="login_fullname_input"
                  value={fullName}
                  onChange={(e) => setFullName(e.target.value)}
                  placeholder="مثال: بيشوي مجدي"
                  required
                  className="h-9.5 w-full rounded-xl border border-parchment-outline bg-parchment/30 pr-9 pl-3 text-sm text-ink-deep outline-none transition focus:border-midnight focus:bg-white focus:ring-2 focus:ring-midnight/15"
                />
              </div>
            </div>

            {/* PIN & Phone Side-by-Side to Eliminate Scrolling */}
            <div className="grid grid-cols-[1fr_1.35fr] gap-2">
              <div>
                <label className="mb-0.5 block truncate text-[11.5px] font-bold text-ink-deep">
                  الرقم السري (4 أرقام) *
                </label>
                <div className="relative">
                  <Lock className="pointer-events-none absolute right-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-midnight/60" />
                  <input
                    type={showPin ? 'text' : 'password'}
                    inputMode="numeric"
                    maxLength={4}
                    data-testid="login_pin_input"
                    value={pin}
                    onChange={(e) => setPin(e.target.value.replace(/\D/g, '').slice(0, 4))}
                    placeholder="••••"
                    required
                    className="h-9.5 w-full rounded-xl border border-parchment-outline bg-parchment/30 pr-8 pl-8 text-sm tracking-widest text-ink-deep outline-none transition focus:border-midnight focus:bg-white focus:ring-2 focus:ring-midnight/15"
                  />
                  <button
                    type="button"
                    onClick={() => setShowPin((v) => !v)}
                    aria-label={showPin ? 'إخفاء الرقم السري' : 'إظهار الرقم السري'}
                    className="absolute left-1 top-1/2 flex h-7 w-7 -translate-y-1/2 items-center justify-center rounded-lg text-ink-muted hover:bg-parchment"
                  >
                    {showPin ? <EyeOff className="h-3.5 w-3.5" /> : <Eye className="h-3.5 w-3.5" />}
                  </button>
                </div>
              </div>

              <div>
                <label className="mb-0.5 block truncate text-[11.5px] font-bold text-ink-deep">
                  الموبايل <span className="font-medium text-ink-muted">(للجديد)</span>
                </label>
                <div className="relative">
                  <Phone className="pointer-events-none absolute right-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-midnight/60" />
                  <input
                    type="tel"
                    dir="ltr"
                    value={phone}
                    onChange={(e) => setPhone(e.target.value)}
                    placeholder="0501234567"
                    data-testid="login_phone_input"
                    className="h-9.5 w-full rounded-xl border border-parchment-outline bg-parchment/30 pr-8 pl-2.5 text-right text-sm text-ink-deep outline-none transition focus:border-midnight focus:bg-white focus:ring-2 focus:ring-midnight/15"
                  />
                </div>
              </div>
            </div>

            {/* Compact Optional Referral Code Input (for invited participants) */}
            <div className="rounded-xl border border-gold-warm/40 bg-gold-warm/8 px-2.5 py-1.5">
              <div className="flex items-center gap-2">
                <div className="flex min-w-0 flex-1 items-center gap-1.5">
                  <Gift className="h-3.5 w-3.5 shrink-0 text-gold-warm" />
                  <span className="truncate text-[11px] font-bold text-midnight">
                    كود الدعوة <span className="font-medium text-ink-muted">(اختياري لو جئت عن طريق صديق)</span>
                  </span>
                </div>
                <input
                  type="text"
                  inputMode="numeric"
                  dir="ltr"
                  maxLength={5}
                  data-testid="login_referral_code_input"
                  value={referralCode}
                  onChange={(e) => setReferralCode(normalizeReferralDigits(e.target.value).slice(0, 5))}
                  placeholder="5 أرقام"
                  className="h-8 w-24 shrink-0 rounded-lg border border-gold-warm/50 bg-white px-2 text-center text-xs font-extrabold tracking-widest text-midnight outline-none focus:border-midnight"
                />
              </div>
              {cleanRefCode.length === 5 && allUsers.length > 0 && (
                <p
                  className={`mt-1 text-[10.5px] font-bold ${
                    matchedReferrer ? 'text-status-approved' : 'text-status-pending'
                  }`}
                >
                  {matchedReferrer
                    ? `✅ بدعوة من: ${matchedReferrer.fullName} (يُضاف له +150 نقطة بعد 7 أيام نشاط)`
                    : '⚠️ رقم كود الدعوة غير مسجل — تأكد من الرقم أو اتركه فارغاً'}
                </p>
              )}
            </div>

            <button
              type="submit"
              disabled={isSyncing}
              data-testid="login_submit_button"
              className="flex h-10.5 w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-l from-midnight-dark to-midnight text-sm font-bold text-white shadow-sm transition hover:opacity-95 active:scale-[0.99] disabled:opacity-65"
            >
              {isSyncing ? (
                <Loader2 className="h-5 w-5 animate-spin text-gold-bright" />
              ) : (
                <>
                  <span>دخول إلى تحدي طريق المزود</span>
                  <ArrowLeft className="h-4 w-4 text-gold-bright" />
                </>
              )}
            </button>
          </form>

          {/* Compact 2-Line Challenge Info Card */}
          <div className="space-y-1.5 rounded-2xl border border-gold-warm/30 bg-white/85 px-3 py-2 text-[11px] leading-snug text-ink-muted">
            <div className="flex items-start gap-1.5">
              <BookOpen className="mt-0.5 h-3.5 w-3.5 shrink-0 text-gold-warm" />
              <span>
                قراءة إنجيل لوقا يومياً وكتاب «في تجسد الكلمة» + مسابقة أسبوعية ومهام روحية لجمع النقاط.
              </span>
            </div>
            <div className="flex items-start gap-1.5">
              <HelpCircle className="mt-0.5 h-3.5 w-3.5 shrink-0 text-midnight/65" />
              <span>
                نسيت الرقم السري؟ تواصل مع خدام التحدي لإعادة تعيينه من لوحة التحكم.
              </span>
            </div>
          </div>
        </div>

        {/* Nativity Verse Footer */}
        <p className="font-amiri text-center text-[13.5px] font-semibold text-midnight/80">
          «المجد لله في الأعالي، وعلى الأرض السلام، وبالناس المسرة»
        </p>
      </div>
    </div>
  );
};

const HeroStatPill: React.FC<{
  icon: React.ReactNode;
  label: string;
}> = ({ icon, label }) => (
  <div className="flex items-center justify-center gap-1 rounded-lg border border-gold-warm/40 bg-white/10 px-1.5 py-1 backdrop-blur-xs">
    {icon}
    <span className="truncate text-[10.5px] font-bold text-white">{label}</span>
  </div>
);
