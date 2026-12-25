package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.domain.model.ThemeMode

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = OnEmeraldContainerLight,
    secondary = MintSecondary,
    onSecondary = Color.White,
    secondaryContainer = MintContainerLight,
    onSecondaryContainer = OnMintContainerLight,
    tertiary = LeafTertiary,
    onTertiary = Color.White,
    tertiaryContainer = LeafContainerLight,
    onTertiaryContainer = OnLeafContainerLight,
    background = WhiteBackground,
    onBackground = InkText,
    surface = PureWhiteSurface,
    onSurface = InkText,
    surfaceVariant = SoftMintSurfaceContainer,
    onSurfaceVariant = MutedInkText,
    surfaceContainerLowest = PureWhiteSurface,
    surfaceContainerLow = SoftMintSurfaceLow,
    surfaceContainer = SoftMintSurfaceContainer,
    surfaceContainerHigh = SoftMintSurfaceHigh,
    surfaceContainerHighest = SoftMintSurfaceHighest,
    outline = SoftOutline,
    outlineVariant = SubtleOutlineVariant,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DarkColors = darkColorScheme(
    primary = MintPrimaryDark,
    onPrimary = OnMintPrimaryDark,
    primaryContainer = ForestPrimaryContainer,
    onPrimaryContainer = OnForestPrimaryContainer,
    secondary = SoftSageSecondaryDark,
    onSecondary = OnMintPrimaryDark,
    secondaryContainer = ForestSecondaryContainer,
    onSecondaryContainer = OnForestSecondaryContainer,
    tertiary = AquaTertiaryDark,
    onTertiary = OnMintPrimaryDark,
    tertiaryContainer = ForestTertiaryContainer,
    onTertiaryContainer = OnForestTertiaryContainer,
    background = ForestBackground,
    onBackground = LightMintText,
    surface = ForestSurface,
    onSurface = LightMintText,
    surfaceVariant = ForestSurfaceContainer,
    onSurfaceVariant = MutedMintText,
    surfaceContainerLowest = ForestBackground,
    surfaceContainerLow = ForestSurfaceLow,
    surfaceContainer = ForestSurfaceContainer,
    surfaceContainerHigh = ForestSurfaceHigh,
    surfaceContainerHighest = ForestSurfaceHighest,
    outline = ForestOutline,
    outlineVariant = ForestOutlineVariant,
    error = ErrorDark,
    onError = ErrorContainerDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

val FileMasterShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FileMasterTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) DarkColors else LightColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = FileMasterShapes,
        content = content
    )
}
