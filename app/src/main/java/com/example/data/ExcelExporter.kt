package com.example.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class AdminExcelReportInput(
    val leaderboard: List<LeaderboardEntry>,
    val users: List<YouthUser>,
    val tasks: List<ChallengeTask>,
    val submissions: List<TaskSubmission>,
    val appConfig: AppConfigEntity? = null,
    val lastReminder: OfficialReadingPlan.AdminReminderBroadcast? = null
)

object ExcelExporter {

    private val sheetNames = listOf(
        "الملخص والمؤشرات",
        "لوحة الأبطال",
        "طلبات الاعتماد المعلقة",
        "تطور الالتزام اليومي",
        "مقارنة الأسابيع",
        "الالتزام بكل مهمة",
        "المتأخرون والتذكير",
        "سجل المشاركات الكامل"
    )

    private fun escapeXml(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            val code = ch.code
            if (code in 0x00..0x08 || code == 0x0B || code == 0x0C || code in 0x0E..0x1F) continue
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun sanitizeUserText(raw: String?): String {
        val cleaned = (raw ?: "").replace("\r", " ").replace("\n", " ").trim()
        if (cleaned.isEmpty()) return "-"
        return if (cleaned != "-" && cleaned[0] in listOf('=', '+', '-', '@')) "'$cleaned" else cleaned
    }

    private fun colLetter(colIdx0: Int): String {
        var n = colIdx0 + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun strCell(ref: String, styleIdx: Int, value: String): String =
        """<c r="$ref" s="$styleIdx" t="inlineStr"><is><t xml:space="preserve">${escapeXml(value)}</t></is></c>"""

    private fun numCell(ref: String, styleIdx: Int, value: Int): String =
        """<c r="$ref" s="$styleIdx" t="n"><v>$value</v></c>"""

    private fun pctCell(ref: String, styleIdx: Int, pct0to100: Int): String {
        val safe = pct0to100.coerceIn(0, 100)
        val decimal = safe / 100.0
        val formatted = String.format(Locale.US, "%.3f", decimal).trimEnd('0').trimEnd('.')
        return """<c r="$ref" s="$styleIdx" t="n"><v>$formatted</v></c>"""
    }

    private fun formatTimestampArabic(timestampMillis: Long): String {
        return runCatching {
            val sdf = SimpleDateFormat("dd/MM/yyyy • hh:mm a", Locale("ar"))
            sdf.format(Date(timestampMillis))
        }.getOrElse { "-" }
    }

    private fun parseIsoDate(iso: String): FastDate? {
        val parts = iso.trim().split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        return FastDate(y, m, d)
    }

    private fun extractSubmissionIsoDate(sub: TaskSubmission): String {
        val raw = sub.submissionDate.trim()
        if (raw.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return raw
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(sub.submittedAt))
        }.getOrElse { FastDate.today().toIsoString() }
    }

    private fun inferFrequency(sub: TaskSubmission, taskById: Map<String, ChallengeTask>): TaskFrequency {
        val task = taskById[sub.taskId]
        if (task != null) return TaskFrequency.fromKey(task.frequency)
        val pk = sub.periodKey.uppercase(Locale.US)
        if (pk.startsWith("WEEK_") || pk.startsWith("TRIAL_WEEK")) return TaskFrequency.WEEKLY
        if (pk == "FAST_2026" || pk.startsWith("TRIAL_ONCE")) return TaskFrequency.ONCE
        return TaskFrequency.DAILY
    }

    private fun buildStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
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
</styleSheet>"""

    private data class DataBarSpec(
        val colLetter: String,
        val startRow: Int,
        val endRow: Int,
        val guid: String,
        val colorArgb: String
    )

    private fun wrapWorksheetXml(
        rowsXml: List<String>,
        colWidths: List<Int>,
        totalRows: Int,
        tabSelected: Boolean = false,
        freezeTopRow: Boolean = true,
        enableAutoFilter: Boolean = true,
        dataBar: DataBarSpec? = null
    ): String {
        val lastCol = colLetter(max(colWidths.size - 1, 0))
        val safeLastRow = max(totalRows, 1)
        val colsXml = colWidths.mapIndexed { idx, w ->
            """<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>"""
        }.joinToString("\n    ")

        val paneXml = if (freezeTopRow) {
            """
      <pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/>"""
        } else ""

        val autoFilterXml = if (enableAutoFilter && safeLastRow >= 2) {
            """
  <autoFilter ref="A1:$lastCol$safeLastRow"/>"""
        } else ""

        var cfXml = ""
        var extLstXml = ""
        if (dataBar != null && dataBar.endRow >= dataBar.startRow) {
            val range = "${dataBar.colLetter}${dataBar.startRow}:${dataBar.colLetter}${dataBar.endRow}"
            cfXml = """
  <conditionalFormatting sqref="$range">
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
  </conditionalFormatting>"""
            extLstXml = """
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
          <xm:sqref>$range</xm:sqref>
        </x14:conditionalFormatting>
      </x14:conditionalFormattings>
    </ext>
  </extLst>"""
        }

        val tabSelAttr = if (tabSelected) """ tabSelected="1"""" else ""
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:mc="http://schemas.openxmlformats.org/markup-compatibility/2006" mc:Ignorable="x14ac" xmlns:x14ac="http://schemas.microsoft.com/office/spreadsheetml/2009/9/ac">
  <dimension ref="A1:$lastCol$safeLastRow"/>
  <sheetViews>
    <sheetView$tabSelAttr rightToLeft="1" workbookViewId="0">$paneXml
    </sheetView>
  </sheetViews>
  <sheetFormatPr defaultRowHeight="24"/>
  <cols>
    $colsXml
  </cols>
  <sheetData>
    ${rowsXml.joinToString("\n    ")}
  </sheetData>$autoFilterXml$cfXml
  <pageMargins left="0.5" right="0.5" top="0.75" bottom="0.75" header="0.3" footer="0.3"/>$extLstXml
</worksheet>"""
    }

    private fun buildHeaderRow(headers: List<String>): String {
        val cells = headers.mapIndexed { idx, title ->
            strCell("${colLetter(idx)}1", 1, title)
        }.joinToString("")
        return """<row r="1" ht="34" customHeight="1">$cells</row>"""
    }

    private fun buildEmptyNoticeRow(colCount: Int, message: String): String {
        val cells = (0 until colCount).joinToString("") { idx ->
            strCell("${colLetter(idx)}2", 7, if (idx == 0) message else "")
        }
        return """<row r="2" ht="26" customHeight="1">$cells</row>"""
    }

    private data class DailyTrendRow(
        val iso: String,
        val label: String,
        val allValidPct: Int,
        val approvedPct: Int,
        val userParticipationPct: Int,
        val activeYouth: Int,
        val inactiveYouth: Int,
        val completedAllValid: Int,
        val completedApproved: Int,
        val completedPending: Int
    )

    private data class WeeklyTrendRow(
        val key: String,
        val label: String,
        val weeklyAllPct: Int,
        val weeklyApprovedPct: Int,
        val dailyAvgPct: Int,
        val weeklyCompleted: Int,
        val dailyCompleted: Int,
        val activeYouth: Int,
        val activeYouthPct: Int,
        val approvedPointsInWeek: Int
    )

