package com.refract.study.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object Refract {
    val colors: RefractColors
        @Composable @ReadOnlyComposable get() = LocalRefractColors.current
    val type: RefractTypography
        @Composable @ReadOnlyComposable get() = RefractType
    val motionEnabled: Boolean
        @Composable @ReadOnlyComposable get() = LocalMotionEnabled.current
}

@Composable
fun RefractTheme(
    pack: ThemePack = ThemePack.MIST,
    motionEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = colorsFor(pack)
    val baseScheme = if (colors.isDark) {
        darkColorScheme(
            primary = colors.acid,
            onPrimary = colors.onAcid,
            secondary = colors.amber,
            onSecondary = Color(0xFF0B0C0A),
            background = colors.bgBase,
            onBackground = colors.inkPrimary,
            surface = colors.bgBase,
            onSurface = colors.inkPrimary,
            surfaceVariant = colors.glassFillStrong,
            onSurfaceVariant = colors.inkSecondary,
            error = colors.danger,
            outline = colors.inkTertiary,
        )
    } else {
        lightColorScheme(
            primary = colors.acid,
            onPrimary = colors.onAcid,
            secondary = colors.amber,
            onSecondary = Color(0xFF0B0C0A),
            background = colors.bgBase,
            onBackground = colors.inkPrimary,
            surface = colors.bgBase,
            onSurface = colors.inkPrimary,
            surfaceVariant = colors.glassFillStrong,
            onSurfaceVariant = colors.inkSecondary,
            error = colors.danger,
            outline = colors.inkTertiary,
        )
    }
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(0.dp),
        small = RoundedCornerShape(2.dp),
        medium = RoundedCornerShape(2.dp),
        large = RoundedCornerShape(4.dp),
        extraLarge = RoundedCornerShape(4.dp),
    )
    CompositionLocalProvider(
        LocalRefractColors provides colors,
        LocalThemePack provides pack,
        LocalMotionEnabled provides motionEnabled,
    ) {
        MaterialTheme(
            colorScheme = baseScheme,
            typography = refractMaterialTypography(),
            shapes = shapes,
            content = content,
        )
    }
}
