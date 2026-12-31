package com.nitc.slotone.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.ExamScheduleEntry
import com.nitc.slotone.model.ExamSessionSlot
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.WeekdayKey
import com.nitc.slotone.ui.theme.SlotPalette
import com.nitc.slotone.ui.theme.subjectPaletteFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Pure offline exporters for SlotOne:
 * 1. Crisp PNG Timetable image (Lockscreen wallpaper or Landscape card) rendered via Canvas.
 * 2. RFC 5545 `.ics` Calendar file covering resolved NITC semester classes & mapped exams.
 */
object TimetableExporter {

    enum class ImagePreset(val label: String, val width: Int, val height: Int, val isLockscreen: Boolean) {
        CARD("Landscape card (16:9)", 1920, 1080, false),
        LOCKSCREEN("Phone lockscreen (9:16)", 1260, 2240, true),
    }

    suspend fun renderTimetablePng(
        context: Context,
        subjects: List<Subject>,
        semesterName: String,
        dark: Boolean,
        preset: ImagePreset,
    ): Result<File> = withContext(Dispatchers.Default) {
        runCatching {
            val bitmap = drawTimetableBitmap(subjects, semesterName, dark, preset)
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportsDir, "slotone-timetable-${preset.name.lowercase()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            }
            bitmap.recycle()
            file
        }
    }

    fun drawTimetableBitmap(
        subjects: List<Subject>,
        semesterName: String,
        dark: Boolean,
        preset: ImagePreset,
    ): Bitmap {
        val w = preset.width
        val h = preset.height
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val palette = SlotPalette(dark)

        val bgColor = palette.Canvas.toArgb()
        val cardColor = palette.Surface.toArgb()
        val headerBg = palette.SheetHeaderBg.toArgb()
        val borderColor = palette.HairlineStrong.toArgb()
        val gridLineColor = palette.GridLine.toArgb()
        val inkPrimary = palette.InkPrimary.toArgb()
        val inkMuted = palette.InkMuted.toArgb()
        val accentColor = palette.Accent.toArgb()

        canvas.drawColor(bgColor)

        val padX = if (preset.isLockscreen) 54f else 68f
        val topOffset = if (preset.isLockscreen) h * 0.27f else 62f
        val footerHeight = 64f
        val titleBlockH = if (preset.isLockscreen) 108f else 92f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkPrimary
            textSize = if (preset.isLockscreen) 48f else 42f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = if (preset.isLockscreen) 25f else 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = if (preset.isLockscreen) 24f else 21f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        canvas.drawText("NITC Slot 1 Timetable", padX, topOffset + 40f, titlePaint)
        canvas.drawText(semesterName.ifBlank { "Winter Semester 2026–27 · NITC" }, padX, topOffset + 78f, subtitlePaint)

        val brandText = "SLOTONE"
        val brandW = badgePaint.measureText(brandText)
        canvas.drawText(brandText, w - padX - brandW, topOffset + 38f, badgePaint)

        // Grid frame
        val gridTop = topOffset + titleBlockH
        val gridBottom = if (preset.isLockscreen) (h - 240f) else (h - footerHeight - 28f)
        val gridLeft = padX
        val gridRight = w - padX
        val gridRect = RectF(gridLeft, gridTop, gridRight, gridBottom)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = borderColor
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = gridLineColor
        }

        canvas.drawRoundRect(gridRect, 28f, 28f, cardPaint)
        canvas.drawRoundRect(gridRect, 28f, 28f, borderPaint)

        val days = WeekdayKey.entries
        val periods = NitcSlots.ALL_PERIODS // 9 periods: P1..P5, P7..P10
        val cells = TimetableEngine.buildStandardTimetable(subjects)
        val cellLookup = cells.associateBy { it.day to it.periodId }
        val coveredBySpan = mutableSetOf<Pair<WeekdayKey, PeriodId>>()
        cells.filter { it.spanPeriods > 1 }.forEach { c ->
            NitcSlots.getCoveredPeriods(c.periodId, c.spanPeriods).drop(1).forEach { p ->
                coveredBySpan += c.day to p
            }
        }

