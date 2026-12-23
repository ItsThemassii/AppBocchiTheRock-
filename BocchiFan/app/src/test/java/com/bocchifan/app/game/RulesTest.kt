package com.bocchifan.app.game

import com.bocchifan.app.ui.theme.FavoriteMember
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.bocchifan.app.data.Achievement
import com.bocchifan.app.data.Achievements
import com.bocchifan.app.data.Birthdays
import com.bocchifan.app.data.CharacterRepository
import com.bocchifan.app.data.DailyChallenge
import com.bocchifan.app.data.GameMods
import com.bocchifan.app.data.GameSummary
import com.bocchifan.app.data.Practice
import com.bocchifan.app.data.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Reglas de la 1.3.0: Fever, modificadores, práctica, sincronía, reto diario, logros y cumpleaños. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RulesTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private fun line(n: Int, gap: Int = 300) = Chart(List(n) { Note(1000 + it * gap, it % LANES) }, 1000 + n * gap)

    @Test
    fun feverFillsDoublesAndEnds() {
        val chart = line(100)
        val e = GameEngine(chart)
        assertFalse(e.activateFever(0))
        chart.notes.take(46).forEach { e.press(it.lane, it.timeMs) }
        assertTrue(e.feverReady)
        val start = chart.notes[45].timeMs
        val before = e.score
        assertTrue(e.activateFever(start))
        assertFalse("no se activa dos veces", e.activateFever(start + 10))
        chart.notes.drop(46).take(10).forEach { e.press(it.lane, it.timeMs) }
        assertEquals("10 notas valen como 20", 200_000, e.score - before)
        assertTrue(e.feverActive(start + GameEngine.FEVER_MS - 1))
        assertFalse(e.feverActive(start + GameEngine.FEVER_MS))
        assertTrue("la precisión no pasa de 100 %", e.result().accuracy <= 1f)
    }

    @Test
    fun withoutFeverScoreIsTheSameAsBefore() {
        val chart = line(100)
        val e = GameEngine(chart)
        chart.notes.forEach { e.press(it.lane, it.timeMs) }
        assertEquals(1_000_000, e.score)
    }

    @Test
    fun suddenDeathAndNoFail() {
        val chart = line(60)
        val sudden = GameEngine(chart, suddenDeath = true)
        sudden.press(0, 1000)
        assertFalse(sudden.failed)
        sudden.update(1300 + 200) // no se tocó la segunda
        assertTrue(sudden.failed)
        val safe = GameEngine(chart, noFail = true)
        safe.update(60_000)
        assertEquals(0f, safe.life)
        assertFalse(safe.failed)
        assertTrue(safe.finished)
    }

    @Test
    fun mirrorAndSections() {
        val chart = Chart(listOf(Note(1000, 0), Note(2500, 4, 2900), Note(7000, 1)), 8000)
        assertEquals(listOf(4, 0, 3), chart.mirrored().notes.map { it.lane })
        assertEquals(chart, chart.mirrored().mirrored())
        assertEquals(listOf(2500), chart.section(Practice(section = 2).range(8000)).notes.map { it.timeMs })
        assertEquals(0..8000, Practice(section = 0).range(8000))
        assertEquals(6000..8000, Practice(section = 4).range(8000))
    }

    @Test
    fun randomLanesChangeOnlyTheLanes() {
        val onsets = List(200) { Onset(1500 + it * 400, 1f, (it % 7) / 7f, 100) }
        val a = ChartBuilder.build(onsets, 90_000, Difficulty.Normal)
        val b = ChartBuilder.build(onsets, 90_000, Difficulty.Normal, seed = 99, randomLanes = true)
        assertEquals(a.notes.map { it.timeMs }, b.notes.map { it.timeMs })
        assertTrue(a.notes.map { it.lane } != b.notes.map { it.lane })
        assertEquals("se usan todos los carriles", LANES, b.notes.map { it.lane }.toSet().size)
    }

    @Test
    fun timingIsMeasured() {
        val chart = line(40)
        val e = GameEngine(chart)
        chart.notes.take(10).forEach { e.press(it.lane, it.timeMs + 35) }
        assertNull("muy pocos toques", e.typicalDelta)
        chart.notes.drop(10).forEachIndexed { i, n -> e.press(n.lane, n.timeMs + if (i == 3) -100 else 35) }
        assertEquals("un toque raro no cuenta", 35, e.typicalDelta)
    }

    @Test
    fun dailyIsStableAndStreakCounts() {
        val songs = List(12) { Song("p$it", "Canción $it", null) }
        assertEquals(DailyChallenge.pick(songs, 500), DailyChallenge.pick(songs, 500))
        assertTrue("cambia de un día a otro", (500L..530L).map { DailyChallenge.pick(songs, it)!!.song }.toSet().size > 6)
        assertNull(DailyChallenge.pick(emptyList(), 500))

        assertEquals(1, DailyChallenge.complete(context, 500))
        assertEquals("repetirlo no suma", 1, DailyChallenge.complete(context, 500))
        assertEquals(2, DailyChallenge.complete(context, 501))
        assertEquals("aún se puede salvar", 2, DailyChallenge.streak(context, 502))
        assertEquals("se perdió un día", 0, DailyChallenge.streak(context, 503))
        assertEquals(1, DailyChallenge.complete(context, 503))
    }

    @Test
    fun birthdays() {
        val all = CharacterRepository.all(context)
        assertEquals("se entienden todas las fechas de las fichas", all.count { it.birthday != null }, Birthdays.upcoming(all, LocalDate.of(2026, 1, 1), within = 366).size)
        val feb = Birthdays.upcoming(all, LocalDate.of(2026, 2, 21))
        assertEquals("bocchi", feb.first().character.id)
        assertEquals(0, feb.first().days)
        val newYear = Birthdays.upcoming(all, LocalDate.of(2026, 12, 30))
        assertEquals("cruza el año", 2, newYear.first().days)
    }

    /** Cada reacción sale de la carpeta de su integrante; el repositorio puede no traer ninguna. */
    @Test
    fun reactionImages() {
        listOf("bocchi", "nijika", "ryo", "kita").forEach { member ->
            val images = ReactionImages.load(context, member)
            assertEquals(BocchiMood.entries.toSet(), images.keys)
            val counts = images.values.map { it.size }
            assertTrue("$member: o están las cuatro emociones o ninguna $counts", counts.all { it > 0 } || counts.all { it == 0 })
            assertTrue(images.values.flatten().all { it.startsWith("imagenes/reacciones/$member/") })
        }
    }

    /** Al perder sale la elegida; con la banda (o Bocchi), los GIFs sueltos de siempre. */
    @Test
    fun defeatImages() {
        FavoriteMember.entries.forEach { member ->
            val own = member != FavoriteMember.Band && member != FavoriteMember.Bocchi
            repeat(6) {
                val path = DefeatGifs.pick(context, member) ?: return@repeat
                assertEquals(if (own) "imagenes/derrota/${member.id}" else "imagenes/derrota", path.substringBeforeLast('/'))
            }
        }
        assertEquals("cada una con su frase", 4, FavoriteMember.entries.map { DefeatGifs.hint(it) }.toSet().size)
    }

    @Test
    fun achievements() {
        val ok = GameResult(900_000, 0.9f, Rank.A, 120, emptyMap(), failed = false)
        val lost = ok.copy(failed = true, maxCombo = 5)
        fun earned(r: GameResult, mods: GameMods = GameMods(), streak: Int = 0, plays: Int = 1, fails: Int = 0, hour: Int = 12) =
            Achievements.earned(GameSummary(Difficulty.Normal, r, mods, 0, streak), plays, fails, false, hour)
        assertEquals(setOf(Achievement.Combo100), earned(ok))
        assertTrue(Achievement.SuddenDeath in earned(ok, GameMods(suddenDeath = true)))
        assertFalse(Achievement.SuddenDeath in earned(lost, GameMods(suddenDeath = true)))
        assertFalse("con Sin perder no cuenta", Achievement.Mirror in earned(ok, GameMods(mirror = true, noFail = true)))
        assertEquals(setOf(Achievement.Fails10), earned(lost, fails = 10))
        assertTrue(Achievement.Streak7 in earned(ok, streak = 7))
        assertTrue(Achievement.NightOwl in earned(ok, hour = 2))

        // Cada sticker se anuncia una sola vez.
        val first = Achievements.onGameFinished(context, GameSummary(Difficulty.Normal, ok, GameMods(), 1, 0))
        assertTrue(Achievement.Fever in first && Achievement.Combo100 in first)
        assertTrue(Achievements.onGameFinished(context, GameSummary(Difficulty.Normal, ok, GameMods(), 1, 0)).isEmpty())
        assertEquals(2, Achievements.plays(context))
    }
}