    private data class PerTaskRow(
        val task: ChallengeTask,
        val currentPeriodAllPct: Int,
        val currentPeriodApprovedPct: Int,
        val committedCurrentCount: Int,
        val lateCurrentCount: Int,
        val allTimeApproved: Int,
        val allTimePending: Int,
        val allTimeRejected: Int
    )

    private data class LateYouthRow(
        val user: YouthUser,
        val doneDaily: Int,
        val missingDaily: Int,
        val missingDailyTitles: String,
        val doneWeekly: Int,
        val missingWeekly: Int,
        val missingWeeklyTitles: String,
        val statusLabel: String,
        val statusStyle: Int
    )

    private data class ComputedDataset(
        val today: FastDate,
        val todayIso: String,
        val currentWeek: Int,
        val isTrialNow: Boolean,
        val activeTasks: List<ChallengeTask>,
        val activeDailyTasks: List<ChallengeTask>,
        val activeWeeklyTasks: List<ChallengeTask>,
        val taskById: Map<String, ChallengeTask>,
        val userById: Map<String, YouthUser>,
        val nonBonusSubmissions: List<TaskSubmission>,
        val validSubmissions: List<TaskSubmission>,
        val approvedNonBonus: List<TaskSubmission>,
        val pendingNonBonus: List<TaskSubmission>,
        val rejectedNonBonus: List<TaskSubmission>,
        val dailyDoneByUserToday: Map<String, Set<String>>,
        val weeklyDoneByUserCurrent: Map<String, Set<String>>,
        val dailyTrendRows: List<DailyTrendRow>,
        val weeklyTrendRows: List<WeeklyTrendRow>,
        val perTaskRows: List<PerTaskRow>,
        val lateYouthRows: List<LateYouthRow>
    )