        if (preset.isLockscreen) {
            // Vertical orientation: columns = Mon..Fri, rows = Periods P1..P10
            val timeColW = 128f
            val headerH = 72f
            val lunchH = 44f
            val colW = (gridRect.width() - timeColW) / days.size
            val rowH = (gridRect.height() - headerH - lunchH) / periods.size

            // Header strip
            val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = headerBg }
            canvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(gridRect, 28f, 28f, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            canvas.drawRect(gridLeft, gridTop, gridRight, gridTop + headerH, hdrPaint)

            val dayHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkPrimary
                textSize = 26f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            days.forEachIndexed { i, day ->
                val cx = gridLeft + timeColW + colW * (i + 0.5f)
                canvas.drawText(day.shortLabel.uppercase(), cx, gridTop + headerH * 0.63f, dayHdrPaint)
                canvas.drawLine(gridLeft + timeColW + colW * i, gridTop, gridLeft + timeColW + colW * i, gridBottom, linePaint)
            }
            canvas.drawLine(gridLeft, gridTop + headerH, gridRight, gridTop + headerH, linePaint)

            fun rowTop(pIdx: Int): Float =
                gridTop + headerH + pIdx * rowH + if (pIdx >= 5) lunchH else 0f

            // Lunch strip between P5 (index 4) and P7 (index 5)
            val lunchTop = gridTop + headerH + 5 * rowH
            canvas.drawRect(gridLeft, lunchTop, gridRight, lunchTop + lunchH, hdrPaint)
            val lunchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 20f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText("LUNCH  ·  12:50 – 14:00", gridLeft + gridRect.width() / 2f, lunchTop + lunchH * 0.65f, lunchPaint)
            canvas.drawLine(gridLeft, lunchTop, gridRight, lunchTop, linePaint)
            canvas.drawLine(gridLeft, lunchTop + lunchH, gridRight, lunchTop + lunchH, linePaint)

            val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 21f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            periods.forEachIndexed { pIdx, p ->
                val y = rowTop(pIdx)
                canvas.drawText(p.startTime, gridLeft + timeColW / 2f, y + rowH * 0.58f, timePaint)
                if (pIdx > 0 && pIdx != 5) {
                    canvas.drawLine(gridLeft, y, gridRight, y, linePaint)
                }
            }

            // Draw subject tiles
            for (dIdx in days.indices) {
                val day = days[dIdx]
                for (pIdx in periods.indices) {
                    val p = periods[pIdx]
                    if ((day to p) in coveredBySpan) continue
                    val cell = cellLookup[day to p] ?: continue
                    val tileLeft = gridLeft + timeColW + dIdx * colW + 7f
                    val tileRight = tileLeft + colW - 14f
                    val tileTop = rowTop(pIdx) + 7f
                    val tileBottom = rowTop(pIdx + cell.spanPeriods - 1) + rowH - 7f
                    drawSubjectTile(
                        canvas = canvas,
                        rect = RectF(tileLeft, tileTop, tileRight, tileBottom),
                        shortName = NitcSlots.getShortSubjectLabel(cell.subject.name),
                        slotCode = cell.slotCode,
                        subjectColor = cell.subject.color,
                        dark = dark,
                        compact = true,
                    )
                }
            }
            canvas.restore()
        } else {
            // Landscape orientation: rows = Mon..Fri, columns = Periods P1..P5 | Lunch | P7..P10
            val dayColW = 112f
            val headerH = 74f
            val lunchW = 46f
            val colW = (gridRect.width() - dayColW - lunchW) / periods.size
            val rowH = (gridRect.height() - headerH) / days.size

            val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = headerBg }
            canvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(gridRect, 28f, 28f, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            canvas.drawRect(gridLeft, gridTop, gridRight, gridTop + headerH, hdrPaint)

            fun colLeft(pIdx: Int): Float =
                gridLeft + dayColW + pIdx * colW + if (pIdx >= 5) lunchW else 0f

            val lunchLeft = gridLeft + dayColW + 5 * colW
            canvas.drawRect(lunchLeft, gridTop, lunchLeft + lunchW, gridBottom, hdrPaint)

            val periodHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkPrimary
                textSize = 20f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val periodSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 15f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            }
            periods.forEachIndexed { pIdx, p ->
                val x = colLeft(pIdx)
                canvas.drawLine(x, gridTop, x, gridBottom, linePaint)
                canvas.drawText(p.startTime, x + colW / 2f, gridTop + 34f, periodHdrPaint)
                canvas.drawText(p.endTime, x + colW / 2f, gridTop + 56f, periodSubPaint)
            }
            canvas.drawLine(lunchLeft, gridTop, lunchLeft, gridBottom, linePaint)
            canvas.drawLine(lunchLeft + lunchW, gridTop, lunchLeft + lunchW, gridBottom, linePaint)
            canvas.drawLine(gridLeft, gridTop + headerH, gridRight, gridTop + headerH, linePaint)

