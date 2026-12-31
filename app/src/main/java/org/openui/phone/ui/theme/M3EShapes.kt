package org.openui.phone.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.ShapeDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Shape
import androidx.graphics.shapes.RoundedPolygon

/**
 * Organic container shapes of Material 3 Expressive.
 *
 * Only the M3E theme uses them: OpenUI Project Style keeps its classic circles.
 * The chosen shape is applied to contact avatars, quick action buttons and the
 * dialer action pills, exactly like in the Expressive reference apps.
 */
enum class M3EContainerShape(val title: String) {
  CIRCLE("Круг"),
  COOKIE_9("Печенье 9"),
  COOKIE_12("Печенье 12"),
  SUNNY("Солнце"),
  CLOVER("Клевер"),
  SOFT_BURST("Вспышка"),
  SQUARE("Скруглённый квадрат"),
  PILL("Капсула");

  @OptIn(ExperimentalMaterial3ExpressiveApi::class)
  val polygon: RoundedPolygon
    get() = when (this) {
      CIRCLE -> MaterialShapes.Circle
      COOKIE_9 -> MaterialShapes.Cookie9Sided
      COOKIE_12 -> MaterialShapes.Cookie12Sided
      SUNNY -> MaterialShapes.Sunny
      CLOVER -> MaterialShapes.Clover4Leaf
      SOFT_BURST -> MaterialShapes.SoftBurst
      SQUARE -> MaterialShapes.Square
      PILL -> MaterialShapes.Pill
    }
}

/** Morphs the chosen polygon into a Compose [Shape] (hardware accelerated path). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun M3EContainerShape.toComposeShape(): Shape = polygon.toShape()

/** Container shape for the current theme: organic in M3E, a circle in OpenUI. */
@Composable
fun rememberAppContainerShape(): Shape {
  val themeMode = LocalAppThemeMode.current
  val containerShape by ThemeManager.containerShape.collectAsState()
  return if (themeMode == AppThemeMode.MATERIAL_3_EXPRESSIVE) {
    containerShape.toComposeShape()
  } else {
    CircleShape
  }
}

/**
 * M3E shape scale: no sharp corners anywhere, everything is at least
 * [ShapeDefaults.LargeIncreased] and the big containers go up to
 * [ShapeDefaults.ExtraLargeIncreased].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun expressiveShapes(): Shapes = Shapes(
  extraSmall = ShapeDefaults.ExtraSmall,
  small = ShapeDefaults.Small,
  medium = ShapeDefaults.Medium,
  large = ShapeDefaults.LargeIncreased,
  extraLarge = ShapeDefaults.ExtraLargeIncreased,
  largeIncreased = ShapeDefaults.LargeIncreased,
  extraLargeIncreased = ShapeDefaults.ExtraLargeIncreased,
  extraExtraLarge = ShapeDefaults.ExtraExtraLarge
)
