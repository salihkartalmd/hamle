package com.salihkartal.hamle.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.salihkartal.hamle.R
import com.salihkartal.hamle.data.ColorPairId
import com.salihkartal.hamle.data.ThemeMode

val PlusJakartaSans = FontFamily(
  Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
  Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
  Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
  Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
)

val JetBrainsMono = FontFamily(
  Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
  Font(R.font.jetbrains_mono_semibold, FontWeight.SemiBold),
  Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
)

@Immutable
data class ColorPairPalette(
  val focusActive: Color,
  val focusOnActive: Color,
  val focusMutedBg: Color,
  val focusMutedInk: Color,
  val breakActive: Color,
  val breakOnActive: Color,
  val breakMutedBg: Color,
  val breakMutedInk: Color,
)

@Immutable
data class HamleColors(
  val isDark: Boolean,
  val canvas: Color,
  val surface: Color,
  val surfaceElevated: Color,
  val border: Color,
  val inkPrimary: Color,
  val inkSecondary: Color,
  val inkMuted: Color,
  val overtime: Color,
  val pair: ColorPairPalette,
)

fun colorPairPalette(pairId: ColorPairId, isDark: Boolean): ColorPairPalette = when (pairId) {
  ColorPairId.FOREST_CLAY -> if (!isDark) {
    ColorPairPalette(
      focusActive = Color(0xFF1E5643),
      focusOnActive = Color(0xFFF6F4EE),
      focusMutedBg = Color(0xFFE6E9E3),
      focusMutedInk = Color(0xFF28463B),
      breakActive = Color(0xFFB85334),
      breakOnActive = Color(0xFFFFF8F5),
      breakMutedBg = Color(0xFFEEE4DF),
      breakMutedInk = Color(0xFF6B3626),
    )
  } else {
    ColorPairPalette(
      focusActive = Color(0xFF246A52),
      focusOnActive = Color(0xFFF5F4EE),
      focusMutedBg = Color(0xFF151D1A),
      focusMutedInk = Color(0xFF9AC5B3),
      breakActive = Color(0xFFC25838),
      breakOnActive = Color(0xFFFFF7F4),
      breakMutedBg = Color(0xFF1F1614),
      breakMutedInk = Color(0xFFE3A38F),
    )
  }

  ColorPairId.COBALT_AMBER -> if (!isDark) {
    ColorPairPalette(
      focusActive = Color(0xFF204B8C),
      focusOnActive = Color(0xFFF5F7FB),
      focusMutedBg = Color(0xFFE3E8F0),
      focusMutedInk = Color(0xFF263E63),
      breakActive = Color(0xFFB9781A),
      breakOnActive = Color(0xFFFFFBF2),
      breakMutedBg = Color(0xFFF0E9DC),
      breakMutedInk = Color(0xFF6B4B19),
    )
  } else {
    ColorPairPalette(
      focusActive = Color(0xFF2C60AE),
      focusOnActive = Color(0xFFF4F7FC),
      focusMutedBg = Color(0xFF141A24),
      focusMutedInk = Color(0xFF9BB8E3),
      breakActive = Color(0xFFC7831F),
      breakOnActive = Color(0xFFFFFBF2),
      breakMutedBg = Color(0xFF211B12),
      breakMutedInk = Color(0xFFE8C17F),
    )
  }

  ColorPairId.INK_VERMILION -> if (!isDark) {
    ColorPairPalette(
      focusActive = Color(0xFF1F2326),
      focusOnActive = Color(0xFFF5F3ED),
      focusMutedBg = Color(0xFFE5E4DF),
      focusMutedInk = Color(0xFF2F3438),
      breakActive = Color(0xFFD44B27),
      breakOnActive = Color(0xFFFFF8F5),
      breakMutedBg = Color(0xFFF1E3DE),
      breakMutedInk = Color(0xFF7B311E),
    )
  } else {
    ColorPairPalette(
      focusActive = Color(0xFF2E3439),
      focusOnActive = Color(0xFFF4F3EE),
      focusMutedBg = Color(0xFF16181A),
      focusMutedInk = Color(0xFFC2C8CE),
      breakActive = Color(0xFFDC5430),
      breakOnActive = Color(0xFFFFF8F5),
      breakMutedBg = Color(0xFF221512),
      breakMutedInk = Color(0xFFF09E87),
    )
  }

  ColorPairId.SAGE_ROSE -> if (!isDark) {
    ColorPairPalette(
      focusActive = Color(0xFF446B5C),
      focusOnActive = Color(0xFFF6F5F0),
      focusMutedBg = Color(0xFFE6EBE8),
      focusMutedInk = Color(0xFF334E44),
      breakActive = Color(0xFF9E4E5D),
      breakOnActive = Color(0xFFFFF6F8),
      breakMutedBg = Color(0xFFEEE3E6),
      breakMutedInk = Color(0xFF63323C),
    )
  } else {
    ColorPairPalette(
      focusActive = Color(0xFF4E7C6B),
      focusOnActive = Color(0xFFF5F6F1),
      focusMutedBg = Color(0xFF161E1B),
      focusMutedInk = Color(0xFFA7C9BC),
      breakActive = Color(0xFFB55D6E),
      breakOnActive = Color(0xFFFFF6F8),
      breakMutedBg = Color(0xFF201518),
      breakMutedInk = Color(0xFFE0A2AE),
    )
  }
}

