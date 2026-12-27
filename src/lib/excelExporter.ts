import {
  type AppConfig,
  type ChallengeTask,
  type DeletedUserRecord,
  type FastDate,
  type LeaderboardEntry,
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
} from './fastCalendar';
import { stripAutoQuizAnswersTag } from './autoContent';

function formatFastDateDisplay(d: FastDate): string {
  const dd = String(d.day).padStart(2, '0');
  const mm = String(d.month).padStart(2, '0');
  const yyyy = String(d.year).padStart(4, '0');
  return `${dd}/${mm}/${yyyy}`;
}

export interface AdminExcelReportInput {
  leaderboard: LeaderboardEntry[];
  users: YouthUser[];
  tasks: ChallengeTask[];
  submissions: TaskSubmission[];
  appConfig?: AppConfig | null;
  deletedUsers?: DeletedUserRecord[];
  excludeInactiveZeroPoints?: boolean;
}

export interface ParticipantExcelReportInput {
  entry: LeaderboardEntry;
  totalParticipants: number;
  tasks: ChallengeTask[];
  submissions: TaskSubmission[];
}

interface ZipEntry {
  name: string;
  data: Uint8Array;
}

const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let i = 0; i < 256; i++) {
    let c = i;
    for (let k = 0; k < 8; k++) {
      c = (c & 1) !== 0 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    }
    table[i] = c >>> 0;
  }
  return table;
})();

function crc32(bytes: Uint8Array): number {
  let crc = 0xffffffff;
  for (let i = 0; i < bytes.length; i++) {
    crc = CRC_TABLE[(crc ^ bytes[i]) & 0xff] ^ (crc >>> 8);
  }
  return (crc ^ 0xffffffff) >>> 0;
}

function buildZipBytes(entries: ZipEntry[]): Uint8Array {
  const encoder = new TextEncoder();
  const localParts: Uint8Array[] = [];
  const centralParts: Uint8Array[] = [];
  let offset = 0;

  for (const entry of entries) {
    const nameBytes = encoder.encode(entry.name);
    const data = entry.data;
    const checksum = crc32(data);
    const size = data.length;

    const localHeader = new Uint8Array(30 + nameBytes.length);
    const lv = new DataView(localHeader.buffer);
    lv.setUint32(0, 0x04034b50, true);
    lv.setUint16(4, 20, true);
    lv.setUint16(6, 0x0800, true);
    lv.setUint16(8, 0, true);
    lv.setUint16(10, 0, true);
    lv.setUint16(12, 0x5821, true);
    lv.setUint32(14, checksum, true);
    lv.setUint32(18, size, true);
    lv.setUint32(22, size, true);
    lv.setUint16(26, nameBytes.length, true);
    lv.setUint16(28, 0, true);
    localHeader.set(nameBytes, 30);

    localParts.push(localHeader, data);

    const centralHeader = new Uint8Array(46 + nameBytes.length);
    const cv = new DataView(centralHeader.buffer);
    cv.setUint32(0, 0x02014b50, true);
    cv.setUint16(4, 20, true);
    cv.setUint16(6, 20, true);
    cv.setUint16(8, 0x0800, true);
    cv.setUint16(10, 0, true);
    cv.setUint16(12, 0, true);
    cv.setUint16(14, 0x5821, true);
    cv.setUint32(16, checksum, true);
    cv.setUint32(20, size, true);
    cv.setUint32(24, size, true);
    cv.setUint16(28, nameBytes.length, true);
    cv.setUint16(30, 0, true);
    cv.setUint16(32, 0, true);
    cv.setUint16(34, 0, true);
    cv.setUint16(36, 0, true);
    cv.setUint32(38, 0, true);
    cv.setUint32(42, offset, true);
    centralHeader.set(nameBytes, 46);

    centralParts.push(centralHeader);
    offset += localHeader.length + data.length;
  }

  const centralSize = centralParts.reduce((sum, p) => sum + p.length, 0);
  const eocd = new Uint8Array(22);
  const ev = new DataView(eocd.buffer);
  ev.setUint32(0, 0x06054b50, true);
  ev.setUint16(4, 0, true);
  ev.setUint16(6, 0, true);
  ev.setUint16(8, entries.length, true);
  ev.setUint16(10, entries.length, true);
  ev.setUint32(12, centralSize, true);
  ev.setUint32(16, offset, true);
  ev.setUint16(20, 0, true);

  const totalLength = offset + centralSize + eocd.length;
  const output = new Uint8Array(totalLength);
  let pos = 0;
  for (const part of localParts) {
    output.set(part, pos);
    pos += part.length;
  }
  for (const part of centralParts) {
    output.set(part, pos);
    pos += part.length;
  }
  output.set(eocd, pos);
  return output;
}

function escapeXml(raw: string): string {
  return raw
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F]/g, '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&apos;');
}

function sanitizeUserText(raw: string): string {
  const cleaned = (raw || '').replace(/[\r\n]+/g, ' ').trim();
  if (!cleaned) return '-';
  if (['=', '+', '-', '@'].includes(cleaned[0]) && cleaned !== '-') {
    return `'${cleaned}`;
  }
  return cleaned;
}

function colLetter(colIdx0: number): string {
  let n = colIdx0 + 1;
  let s = '';
  while (n > 0) {
    const rem = (n - 1) % 26;
    s = String.fromCharCode(65 + rem) + s;
    n = Math.floor((n - 1) / 26);
  }
  return s;
}

function strCell(ref: string, styleIdx: number, value: string): string {
  return `<c r="${ref}" s="${styleIdx}" t="inlineStr"><is><t xml:space="preserve">${escapeXml(value)}</t></is></c>`;
}

function numCell(ref: string, styleIdx: number, value: number): string {
  const safeVal = Number.isFinite(value) ? value : 0;
  return `<c r="${ref}" s="${styleIdx}" t="n"><v>${safeVal}</v></c>`;
}

function pctCell(ref: string, styleIdx: number, pct0to100: number): string {
  const safePct = Number.isFinite(pct0to100) ? Math.max(0, Math.min(100, pct0to100)) : 0;
  const decimal = Math.round(safePct * 10) / 1000; // e.g., 75 -> 0.75
  return `<c r="${ref}" s="${styleIdx}" t="n"><v>${decimal}</v></c>`;
}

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
  return { year: Number(m[1]), month: Number(m[2]), day: Number(m[3]) };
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

function inferFrequency(sub: TaskSubmission, taskById: Map<string, ChallengeTask>): TaskFrequency {
  const task = taskById.get(sub.taskId);
  if (task) return task.frequency;
  const pk = (sub.periodKey || '').toUpperCase();
  if (pk.startsWith('WEEK_') || pk.startsWith('TRIAL_WEEK')) return 'weekly';
  if (pk === 'FAST_2026' || pk.startsWith('TRIAL_ONCE')) return 'once';
  return 'daily';
}

/**
 * Style indices in xl/styles.xml:
 * 0:  Default
 * 1:  Table Header (Midnight Teal #13313D fill, White bold 11pt, centered, wrap)
 * 2:  Odd row text centered (Soft Ice #F2F6FA fill, dark ink 11pt)
 * 3:  Odd row integer (#,##0, Soft Ice #F2F6FA fill)
 * 4:  Even row text centered (White #FFFFFF fill, dark ink 11pt)
 * 5:  Even row integer (#,##0, White #FFFFFF fill)
 * 6:  Approved / Eligible / Active Green badge (#C6EFCE fill, Bold #006100)
 * 7:  Neutral / Regular Gray badge (#EDEDED fill, #595959)
 * 8:  Pending / Warning Amber badge (#FFEB9C fill, Bold #9C6500)
 * 9:  Rejected / Late Red badge (#FFC7CE fill, Bold #9C0006)
 * 10: Section Header Banner (Warm Gold #E5BF70 fill, Bold Midnight #0C212A 12pt)
 * 11: Odd row percentage (0%, Soft Ice #F2F6FA fill)
 * 12: Even row percentage (0%, White #FFFFFF fill)
 * 13: KPI Highlight Value (Soft Cream Gold #FFF2D6 fill, Bold Midnight 12pt)
 * 14: Odd row text right-aligned & wrapped (Soft Ice #F2F6FA fill)
 * 15: Even row text right-aligned & wrapped (White #FFFFFF fill)
 */
function buildStylesXml(): string {
  return `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="7">
    <font><sz val="11"/><color rgb="FF13262F"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF006100"/><name val="Calibri"/></font>
    <font><sz val="11"/><color rgb="FF595959"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF9C6500"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF9C0006"/><name val="Calibri"/></font>
    <font><b/><sz val="12"/><color rgb="FF0C212A"/><name val="Calibri"/></font>
  </fonts>
  <fills count="11">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF13313D"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF2F6FA"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFFFFFF"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFC6EFCE"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFEDEDED"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFFEB9C"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFFC7CE"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE5BF70"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFFF2D6"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="3">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left/><right/>
      <top style="thin"><color rgb="FF13313D"/></top>
      <bottom style="medium"><color rgb="FF13313D"/></bottom>
      <diagonal/>
    </border>
    <border>
      <left/><right/>
      <top style="thin"><color rgb="FFD5DEE8"/></top>
      <bottom style="thin"><color rgb="FFD5DEE8"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="16">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="3" fontId="0" fillId="3" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="3" fontId="0" fillId="4" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="0" fontId="2" fillId="5" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="0" fontId="3" fillId="6" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="0" fontId="4" fillId="7" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="0" fontId="5" fillId="8" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="0" fontId="6" fillId="9" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="9" fontId="0" fillId="3" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="9" fontId="0" fillId="4" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="0" fontId="6" fillId="10" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="right" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="right" vertical="center" wrapText="1"/>
    </xf>
  </cellXfs>
  <cellStyles count="1">
    <cellStyle name="Normal" xfId="0" builtinId="0"/>
  </cellStyles>
</styleSheet>`;
}

interface DataBarSpec {
  colLetter: string;
  startRow: number;
  endRow: number;
  guid: string;
  colorArgb: string;
}

function wrapWorksheetXml(options: {
  rowsXml: string[];
  colWidths: number[];
  totalRows: number;
  tabSelected?: boolean;
  freezeTopRow?: boolean;
  enableAutoFilter?: boolean;
  dataBar?: DataBarSpec | null;
  drawingRelId?: string | null;
}): string {
  const {
    rowsXml,
    colWidths,
    totalRows,
    tabSelected = false,
    freezeTopRow = true,
    enableAutoFilter = true,
    dataBar = null,
    drawingRelId = null,
  } = options;

  const lastCol = colLetter(Math.max(colWidths.length - 1, 0));
  const safeLastRow = Math.max(totalRows, 1);
  const colsXml = colWidths
    .map(
      (width, i) => `<col min="${i + 1}" max="${i + 1}" width="${width}" customWidth="1"/>`
    )
    .join('\n    ');

  const paneXml = freezeTopRow
    ? '\n      <pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/>'
    : '';

  const autoFilterXml =
    enableAutoFilter && safeLastRow >= 2
      ? `\n  <autoFilter ref="A1:${lastCol}${safeLastRow}"/>`
      : '';

  let cfXml = '';
  let extLstXml = '';
  if (dataBar && dataBar.endRow >= dataBar.startRow) {
    const range = `${dataBar.colLetter}${dataBar.startRow}:${dataBar.colLetter}${dataBar.endRow}`;
    cfXml = `
  <conditionalFormatting sqref="${range}">
    <cfRule type="dataBar" priority="1">
      <dataBar>
        <cfvo type="min"/>
        <cfvo type="max"/>
        <color rgb="${dataBar.colorArgb}"/>
      </dataBar>
      <extLst>
        <ext uri="{B025F937-C7B1-47D3-B67F-A62EFF666E3E}" xmlns:x14="http://schemas.microsoft.com/office/spreadsheetml/2009/9/main">
          <x14:id>{${dataBar.guid}}</x14:id>
        </ext>
      </extLst>
    </cfRule>
  </conditionalFormatting>`;

    extLstXml = `
  <extLst>
    <ext uri="{78C0D931-6437-407d-A8EE-F0AAD7539E65}" xmlns:x14="http://schemas.microsoft.com/office/spreadsheetml/2009/9/main">
      <x14:conditionalFormattings>
        <x14:conditionalFormatting xmlns:xm="http://schemas.microsoft.com/office/excel/2006/main">
          <x14:cfRule type="dataBar" id="{${dataBar.guid}}">
            <x14:dataBar minLength="0" maxLength="100" gradient="1">
              <x14:cfvo type="autoMin"/>
              <x14:cfvo type="autoMax"/>
              <x14:fillColor rgb="${dataBar.colorArgb}"/>
            </x14:dataBar>
          </x14:cfRule>
          <xm:sqref>${range}</xm:sqref>
        </x14:conditionalFormatting>
      </x14:conditionalFormattings>
    </ext>
  </extLst>`;
  }

  const drawingXml = drawingRelId ? `\n  <drawing r:id="${drawingRelId}"/>` : '';

  return `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:mc="http://schemas.openxmlformats.org/markup-compatibility/2006" mc:Ignorable="x14ac" xmlns:x14ac="http://schemas.microsoft.com/office/spreadsheetml/2009/9/ac">
  <dimension ref="A1:${lastCol}${safeLastRow}"/>
  <sheetViews>
    <sheetView${tabSelected ? ' tabSelected="1"' : ''} rightToLeft="1" workbookViewId="0">${paneXml}
    </sheetView>
  </sheetViews>
  <sheetFormatPr defaultRowHeight="24"/>
  <cols>
    ${colsXml}
  </cols>
  <sheetData>
    ${rowsXml.join('\n    ')}
  </sheetData>${autoFilterXml}${cfXml}
  <pageMargins left="0.5" right="0.5" top="0.75" bottom="0.75" header="0.3" footer="0.3"/>${drawingXml}${extLstXml}
</worksheet>`;
}

function buildHeaderRow(headers: string[]): string {
  const cells = headers
    .map((title, idx) => strCell(`${colLetter(idx)}1`, 1, title))
    .join('');
  return `<row r="1" ht="34" customHeight="1">${cells}</row>`;
}

function buildEmptyNoticeRow(colCount: number, message: string): string {
  const cells: string[] = [];
  for (let i = 0; i < colCount; i++) {
    cells.push(strCell(`${colLetter(i)}2`, 7, i === 0 ? message : ''));
  }
  return `<row r="2" ht="26" customHeight="1">${cells.join('')}</row>`;
}

interface ComputedAdminDataset {
  today: FastDate;
  todayIso: string;
  currentWeek: number;
  isTrialNow: boolean;
  dailyPeriodKey: string;
  weeklyPeriodKey: string;
  oncePeriodKey: string;
  activeTasks: ChallengeTask[];
  activeDailyTasks: ChallengeTask[];
  activeWeeklyTasks: ChallengeTask[];
  taskById: Map<string, ChallengeTask>;
  nonBonusSubmissions: TaskSubmission[];
  validSubmissions: TaskSubmission[];
  approvedNonBonus: TaskSubmission[];
  pendingNonBonus: TaskSubmission[];
  dailyDoneByUserToday: Map<string, Set<string>>;
  weeklyDoneByUserCurrent: Map<string, Set<string>>;
  dailyTrendRows: Array<{
    iso: string;
    label: string;
    allValidPct: number;
    approvedPct: number;
    userParticipationPct: number;
    activeYouth: number;
    inactiveYouth: number;
    completedAllValid: number;
    completedApproved: number;
    completedPending: number;
  }>;
  weeklyTrendRows: Array<{
    key: string;
    label: string;
    weeklyAllPct: number;
    weeklyApprovedPct: number;
    dailyAvgPct: number;
    weeklyCompleted: number;
    dailyCompleted: number;
    activeYouth: number;
    activeYouthPct: number;
    approvedPointsInWeek: number;
  }>;
  perTaskRows: Array<{
    task: ChallengeTask;
    expectedPeriodsPerUser: number;
    expectedTotal: number;
    cumulativeAchievementPct: number;
    activeYouthCount: number;
    allTimeApproved: number;
    allTimePending: number;
    allTimeRejected: number;
  }>;
  fullFastDailyRows: Array<{
    iso: string;
    label: string;
    participationPct: number;
    completionPct: number;
    activeYouth: number;
    completedTasks: number;
    registeredUsers: number;
  }>;
  excludeInactiveZeroPoints: boolean;
  totalRegisteredBeforeFilter: number;
  excludedInactiveCount: number;
}

