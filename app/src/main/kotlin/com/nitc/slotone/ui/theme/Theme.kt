package com.nitc.slotone.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nitc.slotone.R
import com.nitc.slotone.model.AcademicDayKind
import com.nitc.slotone.model.SubjectColorId

object SlotOneColors {
    val Canvas = Color(0xFFF8FAFC)
    val SurfaceSubtle = Color(0xFFEEF2F7)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceElevated = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFF1F5F9)
    val SurfaceHighlight = Color(0xFFE5EDF9)

    // Perimeter Borders & Gridlines
    val Hairline = Color(0xFFE8EDF4)
    val HairlineStrong = Color(0xFFCBD5E1)
    val GridLine = Color(0xFFE5ECF5)
    val SheetScrim = Color(0x520F172A)

    val InkPrimary = Color(0xFF0F172A)
    val InkSecondary = Color(0xFF475569)
    val InkMuted = Color(0xFF58687E)
    val InkSubtle = Color(0xFF78889E)

    // Primary Interactive & Accent Tokens
    val Action = Color(0xFF0F172A)
    val OnAction = Color.White
    val Selection = Color(0xFF0F172A)

    val Accent = Color(0xFF2058D6)
    val AccentSoft = Color(0xFFEFF6FF)
    val AccentBorder = Color(0xFFBFDBFE)
    val AccentButton = Color(0xFF2563EB)
    val OnAccent = Color.White

    val Safe = Color(0xFF15803D)
    val OnSafe = Color.White
    val SafeSoft = Color(0xFFECFDF5)
    val SafeBorder = Color(0xFFA7F3D0)
    val SafeButton = Color(0xFF059669)
    val OnSafeButton = Color.White

    val Danger = Color(0xFFDC2626)
    val OnDanger = Color.White
    val DangerSoft = Color(0xFFFEF2F2)
    val DangerBorder = Color(0xFFFECACA)
    val DangerButton = Color(0xFFDC2626)
    val OnDangerButton = Color.White

    val Warning = Color(0xFFB45309)
    val OnWarning = Color.White
    val WarningSoft = Color(0xFFFFFBEB)
    val WarningBorder = Color(0xFFFDE68A)

    val Exam = Color(0xFFC2410C)
    val ExamSoft = Color(0xFFFFF7ED)
    val ExamBorder = Color(0xFFFED7AA)

    val Fest = Color(0xFF7C3AED)
    val FestSoft = Color(0xFFF5F3FF)
    val FestBorder = Color(0xFFDDD6FE)

    val Buffer = Color(0xFF0F766E)
    val BufferSoft = Color(0xFFF0FDFA)
    val BufferBorder = Color(0xFF99F6E4)

    val Enrollment = Color(0xFFA16207)
    val EnrollmentSoft = Color(0xFFFEFCE8)

    // Sheet & Matrix Header Surfaces
    val SheetHeaderBg = Color(0xFFF4F7FB)
    val SheetTodayBg = Color(0xFFEBF3FF)
}

data class SubjectPalette(
    val fill: Color,      // Tinted surface for timetable tiles & pills
    val onFill: Color,    // Crisp high-contrast ink on fill
    val soft: Color,      // Subtle whisper tint
    val accent: Color,    // Saturated accent bar / dot / swatch
    val border: Color = accent.copy(alpha = 0.35f),
)

fun SubjectColorId.palette(): SubjectPalette = lightSubjects.getValue(this)

private val lightSubjects = SubjectColorId.entries.associateWith {
    when (it) {
        SubjectColorId.COBALT -> SubjectPalette(
            fill = Color(0xFFE6F3FE),
            onFill = Color(0xFF0A4A73),
            soft = Color(0xFFF2F9FF),
            accent = Color(0xFF0284C7),
            border = Color(0xFFBAE0FA),
        )
        SubjectColorId.ORANGE -> SubjectPalette(
            fill = Color(0xFFFFEFE0),
            onFill = Color(0xFF8A3808),
            soft = Color(0xFFFFF8F2),
            accent = Color(0xFFEA580C),
            border = Color(0xFFFED2AA),
        )
        SubjectColorId.AMBER -> SubjectPalette(
            fill = Color(0xFFFEF5D3),
            onFill = Color(0xFF784E06),
            soft = Color(0xFFFFFBEF),
            accent = Color(0xFFD97706),
            border = Color(0xFFFDE08A),
        )
        SubjectColorId.ROSE -> SubjectPalette(
            fill = Color(0xFFFCE8F3),
            onFill = Color(0xFF8C1A54),
            soft = Color(0xFFFFF5FA),
            accent = Color(0xFFDB2777),
            border = Color(0xFFFBC4E1),
        )
        SubjectColorId.EMERALD -> SubjectPalette(
            fill = Color(0xFFE6F8EE),
            onFill = Color(0xFF125A30),
            soft = Color(0xFFF2FCF6),
            accent = Color(0xFF16A34A),
            border = Color(0xFFB3ECCA),
        )
        SubjectColorId.INDIGO -> SubjectPalette(
            fill = Color(0xFFEFEAFF),
            onFill = Color(0xFF4A2199),
            soft = Color(0xFFF7F5FF),
            accent = Color(0xFF7C3AED),
            border = Color(0xFFD5C4FE),
        )
        SubjectColorId.TEAL -> SubjectPalette(
            fill = Color(0xFFE3F7F4),
            onFill = Color(0xFF0E5750),
            soft = Color(0xFFF0FCFA),
            accent = Color(0xFF0D9488),
            border = Color(0xFFA7E8DF),
        )
        SubjectColorId.SLATE -> SubjectPalette(
            fill = Color(0xFFECEFF5),
            onFill = Color(0xFF273447),
            soft = Color(0xFFF5F7FA),
            accent = Color(0xFF64748B),
            border = Color(0xFFCFD8E5),
        )
    }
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
            bg = SlotOneColors.SurfaceSubtle,
            fg = SlotOneColors.InkMuted,
            border = SlotOneColors.Hairline.copy(alpha = 0.65f),
            dot = SlotOneColors.InkSubtle,
        )
    }
}

private fun SlotOneColors.materialScheme() = (lightColorScheme()).copy(
    primary = Accent,
    onPrimary = Color.White,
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
    surfaceContainerLowest = Canvas,
    surfaceContainerLow = SurfaceSubtle,
    surfaceContainer = Surface,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = SurfaceMuted,
    onSurfaceVariant = InkSecondary,
    outline = HairlineStrong,
    outlineVariant = Hairline,
    scrim = SheetScrim,
    error = Danger,
    onError = OnDanger,
    errorContainer = DangerSoft,
    onErrorContainer = Danger,
)

private val lightScheme = SlotOneColors.materialScheme()
val DmSans = FontFamily(
    Font(R.font.dm_regular, FontWeight.Normal),
    Font(R.font.dm_medium, FontWeight.Medium),
    Font(R.font.dm_bold, FontWeight.Bold),
)

val SlotOneTypography = Typography(
    bodyLarge = TextStyle(fontFamily = DmSans, fontSize = 16.sp),
    displaySmall = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineSmall = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum",
    ),
    titleLarge = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.1).sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun SlotOneTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightScheme, typography = SlotOneTypography, content = content)
}
