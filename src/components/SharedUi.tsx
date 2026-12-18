import React, { useState } from 'react';
import {
  AlertCircle,
  BookOpen,
  CheckCircle2,
  Church,
  Clock,
  Flame,
  Heart,
  HelpCircle,
  Hourglass,
  Music,
  Share2,
  ShieldCheck,
  Sparkles,
  Star,
  Users,
  X,
} from 'lucide-react';
import type { ChallengeTask, SubmissionStatus } from '../types';
import { FastCalendar, todayFastDate } from '../lib/fastCalendar';
import type { ToastMessage } from '../hooks/useChallengeApp';

export const TaskIcon: React.FC<{ iconKey: string; className?: string }> = ({
  iconKey,
  className = 'h-6 w-6',
}) => {
  switch (iconKey) {
    case 'book':
      return <BookOpen className={className} />;
    case 'quiz':
      return <HelpCircle className={className} />;
    case 'confession':
      return <ShieldCheck className={className} />;
    case 'church':
      return <Church className={className} />;
    case 'music':
      return <Music className={className} />;
    case 'groups':
      return <Users className={className} />;
    case 'prayer':
      return <Sparkles className={className} />;
    case 'heart':
      return <Heart className={className} />;
    case 'clock':
      return <Clock className={className} />;
    case 'flame':
      return <Flame className={className} />;
    default:
      return <Star className={className} />;
  }
};

export const StatusBadge: React.FC<{ status: SubmissionStatus }> = ({ status }) => {
  if (status === 'approved') {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-status-approvedBg px-2.5 py-1 text-xs font-semibold text-status-approved">
        <CheckCircle2 className="h-3.5 w-3.5" />
        <span>تم الاعتماد ✅</span>
      </span>
    );
  }
  if (status === 'rejected') {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-status-rejectedBg px-2.5 py-1 text-xs font-semibold text-status-rejected">
        <AlertCircle className="h-3.5 w-3.5" />
        <span>مرفوض ❌</span>
      </span>
    );
  }
  return (
    <span className="inline-flex items-center gap-1 rounded-full bg-status-pendingBg px-2.5 py-1 text-xs font-semibold text-status-pending">
      <Hourglass className="h-3.5 w-3.5" />
      <span>قيد المراجعة ⏳</span>
    </span>
  );
};

interface DailyVerseBannerProps {
  verseText: string;
  reference: string;
  encouragement?: string;
  fatherQuote?: string;
  fatherName?: string;
  chapterLabel?: string;
  onShare: (text: string) => void;
}

