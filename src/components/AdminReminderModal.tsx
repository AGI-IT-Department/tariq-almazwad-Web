import React, { useMemo, useState } from 'react';
import {
  BellRing,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  MessageCircle,
  Send,
  Sparkles,
  Users,
  X,
} from 'lucide-react';
import {
  type AdminReminderBroadcast,
  type AdminReminderScope,
  type ChallengeTask,
  type TaskSubmission,
  type YouthUser,
} from '../types';
import { FastCalendar, formatTimestampArabic, todayFastDate } from '../lib/fastCalendar';
import { openWhatsAppChat } from '../lib/securityAndExport';

interface AdminReminderModalProps {
  allUsers: YouthUser[];
  allTasks: ChallengeTask[];
  allSubmissions: TaskSubmission[];
  lastReminder?: AdminReminderBroadcast | null;
  onSend: (
    scope: AdminReminderScope,
    targetUserIds: string[],
    title: string,
    message: string
  ) => Promise<boolean>;
  onClose: () => void;
}

type MissingFilterMode = 'any_missing' | 'zero_sent';

interface MissingYouthInfo {
  user: YouthUser;
  missingDailyCount: number;
  totalDailyCount: number;
  missingWeeklyCount: number;
  totalWeeklyCount: number;
}

const DEFAULT_TITLES: Record<AdminReminderScope, string> = {
  daily: 'تذكير لطيف بمهام اليوم ✨',
  weekly: 'تذكير لطيف بالمهام الأسبوعية ⛪',
  both: 'وحشتنا مشاركتك في طريق المزود 💛',
};

const DEFAULT_MESSAGES: Record<AdminReminderScope, string> = {
  daily:
    'سلام ونعمة يا بطل ✨ وحشتنا مشاركتك اليوم في «تحدي طريق المزود»! ما تنساش تسجّل مهامك اليومية قبل نهاية اليوم — كل خطوة صغيرة تقربك للمزود 💛',
  weekly:
    'سلام ونعمة ✨ تذكير لطيف بمهام الأسبوع الحالي في «تحدي طريق المزود» (القداس، تسبحة كيهك، الاجتماع، قراءة كتاب تجسد الكلمة والمسابقة). ربنا يبارك جهادك ويفرح قلبك! ⛪💛',
  both:
    'سلام ونعمة يا بطل ✨ مفتقدين وجودك معنا في «تحدي طريق المزود»! لسه قدامك فرصة تسجّل مهامك اليومية والأسبوعية وتكمل رحلتك للمزود بفرح 💛🌟',
};

const QUICK_PRESETS: Array<{ label: string; title: string; message: string }> = [
  {
    label: 'تشجيع لطيف 💛',
    title: 'رسالة تشجيع من خدام التحدي 💛',
    message:
      'سلام ونعمة يا بطل 💛 ربنا يفرح قلبك ويقويك! ما تنساش تسجّل إنجازاتك الروحية النهارده في «طريق المزود» — فخورين بجهادك!',
  },
  {
    label: 'تذكير مسائي 🌙',
    title: 'تذكير مسائي قبل نهاية اليوم 🌙',
    message:
      'مساء الخير والنعمة 🌙 قبل ما اليوم يخلص، خُد دقيقتين وسجّل مهامك اليومية في «تحدي طريق المزود» علشان تحافظ على استمراريتك الروحية ✨',
  },
  {
    label: 'تحفيز أسبوعي ⛪',
    title: 'تذكير بالمهام الأسبوعية ⛪',
    message:
      'سلام ونعمة ⛪ فاضل وقت قليل على نهاية الأسبوع! شجّع نفسك وكمّل مهامك الأسبوعية (القداس، تسبحة كيهك، كتاب تجسد الكلمة والمسابقة) — ربنا معاك! 🌟',
  },
];

