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

@Immutable
class SlotPalette(val dark: Boolean) {
    // Pure studio OLED monochrome ladder (zero blue fog, zero olive/beige mud)
    val Canvas = if (dark) Color(0xFF000000) else Color(0xFFF8FAFC)
    val SurfaceSubtle = if (dark) Color(0xFF0C0C0D) else Color(0xFFEEF2F7)
    val Surface = if (dark) Color(0xFF141416) else Color(0xFFFFFFFF)
    val SurfaceElevated = if (dark) Color(0xFF1D1D20) else Color(0xFFFFFFFF)
    val SurfaceMuted = if (dark) Color(0xFF27272B) else Color(0xFFF1F5F9)
    val SurfaceHighlight = if (dark) Color(0xFF333338) else Color(0xFFE5EDF9)

    // Architectural Hairlines & Gridlines
    val Hairline = if (dark) Color(0xFF222226) else Color(0xFFE8EDF4)
    val HairlineStrong = if (dark) Color(0xFF3D3D44) else Color(0xFFCBD5E1)
    val GridLine = if (dark) Color(0xFF1C1C20) else Color(0xFFE5ECF5)
    val SheetScrim = if (dark) Color(0xC2000000) else Color(0x520F172A)

    val InkPrimary = if (dark) Color(0xFFFFFFFF) else Color(0xFF0F172A)
    val InkSecondary = if (dark) Color(0xFFC9C9CF) else Color(0xFF475569)
    val InkMuted = if (dark) Color(0xFF9E9EA6) else Color(0xFF58687E)
    val InkSubtle = if (dark) Color(0xFF909099) else Color(0xFF5E6F84)

    // Stark monochrome controls + Swiss Signal Vermilion hardware accent on OLED black.
    val Action = if (dark) Color(0xFFFFFFFF) else Color(0xFF0F172A)
    val OnAction = if (dark) Color(0xFF000000) else Color.White
    val Selection = Action
    val DateFill = if (dark) Color(0xFFFFFFFF) else Color(0xFF245BE0)
    val OnDate = if (dark) Color(0xFF000000) else Color.White
    val TabFill = if (dark) Color(0xFF26262B) else Color(0xFFE2ECFF)
    val TabInk = if (dark) Color(0xFFFFFFFF) else Color(0xFF1749BE)

    val Accent = if (dark) Color(0xFFFF7A4D) else Color(0xFF2058D6)
    val AccentSoft = if (dark) Color(0xFF22120D) else Color(0xFFEFF6FF)
    val AccentBorder = if (dark) Color(0xFF4A2519) else Color(0xFFBFDBFE)
    val AccentButton = if (dark) Color(0xFFC93D16) else Color(0xFF2563EB)
    val OnAccent = Color.White

    val Safe = if (dark) Color(0xFF47E68A) else Color(0xFF12743B)
    val OnSafe = if (dark) Color(0xFF041C0E) else Color.White
    val SafeSoft = if (dark) Color(0xFF0C2014) else Color(0xFFECFDF5)
    val SafeBorder = if (dark) Color(0xFF1A452C) else Color(0xFFA7F3D0)
    val SafeButton = if (dark) Color(0xFF157D40) else Color(0xFF047853)
    val OnSafeButton = Color.White

    val Danger = if (dark) Color(0xFFFF6678) else Color(0xFFCA2432)
    val OnDanger = if (dark) Color(0xFF24040A) else Color.White
    val DangerSoft = if (dark) Color(0xFF260E12) else Color(0xFFFEF2F2)
    val DangerBorder = if (dark) Color(0xFF521C25) else Color(0xFFFECACA)
    val DangerButton = if (dark) Color(0xFFC01734) else Color(0xFFCA2432)
    val OnDangerButton = Color.White

    val Warning = if (dark) Color(0xFFFFC845) else Color(0xFFA84B08)
    val OnWarning = if (dark) Color(0xFF221602) else Color.White
    val WarningSoft = if (dark) Color(0xFF241B0A) else Color(0xFFFFFBEB)
    val WarningBorder = if (dark) Color(0xFF4C3812) else Color(0xFFFDE68A)

