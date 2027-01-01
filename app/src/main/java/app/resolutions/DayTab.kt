package app.resolutions

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE)
private val weekday = DateTimeFormatter.ofPattern("EEEE", Locale.FRANCE)
/** « vendredi 1er janvier 2027 » */
private fun spoken(day: LocalDate): String {
    val number = if (day.dayOfMonth == 1) "1er" else "${day.dayOfMonth}"
    return "${day.format(weekday)} $number ${day.format(monthYear)}"
}

private fun String.capital() = replaceFirstChar { it.uppercase(Locale.FRANCE) }

/** Le jour pour cocher, l'année pour le bilan et l'organisation, et les paramètres. */
@Composable
fun Tabs(model: AppModel, dayScroll: LazyListState, yearScroll: LazyListState) {
    BackHandler(enabled = model.tab != Tab.DAY && model.draft == null) { model.tab = Tab.DAY }
    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                // La pastille arrondie de Material n'a pas sa place parmi les pixels.
                val colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = if (look.game) hue(0) else MaterialTheme.colorScheme.onPrimary,
                    indicatorColor = if (look.game) Color.Transparent else MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                )
                NavigationBarItem(
                    model.tab == Tab.DAY, { model.day = model.today; model.tab = Tab.DAY },
                    { Icon(icon(R.drawable.today), null) }, label = { Text("Aujourd'hui") }, colors = colors,
                )
                NavigationBarItem(
                    model.tab == Tab.YEAR,
                    { if (model.tab == Tab.YEAR) model.openYear(model.today.year) else model.tab = Tab.YEAR },
                    { Icon(icon(R.drawable.year), null) }, label = { Text("Année") }, colors = colors,
                )
                NavigationBarItem(
                    model.tab == Tab.SETTINGS, { model.tab = Tab.SETTINGS },
                    { Icon(icon(R.drawable.settings), null) }, label = { Text("Paramètres") }, colors = colors,
                )
            }
        },
    ) { insets ->
        Crossfade(model.tab, Modifier.padding(insets), label = "onglet") { tab ->
            when (tab) {
                Tab.DAY -> DayTab(model, dayScroll)
                Tab.YEAR -> YearTab(model, yearScroll)
                Tab.SETTINGS -> SettingsTab(model)
            }
        }
    }
}

@Composable
private fun DayTab(model: AppModel, scroll: LazyListState) {
    val day = model.day
    val today = model.today
    // Une quantité est un total, sans date : elle ne se modifie que depuis aujourd'hui.
    val plan = planOf(model.all, day).filter { it.habits.isNotEmpty() || day == today }
    LazyColumn(
        Modifier.fillMaxSize(), state = scroll,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 40.dp),
    ) {
        item(key = "day") {
            DayHeader(model)
            if (look.game) LevelPanel(model.all.filter { it.year == model.today.year })
            WeekStrip(model)
            DayResult(plan, day.toEpochDay(), isFuture = day > today)
        }
        items(plan.filter { it.resolution.main }, key = { it.resolution.id }) { PlanCard(it, model) }
        val others = plan.filter { !it.resolution.main }
        if (others.isNotEmpty()) item(key = "others") { SectionTitle("Secondaires") }
        items(others, key = { it.resolution.id }) { PlanCard(it, model) }
        if (plan.isEmpty()) item(key = "empty") {
            val none = model.all.none { it.year == day.year }
            Text(
                when {
                    none && day.year == today.year -> "Aucune résolution pour le moment. Ajoute la première, puis coche-la ici chaque jour où tu la tiens."
                    else -> "Rien de prévu ce jour-là."
                },
                Modifier.padding(bottom = 20.dp), style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (none && day.year == today.year) AddButton("Choisir ma première résolution") {
                model.create(main = true, year = day.year)
            }
        }
    }
}

@Composable
private fun DayHeader(model: AppModel) {
    val day = model.day
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                when (day) {
                    model.today -> "Aujourd'hui"
                    model.today.minusDays(1) -> "Hier"
                    model.today.plusDays(1) -> "Demain"
                    else -> day.format(weekday).capital()
                },
                style = MaterialTheme.typography.displaySmall,
            )
            Detail(spoken(day).capital())
        }
        if (day != model.today) TextButton({ model.day = model.today }, colors = inkButton()) { Text("Aujourd'hui") }
    }
}

