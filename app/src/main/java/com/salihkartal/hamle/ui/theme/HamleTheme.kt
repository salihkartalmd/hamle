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
import com.salihkartal.hamle.data.ClockSide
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
  val focusNotificationArgb: Int,
  val breakNotificationArgb: Int,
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

fun notificationAccentArgb(
  pairId: ColorPairId,
  side: ClockSide?,
  isPaused: Boolean,
): Int {
  if (side == null || isPaused) return 0xFF3E444C.toInt()
  val palette = colorPairPalette(pairId, isDark = false)
  return if (side == ClockSide.FOCUS) palette.focusNotificationArgb else palette.breakNotificationArgb
}

fun colorPairPalette(pairId: ColorPairId, isDark: Boolean): ColorPairPalette = when (pairId) {
  // Zümrüt & Mercan — belirgin, canlı ve yüksek kontrastlı
  ColorPairId.FOREST_CLAY -> if (!isDark) {
    ColorPairPalette(
      focusActive = Color(0xFF0E855B),
      focusOnActive = Color(0xFFFFFFFF),
      focusMutedBg = Color(0xFFE1EFE9),
      focusMutedInk = Color(0xFF0B5A3E),
      breakActive = Color(0xFFD9481E),
      breakOnActive = Color(0xFFFFFFFF),
      breakMutedBg = Color(0xFFF6E6E0),
      breakMutedInk = Color(0xFF8C2B10),
      focusNotificationArgb = 0xFF0E855B.toInt(),
      breakNotificationArgb = 0xFFD9481E.toInt(),
    )
  } else {
    ColorPairPalette(
      focusActive = Color(0xFF109466),
      focusOnActive = Color(0xFFFFFFFF),
      focusMutedBg = Color(0xFF111D18),
      focusMutedInk = Color(0xFF7AD6B3),
      breakActive = Color(0xFFE04E22),
      breakOnActive = Color(0xFFFFFFFF),
      breakMutedBg = Color(0xFF21130F),
      breakMutedInk = Color(0xFFF79B7D),
      focusNotificationArgb = 0xFF0E855B.toInt(),
      breakNotificationArgb = 0xFFD9481E.toInt(),
    )
  }

  // Kobalt & Kehribar — keskin mavi ve sıcak doygun kehribar
  ColorPairId.COBALT_AMBER -> if (!isDark) {
    ColorPairPalette(
      focusActive = Color(0xFF1D5CD6),
      focusOnActive = Color(0xFFFFFFFF),
      focusMutedBg = Color(0xFFE1E9F8),
      focusMutedInk = Color(0xFF163D8C),
      breakActive = Color(0xFFC45E00),
      breakOnActive = Color(0xFFFFFFFF),
      breakMutedBg = Color(0xFFF7EBDC),
      breakMutedInk = Color(0xFF7D3B00),
      focusNotificationArgb = 0xFF1D5CD6.toInt(),
      breakNotificationArgb = 0xFFC45E00.toInt(),
    )
  } else {
    ColorPairPalette(
      focusActive = Color(0xFF276AF0),
      focusOnActive = Color(0xFFFFFFFF),
      focusMutedBg = Color(0xFF101827),
      focusMutedInk = Color(0xFF8AB5FF),
      breakActive = Color(0xFFD16604),
      breakOnActive = Color(0xFFFFFFFF),
      breakMutedBg = Color(0xFF22160C),
      breakMutedInk = Color(0xFFFAB975),
      focusNotificationArgb = 0xFF1D5CD6.toInt(),
      breakNotificationArgb = 0xFFC45E00.toInt(),
    )
  }

  // Çivit & Kızıl — güçlü indigo ve keskin kızıl
  ColorPairId.INK_VERMILION -> if (!isDark) {
    ColorPairPalette(
      focusActive = Color(0xFF4338CA),
      focusOnActive = Color(0xFFFFFFFF),
      focusMutedBg = Color(0xFFE6E5F9),
      focusMutedInk = Color(0xFF2D248C),
      breakActive = Color(0xFFD62424),
      breakOnActive = Color(0xFFFFFFFF),
      breakMutedBg = Color(0xFFF8E3E3),
      breakMutedInk = Color(0xFF8E1616),
      focusNotificationArgb = 0xFF4338CA.toInt(),
      breakNotificationArgb = 0xFFD62424.toInt(),
    )
  } else {
    ColorPairPalette(
      focusActive = Color(0xFF564AE8),
      focusOnActive = Color(0xFFFFFFFF),
      focusMutedBg = Color(0xFF151329),
      focusMutedInk = Color(0xFFA8A0FF),
      breakActive = Color(0xFFE23232),
      breakOnActive = Color(0xFFFFFFFF),
      breakMutedBg = Color(0xFF241111),
      breakMutedInk = Color(0xFFFF8F8F),
      focusNotificationArgb = 0xFF4338CA.toInt(),
      breakNotificationArgb = 0xFFD62424.toInt(),
    )
  }

  // Turkuaz & Mürdüm — parlak petrol ve canlı mürdüm
  ColorPairId.SAGE_ROSE -> if (!isDark) {
    ColorPairPalette(
      focusActive = Color(0xFF0B7D88),
      focusOnActive = Color(0xFFFFFFFF),
      focusMutedBg = Color(0xFFDFEFF1),
      focusMutedInk = Color(0xFF085159),
      breakActive = Color(0xFFC2185B),
      breakOnActive = Color(0xFFFFFFFF),
      breakMutedBg = Color(0xFFF6E2EB),
      breakMutedInk = Color(0xFF7D0E3A),
      focusNotificationArgb = 0xFF0B7D88.toInt(),
      breakNotificationArgb = 0xFFC2185B.toInt(),
    )
  } else {
    ColorPairPalette(
      focusActive = Color(0xFF0E909C),
      focusOnActive = Color(0xFFFFFFFF),
      focusMutedBg = Color(0xFF0F1D1F),
      focusMutedInk = Color(0xFF7AD9E3),
      breakActive = Color(0xFFD6246B),
      breakOnActive = Color(0xFFFFFFFF),
      breakMutedBg = Color(0xFF231019),
      breakMutedInk = Color(0xFFF78FB8),
      focusNotificationArgb = 0xFF0B7D88.toInt(),
      breakNotificationArgb = 0xFFC2185B.toInt(),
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
