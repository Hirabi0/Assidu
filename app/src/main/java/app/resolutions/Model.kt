package app.resolutions

import kotlinx.serialization.Serializable
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

const val MAX_MAIN = 3

enum class Tracking {
    /** À faire une seule fois dans l'année. */
    CHECK,

    /** Un total à atteindre. */
    AMOUNT,

    /** Un nombre de fois par semaine, n'importe quel jour. */
    HABIT,

    /** Certains jours de la semaine, ou tous. */
    DAYS,
}

/** Les jours de la semaine, de 1 (lundi) à 7 (dimanche). */
val EVERY_DAY: Set<Int> = (1..7).toSet()

@Serializable
data class Sub(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val tracking: Tracking = Tracking.CHECK,
    val done: Boolean = false,
    val target: Double = 0.0,
    val unit: String = "",
    val value: Double = 0.0,
    val perWeek: Int = 3,
    val weekdays: Set<Int> = EVERY_DAY,
    /** Jours où l'habitude a été tenue (LocalDate.toEpochDay). */
    val days: Set<Long> = emptySet(),
    /** Une habitude ajoutée en cours d'année n'est comptée qu'à partir de ce jour. */
    val since: Long,
    /** Heure du rappel, en minutes depuis minuit ; null sans rappel. */
    val reminder: Int? = null,
)

@Serializable
data class Resolution(
    val id: String = UUID.randomUUID().toString(),
    val year: Int,
    val main: Boolean,
    val title: String = "",
    val why: String = "",
    /** Accomplie pour toute l'année. Comme [days], ne sert que sans sous-résolution. */
    val done: Boolean = false,
    /** Jours où la résolution a été tenue (LocalDate.toEpochDay). */
    val days: Set<Long> = emptySet(),
    val since: Long = 0,
    /** Heure du rappel, quand elle n'a pas de sous-résolution. */
    val reminder: Int? = null,
    /** Jours de la semaine où elle se coche, quand elle n'a pas de sous-résolution. */
    val weekdays: Set<Int> = EVERY_DAY,
    /** Couleur du bloc d'une résolution principale, de 0 à MAX_MAIN - 1. */
    val hue: Int = 0,
    val subs: List<Sub> = emptyList(),
)

/** Nombre de fois à tenir l'habitude entre son ajout et le 31 décembre. */
fun habitTotal(sub: Sub, year: Int): Int {
    val first = maxOf(sub.since, LocalDate.of(year, 1, 1).toEpochDay())
    val last = LocalDate.of(year, 12, 31).toEpochDay()
    val total = if (sub.tracking == Tracking.DAYS) {
        (first..last).count { LocalDate.ofEpochDay(it).dayOfWeek.value in sub.weekdays }
    } else (sub.perWeek * (last - first + 1) / 7.0).roundToInt()
    return total.coerceAtLeast(1)
}

fun progress(sub: Sub, year: Int): Double = when (sub.tracking) {
    Tracking.CHECK -> if (sub.done) 1.0 else 0.0
    Tracking.AMOUNT -> if (sub.target > 0) sub.value / sub.target else 0.0
    Tracking.HABIT, Tracking.DAYS -> sub.days.size.toDouble() / habitTotal(sub, year)
}.coerceIn(0.0, 1.0)

/** Une résolution sans sous-résolution se coche elle-même, les jours choisis. */
fun daily(resolution: Resolution) = Sub(
    id = resolution.id, title = resolution.title, tracking = Tracking.DAYS, weekdays = resolution.weekdays,
    days = resolution.days, since = resolution.since, reminder = resolution.reminder,
)

/** Moyenne des sous-résolutions : elles comptent toutes autant. */
fun progress(resolution: Resolution): Double = when {
    resolution.subs.isNotEmpty() -> resolution.subs.sumOf { progress(it, resolution.year) } / resolution.subs.size
    resolution.done -> 1.0
    else -> progress(daily(resolution), resolution.year)
}

/** L'habitude est-elle à faire ce jour-là ? Un jour déjà coché reste toujours visible. */
fun isDue(habit: Sub, day: LocalDate): Boolean {
    val key = day.toEpochDay()
    return key in habit.days || key >= habit.since && when (habit.tracking) {
        Tracking.DAYS -> day.dayOfWeek.value in habit.weekdays
        Tracking.HABIT -> doneInWeek(habit, day) < habit.perWeek
        else -> false
    }
}

fun doneInWeek(habit: Sub, day: LocalDate): Int = weekDays(day).count { it.toEpochDay() in habit.days }

/** Ce qu'une résolution demande un jour donné. */
data class DayPlan(val resolution: Resolution, val habits: List<Sub>, val amounts: List<Sub>)

/** Le programme d'un jour, les résolutions principales d'abord. */
fun planOf(all: List<Resolution>, day: LocalDate): List<DayPlan> =
    all.filter { it.year == day.year }.sortedByDescending { it.main }.mapNotNull { item ->
        val habits = when {
            item.subs.isNotEmpty() -> item.subs
            item.done -> emptyList()
            else -> listOf(daily(item))
        }.filter { isDue(it, day) }
        val amounts = item.subs.filter { it.tracking == Tracking.AMOUNT }
        if (habits.isEmpty() && amounts.isEmpty()) null else DayPlan(item, habits, amounts)
    }