export const AdminReminderModal: React.FC<AdminReminderModalProps> = ({
  allUsers,
  allTasks,
  allSubmissions,
  lastReminder,
  onSend,
  onClose,
}) => {
  const [scope, setScope] = useState<AdminReminderScope>('daily');
  const [filterMode, setFilterMode] = useState<MissingFilterMode>('any_missing');
  const [title, setTitle] = useState<string>(DEFAULT_TITLES.daily);
  const [message, setMessage] = useState<string>(DEFAULT_MESSAGES.daily);
  const [hasCustomMessage, setHasCustomMessage] = useState(false);
  const [showRecipients, setShowRecipients] = useState(false);
  const [sending, setSending] = useState(false);

  const today = useMemo(() => todayFastDate(), []);
  const dailyPeriodKey = useMemo(() => FastCalendar.periodKeyForTask('daily', today), [today]);
  const weeklyPeriodKey = useMemo(() => FastCalendar.periodKeyForTask('weekly', today), [today]);

  const activeDailyTasks = useMemo(
    () => allTasks.filter((t) => t.isActive && t.frequency === 'daily'),
    [allTasks]
  );
  const activeWeeklyTasks = useMemo(
    () => allTasks.filter((t) => t.isActive && t.frequency === 'weekly'),
    [allTasks]
  );

  const youthMissingMap = useMemo<MissingYouthInfo[]>(() => {
    const dailySubmittedByUser = new Map<string, Set<string>>();
    const weeklySubmittedByUser = new Map<string, Set<string>>();
    const activeDailyIds = new Set(activeDailyTasks.map((t) => t.id));
    const activeWeeklyIds = new Set(activeWeeklyTasks.map((t) => t.id));

    allSubmissions.forEach((s) => {
      if (s.status === 'rejected' || (s.periodKey || '').startsWith('BONUS_')) return;
      if (activeDailyIds.has(s.taskId) && s.periodKey === dailyPeriodKey) {
        const set = dailySubmittedByUser.get(s.userId) ?? new Set<string>();
        set.add(s.taskId);
        dailySubmittedByUser.set(s.userId, set);
      } else if (activeWeeklyIds.has(s.taskId) && s.periodKey === weeklyPeriodKey) {
        const set = weeklySubmittedByUser.get(s.userId) ?? new Set<string>();
        set.add(s.taskId);
        weeklySubmittedByUser.set(s.userId, set);
      }
    });

    return allUsers
      .map((user) => {
        const doneDaily = dailySubmittedByUser.get(user.id)?.size ?? 0;
        const doneWeekly = weeklySubmittedByUser.get(user.id)?.size ?? 0;
        return {
          user,
          missingDailyCount: Math.max(activeDailyTasks.length - doneDaily, 0),
          totalDailyCount: activeDailyTasks.length,
          missingWeeklyCount: Math.max(activeWeeklyTasks.length - doneWeekly, 0),
          totalWeeklyCount: activeWeeklyTasks.length,
        };
      })
      .sort((a, b) => a.user.fullName.localeCompare(b.user.fullName, 'ar'));
  }, [allUsers, activeDailyTasks, activeWeeklyTasks, allSubmissions, dailyPeriodKey, weeklyPeriodKey]);

  const computeTargetsForScope = (
    targetScope: AdminReminderScope,
    mode: MissingFilterMode
  ): MissingYouthInfo[] => {
    return youthMissingMap.filter((info) => {
      const dailyMissed =
        info.totalDailyCount > 0 &&
        (mode === 'zero_sent'
          ? info.missingDailyCount === info.totalDailyCount
          : info.missingDailyCount > 0);
      const weeklyMissed =
        info.totalWeeklyCount > 0 &&
        (mode === 'zero_sent'
          ? info.missingWeeklyCount === info.totalWeeklyCount
          : info.missingWeeklyCount > 0);

      if (targetScope === 'daily') return dailyMissed;
      if (targetScope === 'weekly') return weeklyMissed;
      return dailyMissed || weeklyMissed;
    });
  };

  const dailyTargets = useMemo(
    () => computeTargetsForScope('daily', filterMode),
    [youthMissingMap, filterMode]
  );
  const weeklyTargets = useMemo(
    () => computeTargetsForScope('weekly', filterMode),
    [youthMissingMap, filterMode]
  );
  const bothTargets = useMemo(
    () => computeTargetsForScope('both', filterMode),
    [youthMissingMap, filterMode]
  );

  const activeTargets =
    scope === 'daily' ? dailyTargets : scope === 'weekly' ? weeklyTargets : bothTargets;

  const handleScopeChange = (nextScope: AdminReminderScope) => {
    setScope(nextScope);
    if (!hasCustomMessage) {
      setTitle(DEFAULT_TITLES[nextScope]);
      setMessage(DEFAULT_MESSAGES[nextScope]);
    }
  };

  const handleSend = async () => {
    if (sending || activeTargets.length === 0) return;
    setSending(true);
    const ok = await onSend(
      scope,
      activeTargets.map((t) => t.user.id),
      title,
      message
    );
    setSending(false);
    if (ok) onClose();
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4"
      onClick={onClose}
    >
      <div
        className="max-h-[90dvh] w-full max-w-[490px] overflow-y-auto rounded-[24px] border border-gold-warm/50 bg-white p-5 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-start justify-between gap-2 pb-3 border-b border-parchment-border">
          <div className="flex items-center gap-2.5">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-midnight text-gold-bright">
              <BellRing className="h-5 w-5" />
            </div>
            <div>
              <h3 className="text-base font-bold text-midnight">تذكير مباشر للشباب المتأخرين</h3>
              <p className="text-[11px] text-ink-muted">
                يصل التذكير فوراً كإشعار ورسالة تشجيعية لكل من لم يُرسل مهامه
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="إغلاق"
            className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-ink-muted hover:bg-parchment-variant"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="mt-3.5 space-y-3.5">
          {/* Last Sent Notice */}
          {lastReminder && (
            <div className="flex items-center justify-between gap-2 rounded-xl bg-parchment/80 px-3 py-2 text-[11px] text-ink-muted">
              <span>
                آخر تذكير أُرسل لـ <strong className="text-midnight">{lastReminder.targetUserIds.length}</strong> شاب
              </span>
              <span>{formatTimestampArabic(lastReminder.sentAt)}</span>
            </div>
          )}

          {/* Step 1: Choose Scope */}
          <div className="space-y-1.5">
            <label className="text-xs font-bold text-midnight">1. اختر المهام المراد التذكير بها:</label>
            <div className="grid grid-cols-3 gap-1.5">
              {(
                [
                  ['daily', 'اليومية', dailyTargets.length],
                  ['weekly', 'الأسبوعية', weeklyTargets.length],
                  ['both', 'اليومية + الأسبوعية', bothTargets.length],
                ] as Array<[AdminReminderScope, string, number]>
              ).map(([sc, label, count]) => {
                const active = scope === sc;
                return (
                  <button
                    key={sc}
                    type="button"
                    onClick={() => handleScopeChange(sc)}
                    className={`flex flex-col items-center justify-center rounded-xl border px-2 py-2.5 text-center transition ${
                      active
                        ? 'border-midnight bg-midnight text-white shadow-xs'
                        : 'border-parchment-outline bg-white text-ink-deep hover:bg-parchment/60'
                    }`}
                  >
                    <span className="text-[11px] font-bold leading-tight">{label}</span>
                    <span
                      className={`mt-1 rounded-full px-2 py-0.5 text-[10px] font-extrabold ${
                        active ? 'bg-gold-warm text-midnight-dark' : 'bg-parchment text-midnight'
                      }`}
                    >
                      {count} شاب
                    </span>
                  </button>
                );
              })}
            </div>
          </div>

          {/* Sub-filter: Incomplete vs Zero sent */}
          <div className="grid grid-cols-2 gap-1.5 rounded-xl bg-parchment p-1">
            <button
              type="button"
              onClick={() => setFilterMode('any_missing')}
              className={`h-8 rounded-lg text-[11px] font-bold transition ${
                filterMode === 'any_missing'
                  ? 'bg-white text-midnight shadow-2xs'
                  : 'text-ink-muted hover:text-midnight'
              }`}
            >
              من لديه مهام ناقصة
            </button>
            <button
              type="button"
              onClick={() => setFilterMode('zero_sent')}
              className={`h-8 rounded-lg text-[11px] font-bold transition ${
                filterMode === 'zero_sent'
                  ? 'bg-white text-midnight shadow-2xs'
                  : 'text-ink-muted hover:text-midnight'
              }`}
            >
              لم يرسل أي مهمة بعد
            </button>
          </div>

          {/* Step 2: Encouraging Presets + Editable Message */}
          <div className="space-y-2">
            <div className="flex items-center justify-between gap-2">
              <label className="text-xs font-bold text-midnight">2. رسالة التذكير المشجعة:</label>
              <Sparkles className="h-3.5 w-3.5 text-gold-warm" />
            </div>

            <div className="flex flex-wrap gap-1.5">
              {QUICK_PRESETS.map((preset) => (
                <button
                  key={preset.label}
                  type="button"
                  onClick={() => {
                    setTitle(preset.title);
                    setMessage(preset.message);
                    setHasCustomMessage(true);
                  }}
                  className="rounded-full border border-gold-warm/60 bg-gold-warm/10 px-2.5 py-1 text-[11px] font-bold text-midnight transition hover:bg-gold-warm/25"
                >
                  {preset.label}
                </button>
              ))}
            </div>

            <input
              type="text"
              value={title}
              onChange={(e) => {
                setTitle(e.target.value);
                setHasCustomMessage(true);
              }}
              placeholder="عنوان التذكير..."
              className="h-10 w-full rounded-xl border border-parchment-outline px-3 text-xs font-bold text-ink-deep outline-none focus:border-midnight"
            />
            <textarea
              rows={3}
              value={message}
              onChange={(e) => {
                setMessage(e.target.value);
                setHasCustomMessage(true);
              }}
              placeholder="اكتب رسالة تشجيعية لطيفة..."
              className="w-full rounded-xl border border-parchment-outline p-3 text-xs leading-relaxed text-ink-deep outline-none focus:border-midnight"
            />
          </div>

          {/* Step 3: Collapsible Preview of Target Youth */}
          <div className="overflow-hidden rounded-xl border border-parchment-border bg-parchment/35">
            <button
              type="button"
              onClick={() => setShowRecipients((v) => !v)}
              className="flex min-h-[44px] w-full items-center justify-between gap-2 px-3 py-2 text-right"
            >
              <div className="flex items-center gap-2">
                <Users className="h-4 w-4 text-midnight" />
                <span className="text-xs font-bold text-midnight">
                  {activeTargets.length === 0
                    ? 'رائع! جميع الشباب أتموا هذه المهام 🎉'
                    : `المستهدفون بالتذكير (${activeTargets.length} شاب)`}
                </span>
              </div>
              {activeTargets.length > 0 &&
                (showRecipients ? (
                  <ChevronUp className="h-4 w-4 text-ink-muted" />
                ) : (
                  <ChevronDown className="h-4 w-4 text-ink-muted" />
                ))}
            </button>

            {showRecipients && activeTargets.length > 0 && (
              <div className="max-h-44 space-y-1 overflow-y-auto border-t border-parchment-border bg-white p-2">
                {activeTargets.map((info) => {
                  const badge =
                    scope === 'daily'
                      ? info.missingDailyCount === info.totalDailyCount
                        ? 'لم يرسل اليوم'
                        : `ناقص ${info.missingDailyCount}/${info.totalDailyCount}`
                      : scope === 'weekly'
                        ? info.missingWeeklyCount === info.totalWeeklyCount
                          ? 'لم يرسل الأسبوع'
                          : `ناقص ${info.missingWeeklyCount}/${info.totalWeeklyCount}`
                        : `يومي -${info.missingDailyCount} • أسبوعي -${info.missingWeeklyCount}`;
                  return (
                    <div
                      key={info.user.id}
                      className="flex items-center justify-between gap-2 rounded-lg px-2 py-1.5 hover:bg-parchment/50"
                    >
                      <span className="min-w-0 flex-1 truncate text-xs font-bold text-ink-deep">
                        {info.user.fullName}
                      </span>
                      <span className="shrink-0 rounded-full bg-gold-warm/20 px-2 py-0.5 text-[10px] font-bold text-midnight">
                        {badge}
                      </span>
                      {info.user.phone.trim() && (
                        <button
                          type="button"
                          onClick={() =>
                            openWhatsAppChat(
                              info.user.phone,
                              `سلام ونعمة يا ${info.user.fullName} ✨\n${message}`
                            )
                          }
                          title="إرسال عبر واتساب أيضاً"
                          className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-whatsapp/15 text-whatsapp hover:bg-whatsapp/25"
                        >
                          <MessageCircle className="h-3.5 w-3.5" />
                        </button>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          {/* Primary Send Button */}
          {activeTargets.length === 0 ? (
            <div className="flex items-center justify-center gap-2 rounded-xl bg-status-approved/15 py-3 text-xs font-bold text-status-approved">
              <CheckCircle2 className="h-4 w-4" />
              <span>الجميع ملتزم حالياً — لا يوجد متأخرون في هذا القسم!</span>
            </div>
          ) : (
            <button
              type="button"
              disabled={sending || !message.trim()}
              onClick={handleSend}
              className="flex h-12 w-full items-center justify-center gap-2 rounded-2xl bg-midnight text-sm font-bold text-white shadow transition hover:bg-midnight-dark active:scale-[0.99] disabled:opacity-50"
            >
              <Send className="h-4 w-4 text-gold-bright" />
              <span>
                {sending
                  ? 'جاري إرسال التذكير...'
                  : `إرسال تذكير مباشر الآن إلى (${activeTargets.length}) شاب`}
              </span>
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
