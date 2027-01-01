package app.resolutions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ModelTest {
    private val jan1 = LocalDate.of(2027, 1, 1).toEpochDay()
    private fun main(id: String, hue: Int = 0) = Resolution(id = id, year = 2027, main = true, hue = hue)

    @Test fun `la resolution avance selon la moyenne de ses sous-resolutions`() {
        val r = main("a").copy(subs = listOf(
            Sub(done = true, since = jan1),
            Sub(tracking = Tracking.AMOUNT, target = 12.0, value = 6.0, since = jan1),
        ))
        assertEquals(0.75, progress(r), 1e-9)
    }

    @Test fun `sans sous-resolution elle est faite ou non`() {
        assertEquals(0.0, progress(main("a")), 0.0)
        assertEquals(1.0, progress(main("a").copy(done = true)), 0.0)
    }

    @Test fun `reussir un jour ne valide pas l'annee`() {
        val r = withDays(main("a"), "a", setOf(jan1))
        assertFalse(r.done)
        assertEquals(1.0 / 365, progress(r), 1e-9)
    }

    @Test fun `cocher une habitude du jour ne touche qu'elle`() {
        val r = main("a").copy(subs = listOf(
            Sub(id = "h", tracking = Tracking.HABIT, since = jan1), Sub(id = "k", tracking = Tracking.HABIT, since = jan1),
        ))
        assertEquals(listOf(setOf(jan1), emptySet()), withDays(r, "h", setOf(jan1)).subs.map { it.days })
    }

    private fun habit(id: String, vararg days: Int) =
        Sub(id = id, tracking = Tracking.DAYS, weekdays = days.toSet(), since = jan1)

    @Test fun `le jour ne montre que ce qui est prevu`() {
        val all = listOf(
            main("simple").copy(main = false),
            main("finie").copy(done = true),
            main("mixte").copy(subs = listOf(Sub(id = "une fois", since = jan1), habit("lundi", 1), habit("vendredi", 5))),
        )
        fun ids(day: LocalDate) = planOf(all, day).flatMap { it.habits }.map { it.id }
        assertEquals(listOf("vendredi", "simple"), ids(LocalDate.of(2027, 1, 1)))
        assertEquals(listOf("simple"), ids(LocalDate.of(2027, 1, 2)))
        assertEquals(listOf("lundi", "simple"), ids(LocalDate.of(2027, 1, 4)))
        assertEquals(emptyList<String>(), ids(LocalDate.of(2026, 12, 31)))
    }

    @Test fun `rien n'est demande avant l'ajout de l'habitude`() {
        val late = habit("h", 1, 2, 3, 4, 5, 6, 7).copy(since = jan1 + 10)
        assertFalse(isDue(late, LocalDate.of(2027, 1, 10)))
        assertTrue(isDue(late, LocalDate.of(2027, 1, 11)))
    }

    @Test fun `un jour coche reste visible meme si les jours changent`() {
        assertTrue(isDue(habit("h", 1).copy(days = setOf(jan1)), LocalDate.of(2027, 1, 1)))
    }

    @Test fun `une fois le nombre par semaine atteint elle n'est plus demandee`() {
        val two = Sub(tracking = Tracking.HABIT, perWeek = 2, days = setOf(jan1 + 3, jan1 + 4), since = jan1)
        assertFalse(isDue(two, LocalDate.of(2027, 1, 6)))
        assertTrue(isDue(two, LocalDate.of(2027, 1, 5)))
        assertTrue(isDue(two, LocalDate.of(2027, 1, 11)))
    }

    @Test fun `le total ne compte que les jours choisis`() {
        assertEquals(52, habitTotal(habit("h", 1), 2027))
        assertEquals(53, habitTotal(habit("h", 5), 2027))
    }

    @Test fun `chaque reussite rapporte des points`() {
        val r = main("a").copy(subs = listOf(
            habit("h", 5).copy(days = setOf(jan1, jan1 + 7)), Sub(done = true, since = jan1),
            Sub(tracking = Tracking.AMOUNT, target = 10.0, value = 3.0, since = jan1),
        ))
        assertEquals(20 + 50 + 30, experience(listOf(r)))
    }

    @Test fun `les niveaux demandent de plus en plus de points`() {
        assertEquals(Level(1, 49, 50), levelOf(49))
        assertEquals(Level(2, 0, 100), levelOf(50))
        assertEquals(Level(3, 10, 150), levelOf(160))
    }

    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2027, 1, day, hour, minute)

    @Test fun `le rappel tombe a son heure et seulement ses jours`() {
        val all = listOf(main("a").copy(subs = listOf(habit("h", 1, 5).copy(reminder = 18 * 60))))
        assertEquals(at(1, 18), nextReminder(all, null, at(1, 9)))
        assertEquals(at(4, 18), nextReminder(all, null, at(1, 18)))
    }

    @Test fun `pas de rappel pour ce qui est deja coche`() {
        val all = listOf(main("a").copy(days = setOf(jan1), reminder = 9 * 60, since = jan1))
        assertEquals(at(2, 9), nextReminder(all, null, at(1, 8)))
    }

    @Test fun `le rappel quotidien attend un jour ou il reste quelque chose`() {
        val all = listOf(main("a").copy(subs = listOf(habit("h", 3))))
        assertEquals(at(6, 20), nextReminder(all, 20 * 60, at(1, 9)))
        assertNull(nextReminder(all, null, at(1, 9)))
        assertNull(nextReminder(emptyList(), 20 * 60, at(1, 9)))
    }

    @Test fun `le premier des rappels passe devant`() {
        val all = listOf(main("a").copy(since = jan1, reminder = 21 * 60), main("b").copy(since = jan1, reminder = 7 * 60 + 5))
        assertEquals(at(1, 7, 5), nextReminder(all, 20 * 60, at(1, 6)))
        assertEquals(at(1, 20), nextReminder(all, 20 * 60, at(1, 7, 5)))
    }

    @Test fun `l'heure se lit en francais`() {
        assertEquals("7 h 05", clock(425))
        assertEquals("20 h", clock(1200))
    }

    @Test fun `les jours se lisent en clair`() {
        assertEquals("Tous les jours", scheduleText(EVERY_DAY))
        assertEquals("Lundi, mercredi et vendredi", scheduleText(setOf(5, 1, 3)))
        assertEquals("Mardi", scheduleText(setOf(2)))
    }

    @Test fun `un fichier de la version precedente garde son sens`() {
        val old = """[{"id":"a","year":2027,"main":true,"title":"T","done":true},
            {"id":"b","year":2027,"main":false,"subs":[{"id":"h","tracking":"HABIT","since":$jan1},{"id":"c","since":$jan1}]}]"""
        val read = kotlinx.serialization.json.Json.decodeFromString<List<Resolution>>(old)
        assertEquals(1.0, progress(read[0]), 0.0)
        assertEquals(3, read[1].subs[0].perWeek)
        assertEquals(Tracking.CHECK, read[1].subs[1].tracking)
    }

    @Test fun `depasser la cible reste a 100`() {
        assertEquals(1.0, progress(Sub(tracking = Tracking.AMOUNT, target = 2.0, value = 9.0, since = jan1), 2027), 0.0)
    }

    @Test fun `une habitude ajoutee en juillet ne compte que la fin de l'annee`() {
        val habit = Sub(tracking = Tracking.HABIT, perWeek = 7, since = jan1)
        assertEquals(365, habitTotal(habit, 2027))
        assertEquals(184, habitTotal(habit.copy(since = LocalDate.of(2027, 7, 1).toEpochDay()), 2027))
    }

    @Test fun `trois principales au plus par annee`() {
        val all = listOf(main("a"), main("b"), main("c")).fold(emptyList(), ::put)
        assertEquals(setOf(0, 1, 2), all.map { it.hue }.toSet())
        assertFalse(canBeMain(all, main("d")))
        assertThrows(IllegalArgumentException::class.java) { put(all, main("d")) }
        assertTrue(canBeMain(all, main("a")))
        assertTrue(canBeMain(all, main("d").copy(year = 2028)))
        assertEquals(4, put(all, main("d").copy(main = false)).size)
    }

    @Test fun `une principale reprend la couleur liberee`() {
        val all = listOf(main("a", 0), main("c", 2))
        assertEquals(1, put(all, main("d")).last().hue)
    }

    @Test fun `pourcentage arrondi vers le bas`() {
        assertEquals(99, percent(0.999))
        assertEquals(100, percent(1.0))
        assertEquals(29, percent(0.29))
    }

    @Test fun `la semaine commence le lundi`() {
        val week = weekDays(LocalDate.of(2027, 1, 1))
        assertEquals(LocalDate.of(2026, 12, 28), week.first())
        assertEquals(LocalDate.of(2027, 1, 3), week.last())
    }

    @Test fun `lecture des nombres`() {
        assertEquals(2.5, parse("2,5")!!, 0.0)
        assertEquals(1000.0, parse(format(1000.0))!!, 0.0)
        assertNull(parse("-1"))
        assertNull(parse("abc"))
    }
}
