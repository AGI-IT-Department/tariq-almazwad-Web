import {
  type AppConfig,
  type ChallengeTask,
  type FastDate,
  type LeaderboardEntry,
  type TaskFrequency,
  type TaskSubmission,
  type YouthUser,
  FREQUENCY_LABELS,
  STATUS_LABELS,
} from '../types';
import {
  FastCalendar,
  formatTimestampArabic,
  toIsoString,
  toShortArabicLabel,
  todayFastDate,
} from './fastCalendar';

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
}): string {
  const {
    rowsXml,
    colWidths,
    totalRows,
    tabSelected = false,
    freezeTopRow = true,
    enableAutoFilter = true,
    dataBar = null,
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
  <pageMargins left="0.5" right="0.5" top="0.75" bottom="0.75" header="0.3" footer="0.3"/>${extLstXml}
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
  userById: Map<string, YouthUser>;
  nonBonusSubmissions: TaskSubmission[];
  validSubmissions: TaskSubmission[];
  approvedNonBonus: TaskSubmission[];
  pendingNonBonus: TaskSubmission[];
  rejectedNonBonus: TaskSubmission[];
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
    currentPeriodAllPct: number;
    currentPeriodApprovedPct: number;
    committedCurrentCount: number;
    lateCurrentCount: number;
    allTimeApproved: number;
    allTimePending: number;
    allTimeRejected: number;
  }>;
  lateYouthRows: Array<{
    user: YouthUser;
    doneDaily: number;
    missingDaily: number;
    missingDailyTitles: string;
    doneWeekly: number;
    missingWeekly: number;
    missingWeeklyTitles: string;
    statusLabel: string;
    statusStyle: number;
  }>;
}