    private fun computeDataset(input: AdminExcelReportInput): ComputedDataset {
        val today = FastDate.today()
        val todayIso = today.toIsoString()
        val currentWeek = FastCalendar.weekIndexForDate(today)
        val isTrialNow = FastCalendar.isTrialMode(today)
        val dailyPeriodKey = FastCalendar.periodKeyForTask(TaskFrequency.DAILY, today)
        val weeklyPeriodKey = FastCalendar.periodKeyForTask(TaskFrequency.WEEKLY, today)
        val oncePeriodKey = FastCalendar.periodKeyForTask(TaskFrequency.ONCE, today)

        val sortedTasks = input.tasks.sortedBy { it.sortOrder }
        val activeTasks = sortedTasks.filter { it.isActive }
        val activeDailyTasks = activeTasks.filter { TaskFrequency.fromKey(it.frequency) == TaskFrequency.DAILY }
        val activeWeeklyTasks = activeTasks.filter { TaskFrequency.fromKey(it.frequency) == TaskFrequency.WEEKLY }

        val taskById = input.tasks.associateBy { it.id }
        val userById = input.users.associateBy { it.id }

        val nonBonusSubmissions = input.submissions.filter { !it.periodKey.startsWith("BONUS_") }
        val approvedNonBonus = nonBonusSubmissions.filter { SubmissionStatus.fromKey(it.status) == SubmissionStatus.APPROVED }
        val pendingNonBonus = nonBonusSubmissions.filter { SubmissionStatus.fromKey(it.status) == SubmissionStatus.PENDING }
        val rejectedNonBonus = nonBonusSubmissions.filter { SubmissionStatus.fromKey(it.status) == SubmissionStatus.REJECTED }
        val validSubmissions = nonBonusSubmissions.filter {
            val st = SubmissionStatus.fromKey(it.status)
            st == SubmissionStatus.APPROVED || st == SubmissionStatus.PENDING
        }

        val safeUsersCount = max(input.users.size, 1)
        val safeDailyCount = max(activeDailyTasks.size, 1)
        val safeWeeklyCount = max(activeWeeklyTasks.size, 1)
        val activeDailyIds = activeDailyTasks.map { it.id }.toSet()
        val activeWeeklyIds = activeWeeklyTasks.map { it.id }.toSet()

        val dailyDoneMap = mutableMapOf<String, MutableSet<String>>()
        val weeklyDoneMap = mutableMapOf<String, MutableSet<String>>()
        for (s in validSubmissions) {
            val sIso = extractSubmissionIsoDate(s)
            if (s.taskId in activeDailyIds && (s.periodKey == dailyPeriodKey || sIso == todayIso || s.periodKey == "TRIAL_$todayIso")) {
                dailyDoneMap.getOrPut(s.userId) { mutableSetOf() }.add(s.taskId)
            }
            if (s.taskId in activeWeeklyIds && s.periodKey == weeklyPeriodKey) {
                weeklyDoneMap.getOrPut(s.userId) { mutableSetOf() }.add(s.taskId)
            }
        }

        // 1) Daily Trend
        val fastDayIdx = FastCalendar.currentFastDayIndex(today)
        val daysSpan = if (isTrialNow) 14 else max(14, min(FastCalendar.FAST_DAYS_COUNT, fastDayIdx))
        val dailyTrendRows = mutableListOf<DailyTrendRow>()
        for (offset in -(daysSpan - 1)..0) {
            val d = today.plusDays(offset)
            val iso = d.toIsoString()
            val validPairs = mutableSetOf<String>()
            val approvedPairs = mutableSetOf<String>()
            val pendingPairs = mutableSetOf<String>()
            val activeYouthSet = mutableSetOf<String>()

            for (s in validSubmissions) {
                if (inferFrequency(s, taskById) != TaskFrequency.DAILY) continue
                val sIso = extractSubmissionIsoDate(s)
                if (sIso == iso || s.periodKey == iso || s.periodKey == "TRIAL_$iso") {
                    val pk = "${s.userId}::${s.taskId}"
                    validPairs.add(pk)
                    activeYouthSet.add(s.userId)
                    when (SubmissionStatus.fromKey(s.status)) {
                        SubmissionStatus.APPROVED -> approvedPairs.add(pk)
                        SubmissionStatus.PENDING -> pendingPairs.add(pk)
                        else -> Unit
                    }
                }
            }

            dailyTrendRows.add(
                DailyTrendRow(
                    iso = iso,
                    label = d.toShortArabicLabel(),
                    allValidPct = ((validPairs.size * 100.0) / (safeUsersCount * safeDailyCount)).roundToInt().coerceIn(0, 100),
                    approvedPct = ((approvedPairs.size * 100.0) / (safeUsersCount * safeDailyCount)).roundToInt().coerceIn(0, 100),
                    userParticipationPct = ((activeYouthSet.size * 100.0) / safeUsersCount).roundToInt().coerceIn(0, 100),
                    activeYouth = activeYouthSet.size,
                    inactiveYouth = max(input.users.size - activeYouthSet.size, 0),
                    completedAllValid = validPairs.size,
                    completedApproved = approvedPairs.size,
                    completedPending = pendingPairs.size
                )
            )
        }

        // 2) Weekly Progression
        val weeklyTrendRows = mutableListOf<WeeklyTrendRow>()
        val trialWeeklyAll = mutableSetOf<String>()
        val trialWeeklyApproved = mutableSetOf<String>()
        val trialDailyAll = mutableSetOf<String>()
        val trialDays = mutableSetOf<String>()
        val trialUsers = mutableSetOf<String>()
        var trialApprovedPoints = 0

        for (s in validSubmissions) {
            if (!FastCalendar.isTrialSubmission(s)) continue
            val freq = inferFrequency(s, taskById)
            trialUsers.add(s.userId)
            if (SubmissionStatus.fromKey(s.status) == SubmissionStatus.APPROVED) trialApprovedPoints += s.points
            if (freq == TaskFrequency.WEEKLY) {
                val k = "${s.userId}::${s.taskId}"
                trialWeeklyAll.add(k)
                if (SubmissionStatus.fromKey(s.status) == SubmissionStatus.APPROVED) trialWeeklyApproved.add(k)
            } else if (freq == TaskFrequency.DAILY) {
                val iso = extractSubmissionIsoDate(s)
                trialDays.add(iso)
                trialDailyAll.add("$iso::${s.userId}::${s.taskId}")
            }
        }

        if (isTrialNow || trialUsers.isNotEmpty()) {
            val daysDenom = max(trialDays.size, 1)
            weeklyTrendRows.add(
                WeeklyTrendRow(
                    key = "TRIAL",
                    label = "الوضع التجريبي",
                    weeklyAllPct = ((trialWeeklyAll.size * 100.0) / (safeUsersCount * safeWeeklyCount)).roundToInt().coerceIn(0, 100),
                    weeklyApprovedPct = ((trialWeeklyApproved.size * 100.0) / (safeUsersCount * safeWeeklyCount)).roundToInt().coerceIn(0, 100),
                    dailyAvgPct = ((trialDailyAll.size * 100.0) / (safeUsersCount * safeDailyCount * daysDenom)).roundToInt().coerceIn(0, 100),
                    weeklyCompleted = trialWeeklyAll.size,
                    dailyCompleted = trialDailyAll.size,
                    activeYouth = trialUsers.size,
                    activeYouthPct = ((trialUsers.size * 100.0) / safeUsersCount).roundToInt().coerceIn(0, 100),
                    approvedPointsInWeek = trialApprovedPoints
                )
            )
        }

        for (w in 1..FastCalendar.TOTAL_WEEKS) {
            val weekKey = "WEEK_$w"
            val weeklyAll = mutableSetOf<String>()
            val weeklyApproved = mutableSetOf<String>()
            val dailyAll = mutableSetOf<String>()
            val activeDays = mutableSetOf<String>()
            val weekUsers = mutableSetOf<String>()
            var weekApprovedPoints = 0

            for (s in validSubmissions) {
                if (FastCalendar.isTrialSubmission(s)) continue
                val freq = inferFrequency(s, taskById)
                val iso = extractSubmissionIsoDate(s)
                val parsed = parseIsoDate(iso)
                val inWeekByDate = parsed != null && FastCalendar.weekIndexForDate(parsed) == w
                val isApproved = SubmissionStatus.fromKey(s.status) == SubmissionStatus.APPROVED

                when (freq) {
                    TaskFrequency.WEEKLY -> {
                        if (s.periodKey == weekKey || inWeekByDate) {
                            val k = "${s.userId}::${s.taskId}"
                            weeklyAll.add(k)
                            if (isApproved) {
                                weeklyApproved.add(k)
                                weekApprovedPoints += s.points
                            }
                            weekUsers.add(s.userId)
                        }
                    }
                    TaskFrequency.DAILY -> {
                        if (inWeekByDate) {
                            activeDays.add(iso)
                            dailyAll.add("$iso::${s.userId}::${s.taskId}")
                            if (isApproved) weekApprovedPoints += s.points
                            weekUsers.add(s.userId)
                        }
                    }
                    TaskFrequency.ONCE -> {
                        if (inWeekByDate) {
                            if (isApproved) weekApprovedPoints += s.points
                            weekUsers.add(s.userId)
                        }
                    }
                }
            }

            val daysInWeek = if (w == 5) 9 else 7
            val elapsedDays = if (!isTrialNow && w == currentWeek) {
                max(1, min(daysInWeek, ((FastCalendar.currentFastDayIndex(today) - 1) % 7) + 1))
            } else {
                max(activeDays.size, 1)
            }

            weeklyTrendRows.add(
                WeeklyTrendRow(
                    key = weekKey,
                    label = "الأسبوع $w",
                    weeklyAllPct = ((weeklyAll.size * 100.0) / (safeUsersCount * safeWeeklyCount)).roundToInt().coerceIn(0, 100),
                    weeklyApprovedPct = ((weeklyApproved.size * 100.0) / (safeUsersCount * safeWeeklyCount)).roundToInt().coerceIn(0, 100),
                    dailyAvgPct = ((dailyAll.size * 100.0) / (safeUsersCount * safeDailyCount * elapsedDays)).roundToInt().coerceIn(0, 100),
                    weeklyCompleted = weeklyAll.size,
                    dailyCompleted = dailyAll.size,
                    activeYouth = weekUsers.size,
                    activeYouthPct = ((weekUsers.size * 100.0) / safeUsersCount).roundToInt().coerceIn(0, 100),
                    approvedPointsInWeek = weekApprovedPoints
                )
            )
        }

        // 3) Per-Task Analytics
        val perTaskRows = sortedTasks.map { task ->
            val committedAll = mutableSetOf<String>()
            val committedApproved = mutableSetOf<String>()
            var allTimeApproved = 0
            var allTimePending = 0
            var allTimeRejected = 0
            val taskFreq = TaskFrequency.fromKey(task.frequency)

            for (s in nonBonusSubmissions) {
                if (s.taskId != task.id) continue
                val st = SubmissionStatus.fromKey(s.status)
                when (st) {
                    SubmissionStatus.APPROVED -> allTimeApproved += 1
                    SubmissionStatus.PENDING -> allTimePending += 1
                    SubmissionStatus.REJECTED -> {
                        allTimeRejected += 1
                        continue
                    }
                }
                val sIso = extractSubmissionIsoDate(s)
                val inCurrent = when (taskFreq) {
                    TaskFrequency.DAILY -> s.periodKey == dailyPeriodKey || sIso == todayIso
                    TaskFrequency.WEEKLY -> s.periodKey == weeklyPeriodKey
                    TaskFrequency.ONCE -> s.periodKey == oncePeriodKey || s.periodKey == "FAST_2026" || s.periodKey == "TRIAL_ONCE"
                }
                if (inCurrent) {
                    committedAll.add(s.userId)
                    if (st == SubmissionStatus.APPROVED) committedApproved.add(s.userId)
                }
            }

            PerTaskRow(
                task = task,
                currentPeriodAllPct = ((committedAll.size * 100.0) / safeUsersCount).roundToInt().coerceIn(0, 100),
                currentPeriodApprovedPct = ((committedApproved.size * 100.0) / safeUsersCount).roundToInt().coerceIn(0, 100),
                committedCurrentCount = committedAll.size,
                lateCurrentCount = max(input.users.size - committedAll.size, 0),
                allTimeApproved = allTimeApproved,
                allTimePending = allTimePending,
                allTimeRejected = allTimeRejected
            )
        }

        // 4) Late Youth Sheet
        val lateYouthRows = input.users.sortedBy { it.fullName }.map { user ->
            val doneDailySet = dailyDoneMap[user.id].orEmpty()
            val doneWeeklySet = weeklyDoneMap[user.id].orEmpty()
            val missingDailyList = activeDailyTasks.filter { it.id !in doneDailySet }
            val missingWeeklyList = activeWeeklyTasks.filter { it.id !in doneWeeklySet }

            val (statusLabel, statusStyle) = when {
                missingDailyList.isNotEmpty() && missingWeeklyList.isNotEmpty() -> "متأخر يومي + أسبوعي" to 9
                missingDailyList.isNotEmpty() -> "متأخر يومي" to 8
                missingWeeklyList.isNotEmpty() -> "متأخر أسبوعي" to 8
                else -> "ملتزم بالكامل ✓" to 6
            }

            LateYouthRow(
                user = user,
                doneDaily = doneDailySet.size,
                missingDaily = missingDailyList.size,
                missingDailyTitles = if (missingDailyList.isNotEmpty()) missingDailyList.joinToString("، ") { it.title } else "لا يوجد ✓",
                doneWeekly = doneWeeklySet.size,
                missingWeekly = missingWeeklyList.size,
                missingWeeklyTitles = if (missingWeeklyList.isNotEmpty()) missingWeeklyList.joinToString("، ") { it.title } else "لا يوجد ✓",
                statusLabel = statusLabel,
                statusStyle = statusStyle
            )
        }

        return ComputedDataset(
            today = today,
            todayIso = todayIso,
            currentWeek = currentWeek,
            isTrialNow = isTrialNow,
            activeTasks = activeTasks,
            activeDailyTasks = activeDailyTasks,
            activeWeeklyTasks = activeWeeklyTasks,
            taskById = taskById,
            userById = userById,
            nonBonusSubmissions = nonBonusSubmissions,
            validSubmissions = validSubmissions,
            approvedNonBonus = approvedNonBonus,
            pendingNonBonus = pendingNonBonus,
            rejectedNonBonus = rejectedNonBonus,
            dailyDoneByUserToday = dailyDoneMap,
            weeklyDoneByUserCurrent = weeklyDoneMap,
            dailyTrendRows = dailyTrendRows,
            weeklyTrendRows = weeklyTrendRows,
            perTaskRows = perTaskRows,
            lateYouthRows = lateYouthRows
        )
    }

