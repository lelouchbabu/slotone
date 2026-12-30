package com.nitc.slotone

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.nitc.slotone.ui.theme.SlotPalette
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    @Test
    fun bodyTextAndPrimaryActionsHaveReadableContrast() {
        for (palette in listOf(SlotPalette(false), SlotPalette(true))) {
            with(palette) {
                for (background in listOf(Canvas, Surface, SurfaceElevated, SurfaceMuted)) {
                    for (text in listOf(InkPrimary, InkSecondary, InkMuted, Accent)) {
                        assertContrast(text, background)
                    }
                }
                assertContrast(OnAction, Action)
                assertContrast(OnAccent, AccentButton)
            }
        }
    }

    @Test
    fun darkModeStatusLabelsRemainReadableOnTintedSurfaces() {
        with(SlotPalette(true)) {
            assertContrast(Safe, SafeSoft)
            assertContrast(Warning, WarningSoft)
            assertContrast(Danger, DangerSoft)
            assertContrast(Accent, AccentSoft)
            assertContrast(Buffer, BufferSoft)
            assertContrast(Fest, FestSoft)
            assertContrast(Exam, ExamSoft)
            assertContrast(Enrollment, EnrollmentSoft)
        }
    }

    private fun assertContrast(text: Color, background: Color) {
        val a = text.luminance()
        val b = background.luminance()
        val ratio = (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
        assertTrue("Contrast of $text on $background is $ratio", ratio >= 4.5f)
    }
}
