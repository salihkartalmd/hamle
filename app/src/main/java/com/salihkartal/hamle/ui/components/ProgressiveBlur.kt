package com.salihkartal.hamle.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Records a scrollable screen layer once into a Compose [GraphicsLayer] so sibling edge veils
 * can sample and render genuine hardware-accelerated multi-tier progressive blur (API 31+)
 * with zero third-party native libraries and zero work when idle/inactive.
 */
@Composable
fun rememberProgressiveBlurSource(): GraphicsLayer = rememberGraphicsLayer()

fun Modifier.progressiveBlurSource(layer: GraphicsLayer): Modifier = this.drawWithContent {
  layer.record {
    this@drawWithContent.drawContent()
  }
  drawLayer(layer)
}

enum class ProgressiveBlurEdge {
  TOP,
  BOTTOM,
}

/**
 * Two-tier cascaded hardware [BlurEffect] with smooth vertical `DstIn` alpha masks plus
 * a subtle atmospheric surface tint — produces an authentic iOS/One UI progressive blur edge
 * where blur intensity ramps smoothly from 0 dp to 18 dp toward the screen edge.
 */
@Composable
fun ProgressiveBlurEdgeVeil(
  sourceLayer: GraphicsLayer,
  edge: ProgressiveBlurEdge,
  surfaceColor: Color,
  height: Dp,
  strength: Float,
  modifier: Modifier = Modifier,
) {
  val clampedStrength = strength.coerceIn(0f, 1f)
  val density = LocalDensity.current
  val softRadiusPx = with(density) { 6.dp.toPx() }
  val deepRadiusPx = with(density) { 16.dp.toPx() }

  val softEffect = remember(softRadiusPx) {
    BlurEffect(softRadiusPx, softRadiusPx, TileMode.Clamp)
  }
  val deepEffect = remember(deepRadiusPx) {
    BlurEffect(deepRadiusPx, deepRadiusPx, TileMode.Clamp)
  }

  val softLayer = rememberGraphicsLayer()
  val deepLayer = rememberGraphicsLayer()

  val isBottom = edge == ProgressiveBlurEdge.BOTTOM

  val softMaskBrush = remember(isBottom) {
    if (!isBottom) {
      Brush.verticalGradient(
        0.00f to Color.Black,
        0.62f to Color.Black.copy(alpha = 0.85f),
        1.00f to Color.Transparent,
      )
    } else {
      Brush.verticalGradient(
        0.00f to Color.Transparent,
        0.38f to Color.Black.copy(alpha = 0.85f),
        1.00f to Color.Black,
      )
    }
  }

  val deepMaskBrush = remember(isBottom) {
    if (!isBottom) {
      Brush.verticalGradient(
        0.00f to Color.Black,
        0.46f to Color.Black.copy(alpha = 0.90f),
        0.80f to Color.Transparent,
        1.00f to Color.Transparent,
      )
    } else {
      Brush.verticalGradient(
        0.00f to Color.Transparent,
        0.20f to Color.Transparent,
        0.54f to Color.Black.copy(alpha = 0.90f),
        1.00f to Color.Black,
      )
    }
  }

  val tintBrush = remember(isBottom, surfaceColor) {
    if (!isBottom) {
      Brush.verticalGradient(
        0.00f to surfaceColor.copy(alpha = 0.80f),
        0.58f to surfaceColor.copy(alpha = 0.48f),
        0.86f to surfaceColor.copy(alpha = 0.14f),
        1.00f to Color.Transparent,
      )
    } else {
      Brush.verticalGradient(
        0.00f to Color.Transparent,
        0.22f to surfaceColor.copy(alpha = 0.16f),
        0.62f to surfaceColor.copy(alpha = 0.56f),
        1.00f to surfaceColor.copy(alpha = 0.84f),
      )
    }
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(height),
  ) {
    if (clampedStrength > 0.01f) {
      // Tier 1: Soft outer feather blur (6 dp)
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            alpha = clampedStrength
          }
          .drawBehind {
            val srcH = sourceLayer.size.height
            val srcW = sourceLayer.size.width
            if (srcW <= 0 || srcH <= 0 || size.width < 1f || size.height < 1f) return@drawBehind
            val dy = if (isBottom) -(srcH.toFloat() - size.height) else 0f
            val targetSize = IntSize(
              size.width.roundToInt().coerceAtLeast(1),
              size.height.roundToInt().coerceAtLeast(1),
            )
            softLayer.renderEffect = softEffect
            softLayer.record(size = targetSize) {
              translate(top = dy) {
                drawLayer(sourceLayer)
              }
            }
            drawLayer(softLayer)
            drawRect(brush = softMaskBrush, blendMode = BlendMode.DstIn)
          },
      )

      // Tier 2: Deep inner core blur (16 dp)
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            alpha = clampedStrength
          }
          .drawBehind {
            val srcH = sourceLayer.size.height
            val srcW = sourceLayer.size.width
            if (srcW <= 0 || srcH <= 0 || size.width < 1f || size.height < 1f) return@drawBehind
            val dy = if (isBottom) -(srcH.toFloat() - size.height) else 0f
            val targetSize = IntSize(
              size.width.roundToInt().coerceAtLeast(1),
              size.height.roundToInt().coerceAtLeast(1),
            )
            deepLayer.renderEffect = deepEffect
            deepLayer.record(size = targetSize) {
              translate(top = dy) {
                drawLayer(sourceLayer)
              }
            }
            drawLayer(deepLayer)
            drawRect(brush = deepMaskBrush, blendMode = BlendMode.DstIn)
          },
      )

      // Subtle atmospheric canvas tint so floating header icons & titles stay effortlessly legible
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { alpha = clampedStrength }
          .background(tintBrush),
      )
    }
  }
}