    /* ==================== Sheet 1: الملخص والمؤشرات ==================== */
    private fun buildSummarySheetXml(input: AdminExcelReportInput, ds: ComputedDataset): String {
        val rows = mutableListOf<String>()
        var r = 1

        fun pushBanner(title: String) {
            val cells = strCell("A$r", 10, title) +
                strCell("B$r", 10, "") +
                strCell("C$r", 10, "") +
                strCell("D$r", 10, "")
            rows.add("""<row r="$r" ht="30" customHeight="1">$cells</row>""")
            r += 1
        }

        fun pushHeaders(h1: String, h2: String, h3: String, h4: String) {
            val cells = strCell("A$r", 1, h1) +
                strCell("B$r", 1, h2) +
                strCell("C$r", 1, h3) +
                strCell("D$r", 1, h4)
            rows.add("""<row r="$r" ht="28" customHeight="1">$cells</row>""")
            r += 1
        }

        fun pushBlank() {
            rows.add("""<row r="$r" ht="14" customHeight="1"></row>""")
            r += 1
        }

        val safeUsersCount = max(input.users.size, 1)
        val todayRow = ds.dailyTrendRows.lastOrNull()
        val currentWeekRow = if (ds.isTrialNow) {
            ds.weeklyTrendRows.firstOrNull { it.key == "TRIAL" }
        } else {
            ds.weeklyTrendRows.firstOrNull { it.key == "WEEK_${ds.currentWeek}" }
        }

        val distinctActiveYouth = ds.validSubmissions.map { it.userId }.toSet().size
        val activeYouthPct = ((distinctActiveYouth * 100.0) / safeUsersCount).roundToInt().coerceIn(0, 100)
        val prizeEligibleCount = input.leaderboard.count {
            it.rank in 1..FastCalendar.TOP_PRIZE_RANKS && it.totalApprovedPoints > 0
        }
        val totalApprovedPointsAll = input.leaderboard.sumOf { it.totalApprovedPoints }
        val totalBonusPointsAll = input.leaderboard.sumOf { it.user.bonusPoints }
        val avgPointsPerYouth = if (input.users.isNotEmpty()) totalApprovedPointsAll / input.users.size else 0
        val topLeader = input.leaderboard.firstOrNull()
        val lateDailyCount = ds.lateYouthRows.count { it.missingDaily > 0 }
        val lateWeeklyCount = ds.lateYouthRows.count { it.missingWeekly > 0 }

        pushBanner("تقرير لوحة تحكم خدام تحدي «طريق المزود» — صوم الميلاد المجيد")
        pushHeaders("البيان", "القيمة", "تفاصيل إضافية", "حالة النظام")

        val metaRows = listOf(
            arrayOf(
                "تاريخ استخراج التقرير",
                ds.today.toDisplayString(),
                ds.today.toShortArabicLabel(),
                if (ds.isTrialNow) "الوضع التجريبي" else "الوضع الرسمي",
                if (ds.isTrialNow) "8" else "6"
            ),
            arrayOf(
                "اليوم الحالي في التحدي",
                if (ds.isTrialNow) "قبل البداية (تجريبي)" else "اليوم ${FastCalendar.currentFastDayIndex(ds.today)} من ${FastCalendar.FAST_DAYS_COUNT}",
                "الأسبوع ${ds.currentWeek} من ${FastCalendar.TOTAL_WEEKS}",
                "متبقي ${FastCalendar.daysRemainingToFeast(ds.today)} يوم للعيد",
                "6"
            ),
            arrayOf(
                "المسابقة الأسبوعية المفعلة",
                sanitizeUserText(input.appConfig?.weeklyQuizTitle ?: "الأسبوع ${ds.currentWeek}"),
                "الأسبوع النشط: ${input.appConfig?.activeWeek ?: ds.currentWeek}",
                "المهام المفعّلة: ${ds.activeTasks.size}",
                "2"
            ),
            arrayOf(
                "آخر تذكير أُرسل من الأدمن",
                input.lastReminder?.let { formatTimestampArabic(it.sentAt) } ?: "لم يُرسل تذكير بعد",
                input.lastReminder?.let { "أُرسل إلى ${it.targetUserIds.size} شاب" } ?: "-",
                input.lastReminder?.let { sanitizeUserText(it.title) } ?: "-",
                "7"
            )
        )

        metaRows.forEachIndexed { idx, arr ->
            val rowStyle = if (idx % 2 == 0) 14 else 15
            val centerStyle = if (idx % 2 == 0) 2 else 4
            val cells = strCell("A$r", rowStyle, arr[0]) +
                strCell("B$r", 13, arr[1]) +
                strCell("C$r", centerStyle, arr[2]) +
                strCell("D$r", arr[4].toInt(), arr[3])
            rows.add("""<row r="$r" ht="26" customHeight="1">$cells</row>""")
            r += 1
        }

        pushBlank()
        pushBanner("المؤشرات الرئيسية لصفحة الإدارة (KPIs)")
        pushHeaders("المؤشر", "العدد / القيمة", "النسبة المئوية", "ملاحظات وتفاصيل")

        data class KpiItem(val label: String, val valueNum: Int, val pct: Int?, val note: String)

        val nonBonusTotal = ds.nonBonusSubmissions.size
        val kpis = listOf(
            KpiItem(
                "إجمالي الشباب المسجلين",
                input.users.size,
                null,
                "منهم ${input.users.count { it.phone.filter { c -> c.isDigit() }.length >= 8 }} لديهم رقم هاتف مسجل"
            ),
            KpiItem(
                "الشباب المتفاعلون (منذ البداية)",
                distinctActiveYouth,
                activeYouthPct,
                "$distinctActiveYouth من ${input.users.size} مشترك"
            ),
            KpiItem(
                "الالتزام اليومي (اليوم)",
                todayRow?.completedAllValid ?: 0,
                todayRow?.allValidPct ?: 0,
                "تفاعل ${todayRow?.activeYouth ?: 0} من ${input.users.size} شاب اليوم (المعتمد فقط: ${todayRow?.approvedPct ?: 0}%)"
            ),
            KpiItem(
                if (ds.isTrialNow) "الالتزام الأسبوعي (تجريبي)" else "الالتزام الأسبوعي (الأسبوع ${ds.currentWeek})",
                currentWeekRow?.weeklyCompleted ?: 0,
                currentWeekRow?.weeklyAllPct ?: 0,
                "من ${ds.activeWeeklyTasks.size} مهام أسبوعية مفعّلة (المعتمد فقط: ${currentWeekRow?.weeklyApprovedPct ?: 0}%)"
            ),
            KpiItem(
                "المهام المعتمدة (مقبولة)",
                ds.approvedNonBonus.size,
                if (nonBonusTotal > 0) ((ds.approvedNonBonus.size * 100.0) / nonBonusTotal).roundToInt() else 0,
                "من إجمالي طلبات المهام المرسلة"
            ),
            KpiItem(
                "طلبات الاعتماد المعلقة حالياً",
                ds.pendingNonBonus.size,
                if (nonBonusTotal > 0) ((ds.pendingNonBonus.size * 100.0) / nonBonusTotal).roundToInt() else 0,
                "بانتظار مراجعة واعتماد خدام التحدي"
            ),
            KpiItem(
                "المهام المرفوضة",
                ds.rejectedNonBonus.size,
                if (nonBonusTotal > 0) ((ds.rejectedNonBonus.size * 100.0) / nonBonusTotal).roundToInt() else 0,
                "مشاركات تم رفضها من الإدارة"
            ),
            KpiItem(
                "إجمالي النقاط المعتمدة لجميع الشباب",
                totalApprovedPointsAll,
                null,
                "متوسط $avgPointsPerYouth نقطة لكل شاب • منها $totalBonusPointsAll نقطة بونص يدوي"
            ),
            KpiItem(
                "المؤهلون لجوائز عيد الميلاد",
                prizeEligibleCount,
                ((prizeEligibleCount * 100.0) / safeUsersCount).roundToInt().coerceIn(0, 100),
                if (topLeader != null) {
                    "المركز الأول حالياً: ${sanitizeUserText(topLeader.user.fullName)} (${topLeader.totalApprovedPoints} نقطة)"
                } else {
                    "أفضل 10 مراكز برصيد نقاط أكبر من صفر"
                }
            ),
            KpiItem(
                "الشباب المتأخرون عن مهام اليوم",
                lateDailyCount,
                ((lateDailyCount * 100.0) / safeUsersCount).roundToInt().coerceIn(0, 100),
                "المتأخرون عن مهام الأسبوع الحالي: $lateWeeklyCount شاب"
            )
        )

        kpis.forEachIndexed { idx, kpi ->
            val isOdd = idx % 2 == 0
            val textRight = if (isOdd) 14 else 15
            val numStyle = if (isOdd) 3 else 5
            val pctStyle = if (isOdd) 11 else 12
            val centerStyle = if (isOdd) 2 else 4
            val pctXml = if (kpi.pct != null) pctCell("C$r", pctStyle, kpi.pct) else strCell("C$r", centerStyle, "-")

            val cells = strCell("A$r", textRight, kpi.label) +
                numCell("B$r", numStyle, kpi.valueNum) +
                pctXml +
                strCell("D$r", textRight, kpi.note)
            rows.add("""<row r="$r" ht="25" customHeight="1">$cells</row>""")
            r += 1
        }

        pushBlank()
        pushBanner("توزيع الممارسات الروحية حسب التكرار (المعتمد + قيد المراجعة)")
        pushHeaders("نوع المهمة", "عدد المشاركات", "النسبة من الإجمالي", "النقاط المعتمدة")

        val freqCounts = mutableMapOf(
            TaskFrequency.DAILY to 0,
            TaskFrequency.WEEKLY to 0,
            TaskFrequency.ONCE to 0
        )
        val freqPoints = mutableMapOf(
            TaskFrequency.DAILY to 0,
            TaskFrequency.WEEKLY to 0,
            TaskFrequency.ONCE to 0
        )
        for (s in ds.validSubmissions) {
            val f = inferFrequency(s, ds.taskById)
            freqCounts[f] = (freqCounts[f] ?: 0) + 1
            if (SubmissionStatus.fromKey(s.status) == SubmissionStatus.APPROVED) {
                freqPoints[f] = (freqPoints[f] ?: 0) + s.points
            }
        }
        val totalFreq = freqCounts.values.sum()

        listOf(TaskFrequency.DAILY, TaskFrequency.WEEKLY, TaskFrequency.ONCE).forEachIndexed { idx, f ->
            val isOdd = idx % 2 == 0
            val count = freqCounts[f] ?: 0
            val pct = if (totalFreq > 0) ((count * 100.0) / totalFreq).roundToInt() else 0
            val cells = strCell("A$r", if (isOdd) 14 else 15, f.labelAr) +
                numCell("B$r", if (isOdd) 3 else 5, count) +
                pctCell("C$r", if (isOdd) 11 else 12, pct) +
                numCell("D$r", if (isOdd) 3 else 5, freqPoints[f] ?: 0)
            rows.add("""<row r="$r" ht="25" customHeight="1">$cells</row>""")
            r += 1
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(34, 24, 22, 46),
            totalRows = r - 1,
            tabSelected = true,
            freezeTopRow = false,
            enableAutoFilter = false
        )
    }