function resolveEffectiveExcelInput(input: AdminExcelReportInput): {
  effectiveInput: AdminExcelReportInput;
  totalRegisteredBeforeFilter: number;
  excludedInactiveCount: number;
} {
  const totalRegisteredBeforeFilter = input.users.length;
  const today = todayFastDate();
  const isTrialNow = FastCalendar.isTrialMode(today);
  const activeUserIds = new Set<string>();

  input.submissions.forEach((s) => {
    const pk = s.periodKey || '';
    if (pk.startsWith('BONUS_') || pk === 'REF_LINK' || pk.startsWith('REF_BONUS_')) return;
    if (s.status !== 'approved' && s.status !== 'pending') return;
    if (!isTrialNow && !FastCalendar.isOfficialSubmission(s)) return;
    activeUserIds.add(s.userId);
  });
  input.leaderboard.forEach((e) => {
    if (e.totalApprovedPoints > 0 || e.user.bonusPoints > 0) {
      activeUserIds.add(e.user.id);
    }
  });
  input.users.forEach((u) => {
    if (u.bonusPoints > 0) activeUserIds.add(u.id);
  });

  const inactiveCount = input.users.filter((u) => !activeUserIds.has(u.id)).length;
  if (!input.excludeInactiveZeroPoints) {
    return {
      effectiveInput: input,
      totalRegisteredBeforeFilter,
      excludedInactiveCount: inactiveCount,
    };
  }

  const filteredUsers = input.users.filter((u) => activeUserIds.has(u.id));
  const filteredLeaderboard = input.leaderboard.filter((e) => activeUserIds.has(e.user.id));

  return {
    effectiveInput: {
      ...input,
      users: filteredUsers,
      leaderboard: filteredLeaderboard,
    },
    totalRegisteredBeforeFilter,
    excludedInactiveCount: inactiveCount,
  };
}

function computeAdminDataset(
  input: AdminExcelReportInput,
  totalRegisteredBeforeFilter = input.users.length,
  excludedInactiveCount = 0
): ComputedAdminDataset {
  const { users, tasks, submissions } = input;
  const today = todayFastDate();
  const todayIso = toIsoString(today);
  const currentWeek = FastCalendar.weekIndexForDate(today);
  const isTrialNow = FastCalendar.isTrialMode(today);
  const dailyPeriodKey = FastCalendar.periodKeyForTask('daily', today);
  const weeklyPeriodKey = FastCalendar.periodKeyForTask('weekly', today);
  const oncePeriodKey = FastCalendar.periodKeyForTask('once', today);

  const sortedTasks = [...tasks].sort((a, b) => a.sortOrder - b.sortOrder);
  const activeTasks = sortedTasks.filter((t) => t.isActive);
  const activeDailyTasks = activeTasks.filter((t) => t.frequency === 'daily');
  const activeWeeklyTasks = activeTasks.filter((t) => t.frequency === 'weekly');
  const isKiahkTasbehaTask = (task: ChallengeTask): boolean =>
    task.id === 'task_kiahk_tasbeha' || task.title.includes('كيهك');

  const taskById = new Map<string, ChallengeTask>();
  tasks.forEach((t) => taskById.set(t.id, t));

  const nonBonusSubmissions = submissions.filter((s) => {
    const pk = s.periodKey || '';
    return !pk.startsWith('BONUS_') && pk !== 'REF_LINK' && !pk.startsWith('REF_BONUS_');
  });
  const approvedNonBonus = nonBonusSubmissions.filter((s) => s.status === 'approved');
  const pendingNonBonus = nonBonusSubmissions.filter((s) => s.status === 'pending');
  const validSubmissions = nonBonusSubmissions.filter(
    (s) => s.status === 'approved' || s.status === 'pending'
  );

  const safeUsersCount = Math.max(users.length, 1);
  const safeDailyCount = Math.max(activeDailyTasks.length, 1);
  const safeWeeklyCount = Math.max(activeWeeklyTasks.length, 1);
  const activeDailyIds = new Set(activeDailyTasks.map((t) => t.id));
  const activeWeeklyIds = new Set(activeWeeklyTasks.map((t) => t.id));

  // Per-user today & current week done task IDs
  const dailyDoneByUserToday = new Map<string, Set<string>>();
  const weeklyDoneByUserCurrent = new Map<string, Set<string>>();
  validSubmissions.forEach((s) => {
    const sIso = extractSubmissionIsoDate(s);
    if (
      activeDailyIds.has(s.taskId) &&
      (s.periodKey === dailyPeriodKey || sIso === todayIso || s.periodKey === `TRIAL_${todayIso}`)
    ) {
      const set = dailyDoneByUserToday.get(s.userId) ?? new Set<string>();
      set.add(s.taskId);
      dailyDoneByUserToday.set(s.userId, set);
    }
    if (activeWeeklyIds.has(s.taskId) && s.periodKey === weeklyPeriodKey) {
      const set = weeklyDoneByUserCurrent.get(s.userId) ?? new Set<string>();
      set.add(s.taskId);
      weeklyDoneByUserCurrent.set(s.userId, set);
    }
  });

  // 1) Daily Trend: at least last 14 days, or full elapsed fast days up to today
  const fastDayIdx = FastCalendar.currentFastDayIndex(today);
  const daysSpan = isTrialNow ? 14 : Math.max(14, Math.min(FastCalendar.FAST_DAYS_COUNT, fastDayIdx));
  const dailyTrendRows: ComputedAdminDataset['dailyTrendRows'] = [];
  for (let offset = -(daysSpan - 1); offset <= 0; offset += 1) {
    const d = addDaysToFastDate(today, offset);
    const iso = toIsoString(d);
    const validPairs = new Set<string>();
    const approvedPairs = new Set<string>();
    const pendingPairs = new Set<string>();
    const activeYouthSet = new Set<string>();

    validSubmissions.forEach((s) => {
      if (inferFrequency(s, taskById) !== 'daily') return;
      const sIso = extractSubmissionIsoDate(s);
      if (sIso === iso || s.periodKey === iso || s.periodKey === `TRIAL_${iso}`) {
        const pairKey = `${s.userId}::${s.taskId}`;
        validPairs.add(pairKey);
        activeYouthSet.add(s.userId);
        if (s.status === 'approved') approvedPairs.add(pairKey);
        else if (s.status === 'pending') pendingPairs.add(pairKey);
      }
    });

    const dayActiveDailyCount = Math.max(
      activeDailyTasks.filter((t) => !FastCalendar.isTaskLiturgicallySuspended(t, d)).length,
      1
    );
    const allValidPct = Math.min(
      100,
      Math.round((validPairs.size / (safeUsersCount * dayActiveDailyCount)) * 100)
    );
    const approvedPct = Math.min(
      100,
      Math.round((approvedPairs.size / (safeUsersCount * dayActiveDailyCount)) * 100)
    );
    const userParticipationPct = Math.min(
      100,
      Math.round((activeYouthSet.size / safeUsersCount) * 100)
    );

    dailyTrendRows.push({
      iso,
      label: toShortArabicLabel(d),
      allValidPct,
      approvedPct,
      userParticipationPct,
      activeYouth: activeYouthSet.size,
      inactiveYouth: Math.max(users.length - activeYouthSet.size, 0),
      completedAllValid: validPairs.size,
      completedApproved: approvedPairs.size,
      completedPending: pendingPairs.size,
    });
  }

  // 2) Weekly Progression (Trial if exists + Weeks 1..5)
  const weeklyTrendRows: ComputedAdminDataset['weeklyTrendRows'] = [];
  const trialWeeklyAll = new Set<string>();
  const trialWeeklyApproved = new Set<string>();
  const trialDailyAll = new Set<string>();
  const trialDays = new Set<string>();
  const trialUsers = new Set<string>();
  let trialApprovedPoints = 0;

  validSubmissions.forEach((s) => {
    if (!FastCalendar.isTrialSubmission(s)) return;
    const freq = inferFrequency(s, taskById);
    trialUsers.add(s.userId);
    if (s.status === 'approved') trialApprovedPoints += s.points;
    if (freq === 'weekly') {
      const k = `${s.userId}::${s.taskId}`;
      trialWeeklyAll.add(k);
      if (s.status === 'approved') trialWeeklyApproved.add(k);
    } else if (freq === 'daily') {
      const iso = extractSubmissionIsoDate(s);
      trialDays.add(iso);
      trialDailyAll.add(`${iso}::${s.userId}::${s.taskId}`);
    }
  });

  if (isTrialNow || trialUsers.size > 0) {
    const daysDenom = Math.max(trialDays.size, 1);
    weeklyTrendRows.push({
      key: 'TRIAL',
      label: 'الوضع التجريبي',
      weeklyAllPct: Math.min(
        100,
        Math.round((trialWeeklyAll.size / (safeUsersCount * safeWeeklyCount)) * 100)
      ),
      weeklyApprovedPct: Math.min(
        100,
        Math.round((trialWeeklyApproved.size / (safeUsersCount * safeWeeklyCount)) * 100)
      ),
      dailyAvgPct: Math.min(
        100,
        Math.round((trialDailyAll.size / (safeUsersCount * safeDailyCount * daysDenom)) * 100)
      ),
      weeklyCompleted: trialWeeklyAll.size,
      dailyCompleted: trialDailyAll.size,
      activeYouth: trialUsers.size,
      activeYouthPct: Math.min(100, Math.round((trialUsers.size / safeUsersCount) * 100)),
      approvedPointsInWeek: trialApprovedPoints,
    });
  }

  for (let w = 1; w <= FastCalendar.TOTAL_WEEKS; w += 1) {
    const weekKey = `WEEK_${w}`;
    const weeklyAll = new Set<string>();
    const weeklyApproved = new Set<string>();
    const dailyAll = new Set<string>();
    const activeDays = new Set<string>();
    const weekUsers = new Set<string>();
    let weekApprovedPoints = 0;

    validSubmissions.forEach((s) => {
      if (FastCalendar.isTrialSubmission(s)) return;
      const freq = inferFrequency(s, taskById);
      const iso = extractSubmissionIsoDate(s);
      const parsed = parseIsoDate(iso);
      const inWeekByDate = parsed ? FastCalendar.weekIndexForDate(parsed) === w : false;

      if (freq === 'weekly') {
        if (s.periodKey === weekKey || inWeekByDate) {
          const k = `${s.userId}::${s.taskId}`;
          weeklyAll.add(k);
          if (s.status === 'approved') {
            weeklyApproved.add(k);
            weekApprovedPoints += s.points;
          }
          weekUsers.add(s.userId);
        }
      } else if (freq === 'daily') {
        if (inWeekByDate) {
          activeDays.add(iso);
          dailyAll.add(`${iso}::${s.userId}::${s.taskId}`);
          if (s.status === 'approved') weekApprovedPoints += s.points;
          weekUsers.add(s.userId);
        }
      } else if (inWeekByDate) {
        if (s.status === 'approved') weekApprovedPoints += s.points;
        weekUsers.add(s.userId);
      }
    });

    const daysInWeek = w === 5 ? 9 : 7;
    const elapsedDays =
      !isTrialNow && w === currentWeek
        ? Math.max(1, Math.min(daysInWeek, ((FastCalendar.currentFastDayIndex(today) - 1) % 7) + 1))
        : Math.max(activeDays.size, 1);

    const weekWeeklyDenom = Math.max(
      activeWeeklyTasks.filter((t) => !(w === 1 && isKiahkTasbehaTask(t))).length,
      1
    );

    weeklyTrendRows.push({
      key: weekKey,
      label: `الأسبوع ${w}`,
      weeklyAllPct: Math.min(
        100,
        Math.round((weeklyAll.size / (safeUsersCount * weekWeeklyDenom)) * 100)
      ),
      weeklyApprovedPct: Math.min(
        100,
        Math.round((weeklyApproved.size / (safeUsersCount * weekWeeklyDenom)) * 100)
      ),
      dailyAvgPct: Math.min(
        100,
        Math.round((dailyAll.size / (safeUsersCount * safeDailyCount * elapsedDays)) * 100)
      ),
      weeklyCompleted: weeklyAll.size,
      dailyCompleted: dailyAll.size,
      activeYouth: weekUsers.size,
      activeYouthPct: Math.min(100, Math.round((weekUsers.size / safeUsersCount) * 100)),
      approvedPointsInWeek: weekApprovedPoints,
    });
  }

  // 3) Per-Task Cumulative Achievement Analytics (from Challenge Start Date -> Report Export Date)
  const elapsedFastDays = isTrialNow ? 1 : Math.max(1, FastCalendar.currentFastDayIndex(today));
  const elapsedWeeks = isTrialNow ? 1 : Math.max(1, currentWeek);

  const effectiveUserIdSet = new Set(users.map((u) => u.id));

  const perTaskRows = sortedTasks.map((task) => {
    let allTimeApproved = 0;
    let allTimePending = 0;
    let allTimeRejected = 0;
    const approvedYouthIds = new Set<string>();

    nonBonusSubmissions.forEach((s) => {
      if (s.taskId !== task.id) return;
      if (!isTrialNow && !FastCalendar.isOfficialSubmission(s)) return;
      if (s.status === 'approved') {
        allTimeApproved += 1;
        if (effectiveUserIdSet.has(s.userId)) {
          approvedYouthIds.add(s.userId);
        }
      } else if (s.status === 'pending') {
        allTimePending += 1;
      } else if (s.status === 'rejected') {
        allTimeRejected += 1;
      }
    });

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
      // Kiahk Tasbeha starts in Week 2 and spans 4 weeks (Weeks 2..5)
      expectedPeriodsPerUser = isKiahkTasbehaTask(task)
        ? isTrialNow
          ? 0
          : Math.min(4, Math.max(0, elapsedWeeks - 1))
        : elapsedWeeks;
    } else {
      expectedPeriodsPerUser = 1;
    }

    const expectedTotal = users.length * expectedPeriodsPerUser;
    const cumulativeAchievementPct =
      expectedTotal > 0
        ? Math.min(100, Math.round((allTimeApproved / expectedTotal) * 100))
        : 0;

    return {
      task,
      expectedPeriodsPerUser,
      expectedTotal,
      cumulativeAchievementPct,
      activeYouthCount: approvedYouthIds.size,
      allTimeApproved,
      allTimePending,
      allTimeRejected,
    };
  });

  // 4) Full Fast Daily Progress (30 Nov 2026 -> 5 Jan 2027, all 37 days)
  const userCreatedIsos = users.map((u) => {
    if (!u.createdAt || u.createdAt <= 0) return toIsoString(FastCalendar.START_DATE);
    const dt = new Date(u.createdAt);
    return toIsoString({
      year: dt.getFullYear(),
      month: dt.getMonth() + 1,
      day: dt.getDate(),
    });
  });

  const fullFastDailyRows: ComputedAdminDataset['fullFastDailyRows'] = [];
  for (let dayOffset = 0; dayOffset < FastCalendar.FAST_DAYS_COUNT; dayOffset += 1) {
    const d = addDaysToFastDate(FastCalendar.START_DATE, dayOffset);
    const iso = toIsoString(d);
    const validPairs = new Set<string>();
    const activeYouthSet = new Set<string>();

    validSubmissions.forEach((s) => {
      if (inferFrequency(s, taskById) !== 'daily') return;
      const sIso = extractSubmissionIsoDate(s);
      if (sIso === iso || s.periodKey === iso || s.periodKey === `TRIAL_${iso}`) {
        validPairs.add(`${s.userId}::${s.taskId}`);
        activeYouthSet.add(s.userId);
      }
    });

    const isFutureDay = iso > todayIso && activeYouthSet.size === 0;
    const registeredUsers = isFutureDay
      ? 0
      : userCreatedIsos.filter((cIso) => cIso <= iso).length;

    const dayActiveDailyCount = Math.max(
      activeDailyTasks.filter((t) => !FastCalendar.isTaskLiturgicallySuspended(t, d)).length,
      1
    );
    const completionPct = Math.min(
      100,
      Math.round((validPairs.size / (safeUsersCount * dayActiveDailyCount)) * 100)
    );
    const participationPct = Math.min(
      100,
      Math.round((activeYouthSet.size / safeUsersCount) * 100)
    );

    fullFastDailyRows.push({
      iso,
      label: toShortArabicLabel(d),
      participationPct,
      completionPct,
      activeYouth: activeYouthSet.size,
      completedTasks: validPairs.size,
      registeredUsers,
    });
  }

  return {
    today,
    todayIso,
    currentWeek,
    isTrialNow,
    dailyPeriodKey,
    weeklyPeriodKey,
    oncePeriodKey,
    activeTasks,
    activeDailyTasks,
    activeWeeklyTasks,
    taskById,
    nonBonusSubmissions,
    validSubmissions,
    approvedNonBonus,
    pendingNonBonus,
    dailyDoneByUserToday,
    weeklyDoneByUserCurrent,
    dailyTrendRows,
    weeklyTrendRows,
    perTaskRows,
    fullFastDailyRows,
    excludeInactiveZeroPoints: Boolean(input.excludeInactiveZeroPoints),
    totalRegisteredBeforeFilter,
    excludedInactiveCount,
  };
}