    val Exam = if (dark) Color(0xFFFF8852) else Color(0xFFC2410C)
    val ExamSoft = if (dark) Color(0xFF26150C) else Color(0xFFFFF7ED)
    val ExamBorder = if (dark) Color(0xFF522B17) else Color(0xFFFED7AA)

    val Fest = if (dark) Color(0xFFC794FF) else Color(0xFF7C3AED)
    val FestSoft = if (dark) Color(0xFF1D122B) else Color(0xFFF5F3FF)
    val FestBorder = if (dark) Color(0xFF402460) else Color(0xFFDDD6FE)

    val Buffer = if (dark) Color(0xFF3CE3C8) else Color(0xFF0F766E)
    val BufferSoft = if (dark) Color(0xFF0B211E) else Color(0xFFF0FDFA)
    val BufferBorder = if (dark) Color(0xFF194740) else Color(0xFF99F6E4)

    val Enrollment = if (dark) Color(0xFFFFE04D) else Color(0xFF935B06)
    val EnrollmentSoft = if (dark) Color(0xFF241F0A) else Color(0xFFFEFCE8)

    // Sheet & Matrix Header Surfaces
    val SheetHeaderBg = if (dark) Color(0xFF0C0C0D) else Color(0xFFF4F7FB)
    val SheetTodayBg = if (dark) Color(0xFF1E1E22) else Color(0xFFEBF3FF)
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
internal fun paletteFor(dark: Boolean) = if (dark) darkPalette else lightPalette
private val LocalPalette = staticCompositionLocalOf { lightPalette }

val SlotOneColors: SlotPalette
    @Composable @ReadOnlyComposable get() = LocalPalette.current

internal fun subjectPaletteFor(colorId: SubjectColorId, dark: Boolean): SubjectPalette =
    (if (dark) darkSubjects else lightSubjects).getValue(colorId)

@Composable
@ReadOnlyComposable
fun SubjectColorId.palette(): SubjectPalette = subjectPaletteFor(this, SlotOneColors.dark)

private val darkSubjects = SubjectColorId.entries.associateWith {
    val accent = when (it) {
        SubjectColorId.COBALT -> Color(0xFF6CB4FF)
        SubjectColorId.ORANGE -> Color(0xFFFF8A4C)
        SubjectColorId.AMBER -> Color(0xFFFFD046)
        SubjectColorId.ROSE -> Color(0xFFFF6B9D)
        SubjectColorId.EMERALD -> Color(0xFF47E68A)
        SubjectColorId.INDIGO -> Color(0xFFB48CFF)
        SubjectColorId.TEAL -> Color(0xFF3CE3C8)
        SubjectColorId.SLATE -> Color(0xFFA6ACB8)
    }
    SubjectPalette(
        fill = lerp(darkPalette.Surface, accent, .15f),
        onFill = lerp(accent, Color.White, .62f),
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

private fun SlotPalette.materialScheme() = (if (dark) darkColorScheme() else lightColorScheme()).copy(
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
    surfaceDim = if (dark) Canvas else SurfaceSubtle,
    surfaceBright = if (dark) SurfaceMuted else Surface,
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
    displayLarge = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Bold, fontSize = 56.sp, lineHeight = 64.sp),
    displayMedium = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 52.sp),
    headlineLarge = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Bold, fontSize = 34.sp,
        lineHeight = 40.sp, letterSpacing = (-1.35).sp),
    bodyLarge = TextStyle(fontFamily = DmSans, fontSize = 16.sp, lineHeight = 22.sp),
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

enum class Appearance { System, Light, Dark }

val LocalAppearance = staticCompositionLocalOf { Appearance.System }
val LocalSetAppearance = staticCompositionLocalOf<(Appearance) -> Unit> { {} }

@Composable
fun SlotOneTheme(
    appearance: Appearance,
    dark: Boolean,
    onAppearanceChange: (Appearance) -> Unit,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(dark)
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalContentColor provides palette.InkPrimary,
        LocalAppearance provides appearance,
        LocalSetAppearance provides onAppearanceChange,
    ) {
        MaterialTheme(
            colorScheme = if (dark) darkScheme else lightScheme,
            typography = SlotOneTypography,
            content = content,
        )
    }
}