function computeAdminDataset(input: AdminExcelReportInput): ComputedAdminDataset {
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

  const taskById = new Map<string, ChallengeTask>();
  tasks.forEach((t) => taskById.set(t.id, t));
  const userById = new Map<string, YouthUser>();
  users.forEach((u) => userById.set(u.id, u));

  const nonBonusSubmissions = submissions.filter(
    (s) => !(s.periodKey || '').startsWith('BONUS_')
  );
  const approvedNonBonus = nonBonusSubmissions.filter((s) => s.status === 'approved');
  const pendingNonBonus = nonBonusSubmissions.filter((s) => s.status === 'pending');
  const rejectedNonBonus = nonBonusSubmissions.filter((s) => s.status === 'rejected');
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

    const allValidPct = Math.min(
      100,
      Math.round((validPairs.size / (safeUsersCount * safeDailyCount)) * 100)
    );
    const approvedPct = Math.min(
      100,
      Math.round((approvedPairs.size / (safeUsersCount * safeDailyCount)) * 100)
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

    weeklyTrendRows.push({
      key: weekKey,
      label: `الأسبوع ${w}`,
      weeklyAllPct: Math.min(
        100,
        Math.round((weeklyAll.size / (safeUsersCount * safeWeeklyCount)) * 100)
      ),
      weeklyApprovedPct: Math.min(
        100,
        Math.round((weeklyApproved.size / (safeUsersCount * safeWeeklyCount)) * 100)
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

  // 3) Per-Task Analytics + Tasks Configuration
  const perTaskRows = sortedTasks.map((task) => {
    const committedAll = new Set<string>();
    const committedApproved = new Set<string>();
    let allTimeApproved = 0;
    let allTimePending = 0;
    let allTimeRejected = 0;

    nonBonusSubmissions.forEach((s) => {
      if (s.taskId !== task.id) return;
      if (s.status === 'approved') allTimeApproved += 1;
      else if (s.status === 'pending') allTimePending += 1;
      else if (s.status === 'rejected') {
        allTimeRejected += 1;
        return;
      }

      const sIso = extractSubmissionIsoDate(s);
      let inCurrentPeriod = false;
      if (task.frequency === 'daily') {
        inCurrentPeriod = s.periodKey === dailyPeriodKey || sIso === todayIso;
      } else if (task.frequency === 'weekly') {
        inCurrentPeriod = s.periodKey === weeklyPeriodKey;
      } else {
        inCurrentPeriod =
          s.periodKey === oncePeriodKey ||
          s.periodKey === 'FAST_2026' ||
          s.periodKey === 'TRIAL_ONCE';
      }

      if (inCurrentPeriod) {
        committedAll.add(s.userId);
        if (s.status === 'approved') committedApproved.add(s.userId);
      }
    });

    return {
      task,
      currentPeriodAllPct: Math.min(100, Math.round((committedAll.size / safeUsersCount) * 100)),
      currentPeriodApprovedPct: Math.min(
        100,
        Math.round((committedApproved.size / safeUsersCount) * 100)
      ),
      committedCurrentCount: committedAll.size,
      lateCurrentCount: Math.max(users.length - committedAll.size, 0),
      allTimeApproved,
      allTimePending,
      allTimeRejected,
    };
  });

  // 4) Late Youth Follow-up Sheet
  const lateYouthRows = [...users]
    .sort((a, b) => a.fullName.localeCompare(b.fullName, 'ar'))
    .map((user) => {
      const doneDailySet = dailyDoneByUserToday.get(user.id) ?? new Set<string>();
      const doneWeeklySet = weeklyDoneByUserCurrent.get(user.id) ?? new Set<string>();

      const missingDailyList = activeDailyTasks.filter((t) => !doneDailySet.has(t.id));
      const missingWeeklyList = activeWeeklyTasks.filter((t) => !doneWeeklySet.has(t.id));

      const missingDaily = missingDailyList.length;
      const missingWeekly = missingWeeklyList.length;

      let statusLabel = 'ملتزم بالكامل ✓';
      let statusStyle = 6;
      if (missingDaily > 0 && missingWeekly > 0) {
        statusLabel = 'متأخر يومي + أسبوعي';
        statusStyle = 9;
      } else if (missingDaily > 0) {
        statusLabel = 'متأخر يومي';
        statusStyle = 8;
      } else if (missingWeekly > 0) {
        statusLabel = 'متأخر أسبوعي';
        statusStyle = 8;
      }

      return {
        user,
        doneDaily: doneDailySet.size,
        missingDaily,
        missingDailyTitles:
          missingDailyList.length > 0 ? missingDailyList.map((t) => t.title).join('، ') : 'لا يوجد ✓',
        doneWeekly: doneWeeklySet.size,
        missingWeekly,
        missingWeeklyTitles:
          missingWeeklyList.length > 0
            ? missingWeeklyList.map((t) => t.title).join('، ')
            : 'لا يوجد ✓',
        statusLabel,
        statusStyle,
      };
    });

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
    userById,
    nonBonusSubmissions,
    validSubmissions,
    approvedNonBonus,
    pendingNonBonus,
    rejectedNonBonus,
    dailyDoneByUserToday,
    weeklyDoneByUserCurrent,
    dailyTrendRows,
    weeklyTrendRows,
    perTaskRows,
    lateYouthRows,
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
  const lateDailyCount = ds.lateYouthRows.filter((row) => row.missingDaily > 0).length;
  const lateWeeklyCount = ds.lateYouthRows.filter((row) => row.missingWeekly > 0).length;

  // Section 1: Report Overview
  pushBanner('تقرير لوحة تحكم خدام تحدي «طريق المزود» — صوم الميلاد المجيد');
  pushColHeaders('البيان', 'القيمة', 'تفاصيل إضافية', 'حالة النظام');

  const metaRows: Array<[string, string, string, string, number]> = [
    [
      'تاريخ استخراج التقرير',
      formatFastDateDisplay(ds.today),
      toShortArabicLabel(ds.today),
      ds.isTrialNow ? 'الوضع التجريبي' : 'الوضع الرسمي',
      ds.isTrialNow ? 8 : 6,
    ],
    [
      'اليوم الحالي في التحدي',
      ds.isTrialNow
        ? 'قبل البداية (تجريبي)'
        : `اليوم ${FastCalendar.currentFastDayIndex(ds.today)} من ${FastCalendar.FAST_DAYS_COUNT}`,
      `الأسبوع ${ds.currentWeek} من ${FastCalendar.TOTAL_WEEKS}`,
      `متبقي ${FastCalendar.daysRemainingToFeast(ds.today)} يوم للعيد`,
      6,
    ],
    [
      'المسابقة الأسبوعية المفعلة',
      sanitizeUserText(appConfig?.weeklyQuizTitle || `الأسبوع ${ds.currentWeek}`),
      `الأسابيع المفتوحة: ${(appConfig?.enabledQuizWeeks || [ds.currentWeek]).join('، ')}`,
      `المهام المفعّلة: ${ds.activeTasks.length}`,
      2,
    ],
    [
      'آخر تذكير أُرسل من الأدمن',
      appConfig?.adminReminder
        ? formatTimestampArabic(appConfig.adminReminder.sentAt)
        : 'لم يُرسل تذكير بعد',
      appConfig?.adminReminder
        ? `أُرسل إلى ${appConfig.adminReminder.targetUserIds.length} شاب`
        : '-',
      appConfig?.adminReminder ? sanitizeUserText(appConfig.adminReminder.title) : '-',
      7,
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
  pushBanner('المؤشرات الرئيسية لصفحة الإدارة (KPIs)');
  pushColHeaders('المؤشر', 'العدد / القيمة', 'النسبة المئوية', 'ملاحظات وتفاصيل');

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
      note: `منهم ${users.filter((u) => (u.phone || '').trim().length >= 8).length} لديهم رقم هاتف مسجل`,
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
      note: `تفاعل ${todayRow?.activeYouth ?? 0} من ${users.length} شاب اليوم (المعتمد فقط: ${todayRow?.approvedPct ?? 0}%)`,
    },
    {
      label: ds.isTrialNow ? 'الالتزام الأسبوعي (تجريبي)' : `الالتزام الأسبوعي (الأسبوع ${ds.currentWeek})`,
      valueNum: currentWeekRow?.weeklyCompleted ?? 0,
      pct: currentWeekRow?.weeklyAllPct ?? 0,
      note: `من ${ds.activeWeeklyTasks.length} مهام أسبوعية مفعّلة (المعتمد فقط: ${currentWeekRow?.weeklyApprovedPct ?? 0}%)`,
    },
    {
      label: 'المهام المعتمدة (مقبولة)',
      valueNum: ds.approvedNonBonus.length,
      pct:
        ds.nonBonusSubmissions.length > 0
          ? Math.round((ds.approvedNonBonus.length / ds.nonBonusSubmissions.length) * 100)
          : 0,
      note: 'من إجمالي طلبات المهام المرسلة',
    },
    {
      label: 'طلبات الاعتماد المعلقة حالياً',
      valueNum: ds.pendingNonBonus.length,
      pct:
        ds.nonBonusSubmissions.length > 0
          ? Math.round((ds.pendingNonBonus.length / ds.nonBonusSubmissions.length) * 100)
          : 0,
      note: 'بانتظار مراجعة واعتماد خدام التحدي',
    },
    {
      label: 'المهام المرفوضة',
      valueNum: ds.rejectedNonBonus.length,
      pct:
        ds.nonBonusSubmissions.length > 0
          ? Math.round((ds.rejectedNonBonus.length / ds.nonBonusSubmissions.length) * 100)
          : 0,
      note: 'مشاركات تم رفضها من الإدارة',
    },
    {
      label: 'إجمالي النقاط المعتمدة لجميع الشباب',
      valueNum: totalApprovedPointsAll,
      note: `متوسط ${avgPointsPerYouth} نقطة لكل شاب • منها ${totalBonusPointsAll} نقطة بونص يدوي`,
    },
    {
      label: 'المؤهلون لجوائز عيد الميلاد',
      valueNum: prizeEligibleCount,
      pct: Math.min(100, Math.round((prizeEligibleCount / safeUsersCount) * 100)),
      note: topLeader
        ? `المركز الأول حالياً: ${sanitizeUserText(topLeader.user.fullName)} (${topLeader.totalApprovedPoints} نقطة)`
        : 'أفضل 10 مراكز برصيد نقاط أكبر من صفر',
    },
    {
      label: 'الشباب المتأخرون عن مهام اليوم',
      valueNum: lateDailyCount,
      pct: Math.min(100, Math.round((lateDailyCount / safeUsersCount) * 100)),
      note: `المتأخرون عن مهام الأسبوع الحالي: ${lateWeeklyCount} شاب`,
    },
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
    rowsXml.push(`<row r="${r}" ht="25" customHeight="1">${cells}</row>`);
    r += 1;
  });

  pushBlank();

  // Section 3: Frequency Distribution (Analytics Chart 4)
  pushBanner('توزيع الممارسات الروحية حسب التكرار (المعتمد + قيد المراجعة)');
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
    colWidths: [34, 24, 22, 46],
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
  const { leaderboard, submissions } = input;
  const headers = [
    'الترتيب',
    'الاسم بالكامل',
    'رقم الهاتف',
    'إجمالي النقاط المعتمدة',
    'نقاط المهام المعتمدة',
    'نقاط البونص اليدوية',
    'نقاط قيد المراجعة',
    'المهام المعتمدة',
    'المهام المعلقة',
    'المهام المرفوضة',
    'التزام اليوم %',
    'التزام الأسبوع %',
    'حالة المتابعة اليوم',
    'الأهلية للجائزة',
  ];

  const rejectedByUser = new Map<string, number>();
  submissions.forEach((s) => {
    if (s.status === 'rejected' && !(s.periodKey || '').startsWith('BONUS_')) {
      rejectedByUser.set(s.userId, (rejectedByUser.get(s.userId) ?? 0) + 1);
    }
  });

  const rowsXml: string[] = [buildHeaderRow(headers)];
  const totalDaily = Math.max(ds.activeDailyTasks.length, 1);
  const totalWeekly = Math.max(ds.activeWeeklyTasks.length, 1);

  if (leaderboard.length === 0) {
    rowsXml.push(buildEmptyNoticeRow(headers.length, 'لا يوجد مشاركون مسجلون بعد'));
  } else {
    leaderboard.forEach((item, idx) => {
      const rowNum = idx + 2;
      const isOdd = idx % 2 === 0;
      const textStyle = isOdd ? 2 : 4;
      const textRight = isOdd ? 14 : 15;
      const numStyle = isOdd ? 3 : 5;
      const pctStyle = isOdd ? 11 : 12;

      const doneDaily = ds.dailyDoneByUserToday.get(item.user.id)?.size ?? 0;
      const doneWeekly = ds.weeklyDoneByUserCurrent.get(item.user.id)?.size ?? 0;
      const dailyPct = Math.min(100, Math.round((doneDaily / totalDaily) * 100));
      const weeklyPct = Math.min(100, Math.round((doneWeekly / totalWeekly) * 100));
      const missingDaily = Math.max(ds.activeDailyTasks.length - doneDaily, 0);

      let todayFollowUp = 'مكتمل اليوم ✓';
      let todayFollowStyle = 6;
      if (doneDaily === 0 && ds.activeDailyTasks.length > 0) {
        todayFollowUp = 'لم يرسل اليوم';
        todayFollowStyle = 9;
      } else if (missingDaily > 0) {
        todayFollowUp = `ناقص ${missingDaily} مهام`;
        todayFollowStyle = 8;
      }

      const isEligible =
        item.rank >= 1 &&
        item.rank <= FastCalendar.TOP_PRIZE_RANKS &&
        item.totalApprovedPoints > 0;
      const prizeLabel = isEligible ? 'مؤهل للجائزة' : 'مشارك';
      const prizeStyle = isEligible ? 6 : 7;

      const cells = [
        numCell(`A${rowNum}`, numStyle, item.rank),
        strCell(`B${rowNum}`, textRight, sanitizeUserText(item.user.fullName)),
        strCell(`C${rowNum}`, textStyle, sanitizeUserText(item.user.phone)),
        numCell(`D${rowNum}`, numStyle, item.totalApprovedPoints),
        numCell(`E${rowNum}`, numStyle, item.approvedTaskPoints),
        numCell(`F${rowNum}`, numStyle, item.user.bonusPoints),
        numCell(`G${rowNum}`, numStyle, item.pendingPoints),
        numCell(`H${rowNum}`, numStyle, item.approvedTasksCount),
        numCell(`I${rowNum}`, numStyle, item.pendingTasksCount),
        numCell(`J${rowNum}`, numStyle, rejectedByUser.get(item.user.id) ?? 0),
        pctCell(`K${rowNum}`, pctStyle, dailyPct),
        pctCell(`L${rowNum}`, pctStyle, weeklyPct),
        strCell(`M${rowNum}`, todayFollowStyle, todayFollowUp),
        strCell(`N${rowNum}`, prizeStyle, prizeLabel),
      ].join('');

      rowsXml.push(`<row r="${rowNum}" ht="24" customHeight="1">${cells}</row>`);
    });
  }

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [10, 26, 18, 22, 20, 18, 18, 16, 15, 15, 16, 16, 18, 17],
    totalRows: Math.max(leaderboard.length + 1, 2),
    dataBar:
      leaderboard.length > 0
        ? {
            colLetter: 'D',
            startRow: 2,
            endRow: leaderboard.length + 1,
            guid: 'A1B2C3D4-5678-4A9B-8C7D-202611300002',
            colorArgb: 'FF638EC6',
          }
        : null,
  });
}

/* ==================== Sheet 3: طلبات الاعتماد المعلقة ==================== */
function buildPendingApprovalsSheetXml(ds: ComputedAdminDataset): string {
  const headers = [
    '#',
    'اسم الشاب',
    'رقم الهاتف',
    'المهمة الروحية',
    'التكرار',
    'النقاط',
    'الفترة',
    'تاريخ الإرسال',
    'وقت الإرسال',
    'ملاحظة الشاب',
    'إجمالي المعلق للشاب',
  ];

  const pendingSorted = [...ds.pendingNonBonus].sort((a, b) => b.submittedAt - a.submittedAt);
  const pendingCountByUser = new Map<string, number>();
  pendingSorted.forEach((s) => {
    pendingCountByUser.set(s.userId, (pendingCountByUser.get(s.userId) ?? 0) + 1);
  });

  const rowsXml: string[] = [buildHeaderRow(headers)];
  if (pendingSorted.length === 0) {
    rowsXml.push(
      buildEmptyNoticeRow(headers.length, 'لا توجد طلبات اعتماد معلقة حالياً — كل المشاركات تمت مراجعتها ✓')
    );
  } else {
    pendingSorted.forEach((sub, idx) => {
      const rowNum = idx + 2;
      const isOdd = idx % 2 === 0;
      const textStyle = isOdd ? 2 : 4;
      const textRight = isOdd ? 14 : 15;
      const numStyle = isOdd ? 3 : 5;
      const user = ds.userById.get(sub.userId);
      const freq = inferFrequency(sub, ds.taskById);

      const cells = [
        numCell(`A${rowNum}`, numStyle, idx + 1),
        strCell(`B${rowNum}`, textRight, sanitizeUserText(user?.fullName || sub.userName)),
        strCell(`C${rowNum}`, textStyle, sanitizeUserText(user?.phone || '')),
        strCell(`D${rowNum}`, textRight, sanitizeUserText(sub.taskTitle)),
        strCell(`E${rowNum}`, textStyle, FREQUENCY_LABELS[freq]),
        numCell(`F${rowNum}`, numStyle, sub.points),
        strCell(`G${rowNum}`, textStyle, sanitizeUserText(sub.periodKey)),
        strCell(`H${rowNum}`, textStyle, sanitizeUserText(extractSubmissionIsoDate(sub))),
        strCell(`I${rowNum}`, textStyle, formatTimestampArabic(sub.submittedAt)),
        strCell(`J${rowNum}`, textRight, sanitizeUserText(sub.note)),
        numCell(`K${rowNum}`, 8, pendingCountByUser.get(sub.userId) ?? 1),
      ].join('');
      rowsXml.push(`<row r="${rowNum}" ht="24" customHeight="1">${cells}</row>`);
    });
  }

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [8, 25, 18, 30, 15, 12, 16, 15, 22, 28, 18],
    totalRows: Math.max(pendingSorted.length + 1, 2),
  });
}

