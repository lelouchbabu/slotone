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

import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.lerp

class SlotPalette(val dark: Boolean) {
    val Action = if (dark) Color(0xFFF0F0F2) else Color(0xFF0F172A)
    val Hero = if (dark) Color(0xFF23242A) else Color(0xFF102446)
    val OnAction = if (dark) Color(0xFF151518) else Color.White
    val AccentButton = if (dark) Color(0xFFB7C8FF) else Color(0xFF245DDA)
    val Selection = if (dark) Color(0xFF38383D) else Action
    val SafeButton = Color(0xFF08764B)
    val DangerButton = Color(0xFFBD3349)
    val Canvas = if (dark) Color(0xFF0D0D0F) else Color(0xFFF8FAFC)
    val Surface = if (dark) Color(0xFF1B1B1E) else Color(0xFFFFFFFF)
    val SurfaceMuted = if (dark) Color(0xFF28282C) else Color(0xFFF1F5F9)
    val SurfaceSubtle = if (dark) Color(0xFF151517) else Color(0xFFF8FAFC)
    val Hairline = if (dark) Color(0xFF29292C) else Color(0xFFE8EDF4)
    val HairlineStrong = if (dark) Color(0xFF404045) else Color(0xFFD5DDE8)
    val GridLine = if (dark) Color(0xFF323236) else Color(0xFFEBF0F6)
    val CardShadow = if (dark) Color.Transparent else Color(0xFF0F172A)

    val InkPrimary = if (dark) Color(0xFFF6F6F7) else Color(0xFF0F172A)
    val InkSecondary = if (dark) Color(0xFFC3C3C9) else Color(0xFF525D70)
    val InkMuted = if (dark) Color(0xFF9C9CA5) else Color(0xFF64748B)

    val Accent = if (dark) Color(0xFFB2C4FF) else Color(0xFF2563EB)
    val AccentSoft = if (dark) Color(0xFF242736) else Color(0xFFEFF5FF)
    val AccentBorder = if (dark) Color(0xFF41465A) else Color(0xFFC7DCFE)

    val Safe = if (dark) Color(0xFF83DAB2) else Color(0xFF15803D)
    val SafeSoft = if (dark) Color(0xFF1A3028) else Color(0xFFEDFBF2)
    val SafeBorder = if (dark) Color(0xFF315343) else Color(0xFFBBEFD0)

    val Danger = if (dark) Color(0xFFFF9F9D) else Color(0xFFDC2626)
    val DangerSoft = if (dark) Color(0xFF382324) else Color(0xFFFEF2F2)
    val DangerBorder = if (dark) Color(0xFF614041) else Color(0xFFFECACA)

    val Warning = if (dark) Color(0xFFFFC871) else Color(0xFFA85B08)
    val WarningSoft = if (dark) Color(0xFF362B1A) else Color(0xFFFFFBEB)
    val WarningBorder = if (dark) Color(0xFF644A26) else Color(0xFFFDE68A)

    val Exam = if (dark) Color(0xFFFFBC8A) else Color(0xFFC0470B)
    val ExamSoft = if (dark) Color(0xFF37281F) else Color(0xFFFFF3EA)
    val ExamBorder = if (dark) Color(0xFF684134) else Color(0xFFFED7AA)

    val Fest = if (dark) Color(0xFFC5B2FA) else Color(0xFF7C3AED)
    val FestSoft = if (dark) Color(0xFF302841) else Color(0xFFF5F1FF)
    val FestBorder = if (dark) Color(0xFF514177) else Color(0xFFDDD6FE)

    val Buffer = if (dark) Color(0xFF6EE3B2) else Color(0xFF15803D)
    val BufferSoft = if (dark) Color(0xFF112F2B) else Color(0xFFEDFBF2)
    val BufferBorder = if (dark) Color(0xFF245849) else Color(0xFFBBF7D0)