export const DailyVerseBanner: React.FC<DailyVerseBannerProps> = ({
  verseText,
  reference,
  encouragement = '',
  fatherQuote = '',
  fatherName = '',
  chapterLabel = '',
  onShare,
}) => {
  if (!verseText.trim()) return null;

  const hasPatristic = Boolean(fatherQuote.trim());
  const appUrl =
    typeof window !== 'undefined' && /^https?:\/\//i.test(window.location.origin)
      ? window.location.origin
      : 'https://tariq-almazwad-web.vercel.app';
  const inviteFooter = `🌟 لو حابب تخش معانا التحدي وتشاركنا رحلة صوم الميلاد المجيد، سجّل دلوقتي في تطبيق «تحدي طريق المزود»:\n${appUrl}`;
  const shareBody = hasPatristic
    ? `✨ آية وقول آبائي اليوم\n\n${verseText}\n📖 ${reference}\n\n💬 «${fatherQuote}»\n— ${fatherName}\n\n${inviteFooter}`
    : `✨ آية اليوم — تحدي طريق المزود\n\n${verseText}\n📖 ${reference}${
        encouragement.trim() ? `\n\n${encouragement.trim()}` : ''
      }\n\n${inviteFooter}`;

  return (
    <section className="relative overflow-hidden rounded-[22px] border border-gold-warm/55 bg-gradient-to-b from-white via-[#FFFDF8] to-[#FBF5E8] shadow-sm">
      {/* Subtle liturgical royal top accent bar */}
      <div className="h-1 w-full bg-gradient-to-l from-midnight via-gold-warm to-burgundy" />

      <div className="p-3.5 sm:p-4">
        {/* Header Row */}
        <div className="mb-2 flex items-center justify-between gap-2">
          <div className="flex min-w-0 items-center gap-2">
            <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-gold-warm/15 text-gold-warm">
              <Sparkles className="h-3.5 w-3.5" />
            </span>
            <div className="min-w-0">
              <span className="block text-xs font-extrabold text-midnight">
                آية وقول آبائي لليوم
              </span>
              {chapterLabel.trim() && (
                <span className="block truncate text-[10px] font-semibold text-ink-muted">
                  من ورد اليوم: {chapterLabel}
                </span>
              )}
            </div>
          </div>

          <button
            type="button"
            onClick={() => onShare(shareBody)}
            aria-label="مشاركة الآية والقول الآبائي"
            className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full border border-gold-warm/30 bg-white/80 text-midnight transition hover:bg-parchment-variant active:scale-95"
          >
            <Share2 className="h-4 w-4" />
          </button>
        </div>

        {/* Prominent Bible Verse */}
        <p className="font-amiri text-center text-[19px] sm:text-[21px] font-bold leading-[1.75] text-ink-deep px-1">
          {verseText}
        </p>

        {/* Reference Pill */}
        <div className="mt-2 flex justify-center">
          <span className="inline-flex items-center gap-1.5 rounded-full border border-burgundy/20 bg-burgundy/8 px-3 py-0.5 text-[11px] font-extrabold text-burgundy">
            <BookOpen className="h-3 w-3" />
            <span>{reference}</span>
          </span>
        </div>

        {/* Distinct Harmonious Coptic Father Quote Box */}
        {hasPatristic ? (
          <div className="mt-3 rounded-2xl border border-gold-warm/35 bg-white/85 p-3 shadow-2xs">
            <div className="flex items-stretch gap-2.5">
              <div className="w-1 shrink-0 rounded-full bg-gradient-to-b from-gold-warm to-burgundy/70" />
              <div className="min-w-0 flex-1 space-y-1.5">
                <p className="text-[10px] font-extrabold text-gold-warm">
                  من أقوال آباء الكنيسة القبطية الأرثوذكسية
                </p>
                <p className="text-[13px] font-medium leading-[1.65] text-ink-deep">
                  «{fatherQuote}»
                </p>
                {fatherName.trim() && (
                  <p className="text-left text-[11px] font-extrabold text-midnight">
                    — {fatherName}
                  </p>
                )}
              </div>
            </div>
          </div>
        ) : (
          encouragement.trim() && (
            <div className="mt-2.5 rounded-xl border border-gold-warm/30 bg-white/80 px-3 py-2 text-center text-xs leading-relaxed text-ink-deep">
              {encouragement}
            </div>
          )
        )}
      </div>
    </section>
  );
};

interface TaskSubmissionSheetProps {
  task: ChallengeTask;
  initialNote?: string;
  onDismiss: () => void;
  onConfirmSubmit: (note: string) => void;
}

