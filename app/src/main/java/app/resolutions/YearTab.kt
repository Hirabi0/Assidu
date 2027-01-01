package app.resolutions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun YearTab(model: AppModel, scroll: LazyListState) {
    val (mains, others) = model.all.filter { it.year == model.year }.partition { it.main }
    LazyColumn(
        state = scroll,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
    ) {
        item(key = "year") {
            if (look.game) YearWorld(model.year, model.today) else YearDial(model.year, model.today, mains)
            YearPicker(model)
        }

        item(key = "mains") { SectionTitle("Principales") }
        items(mains, key = { it.id }) { MainCard(it, model, Modifier.animateItem()) }
        if (mains.size < MAX_MAIN) item(key = "add-main") {
            AddButton(
                if (mains.isEmpty()) "Choisir ma première résolution" else "Ajouter une résolution principale",
            ) { model.create(main = true) }
        }

        item(key = "others") { SectionTitle("Secondaires") }
        items(others, key = { it.id }) { OtherRow(it, model, Modifier.animateItem()) }
        item(key = "add-other") {
            AddButton("Ajouter une résolution secondaire", Modifier.padding(top = if (others.isEmpty()) 0.dp else 16.dp)) {
                model.create(main = false)
            }
        }
    }
}

/** Passe à l'année d'avant ou d'après ; le cadran affiche celle qu'on regarde. */
@Composable
private fun YearPicker(model: AppModel) = Row(
    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
) {
    val colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
    TextButton({ model.openYear(model.year - 1) }, enabled = model.year - 1 in model.years, colors = colors) {
        Icon(icon(R.drawable.chevron), null, Modifier.padding(end = 6.dp).size(18.dp).rotate(90f))
        Text("${model.year - 1}")
    }
    TextButton({ model.openYear(model.year + 1) }, enabled = model.year + 1 in model.years, colors = colors) {
        Text("${model.year + 1}")
        Icon(icon(R.drawable.chevron), null, Modifier.padding(start = 6.dp).size(18.dp).rotate(-90f))
    }
}

@Composable
fun SectionTitle(title: String) =
    Text(title, Modifier.padding(top = 36.dp, bottom = 14.dp), style = MaterialTheme.typography.headlineSmall)