/* ==================== Sheet 1: الملخص والمؤشرات ==================== */
function buildSummarySheetXml(
  input: AdminExcelReportInput,
  ds: ComputedAdminDataset
): string {
  const { leaderboard, users, appConfig } = input;
  const rowsXml: string[] = [];
  let r = 1;

  const pushBanner = (title: string) => {
    const cells = [
      strCell(`A${r}`, 10, title),
      strCell(`B${r}`, 10, ''),
      strCell(`C${r}`, 10, ''),
      strCell(`D${r}`, 10, ''),
    ].join('');
    rowsXml.push(`<row r="${r}" ht="30" customHeight="1">${cells}</row>`);
    r += 1;
  };

  const pushColHeaders = (h1: string, h2: string, h3: string, h4: string) => {
    const cells = [
      strCell(`A${r}`, 1, h1),
      strCell(`B${r}`, 1, h2),
      strCell(`C${r}`, 1, h3),
      strCell(`D${r}`, 1, h4),
    ].join('');
    rowsXml.push(`<row r="${r}" ht="28" customHeight="1">${cells}</row>`);
    r += 1;
  };

  const pushBlank = () => {
    rowsXml.push(`<row r="${r}" ht="14" customHeight="1"></row>`);
    r += 1;
  };

  const safeUsersCount = Math.max(users.length, 1);
  const todayRow = ds.dailyTrendRows[ds.dailyTrendRows.length - 1];
  const currentWeekRow = ds.isTrialNow
    ? ds.weeklyTrendRows.find((w) => w.key === 'TRIAL')
    : ds.weeklyTrendRows.find((w) => w.key === `WEEK_${ds.currentWeek}`);

  const distinctActiveYouth = new Set(ds.validSubmissions.map((s) => s.userId)).size;
  const activeYouthPct = Math.min(100, Math.round((distinctActiveYouth / safeUsersCount) * 100));
  const prizeEligibleCount = leaderboard.filter(
    (e) => e.rank >= 1 && e.rank <= FastCalendar.TOP_PRIZE_RANKS && e.totalApprovedPoints > 0
  ).length;
  const totalApprovedPointsAll = leaderboard.reduce((acc, e) => acc + e.totalApprovedPoints, 0);
  const totalBonusPointsAll = leaderboard.reduce((acc, e) => acc + e.user.bonusPoints, 0);
  const avgPointsPerYouth =
    users.length > 0 ? Math.round(totalApprovedPointsAll / users.length) : 0;
  const topLeader = leaderboard[0];

  // Section 1: Report Overview
  pushBanner('تقرير تقييم تحدي «طريق المزود» — صوم الميلاد المجيد');
  pushColHeaders('البيان', 'القيمة', 'تفاصيل', 'الحالة');

  const metaRows: Array<[string, string, string, string, number]> = [
    [
      'تاريخ استخراج التقرير',
      formatFastDateDisplay(ds.today),
      toShortArabicLabel(ds.today),
      ds.isTrialNow ? 'الوضع التجريبي' : 'الوضع الرسمي',
      ds.isTrialNow ? 8 : 6,
    ],
    [
      'التقدم في الصوم',
      ds.isTrialNow
        ? 'قبل البداية (تجريبي)'
        : `اليوم ${FastCalendar.currentFastDayIndex(ds.today)} من ${FastCalendar.FAST_DAYS_COUNT}`,
      `الأسبوع ${ds.currentWeek} من ${FastCalendar.TOTAL_WEEKS}`,
      `متبقي ${FastCalendar.daysRemainingToFeast(ds.today)} يوم للعيد`,
      6,
    ],
    [
      'المسابقة الأسبوعية النشطة',
      sanitizeUserText(appConfig?.weeklyQuizTitle || `الأسبوع ${ds.currentWeek}`),
      `المهام المفعّلة: ${ds.activeTasks.length}`,
      `${ds.activeDailyTasks.length} يومية • ${ds.activeWeeklyTasks.length} أسبوعية`,
      2,
    ],
    [
      'نطاق المشاركين في التقرير',
      ds.excludeInactiveZeroPoints
        ? `المتفاعلون فقط (${users.length} شاب)`
        : `جميع المسجلين (${users.length} شاب)`,
      ds.excludeInactiveZeroPoints
        ? `تم عزل ${ds.excludedInactiveCount} بصفر نقاط (من أصل ${ds.totalRegisteredBeforeFilter})`
        : `يشمل ${ds.excludedInactiveCount} مسجلين بصفر نقاط`,
      ds.excludeInactiveZeroPoints ? 'معزول' : 'شامل',
      ds.excludeInactiveZeroPoints ? 8 : 6,
    ],
  ];

  metaRows.forEach(([label, val, extra, status, statusStyle], idx) => {
    const rowStyle = idx % 2 === 0 ? 14 : 15;
    const centerStyle = idx % 2 === 0 ? 2 : 4;
    const cells = [
      strCell(`A${r}`, rowStyle, label),
      strCell(`B${r}`, 13, val),
      strCell(`C${r}`, centerStyle, extra),
      strCell(`D${r}`, statusStyle, status),
    ].join('');
    rowsXml.push(`<row r="${r}" ht="26" customHeight="1">${cells}</row>`);
    r += 1;
  });

  pushBlank();

  // Section 2: Main KPI Indicators
  pushBanner('المؤشرات الرئيسية للتقييم');
  pushColHeaders('المؤشر', 'العدد / القيمة', 'النسبة المئوية', 'ملاحظات مختصرة');

  const kpiRows: Array<{
    label: string;
    valueNum?: number;
    valueStr?: string;
    pct?: number;
    note: string;
  }> = [
    {
      label: 'إجمالي الشباب المسجلين',
      valueNum: users.length,
      note: 'إجمالي المشتركين في التحدي',
    },
    {
      label: 'الشباب المتفاعلون (منذ البداية)',
      valueNum: distinctActiveYouth,
      pct: activeYouthPct,
      note: `${distinctActiveYouth} من ${users.length} مشترك`,
    },
    {
      label: 'الالتزام اليومي (اليوم)',
      valueNum: todayRow?.completedAllValid ?? 0,
      pct: todayRow?.allValidPct ?? 0,
      note: `تفاعل ${todayRow?.activeYouth ?? 0} من ${users.length} شاب اليوم`,
    },
    {
      label: ds.isTrialNow
        ? 'الالتزام الأسبوعي (تجريبي)'
        : `الالتزام الأسبوعي (الأسبوع ${ds.currentWeek})`,
      valueNum: currentWeekRow?.weeklyCompleted ?? 0,
      pct: currentWeekRow?.weeklyAllPct ?? 0,
      note: `من إجمالي ${ds.activeWeeklyTasks.length} مهام أسبوعية مفعّلة`,
    },
    {
      label: 'إجمالي المهام المعتمدة',
      valueNum: ds.approvedNonBonus.length,
      pct:
        ds.nonBonusSubmissions.length > 0
          ? Math.round((ds.approvedNonBonus.length / ds.nonBonusSubmissions.length) * 100)
          : 0,
      note:
        ds.pendingNonBonus.length > 0
          ? `قيد المراجعة حالياً: ${ds.pendingNonBonus.length} مشاركة`
          : 'كل المشاركات تمت مراجعتها',
    },
    {
      label: 'إجمالي النقاط المعتمدة',
      valueNum: totalApprovedPointsAll,
      note: `متوسط ${avgPointsPerYouth} نقطة لكل شاب • بونص يدوي: ${totalBonusPointsAll}`,
    },
    {
      label: 'المؤهلون لجوائز عيد الميلاد',
      valueNum: prizeEligibleCount,
      pct: Math.min(100, Math.round((prizeEligibleCount / safeUsersCount) * 100)),
      note: topLeader
        ? `المركز الأول حالياً: ${sanitizeUserText(topLeader.user.fullName)}${topLeader.isTied && (topLeader.tiedCount ?? 1) > 1 ? ` (+${(topLeader.tiedCount ?? 1) - 1} مكرر)` : ''} (${topLeader.totalApprovedPoints} نقطة)`
        : 'أفضل 10 مراكز برصيد نقاط أكبر من صفر',
    },
    ...(() => {
      const delStats = computeDeletedUsersStats(
        resolveDeletedUsersList(input),
        ds.totalRegisteredBeforeFilter
      );
      return [
        {
          label: 'نسبة الاحتفاظ والاستمرار بالتحدي',
          valueNum: delStats.activeCount,
          pct: delStats.retentionPct,
          note: `${delStats.activeCount} مستمرون من إجمالي ${delStats.totalHistorical} مشترك دخلوا التحدي`,
        },
        {
          label: 'إجمالي المحذوفين (نسبة التسرب)',
          valueNum: delStats.totalDeleted,
          pct: delStats.attritionPct,
          note:
            delStats.totalDeleted > 0
              ? `تلقائي: ${delStats.autoCount} • يدوي: ${delStats.manualCount} • التفاصيل بصفحة «المحذوفين ومؤشراتهم»`
              : 'لا يوجد محذوفون حتى الآن — نسبة استمرار 100%',
        },
      ];
    })(),
  ];

  kpiRows.forEach((row, idx) => {
    const isOdd = idx % 2 === 0;
    const textRight = isOdd ? 14 : 15;
    const numStyle = isOdd ? 3 : 5;
    const pctStyle = isOdd ? 11 : 12;
    const centerText = isOdd ? 2 : 4;

    const valCell =
      row.valueNum !== undefined
        ? numCell(`B${r}`, numStyle, row.valueNum)
        : strCell(`B${r}`, 13, row.valueStr ?? '-');
    const pctCellXml =
      row.pct !== undefined ? pctCell(`C${r}`, pctStyle, row.pct) : strCell(`C${r}`, centerText, '-');

    const cells = [
      strCell(`A${r}`, textRight, row.label),
      valCell,
      pctCellXml,
      strCell(`D${r}`, textRight, row.note),
    ].join('');
    rowsXml.push(`<row r="${r}" ht="26" customHeight="1">${cells}</row>`);
    r += 1;
  });

  pushBlank();

  // Section 3: Frequency Distribution
  pushBanner('توزيع الممارسات الروحية حسب التكرار');
  pushColHeaders('نوع المهمة', 'عدد المشاركات', 'النسبة من الإجمالي', 'النقاط المعتمدة');

  const freqBuckets: Array<{ key: TaskFrequency; count: number; approvedPoints: number }> = [
    { key: 'daily', count: 0, approvedPoints: 0 },
    { key: 'weekly', count: 0, approvedPoints: 0 },
    { key: 'once', count: 0, approvedPoints: 0 },
  ];
  ds.validSubmissions.forEach((s) => {
    const freq = inferFrequency(s, ds.taskById);
    const bucket = freqBuckets.find((b) => b.key === freq);
    if (!bucket) return;
    bucket.count += 1;
    if (s.status === 'approved') bucket.approvedPoints += s.points;
  });
  const totalFreqCount = freqBuckets.reduce((acc, b) => acc + b.count, 0);

  freqBuckets.forEach((b, idx) => {
    const isOdd = idx % 2 === 0;
    const pct = totalFreqCount > 0 ? Math.round((b.count / totalFreqCount) * 100) : 0;
    const cells = [
      strCell(`A${r}`, isOdd ? 14 : 15, FREQUENCY_LABELS[b.key]),
      numCell(`B${r}`, isOdd ? 3 : 5, b.count),
      pctCell(`C${r}`, isOdd ? 11 : 12, pct),
      numCell(`D${r}`, isOdd ? 3 : 5, b.approvedPoints),
    ].join('');
    rowsXml.push(`<row r="${r}" ht="25" customHeight="1">${cells}</row>`);
    r += 1;
  });

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [34, 24, 22, 44],
    totalRows: r - 1,
    tabSelected: true,
    freezeTopRow: false,
    enableAutoFilter: false,
  });
}