val LocalHamleColors = staticCompositionLocalOf<HamleColors> {
  error("HamleTheme not provided")
}

private val HamleTypography = Typography(
  displayLarge = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 54.sp,
    lineHeight = 58.sp,
    letterSpacing = (-1.5).sp,
    fontFeatureSettings = "tnum",
  ),
  displayMedium = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 40.sp,
    lineHeight = 44.sp,
    letterSpacing = (-1.0).sp,
    fontFeatureSettings = "tnum",
  ),
  headlineMedium = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.Bold,
    fontSize = 22.sp,
    lineHeight = 28.sp,
  ),
  titleMedium = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 16.sp,
    lineHeight = 22.sp,
  ),
  bodyLarge = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.Normal,
    fontSize = 15.sp,
    lineHeight = 22.sp,
  ),
  bodyMedium = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 18.sp,
  ),
  labelLarge = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 13.sp,
    lineHeight = 18.sp,
  ),
  labelSmall = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    letterSpacing = 0.6.sp,
  ),
)

@Composable
fun HamleTheme(
  themeMode: ThemeMode,
  colorPair: ColorPairId,
  content: @Composable () -> Unit,
) {
  val isDark = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }

  val pair = colorPairPalette(colorPair, isDark)
  val colors = if (!isDark) {
    HamleColors(
      isDark = false,
      canvas = Color(0xFFF3F1EA),
      surface = Color(0xFFEAE6DC),
      surfaceElevated = Color(0xFFFAF8F3),
      border = Color(0xFFDAD4C7),
      inkPrimary = Color(0xFF171614),
      inkSecondary = Color(0xFF535048),
      inkMuted = Color(0xFF837E73),
      overtime = Color(0xFFC93B2B),
      pair = pair,
    )
  } else {
    HamleColors(
      isDark = true,
      canvas = Color(0xFF0B0C0B),
      surface = Color(0xFF151614),
      surfaceElevated = Color(0xFF1D1E1B),
      border = Color(0xFF2B2C28),
      inkPrimary = Color(0xFFF2EFE9),
      inkSecondary = Color(0xFFB5B0A5),
      inkMuted = Color(0xFF77736A),
      overtime = Color(0xFFF05A47),
      pair = pair,
    )
  }

  val materialScheme = if (!isDark) {
    lightColorScheme(
      primary = pair.focusActive,
      onPrimary = pair.focusOnActive,
      secondary = pair.breakActive,
      onSecondary = pair.breakOnActive,
      background = colors.canvas,
      onBackground = colors.inkPrimary,
      surface = colors.surfaceElevated,
      onSurface = colors.inkPrimary,
      surfaceVariant = colors.surface,
      onSurfaceVariant = colors.inkSecondary,
      outline = colors.border,
      error = colors.overtime,
    )
  } else {
    darkColorScheme(
      primary = pair.focusActive,
      onPrimary = pair.focusOnActive,
      secondary = pair.breakActive,
      onSecondary = pair.breakOnActive,
      background = colors.canvas,
      onBackground = colors.inkPrimary,
      surface = colors.surfaceElevated,
      onSurface = colors.inkPrimary,
      surfaceVariant = colors.surface,
      onSurfaceVariant = colors.inkSecondary,
      outline = colors.border,
      error = colors.overtime,
    )
  }

  CompositionLocalProvider(LocalHamleColors provides colors) {
    MaterialTheme(
      colorScheme = materialScheme,
      typography = HamleTypography,
      content = content,
    )
  }
}