/* ==================== Sheet 4: تطور الالتزام اليومي ==================== */
function buildDailyTrendSheetXml(ds: ComputedAdminDataset): string {
  const headers = [
    'التاريخ',
    'اليوم',
    'الالتزام اليومي (الكل) %',
    'الالتزام اليومي (المعتمد) %',
    'مشاركة الشباب %',
    'الشباب المتفاعلون',
    'الشباب غير المتفاعلين',
    'المهام المنجزة (الكل)',
    'المهام المعتمدة',
    'المهام المعلقة',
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
      pctCell(`D${rowNum}`, pctStyle, row.approvedPct),
      pctCell(`E${rowNum}`, pctStyle, row.userParticipationPct),
      numCell(`F${rowNum}`, numStyle, row.activeYouth),
      numCell(`G${rowNum}`, numStyle, row.inactiveYouth),
      numCell(`H${rowNum}`, numStyle, row.completedAllValid),
      numCell(`I${rowNum}`, numStyle, row.completedApproved),
      numCell(`J${rowNum}`, numStyle, row.completedPending),
    ].join('');
    rowsXml.push(`<row r="${rowNum}" ht="24" customHeight="1">${cells}</row>`);
  });

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [15, 16, 22, 23, 18, 18, 20, 20, 17, 16],
    totalRows: Math.max(ds.dailyTrendRows.length + 1, 2),
    dataBar:
      ds.dailyTrendRows.length > 0
        ? {
            colLetter: 'C',
            startRow: 2,
            endRow: ds.dailyTrendRows.length + 1,
            guid: 'A1B2C3D4-5678-4A9B-8C7D-202611300004',
            colorArgb: 'FF1E7A4D',
          }
        : null,
  });
}