/* ==================== Sheet 2: لوحة الأبطال ==================== */
function buildLeaderboardSheetXml(
  input: AdminExcelReportInput,
  ds: ComputedAdminDataset
): string {
  const { leaderboard } = input;
  const headers = [
    'الترتيب',
    'الاسم بالكامل',
    'إجمالي النقاط المعتمدة',
    'نقاط البونص',
    'المهام المعتمدة',
    'التزام اليوم %',
    'التزام الأسبوع %',
    'الأهلية للجائزة',
  ];

  const rowsXml: string[] = [buildHeaderRow(headers)];
  const totalDaily = Math.max(ds.activeDailyTasks.length, 1);
  const totalWeekly = Math.max(
    ds.activeWeeklyTasks.filter(
      (t) =>
        !(
          !ds.isTrialNow &&
          ds.currentWeek === 1 &&
          (t.id === 'task_kiahk_tasbeha' || t.title.includes('كيهك'))
        )
    ).length,
    1
  );

  if (leaderboard.length === 0) {
    rowsXml.push(buildEmptyNoticeRow(headers.length, 'لا يوجد مشاركون مسجلون بعد'));
  } else {
    leaderboard.forEach((item, idx) => {
      const rowNum = idx + 2;
      const isOdd = idx % 2 === 0;
      const textRight = isOdd ? 14 : 15;
      const numStyle = isOdd ? 3 : 5;
      const pctStyle = isOdd ? 11 : 12;

      const doneDaily = ds.dailyDoneByUserToday.get(item.user.id)?.size ?? 0;
      const doneWeekly = ds.weeklyDoneByUserCurrent.get(item.user.id)?.size ?? 0;
      const dailyPct = Math.min(100, Math.round((doneDaily / totalDaily) * 100));
      const weeklyPct = Math.min(100, Math.round((doneWeekly / totalWeekly) * 100));

      const isEligible =
        item.rank >= 1 &&
        item.rank <= FastCalendar.TOP_PRIZE_RANKS &&
        item.totalApprovedPoints > 0;
      const prizeLabel = isEligible ? 'مؤهل للجائزة' : 'مشارك';
      const prizeStyle = isEligible ? 6 : 7;

      const rankCell = item.isTied
        ? strCell(`A${rowNum}`, isOdd ? 2 : 4, `${item.rank} مكرر`)
        : numCell(`A${rowNum}`, numStyle, item.rank);

      const cells = [
        rankCell,
        strCell(`B${rowNum}`, textRight, sanitizeUserText(item.user.fullName)),
        numCell(`C${rowNum}`, numStyle, item.totalApprovedPoints),
        numCell(`D${rowNum}`, numStyle, item.user.bonusPoints),
        numCell(`E${rowNum}`, numStyle, item.approvedTasksCount),
        pctCell(`F${rowNum}`, pctStyle, dailyPct),
        pctCell(`G${rowNum}`, pctStyle, weeklyPct),
        strCell(`H${rowNum}`, prizeStyle, prizeLabel),
      ].join('');

      rowsXml.push(`<row r="${rowNum}" ht="25" customHeight="1">${cells}</row>`);
    });
  }

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [14, 28, 22, 16, 17, 16, 17, 18],
    totalRows: Math.max(leaderboard.length + 1, 2),
    dataBar:
      leaderboard.length > 0
        ? {
            colLetter: 'C',
            startRow: 2,
            endRow: leaderboard.length + 1,
            guid: 'A1B2C3D4-5678-4A9B-8C7D-202611300002',
            colorArgb: 'FF638EC6',
          }
        : null,
  });
}

/* ==================== Sheet 3: تطور الالتزام اليومي ==================== */
function buildDailyTrendSheetXml(ds: ComputedAdminDataset): string {
  const headers = [
    'التاريخ',
    'اليوم',
    'نسبة الالتزام اليومي %',
    'نسبة تفاعل الشباب %',
    'الشباب المتفاعلون',
    'المهام المنجزة',
  ];

  const rowsXml: string[] = [buildHeaderRow(headers)];
  ds.dailyTrendRows.forEach((row, idx) => {
    const rowNum = idx + 2;
    const isOdd = idx % 2 === 0;
    const textStyle = isOdd ? 2 : 4;
    const numStyle = isOdd ? 3 : 5;
    const pctStyle = isOdd ? 11 : 12;

    const cells = [
      strCell(`A${rowNum}`, textStyle, row.iso),
      strCell(`B${rowNum}`, textStyle, row.label),
      pctCell(`C${rowNum}`, pctStyle, row.allValidPct),
      pctCell(`D${rowNum}`, pctStyle, row.userParticipationPct),
      numCell(`E${rowNum}`, numStyle, row.activeYouth),
      numCell(`F${rowNum}`, numStyle, row.completedAllValid),
    ].join('');
    rowsXml.push(`<row r="${rowNum}" ht="25" customHeight="1">${cells}</row>`);
  });

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [16, 18, 24, 22, 20, 18],
    totalRows: Math.max(ds.dailyTrendRows.length + 1, 2),
    dataBar:
      ds.dailyTrendRows.length > 0
        ? {
            colLetter: 'C',
            startRow: 2,
            endRow: ds.dailyTrendRows.length + 1,
            guid: 'A1B2C3D4-5678-4A9B-8C7D-202611300003',
            colorArgb: 'FF1E7A4D',
          }
        : null,
  });
}

/* ==================== Sheet 4: مقارنة الأسابيع ==================== */
function buildWeeklyTrendSheetXml(ds: ComputedAdminDataset): string {
  const headers = [
    'الأسبوع',
    'التزام المهام الأسبوعية %',
    'متوسط الالتزام اليومي %',
    'نسبة تفاعل الشباب %',
    'الشباب المتفاعلون',
    'النقاط المعتمدة',
  ];

  const rowsXml: string[] = [buildHeaderRow(headers)];
  ds.weeklyTrendRows.forEach((row, idx) => {
    const rowNum = idx + 2;
    const isOdd = idx % 2 === 0;
    const textStyle = isOdd ? 2 : 4;
    const numStyle = isOdd ? 3 : 5;
    const pctStyle = isOdd ? 11 : 12;

    const cells = [
      strCell(`A${rowNum}`, textStyle, row.label),
      pctCell(`B${rowNum}`, pctStyle, row.weeklyAllPct),
      pctCell(`C${rowNum}`, pctStyle, row.dailyAvgPct),
      pctCell(`D${rowNum}`, pctStyle, row.activeYouthPct),
      numCell(`E${rowNum}`, numStyle, row.activeYouth),
      numCell(`F${rowNum}`, numStyle, row.approvedPointsInWeek),
    ].join('');
    rowsXml.push(`<row r="${rowNum}" ht="25" customHeight="1">${cells}</row>`);
  });

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [20, 25, 24, 22, 20, 20],
    totalRows: Math.max(ds.weeklyTrendRows.length + 1, 2),
    dataBar:
      ds.weeklyTrendRows.length > 0
        ? {
            colLetter: 'B',
            startRow: 2,
            endRow: ds.weeklyTrendRows.length + 1,
            guid: 'A1B2C3D4-5678-4A9B-8C7D-202611300004',
            colorArgb: 'FFC89D4C',
          }
        : null,
  });
}

/* ==================== Sheet 5: الالتزام بكل مهمة ==================== */
function buildTasksAnalyticsSheetXml(ds: ComputedAdminDataset): string {
  const headers = [
    'اسم المهمة الروحية',
    'التكرار',
    'النقاط',
    'الحالة',
    'نسبة الإنجاز حتى التقرير %',
    'الشباب المتفاعلون',
    'المفترض إنجازه حتى التقرير',
    'المرات المنجزة فعلياً (المعتمدة)',
  ];

  const rowsXml: string[] = [buildHeaderRow(headers)];
  if (ds.perTaskRows.length === 0) {
    rowsXml.push(buildEmptyNoticeRow(headers.length, 'لا توجد مهام مضافة'));
  } else {
    ds.perTaskRows.forEach((row, idx) => {
      const rowNum = idx + 2;
      const isOdd = idx % 2 === 0;
      const textStyle = isOdd ? 2 : 4;
      const textRight = isOdd ? 14 : 15;
      const numStyle = isOdd ? 3 : 5;
      const pctStyle = isOdd ? 11 : 12;

      const isKiahkTask =
        row.task.id === 'task_kiahk_tasbeha' || row.task.title.includes('كيهك');
      const freqLabel = isKiahkTask
        ? 'أسبوعي (أ2–أ5 • 4 أسابيع)'
        : FREQUENCY_LABELS[row.task.frequency];

      const cells = [
        strCell(`A${rowNum}`, textRight, sanitizeUserText(row.task.title)),
        strCell(`B${rowNum}`, textStyle, freqLabel),
        numCell(`C${rowNum}`, numStyle, row.task.points),
        strCell(`D${rowNum}`, row.task.isActive ? 6 : 7, row.task.isActive ? 'مفعّلة' : 'موقوفة'),
        pctCell(`E${rowNum}`, pctStyle, row.cumulativeAchievementPct),
        numCell(`F${rowNum}`, numStyle, row.activeYouthCount),
        numCell(`G${rowNum}`, numStyle, row.expectedTotal),
        numCell(`H${rowNum}`, numStyle, row.allTimeApproved),
      ].join('');
      rowsXml.push(`<row r="${rowNum}" ht="26" customHeight="1">${cells}</row>`);
    });
  }

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [34, 24, 12, 13, 26, 20, 24, 26],
    totalRows: Math.max(ds.perTaskRows.length + 1, 2),
    dataBar:
      ds.perTaskRows.length > 0
        ? {
            colLetter: 'E',
            startRow: 2,
            endRow: ds.perTaskRows.length + 1,
            guid: 'A1B2C3D4-5678-4A9B-8C7D-202611300005',
            colorArgb: 'FF13313D',
          }
        : null,
  });
}

/* ==================== Sheet 6: الرسم البياني اليومي (30 نوفمبر - 5 يناير) ==================== */
const FULL_FAST_CHART_SHEET_NAME = 'الرسم البياني اليومي';

function buildFullFastChartSheetXml(ds: ComputedAdminDataset): string {
  const headers = [
    'التاريخ',
    'اليوم',
    'نسبة المشاركة %',
    'نسبة الإنجاز %',
    'الشباب المتفاعلون',
    'المهام المنجزة',
    'عدد المشتركين',
  ];

  const rowsXml: string[] = [buildHeaderRow(headers)];
  ds.fullFastDailyRows.forEach((row, idx) => {
    const rowNum = idx + 2;
    const isOdd = idx % 2 === 0;
    const textStyle = isOdd ? 2 : 4;
    const numStyle = isOdd ? 3 : 5;
    const pctStyle = isOdd ? 11 : 12;

    const cells = [
      strCell(`A${rowNum}`, textStyle, row.iso),
      strCell(`B${rowNum}`, textStyle, row.label),
      pctCell(`C${rowNum}`, pctStyle, row.participationPct),
      pctCell(`D${rowNum}`, pctStyle, row.completionPct),
      numCell(`E${rowNum}`, numStyle, row.activeYouth),
      numCell(`F${rowNum}`, numStyle, row.completedTasks),
      numCell(`G${rowNum}`, numStyle, row.registeredUsers),
    ].join('');
    rowsXml.push(`<row r="${rowNum}" ht="24" customHeight="1">${cells}</row>`);
  });

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [15, 16, 18, 17, 18, 16, 16],
    totalRows: Math.max(ds.fullFastDailyRows.length + 1, 2),
    drawingRelId: 'rId1',
  });
}

