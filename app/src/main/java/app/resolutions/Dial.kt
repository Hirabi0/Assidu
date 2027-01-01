package app.resolutions

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.Year
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val MONTHS = "JFMAMJJASOND"

/** Part de l'année écoulée en fin de journée : 0 au 1er janvier à minuit, 1 au soir du 31 décembre. */
fun yearFraction(today: LocalDate): Float = today.dayOfYear.toFloat() / today.lengthOfYear()

fun yearText(year: Int, today: LocalDate): String = when {
    year < today.year -> "Année terminée"
    year > today.year -> "Année à venir"
    else -> "Jour ${today.dayOfYear} sur ${today.lengthOfYear()}"
}

/**
 * L'année comme un cadran : les mois au bord, une aiguille sur aujourd'hui, et un arc par résolution
 * principale. Un arc qui dépasse l'aiguille avance plus vite que l'année.
 */
@Composable
fun YearDial(year: Int, today: LocalDate, mains: List<Resolution>, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val track = MaterialTheme.colorScheme.surfaceVariant
    val measurer = rememberTextMeasurer()
    val monthStyle = MaterialTheme.typography.labelSmall

    // Les arcs se déploient une seule fois, à l'ouverture de l'application.
    var shown by rememberSaveable { mutableStateOf(false) }
    val sweep = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        sweep.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        shown = true
    }
    val arcs: List<Pair<Color, Float>> = mains.sortedBy { it.hue }.map { item ->
        val fraction by animateFloatAsState(progress(item).toFloat(), tween(600), label = "arc")
        hue(item.hue) to fraction
    }
    val spoken = mains.joinToString(", ") { "${it.title} ${percent(progress(it))} %" }

    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().semantics { contentDescription = spoken }) {
                val outer = size.minDimension / 2
                fun point(fraction: Float, radius: Float): Offset {
                    val angle = fraction * 2 * PI - PI / 2
                    return center + Offset((cos(angle) * radius).toFloat(), (sin(angle) * radius).toFloat())
                }
                val days = Year.of(year).length()
                val rim = outer - 22.dp.toPx()

                // Un trait long au début de chaque mois, trois petits pour le partager en quarts.
                MONTHS.forEachIndexed { index, letter ->
                    val first = LocalDate.of(year, index + 1, 1)
                    val at = (first.dayOfYear - 1f) / days
                    drawLine(ink, point(at, rim), point(at, rim - 10.dp.toPx()), 1.5.dp.toPx())
                    for (quarter in 1..3) {
                        val small = at + first.lengthOfMonth() * quarter / 4f / days
                        drawLine(
                            quiet.copy(alpha = 0.45f), point(small, rim), point(small, rim - 5.dp.toPx()), 1.dp.toPx(),
                        )
                    }
                    val label = measurer.measure(letter.toString(), monthStyle)
                    val middle = at + first.lengthOfMonth() / 2f / days
                    drawText(
                        label, quiet,
                        point(middle, outer - 9.dp.toPx()) - Offset(label.size.width / 2f, label.size.height / 2f),
                    )
                }

                val width = 7.dp.toPx()
                for (slot in 0 until MAX_MAIN) {
                    val radius = rim - 24.dp.toPx() - slot * 13.dp.toPx()
                    val corner = center - Offset(radius, radius)
                    val box = Size(radius * 2, radius * 2)
                    drawCircle(track, radius, style = Stroke(width))
                    arcs.getOrNull(slot)?.let { (color, fraction) ->
                        val angle = (fraction * sweep.value * 360f).coerceAtLeast(0.1f)
                        drawArc(color, -90f, angle, false, corner, box, style = Stroke(width, cap = StrokeCap.Round))
                    }
                }

                if (year == today.year) {
                    val at = yearFraction(today) * sweep.value
                    val inner = rim - 60.dp.toPx()
                    drawLine(ink, point(at, rim + 2.dp.toPx()), point(at, inner), 2.dp.toPx(), StrokeCap.Round)
                    drawCircle(ink, 4.dp.toPx(), point(at, inner))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$year", style = MaterialTheme.typography.displayLarge)
                Text(yearText(year, today), style = MaterialTheme.typography.bodyMedium, color = quiet)
            }
        }
    }
}
