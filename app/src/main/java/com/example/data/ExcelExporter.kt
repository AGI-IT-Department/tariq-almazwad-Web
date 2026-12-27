package com.example.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Calendar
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
    val lastReminder: OfficialReadingPlan.AdminReminderBroadcast? = null,
    val deletedUsers: List<OfficialReadingPlan.DeletedUserRecord> = emptyList(),
    val excludeInactiveZeroPoints: Boolean = false
)

data class ParticipantExcelReportInput(
    val entry: LeaderboardEntry,
    val totalParticipants: Int,
    val tasks: List<ChallengeTask>,
    val submissions: List<TaskSubmission>
)

object ExcelExporter {

    private const val FULL_FAST_CHART_SHEET_NAME = "الرسم البياني اليومي"
    private const val DELETED_USERS_SHEET_NAME = "المحذوفين ومؤشراتهم"

    private val sheetNames = listOf(
        "الملخص والمؤشرات",
        "لوحة الأبطال",
        "تطور الالتزام اليومي",
        "مقارنة الأسابيع",
        "الالتزام بكل مهمة",
        FULL_FAST_CHART_SHEET_NAME,
        DELETED_USERS_SHEET_NAME
    )

    private val participantSheetNames = listOf(
        "ملخص التقرير",
        "تفاصيل كل المهام",
        "سجل البونص والخصم"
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
        dataBar: DataBarSpec? = null,
        drawingRelId: String? = null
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

        val drawingXml = if (!drawingRelId.isNullOrBlank()) {
            """
  <drawing r:id="$drawingRelId"/>"""
        } else ""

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
  <pageMargins left="0.5" right="0.5" top="0.75" bottom="0.75" header="0.3" footer="0.3"/>$drawingXml$extLstXml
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
        val expectedPeriodsPerUser: Int,
        val expectedTotal: Int,
        val cumulativeAchievementPct: Int,
        val activeYouthCount: Int,
        val allTimeApproved: Int,
        val allTimePending: Int,
        val allTimeRejected: Int
    )

    private data class FullFastDailyRow(
        val iso: String,
        val label: String,
        val participationPct: Int,
        val completionPct: Int,
        val activeYouth: Int,
        val completedTasks: Int,
        val registeredUsers: Int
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
        val nonBonusSubmissions: List<TaskSubmission>,
        val validSubmissions: List<TaskSubmission>,
        val approvedNonBonus: List<TaskSubmission>,
        val pendingNonBonus: List<TaskSubmission>,
        val dailyDoneByUserToday: Map<String, Set<String>>,
        val weeklyDoneByUserCurrent: Map<String, Set<String>>,
        val dailyTrendRows: List<DailyTrendRow>,
        val weeklyTrendRows: List<WeeklyTrendRow>,
        val perTaskRows: List<PerTaskRow>,
        val fullFastDailyRows: List<FullFastDailyRow>,
        val excludeInactiveZeroPoints: Boolean,
        val totalRegisteredBeforeFilter: Int,
        val excludedInactiveCount: Int
    )

    private data class EffectiveExcelScope(
        val effectiveInput: AdminExcelReportInput,
        val totalRegisteredBeforeFilter: Int,
        val excludedInactiveCount: Int
    )

    private fun resolveEffectiveScope(input: AdminExcelReportInput): EffectiveExcelScope {
        val totalBefore = input.users.size
        val today = FastDate.today()
        val isTrialNow = FastCalendar.isTrialMode(today)
        val activeUserIds = HashSet<String>()

        input.submissions.forEach { s ->
            if (ReferralEngine.isSystemOrBonusSubmission(s)) return@forEach
            val st = SubmissionStatus.fromKey(s.status)
            if (st != SubmissionStatus.APPROVED && st != SubmissionStatus.PENDING) return@forEach
            if (!isTrialNow && !FastCalendar.isOfficialSubmission(s)) return@forEach
            activeUserIds.add(s.userId)
        }
        input.leaderboard.forEach { e ->
            if (e.totalApprovedPoints > 0 || e.user.bonusPoints > 0) {
                activeUserIds.add(e.user.id)
            }
        }
        input.users.forEach { u ->
            if (u.bonusPoints > 0) activeUserIds.add(u.id)
        }

        val inactiveCount = input.users.count { it.id !in activeUserIds }
        if (!input.excludeInactiveZeroPoints) {
            return EffectiveExcelScope(
                effectiveInput = input,
                totalRegisteredBeforeFilter = totalBefore,
                excludedInactiveCount = inactiveCount
            )
        }

        val filteredUsers = input.users.filter { it.id in activeUserIds }
        val filteredLeaderboard = input.leaderboard.filter { it.user.id in activeUserIds }
        return EffectiveExcelScope(
            effectiveInput = input.copy(
                users = filteredUsers,
                leaderboard = filteredLeaderboard
            ),
            totalRegisteredBeforeFilter = totalBefore,
            excludedInactiveCount = inactiveCount
        )
    }

