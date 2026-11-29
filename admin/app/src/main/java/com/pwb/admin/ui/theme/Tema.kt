package com.pwb.admin.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/* Warna PWB (sama dengan website & aplikasi Supir/Checker) */
val PwbNavy = Color(0xFF0B3275)
val PwbNavyDark = Color(0xFF071F4A)
val PwbBlue = Color(0xFF1565E0)
val PwbRed = Color(0xFFE02B2B)
val PwbBg = Color(0xFFF2F5FA)
val PwbCard = Color(0xFFFFFFFF)
val PwbLine = Color(0xFFE3E9F3)
val PwbText = Color(0xFF14213D)
val PwbTextSecondary = Color(0xFF55657F)
val PwbHint = Color(0xFF8A97AD)
val PwbSky = Color(0xFFDCEAFB)
val PwbFieldBorder = Color(0xFFD5DDEA)

val PwbGreen = Color(0xFF15803D)
val PwbGreenBg = Color(0xFFDCFCE7)
val PwbAmber = Color(0xFFB45309)
val PwbAmberBg = Color(0xFFFEF3C7)
val PwbBlueText = Color(0xFF1D4ED8)
val PwbBlueBg = Color(0xFFDBEAFE)
val PwbRedText = Color(0xFFB91C1C)
val PwbRedBg = Color(0xFFFEE2E2)
val PwbGreyText = Color(0xFF475569)
val PwbGreyBg = Color(0xFFE2E8F0)

/** Warna badge dari kode warna server: green | amber | blue | red. Hasil: (teks, latar). */
fun warnaStatus(kode: String?): Pair<Color, Color> = when (kode) {
    "green" -> PwbGreen to PwbGreenBg
    "amber" -> PwbAmber to PwbAmberBg
    "red" -> PwbRedText to PwbRedBg
    "blue" -> PwbBlueText to PwbBlueBg
    else -> PwbGreyText to PwbGreyBg
}

private val Skema = lightColorScheme(
    primary = PwbNavy,
    onPrimary = Color.White,
    secondary = PwbBlue,
    onSecondary = Color.White,
    error = PwbRed,
    background = PwbBg,
    onBackground = PwbText,
    surface = PwbCard,
    onSurface = PwbText,
    surfaceVariant = Color(0xFFEEF2F8),
    onSurfaceVariant = PwbTextSecondary,
    outline = PwbLine,
)

private val Huruf = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = PwbText),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun PwbTema(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Skema, typography = Huruf, content = content)
}
