package com.nitc.slotone

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.ui.components.computeLandscapeRowHeight
import com.nitc.slotone.ui.theme.SlotPalette
import com.nitc.slotone.ui.theme.subjectPaletteFor
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    @Test
    fun bodyTextAndPrimaryActionsHaveReadableContrast() {
        for (palette in listOf(SlotPalette(false), SlotPalette(true))) {
            with(palette) {
                for (background in listOf(Canvas, Surface, SurfaceSubtle, SurfaceElevated, SurfaceMuted)) {
                    for (text in listOf(InkPrimary, InkSecondary, InkMuted, InkSubtle, Accent)) {
                        assertContrast(text, background)
                    }
                }
                assertContrast(OnDate, DateFill)
                assertContrast(TabInk, TabFill)
                assertContrast(OnSafeButton, SafeButton)
                assertContrast(OnDangerButton, DangerButton)
                assertContrast(OnDanger, Danger)
                assertContrast(OnAction, Action)
                assertContrast(OnAccent, AccentButton)
            }
        }
    }

    @Test
    fun statusLabelsAndSubjectTilesRemainReadableInBothModes() {
        for (dark in listOf(false, true)) with(SlotPalette(dark)) {
            assertContrast(Safe, SafeSoft)
            assertContrast(Warning, WarningSoft)
            assertContrast(Danger, DangerSoft)
            assertContrast(Accent, AccentSoft)
            assertContrast(Buffer, BufferSoft)
            assertContrast(Fest, FestSoft)
            assertContrast(Exam, ExamSoft)
            assertContrast(Enrollment, EnrollmentSoft)
        }
        for (dark in listOf(false, true)) {
            for (colorId in SubjectColorId.entries) {
                val p = subjectPaletteFor(colorId, dark)
                assertContrast(p.onFill, p.fill)
                assertContrast(p.onFill, p.soft)
            }
        }
    }

    @Test
    fun darkModeElevationLadderIsMonotonic() {
        with(SlotPalette(true)) {
            assertTrue(Canvas.luminance() < SurfaceSubtle.luminance())
            assertTrue(SurfaceSubtle.luminance() < Surface.luminance())
            assertTrue(Surface.luminance() < SurfaceElevated.luminance())
            assertTrue(SurfaceElevated.luminance() < SurfaceMuted.luminance())
        }
    }

    @Test
    fun fullscreenLandscapeTimetableFitsAllRowsWithoutCutoff() {
        val header = 28.dp
        val spacer = 4.dp
        val divider = 0.75.dp
        for (available in listOf(260.dp, 280.dp, 300.dp, 355.dp)) {
            for (rows in listOf(5, 6, 7)) {
                val rowHeight = computeLandscapeRowHeight(available, header, spacer, divider, rows)
                val totalUsed = header + spacer + (rowHeight * rows) + (divider * (rows - 1))
                assertTrue(
                    "Total $totalUsed exceeds available $available for $rows rows",
                    totalUsed <= available + 0.01.dp,
                )
            }
        }
    }

    private fun assertContrast(text: Color, background: Color) {
        val a = text.luminance()
        val b = background.luminance()
        val ratio = (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
        assertTrue("Contrast of $text on $background is $ratio", ratio >= 4.5f)
    }
}