/** Points du style jeu vidéo, toujours recalculés : décocher retire ce que cocher avait donné. */
fun experience(ofYear: List<Resolution>): Int = ofYear.sumOf { item ->
    if (item.subs.isEmpty()) item.days.size * 10 + (if (item.done) 100 else 0)
    else item.subs.sumOf { sub ->
        when (sub.tracking) {
            Tracking.CHECK -> if (sub.done) 50 else 0
            Tracking.AMOUNT -> percent(progress(sub, item.year))
            Tracking.HABIT, Tracking.DAYS -> sub.days.size * 10
        }
    }
}

/** [gained] points sur les [needed] qui mènent au niveau suivant. */
data class Level(val number: Int, val gained: Int, val needed: Int)

/** Passer du niveau n au suivant demande 50 × n points. */
fun levelOf(points: Int): Level {
    var number = 1
    var left = points
    while (left >= number * 50) { left -= number * 50; number++ }
    return Level(number, left, number * 50)
}

/** Une habitude à rappeler, avec la résolution dont elle dépend. */
data class Reminder(val resolution: Resolution, val habit: Sub)

/** Les habitudes prévues [day] et pas encore cochées. */
fun remaining(all: List<Resolution>, day: LocalDate): List<Reminder> =
    planOf(all, day).flatMap { plan -> plan.habits.map { Reminder(plan.resolution, it) } }
        .filter { day.toEpochDay() !in it.habit.days }

/** Prochain moment où prévenir après [now] ; [evening] est l'heure du rappel quotidien, s'il est activé. */
fun nextReminder(all: List<Resolution>, evening: Int?, now: LocalDateTime): LocalDateTime? {
    val timed = all.any { it.reminder != null || it.subs.any { sub -> sub.reminder != null } }
    if (!timed && evening == null) return null
    for (ahead in 0L..366L) {
        val day = now.toLocalDate().plusDays(ahead)
        val left = remaining(all, day)
        val times = left.mapNotNull { it.habit.reminder } + listOfNotNull(evening.takeIf { left.isNotEmpty() })
        times.map { day.atStartOfDay().plusMinutes(it.toLong()) }.filter { it > now }.minOrNull()?.let { return it }
    }
    return null
}

/** « 7 h 05 », « 20 h ». */
fun clock(minutes: Int): String =
    "${minutes / 60} h" + if (minutes % 60 == 0) "" else " " + (minutes % 60).toString().padStart(2, '0')

private val dayNames = listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")

/** « Tous les jours », « En semaine », « Lundi, mercredi et vendredi ». */
fun scheduleText(weekdays: Set<Int>): String = when (weekdays) {
    EVERY_DAY -> "Tous les jours"
    setOf(1, 2, 3, 4, 5) -> "En semaine"
    setOf(6, 7) -> "Le week-end"
    else -> {
        val names = weekdays.sorted().map { dayNames[it - 1] }
        val text = if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString() + " et " + names.last()
        text.replaceFirstChar(Char::uppercase)
    }
}

/** Enregistre les jours réussis d'une habitude, ou de la résolution elle-même si c'est elle qu'on suit. */
fun withDays(resolution: Resolution, habitId: String, days: Set<Long>): Resolution =
    if (habitId == resolution.id) resolution.copy(days = days)
    else resolution.copy(subs = resolution.subs.map { if (it.id == habitId) it.copy(days = days) else it })

/** Arrondi vers le bas, pour n'afficher 100 % que lorsque tout est fait. */
fun percent(fraction: Double): Int = (fraction * 100 + 1e-9).toInt()

fun canBeMain(all: List<Resolution>, item: Resolution): Boolean =
    all.count { it.main && it.year == item.year && it.id != item.id } < MAX_MAIN

/** Ajoute ou remplace une résolution ; une principale reçoit une couleur libre. */
fun put(all: List<Resolution>, item: Resolution): List<Resolution> {
    require(!item.main || canBeMain(all, item)) { "Pas plus de $MAX_MAIN résolutions principales" }
    val taken = all.filter { it.main && it.year == item.year && it.id != item.id }.map { it.hue }
    val placed = if (item.main && item.hue in taken) {
        item.copy(hue = (0 until MAX_MAIN).first { it !in taken })
    } else item
    return if (all.any { it.id == item.id }) all.map { if (it.id == item.id) placed else it } else all + placed
}

/** Les sept jours de la semaine, du lundi au dimanche. */
fun weekDays(today: LocalDate): List<LocalDate> {
    val monday = today.minusDays(today.dayOfWeek.value - 1L)
    return (0L..6L).map(monday::plusDays)
}

fun format(value: Double): String =
    NumberFormat.getInstance(Locale.FRANCE).apply { maximumFractionDigits = 2 }.format(value)

/** Lit « 2,5 », « 2.5 » ou « 1 000 » ; null si ce n'est pas un nombre positif ou nul. */
fun parse(text: String): Double? =
    text.filterNot(Char::isWhitespace).replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
