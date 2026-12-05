import React, { useMemo, useState } from 'react';
import {
  BellRing,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  MessageCircle,
  Send,
  SkipForward,
  Smartphone,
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
import { resolvePersonalizedReminderMessage } from '../lib/readingPlan';
import { normalizeWhatsAppPhone, openWhatsAppChat } from '../lib/securityAndExport';

interface AdminReminderModalProps {
  allUsers: YouthUser[];
  allTasks: ChallengeTask[];
  allSubmissions: TaskSubmission[];
  lastReminder?: AdminReminderBroadcast | null;
  onSend: (
    scope: AdminReminderScope,
    targetUserIds: string[],
    title: string,
    message: string,
    includeMissingTasks?: boolean
  ) => Promise<boolean>;
  onClose: () => void;
}

type MissingFilterMode = 'any_missing' | 'zero_sent';
type WhatsAppItemStatus = 'pending' | 'sent' | 'no_whatsapp';

interface MissingYouthInfo {
  user: YouthUser;
  normalizedPhone: string | null;
  missingDailyCount: number;
  totalDailyCount: number;
  missingDailyTitles: string[];
  missingWeeklyCount: number;
  totalWeeklyCount: number;
  missingWeeklyTitles: string[];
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

const MISSING_BY_NAME_TITLES: Record<AdminReminderScope, string> = {
  daily: 'باقي لك مهام بسيطة اليوم ✨',
  weekly: 'باقي لك مهام أسبوعية بسيطة ⛪',
  both: 'باقي لك مهام بسيطة في طريق المزود ✨',
};

const MISSING_BY_NAME_MESSAGES: Record<AdminReminderScope, string> = {
  daily:
    'سلام ونعمة يا {الاسم} ✨ فخورين بمجهودك في «تحدي طريق المزود»!\nباقي لك النهارده بس:\n{المهام_الناقصة}\nشد حيلك وكمّلهم قبل نهاية اليوم — ربنا يفرح قلبك 💛',
  weekly:
    'سلام ونعمة يا {الاسم} ⛪ فخورين بجهادك في «تحدي طريق المزود»!\nباقي لك هذا الأسبوع بس:\n{المهام_الناقصة}\nشجّع نفسك وكمّلهم قبل نهاية الأسبوع — ربنا معاك 💛',
  both:
    'سلام ونعمة يا {الاسم} ✨ وحشتنا تكملتك في «تحدي طريق المزود»!\nباقي لك دلوقتي:\n{المهام_الناقصة}\nكمّل الباقي وسجّله على التطبيق — كل خطوة تقربك للمزود 💛',
};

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
  const [includeMissingTasks, setIncludeMissingTasks] = useState(false);
  const [missingPresetActive, setMissingPresetActive] = useState(false);
  const [sendInApp, setSendInApp] = useState(true);
  const [sendWhatsApp, setSendWhatsApp] = useState(true);
  const [showRecipients, setShowRecipients] = useState(false);
  const [sending, setSending] = useState(false);

  // Post-broadcast Personal WhatsApp sequential queue state
  const [waQueueTargets, setWaQueueTargets] = useState<MissingYouthInfo[] | null>(null);
  const [waSentToApp, setWaSentToApp] = useState(false);
  const [waAppOnlyCount, setWaAppOnlyCount] = useState(0);
  const [waTotalAppSent, setWaTotalAppSent] = useState(0);
  const [waSnapshotMessage, setWaSnapshotMessage] = useState('');
  const [waSnapshotScope, setWaSnapshotScope] = useState<AdminReminderScope>('daily');
  const [waSnapshotIncludeMissing, setWaSnapshotIncludeMissing] = useState(false);
  const [waStatuses, setWaStatuses] = useState<Record<string, WhatsAppItemStatus>>({});

  const today = useMemo(() => todayFastDate(), []);
  const dailyPeriodKey = useMemo(() => FastCalendar.periodKeyForTask('daily', today), [today]);
  const weeklyPeriodKey = useMemo(() => FastCalendar.periodKeyForTask('weekly', today), [today]);

  const activeDailyTasks = useMemo(
    () =>
      allTasks
        .filter(
          (t) =>
            t.isActive &&
            t.frequency === 'daily' &&
            !FastCalendar.isTaskLiturgicallySuspended(t, today)
        )
        .sort((a, b) => a.sortOrder - b.sortOrder),
    [allTasks, today]
  );
  const activeWeeklyTasks = useMemo(
    () =>
      allTasks
        .filter((t) => t.isActive && t.frequency === 'weekly')
        .sort((a, b) => a.sortOrder - b.sortOrder),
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
        const doneDailySet = dailySubmittedByUser.get(user.id) ?? new Set<string>();
        const doneWeeklySet = weeklySubmittedByUser.get(user.id) ?? new Set<string>();
        const missingDailyTitles = activeDailyTasks
          .filter((t) => !doneDailySet.has(t.id))
          .map((t) => t.title);
        const missingWeeklyTitles = activeWeeklyTasks
          .filter((t) => !doneWeeklySet.has(t.id))
          .map((t) => t.title);
        return {
          user,
          normalizedPhone: normalizeWhatsAppPhone(user.phone),
          missingDailyCount: missingDailyTitles.length,
          totalDailyCount: activeDailyTasks.length,
          missingDailyTitles,
          missingWeeklyCount: missingWeeklyTitles.length,
          totalWeeklyCount: activeWeeklyTasks.length,
          missingWeeklyTitles,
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

  const targetsWithPhone = useMemo(
    () => activeTargets.filter((t) => Boolean(t.normalizedPhone)),
    [activeTargets]
  );
  const targetsAppOnly = useMemo(
    () => activeTargets.filter((t) => !t.normalizedPhone),
    [activeTargets]
  );

  const handleScopeChange = (nextScope: AdminReminderScope) => {
    setScope(nextScope);
    if (missingPresetActive) {
      setTitle(MISSING_BY_NAME_TITLES[nextScope]);
      setMessage(MISSING_BY_NAME_MESSAGES[nextScope]);
    } else if (!hasCustomMessage) {
      setTitle(DEFAULT_TITLES[nextScope]);
      setMessage(DEFAULT_MESSAGES[nextScope]);
    }
  };

  const applyMissingByNamePreset = () => {
    setTitle(MISSING_BY_NAME_TITLES[scope]);
    setMessage(MISSING_BY_NAME_MESSAGES[scope]);
    setIncludeMissingTasks(true);
    setMissingPresetActive(true);
    setHasCustomMessage(true);
  };

  const buildPersonalizedWhatsAppText = (
    info: MissingYouthInfo,
    bodyText: string,
    targetScope: AdminReminderScope,
    withMissingTasks: boolean
  ) => {
    const resolved = resolvePersonalizedReminderMessage({
      baseMessage: bodyText,
      userFullName: info.user.fullName,
      scope: targetScope,
      missingDailyTitles: info.missingDailyTitles,
      missingWeeklyTitles: info.missingWeeklyTitles,
      includeMissingTasks: withMissingTasks,
    });
    const hasPersonalGreeting =
      bodyText.includes('{الاسم}') || resolved.includes(info.user.fullName.split(/\s+/)[0] || '');
    return hasPersonalGreeting
      ? resolved
      : `سلام ونعمة يا ${info.user.fullName} ✨\n${resolved}`;
  };

  const effectiveSendWhatsApp = sendWhatsApp && targetsWithPhone.length > 0;
  const effectiveSendInApp = sendInApp;
  const hasSelectedChannel = effectiveSendInApp || effectiveSendWhatsApp;

  const handleSend = async () => {
    if (sending || activeTargets.length === 0 || !hasSelectedChannel) return;

    if (effectiveSendInApp) {
      setSending(true);
      const ok = await onSend(
        scope,
        activeTargets.map((t) => t.user.id),
        title,
        message,
        includeMissingTasks
      );
      setSending(false);
      if (!ok) return;
    }

    if (effectiveSendWhatsApp) {
      const initialStatuses: Record<string, WhatsAppItemStatus> = {};
      targetsWithPhone.forEach((item) => {
        initialStatuses[item.user.id] = 'pending';
      });
      setWaStatuses(initialStatuses);
      setWaSnapshotMessage(message);
      setWaSnapshotScope(scope);
      setWaSnapshotIncludeMissing(includeMissingTasks);
      setWaSentToApp(effectiveSendInApp);
      setWaTotalAppSent(effectiveSendInApp ? activeTargets.length : 0);
      setWaAppOnlyCount(targetsAppOnly.length);
      setWaQueueTargets(targetsWithPhone);
      return;
    }

    onClose();
  };

  const handleOpenNextWhatsApp = (item: MissingYouthInfo) => {
    openWhatsAppChat(
      item.user.phone,
      buildPersonalizedWhatsAppText(
        item,
        waSnapshotMessage,
        waSnapshotScope,
        waSnapshotIncludeMissing
      )
    );
    setWaStatuses((prev) => ({ ...prev, [item.user.id]: 'sent' }));
  };

  const handleSkipNoWhatsApp = (userId: string) => {
    setWaStatuses((prev) => ({ ...prev, [userId]: 'no_whatsapp' }));
  };

  // Phase 2: Sequential Personal WhatsApp Queue UI
  if (waQueueTargets) {
    const sentCount = waQueueTargets.filter((i) => waStatuses[i.user.id] === 'sent').length;
    const skippedCount = waQueueTargets.filter((i) => waStatuses[i.user.id] === 'no_whatsapp').length;
    const doneCount = sentCount + skippedCount;
    const nextPending = waQueueTargets.find((i) => (waStatuses[i.user.id] ?? 'pending') === 'pending');
    const progressPct =
      waQueueTargets.length > 0 ? Math.round((doneCount / waQueueTargets.length) * 100) : 100;

    return (
      <div
        className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4"
        onClick={onClose}
      >
        <div
          className="max-h-[90dvh] w-full max-w-[490px] overflow-y-auto rounded-[24px] border border-gold-warm/50 bg-white p-5 shadow-2xl"
          onClick={(e) => e.stopPropagation()}
        >
          <div className="flex items-start justify-between gap-2 border-b border-parchment-border pb-3">
            <div className="flex items-center gap-2.5">
              <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-whatsapp text-white">
                <MessageCircle className="h-5 w-5" />
              </div>
              <div>
                <h3 className="text-base font-bold text-midnight">
                  إرسال التذكير عبر واتساب العادي
                </h3>
                <p className="text-[11px] text-ink-muted">
                  يفتح رقمك الشخصي على واتساب العادي فقط (بدون واتساب بيزنس)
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
            {/* Channel Confirmation Banner */}
            {waSentToApp ? (
              <div className="rounded-2xl border border-status-approved/35 bg-status-approvedBg p-3 text-xs text-status-approved">
                <div className="flex items-center gap-1.5 font-bold">
                  <CheckCircle2 className="h-4 w-4 shrink-0" />
                  <span>تم إرسال التذكير داخل التطبيق إلى جميع ({waTotalAppSent}) شاب بنجاح!</span>
                </div>
                {waAppOnlyCount > 0 && (
                  <p className="mt-1 text-[11px] font-medium text-ink-deep">
                    • منهم {waAppOnlyCount} شاب بدون رقم مسجل — وصلهم التذكير على التطبيق فقط.
                  </p>
                )}
              </div>
            ) : (
              <div className="rounded-2xl border border-whatsapp/35 bg-whatsapp/[0.08] p-3 text-xs text-midnight">
                <div className="flex items-center gap-1.5 font-bold text-whatsapp">
                  <MessageCircle className="h-4 w-4 shrink-0" />
                  <span>وضع الإرسال عبر واتساب العادي فقط (بدون إشعار داخل التطبيق)</span>
                </div>
                {waAppOnlyCount > 0 && (
                  <p className="mt-1 text-[11px] font-medium text-ink-muted">
                    • يوجد {waAppOnlyCount} شاب بدون رقم هاتف مسجل لم يُدرجوا في قائمة واتساب.
                  </p>
                )}
              </div>
            )}

            {/* Progress Bar */}
            <div className="space-y-1.5 rounded-2xl border border-parchment-border bg-parchment/45 p-3">
              <div className="flex items-center justify-between text-xs font-bold text-midnight">
                <span>
                  واتساب العادي: {sentCount} مرسل • {skippedCount}{' '}
                  {waSentToApp ? 'بدون واتساب (تطبيق فقط)' : 'بدون واتساب'}
                </span>
                <span className="text-whatsapp">
                  {doneCount}/{waQueueTargets.length}
                </span>
              </div>
              <div className="h-2 w-full overflow-hidden rounded-full bg-parchment-outline/50">
                <div
                  className="h-full rounded-full bg-whatsapp transition-all duration-300"
                  style={{ width: `${progressPct}%` }}
                />
              </div>
            </div>

            {/* Active Next Recipient Card */}
            {nextPending ? (
              <div className="space-y-2.5 rounded-2xl border-2 border-whatsapp/45 bg-whatsapp/[0.06] p-3.5">
                <div className="flex items-center justify-between gap-2">
                  <div>
                    <span className="text-[10px] font-bold text-whatsapp">
                      التالي في الإرسال ({doneCount + 1} من {waQueueTargets.length})
                    </span>
                    <p className="text-sm font-extrabold text-ink-deep">
                      {nextPending.user.fullName}
                    </p>
                    <p className="text-[11px] font-medium text-ink-muted" dir="ltr">
                      {nextPending.user.phone}
                    </p>
                  </div>
                </div>

                {waSnapshotIncludeMissing && (
                  <div className="rounded-xl border border-gold-warm/45 bg-white px-2.5 py-2 text-[11px] text-ink-deep">
                    <span className="font-bold text-midnight">المهام الناقصة بالاسم: </span>
                    <span className="text-ink-muted">
                      {(waSnapshotScope === 'daily'
                        ? nextPending.missingDailyTitles
                        : waSnapshotScope === 'weekly'
                          ? nextPending.missingWeeklyTitles
                          : [...nextPending.missingDailyTitles, ...nextPending.missingWeeklyTitles]
                      ).join(' • ') || 'لا توجد مهام ناقصة'}
                    </span>
                  </div>
                )}

                <button
                  type="button"
                  data-testid="whatsapp_queue_send_next_button"
                  onClick={() => handleOpenNextWhatsApp(nextPending)}
                  className="flex min-h-[48px] w-full items-center justify-center gap-2 rounded-xl bg-whatsapp px-4 py-2.5 text-sm font-bold text-white shadow transition hover:opacity-95 active:scale-[0.99]"
                >
                  <MessageCircle className="h-4 w-4 shrink-0" />
                  <span>فتح واتساب العادي وإرسال لـ {nextPending.user.fullName}</span>
                </button>

                <button
                  type="button"
                  data-testid="whatsapp_queue_skip_no_wa_button"
                  onClick={() => handleSkipNoWhatsApp(nextPending.user.id)}
                  className="flex min-h-[40px] w-full items-center justify-center gap-1.5 rounded-xl border border-parchment-outline bg-white px-3 py-2 text-xs font-bold text-ink-muted transition hover:bg-parchment/60"
                >
                  <SkipForward className="h-3.5 w-3.5" />
                  <span>
                    {waSentToApp
                      ? 'ليس لديه واتساب — تخطي (مكتفي بتذكير التطبيق)'
                      : 'ليس لديه واتساب — تخطي'}
                  </span>
                </button>
              </div>
            ) : (
              <div className="flex flex-col items-center gap-1.5 rounded-2xl bg-status-approvedBg p-4 text-center text-status-approved">
                <CheckCircle2 className="h-7 w-7" />
                <p className="text-sm font-extrabold">تمت متابعة جميع الأرقام بنجاح! 🎉</p>
                <p className="text-[11px] text-ink-muted">
                  {waSentToApp
                    ? `أُرسل لـ ${sentCount} عبر واتساب العادي، ووصل التذكير عبر التطبيق للجميع.`
                    : `أُرسل لـ ${sentCount} عبر واتساب العادي (بدون إشعار داخل التطبيق).`}
                </p>
              </div>
            )}

            {/* Full Recipient Queue Checklist */}
            <div className="space-y-1.5">
              <p className="text-xs font-bold text-midnight">
                قائمة الأرقام ({waQueueTargets.length} شاب):
              </p>
              <div className="max-h-52 space-y-1 overflow-y-auto rounded-xl border border-parchment-border bg-parchment/25 p-2">
                {waQueueTargets.map((item) => {
                  const st = waStatuses[item.user.id] ?? 'pending';
                  const isCurrent = nextPending?.user.id === item.user.id;
                  return (
                    <div
                      key={item.user.id}
                      className={`flex items-center justify-between gap-2 rounded-xl px-2.5 py-2 ${
                        isCurrent
                          ? 'border border-whatsapp/40 bg-white shadow-2xs'
                          : 'bg-white/80'
                      }`}
                    >
                      <div className="min-w-0 flex-1">
                        <p className="truncate text-xs font-bold text-ink-deep">
                          {item.user.fullName}
                        </p>
                        <p className="text-[10px] text-ink-muted" dir="ltr">
                          {item.user.phone}
                        </p>
                      </div>

                      {st === 'sent' && (
                        <span className="shrink-0 rounded-full bg-status-approvedBg px-2 py-0.5 text-[10px] font-bold text-status-approved">
                          تم الفتح ✅
                        </span>
                      )}
                      {st === 'no_whatsapp' && (
                        <span className="shrink-0 rounded-full bg-parchment px-2 py-0.5 text-[10px] font-bold text-ink-muted">
                          {waSentToApp ? 'تطبيق فقط 📱' : 'بدون واتساب'}
                        </span>
                      )}

                      <button
                        type="button"
                        onClick={() => handleOpenNextWhatsApp(item)}
                        className="inline-flex min-h-[34px] shrink-0 items-center gap-1 rounded-lg bg-whatsapp/15 px-2.5 py-1 text-[11px] font-bold text-whatsapp hover:bg-whatsapp/25"
                      >
                        <MessageCircle className="h-3.5 w-3.5" />
                        <span>{st === 'sent' ? 'إعادة' : 'واتساب'}</span>
                      </button>
                    </div>
                  );
                })}
              </div>
            </div>

            <button
              type="button"
              onClick={onClose}
              className="flex h-11 w-full items-center justify-center rounded-2xl bg-midnight text-xs font-bold text-white transition hover:bg-midnight-dark"
            >
              إنهاء وإغلاق
            </button>
          </div>
        </div>
      </div>
    );
  }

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
                اختر قناة الإرسال في كل مرة: داخل التطبيق، واتساب العادي، أو بالاثنين معاً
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
              <button
                type="button"
                data-testid="preset_missing_tasks_by_name"
                onClick={applyMissingByNamePreset}
                className={`rounded-full border px-2.5 py-1 text-[11px] font-bold transition ${
                  includeMissingTasks
                    ? 'border-midnight bg-midnight text-gold-bright shadow-2xs'
                    : 'border-gold-warm bg-gold-warm/20 text-midnight hover:bg-gold-warm/30'
                }`}
              >
                المهام الناقصة بالاسم 📋
              </button>
              {QUICK_PRESETS.map((preset) => (
                <button
                  key={preset.label}
                  type="button"
                  onClick={() => {
                    setTitle(preset.title);
                    setMessage(preset.message);
                    setHasCustomMessage(true);
                    setMissingPresetActive(false);
                    setIncludeMissingTasks(false);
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
                setMissingPresetActive(false);
              }}
              placeholder="عنوان التذكير..."
              className="h-10 w-full rounded-xl border border-parchment-outline px-3 text-xs font-bold text-ink-deep outline-none focus:border-midnight"
            />
            <textarea
              rows={4}
              value={message}
              onChange={(e) => {
                setMessage(e.target.value);
                setHasCustomMessage(true);
                setMissingPresetActive(false);
              }}
              placeholder="اكتب رسالة تشجيعية لطيفة..."
              className="w-full rounded-xl border border-parchment-outline p-3 text-xs leading-relaxed text-ink-deep outline-none focus:border-midnight"
            />

            {/* Personalized Missing Tasks Toggle + Live Sample Preview */}
            <label
              className={`flex cursor-pointer items-start gap-2 rounded-xl border p-2.5 transition ${
                includeMissingTasks
                  ? 'border-gold-warm/70 bg-gold-warm/10'
                  : 'border-parchment-outline bg-parchment/30 hover:bg-parchment/60'
              }`}
            >
              <input
                type="checkbox"
                checked={includeMissingTasks}
                onChange={(e) => {
                  const next = e.target.checked;
                  setIncludeMissingTasks(next);
                  if (next && !message.includes('{المهام_الناقصة}') && !hasCustomMessage) {
                    applyMissingByNamePreset();
                  } else if (!next) {
                    setMissingPresetActive(false);
                  }
                }}
                data-testid="include_missing_tasks_by_name_toggle"
                className="mt-0.5 h-4 w-4 accent-[#13313D]"
              />
              <div className="min-w-0 flex-1">
                <p className="text-[11px] font-bold text-midnight">
                  إدراج المهام الناقصة بالاسم لكل شاب تلقائياً 📋
                </p>
                <p className="mt-0.5 text-[10px] leading-relaxed text-ink-muted">
                  تُستبدل المهام الناقصة حسب كل شاب تلقائياً (يومية أو أسبوعية وفق اختيارك بالأعلى) سواء في إشعار التطبيق أو رسائل واتساب.
                </p>
              </div>
            </label>

            {includeMissingTasks && activeTargets.length > 0 && (
              <div className="rounded-xl border border-midnight/20 bg-parchment/45 p-2.5">
                <p className="text-[10px] font-bold text-midnight">
                  معاينة الرسالة كما ستصل لـ ({activeTargets[0].user.fullName}):
                </p>
                <p className="mt-1 whitespace-pre-line text-[11px] leading-relaxed text-ink-deep">
                  {resolvePersonalizedReminderMessage({
                    baseMessage: message,
                    userFullName: activeTargets[0].user.fullName,
                    scope,
                    missingDailyTitles: activeTargets[0].missingDailyTitles,
                    missingWeeklyTitles: activeTargets[0].missingWeeklyTitles,
                    includeMissingTasks: true,
                  })}
                </p>
              </div>
            )}
          </div>

          {/* Step 3: Choose Reminder Delivery Channels (In-App and/or Personal WhatsApp) */}
          {activeTargets.length > 0 && (
            <div className="space-y-2">
              <label className="text-xs font-bold text-midnight">
                3. اختر قناة التذكير (يمكنك اختيار واحدة أو الاثنين معاً):
              </label>

              {/* Channel A: In-App Notification */}
              <label
                className={`flex cursor-pointer items-start gap-2.5 rounded-2xl border p-3 transition ${
                  sendInApp
                    ? 'border-midnight/45 bg-midnight/[0.05]'
                    : 'border-parchment-outline bg-white hover:bg-parchment/40'
                }`}
              >
                <input
                  type="checkbox"
                  checked={sendInApp}
                  onChange={(e) => setSendInApp(e.target.checked)}
                  data-testid="admin_reminder_inapp_toggle"
                  className="mt-0.5 h-4 w-4 accent-[#13313D]"
                />
                <div className="min-w-0 flex-1 space-y-1">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <Smartphone className="h-3.5 w-3.5 shrink-0 text-midnight" />
                    <span className="text-xs font-extrabold text-midnight">
                      إرسال عبر التطبيق (إشعار مباشر)
                    </span>
                    <span className="rounded-full bg-midnight/10 px-2 py-0.5 text-[10px] font-bold text-midnight">
                      {activeTargets.length} شاب
                    </span>
                  </div>
                  <p className="text-[11px] leading-relaxed text-ink-muted">
                    يظهر كإشعار وبطاقة تذكير داخل التطبيق لجميع المستهدفين فور فتحه أو في التنبيهات.
                  </p>
                </div>
              </label>

              {/* Channel B: Personal WhatsApp */}
              <label
                className={`flex items-start gap-2.5 rounded-2xl border p-3 transition ${
                  targetsWithPhone.length === 0
                    ? 'cursor-not-allowed border-parchment-outline bg-parchment/30 opacity-60'
                    : effectiveSendWhatsApp
                      ? 'cursor-pointer border-whatsapp/45 bg-whatsapp/[0.07]'
                      : 'cursor-pointer border-parchment-outline bg-white hover:bg-parchment/40'
                }`}
              >
                <input
                  type="checkbox"
                  checked={effectiveSendWhatsApp}
                  disabled={targetsWithPhone.length === 0}
                  onChange={(e) => setSendWhatsApp(e.target.checked)}
                  data-testid="admin_reminder_whatsapp_toggle"
                  className="mt-0.5 h-4 w-4 accent-[#25D366]"
                />
                <div className="min-w-0 flex-1 space-y-1">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <MessageCircle className="h-3.5 w-3.5 shrink-0 text-whatsapp" />
                    <span className="text-xs font-extrabold text-midnight">
                      إرسال عبر واتساب العادي (الشخصي)
                    </span>
                    <span className="rounded-full bg-whatsapp/15 px-2 py-0.5 text-[10px] font-bold text-whatsapp">
                      {targetsWithPhone.length} برقم مسجل
                    </span>
                    {targetsAppOnly.length > 0 && (
                      <span className="rounded-full bg-parchment px-2 py-0.5 text-[10px] font-bold text-ink-muted">
                        {targetsAppOnly.length} بدون رقم
                      </span>
                    )}
                  </div>
                  <p className="text-[11px] leading-relaxed text-ink-muted">
                    {effectiveSendInApp && effectiveSendWhatsApp
                      ? 'يفتح قائمة الإرسال السريع لواتسابك الشخصي العادي (وليس بيزنس)، ومن ليس لديه واتساب يُكتفى بتذكيره على التطبيق.'
                      : !effectiveSendInApp && effectiveSendWhatsApp
                        ? 'يفتح قائمة الإرسال السريع لواتسابك الشخصي العادي فقط (وليس بيزنس) بدون إرسال إشعار داخل التطبيق.'
                        : 'يفتح قائمة الإرسال السريع لواتسابك الشخصي العادي (وليس واتساب بيزنس) للأرقام المسجلة.'}
                  </p>
                </div>
              </label>

              {!hasSelectedChannel && (
                <p className="rounded-xl bg-burgundy/10 px-3 py-2 text-center text-[11px] font-bold text-burgundy">
                  اختر قناة إرسال واحدة على الأقل (التطبيق أو واتساب العادي)
                </p>
              )}
            </div>
          )}

          {/* Step 4: Collapsible Preview of Target Youth */}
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
                      {info.normalizedPhone ? (
                        <button
                          type="button"
                          onClick={() =>
                            openWhatsAppChat(
                              info.user.phone,
                              buildPersonalizedWhatsAppText(
                                info,
                                message,
                                scope,
                                includeMissingTasks
                              )
                            )
                          }
                          title="إرسال عبر واتساب العادي"
                          className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-whatsapp/15 text-whatsapp hover:bg-whatsapp/25"
                        >
                          <MessageCircle className="h-3.5 w-3.5" />
                        </button>
                      ) : (
                        <span
                          title="بدون رقم — تذكير عبر التطبيق فقط"
                          className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-parchment text-ink-muted"
                        >
                          <Smartphone className="h-3.5 w-3.5" />
                        </span>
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
              disabled={sending || !message.trim() || !hasSelectedChannel}
              onClick={handleSend}
              data-testid="admin_send_reminder_confirm_button"
              className={`flex h-12 w-full items-center justify-center gap-2 rounded-2xl text-sm font-bold text-white shadow transition active:scale-[0.99] disabled:opacity-50 ${
                !effectiveSendInApp && effectiveSendWhatsApp
                  ? 'bg-whatsapp hover:opacity-95'
                  : 'bg-midnight hover:bg-midnight-dark'
              }`}
            >
              {!effectiveSendInApp && effectiveSendWhatsApp ? (
                <MessageCircle className="h-4 w-4 text-white" />
              ) : (
                <Send className="h-4 w-4 text-gold-bright" />
              )}
              <span>
                {sending
                  ? 'جاري إرسال التذكير...'
                  : !hasSelectedChannel
                    ? 'اختر قناة إرسال أولاً'
                    : effectiveSendInApp && effectiveSendWhatsApp
                      ? `إرسال للتطبيق (${activeTargets.length}) + واتساب العادي (${targetsWithPhone.length})`
                      : effectiveSendInApp
                        ? `إرسال تذكير داخل التطبيق فقط (${activeTargets.length} شاب)`
                        : `بدء الإرسال عبر واتساب العادي فقط (${targetsWithPhone.length} رقم)`}
              </span>
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