    /* ==================== Sheet 2: لوحة الأبطال ==================== */
    private fun buildLeaderboardSheetXml(input: AdminExcelReportInput, ds: ComputedDataset): String {
        val headers = listOf(
            "الترتيب",
            "الاسم بالكامل",
            "رقم الهاتف",
            "إجمالي النقاط المعتمدة",
            "نقاط المهام المعتمدة",
            "نقاط البونص اليدوية",
            "نقاط قيد المراجعة",
            "المهام المعتمدة",
            "المهام المعلقة",
            "المهام المرفوضة",
            "التزام اليوم %",
            "التزام الأسبوع %",
            "حالة المتابعة اليوم",
            "الأهلية للجائزة"
        )
        val rejectedByUser = mutableMapOf<String, Int>()
        for (s in input.submissions) {
            if (!s.periodKey.startsWith("BONUS_") && SubmissionStatus.fromKey(s.status) == SubmissionStatus.REJECTED) {
                rejectedByUser[s.userId] = (rejectedByUser[s.userId] ?: 0) + 1
            }
        }

        val rows = mutableListOf(buildHeaderRow(headers))
        val totalDaily = max(ds.activeDailyTasks.size, 1)
        val totalWeekly = max(ds.activeWeeklyTasks.size, 1)

        if (input.leaderboard.isEmpty()) {
            rows.add(buildEmptyNoticeRow(headers.size, "لا يوجد مشاركون مسجلون بعد"))
        } else {
            input.leaderboard.forEachIndexed { idx, item ->
                val rowNum = idx + 2
                val isOdd = idx % 2 == 0
                val textStyle = if (isOdd) 2 else 4
                val textRight = if (isOdd) 14 else 15
                val numStyle = if (isOdd) 3 else 5
                val pctStyle = if (isOdd) 11 else 12

                val doneDaily = ds.dailyDoneByUserToday[item.user.id]?.size ?: 0
                val doneWeekly = ds.weeklyDoneByUserCurrent[item.user.id]?.size ?: 0
                val dailyPct = ((doneDaily * 100.0) / totalDaily).roundToInt().coerceIn(0, 100)
                val weeklyPct = ((doneWeekly * 100.0) / totalWeekly).roundToInt().coerceIn(0, 100)
                val missingDaily = max(ds.activeDailyTasks.size - doneDaily, 0)

                val (followLabel, followStyle) = when {
                    doneDaily == 0 && ds.activeDailyTasks.isNotEmpty() -> "لم يرسل اليوم" to 9
                    missingDaily > 0 -> "ناقص $missingDaily مهام" to 8
                    else -> "مكتمل اليوم ✓" to 6
                }

                val isEligible = item.rank in 1..FastCalendar.TOP_PRIZE_RANKS && item.totalApprovedPoints > 0
                val prizeLabel = if (isEligible) "مؤهل للجائزة" else "مشارك"
                val prizeStyle = if (isEligible) 6 else 7

                val cells = numCell("A$rowNum", numStyle, item.rank) +
                    strCell("B$rowNum", textRight, sanitizeUserText(item.user.fullName)) +
                    strCell("C$rowNum", textStyle, sanitizeUserText(item.user.phone)) +
                    numCell("D$rowNum", numStyle, item.totalApprovedPoints) +
                    numCell("E$rowNum", numStyle, item.approvedTaskPoints) +
                    numCell("F$rowNum", numStyle, item.user.bonusPoints) +
                    numCell("G$rowNum", numStyle, item.pendingPoints) +
                    numCell("H$rowNum", numStyle, item.approvedTasksCount) +
                    numCell("I$rowNum", numStyle, item.pendingTasksCount) +
                    numCell("J$rowNum", numStyle, rejectedByUser[item.user.id] ?: 0) +
                    pctCell("K$rowNum", pctStyle, dailyPct) +
                    pctCell("L$rowNum", pctStyle, weeklyPct) +
                    strCell("M$rowNum", followStyle, followLabel) +
                    strCell("N$rowNum", prizeStyle, prizeLabel)
                rows.add("""<row r="$rowNum" ht="24" customHeight="1">$cells</row>""")
            }
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(10, 26, 18, 22, 20, 18, 18, 16, 15, 15, 16, 16, 18, 17),
            totalRows = max(input.leaderboard.size + 1, 2),
            dataBar = if (input.leaderboard.isNotEmpty()) {
                DataBarSpec("D", 2, input.leaderboard.size + 1, "A1B2C3D4-5678-4A9B-8C7D-202611300002", "FF638EC6")
            } else null
        )
    }