/* ==================== Sheet 5: مقارنة الأسابيع ==================== */
function buildWeeklyTrendSheetXml(ds: ComputedAdminDataset): string {
  const headers = [
    'الأسبوع',
    'المهام الأسبوعية (الكل) %',
    'المهام الأسبوعية (المعتمد) %',
    'متوسط الالتزام اليومي %',
    'المهام الأسبوعية المنجزة',
    'المهام اليومية المنجزة',
    'الشباب المتفاعلون',
    'نسبة تفاعل الشباب %',
    'النقاط المعتمدة بالأسبوع',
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
      pctCell(`C${rowNum}`, pctStyle, row.weeklyApprovedPct),
      pctCell(`D${rowNum}`, pctStyle, row.dailyAvgPct),
      numCell(`E${rowNum}`, numStyle, row.weeklyCompleted),
      numCell(`F${rowNum}`, numStyle, row.dailyCompleted),
      numCell(`G${rowNum}`, numStyle, row.activeYouth),
      pctCell(`H${rowNum}`, pctStyle, row.activeYouthPct),
      numCell(`I${rowNum}`, numStyle, row.approvedPointsInWeek),
    ].join('');
    rowsXml.push(`<row r="${rowNum}" ht="24" customHeight="1">${cells}</row>`);
  });

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [18, 24, 24, 22, 22, 20, 18, 20, 22],
    totalRows: Math.max(ds.weeklyTrendRows.length + 1, 2),
    dataBar:
      ds.weeklyTrendRows.length > 0
        ? {
            colLetter: 'B',
            startRow: 2,
            endRow: ds.weeklyTrendRows.length + 1,
            guid: 'A1B2C3D4-5678-4A9B-8C7D-202611300005',
            colorArgb: 'FFC89D4C',
          }
        : null,
  });
}

