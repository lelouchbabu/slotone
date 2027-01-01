package com.nitc.slotone.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nitc.slotone.R
import com.nitc.slotone.model.AcademicDayKind
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.model.ThemeMode

internal fun ThemeMode.isDark(systemDark: Boolean): Boolean = when (this) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Immutable
class SlotPalette(val dark: Boolean) {
    // Shared by Compose and the timetable image exporter.
    val Canvas = if (dark) Color(0xFF080809) else Color(0xFFFFFFFF)
    val SurfaceSubtle = if (dark) Color(0xFF101013) else Color(0xFFF7F7F9)
    val Surface = if (dark) Color(0xFF141418) else Color(0xFFFFFFFF)
    val SurfaceElevated = if (dark) Color(0xFF1E1E23) else Color(0xFFFFFFFF)
    val SurfaceMuted = if (dark) Color(0xFF25252B) else Color(0xFFF0F0F3)
    val SurfaceHighlight = if (dark) Color(0xFF333339) else Color(0xFFE5EDF9)

    // Architectural Hairlines & Gridlines
    val Hairline = if (dark) Color(0xFF2A2A30) else Color(0xFFE6E6EB)
    val HairlineStrong = if (dark) Color(0xFF424249) else Color(0xFFCBD5E1)
    val GridLine = if (dark) Color(0xFF2B2B31) else Color(0xFFE5ECF5)
    val SheetScrim = if (dark) Color(0xC2000000) else Color(0x520F172A)

    val InkPrimary = if (dark) Color(0xFFF4F4F6) else Color(0xFF19191E)
    val InkSecondary = if (dark) Color(0xFFCBCBD0) else Color(0xFF494950)
    val InkMuted = if (dark) Color(0xFFA7A7B0) else Color(0xFF62626C)
    val InkSubtle = if (dark) Color(0xFF9C9CA6) else Color(0xFF676771)

    // Controls and selection
    val Action = if (dark) Color(0xFFECECF0) else Color(0xFF19191E)
    val OnAction = if (dark) Color(0xFF141418) else Color.White
    val Selection = Action
    val TabFill = if (dark) Color(0xFF2D3036) else Color(0xFFE2ECFF)
    val TabInk = if (dark) Color(0xFFD2DFFE) else Color(0xFF1749BE)

    val Accent = if (dark) Color(0xFF89B4FF) else Color(0xFF205CC7)
    val AccentSoft = if (dark) Color(0xFF1A202B) else Color(0xFFEFF6FF)
    val AccentBorder = if (dark) Color(0xFF364356) else Color(0xFFBFDBFE)
    val AccentButton = if (dark) Color(0xFF2866D4) else Accent
    val OnAccent = Color.White
    val DateFill = AccentButton
    val OnDate = OnAccent
    val Toolbar = if (dark) Color(0xFF25252A) else Color(0xFFF1F1F4)
    val Sheet = if (dark) Surface else Color(0xFFF5F5F7)

    val Safe = if (dark) Color(0xFF88C4A1) else Color(0xFF12743B)
    val OnSafe = if (dark) Color(0xFF10291E) else Color.White
    val SafeSoft = if (dark) Color(0xFF19271F) else Color(0xFFECFDF5)
    val SafeBorder = if (dark) Color(0xFF305345) else Color(0xFFA7F3D0)
    val SafeButton = if (dark) Color(0xFF226849) else Color(0xFF047853)
    val OnSafeButton = Color.White

    val Danger = if (dark) Color(0xFFED958C) else Color(0xFFCA2432)
    val OnDanger = if (dark) Color(0xFF3C1118) else Color.White
    val DangerSoft = if (dark) Color(0xFF30201F) else Color(0xFFFEF2F2)
    val DangerBorder = if (dark) Color(0xFF64353F) else Color(0xFFFECACA)
    val DangerButton = if (dark) Color(0xFFAB3447) else Color(0xFFCA2432)
    val OnDangerButton = Color.White

    val Warning = if (dark) Color(0xFFE1BB7D) else Color(0xFFA84B08)
    val OnWarning = if (dark) Color(0xFF30200B) else Color.White
    val WarningSoft = if (dark) Color(0xFF342B1D) else Color(0xFFFFFBEB)
    val WarningBorder = if (dark) Color(0xFF594629) else Color(0xFFFDE68A)

    val Exam = if (dark) Color(0xFFF9A77E) else Color(0xFFC2410C)
    val ExamSoft = if (dark) Color(0xFF38271F) else Color(0xFFFFF7ED)
    val ExamBorder = if (dark) Color(0xFF644332) else Color(0xFFFED7AA)

    val Fest = if (dark) Color(0xFFBBACDB) else Color(0xFF7C3AED)
    val FestSoft = if (dark) Color(0xFF2C253D) else Color(0xFFF5F3FF)
    val FestBorder = if (dark) Color(0xFF504069) else Color(0xFFDDD6FE)

