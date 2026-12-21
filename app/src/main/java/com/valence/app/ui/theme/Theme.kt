package com.valence.app.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val AmoledBlack = Color(0xFF000000)
val AmoledSurfaceLow = Color(0xFF0A0A0A)
val AmoledSurface = Color(0xFF121212)
val AmoledSurfaceHigh = Color(0xFF1C1C1C)
val AmoledBorder = Color(0xFF262626)

internal val ValenceDarkColorScheme = darkColorScheme(
    primary = Color(0xFFE6E6E6),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF262626),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFF42A5F5),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF16273B),
    onSecondaryContainer = Color(0xFFD6E9FF),
    tertiary = Color(0xFF43A047),
    onTertiary = Color(0xFF000000),
    background = AmoledBlack,
    onBackground = Color(0xFFF5F5F5),
    surface = AmoledBlack,
    onSurface = Color(0xFFF5F5F5),
    surfaceVariant = AmoledSurface,
    onSurfaceVariant = Color(0xFFA8A8A8),
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = AmoledSurfaceLow,
    surfaceContainer = AmoledSurface,
    surfaceContainerHigh = AmoledSurfaceHigh,
    surfaceContainerHighest = Color(0xFF242424),
    outline = Color(0xFF3A3A3A),
    outlineVariant = AmoledBorder,
    error = Color(0xFFFF5252),
    onError = Color(0xFF000000)
)

private val ValenceTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun ValenceTheme(
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // Keep pure AMOLED black background and elevated #121212 cards even with Material You accents
        dynamicDarkColorScheme(context).copy(
            background = AmoledBlack,
            surface = AmoledBlack,
            surfaceContainerLowest = AmoledBlack,
            surfaceContainerLow = AmoledSurfaceLow,
            surfaceContainer = AmoledSurface,
            surfaceContainerHigh = AmoledSurfaceHigh,
            surfaceVariant = AmoledSurface,
            outlineVariant = AmoledBorder
        )
    } else {
        ValenceDarkColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ValenceTypography,
        content = content
    )
}