@Composable
fun AddButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) = Row(
    modifier.fillMaxWidth().clip(look.medium).background(MaterialTheme.colorScheme.surfaceVariant).frame(look.medium)
        .clickable(role = Role.Button, onClick = onClick).heightIn(min = 54.dp).padding(horizontal = 18.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Icon(icon(R.drawable.plus), null, Modifier.size(20.dp))
    Text(label, style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun MainCard(item: Resolution, model: AppModel, modifier: Modifier) {
    val color = hue(item.hue)
    Column(
        modifier.padding(bottom = 14.dp).fillMaxWidth().panel()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.headlineMedium)
                if (item.why.isNotEmpty()) Text(
                    item.why, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Percent(progress(item), MaterialTheme.typography.headlineMedium, color)
                Detail("de l'année")
            }
        }
        Gauge(progress(item), color, 5.dp, Modifier.padding(top = 16.dp, bottom = 10.dp))
        Tracking(item, model, color)
    }
}

@Composable
private fun OtherRow(item: Resolution, model: AppModel, modifier: Modifier) {
    val open = item.id in model.unfolded
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().clip(look.small)
                .clickable(onClickLabel = if (open) "Replier" else "Déplier") { model.toggleFold(item.id) }
                .heightIn(min = 60.dp).padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                if (item.why.isNotEmpty()) Text(
                    item.why, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Percent(progress(item), MaterialTheme.typography.titleMedium, MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(
                icon(R.drawable.chevron), null, Modifier.size(20.dp).rotate(turn),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AnimatedVisibility(open) { Column { Tracking(item, model, MaterialTheme.colorScheme.onSurface) } }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun Percent(fraction: Double, style: TextStyle, color: Color) {
    val value by animateIntAsState(percent(fraction), tween(600), label = "pourcentage")
    Text("$value\u00A0%", style = style, color = color, maxLines = 1)
}

/** Jauge fine aux bouts ronds. */
@Composable
fun Gauge(fraction: Double, color: Color, thickness: Dp, modifier: Modifier = Modifier) {
    val filled by animateFloatAsState(fraction.toFloat(), tween(600), label = "jauge")
    val track = MaterialTheme.colorScheme.surfaceVariant
    if (look.game) {
        BlockGauge(filled, color, track, modifier.fillMaxWidth().height(thickness * 2))
        return
    }
    Canvas(modifier.fillMaxWidth().height(thickness)) {
        val cap = size.height / 2
        fun line(tint: Color, to: Float) = drawLine(
            tint, Offset(cap, cap), Offset(cap + (size.width - 2 * cap) * to, cap), size.height, StrokeCap.Round,
        )
        line(track, 1f)
        if (filled > 0f) line(color, filled)
    }
}

/** Les sous-résolutions d'une résolution, ou une seule case si elle n'en a pas. */
@Composable
private fun Tracking(item: Resolution, model: AppModel, color: Color) {
    if (item.subs.isEmpty()) {
        if (!item.done) HabitLine(daily(item).copy(title = "Jours réussis"), item.year, color)
        CheckLine("Accomplie pour toute l'année", item.done, color) { model.update(item.copy(done = it)) }
    }
    item.subs.forEach { sub ->
        when (sub.tracking) {
            Tracking.CHECK -> CheckLine(
                sub.title, sub.done, color, detail = if (sub.done) "Fait pour l'année" else "À faire une fois dans l'année",
            ) { model.update(item, sub.copy(done = it)) }
            Tracking.AMOUNT -> AmountLine(sub, item.year, color) { model.update(item, sub.copy(value = it)) }
            Tracking.HABIT, Tracking.DAYS -> HabitLine(sub, item.year, color)
        }
    }
    TextButton(
        { model.edit(item) },
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
    ) { Text("Modifier") }
}

@Composable
fun CheckLine(
    title: String, checked: Boolean, color: Color, detail: String? = null,
    style: TextStyle = MaterialTheme.typography.bodyLarge, enabled: Boolean = true, onChange: (Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().clip(look.small).toggleable(checked, enabled, Role.Checkbox) {
            haptic.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onChange(it)
        }.heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(top = 8.dp, bottom = 8.dp, end = 12.dp)) {
            Text(title, style = style)
            if (detail != null) Detail(detail)
        }
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { if (enabled || checked) Tick(checked, color) }
    }
}

/** Pastille ronde dont la coche se trace quand on valide. */
@Composable
fun Tick(checked: Boolean, color: Color) {
    val drawn by animateFloatAsState(if (checked) 1f else 0f, tween(260), label = "coche")
    val ring = MaterialTheme.colorScheme.outline
    val mark = MaterialTheme.colorScheme.surfaceContainerLowest
    if (look.game) {
        PixelTick(drawn, color, ring, mark)
        return
    }
    Canvas(Modifier.size(28.dp)) {
        val line = 1.5.dp.toPx()
        drawCircle(ring, size.minDimension / 2 - line / 2, style = Stroke(line))
        if (drawn > 0f) {
            drawCircle(color, size.minDimension / 2 * (0.6f + 0.4f * drawn), alpha = drawn)
            val path = Path().apply {
                moveTo(size.width * 0.29f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.66f)
                lineTo(size.width * 0.72f, size.height * 0.36f)
            }
            val measure = PathMeasure().apply { setPath(path, false) }
            val part = Path().also { measure.getSegment(0f, measure.length * drawn, it) }
            drawPath(part, mark, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun Detail(text: String) = Text(
    text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
fun AmountLine(sub: Sub, year: Int, color: Color, onChange: (Double) -> Unit) {
    var typing by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    fun step(value: Double) {
        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onChange(value)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f).clip(look.small)
                .clickable(onClickLabel = "Saisir le total") { typing = true }.padding(vertical = 8.dp),
        ) {
            Text(sub.title, style = MaterialTheme.typography.bodyLarge)
            Detail("${format(sub.value)} sur ${format(sub.target)} ${sub.unit}".trim())
            Gauge(progress(sub, year), color, 3.dp, Modifier.padding(top = 8.dp, end = 12.dp))
        }
        IconButton({ step((sub.value - 1).coerceAtLeast(0.0)) }, enabled = sub.value > 0) {
            Icon(icon(R.drawable.minus), "Enlever 1 : ${sub.title}", Modifier.size(20.dp))
        }
        Box(
            Modifier.size(44.dp).clip(look.round).background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(role = Role.Button) { step(sub.value + 1) },
            contentAlignment = Alignment.Center,
        ) { Icon(icon(R.drawable.plus), "Ajouter 1 : ${sub.title}", Modifier.size(20.dp)) }
    }
    if (typing) AmountDialog(sub, { typing = false }) { onChange(it); typing = false }
}

@Composable
private fun AmountDialog(sub: Sub, onClose: () -> Unit, onSave: (Double) -> Unit) {
    var text by rememberSaveable { mutableStateOf(format(sub.value)) }
    val value = parse(text)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(sub.title) },
        text = {
            OutlinedTextField(
                text, { text = it },
                label = { Text("Total à ce jour") },
                suffix = { Text(sub.unit) },
                isError = value == null,
                supportingText = { if (value == null) Text("Écris un nombre, par exemple 12 ou 2,5") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
            )
        },
        confirmButton = { TextButton({ value?.let(onSave) }, enabled = value != null, colors = inkButton()) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClose, colors = inkButton()) { Text("Annuler") } },
    )
}

/** Bilan d'une habitude sur l'année ; elle se coche dans l'onglet Aujourd'hui. */
@Composable
private fun HabitLine(habit: Sub, year: Int, color: Color) = Column(Modifier.padding(vertical = 8.dp)) {
    Text(habit.title, style = MaterialTheme.typography.bodyLarge)
    val schedule = if (habit.tracking == Tracking.DAYS) scheduleText(habit.weekdays) else "${habit.perWeek} fois par semaine"
    Detail("$schedule, réussi ${habit.days.size} fois sur ${habitTotal(habit, year)}")
    Gauge(progress(habit, year), color, 3.dp, Modifier.padding(top = 8.dp))
}
