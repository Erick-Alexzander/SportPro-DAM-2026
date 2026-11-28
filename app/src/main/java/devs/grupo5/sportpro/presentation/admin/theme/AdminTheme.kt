package devs.grupo5.sportpro.presentation.admin.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Paleta del módulo de administración de SportPro.
 * Mantiene el verde neón de la academia, con azul para las métricas de gestión
 * y ámbar/rojo para las alertas de moderación.
 */
val AdminBackground = Color(0xFF0D1117)
val AdminSurface = Color(0xFF161C24)
val AdminSurfaceVariant = Color(0xFF202832)
val AdminBorder = Color(0xFF2A3542)

val AdminGreen = Color(0xFF00E676)
val AdminGreenContainer = Color(0xFF0A2A1C)
val AdminBlue = Color(0xFF4DA3FF)
val AdminBlueContainer = Color(0xFF12263A)
val AdminOnGreen = Color(0xFF00210B)

val AdminWarning = Color(0xFFFFB300)
val AdminDanger = Color(0xFFFF5252)

val AdminTextPrimary = Color(0xFFFFFFFF)
val AdminTextSecondary = Color(0xFFA8B2BF)
val AdminTextMuted = Color(0xFF6E7A89)

private val AdminColorScheme = darkColorScheme(
    primary = AdminGreen,
    onPrimary = AdminOnGreen,
    primaryContainer = AdminGreenContainer,
    onPrimaryContainer = AdminGreen,
    secondary = AdminBlue,
    onSecondary = Color(0xFF001A2E),
    secondaryContainer = AdminBlueContainer,
    onSecondaryContainer = AdminBlue,
    background = AdminBackground,
    onBackground = AdminTextPrimary,
    surface = AdminSurface,
    onSurface = AdminTextPrimary,
    surfaceVariant = AdminSurfaceVariant,
    onSurfaceVariant = AdminTextSecondary,
    outline = AdminBorder,
    error = AdminDanger
)

@Composable
fun SportProAdminTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AdminColorScheme, content = content)
}
