package com.musicflow.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.musicflow.app.domain.AppThemeMode

private val BrandRed = Color(0xFFFF3B5C)
private val BrandRedDarkContainer = Color(0xFF5A1120)

private val DarkPalette = darkColorScheme(
    primary = BrandRed,
    onPrimary = Color.White,
    primaryContainer = BrandRedDarkContainer,
    background = Color(0xFF0D0D12),
    onBackground = Color(0xFFF5F5FA),
    surface = Color(0xFF15151E),
    onSurface = Color(0xFFF5F5FA),
    surfaceVariant = Color(0xFF21212E),
    onSurfaceVariant = Color(0xFFA9A9BE),
    outline = Color(0xFF323244)
)

private val AmoledPalette = darkColorScheme(
    primary = BrandRed,
    onPrimary = Color.White,
    primaryContainer = BrandRedDarkContainer,
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F5FA),
    surface = Color(0xFF0A0A0E),
    onSurface = Color(0xFFF5F5FA),
    surfaceVariant = Color(0xFF16161F),
    onSurfaceVariant = Color(0xFFA9A9BE),
    outline = Color(0xFF2A2A38)
)

private val LightPalette = lightColorScheme(
    primary = BrandRed,
    onPrimary = Color.White,
    background = Color(0xFFF7F7FB),
    onBackground = Color(0xFF14141D),
    surface = Color.White,
    onSurface = Color(0xFF14141D),
    surfaceVariant = Color(0xFFECECF4),
    onSurfaceVariant = Color(0xFF59596E),
    outline = Color(0xFFD5D5E2)
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
)

@Composable
fun MusicFlowTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val scheme = when (themeMode) {
        AppThemeMode.DARK -> DarkPalette
        AppThemeMode.AMOLED -> AmoledPalette
        AppThemeMode.LIGHT -> LightPalette
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
}