function buildFullFastChartXml(ds: ComputedAdminDataset): string {
  const rows = ds.fullFastDailyRows;
  const count = rows.length;
  const endRow = count + 1;
  const escapedSheetRef = `'${escapeXml(FULL_FAST_CHART_SHEET_NAME)}'`;

  const catPoints = rows
    .map((row, i) => `            <c:pt idx="${i}"><c:v>${escapeXml(row.label)}</c:v></c:pt>`)
    .join('\n');
  const participationPoints = rows
    .map((row, i) => {
      const dec = Math.round(Math.max(0, Math.min(100, row.participationPct)) * 10) / 1000;
      return `            <c:pt idx="${i}"><c:v>${dec}</c:v></c:pt>`;
    })
    .join('\n');
  const completionPoints = rows
    .map((row, i) => {
      const dec = Math.round(Math.max(0, Math.min(100, row.completionPct)) * 10) / 1000;
      return `            <c:pt idx="${i}"><c:v>${dec}</c:v></c:pt>`;
    })
    .join('\n');
  const subscribersPoints = rows
    .map((row, i) => `            <c:pt idx="${i}"><c:v>${row.registeredUsers}</c:v></c:pt>`)
    .join('\n');

  return `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<c:chartSpace xmlns:c="http://schemas.openxmlformats.org/drawingml/2006/chart" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <c:date1904 val="0"/>
  <c:lang val="ar-EG"/>
  <c:roundedCorners val="0"/>
  <c:chart>
    <c:title>
      <c:tx>
        <c:rich>
          <a:bodyPr/>
          <a:lstStyle/>
          <a:p>
            <a:pPr>
              <a:defRPr sz="1400" b="1">
                <a:solidFill><a:srgbClr val="13313D"/></a:solidFill>
              </a:defRPr>
            </a:pPr>
            <a:r>
              <a:rPr lang="ar-EG" sz="1400" b="1">
                <a:solidFill><a:srgbClr val="13313D"/></a:solidFill>
              </a:rPr>
              <a:t>تطور نسبة المشاركة والإنجاز يوم بيوم (30 نوفمبر – 5 يناير)</a:t>
            </a:r>
          </a:p>
        </c:rich>
      </c:tx>
      <c:overlay val="0"/>
    </c:title>
    <c:autoTitleDeleted val="0"/>
    <c:plotArea>
      <c:layout/>
      <c:lineChart>
        <c:grouping val="standard"/>
        <c:varyColors val="0"/>
        <c:ser>
          <c:idx val="0"/>
          <c:order val="0"/>
          <c:tx>
            <c:strRef>
              <c:f>${escapedSheetRef}!$C$1</c:f>
              <c:strCache>
                <c:ptCount val="1"/>
                <c:pt idx="0"><c:v>نسبة المشاركة %</c:v></c:pt>
              </c:strCache>
            </c:strRef>
          </c:tx>
          <c:spPr>
            <a:ln w="28575" cap="rnd">
              <a:solidFill><a:srgbClr val="C9933B"/></a:solidFill>
            </a:ln>
          </c:spPr>
          <c:marker>
            <c:symbol val="circle"/>
            <c:size val="5"/>
            <c:spPr>
              <a:solidFill><a:srgbClr val="C9933B"/></a:solidFill>
              <a:ln><a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill></a:ln>
            </c:spPr>
          </c:marker>
          <c:cat>
            <c:strRef>
              <c:f>${escapedSheetRef}!$B$2:$B$${endRow}</c:f>
              <c:strCache>
                <c:ptCount val="${count}"/>
${catPoints}
              </c:strCache>
            </c:strRef>
          </c:cat>
          <c:val>
            <c:numRef>
              <c:f>${escapedSheetRef}!$C$2:$C$${endRow}</c:f>
              <c:numCache>
                <c:formatCode>0%</c:formatCode>
                <c:ptCount val="${count}"/>
${participationPoints}
              </c:numCache>
            </c:numRef>
          </c:val>
          <c:smooth val="1"/>
        </c:ser>
        <c:ser>
          <c:idx val="1"/>
          <c:order val="1"/>
          <c:tx>
            <c:strRef>
              <c:f>${escapedSheetRef}!$D$1</c:f>
              <c:strCache>
                <c:ptCount val="1"/>
                <c:pt idx="0"><c:v>نسبة الإنجاز %</c:v></c:pt>
              </c:strCache>
            </c:strRef>
          </c:tx>
          <c:spPr>
            <a:ln w="31750" cap="rnd">
              <a:solidFill><a:srgbClr val="13313D"/></a:solidFill>
            </a:ln>
          </c:spPr>
          <c:marker>
            <c:symbol val="circle"/>
            <c:size val="5"/>
            <c:spPr>
              <a:solidFill><a:srgbClr val="13313D"/></a:solidFill>
              <a:ln><a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill></a:ln>
            </c:spPr>
          </c:marker>
          <c:cat>
            <c:strRef>
              <c:f>${escapedSheetRef}!$B$2:$B$${endRow}</c:f>
              <c:strCache>
                <c:ptCount val="${count}"/>
${catPoints}
              </c:strCache>
            </c:strRef>
          </c:cat>
          <c:val>
            <c:numRef>
              <c:f>${escapedSheetRef}!$D$2:$D$${endRow}</c:f>
              <c:numCache>
                <c:formatCode>0%</c:formatCode>
                <c:ptCount val="${count}"/>
${completionPoints}
              </c:numCache>
            </c:numRef>
          </c:val>
          <c:smooth val="1"/>
        </c:ser>
        <c:marker val="1"/>
        <c:smooth val="1"/>
        <c:axId val="111111"/>
        <c:axId val="222222"/>
      </c:lineChart>
      <c:lineChart>
        <c:grouping val="standard"/>
        <c:varyColors val="0"/>
        <c:ser>
          <c:idx val="2"/>
          <c:order val="2"/>
          <c:tx>
            <c:strRef>
              <c:f>${escapedSheetRef}!$G$1</c:f>
              <c:strCache>
                <c:ptCount val="1"/>
                <c:pt idx="0"><c:v>عدد المشتركين</c:v></c:pt>
              </c:strCache>
            </c:strRef>
          </c:tx>
          <c:spPr>
            <a:ln w="28575" cap="rnd">
              <a:solidFill><a:srgbClr val="7A1F2E"/></a:solidFill>
            </a:ln>
          </c:spPr>
          <c:marker>
            <c:symbol val="circle"/>
            <c:size val="5"/>
            <c:spPr>
              <a:solidFill><a:srgbClr val="7A1F2E"/></a:solidFill>
              <a:ln><a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill></a:ln>
            </c:spPr>
          </c:marker>
          <c:cat>
            <c:strRef>
              <c:f>${escapedSheetRef}!$B$2:$B$${endRow}</c:f>
              <c:strCache>
                <c:ptCount val="${count}"/>
${catPoints}
              </c:strCache>
            </c:strRef>
          </c:cat>
          <c:val>
            <c:numRef>
              <c:f>${escapedSheetRef}!$G$2:$G$${endRow}</c:f>
              <c:numCache>
                <c:formatCode>0</c:formatCode>
                <c:ptCount val="${count}"/>
${subscribersPoints}
              </c:numCache>
            </c:numRef>
          </c:val>
          <c:smooth val="1"/>
        </c:ser>
        <c:marker val="1"/>
        <c:smooth val="1"/>
        <c:axId val="333333"/>
        <c:axId val="444444"/>
      </c:lineChart>
      <c:catAx>
        <c:axId val="111111"/>
        <c:scaling><c:orientation val="minMax"/></c:scaling>
        <c:delete val="0"/>
        <c:axPos val="b"/>
        <c:numFmt formatCode="General" sourceLinked="1"/>
        <c:majorTickMark val="out"/>
        <c:minorTickMark val="none"/>
        <c:tickLblPos val="low"/>
        <c:spPr><a:ln w="9525"><a:solidFill><a:srgbClr val="D9D9D9"/></a:solidFill></a:ln></c:spPr>
        <c:crossAx val="222222"/>
        <c:crosses val="autoZero"/>
        <c:auto val="1"/>
        <c:lblAlgn val="ctr"/>
        <c:lblOffset val="100"/>
      </c:catAx>
      <c:valAx>
        <c:axId val="222222"/>
        <c:scaling>
          <c:orientation val="minMax"/>
          <c:max val="1"/>
          <c:min val="0"/>
        </c:scaling>
        <c:delete val="0"/>
        <c:axPos val="l"/>
        <c:majorGridlines>
          <c:spPr><a:ln w="9525"><a:solidFill><a:srgbClr val="E7DFCF"/></a:solidFill></a:ln></c:spPr>
        </c:majorGridlines>
        <c:numFmt formatCode="0%" sourceLinked="0"/>
        <c:majorTickMark val="none"/>
        <c:minorTickMark val="none"/>
        <c:tickLblPos val="nextTo"/>
        <c:spPr><a:ln><a:noFill/></a:ln></c:spPr>
        <c:crossAx val="111111"/>
        <c:crosses val="autoZero"/>
        <c:crossBetween val="between"/>
      </c:valAx>
      <c:catAx>
        <c:axId val="333333"/>
        <c:scaling><c:orientation val="minMax"/></c:scaling>
        <c:delete val="1"/>
        <c:axPos val="t"/>
        <c:numFmt formatCode="General" sourceLinked="1"/>
        <c:majorTickMark val="none"/>
        <c:minorTickMark val="none"/>
        <c:tickLblPos val="none"/>
        <c:crossAx val="444444"/>
        <c:crosses val="autoZero"/>
        <c:auto val="1"/>
        <c:lblAlgn val="ctr"/>
        <c:lblOffset val="100"/>
      </c:catAx>
      <c:valAx>
        <c:axId val="444444"/>
        <c:scaling>
          <c:orientation val="minMax"/>
          <c:min val="0"/>
        </c:scaling>
        <c:delete val="0"/>
        <c:axPos val="r"/>
        <c:numFmt formatCode="0" sourceLinked="0"/>
        <c:majorTickMark val="none"/>
        <c:minorTickMark val="none"/>
        <c:tickLblPos val="nextTo"/>
        <c:spPr><a:ln><a:noFill/></a:ln></c:spPr>
        <c:crossAx val="333333"/>
        <c:crosses val="max"/>
        <c:crossBetween val="between"/>
      </c:valAx>
    </c:plotArea>
    <c:legend>
      <c:legendPos val="b"/>
      <c:overlay val="0"/>
    </c:legend>
    <c:plotVisOnly val="1"/>
    <c:dispBlanksAs val="zero"/>
  </c:chart>
</c:chartSpace>`;
}

const DRAWING_1_XML = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<xdr:wsDr xmlns:xdr="http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <xdr:twoCellAnchor>
    <xdr:from>
      <xdr:col>8</xdr:col>
      <xdr:colOff>0</xdr:colOff>
      <xdr:row>1</xdr:row>
      <xdr:rowOff>0</xdr:rowOff>
    </xdr:from>
    <xdr:to>
      <xdr:col>21</xdr:col>
      <xdr:colOff>0</xdr:colOff>
      <xdr:row>24</xdr:row>
      <xdr:rowOff>0</xdr:rowOff>
    </xdr:to>
    <xdr:graphicFrame macro="">
      <xdr:nvGraphicFramePr>
        <xdr:cNvPr id="2" name="Chart 1"/>
        <xdr:cNvGraphicFramePr/>
      </xdr:nvGraphicFramePr>
      <xdr:xfrm>
        <a:off x="0" y="0"/>
        <a:ext cx="0" cy="0"/>
      </xdr:xfrm>
      <a:graphic>
        <a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/chart">
          <c:chart xmlns:c="http://schemas.openxmlformats.org/drawingml/2006/chart" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" r:id="rId1"/>
        </a:graphicData>
      </a:graphic>
    </xdr:graphicFrame>
    <xdr:clientData/>
  </xdr:twoCellAnchor>
</xdr:wsDr>`;

const DRAWING_1_RELS_XML = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/chart" Target="../charts/chart1.xml"/>
</Relationships>`;

const SHEET_6_RELS_XML = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing" Target="../drawings/drawing1.xml"/>
</Relationships>`;

const DELETED_USERS_SHEET_NAME = 'المحذوفين ومؤشراتهم';

const SHEET_NAMES = [
  'الملخص والمؤشرات',
  'لوحة الأبطال',
  'تطور الالتزام اليومي',
  'مقارنة الأسابيع',
  'الالتزام بكل مهمة',
  FULL_FAST_CHART_SHEET_NAME,
  DELETED_USERS_SHEET_NAME,
];

function buildContentTypesXml(sheetCount: number, includeChart = true): string {
  const sheetOverrides = Array.from({ length: sheetCount }, (_, i) =>
    `  <Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>`
  ).join('\n');
  const chartOverrides = includeChart
    ? `
  <Override PartName="/xl/drawings/drawing1.xml" ContentType="application/vnd.openxmlformats-officedocument.drawing+xml"/>
  <Override PartName="/xl/charts/chart1.xml" ContentType="application/vnd.openxmlformats-officedocument.drawingml.chart+xml"/>`
    : '';
  return `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
${sheetOverrides}
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>${chartOverrides}
</Types>`;
}

const ROOT_RELS_XML = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>`;

function buildWorkbookXml(sheetNames: string[]): string {
  const sheetsXml = sheetNames
    .map(
      (name, i) => `    <sheet name="${escapeXml(name)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>`
    )
    .join('\n');
  return `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
${sheetsXml}
  </sheets>
</workbook>`;
}

function buildWorkbookRelsXml(sheetCount: number): string {
  const sheetRels = Array.from({ length: sheetCount }, (_, i) =>
    `  <Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>`
  ).join('\n');
  const stylesRelId = sheetCount + 1;
  return `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
${sheetRels}
  <Relationship Id="rId${stylesRelId}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>`;
}

const PARTICIPANT_SHEET_NAMES = ['ملخص التقرير', 'تفاصيل كل المهام', 'سجل البونص والخصم'];

function formatEpochDateAr(ms: number): string {
  if (!Number.isFinite(ms) || ms <= 0) return '-';
  const dt = new Date(ms);
  const dd = String(dt.getDate()).padStart(2, '0');
  const mm = String(dt.getMonth() + 1).padStart(2, '0');
  const yyyy = dt.getFullYear();
  return `${dd}/${mm}/${yyyy}`;
}

function formatEpochTimeAr(ms: number): string {
  if (!Number.isFinite(ms) || ms <= 0) return '-';
  const dt = new Date(ms);
  const h = dt.getHours();
  const m = String(dt.getMinutes()).padStart(2, '0');
  const period = h >= 12 ? 'م' : 'ص';
  const h12 = h % 12 === 0 ? 12 : h % 12;
  return `${String(h12).padStart(2, '0')}:${m} ${period}`;
}

function formatPeriodKeyFriendly(periodKey: string): string {
  const pk = (periodKey || '').trim();
  if (!pk) return '-';
  const weekMatch = /^(?:TRIAL_)?WEEK_(\d+)$/i.exec(pk);
  if (weekMatch) return `الأسبوع ${weekMatch[1]}`;
  if (/^(?:FAST_2026|TRIAL_ONCE)$/i.test(pk)) return 'مرة خلال الصوم';
  const cleanIso = pk.replace(/^TRIAL_/i, '');
  const parsed = parseIsoDate(cleanIso);
  if (parsed) return formatFastDateDisplay(parsed);
  return pk;
}

function extractBonusDeltaFromSub(sub: TaskSubmission): number {
  const noteMatch = /\(([+-]?\d+)\s*نقطة\)/.exec(sub.adminNote || '');
  if (noteMatch) return Number(noteMatch[1]);
  const titleMatch = /\(([+-]?\d+)\)/.exec(sub.taskTitle || '');
  if (titleMatch) return Number(titleMatch[1]);
  return sub.points;
}

