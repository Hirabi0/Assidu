@file:OptIn(ExperimentalTextApi::class)

package app.resolutions

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Cadran argenté le jour, laque vert nuit le soir ; émeraude, grenat et bronze pour les principales.
private val lightColors = lightColorScheme(
    primary = Color(0xFF17211E), onPrimary = Color(0xFFF7F9F8),
    primaryContainer = Color(0xFFC9DDD5), onPrimaryContainer = Color(0xFF17211E),
    background = Color(0xFFE6EAE9), onBackground = Color(0xFF17211E),
    surface = Color(0xFFE6EAE9), onSurface = Color(0xFF17211E),
    onSurfaceVariant = Color(0xFF52605B),
    surfaceVariant = Color(0xFFD5DBD9),
    surfaceContainerLowest = Color(0xFFF8FAF9), surfaceContainerHigh = Color(0xFFF8FAF9),
    surfaceContainerHighest = Color(0xFFD5DBD9),
    outline = Color(0xFF74817C), outlineVariant = Color(0xFFCBD3D0),
    error = Color(0xFFA3262A),
)
private val darkColors = darkColorScheme(
    primary = Color(0xFFE6EEEB), onPrimary = Color(0xFF0C1614),
    primaryContainer = Color(0xFF2F4A42), onPrimaryContainer = Color(0xFFE6EEEB),
    background = Color(0xFF0C1614), onBackground = Color(0xFFE6EEEB),
    surface = Color(0xFF0C1614), onSurface = Color(0xFFE6EEEB),
    onSurfaceVariant = Color(0xFF9DADA7),
    surfaceVariant = Color(0xFF22302C),
    surfaceContainerLowest = Color(0xFF14211E), surfaceContainerHigh = Color(0xFF1B2A26),
    surfaceContainerHighest = Color(0xFF22302C),
    outline = Color(0xFF7D8D87), outlineVariant = Color(0xFF273632),
    error = Color(0xFFF29A98),
)

// Jeu vidéo : un monde de plein jour, et sa version de nuit.
private val gameLight = lightColorScheme(
    primary = Color(0xFFFFC928), onPrimary = Color(0xFF1D1A3A),
    primaryContainer = Color(0xFFFFC928), onPrimaryContainer = Color(0xFF1D1A3A),
    background = Color(0xFFA9DDF3), onBackground = Color(0xFF1D1A3A),
    surface = Color(0xFFA9DDF3), onSurface = Color(0xFF1D1A3A),
    onSurfaceVariant = Color(0xFF474468),
    surfaceVariant = Color(0xFFD9E3EE),
    surfaceContainerLowest = Color.White, surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFD9E3EE),
    outline = Color(0xFF1D1A3A), outlineVariant = Color(0xFF1D1A3A),
    error = Color(0xFFB3182B),
)
private val gameDark = darkColorScheme(
    primary = Color(0xFFFFC928), onPrimary = Color(0xFF1D1A3A),
    primaryContainer = Color(0xFFFFC928), onPrimaryContainer = Color(0xFF1D1A3A),
    background = Color(0xFF1B1838), onBackground = Color(0xFFF3F1FF),
    surface = Color(0xFF1B1838), onSurface = Color(0xFFF3F1FF),
    onSurfaceVariant = Color(0xFFBBB6DF),
    surfaceVariant = Color(0xFF3F3A70),
    surfaceContainerLowest = Color(0xFF2A2652), surfaceContainerHigh = Color(0xFF2A2652),
    surfaceContainerHighest = Color(0xFF3F3A70),
    outline = Color(0xFF8C85C9), outlineVariant = Color(0xFF5B549A),
    error = Color(0xFFFF9AA2),
)

private val lightHues = listOf(Color(0xFF0E6B55), Color(0xFF8C2346), Color(0xFF8A5310))
private val darkHues = listOf(Color(0xFF5FC4A6), Color(0xFFE5819F), Color(0xFFDDA75C))

private val gameLightHues = listOf(Color(0xFF12803C), Color(0xFFCF2438), Color(0xFF2456D6))
private val gameDarkHues = listOf(Color(0xFF5FE07F), Color(0xFFFF7A85), Color(0xFF7FB0FF))

enum class Style { ELEGANT, GAME }
enum class Light { AUTO, LIGHT, DARK }