    /* ==================== Sheet 3: طلبات الاعتماد المعلقة ==================== */
    private fun buildPendingApprovalsSheetXml(ds: ComputedDataset): String {
        val headers = listOf(
            "#",
            "اسم الشاب",
            "رقم الهاتف",
            "المهمة الروحية",
            "التكرار",
            "النقاط",
            "الفترة",
            "تاريخ الإرسال",
            "وقت الإرسال",
            "ملاحظة الشاب",
            "إجمالي المعلق للشاب"
        )
        val pendingSorted = ds.pendingNonBonus.sortedByDescending { it.submittedAt }
        val pendingCountByUser = pendingSorted.groupingBy { it.userId }.eachCount()

        val rows = mutableListOf(buildHeaderRow(headers))
        if (pendingSorted.isEmpty()) {
            rows.add(buildEmptyNoticeRow(headers.size, "لا توجد طلبات اعتماد معلقة حالياً — كل المشاركات تمت مراجعتها ✓"))
        } else {
            pendingSorted.forEachIndexed { idx, sub ->
                val rowNum = idx + 2
                val isOdd = idx % 2 == 0
                val textStyle = if (isOdd) 2 else 4
                val textRight = if (isOdd) 14 else 15
                val numStyle = if (isOdd) 3 else 5
                val user = ds.userById[sub.userId]
                val freq = inferFrequency(sub, ds.taskById)

                val cells = numCell("A$rowNum", numStyle, idx + 1) +
                    strCell("B$rowNum", textRight, sanitizeUserText(user?.fullName ?: sub.userName)) +
                    strCell("C$rowNum", textStyle, sanitizeUserText(user?.phone ?: "")) +
                    strCell("D$rowNum", textRight, sanitizeUserText(sub.taskTitle)) +
                    strCell("E$rowNum", textStyle, freq.labelAr) +
                    numCell("F$rowNum", numStyle, sub.points) +
                    strCell("G$rowNum", textStyle, sanitizeUserText(sub.periodKey)) +
                    strCell("H$rowNum", textStyle, sanitizeUserText(extractSubmissionIsoDate(sub))) +
                    strCell("I$rowNum", textStyle, formatTimestampArabic(sub.submittedAt)) +
                    strCell("J$rowNum", textRight, sanitizeUserText(sub.note)) +
                    numCell("K$rowNum", 8, pendingCountByUser[sub.userId] ?: 1)
                rows.add("""<row r="$rowNum" ht="24" customHeight="1">$cells</row>""")
            }
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(8, 25, 18, 30, 15, 12, 16, 15, 22, 28, 18),
            totalRows = max(pendingSorted.size + 1, 2)
        )
    }

