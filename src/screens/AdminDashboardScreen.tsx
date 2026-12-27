import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowRight,
  BellRing,
  BookOpen,
  Calendar,
  Check,
  CheckCheck,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Clock,
  Cloud,
  CloudOff,
  Copy,
  Download,
  Edit3,
  Eye,
  EyeOff,
  FileSpreadsheet,
  Gift,
  Lock,
  MessageCircle,
  Minus,
  PlusCircle,
  RefreshCw,
  RotateCcw,
  Search,
  Share2,
  ShieldCheck,
  Sparkles,
  Trash2,
  Unlock,
  UserPlus,
  X,
  XCircle,
} from 'lucide-react';
import {
  type AdminReminderScope,
  type AppConfig,
  type ChallengeTask,
  type DeletedUserRecord,
  type LeaderboardEntry,
  type TaskSubmission,
  type YouthUser,
  FREQUENCY_LABELS,
} from '../types';
import { FastCalendar, formatTimestampArabic } from '../lib/fastCalendar';
import { openWhatsAppChat } from '../lib/securityAndExport';
import { ExcelExporter } from '../lib/excelExporter';
import {
  type AutoWeeklyQuiz,
  extractQuizWeekFromPeriodKey,
  getAllAutoWeeklyQuizzes,
  getAutoWeeklyQuiz,
  getEnabledQuizWeeks,
  getMaxQuizAttempts,
  getTodayAutoDevotion,
  isQuizReviewAllowedFromAdminNote,
  parseQuizAttemptsFromNote,
  parseQuizRetryApprovalFromAdminNote,
  parseQuizRetryRequestFromNote,
  requiresAdminRetryApproval,
  stripAutoQuizAnswersTag,
} from '../lib/autoContent';
import { buildTop50LeaderboardShareMessage } from '../lib/leaderboardShare';
import { AutoWeeklyQuizModal } from '../components/AutoWeeklyQuizModal';
import { AdminAnalyticsTab } from '../components/AdminAnalyticsTab';
import { AdminReminderModal } from '../components/AdminReminderModal';
import {
  type UserInactivityStatus,
  buildInactivityWhatsAppMessage,
  evaluateUserInactivity,
  findAtRiskInactiveUsers,
} from '../lib/inactivityPolicy';
import { APP_ASSETS } from '../lib/assets';
import {
  REFERRAL_BONUS_POINTS,
  getUserReferralSummary,
  isReferralBonusSubmission,
  isReferralLinkSubmission,
  isSystemOrBonusSubmission,
} from '../lib/referral';

const REFERRAL_BONUS_FILTER_ID = '__REFERRAL_BONUS_150__';
const REFERRAL_BONUS_FILTER_LABEL = `بونص دعوة +${REFERRAL_BONUS_POINTS}`;
const REFERRAL_BONUS_CHIP_SHORT_LABEL = 'دعوة';
const NEW_PARTICIPANTS_FILTER_ID = '__NEW_PARTICIPANTS__';
const NEW_PARTICIPANTS_CHIP_LABEL = 'الجدد';

function taskFrequencySortRank(frequency: ChallengeTask['frequency']): number {
  if (frequency === 'daily') return 0;
  if (frequency === 'weekly') return 1;
  if (frequency === 'once') return 2;
  return 3;
}

function sortTasksInAppDisplayOrder(tasks: ChallengeTask[]): ChallengeTask[] {
  return [...tasks].sort((a, b) => {
    const freqDiff = taskFrequencySortRank(a.frequency) - taskFrequencySortRank(b.frequency);
    if (freqDiff !== 0) return freqDiff;
    return a.sortOrder - b.sortOrder;
  });
}

interface AdminDashboardScreenProps {
  isUnlocked: boolean;
  isSupabaseLive?: boolean;
  isSyncing?: boolean;
  pendingSubmissions: TaskSubmission[];
  allSubmissions: TaskSubmission[];
  leaderboard: LeaderboardEntry[];
  allUsers: YouthUser[];
  allUsersCount: number;
  approvedSubmissionsCount: number;
  allTasks: ChallengeTask[];
  appConfig: AppConfig;
  onUnlock: (pin: string) => Promise<{ ok: boolean; error?: string }>;
  onClose: () => void;
  onLock: () => void;
  onRefresh?: () => void;
  onReviewSubmission: (
    id: string,
    approve: boolean,
    note?: string,
    overridePoints?: number,
    selectedAttemptNumber?: number
  ) => void;
  onUpdateSubmissionStatus: (
    id: string,
    newStatus: 'approved' | 'pending' | 'rejected',
    note?: string,
    overridePoints?: number,
    selectedAttemptNumber?: number
  ) => void;
  onApproveAllPending: () => void;
  onApproveSelectedPending: (ids: string[]) => void;
  onAdjustBonus: (userId: string, delta: number, reason: string) => void;
  onUpdateBonusRecord: (
    submissionId: string,
    userId: string,
    oldDelta: number,
    newDelta: number,
    newReason: string
  ) => void;
  onDeleteBonusRecord: (submissionId: string, userId: string, oldDelta: number) => void;
  onAdminAddUser: (fullName: string, phone: string, pin: string, initialBonus: number) => void;
  onAdminUpdateUser: (userId: string, fullName: string, phone: string, newPinOptional: string) => void;
  onAdminDeleteUser: (userId: string) => void;
  onUpdateTask: (task: ChallengeTask) => void;
  onUpdateConfig: (config: AppConfig) => void;
  onToggleQuizWeek: (weekNumber: number, enabled: boolean) => void;
  onApproveQuizRetry: (
    userId: string,
    weekNumber: number,
    reason: string,
    submissionId?: string,
    targetAttempt?: number
  ) => Promise<boolean>;
  onSetQuizReviewVisibility: (submissionId: string, allowed: boolean) => Promise<boolean>;
  onSendAdminReminder: (
    scope: AdminReminderScope,
    targetUserIds: string[],
    title: string,
    message: string,
    includeMissingTasks?: boolean,
    selectedTaskIds?: string[]
  ) => Promise<boolean>;
  onExportCsv: (excludeInactiveZeroPoints: boolean) => void;
  deletedUsers?: DeletedUserRecord[];
  onExportDeletedUsers?: (records?: DeletedUserRecord[]) => void;
  onRestoreDeletedUser?: (record: DeletedUserRecord, overridePin?: string) => Promise<boolean>;
  onChangeAdminPin: (currentPin: string, newPin: string) => Promise<boolean>;
  referralCodeByUserId?: Map<string, string>;
  onAdminUnlinkReferral?: (linkSubmissionId: string) => void;
  onFeedback: (msg: string) => void;
}

export const AdminDashboardScreen: React.FC<AdminDashboardScreenProps> = ({
  isUnlocked,
  isSupabaseLive = false,
  isSyncing = false,
  pendingSubmissions,
  allSubmissions,
  leaderboard,
  allUsers,
  allUsersCount,
  approvedSubmissionsCount,
  allTasks,
  appConfig,
  onUnlock,
  onClose,
  onLock,
  onRefresh,
  onReviewSubmission,
  onUpdateSubmissionStatus,
  onApproveAllPending,
  onApproveSelectedPending,
  onAdjustBonus,
  onUpdateBonusRecord,
  onDeleteBonusRecord,
  onAdminAddUser,
  onAdminUpdateUser,
  onAdminDeleteUser,
  onUpdateTask,
  onToggleQuizWeek,
  onApproveQuizRetry,
  onSetQuizReviewVisibility,
  onSendAdminReminder,
  onExportCsv,
  deletedUsers = [],
  onExportDeletedUsers,
  onRestoreDeletedUser,
  onChangeAdminPin,
  referralCodeByUserId,
  onAdminUnlinkReferral,
  onFeedback,
}) => {
  const [selectedTab, setSelectedTab] = useState(0);

  // Dialog states
  const [showAddUser, setShowAddUser] = useState(false);
  const [showReminderModal, setShowReminderModal] = useState(false);
  const [editingUser, setEditingUser] = useState<LeaderboardEntry | null>(null);
  const [deletingUser, setDeletingUser] = useState<LeaderboardEntry | null>(null);
  const [rejectingSub, setRejectingSub] = useState<TaskSubmission | null>(null);
  const [bonusTarget, setBonusTarget] = useState<LeaderboardEntry | null>(null);
  const [editingBonusRec, setEditingBonusRec] = useState<{
    entry: LeaderboardEntry;
    submission: TaskSubmission;
    delta: number;
  } | null>(null);
  const [deletingBonusRec, setDeletingBonusRec] = useState<{
    entry: LeaderboardEntry;
    submission: TaskSubmission;
    delta: number;
  } | null>(null);
  const [editingTask, setEditingTask] = useState<ChallengeTask | null>(null);
  const [retryApprovalTarget, setRetryApprovalTarget] = useState<{
    submission: TaskSubmission;
    weekNumber: number;
    requestedReason: string | null;
  } | null>(null);

  if (!isUnlocked) {
    return <AdminPinGate onUnlock={onUnlock} onBack={onClose} />;
  }

  const tabs = [
    `طلبات الاعتماد (${pendingSubmissions.length})`,
    `لوحة الأبطال والشباب (${allUsersCount})`,
    'إحصائيات الالتزام',
    'المهام والمسابقة',
    'التصدير والإعدادات',
  ];

  return (
    <div className="min-h-[100dvh] bg-parchment pb-28">
      {/* Admin Header — unified proportions & order with Youth AppHeader */}
      <header className="sticky top-0 z-30 bg-midnight text-white shadow-md safe-pt">
        <div className="mx-auto max-w-[640px] px-3 pb-3">
          <div className="flex items-center justify-between gap-2">
            <div className="flex min-w-0 flex-1 items-center gap-2">
              <button
                type="button"
                onClick={onClose}
                aria-label="رجوع"
                className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-white/95 transition hover:bg-white/10 active:scale-95"
              >
                <ArrowRight className="h-5 w-5" />
              </button>
              <img
                src={APP_ASSETS.challengeLogo}
                onError={(e) => {
                  e.currentTarget.onerror = null;
                  e.currentTarget.src = APP_ASSETS.challengeLogoFallback;
                }}
                alt="شعار تحدي طريق المزود"
                className="h-10 w-10 shrink-0 rounded-full object-contain ring-1 ring-gold-warm/45"
              />
              <div className="min-w-0 flex-1">
                <h1 className="truncate text-base font-bold leading-tight text-white">
                  لوحة خدام التحدي
                </h1>
                <div className="mt-0.5 flex min-w-0 items-center gap-1 text-[11px] font-medium text-gold-bright">
                  {isSupabaseLive ? (
                    <Cloud className="h-3 w-3 shrink-0 text-status-approvedBg" />
                  ) : (
                    <CloudOff className="h-3 w-3 shrink-0 text-gold-bright/85" />
                  )}
                  <span className="truncate">
                    {isSupabaseLive ? 'متصل بالقاعدة الحية • إدارة التحدي' : 'وضع محلي • إدارة التحدي'}
                  </span>
                </div>
              </div>
            </div>

            <div className="flex shrink-0 items-center gap-1">
              {isSupabaseLive && onRefresh && (
                <button
                  type="button"
                  onClick={onRefresh}
                  aria-label="تحديث البيانات"
                  title="تحديث البيانات"
                  data-testid="admin_header_refresh_button"
                  className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-white/90 transition hover:bg-white/10 active:scale-95"
                >
                  <RefreshCw className={`h-4 w-4 ${isSyncing ? 'animate-spin' : ''}`} />
                </button>
              )}
              <button
                type="button"
                onClick={() => setShowReminderModal(true)}
                data-testid="admin_open_reminder_header_button"
                aria-label="إرسال تذكير للمتأخرين"
                className="inline-flex h-9 items-center gap-1 rounded-full bg-gold-warm px-3 text-xs font-extrabold text-midnight-dark shadow-xs transition hover:bg-gold-bright active:scale-95"
              >
                <BellRing className="h-3.5 w-3.5 shrink-0" />
                <span>تذكير</span>
              </button>
              <button
                type="button"
                onClick={onLock}
                aria-label="قفل لوحة التحكم"
                title="قفل لوحة التحكم"
                className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-gold-bright transition hover:bg-white/10 active:scale-95"
              >
                <Lock className="h-5 w-5" />
              </button>
            </div>
          </div>
        </div>
        <div className="h-[1px] w-full bg-gradient-to-l from-transparent via-gold-warm/45 to-transparent" />

        {/* 4 Scrollable Admin Tabs */}
        <div className="bg-white text-midnight border-b border-parchment-border">
          <div className="no-scrollbar mx-auto flex max-w-[640px] gap-1 overflow-x-auto px-3">
            {tabs.map((title, idx) => {
              const active = selectedTab === idx;
              return (
                <button
                  key={title}
                  type="button"
                  onClick={() => setSelectedTab(idx)}
                  className={`relative shrink-0 px-3 py-3 text-xs font-bold transition ${
                    active ? 'text-midnight' : 'text-ink-muted hover:text-midnight'
                  }`}
                >
                  {title}
                  {active && (
                    <span className="absolute inset-x-2 bottom-0 h-[3px] rounded-t-full bg-midnight" />
                  )}
                </button>
              );
            })}
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-[640px] p-4">
        {selectedTab === 0 && (
          <PendingQueueTab
            pending={pendingSubmissions}
            leaderboard={leaderboard}
            allTasks={allTasks}
            onApprove={(sub, overridePoints, selectedAttemptNumber) =>
              onReviewSubmission(sub.id, true, '', overridePoints, selectedAttemptNumber)
            }
            onReject={(sub) => setRejectingSub(sub)}
            onApproveQuizRetryClick={(sub, weekNumber, requestedReason) =>
              setRetryApprovalTarget({ submission: sub, weekNumber, requestedReason })
            }
            onApproveAll={onApproveAllPending}
            onApproveSelected={onApproveSelectedPending}
          />
        )}
        {selectedTab === 1 && (
          <LeaderboardUsersTab
            entries={leaderboard}
            allUsers={allUsers}
            allTasks={allTasks}
            allSubmissions={allSubmissions}
            referralCodeByUserId={referralCodeByUserId}
            onAdminUnlinkReferral={onAdminUnlinkReferral}
            onUpdateSubmissionStatus={onUpdateSubmissionStatus}
            onSetQuizReviewVisibility={onSetQuizReviewVisibility}
            onFeedback={onFeedback}
            onApproveQuizRetryClick={(sub, weekNumber, requestedReason) =>
              setRetryApprovalTarget({ submission: sub, weekNumber, requestedReason })
            }
            onAddUserClick={() => setShowAddUser(true)}
            onBonusClick={(e) => setBonusTarget(e)}
            onEditBonusRecordClick={(entry, submission, delta) =>
              setEditingBonusRec({ entry, submission, delta })
            }
            onDeleteBonusRecordClick={(entry, submission, delta) =>
              setDeletingBonusRec({ entry, submission, delta })
            }
            onEditUserClick={(e) => setEditingUser(e)}
            onDeleteUserClick={(e) => setDeletingUser(e)}
            onNoPhoneFeedback={() =>
              onFeedback('لا يوجد رقم واتساب مسجل لهذا المشارك — اضغط «تعديل» لإضافته')
            }
            onExportParticipantExcel={(entry) => {
              void ExcelExporter.exportAndShareParticipantExcel({
                entry,
                totalParticipants: leaderboard.length,
                tasks: allTasks,
                submissions: allSubmissions,
              }).then((msg) => {
                if (msg) onFeedback(msg);
              });
            }}
          />
        )}
        {selectedTab === 2 && (
          <AdminAnalyticsTab
            allSubmissions={allSubmissions}
            allTasks={allTasks}
            allUsers={allUsers}
            allUsersCount={allUsersCount}
            deletedUsers={deletedUsers}
          />
        )}
        {selectedTab === 3 && (
          <TasksAndQuizTab
            tasks={allTasks}
            config={appConfig}
            onToggleTask={(task, active) => onUpdateTask({ ...task, isActive: active })}
            onEditTask={(task) => setEditingTask(task)}
            onToggleQuizWeek={onToggleQuizWeek}
          />
        )}
        {selectedTab === 4 && (
          <ExportAndSetupTab
            users={allUsers}
            leaderboard={leaderboard}
            allSubmissions={allSubmissions}
            usersCount={allUsersCount}
            approvedCount={approvedSubmissionsCount}
            deletedUsers={deletedUsers}
            onExportCsv={onExportCsv}
            onExportDeletedUsers={(recs) => {
              if (onExportDeletedUsers) {
                onExportDeletedUsers(recs);
              }
            }}
            onRestoreDeletedUser={onRestoreDeletedUser}
            onChangeAdminPin={onChangeAdminPin}
            onFeedback={onFeedback}
          />
        )}
      </main>

      {/* Modals */}
      {showReminderModal && (
        <AdminReminderModal
          allUsers={allUsers}
          allTasks={allTasks}
          allSubmissions={allSubmissions}
          lastReminder={appConfig.adminReminder}
          onSend={onSendAdminReminder}
          onClose={() => setShowReminderModal(false)}
        />
      )}
      {showAddUser && (
        <AddUserModal
          onClose={() => setShowAddUser(false)}
          onConfirm={(name, phone, pin, bonus) => {
            onAdminAddUser(name, phone, pin, bonus);
            setShowAddUser(false);
          }}
        />
      )}
      {editingUser && (
        <EditUserModal
          entry={editingUser}
          onClose={() => setEditingUser(null)}
          onConfirm={(name, phone, newPin) => {
            onAdminUpdateUser(editingUser.user.id, name, phone, newPin);
            setEditingUser(null);
          }}
        />
      )}
      {deletingUser && (
        <ModalFrame title="حذف المشارك نهائياً" onClose={() => setDeletingUser(null)}>
          <p className="text-sm leading-relaxed text-ink-muted">
            هل أنت متأكد من حذف «{deletingUser.user.fullName}» وجميع مشاركاته ونقاطه (
            {deletingUser.totalApprovedPoints} نقطة)؟ لا يمكن التراجع عن هذا الإجراء.
          </p>
          <div className="mt-5 flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setDeletingUser(null)}
              className="rounded-xl px-4 py-2 text-sm font-semibold text-ink-muted hover:bg-parchment-variant"
            >
              إلغاء
            </button>
            <button
              type="button"
              onClick={() => {
                onAdminDeleteUser(deletingUser.user.id);
                setDeletingUser(null);
              }}
              className="rounded-xl bg-status-rejected px-4 py-2 text-sm font-bold text-white"
            >
              نعم، احذف
            </button>
          </div>
        </ModalFrame>
      )}
      {rejectingSub && (
        <RejectSubmissionModal
          submission={rejectingSub}
          onClose={() => setRejectingSub(null)}
          onConfirm={(reason) => {
            onReviewSubmission(rejectingSub.id, false, reason);
            setRejectingSub(null);
          }}
        />
      )}
      {retryApprovalTarget && (
        <ApproveQuizRetryModal
          submission={retryApprovalTarget.submission}
          weekNumber={retryApprovalTarget.weekNumber}
          requestedReason={retryApprovalTarget.requestedReason}
          onClose={() => setRetryApprovalTarget(null)}
          onConfirm={async (reason, targetAttempt) => {
            const ok = await onApproveQuizRetry(
              retryApprovalTarget.submission.userId,
              retryApprovalTarget.weekNumber,
              reason,
              retryApprovalTarget.submission.id,
              targetAttempt
            );
            if (ok) setRetryApprovalTarget(null);
          }}
        />
      )}
      {bonusTarget && (
        <BonusModal
          entry={bonusTarget}
          onClose={() => setBonusTarget(null)}
          onConfirm={(delta, reason) => {
            onAdjustBonus(bonusTarget.user.id, delta, reason);
            setBonusTarget(null);
          }}
        />
      )}
      {editingBonusRec && (
        <EditBonusRecordModal
          entry={editingBonusRec.entry}
          submission={editingBonusRec.submission}
          initialDelta={editingBonusRec.delta}
          onClose={() => setEditingBonusRec(null)}
          onConfirm={(newDelta, newReason) => {
            onUpdateBonusRecord(
              editingBonusRec.submission.id,
              editingBonusRec.entry.user.id,
              editingBonusRec.delta,
              newDelta,
              newReason
            );
            setEditingBonusRec(null);
          }}
        />
      )}
      {deletingBonusRec && (
        <ModalFrame title="إلغاء وحذف سجل البونص / الخصم" onClose={() => setDeletingBonusRec(null)}>
          <p className="text-sm leading-relaxed text-ink-muted">
            هل تريد إلغاء هذا السجل لـ «{deletingBonusRec.entry.user.fullName}» (
            <span className="font-bold text-ink-deep">
              {deletingBonusRec.delta >= 0
                ? `+${deletingBonusRec.delta}`
                : deletingBonusRec.delta}{' '}
              نقطة
            </span>
            )؟ سيتم عكس هذه النقاط تلقائياً من رصيد المشارك.
          </p>
          {deletingBonusRec.submission.note.trim() && (
            <p className="mt-2 rounded-xl bg-parchment/60 px-3 py-2 text-xs text-ink-muted">
              السبب: «{deletingBonusRec.submission.note.trim()}»
            </p>
          )}
          <div className="mt-5 flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setDeletingBonusRec(null)}
              className="rounded-xl px-4 py-2 text-sm font-semibold text-ink-muted hover:bg-parchment-variant"
            >
              تراجع
            </button>
            <button
              type="button"
              data-testid="confirm_delete_bonus_record_button"
              onClick={() => {
                onDeleteBonusRecord(
                  deletingBonusRec.submission.id,
                  deletingBonusRec.entry.user.id,
                  deletingBonusRec.delta
                );
                setDeletingBonusRec(null);
              }}
              className="rounded-xl bg-status-rejected px-4 py-2 text-sm font-bold text-white"
            >
              نعم، إلغاء وحذف
            </button>
          </div>
        </ModalFrame>
      )}
      {editingTask && (
        <EditTaskModal
          task={editingTask}
          onClose={() => setEditingTask(null)}
          onConfirm={(updated) => {
            onUpdateTask(updated);
            setEditingTask(null);
          }}
        />
      )}
    </div>
  );
};

/* ---------------- Admin PIN Gate ---------------- */
const AdminPinGate: React.FC<{
  onUnlock: (pin: string) => Promise<{ ok: boolean; error?: string }>;
  onBack: () => void;
}> = ({ onUnlock, onBack }) => {
  const [pin, setPin] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [checking, setChecking] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (checking) return;
    setChecking(true);
    setError(null);
    const res = await onUnlock(pin);
    setChecking(false);
    if (!res.ok) setError(res.error || 'كلمة مرور الأدمن غير صحيحة');
  };

  return (
    <div className="flex min-h-[100dvh] items-center justify-center bg-parchment p-5 safe-pt pb-28">
      <form
        onSubmit={handleSubmit}
        className="w-full max-w-[440px] space-y-4 rounded-[24px] border border-gold-warm/60 bg-white p-6 text-center shadow-md"
      >
        <ShieldCheck className="mx-auto h-12 w-12 text-burgundy" />
        <h1 className="text-xl font-bold text-midnight">دخول خدام التحدي</h1>
        <p className="text-xs text-ink-muted">
          هذه اللوحة خاصة بخدام التحدي فقط — أدخل كلمة مرور الأدمن للدخول
        </p>

        <div className="text-right">
          <input
            type="password"
            autoComplete="current-password"
            value={pin}
            onChange={(e) => {
              setPin(e.target.value);
              setError(null);
            }}
            placeholder="كلمة مرور الأدمن"
            className={`h-12 w-full rounded-xl border px-3.5 text-center text-base tracking-widest outline-none ${
              error
                ? 'border-status-rejected focus:ring-2 focus:ring-status-rejected/20'
                : 'border-parchment-outline focus:border-midnight focus:ring-2 focus:ring-midnight/15'
            }`}
          />
          {error && <p className="mt-1.5 text-xs font-semibold text-status-rejected">{error}</p>}
        </div>

        <button
          type="submit"
          disabled={checking}
          className="h-12 w-full rounded-2xl bg-midnight text-sm font-bold text-white shadow hover:bg-midnight-dark disabled:opacity-60"
        >
          {checking ? 'جاري التحقق...' : 'دخول لوحة التحكم'}
        </button>
        <button
          type="button"
          onClick={onBack}
          className="w-full py-2 text-xs font-bold text-ink-muted hover:text-midnight"
        >
          العودة للتطبيق
        </button>
      </form>
    </div>
  );
};

