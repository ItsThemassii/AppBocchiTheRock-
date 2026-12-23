package com.bocchifan.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.bocchifan.app.R
import com.bocchifan.app.game.Difficulty
import java.time.LocalDate
import kotlin.random.Random

/** Cambios opcionales en las reglas de una partida. */
data class GameMods(
    val mirror: Boolean = false, // carriles de izquierda a derecha invertidos
    val random: Boolean = false, // carriles al azar, distintos en cada partida
    val noFail: Boolean = false, // la partida no se pierde (no guarda récord)
    val suddenDeath: Boolean = false, // un BAD o un MISS y se acaba
) {

    val labels: List<Int>
        get() = buildList {
            if (mirror) add(R.string.mod_mirror)
            if (random) add(R.string.mod_random)
            if (noFail) add(R.string.mod_nofail)
            if (suddenDeath) add(R.string.mod_sudden)
        }
}

/** Modo práctica: canción más lenta y, si [section] es 1..4, solo esa cuarta parte en bucle. */
data class Practice(val speed: Float = 0.75f, val section: Int = 0) {
    /** Trozo de la canción que se practica, en ms. */
    fun range(durationMs: Int): IntRange =
        if (section == 0) 0..durationMs else (durationMs / 4 * (section - 1))..(if (section == 4) durationMs else durationMs / 4 * section)

    companion object {
        val SPEEDS = listOf(0.5f, 0.75f, 1f)
    }
}

/** Forma de las notas del juego. */
enum class NoteStyle(@StringRes val label: Int) {
    Classic(R.string.notes_classic),
    Pick(R.string.notes_pick),
    Star(R.string.notes_star),
    Cube(R.string.notes_cube),
}

/** Opciones de partida y de estilo guardadas en el teléfono. */
object GameOptions {
    private var prefs: SharedPreferences? = null

    private val _mods = mutableStateOf(GameMods())
    private val _practice = mutableStateOf<Practice?>(null)
    private val _autoSync = mutableStateOf(false)
    private val _noteStyle = mutableStateOf(NoteStyle.Classic)
    private val _liveBocchi = mutableStateOf(true)

    val mods: State<GameMods> = _mods

    /** null = partida normal. No se guarda: al reabrir la app se vuelve a jugar normal. */
    val practice: State<Practice?> = _practice

    /** Corregir la sincronía sola después de cada partida. */
    val autoSync: State<Boolean> = _autoSync
    val noteStyle: State<NoteStyle> = _noteStyle

    /** Bocchi reaccionando en la esquina durante la partida. */
    val liveBocchi: State<Boolean> = _liveBocchi

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("options", Context.MODE_PRIVATE)
        prefs = p
        _mods.value = GameMods(
            mirror = p.getBoolean("mirror", false),
            random = p.getBoolean("random", false),
            noFail = p.getBoolean("noFail", false),
            suddenDeath = p.getBoolean("sudden", false),
        )
        _autoSync.value = p.getBoolean("autoSync", false)
        _noteStyle.value = runCatching { NoteStyle.valueOf(p.getString("notes", "Classic")!!) }.getOrDefault(NoteStyle.Classic)
        _liveBocchi.value = p.getBoolean("liveBocchi", true)
    }

    fun setMods(m: GameMods) {
        _mods.value = m
        prefs?.edit()?.putBoolean("mirror", m.mirror)?.putBoolean("random", m.random)
            ?.putBoolean("noFail", m.noFail)?.putBoolean("sudden", m.suddenDeath)?.apply()
    }

    fun setPractice(p: Practice?) { _practice.value = p }
    fun setAutoSync(on: Boolean) { _autoSync.value = on; prefs?.edit()?.putBoolean("autoSync", on)?.apply() }
    fun setNoteStyle(s: NoteStyle) { _noteStyle.value = s; prefs?.edit()?.putString("notes", s.name)?.apply() }
    fun setLiveBocchi(on: Boolean) { _liveBocchi.value = on; prefs?.edit()?.putBoolean("liveBocchi", on)?.apply() }
}

/** Reto del día: la misma canción, dificultad y modificador para todos durante ese día. */
data class DailyPick(val day: Long, val song: Song, val difficulty: Difficulty, val mods: GameMods)

object DailyChallenge {
    fun today(): Long = LocalDate.now().toEpochDay()

    fun pick(songs: List<Song>, day: Long = today()): DailyPick? {
        if (songs.isEmpty()) return null
        val r = Random(day * 7919)
        repeat(3) { r.nextInt() }
        val song = songs[r.nextInt(songs.size)]
        val difficulty = when (r.nextInt(10)) {
            in 0..1 -> Difficulty.Easy
            in 2..5 -> Difficulty.Normal
            in 6..8 -> Difficulty.Hard
            else -> Difficulty.Expert
        }
        val mods = when (r.nextInt(5)) {
            0 -> GameMods(mirror = true)
            1 -> GameMods(random = true)
            else -> GameMods()
        }
        return DailyPick(day, song, difficulty, mods)
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("daily", Context.MODE_PRIVATE)

    fun isDone(context: Context, day: Long = today()): Boolean = prefs(context).getLong("last", -1) == day

    /** Días seguidos completados. Se mantiene hasta el final del día siguiente. */
    fun streak(context: Context, day: Long = today()): Int {
        val p = prefs(context)
        return if (p.getLong("last", -1) >= day - 1) p.getInt("streak", 0) else 0
    }

    /** Marca el reto de [day] como superado y devuelve la racha. */
    fun complete(context: Context, day: Long): Int {
        if (isDone(context, day)) return streak(context, day)
        val next = streak(context, day) + 1
        prefs(context).edit().putLong("last", day).putInt("streak", next).apply()
        return next
    }
}