    /* ==================== Sheet 4: تطور الالتزام اليومي ==================== */
    private fun buildDailyTrendSheetXml(ds: ComputedDataset): String {
        val headers = listOf(
            "التاريخ",
            "اليوم",
            "الالتزام اليومي (الكل) %",
            "الالتزام اليومي (المعتمد) %",
            "مشاركة الشباب %",
            "الشباب المتفاعلون",
            "الشباب غير المتفاعلين",
            "المهام المنجزة (الكل)",
            "المهام المعتمدة",
            "المهام المعلقة"
        )
        val rows = mutableListOf(buildHeaderRow(headers))
        ds.dailyTrendRows.forEachIndexed { idx, row ->
            val rowNum = idx + 2
            val isOdd = idx % 2 == 0
            val textStyle = if (isOdd) 2 else 4
            val numStyle = if (isOdd) 3 else 5
            val pctStyle = if (isOdd) 11 else 12

            val cells = strCell("A$rowNum", textStyle, row.iso) +
                strCell("B$rowNum", textStyle, row.label) +
                pctCell("C$rowNum", pctStyle, row.allValidPct) +
                pctCell("D$rowNum", pctStyle, row.approvedPct) +
                pctCell("E$rowNum", pctStyle, row.userParticipationPct) +
                numCell("F$rowNum", numStyle, row.activeYouth) +
                numCell("G$rowNum", numStyle, row.inactiveYouth) +
                numCell("H$rowNum", numStyle, row.completedAllValid) +
                numCell("I$rowNum", numStyle, row.completedApproved) +
                numCell("J$rowNum", numStyle, row.completedPending)
            rows.add("""<row r="$rowNum" ht="24" customHeight="1">$cells</row>""")
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(15, 16, 22, 23, 18, 18, 20, 20, 17, 16),
            totalRows = max(ds.dailyTrendRows.size + 1, 2),
            dataBar = if (ds.dailyTrendRows.isNotEmpty()) {
                DataBarSpec("C", 2, ds.dailyTrendRows.size + 1, "A1B2C3D4-5678-4A9B-8C7D-202611300004", "FF1E7A4D")
            } else null
        )
    }

    /* ==================== Sheet 5: مقارنة الأسابيع ==================== */
    private fun buildWeeklyTrendSheetXml(ds: ComputedDataset): String {
        val headers = listOf(
            "الأسبوع",
            "المهام الأسبوعية (الكل) %",
            "المهام الأسبوعية (المعتمد) %",
            "متوسط الالتزام اليومي %",
            "المهام الأسبوعية المنجزة",
            "المهام اليومية المنجزة",
            "الشباب المتفاعلون",
            "نسبة تفاعل الشباب %",
            "النقاط المعتمدة بالأسبوع"
        )
        val rows = mutableListOf(buildHeaderRow(headers))
        ds.weeklyTrendRows.forEachIndexed { idx, row ->
            val rowNum = idx + 2
            val isOdd = idx % 2 == 0
            val textStyle = if (isOdd) 2 else 4
            val numStyle = if (isOdd) 3 else 5
            val pctStyle = if (isOdd) 11 else 12

            val cells = strCell("A$rowNum", textStyle, row.label) +
                pctCell("B$rowNum", pctStyle, row.weeklyAllPct) +
                pctCell("C$rowNum", pctStyle, row.weeklyApprovedPct) +
                pctCell("D$rowNum", pctStyle, row.dailyAvgPct) +
                numCell("E$rowNum", numStyle, row.weeklyCompleted) +
                numCell("F$rowNum", numStyle, row.dailyCompleted) +
                numCell("G$rowNum", numStyle, row.activeYouth) +
                pctCell("H$rowNum", pctStyle, row.activeYouthPct) +
                numCell("I$rowNum", numStyle, row.approvedPointsInWeek)
            rows.add("""<row r="$rowNum" ht="24" customHeight="1">$cells</row>""")
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(18, 24, 24, 22, 22, 20, 18, 20, 22),
            totalRows = max(ds.weeklyTrendRows.size + 1, 2),
            dataBar = if (ds.weeklyTrendRows.isNotEmpty()) {
                DataBarSpec("B", 2, ds.weeklyTrendRows.size + 1, "A1B2C3D4-5678-4A9B-8C7D-202611300005", "FFC89D4C")
            } else null
        )
    }

    /* ==================== Sheet 6: الالتزام بكل مهمة ==================== */
    private fun buildTasksAnalyticsSheetXml(ds: ComputedDataset): String {
        val headers = listOf(
            "الترتيب",
            "اسم المهمة الروحية",
            "التكرار",
            "النقاط",
            "الحالة",
            "التزام الفترة الحالية (الكل) %",
            "التزام الفترة الحالية (المعتمد) %",
            "الملتزمون حالياً",
            "المتأخرون حالياً",
            "إجمالي المعتمد (منذ البداية)",
            "إجمالي المعلق",
            "إجمالي المرفوض",
            "وصف المهمة"
        )
        val rows = mutableListOf(buildHeaderRow(headers))
        if (ds.perTaskRows.isEmpty()) {
            rows.add(buildEmptyNoticeRow(headers.size, "لا توجد مهام مضافة"))
        } else {
            ds.perTaskRows.forEachIndexed { idx, row ->
                val rowNum = idx + 2
                val isOdd = idx % 2 == 0
                val textStyle = if (isOdd) 2 else 4
                val textRight = if (isOdd) 14 else 15
                val numStyle = if (isOdd) 3 else 5
                val pctStyle = if (isOdd) 11 else 12
                val freq = TaskFrequency.fromKey(row.task.frequency)

                val cells = numCell("A$rowNum", numStyle, row.task.sortOrder) +
                    strCell("B$rowNum", textRight, sanitizeUserText(row.task.title)) +
                    strCell("C$rowNum", textStyle, freq.labelAr) +
                    numCell("D$rowNum", numStyle, row.task.points) +
                    strCell("E$rowNum", if (row.task.isActive) 6 else 7, if (row.task.isActive) "مفعّلة" else "موقوفة") +
                    pctCell("F$rowNum", pctStyle, row.currentPeriodAllPct) +
                    pctCell("G$rowNum", pctStyle, row.currentPeriodApprovedPct) +
                    numCell("H$rowNum", numStyle, row.committedCurrentCount) +
                    numCell("I$rowNum", numStyle, row.lateCurrentCount) +
                    numCell("J$rowNum", numStyle, row.allTimeApproved) +
                    numCell("K$rowNum", numStyle, row.allTimePending) +
                    numCell("L$rowNum", numStyle, row.allTimeRejected) +
                    strCell("M$rowNum", textRight, sanitizeUserText(row.task.description))
                rows.add("""<row r="$rowNum" ht="26" customHeight="1">$cells</row>""")
            }
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(10, 30, 16, 11, 12, 24, 24, 16, 16, 22, 15, 15, 40),
            totalRows = max(ds.perTaskRows.size + 1, 2),
            dataBar = if (ds.perTaskRows.isNotEmpty()) {
                DataBarSpec("F", 2, ds.perTaskRows.size + 1, "A1B2C3D4-5678-4A9B-8C7D-202611300006", "FF13313D")
            } else null
        )
    }

