package com.nitc.slotone.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nitc.slotone.model.AcademicDayKind
import com.nitc.slotone.model.SubjectColorId

/**
 * Gallery-Light Minimal Design System for SlotOne.
 * Serene warm-white canvas, whisper hairlines, high-clarity typography, and refined Nordic pastel tints.
 */
object SlotOneColors {
    val Canvas = Color(0xFFFAFAFC)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFF3F4F7)
    val SurfaceSubtle = Color(0xFFF8F9FB)
    val Hairline = Color(0xFFEBECEF)
    val HairlineStrong = Color(0xFFD8DCE3)
    val GridLine = Color(0xFFECEEF3)

    val InkPrimary = Color(0xFF0F172A)
    val InkSecondary = Color(0xFF525D70)
    val InkMuted = Color(0xFF949EB0)

    val Accent = Color(0xFF2563EB)
    val AccentSoft = Color(0xFFEFF5FF)
    val AccentBorder = Color(0xFFC7DCFE)

    val Safe = Color(0xFF15803D)
    val SafeSoft = Color(0xFFEDFBF2)
    val SafeBorder = Color(0xFFBBEFD0)

    val Danger = Color(0xFFDC2626)
    val DangerSoft = Color(0xFFFEF2F2)
    val DangerBorder = Color(0xFFFECACA)

    val Warning = Color(0xFFD97706)
    val WarningSoft = Color(0xFFFFFBEB)
    val WarningBorder = Color(0xFFFDE68A)

    val Exam = Color(0xFFEA580C)
    val ExamSoft = Color(0xFFFFF3EA)
    val ExamBorder = Color(0xFFFED7AA)

    val Fest = Color(0xFF7C3AED)
    val FestSoft = Color(0xFFF5F1FF)
    val FestBorder = Color(0xFFDDD6FE)

    val Buffer = Color(0xFF15803D)
    val BufferSoft = Color(0xFFEDFBF2)
    val BufferBorder = Color(0xFFBBF7D0)

    val Enrollment = Color(0xFFB45309)
    val EnrollmentSoft = Color(0xFFFEF8E3)

    // Minimal crisp sheet header surfaces (no harsh yellow Excel look)
    val SheetHeaderBg = Color(0xFFF7F8FA)
    val SheetTodayBg = Color(0xFFEFF5FF)
}

data class SubjectPalette(
    val fill: Color,      // Soft serene pastel surface for timetable tiles & pills
    val onFill: Color,    // Crisp dark tinted ink for high readability
    val soft: Color,      // Whisper tint
    val accent: Color,    // Saturated accent bar / dot / swatch
)

fun SubjectColorId.palette(): SubjectPalette = when (this) {
    SubjectColorId.COBALT -> SubjectPalette(
        fill = Color(0xFFE8F4FD),
        onFill = Color(0xFF0B4F78),
        soft = Color(0xFFF2F9FF),
        accent = Color(0xFF0284C7),
    )
    SubjectColorId.ORANGE -> SubjectPalette(
        fill = Color(0xFFFFF1E4),
        onFill = Color(0xFF8A3A0A),
        soft = Color(0xFFFFF8F2),
        accent = Color(0xFFEA580C),
    )
    SubjectColorId.AMBER -> SubjectPalette(
        fill = Color(0xFFFEF6D8),
        onFill = Color(0xFF7A5207),
        soft = Color(0xFFFFFBEF),
        accent = Color(0xFFD97706),
    )
    SubjectColorId.ROSE -> SubjectPalette(
        fill = Color(0xFFFCEBF4),
        onFill = Color(0xFF8C1D56),
        soft = Color(0xFFFFF5FA),
        accent = Color(0xFFDB2777),
    )
    SubjectColorId.EMERALD -> SubjectPalette(
        fill = Color(0xFFE9F9EF),
        onFill = Color(0xFF145C31),
        soft = Color(0xFFF3FCF6),
        accent = Color(0xFF16A34A),
    )
    SubjectColorId.INDIGO -> SubjectPalette(
        fill = Color(0xFFF1EDFE),
        onFill = Color(0xFF4C2399),
        soft = Color(0xFFF8F6FF),
        accent = Color(0xFF7C3AED),
    )
    SubjectColorId.TEAL -> SubjectPalette(
        fill = Color(0xFFE6F8F5),
        onFill = Color(0xFF0F5952),
        soft = Color(0xFFF2FCFA),
        accent = Color(0xFF0D9488),
    )
    SubjectColorId.SLATE -> SubjectPalette(
        fill = Color(0xFFEEF1F6),
        onFill = Color(0xFF283446),
        soft = Color(0xFFF6F8FA),
        accent = Color(0xFF64748B),
    )
}

