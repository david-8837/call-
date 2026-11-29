package com.callboost.android.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CallBoostDarkColorScheme = darkColorScheme(
    primary = CallBoostPrimaryAccent,
    onPrimary = Color(0xFF061326),
    primaryContainer = CallBoostPrimaryContainer,
    onPrimaryContainer = CallBoostOnPrimaryContainer,
    secondary = CallBoostSuccess,
    onSecondary = Color(0xFF041F15),
    secondaryContainer = CallBoostSuccessContainer,
    onSecondaryContainer = Color(0xFFB7F6DC),
    tertiary = CallBoostWarning,
    onTertiary = Color(0xFF241703),
    tertiaryContainer = CallBoostWarningContainer,
    onTertiaryContainer = Color(0xFFFFE2B8),
    error = CallBoostError,
    onError = Color(0xFF28070A),
    errorContainer = CallBoostErrorContainer,
    onErrorContainer = Color(0xFFFFD9DC),
    background = CallBoostBackground,
    onBackground = CallBoostTextPrimary,
    surface = CallBoostSurface,
    onSurface = CallBoostTextPrimary,
    surfaceVariant = CallBoostElevatedSurface,
    onSurfaceVariant = CallBoostTextSecondary,
    outline = CallBoostBorder,
    outlineVariant = Color(0xFF1F2837)
)

val CallBoostShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CallBoostTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CallBoostDarkColorScheme,
        typography = Typography,
        shapes = CallBoostShapes,
        content = content
    )
}
