/*
 * Copyright 2026 OpenUI Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Surface effects (Blur / Liquid Glass) are powered by Haze 2.x:
 *   Haze — Copyright 2024-2026 Christopher Banes and the Haze project contributors
 *   Licensed under the Apache License, Version 2.0
 *   https://github.com/chrisbanes/haze
 */
package org.openui.phone.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.glass.material3.material3

/**
 * Shared Haze state for the current screen. Content that should be visible
 * *through* the glass/blur is tagged with `Modifier.hazeSource(state)` and the
 * surfaces on top consume it.
 */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

@Composable
fun rememberAppSurfaceEffect(): AppSurfaceEffect {
  val effect by ThemeManager.surfaceEffect.collectAsState()
  return effect
}

/** True when the theme is allowed to draw translucent (blurred / glass) surfaces. */
@Composable
fun isSurfaceEffectActive(): Boolean = rememberAppSurfaceEffect() != AppSurfaceEffect.NONE

/**
 * Applies the selected effect on top of the captured content.
 * Returns the modifier untouched when the effect is off, so both themes keep
 * their original solid look.
 */
@Composable
fun Modifier.appSurfaceEffect(
  shape: Shape,
  containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
  hazeState: HazeState? = LocalHazeState.current,
  tint: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
): Modifier {
  val effect = rememberAppSurfaceEffect()
  if (hazeState == null || effect == AppSurfaceEffect.NONE) return this

  return when (effect) {
    AppSurfaceEffect.BLUR -> {
      val style = remember(containerColor) {
        HazeBlurStyle {
          blurRadius(22.dp)
          noiseFactor(0.06f)
          backgroundColor(containerColor.copy(alpha = 0.66f))
        }
      }
      this.hazeBlur(
        input = HazeInput.Sources(hazeState),
        style = style,
        performanceMode = HazePerformanceMode.Default
      ).clip(shape)
    }

    AppSurfaceEffect.GLASS -> {
      // iOS-26-like clear glass: almost no colour, strong refraction + bright rim.
      val style = GlassStyle.clear.material3(
        containerColor = containerColor.copy(alpha = 0.30f)
      )
      this.hazeGlass(
        input = HazeInput.Sources(hazeState),
        style = style,
        performanceMode = HazePerformanceMode.Default
      ).clip(shape)
    }

    AppSurfaceEffect.NONE -> this
  }
}

/**
 * One-liner used by every surface: draws the normal solid [color] when the
 * effect is off, or the blur / liquid glass layer when it is on — always with a
 * visible 1dp edge so panels stay readable on any background.
 */
@Composable
fun Modifier.appSurface(
  shape: Shape,
  color: Color,
  hazeState: HazeState? = LocalHazeState.current,
  tint: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
  edge: Color? = null
): Modifier {
  val effect = rememberAppSurfaceEffect()
  if (effect == AppSurfaceEffect.NONE) {
    return this.clip(shape).background(color)
  }
  var base = this
    .clip(shape)
    .background(Color.Transparent)
    .appSurfaceEffect(
      shape = shape,
      containerColor = color,
      hazeState = hazeState,
      tint = tint
    )
  // The outline is opt-in: only the bottom navigation / floating pills pass an
  // edge. Cards and list items stay borderless.
  if (edge != null) {
    val rim = if (effect == AppSurfaceEffect.GLASS) Color.White.copy(alpha = 0.28f) else edge
    base = base.border(width = 1.dp, color = rim, shape = shape)
  }
  return base
}
