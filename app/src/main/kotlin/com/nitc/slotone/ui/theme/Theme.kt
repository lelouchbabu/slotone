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
    // Cool-slate obsidian elevation ladder in dark mode (Canvas < SurfaceSubtle < Surface < SurfaceElevated < SurfaceMuted)
    val Canvas = if (dark) Color(0xFF0D111C) else Color(0xFFF8FAFC)
    val SurfaceSubtle = if (dark) Color(0xFF141A29) else Color(0xFFEEF2F7)
    val Surface = if (dark) Color(0xFF192132) else Color(0xFFFFFFFF)
    val SurfaceElevated = if (dark) Color(0xFF222D43) else Color(0xFFFFFFFF)
    val SurfaceMuted = if (dark) Color(0xFF28344B) else Color(0xFFF1F5F9)
    val SurfaceHighlight = if (dark) Color(0xFF293D61) else Color(0xFFE5EDF9)

    // Perimeter Borders & Gridlines
    val Hairline = if (dark) Color(0xFF283349) else Color(0xFFE8EDF4)
    val HairlineStrong = if (dark) Color(0xFF40506C) else Color(0xFFCBD5E1)
    val GridLine = if (dark) Color(0xFF222D40) else Color(0xFFE5ECF5)
    val SheetScrim = if (dark) Color(0xAC030611) else Color(0x520F172A)

    val InkPrimary = if (dark) Color(0xFFF2F5FF) else Color(0xFF0F172A)
    val InkSecondary = if (dark) Color(0xFFC5D0E5) else Color(0xFF475569)
    val InkMuted = if (dark) Color(0xFFA5B4CF) else Color(0xFF58687E)
    val InkSubtle = if (dark) Color(0xFF93A4C1) else Color(0xFF5E6F84)

    // Primary Interactive & Accent Tokens (signature cobalt in dark mode instead of glaring white slabs)
    val Action = if (dark) Color(0xFF315ED5) else Color(0xFF0F172A)
    val OnAction = Color.White
    val Selection = Action
    val DateFill = if (dark) Color(0xFFA7C4FF) else Color(0xFF245BE0)
    val OnDate = if (dark) Color(0xFF0B224B) else Color.White
    val TabFill = if (dark) Color(0xFF293F66) else Color(0xFFE2ECFF)
    val TabInk = if (dark) Color(0xFFC6DAFF) else Color(0xFF1749BE)

    val Accent = if (dark) Color(0xFF98BBFF) else Color(0xFF2058D6)
    val AccentSoft = if (dark) Color(0xFF182B4B) else Color(0xFFEFF6FF)
    val AccentBorder = if (dark) Color(0xFF304E80) else Color(0xFFBFDBFE)
    val AccentButton = if (dark) Color(0xFF315ED5) else Color(0xFF2563EB)
    val OnAccent = Color.White

    val Safe = if (dark) Color(0xFF6CE5A6) else Color(0xFF12743B)
    val OnSafe = if (dark) Color(0xFF072115) else Color.White
    val SafeSoft = if (dark) Color(0xFF10312C) else Color(0xFFECFDF5)
    val SafeBorder = if (dark) Color(0xFF245444) else Color(0xFFA7F3D0)
    val SafeButton = if (dark) Color(0xFF147D4B) else Color(0xFF047853)
    val OnSafeButton = Color.White

    val Danger = if (dark) Color(0xFFFF8F8F) else Color(0xFFCA2432)
    val OnDanger = if (dark) Color(0xFF2E0B0E) else Color.White
    val DangerSoft = if (dark) Color(0xFF361F2B) else Color(0xFFFEF2F2)
    val DangerBorder = if (dark) Color(0xFF633342) else Color(0xFFFECACA)
    val DangerButton = if (dark) Color(0xFFC2303B) else Color(0xFFCA2432)
    val OnDangerButton = Color.White

    val Warning = if (dark) Color(0xFFF6C46D) else Color(0xFFA84B08)
    val OnWarning = if (dark) Color(0xFF2B1907) else Color.White
    val WarningSoft = if (dark) Color(0xFF30281E) else Color(0xFFFFFBEB)
    val WarningBorder = if (dark) Color(0xFF564327) else Color(0xFFFDE68A)

    val Exam = if (dark) Color(0xFFFFAD7A) else Color(0xFFC2410C)
    val ExamSoft = if (dark) Color(0xFF33231F) else Color(0xFFFFF7ED)
    val ExamBorder = if (dark) Color(0xFF523123) else Color(0xFFFED7AA)

    val Fest = if (dark) Color(0xFFC2A6FF) else Color(0xFF7C3AED)
    val FestSoft = if (dark) Color(0xFF28213F) else Color(0xFFF5F3FF)
    val FestBorder = if (dark) Color(0xFF3C305B) else Color(0xFFDDD6FE)

    val Buffer = if (dark) Color(0xFF6ED5CA) else Color(0xFF0F766E)
    val BufferSoft = if (dark) Color(0xFF113034) else Color(0xFFF0FDFA)
    val BufferBorder = if (dark) Color(0xFF21464C) else Color(0xFF99F6E4)

    val Enrollment = if (dark) Color(0xFFEBC873) else Color(0xFF935B06)
    val EnrollmentSoft = if (dark) Color(0xFF302A20) else Color(0xFFFEFCE8)

    // Sheet & Matrix Header Surfaces
    val SheetHeaderBg = if (dark) Color(0xFF141A29) else Color(0xFFF4F7FB)
    val SheetTodayBg = if (dark) Color(0xFF1A3050) else Color(0xFFEBF3FF)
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
        SubjectColorId.COBALT -> Color(0xFF71BEF6)
        SubjectColorId.ORANGE -> Color(0xFFFFA272)
        SubjectColorId.AMBER -> Color(0xFFF3C85B)
        SubjectColorId.ROSE -> Color(0xFFFA8DB6)
        SubjectColorId.EMERALD -> Color(0xFF72D49D)
        SubjectColorId.INDIGO -> Color(0xFFB29AFF)
        SubjectColorId.TEAL -> Color(0xFF62D2C9)
        SubjectColorId.SLATE -> Color(0xFFA4B4CC)
    }
    SubjectPalette(
        fill = lerp(darkPalette.Surface, accent, .21f),
        onFill = lerp(accent, Color.White, .56f),
        soft = lerp(darkPalette.Surface, accent, .09f),
        accent = accent,
        border = lerp(darkPalette.Surface, accent, .38f),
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
