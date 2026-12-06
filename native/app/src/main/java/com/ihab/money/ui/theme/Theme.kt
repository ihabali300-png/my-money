package com.ihab.money.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ihab.money.R

/** One palette per theme (same 9 themes as the web version). */
data class Pal(
    val id: String, val name: String, val light: Boolean,
    val bg: Color, val card: Color, val card2: Color, val line: Color, val txt: Color, val mut: Color,
    val acc: Color, val accHi: Color, val accLo: Color, val glow: Color, val onAcc: Color,
    val inC: Color = Color(0xFF4ADE80), val outC: Color = Color(0xFFFB7185), val warn: Color = Color(0xFFFBBF24),
) {
    val grad get() = Brush.linearGradient(listOf(accHi, acc, accLo))
    val fg get() = if (light) Color.Black else Color.White
}

val PALS = listOf(
    Pal("gold", "🥇 دهبي فخم", false, Color(0xFF0A0907), Color(0xFF15130F), Color(0xFF1E1A13), Color(0xFF3A2F1A), Color(0xFFF5ECD7), Color(0xFFA89A7A), Color(0xFFD4AF37), Color(0xFFF7E7A1), Color(0xFF8A6A18), Color(0xFF5A4515), Color(0xFF0A0804)),
    Pal("lime", "🌿 ليموني", false, Color(0xFF050F08), Color(0xFF0C1C12), Color(0xFF112818), Color(0xFF1D3A25), Color(0xFFE8F5E9), Color(0xFF8FAE97), Color(0xFFA3E635), Color(0xFFECFCCB), Color(0xFF4D7C0F), Color(0xFF1F4D2A), Color(0xFF0A1A0E)),
    Pal("navy", "🌊 كحلي", false, Color(0xFF050A18), Color(0xFF0B1430), Color(0xFF101C3F), Color(0xFF1E2D5C), Color(0xFFE6ECFF), Color(0xFF8B9BC8), Color(0xFF38BDF8), Color(0xFFBAE6FD), Color(0xFF1D4ED8), Color(0xFF1E3A8A), Color(0xFF03101F)),
    Pal("neon", "💜 نيون", false, Color(0xFF0B0614), Color(0xFF160C26), Color(0xFF1E1033), Color(0xFF3B1F5E), Color(0xFFF3E8FF), Color(0xFFA78BC9), Color(0xFFE879F9), Color(0xFFF5D0FE), Color(0xFF7C3AED), Color(0xFF5B21B6), Color(0xFF1A0526)),
    Pal("coffee", "☕ قهوة", false, Color(0xFF0F0A07), Color(0xFF1C1410), Color(0xFF251B15), Color(0xFF4A3426), Color(0xFFF5E9DD), Color(0xFFB29A86), Color(0xFFE0A96D), Color(0xFFFDE4C4), Color(0xFF8B5A2B), Color(0xFF6B3F1D), Color(0xFF1A0F07)),
    Pal("rose", "🌸 وردي", false, Color(0xFF0D0709), Color(0xFF1B0F13), Color(0xFF25141A), Color(0xFF4A2430), Color(0xFFFFE9EF), Color(0xFFC193A2), Color(0xFFF9A8D4), Color(0xFFFFF1F6), Color(0xFFBE185D), Color(0xFF831843), Color(0xFF2A0A17), outC = Color(0xFFFDA4AF)),
    Pal("mint", "🧊 نعناعي", false, Color(0xFF06110F), Color(0xFF0B1D1A), Color(0xFF102622), Color(0xFF1D4039), Color(0xFFE0FBF4), Color(0xFF86B3A8), Color(0xFF2DD4BF), Color(0xFFCCFBF1), Color(0xFF0F766E), Color(0xFF115E59), Color(0xFF03130F)),
    Pal("light", "☀️ فاتح", true, Color(0xFFF4F6F1), Color(0xFFFFFFFF), Color(0xFFF7F9F4), Color(0xFFDDE5D6), Color(0xFF14231A), Color(0xFF64786A), Color(0xFF16A34A), Color(0xFF4ADE80), Color(0xFF14532D), Color(0xFFD9F99D), Color(0xFFFFFFFF), inC = Color(0xFF16A34A), outC = Color(0xFFE11D48), warn = Color(0xFFB45309)),
    Pal("pearl", "🤍 لؤلؤي ودهبي", true, Color(0xFFFAF7F2), Color(0xFFFFFFFF), Color(0xFFFBF8F3), Color(0xFFECE3D3), Color(0xFF2A2216), Color(0xFF8A7C66), Color(0xFFB8860B), Color(0xFFF3D98B), Color(0xFF7A5A10), Color(0xFFF5E6BD), Color(0xFFFFFFFF), inC = Color(0xFF15803D), outC = Color(0xFFDC2626), warn = Color(0xFFB45309)),
)
fun pal(id: String) = PALS.firstOrNull { it.id == id } ?: PALS[0]

val LocalPal = staticCompositionLocalOf { PALS[0] }
val P: Pal @Composable get() = LocalPal.current

val Cairo = FontFamily(
    Font(R.font.cairo_400regular, FontWeight.Normal), Font(R.font.cairo_600semibold, FontWeight.SemiBold),
    Font(R.font.cairo_700bold, FontWeight.Bold), Font(R.font.cairo_800extrabold, FontWeight.ExtraBold),
)

/** Type scale (Material 3 sizes, Cairo). */
private fun t(size: Int, w: FontWeight, lh: Int = (size * 1.45).toInt()) = TextStyle(fontFamily = Cairo, fontSize = size.sp, fontWeight = w, lineHeight = lh.sp)
val AppType = Typography(
    displaySmall = t(32, FontWeight.ExtraBold, 40), headlineSmall = t(24, FontWeight.ExtraBold, 32),
    titleLarge = t(20, FontWeight.Bold, 28), titleMedium = t(16, FontWeight.Bold, 24), titleSmall = t(14, FontWeight.Bold, 20),
    bodyLarge = t(16, FontWeight.Normal), bodyMedium = t(14, FontWeight.Normal), bodySmall = t(12, FontWeight.Normal),
    labelLarge = t(14, FontWeight.Bold, 20), labelMedium = t(12, FontWeight.SemiBold, 16), labelSmall = t(11, FontWeight.SemiBold, 14),
)

@Composable
fun FelousyTheme(id: String, content: @Composable () -> Unit) {
    val p = pal(id)
    val scheme = if (p.light) lightColorScheme(primary = p.acc, onPrimary = p.onAcc, background = p.bg, surface = p.card, onSurface = p.txt, onBackground = p.txt, surfaceVariant = p.card2, outline = p.line, secondary = p.acc, surfaceContainerLow = p.card, surfaceContainer = p.card, surfaceContainerHigh = p.card2)
    else darkColorScheme(primary = p.acc, onPrimary = p.onAcc, background = p.bg, surface = p.card, onSurface = p.txt, onBackground = p.txt, surfaceVariant = p.card2, outline = p.line, secondary = p.acc, surfaceContainerLow = p.card, surfaceContainer = p.card, surfaceContainerHigh = p.card2)
    CompositionLocalProvider(LocalPal provides p) { MaterialTheme(colorScheme = scheme, typography = AppType, content = content) }
}