    val Enrollment = if (dark) Color(0xFFFADC86) else Color(0xFFB45309)
    val EnrollmentSoft = if (dark) Color(0xFF322C1B) else Color(0xFFFEF8E3)

    // Minimal crisp sheet header surfaces (no harsh yellow Excel look)
    val SheetHeaderBg = if (dark) Color(0xFF222225) else Color(0xFFF7F8FA)
    val SheetTodayBg = if (dark) Color(0xFF262934) else Color(0xFFEFF5FF)
}

data class SubjectPalette(
    val fill: Color,      // Soft serene pastel surface for timetable tiles & pills
    val onFill: Color,    // Crisp dark tinted ink for high readability
    val soft: Color,      // Whisper tint
    val accent: Color,    // Saturated accent bar / dot / swatch
)

private val LightPalette = SlotPalette(false)
private val DarkPalette = SlotPalette(true)
private val LocalPalette = staticCompositionLocalOf { LightPalette }
val SlotOneColors: SlotPalette @Composable get() = LocalPalette.current

@Composable
fun SubjectColorId.palette(): SubjectPalette =
    if (SlotOneColors.dark) darkSubjects.getValue(this) else lightSubjects.getValue(this)

private val lightSubjects = SubjectColorId.entries.associateWith { when (it) {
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
        accent = Color(0xFFC0470B),
    )
    SubjectColorId.AMBER -> SubjectPalette(
        fill = Color(0xFFFEF6D8),
        onFill = Color(0xFF7A5207),
        soft = Color(0xFFFFFBEF),
        accent = Color(0xFFA85B08),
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
} }

private val darkSubjects = SubjectColorId.entries.associateWith { color ->
    val accent = when (color) {
        SubjectColorId.COBALT -> Color(0xFF87CFFF)
        SubjectColorId.INDIGO -> Color(0xFFB8A6FF)
        SubjectColorId.AMBER -> Color(0xFFF4CE79)
        SubjectColorId.ORANGE -> Color(0xFFFFAC79)
        SubjectColorId.ROSE -> Color(0xFFF39EC4)
        SubjectColorId.EMERALD -> Color(0xFF82D9AC)
        SubjectColorId.TEAL -> Color(0xFF78DBD4)
        SubjectColorId.SLATE -> Color(0xFFBCC2CD)
    }
    SubjectPalette(
        fill = lerp(DarkPalette.Surface, accent, .18f),
        onFill = lerp(accent, Color.White, .28f),
        soft = lerp(DarkPalette.Surface, accent, .07f),
        accent = accent,
    )
}

data class CalendarTone(
    val bg: Color,
    val fg: Color,
    val border: Color,
    val dot: Color,
)

@Composable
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

private fun SlotPalette.materialScheme() = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = Accent,
    onPrimary = if (dark) Canvas else Color.White,
    primaryContainer = AccentSoft,
    onPrimaryContainer = Accent,
    secondary = InkPrimary,
    onSecondary = Canvas,
    secondaryContainer = SurfaceMuted,
    onSecondaryContainer = InkPrimary,
    background = Canvas,
    onBackground = InkPrimary,
    surface = Surface,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceMuted,
    surfaceContainer = Surface,
    surfaceContainerHigh = SurfaceMuted,
    surfaceContainerHighest = SurfaceMuted,
    onSurfaceVariant = InkSecondary,
    outline = HairlineStrong,
    outlineVariant = Hairline,
    error = Danger,
    onError = if (dark) Canvas else Color.White,
    errorContainer = DangerSoft,
    onErrorContainer = Danger,
)

private val lightScheme = LightPalette.materialScheme()
private val darkScheme = DarkPalette.materialScheme()

val SlotOneTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.7).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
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
fun SlotOneTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPalette provides if (dark) DarkPalette else LightPalette) {
        MaterialTheme(
            colorScheme = if (dark) darkScheme else lightScheme,
            typography = SlotOneTypography,
            content = content,
        )
    }
}
