package de.aetherbruch.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import de.aetherbruch.model.Fraktion

/**
 * Farbwelt des Spiels.
 *
 * Bewusst nur ein dunkles Schema: Ein Kartenspiel lebt von leuchtendem
 * Artwork, und das kommt auf dunklem Grund deutlich besser zur Geltung. Ein
 * helles Schema wuerde dieselben Karten flau wirken lassen.
 */
object Farben {
    val Tiefschwarz = Color(0xFF0B0A12)
    val Nachtblau = Color(0xFF141327)
    val Schiefer = Color(0xFF1F1D33)
    val SchieferHell = Color(0xFF2C2A45)
    val Sigillgold = Color(0xFFD9A441)
    val SigillgoldHell = Color(0xFFF0C674)
    val Knochenweiss = Color(0xFFE8E3D9)
    val Gedaempft = Color(0xFF9A93A8)
    val Blutrot = Color(0xFFB4303A)
    val Giftgruen = Color(0xFF5FA463)
    val Aetherblau = Color(0xFF4C8FBF)
}

/** Jede Fraktion hat eine eigene Palette -- sie treibt auch das Artwork. */
data class Fraktionspalette(
    val tief: Color,
    val mittel: Color,
    val hell: Color,
    val leuchten: Color,
    val silhouette: Color,
) {
    companion object {
        fun fuer(fraktion: Fraktion): Fraktionspalette = when (fraktion) {
            Fraktion.ASCHEFESTE -> Fraktionspalette(
                tief = Color(0xFF2A0B08),
                mittel = Color(0xFF7A2311),
                hell = Color(0xFFD9541E),
                leuchten = Color(0xFFFFB454),
                silhouette = Color(0xFF1A0705),
            )
            Fraktion.TIEFENHAIN -> Fraktionspalette(
                tief = Color(0xFF04141F),
                mittel = Color(0xFF0E4257),
                hell = Color(0xFF2E93B8),
                leuchten = Color(0xFF8FE3F0),
                silhouette = Color(0xFF020B12),
            )
            Fraktion.RANKENMOOR -> Fraktionspalette(
                tief = Color(0xFF0A1A0C),
                mittel = Color(0xFF24512A),
                hell = Color(0xFF57A052),
                leuchten = Color(0xFFC6E88A),
                silhouette = Color(0xFF061007),
            )
            Fraktion.ZWIELICHTORDEN -> Fraktionspalette(
                tief = Color(0xFF14081C),
                mittel = Color(0xFF43206B),
                hell = Color(0xFF8149C4),
                leuchten = Color(0xFFD6A8FF),
                silhouette = Color(0xFF0A0410),
            )
            Fraktion.NEUTRAL -> Fraktionspalette(
                tief = Color(0xFF17161F),
                mittel = Color(0xFF3E3B4F),
                hell = Color(0xFF7C768F),
                leuchten = Color(0xFFD9CDB4),
                silhouette = Color(0xFF0C0B11),
            )
        }
    }
}

private val AetherbruchFarbschema = darkColorScheme(
    primary = Farben.Sigillgold,
    onPrimary = Farben.Tiefschwarz,
    primaryContainer = Farben.SchieferHell,
    onPrimaryContainer = Farben.Knochenweiss,
    secondary = Farben.Aetherblau,
    onSecondary = Farben.Tiefschwarz,
    background = Farben.Tiefschwarz,
    onBackground = Farben.Knochenweiss,
    surface = Farben.Nachtblau,
    onSurface = Farben.Knochenweiss,
    surfaceVariant = Farben.Schiefer,
    onSurfaceVariant = Farben.Gedaempft,
    error = Farben.Blutrot,
    onError = Farben.Knochenweiss,
    outline = Farben.Sigillgold.copy(alpha = 0.4f),
)

private val AetherbruchSchrift = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        letterSpacing = 6.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = 1.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 0.6.sp,
    ),
)

@Composable
fun AetherbruchTheme(
    @Suppress("UNUSED_PARAMETER") dunkel: Boolean = isSystemInDarkTheme(),
    inhalt: @Composable () -> Unit,
) {
    val ansicht = LocalView.current
    if (!ansicht.isInEditMode) {
        SideEffect {
            val fenster = (ansicht.context as Activity).window
            fenster.statusBarColor = Farben.Tiefschwarz.toArgb()
            fenster.navigationBarColor = Farben.Tiefschwarz.toArgb()
            WindowCompat.getInsetsController(fenster, ansicht).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = AetherbruchFarbschema,
        typography = AetherbruchSchrift,
        content = inhalt,
    )
}
