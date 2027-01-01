package com.salihkartal.hamle.ui

import kotlin.math.ln
import kotlin.math.pow

/**
 * Logarithmic ambient-light (lux) to AMOLED Always-On screen brightness curve.
 * Tuned for ultra-low power in dark dorm rooms (~3%) while remaining crisp in daylight (~55%).
 */
object AodBrightnessCurve {
  const val MIN_BRIGHTNESS = 0.03f
  const val MAX_BRIGHTNESS = 0.55f
  const val HYSTERESIS_DELTA = 0.025f
  const val MIN_UPDATE_INTERVAL_MS = 1_200L

  private val MAX_LOG = ln(10_001.0)

  fun luxToScreenBrightness(lux: Float): Float {
    val safeLux = lux.coerceIn(0f, 100_000f).toDouble()
    if (safeLux <= 0.5) return MIN_BRIGHTNESS
    val normalized = (ln(safeLux + 1.0) / MAX_LOG).coerceIn(0.0, 1.0)
    val curved = normalized.pow(1.45)
    return (MIN_BRIGHTNESS + (MAX_BRIGHTNESS - MIN_BRIGHTNESS) * curved)
      .toFloat()
      .coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
  }
}