    private fun computeDataset(
        input: AdminExcelReportInput,
        totalRegisteredBeforeFilter: Int = input.users.size,
        excludedInactiveCount: Int = 0
    ): ComputedDataset {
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
        fun isKiahkTasbehaTask(task: ChallengeTask): Boolean =
            task.id == "task_kiahk_tasbeha" || task.title.contains("كيهك")

        val taskById = input.tasks.associateBy { it.id }

        val nonBonusSubmissions = input.submissions.filter { !ReferralEngine.isSystemOrBonusSubmission(it) }
        val approvedNonBonus = nonBonusSubmissions.filter { SubmissionStatus.fromKey(it.status) == SubmissionStatus.APPROVED }
        val pendingNonBonus = nonBonusSubmissions.filter { SubmissionStatus.fromKey(it.status) == SubmissionStatus.PENDING }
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

            val dayActiveDailyCount = max(
                activeDailyTasks.count { !FastCalendar.isTaskLiturgicallySuspended(it, d) },
                1
            )
            dailyTrendRows.add(
                DailyTrendRow(
                    iso = iso,
                    label = d.toShortArabicLabel(),
                    allValidPct = ((validPairs.size * 100.0) / (safeUsersCount * dayActiveDailyCount)).roundToInt().coerceIn(0, 100),
                    approvedPct = ((approvedPairs.size * 100.0) / (safeUsersCount * dayActiveDailyCount)).roundToInt().coerceIn(0, 100),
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

            val weekWeeklyDenom = max(
                activeWeeklyTasks.count { !(w == 1 && isKiahkTasbehaTask(it)) },
                1
            )

            weeklyTrendRows.add(
                WeeklyTrendRow(
                    key = weekKey,
                    label = "الأسبوع $w",
                    weeklyAllPct = ((weeklyAll.size * 100.0) / (safeUsersCount * weekWeeklyDenom)).roundToInt().coerceIn(0, 100),
                    weeklyApprovedPct = ((weeklyApproved.size * 100.0) / (safeUsersCount * weekWeeklyDenom)).roundToInt().coerceIn(0, 100),
                    dailyAvgPct = ((dailyAll.size * 100.0) / (safeUsersCount * safeDailyCount * elapsedDays)).roundToInt().coerceIn(0, 100),
                    weeklyCompleted = weeklyAll.size,
                    dailyCompleted = dailyAll.size,
                    activeYouth = weekUsers.size,
                    activeYouthPct = ((weekUsers.size * 100.0) / safeUsersCount).roundToInt().coerceIn(0, 100),
                    approvedPointsInWeek = weekApprovedPoints
                )
            )
        }

        // 3) Per-Task Cumulative Achievement Analytics (from Challenge Start Date -> Report Export Date)
        val elapsedFastDays = if (isTrialNow) 1 else max(1, FastCalendar.currentFastDayIndex(today))
        val elapsedWeeks = if (isTrialNow) 1 else max(1, currentWeek)

        val effectiveUserIdSet = input.users.map { it.id }.toHashSet()

        val perTaskRows = sortedTasks.map { task ->
            var allTimeApproved = 0
            var allTimePending = 0
            var allTimeRejected = 0
            val approvedYouthIds = HashSet<String>()
            val taskFreq = TaskFrequency.fromKey(task.frequency)

            for (s in nonBonusSubmissions) {
                if (s.taskId != task.id) continue
                if (!isTrialNow && !FastCalendar.isOfficialSubmission(s)) continue
                when (SubmissionStatus.fromKey(s.status)) {
                    SubmissionStatus.APPROVED -> {
                        allTimeApproved += 1
                        if (s.userId in effectiveUserIdSet) {
                            approvedYouthIds.add(s.userId)
                        }
                    }
                    SubmissionStatus.PENDING -> allTimePending += 1
                    SubmissionStatus.REJECTED -> allTimeRejected += 1
                }
            }

            val expectedPeriodsPerUser = when (taskFreq) {
                TaskFrequency.DAILY -> {
                    if (isTrialNow) {
                        1
                    } else {
                        var activeDays = 0
                        for (dayOffset in 0 until elapsedFastDays) {
                            val d = FastCalendar.START_DATE.plusDays(dayOffset)
                            if (!FastCalendar.isTaskLiturgicallySuspended(task, d)) {
                                activeDays += 1
                            }
                        }
                        max(activeDays, 1)
                    }
                }
                TaskFrequency.WEEKLY -> {
                    // Kiahk Tasbeha begins in Week 2 and runs through Week 5 (4 weeks max)
                    if (isKiahkTasbehaTask(task)) {
                        if (isTrialNow) 0 else min(4, max(0, elapsedWeeks - 1))
                    } else {
                        elapsedWeeks
                    }
                }
                TaskFrequency.ONCE -> 1
            }

            val expectedTotal = input.users.size * expectedPeriodsPerUser
            val cumulativeAchievementPct = if (expectedTotal > 0) {
                ((allTimeApproved * 100.0) / expectedTotal).roundToInt().coerceIn(0, 100)
            } else {
                0
            }

            PerTaskRow(
                task = task,
                expectedPeriodsPerUser = expectedPeriodsPerUser,
                expectedTotal = expectedTotal,
                cumulativeAchievementPct = cumulativeAchievementPct,
                activeYouthCount = approvedYouthIds.size,
                allTimeApproved = allTimeApproved,
                allTimePending = allTimePending,
                allTimeRejected = allTimeRejected
            )
        }

        // 4) Full Fast Daily Progress (30 Nov 2026 -> 5 Jan 2027, all 37 days)
        val userCreatedIsos = input.users.map { u ->
            if (u.createdAt <= 0L) {
                FastCalendar.START_DATE.toIsoString()
            } else {
                val cal = Calendar.getInstance().apply { timeInMillis = u.createdAt }
                String.format(
                    Locale.US,
                    "%04d-%02d-%02d",
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH)
                )
            }
        }
        val fullFastDailyRows = mutableListOf<FullFastDailyRow>()
        for (dayOffset in 0 until FastCalendar.FAST_DAYS_COUNT) {
            val d = FastCalendar.START_DATE.plusDays(dayOffset)
            val iso = d.toIsoString()
            val validPairs = mutableSetOf<String>()
            val activeYouthSet = mutableSetOf<String>()

            for (s in validSubmissions) {
                if (inferFrequency(s, taskById) != TaskFrequency.DAILY) continue
                val sIso = extractSubmissionIsoDate(s)
                if (sIso == iso || s.periodKey == iso || s.periodKey == "TRIAL_$iso") {
                    validPairs.add("${s.userId}::${s.taskId}")
                    activeYouthSet.add(s.userId)
                }
            }

            val isFutureDay = iso > todayIso && activeYouthSet.isEmpty()
            val registeredUsers = if (isFutureDay) 0 else userCreatedIsos.count { it <= iso }

            val dayActiveDailyCount = max(
                activeDailyTasks.count { !FastCalendar.isTaskLiturgicallySuspended(it, d) },
                1
            )
            fullFastDailyRows.add(
                FullFastDailyRow(
                    iso = iso,
                    label = d.toShortArabicLabel(),
                    participationPct = ((activeYouthSet.size * 100.0) / safeUsersCount).roundToInt().coerceIn(0, 100),
                    completionPct = ((validPairs.size * 100.0) / (safeUsersCount * dayActiveDailyCount)).roundToInt().coerceIn(0, 100),
                    activeYouth = activeYouthSet.size,
                    completedTasks = validPairs.size,
                    registeredUsers = registeredUsers
                )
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
            nonBonusSubmissions = nonBonusSubmissions,
            validSubmissions = validSubmissions,
            approvedNonBonus = approvedNonBonus,
            pendingNonBonus = pendingNonBonus,
            dailyDoneByUserToday = dailyDoneMap,
            weeklyDoneByUserCurrent = weeklyDoneMap,
            dailyTrendRows = dailyTrendRows,
            weeklyTrendRows = weeklyTrendRows,
            perTaskRows = perTaskRows,
            fullFastDailyRows = fullFastDailyRows,
            excludeInactiveZeroPoints = input.excludeInactiveZeroPoints,
            totalRegisteredBeforeFilter = totalRegisteredBeforeFilter,
            excludedInactiveCount = excludedInactiveCount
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

        pushBanner("تقرير تقييم تحدي «طريق المزود» — صوم الميلاد المجيد")
        pushHeaders("البيان", "القيمة", "تفاصيل", "الحالة")

        val metaRows = listOf(
            arrayOf(
                "تاريخ استخراج التقرير",
                ds.today.toDisplayString(),
                ds.today.toShortArabicLabel(),
                if (ds.isTrialNow) "الوضع التجريبي" else "الوضع الرسمي",
                if (ds.isTrialNow) "8" else "6"
            ),
            arrayOf(
                "التقدم في الصوم",
                if (ds.isTrialNow) "قبل البداية (تجريبي)" else "اليوم ${FastCalendar.currentFastDayIndex(ds.today)} من ${FastCalendar.FAST_DAYS_COUNT}",
                "الأسبوع ${ds.currentWeek} من ${FastCalendar.TOTAL_WEEKS}",
                "متبقي ${FastCalendar.daysRemainingToFeast(ds.today)} يوم للعيد",
                "6"
            ),
            arrayOf(
                "المسابقة الأسبوعية النشطة",
                sanitizeUserText(input.appConfig?.weeklyQuizTitle ?: "الأسبوع ${ds.currentWeek}"),
                "المهام المفعّلة: ${ds.activeTasks.size}",
                "${ds.activeDailyTasks.size} يومية • ${ds.activeWeeklyTasks.size} أسبوعية",
                "2"
            ),
            arrayOf(
                "نطاق المشاركين في التقرير",
                if (ds.excludeInactiveZeroPoints) {
                    "المتفاعلون فقط (${input.users.size} شاب)"
                } else {
                    "جميع المسجلين (${input.users.size} شاب)"
                },
                if (ds.excludeInactiveZeroPoints) {
                    "تم عزل ${ds.excludedInactiveCount} بصفر نقاط (من أصل ${ds.totalRegisteredBeforeFilter})"
                } else {
                    "يشمل ${ds.excludedInactiveCount} مسجلين بصفر نقاط"
                },
                if (ds.excludeInactiveZeroPoints) "معزول" else "شامل",
                if (ds.excludeInactiveZeroPoints) "8" else "6"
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
        pushBanner("المؤشرات الرئيسية للتقييم")
        pushHeaders("المؤشر", "العدد / القيمة", "النسبة المئوية", "ملاحظات مختصرة")

        data class KpiItem(val label: String, val valueNum: Int, val pct: Int?, val note: String)

        val nonBonusTotal = ds.nonBonusSubmissions.size
        val kpis = listOf(
            KpiItem(
                "إجمالي الشباب المسجلين",
                input.users.size,
                null,
                "إجمالي المشتركين في التحدي"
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
                "تفاعل ${todayRow?.activeYouth ?: 0} من ${input.users.size} شاب اليوم"
            ),
            KpiItem(
                if (ds.isTrialNow) "الالتزام الأسبوعي (تجريبي)" else "الالتزام الأسبوعي (الأسبوع ${ds.currentWeek})",
                currentWeekRow?.weeklyCompleted ?: 0,
                currentWeekRow?.weeklyAllPct ?: 0,
                "من إجمالي ${ds.activeWeeklyTasks.size} مهام أسبوعية مفعّلة"
            ),
            KpiItem(
                "إجمالي المهام المعتمدة",
                ds.approvedNonBonus.size,
                if (nonBonusTotal > 0) ((ds.approvedNonBonus.size * 100.0) / nonBonusTotal).roundToInt() else 0,
                if (ds.pendingNonBonus.isNotEmpty()) {
                    "قيد المراجعة حالياً: ${ds.pendingNonBonus.size} مشاركة"
                } else {
                    "كل المشاركات تمت مراجعتها"
                }
            ),
            KpiItem(
                "إجمالي النقاط المعتمدة",
                totalApprovedPointsAll,
                null,
                "متوسط $avgPointsPerYouth نقطة لكل شاب • بونص يدوي: $totalBonusPointsAll"
            ),
            KpiItem(
                "المؤهلون لجوائز عيد الميلاد",
                prizeEligibleCount,
                ((prizeEligibleCount * 100.0) / safeUsersCount).roundToInt().coerceIn(0, 100),
                if (topLeader != null) {
                    val tieSuffix = if (topLeader.isTied && topLeader.tiedCount > 1) " (+${topLeader.tiedCount - 1} مكرر)" else ""
                    "المركز الأول حالياً: ${sanitizeUserText(topLeader.user.fullName)}$tieSuffix (${topLeader.totalApprovedPoints} نقطة)"
                } else {
                    "أفضل 10 مراكز برصيد نقاط أكبر من صفر"
                }
            ),
            *run {
                val delStats = computeDeletedUsersAnalytics(
                    records = resolveDeletedUsersList(input),
                    activeRegisteredCount = ds.totalRegisteredBeforeFilter
                )
                arrayOf(
                    KpiItem(
                        "نسبة الاحتفاظ والاستمرار بالتحدي",
                        delStats.activeCount,
                        delStats.retentionPct,
                        "${delStats.activeCount} مستمرون من إجمالي ${delStats.totalHistorical} مشترك دخلوا التحدي"
                    ),
                    KpiItem(
                        "إجمالي المحذوفين (نسبة التسرب)",
                        delStats.totalDeleted,
                        delStats.attritionPct,
                        if (delStats.totalDeleted > 0) {
                            "تلقائي: ${delStats.autoCount} • يدوي: ${delStats.manualCount} • التفاصيل بصفحة «المحذوفين ومؤشراتهم»"
                        } else {
                            "لا يوجد محذوفون حتى الآن — نسبة استمرار 100%"
                        }
                    )
                )
            }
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
            rows.add("""<row r="$r" ht="26" customHeight="1">$cells</row>""")
            r += 1
        }

        pushBlank()
        pushBanner("توزيع الممارسات الروحية حسب التكرار")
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
            colWidths = listOf(34, 24, 22, 44),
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
            "إجمالي النقاط المعتمدة",
            "نقاط البونص",
            "المهام المعتمدة",
            "التزام اليوم %",
            "التزام الأسبوع %",
            "الأهلية للجائزة"
        )

        val rows = mutableListOf(buildHeaderRow(headers))
        val totalDaily = max(ds.activeDailyTasks.size, 1)
        val totalWeekly = max(
            ds.activeWeeklyTasks.count {
                !(!ds.isTrialNow && ds.currentWeek == 1 && (it.id == "task_kiahk_tasbeha" || it.title.contains("كيهك")))
            },
            1
        )

        if (input.leaderboard.isEmpty()) {
            rows.add(buildEmptyNoticeRow(headers.size, "لا يوجد مشاركون مسجلون بعد"))
        } else {
            input.leaderboard.forEachIndexed { idx, item ->
                val rowNum = idx + 2
                val isOdd = idx % 2 == 0
                val textRight = if (isOdd) 14 else 15
                val numStyle = if (isOdd) 3 else 5
                val pctStyle = if (isOdd) 11 else 12

                val doneDaily = ds.dailyDoneByUserToday[item.user.id]?.size ?: 0
                val doneWeekly = ds.weeklyDoneByUserCurrent[item.user.id]?.size ?: 0
                val dailyPct = ((doneDaily * 100.0) / totalDaily).roundToInt().coerceIn(0, 100)
                val weeklyPct = ((doneWeekly * 100.0) / totalWeekly).roundToInt().coerceIn(0, 100)

                val isEligible = item.rank in 1..FastCalendar.TOP_PRIZE_RANKS && item.totalApprovedPoints > 0
                val prizeLabel = if (isEligible) "مؤهل للجائزة" else "مشارك"
                val prizeStyle = if (isEligible) 6 else 7

                val rankCell = if (item.isTied) {
                    strCell("A$rowNum", if (isOdd) 2 else 4, "${item.rank} مكرر")
                } else {
                    numCell("A$rowNum", numStyle, item.rank)
                }
                val cells = rankCell +
                    strCell("B$rowNum", textRight, sanitizeUserText(item.user.fullName)) +
                    numCell("C$rowNum", numStyle, item.totalApprovedPoints) +
                    numCell("D$rowNum", numStyle, item.user.bonusPoints) +
                    numCell("E$rowNum", numStyle, item.approvedTasksCount) +
                    pctCell("F$rowNum", pctStyle, dailyPct) +
                    pctCell("G$rowNum", pctStyle, weeklyPct) +
                    strCell("H$rowNum", prizeStyle, prizeLabel)
                rows.add("""<row r="$rowNum" ht="25" customHeight="1">$cells</row>""")
            }
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(14, 28, 22, 16, 17, 16, 17, 18),
            totalRows = max(input.leaderboard.size + 1, 2),
            dataBar = if (input.leaderboard.isNotEmpty()) {
                DataBarSpec("C", 2, input.leaderboard.size + 1, "A1B2C3D4-5678-4A9B-8C7D-202611300002", "FF638EC6")
            } else null
        )
    }

    /* ==================== Sheet 3: تطور الالتزام اليومي ==================== */
    private fun buildDailyTrendSheetXml(ds: ComputedDataset): String {
        val headers = listOf(
            "التاريخ",
            "اليوم",
            "نسبة الالتزام اليومي %",
            "نسبة تفاعل الشباب %",
            "الشباب المتفاعلون",
            "المهام المنجزة"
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
                pctCell("D$rowNum", pctStyle, row.userParticipationPct) +
                numCell("E$rowNum", numStyle, row.activeYouth) +
                numCell("F$rowNum", numStyle, row.completedAllValid)
            rows.add("""<row r="$rowNum" ht="25" customHeight="1">$cells</row>""")
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(16, 18, 24, 22, 20, 18),
            totalRows = max(ds.dailyTrendRows.size + 1, 2),
            dataBar = if (ds.dailyTrendRows.isNotEmpty()) {
                DataBarSpec("C", 2, ds.dailyTrendRows.size + 1, "A1B2C3D4-5678-4A9B-8C7D-202611300003", "FF1E7A4D")
            } else null
        )
    }

    /* ==================== Sheet 4: مقارنة الأسابيع ==================== */
    private fun buildWeeklyTrendSheetXml(ds: ComputedDataset): String {
        val headers = listOf(
            "الأسبوع",
            "التزام المهام الأسبوعية %",
            "متوسط الالتزام اليومي %",
            "نسبة تفاعل الشباب %",
            "الشباب المتفاعلون",
            "النقاط المعتمدة"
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
                pctCell("C$rowNum", pctStyle, row.dailyAvgPct) +
                pctCell("D$rowNum", pctStyle, row.activeYouthPct) +
                numCell("E$rowNum", numStyle, row.activeYouth) +
                numCell("F$rowNum", numStyle, row.approvedPointsInWeek)
            rows.add("""<row r="$rowNum" ht="25" customHeight="1">$cells</row>""")
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(20, 25, 24, 22, 20, 20),
            totalRows = max(ds.weeklyTrendRows.size + 1, 2),
            dataBar = if (ds.weeklyTrendRows.isNotEmpty()) {
                DataBarSpec("B", 2, ds.weeklyTrendRows.size + 1, "A1B2C3D4-5678-4A9B-8C7D-202611300004", "FFC89D4C")
            } else null
        )
    }

    /* ==================== Sheet 5: الالتزام بكل مهمة ==================== */
    private fun buildTasksAnalyticsSheetXml(ds: ComputedDataset): String {
        val headers = listOf(
            "اسم المهمة الروحية",
            "التكرار",
            "النقاط",
            "الحالة",
            "نسبة الإنجاز حتى التقرير %",
            "الشباب المتفاعلون",
            "المفترض إنجازه حتى التقرير",
            "المرات المنجزة فعلياً (المعتمدة)"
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

                val isKiahkTask = row.task.id == "task_kiahk_tasbeha" || row.task.title.contains("كيهك")
                val freqLabel = if (isKiahkTask) "أسبوعي (أ2–أ5 • 4 أسابيع)" else freq.labelAr

                val cells = strCell("A$rowNum", textRight, sanitizeUserText(row.task.title)) +
                    strCell("B$rowNum", textStyle, freqLabel) +
                    numCell("C$rowNum", numStyle, row.task.points) +
                    strCell("D$rowNum", if (row.task.isActive) 6 else 7, if (row.task.isActive) "مفعّلة" else "موقوفة") +
                    pctCell("E$rowNum", pctStyle, row.cumulativeAchievementPct) +
                    numCell("F$rowNum", numStyle, row.activeYouthCount) +
                    numCell("G$rowNum", numStyle, row.expectedTotal) +
                    numCell("H$rowNum", numStyle, row.allTimeApproved)
                rows.add("""<row r="$rowNum" ht="26" customHeight="1">$cells</row>""")
            }
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(34, 24, 12, 13, 26, 20, 24, 26),
            totalRows = max(ds.perTaskRows.size + 1, 2),
            dataBar = if (ds.perTaskRows.isNotEmpty()) {
                DataBarSpec("E", 2, ds.perTaskRows.size + 1, "A1B2C3D4-5678-4A9B-8C7D-202611300005", "FF13313D")
            } else null
        )
    }

    /* ==================== Sheet 6: الرسم البياني اليومي (30 نوفمبر - 5 يناير) ==================== */
    private fun buildFullFastChartSheetXml(ds: ComputedDataset): String {
        val headers = listOf(
            "التاريخ",
            "اليوم",
            "نسبة المشاركة %",
            "نسبة الإنجاز %",
            "الشباب المتفاعلون",
            "المهام المنجزة",
            "عدد المشتركين"
        )
        val rows = mutableListOf(buildHeaderRow(headers))
        ds.fullFastDailyRows.forEachIndexed { idx, row ->
            val rowNum = idx + 2
            val isOdd = idx % 2 == 0
            val textStyle = if (isOdd) 2 else 4
            val numStyle = if (isOdd) 3 else 5
            val pctStyle = if (isOdd) 11 else 12

            val cells = strCell("A$rowNum", textStyle, row.iso) +
                strCell("B$rowNum", textStyle, row.label) +
                pctCell("C$rowNum", pctStyle, row.participationPct) +
                pctCell("D$rowNum", pctStyle, row.completionPct) +
                numCell("E$rowNum", numStyle, row.activeYouth) +
                numCell("F$rowNum", numStyle, row.completedTasks) +
                numCell("G$rowNum", numStyle, row.registeredUsers)
            rows.add("""<row r="$rowNum" ht="24" customHeight="1">$cells</row>""")
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(15, 16, 18, 17, 18, 16, 16),
            totalRows = max(ds.fullFastDailyRows.size + 1, 2),
            drawingRelId = "rId1"
        )
    }

    private fun buildFullFastChartXml(ds: ComputedDataset): String {
        val rows = ds.fullFastDailyRows
        val count = rows.size
        val endRow = count + 1
        val escapedSheetRef = "'${escapeXml(FULL_FAST_CHART_SHEET_NAME)}'"

        val catPoints = rows.mapIndexed { i, row ->
            """            <c:pt idx="$i"><c:v>${escapeXml(row.label)}</c:v></c:pt>"""
        }.joinToString("\n")

        val participationPoints = rows.mapIndexed { i, row ->
            val dec = String.format(Locale.US, "%.3f", row.participationPct.coerceIn(0, 100) / 100.0)
                .trimEnd('0').trimEnd('.')
            """            <c:pt idx="$i"><c:v>$dec</c:v></c:pt>"""
        }.joinToString("\n")

        val completionPoints = rows.mapIndexed { i, row ->
            val dec = String.format(Locale.US, "%.3f", row.completionPct.coerceIn(0, 100) / 100.0)
                .trimEnd('0').trimEnd('.')
            """            <c:pt idx="$i"><c:v>$dec</c:v></c:pt>"""
        }.joinToString("\n")

        val subscribersPoints = rows.mapIndexed { i, row ->
            """            <c:pt idx="$i"><c:v>${row.registeredUsers}</c:v></c:pt>"""
        }.joinToString("\n")

        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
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
              <c:f>$escapedSheetRef!${'$'}C${'$'}1</c:f>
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
              <c:f>$escapedSheetRef!${'$'}B${'$'}2:${'$'}B${'$'}$endRow</c:f>
              <c:strCache>
                <c:ptCount val="$count"/>
$catPoints
              </c:strCache>
            </c:strRef>
          </c:cat>
          <c:val>
            <c:numRef>
              <c:f>$escapedSheetRef!${'$'}C${'$'}2:${'$'}C${'$'}$endRow</c:f>
              <c:numCache>
                <c:formatCode>0%</c:formatCode>
                <c:ptCount val="$count"/>
$participationPoints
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
              <c:f>$escapedSheetRef!${'$'}D${'$'}1</c:f>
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
              <c:f>$escapedSheetRef!${'$'}B${'$'}2:${'$'}B${'$'}$endRow</c:f>
              <c:strCache>
                <c:ptCount val="$count"/>
$catPoints
              </c:strCache>
            </c:strRef>
          </c:cat>
          <c:val>
            <c:numRef>
              <c:f>$escapedSheetRef!${'$'}D${'$'}2:${'$'}D${'$'}$endRow</c:f>
              <c:numCache>
                <c:formatCode>0%</c:formatCode>
                <c:ptCount val="$count"/>
$completionPoints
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
              <c:f>$escapedSheetRef!${'$'}G${'$'}1</c:f>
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
              <c:f>$escapedSheetRef!${'$'}B${'$'}2:${'$'}B${'$'}$endRow</c:f>
              <c:strCache>
                <c:ptCount val="$count"/>
$catPoints
              </c:strCache>
            </c:strRef>
          </c:cat>
          <c:val>
            <c:numRef>
              <c:f>$escapedSheetRef!${'$'}G${'$'}2:${'$'}G${'$'}$endRow</c:f>
              <c:numCache>
                <c:formatCode>0</c:formatCode>
                <c:ptCount val="$count"/>
$subscribersPoints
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
</c:chartSpace>"""
    }

    private const val DRAWING_1_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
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
</xdr:wsDr>"""

    private const val DRAWING_1_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/chart" Target="../charts/chart1.xml"/>
</Relationships>"""

    private const val SHEET_6_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing" Target="../drawings/drawing1.xml"/>
</Relationships>"""

    private fun buildContentTypesXml(sheetCount: Int, includeChart: Boolean = true): String {
        val overrides = (1..sheetCount).joinToString("\n") { i ->
            """  <Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        val chartOverrides = if (includeChart) {
            """
  <Override PartName="/xl/drawings/drawing1.xml" ContentType="application/vnd.openxmlformats-officedocument.drawing+xml"/>
  <Override PartName="/xl/charts/chart1.xml" ContentType="application/vnd.openxmlformats-officedocument.drawingml.chart+xml"/>"""
        } else ""
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
$overrides
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>$chartOverrides
</Types>"""
    }

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun buildWorkbookXml(names: List<String> = sheetNames): String {
        val sheets = names.mapIndexed { i, name ->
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

    private fun resolveDeletedUsersList(
        input: AdminExcelReportInput
    ): List<OfficialReadingPlan.DeletedUserRecord> {
        val raw = if (input.deletedUsers.isNotEmpty()) {
            input.deletedUsers
        } else {
            input.appConfig?.let { OfficialReadingPlan.getDeletedUsers(it) }.orEmpty()
        }
        return raw.sortedByDescending { it.deletedAt }
    }

    private data class DeletedUsersAnalytics(
        val totalDeleted: Int,
        val activeCount: Int,
        val totalHistorical: Int,
        val retentionPct: Int,
        val attritionPct: Int,
        val autoCount: Int,
        val autoPct: Int,
        val manualCount: Int,
        val manualPct: Int,
        val neverStartedCount: Int,
        val neverStartedPct: Int,
        val startedThenStoppedCount: Int,
        val startedThenStoppedPct: Int,
        val highEffortDropOffCount: Int,
        val highEffortDropOffPct: Int,
        val avgDaysStayed: Int,
        val avgInactiveDays: Int,
        val totalLostPoints: Int,
        val avgLostPoints: Int,
        val totalLostTasks: Int,
        val avgLostTasks: Int,
        val totalLostBonus: Int,
        val topDeletedUser: OfficialReadingPlan.DeletedUserRecord?,
        val peakDeletionDateLabel: String,
        val peakDeletionDateCount: Int,
        val recommendation: String
    )

    private fun computeDeletedUsersAnalytics(
        records: List<OfficialReadingPlan.DeletedUserRecord>,
        activeRegisteredCount: Int
    ): DeletedUsersAnalytics {
        val totalDeleted = records.size
        val activeCount = activeRegisteredCount.coerceAtLeast(0)
        val totalHistorical = activeCount + totalDeleted
        val retentionPct = if (totalHistorical > 0) {
            ((activeCount * 100.0) / totalHistorical).roundToInt().coerceIn(0, 100)
        } else {
            100
        }
        val attritionPct = if (totalHistorical > 0) (100 - retentionPct).coerceAtLeast(0) else 0

        var autoCount = 0
        var manualCount = 0
        var neverStartedCount = 0
        var startedThenStoppedCount = 0
        var highEffortDropOffCount = 0
        var stayedDaysSum = 0L
        var stayedDaysValidCount = 0
        var inactiveDaysSum = 0
        var totalLostPoints = 0
        var totalLostTasks = 0
        var totalLostBonus = 0
        var topDeletedUser: OfficialReadingPlan.DeletedUserRecord? = null
        val dateCounts = LinkedHashMap<String, Int>()

        for (rec in records) {
            if (rec.reason == OfficialReadingPlan.DeletionReason.AUTO_INACTIVITY) {
                autoCount += 1
            } else {
                manualCount += 1
            }
            val pts = rec.totalApprovedPoints.coerceAtLeast(0)
            val tasks = rec.approvedTasksCount.coerceAtLeast(0)
            val bonus = rec.bonusPoints
            val started = tasks > 0 || pts > 0
            if (!started) {
                neverStartedCount += 1
            } else {
                startedThenStoppedCount += 1
                if (pts >= 500 || tasks >= 5) {
                    highEffortDropOffCount += 1
                }
            }
            if (rec.createdAt > 0L && rec.deletedAt >= rec.createdAt) {
                val days = ((rec.deletedAt - rec.createdAt) / 86_400_000.0).roundToInt().coerceAtLeast(0)
                stayedDaysSum += days
                stayedDaysValidCount += 1
            }
            inactiveDaysSum += rec.inactiveDays.coerceAtLeast(0)
            totalLostPoints += pts
            totalLostTasks += tasks
            totalLostBonus += bonus

            val currentTop = topDeletedUser
            if (currentTop == null ||
                pts > currentTop.totalApprovedPoints ||
                (pts == currentTop.totalApprovedPoints && tasks > currentTop.approvedTasksCount)
            ) {
                topDeletedUser = rec
            }

            val delDate = formatEpochDateAr(rec.deletedAt)
            if (delDate != "-") {
                dateCounts[delDate] = (dateCounts[delDate] ?: 0) + 1
            }
        }

        var peakDate = "-"
        var peakCount = 0
        for ((dateStr, cnt) in dateCounts) {
            if (cnt > peakCount) {
                peakCount = cnt
                peakDate = dateStr
            }
        }

        val safeDel = max(totalDeleted, 1)
        val autoPct = if (totalDeleted > 0) ((autoCount * 100.0) / safeDel).roundToInt() else 0
        val manualPct = if (totalDeleted > 0) (100 - autoPct).coerceAtLeast(0) else 0
        val neverStartedPct = if (totalDeleted > 0) ((neverStartedCount * 100.0) / safeDel).roundToInt() else 0
        val startedThenStoppedPct = if (totalDeleted > 0) (100 - neverStartedPct).coerceAtLeast(0) else 0
        val highEffortPct = if (totalDeleted > 0) ((highEffortDropOffCount * 100.0) / safeDel).roundToInt() else 0
        val avgDaysStayed = if (stayedDaysValidCount > 0) (stayedDaysSum.toDouble() / stayedDaysValidCount).roundToInt() else 0
        val avgInactiveDays = if (totalDeleted > 0) (inactiveDaysSum.toDouble() / safeDel).roundToInt() else 0
        val avgLostPoints = if (totalDeleted > 0) (totalLostPoints.toDouble() / safeDel).roundToInt() else 0
        val avgLostTasks = if (totalDeleted > 0) (totalLostTasks.toDouble() / safeDel).roundToInt() else 0

        val recommendation = when {
            totalDeleted == 0 -> "ممتاز — لا توجد حالات حذف حتى الآن، استمر في التشجيع اليومي."
            highEffortDropOffCount > 0 ->
                "أولوية قصوى للتواصل الرعوي: يوجد $highEffortDropOffCount مشتركاً بذلوا مجهوداً عالياً (≥500 نقطة أو ≥5 مهام) ثم توقفوا — يُنصح بالتواصل معهم واسترجاع سجلهم بنفس نقاطهم."
            neverStartedPct >= 60 ->
                "أغلب المحذوفين ($neverStartedPct%) سجّلوا ولم يبدأوا أي مهمة — يُنصح بإرسال رسالة ترحيب سريعة وشرح بسيط لأول مهمة خلال أول 24 ساعة من التسجيل."
            startedThenStoppedCount > 0 ->
                "يوجد $startedThenStoppedCount مشتركاً بدأوا بالفعل ثم توقفوا — المتابعة الشخصية في اليوم 3 و 4 ترفع نسبة الاستمرار وتمنع الحذف التلقائي."
            else ->
                "نسبة الاستمرار $retentionPct% — المتابعة الدورية للخاملين تحافظ على حماس التحدي."
        }

        return DeletedUsersAnalytics(
            totalDeleted = totalDeleted,
            activeCount = activeCount,
            totalHistorical = totalHistorical,
            retentionPct = retentionPct,
            attritionPct = attritionPct,
            autoCount = autoCount,
            autoPct = autoPct,
            manualCount = manualCount,
            manualPct = manualPct,
            neverStartedCount = neverStartedCount,
            neverStartedPct = neverStartedPct,
            startedThenStoppedCount = startedThenStoppedCount,
            startedThenStoppedPct = startedThenStoppedPct,
            highEffortDropOffCount = highEffortDropOffCount,
            highEffortDropOffPct = highEffortPct,
            avgDaysStayed = avgDaysStayed,
            avgInactiveDays = avgInactiveDays,
            totalLostPoints = totalLostPoints,
            avgLostPoints = avgLostPoints,
            totalLostTasks = totalLostTasks,
            avgLostTasks = avgLostTasks,
            totalLostBonus = totalLostBonus,
            topDeletedUser = topDeletedUser,
            peakDeletionDateLabel = peakDate,
            peakDeletionDateCount = peakCount,
            recommendation = recommendation
        )
    }

    /* ==================== Sheet 7: المحذوفين ومؤشراتهم ==================== */
    private fun buildDeletedUsersSummaryAndListSheetXml(
        records: List<OfficialReadingPlan.DeletedUserRecord>,
        activeRegisteredCount: Int
    ): String {
        val sorted = records.sortedByDescending { it.deletedAt }
        val stats = computeDeletedUsersAnalytics(sorted, activeRegisteredCount)
        val rows = mutableListOf<String>()
        var r = 1
        val totalCols = 16

        fun pushFullBanner(title: String) {
            val cells = (0 until totalCols).joinToString("") { i ->
                strCell("${colLetter(i)}$r", 10, if (i == 0) title else "")
            }
            rows.add("""<row r="$r" ht="30" customHeight="1">$cells</row>""")
            r += 1
        }

        fun pushBlank() {
            rows.add("""<row r="$r" ht="14" customHeight="1"></row>""")
            r += 1
        }

        // Section 1: Coordinator KPIs Summary
        pushFullBanner("مؤشرات وتحليل المحذوفين والاحتفاظ بالتحدي — لمسؤول التحدي")
        rows.add(
            """<row r="$r" ht="26" customHeight="1">""" +
                strCell("A$r", 1, "#") +
                strCell("B$r", 1, "المؤشر الإداري والرعوي") +
                strCell("C$r", 1, "العدد / القيمة") +
                strCell("D$r", 1, "النسبة %") +
                strCell("E$r", 1, "الدلالة والتوصية لمسؤول التحدي") +
                (5 until totalCols).joinToString("") { ci -> strCell("${colLetter(ci)}$r", 1, "") } +
                "</row>"
        )
        r += 1

        data class DelKpi(
            val label: String,
            val valueNum: Int? = null,
            val valueStr: String? = null,
            val pct: Int? = null,
            val note: String
        )

        val topRec = stats.topDeletedUser
        val kpiItems = listOf(
            DelKpi(
                label = "إجمالي من دخل التحدي (مستمرون + محذوفون)",
                valueNum = stats.totalHistorical,
                note = "${stats.activeCount} مستمرون حالياً + ${stats.totalDeleted} محذوفون"
            ),
            DelKpi(
                label = "نسبة الاستمرار والاحتفاظ (Retention Rate)",
                valueNum = stats.activeCount,
                pct = stats.retentionPct,
                note = "نسبة الشباب المستمرين في التحدي من إجمالي كل من سجّل"
            ),
            DelKpi(
                label = "إجمالي المحذوفين ونسبة التسرب (Attrition Rate)",
                valueNum = stats.totalDeleted,
                pct = stats.attritionPct,
                note = "إجمالي الحسابات المحذوفة (تلقائياً أو يدوياً) حتى ${FastDate.today().toIsoString()}"
            ),
            DelKpi(
                label = "حذف تلقائي (تجاوز 5 أيام بدون تفاعل)",
                valueNum = stats.autoCount,
                pct = stats.autoPct,
                note = "حُذفوا تلقائياً بعد تنبيه اليوم 4 واليوم 5 بدون إكمال أي مهمة"
            ),
            DelKpi(
                label = "حذف يدوي (بواسطة الأدمن)",
                valueNum = stats.manualCount,
                pct = stats.manualPct,
                note = "حسابات مكررة أو تجريبية أو محذوفة يدوياً من لوحة الخدام"
            ),
            DelKpi(
                label = "لم يبدأوا أي مهمة (0 مهام و0 نقاط)",
                valueNum = stats.neverStartedCount,
                pct = stats.neverStartedPct,
                note = "مؤشر على تسجيل فضولي أو حاجة لتشجيع أسرع في أول 24 ساعة"
            ),
            DelKpi(
                label = "بدأوا التحدي ثم توقفوا (أولوية للمتابعة)",
                valueNum = stats.startedThenStoppedCount,
                pct = stats.startedThenStoppedPct,
                note = "أنسب فئة للتواصل الشخصي وإعادة إدماجهم بزر «استرجاع للسجل»"
            ),
            DelKpi(
                label = "ذوو مجهود عالٍ قبل التوقف (≥500 نقطة أو ≥5 مهام)",
                valueNum = stats.highEffortDropOffCount,
                pct = stats.highEffortDropOffPct,
                note = "أبطال بدأوا بقوة ثم انقطعوا — أولوية قصوى للافتقاد والاسترجاع"
            ),
            DelKpi(
                label = "متوسط مدة البقاء في التحدي قبل الحذف (أيام)",
                valueNum = stats.avgDaysStayed,
                note = "متوسط الأيام من تاريخ الاشتراك حتى تاريخ الحذف"
            ),
            DelKpi(
                label = "متوسط أيام عدم التفاعل وقت الحذف",
                valueNum = stats.avgInactiveDays,
                note = "متوسط أيام الانقطاع التي سبقت الحذف"
            ),
            DelKpi(
                label = "إجمالي النقاط المعتمدة المفقودة بالحذف",
                valueNum = stats.totalLostPoints,
                note = "متوسط ${stats.avgLostPoints} نقطة لكل محذوف • بونص مفقود: ${stats.totalLostBonus}"
            ),
            DelKpi(
                label = "إجمالي المهام المعتمدة المفقودة بالحذف",
                valueNum = stats.totalLostTasks,
                note = "متوسط ${stats.avgLostTasks} مهمة معتمدة لكل محذوف"
            ),
            DelKpi(
                label = "أعلى محذوف نقاطاً (أولوية قصوى للافتقاد)",
                valueStr = if (topRec != null) "${sanitizeUserText(topRec.fullName)} (${topRec.totalApprovedPoints} نقطة)" else "-",
                note = if (topRec != null) {
                    "موبايل: ${sanitizeUserText(topRec.phone.ifBlank { "-" })} • مهام معتمدة: ${topRec.approvedTasksCount}"
                } else {
                    "لا يوجد محذوفون حتى الآن"
                }
            ),
            DelKpi(
                label = "أكثر يوم شهد حالات حذف",
                valueStr = if (stats.peakDeletionDateCount > 0) {
                    "${stats.peakDeletionDateLabel} (${stats.peakDeletionDateCount} محذوف)"
                } else {
                    "-"
                },
                note = stats.recommendation
            )
        )

        kpiItems.forEachIndexed { idx, item ->
            val isOdd = idx % 2 == 0
            val textRight = if (isOdd) 14 else 15
            val numStyle = if (isOdd) 3 else 5
            val pctStyle = if (isOdd) 11 else 12
            val centerText = if (isOdd) 2 else 4
            val valCell = if (item.valueNum != null) {
                numCell("C$r", numStyle, item.valueNum)
            } else {
                strCell("C$r", 13, item.valueStr ?: "-")
            }
            val pctXml = if (item.pct != null) {
                pctCell("D$r", pctStyle, item.pct)
            } else {
                strCell("D$r", centerText, "-")
            }
            rows.add(
                """<row r="$r" ht="25" customHeight="1">""" +
                    numCell("A$r", numStyle, idx + 1) +
                    strCell("B$r", textRight, item.label) +
                    valCell +
                    pctXml +
                    strCell("E$r", textRight, item.note) +
                    (5 until totalCols).joinToString("") { ci -> strCell("${colLetter(ci)}$r", centerText, "") } +
                    "</row>"
            )
            r += 1
        }

        pushBlank()

        // Section 2: Full Detailed Deleted Participants Table
        pushFullBanner("السجل التفصيلي الكامل للمحذوفين (${sorted.size} مشترك — مرتّب من الأحدث)")
        val detailHeaders = listOf(
            "#",
            "الاسم الكامل",
            "رقم الموبايل",
            "كود الشير",
            "تصنيف النشاط قبل الحذف",
            "نوع الحذف",
            "تاريخ الحذف",
            "وقت الحذف",
            "تاريخ الاشتراك",
            "أيام البقاء",
            "أيام عدم التفاعل",
            "آخر نشاط",
            "النقاط وقت الحذف",
            "المهام المعتمدة",
            "البونص",
            "سبب الحذف بالتفصيل"
        )
        rows.add(
            """<row r="$r" ht="26" customHeight="1">${
                detailHeaders.mapIndexed { i, h -> strCell("${colLetter(i)}$r", 1, h) }.joinToString("")
            }</row>"""
        )
        r += 1

        if (sorted.isEmpty()) {
            rows.add(
                """<row r="$r" ht="24" customHeight="1">""" +
                    strCell("A$r", 7, "-") +
                    strCell("B$r", 7, "لا يوجد مشتركين محذوفين حتى الآن — نسبة الاستمرار 100% 🎉") +
                    detailHeaders.drop(2).mapIndexed { idx, _ -> strCell("${colLetter(idx + 2)}$r", 7, "-") }
                        .joinToString("") +
                    "</row>"
            )
            r += 1
        } else {
            sorted.forEachIndexed { idx, rec ->
                val isOdd = idx % 2 == 0
                val textCenter = if (isOdd) 2 else 4
                val textRight = if (isOdd) 14 else 15
                val numStyle = if (isOdd) 3 else 5
                val isAuto = rec.reason == OfficialReadingPlan.DeletionReason.AUTO_INACTIVITY
                val reasonBadge = if (isAuto) "حذف تلقائي (عدم تفاعل)" else "حذف يدوي (الأدمن)"
                val reasonStyle = if (isAuto) 9 else 8
                val pts = rec.totalApprovedPoints.coerceAtLeast(0)
                val tasks = rec.approvedTasksCount.coerceAtLeast(0)
                val activityTier = when {
                    pts >= 500 || tasks >= 5 -> "بدأ ثم توقف (مجهود عالٍ ⭐)"
                    tasks > 0 || pts > 0 -> "بدأ ثم توقف"
                    else -> "لم يبدأ أي مهمة"
                }
                val activityStyle = when {
                    pts >= 500 || tasks >= 5 -> 6
                    tasks > 0 || pts > 0 -> 8
                    else -> 7
                }
                val createdLabel = if (rec.createdAt > 0L) formatEpochDateAr(rec.createdAt) else "-"
                val daysStayed = if (rec.createdAt > 0L && rec.deletedAt >= rec.createdAt) {
                    ((rec.deletedAt - rec.createdAt) / 86_400_000.0).roundToInt().coerceAtLeast(0)
                } else {
                    0
                }
                val lastActLabel = rec.lastActivityDate.ifBlank { "لم يسجل أي مهمة" }
                val codeLabel = if (rec.referralCode.isNotBlank()) "#${rec.referralCode}" else "-"

                rows.add(
                    """<row r="$r" ht="23" customHeight="1">""" +
                        numCell("A$r", numStyle, idx + 1) +
                        strCell("B$r", textRight, sanitizeUserText(rec.fullName)) +
                        strCell("C$r", textCenter, sanitizeUserText(rec.phone.ifBlank { "-" })) +
                        strCell("D$r", textCenter, codeLabel) +
                        strCell("E$r", activityStyle, activityTier) +
                        strCell("F$r", reasonStyle, reasonBadge) +
                        strCell("G$r", textCenter, formatEpochDateAr(rec.deletedAt)) +
                        strCell("H$r", textCenter, formatEpochTimeAr(rec.deletedAt)) +
                        strCell("I$r", textCenter, createdLabel) +
                        numCell("J$r", numStyle, daysStayed) +
                        numCell("K$r", numStyle, rec.inactiveDays.coerceAtLeast(0)) +
                        strCell("L$r", textCenter, lastActLabel) +
                        numCell("M$r", numStyle, pts) +
                        numCell("N$r", numStyle, tasks) +
                        numCell("O$r", numStyle, rec.bonusPoints) +
                        strCell("P$r", textRight, sanitizeUserText(rec.reasonText)) +
                        "</row>"
                )
                r += 1
            }

            rows.add(
                """<row r="$r" ht="26" customHeight="1">""" +
                    strCell("A$r", 13, "") +
                    strCell("B$r", 13, "الإجمالي: ${sorted.size} مشترك محذوف") +
                    strCell("C$r", 13, "") +
                    strCell("D$r", 13, "") +
                    strCell("E$r", 13, "بدأوا: ${stats.startedThenStoppedCount} • لم يبدأوا: ${stats.neverStartedCount}") +
                    strCell("F$r", 13, "تلقائي: ${stats.autoCount} • يدوي: ${stats.manualCount}") +
                    strCell("G$r", 13, "") +
                    strCell("H$r", 13, "") +
                    strCell("I$r", 13, "") +
                    numCell("J$r", 13, stats.avgDaysStayed) +
                    numCell("K$r", 13, stats.avgInactiveDays) +
                    strCell("L$r", 13, "الإجمالي / المتوسط") +
                    numCell("M$r", 13, stats.totalLostPoints) +
                    numCell("N$r", 13, stats.totalLostTasks) +
                    numCell("O$r", 13, stats.totalLostBonus) +
                    strCell("P$r", 13, "تاريخ التصدير: ${FastDate.today().toIsoString()}") +
                    "</row>"
            )
            r += 1
        }

        return wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(6, 30, 17, 13, 28, 22, 15, 13, 15, 13, 15, 18, 16, 15, 12, 38),
            totalRows = r - 1,
            tabSelected = false,
            freezeTopRow = false,
            enableAutoFilter = false
        )
    }

    fun buildFullAdminXlsxBytes(input: AdminExcelReportInput): ByteArray {
        val scope = resolveEffectiveScope(input)
        val effectiveInput = scope.effectiveInput
        val ds = computeDataset(
            input = effectiveInput,
            totalRegisteredBeforeFilter = scope.totalRegisteredBeforeFilter,
            excludedInactiveCount = scope.excludedInactiveCount
        )
        val deletedUsers = resolveDeletedUsersList(input)
        val sheetXmls = listOf(
            buildSummarySheetXml(effectiveInput, ds),
            buildLeaderboardSheetXml(effectiveInput, ds),
            buildDailyTrendSheetXml(ds),
            buildWeeklyTrendSheetXml(ds),
            buildTasksAnalyticsSheetXml(ds),
            buildFullFastChartSheetXml(ds),
            buildDeletedUsersSummaryAndListSheetXml(deletedUsers, scope.totalRegisteredBeforeFilter)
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
                add("xl/worksheets/_rels/sheet6.xml.rels" to SHEET_6_RELS_XML)
                add("xl/drawings/drawing1.xml" to DRAWING_1_XML)
                add("xl/drawings/_rels/drawing1.xml.rels" to DRAWING_1_RELS_XML)
                add("xl/charts/chart1.xml" to buildFullFastChartXml(ds))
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
            val fileName = if (input.excludeInactiveZeroPoints) {
                "tariq_almazwad_active_only_report.xlsx"
            } else {
                "tariq_almazwad_admin_report.xlsx"
            }
            val file = File(exportDir, fileName)
            file.writeBytes(bytes)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "تقرير تقييم تحدي طريق المزود - صوم الميلاد المجيد")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(intent, "تصدير تقرير التقييم للإدارة (Excel — 7 صفحات)").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            if (input.excludeInactiveZeroPoints) {
                "تم إنشاء تقرير المتفاعلين فقط (7 صفحات شاملة صفحة المحذوفين ومؤشراتهم) بنجاح ✅"
            } else {
                "تم إنشاء تقرير التقييم للإدارة (7 صفحات شاملة صفحة المحذوفين ومؤشراتهم + رسم بياني يومي) بنجاح ✅"
            }
        }
    }

    private fun formatEpochDateAr(epochMs: Long): String {
        if (epochMs <= 0L) return "-"
        return runCatching {
            SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(epochMs))
        }.getOrElse { "-" }
    }

    private fun formatEpochTimeAr(epochMs: Long): String {
        if (epochMs <= 0L) return "-"
        return runCatching {
            val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
            val h24 = cal.get(Calendar.HOUR_OF_DAY)
            val m = cal.get(Calendar.MINUTE)
            val period = if (h24 >= 12) "م" else "ص"
            val h12 = if (h24 % 12 == 0) 12 else h24 % 12
            String.format(Locale.US, "%02d:%02d %s", h12, m, period)
        }.getOrElse { "-" }
    }

    private fun formatPeriodKeyFriendly(periodKey: String): String {
        val pk = periodKey.trim()
        if (pk.isEmpty()) return "-"
        if (pk.startsWith("WEEK_")) {
            return "الأسبوع ${pk.removePrefix("WEEK_")}"
        }
        if (pk.startsWith("TRIAL_WEEK_")) {
            return "تجريبي — أسبوع ${pk.removePrefix("TRIAL_WEEK_")}"
        }
        if (pk == "FAST_2026") return "مرة خلال الصوم"
        if (pk.startsWith("TRIAL_ONCE")) return "تجريبي — مرة"
        if (pk.startsWith("TRIAL_")) return "تجريبي (${pk.removePrefix("TRIAL_")})"
        return pk
    }

    private fun extractBonusDeltaFromSub(sub: TaskSubmission): Int {
        val adminNoteRegex = Regex("\\(([+-]?\\d+)\\s*نقطة\\)")
        adminNoteRegex.find(sub.adminNote)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        val titleRegex = Regex("\\(([+-]?\\d+)\\)")
        titleRegex.find(sub.taskTitle)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return sub.points
    }

    private fun sanitizeExportFileName(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|]+"), " ")
            .replace(Regex("\\s+"), "_")
            .trim('_')
        return if (cleaned.isEmpty()) "participant" else cleaned.take(48)
    }

    private fun frequencyLabelAr(freq: TaskFrequency): String = when (freq) {
        TaskFrequency.DAILY -> "يومي"
        TaskFrequency.WEEKLY -> "أسبوعي"
        TaskFrequency.ONCE -> "مرة خلال الصوم"
    }

    private fun buildParticipantReportSheets(input: ParticipantExcelReportInput): List<String> {
        val entry = input.entry
        val user = entry.user
        val today = FastDate.today()
        val isTrialNow = FastCalendar.isTrialMode(today)
        val currentDay = FastCalendar.currentFastDayIndex(today)
        val currentWeek = FastCalendar.weekIndexForDate(today)
        val sortedTasks = input.tasks.sortedBy { it.sortOrder }
        val taskById = input.tasks.associateBy { it.id }
        val taskOrderById = sortedTasks.mapIndexed { idx, t -> t.id to idx }.toMap()

        fun isKiahkTasbehaTask(task: ChallengeTask): Boolean =
            task.id == "task_kiahk_tasbeha" || task.title.contains("كيهك")

        val allUserSubs = input.submissions.filter { it.userId == user.id }
        val bonusSubs = allUserSubs
            .filter { it.periodKey.startsWith("BONUS_") }
            .sortedByDescending { it.submittedAt }
        val taskSubs = allUserSubs
            .filter { !it.periodKey.startsWith("BONUS_") && !ReferralEngine.isReferralLinkSubmission(it) }
            .sortedWith(
                compareBy<TaskSubmission> { taskOrderById[it.taskId] ?: 999 }
                    .thenBy { it.taskTitle }
                    .thenByDescending { it.submittedAt }
            )

        val approvedTaskSubs = taskSubs.filter { SubmissionStatus.fromKey(it.status) == SubmissionStatus.APPROVED }
        val pendingTaskSubs = taskSubs.filter { SubmissionStatus.fromKey(it.status) == SubmissionStatus.PENDING }
        val rejectedTaskSubs = taskSubs.filter { SubmissionStatus.fromKey(it.status) == SubmissionStatus.REJECTED }

        // --- SHEET 1: Participant Overview + Per-Task Achievement Summary ---
        val summaryRows = mutableListOf<String>()
        var r = 1
        summaryRows.add(
            """<row r="$r" ht="28" customHeight="1">""" +
                strCell("A$r", 10, "تقرير متابعة شخصي — تحدي طريق المزود (صوم الميلاد المجيد)") +
                strCell("B$r", 10, sanitizeUserText(user.fullName)) +
                (2..9).joinToString("") { idx -> strCell("${colLetter(idx)}$r", 10, "") } +
                "</row>"
        )
        r += 1

        val kpiPairs = listOf(
            arrayOf(
                "اسم المشارك",
                sanitizeUserText(user.fullName),
                "رقم الهاتف",
                sanitizeUserText(user.phone.ifBlank { "غير مسجل" })
            ),
            arrayOf(
                "المركز الحالي",
                "#${entry.rank}${if (entry.isTied) " (مكرر)" else ""} من ${max(input.totalParticipants, 1)}",
                "تاريخ الاشتراك",
                formatEpochDateAr(user.createdAt)
            ),
            arrayOf(
                "إجمالي النقاط المعتمدة",
                "${entry.totalApprovedPoints} نقطة",
                "نقاط قيد المراجعة",
                "${entry.pendingPoints} نقطة"
            ),
            arrayOf(
                "صافي البونص / الخصم",
                "${if (user.bonusPoints >= 0) "+" else ""}${user.bonusPoints} نقطة",
                "ملخص المهام",
                "${approvedTaskSubs.size} معتمد • ${pendingTaskSubs.size} معلق • ${rejectedTaskSubs.size} مرفوض"
            ),
            arrayOf(
                "تاريخ التقرير",
                String.format(Locale.US, "%02d/%02d/%04d", today.day, today.month, today.year),
                "حالة التحدي",
                if (isTrialNow) "وضع تجريبي" else "اليوم $currentDay من ${FastCalendar.FAST_DAYS_COUNT} • الأسبوع $currentWeek"
            )
        )

        kpiPairs.forEachIndexed { idx, rowVals ->
            val isOdd = idx % 2 == 0
            val labelStyle = if (isOdd) 2 else 4
            val valStyle = if (idx == 2) 13 else if (isOdd) 14 else 15
            summaryRows.add(
                """<row r="$r" ht="22" customHeight="1">""" +
                    strCell("A$r", labelStyle, rowVals[0]) +
                    strCell("B$r", valStyle, rowVals[1]) +
                    strCell("C$r", labelStyle, rowVals[2]) +
                    strCell("D$r", valStyle, rowVals[3]) +
                    "</row>"
            )
            r += 1
        }

        r += 1 // Spacer row
        summaryRows.add(
            """<row r="$r" ht="24" customHeight="1">""" +
                strCell("A$r", 10, "ملخص الإنجاز بكل مهمة روحية حتى تاريخ التقرير") +
                (1..9).joinToString("") { idx -> strCell("${colLetter(idx)}$r", 10, "") } +
                "</row>"
        )
        r += 1

        val taskHeaders = listOf(
            "اسم المهمة الروحية",
            "التكرار",
            "نقاط المرة",
            "المعتمد",
            "المعلق",
            "المرفوض",
            "المفترض حتى اليوم",
            "المتبقي",
            "نسبة الإنجاز %",
            "مجموع نقاط المهمة"
        )
        summaryRows.add(
            """<row r="$r" ht="26" customHeight="1">${
                taskHeaders.mapIndexed { i, h -> strCell("${colLetter(i)}$r", 1, h) }.joinToString("")
            }</row>"""
        )
        r += 1

        val dataBarStartRow = r
        var totalApprovedCount = 0
        var totalPendingCount = 0
        var totalRejectedCount = 0
        var totalExpectedCount = 0
        var totalTaskPointsSum = 0

        val tasksForSummary = sortedTasks.filter { t ->
            t.isActive || taskSubs.any { it.taskId == t.id }
        }

        tasksForSummary.forEachIndexed { idx, task ->
            val subsForTask = taskSubs.filter { it.taskId == task.id }
            val appSubs = subsForTask.filter { SubmissionStatus.fromKey(it.status) == SubmissionStatus.APPROVED }
            val penSubs = subsForTask.filter { SubmissionStatus.fromKey(it.status) == SubmissionStatus.PENDING }
            val rejSubs = subsForTask.filter { SubmissionStatus.fromKey(it.status) == SubmissionStatus.REJECTED }
            val earnedPts = appSubs.sumOf { it.points }

            val freq = TaskFrequency.fromKey(task.frequency)
            val expected = when (freq) {
                TaskFrequency.DAILY -> {
                    if (isTrialNow) {
                        1
                    } else {
                        var activeDays = 0
                        for (dayOffset in 0 until currentDay) {
                            val d = FastCalendar.START_DATE.plusDays(dayOffset)
                            if (!FastCalendar.isTaskLiturgicallySuspended(task, d)) {
                                activeDays += 1
                            }
                        }
                        max(activeDays, 1)
                    }
                }
                TaskFrequency.WEEKLY -> {
                    if (isKiahkTasbehaTask(task)) {
                        if (isTrialNow) 0 else min(4, max(0, currentWeek - 1))
                    } else {
                        currentWeek
                    }
                }
                TaskFrequency.ONCE -> 1
            }

            val remaining = max(0, expected - appSubs.size)
            val pct = if (expected > 0) ((appSubs.size * 100.0) / expected).roundToInt().coerceIn(0, 100) else 0

            totalApprovedCount += appSubs.size
            totalPendingCount += penSubs.size
            totalRejectedCount += rejSubs.size
            totalExpectedCount += expected
            totalTaskPointsSum += earnedPts

            val isOdd = idx % 2 == 0
            val textRight = if (isOdd) 14 else 15
            val textCenter = if (isOdd) 2 else 4
            val numStyle = if (isOdd) 3 else 5
            val pctStyle = if (isOdd) 11 else 12
            val freqLabel = if (isKiahkTasbehaTask(task)) "أسبوعي (أ2–أ5)" else frequencyLabelAr(freq)
            val remStyle = when {
                remaining == 0 -> 6
                remaining <= 2 -> 8
                else -> 9
            }

            summaryRows.add(
                """<row r="$r" ht="22" customHeight="1">""" +
                    strCell("A$r", textRight, sanitizeUserText(task.title)) +
                    strCell("B$r", textCenter, freqLabel) +
                    numCell("C$r", numStyle, task.points) +
                    numCell("D$r", if (appSubs.isNotEmpty()) 6 else numStyle, appSubs.size) +
                    numCell("E$r", if (penSubs.isNotEmpty()) 8 else numStyle, penSubs.size) +
                    numCell("F$r", if (rejSubs.isNotEmpty()) 9 else numStyle, rejSubs.size) +
                    numCell("G$r", numStyle, expected) +
                    numCell("H$r", remStyle, remaining) +
                    pctCell("I$r", pctStyle, pct) +
                    numCell("J$r", numStyle, earnedPts) +
                    "</row>"
            )
            r += 1
        }

        val dataBarEndRow = r - 1
        val overallPct = if (totalExpectedCount > 0) {
            ((totalApprovedCount * 100.0) / totalExpectedCount).roundToInt().coerceIn(0, 100)
        } else 0
        summaryRows.add(
            """<row r="$r" ht="25" customHeight="1">""" +
                strCell("A$r", 13, "الإجمالي الكلي للمهام") +
                strCell("B$r", 13, "${tasksForSummary.size} مهام") +
                strCell("C$r", 13, "-") +
                numCell("D$r", 13, totalApprovedCount) +
                numCell("E$r", 13, totalPendingCount) +
                numCell("F$r", 13, totalRejectedCount) +
                numCell("G$r", 13, totalExpectedCount) +
                numCell("H$r", 13, max(0, totalExpectedCount - totalApprovedCount)) +
                pctCell("I$r", 11, overallPct) +
                numCell("J$r", 13, totalTaskPointsSum) +
                "</row>"
        )

        val sheet1Xml = wrapWorksheetXml(
            rowsXml = summaryRows,
            colWidths = listOf(34, 18, 13, 12, 12, 12, 17, 12, 15, 18),
            totalRows = r,
            tabSelected = true,
            freezeTopRow = false,
            enableAutoFilter = false,
            dataBar = if (dataBarEndRow >= dataBarStartRow) {
                DataBarSpec(
                    colLetter = "I",
                    startRow = dataBarStartRow,
                    endRow = dataBarEndRow,
                    guid = "9F8B7C6D-5E4F-4A3B-8C2D-1E0F9A8B7C6D",
                    colorArgb = "FF13313D"
                )
            } else null
        )

        // --- SHEET 2: Detailed Log of EVERY Task Submission ---
        val detailRows = mutableListOf<String>()
        val detailHeaders = listOf(
            "#",
            "المهمة الروحية",
            "التكرار",
            "التاريخ",
            "الوقت",
            "الفترة / الأسبوع",
            "الحالة",
            "النقاط",
            "تفاصيل وملاحظة المشارك",
            "ملاحظة الخادم"
        )
        detailRows.add(
            """<row r="1" ht="26" customHeight="1">${
                detailHeaders.mapIndexed { i, h -> strCell("${colLetter(i)}1", 1, h) }.joinToString("")
            }</row>"""
        )

        if (taskSubs.isEmpty()) {
            detailRows.add(
                """<row r="2" ht="24" customHeight="1">""" +
                    strCell("A2", 7, "-") +
                    strCell("B2", 7, "لا توجد مهام مسجلة حتى الآن") +
                    strCell("C2", 7, "-") +
                    strCell("D2", 7, "-") +
                    strCell("E2", 7, "-") +
                    strCell("F2", 7, "-") +
                    strCell("G2", 7, "-") +
                    numCell("H2", 7, 0) +
                    strCell("I2", 7, "-") +
                    strCell("J2", 7, "-") +
                    "</row>"
            )
        } else {
            taskSubs.forEachIndexed { idx, sub ->
                val rowNum = idx + 2
                val isOdd = idx % 2 == 0
                val textCenter = if (isOdd) 2 else 4
                val textRight = if (isOdd) 14 else 15
                val numStyle = if (isOdd) 3 else 5
                val freq = inferFrequency(sub, taskById)
                val status = SubmissionStatus.fromKey(sub.status)
                val statusLabel = when (status) {
                    SubmissionStatus.APPROVED -> "معتمد ✅"
                    SubmissionStatus.REJECTED -> "مرفوض ❌"
                    SubmissionStatus.PENDING -> "قيد المراجعة ⏳"
                }
                val statusStyle = when (status) {
                    SubmissionStatus.APPROVED -> 6
                    SubmissionStatus.REJECTED -> 9
                    SubmissionStatus.PENDING -> 8
                }
                val liveTitle = taskById[sub.taskId]?.title ?: sub.taskTitle

                detailRows.add(
                    """<row r="$rowNum" ht="22" customHeight="1">""" +
                        numCell("A$rowNum", numStyle, idx + 1) +
                        strCell("B$rowNum", textRight, sanitizeUserText(liveTitle)) +
                        strCell("C$rowNum", textCenter, frequencyLabelAr(freq)) +
                        strCell("D$rowNum", textCenter, formatEpochDateAr(sub.submittedAt)) +
                        strCell("E$rowNum", textCenter, formatEpochTimeAr(sub.submittedAt)) +
                        strCell("F$rowNum", textCenter, formatPeriodKeyFriendly(sub.periodKey)) +
                        strCell("G$rowNum", statusStyle, statusLabel) +
                        numCell("H$rowNum", numStyle, sub.points) +
                        strCell("I$rowNum", textRight, sanitizeUserText(AutoContentBank.stripAutoQuizAnswersTag(sub.note))) +
                        strCell("J$rowNum", textRight, sanitizeUserText(sub.adminNote)) +
                        "</row>"
                )
            }
        }

        val sheet2Xml = wrapWorksheetXml(
            rowsXml = detailRows,
            colWidths = listOf(6, 32, 13, 14, 12, 16, 15, 11, 42, 30),
            totalRows = max(taskSubs.size + 1, 2),
            tabSelected = false,
            freezeTopRow = true,
            enableAutoFilter = true
        )

        // --- SHEET 3: Bonus & Deduction Audit Log ---
        val bonusRows = mutableListOf<String>()
        val bonusHeaders = listOf("#", "التاريخ", "الوقت", "التعديل (نقطة)", "السبب / التفاصيل")
        bonusRows.add(
            """<row r="1" ht="26" customHeight="1">${
                bonusHeaders.mapIndexed { i, h -> strCell("${colLetter(i)}1", 1, h) }.joinToString("")
            }</row>"""
        )

        var bonusRowNum = 2
        var loggedBonusSum = 0

        if (bonusSubs.isEmpty() && user.bonusPoints == 0) {
            bonusRows.add(
                """<row r="2" ht="24" customHeight="1">""" +
                    strCell("A2", 7, "-") +
                    strCell("B2", 7, "-") +
                    strCell("C2", 7, "-") +
                    numCell("D2", 7, 0) +
                    strCell("E2", 7, "لا توجد حركات بونص أو خصم مسجلة") +
                    "</row>"
            )
            bonusRowNum = 3
        } else {
            bonusSubs.forEachIndexed { idx, bSub ->
                val delta = extractBonusDeltaFromSub(bSub)
                loggedBonusSum += delta
                val isOdd = idx % 2 == 0
                val textCenter = if (isOdd) 2 else 4
                val textRight = if (isOdd) 14 else 15
                val numStyle = if (isOdd) 3 else 5
                val deltaStyle = if (delta >= 0) 6 else 9
                val reason = sanitizeUserText(
                    bSub.note.ifBlank { bSub.adminNote.ifBlank { bSub.taskTitle } }
                )

                bonusRows.add(
                    """<row r="$bonusRowNum" ht="22" customHeight="1">""" +
                        numCell("A$bonusRowNum", numStyle, idx + 1) +
                        strCell("B$bonusRowNum", textCenter, formatEpochDateAr(bSub.submittedAt)) +
                        strCell("C$bonusRowNum", textCenter, formatEpochTimeAr(bSub.submittedAt)) +
                        numCell("D$bonusRowNum", deltaStyle, delta) +
                        strCell("E$bonusRowNum", textRight, reason) +
                        "</row>"
                )
                bonusRowNum += 1
            }

            val unlogged = user.bonusPoints - loggedBonusSum
            if (unlogged != 0) {
                bonusRows.add(
                    """<row r="$bonusRowNum" ht="22" customHeight="1">""" +
                        strCell("A$bonusRowNum", 2, "-") +
                        strCell("B$bonusRowNum", 2, "-") +
                        strCell("C$bonusRowNum", 2, "-") +
                        numCell("D$bonusRowNum", if (unlogged >= 0) 6 else 9, unlogged) +
                        strCell("E$bonusRowNum", 14, "رصيد بونص/خصم سابق قبل التحديث") +
                        "</row>"
                )
                bonusRowNum += 1
            }

            bonusRows.add(
                """<row r="$bonusRowNum" ht="24" customHeight="1">""" +
                    strCell("A$bonusRowNum", 13, "") +
                    strCell("B$bonusRowNum", 13, "صافي البونص") +
                    strCell("C$bonusRowNum", 13, "") +
                    numCell("D$bonusRowNum", 13, user.bonusPoints) +
                    strCell("E$bonusRowNum", 13, "الإجمالي المضاف على رصيد النقاط المعتمدة") +
                    "</row>"
            )
            bonusRowNum += 1
        }

        val sheet3Xml = wrapWorksheetXml(
            rowsXml = bonusRows,
            colWidths = listOf(6, 15, 13, 16, 46),
            totalRows = max(bonusRowNum - 1, 2),
            tabSelected = false,
            freezeTopRow = true,
            enableAutoFilter = true
        )

        return listOf(sheet1Xml, sheet2Xml, sheet3Xml)
    }

    fun buildParticipantXlsxBytes(input: ParticipantExcelReportInput): ByteArray {
        val sheetXmls = buildParticipantReportSheets(input)
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            val files = buildList {
                add("[Content_Types].xml" to buildContentTypesXml(sheetXmls.size, includeChart = false))
                add("_rels/.rels" to ROOT_RELS_XML)
                add("xl/workbook.xml" to buildWorkbookXml(participantSheetNames))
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

    fun exportAndShareParticipantExcel(
        context: Context,
        input: ParticipantExcelReportInput
    ): Result<String> {
        return runCatching {
            val bytes = buildParticipantXlsxBytes(input)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val todayIso = FastDate.today().toIsoString()
            val safeName = sanitizeExportFileName(input.entry.user.fullName)
            val fileName = "تقرير_${safeName}_$todayIso.xlsx"
            val file = File(exportDir, fileName)
            file.writeBytes(bytes)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareMessage =
                "سلام ونعمة يا ${input.entry.user.fullName} ✨\n" +
                    "مرفق تقرير مهامك الكامل في تحدي طريق المزود " +
                    "(مركزك #${input.entry.rank}${if (input.entry.isTied) " مكرر" else ""} برصيد ${input.entry.totalApprovedPoints} نقطة)."
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "تقرير مهام ${input.entry.user.fullName} — تحدي طريق المزود")
                putExtra(Intent.EXTRA_TEXT, shareMessage)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(
                    intent,
                    "مشاركة تقرير ${input.entry.user.fullName} (Excel — 3 صفحات)"
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            "تم تجهيز ملف Excel الكامل لـ «${input.entry.user.fullName}» (3 صفحات بكل المهام والتفاصيل) للمشاركة ✅"
        }
    }

    fun buildDeletedUsersXlsxBytes(records: List<OfficialReadingPlan.DeletedUserRecord>): ByteArray {
        val sorted = records.sortedByDescending { it.deletedAt }
        val rows = mutableListOf<String>()
        val headers = listOf(
            "#",
            "الاسم الكامل",
            "رقم الموبايل",
            "كود الشير",
            "نوع الحذف",
            "تاريخ الحذف",
            "وقت الحذف",
            "تاريخ الاشتراك",
            "أيام عدم التفاعل",
            "آخر نشاط",
            "النقاط وقت الحذف",
            "المهام المعتمدة",
            "البونص",
            "سبب الحذف بالتفصيل"
        )
        rows.add(
            """<row r="1" ht="26" customHeight="1">${
                headers.mapIndexed { i, h -> strCell("${colLetter(i)}1", 1, h) }.joinToString("")
            }</row>"""
        )

        var autoCount = 0
        var manualCount = 0

        if (sorted.isEmpty()) {
            rows.add(
                """<row r="2" ht="24" customHeight="1">""" +
                    strCell("A2", 7, "-") +
                    strCell("B2", 7, "لا يوجد مشتركين محذوفين حتى الآن") +
                    headers.drop(2).mapIndexed { idx, _ -> strCell("${colLetter(idx + 2)}2", 7, "-") }
                        .joinToString("") +
                    "</row>"
            )
        } else {
            sorted.forEachIndexed { idx, rec ->
                val rowNum = idx + 2
                val isOdd = idx % 2 == 0
                val textCenter = if (isOdd) 2 else 4
                val textRight = if (isOdd) 14 else 15
                val numStyle = if (isOdd) 3 else 5
                val isAuto = rec.reason == OfficialReadingPlan.DeletionReason.AUTO_INACTIVITY
                if (isAuto) autoCount += 1 else manualCount += 1
                val reasonBadge = if (isAuto) "حذف تلقائي (عدم تفاعل)" else "حذف يدوي (الأدمن)"
                val reasonStyle = if (isAuto) 9 else 8
                val createdLabel = if (rec.createdAt > 0L) formatEpochDateAr(rec.createdAt) else "-"
                val lastActLabel = rec.lastActivityDate.ifBlank { "لم يسجل أي مهمة" }
                val codeLabel = if (rec.referralCode.isNotBlank()) "#${rec.referralCode}" else "-"

                rows.add(
                    """<row r="$rowNum" ht="23" customHeight="1">""" +
                        numCell("A$rowNum", numStyle, idx + 1) +
                        strCell("B$rowNum", textRight, sanitizeUserText(rec.fullName)) +
                        strCell("C$rowNum", textCenter, sanitizeUserText(rec.phone.ifBlank { "-" })) +
                        strCell("D$rowNum", textCenter, codeLabel) +
                        strCell("E$rowNum", reasonStyle, reasonBadge) +
                        strCell("F$rowNum", textCenter, formatEpochDateAr(rec.deletedAt)) +
                        strCell("G$rowNum", textCenter, formatEpochTimeAr(rec.deletedAt)) +
                        strCell("H$rowNum", textCenter, createdLabel) +
                        numCell("I$rowNum", numStyle, rec.inactiveDays.coerceAtLeast(0)) +
                        strCell("J$rowNum", textCenter, lastActLabel) +
                        numCell("K$rowNum", numStyle, rec.totalApprovedPoints) +
                        numCell("L$rowNum", numStyle, rec.approvedTasksCount) +
                        numCell("M$rowNum", numStyle, rec.bonusPoints) +
                        strCell("N$rowNum", textRight, sanitizeUserText(rec.reasonText)) +
                        "</row>"
                )
            }

            val summaryRow = sorted.size + 2
            rows.add(
                """<row r="$summaryRow" ht="25" customHeight="1">""" +
                    strCell("A$summaryRow", 13, "") +
                    strCell("B$summaryRow", 13, "الإجمالي: ${sorted.size} مشترك محذوف") +
                    strCell("C$summaryRow", 13, "") +
                    strCell("D$summaryRow", 13, "") +
                    strCell("E$summaryRow", 13, "تلقائي: $autoCount • يدوي: $manualCount") +
                    strCell("F$summaryRow", 13, "") +
                    strCell("G$summaryRow", 13, "") +
                    strCell("H$summaryRow", 13, "") +
                    strCell("I$summaryRow", 13, "") +
                    strCell("J$summaryRow", 13, "") +
                    strCell("K$summaryRow", 13, "") +
                    strCell("L$summaryRow", 13, "") +
                    strCell("M$summaryRow", 13, "") +
                    strCell("N$summaryRow", 13, "تاريخ التصدير: ${FastDate.today().toIsoString()}") +
                    "</row>"
            )
        }

        val sheetXml = wrapWorksheetXml(
            rowsXml = rows,
            colWidths = listOf(6, 26, 17, 12, 22, 15, 13, 15, 15, 18, 16, 14, 12, 36),
            totalRows = max(sorted.size + 2, 2),
            tabSelected = true,
            freezeTopRow = true,
            enableAutoFilter = true
        )

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            val files = listOf(
                "[Content_Types].xml" to buildContentTypesXml(1, includeChart = false),
                "_rels/.rels" to ROOT_RELS_XML,
                "xl/workbook.xml" to buildWorkbookXml(listOf("سجل المحذوفين")),
                "xl/_rels/workbook.xml.rels" to buildWorkbookRelsXml(1),
                "xl/styles.xml" to buildStylesXml(),
                "xl/worksheets/sheet1.xml" to sheetXml
            )
            for ((path, content) in files) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    fun exportAndShareDeletedUsersExcel(
        context: Context,
        records: List<OfficialReadingPlan.DeletedUserRecord>
    ): Result<String> {
        return runCatching {
            val bytes = buildDeletedUsersXlsxBytes(records)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val todayIso = FastDate.today().toIsoString()
            val fileName = "المحذوفين_تحدي_طريق_المزود_$todayIso.xlsx"
            val file = File(exportDir, fileName)
            file.writeBytes(bytes)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "سجل المحذوفين — تحدي طريق المزود ($todayIso)")
                putExtra(Intent.EXTRA_TEXT, "مرفق سجل المشتركين المحذوفين (${records.size} مشترك) بتواريخ الحذف والتفاصيل.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(intent, "تصدير سجل المحذوفين (Excel)").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            "تم تجهيز ملف Excel لسجل المحذوفين (${records.size} مشترك) للمشاركة ✅"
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
