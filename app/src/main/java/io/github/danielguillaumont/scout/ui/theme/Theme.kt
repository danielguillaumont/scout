package io.github.danielguillaumont.scout.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.danielguillaumont.scout.R

private fun c(argb: Long) = Color(argb)

// Fonts (bundled, OFL). They are variable fonts, so each weight sets the "wght" axis explicitly.
@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: FontWeight) =
    Font(res, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val Nunito = FontFamily(
    variable(R.font.nunito, FontWeight.Bold),
    variable(R.font.nunito, FontWeight.ExtraBold),
    variable(R.font.nunito, FontWeight.Black),
)
val Atkinson = FontFamily(
    variable(R.font.atkinson_next, FontWeight.Normal),
    variable(R.font.atkinson_next, FontWeight.Medium),
    variable(R.font.atkinson_next, FontWeight.SemiBold),
    variable(R.font.atkinson_next, FontWeight.Bold),
)
val AtkinsonMono = FontFamily(
    variable(R.font.atkinson_mono, FontWeight.Normal),
    variable(R.font.atkinson_mono, FontWeight.SemiBold),
)

/** Colours that Material's scheme has no slot for. */
@Immutable
data class ScoutColors(
    val scamFill: Color,
    val scamTint: Color,
    val scamText: Color,
    val carefulFill: Color,
    val carefulTint: Color,
    val carefulText: Color,
    val clearFill: Color,
    val clearTint: Color,
    val clearText: Color,
    val chipBackground: Color,
    val chipText: Color,
    val celebrate: Color,
    val furTan: Color,
    val patchBrown: Color,
    val muzzle: Color,
    val ink: Color,
    val tagGold: Color,
    val tongue: Color,
    val collar: Color,
)

private val LightScout = ScoutColors(
    scamFill = c(Palette.ScamFill), scamTint = c(Palette.ScamTint), scamText = c(Palette.ScamText),
    carefulFill = c(Palette.CarefulFill), carefulTint = c(Palette.CarefulTint), carefulText = c(Palette.CarefulText),
    clearFill = c(Palette.ClearFill), clearTint = c(Palette.ClearTint), clearText = c(Palette.ClearText),
    chipBackground = c(Palette.TagTint), chipText = c(Palette.DeepCollar), celebrate = c(Palette.TennisBall),
    furTan = c(Palette.FurTan), patchBrown = c(Palette.PatchBrown), muzzle = c(Palette.MuzzleCream), ink = c(Palette.Ink),
    tagGold = c(Palette.TagGold), tongue = c(Palette.Tongue), collar = c(Palette.CollarBlue),
)

private val DarkScout = LightScout.copy(
    scamTint = c(Palette.ScamTintDark), scamText = c(Palette.ScamTextDark),
    carefulTint = c(Palette.CarefulTintDark), carefulText = c(Palette.CarefulTextDark),
    clearTint = c(Palette.ClearTintDark), clearText = c(Palette.ClearTextDark),
    chipBackground = c(Palette.NightTagTint), chipText = c(Palette.NightTagText),
    collar = c(Palette.CollarBlueLight),
)

private val LightScheme = lightColorScheme(
    primary = c(Palette.CollarBlue),
    onPrimary = c(Palette.Paper),
    primaryContainer = c(Palette.TagTint),
    onPrimaryContainer = c(Palette.DeepCollar),
    secondary = c(Palette.PatchBrown),
    onSecondary = c(Palette.Paper),
    background = c(Palette.BiscuitCream),
    onBackground = c(Palette.Ink),
    surface = c(Palette.Paper),
    onSurface = c(Palette.Ink),
    surfaceVariant = c(Palette.Oat),
    onSurfaceVariant = c(Palette.Slate),
    surfaceContainer = c(Palette.Paper),
    surfaceContainerLow = c(Palette.Paper),
    surfaceContainerHigh = c(Palette.Oat),
    outline = c(Palette.Crumb),
    outlineVariant = c(Palette.Crumb),
    error = c(Palette.ScamText),
)

private val DarkScheme = darkColorScheme(
    primary = c(Palette.CollarBlueLight),
    onPrimary = c(Palette.NightOnPrimary),
    primaryContainer = c(Palette.NightTagTint),
    onPrimaryContainer = c(Palette.NightTagText),
    secondary = c(Palette.FurTan),
    onSecondary = c(Palette.Ink),
    background = c(Palette.NightWalk),
    onBackground = c(Palette.MoonCream),
    surface = c(Palette.NightSurface),
    onSurface = c(Palette.MoonCream),
    surfaceVariant = c(Palette.NightSurfaceVariant),
    onSurfaceVariant = c(Palette.NightSlate),
    surfaceContainer = c(Palette.NightSurface),
    surfaceContainerLow = c(Palette.NightSurface),
    surfaceContainerHigh = c(Palette.NightSurfaceVariant),
    outline = c(Palette.NightOutline),
    outlineVariant = c(Palette.NightOutline),
    error = c(Palette.ScamTextDark),
)

/** Type scale from BRAND.md 10.2. Body is 18sp on purpose: bigger than Material's default. */
val ScoutTypography = Typography(
    displayLarge = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 38.sp),
    displayMedium = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 36.sp),
    headlineLarge = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    headlineMedium = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Normal, fontSize = 18.sp, lineHeight = 27.sp),
    bodyMedium = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodySmall = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    labelMedium = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    labelSmall = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
)

val MonoStyle = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp)

val ScoutShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Spacing and sizing from BRAND.md 10.3. */
@Immutable
data class ScoutDimens(
    val screenPadding: Dp = 20.dp,
    val itemGap: Dp = 12.dp,
    val sectionGap: Dp = 24.dp,
    val minTouch: Dp = 56.dp,
    val primaryButtonHeight: Dp = 60.dp,
)

/** Simple mode: bigger text and targets, fewer features. */
@Immutable
data class ScoutMode(val simple: Boolean = false)

val LocalScoutColors = staticCompositionLocalOf { LightScout }
val LocalScoutDimens = staticCompositionLocalOf { ScoutDimens() }
val LocalScoutMode = staticCompositionLocalOf { ScoutMode() }

object ScoutTheme {
    val colors: ScoutColors
        @Composable get() = LocalScoutColors.current
    val dimens: ScoutDimens
        @Composable get() = LocalScoutDimens.current
    val simple: Boolean
        @Composable get() = LocalScoutMode.current.simple
}

@Composable
fun ScoutTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    simpleMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scaledDensity = if (simpleMode) Density(density.density, density.fontScale * 1.3f) else density
    val dimens = if (simpleMode) ScoutDimens(minTouch = 64.dp, primaryButtonHeight = 72.dp) else ScoutDimens()
    CompositionLocalProvider(
        LocalScoutColors provides if (darkTheme) DarkScout else LightScout,
        LocalScoutDimens provides dimens,
        LocalScoutMode provides ScoutMode(simpleMode),
        LocalDensity provides scaledDensity,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = ScoutTypography,
            shapes = ScoutShapes,
            content = content,
        )
    }
}