    /* ==================== Sheet 7: المتأخرون والتذكير ==================== */
    private fun buildLateYouthSheetXml(ds: ComputedDataset): String {
        val headers = listOf(
            "الاسم بالكامل",
            "رقم الهاتف",
            "المنجز اليوم",
            "الناقص اليوم",
            "المهام اليومية الناقصة",
            "المنجز هذا الأسبوع",
            "الناقص هذا الأسبوع",
            "المهام الأسبوعية الناقصة",
            "حالة المتابعة"
        )
        val rows = mutableListOf(buildHeaderRow(headers))
        if (ds.lateYouthRows.isEmpty()) {
            rows.add(buildEmptyNoticeRow(headers.size, "لا يوجد مشتركين مسجلين بعد"))
        } else {
            ds.lateYouthRows.forEachIndexed { idx, row ->
                val rowNum = idx + 2
                val isOdd = idx % 2 == 0
                val textStyle = if (isOdd) 2 else 4
                val textRight = if (isOdd) 14 else 15
                val numStyle = if (isOdd) 3 else 5

                val cells = strCell("A$rowNum", textRight, sanitizeUserText(row.user.fullName)) +
                    strCell("B$rowNum", textStyle, sanitizeUserText(row.user.phone)) +
                    numCell("C$rowNum", numStyle, row.doneDaily) +
                    numCell("D$rowNum", if (row.missingDaily > 0) 9 else numStyle, row.missingDaily) +
                    strCell("E$rowNum", textRight, sanitizeUserText(row.missingDailyTitles)) +
                    numCell("F$rowNum", numStyle, row.doneWeekly) +
                    numCell("G$rowNum", if (row.missingWeekly > 0) 8 else numStyle, row.missingWeekly) +
                    strCell("H$rowNum", textRight, sanitizeUserText(row.missingWeeklyTitles)) +
                    strCell("I$rowNum", row.statusStyle, row.statusLabel)
                rows.add("""<row r="$rowNum" ht="26" customHeight="1">$cells</row>""")
            }
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(26, 18, 14, 14, 38, 18, 18, 38, 22),
            totalRows = max(ds.lateYouthRows.size + 1, 2)
        )
    }

    /* ==================== Sheet 8: سجل المشاركات الكامل ==================== */
    private fun buildAllSubmissionsSheetXml(input: AdminExcelReportInput, ds: ComputedDataset): String {
        val headers = listOf(
            "التاريخ",
            "وقت الإرسال",
            "اسم الشاب",
            "رقم الهاتف",
            "المهمة / البيان",
            "التصنيف",
            "الفترة",
            "النقاط",
            "الحالة",
            "ملاحظة الشاب",
            "ملاحظة الخادم"
        )
        val sorted = input.submissions.sortedByDescending { it.submittedAt }
        val rows = mutableListOf(buildHeaderRow(headers))

        if (sorted.isEmpty()) {
            rows.add(buildEmptyNoticeRow(headers.size, "لا توجد مشاركات مسجلة حتى الآن"))
        } else {
            sorted.forEachIndexed { idx, sub ->
                val rowNum = idx + 2
                val isOdd = idx % 2 == 0
                val textStyle = if (isOdd) 2 else 4
                val textRight = if (isOdd) 14 else 15
                val numStyle = if (isOdd) 3 else 5
                val user = ds.userById[sub.userId]
                val isBonus = sub.periodKey.startsWith("BONUS_")
                val freqLabel = if (isBonus) "بونص / خصم يدوي" else inferFrequency(sub, ds.taskById).labelAr
                val st = SubmissionStatus.fromKey(sub.status)
                val statusStyle = when (st) {
                    SubmissionStatus.APPROVED -> 6
                    SubmissionStatus.PENDING -> 8
                    SubmissionStatus.REJECTED -> 9
                }

                val cells = strCell("A$rowNum", textStyle, sanitizeUserText(extractSubmissionIsoDate(sub))) +
                    strCell("B$rowNum", textStyle, formatTimestampArabic(sub.submittedAt)) +
                    strCell("C$rowNum", textRight, sanitizeUserText(user?.fullName ?: sub.userName)) +
                    strCell("D$rowNum", textStyle, sanitizeUserText(user?.phone ?: "")) +
                    strCell("E$rowNum", textRight, sanitizeUserText(sub.taskTitle)) +
                    strCell("F$rowNum", textStyle, freqLabel) +
                    strCell("G$rowNum", textStyle, sanitizeUserText(sub.periodKey)) +
                    numCell("H$rowNum", numStyle, sub.points) +
                    strCell("I$rowNum", statusStyle, st.labelAr) +
                    strCell("J$rowNum", textRight, sanitizeUserText(sub.note)) +
                    strCell("K$rowNum", textRight, sanitizeUserText(sub.adminNote))
                rows.add("""<row r="$rowNum" ht="24" customHeight="1">$cells</row>""")
            }
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(14, 22, 25, 18, 30, 17, 16, 11, 15, 28, 28),
            totalRows = max(sorted.size + 1, 2)
        )
    }

    private fun buildContentTypesXml(sheetCount: Int): String {
        val overrides = (1..sheetCount).joinToString("\n") { i ->
            """  <Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
$overrides
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
    }

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun buildWorkbookXml(): String {
        val sheets = sheetNames.mapIndexed { i, name ->
            """    <sheet name="${escapeXml(name)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>"""
        }.joinToString("\n")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
$sheets
  </sheets>
</workbook>"""
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String {
        val sheetRels = (1..sheetCount).joinToString("\n") { i ->
            """  <Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>"""
        }
        val stylesRelId = sheetCount + 1
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
$sheetRels
  <Relationship Id="rId$stylesRelId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
    }

    fun buildFullAdminXlsxBytes(input: AdminExcelReportInput): ByteArray {
        val ds = computeDataset(input)
        val sheetXmls = listOf(
            buildSummarySheetXml(input, ds),
            buildLeaderboardSheetXml(input, ds),
            buildPendingApprovalsSheetXml(ds),
            buildDailyTrendSheetXml(ds),
            buildWeeklyTrendSheetXml(ds),
            buildTasksAnalyticsSheetXml(ds),
            buildLateYouthSheetXml(ds),
            buildAllSubmissionsSheetXml(input, ds)
        )

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            val files = buildList {
                add("[Content_Types].xml" to buildContentTypesXml(sheetXmls.size))
                add("_rels/.rels" to ROOT_RELS_XML)
                add("xl/workbook.xml" to buildWorkbookXml())
                add("xl/_rels/workbook.xml.rels" to buildWorkbookRelsXml(sheetXmls.size))
                add("xl/styles.xml" to buildStylesXml())
                sheetXmls.forEachIndexed { idx, xml ->
                    add("xl/worksheets/sheet${idx + 1}.xml" to xml)
                }
            }
            for ((path, content) in files) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    fun exportAndShareFullAdminExcel(context: Context, input: AdminExcelReportInput): Result<String> {
        return runCatching {
            val bytes = buildFullAdminXlsxBytes(input)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "tariq_almazwad_admin_report.xlsx")
            file.writeBytes(bytes)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "التقرير الشامل لإدارة تحدي طريق المزود - صوم الميلاد المجيد")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(intent, "تصدير التقرير الشامل للإدارة (Excel — 8 صفحات)").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            "تم إنشاء التقرير الشامل للإدارة (8 صفحات Excel منسّقة) بنجاح ✅"
        }
    }

    fun exportAndShareExcel(context: Context, entries: List<LeaderboardEntry>): Result<String> {
        return exportAndShareFullAdminExcel(
            context = context,
            input = AdminExcelReportInput(
                leaderboard = entries,
                users = entries.map { it.user },
                tasks = emptyList(),
                submissions = emptyList()
            )
        )
    }
}