    val Buffer = if (dark) Color(0xFF88C8C2) else Color(0xFF0F766E)
    val BufferSoft = if (dark) Color(0xFF172F30) else Color(0xFFF0FDFA)
    val BufferBorder = if (dark) Color(0xFF2F534F) else Color(0xFF99F6E4)

    val Enrollment = if (dark) Color(0xFFE6CE84) else Color(0xFF935B06)
    val EnrollmentSoft = if (dark) Color(0xFF322D1E) else Color(0xFFFEFCE8)

    // Sheet & Matrix Header Surfaces
    val SheetHeaderBg = if (dark) Color(0xFF141418) else Color(0xFFF4F7FB)
    val SheetTodayBg = if (dark) Color(0xFF202638) else Color(0xFFEBF3FF)
}

data class SubjectPalette(
    val fill: Color,      // Tinted surface for timetable tiles & pills
    val onFill: Color,    // Crisp high-contrast ink on fill
    val soft: Color,      // Subtle whisper tint
    val accent: Color,    // Saturated accent bar / dot / swatch
    val border: Color = accent.copy(alpha = 0.35f),
)

private val lightPalette = SlotPalette(false)
private val darkPalette = SlotPalette(true)
private val LocalPalette = staticCompositionLocalOf { lightPalette }

internal fun paletteFor(dark: Boolean) = if (dark) darkPalette else lightPalette

val SlotOneColors: SlotPalette
    @Composable @ReadOnlyComposable get() = LocalPalette.current

internal fun subjectPaletteFor(colorId: SubjectColorId, dark: Boolean): SubjectPalette =
    (if (dark) darkSubjects else lightSubjects).getValue(colorId)

@Composable
@ReadOnlyComposable
fun SubjectColorId.palette(): SubjectPalette = subjectPaletteFor(this, SlotOneColors.dark)

private val darkSubjects = SubjectColorId.entries.associateWith {
    val accent = when (it) {
        SubjectColorId.COBALT -> Color(0xFF8BB3E4)
        SubjectColorId.ORANGE -> Color(0xFFDE9E76)
        SubjectColorId.AMBER -> Color(0xFFDFC275)
        SubjectColorId.ROSE -> Color(0xFFDD98AE)
        SubjectColorId.EMERALD -> darkPalette.Safe
        SubjectColorId.INDIGO -> darkPalette.Fest
        SubjectColorId.TEAL -> darkPalette.Buffer
        SubjectColorId.SLATE -> Color(0xFFAEB4BF)
    }
    SubjectPalette(
        fill = lerp(darkPalette.Surface, accent, .19f),
        onFill = lerp(accent, Color.White, .52f),
        soft = lerp(darkPalette.Surface, accent, .08f),
        accent = accent,
        border = lerp(darkPalette.Surface, accent, .32f),
    )
}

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

internal fun SlotPalette.materialScheme() = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = Accent,
    onPrimary = if (dark) Canvas else OnAccent,
    primaryContainer = AccentSoft,
    onPrimaryContainer = Accent,
    secondary = InkPrimary,
    onSecondary = Canvas,
    secondaryContainer = SurfaceMuted,
    onSecondaryContainer = InkPrimary,
    tertiary = Buffer,
    onTertiary = if (dark) Canvas else OnAccent,
    tertiaryContainer = BufferSoft,
    onTertiaryContainer = Buffer,
    inverseSurface = InkPrimary,
    inverseOnSurface = Canvas,
    inversePrimary = if (dark) lightPalette.Accent else darkPalette.Accent,
    surfaceTint = Accent,
    surfaceDim = SurfaceSubtle,
    surfaceBright = if (dark) SurfaceHighlight else Surface,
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

private val lightScheme = lightPalette.materialScheme()
private val darkScheme = darkPalette.materialScheme()

val DmSans = FontFamily(
    Font(R.font.dm_regular, FontWeight.Normal),
    Font(R.font.dm_medium, FontWeight.Medium),
    Font(R.font.dm_bold, FontWeight.Bold),
)

val SlotOneTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 56.sp,
        lineHeight = 64.sp,
        fontFeatureSettings = "tnum",
    ),
    displayMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 52.sp,
        fontFeatureSettings = "tnum",
    ),
    displaySmall = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineLarge = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.5).sp,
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
        fontFeatureSettings = "tnum",
    ),
    bodyLarge = TextStyle(
        fontFamily = DmSans,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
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
        fontFeatureSettings = "tnum",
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
        fontFeatureSettings = "tnum",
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
fun SlotOneTheme(dark: Boolean, content: @Composable () -> Unit) {
    val palette = paletteFor(dark)
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalContentColor provides palette.InkPrimary,
    ) {
        MaterialTheme(
            colorScheme = if (dark) darkScheme else lightScheme,
            typography = SlotOneTypography,
            content = content,
        )
    }
}