/* ==================== Sheet 6: الالتزام بكل مهمة ==================== */
function buildTasksAnalyticsSheetXml(ds: ComputedAdminDataset): string {
  const headers = [
    'الترتيب',
    'اسم المهمة الروحية',
    'التكرار',
    'النقاط',
    'الحالة',
    'التزام الفترة الحالية (الكل) %',
    'التزام الفترة الحالية (المعتمد) %',
    'الملتزمون حالياً',
    'المتأخرون حالياً',
    'إجمالي المعتمد (منذ البداية)',
    'إجمالي المعلق',
    'إجمالي المرفوض',
    'وصف المهمة',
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

      const cells = [
        numCell(`A${rowNum}`, numStyle, row.task.sortOrder),
        strCell(`B${rowNum}`, textRight, sanitizeUserText(row.task.title)),
        strCell(`C${rowNum}`, textStyle, FREQUENCY_LABELS[row.task.frequency]),
        numCell(`D${rowNum}`, numStyle, row.task.points),
        strCell(`E${rowNum}`, row.task.isActive ? 6 : 7, row.task.isActive ? 'مفعّلة' : 'موقوفة'),
        pctCell(`F${rowNum}`, pctStyle, row.currentPeriodAllPct),
        pctCell(`G${rowNum}`, pctStyle, row.currentPeriodApprovedPct),
        numCell(`H${rowNum}`, numStyle, row.committedCurrentCount),
        numCell(`I${rowNum}`, numStyle, row.lateCurrentCount),
        numCell(`J${rowNum}`, numStyle, row.allTimeApproved),
        numCell(`K${rowNum}`, numStyle, row.allTimePending),
        numCell(`L${rowNum}`, numStyle, row.allTimeRejected),
        strCell(`M${rowNum}`, textRight, sanitizeUserText(row.task.description)),
      ].join('');
      rowsXml.push(`<row r="${rowNum}" ht="26" customHeight="1">${cells}</row>`);
    });
  }

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [10, 30, 16, 11, 12, 24, 24, 16, 16, 22, 15, 15, 40],
    totalRows: Math.max(ds.perTaskRows.length + 1, 2),
    dataBar:
      ds.perTaskRows.length > 0
        ? {
            colLetter: 'F',
            startRow: 2,
            endRow: ds.perTaskRows.length + 1,
            guid: 'A1B2C3D4-5678-4A9B-8C7D-202611300006',
            colorArgb: 'FF13313D',
          }
        : null,
  });
}