            val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkPrimary
                textSize = 24f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            days.forEachIndexed { dIdx, day ->
                val y = gridTop + headerH + dIdx * rowH
                if (dIdx > 0) canvas.drawLine(gridLeft, y, gridRight, y, linePaint)
                canvas.drawText(day.shortLabel.uppercase(), gridLeft + dayColW / 2f, y + rowH * 0.56f, dayPaint)
            }

            // Draw subject tiles
            for (dIdx in days.indices) {
                val day = days[dIdx]
                for (pIdx in periods.indices) {
                    val p = periods[pIdx]
                    if ((day to p) in coveredBySpan) continue
                    val cell = cellLookup[day to p] ?: continue
                    val tileLeft = colLeft(pIdx) + 8f
                    val tileRight = colLeft(pIdx + cell.spanPeriods - 1) + colW - 8f
                    val tileTop = gridTop + headerH + dIdx * rowH + 8f
                    val tileBottom = tileTop + rowH - 16f
                    drawSubjectTile(
                        canvas = canvas,
                        rect = RectF(tileLeft, tileTop, tileRight, tileBottom),
                        shortName = NitcSlots.getShortSubjectLabel(cell.subject.name),
                        slotCode = cell.slotCode,
                        subjectColor = cell.subject.color,
                        dark = dark,
                        compact = false,
                    )
                }
            }
            canvas.restore()
        }

        return bmp
    }

    private fun drawSubjectTile(
        canvas: Canvas,
        rect: RectF,
        shortName: String,
        slotCode: String,
        subjectColor: com.nitc.slotone.model.SubjectColorId,
        dark: Boolean,
        compact: Boolean,
    ) {
        val pal = subjectPaletteFor(subjectColor, dark)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.fill.toArgb() }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = pal.border.toArgb()
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.accent.toArgb() }
        canvas.drawRoundRect(rect, 16f, 16f, fillPaint)
        canvas.drawRoundRect(rect, 16f, 16f, borderPaint)

        // Left accent bar
        val barRect = RectF(rect.left + 8f, rect.top + 12f, rect.left + 14f, rect.bottom - 12f)
        canvas.drawRoundRect(barRect, 3f, 3f, accentPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.onFill.toArgb()
            textSize = if (compact) 23f else 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val slotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.onFill.copy(alpha = 0.72f).toArgb()
            textSize = if (compact) 17f else 18f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val textLeft = rect.left + 24f
        val maxW = (rect.width() - 32f).coerceAtLeast(30f)
        val clippedName = ellipsize(shortName, titlePaint, maxW)
        val cy = rect.centerY()
        canvas.drawText(clippedName, textLeft, cy - 2f, titlePaint)
        canvas.drawText(slotCode, textLeft, cy + (if (compact) 22f else 24f), slotPaint)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.length > 1 && paint.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return "$trimmed…"
    }

    suspend fun savePngToGallery(context: Context, pngFile: File, displayName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= 29) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SlotOne")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create gallery entry.")
                resolver.openOutputStream(uri)?.use { out ->
                    pngFile.inputStream().use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("Could not write image.")
                if (Build.VERSION.SDK_INT >= 29) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            }
        }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    // -----------------------------------------------------------------------
    // RFC 5545 .ICS Calendar Generator
    // -----------------------------------------------------------------------

    fun buildSemesterIcsContent(
        subjects: List<Subject>,
        overrides: List<ScheduleOverride>,
        calendarOverrides: List<AcademicCalendarOverride>,
        examSchedule: List<ExamScheduleEntry>,
        respectAcademicCalendar: Boolean,
        semesterName: String,
    ): String {
        val sb = StringBuilder()
        val dtStamp = ZonedDateTime.now(ZoneOffset.UTC)
            .format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"))

        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//SlotOne//NITC Timetable//EN")
        sb.appendLine("CALSCALE:GREGORIAN")
        sb.appendLine("X-WR-CALNAME:${escapeIcs(semesterName.ifBlank { "SlotOne NITC Timetable" })}")
        sb.appendLine("X-WR-TIMEZONE:Asia/Kolkata")

        if (subjects.isNotEmpty()) {
            var cursor = LocalDate.parse(NitcAcademicCalendar.FIRST_INSTRUCTIONAL_DATE)
            val end = LocalDate.parse(NitcAcademicCalendar.LAST_INSTRUCTIONAL_DATE)
            while (!cursor.isAfter(end)) {
                val iso = cursor.toString()
                val sessions = TimetableEngine.resolveSessionsForDate(
                    dateStr = iso,
                    subjects = subjects,
                    overrides = overrides,
                    attendanceRecords = emptyList(),
                    calendarOverrides = calendarOverrides,
                    respectAcademicCalendar = respectAcademicCalendar,
                ).filter { it.state != SessionState.CANCELED }

                for (s in sessions) {
                    val covered = NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods)
                    val dateCompact = iso.replace("-", "")
                    val startCompact = s.periodId.startTime.replace(":", "") + "00"
                    val endCompact = covered.last().endTime.replace(":", "") + "00"
                    val uid = "${s.instanceId}@slotone.nitc"
                    val descParts = listOfNotNull(
                        if (s.state == SessionState.EXTRA) "Extra Class" else "NITC Slot ${s.slotCode}",
                        s.subject.instructor.takeIf { it.isNotBlank() },
                        s.swappedFromDay?.let { "Follows ${it.fullLabel}'s timetable" },
                    )
                    sb.appendLine("BEGIN:VEVENT")
                    sb.appendLine("UID:$uid")
                    sb.appendLine("DTSTAMP:$dtStamp")
                    sb.appendLine("DTSTART;TZID=Asia/Kolkata:${dateCompact}T$startCompact")
                    sb.appendLine("DTEND;TZID=Asia/Kolkata:${dateCompact}T$endCompact")
                    sb.appendLine("SUMMARY:${escapeIcs("${s.subject.name} (${s.slotCode})")}")
                    sb.appendLine("DESCRIPTION:${escapeIcs(descParts.joinToString(" · "))}")
                    sb.appendLine("END:VEVENT")
                }
                cursor = cursor.plusDays(1)
            }
        }

        // Include mapped slot-based exams
        val resolvedExams = TimetableEngine.resolveExamsForSubjects(examSchedule, subjects)
        for (ex in resolvedExams) {
            val dateCompact = ex.entry.date.replace("-", "")
            val (startTime, endTime) = when (ex.entry.session) {
                ExamSessionSlot.FN -> "093000" to "113000"
                ExamSessionSlot.AN -> "140000" to "160000"
            }
            val title = "${ex.entry.kind.label}: ${ex.subject?.name ?: "Slot ${ex.entry.slotCode}"}"
            sb.appendLine("BEGIN:VEVENT")
            sb.appendLine("UID:${ex.entry.id}@slotone.nitc")
            sb.appendLine("DTSTAMP:$dtStamp")
            sb.appendLine("DTSTART;TZID=Asia/Kolkata:${dateCompact}T$startTime")
            sb.appendLine("DTEND;TZID=Asia/Kolkata:${dateCompact}T$endTime")
            sb.appendLine("SUMMARY:${escapeIcs(title)}")
            if (ex.entry.venue.isNotBlank()) {
                sb.appendLine("LOCATION:${escapeIcs(ex.entry.venue)}")
            }
            sb.appendLine("DESCRIPTION:${escapeIcs("NITC Slot ${ex.entry.slotCode} · ${ex.entry.session.label}")}")
            sb.appendLine("END:VEVENT")
        }

        sb.appendLine("END:VCALENDAR")
        return sb.toString()
    }

    suspend fun writeSemesterIcsFile(
        context: Context,
        subjects: List<Subject>,
        overrides: List<ScheduleOverride>,
        calendarOverrides: List<AcademicCalendarOverride>,
        examSchedule: List<ExamScheduleEntry>,
        respectAcademicCalendar: Boolean,
        semesterName: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val ics = buildSemesterIcsContent(
                subjects = subjects,
                overrides = overrides,
                calendarOverrides = calendarOverrides,
                examSchedule = examSchedule,
                respectAcademicCalendar = respectAcademicCalendar,
                semesterName = semesterName,
            )
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportsDir, "slotone-nitc-schedule.ics")
            file.writeText(ics, Charsets.UTF_8)
            file
        }
    }

    private fun escapeIcs(text: String): String = text
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\n", "\\n")
}
