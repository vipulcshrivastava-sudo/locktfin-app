package com.vipul.locktfin.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AmoledBlack = Color(0xFF000000)
val SurfaceElevated = Color(0xFF0C0D12)
val SurfaceCard = Color(0xFF13151C)
val HairlineBorder = Color(0xFF222530)

val EmeraldPrimary = Color(0xFF10B981)
val EmeraldPrimaryDark = Color(0xFF059669)
val EmeraldContainer = Color(0xFF072B1F)
val SkySecondary = Color(0xFF38BDF8)
val SkySecondaryLight = Color(0xFF0284C7)
val AmberWarning = Color(0xFFF59E0B)
val CrimsonDanger = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF4F4F5)
val TextMuted = Color(0xFF9CA3AF)

private val LocktfinDarkScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF021A11),
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = SkySecondary,
    onSecondary = Color(0xFF051C26),
    tertiary = AmberWarning,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = SurfaceElevated,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = TextMuted,
    outline = HairlineBorder,
    error = CrimsonDanger,
    onError = Color.White
)

private val LocktfinLightScheme = lightColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = SkySecondaryLight,
    onSecondary = Color.White,
    tertiary = Color(0xFFD97706),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    onError = Color.White
)

@Composable
fun LocktfinTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) LocktfinDarkScheme else LocktfinLightScheme,
        typography = LocktfinTypography,
        content = content
    )
}