/* ==================== Sheet 7: المتأخرون والتذكير ==================== */
function buildLateYouthSheetXml(ds: ComputedAdminDataset): string {
  const headers = [
    'الاسم بالكامل',
    'رقم الهاتف',
    'المنجز اليوم',
    'الناقص اليوم',
    'المهام اليومية الناقصة',
    'المنجز هذا الأسبوع',
    'الناقص هذا الأسبوع',
    'المهام الأسبوعية الناقصة',
    'حالة المتابعة',
  ];

  const rowsXml: string[] = [buildHeaderRow(headers)];
  if (ds.lateYouthRows.length === 0) {
    rowsXml.push(buildEmptyNoticeRow(headers.length, 'لا يوجد مشتركين مسجلين بعد'));
  } else {
    ds.lateYouthRows.forEach((row, idx) => {
      const rowNum = idx + 2;
      const isOdd = idx % 2 === 0;
      const textStyle = isOdd ? 2 : 4;
      const textRight = isOdd ? 14 : 15;
      const numStyle = isOdd ? 3 : 5;

      const cells = [
        strCell(`A${rowNum}`, textRight, sanitizeUserText(row.user.fullName)),
        strCell(`B${rowNum}`, textStyle, sanitizeUserText(row.user.phone)),
        numCell(`C${rowNum}`, numStyle, row.doneDaily),
        numCell(`D${rowNum}`, row.missingDaily > 0 ? 9 : numStyle, row.missingDaily),
        strCell(`E${rowNum}`, textRight, sanitizeUserText(row.missingDailyTitles)),
        numCell(`F${rowNum}`, numStyle, row.doneWeekly),
        numCell(`G${rowNum}`, row.missingWeekly > 0 ? 8 : numStyle, row.missingWeekly),
        strCell(`H${rowNum}`, textRight, sanitizeUserText(row.missingWeeklyTitles)),
        strCell(`I${rowNum}`, row.statusStyle, row.statusLabel),
      ].join('');
      rowsXml.push(`<row r="${rowNum}" ht="26" customHeight="1">${cells}</row>`);
    });
  }

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [26, 18, 14, 14, 38, 18, 18, 38, 22],
    totalRows: Math.max(ds.lateYouthRows.length + 1, 2),
  });
}