/** Ce que Material ne sait pas décrire : formes, icônes et couleurs des résolutions principales. */
class Look(val game: Boolean, private val hues: List<Color>) {
    val small: Shape = if (game) PixelShape(1) else RoundedCornerShape(10.dp)
    val medium: Shape = if (game) PixelShape(2) else RoundedCornerShape(14.dp)
    val large: Shape = if (game) PixelShape(3) else RoundedCornerShape(24.dp)
    val round: Shape = if (game) PixelShape(2) else CircleShape
    val button: Shape = if (game) PixelShape(2) else CircleShape
    fun hue(index: Int) = hues[index.coerceIn(hues.indices)]
}

private val LocalLook = staticCompositionLocalOf<Look> { error("AppTheme manquant") }

val look: Look @Composable get() = LocalLook.current

@Composable
fun hue(index: Int): Color = look.hue(index)

/** L'icône demandée, ou son dessin en pixels dans le style jeu vidéo. */
@Composable
fun icon(@DrawableRes id: Int): Painter = painterResource(
    if (!look.game) id else when (id) {
        R.drawable.plus -> R.drawable.px_plus
        R.drawable.minus -> R.drawable.px_minus
        R.drawable.cross -> R.drawable.px_cross
        R.drawable.chevron -> R.drawable.px_chevron
        R.drawable.today -> R.drawable.px_today
        R.drawable.year -> R.drawable.px_year
        R.drawable.settings -> R.drawable.px_settings
        else -> id
    },
)

/** Bouton de texte à l'encre : le jaune du style jeu vidéo serait illisible sur fond clair. */
@Composable
fun inkButton() = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)

/** Contour épais du style jeu vidéo ; rien dans le style élégant. */
@Composable
fun Modifier.frame(shape: Shape): Modifier =
    if (look.game) border(3.dp, MaterialTheme.colorScheme.outlineVariant, shape) else this

/** Fond d'une carte. */
@Composable
fun Modifier.panel(): Modifier =
    clip(look.large).background(MaterialTheme.colorScheme.surfaceContainerLowest).frame(look.large)

private fun sans(weight: Int) =
    Font(R.font.texte, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

private val text = FontFamily(sans(400), sans(500), sans(600))
private val display = FontFamily(Font(R.font.titre, FontWeight.Medium))

private fun title(size: Int, line: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = display, fontWeight = FontWeight.Medium,
    fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.sp,
)
private fun body(size: Int, line: Int, weight: Int = 400) =
    TextStyle(fontFamily = text, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp)

private val type = Typography(
    displayLarge = title(58, 62, -1.0),
    displaySmall = title(38, 44, -0.5),
    headlineMedium = title(26, 32, -0.2),
    headlineSmall = title(24, 30),
    titleLarge = title(23, 29),
    titleSmall = title(19, 24),
    titleMedium = body(16, 23, 500),
    bodyLarge = body(16, 23),
    bodyMedium = body(14, 20),
    bodySmall = body(12, 16),
    labelLarge = body(15, 20, 600),
    labelSmall = body(11, 14, 500),
)

// Tailles multiples de 5 : chaque pixel de la police tombe ainsi juste sur l'écran.
private val pixel = FontFamily(Font(R.font.pixel))
private fun pixels(size: Int) = TextStyle(fontFamily = pixel, fontSize = size.sp, lineHeight = (size * 1.3).sp)

private val square = RoundedCornerShape(0.dp)

private val gameType = type.copy(
    displayLarge = pixels(50), displaySmall = pixels(40),
    headlineMedium = pixels(25), headlineSmall = pixels(25),
    titleLarge = pixels(20), titleMedium = body(16, 23, 600), titleSmall = pixels(20),
)

@Composable
fun AppTheme(style: Style, light: Light, content: @Composable () -> Unit) {
    val game = style == Style.GAME
    val night = when (light) {
        Light.AUTO -> isSystemInDarkTheme()
        Light.LIGHT -> false
        Light.DARK -> true
    }
    val look = remember(game, night) {
        Look(game, if (game) { if (night) gameDarkHues else gameLightHues } else if (night) darkHues else lightHues)
    }
    CompositionLocalProvider(LocalLook provides look) {
        MaterialTheme(
            colorScheme = if (game) { if (night) gameDark else gameLight } else if (night) darkColors else lightColors,
            typography = if (game) gameType else type,
            shapes = if (game) Shapes(square, square, square, square, square)
            else Shapes(
                small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp),
                large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(24.dp),
            ),
            content = content,
        )
    }
}