data class CalendarTone(
    val bg: Color,
    val fg: Color,
    val border: Color,
    val dot: Color,
)

fun AcademicDayKind.tone(isSwap: Boolean = false): CalendarTone {
    if (isSwap) {
        return CalendarTone(
            bg = SlotOneColors.AccentSoft,
            fg = SlotOneColors.Accent,
            border = SlotOneColors.AccentBorder,
            dot = SlotOneColors.Accent,
        )
    }
    return when (this) {
        AcademicDayKind.INSTRUCTIONAL -> CalendarTone(
            bg = SlotOneColors.Surface,
            fg = SlotOneColors.InkPrimary,
            border = SlotOneColors.Hairline,
            dot = SlotOneColors.Accent,
        )
        AcademicDayKind.HOLIDAY -> CalendarTone(
            bg = SlotOneColors.DangerSoft,
            fg = SlotOneColors.Danger,
            border = SlotOneColors.DangerBorder,
            dot = SlotOneColors.Danger,
        )
        AcademicDayKind.MID_SEM, AcademicDayKind.END_SEM -> CalendarTone(
            bg = SlotOneColors.ExamSoft,
            fg = SlotOneColors.Exam,
            border = SlotOneColors.ExamBorder,
            dot = SlotOneColors.Exam,
        )
        AcademicDayKind.FEST -> CalendarTone(
            bg = SlotOneColors.FestSoft,
            fg = SlotOneColors.Fest,
            border = SlotOneColors.FestBorder,
            dot = SlotOneColors.Fest,
        )
        AcademicDayKind.BUFFER -> CalendarTone(
            bg = SlotOneColors.BufferSoft,
            fg = SlotOneColors.Buffer,
            border = SlotOneColors.BufferBorder,
            dot = SlotOneColors.Buffer,
        )
        AcademicDayKind.ENROLLMENT -> CalendarTone(
            bg = SlotOneColors.EnrollmentSoft,
            fg = SlotOneColors.Enrollment,
            border = SlotOneColors.WarningBorder,
            dot = SlotOneColors.Warning,
        )
        AcademicDayKind.RESULTS -> CalendarTone(
            bg = SlotOneColors.FestSoft,
            fg = SlotOneColors.Fest,
            border = SlotOneColors.FestBorder,
            dot = SlotOneColors.Fest,
        )
        AcademicDayKind.MILESTONE -> CalendarTone(
            bg = SlotOneColors.AccentSoft,
            fg = SlotOneColors.Accent,
            border = SlotOneColors.AccentBorder,
            dot = SlotOneColors.Accent,
        )
        AcademicDayKind.BREAK, AcademicDayKind.WEEKEND -> CalendarTone(
            bg = SlotOneColors.SurfaceMuted,
            fg = SlotOneColors.InkMuted,
            border = SlotOneColors.Hairline,
            dot = SlotOneColors.InkMuted,
        )
    }
}

private val LightColorScheme = lightColorScheme(
    primary = SlotOneColors.Accent,
    onPrimary = Color.White,
    primaryContainer = SlotOneColors.AccentSoft,
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = SlotOneColors.InkPrimary,
    onSecondary = Color.White,
    secondaryContainer = SlotOneColors.SurfaceMuted,
    onSecondaryContainer = SlotOneColors.InkPrimary,
    background = SlotOneColors.Canvas,
    onBackground = SlotOneColors.InkPrimary,
    surface = SlotOneColors.Surface,
    onSurface = SlotOneColors.InkPrimary,
    surfaceVariant = SlotOneColors.SurfaceMuted,
    onSurfaceVariant = SlotOneColors.InkSecondary,
    outline = SlotOneColors.Hairline,
    outlineVariant = SlotOneColors.HairlineStrong,
    error = SlotOneColors.Danger,
    onError = Color.White,
    errorContainer = SlotOneColors.DangerSoft,
    onErrorContainer = SlotOneColors.Danger,
)

val SlotOneTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.7).sp,
        color = SlotOneColors.InkPrimary,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp,
        color = SlotOneColors.InkPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
        color = SlotOneColors.InkPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.15).sp,
        color = SlotOneColors.InkPrimary,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = SlotOneColors.InkPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = SlotOneColors.InkPrimary,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = SlotOneColors.InkSecondary,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
    ),
)

@Composable
fun SlotOneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = SlotOneTypography,
        content = content,
    )
}