/* ---------------- Tab 0: Pending Approvals (Grouped by Participant) ---------------- */
const normalizeDigits = (value: string): string =>
  value
    .replace(/[٠-٩]/g, (d) => String('٠١٢٣٤٥٦٧٨٩'.indexOf(d)))
    .replace(/[۰-۹]/g, (d) => String('۰۱۲۳۴۵۶۷۸۹'.indexOf(d)))
    .replace(/[\s\-()]+/g, '')
    .trim();

interface PendingUserGroup {
  userId: string;
  userName: string;
  phone: string;
  items: TaskSubmission[];
  totalPoints: number;
  latestSubmittedAt: number;
}

const PendingQueueTab: React.FC<{
  pending: TaskSubmission[];
  leaderboard: LeaderboardEntry[];
  allTasks: ChallengeTask[];
  onApprove: (
    sub: TaskSubmission,
    overridePoints?: number,
    selectedAttemptNumber?: number
  ) => void;
  onReject: (sub: TaskSubmission) => void;
  onApproveQuizRetryClick: (
    sub: TaskSubmission,
    weekNumber: number,
    requestedReason: string | null
  ) => void;
  onApproveAll: () => void;
  onApproveSelected: (ids: string[]) => void;
}> = ({
  pending,
  leaderboard,
  allTasks,
  onApprove,
  onReject,
  onApproveQuizRetryClick,
  onApproveAll,
  onApproveSelected,
}) => {
  const [query, setQuery] = useState('');
  const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null);
  const [expandedUserId, setExpandedUserId] = useState<string | null>(null);
  const [selectedIds, setSelectedIds] = useState<Set<string>>(() => new Set());
  const [selectedAttemptIdxBySub, setSelectedAttemptIdxBySub] = useState<Record<string, number>>({});

  const activeTasks = useMemo(
    () => sortTasksInAppDisplayOrder(allTasks.filter((t) => t.isActive)),
    [allTasks]
  );

  const taskTitleById = useMemo(() => {
    const map = new Map<string, string>();
    allTasks.forEach((t) => map.set(t.id, t.title));
    return map;
  }, [allTasks]);

  const pendingCountByTaskId = useMemo(() => {
    const map = new Map<string, number>();
    pending.forEach((sub) => {
      map.set(sub.taskId, (map.get(sub.taskId) ?? 0) + 1);
    });
    return map;
  }, [pending]);

  const filterTasks = useMemo(() => {
    const list: { id: string; title: string }[] = activeTasks.map((t) => ({
      id: t.id,
      title: t.title,
    }));
    const seen = new Set(list.map((t) => t.id));
    pending.forEach((sub) => {
      if (!seen.has(sub.taskId)) {
        seen.add(sub.taskId);
        list.push({
          id: sub.taskId,
          title: taskTitleById.get(sub.taskId) ?? sub.taskTitle,
        });
      }
    });
    return list;
  }, [activeTasks, pending, taskTitleById]);

  const selectedTask = useMemo(
    () => (selectedTaskId ? filterTasks.find((t) => t.id === selectedTaskId) ?? null : null),
    [filterTasks, selectedTaskId]
  );

  // Prune selected IDs that are no longer pending
  useEffect(() => {
    const validIds = new Set(pending.map((s) => s.id));
    setSelectedIds((prev) => {
      let changed = false;
      const next = new Set<string>();
      prev.forEach((id) => {
        if (validIds.has(id)) next.add(id);
        else changed = true;
      });
      return changed ? next : prev;
    });
  }, [pending]);

  const userPhoneById = useMemo(() => {
    const map = new Map<string, string>();
    leaderboard.forEach((entry) => {
      if (entry.user.phone.trim()) {
        map.set(entry.user.id, entry.user.phone.trim());
      }
    });
    return map;
  }, [leaderboard]);

  const taskFilteredPending = useMemo(
    () => (selectedTaskId ? pending.filter((sub) => sub.taskId === selectedTaskId) : pending),
    [pending, selectedTaskId]
  );

  const groups = useMemo<PendingUserGroup[]>(() => {
    const map = new Map<string, PendingUserGroup>();
    taskFilteredPending.forEach((sub) => {
      const existing = map.get(sub.userId);
      if (existing) {
        existing.items.push(sub);
        existing.totalPoints += sub.points;
        if (sub.submittedAt > existing.latestSubmittedAt) {
          existing.latestSubmittedAt = sub.submittedAt;
        }
      } else {
        map.set(sub.userId, {
          userId: sub.userId,
          userName: sub.userName,
          phone: userPhoneById.get(sub.userId) ?? '',
          items: [sub],
          totalPoints: sub.points,
          latestSubmittedAt: sub.submittedAt,
        });
      }
    });
    return Array.from(map.values())
      .map((g) => ({
        ...g,
        items: [...g.items].sort((a, b) => b.submittedAt - a.submittedAt),
      }))
      .sort((a, b) => b.latestSubmittedAt - a.latestSubmittedAt);
  }, [taskFilteredPending, userPhoneById]);

  const trimmedQuery = query.trim();
  const normalizedQuery = useMemo(() => normalizeArabicSearch(query), [query]);
  const normalizedQueryDigits = useMemo(() => normalizeDigits(trimmedQuery), [trimmedQuery]);
  const queryHasDigits = /\d/.test(normalizedQueryDigits);

  const filteredGroups = useMemo(() => {
    if (!normalizedQuery) return groups;
    return groups
      .map((g) => {
        const nameMatch = normalizeArabicSearch(g.userName).includes(normalizedQuery);
        const phoneNormalized = normalizeDigits(g.phone);
        const phoneMatch =
          g.phone.includes(trimmedQuery) ||
          (normalizedQueryDigits.length > 0 && phoneNormalized.includes(normalizedQueryDigits));
        if (nameMatch || phoneMatch) return g;

        const matchingItems = g.items.filter((sub) => {
          const liveTitle = taskTitleById.get(sub.taskId) ?? '';
          return (
            normalizeArabicSearch(sub.taskTitle).includes(normalizedQuery) ||
            normalizeArabicSearch(liveTitle).includes(normalizedQuery)
          );
        });
        if (matchingItems.length === 0) return null;
        return {
          ...g,
          items: matchingItems,
          totalPoints: matchingItems.reduce((sum, s) => sum + s.points, 0),
          latestSubmittedAt: matchingItems.reduce((max, s) => Math.max(max, s.submittedAt), 0),
        };
      })
      .filter((g): g is PendingUserGroup => g !== null);
  }, [groups, normalizedQuery, trimmedQuery, normalizedQueryDigits, taskTitleById]);

  const hasActiveFilter = Boolean(normalizedQuery || selectedTaskId);

  const filteredSubmissionIds = useMemo(
    () => filteredGroups.flatMap((g) => g.items.map((i) => i.id)),
    [filteredGroups]
  );

  const selectedCount = selectedIds.size;
  const selectedPoints = useMemo(
    () => pending.reduce((sum, s) => (selectedIds.has(s.id) ? sum + s.points : sum), 0),
    [pending, selectedIds]
  );

  const allFilteredSelected =
    filteredSubmissionIds.length > 0 &&
    filteredSubmissionIds.every((id) => selectedIds.has(id));

  const toggleSingle = (subId: string) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(subId)) next.delete(subId);
      else next.add(subId);
      return next;
    });
  };

  const toggleGroup = (group: PendingUserGroup) => {
    const groupIds = group.items.map((i) => i.id);
    const allChecked = groupIds.every((id) => selectedIds.has(id));
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (allChecked) {
        groupIds.forEach((id) => next.delete(id));
      } else {
        groupIds.forEach((id) => next.add(id));
      }
      return next;
    });
  };

  const toggleSelectAllFiltered = () => {
    if (allFilteredSelected) {
      setSelectedIds((prev) => {
        const next = new Set(prev);
        filteredSubmissionIds.forEach((id) => next.delete(id));
        return next;
      });
    } else {
      setSelectedIds((prev) => {
        const next = new Set(prev);
        filteredSubmissionIds.forEach((id) => next.add(id));
        return next;
      });
    }
  };

  const handleApproveSelected = () => {
    if (selectedIds.size === 0) return;
    const ids = Array.from(selectedIds);
    setSelectedIds(new Set());
    onApproveSelected(ids);
  };

  const handleApproveGroup = (group: PendingUserGroup) => {
    const ids = group.items.map((i) => i.id);
    setSelectedIds((prev) => {
      const next = new Set(prev);
      ids.forEach((id) => next.delete(id));
      return next;
    });
    onApproveSelected(ids);
  };

  return (
    <div className="space-y-2.5">
      {/* Slim Top Search Bar (Name, Phone, or Task) */}
      <div className="relative">
        <Search className="pointer-events-none absolute right-3 top-1/2 h-4 w-4 -translate-y-1/2 text-ink-muted" />
        <input
          type="text"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          data-testid="admin_pending_search_input"
          placeholder="بحث بالاسم أو الموبايل أو المهمة..."
          className="h-10 w-full rounded-xl border border-parchment-outline bg-white pr-9 pl-9 text-xs font-medium text-ink-deep outline-none transition focus:border-midnight"
        />
        {query && (
          <button
            type="button"
            onClick={() => setQuery('')}
            aria-label="مسح البحث"
            className="absolute left-2 top-1/2 flex h-7 w-7 -translate-y-1/2 items-center justify-center rounded-full text-ink-muted hover:bg-parchment-variant hover:text-midnight"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        )}
      </div>

      {/* Quick-Pick Task Filter Chips (Unified Color, App Order: Daily -> Weekly -> Once) */}
      {filterTasks.length > 0 && (
        <div className="flex flex-wrap items-center gap-1">
          <button
            type="button"
            onClick={() => setSelectedTaskId(null)}
            data-testid="pending_task_filter_chip_all"
            className={`whitespace-nowrap rounded-full border px-2 py-0.5 text-[10.5px] font-bold leading-snug transition ${
              selectedTaskId === null
                ? 'border-midnight bg-midnight text-gold-bright shadow-2xs'
                : 'border-parchment-outline bg-white text-midnight hover:bg-parchment/70'
            }`}
          >
            الكل ({pending.length})
          </button>
          {filterTasks.map((task) => {
            const active = selectedTaskId === task.id;
            const taskPendingCount = pendingCountByTaskId.get(task.id) ?? 0;
            return (
              <button
                key={task.id}
                type="button"
                data-testid={`pending_task_filter_chip_${task.id}`}
                onClick={() => setSelectedTaskId(active ? null : task.id)}
                className={`whitespace-nowrap rounded-full border px-2 py-0.5 text-[10.5px] font-bold leading-snug transition ${
                  active
                    ? 'border-midnight bg-midnight text-gold-bright shadow-2xs'
                    : 'border-parchment-outline bg-white text-midnight hover:bg-parchment/70'
                }`}
              >
                {shortAdminTaskChipLabel(task.title)} ({taskPendingCount})
              </button>
            );
          })}
        </div>
      )}

      {/* Active Search / Task Filter Summary */}
      {hasActiveFilter && (
        <div className="flex items-center justify-between gap-2 rounded-xl border border-gold-warm/50 bg-gold-warm/10 px-3 py-2 text-xs">
          <span className="font-bold text-midnight">
            {selectedTask
              ? `معلّق في «${shortAdminTaskChipLabel(selectedTask.title)}»: ${filteredSubmissionIds.length} مهمة (${filteredGroups.length} مشترك)`
              : `نتائج البحث: ${filteredSubmissionIds.length} مهمة (${filteredGroups.length} مشترك)`}
          </span>
          <button
            type="button"
            onClick={() => {
              setQuery('');
              setSelectedTaskId(null);
            }}
            className="shrink-0 rounded-lg bg-white px-2.5 py-1 text-[11px] font-bold text-midnight shadow-2xs hover:bg-parchment"
          >
            مسح
          </button>
        </div>
      )}

      {/* Bulk Approval Controls */}
      {pending.length > 0 && (
        <div className="space-y-2 rounded-2xl border border-parchment-border bg-white p-2.5 shadow-2xs">
          <div className={`grid gap-2 ${selectedCount > 0 ? 'grid-cols-2' : 'grid-cols-1'}`}>
            {selectedCount > 0 && (
              <button
                type="button"
                onClick={handleApproveSelected}
                className="flex h-11 items-center justify-center gap-1.5 rounded-xl bg-midnight px-3 text-xs font-bold text-white shadow-xs transition hover:bg-midnight-dark active:scale-[0.99]"
              >
                <CheckCircle2 className="h-4 w-4 text-gold-bright shrink-0" />
                <span className="truncate">
                  اعتماد المحدد ({selectedCount}) • +{selectedPoints}
                </span>
              </button>
            )}
            <button
              type="button"
              onClick={() => {
                setSelectedIds(new Set());
                onApproveAll();
              }}
              className="flex h-11 items-center justify-center gap-1.5 rounded-xl bg-status-approved px-3 text-xs font-bold text-white shadow-xs transition hover:opacity-95 active:scale-[0.99]"
            >
              <CheckCheck className="h-4 w-4 shrink-0" />
              <span className="truncate">اعتماد كل المعلق ({pending.length})</span>
            </button>
          </div>

          <div className="flex items-center justify-between gap-2 px-1 pt-0.5 text-[11px]">
            <button
              type="button"
              onClick={toggleSelectAllFiltered}
              disabled={filteredSubmissionIds.length === 0}
              className="inline-flex items-center gap-1.5 font-bold text-midnight hover:underline disabled:opacity-40"
            >
              <span
                className={`flex h-4 w-4 items-center justify-center rounded border transition ${
                  allFilteredSelected
                    ? 'border-midnight bg-midnight text-white'
                    : selectedCount > 0
                      ? 'border-midnight bg-midnight/15 text-midnight'
                      : 'border-parchment-outline bg-white'
                }`}
              >
                {allFilteredSelected ? (
                  <Check className="h-3 w-3 stroke-[3]" />
                ) : selectedCount > 0 ? (
                  <Minus className="h-3 w-3 stroke-[3]" />
                ) : null}
              </span>
              <span>{allFilteredSelected ? 'إلغاء تحديد الكل' : 'تحديد كل المهام'}</span>
            </button>
            <span className="text-ink-muted">
              {selectedCount > 0
                ? `محدد ${selectedCount} من ${pending.length}`
                : `${filteredGroups.length} مشترك • ${filteredSubmissionIds.length} مهمة`}
            </span>
          </div>
        </div>
      )}

      {/* Pending Participant Groups */}
      {pending.length === 0 ? (
        <div className="flex flex-col items-center rounded-[20px] border border-parchment-border bg-white px-6 py-10 text-center">
          <CheckCircle2 className="h-11 w-11 text-status-approved" />
          <h3 className="mt-2 text-base font-bold text-ink-deep">لا توجد طلبات معلقة حالياً</h3>
          <p className="mt-1 text-xs text-ink-muted">كل مشاركات الشباب تمت مراجعتها بنجاح!</p>
        </div>
      ) : filteredGroups.length === 0 ? (
        <div className="rounded-2xl border border-parchment-border bg-white p-6 text-center text-xs font-medium text-ink-muted">
          {selectedTask && trimmedQuery
            ? `لا توجد طلبات معلقة في «${shortAdminTaskChipLabel(selectedTask.title)}» مطابقة للبحث «${trimmedQuery}».`
            : selectedTask
              ? `لا توجد طلبات معلقة حالياً لمهمة «${shortAdminTaskChipLabel(selectedTask.title)}».`
              : `لا توجد طلبات معلقة مطابقة للبحث «${trimmedQuery}».`}
        </div>
      ) : (
        <div className="space-y-1.5">
          {filteredGroups.map((group) => {
            const isExpanded = expandedUserId === group.userId;
            const selectedInGroup = group.items.filter((i) => selectedIds.has(i.id)).length;
            const allInGroupSelected = selectedInGroup === group.items.length;
            const someInGroupSelected = selectedInGroup > 0 && !allInGroupSelected;

            return (
              <div
                key={group.userId}
                className={`overflow-hidden rounded-[15px] border bg-white transition ${
                  isExpanded
                    ? 'border-gold-warm shadow-sm'
                    : allInGroupSelected || someInGroupSelected
                      ? 'border-midnight/50 bg-midnight/[0.02]'
                      : 'border-parchment-border'
                }`}
              >
                {/* Slim Single-Line Participant Header */}
                <div className="flex min-h-[48px] items-center gap-1.5 pr-1.5 pl-2.5">
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      toggleGroup(group);
                    }}
                    aria-label={`تحديد كل مهام ${group.userName}`}
                    className="flex h-11 w-10 shrink-0 items-center justify-center rounded-xl transition hover:bg-parchment/70"
                  >
                    <span
                      className={`flex h-5 w-5 items-center justify-center rounded-md border-2 transition ${
                        allInGroupSelected
                          ? 'border-midnight bg-midnight text-white'
                          : someInGroupSelected
                            ? 'border-midnight bg-midnight/15 text-midnight'
                            : 'border-parchment-outline bg-white'
                      }`}
                    >
                      {allInGroupSelected ? (
                        <Check className="h-3.5 w-3.5 stroke-[3]" />
                      ) : someInGroupSelected ? (
                        <Minus className="h-3.5 w-3.5 stroke-[3]" />
                      ) : null}
                    </span>
                  </button>

                  <button
                    type="button"
                    onClick={() => setExpandedUserId(isExpanded ? null : group.userId)}
                    className="flex min-h-[48px] min-w-0 flex-1 items-center gap-2 py-2 text-right"
                  >
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-sm font-bold text-ink-deep">{group.userName}</p>
                      {queryHasDigits && group.phone && (
                        <p className="truncate text-[10px] text-ink-muted">📱 {group.phone}</p>
                      )}
                    </div>

                    <span className="shrink-0 rounded-full bg-midnight/10 px-2 py-0.5 text-[11px] font-bold text-midnight">
                      {group.items.length === 1 ? 'مهمة واحدة' : `${group.items.length} مهام`}
                    </span>

                    <span className="shrink-0 rounded-full bg-gold-warm/20 px-2 py-0.5 text-[11px] font-bold text-midnight">
                      +{group.totalPoints}
                    </span>

                    {isExpanded ? (
                      <ChevronUp className="h-4 w-4 shrink-0 text-ink-muted" />
                    ) : (
                      <ChevronDown className="h-4 w-4 shrink-0 text-ink-muted" />
                    )}
                  </button>
                </div>

                {/* Expanded Pending Tasks for This Participant */}
                {isExpanded && (
                  <div className="space-y-2 border-t border-parchment-border bg-parchment/35 px-2.5 pt-2.5 pb-3">
                    <div className="flex flex-wrap items-center justify-between gap-2 px-1">
                      <span className="text-[11px] font-medium text-ink-muted">
                        {group.phone ? `📱 ${group.phone}` : 'بدون رقم مسجل'}
                      </span>
                      <button
                        type="button"
                        onClick={() => handleApproveGroup(group)}
                        className="inline-flex h-8 items-center gap-1 rounded-lg bg-status-approved px-2.5 text-[11px] font-bold text-white transition hover:opacity-95 active:scale-95"
                      >
                        <CheckCheck className="h-3.5 w-3.5" />
                        <span>اعتماد كل مهام الشخص ({group.items.length})</span>
                      </button>
                    </div>

                    <div className="space-y-1.5">
                      {group.items.map((sub) => {
                        const isChecked = selectedIds.has(sub.id);
                        const quizWeek = extractQuizWeekFromPeriodKey(sub.periodKey);
                        const isQuizSubmission = quizWeek !== null;
                        const quizAttemptsUsed = isQuizSubmission
                          ? Math.max(1, parseQuizAttemptsFromNote(sub.note).attemptsUsed)
                          : 0;
                        const retryReqReason = isQuizSubmission
                          ? parseQuizRetryRequestFromNote(sub.note)
                          : null;
                        const retryApproval = isQuizSubmission
                          ? parseQuizRetryApprovalFromAdminNote(sub.adminNote)
                          : null;
                        const grantedMax = retryApproval?.approved
                          ? Math.max(retryApproval.grantedAttempt ?? 2, quizAttemptsUsed + 1)
                          : 0;
                        const nextExtraAttempt = Math.max(
                          quizAttemptsUsed + 1,
                          grantedMax + 1,
                          2
                        );

                        return (
                          <div
                            key={sub.id}
                            className={`rounded-xl border bg-white p-2.5 transition ${
                              isChecked
                                ? 'border-midnight/60 ring-1 ring-midnight/15'
                                : retryReqReason
                                  ? 'border-amber-400/80 ring-1 ring-amber-200/70'
                                  : 'border-parchment-border'
                            }`}
                          >
                            <div className="flex items-start gap-2">
                              <button
                                type="button"
                                onClick={() => toggleSingle(sub.id)}
                                aria-label={`تحديد مهمة ${sub.taskTitle}`}
                                className="mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg hover:bg-parchment/70"
                              >
                                <span
                                  className={`flex h-5 w-5 items-center justify-center rounded-md border-2 transition ${
                                    isChecked
                                      ? 'border-midnight bg-midnight text-white'
                                      : 'border-parchment-outline bg-white'
                                  }`}
                                >
                                  {isChecked && <Check className="h-3.5 w-3.5 stroke-[3]" />}
                                </span>
                              </button>

                              <div className="min-w-0 flex-1 space-y-1">
                                <div className="flex items-start justify-between gap-2">
                                  <p className="text-xs font-bold leading-snug text-ink-deep">
                                    {sub.taskTitle}
                                  </p>
                                  <span className="shrink-0 rounded-full bg-gold-warm/20 px-2 py-0.5 text-[11px] font-bold text-midnight">
                                    +{sub.points}
                                  </span>
                                </div>
                                <p className="text-[11px] text-ink-muted">
                                  {formatTimestampArabic(sub.submittedAt)}
                                </p>
                                {retryReqReason && !retryApproval?.approved && !retryApproval?.used && (
                                  <div className="rounded-lg border border-amber-300 bg-amber-50 px-2.5 py-1.5 text-[11px] font-extrabold text-amber-950">
                                    🔁 طلب محاولة ثانية من المشارك — السبب: «{retryReqReason}»
                                  </div>
                                )}
                                {retryApproval?.approved && (
                                  <div className="rounded-lg border border-emerald-300 bg-emerald-50 px-2.5 py-1.5 text-[11px] font-bold text-emerald-900">
                                    {grantedMax <= 2
                                      ? `🔓 المحاولة الثانية مفتوحة للمشارك — السبب: «${retryApproval.reason}»`
                                      : `🔓 مفتوحة حتى المحاولة ${grantedMax} (إضافية) للمشارك — السبب: «${retryApproval.reason}»`}
                                  </div>
                                )}
                                {retryApproval?.used && (
                                  <div className="rounded-lg border border-midnight/20 bg-parchment/70 px-2.5 py-1.5 text-[11px] font-bold text-midnight">
                                    {(retryApproval.grantedAttempt ?? 2) <= 2
                                      ? `✓ تم استهلاك المحاولة الثانية — السبب: «${retryApproval.reason}»`
                                      : `✓ تم استهلاك المحاولة ${retryApproval.grantedAttempt} (إضافية) — السبب: «${retryApproval.reason}»`}
                                  </div>
                                )}
                                {(() => {
                                  const cleanNote = stripAutoQuizAnswersTag(sub.note).trim();
                                  if (!cleanNote) return null;
                                  return (
                                    <div className="rounded-lg bg-parchment-variant/65 px-2.5 py-1.5 text-[11px] text-ink-deep">
                                      ملاحظة: {cleanNote}
                                    </div>
                                  );
                                })()}

                                {(() => {
                                  const attemptScores = isQuizSubmission
                                    ? parseQuizAttemptsFromNote(sub.note).scores
                                    : [];
                                  const hasMultipleAttempts = attemptScores.length >= 2;
                                  const maxScoreVal = hasMultipleAttempts
                                    ? Math.max(...attemptScores)
                                    : sub.points;
                                  const defaultIdx = hasMultipleAttempts
                                    ? (() => {
                                        const matchSub = attemptScores.findIndex(
                                          (sc) => sc === sub.points
                                        );
                                        if (matchSub >= 0) return matchSub;
                                        const maxIdx = attemptScores.indexOf(maxScoreVal);
                                        return maxIdx >= 0 ? maxIdx : attemptScores.length - 1;
                                      })()
                                    : 0;
                                  const pickedIdx = hasMultipleAttempts
                                    ? Math.min(
                                        attemptScores.length - 1,
                                        Math.max(0, selectedAttemptIdxBySub[sub.id] ?? defaultIdx)
                                      )
                                    : 0;
                                  const pickedScore = hasMultipleAttempts
                                    ? attemptScores[pickedIdx]
                                    : sub.points;

                                  return (
                                    <>
                                      {hasMultipleAttempts && (
                                        <div className="rounded-lg border border-gold-warm/45 bg-gold-warm/10 p-2 space-y-1.5">
                                          <div className="text-[10.5px] font-extrabold text-midnight">
                                            🎯 اختر المحاولة المراد اعتماد نتيجتها ({attemptScores.length} محاولات):
                                          </div>
                                          <div className="flex flex-wrap gap-1.5">
                                            {attemptScores.map((sc, idx) => {
                                              const isPicked = idx === pickedIdx;
                                              const isTop = sc === maxScoreVal;
                                              return (
                                                <button
                                                  key={idx}
                                                  type="button"
                                                  data-testid={`pending_pick_attempt_${sub.id}_${idx + 1}`}
                                                  onClick={() =>
                                                    setSelectedAttemptIdxBySub((prev) => ({
                                                      ...prev,
                                                      [sub.id]: idx,
                                                    }))
                                                  }
                                                  className={`rounded-lg border px-2.5 py-1 text-[11px] font-extrabold transition ${
                                                    isPicked
                                                      ? 'border-midnight bg-midnight text-gold-bright shadow-xs'
                                                      : 'border-parchment-outline bg-white text-ink-deep hover:border-midnight/50'
                                                  }`}
                                                >
                                                  محاولة {idx + 1}: {sc} ن{isTop ? ' ★' : ''}
                                                </button>
                                              );
                                            })}
                                          </div>
                                        </div>
                                      )}

                                      <div className="grid grid-cols-2 gap-2 pt-1">
                                        <button
                                          type="button"
                                          onClick={() =>
                                            hasMultipleAttempts
                                              ? onApprove(sub, pickedScore, pickedIdx + 1)
                                              : onApprove(sub)
                                          }
                                          className="flex h-9 items-center justify-center gap-1 rounded-lg bg-status-approved text-xs font-bold text-white transition hover:opacity-95 active:scale-95"
                                        >
                                          <CheckCircle2 className="h-3.5 w-3.5" />
                                          <span>
                                            {hasMultipleAttempts
                                              ? `اعتماد م${pickedIdx + 1} (+${pickedScore})`
                                              : 'اعتماد'}
                                          </span>
                                        </button>
                                        <button
                                          type="button"
                                          onClick={() => onReject(sub)}
                                          className="flex h-9 items-center justify-center gap-1 rounded-lg border border-status-rejected text-xs font-bold text-status-rejected transition hover:bg-status-rejectedBg active:scale-95"
                                        >
                                          <XCircle className="h-3.5 w-3.5" />
                                          <span>رفض</span>
                                        </button>
                                      </div>
                                    </>
                                  );
                                })()}

                                {isQuizSubmission && quizWeek !== null && (
                                  <button
                                    type="button"
                                    data-testid={`pending_unlock_retry_${sub.id}`}
                                    onClick={() =>
                                      onApproveQuizRetryClick(
                                        sub,
                                        quizWeek,
                                        retryReqReason ?? retryApproval?.reason ?? null
                                      )
                                    }
                                    className="mt-1.5 flex h-9 w-full items-center justify-center gap-1.5 rounded-lg border border-midnight/30 bg-midnight/8 text-xs font-extrabold text-midnight transition hover:bg-midnight hover:text-white"
                                  >
                                    <Unlock className="h-3.5 w-3.5" />
                                    <span>
                                      {retryApproval?.approved
                                        ? `🔓 فتح محاولة إضافية (رفع الحد إلى ${nextExtraAttempt} محاولات)`
                                        : nextExtraAttempt <= 2
                                          ? '🔓 فتح المحاولة الثانية (مع تسجيل السبب)'
                                          : `🔓 فتح محاولة إضافية #${nextExtraAttempt} (مع تسجيل السبب)`}
                                    </span>
                                  </button>
                                )}
                              </div>
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

/* ---------------- Tab 1: Leaderboard & Youth Management ---------------- */
type SubmissionFilterKey = 'approved' | 'pending' | 'rejected' | 'all';

function normalizeArabicSearch(input: string): string {
  return input
    .trim()
    .toLowerCase()
    .replace(/[٠-٩]/g, (d) => String('٠١٢٣٤٥٦٧٨٩'.indexOf(d)))
    .replace(/[۰-۹]/g, (d) => String('۰۱۲۳۴۵۶۷۸۹'.indexOf(d)))
    .replace(/[\u064B-\u065F\u0670]/g, '')
    .replace(/[أإآ]/g, 'ا')
    .replace(/ة/g, 'ه')
    .replace(/ى/g, 'ي');
}

const ARABIC_MONTH_SEARCH_MAP: Array<{ month: number; aliases: string[] }> = [
  { month: 1, aliases: ['يناير', 'جانفي', 'jan', 'january'] },
  { month: 2, aliases: ['فبراير', 'فيفري', 'feb', 'february'] },
  { month: 3, aliases: ['مارس', 'mar', 'march'] },
  { month: 4, aliases: ['ابريل', 'افريل', 'apr', 'april'] },
  { month: 5, aliases: ['مايو', 'ماي', 'may'] },
  { month: 6, aliases: ['يونيو', 'جوان', 'jun', 'june'] },
  { month: 7, aliases: ['يوليو', 'جويلية', 'jul', 'july'] },
  { month: 8, aliases: ['اغسطس', 'اوت', 'aug', 'august'] },
  { month: 9, aliases: ['سبتمبر', 'sep', 'sept', 'september'] },
  { month: 10, aliases: ['اكتوبر', 'oct', 'october'] },
  { month: 11, aliases: ['نوفمبر', 'nov', 'november'] },
  { month: 12, aliases: ['ديسمبر', 'dec', 'december'] },
];

function formatRegistrationDateShort(epochMillis: number): string {
  if (!epochMillis || epochMillis <= 0) return '—';
  const dt = new Date(epochMillis);
  const dd = String(dt.getDate()).padStart(2, '0');
  const mm = String(dt.getMonth() + 1).padStart(2, '0');
  const yyyy = dt.getFullYear();
  return `${dd}/${mm}/${yyyy}`;
}

interface ParsedDateSearchQuery {
  day?: number;
  month?: number;
  year?: number;
}

function parseRegistrationDateQuery(rawQuery: string): ParsedDateSearchQuery | null {
  const norm = normalizeArabicSearch(rawQuery).replace(/\s+/g, ' ');
  if (!norm) return null;

  // 1) yyyy-mm-dd or yyyy/mm/dd
  const isoFull = /^(\d{4})[/\-.](\d{1,2})[/\-.](\d{1,2})$/.exec(norm);
  if (isoFull) {
    const year = Number(isoFull[1]);
    const month = Number(isoFull[2]);
    const day = Number(isoFull[3]);
    if (month >= 1 && month <= 12 && day >= 1 && day <= 31) {
      return { day, month, year };
    }
  }

  // 2) d/m or d/m/yy or d/m/yyyy (supports / - .)
  const dmy = /^(\d{1,2})[/\-.](\d{1,2})(?:[/\-.](\d{2,4}))?$/.exec(norm);
  if (dmy) {
    const day = Number(dmy[1]);
    const month = Number(dmy[2]);
    let year = dmy[3] ? Number(dmy[3]) : undefined;
    if (year !== undefined && year < 100) year += 2000;
    if (month >= 1 && month <= 12 && day >= 1 && day <= 31) {
      return { day, month, year };
    }
  }

  // 3) yyyy-mm or mm/yyyy
  const ym = /^(\d{4})[/\-.](\d{1,2})$/.exec(norm);
  if (ym) {
    const year = Number(ym[1]);
    const month = Number(ym[2]);
    if (month >= 1 && month <= 12) return { month, year };
  }
  const my = /^(\d{1,2})[/\-.](\d{4})$/.exec(norm);
  if (my) {
    const month = Number(my[1]);
    const year = Number(my[2]);
    if (month >= 1 && month <= 12) return { month, year };
  }

  // 4) "3 ديسمبر" or "3 ديسمبر 2026" or "ديسمبر 2026" or "ديسمبر"
  const dayMonthYear = /^(\d{1,2})\s+([^\d\s]+)(?:\s+(\d{2,4}))?$/.exec(norm);
  if (dayMonthYear) {
    const day = Number(dayMonthYear[1]);
    const word = dayMonthYear[2];
    let year = dayMonthYear[3] ? Number(dayMonthYear[3]) : undefined;
    if (year !== undefined && year < 100) year += 2000;
    const foundMonth = ARABIC_MONTH_SEARCH_MAP.find((m) =>
      m.aliases.some((a) => a === word || (word.length >= 3 && a.startsWith(word)))
    );
    if (foundMonth && day >= 1 && day <= 31) {
      return { day, month: foundMonth.month, year };
    }
  }

  const monthOnlyOrYear = /^([^\d\s]+)(?:\s+(\d{4}))?$/.exec(norm);
  if (monthOnlyOrYear && monthOnlyOrYear[1].length >= 3) {
    const word = monthOnlyOrYear[1];
    const year = monthOnlyOrYear[2] ? Number(monthOnlyOrYear[2]) : undefined;
    const foundMonth = ARABIC_MONTH_SEARCH_MAP.find((m) =>
      m.aliases.some((a) => a === word || a.startsWith(word))
    );
    if (foundMonth) {
      return { month: foundMonth.month, year };
    }
  }

  return null;
}

function matchesRegistrationDate(epochMillis: number, parsed: ParsedDateSearchQuery | null): boolean {
  if (!parsed || !epochMillis || epochMillis <= 0) return false;
  const dt = new Date(epochMillis);
  const day = dt.getDate();
  const month = dt.getMonth() + 1;
  const year = dt.getFullYear();
  if (parsed.day !== undefined && day !== parsed.day) return false;
  if (parsed.month !== undefined && month !== parsed.month) return false;
  if (parsed.year !== undefined && year !== parsed.year) return false;
  return true;
}

function matchesSubmissionDate(sub: TaskSubmission, parsed: ParsedDateSearchQuery | null): boolean {
  if (!parsed) return false;
  // 1) Check ISO daily periodKey (YYYY-MM-DD) when present
  const isoMatch = /^(\d{4})-(\d{2})-(\d{2})$/.exec(sub.periodKey.trim());
  if (isoMatch) {
    const pYear = Number(isoMatch[1]);
    const pMonth = Number(isoMatch[2]);
    const pDay = Number(isoMatch[3]);
    const dayOk = parsed.day === undefined || pDay === parsed.day;
    const monthOk = parsed.month === undefined || pMonth === parsed.month;
    const yearOk = parsed.year === undefined || pYear === parsed.year;
    if (dayOk && monthOk && yearOk) return true;
  }
  // 2) Check actual submission timestamp calendar date (covers weekly, once, and logged date)
  return matchesRegistrationDate(sub.submittedAt, parsed);
}

function shortAdminTaskChipLabel(title: string): string {
  if (title.includes('قراءة الإنجيل')) return 'الإنجيل';
  if (title.includes('الأجبية')) return 'الأجبية';
  if (title.includes('صلاة يسوع')) return 'صلاة يسوع';
  if (title.includes('الصوم الانقطاعي') && (title.includes('ميطان') || title.includes('مطان'))) {
    return 'الصوم';
  }
  if (title.includes('الصوم الانقطاعي')) return 'الصوم';
  if (title.includes('ميطان') || title.includes('مطان')) return 'المطانيات';
  if (title.includes('القداس')) return 'القداس';
  if (title.includes('كيهك')) return 'كيهك';
  if (title.includes('الاجتماع')) return 'الاجتماع';
  if (title.includes('تجسد الكلمة') && title.includes('قراءة')) return 'الكتاب';
  if (title.includes('المسابقة')) return 'المسابقة';
  if (title.includes('الاعتراف')) return 'الاعتراف';
  return title.length > 14 ? `${title.slice(0, 13)}…` : title;
}

function extractBonusDelta(sub: TaskSubmission): number {
  const fromAdminNote = sub.adminNote.match(/\(([+-]?\d+)\s*نقطة\)/);
  if (fromAdminNote) {
    const parsed = parseInt(fromAdminNote[1], 10);
    if (!Number.isNaN(parsed)) return parsed;
  }
  const fromTitle = sub.taskTitle.match(/\(([+-]?\d+)\)/);
  if (fromTitle) {
    const parsed = parseInt(fromTitle[1], 10);
    if (!Number.isNaN(parsed)) return parsed;
  }
  return sub.points;
}

const LeaderboardUsersTab: React.FC<{
  entries: LeaderboardEntry[];
  allUsers: YouthUser[];
  allTasks: ChallengeTask[];
  allSubmissions: TaskSubmission[];
  referralCodeByUserId?: Map<string, string>;
  onAdminUnlinkReferral?: (linkSubmissionId: string) => void;
  onUpdateSubmissionStatus: (
    id: string,
    newStatus: 'approved' | 'pending' | 'rejected',
    note?: string,
    overridePoints?: number,
    selectedAttemptNumber?: number
  ) => void;
  onSetQuizReviewVisibility: (submissionId: string, allowed: boolean) => Promise<boolean>;
  onFeedback: (msg: string) => void;
  onApproveQuizRetryClick: (
    sub: TaskSubmission,
    weekNumber: number,
    requestedReason: string | null
  ) => void;
  onAddUserClick: () => void;
  onBonusClick: (entry: LeaderboardEntry) => void;
  onEditBonusRecordClick: (
    entry: LeaderboardEntry,
    submission: TaskSubmission,
    delta: number
  ) => void;
  onDeleteBonusRecordClick: (
    entry: LeaderboardEntry,
    submission: TaskSubmission,
    delta: number
  ) => void;
  onEditUserClick: (entry: LeaderboardEntry) => void;
  onDeleteUserClick: (entry: LeaderboardEntry) => void;
  onNoPhoneFeedback: () => void;
  onExportParticipantExcel: (entry: LeaderboardEntry) => void;
}> = ({
  entries,
  allUsers,
  allTasks,
  allSubmissions,
  referralCodeByUserId,
  onAdminUnlinkReferral,
  onUpdateSubmissionStatus,
  onSetQuizReviewVisibility,
  onFeedback,
  onApproveQuizRetryClick,
  onAddUserClick,
  onBonusClick,
  onEditBonusRecordClick,
  onDeleteBonusRecordClick,
  onEditUserClick,
  onDeleteUserClick,
  onNoPhoneFeedback,
  onExportParticipantExcel,
}) => {
  const [query, setQuery] = useState('');
  const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null);
  const [expandedUserId, setExpandedUserId] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState<SubmissionFilterKey>('approved');
  const [showTop50ShareModal, setShowTop50ShareModal] = useState(false);
  const [copiedTop50, setCopiedTop50] = useState(false);
  const [reviewPreviewTarget, setReviewPreviewTarget] = useState<{
    userName: string;
    weekNumber: number;
    submission: TaskSubmission;
  } | null>(null);

  const activeTasks = useMemo(
    () => sortTasksInAppDisplayOrder(allTasks.filter((t) => t.isActive)),
    [allTasks]
  );

  const taskTitleById = useMemo(() => {
    const map = new Map<string, string>();
    allTasks.forEach((t) => map.set(t.id, t.title));
    return map;
  }, [allTasks]);

  const taskOrderById = useMemo(() => {
    const map = new Map<string, number>();
    allTasks.forEach((t) => map.set(t.id, t.sortOrder));
    return map;
  }, [allTasks]);

  const sortSubmissionsGroupedByTask = (list: TaskSubmission[]): TaskSubmission[] =>
    [...list].sort((a, b) => {
      const orderA = taskOrderById.get(a.taskId) ?? Number.MAX_SAFE_INTEGER;
      const orderB = taskOrderById.get(b.taskId) ?? Number.MAX_SAFE_INTEGER;
      if (orderA !== orderB) return orderA - orderB;
      const titleCmp = a.taskTitle.localeCompare(b.taskTitle, 'ar');
      if (titleCmp !== 0) return titleCmp;
      if (a.taskId !== b.taskId) return a.taskId.localeCompare(b.taskId);
      return b.submittedAt - a.submittedAt;
    });

  const submissionsByUser = useMemo(() => {
    const isTrialNow = FastCalendar.isTrialMode();
    const counted = isTrialNow
      ? allSubmissions
      : allSubmissions.filter((s) => FastCalendar.isOfficialSubmission(s));

    const map = new Map<string, TaskSubmission[]>();
    for (const sub of counted) {
      if (sub.points === 0 && sub.periodKey.startsWith('BONUS_')) continue;
      if (isReferralLinkSubmission(sub)) continue;
      const list = map.get(sub.userId);
      if (list) list.push(sub);
      else map.set(sub.userId, [sub]);
    }
    for (const list of map.values()) {
      list.sort((a, b) => b.submittedAt - a.submittedAt);
    }
    return map;
  }, [allSubmissions]);

  const bonusRecordsByUser = useMemo(() => {
    const map = new Map<string, Array<{ submission: TaskSubmission; delta: number }>>();
    for (const sub of allSubmissions) {
      if (!sub.periodKey.startsWith('BONUS_') || sub.status === 'rejected') continue;
      const item = { submission: sub, delta: extractBonusDelta(sub) };
      const list = map.get(sub.userId);
      if (list) list.push(item);
      else map.set(sub.userId, [item]);
    }
    for (const list of map.values()) {
      list.sort((a, b) => b.submission.submittedAt - a.submission.submittedAt);
    }
    return map;
  }, [allSubmissions]);

  const normalizedQuery = useMemo(() => normalizeArabicSearch(query), [query]);
  const parsedDateQuery = useMemo(() => parseRegistrationDateQuery(query), [query]);
  const todayDateQuery = useMemo<ParsedDateSearchQuery>(() => {
    const now = new Date();
    return {
      day: now.getDate(),
      month: now.getMonth() + 1,
      year: now.getFullYear(),
    };
  }, []);
  const todayDateLabel = useMemo(() => {
    const dd = String(todayDateQuery.day).padStart(2, '0');
    const mm = String(todayDateQuery.month).padStart(2, '0');
    return `${dd}/${mm}/${todayDateQuery.year}`;
  }, [todayDateQuery]);

  const isReferralBonusFilter = selectedTaskId === REFERRAL_BONUS_FILTER_ID;
  const isNewParticipantsFilter = selectedTaskId === NEW_PARTICIPANTS_FILTER_ID;
  const effectiveNewDateQuery = parsedDateQuery ?? todayDateQuery;
  const selectedTask = useMemo(
    () =>
      selectedTaskId && !isReferralBonusFilter && !isNewParticipantsFilter
        ? activeTasks.find((t) => t.id === selectedTaskId) ?? null
        : null,
    [activeTasks, selectedTaskId, isReferralBonusFilter, isNewParticipantsFilter]
  );

  const { allChipCount, referralBonusUsersCount, newParticipantsCount, taskMatchedUsersCountById } =
    useMemo(() => {
      let allCount = 0;
      let refCount = 0;
      let newUsersCount = 0;
      const taskCounts = new Map<string, number>();

      for (const entry of entries) {
        const userSubs = submissionsByUser.get(entry.user.id) ?? [];
        const validTaskSubs = userSubs.filter(
          (s) =>
            s.status !== 'rejected' &&
            !isSystemOrBonusSubmission(s) &&
            (!parsedDateQuery || matchesSubmissionDate(s, parsedDateQuery))
        );

        if (!parsedDateQuery || validTaskSubs.length > 0) {
          allCount += 1;
        }

        if (
          userSubs.some(
            (s) =>
              s.status === 'approved' &&
              isReferralBonusSubmission(s) &&
              (!parsedDateQuery || matchesSubmissionDate(s, parsedDateQuery))
          )
        ) {
          refCount += 1;
        }

        if (matchesRegistrationDate(entry.user.createdAt, effectiveNewDateQuery)) {
          newUsersCount += 1;
        }

        const seenTasksForUser = new Set<string>();
        for (const s of validTaskSubs) {
          if (!seenTasksForUser.has(s.taskId)) {
            seenTasksForUser.add(s.taskId);
            taskCounts.set(s.taskId, (taskCounts.get(s.taskId) ?? 0) + 1);
          }
        }
      }

      return {
        allChipCount: allCount,
        referralBonusUsersCount: refCount,
        newParticipantsCount: newUsersCount,
        taskMatchedUsersCountById: taskCounts,
      };
    }, [entries, submissionsByUser, parsedDateQuery, effectiveNewDateQuery]);

  const filteredWithMatches = useMemo(() => {
    const rawQ = query.trim();
    const digitsQ = normalizeDigits(rawQ);
    const mapped = entries
      .map((entry) => {
        const userSubs = submissionsByUser.get(entry.user.id) ?? [];
        const validTaskSubs = userSubs.filter(
          (s) => s.status !== 'rejected' && !isSystemOrBonusSubmission(s)
        );

        // New Participants filter: strictly matches registration date (createdAt),
        // showing BOTH those who completed tasks on that date and those who didn't.
        if (isNewParticipantsFilter) {
          if (!matchesRegistrationDate(entry.user.createdAt, effectiveNewDateQuery)) {
            return null;
          }
          const sameDateTaskSubs = validTaskSubs.filter((s) =>
            matchesSubmissionDate(s, effectiveNewDateQuery)
          );

          if (normalizedQuery && !parsedDateQuery) {
            const userRefCode = referralCodeByUserId?.get(entry.user.id) ?? '';
            const nameOrPhoneMatch =
              normalizeArabicSearch(entry.user.fullName).includes(normalizedQuery) ||
              entry.user.phone.includes(rawQ) ||
              (digitsQ.length > 0 && normalizeDigits(entry.user.phone).includes(digitsQ)) ||
              (digitsQ.length > 0 && userRefCode.includes(digitsQ));

            const queryTaskSubs = sameDateTaskSubs.filter((s) => {
              const liveTitle = taskTitleById.get(s.taskId) ?? '';
              return (
                normalizeArabicSearch(s.taskTitle).includes(normalizedQuery) ||
                normalizeArabicSearch(liveTitle).includes(normalizedQuery)
              );
            });

            if (!nameOrPhoneMatch && queryTaskSubs.length === 0) return null;

            return {
              entry,
              matchedTaskSubs: queryTaskSubs.length > 0 ? queryTaskSubs : sameDateTaskSubs,
              matchedByDate: true,
            };
          }

          return {
            entry,
            matchedTaskSubs: sameDateTaskSubs,
            matchedByDate: true,
          };
        }

        // If a specific filter chip is selected, user MUST satisfy that filter
        let chipMatchedSubs: TaskSubmission[] = [];
        if (isReferralBonusFilter) {
          chipMatchedSubs = userSubs.filter(
            (s) => s.status === 'approved' && isReferralBonusSubmission(s)
          );
          if (chipMatchedSubs.length === 0) return null;
        } else if (selectedTaskId) {
          chipMatchedSubs = validTaskSubs.filter((s) => s.taskId === selectedTaskId);
          if (chipMatchedSubs.length === 0) return null;
        }

        if (!normalizedQuery) {
          return {
            entry,
            matchedTaskSubs: chipMatchedSubs,
            matchedByDate: false,
          };
        }

        // Date query searches strictly by task execution date (NOT registration date)
        if (parsedDateQuery) {
          const datePool = selectedTaskId ? chipMatchedSubs : validTaskSubs;
          const dateMatchedSubs = datePool.filter((s) =>
            matchesSubmissionDate(s, parsedDateQuery)
          );
          if (dateMatchedSubs.length === 0) return null;
          return {
            entry,
            matchedTaskSubs: dateMatchedSubs,
            matchedByDate: true,
          };
        }

        const userRefCode = referralCodeByUserId?.get(entry.user.id) ?? '';
        const nameOrPhoneMatch =
          normalizeArabicSearch(entry.user.fullName).includes(normalizedQuery) ||
          entry.user.phone.includes(rawQ) ||
          (digitsQ.length > 0 && normalizeDigits(entry.user.phone).includes(digitsQ)) ||
          (digitsQ.length > 0 && userRefCode.includes(digitsQ));

        const queryTaskSubs = (selectedTaskId ? chipMatchedSubs : validTaskSubs).filter((s) => {
          const isRefBonus = isReferralBonusSubmission(s);
          const liveTitle = isRefBonus
            ? REFERRAL_BONUS_FILTER_LABEL
            : taskTitleById.get(s.taskId) ?? '';
          return (
            normalizeArabicSearch(s.taskTitle).includes(normalizedQuery) ||
            normalizeArabicSearch(liveTitle).includes(normalizedQuery) ||
            (isRefBonus && normalizeArabicSearch(s.note ?? '').includes(normalizedQuery))
          );
        });

        if (!nameOrPhoneMatch && queryTaskSubs.length === 0) return null;

        return {
          entry,
          matchedTaskSubs: queryTaskSubs.length > 0 ? queryTaskSubs : chipMatchedSubs,
          matchedByDate: false,
        };
      })
      .filter(
        (
          item
        ): item is {
          entry: LeaderboardEntry;
          matchedTaskSubs: TaskSubmission[];
          matchedByDate: boolean;
        } => item !== null
      );

    if (isNewParticipantsFilter) {
      mapped.sort((a, b) => {
        const aHas = a.matchedTaskSubs.length > 0 ? 1 : 0;
        const bHas = b.matchedTaskSubs.length > 0 ? 1 : 0;
        if (bHas !== aHas) return bHas - aHas;
        if (b.entry.totalApprovedPoints !== a.entry.totalApprovedPoints) {
          return b.entry.totalApprovedPoints - a.entry.totalApprovedPoints;
        }
        if (b.matchedTaskSubs.length !== a.matchedTaskSubs.length) {
          return b.matchedTaskSubs.length - a.matchedTaskSubs.length;
        }
        return b.entry.user.createdAt - a.entry.user.createdAt;
      });
    }

    return mapped;
  }, [
    entries,
    submissionsByUser,
    referralCodeByUserId,
    selectedTaskId,
    isReferralBonusFilter,
    isNewParticipantsFilter,
    effectiveNewDateQuery,
    normalizedQuery,
    parsedDateQuery,
    query,
    taskTitleById,
  ]);

  const newParticipantsDoneCount = useMemo(
    () => (isNewParticipantsFilter ? filteredWithMatches.filter((r) => r.matchedTaskSubs.length > 0).length : 0),
    [isNewParticipantsFilter, filteredWithMatches]
  );
  const newParticipantsNotDoneCount = isNewParticipantsFilter
    ? filteredWithMatches.length - newParticipantsDoneCount
    : 0;

  const hasActiveFilter = Boolean(normalizedQuery || selectedTaskId);
  const datePickerInputRef = useRef<HTMLInputElement | null>(null);
  const [showInactivityPanel, setShowInactivityPanel] = useState(false);

  const atRiskInactiveUsers = useMemo(
    () => findAtRiskInactiveUsers(allUsers, allSubmissions),
    [allUsers, allSubmissions]
  );

  const inactivityByUserId = useMemo(() => {
    const map = new Map<string, UserInactivityStatus>();
    for (const u of allUsers) {
      map.set(u.id, evaluateUserInactivity(u, allSubmissions));
    }
    return map;
  }, [allUsers, allSubmissions]);

  const top50ShareMessage = useMemo(
    () => buildTop50LeaderboardShareMessage(entries),
    [entries]
  );

  const handleCopyTop50 = async () => {
    try {
      await navigator.clipboard.writeText(top50ShareMessage);
      setCopiedTop50(true);
      onFeedback('تم نسخ قائمة الأبطال الكاملة بإجمالي النقاط — جاهزة للصق على الجروب 📋');
      window.setTimeout(() => setCopiedTop50(false), 2400);
    } catch {
      onFeedback('تعذّر النسخ التلقائي — يمكنك نسخ النص مباشرة من الصندوق');
    }
  };

  const handleShareTop50WhatsApp = () => {
    const waUrl = `https://wa.me/?text=${encodeURIComponent(top50ShareMessage)}`;
    window.open(waUrl, '_blank', 'noopener,noreferrer');
  };

  const handleShareTop50Native = async () => {
    if (typeof navigator !== 'undefined' && typeof navigator.share === 'function') {
      try {
        await navigator.share({
          title: 'قائمة أبطال تحدي طريق المزود الكاملة',
          text: top50ShareMessage,
        });
        return;
      } catch {
        // User canceled or native share unsupported; fall back to WhatsApp
      }
    }
    handleShareTop50WhatsApp();
  };

  return (
    <div className="space-y-2.5">
      {reviewPreviewTarget && (
        <AutoWeeklyQuizModal
          quiz={getAutoWeeklyQuiz(reviewPreviewTarget.weekNumber)}
          userId={reviewPreviewTarget.submission.userId}
          adminPreview
          completedPoints={reviewPreviewTarget.submission.points}
          reviewParticipantName={reviewPreviewTarget.userName}
          reviewSubmissionNote={reviewPreviewTarget.submission.note}
          onClose={() => setReviewPreviewTarget(null)}
        />
      )}

      {showTop50ShareModal && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-midnight-dark/70 p-3 backdrop-blur-xs"
          onClick={() => setShowTop50ShareModal(false)}
        >
          <div
            data-testid="admin_share_top50_modal"
            className="flex max-h-[88dvh] w-full max-w-[540px] flex-col overflow-hidden rounded-[22px] border border-gold-warm/45 bg-parchment shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between gap-2 bg-midnight px-4 py-3 text-white">
              <div className="min-w-0">
                <h3 className="text-sm font-extrabold text-gold-bright">
                  مشاركة قائمة الأبطال الكاملة 🏆
                </h3>
                <p className="text-[11px] text-white/85">
                  الترتيب الكامل مع إجمالي النقاط — صيغة محمّسة جاهزة لجروب المتحدين
                </p>
              </div>
              <button
                type="button"
                onClick={() => setShowTop50ShareModal(false)}
                aria-label="إغلاق"
                className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-white/10 text-white hover:bg-white/20"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto p-3.5">
              <div className="mb-2 flex items-center justify-between gap-2 text-[11px] font-bold text-ink-muted">
                <span>
                  عدد الأبطال في القائمة: {entries.length} بطل
                </span>
                <span className="rounded-full bg-status-approvedBg px-2 py-0.5 text-[10px] font-extrabold text-status-approved">
                  شامل إجمالي النقاط ✓
                </span>
              </div>
              <pre
                dir="rtl"
                className="whitespace-pre-wrap rounded-2xl border border-parchment-outline bg-white p-3.5 font-sans text-xs leading-relaxed text-ink-deep shadow-2xs select-all"
              >
                {top50ShareMessage}
              </pre>
            </div>

            <div className="grid grid-cols-2 gap-2 border-t border-parchment-border bg-white p-3">
              <button
                type="button"
                data-testid="share_top50_whatsapp_button"
                onClick={handleShareTop50Native}
                className="inline-flex h-11 items-center justify-center gap-1.5 rounded-xl bg-status-approved px-3 text-xs font-extrabold text-white shadow-xs transition hover:opacity-95 active:scale-[0.98]"
              >
                <Share2 className="h-4 w-4" />
                <span>مشاركة على واتساب</span>
              </button>
              <button
                type="button"
                data-testid="copy_top50_button"
                onClick={() => void handleCopyTop50()}
                className="inline-flex h-11 items-center justify-center gap-1.5 rounded-xl border border-midnight/30 bg-midnight px-3 text-xs font-extrabold text-gold-bright shadow-xs transition hover:opacity-95 active:scale-[0.98]"
              >
                {copiedTop50 ? <Check className="h-4 w-4" /> : <Copy className="h-4 w-4" />}
                <span>{copiedTop50 ? 'تم النسخ ✓' : 'نسخ القائمة'}</span>
              </button>
            </div>
          </div>
        </div>
      )}

      <div className="space-y-2 rounded-[18px] bg-midnight p-3.5 text-white shadow-sm">
        <h2 className="text-base font-bold text-gold-bright">
          لوحة الأبطال الحصرية وإدارة الشباب 🏆
        </h2>
        <p className="text-xs leading-relaxed text-white/90">
          {FastCalendar.isTrialMode()
            ? 'الوضع التجريبي مفعل حالياً 🧪 • اضغط على أي اسم لفتح التفاصيل والإجراءات.'
            : 'الترتيب الرسمي الحصري (30/11/2026 — 5/1/2027) • يُحذف تلقائياً من يتجاوز 5 أيام بدون تفاعل بعد تنبيه يوم 4 و 5.'}
        </p>
        <div className="grid grid-cols-3 gap-1.5 sm:gap-2">
          <button
            type="button"
            onClick={onAddUserClick}
            data-testid="admin_add_new_user_button"
            className="col-span-1 flex min-h-12 flex-col items-center justify-center gap-0.5 rounded-xl bg-gold-warm px-1.5 py-1.5 text-center text-[10.5px] font-extrabold leading-[1.2] text-midnight-dark transition hover:bg-gold-bright active:scale-[0.99] sm:text-xs"
          >
            <UserPlus className="h-4 w-4 shrink-0" />
            <span>إضافة مشترك</span>
          </button>
          <button
            type="button"
            onClick={() => setShowInactivityPanel((v) => !v)}
            data-testid="admin_inactivity_toggle_button"
            aria-expanded={showInactivityPanel}
            className={`col-span-1 flex min-h-12 flex-col items-center justify-center gap-0.5 rounded-xl border px-1.5 py-1.5 text-center text-[10.5px] font-extrabold leading-[1.2] transition active:scale-[0.99] sm:text-xs ${
              showInactivityPanel
                ? 'border-rose-300 bg-rose-600 text-white shadow-xs'
                : atRiskInactiveUsers.length > 0
                  ? 'border-rose-300/80 bg-rose-500/25 text-rose-100 hover:bg-rose-500/35'
                  : 'border-white/25 bg-white/10 text-white/90 hover:bg-white/15'
            }`}
          >
            <div className="flex items-center gap-1">
              <Clock className="h-3.5 w-3.5 shrink-0" />
              <span
                className={`rounded-full px-1.5 py-0 text-[9.5px] font-extrabold ${
                  atRiskInactiveUsers.length > 0
                    ? 'bg-rose-500 text-white'
                    : 'bg-white/20 text-white'
                }`}
              >
                {atRiskInactiveUsers.length}
              </span>
            </div>
            <span>غير متفاعلين</span>
          </button>
          <button
            type="button"
            onClick={() => setShowTop50ShareModal(true)}
            data-testid="admin_share_top50_button"
            className="col-span-1 flex min-h-12 flex-col items-center justify-center gap-0.5 rounded-xl border border-emerald-300/70 bg-emerald-500/25 px-1.5 py-1.5 text-center text-[10.5px] font-extrabold leading-[1.2] text-emerald-100 transition hover:bg-emerald-500/35 active:scale-[0.99] sm:text-xs"
          >
            <Share2 className="h-4 w-4 shrink-0 text-emerald-200" />
            <span>مشاركة الترتيب</span>
          </button>
        </div>
      </div>

      {/* Automatic Day 4 & Day 5 Inactivity Alert Panel (closed by default; opens on button tap) */}
      {showInactivityPanel && (
        <div
          data-testid="admin_inactivity_risk_panel"
          className={`space-y-2 rounded-[16px] border p-3 shadow-2xs ${
            atRiskInactiveUsers.length > 0
              ? 'border-rose-300 bg-rose-50/90'
              : 'border-emerald-300/80 bg-emerald-50/80'
          }`}
        >
          <div className="flex items-center justify-between gap-2">
            <span
              className={`text-xs font-extrabold ${
                atRiskInactiveUsers.length > 0 ? 'text-rose-900' : 'text-emerald-900'
              }`}
            >
              {atRiskInactiveUsers.length > 0
                ? `🚨 غير المتفاعلين (يوم 4 و 5) — ${atRiskInactiveUsers.length} مشارك قبل الحذف التلقائي`
                : '✅ قائمة غير المتفاعلين (يوم 4 و 5)'}
            </span>
            <button
              type="button"
              onClick={() => setShowInactivityPanel(false)}
              aria-label="إغلاق قائمة غير المتفاعلين"
              className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-white/80 text-ink-muted transition hover:bg-white hover:text-midnight"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          </div>
          {atRiskInactiveUsers.length === 0 ? (
            <p className="text-[11px] font-semibold text-emerald-800">
              لا يوجد مشاركون في مرحلة الخمول (يوم 4 أو 5 بدون تفاعل) حالياً — الجميع نشط! 🎉
            </p>
          ) : (
            <div className="space-y-1.5">
              {atRiskInactiveUsers.map((st) => {
                const isDay5 = st.stage === 'warning_day_5';
                return (
                  <div
                    key={st.user.id}
                    className="flex items-center justify-between gap-2 rounded-xl border border-rose-200/80 bg-white px-2.5 py-1.5"
                  >
                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-center gap-1.5">
                        <span className="truncate text-xs font-bold text-ink-deep">
                          {st.user.fullName}
                        </span>
                        <span
                          className={`shrink-0 rounded-full px-1.5 py-0.5 text-[9.5px] font-extrabold text-white ${
                            isDay5 ? 'bg-rose-600' : 'bg-amber-600'
                          }`}
                        >
                          {isDay5 ? 'اليوم 5 — يُحذف آخر اليوم' : 'اليوم 4 بدون تفاعل'}
                        </span>
                      </div>
                      <p className="text-[10px] text-ink-muted">
                        آخر نشاط: {st.lastActivityIso}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => {
                        if (!st.user.phone.trim()) {
                          onNoPhoneFeedback();
                        } else {
                          openWhatsAppChat(st.user.phone, buildInactivityWhatsAppMessage(st));
                        }
                      }}
                      className="inline-flex shrink-0 items-center gap-1 rounded-lg bg-whatsapp px-2.5 py-1.5 text-[10.5px] font-bold text-white transition hover:opacity-95"
                    >
                      <MessageCircle className="h-3.5 w-3.5" />
                      <span>تذكير واتساب</span>
                    </button>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* Search by Name, Phone, Share Code, Task Name, or Task Execution Date */}
      <div className="relative">
        <Search className="pointer-events-none absolute right-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-ink-muted" />
        <input
          type="text"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          data-testid="admin_search_users_input"
          placeholder="بحث بالاسم أو الموبايل أو كود الشير أو المهمة أو التاريخ..."
          className="h-11 w-full rounded-xl border border-parchment-outline bg-white pr-10 pl-20 text-sm outline-none focus:border-midnight"
        />
        <input
          ref={datePickerInputRef}
          type="date"
          aria-label="اختيار تاريخ تنفيذ المهام"
          className="pointer-events-none absolute left-2 top-1/2 h-1 w-1 -translate-y-1/2 opacity-0"
          onChange={(e) => {
            const val = e.target.value;
            if (!val) return;
            const parts = val.split('-');
            if (parts.length === 3) {
              setQuery(`${parts[2]}/${parts[1]}/${parts[0]}`);
            }
          }}
        />
        <div className="absolute left-1.5 top-1/2 flex -translate-y-1/2 items-center gap-0.5">
          {query && (
            <button
              type="button"
              onClick={() => setQuery('')}
              aria-label="مسح البحث"
              className="flex h-8 w-8 items-center justify-center rounded-full text-ink-muted hover:bg-parchment"
            >
              <X className="h-4 w-4" />
            </button>
          )}
          <button
            type="button"
            data-testid="admin_search_date_picker_button"
            title="اختر تاريخ تنفيذ المهام"
            aria-label="اختر تاريخ تنفيذ المهام"
            onClick={() => {
              const el = datePickerInputRef.current;
              if (!el) return;
              if (typeof el.showPicker === 'function') {
                el.showPicker();
              } else {
                el.focus();
                el.click();
              }
            }}
            className={`flex h-8 w-8 items-center justify-center rounded-full transition ${
              parsedDateQuery
                ? 'bg-midnight text-gold-bright shadow-2xs'
                : 'text-midnight hover:bg-parchment'
            }`}
          >
            <Calendar className="h-4 w-4" />
          </button>
        </div>
      </div>

      {/* Quick-Pick Task Filter Chips (Unified Color, App Order: All -> Referral -> Daily -> Weekly -> Once -> New) */}
      {(activeTasks.length > 0 || referralBonusUsersCount > 0 || newParticipantsCount > 0) && (
        <div className="flex flex-wrap items-center gap-1">
          <button
            type="button"
            onClick={() => setSelectedTaskId(null)}
            className={`whitespace-nowrap rounded-full border px-2 py-0.5 text-[10.5px] font-bold leading-snug transition ${
              selectedTaskId === null
                ? 'border-midnight bg-midnight text-gold-bright shadow-2xs'
                : 'border-parchment-outline bg-white text-midnight hover:bg-parchment/70'
            }`}
          >
            الكل ({allChipCount})
          </button>
          <button
            type="button"
            data-testid="task_filter_chip_referral_bonus_150"
            onClick={() =>
              setSelectedTaskId(isReferralBonusFilter ? null : REFERRAL_BONUS_FILTER_ID)
            }
            className={`whitespace-nowrap rounded-full border px-2 py-0.5 text-[10.5px] font-bold leading-snug transition ${
              isReferralBonusFilter
                ? 'border-midnight bg-midnight text-gold-bright shadow-2xs'
                : 'border-parchment-outline bg-white text-midnight hover:bg-parchment/70'
            }`}
          >
            {REFERRAL_BONUS_CHIP_SHORT_LABEL} ({referralBonusUsersCount})
          </button>
          {activeTasks.map((task) => {
            const active = selectedTaskId === task.id;
            const taskCount = taskMatchedUsersCountById.get(task.id) ?? 0;
            return (
              <button
                key={task.id}
                type="button"
                data-testid={`task_filter_chip_${task.id}`}
                onClick={() => setSelectedTaskId(active ? null : task.id)}
                className={`whitespace-nowrap rounded-full border px-2 py-0.5 text-[10.5px] font-bold leading-snug transition ${
                  active
                    ? 'border-midnight bg-midnight text-gold-bright shadow-2xs'
                    : 'border-parchment-outline bg-white text-midnight hover:bg-parchment/70'
                }`}
              >
                {shortAdminTaskChipLabel(task.title)} ({taskCount})
              </button>
            );
          })}
          <button
            type="button"
            data-testid="task_filter_chip_new_participants"
            onClick={() =>
              setSelectedTaskId(isNewParticipantsFilter ? null : NEW_PARTICIPANTS_FILTER_ID)
            }
            className={`whitespace-nowrap rounded-full border px-2 py-0.5 text-[10.5px] font-bold leading-snug transition ${
              isNewParticipantsFilter
                ? 'border-midnight bg-midnight text-gold-bright shadow-2xs'
                : 'border-parchment-outline bg-white text-midnight hover:bg-parchment/70'
            }`}
          >
            {NEW_PARTICIPANTS_CHIP_LABEL} ({newParticipantsCount})
          </button>
        </div>
      )}

      {/* Active Search / Task / Execution Date / New Participants Filter Summary */}
      {hasActiveFilter && (
        <div className="flex items-center justify-between gap-2 rounded-xl border border-gold-warm/50 bg-gold-warm/10 px-3 py-2 text-xs">
          <span className="font-bold text-midnight">
            {isNewParticipantsFilter && parsedDateQuery
              ? `المشتركون الجدد بتاريخ «${query.trim()}»: ${filteredWithMatches.length} مشترك (نفّذوا مهام: ${newParticipantsDoneCount} • لم ينفذوا: ${newParticipantsNotDoneCount})`
              : isNewParticipantsFilter
                ? `المشتركون الجدد اليوم (${todayDateLabel}): ${filteredWithMatches.length} مشترك (نفّذوا مهام: ${newParticipantsDoneCount} • لم ينفذوا: ${newParticipantsNotDoneCount})`
                : parsedDateQuery && isReferralBonusFilter
                  ? `حاصلون على «${REFERRAL_BONUS_FILTER_LABEL}» بتاريخ «${query.trim()}»: ${filteredWithMatches.length} من ${entries.length} مشارك`
                  : parsedDateQuery && selectedTask
                    ? `نفّذوا «${shortAdminTaskChipLabel(selectedTask.title)}» بتاريخ «${query.trim()}»: ${filteredWithMatches.length} من ${entries.length} مشارك`
                    : parsedDateQuery
                      ? `نفّذوا مهام بتاريخ «${query.trim()}»: ${filteredWithMatches.length} من ${entries.length} مشارك`
                      : isReferralBonusFilter
                        ? `حاصلون على «${REFERRAL_BONUS_FILTER_LABEL}»: ${filteredWithMatches.length} من ${entries.length} مشارك`
                        : selectedTask
                          ? `أتمّوا «${shortAdminTaskChipLabel(selectedTask.title)}»: ${filteredWithMatches.length} من ${entries.length} مشارك`
                          : `نتائج البحث: ${filteredWithMatches.length} من ${entries.length} مشارك`}
          </span>
          <button
            type="button"
            onClick={() => {
              setQuery('');
              setSelectedTaskId(null);
            }}
            className="shrink-0 rounded-lg bg-white px-2.5 py-1 text-[11px] font-bold text-midnight shadow-2xs hover:bg-parchment"
          >
            مسح
          </button>
        </div>
      )}

      {filteredWithMatches.length === 0 ? (
        <div className="rounded-2xl border border-parchment-border bg-white p-6 text-center text-sm text-ink-muted">
          {isNewParticipantsFilter
            ? 'لا يوجد مشتركون جدد مسجّلون في هذا التاريخ — يمكنك اختيار تاريخ آخر من أيقونة التقويم أعلاه.'
            : 'لا يوجد مشاركون مطابقون للبحث.'}
        </div>
      ) : (
        <div className="space-y-2">
          {filteredWithMatches.map(({ entry, matchedTaskSubs, matchedByDate }) => {
            const isTop10 = entry.rank >= 1 && entry.rank <= FastCalendar.TOP_PRIZE_RANKS;
            const isExpanded = expandedUserId === entry.user.id;
            const medalBg =
              entry.rank === 1
                ? 'bg-medal-gold'
                : entry.rank === 2
                  ? 'bg-medal-silver'
                  : entry.rank === 3
                    ? 'bg-medal-bronze'
                    : isTop10
                      ? 'bg-midnight'
                      : 'bg-parchment-outline';
            const borderClass = isExpanded
              ? 'border-gold-warm shadow-sm'
              : entry.rank === 1
                ? 'border-medal-gold'
                : entry.rank === 2
                  ? 'border-medal-silver'
                  : entry.rank === 3
                    ? 'border-medal-bronze'
                    : 'border-parchment-border';

            const matchedTaskSummary = (() => {
              if (matchedTaskSubs.length === 0) return null;
              const countsByTitle = new Map<string, number>();
              matchedTaskSubs.forEach((s) => {
                const title = isReferralBonusSubmission(s)
                  ? REFERRAL_BONUS_FILTER_LABEL
                  : shortAdminTaskChipLabel(taskTitleById.get(s.taskId) ?? s.taskTitle);
                countsByTitle.set(title, (countsByTitle.get(title) ?? 0) + 1);
              });
              return Array.from(countsByTitle.entries())
                .map(([t, c]) => (c > 1 ? `${t} (${c}×)` : t))
                .join(' • ');
            })();

            const joinedShortDate = formatRegistrationDateShort(entry.user.createdAt);

            return (
              <div
                key={entry.user.id}
                className={`overflow-hidden rounded-[16px] border bg-white transition ${borderClass}`}
              >
                {/* Compact Summary Row */}
                <button
                  type="button"
                  onClick={() => {
                    if (isExpanded) {
                      setExpandedUserId(null);
                    } else {
                      setExpandedUserId(entry.user.id);
                      const rawSubs = submissionsByUser.get(entry.user.id) ?? [];
                      const activeDateScope = parsedDateQuery ?? (isNewParticipantsFilter ? todayDateQuery : null);
                      const dateScopedRaw = activeDateScope
                        ? rawSubs.filter((s) => matchesSubmissionDate(s, activeDateScope))
                        : rawSubs;
                      const scopedSubs = isNewParticipantsFilter
                        ? dateScopedRaw.filter((s) => !isSystemOrBonusSubmission(s))
                        : isReferralBonusFilter
                          ? dateScopedRaw.filter((s) => isReferralBonusSubmission(s))
                          : selectedTaskId
                            ? dateScopedRaw.filter(
                                (s) => s.taskId === selectedTaskId && !isSystemOrBonusSubmission(s)
                              )
                            : parsedDateQuery
                              ? dateScopedRaw.filter((s) => !isSystemOrBonusSubmission(s))
                              : matchedTaskSubs.length > 0
                                ? (() => {
                                    const ids = new Set(matchedTaskSubs.map((s) => s.taskId));
                                    return dateScopedRaw.filter(
                                      (s) => ids.has(s.taskId) && !isSystemOrBonusSubmission(s)
                                    );
                                  })()
                                : dateScopedRaw;
                      const hasApproved = scopedSubs.some((s) => s.status === 'approved');
                      setStatusFilter(hasApproved ? 'approved' : 'all');
                    }
                  }}
                  className="flex w-full items-center gap-2 px-2.5 py-1.5 text-right transition hover:bg-parchment/40"
                >
                  <div
                    className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-[10.5px] font-extrabold text-white ${medalBg}`}
                  >
                    #{entry.rank}
                  </div>

                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-x-1.5 gap-y-0.5">
                      <span className="truncate text-[13px] font-bold text-ink-deep">
                        {entry.user.fullName}
                      </span>
                      {entry.isTied && (
                        <span
                          data-testid={`tied_rank_badge_${entry.user.id}`}
                          className="shrink-0 rounded-full border border-gold-warm/60 bg-gold-warm/15 px-1.5 py-0 text-[9.5px] font-extrabold text-midnight"
                        >
                          مكرر
                        </span>
                      )}
                      <span
                        data-testid={`user_joined_date_${entry.user.id}`}
                        className="truncate text-[10px] font-medium text-ink-muted/80"
                      >
                        • اشتراك: {joinedShortDate}
                      </span>
                      {referralCodeByUserId?.get(entry.user.id) && (
                        <span
                          dir="ltr"
                          className="shrink-0 rounded bg-midnight/8 px-1.5 py-0 font-mono text-[9.5px] font-extrabold text-midnight"
                        >
                          #{referralCodeByUserId.get(entry.user.id)}
                        </span>
                      )}
                      {(() => {
                        const inact = inactivityByUserId.get(entry.user.id);
                        if (!inact || (inact.stage !== 'warning_day_4' && inact.stage !== 'warning_day_5')) {
                          return null;
                        }
                        const isDay5 = inact.stage === 'warning_day_5';
                        return (
                          <span
                            className={`shrink-0 rounded-full px-1.5 py-0 text-[9.5px] font-extrabold text-white ${
                              isDay5 ? 'bg-rose-600' : 'bg-amber-600'
                            }`}
                          >
                            {isDay5 ? '🚨 يوم 5 (آخر يوم)' : '⏰ 4 أيام خمول'}
                          </span>
                        );
                      })()}
                      {matchedTaskSummary ? (
                        <span className="truncate text-[10.5px] font-semibold text-status-approved">
                          {matchedByDate
                            ? `• 📅 (${matchedTaskSubs.length}) ${matchedTaskSummary}`
                            : `• ✓ ${matchedTaskSummary}`}
                        </span>
                      ) : isNewParticipantsFilter ? (
                        <span className="truncate text-[10.5px] font-semibold text-amber-700">
                          {parsedDateQuery
                            ? '• لم ينفذ مهام بهذا التاريخ'
                            : '• لم ينفذ مهام اليوم'}
                        </span>
                      ) : null}
                    </div>
                  </div>

                  <span className="shrink-0 rounded-md bg-gold-warm/20 px-2 py-0.5 text-[11px] font-bold text-midnight">
                    {entry.totalApprovedPoints} نقطة
                  </span>

                  {isExpanded ? (
                    <ChevronUp className="h-4 w-4 shrink-0 text-ink-muted" />
                  ) : (
                    <ChevronDown className="h-4 w-4 shrink-0 text-ink-muted" />
                  )}
                </button>

                {/* Expandable Details & Actions */}
                {isExpanded && (() => {
                  const rawUserSubs = submissionsByUser.get(entry.user.id) ?? [];
                  const activeDateScope = parsedDateQuery ?? (isNewParticipantsFilter ? todayDateQuery : null);
                  const dateScopedRaw = activeDateScope
                    ? rawUserSubs.filter((s) => matchesSubmissionDate(s, activeDateScope))
                    : rawUserSubs;
                  const activeTaskFilterIds =
                    isReferralBonusFilter || isNewParticipantsFilter
                      ? null
                      : selectedTaskId
                        ? new Set([selectedTaskId])
                        : !parsedDateQuery && matchedTaskSubs.length > 0
                          ? new Set(matchedTaskSubs.map((s) => s.taskId))
                          : null;
                  const activeTaskFilterLabel = isNewParticipantsFilter
                    ? parsedDateQuery
                      ? `الجدد بتاريخ ${query.trim()} • مهام نفس التاريخ`
                      : `الجدد اليوم (${todayDateLabel}) • مهام اليوم`
                    : parsedDateQuery
                      ? isReferralBonusFilter
                        ? `تاريخ ${query.trim()} • ${REFERRAL_BONUS_FILTER_LABEL}`
                        : selectedTask
                          ? `تاريخ ${query.trim()} • ${shortAdminTaskChipLabel(selectedTask.title)}`
                          : `مهام تاريخ ${query.trim()} فقط`
                      : isReferralBonusFilter
                        ? REFERRAL_BONUS_FILTER_LABEL
                        : selectedTask
                          ? shortAdminTaskChipLabel(selectedTask.title)
                          : activeTaskFilterIds && matchedTaskSummary
                            ? matchedTaskSummary
                            : null;
                  const userSubs = sortSubmissionsGroupedByTask(
                    isNewParticipantsFilter
                      ? dateScopedRaw.filter((s) => !isSystemOrBonusSubmission(s))
                      : isReferralBonusFilter
                        ? dateScopedRaw.filter((s) => isReferralBonusSubmission(s))
                        : activeTaskFilterIds
                          ? dateScopedRaw.filter(
                              (s) => activeTaskFilterIds.has(s.taskId) && !isSystemOrBonusSubmission(s)
                            )
                          : parsedDateQuery
                            ? dateScopedRaw.filter((s) => !isSystemOrBonusSubmission(s))
                            : dateScopedRaw
                  );
                  const approvedSubs = userSubs.filter((s) => s.status === 'approved');
                  const pendingSubs = userSubs.filter((s) => s.status === 'pending');
                  const rejectedSubs = userSubs.filter((s) => s.status === 'rejected');
                  const visibleSubs =
                    statusFilter === 'all'
                      ? userSubs
                      : statusFilter === 'approved'
                        ? approvedSubs
                        : statusFilter === 'pending'
                          ? pendingSubs
                          : rejectedSubs;

                  return (
                    <div className="space-y-2 border-t border-parchment-border bg-parchment/30 px-2.5 pt-2 pb-2.5">
                      {/* Ultra-compact Header Strip: Metadata + Action Buttons Side by Side */}
                      <div className="flex flex-wrap items-center justify-between gap-x-2 gap-y-1.5 rounded-xl border border-parchment-border/80 bg-white/85 px-2.5 py-1.5">
                        <div className="flex min-w-0 flex-wrap items-center gap-x-2 gap-y-0.5 text-[11px]">
                          <span className="font-semibold text-ink-deep">
                            {entry.user.phone.trim() ? `📱 ${entry.user.phone}` : 'بدون رقم'}
                          </span>
                          <span className="text-ink-muted/60">•</span>
                          <span className="text-[10.5px] text-ink-muted">
                            {formatTimestampArabic(entry.user.createdAt)}
                          </span>
                          <span className="text-ink-muted/60">•</span>
                          <span className="text-[10.5px] text-ink-muted">
                            بونص: <strong className="text-midnight">{entry.user.bonusPoints}</strong> • معلق:{' '}
                            <strong className="text-status-pending">{entry.pendingPoints}</strong> • معتمد:{' '}
                            <strong className="text-status-approved">{entry.approvedTasksCount}</strong>
                          </span>
                          {isTop10 && entry.totalApprovedPoints > 0 && (
                            <span className="inline-flex items-center gap-0.5 rounded-full bg-burgundy/10 px-2 py-0.5 text-[10px] font-bold text-burgundy">
                              <Gift className="h-3 w-3" />
                              <span>مؤهل للجائزة</span>
                            </span>
                          )}
                        </div>

                        <div className="flex flex-wrap items-center gap-1">
                          <button
                            type="button"
                            onClick={() => {
                              if (!entry.user.phone.trim()) {
                                onNoPhoneFeedback();
                              } else {
                                openWhatsAppChat(
                                  entry.user.phone,
                                  `سلام ونعمة يا ${entry.user.fullName} ✨\nربنا يبارك جهادك في تحدي طريق المزود (مركزك الحالي #${entry.rank}${entry.isTied ? ' مكرر' : ''} برصيد ${entry.totalApprovedPoints} نقطة) — اجتماع أبو سيفين للشباب الخريجين`
                                );
                              }
                            }}
                            className="inline-flex h-7 items-center gap-1 rounded-lg bg-whatsapp px-2 text-[11px] font-bold text-white transition hover:opacity-95"
                          >
                            <MessageCircle className="h-3.5 w-3.5" />
                            <span>واتساب</span>
                          </button>
                          <button
                            type="button"
                            onClick={() => onBonusClick(entry)}
                            className="inline-flex h-7 items-center gap-1 rounded-lg bg-midnight px-2 text-[11px] font-bold text-white transition hover:bg-midnight-dark"
                          >
                            <PlusCircle className="h-3.5 w-3.5" />
                            <span>بونص / خصم</span>
                          </button>
                          <button
                            type="button"
                            onClick={() => onEditUserClick(entry)}
                            className="inline-flex h-7 items-center gap-1 rounded-lg border border-parchment-outline bg-white px-2 text-[11px] font-bold text-midnight transition hover:bg-parchment-variant"
                          >
                            <Edit3 className="h-3.5 w-3.5" />
                            <span>تعديل / PIN</span>
                          </button>
                          <button
                            type="button"
                            onClick={() => onDeleteUserClick(entry)}
                            className="inline-flex h-7 items-center gap-1 rounded-lg border border-status-rejected/65 bg-white px-2 text-[11px] font-bold text-status-rejected transition hover:bg-status-rejectedBg"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                            <span>حذف</span>
                          </button>
                          <button
                            type="button"
                            data-testid={`admin_export_user_excel_${entry.user.id}`}
                            title="تصدير ومشاركة تقرير Excel كامل بكل المهام والتفاصيل"
                            onClick={() => onExportParticipantExcel(entry)}
                            className="inline-flex h-7 items-center gap-1 rounded-lg border border-status-approved/50 bg-status-approvedBg/80 px-2.5 text-[11px] font-extrabold text-status-approved transition hover:bg-status-approved hover:text-white active:scale-95"
                          >
                            <FileSpreadsheet className="h-3.5 w-3.5" />
                            <span>تصدير Excel ومشاركة</span>
                          </button>
                        </div>
                      </div>

                      {/* Compact Referral & Share Info Strip for Admin */}
                      {(() => {
                        const refSummary = getUserReferralSummary(
                          entry.user.id,
                          allUsers,
                          allSubmissions
                        );
                        return (
                          <div className="space-y-1.5 rounded-xl border border-gold-warm/45 bg-white px-2.5 py-2 text-[11px]">
                            <div className="flex flex-wrap items-center justify-between gap-2">
                              <span className="font-extrabold text-midnight">
                                🎟️ كود الشير:{' '}
                                <span dir="ltr" className="font-mono text-burgundy">
                                  #{refSummary.myCode}
                                </span>
                              </span>
                              <span className="text-[10.5px] font-bold text-ink-muted">
                                دعا: <strong className="text-midnight">{refSummary.totalInvitedCount}</strong> • مكتمل (7 أيام):{' '}
                                <strong className="text-status-approved">
                                  {refSummary.completedInvitesCount} (+{refSummary.totalEarnedReferralBonus} ن)
                                </strong>
                              </span>
                            </div>

                            {refSummary.referredBy && (
                              <div className="flex flex-wrap items-center justify-between gap-1.5 rounded-lg bg-status-approvedBg/50 px-2 py-1 text-[10.5px]">
                                <span className="font-bold text-status-approved">
                                  جاء بدعوة من: {refSummary.referredBy.referrerName} (#
                                  {refSummary.referredBy.referrerCode}) • دخول:{' '}
                                  {refSummary.referredBy.joinDateIso} • نشاط:{' '}
                                  {refSummary.referredBy.myActiveDaysCount}/7 أيام
                                </span>
                                {onAdminUnlinkReferral && (
                                  <button
                                    type="button"
                                    onClick={() =>
                                      onAdminUnlinkReferral(refSummary.referredBy!.link.submissionId)
                                    }
                                    className="rounded border border-status-rejected/45 bg-white px-1.5 py-0.5 text-[10px] font-bold text-status-rejected hover:bg-status-rejectedBg"
                                  >
                                    إلغاء الربط
                                  </button>
                                )}
                              </div>
                            )}

                            {refSummary.invitedFriends.length > 0 && (
                              <div className="flex flex-wrap gap-1">
                                {refSummary.invitedFriends.map((f) => (
                                  <span
                                    key={f.link.submissionId}
                                    className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[10px] font-bold ${
                                      f.bonusAwarded
                                        ? 'bg-status-approvedBg text-status-approved'
                                        : 'bg-status-pendingBg text-status-pending'
                                    }`}
                                  >
                                    <span>{f.inviteeName}</span>
                                    <span>
                                      ({f.activeDaysCount}/7)
                                      {f.bonusAwarded ? ` ✅ +${REFERRAL_BONUS_POINTS}` : ''}
                                    </span>
                                  </span>
                                ))}
                              </div>
                            )}
                          </div>
                        );
                      })()}

                      {/* Bonus & Deduction Audit Log Section */}
                      {(() => {
                        const bonusRecords = bonusRecordsByUser.get(entry.user.id) ?? [];
                        const loggedBonusSum = bonusRecords.reduce((acc, r) => acc + r.delta, 0);
                        const unloggedBonus = entry.user.bonusPoints - loggedBonusSum;
                        if (bonusRecords.length === 0 && entry.user.bonusPoints === 0) return null;
                        return (
                          <div
                            data-testid={`user_bonus_history_${entry.user.id}`}
                            className="space-y-1.5 rounded-xl border border-gold-warm/45 bg-gold-warm/10 p-2"
                          >
                            <div className="flex flex-wrap items-center justify-between gap-1.5">
                              <p className="inline-flex items-center gap-1 text-[11.5px] font-extrabold text-midnight">
                                <Sparkles className="h-3.5 w-3.5 text-gold-warm" />
                                <span>سجل البونص والخصم ({bonusRecords.length})</span>
                              </p>
                              <span
                                className={`rounded-full px-2 py-0.5 text-[10px] font-extrabold ${
                                  entry.user.bonusPoints > 0
                                    ? 'bg-status-approvedBg text-status-approved'
                                    : entry.user.bonusPoints < 0
                                      ? 'bg-status-rejectedBg text-status-rejected'
                                      : 'bg-white text-ink-muted'
                                }`}
                              >
                                الصافي:{' '}
                                {entry.user.bonusPoints > 0
                                  ? `+${entry.user.bonusPoints}`
                                  : entry.user.bonusPoints}{' '}
                                نقطة
                              </span>
                            </div>

                            <div className="max-h-48 space-y-1 overflow-y-auto pl-0.5">
                              {bonusRecords.map(({ submission: bSub, delta }) => {
                                const isPositive = delta >= 0;
                                return (
                                  <div
                                    key={bSub.id}
                                    data-testid={`user_bonus_row_${bSub.id}`}
                                    className="flex flex-wrap items-center justify-between gap-x-2 gap-y-1 rounded-lg border border-parchment-border bg-white px-2 py-1.5 sm:flex-nowrap"
                                  >
                                    <div className="flex min-w-0 flex-1 flex-wrap items-center gap-x-1.5 gap-y-0.5 text-[11px]">
                                      <span className="shrink-0 font-bold text-ink-deep">
                                        {isPositive ? 'مكافأة بونص' : 'خصم نقاط'}
                                      </span>
                                      <span
                                        className={`shrink-0 rounded px-1.5 py-0.5 text-[10px] font-extrabold ${
                                          isPositive
                                            ? 'bg-status-approvedBg text-status-approved'
                                            : 'bg-status-rejectedBg text-status-rejected'
                                        }`}
                                      >
                                        {isPositive ? `+${delta}` : delta}
                                      </span>
                                      <span className="inline-flex shrink-0 items-center gap-0.5 text-[10px] text-ink-muted">
                                        <Clock className="h-2.5 w-2.5" />
                                        {formatTimestampArabic(bSub.submittedAt)}
                                      </span>
                                      {bSub.note.trim() && (
                                        <span
                                          title={bSub.note.trim()}
                                          className="max-w-full truncate text-[10.5px] text-ink-muted sm:max-w-[260px]"
                                        >
                                          — «{bSub.note.trim()}»
                                        </span>
                                      )}
                                    </div>

                                    <div className="flex shrink-0 items-center gap-1">
                                      <button
                                        type="button"
                                        data-testid={`bonus_edit_${bSub.id}`}
                                        onClick={() =>
                                          onEditBonusRecordClick(entry, bSub, delta)
                                        }
                                        className="inline-flex h-7 items-center gap-1 rounded-md border border-midnight/30 bg-parchment/40 px-2 text-[10.5px] font-bold text-midnight transition hover:bg-parchment-variant"
                                      >
                                        <Edit3 className="h-3 w-3" />
                                        <span>تعديل</span>
                                      </button>
                                      <button
                                        type="button"
                                        data-testid={`bonus_delete_${bSub.id}`}
                                        onClick={() =>
                                          onDeleteBonusRecordClick(entry, bSub, delta)
                                        }
                                        className="inline-flex h-7 items-center gap-1 rounded-md border border-status-rejected/60 bg-white px-2 text-[10.5px] font-bold text-status-rejected transition hover:bg-status-rejectedBg"
                                      >
                                        <Trash2 className="h-3 w-3" />
                                        <span>حذف</span>
                                      </button>
                                    </div>
                                  </div>
                                );
                              })}

                              {unloggedBonus !== 0 && (
                                <div
                                  data-testid={`user_bonus_unlogged_${entry.user.id}`}
                                  className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-dashed border-gold-warm/60 bg-white/90 px-2 py-1.5"
                                >
                                  <div className="flex min-w-0 flex-1 flex-wrap items-center gap-x-1.5 gap-y-0.5 text-[11px]">
                                    <span className="font-bold text-ink-deep">
                                      رصيد بونص سابق
                                    </span>
                                    <span
                                      className={`rounded px-1.5 py-0.5 text-[10px] font-extrabold ${
                                        unloggedBonus > 0
                                          ? 'bg-gold-warm/20 text-midnight'
                                          : 'bg-status-rejectedBg text-status-rejected'
                                      }`}
                                    >
                                      {unloggedBonus > 0
                                        ? `+${unloggedBonus}`
                                        : unloggedBonus}{' '}
                                      نقطة
                                    </span>
                                    <span className="text-[10px] text-ink-muted">
                                      (قبل السجل التفصيلي)
                                    </span>
                                  </div>
                                  <button
                                    type="button"
                                    onClick={() => onBonusClick(entry)}
                                    className="h-7 shrink-0 rounded-md border border-midnight/30 bg-parchment/50 px-2 text-[10.5px] font-bold text-midnight hover:bg-parchment-variant"
                                  >
                                    إضافة / خصم
                                  </button>
                                </div>
                              )}
                            </div>
                          </div>
                        );
                      })()}

                      {/* Approved Weekly Quizzes — Admin Per-User & Per-Week Review Visibility */}
                      {(() => {
                        const approvedQuizzes = rawUserSubs
                          .filter(
                            (s) =>
                              s.status === 'approved' &&
                              extractQuizWeekFromPeriodKey(s.periodKey) !== null
                          )
                          .sort(
                            (a, b) =>
                              (extractQuizWeekFromPeriodKey(a.periodKey) ?? 0) -
                              (extractQuizWeekFromPeriodKey(b.periodKey) ?? 0)
                          );
                        if (approvedQuizzes.length === 0) return null;

                        return (
                          <div className="space-y-1.5 rounded-xl border border-midnight/25 bg-white p-2">
                            <div className="flex flex-wrap items-center justify-between gap-1.5">
                              <p className="text-[11.5px] font-extrabold text-midnight">
                                👁️ مراجعة إجابات المسابقات المعتمدة ({approvedQuizzes.length})
                              </p>
                              <span className="text-[10px] font-semibold text-ink-muted">
                                تحكم بإظهار/إخفاء الصح والخطأ لهذا المشترك
                              </span>
                            </div>
                            <div className="space-y-1">
                              {approvedQuizzes.map((qSub) => {
                                const w = extractQuizWeekFromPeriodKey(qSub.periodKey) ?? 1;
                                const quizMeta = getAutoWeeklyQuiz(w);
                                const reviewAllowed = isQuizReviewAllowedFromAdminNote(
                                  qSub.adminNote
                                );
                                return (
                                  <div
                                    key={qSub.id}
                                    data-testid={`quiz_review_control_${qSub.id}`}
                                    className="flex flex-wrap items-center justify-between gap-1.5 rounded-lg border border-parchment-border bg-parchment/35 px-2 py-1.5"
                                  >
                                    <div className="flex min-w-0 flex-wrap items-center gap-1.5">
                                      <span className="text-[11px] font-extrabold text-midnight">
                                        {quizMeta.titleAr}
                                      </span>
                                      <span className="rounded bg-gold-warm/20 px-1.5 py-0.5 text-[10px] font-extrabold text-midnight">
                                        {qSub.points} / {quizMeta.maxPoints} ن
                                      </span>
                                      <span
                                        className={`inline-flex items-center gap-0.5 rounded-full px-2 py-0.5 text-[10px] font-extrabold ${
                                          reviewAllowed
                                            ? 'bg-status-approvedBg text-status-approved'
                                            : 'bg-parchment-variant text-ink-muted'
                                        }`}
                                      >
                                        {reviewAllowed ? 'ظاهرة للمشترك 👁️' : 'مخفية 🙈'}
                                      </span>
                                    </div>
                                    <div className="flex shrink-0 items-center gap-1">
                                      <button
                                        type="button"
                                        data-testid={`toggle_quiz_review_${qSub.id}`}
                                        onClick={() =>
                                          void onSetQuizReviewVisibility(qSub.id, !reviewAllowed)
                                        }
                                        className={`inline-flex h-7 items-center gap-1 rounded-md px-2 text-[10.5px] font-extrabold transition ${
                                          reviewAllowed
                                            ? 'border border-status-rejected/45 bg-white text-status-rejected hover:bg-status-rejectedBg'
                                            : 'bg-midnight text-gold-bright hover:opacity-95'
                                        }`}
                                      >
                                        {reviewAllowed ? (
                                          <>
                                            <EyeOff className="h-3 w-3" />
                                            <span>إخفاء الإجابات</span>
                                          </>
                                        ) : (
                                          <>
                                            <Eye className="h-3 w-3" />
                                            <span>إظهار للمشترك</span>
                                          </>
                                        )}
                                      </button>
                                      <button
                                        type="button"
                                        data-testid={`preview_user_quiz_${qSub.id}`}
                                        onClick={() =>
                                          setReviewPreviewTarget({
                                            userName: entry.user.fullName,
                                            weekNumber: w,
                                            submission: qSub,
                                          })
                                        }
                                        className="inline-flex h-7 items-center gap-1 rounded-md border border-midnight/25 bg-white px-2 text-[10.5px] font-bold text-midnight hover:bg-parchment-variant"
                                      >
                                        <BookOpen className="h-3 w-3" />
                                        <span>معاينة</span>
                                      </button>
                                    </div>
                                  </div>
                                );
                              })}
                            </div>
                          </div>
                        );
                      })()}

                      {/* Participant Submissions Breakdown & Single-Row Controls */}
                      <div className="space-y-1.5 rounded-xl border border-parchment-border bg-white p-2">
                        <div className="flex flex-wrap items-center justify-between gap-1.5">
                          <div className="flex flex-wrap items-center gap-1.5">
                            <p className="text-[11.5px] font-extrabold text-midnight">
                              تفاصيل المهام ({userSubs.length})
                            </p>
                            {activeTaskFilterLabel && (
                              <span
                                data-testid={`active_task_scope_badge_${entry.user.id}`}
                                className="rounded-full bg-status-approvedBg px-2 py-0.5 text-[10px] font-bold text-status-approved"
                              >
                                فلتر: {activeTaskFilterLabel}
                              </span>
                            )}
                            {entry.user.bonusPoints !== 0 && (
                              <span className="rounded-full bg-gold-warm/20 px-1.5 py-0.5 text-[10px] font-bold text-midnight">
                                بونص: {entry.user.bonusPoints > 0 ? `+${entry.user.bonusPoints}` : entry.user.bonusPoints}
                              </span>
                            )}
                          </div>

                          <div className="flex flex-wrap items-center gap-1">
                            {(
                              [
                                { key: 'approved', label: `معتمد (${approvedSubs.length})` },
                                { key: 'pending', label: `معلق (${pendingSubs.length})` },
                                { key: 'rejected', label: `مرفوض (${rejectedSubs.length})` },
                                { key: 'all', label: `الكل (${userSubs.length})` },
                              ] as const
                            ).map((tab) => {
                              const active = statusFilter === tab.key;
                              return (
                                <button
                                  key={tab.key}
                                  type="button"
                                  data-testid={`user_subs_filter_${tab.key}`}
                                  onClick={() => setStatusFilter(tab.key)}
                                  className={`h-7 rounded-md px-2 text-[10.5px] font-bold transition ${
                                    active
                                      ? 'bg-midnight text-white shadow-sm'
                                      : 'bg-parchment/70 text-ink-muted hover:bg-parchment-variant'
                                  }`}
                                >
                                  {tab.label}
                                </button>
                              );
                            })}
                          </div>
                        </div>

                        {visibleSubs.length === 0 ? (
                          <p className="py-2.5 text-center text-xs text-ink-muted">
                            {statusFilter === 'approved'
                              ? 'لا توجد مهام معتمدة لهذا المشارك بعد.'
                              : statusFilter === 'pending'
                                ? 'لا توجد مهام معلقة حالياً.'
                                : statusFilter === 'rejected'
                                  ? 'لا توجد مهام مرفوضة.'
                                  : 'لم يسجل هذا المشارك أي مهام بعد.'}
                          </p>
                        ) : (
                          <div className="max-h-[480px] space-y-1 overflow-y-auto pl-0.5">
                            {visibleSubs.map((sub, subIdx) => {
                              const isNewTaskGroup =
                                subIdx > 0 && visibleSubs[subIdx - 1].taskId !== sub.taskId;
                              const isApproved = sub.status === 'approved';
                              const isPending = sub.status === 'pending';
                              const isRejected = sub.status === 'rejected';
                              const quizWeek = extractQuizWeekFromPeriodKey(sub.periodKey);
                              const isQuizSubmission = quizWeek !== null;
                              const quizAttemptsUsed = isQuizSubmission
                                ? Math.max(1, parseQuizAttemptsFromNote(sub.note).attemptsUsed)
                                : 0;
                              const retryReqReason = isQuizSubmission
                                ? parseQuizRetryRequestFromNote(sub.note)
                                : null;
                              const retryApproval = isQuizSubmission
                                ? parseQuizRetryApprovalFromAdminNote(sub.adminNote)
                                : null;
                              const grantedMax = retryApproval?.approved
                                ? Math.max(retryApproval.grantedAttempt ?? 2, quizAttemptsUsed + 1)
                                : 0;
                              const nextExtraAttempt = Math.max(
                                quizAttemptsUsed + 1,
                                grantedMax + 1,
                                2
                              );
                              const canOpenExtraAttempt = isQuizSubmission && quizWeek !== null;

                              return (
                                <div
                                  key={sub.id}
                                  data-testid={`user_submission_row_${sub.id}`}
                                  className={`rounded-lg border border-parchment-border/90 bg-parchment/25 px-2 py-1.5${
                                    isNewTaskGroup ? ' mt-2 border-t-gold-warm/60' : ''
                                  }`}
                                >
                                  <div className="flex flex-wrap items-center justify-between gap-x-2 gap-y-1 sm:flex-nowrap">
                                    <div className="flex min-w-0 flex-1 flex-wrap items-center gap-x-1.5 gap-y-0.5">
                                      <span className="shrink-0 text-[11.5px] font-bold text-ink-deep">
                                        {sub.taskTitle}
                                      </span>
                                      <span className="shrink-0 rounded bg-gold-warm/20 px-1.5 py-0.5 text-[10px] font-extrabold text-midnight">
                                        +{sub.points}
                                      </span>
                                      <span
                                        className={`inline-flex shrink-0 items-center rounded px-1.5 py-0.5 text-[10px] font-bold ${
                                          isApproved
                                            ? 'bg-status-approvedBg text-status-approved'
                                            : isPending
                                              ? 'bg-status-pendingBg text-status-pending'
                                              : 'bg-status-rejectedBg text-status-rejected'
                                        }`}
                                      >
                                        {isApproved
                                          ? 'معتمد ✅'
                                          : isPending
                                            ? 'معلق ⏳'
                                            : 'مرفوض ❌'}
                                      </span>
                                      <span className="shrink-0 text-[10px] text-ink-muted">
                                        {formatTimestampArabic(sub.submittedAt)}
                                      </span>
                                      {(() => {
                                        const cleanSubNote = stripAutoQuizAnswersTag(sub.note).trim();
                                        if (!cleanSubNote) return null;
                                        return (
                                          <span
                                            title={cleanSubNote}
                                            className="max-w-full truncate text-[10.5px] text-ink-muted sm:max-w-[260px]"
                                          >
                                            «{cleanSubNote}»
                                          </span>
                                        );
                                      })()}
                                    </div>

                                    <div className="flex shrink-0 items-center gap-1">
                                      {!isApproved && (
                                        <button
                                          type="button"
                                          data-testid={`sub_set_approved_${sub.id}`}
                                          onClick={() =>
                                            onUpdateSubmissionStatus(sub.id, 'approved')
                                          }
                                          className="inline-flex h-7 items-center gap-1 rounded-md bg-status-approved px-2 text-[10.5px] font-bold text-white transition hover:opacity-95"
                                        >
                                          <CheckCircle2 className="h-3 w-3" />
                                          <span>اعتماد</span>
                                        </button>
                                      )}
                                      {!isPending && (
                                        <button
                                          type="button"
                                          data-testid={`sub_set_pending_${sub.id}`}
                                          onClick={() =>
                                            onUpdateSubmissionStatus(sub.id, 'pending')
                                          }
                                          className="inline-flex h-7 items-center gap-1 rounded-md border border-status-pending/60 bg-status-pendingBg px-2 text-[10.5px] font-bold text-status-pending transition hover:opacity-90"
                                        >
                                          <RotateCcw className="h-3 w-3" />
                                          <span>لمعلق</span>
                                        </button>
                                      )}
                                      {!isRejected && (
                                        <button
                                          type="button"
                                          data-testid={`sub_set_rejected_${sub.id}`}
                                          onClick={() =>
                                            onUpdateSubmissionStatus(sub.id, 'rejected')
                                          }
                                          className="inline-flex h-7 items-center gap-1 rounded-md border border-status-rejected/50 bg-white px-2 text-[10.5px] font-bold text-status-rejected transition hover:bg-status-rejectedBg"
                                        >
                                          <XCircle className="h-3 w-3" />
                                          <span>رفض</span>
                                        </button>
                                      )}
                                      {canOpenExtraAttempt && quizWeek !== null && (
                                        <button
                                          type="button"
                                          data-testid={`profile_unlock_retry_${sub.id}`}
                                          title={`فتح محاولة إضافية #${nextExtraAttempt} (مع تسجيل السبب)`}
                                          onClick={() =>
                                            onApproveQuizRetryClick(
                                              sub,
                                              quizWeek,
                                              retryReqReason ?? retryApproval?.reason ?? null
                                            )
                                          }
                                          className="inline-flex h-7 items-center gap-1 rounded-md border border-midnight/35 bg-midnight/8 px-2 text-[10.5px] font-extrabold text-midnight transition hover:bg-midnight hover:text-white"
                                        >
                                          <Unlock className="h-3 w-3" />
                                          <span>
                                            {nextExtraAttempt <= 2
                                              ? '🔓 إعادة'
                                              : `🔓 محاولة #${nextExtraAttempt}`}
                                          </span>
                                        </button>
                                      )}
                                      {isPending && (
                                        <span className="hidden">
                                          <Clock className="h-3 w-3" />
                                        </span>
                                      )}
                                    </div>
                                  </div>

                                  {retryReqReason &&
                                    !retryApproval?.approved &&
                                    !retryApproval?.used && (
                                      <div className="mt-1 rounded-md border border-amber-300 bg-amber-50 px-2 py-0.5 text-[10px] font-extrabold text-amber-950">
                                        🔁 طلب محاولة ثانية — السبب: «{retryReqReason}»
                                      </div>
                                    )}
                                  {retryApproval?.approved && (
                                    <div className="mt-1 rounded-md border border-emerald-300 bg-emerald-50 px-2 py-0.5 text-[10px] font-bold text-emerald-900">
                                      {grantedMax <= 2
                                        ? `🔓 المحاولة الثانية مفتوحة — السبب: «${retryApproval.reason}»`
                                        : `🔓 مفتوحة حتى المحاولة ${grantedMax} (إضافية) — السبب: «${retryApproval.reason}»`}
                                    </div>
                                  )}
                                  {retryApproval?.used && (
                                    <div className="mt-1 rounded-md border border-midnight/20 bg-white px-2 py-0.5 text-[10px] font-bold text-midnight">
                                      {(retryApproval.grantedAttempt ?? 2) <= 2
                                        ? `✓ تم استهلاك المحاولة الثانية — السبب: «${retryApproval.reason}»`
                                        : `✓ تم استهلاك المحاولة ${retryApproval.grantedAttempt} (إضافية) — السبب: «${retryApproval.reason}»`}
                                    </div>
                                  )}
                                  {quizWeek !== null &&
                                    (() => {
                                      const attemptScores = parseQuizAttemptsFromNote(sub.note).scores;
                                      if (attemptScores.length < 2) return null;
                                      const maxScoreVal = Math.max(...attemptScores);
                                      return (
                                        <div className="mt-1.5 flex flex-wrap items-center gap-1 rounded-md border border-gold-warm/45 bg-gold-warm/10 px-2 py-1">
                                          <span className="text-[10px] font-extrabold text-midnight">
                                            🎯 اختر المحاولة للاعتماد:
                                          </span>
                                          {attemptScores.map((sc, idx) => {
                                            const isCurrentApproved =
                                              isApproved && sub.points === sc;
                                            const isTop = sc === maxScoreVal;
                                            return (
                                              <button
                                                key={idx}
                                                type="button"
                                                data-testid={`profile_pick_attempt_${sub.id}_${idx + 1}`}
                                                onClick={() =>
                                                  onUpdateSubmissionStatus(
                                                    sub.id,
                                                    'approved',
                                                    '',
                                                    sc,
                                                    idx + 1
                                                  )
                                                }
                                                className={`rounded px-2 py-0.5 text-[10px] font-extrabold border transition ${
                                                  isCurrentApproved
                                                    ? 'border-status-approved bg-status-approved text-white'
                                                    : 'border-midnight/25 bg-white text-midnight hover:bg-midnight hover:text-white'
                                                }`}
                                              >
                                                م{idx + 1}: {sc} ن{isTop ? ' ★' : ''}
                                                {isCurrentApproved ? ' ✓' : ''}
                                              </button>
                                            );
                                          })}
                                        </div>
                                      );
                                    })()}
                                </div>
                              );
                            })}
                          </div>
                        )}
                      </div>
                    </div>
                  );
                })()}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

/* ---------------- Tab 2: Automatic Weekly Quizzes, Daily Verse & Tasks ---------------- */
const TasksAndQuizTab: React.FC<{
  tasks: ChallengeTask[];
  config: AppConfig;
  onToggleTask: (task: ChallengeTask, active: boolean) => void;
  onEditTask: (task: ChallengeTask) => void;
  onToggleQuizWeek: (weekNumber: number, enabled: boolean) => void;
}> = ({ tasks, config, onToggleTask, onEditTask, onToggleQuizWeek }) => {
  const allQuizzes = useMemo(() => getAllAutoWeeklyQuizzes(), []);
  const enabledWeeks = useMemo(() => getEnabledQuizWeeks(config), [config]);
  const todayDevotion = useMemo(() => getTodayAutoDevotion(), []);
  const [previewQuiz, setPreviewQuiz] = useState<AutoWeeklyQuiz | null>(null);

  return (
    <div className="space-y-4">
      {previewQuiz && (
        <AutoWeeklyQuizModal
          quiz={previewQuiz}
          userId="admin_preview"
          adminPreview
          onClose={() => setPreviewQuiz(null)}
        />
      )}

      {/* Automatic Weekly Quizzes Control Panel */}
      <div className="space-y-3 rounded-[22px] border border-gold-warm/60 bg-white p-4 shadow-xs">
        <div className="flex items-start justify-between gap-2">
          <div>
            <div className="flex items-center gap-1.5">
              <Sparkles className="h-4 w-4 text-gold-warm" />
              <h3 className="text-base font-extrabold text-midnight">
                المسابقات الأسبوعية الأوتوماتيكية
              </h3>
            </div>
            <p className="mt-1 text-xs leading-relaxed text-ink-muted">
              جميع المسابقات جاهزة تلقائياً (100 سؤال لكل أسبوع: 50 اختيار من متعدد + 50 صح وخطأ × 2 نقطة = 200 نقطة) وتايمر 45 دقيقة. الأسبوع الأول (3 محاولات)، ومن الأسبوع الثاني: محاولتان فقط (2) ولا تُفتح المحاولة الثانية إلا بموافقة الأدمن بعد توضيح سبب الإعادة.
            </p>
          </div>
          <span className="shrink-0 rounded-full bg-midnight/10 px-2.5 py-1 text-[11px] font-extrabold text-midnight">
            مفعّل: {enabledWeeks.length} / {allQuizzes.length}
          </span>
        </div>

        <div className="space-y-2.5">
          {allQuizzes.map((quiz) => {
            const isEnabled = enabledWeeks.includes(quiz.weekNumber);
            const weekMaxAttempts = getMaxQuizAttempts(quiz.weekNumber);
            const weekRequiresGate = requiresAdminRetryApproval(quiz.weekNumber);
            return (
              <div
                key={quiz.weekNumber}
                className={`rounded-2xl border p-3.5 transition ${
                  isEnabled
                    ? 'border-status-approved/60 bg-status-approvedBg/35'
                    : 'border-parchment-border bg-parchment/35'
                }`}
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="min-w-0 flex-1 space-y-1">
                    <div className="flex flex-wrap items-center gap-1.5">
                      <span className="text-sm font-extrabold text-midnight">{quiz.titleAr}</span>
                      <span
                        className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${
                          isEnabled
                            ? 'bg-status-approved text-white'
                            : 'bg-parchment-variant text-ink-muted'
                        }`}
                      >
                        {isEnabled ? 'مفعّلة للمشاركين ✓' : 'موقوفة'}
                      </span>
                    </div>
                    <p className="text-xs font-medium text-ink-deep">{quiz.subtitleAr}</p>
                    <p className="text-[11px] text-ink-muted">
                      {quiz.mcq.length} اختيار من متعدد • {quiz.tf.length} صح وخطأ • تايمر 45 دقيقة ={' '}
                      <span className="font-bold text-burgundy">
                        {quiz.totalItems} سؤال ({quiz.maxPoints} نقطة)
                      </span>
                    </p>
                  </div>

                  {/* ON/OFF Toggle Switch */}
                  <button
                    type="button"
                    role="switch"
                    aria-checked={isEnabled}
                    aria-label={`تفعيل أو إيقاف ${quiz.titleAr}`}
                    onClick={() => onToggleQuizWeek(quiz.weekNumber, !isEnabled)}
                    className={`relative mt-0.5 inline-flex h-7 w-12 shrink-0 items-center rounded-full transition-colors ${
                      isEnabled ? 'bg-status-approved' : 'bg-parchment-outline'
                    }`}
                  >
                    <span
                      className={`inline-block h-5 w-5 transform rounded-full bg-white shadow transition-transform ${
                        isEnabled ? '-translate-x-6' : '-translate-x-1'
                      }`}
                    />
                  </button>
                </div>

                <div className="mt-2.5 flex items-center justify-between gap-2 border-t border-parchment-border/70 pt-2">
                  <span className="text-[11px] font-semibold text-ink-muted">
                    {isEnabled
                      ? weekRequiresGate
                        ? `ظاهرة الآن للشباب • ${weekMaxAttempts} محاولات (الثانية بموافقة الأدمن فقط)`
                        : `ظاهرة الآن للشباب • حتى ${weekMaxAttempts} محاولات وتُرسل النتيجة لاعتماد الأدمن`
                      : 'مخفية عن المشاركين حتى تقوم بتفعيلها'}
                  </span>
                  <button
                    type="button"
                    onClick={() => setPreviewQuiz(quiz)}
                    className="inline-flex h-9 shrink-0 items-center gap-1.5 rounded-xl border border-midnight/25 bg-white px-3 text-xs font-bold text-midnight transition hover:bg-midnight hover:text-white"
                  >
                    <Eye className="h-3.5 w-3.5" />
                    <span>معاينة الأسئلة</span>
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* Automatic Daily Verse + Coptic Fathers Quote Live Preview */}
      <div className="space-y-2.5 rounded-[22px] border border-midnight/25 bg-gradient-to-br from-midnight-dark via-midnight to-midnight-dark p-4 text-white shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-1.5">
            <BookOpen className="h-4 w-4 text-gold-bright" />
            <h3 className="text-sm font-extrabold text-gold-bright">
              آية اليوم وأقوال آباء الكنيسة القبطية (تلقائي 100%)
            </h3>
          </div>
          <span className="rounded-full bg-white/15 px-2.5 py-0.5 text-[10px] font-bold text-gold-bright">
            يتجدد يومياً تلقائياً ✨
          </span>
        </div>
        <p className="text-[11px] text-white/80">
          تُختار آية اليوم تلقائياً كل يوم من منهج الإنجيل اليومي مع قول متناغم من أقوال آباء الكنيسة القبطية الأرثوذكسية عن صوم الميلاد والتجسد، وتظهر فوراً للشباب وفي إشعارات التشجيع اليومية.
        </p>

        <div className="space-y-2 rounded-2xl border border-gold-bright/35 bg-white/10 p-3.5">
          <span className="inline-block rounded-full bg-gold-warm/25 px-2.5 py-0.5 text-[10px] font-bold text-gold-bright">
            منهج اليوم: {todayDevotion.chapterLabel}
          </span>
          <p className="font-amiri text-base font-bold leading-relaxed text-white">
            {todayDevotion.verseText}
          </p>
          <p className="text-xs font-bold text-gold-bright">— {todayDevotion.verseRef}</p>
          <div className="rounded-xl bg-black/20 p-2.5 text-xs leading-relaxed text-white/95">
            «{todayDevotion.fatherQuote}»
            <span className="mt-1 block text-[11px] font-bold text-gold-bright">
              — {todayDevotion.fatherName}
            </span>
          </div>
        </div>
      </div>

      <h3 className="text-base font-bold text-midnight">
        إدارة المهام الـ {tasks.length} وقيمة النقاط
      </h3>

      <div className="space-y-2.5">
        {tasks.map((task) => (
          <div
            key={task.id}
            className="flex items-center justify-between gap-2 rounded-2xl border border-parchment-border bg-white p-3.5"
          >
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-bold text-ink-deep">{task.title}</p>
              <p className="text-xs font-semibold text-gold-warm">
                {FREQUENCY_LABELS[task.frequency]} • {task.points} نقطة
              </p>
            </div>
            <button
              type="button"
              onClick={() => onEditTask(task)}
              className="rounded-xl px-3 py-1.5 text-xs font-bold text-midnight hover:bg-parchment-variant"
            >
              تعديل
            </button>
            <button
              type="button"
              role="switch"
              aria-checked={task.isActive}
              onClick={() => onToggleTask(task, !task.isActive)}
              className={`relative inline-flex h-7 w-12 shrink-0 items-center rounded-full transition-colors ${
                task.isActive ? 'bg-midnight' : 'bg-parchment-outline'
              }`}
            >
              <span
                className={`inline-block h-5 w-5 transform rounded-full bg-white shadow transition-transform ${
                  task.isActive ? '-translate-x-6' : '-translate-x-1'
                }`}
              />
            </button>
          </div>
        ))}
      </div>
    </div>
  );
};

/* ---------------- Tab 4: Export, Deleted Users Archive & Settings ---------------- */
const ExportAndSetupTab: React.FC<{
  users: YouthUser[];
  leaderboard: LeaderboardEntry[];
  allSubmissions: TaskSubmission[];
  usersCount: number;
  approvedCount: number;
  deletedUsers: DeletedUserRecord[];
  onExportCsv: (excludeInactiveZeroPoints: boolean) => void;
  onExportDeletedUsers: (records?: DeletedUserRecord[]) => void;
  onRestoreDeletedUser?: (record: DeletedUserRecord, overridePin?: string) => Promise<boolean>;
  onChangeAdminPin: (currentPin: string, newPin: string) => Promise<boolean>;
  onFeedback: (msg: string) => void;
}> = ({
  users,
  leaderboard,
  allSubmissions,
  usersCount,
  approvedCount,
  deletedUsers,
  onExportCsv,
  onExportDeletedUsers,
  onRestoreDeletedUser,
  onChangeAdminPin,
  onFeedback,
}) => {
  const [exportCardOpen, setExportCardOpen] = useState(false);
  const [deletedCardOpen, setDeletedCardOpen] = useState(false);
  const [pinCardOpen, setPinCardOpen] = useState(false);

  const [excludeInactiveZeroPoints, setExcludeInactiveZeroPoints] = useState(false);
  const [currentPin, setCurrentPin] = useState('');
  const [newPin, setNewPin] = useState('');
  const [savingPin, setSavingPin] = useState(false);

  const [deletedReasonFilter, setDeletedReasonFilter] = useState<'all' | 'auto' | 'manual'>('all');
  const [deletedQuery, setDeletedQuery] = useState('');
  const [restoreTarget, setRestoreTarget] = useState<DeletedUserRecord | null>(null);
  const [restorePin, setRestorePin] = useState('');
  const [isRestoring, setIsRestoring] = useState(false);

  const openRestoreDialog = (rec: DeletedUserRecord) => {
    setRestoreTarget(rec);
    if (rec.pinHash && rec.pinHash.trim()) {
      setRestorePin('');
    } else {
      const digits = (rec.phone || '')
        .replace(/[٠-٩]/g, (d) => String('٠١٢٣٤٥٦٧٨٩'.indexOf(d)))
        .replace(/[۰-۹]/g, (d) => String('۰۱۲۳۴۵۶۷۸۹'.indexOf(d)))
        .replace(/\D/g, '');
      setRestorePin(digits.length >= 4 ? digits.slice(-4) : '1234');
    }
  };

  const handleConfirmRestore = async () => {
    if (!restoreTarget || !onRestoreDeletedUser || isRestoring) return;
    const cleanPin = restorePin
      .trim()
      .replace(/[٠-٩]/g, (d) => String('٠١٢٣٤٥٦٧٨٩'.indexOf(d)))
      .replace(/[۰-۹]/g, (d) => String('۰۱۲۳۴۵۶۷۸۹'.indexOf(d)));
    const hasSavedPin = Boolean(restoreTarget.pinHash && restoreTarget.pinHash.trim());
    if (!hasSavedPin && !/^\d{4}$/.test(cleanPin)) {
      onFeedback('يرجى إدخال رقم سري مكوّن من 4 أرقام للمشترك');
      return;
    }
    if (cleanPin && !/^\d{4}$/.test(cleanPin)) {
      onFeedback('الرقم السري يجب أن يتكون من 4 أرقام');
      return;
    }
    setIsRestoring(true);
    const ok = await onRestoreDeletedUser(restoreTarget, cleanPin || undefined);
    setIsRestoring(false);
    if (ok) {
      setRestoreTarget(null);
      setRestorePin('');
    }
  };

  const activeStats = useMemo(() => {
    const isTrialNow = FastCalendar.isTrialMode();
    const activeIds = new Set<string>();
    allSubmissions.forEach((s) => {
      const pk = s.periodKey || '';
      if (pk.startsWith('BONUS_') || pk === 'REF_LINK' || pk.startsWith('REF_BONUS_')) return;
      if (s.status !== 'approved' && s.status !== 'pending') return;
      if (!isTrialNow && !FastCalendar.isOfficialSubmission(s)) return;
      activeIds.add(s.userId);
    });
    leaderboard.forEach((e) => {
      if (e.totalApprovedPoints > 0 || e.user.bonusPoints > 0) activeIds.add(e.user.id);
    });
    users.forEach((u) => {
      if (u.bonusPoints > 0) activeIds.add(u.id);
    });
    const activeCount = users.filter((u) => activeIds.has(u.id)).length;
    const inactiveZeroCount = Math.max(users.length - activeCount, 0);
    return { activeCount, inactiveZeroCount };
  }, [users, leaderboard, allSubmissions]);

  const sortedDeletedUsers = useMemo(
    () => [...deletedUsers].sort((a, b) => b.deletedAt - a.deletedAt),
    [deletedUsers]
  );

  const autoDeletedCount = useMemo(
    () => sortedDeletedUsers.filter((d) => d.reason === 'auto_inactivity').length,
    [sortedDeletedUsers]
  );
  const manualDeletedCount = Math.max(sortedDeletedUsers.length - autoDeletedCount, 0);

  const filteredDeletedUsers = useMemo(() => {
    const q = deletedQuery.trim().toLowerCase();
    return sortedDeletedUsers.filter((rec) => {
      if (deletedReasonFilter === 'auto' && rec.reason !== 'auto_inactivity') return false;
      if (deletedReasonFilter === 'manual' && rec.reason !== 'admin_manual') return false;
      if (!q) return true;
      const hay = `${rec.fullName} ${rec.phone} ${rec.referralCode} ${rec.reasonText} ${formatTimestampArabic(rec.deletedAt)}`.toLowerCase();
      return hay.includes(q);
    });
  }, [sortedDeletedUsers, deletedReasonFilter, deletedQuery]);

  const handleUpdatePin = async () => {
    if (savingPin) return;
    setSavingPin(true);
    const ok = await onChangeAdminPin(currentPin, newPin);
    setSavingPin(false);
    if (ok) {
      setCurrentPin('');
      setNewPin('');
    }
  };

  return (
    <div className="space-y-3">
      {/* Card 1: Export Management Report (Collapsed by Default) */}
      <div className="overflow-hidden rounded-[20px] border border-gold-warm/60 bg-white shadow-xs">
        <button
          type="button"
          onClick={() => setExportCardOpen((v) => !v)}
          data-testid="admin_export_card_toggle"
          aria-expanded={exportCardOpen}
          className="flex w-full items-center justify-between gap-3 p-4 text-right transition hover:bg-parchment/45"
        >
          <div className="flex min-w-0 flex-1 items-center gap-3">
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-burgundy/10 text-burgundy">
              <FileSpreadsheet className="h-5 w-5" />
            </span>
            <div className="min-w-0 flex-1">
              <h3 className="text-sm font-extrabold text-midnight">
                تصدير تقرير التقييم للإدارة 🎁
              </h3>
              <p className="mt-0.5 truncate text-[11px] text-ink-muted">
                {usersCount} مشارك ({activeStats.activeCount} متفاعل) • {deletedUsers.length} محذوف • Excel (7 صفحات)
              </p>
            </div>
          </div>
          <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-parchment/80 text-midnight">
            {exportCardOpen ? (
              <ChevronUp className="h-4 w-4" />
            ) : (
              <ChevronDown className="h-4 w-4" />
            )}
          </span>
        </button>

        {exportCardOpen && (
          <div className="space-y-3 border-t border-parchment-border px-4 pb-4 pt-3">
            <p className="text-xs leading-relaxed text-ink-muted">
              عدد المشاركين: {usersCount} ({activeStats.activeCount} متفاعل • {activeStats.inactiveZeroCount} بصفر نقاط) • المحذوفون: {deletedUsers.length} • المهام المعتمدة: {approvedCount}.
              <br />
              يُصدّر ملف Excel (.xlsx) مبسّط ومنسّق بالألوان ومؤشرات التقدم يضم <strong>7 صفحات واضحة للتقييم</strong>: الملخص والمؤشرات، لوحة الأبطال، تطور الالتزام اليومي، مقارنة الأسابيع، الالتزام بكل مهمة، الرسم البياني اليومي، وصفحة مخصصة لـ <strong>المحذوفين ومؤشراتهم</strong>.
            </p>

            {/* Option: Isolate Active Participants (Exclude 0-Point Inactive Users) */}
            <button
              type="button"
              onClick={() => setExcludeInactiveZeroPoints((prev) => !prev)}
              data-testid="admin_export_exclude_zero_toggle"
              aria-pressed={excludeInactiveZeroPoints}
              className={`flex w-full items-center justify-between gap-3 rounded-2xl border p-3 text-right transition ${
                excludeInactiveZeroPoints
                  ? 'border-midnight bg-midnight/5'
                  : 'border-parchment-outline bg-parchment/45 hover:bg-parchment/80'
              }`}
            >
              <div className="min-w-0 flex-1">
                <p className="text-xs font-extrabold text-midnight">
                  عزل غير المتفاعلين (نقاطهم صفر) من التقرير
                </p>
                <p className="mt-0.5 text-[11px] leading-relaxed text-ink-muted">
                  {excludeInactiveZeroPoints
                    ? `مفعّل: سيتم استبعاد ${activeStats.inactiveZeroCount} مشتركاً بصفر نقاط وحساب جميع النسب والصفحات على ${activeStats.activeCount} متفاعلاً فقط.`
                    : `استبعاد ${activeStats.inactiveZeroCount} مشتركاً لم ينجزوا أي مهمة لإظهار النسب الحقيقية للمتفاعلين (${activeStats.activeCount} شاب).`}
                </p>
              </div>
              <span
                className={`relative inline-flex h-6 w-11 shrink-0 items-center rounded-full transition ${
                  excludeInactiveZeroPoints ? 'bg-midnight' : 'bg-parchment-outline'
                }`}
              >
                <span
                  className={`inline-block h-4 w-4 rounded-full bg-white shadow transition-transform ${
                    excludeInactiveZeroPoints ? '-translate-x-6' : '-translate-x-1'
                  }`}
                />
              </span>
            </button>

            <button
              type="button"
              onClick={() => onExportCsv(excludeInactiveZeroPoints)}
              data-testid="admin_export_excel_button"
              className="flex h-[52px] w-full items-center justify-center gap-2 rounded-2xl bg-burgundy text-sm font-bold text-white shadow transition hover:opacity-95"
            >
              <Download className="h-5 w-5" />
              <span>
                {excludeInactiveZeroPoints
                  ? `تصدير تقرير المتفاعلين فقط (${activeStats.activeCount} شاب — 7 صفحات)`
                  : 'تصدير تقرير التقييم للإدارة (Excel — 7 صفحات + المحذوفين)'}
              </span>
            </button>
          </div>
        )}
      </div>

      {/* Card 2: Deleted Participants Archive & Excel Export (Collapsed by Default) */}
      <div className="overflow-hidden rounded-[20px] border border-rose-200 bg-white shadow-xs">
        <button
          type="button"
          onClick={() => setDeletedCardOpen((v) => !v)}
          data-testid="admin_deleted_users_card_toggle"
          aria-expanded={deletedCardOpen}
          className="flex w-full items-center justify-between gap-3 p-4 text-right transition hover:bg-rose-50/40"
        >
          <div className="flex min-w-0 flex-1 items-center gap-3">
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-rose-100 text-rose-700">
              <Trash2 className="h-5 w-5" />
            </span>
            <div className="min-w-0 flex-1">
              <div className="flex flex-wrap items-center gap-1.5">
                <h3 className="text-sm font-extrabold text-midnight">
                  سجل المشتركين المحذوفين
                </h3>
                <span
                  className={`rounded-full px-2 py-0.5 text-[10.5px] font-extrabold ${
                    sortedDeletedUsers.length > 0
                      ? 'bg-rose-100 text-rose-800'
                      : 'bg-parchment-variant text-ink-muted'
                  }`}
                >
                  {sortedDeletedUsers.length}
                </span>
              </div>
              <p className="mt-0.5 truncate text-[11px] text-ink-muted">
                {sortedDeletedUsers.length > 0
                  ? `تلقائي: ${autoDeletedCount} • يدوي: ${manualDeletedCount} • التواريخ والتفاصيل + تصدير Excel`
                  : 'عرض كل المحذوفين تلقائياً أو يدوياً بتفاصيلهم وتصديرهم Excel'}
              </p>
            </div>
          </div>
          <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-rose-50 text-rose-700">
            {deletedCardOpen ? (
              <ChevronUp className="h-4 w-4" />
            ) : (
              <ChevronDown className="h-4 w-4" />
            )}
          </span>
        </button>

        {deletedCardOpen && (
          <div className="space-y-3 border-t border-rose-100 px-4 pb-4 pt-3">
            <p className="text-xs leading-relaxed text-ink-muted">
              يُحفظ هنا تلقائياً كل مشترك يتم حذفه (سواءً <strong>حذف تلقائي بعد 5 أيام بدون تفاعل</strong> أو <strong>حذف يدوي من الأدمن</strong>) مع تاريخ ووقت الحذف وكامل بياناته ونقاطه وقت الحذف.
            </p>

            {/* Export Deleted Users Excel Button */}
            <button
              type="button"
              disabled={filteredDeletedUsers.length === 0}
              onClick={() => onExportDeletedUsers(filteredDeletedUsers)}
              data-testid="admin_export_deleted_users_excel_button"
              className="flex h-12 w-full items-center justify-center gap-2 rounded-2xl bg-rose-700 text-xs font-extrabold text-white shadow transition hover:bg-rose-800 disabled:cursor-not-allowed disabled:opacity-45"
            >
              <Download className="h-4 w-4" />
              <span>
                {filteredDeletedUsers.length > 0
                  ? `تصدير سجل المحذوفين في شيت Excel (${filteredDeletedUsers.length} مشترك)`
                  : 'تصدير سجل المحذوفين (Excel)'}
              </span>
            </button>

            {sortedDeletedUsers.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-parchment-outline bg-parchment/40 p-4 text-center">
                <p className="text-xs font-bold text-midnight">
                  لا يوجد مشتركين محذوفين مسجلين حتى الآن
                </p>
                <p className="mt-1 text-[11px] text-ink-muted">
                  بمجرد حذف أي مشترك تلقائياً أو يدوياً سيظهر هنا فوراً بتاريخه وتفاصيله الكاملة.
                </p>
              </div>
            ) : (
              <>
                {/* Filter Chips */}
                <div className="flex flex-wrap items-center gap-1.5">
                  <button
                    type="button"
                    onClick={() => setDeletedReasonFilter('all')}
                    className={`rounded-full border px-2.5 py-1 text-[11px] font-bold transition ${
                      deletedReasonFilter === 'all'
                        ? 'border-midnight bg-midnight text-white'
                        : 'border-parchment-outline bg-white text-ink-muted hover:bg-parchment/70'
                    }`}
                  >
                    الكل ({sortedDeletedUsers.length})
                  </button>
                  <button
                    type="button"
                    onClick={() => setDeletedReasonFilter('auto')}
                    className={`rounded-full border px-2.5 py-1 text-[11px] font-bold transition ${
                      deletedReasonFilter === 'auto'
                        ? 'border-rose-700 bg-rose-700 text-white'
                        : 'border-rose-200 bg-rose-50 text-rose-800 hover:bg-rose-100'
                    }`}
                  >
                    حذف تلقائي ({autoDeletedCount})
                  </button>
                  <button
                    type="button"
                    onClick={() => setDeletedReasonFilter('manual')}
                    className={`rounded-full border px-2.5 py-1 text-[11px] font-bold transition ${
                      deletedReasonFilter === 'manual'
                        ? 'border-amber-700 bg-amber-600 text-white'
                        : 'border-amber-200 bg-amber-50 text-amber-900 hover:bg-amber-100'
                    }`}
                  >
                    حذف يدوي ({manualDeletedCount})
                  </button>
                </div>

                {/* Search Input */}
                <div className="relative">
                  <Search className="pointer-events-none absolute right-3 top-1/2 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                  <input
                    type="text"
                    value={deletedQuery}
                    onChange={(e) => setDeletedQuery(e.target.value)}
                    placeholder="ابحث بالاسم أو الموبايل أو كود الشير..."
                    data-testid="admin_deleted_users_search_input"
                    className="h-10 w-full rounded-xl border border-parchment-outline bg-parchment/30 pl-8 pr-9 text-xs text-ink-deep outline-none focus:border-midnight focus:bg-white"
                  />
                  {deletedQuery && (
                    <button
                      type="button"
                      onClick={() => setDeletedQuery('')}
                      aria-label="مسح البحث"
                      className="absolute left-2 top-1/2 flex h-6 w-6 -translate-y-1/2 items-center justify-center rounded-full text-ink-muted hover:bg-parchment-variant"
                    >
                      <X className="h-3.5 w-3.5" />
                    </button>
                  )}
                </div>

                {/* Deleted Users List */}
                {filteredDeletedUsers.length === 0 ? (
                  <p className="py-3 text-center text-xs text-ink-muted">
                    لا توجد نتائج مطابقة للبحث.
                  </p>
                ) : (
                  <div className="max-h-[420px] space-y-2 overflow-y-auto pl-0.5">
                    {filteredDeletedUsers.map((rec) => {
                      const isAuto = rec.reason === 'auto_inactivity';
                      const createdText =
                        rec.createdAt > 0
                          ? formatTimestampArabic(rec.createdAt).split('•')[0].trim()
                          : 'غير مسجل';
                      return (
                        <div
                          key={rec.id}
                          className="rounded-2xl border border-parchment-border bg-parchment/35 p-3"
                        >
                          <div className="flex items-start justify-between gap-2">
                            <div className="min-w-0 flex-1">
                              <div className="flex flex-wrap items-center gap-1.5">
                                <span className="text-xs font-extrabold text-midnight">
                                  {rec.fullName}
                                </span>
                                <span
                                  className={`rounded-full px-2 py-0.5 text-[10px] font-extrabold ${
                                    isAuto
                                      ? 'bg-rose-100 text-rose-800'
                                      : 'bg-amber-100 text-amber-900'
                                  }`}
                                >
                                  {isAuto ? 'حذف تلقائي' : 'حذف يدوي'}
                                </span>
                                {rec.referralCode && (
                                  <span
                                    dir="ltr"
                                    className="rounded-full bg-white px-1.5 py-0.5 text-[10px] font-bold text-ink-muted ring-1 ring-parchment-outline"
                                  >
                                    #{rec.referralCode}
                                  </span>
                                )}
                              </div>
                              <p className="mt-1 text-[11px] font-bold text-rose-800">
                                تاريخ الحذف: {formatTimestampArabic(rec.deletedAt)}
                              </p>
                            </div>
                            <div className="flex shrink-0 items-center gap-1.5">
                              {onRestoreDeletedUser && (
                                <button
                                  type="button"
                                  onClick={() => openRestoreDialog(rec)}
                                  data-testid={`admin_restore_deleted_user_${rec.id}`}
                                  title="استرجاع المشترك للسجل بنفس نقاطه"
                                  className="inline-flex h-8 shrink-0 items-center gap-1 rounded-full bg-midnight px-2.5 text-[11px] font-extrabold text-white shadow-xs transition hover:bg-midnight/90"
                                >
                                  <RotateCcw className="h-3.5 w-3.5" />
                                  <span>استرجاع للسجل</span>
                                </button>
                              )}
                              {rec.phone && (
                                <button
                                  type="button"
                                  onClick={() => {
                                    const ok = openWhatsAppChat(
                                      rec.phone,
                                      `سلام ونعمة يا ${rec.fullName} ✝️✨\nنفتقدك جداً في «تحدي طريق المزود»! تقدر ترجع تكمل معنا الرحلة بنفس نقاطك دلوقتي 💛`
                                    );
                                    if (!ok) onFeedback('رقم الموبايل غير صالح للواتساب');
                                  }}
                                  title="مراسلة عبر واتساب"
                                  className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-emerald-50 text-emerald-700 ring-1 ring-emerald-200 transition hover:bg-emerald-100"
                                >
                                  <MessageCircle className="h-4 w-4" />
                                </button>
                              )}
                            </div>
                          </div>

                          <div className="mt-2 grid grid-cols-2 gap-x-3 gap-y-1 rounded-xl bg-white/90 px-2.5 py-2 text-[11px] text-ink-muted">
                            <span>
                              الموبايل:{' '}
                              <strong dir="ltr" className="text-ink-deep">
                                {rec.phone || 'غير مسجل'}
                              </strong>
                            </span>
                            <span>
                              الاشتراك:{' '}
                              <strong className="text-ink-deep">{createdText}</strong>
                            </span>
                            <span>
                              النقاط وقت الحذف:{' '}
                              <strong className="text-midnight">
                                {rec.totalApprovedPoints} نقطة
                              </strong>
                            </span>
                            <span>
                              المهام المعتمدة:{' '}
                              <strong className="text-ink-deep">
                                {rec.approvedTasksCount}
                              </strong>
                              {rec.bonusPoints !== 0 ? ` (بونص ${rec.bonusPoints})` : ''}
                            </span>
                            <span>
                              أيام عدم التفاعل:{' '}
                              <strong className="text-rose-700">
                                {rec.inactiveDays} يوم
                              </strong>
                            </span>
                            <span>
                              آخر نشاط:{' '}
                              <strong className="text-ink-deep">
                                {rec.lastActivityDate || 'لم يسجل مهمة'}
                              </strong>
                            </span>
                          </div>
                          <p className="mt-1.5 text-[11px] text-ink-muted">
                            السبب: <span className="font-semibold text-ink-deep">{rec.reasonText}</span>
                          </p>
                        </div>
                      );
                    })}
                  </div>
                )}
              </>
            )}
          </div>
        )}
      </div>

      {/* Restore Deleted Participant Confirmation Modal */}
      {restoreTarget && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
          onClick={() => {
            if (!isRestoring) setRestoreTarget(null);
          }}
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md rounded-3xl border border-parchment-border bg-white p-5 shadow-2xl"
          >
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-2.5">
                <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-emerald-50 text-emerald-700">
                  <RotateCcw className="h-5 w-5" />
                </span>
                <div>
                  <h4 className="text-sm font-extrabold text-midnight">
                    استرجاع المشترك للسجل
                  </h4>
                  <p className="text-[11px] text-ink-muted">
                    إعادة تفعيل الحساب بنفس النقاط وكود الشير
                  </p>
                </div>
              </div>
              <button
                type="button"
                disabled={isRestoring}
                onClick={() => setRestoreTarget(null)}
                aria-label="إغلاق"
                className="flex h-8 w-8 items-center justify-center rounded-full text-ink-muted hover:bg-parchment-variant"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="mt-4 space-y-1.5 rounded-2xl border border-parchment-border bg-parchment/45 p-3 text-xs">
              <div className="flex items-center justify-between gap-2">
                <span className="text-ink-muted">الاسم:</span>
                <strong className="text-midnight">{restoreTarget.fullName}</strong>
              </div>
              <div className="flex items-center justify-between gap-2">
                <span className="text-ink-muted">النقاط التي ستعود لحسابه:</span>
                <strong className="text-emerald-700">
                  {restoreTarget.totalApprovedPoints} نقطة
                </strong>
              </div>
              <div className="flex items-center justify-between gap-2">
                <span className="text-ink-muted">الموبايل:</span>
                <strong dir="ltr" className="text-ink-deep">
                  {restoreTarget.phone || 'غير مسجل'}
                </strong>
              </div>
              {restoreTarget.referralCode && (
                <div className="flex items-center justify-between gap-2">
                  <span className="text-ink-muted">كود الشير:</span>
                  <strong dir="ltr" className="text-ink-deep">
                    #{restoreTarget.referralCode}
                  </strong>
                </div>
              )}
            </div>

            <p className="mt-3 text-[11.5px] leading-relaxed text-ink-muted">
              سيعود المشترك فوراً إلى <strong>لوحة الأبطال والشباب</strong> بنفس رصيده (
              <strong>{restoreTarget.totalApprovedPoints} نقطة</strong>) وكود الشير الخاص به، مع منحه{' '}
              <strong>مهلة 5 أيام جديدة</strong> للتفاعل حتى لا يُحذف تلقائياً.
            </p>

            <div className="mt-3">
              <label className="mb-1 block text-xs font-bold text-midnight">
                {restoreTarget.pinHash
                  ? 'الرقم السري للدخول (اختياري لتغييره — 4 أرقام)'
                  : 'الرقم السري للدخول (4 أرقام)'}
              </label>
              <input
                type="text"
                inputMode="numeric"
                maxLength={4}
                dir="ltr"
                value={restorePin}
                onChange={(e) => setRestorePin(e.target.value.slice(0, 4))}
                placeholder={
                  restoreTarget.pinHash
                    ? 'اتركه فارغاً للإبقاء على كلمة السر الأصلية'
                    : 'مثال: 1234'
                }
                data-testid="admin_restore_pin_input"
                className="h-11 w-full rounded-xl border border-parchment-outline bg-parchment/30 px-3 text-center text-sm font-bold tracking-widest text-midnight outline-none focus:border-midnight focus:bg-white"
              />
              <p className="mt-1 text-[11px] leading-relaxed text-ink-muted">
                {restoreTarget.pinHash
                  ? 'كلمة السر الأصلية محفوظة — اترك الخانة فارغة لو عايز يدخل بنفس رقمه السري القديم.'
                  : 'هذا الحساب حُذف قبل حفظ كلمة السر الأصلية — يمكنك تعديل الرقم السري هنا وإرساله للمشترك ليدخل به فوراً.'}
              </p>
            </div>

            <div className="mt-4 flex items-center justify-end gap-2">
              <button
                type="button"
                disabled={isRestoring}
                onClick={() => setRestoreTarget(null)}
                className="h-10 rounded-xl border border-parchment-outline px-4 text-xs font-bold text-ink-muted hover:bg-parchment/60"
              >
                إلغاء
              </button>
              <button
                type="button"
                disabled={isRestoring}
                onClick={handleConfirmRestore}
                data-testid="admin_confirm_restore_user_button"
                className="inline-flex h-10 items-center gap-1.5 rounded-xl bg-midnight px-4 text-xs font-extrabold text-white shadow transition hover:bg-midnight/90 disabled:opacity-50"
              >
                <RotateCcw className="h-3.5 w-3.5" />
                <span>{isRestoring ? 'جارٍ الاسترجاع...' : 'تأكيد الاسترجاع للسجل'}</span>
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Card 3: Change Admin Password (Collapsed by Default) */}
      <div className="overflow-hidden rounded-[20px] border border-parchment-border bg-white shadow-xs">
        <button
          type="button"
          onClick={() => setPinCardOpen((v) => !v)}
          data-testid="admin_change_pin_card_toggle"
          aria-expanded={pinCardOpen}
          className="flex w-full items-center justify-between gap-3 p-4 text-right transition hover:bg-parchment/45"
        >
          <div className="flex min-w-0 flex-1 items-center gap-3">
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-midnight/10 text-midnight">
              <Lock className="h-5 w-5" />
            </span>
            <div className="min-w-0 flex-1">
              <h3 className="text-sm font-extrabold text-midnight">
                تغيير كلمة مرور الأدمن
              </h3>
              <p className="mt-0.5 truncate text-[11px] text-ink-muted">
                تحديث كلمة المرور في قاعدة البيانات وتطبيقها فوراً على جميع الأجهزة
              </p>
            </div>
          </div>
          <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-parchment/80 text-midnight">
            {pinCardOpen ? (
              <ChevronUp className="h-4 w-4" />
            ) : (
              <ChevronDown className="h-4 w-4" />
            )}
          </span>
        </button>

        {pinCardOpen && (
          <div className="space-y-3 border-t border-parchment-border px-4 pb-4 pt-3">
            <p className="text-xs text-ink-muted">
              يتم تحديث كلمة المرور مباشرة في قاعدة البيانات وتُطبّق فوراً على جميع الأجهزة.
            </p>
            <Field
              label="كلمة المرور الحالية"
              type="password"
              value={currentPin}
              onChange={setCurrentPin}
            />
            <Field
              label="كلمة المرور الجديدة (4 أحرف أو أرقام فأكثر)"
              type="password"
              value={newPin}
              onChange={setNewPin}
            />
            <button
              type="button"
              disabled={savingPin}
              onClick={handleUpdatePin}
              className="h-12 w-full rounded-xl bg-midnight text-sm font-bold text-white shadow hover:bg-midnight-dark disabled:opacity-60"
            >
              {savingPin ? 'جاري التحديث في قاعدة البيانات...' : 'تحديث كلمة مرور الأدمن'}
            </button>
          </div>
        )}
      </div>
    </div>
  );
};

/* ---------------- Reusable Modals & Form Controls ---------------- */
const ModalFrame: React.FC<{
  title: string;
  onClose: () => void;
  children: React.ReactNode;
}> = ({ title, onClose, children }) => (
  <div
    className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
    onClick={onClose}
  >
    <div
      className="max-h-[90vh] w-full max-w-md overflow-y-auto rounded-3xl bg-white p-5 shadow-2xl animate-slide-up"
      onClick={(e) => e.stopPropagation()}
    >
      <div className="mb-4 flex items-center justify-between gap-2">
        <h3 className="text-base font-bold text-midnight">{title}</h3>
        <button
          type="button"
          onClick={onClose}
          aria-label="إغلاق"
          className="flex h-8 w-8 items-center justify-center rounded-full text-ink-muted hover:bg-parchment-variant"
        >
          <X className="h-4 w-4" />
        </button>
      </div>
      {children}
    </div>
  </div>
);

const Field: React.FC<{
  label: string;
  value: string;
  onChange: (v: string) => void;
  placeholder?: string;
  type?: string;
  dir?: 'rtl' | 'ltr';
}> = ({ label, value, onChange, placeholder, type = 'text', dir }) => (
  <div>
    <label className="mb-1 block text-xs font-semibold text-ink-deep">{label}</label>
    <input
      type={type}
      dir={dir}
      value={value}
      onChange={(e) => onChange(e.target.value)}
      placeholder={placeholder}
      className="h-11 w-full rounded-xl border border-parchment-outline bg-parchment/30 px-3 text-sm text-ink-deep outline-none focus:border-midnight focus:bg-white"
    />
  </div>
);

const TextAreaField: React.FC<{
  label: string;
  value: string;
  onChange: (v: string) => void;
  rows?: number;
}> = ({ label, value, onChange, rows = 3 }) => (
  <div>
    <label className="mb-1 block text-xs font-semibold text-ink-deep">{label}</label>
    <textarea
      rows={rows}
      value={value}
      onChange={(e) => onChange(e.target.value)}
      className="w-full rounded-xl border border-parchment-outline bg-parchment/30 p-3 text-sm text-ink-deep outline-none focus:border-midnight focus:bg-white"
    />
  </div>
);

const AddUserModal: React.FC<{
  onClose: () => void;
  onConfirm: (name: string, phone: string, pin: string, bonus: number) => void;
}> = ({ onClose, onConfirm }) => {
  const [name, setName] = useState('');
  const [phone, setPhone] = useState('');
  const [pin, setPin] = useState('');
  const [bonusStr, setBonusStr] = useState('0');
  return (
    <ModalFrame title="إضافة مشارك جديد" onClose={onClose}>
      <div className="space-y-3">
        <Field label="الاسم بالكامل *" value={name} onChange={setName} />
        <Field
          label="رقم الواتساب / الموبايل"
          value={phone}
          onChange={setPhone}
          placeholder="مثال: 0501234567"
          dir="ltr"
        />
        <Field
          label="الرقم السري (4 أرقام PIN) *"
          type="password"
          value={pin}
          onChange={(v) => setPin(v.replace(/\D/g, '').slice(0, 4))}
        />
        <Field
          label="نقاط بداية / بونص (اختياري)"
          value={bonusStr}
          onChange={(v) => setBonusStr(v.replace(/[^0-9-]/g, ''))}
        />
      </div>
      <div className="mt-5 flex justify-end gap-2">
        <button
          type="button"
          onClick={onClose}
          className="rounded-xl px-4 py-2 text-sm font-semibold text-ink-muted hover:bg-parchment-variant"
        >
          إلغاء
        </button>
        <button
          type="button"
          onClick={() => onConfirm(name, phone, pin, parseInt(bonusStr, 10) || 0)}
          className="rounded-xl bg-midnight px-4 py-2 text-sm font-bold text-white"
        >
          إضافة المشارك
        </button>
      </div>
    </ModalFrame>
  );
};

const EditUserModal: React.FC<{
  entry: LeaderboardEntry;
  onClose: () => void;
  onConfirm: (name: string, phone: string, newPin: string) => void;
}> = ({ entry, onClose, onConfirm }) => {
  const [name, setName] = useState(entry.user.fullName);
  const [phone, setPhone] = useState(entry.user.phone);
  const [newPin, setNewPin] = useState('');
  return (
    <ModalFrame title="تعديل بيانات المشارك" onClose={onClose}>
      <div className="space-y-3">
        <Field label="الاسم بالكامل *" value={name} onChange={setName} />
        <Field label="رقم الواتساب / الموبايل" value={phone} onChange={setPhone} dir="ltr" />
        <Field
          label="رقم سري جديد (اختياري - اتركه فارغاً للإبقاء)"
          type="password"
          value={newPin}
          onChange={(v) => setNewPin(v.replace(/\D/g, '').slice(0, 4))}
        />
      </div>
      <div className="mt-5 flex justify-end gap-2">
        <button
          type="button"
          onClick={onClose}
          className="rounded-xl px-4 py-2 text-sm font-semibold text-ink-muted hover:bg-parchment-variant"
        >
          إلغاء
        </button>
        <button
          type="button"
          onClick={() => onConfirm(name, phone, newPin)}
          className="rounded-xl bg-midnight px-4 py-2 text-sm font-bold text-white"
        >
          حفظ التعديلات
        </button>
      </div>
    </ModalFrame>
  );
};

const RejectSubmissionModal: React.FC<{
  submission: TaskSubmission;
  onClose: () => void;
  onConfirm: (reason: string) => void;
}> = ({ submission, onClose, onConfirm }) => {
  const [reason, setReason] = useState('');
  return (
    <ModalFrame title={`رفض مشاركة ${submission.userName}`} onClose={onClose}>
      <p className="mb-3 text-xs text-ink-muted">
        المهمة: {submission.taskTitle} (+{submission.points} نقطة)
      </p>
      <Field
        label="سبب الرفض (اختياري)"
        value={reason}
        onChange={setReason}
        placeholder="مثال: يرجى التأكد من إتمام المهمة وإعادة التسجيل"
      />
      <div className="mt-5 flex justify-end gap-2">
        <button
          type="button"
          onClick={onClose}
          className="rounded-xl px-4 py-2 text-sm font-semibold text-ink-muted hover:bg-parchment-variant"
        >
          إلغاء
        </button>
        <button
          type="button"
          onClick={() => onConfirm(reason)}
          className="rounded-xl bg-status-rejected px-4 py-2 text-sm font-bold text-white"
        >
          تأكيد الرفض
        </button>
      </div>
    </ModalFrame>
  );
};

const BonusModal: React.FC<{
  entry: LeaderboardEntry;
  onClose: () => void;
  onConfirm: (delta: number, reason: string) => void;
}> = ({ entry, onClose, onConfirm }) => {
  const [deltaStr, setDeltaStr] = useState('100');
  const [reason, setReason] = useState('فائز في المسابقة الأسبوعية');
  return (
    <ModalFrame title={`إضافة / خصم نقاط • ${entry.user.fullName}`} onClose={onClose}>
      <p className="mb-3 text-xs text-ink-muted">
        استخدم رقم موجب للإضافة (مثل 100) أو رقم سالب للخصم (مثل -50).
      </p>
      <div className="space-y-3">
        <Field label="عدد النقاط (+ أو -)" value={deltaStr} onChange={setDeltaStr} />
        <Field label="السبب / الملاحظة" value={reason} onChange={setReason} />
      </div>
      <div className="mt-5 flex justify-end gap-2">
        <button
          type="button"
          onClick={onClose}
          className="rounded-xl px-4 py-2 text-sm font-semibold text-ink-muted hover:bg-parchment-variant"
        >
          إلغاء
        </button>
        <button
          type="button"
          onClick={() => onConfirm(parseInt(deltaStr.trim(), 10) || 0, reason)}
          className="rounded-xl bg-midnight px-4 py-2 text-sm font-bold text-white"
        >
          حفظ التعديل
        </button>
      </div>
    </ModalFrame>
  );
};

const EditBonusRecordModal: React.FC<{
  entry: LeaderboardEntry;
  submission: TaskSubmission;
  initialDelta: number;
  onClose: () => void;
  onConfirm: (newDelta: number, newReason: string) => void;
}> = ({ entry, submission, initialDelta, onClose, onConfirm }) => {
  const [deltaStr, setDeltaStr] = useState(String(initialDelta));
  const [reason, setReason] = useState(submission.note);
  return (
    <ModalFrame title={`تعديل سجل البونص / الخصم • ${entry.user.fullName}`} onClose={onClose}>
      <p className="mb-3 text-xs text-ink-muted">
        تاريخ التسجيل: {formatTimestampArabic(submission.submittedAt)} — يمكنك تعديل القيمة (+
        للإضافة أو - للخصم) أو تعديل السبب، وسيُحدَّث رصيد المشارك تلقائياً.
      </p>
      <div className="space-y-3">
        <Field label="عدد النقاط (+ أو -)" value={deltaStr} onChange={setDeltaStr} />
        <Field label="السبب / الملاحظة" value={reason} onChange={setReason} />
      </div>
      <div className="mt-5 flex justify-end gap-2">
        <button
          type="button"
          onClick={onClose}
          className="rounded-xl px-4 py-2 text-sm font-semibold text-ink-muted hover:bg-parchment-variant"
        >
          إلغاء
        </button>
        <button
          type="button"
          data-testid="confirm_edit_bonus_record_button"
          onClick={() => onConfirm(parseInt(deltaStr.trim(), 10) || 0, reason)}
          className="rounded-xl bg-midnight px-4 py-2 text-sm font-bold text-white"
        >
          حفظ التعديل
        </button>
      </div>
    </ModalFrame>
  );
};

const EditTaskModal: React.FC<{
  task: ChallengeTask;
  onClose: () => void;
  onConfirm: (updated: ChallengeTask) => void;
}> = ({ task, onClose, onConfirm }) => {
  const [title, setTitle] = useState(task.title);
  const [pointsStr, setPointsStr] = useState(String(task.points));
  return (
    <ModalFrame title="تعديل المهمة والنقاط" onClose={onClose}>
      <div className="space-y-3">
        <Field label="اسم المهمة" value={title} onChange={setTitle} />
        <Field
          label="قيمة النقاط"
          value={pointsStr}
          onChange={(v) => setPointsStr(v.replace(/\D/g, ''))}
        />
      </div>
      <div className="mt-5 flex justify-end gap-2">
        <button
          type="button"
          onClick={onClose}
          className="rounded-xl px-4 py-2 text-sm font-semibold text-ink-muted hover:bg-parchment-variant"
        >
          إلغاء
        </button>
        <button
          type="button"
          onClick={() => {
            const parsed = parseInt(pointsStr, 10);
            const safePts = Number.isNaN(parsed) ? task.points : Math.min(Math.max(parsed, 10), 2000);
            onConfirm({
              ...task,
              title: title.trim() || task.title,
              points: safePts,
            });
          }}
          className="rounded-xl bg-midnight px-4 py-2 text-sm font-bold text-white"
        >
          حفظ
        </button>
      </div>
    </ModalFrame>
  );
};

const ADMIN_RETRY_REASON_CHIPS = [
  'فصل الإنترنت أثناء الحل',
  'إغلاق التطبيق بالخطأ',
  'مشكلة تقنية في الجهاز',
  'ظرف طارئ',
];

const ApproveQuizRetryModal: React.FC<{
  submission: TaskSubmission;
  weekNumber: number;
  requestedReason: string | null;
  onClose: () => void;
  onConfirm: (reason: string, targetAttempt: number) => Promise<void>;
}> = ({ submission, weekNumber, requestedReason, onClose, onConfirm }) => {
  const prevUsed = Math.max(1, parseQuizAttemptsFromNote(submission.note).attemptsUsed);
  const existingApproval = parseQuizRetryApprovalFromAdminNote(submission.adminNote);
  const currentGranted = existingApproval.approved
    ? Math.max(existingApproval.grantedAttempt ?? 2, prevUsed + 1)
    : 0;
  const minTargetAttempt = Math.max(prevUsed + 1, currentGranted + 1, 2);

  const [targetAttempt, setTargetAttempt] = useState<number>(minTargetAttempt);
  const [reason, setReason] = useState(requestedReason ?? '');
  const [submitting, setSubmitting] = useState(false);

  const extraAddedCount = Math.max(1, targetAttempt - prevUsed);

  return (
    <ModalFrame
      title={
        targetAttempt <= 2
          ? `فتح المحاولة الثانية — مسابقة الأسبوع ${weekNumber}`
          : `فتح محاولة إضافية (#${targetAttempt}) — مسابقة الأسبوع ${weekNumber}`
      }
      onClose={onClose}
    >
      <div className="space-y-3">
        <div className="rounded-xl border border-parchment-border bg-parchment/50 p-3 text-xs space-y-1">
          <div className="flex items-center justify-between gap-2">
            <p className="font-extrabold text-midnight">المشارك: {submission.userName}</p>
            <span className="rounded-full bg-gold-warm/20 px-2 py-0.5 text-[10.5px] font-extrabold text-midnight">
              استخدم {prevUsed} {prevUsed === 1 ? 'محاولة' : 'محاولات'}
            </span>
          </div>
          <p className="text-ink-muted">{submission.taskTitle}</p>
          {requestedReason && (
            <p className="rounded-lg bg-amber-50 border border-amber-300 px-2.5 py-1.5 font-bold text-amber-950">
              🔁 السبب المسجل: «{requestedReason}»
            </p>
          )}
        </div>

        {/* Admin-controlled target attempts stepper for this specific participant */}
        <div className="rounded-xl border border-midnight/20 bg-white p-2.5 flex items-center justify-between gap-2">
          <div className="min-w-0">
            <p className="text-xs font-extrabold text-midnight">إجمالي المحاولات المسموحة لهذا المشارك</p>
            <p className="text-[11px] text-ink-muted">
              سيُفتح له الآن {extraAddedCount} {extraAddedCount === 1 ? 'محاولة إضافية' : 'محاولات إضافية'} (حتى المحاولة {targetAttempt})
            </p>
          </div>
          <div className="flex items-center gap-1.5 shrink-0">
            <button
              type="button"
              disabled={targetAttempt <= minTargetAttempt}
              onClick={() => setTargetAttempt((v) => Math.max(minTargetAttempt, v - 1))}
              className="flex h-8 w-8 items-center justify-center rounded-lg border border-parchment-outline bg-parchment/40 text-sm font-black text-midnight disabled:opacity-35"
            >
              −
            </button>
            <span
              data-testid="admin_retry_target_attempt_value"
              className="min-w-[2.2rem] text-center text-sm font-black text-midnight"
            >
              {targetAttempt}
            </span>
            <button
              type="button"
              disabled={targetAttempt >= 10}
              onClick={() => setTargetAttempt((v) => Math.min(10, v + 1))}
              className="flex h-8 w-8 items-center justify-center rounded-lg border border-midnight/30 bg-midnight/10 text-sm font-black text-midnight disabled:opacity-35"
            >
              +
            </button>
          </div>
        </div>

        <p className="text-xs leading-relaxed text-ink-muted">
          اكتب أو أكّد سبب الفتح الاستثنائي (إلزامي للتوثيق في سجل المشارك). ستُحتسب له أعلى درجة بعد التسليم.
        </p>

        <div className="flex flex-wrap gap-1.5">
          {ADMIN_RETRY_REASON_CHIPS.map((chip) => (
            <button
              key={chip}
              type="button"
              onClick={() => setReason(chip)}
              className={`rounded-full border px-2.5 py-1 text-[11px] font-bold transition ${
                reason.trim() === chip
                  ? 'border-midnight bg-midnight text-white'
                  : 'border-gold-warm/50 bg-status-pendingBg/60 text-midnight hover:bg-status-pendingBg'
              }`}
            >
              {chip}
            </button>
          ))}
        </div>

        <textarea
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          rows={3}
          maxLength={140}
          data-testid="admin_approve_retry_reason_input"
          placeholder="سبب السماح بالمحاولة الإضافية (3 أحرف على الأقل)..."
          className="w-full rounded-xl border border-parchment-outline bg-white px-3 py-2 text-xs font-semibold text-ink-deep focus:border-midnight focus:outline-none"
        />
      </div>

      <div className="mt-5 flex justify-end gap-2">
        <button
          type="button"
          onClick={onClose}
          className="rounded-xl px-4 py-2 text-sm font-semibold text-ink-muted hover:bg-parchment-variant"
        >
          إلغاء
        </button>
        <button
          type="button"
          disabled={submitting || reason.trim().length < 3}
          data-testid="admin_approve_retry_confirm"
          onClick={async () => {
            setSubmitting(true);
            await onConfirm(reason.trim(), targetAttempt);
            setSubmitting(false);
          }}
          className="inline-flex items-center gap-1.5 rounded-xl bg-midnight px-4 py-2 text-sm font-bold text-white disabled:opacity-45"
        >
          <Unlock className="h-4 w-4 text-gold-bright" />
          <span>
            {submitting
              ? 'جارٍ الفتح...'
              : targetAttempt <= 2
                ? 'فتح المحاولة الثانية'
                : `فتح حتى المحاولة ${targetAttempt}`}
          </span>
        </button>
      </div>
    </ModalFrame>
  );
};