/** La semaine du jour affiché ; l'anneau de chaque jour se ferme quand tout est coché. */
@Composable
private fun WeekStrip(model: AppModel) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ model.day = model.day.minusWeeks(1) }, Modifier.size(36.dp, 48.dp)) {
            Icon(icon(R.drawable.chevron), "Semaine précédente", Modifier.size(18.dp).rotate(90f))
        }
        Row(Modifier.weight(1f).selectableGroup()) {
            weekDays(model.day).forEach { day ->
                val habits = planOf(model.all, day).flatMap { it.habits }
                val won = habits.count { day.toEpochDay() in it.days }
                DayCell(
                    day, selected = day == model.day, isToday = day == model.today,
                    fraction = if (habits.isEmpty()) 0f else won.toFloat() / habits.size,
                    Modifier.weight(1f),
                ) { model.day = day }
            }
        }
        IconButton({ model.day = model.day.plusWeeks(1) }, Modifier.size(36.dp, 48.dp)) {
            Icon(icon(R.drawable.chevron), "Semaine suivante", Modifier.size(18.dp).rotate(-90f), tint = colors.onSurface)
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate, selected: Boolean, isToday: Boolean, fraction: Float, modifier: Modifier, onSelect: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val done by animateFloatAsState(fraction, tween(500), label = "anneau")
    val fill by animateColorAsState(if (selected) colors.primary else Color.Transparent, label = "jour")
    val ring = hue(0)
    Column(
        modifier.clip(look.small).selectable(selected, role = Role.Tab, onClick = onSelect)
            .semantics { contentDescription = spoken(day) }.heightIn(min = 64.dp).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            day.format(weekday).take(1).uppercase(Locale.FRANCE), style = MaterialTheme.typography.labelSmall,
            color = if (isToday) colors.onSurface else colors.onSurfaceVariant,
        )
        Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
            if (look.game) DayBlock(done, ring, selected) else Canvas(Modifier.fillMaxSize()) {
                val line = 3.dp.toPx()
                val radius = size.minDimension / 2 - line / 2
                drawCircle(colors.surfaceVariant, radius, style = Stroke(line))
                if (done > 0f) drawArc(
                    ring, -90f, 360f * done, false, center - Offset(radius, radius), Size(radius * 2, radius * 2),
                    style = Stroke(line, cap = StrokeCap.Round),
                )
            }
            Box(Modifier.size(28.dp).clip(look.round).background(if (look.game) Color.Transparent else fill), contentAlignment = Alignment.Center) {
                Text(
                    "${day.dayOfMonth}", style = MaterialTheme.typography.labelLarge,
                    color = if (selected || look.game && done > 0.5f) colors.onPrimary else colors.onSurface,
                )
            }
        }
    }
}

@Composable
private fun DayResult(plan: List<DayPlan>, key: Long, isFuture: Boolean) {
    val habits = plan.flatMap { it.habits }
    val won = habits.count { key in it.days }
    Text(
        when {
            habits.isEmpty() -> ""
            isFuture -> "Tu pourras cocher ce jour-là."
            won == habits.size -> "Journée réussie"
            else -> "$won sur ${habits.size} réussi${if (won < 2) "" else "s"}"
        },
        Modifier.padding(top = 24.dp, bottom = 12.dp), style = MaterialTheme.typography.titleMedium,
        color = if (habits.isNotEmpty() && won == habits.size) hue(0) else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Une résolution et ce qu'elle demande ce jour-là. */
@Composable
private fun PlanCard(plan: DayPlan, model: AppModel) {
    val (item, habits, amounts) = plan
    val color = if (item.main) hue(item.hue) else MaterialTheme.colorScheme.onSurface
    val title = if (item.main) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium
    val key = model.day.toEpochDay()
    Column(
        Modifier.padding(bottom = 12.dp).fillMaxWidth().panel().padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        val alone = item.subs.isEmpty()
        if (!alone) Text(item.title, Modifier.padding(top = 6.dp, bottom = 2.dp), style = title, color = color)
        habits.forEach { habit ->
            CheckLine(
                habit.title, key in habit.days, color,
                detail = when {
                    alone -> item.why.ifEmpty { null }
                    habit.tracking == Tracking.HABIT -> "${doneInWeek(habit, model.day)} sur ${habit.perWeek} cette semaine"
                    else -> null
                },
                style = if (alone) title else MaterialTheme.typography.bodyLarge,
                enabled = model.day <= model.today,
            ) { on -> model.update(withDays(item, habit.id, if (on) habit.days + key else habit.days - key)) }
        }
        if (model.day == model.today) amounts.forEach { sub ->
            AmountLine(sub, item.year, color) { model.update(item, sub.copy(value = it)) }
        }
    }
}