function sanitizeExportFileName(raw: string): string {
  const cleaned = (raw || 'participant')
    .trim()
    .replace(/[/\\:*?"<>|]+/g, '')
    .replace(/\s+/g, '_')
    .slice(0, 40);
  return cleaned || 'participant';
}

function buildParticipantReportSheets(input: ParticipantExcelReportInput): string[] {
  const { entry, totalParticipants, tasks, submissions } = input;
  const user = entry.user;
  const today = todayFastDate();
  const isTrialNow = FastCalendar.isTrialMode(today);
  const currentDay = isTrialNow ? 1 : Math.max(1, FastCalendar.currentFastDayIndex(today));
  const currentWeek = isTrialNow
    ? 1
    : Math.min(5, Math.max(1, Math.floor((currentDay - 1) / 7) + 1));

  const sortedTasks = [...tasks].sort((a, b) => a.sortOrder - b.sortOrder);
  const taskById = new Map<string, ChallengeTask>();
  const taskOrderById = new Map<string, number>();
  sortedTasks.forEach((t) => {
    taskById.set(t.id, t);
    taskOrderById.set(t.id, t.sortOrder);
  });

  const isKiahkTasbehaTask = (task: ChallengeTask): boolean =>
    task.id === 'task_kiahk_tasbeha' || task.title.includes('كيهك');

  const allUserSubs = submissions.filter((s) => s.userId === user.id);
  const scopedUserSubs = isTrialNow
    ? allUserSubs
    : allUserSubs.filter((s) => FastCalendar.isOfficialSubmission(s));

  const bonusSubs = allUserSubs
    .filter((s) => (s.periodKey || '').startsWith('BONUS_') && s.status !== 'rejected')
    .sort((a, b) => b.submittedAt - a.submittedAt);

  const taskSubs = scopedUserSubs
    .filter((s) => {
      const pk = s.periodKey || '';
      return !pk.startsWith('BONUS_') && pk !== 'REF_LINK';
    })
    .sort((a, b) => {
      const orderA = taskOrderById.get(a.taskId) ?? Number.MAX_SAFE_INTEGER;
      const orderB = taskOrderById.get(b.taskId) ?? Number.MAX_SAFE_INTEGER;
      if (orderA !== orderB) return orderA - orderB;
      const titleCmp = a.taskTitle.localeCompare(b.taskTitle, 'ar');
      if (titleCmp !== 0) return titleCmp;
      return b.submittedAt - a.submittedAt;
    });

  const approvedTaskSubs = taskSubs.filter((s) => s.status === 'approved');
  const pendingTaskSubs = taskSubs.filter((s) => s.status === 'pending');
  const rejectedTaskSubs = taskSubs.filter((s) => s.status === 'rejected');

  // --- SHEET 1: Participant Overview + Per-Task Achievement Summary ---
  const summaryRows: string[] = [];
  let r = 1;
  summaryRows.push(
    `<row r="${r}" ht="28" customHeight="1">${strCell(`A${r}`, 10, `تقرير متابعة شخصي — تحدي طريق المزود (صوم الميلاد المجيد)`)}${strCell(`B${r}`, 10, sanitizeUserText(user.fullName))}${strCell(`C${r}`, 10, '')}${strCell(`D${r}`, 10, '')}${strCell(`E${r}`, 10, '')}${strCell(`F${r}`, 10, '')}${strCell(`G${r}`, 10, '')}${strCell(`H${r}`, 10, '')}${strCell(`I${r}`, 10, '')}${strCell(`J${r}`, 10, '')}</row>`
  );
  r += 1;

  const kpiPairs: Array<[string, string, string, string]> = [
    [
      'اسم المشارك',
      sanitizeUserText(user.fullName),
      'رقم الهاتف',
      sanitizeUserText(user.phone || 'غير مسجل'),
    ],
    [
      'المركز الحالي',
      `#${entry.rank}${entry.isTied ? ' (مكرر)' : ''} من ${Math.max(totalParticipants, 1)}`,
      'تاريخ الاشتراك',
      formatEpochDateAr(user.createdAt),
    ],
    [
      'إجمالي النقاط المعتمدة',
      `${entry.totalApprovedPoints} نقطة`,
      'نقاط قيد المراجعة',
      `${entry.pendingPoints} نقطة`,
    ],
    [
      'صافي البونص / الخصم',
      `${user.bonusPoints >= 0 ? '+' : ''}${user.bonusPoints} نقطة`,
      'ملخص المهام',
      `${approvedTaskSubs.length} معتمد • ${pendingTaskSubs.length} معلق • ${rejectedTaskSubs.length} مرفوض`,
    ],
    [
      'تاريخ التقرير',
      formatFastDateDisplay(today),
      'حالة التحدي',
      isTrialNow
        ? 'وضع تجريبي'
        : `اليوم ${currentDay} من ${FastCalendar.FAST_DAYS_COUNT} • الأسبوع ${currentWeek}`,
    ],
  ];

  kpiPairs.forEach(([k1, v1, k2, v2], idx) => {
    const isOdd = idx % 2 === 0;
    const labelStyle = isOdd ? 2 : 4;
    const valStyle = idx === 2 ? 13 : isOdd ? 14 : 15;
    summaryRows.push(
      `<row r="${r}" ht="22" customHeight="1">${strCell(`A${r}`, labelStyle, k1)}${strCell(`B${r}`, valStyle, v1)}${strCell(`C${r}`, labelStyle, k2)}${strCell(`D${r}`, valStyle, v2)}</row>`
    );
    r += 1;
  });

  r += 1; // Spacer row
  summaryRows.push(
    `<row r="${r}" ht="24" customHeight="1">${strCell(`A${r}`, 10, 'ملخص الإنجاز بكل مهمة روحية حتى تاريخ التقرير')}${strCell(`B${r}`, 10, '')}${strCell(`C${r}`, 10, '')}${strCell(`D${r}`, 10, '')}${strCell(`E${r}`, 10, '')}${strCell(`F${r}`, 10, '')}${strCell(`G${r}`, 10, '')}${strCell(`H${r}`, 10, '')}${strCell(`I${r}`, 10, '')}${strCell(`J${r}`, 10, '')}</row>`
  );
  r += 1;

  const taskHeaders = [
    'اسم المهمة الروحية',
    'التكرار',
    'نقاط المرة',
    'المعتمد',
    'المعلق',
    'المرفوض',
    'المفترض حتى اليوم',
    'المتبقي',
    'نسبة الإنجاز %',
    'مجموع نقاط المهمة',
  ];
  summaryRows.push(
    `<row r="${r}" ht="26" customHeight="1">${taskHeaders
      .map((h, i) => strCell(`${colLetter(i)}${r}`, 1, h))
      .join('')}</row>`
  );
  r += 1;

  const dataBarStartRow = r;
  let totalApprovedCount = 0;
  let totalPendingCount = 0;
  let totalRejectedCount = 0;
  let totalExpectedCount = 0;
  let totalTaskPointsSum = 0;

  const tasksForSummary = sortedTasks.filter(
    (t) => t.isActive || taskSubs.some((s) => s.taskId === t.id)
  );

  tasksForSummary.forEach((task, idx) => {
    const subsForTask = taskSubs.filter((s) => s.taskId === task.id);
    const appSubs = subsForTask.filter((s) => s.status === 'approved');
    const penSubs = subsForTask.filter((s) => s.status === 'pending');
    const rejSubs = subsForTask.filter((s) => s.status === 'rejected');
    const earnedPts = appSubs.reduce((sum, s) => sum + s.points, 0);

    let expected = 1;
    if (task.frequency === 'daily') {
      if (isTrialNow) {
        expected = 1;
      } else {
        let activeDays = 0;
        for (let dayOffset = 0; dayOffset < currentDay; dayOffset += 1) {
          const d = addDaysToFastDate(FastCalendar.START_DATE, dayOffset);
          if (!FastCalendar.isTaskLiturgicallySuspended(task, d)) {
            activeDays += 1;
          }
        }
        expected = Math.max(activeDays, 1);
      }
    } else if (task.frequency === 'weekly') {
      expected = isKiahkTasbehaTask(task)
        ? isTrialNow
          ? 0
          : Math.min(4, Math.max(0, currentWeek - 1))
        : currentWeek;
    } else {
      expected = 1;
    }

    const remaining = Math.max(0, expected - appSubs.length);
    const pct = expected > 0 ? Math.min(100, Math.round((appSubs.length / expected) * 100)) : 0;

    totalApprovedCount += appSubs.length;
    totalPendingCount += penSubs.length;
    totalRejectedCount += rejSubs.length;
    totalExpectedCount += expected;
    totalTaskPointsSum += earnedPts;

    const isOdd = idx % 2 === 0;
    const textRight = isOdd ? 14 : 15;
    const textCenter = isOdd ? 2 : 4;
    const numStyle = isOdd ? 3 : 5;
    const pctStyle = isOdd ? 11 : 12;
    const freqLabel = isKiahkTasbehaTask(task)
      ? 'أسبوعي (أ2–أ5)'
      : FREQUENCY_LABELS[task.frequency] ?? 'يومي';
    const remStyle = remaining === 0 ? 6 : remaining <= 2 ? 8 : 9;

    summaryRows.push(
      `<row r="${r}" ht="22" customHeight="1">` +
        strCell(`A${r}`, textRight, sanitizeUserText(task.title)) +
        strCell(`B${r}`, textCenter, freqLabel) +
        numCell(`C${r}`, numStyle, task.points) +
        numCell(`D${r}`, appSubs.length > 0 ? 6 : numStyle, appSubs.length) +
        numCell(`E${r}`, penSubs.length > 0 ? 8 : numStyle, penSubs.length) +
        numCell(`F${r}`, rejSubs.length > 0 ? 9 : numStyle, rejSubs.length) +
        numCell(`G${r}`, numStyle, expected) +
        numCell(`H${r}`, remStyle, remaining) +
        pctCell(`I${r}`, pctStyle, pct) +
        numCell(`J${r}`, numStyle, earnedPts) +
        `</row>`
    );
    r += 1;
  });

  const dataBarEndRow = r - 1;
  const overallPct =
    totalExpectedCount > 0
      ? Math.min(100, Math.round((totalApprovedCount / totalExpectedCount) * 100))
      : 0;
  summaryRows.push(
    `<row r="${r}" ht="25" customHeight="1">` +
      strCell(`A${r}`, 13, 'الإجمالي الكلي للمهام') +
      strCell(`B${r}`, 13, `${tasksForSummary.length} مهام`) +
      strCell(`C${r}`, 13, '-') +
      numCell(`D${r}`, 13, totalApprovedCount) +
      numCell(`E${r}`, 13, totalPendingCount) +
      numCell(`F${r}`, 13, totalRejectedCount) +
      numCell(`G${r}`, 13, totalExpectedCount) +
      numCell(`H${r}`, 13, Math.max(0, totalExpectedCount - totalApprovedCount)) +
      pctCell(`I${r}`, 11, overallPct) +
      numCell(`J${r}`, 13, totalTaskPointsSum) +
      `</row>`
  );

  const sheet1Xml = wrapWorksheetXml({
    rowsXml: summaryRows,
    colWidths: [34, 18, 13, 12, 12, 12, 17, 12, 15, 18],
    totalRows: r,
    tabSelected: true,
    freezeTopRow: false,
    enableAutoFilter: false,
    dataBar:
      dataBarEndRow >= dataBarStartRow
        ? {
            colLetter: 'I',
            startRow: dataBarStartRow,
            endRow: dataBarEndRow,
            guid: '9F8B7C6D-5E4F-4A3B-8C2D-1E0F9A8B7C6D',
            colorArgb: 'FF13313D',
          }
        : null,
  });

  // --- SHEET 2: Detailed Log of EVERY Task Submission ---
  const detailRows: string[] = [];
  const detailHeaders = [
    '#',
    'المهمة الروحية',
    'التكرار',
    'التاريخ',
    'الوقت',
    'الفترة / الأسبوع',
    'الحالة',
    'النقاط',
    'تفاصيل وملاحظة المشارك',
    'ملاحظة الخادم',
  ];
  detailRows.push(
    `<row r="1" ht="26" customHeight="1">${detailHeaders
      .map((h, i) => strCell(`${colLetter(i)}1`, 1, h))
      .join('')}</row>`
  );

  if (taskSubs.length === 0) {
    detailRows.push(
      `<row r="2" ht="24" customHeight="1">${strCell('A2', 7, '-')}${strCell('B2', 7, 'لا توجد مهام مسجلة حتى الآن')}${strCell('C2', 7, '-')}${strCell('D2', 7, '-')}${strCell('E2', 7, '-')}${strCell('F2', 7, '-')}${strCell('G2', 7, '-')}${numCell('H2', 7, 0)}${strCell('I2', 7, '-')}${strCell('J2', 7, '-')}</row>`
    );
  } else {
    taskSubs.forEach((sub, idx) => {
      const rowNum = idx + 2;
      const isOdd = idx % 2 === 0;
      const textCenter = isOdd ? 2 : 4;
      const textRight = isOdd ? 14 : 15;
      const numStyle = isOdd ? 3 : 5;
      const freq = inferFrequency(sub, taskById);
      const statusLabel =
        sub.status === 'approved'
          ? 'معتمد ✅'
          : sub.status === 'rejected'
            ? 'مرفوض ❌'
            : 'قيد المراجعة ⏳';
      const statusStyle =
        sub.status === 'approved' ? 6 : sub.status === 'rejected' ? 9 : 8;
      const liveTitle = taskById.get(sub.taskId)?.title || sub.taskTitle;

      detailRows.push(
        `<row r="${rowNum}" ht="22" customHeight="1">` +
          numCell(`A${rowNum}`, numStyle, idx + 1) +
          strCell(`B${rowNum}`, textRight, sanitizeUserText(liveTitle)) +
          strCell(`C${rowNum}`, textCenter, FREQUENCY_LABELS[freq] ?? 'يومي') +
          strCell(`D${rowNum}`, textCenter, formatEpochDateAr(sub.submittedAt)) +
          strCell(`E${rowNum}`, textCenter, formatEpochTimeAr(sub.submittedAt)) +
          strCell(`F${rowNum}`, textCenter, formatPeriodKeyFriendly(sub.periodKey)) +
          strCell(`G${rowNum}`, statusStyle, statusLabel) +
          numCell(`H${rowNum}`, numStyle, sub.points) +
          strCell(`I${rowNum}`, textRight, sanitizeUserText(stripAutoQuizAnswersTag(sub.note))) +
          strCell(`J${rowNum}`, textRight, sanitizeUserText(sub.adminNote)) +
          `</row>`
      );
    });
  }

  const sheet2Xml = wrapWorksheetXml({
    rowsXml: detailRows,
    colWidths: [6, 32, 13, 14, 12, 16, 15, 11, 42, 30],
    totalRows: Math.max(taskSubs.length + 1, 2),
    tabSelected: false,
    freezeTopRow: true,
    enableAutoFilter: true,
  });

  // --- SHEET 3: Bonus & Deduction Audit Log ---
  const bonusRows: string[] = [];
  const bonusHeaders = ['#', 'التاريخ', 'الوقت', 'التعديل (نقطة)', 'السبب / التفاصيل'];
  bonusRows.push(
    `<row r="1" ht="26" customHeight="1">${bonusHeaders
      .map((h, i) => strCell(`${colLetter(i)}1`, 1, h))
      .join('')}</row>`
  );

  let bonusRowNum = 2;
  let loggedBonusSum = 0;

  if (bonusSubs.length === 0 && user.bonusPoints === 0) {
    bonusRows.push(
      `<row r="2" ht="24" customHeight="1">${strCell('A2', 7, '-')}${strCell('B2', 7, '-')}${strCell('C2', 7, '-')}${numCell('D2', 7, 0)}${strCell('E2', 7, 'لا توجد حركات بونص أو خصم مسجلة')}</row>`
    );
    bonusRowNum = 3;
  } else {
    bonusSubs.forEach((bSub, idx) => {
      const delta = extractBonusDeltaFromSub(bSub);
      loggedBonusSum += delta;
      const isOdd = idx % 2 === 0;
      const textCenter = isOdd ? 2 : 4;
      const textRight = isOdd ? 14 : 15;
      const numStyle = isOdd ? 3 : 5;
      const deltaStyle = delta >= 0 ? 6 : 9;
      const reason = sanitizeUserText(bSub.note || bSub.adminNote || bSub.taskTitle);

      bonusRows.push(
        `<row r="${bonusRowNum}" ht="22" customHeight="1">` +
          numCell(`A${bonusRowNum}`, numStyle, idx + 1) +
          strCell(`B${bonusRowNum}`, textCenter, formatEpochDateAr(bSub.submittedAt)) +
          strCell(`C${bonusRowNum}`, textCenter, formatEpochTimeAr(bSub.submittedAt)) +
          numCell(`D${bonusRowNum}`, deltaStyle, delta) +
          strCell(`E${bonusRowNum}`, textRight, reason) +
          `</row>`
      );
      bonusRowNum += 1;
    });

    const unlogged = user.bonusPoints - loggedBonusSum;
    if (unlogged !== 0) {
      bonusRows.push(
        `<row r="${bonusRowNum}" ht="22" customHeight="1">` +
          strCell(`A${bonusRowNum}`, 2, '-') +
          strCell(`B${bonusRowNum}`, 2, '-') +
          strCell(`C${bonusRowNum}`, 2, '-') +
          numCell(`D${bonusRowNum}`, unlogged >= 0 ? 6 : 9, unlogged) +
          strCell(`E${bonusRowNum}`, 14, 'رصيد بونص/خصم سابق قبل التحديث') +
          `</row>`
      );
      bonusRowNum += 1;
    }

    bonusRows.push(
      `<row r="${bonusRowNum}" ht="24" customHeight="1">` +
        strCell(`A${bonusRowNum}`, 13, '') +
        strCell(`B${bonusRowNum}`, 13, 'صافي البونص') +
        strCell(`C${bonusRowNum}`, 13, '') +
        numCell(`D${bonusRowNum}`, 13, user.bonusPoints) +
        strCell(`E${bonusRowNum}`, 13, 'الإجمالي المضاف على رصيد النقاط المعتمدة') +
        `</row>`
    );
    bonusRowNum += 1;
  }

  const sheet3Xml = wrapWorksheetXml({
    rowsXml: bonusRows,
    colWidths: [6, 15, 13, 16, 46],
    totalRows: Math.max(bonusRowNum - 1, 2),
    tabSelected: false,
    freezeTopRow: true,
    enableAutoFilter: true,
  });

  return [sheet1Xml, sheet2Xml, sheet3Xml];
}

function resolveDeletedUsersList(input: AdminExcelReportInput): DeletedUserRecord[] {
  const list = input.deletedUsers ?? input.appConfig?.deletedUsers ?? [];
  return [...list].sort((a, b) => b.deletedAt - a.deletedAt);
}

interface DeletedUsersSummaryStats {
  totalDeleted: number;
  activeCount: number;
  totalHistorical: number;
  retentionPct: number;
  attritionPct: number;
  autoCount: number;
  autoPct: number;
  manualCount: number;
  manualPct: number;
  neverStartedCount: number;
  neverStartedPct: number;
  startedThenStoppedCount: number;
  startedThenStoppedPct: number;
  highEffortDropOffCount: number;
  highEffortDropOffPct: number;
  avgDaysStayed: number;
  avgInactiveDays: number;
  totalLostPoints: number;
  avgLostPoints: number;
  totalLostTasks: number;
  avgLostTasks: number;
  totalLostBonus: number;
  topDeletedUser: DeletedUserRecord | null;
  peakDeletionDateLabel: string;
  peakDeletionDateCount: number;
  recommendation: string;
}

function computeDeletedUsersStats(
  records: DeletedUserRecord[],
  activeRegisteredCount: number
): DeletedUsersSummaryStats {
  const totalDeleted = records.length;
  const activeCount = Math.max(0, activeRegisteredCount);
  const totalHistorical = activeCount + totalDeleted;
  const retentionPct =
    totalHistorical > 0 ? Math.round((activeCount / totalHistorical) * 100) : 100;
  const attritionPct =
    totalHistorical > 0 ? Math.max(0, 100 - retentionPct) : 0;

  let autoCount = 0;
  let manualCount = 0;
  let neverStartedCount = 0;
  let startedThenStoppedCount = 0;
  let highEffortDropOffCount = 0;
  let stayedDaysSum = 0;
  let stayedDaysValidCount = 0;
  let inactiveDaysSum = 0;
  let totalLostPoints = 0;
  let totalLostTasks = 0;
  let totalLostBonus = 0;
  let topDeletedUser: DeletedUserRecord | null = null;
  const dateCounts = new Map<string, number>();

  for (const rec of records) {
    if (rec.reason === 'auto_inactivity') autoCount += 1;
    else manualCount += 1;

    const pts = Math.max(0, rec.totalApprovedPoints || 0);
    const tasks = Math.max(0, rec.approvedTasksCount || 0);
    const bonus = rec.bonusPoints || 0;
    const started = tasks > 0 || pts > 0;
    if (!started) {
      neverStartedCount += 1;
    } else {
      startedThenStoppedCount += 1;
      if (pts >= 500 || tasks >= 5) {
        highEffortDropOffCount += 1;
      }
    }

    if (rec.createdAt > 0 && rec.deletedAt >= rec.createdAt) {
      const days = Math.max(0, Math.round((rec.deletedAt - rec.createdAt) / 86_400_000));
      stayedDaysSum += days;
      stayedDaysValidCount += 1;
    }

    inactiveDaysSum += Math.max(0, rec.inactiveDays || 0);
    totalLostPoints += pts;
    totalLostTasks += tasks;
    totalLostBonus += bonus;

    if (
      !topDeletedUser ||
      pts > (topDeletedUser.totalApprovedPoints || 0) ||
      (pts === (topDeletedUser.totalApprovedPoints || 0) &&
        tasks > (topDeletedUser.approvedTasksCount || 0))
    ) {
      topDeletedUser = rec;
    }

    const delDate = formatEpochDateAr(rec.deletedAt);
    if (delDate !== '-') {
      dateCounts.set(delDate, (dateCounts.get(delDate) ?? 0) + 1);
    }
  }

  let peakDeletionDateLabel = '-';
  let peakDeletionDateCount = 0;
  for (const [dateStr, count] of dateCounts.entries()) {
    if (count > peakDeletionDateCount) {
      peakDeletionDateCount = count;
      peakDeletionDateLabel = dateStr;
    }
  }

  const safeDel = Math.max(totalDeleted, 1);
  const autoPct = totalDeleted > 0 ? Math.round((autoCount / safeDel) * 100) : 0;
  const manualPct = totalDeleted > 0 ? Math.max(0, 100 - autoPct) : 0;
  const neverStartedPct = totalDeleted > 0 ? Math.round((neverStartedCount / safeDel) * 100) : 0;
  const startedThenStoppedPct = totalDeleted > 0 ? Math.max(0, 100 - neverStartedPct) : 0;
  const highEffortDropOffPct =
    totalDeleted > 0 ? Math.round((highEffortDropOffCount / safeDel) * 100) : 0;
  const avgDaysStayed =
    stayedDaysValidCount > 0 ? Math.round(stayedDaysSum / stayedDaysValidCount) : 0;
  const avgInactiveDays = totalDeleted > 0 ? Math.round(inactiveDaysSum / safeDel) : 0;
  const avgLostPoints = totalDeleted > 0 ? Math.round(totalLostPoints / safeDel) : 0;
  const avgLostTasks = totalDeleted > 0 ? Math.round(totalLostTasks / safeDel) : 0;

  let recommendation = 'ممتاز — لا توجد حالات حذف حتى الآن، استمر في التشجيع اليومي.';
  if (totalDeleted > 0) {
    if (highEffortDropOffCount > 0) {
      recommendation = `أولوية قصوى للتواصل الرعوي: يوجد ${highEffortDropOffCount} مشتركاً بذلوا مجهوداً عالياً (≥500 نقطة أو ≥5 مهام) ثم توقفوا — يُنصح بالتواصل معهم واسترجاع سجلهم بنفس نقاطهم.`;
    } else if (neverStartedPct >= 60) {
      recommendation = `أغلب المحذوفين (${neverStartedPct}%) سجّلوا ولم يبدأوا أي مهمة — يُنصح بإرسال رسالة ترحيب سريعة وشرح بسيط لأول مهمة خلال أول 24 ساعة من التسجيل.`;
    } else if (startedThenStoppedCount > 0) {
      recommendation = `يوجد ${startedThenStoppedCount} مشتركاً بدأوا بالفعل ثم توقفوا — المتابعة الشخصية في اليوم 3 و 4 ترفع نسبة الاستمرار وتمنع الحذف التلقائي.`;
    } else {
      recommendation = `نسبة الاستمرار ${retentionPct}% — المتابعة الدورية للخاملين تحافظ على حماس التحدي.`;
    }
  }

  return {
    totalDeleted,
    activeCount,
    totalHistorical,
    retentionPct,
    attritionPct,
    autoCount,
    autoPct,
    manualCount,
    manualPct,
    neverStartedCount,
    neverStartedPct,
    startedThenStoppedCount,
    startedThenStoppedPct,
    highEffortDropOffCount,
    highEffortDropOffPct,
    avgDaysStayed,
    avgInactiveDays,
    totalLostPoints,
    avgLostPoints,
    totalLostTasks,
    avgLostTasks,
    totalLostBonus,
    topDeletedUser,
    peakDeletionDateLabel,
    peakDeletionDateCount,
    recommendation,
  };
}

/* ==================== Sheet 7: المحذوفين ومؤشراتهم ==================== */
function buildDeletedUsersSummaryAndListSheetXml(
  records: DeletedUserRecord[],
  activeRegisteredCount: number
): string {
  const sorted = [...records].sort((a, b) => b.deletedAt - a.deletedAt);
  const stats = computeDeletedUsersStats(sorted, activeRegisteredCount);
  const rows: string[] = [];
  let r = 1;

  const totalCols = 16;
  const pushFullBanner = (title: string) => {
    const cells = Array.from({ length: totalCols }, (_, i) =>
      strCell(`${colLetter(i)}${r}`, 10, i === 0 ? title : '')
    ).join('');
    rows.push(`<row r="${r}" ht="30" customHeight="1">${cells}</row>`);
    r += 1;
  };

  const pushBlank = () => {
    rows.push(`<row r="${r}" ht="14" customHeight="1"></row>`);
    r += 1;
  };

  // Section 1: Coordinator KPIs Summary for Deleted Users
  pushFullBanner('مؤشرات وتحليل المحذوفين والاحتفاظ بالتحدي — لمسؤول التحدي');
  rows.push(
    `<row r="${r}" ht="26" customHeight="1">` +
      strCell(`A${r}`, 1, '#') +
      strCell(`B${r}`, 1, 'المؤشر الإداري والرعوي') +
      strCell(`C${r}`, 1, 'العدد / القيمة') +
      strCell(`D${r}`, 1, 'النسبة %') +
      strCell(`E${r}`, 1, 'الدلالة والتوصية لمسؤول التحدي') +
      Array.from({ length: totalCols - 5 }, (_, idx) =>
        strCell(`${colLetter(idx + 5)}${r}`, 1, '')
      ).join('') +
      `</row>`
  );
  r += 1;

  const kpiItems: Array<{
    label: string;
    valueNum?: number;
    valueStr?: string;
    pct?: number;
    note: string;
  }> = [
    {
      label: 'إجمالي من دخل التحدي (مستمرون + محذوفون)',
      valueNum: stats.totalHistorical,
      note: `${stats.activeCount} مستمرون حالياً + ${stats.totalDeleted} محذوفون`,
    },
    {
      label: 'نسبة الاستمرار والاحتفاظ (Retention Rate)',
      valueNum: stats.activeCount,
      pct: stats.retentionPct,
      note: 'نسبة الشباب المستمرين في التحدي من إجمالي كل من سجّل',
    },
    {
      label: 'إجمالي المحذوفين ونسبة التسرب (Attrition Rate)',
      valueNum: stats.totalDeleted,
      pct: stats.attritionPct,
      note: `إجمالي الحسابات المحذوفة (تلقائياً أو يدوياً) حتى ${toIsoString(todayFastDate())}`,
    },
    {
      label: 'حذف تلقائي (تجاوز 5 أيام بدون تفاعل)',
      valueNum: stats.autoCount,
      pct: stats.autoPct,
      note: 'حُذفوا تلقائياً بعد تنبيه اليوم 4 واليوم 5 بدون إكمال أي مهمة',
    },
    {
      label: 'حذف يدوي (بواسطة الأدمن)',
      valueNum: stats.manualCount,
      pct: stats.manualPct,
      note: 'حسابات مكررة أو تجريبية أو محذوفة يدوياً من لوحة الخدام',
    },
    {
      label: 'لم يبدأوا أي مهمة (0 مهام و0 نقاط)',
      valueNum: stats.neverStartedCount,
      pct: stats.neverStartedPct,
      note: 'مؤشر على تسجيل فضولي أو حاجة لتشجيع أسرع في أول 24 ساعة',
    },
    {
      label: 'بدأوا التحدي ثم توقفوا (أولوية للمتابعة)',
      valueNum: stats.startedThenStoppedCount,
      pct: stats.startedThenStoppedPct,
      note: 'أنسب فئة للتواصل الشخصي وإعادة إدماجهم بزر «استرجاع للسجل»',
    },
    {
      label: 'ذوو مجهود عالٍ قبل التوقف (≥500 نقطة أو ≥5 مهام)',
      valueNum: stats.highEffortDropOffCount,
      pct: stats.highEffortDropOffPct,
      note: 'أبطال بدأوا بقوة ثم انقطعوا — أولوية قصوى للافتقاد والاسترجاع',
    },
    {
      label: 'متوسط مدة البقاء في التحدي قبل الحذف (أيام)',
      valueNum: stats.avgDaysStayed,
      note: 'متوسط الأيام من تاريخ الاشتراك حتى تاريخ الحذف',
    },
    {
      label: 'متوسط أيام عدم التفاعل وقت الحذف',
      valueNum: stats.avgInactiveDays,
      note: 'متوسط أيام الانقطاع التي سبقت الحذف',
    },
    {
      label: 'إجمالي النقاط المعتمدة المفقودة بالحذف',
      valueNum: stats.totalLostPoints,
      note: `متوسط ${stats.avgLostPoints} نقطة لكل محذوف • بونص مفقود: ${stats.totalLostBonus}`,
    },
    {
      label: 'إجمالي المهام المعتمدة المفقودة بالحذف',
      valueNum: stats.totalLostTasks,
      note: `متوسط ${stats.avgLostTasks} مهمة معتمدة لكل محذوف`,
    },
    {
      label: 'أعلى محذوف نقاطاً (أولوية قصوى للافتقاد)',
      valueStr: stats.topDeletedUser
        ? `${sanitizeUserText(stats.topDeletedUser.fullName)} (${stats.topDeletedUser.totalApprovedPoints} نقطة)`
        : '-',
      note: stats.topDeletedUser
        ? `موبايل: ${sanitizeUserText(stats.topDeletedUser.phone || '-')} • مهام معتمدة: ${stats.topDeletedUser.approvedTasksCount}`
        : 'لا يوجد محذوفون حتى الآن',
    },
    {
      label: 'أكثر يوم شهد حالات حذف',
      valueStr:
        stats.peakDeletionDateCount > 0
          ? `${stats.peakDeletionDateLabel} (${stats.peakDeletionDateCount} محذوف)`
          : '-',
      note: stats.recommendation,
    },
  ];

  kpiItems.forEach((item, idx) => {
    const isOdd = idx % 2 === 0;
    const textRight = isOdd ? 14 : 15;
    const numStyle = isOdd ? 3 : 5;
    const pctStyle = isOdd ? 11 : 12;
    const centerText = isOdd ? 2 : 4;
    const valCell =
      item.valueNum !== undefined
        ? numCell(`C${r}`, numStyle, item.valueNum)
        : strCell(`C${r}`, 13, item.valueStr ?? '-');
    const pctXml =
      item.pct !== undefined ? pctCell(`D${r}`, pctStyle, item.pct) : strCell(`D${r}`, centerText, '-');

    rows.push(
      `<row r="${r}" ht="25" customHeight="1">` +
        numCell(`A${r}`, numStyle, idx + 1) +
        strCell(`B${r}`, textRight, item.label) +
        valCell +
        pctXml +
        strCell(`E${r}`, textRight, item.note) +
        Array.from({ length: totalCols - 5 }, (_, ci) =>
          strCell(`${colLetter(ci + 5)}${r}`, centerText, '')
        ).join('') +
        `</row>`
    );
    r += 1;
  });

  pushBlank();

  // Section 2: Full Detailed Deleted Participants Table
  pushFullBanner(`السجل التفصيلي الكامل للمحذوفين (${sorted.length} مشترك — مرتّب من الأحدث)`);

  const detailHeaders = [
    '#',
    'الاسم الكامل',
    'رقم الموبايل',
    'كود الشير',
    'تصنيف النشاط قبل الحذف',
    'نوع الحذف',
    'تاريخ الحذف',
    'وقت الحذف',
    'تاريخ الاشتراك',
    'أيام البقاء',
    'أيام عدم التفاعل',
    'آخر نشاط',
    'النقاط وقت الحذف',
    'المهام المعتمدة',
    'البونص',
    'سبب الحذف بالتفصيل',
  ];
  rows.push(
    `<row r="${r}" ht="26" customHeight="1">${detailHeaders
      .map((h, i) => strCell(`${colLetter(i)}${r}`, 1, h))
      .join('')}</row>`
  );
  r += 1;

  if (sorted.length === 0) {
    rows.push(
      `<row r="${r}" ht="24" customHeight="1">` +
        strCell(`A${r}`, 7, '-') +
        strCell(`B${r}`, 7, 'لا يوجد مشتركين محذوفين حتى الآن — نسبة الاستمرار 100% 🎉') +
        detailHeaders
          .slice(2)
          .map((_, idx) => strCell(`${colLetter(idx + 2)}${r}`, 7, '-'))
          .join('') +
        `</row>`
    );
    r += 1;
  } else {
    sorted.forEach((rec, idx) => {
      const isOdd = idx % 2 === 0;
      const textCenter = isOdd ? 2 : 4;
      const textRight = isOdd ? 14 : 15;
      const numStyle = isOdd ? 3 : 5;
      const isAuto = rec.reason === 'auto_inactivity';
      const reasonBadge = isAuto ? 'حذف تلقائي (عدم تفاعل)' : 'حذف يدوي (الأدمن)';
      const reasonStyle = isAuto ? 9 : 8;
      const pts = Math.max(0, rec.totalApprovedPoints || 0);
      const tasks = Math.max(0, rec.approvedTasksCount || 0);
      const activityTier =
        pts >= 500 || tasks >= 5
          ? 'بدأ ثم توقف (مجهود عالٍ ⭐)'
          : tasks > 0 || pts > 0
            ? 'بدأ ثم توقف'
            : 'لم يبدأ أي مهمة';
      const activityStyle = pts >= 500 || tasks >= 5 ? 6 : tasks > 0 || pts > 0 ? 8 : 7;
      const createdLabel = rec.createdAt > 0 ? formatEpochDateAr(rec.createdAt) : '-';
      const daysStayed =
        rec.createdAt > 0 && rec.deletedAt >= rec.createdAt
          ? Math.max(0, Math.round((rec.deletedAt - rec.createdAt) / 86_400_000))
          : 0;
      const lastActLabel = rec.lastActivityDate ? rec.lastActivityDate : 'لم يسجل أي مهمة';
      const codeLabel = rec.referralCode ? `#${rec.referralCode}` : '-';

      rows.push(
        `<row r="${r}" ht="23" customHeight="1">` +
          numCell(`A${r}`, numStyle, idx + 1) +
          strCell(`B${r}`, textRight, sanitizeUserText(rec.fullName)) +
          strCell(`C${r}`, textCenter, sanitizeUserText(rec.phone || '-')) +
          strCell(`D${r}`, textCenter, codeLabel) +
          strCell(`E${r}`, activityStyle, activityTier) +
          strCell(`F${r}`, reasonStyle, reasonBadge) +
          strCell(`G${r}`, textCenter, formatEpochDateAr(rec.deletedAt)) +
          strCell(`H${r}`, textCenter, formatEpochTimeAr(rec.deletedAt)) +
          strCell(`I${r}`, textCenter, createdLabel) +
          numCell(`J${r}`, numStyle, daysStayed) +
          numCell(`K${r}`, numStyle, Math.max(0, rec.inactiveDays || 0)) +
          strCell(`L${r}`, textCenter, lastActLabel) +
          numCell(`M${r}`, numStyle, pts) +
          numCell(`N${r}`, numStyle, tasks) +
          numCell(`O${r}`, numStyle, rec.bonusPoints || 0) +
          strCell(`P${r}`, textRight, sanitizeUserText(rec.reasonText)) +
          `</row>`
      );
      r += 1;
    });

    rows.push(
      `<row r="${r}" ht="26" customHeight="1">` +
        strCell(`A${r}`, 13, '') +
        strCell(`B${r}`, 13, `الإجمالي: ${sorted.length} مشترك محذوف`) +
        strCell(`C${r}`, 13, '') +
        strCell(`D${r}`, 13, '') +
        strCell(`E${r}`, 13, `بدأوا: ${stats.startedThenStoppedCount} • لم يبدأوا: ${stats.neverStartedCount}`) +
        strCell(`F${r}`, 13, `تلقائي: ${stats.autoCount} • يدوي: ${stats.manualCount}`) +
        strCell(`G${r}`, 13, '') +
        strCell(`H${r}`, 13, '') +
        strCell(`I${r}`, 13, '') +
        numCell(`J${r}`, 13, stats.avgDaysStayed) +
        numCell(`K${r}`, 13, stats.avgInactiveDays) +
        strCell(`L${r}`, 13, 'الإجمالي / المتوسط') +
        numCell(`M${r}`, 13, stats.totalLostPoints) +
        numCell(`N${r}`, 13, stats.totalLostTasks) +
        numCell(`O${r}`, 13, stats.totalLostBonus) +
        strCell(`P${r}`, 13, `تاريخ التصدير: ${toIsoString(todayFastDate())}`) +
        `</row>`
    );
    r += 1;
  }

  return wrapWorksheetXml({
    rowsXml: rows,
    colWidths: [6, 30, 17, 13, 28, 22, 15, 13, 15, 13, 15, 18, 16, 15, 12, 38],
    totalRows: r - 1,
    tabSelected: false,
    freezeTopRow: false,
    enableAutoFilter: false,
  });
}

export const ExcelExporter = {
  buildFullAdminXlsxBytes(input: AdminExcelReportInput): Uint8Array {
    const encoder = new TextEncoder();
    const { effectiveInput, totalRegisteredBeforeFilter, excludedInactiveCount } =
      resolveEffectiveExcelInput(input);
    const ds = computeAdminDataset(
      effectiveInput,
      totalRegisteredBeforeFilter,
      excludedInactiveCount
    );
    const deletedUsers = resolveDeletedUsersList(input);

    const sheetXmls = [
      buildSummarySheetXml(effectiveInput, ds),
      buildLeaderboardSheetXml(effectiveInput, ds),
      buildDailyTrendSheetXml(ds),
      buildWeeklyTrendSheetXml(ds),
      buildTasksAnalyticsSheetXml(ds),
      buildFullFastChartSheetXml(ds),
      buildDeletedUsersSummaryAndListSheetXml(deletedUsers, totalRegisteredBeforeFilter),
    ];

    const entries: ZipEntry[] = [
      { name: '[Content_Types].xml', data: encoder.encode(buildContentTypesXml(sheetXmls.length, true)) },
      { name: '_rels/.rels', data: encoder.encode(ROOT_RELS_XML) },
      { name: 'xl/workbook.xml', data: encoder.encode(buildWorkbookXml(SHEET_NAMES)) },
      { name: 'xl/_rels/workbook.xml.rels', data: encoder.encode(buildWorkbookRelsXml(sheetXmls.length)) },
      { name: 'xl/styles.xml', data: encoder.encode(buildStylesXml()) },
      ...sheetXmls.map((xml, idx) => ({
        name: `xl/worksheets/sheet${idx + 1}.xml`,
        data: encoder.encode(xml),
      })),
      { name: 'xl/worksheets/_rels/sheet6.xml.rels', data: encoder.encode(SHEET_6_RELS_XML) },
      { name: 'xl/drawings/drawing1.xml', data: encoder.encode(DRAWING_1_XML) },
      { name: 'xl/drawings/_rels/drawing1.xml.rels', data: encoder.encode(DRAWING_1_RELS_XML) },
      { name: 'xl/charts/chart1.xml', data: encoder.encode(buildFullFastChartXml(ds)) },
    ];

    return buildZipBytes(entries);
  },

  buildParticipantXlsxBytes(input: ParticipantExcelReportInput): Uint8Array {
    const encoder = new TextEncoder();
    const sheetXmls = buildParticipantReportSheets(input);
    const entries: ZipEntry[] = [
      { name: '[Content_Types].xml', data: encoder.encode(buildContentTypesXml(sheetXmls.length, false)) },
      { name: '_rels/.rels', data: encoder.encode(ROOT_RELS_XML) },
      { name: 'xl/workbook.xml', data: encoder.encode(buildWorkbookXml(PARTICIPANT_SHEET_NAMES)) },
      { name: 'xl/_rels/workbook.xml.rels', data: encoder.encode(buildWorkbookRelsXml(sheetXmls.length)) },
      { name: 'xl/styles.xml', data: encoder.encode(buildStylesXml()) },
      ...sheetXmls.map((xml, idx) => ({
        name: `xl/worksheets/sheet${idx + 1}.xml`,
        data: encoder.encode(xml),
      })),
    ];
    return buildZipBytes(entries);
  },

  async exportAndShareParticipantExcel(input: ParticipantExcelReportInput): Promise<string> {
    const bytes = this.buildParticipantXlsxBytes(input);
    const copy = new Uint8Array(bytes.byteLength);
    copy.set(bytes);
    const mimeType = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';
    const blob = new Blob([copy.buffer], { type: mimeType });
    const todayIso = toIsoString(todayFastDate());
    const safeName = sanitizeExportFileName(input.entry.user.fullName);
    const fileName = `تقرير_${safeName}_${todayIso}.xlsx`;

    // Prefer native file share sheet on mobile browsers so admin can send straight to the participant
    if (
      typeof navigator !== 'undefined' &&
      typeof navigator.share === 'function' &&
      typeof File !== 'undefined'
    ) {
      try {
        const file = new File([blob], fileName, { type: mimeType });
        const canShareFiles =
          typeof navigator.canShare === 'function' ? navigator.canShare({ files: [file] }) : false;
        if (canShareFiles) {
          await navigator.share({
            files: [file],
            title: `تقرير مهام ${input.entry.user.fullName} — تحدي طريق المزود`,
            text: `سلام ونعمة يا ${input.entry.user.fullName} ✨\nمرفق تقرير مهامك الكامل في تحدي طريق المزود (مركزك #${input.entry.rank}${input.entry.isTied ? ' مكرر' : ''} برصيد ${input.entry.totalApprovedPoints} نقطة).`,
          });
          return `تم تجهيز ومشاركة ملف Excel لـ «${input.entry.user.fullName}» بنجاح ✅`;
        }
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') {
          return '';
        }
        // Fall through to standard file download on unsupported/blocked share
      }
    }

    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = fileName;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    return `تم تنزيل ملف Excel الكامل لـ «${input.entry.user.fullName}» (3 صفحات بكل المهام والتفاصيل) ✅`;
  },

  downloadFullAdminExcel(input: AdminExcelReportInput): string {
    const bytes = this.buildFullAdminXlsxBytes(input);
    const copy = new Uint8Array(bytes.byteLength);
    copy.set(bytes);
    const blob = new Blob([copy.buffer], {
      type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = input.excludeInactiveZeroPoints
      ? 'tariq_almazwad_active_only_report.xlsx'
      : 'tariq_almazwad_admin_report.xlsx';
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    return input.excludeInactiveZeroPoints
      ? 'تم تنزيل تقرير المتفاعلين فقط (7 صفحات شاملة صفحة المحذوفين ومؤشراتهم) بنجاح ✅'
      : 'تم تنزيل تقرير التقييم للإدارة (7 صفحات شاملة صفحة المحذوفين ومؤشراتهم + رسم بياني يومي) بنجاح ✅';
  },

  buildDeletedUsersXlsxBytes(records: DeletedUserRecord[]): Uint8Array {
    const sorted = [...records].sort((a, b) => b.deletedAt - a.deletedAt);
    const rows: string[] = [];
    const headers = [
      '#',
      'الاسم الكامل',
      'رقم الموبايل',
      'كود الشير',
      'نوع الحذف',
      'تاريخ الحذف',
      'وقت الحذف',
      'تاريخ الاشتراك',
      'أيام عدم التفاعل',
      'آخر نشاط',
      'النقاط وقت الحذف',
      'المهام المعتمدة',
      'البونص',
      'سبب الحذف بالتفصيل',
    ];
    rows.push(
      `<row r="1" ht="26" customHeight="1">${headers
        .map((h, i) => strCell(`${colLetter(i)}1`, 1, h))
        .join('')}</row>`
    );

    let autoCount = 0;
    let manualCount = 0;

    if (sorted.length === 0) {
      rows.push(
        `<row r="2" ht="24" customHeight="1">` +
          strCell('A2', 7, '-') +
          strCell('B2', 7, 'لا يوجد مشتركين محذوفين حتى الآن') +
          headers
            .slice(2)
            .map((_, idx) => strCell(`${colLetter(idx + 2)}2`, 7, '-'))
            .join('') +
          `</row>`
      );
    } else {
      sorted.forEach((rec, idx) => {
        const rowNum = idx + 2;
        const isOdd = idx % 2 === 0;
        const textCenter = isOdd ? 2 : 4;
        const textRight = isOdd ? 14 : 15;
        const numStyle = isOdd ? 3 : 5;
        const isAuto = rec.reason === 'auto_inactivity';
        if (isAuto) autoCount += 1;
        else manualCount += 1;
        const reasonBadge = isAuto ? 'حذف تلقائي (عدم تفاعل)' : 'حذف يدوي (الأدمن)';
        const reasonStyle = isAuto ? 9 : 8;
        const createdLabel = rec.createdAt > 0 ? formatEpochDateAr(rec.createdAt) : '-';
        const lastActLabel = rec.lastActivityDate ? rec.lastActivityDate : 'لم يسجل أي مهمة';
        const codeLabel = rec.referralCode ? `#${rec.referralCode}` : '-';

        rows.push(
          `<row r="${rowNum}" ht="23" customHeight="1">` +
            numCell(`A${rowNum}`, numStyle, idx + 1) +
            strCell(`B${rowNum}`, textRight, sanitizeUserText(rec.fullName)) +
            strCell(`C${rowNum}`, textCenter, sanitizeUserText(rec.phone || '-')) +
            strCell(`D${rowNum}`, textCenter, codeLabel) +
            strCell(`E${rowNum}`, reasonStyle, reasonBadge) +
            strCell(`F${rowNum}`, textCenter, formatEpochDateAr(rec.deletedAt)) +
            strCell(`G${rowNum}`, textCenter, formatEpochTimeAr(rec.deletedAt)) +
            strCell(`H${rowNum}`, textCenter, createdLabel) +
            numCell(`I${rowNum}`, numStyle, Math.max(0, rec.inactiveDays || 0)) +
            strCell(`J${rowNum}`, textCenter, lastActLabel) +
            numCell(`K${rowNum}`, numStyle, rec.totalApprovedPoints || 0) +
            numCell(`L${rowNum}`, numStyle, rec.approvedTasksCount || 0) +
            numCell(`M${rowNum}`, numStyle, rec.bonusPoints || 0) +
            strCell(`N${rowNum}`, textRight, sanitizeUserText(rec.reasonText)) +
            `</row>`
        );
      });

      const summaryRow = sorted.length + 2;
      rows.push(
        `<row r="${summaryRow}" ht="25" customHeight="1">` +
          strCell(`A${summaryRow}`, 13, '') +
          strCell(`B${summaryRow}`, 13, `الإجمالي: ${sorted.length} مشترك محذوف`) +
          strCell(`C${summaryRow}`, 13, '') +
          strCell(`D${summaryRow}`, 13, '') +
          strCell(`E${summaryRow}`, 13, `تلقائي: ${autoCount} • يدوي: ${manualCount}`) +
          strCell(`F${summaryRow}`, 13, '') +
          strCell(`G${summaryRow}`, 13, '') +
          strCell(`H${summaryRow}`, 13, '') +
          strCell(`I${summaryRow}`, 13, '') +
          strCell(`J${summaryRow}`, 13, '') +
          strCell(`K${summaryRow}`, 13, '') +
          strCell(`L${summaryRow}`, 13, '') +
          strCell(`M${summaryRow}`, 13, '') +
          strCell(`N${summaryRow}`, 13, `تاريخ التصدير: ${toIsoString(todayFastDate())}`) +
          `</row>`
      );
    }

    const sheetXml = wrapWorksheetXml({
      rowsXml: rows,
      colWidths: [6, 26, 17, 12, 22, 15, 13, 15, 15, 18, 16, 14, 12, 36],
      totalRows: Math.max(sorted.length + 2, 2),
      tabSelected: true,
      freezeTopRow: true,
      enableAutoFilter: true,
    });

    const encoder = new TextEncoder();
    const deletedSheetNames = ['سجل المحذوفين'];
    const entries: ZipEntry[] = [
      { name: '[Content_Types].xml', data: encoder.encode(buildContentTypesXml(1, false)) },
      { name: '_rels/.rels', data: encoder.encode(ROOT_RELS_XML) },
      { name: 'xl/workbook.xml', data: encoder.encode(buildWorkbookXml(deletedSheetNames)) },
      { name: 'xl/_rels/workbook.xml.rels', data: encoder.encode(buildWorkbookRelsXml(1)) },
      { name: 'xl/styles.xml', data: encoder.encode(buildStylesXml()) },
      { name: 'xl/worksheets/sheet1.xml', data: encoder.encode(sheetXml) },
    ];
    return buildZipBytes(entries);
  },

  downloadDeletedUsersExcel(records: DeletedUserRecord[]): string {
    const bytes = this.buildDeletedUsersXlsxBytes(records);
    const copy = new Uint8Array(bytes.byteLength);
    copy.set(bytes);
    const blob = new Blob([copy.buffer], {
      type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    });
    const todayIso = toIsoString(todayFastDate());
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `المحذوفين_تحدي_طريق_المزود_${todayIso}.xlsx`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    return `تم تنزيل سجل المحذوفين (${records.length} مشترك — Excel) بنجاح ✅`;
  },

  // Backward-compatible wrapper
  downloadLeaderboardExcel(entries: LeaderboardEntry[]): string {
    return this.downloadFullAdminExcel({
      leaderboard: entries,
      users: entries.map((e) => e.user),
      tasks: [],
      submissions: [],
      appConfig: null,
    });
  },
};
