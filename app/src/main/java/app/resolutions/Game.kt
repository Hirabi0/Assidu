package app.resolutions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Rectangle dont les coins sont taillés en escalier, par marches de 3 dp. */
data class PixelShape(private val steps: Int) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val step = with(density) { 3.dp.toPx() }
        val corner = steps * step
        val (w, h) = size
        val path = Path().apply {
            moveTo(corner, 0f)
            lineTo(w - corner, 0f)
            for (i in 1..steps) { lineTo(w - corner + (i - 1) * step, i * step); lineTo(w - corner + i * step, i * step) }
            lineTo(w, h - corner)
            for (i in 1..steps) { lineTo(w - i * step, h - corner + (i - 1) * step); lineTo(w - i * step, h - corner + i * step) }
            lineTo(corner, h)
            for (i in 1..steps) { lineTo(corner - (i - 1) * step, h - i * step); lineTo(corner - i * step, h - i * step) }
            lineTo(0f, corner)
            for (i in 1..steps) { lineTo(i * step, corner - (i - 1) * step); lineTo(i * step, corner - i * step) }
            close()
        }
        return Outline.Generic(path)
    }
}

/** Barre de vie : des blocs pleins, le dernier s'allumant dès qu'il est entamé. */
@Composable
fun BlockGauge(fraction: Float, color: Color, track: Color, modifier: Modifier) = Canvas(modifier) {
    val gap = 2.dp.toPx()
    val count = ((size.width + gap) / (10.dp.toPx() + gap)).toInt().coerceAtLeast(1)
    val width = (size.width - gap * (count - 1)) / count
    val lit = kotlin.math.ceil(fraction * count - 1e-4f).toInt()
    repeat(count) { drawRect(if (it < lit) color else track, Offset(it * (width + gap), 0f), Size(width, size.height)) }
}

/** La coche, case par case, sur une grille de 9. */
private val check = listOf(6 to 2, 6 to 3, 5 to 3, 5 to 4, 4 to 4, 4 to 5, 3 to 5, 3 to 6, 2 to 5, 2 to 4).reversed()

@Composable
fun PixelTick(drawn: Float, color: Color, edge: Color, mark: Color) = Canvas(Modifier.size(30.dp)) {
    val cell = size.width / 9
    fun block(x: Int, y: Int, w: Int, h: Int, tint: Color) =
        drawRect(tint, Offset(x * cell, y * cell), Size(w * cell + 0.5f, h * cell + 0.5f))
    val outline = if (drawn > 0f) color else edge
    block(1, 0, 7, 9, outline)
    block(0, 1, 9, 7, outline)
    if (drawn == 0f) block(1, 1, 7, 7, mark)
    check.take((drawn * check.size).toInt()).forEach { (x, y) -> block(x, y, 1, 1, mark) }
}

/** Une case de la semaine, qui se remplit par le bas à mesure qu'on réussit sa journée. */
@Composable
fun DayBlock(fraction: Float, color: Color, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Canvas(
        Modifier.fillMaxSize().clip(look.small).background(if (selected) colors.primary else colors.surfaceContainerLowest)
            .frame(look.small),
    ) {
        if (!selected) drawRect(color, Offset(0f, size.height * (1 - fraction)), Size(size.width, size.height * fraction))
        else if (fraction > 0f) {
            val bar = 7.dp.toPx()
            drawRect(color, Offset(0f, size.height - bar), Size(size.width * fraction, bar))
        }
    }
}

/** Niveau du joueur, avec un message le temps de fêter un passage. */
@Composable
fun LevelPanel(ofYear: List<Resolution>) {
    val level = levelOf(experience(ofYear))
    var seen by remember { mutableIntStateOf(level.number) }
    var celebrating by remember { mutableStateOf(false) }
    LaunchedEffect(level.number) {
        if (level.number > seen) {
            seen = level.number
            celebrating = true
            delay(2500)
        }
        seen = level.number
        celebrating = false
    }
    Column(
        Modifier.padding(top = 16.dp).fillMaxWidth().panel().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (celebrating) "Niveau ${level.number} atteint !" else "Niveau ${level.number}",
                Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                color = if (celebrating) hue(1) else MaterialTheme.colorScheme.onSurface,
            )
            Detail("${level.gained} sur ${level.needed} XP")
        }
        Gauge(level.gained.toDouble() / level.needed, MaterialTheme.colorScheme.primary, 6.dp)
    }
}

/** L'année comme un monde de douze niveaux : les mois passés sont gagnés, celui en cours se remplit. */
@Composable
fun YearWorld(year: Int, today: LocalDate) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$year", style = MaterialTheme.typography.displayLarge)
        Detail(yearText(year, today))
        Column(Modifier.padding(top = 16.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in 0..2) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (column in 1..4) {
                    val month = LocalDate.of(year, row * 4 + column, 1)
                    val current = month.year == today.year && month.month == today.month
                    val spent = when {
                        current -> today.dayOfMonth.toFloat() / today.lengthOfMonth()
                        month < today -> 1f
                        else -> 0f
                    }
                    val name = month.month.getDisplayName(TextStyle.FULL, Locale.FRANCE)
                    val ink = if (spent == 1f && !current) colors.surfaceContainerLowest else colors.onSurface
                    Box(
                        Modifier.weight(1f).height(56.dp).clip(look.medium)
                            .background(if (current) colors.primary else colors.surfaceContainerLowest)
                            .semantics { contentDescription = name },
                    ) {
                        if (!current) Box(Modifier.fillMaxHeight().fillMaxWidth(spent).background(hue(0)))
                        Box(Modifier.fillMaxSize().frame(look.medium), contentAlignment = Alignment.Center) {
                            Text(
                                shortMonth(month.monthValue), style = MaterialTheme.typography.titleLarge,
                                color = if (current) colors.onPrimary else ink,
                            )
                        }
                        if (current) Box(
                            Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(spent).height(5.dp).background(colors.onPrimary),
                        )
                    }
                }
            }
        }
    }
}

private val shortMonths = listOf("Jan", "Fév", "Mar", "Avr", "Mai", "Juin", "Juil", "Août", "Sep", "Oct", "Nov", "Déc")
private fun shortMonth(number: Int) = shortMonths[number - 1]