/* ==================== Sheet 8: سجل المشاركات الكامل ==================== */
function buildAllSubmissionsSheetXml(
  input: AdminExcelReportInput,
  ds: ComputedAdminDataset
): string {
  const headers = [
    'التاريخ',
    'وقت الإرسال',
    'اسم الشاب',
    'رقم الهاتف',
    'المهمة / البيان',
    'التصنيف',
    'الفترة',
    'النقاط',
    'الحالة',
    'ملاحظة الشاب',
    'ملاحظة الخادم',
  ];

  const sorted = [...input.submissions].sort((a, b) => b.submittedAt - a.submittedAt);
  const rowsXml: string[] = [buildHeaderRow(headers)];

  if (sorted.length === 0) {
    rowsXml.push(buildEmptyNoticeRow(headers.length, 'لا توجد مشاركات مسجلة حتى الآن'));
  } else {
    sorted.forEach((sub, idx) => {
      const rowNum = idx + 2;
      const isOdd = idx % 2 === 0;
      const textStyle = isOdd ? 2 : 4;
      const textRight = isOdd ? 14 : 15;
      const numStyle = isOdd ? 3 : 5;
      const user = ds.userById.get(sub.userId);
      const isBonus = (sub.periodKey || '').startsWith('BONUS_');
      const freqLabel = isBonus ? 'بونص / خصم يدوي' : FREQUENCY_LABELS[inferFrequency(sub, ds.taskById)];
      const statusStyle = sub.status === 'approved' ? 6 : sub.status === 'pending' ? 8 : 9;

      const cells = [
        strCell(`A${rowNum}`, textStyle, sanitizeUserText(extractSubmissionIsoDate(sub))),
        strCell(`B${rowNum}`, textStyle, formatTimestampArabic(sub.submittedAt)),
        strCell(`C${rowNum}`, textRight, sanitizeUserText(user?.fullName || sub.userName)),
        strCell(`D${rowNum}`, textStyle, sanitizeUserText(user?.phone || '')),
        strCell(`E${rowNum}`, textRight, sanitizeUserText(sub.taskTitle)),
        strCell(`F${rowNum}`, textStyle, freqLabel),
        strCell(`G${rowNum}`, textStyle, sanitizeUserText(sub.periodKey)),
        numCell(`H${rowNum}`, numStyle, sub.points),
        strCell(`I${rowNum}`, statusStyle, STATUS_LABELS[sub.status] ?? sub.status),
        strCell(`J${rowNum}`, textRight, sanitizeUserText(sub.note)),
        strCell(`K${rowNum}`, textRight, sanitizeUserText(sub.adminNote)),
      ].join('');
      rowsXml.push(`<row r="${rowNum}" ht="24" customHeight="1">${cells}</row>`);
    });
  }

  return wrapWorksheetXml({
    rowsXml,
    colWidths: [14, 22, 25, 18, 30, 17, 16, 11, 15, 28, 28],
    totalRows: Math.max(sorted.length + 1, 2),
  });
}

