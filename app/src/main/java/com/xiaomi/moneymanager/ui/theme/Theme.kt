package com.xiaomi.moneymanager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.PaymentWallet

object MoneyColors {
    val BluePrimary = Color(0xFF2563EB)
    val BluePrimaryDark = Color(0xFF60A5FA)
    val BlueContainer = Color(0xFFDBEAFE)
    val BlueContainerDark = Color(0xFF1E3A8A)

    // Flagship Hero Gradient Stops
    val HeroBlueStart = Color(0xFF1D4ED8)
    val HeroBlueMid = Color(0xFF2563EB)
    val HeroBlueEnd = Color(0xFF0EA5E9)

    val HeroDarkStart = Color(0xFF132552)
    val HeroDarkMid = Color(0xFF1E3A8A)
    val HeroDarkEnd = Color(0xFF1D4ED8)

    val CoralAccent = Color(0xFFF97316)
    val CoralDanger = Color(0xFFEF4444)
    val EmeraldSaving = Color(0xFF10B981)
    val AmberWarning = Color(0xFFF59E0B)
    val PeriodABlue = Color(0xFF0EA5E9)
    val PeriodBViolet = Color(0xFF8B5CF6)

    // Light palette (HyperOS Alive Design clean canvas)
    val LightBackground = Color(0xFFF3F6FC)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFEAF0FA)
    val LightOutline = Color(0xFFDCE4F2)
    val LightTextPrimary = Color(0xFF0F172A)
    val LightTextSecondary = Color(0xFF64748B)

    // Dark palette (OLED-friendly HyperOS dark mode)
    val DarkBackground = Color(0xFF080B12)
    val DarkSurface = Color(0xFF111726)
    val DarkSurfaceVariant = Color(0xFF1A2236)
    val DarkOutline = Color(0xFF26314A)
    val DarkTextPrimary = Color(0xFFF8FAFC)
    val DarkTextSecondary = Color(0xFF94A3B8)
}

fun ExpenseCategory.color(): Color = Color(colorHex)

fun PaymentWallet.color(): Color = Color(colorHex)

private val LightColors = lightColorScheme(
    primary = MoneyColors.BluePrimary,
    onPrimary = Color.White,
    primaryContainer = MoneyColors.BlueContainer,
    onPrimaryContainer = Color(0xFF1D4ED8),
    secondary = MoneyColors.CoralAccent,
    onSecondary = Color.White,
    background = MoneyColors.LightBackground,
    onBackground = MoneyColors.LightTextPrimary,
    surface = MoneyColors.LightSurface,
    onSurface = MoneyColors.LightTextPrimary,
    surfaceVariant = MoneyColors.LightSurfaceVariant,
    onSurfaceVariant = MoneyColors.LightTextSecondary,
    outline = MoneyColors.LightOutline,
    error = MoneyColors.CoralDanger,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = MoneyColors.BluePrimaryDark,
    onPrimary = Color(0xFF0A1F44),
    primaryContainer = MoneyColors.BlueContainerDark,
    onPrimaryContainer = Color(0xFFBFDBFE),
    secondary = MoneyColors.CoralAccent,
    onSecondary = Color.White,
    background = MoneyColors.DarkBackground,
    onBackground = MoneyColors.DarkTextPrimary,
    surface = MoneyColors.DarkSurface,
    onSurface = MoneyColors.DarkTextPrimary,
    surfaceVariant = MoneyColors.DarkSurfaceVariant,
    onSurfaceVariant = MoneyColors.DarkTextSecondary,
    outline = MoneyColors.DarkOutline,
    error = MoneyColors.CoralDanger,
    onError = Color.White
)

private val MoneyShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp)
)

private val MoneyTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.2.sp
    )
)

@Composable
fun MoneyManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = MoneyShapes,
        typography = MoneyTypography,
        content = content
    )
}
