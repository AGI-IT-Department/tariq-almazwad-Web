import React, { useMemo, useState } from 'react';
import { History } from 'lucide-react';
import type { SubmissionStatus, TaskSubmission } from '../types';
import { FastCalendar, formatTimestampArabic } from '../lib/fastCalendar';
import { stripAutoQuizAnswersTag } from '../lib/autoContent';

interface MyLogScreenProps {
  submissions: TaskSubmission[];
}

type LogFilter = 'all' | SubmissionStatus;

const FILTERS: Array<{ id: LogFilter; label: string }> = [
  { id: 'all', label: 'الكل' },
  { id: 'approved', label: 'معتمد' },
  { id: 'pending', label: 'معلق' },
  { id: 'rejected', label: 'مرفوض' },
];

export const MyLogScreen: React.FC<MyLogScreenProps> = ({ submissions }) => {
  const [filter, setFilter] = useState<LogFilter>('all');
  const [expandedId, setExpandedId] = useState<string | null>(null);

  const approvedCount = useMemo(
    () => submissions.filter((s) => s.status === 'approved').length,
    [submissions]
  );
  const pendingCount = useMemo(
    () => submissions.filter((s) => s.status === 'pending').length,
    [submissions]
  );
  const rejectedCount = useMemo(
    () => submissions.filter((s) => s.status === 'rejected').length,
    [submissions]
  );

  const filtered = useMemo(() => {
    if (filter === 'all') return submissions;
    return submissions.filter((s) => s.status === filter);
  }, [submissions, filter]);

  return (
    <div className="mx-auto max-w-[640px] space-y-2.5 px-3.5 pt-2.5 pb-24">
      {/* Compact Header + Inline Summary Counters */}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 className="text-base font-extrabold text-ink-deep">سجلي الروحي</h2>
          <p className="text-[11px] text-ink-muted">متابعة المهام المسجلة وحالة الاعتماد</p>
        </div>

        <div className="flex items-center gap-1.5">
          <CompactStatPill
            label="معتمد"
            count={approvedCount}
            className="bg-status-approvedBg text-status-approved"
          />
          <CompactStatPill
            label="معلق"
            count={pendingCount}
            className="bg-status-pendingBg text-status-pending"
          />
          <CompactStatPill
            label="مرفوض"
            count={rejectedCount}
            className="bg-status-rejectedBg text-status-rejected"
          />
        </div>
      </div>

      {/* Slim Filter Bar */}
      <div className="no-scrollbar flex items-center gap-1.5 overflow-x-auto">
        {FILTERS.map((f) => {
          const active = filter === f.id;
          const count =
            f.id === 'all'
              ? submissions.length
              : f.id === 'approved'
                ? approvedCount
                : f.id === 'pending'
                  ? pendingCount
                  : rejectedCount;
          return (
            <button
              key={f.id}
              type="button"
              onClick={() => setFilter(f.id)}
              className={`shrink-0 rounded-full border px-3 py-1 text-[11px] font-bold transition ${
                active
                  ? 'border-midnight bg-midnight text-white'
                  : 'border-parchment-outline bg-white text-ink-deep hover:bg-parchment-variant'
              }`}
            >
              {f.label} ({count})
            </button>
          );
        })}
      </div>

      {filtered.length === 0 ? (
        <div className="flex flex-col items-center rounded-[18px] border border-parchment-border bg-white px-5 py-8 text-center">
          <History className="h-9 w-9 text-gold-warm" />
          <h3 className="mt-2 text-sm font-bold text-ink-deep">
            لا توجد مشاركات في هذا التصنيف
          </h3>
          <p className="mt-1 text-[11px] leading-relaxed text-ink-muted">
            سجّل مهامك من تبويب «المهام» وستظهر هنا مباشرة مع حالة الاعتماد.
          </p>
        </div>
      ) : (
        <div className="space-y-1.5">
          {filtered.map((sub) => {
            const isTrial = FastCalendar.isTrialSubmission(sub);
            const isExpanded = expandedId === sub.id;
            const userNote = stripAutoQuizAnswersTag(sub.note).trim();
            const adminNote = sub.adminNote.trim();
            const hasDetails = Boolean(userNote || adminNote);

            const statusChip =
              sub.status === 'approved'
                ? {
                    label: 'معتمد ✅',
                    cls: 'bg-status-approvedBg text-status-approved',
                  }
                : sub.status === 'rejected'
                  ? {
                      label: 'مرفوض ❌',
                      cls: 'bg-status-rejectedBg text-status-rejected',
                    }
                  : {
                      label: 'معلق ⏳',
                      cls: 'bg-status-pendingBg text-status-pending',
                    };

            const secondLineNote = [
              userNote ? userNote : null,
              adminNote ? `رد الخادم: ${adminNote}` : null,
            ]
              .filter(Boolean)
              .join(' • ');

            return (
              <div
                key={sub.id}
                onClick={() => hasDetails && setExpandedId(isExpanded ? null : sub.id)}
                title={secondLineNote || undefined}
                className={`rounded-[14px] border border-parchment-border bg-white px-3 py-2 shadow-2xs transition ${
                  hasDetails ? 'cursor-pointer hover:border-midnight/25' : ''
                }`}
              >
                {/* Line 1: Task Title + Trial + Points + Compact Status Badge */}
                <div className="flex items-center justify-between gap-2">
                  <div className="flex min-w-0 flex-1 items-center gap-1.5">
                    <h4 className="truncate text-[13px] font-bold text-ink-deep">
                      {sub.taskTitle}
                    </h4>
                    {isTrial && (
                      <span className="shrink-0 rounded-full bg-status-pendingBg px-1.5 py-0.5 text-[9.5px] font-bold text-status-pending">
                        تجريبي
                      </span>
                    )}
                  </div>

                  <div className="flex shrink-0 items-center gap-1.5">
                    {sub.points > 0 && (
                      <span className="rounded-full bg-status-pendingBg/80 px-1.5 py-0.5 text-[10.5px] font-extrabold text-gold-warm">
                        +{sub.points}
                      </span>
                    )}
                    <span
                      className={`rounded-full px-2 py-0.5 text-[10px] font-extrabold ${statusChip.cls}`}
                    >
                      {statusChip.label}
                    </span>
                  </div>
                </div>

                {/* Line 2: Compact Timestamp + Truncated Note / Servant Reply */}
                <div className="mt-1 flex items-center gap-1.5 text-[11px]">
                  <span className="shrink-0 text-[10.5px] font-medium text-ink-muted">
                    {formatTimestampArabic(sub.submittedAt)}
                  </span>
                  {secondLineNote && (
                    <>
                      <span className="shrink-0 text-ink-muted/50">•</span>
                      <p
                        className={`min-w-0 flex-1 ${
                          isExpanded ? 'whitespace-pre-line' : 'truncate'
                        } ${
                          adminNote && sub.status === 'rejected'
                            ? 'font-semibold text-status-rejected'
                            : adminNote
                              ? 'font-semibold text-midnight'
                              : 'text-ink-muted'
                        }`}
                      >
                        {secondLineNote}
                      </p>
                    </>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

const CompactStatPill: React.FC<{ label: string; count: number; className: string }> = ({
  label,
  count,
  className,
}) => (
  <span
    className={`inline-flex items-center gap-1 rounded-full px-2.5 py-1 text-[10.5px] font-extrabold ${className}`}
  >
    <span>{label}</span>
    <span className="text-xs font-black">{count}</span>
  </span>
);