export const TaskSubmissionSheet: React.FC<TaskSubmissionSheetProps> = ({
  task,
  initialNote = '',
  onDismiss,
  onConfirmSubmit,
}) => {
  const [note, setNote] = useState(initialNote);
  const periodLabel = FastCalendar.periodLabelForTask(task.frequency, todayFastDate());

  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-black/50 backdrop-blur-[2px]"
      onClick={onDismiss}
    >
      <div
        className="w-full max-w-[640px] rounded-t-3xl bg-white px-5 pt-4 pb-8 shadow-2xl animate-slide-up safe-pb"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="mx-auto mb-3 h-1.5 w-12 rounded-full bg-parchment-outline" />
        <div className="mb-3 flex items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 items-center justify-center rounded-2xl bg-midnight/10 text-midnight">
              <TaskIcon iconKey={task.iconKey} className="h-6 w-6" />
            </div>
            <div>
              <h3 className="text-lg font-bold text-ink-deep">{task.title}</h3>
              <p className="text-xs font-semibold text-gold-warm">
                {periodLabel} • +{task.points} نقطة بعد الاعتماد
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onDismiss}
            aria-label="إغلاق"
            className="flex h-9 w-9 items-center justify-center rounded-full text-ink-muted hover:bg-parchment-variant"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {task.description.trim() && (
          <p className="mb-3 text-xs leading-relaxed text-ink-muted">{task.description}</p>
        )}

        <label className="block text-xs font-semibold text-ink-deep mb-1.5">
          ملاحظة قصيرة للخادم (اختياري)
        </label>
        <textarea
          rows={3}
          value={note}
          onChange={(e) => setNote(e.target.value)}
          placeholder="مثال: قرأت إنجيل لوقا الأصحاح الأول"
          className="w-full rounded-xl border border-parchment-outline bg-parchment/40 p-3 text-sm text-ink-deep outline-none transition focus:border-midnight focus:ring-2 focus:ring-midnight/15"
        />

        <div className="mt-3 rounded-xl bg-status-pendingBg px-3 py-2.5 text-xs leading-relaxed text-midnight-dark">
          سيتم إرسال الإنجاز بحالة «قيد المراجعة ⏳» وستُضاف {task.points} نقطة لرصيدك فور اعتماد الخادم.
        </div>

        <button
          type="button"
          onClick={() => onConfirmSubmit(note)}
          className="mt-4 flex h-[52px] w-full items-center justify-center rounded-2xl bg-midnight text-base font-bold text-white shadow-md transition hover:bg-midnight-dark active:scale-[0.99]"
        >
          تأكيد وإرسال الإنجاز (+{task.points} نقطة)
        </button>
      </div>
    </div>
  );
};

export const ToastHost: React.FC<{ toast: ToastMessage | null }> = ({ toast }) => {
  if (!toast) return null;
  return (
    <div className="fixed top-4 inset-x-0 z-[90] flex justify-center px-4 pointer-events-none safe-pt">
      <div
        key={toast.id}
        className="pointer-events-auto max-w-[520px] rounded-2xl border border-gold-warm/60 bg-midnight-dark px-4 py-3 text-center text-sm font-semibold text-white shadow-xl animate-slide-up"
      >
        {toast.text}
      </div>
    </div>
  );
};

interface ConfirmLogoutModalProps {
  userName: string;
  onConfirm: () => void;
  onCancel: () => void;
}

export const ConfirmLogoutModal: React.FC<ConfirmLogoutModalProps> = ({
  userName,
  onConfirm,
  onCancel,
}) => {
  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
      onClick={onCancel}
    >
      <div
        className="w-full max-w-md rounded-3xl bg-white p-5 shadow-2xl animate-slide-up"
        onClick={(e) => e.stopPropagation()}
      >
        <h3 className="text-lg font-bold text-ink-deep">تسجيل الخروج</h3>
        <p className="mt-2 text-sm leading-relaxed text-ink-muted">
          هل تريد تسجيل الخروج من حساب «{userName}»؟ يمكنك تسجيل الدخول مرة أخرى في أي وقت بنفس الاسم والرقم السري.
        </p>
        <div className="mt-5 flex items-center justify-end gap-2">
          <button
            type="button"
            onClick={onCancel}
            className="rounded-xl px-4 py-2.5 text-sm font-semibold text-ink-muted hover:bg-parchment-variant"
          >
            إلغاء
          </button>
          <button
            type="button"
            onClick={onConfirm}
            className="rounded-xl bg-burgundy px-4 py-2.5 text-sm font-bold text-white shadow-sm hover:opacity-95"
          >
            تسجيل الخروج
          </button>
        </div>
      </div>
    </div>
  );
};