const SHEET_NAMES = [
  'الملخص والمؤشرات',
  'لوحة الأبطال',
  'طلبات الاعتماد المعلقة',
  'تطور الالتزام اليومي',
  'مقارنة الأسابيع',
  'الالتزام بكل مهمة',
  'المتأخرون والتذكير',
  'سجل المشاركات الكامل',
];

function buildContentTypesXml(sheetCount: number): string {
  const sheetOverrides = Array.from({ length: sheetCount }, (_, i) =>
    `  <Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>`
  ).join('\n');
  return `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
${sheetOverrides}
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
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

export const ExcelExporter = {
  buildFullAdminXlsxBytes(input: AdminExcelReportInput): Uint8Array {
    const encoder = new TextEncoder();
    const ds = computeAdminDataset(input);

    const sheetXmls = [
      buildSummarySheetXml(input, ds),
      buildLeaderboardSheetXml(input, ds),
      buildPendingApprovalsSheetXml(ds),
      buildDailyTrendSheetXml(ds),
      buildWeeklyTrendSheetXml(ds),
      buildTasksAnalyticsSheetXml(ds),
      buildLateYouthSheetXml(ds),
      buildAllSubmissionsSheetXml(input, ds),
    ];

    const entries: ZipEntry[] = [
      { name: '[Content_Types].xml', data: encoder.encode(buildContentTypesXml(sheetXmls.length)) },
      { name: '_rels/.rels', data: encoder.encode(ROOT_RELS_XML) },
      { name: 'xl/workbook.xml', data: encoder.encode(buildWorkbookXml(SHEET_NAMES)) },
      { name: 'xl/_rels/workbook.xml.rels', data: encoder.encode(buildWorkbookRelsXml(sheetXmls.length)) },
      { name: 'xl/styles.xml', data: encoder.encode(buildStylesXml()) },
      ...sheetXmls.map((xml, idx) => ({
        name: `xl/worksheets/sheet${idx + 1}.xml`,
        data: encoder.encode(xml),
      })),
    ];

    return buildZipBytes(entries);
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
    link.download = 'tariq_almazwad_admin_report.xlsx';
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    return 'تم تنزيل التقرير الشامل للإدارة (8 صفحات Excel منسّقة) بنجاح ✅';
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
