package io.github.aedev.flow.ui.components.shared

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.aedev.flow.data.local.GlassStyle

/** Whether hardware runtime shaders and backdrop lens refraction are supported. */
val liquidGlassSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** Whether recorded layer blur via RenderEffect is supported (Android 12+). */
val backdropBlurSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Hairline specular highlight along the top-left to bottom-right edge, simulating physical light
 * incidence on the glass bevel.
 */
@Composable
fun Modifier.dockHighlight(shape: Shape = CircleShape): Modifier {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val light = Color.White.copy(alpha = if (dark) 0.45f else 0.85f)
    val mid = Color.White.copy(alpha = if (dark) 0.12f else 0.25f)
    val bottom = Color.White.copy(alpha = if (dark) 0.32f else 0.60f)
    return this.border(
        width = 1.dp,
        brush =
            Brush.linearGradient(
                0f to light,
                0.45f to mid,
                1f to bottom,
            ),
        shape = shape,
    )
}

/**
 * Soft drop shadow giving floating glass surfaces physical elevation above scrolling content.
 */
fun Modifier.dockShadow(shape: Shape = CircleShape): Modifier =
    this.shadow(
        elevation = 16.dp,
        shape = shape,
        clip = false,
        ambientColor = Color.Black.copy(alpha = 0.35f),
        spotColor = Color.Black.copy(alpha = 0.45f),
    )

/**
 * Three-tier progressive glass surface:
 * 1. Liquid Glass: translucent optical density with specular bevel and refraction depth.
 * 2. Frosted Glass: soft satiny diffusion substrate.
 * 3. Solid M3 Surface (reduceBlur): Material 3 tonal elevation with specular rim.
 */
@Composable
fun Modifier.flowGlass(
    shape: Shape = CircleShape,
    style: GlassStyle = GlassStyle.LIQUID,
    reduceBlur: Boolean = false,
    containerColor: Color? = null,
): Modifier {
    val dark = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
    val baseTonal = containerColor ?: MaterialTheme.colorScheme.surfaceContainerHigh
    val primary = MaterialTheme.colorScheme.primary

    if (reduceBlur) {
        // Tier 3: Solid Material 3 Surface
        return this
            .dockShadow(shape)
            .clip(shape)
            .background(baseTonal, shape)
            .dockHighlight(shape)
    }

    // Glass substrates: calibrated translucent optical densities with specular bevel
    val substrateBrush =
        when (style) {
            GlassStyle.LIQUID -> {
                val topGleam = if (dark) Color(0xC8222234) else Color(0xF0FFFFFF)
                val base = if (dark) Color(0xA0141420) else Color(0xD0EAEAF2)
                val bottom = if (dark) Color(0x900C0C14) else Color(0xE0DEDEE8)
                Brush.verticalGradient(listOf(topGleam, base, bottom))
            }

            GlassStyle.FROSTED -> {
                val top = if (dark) Color(0xD81C1C28) else Color(0xF2F2F2F8)
                val bottom = if (dark) Color(0xB8101018) else Color(0xE0E6E6EE)
                Brush.verticalGradient(listOf(top, bottom))
            }

            GlassStyle.CLEAR -> {
                val top = if (dark) Color(0x8020202E) else Color(0xB0FFFFFF)
                val bottom = if (dark) Color(0x6012121C) else Color(0x88E4E4EE)
                Brush.verticalGradient(listOf(top, bottom))
            }

            GlassStyle.HEAVY -> {
                val top = if (dark) Color(0xF514141E) else Color(0xFCE8E8F0)
                val bottom = if (dark) Color(0xEB0A0A10) else Color(0xF2D4D4DC)
                Brush.verticalGradient(listOf(top, bottom))
            }

            GlassStyle.TINTED -> {
                val top = if (dark) primary.copy(alpha = 0.50f) else primary.copy(alpha = 0.35f)
                val bottom = if (dark) primary.copy(alpha = 0.25f) else primary.copy(alpha = 0.18f)
                Brush.verticalGradient(listOf(top, bottom))
            }

            GlassStyle.SMOKE -> {
                val top = if (dark) Color(0xDE101016) else Color(0xD024242C)
                val bottom = if (dark) Color(0xC806060A) else Color(0xB816161E)
                Brush.verticalGradient(listOf(top, bottom))
            }
        }

    return this
        .dockShadow(shape)
        .clip(shape)
        .background(substrateBrush, shape)
        .dockHighlight(shape)
}
