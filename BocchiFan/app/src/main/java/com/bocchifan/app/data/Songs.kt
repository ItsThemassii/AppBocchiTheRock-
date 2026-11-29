package com.bocchifan.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import com.bocchifan.app.audio.cleanTrackName
import com.bocchifan.app.game.Difficulty
import com.bocchifan.app.game.GameResult
import com.bocchifan.app.game.Rank

/** Una canción jugable. [path] es su ruta dentro de assets (canciones/...). */
data class Song(val path: String, val title: String, val album: String?)

/**
 * Canciones del juego: archivos de `contenido/canciones`. Si están dentro de una subcarpeta,
 * el nombre de la subcarpeta es el álbum.
 */
object SongRepository {
    private const val DIR = "canciones"
    private val AUDIO = setOf("mp3", "ogg", "m4a", "wav", "aac", "flac")

    @Volatile
    private var cache: List<Song>? = null

    fun all(context: Context): List<Song> = cache ?: synchronized(this) {
        cache ?: scan(context).also { cache = it }
    }

    fun byPath(context: Context, path: String): Song? = all(context).firstOrNull { it.path == path }

    private fun scan(context: Context): List<Song> {
        val assets = context.assets
        val songs = ArrayList<Song>()
        for (entry in assets.list(DIR).orEmpty().sorted()) {
            if (isAudio(entry)) {
                // Algunos sistemas devuelven rutas completas ("Álbum/canción.mp3").
                val album = entry.substringBeforeLast('/', "").ifEmpty { null }
                songs += Song("$DIR/$entry", cleanTrackName(entry.substringAfterLast('/')), album)
            } else {
                val inner = assets.list("$DIR/$entry").orEmpty()
                inner.filter(::isAudio).sorted().forEach { songs += Song("$DIR/$entry/$it", cleanTrackName(it), entry) }
            }
        }
        return songs
    }

    private fun isAudio(name: String) = name.substringAfterLast('.', "").lowercase() in AUDIO
}

/** Mejor resultado guardado de una canción en una dificultad. */
data class Record(val score: Int, val rank: Rank, val fullCombo: Boolean, val allPerfect: Boolean)

object GameRecords {
    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences("records", Context.MODE_PRIVATE)

    private fun key(path: String, d: Difficulty) = "$path|${d.name}"

    fun get(context: Context, path: String, d: Difficulty): Record? {
        val p = prefs(context)
        val k = key(path, d)
        if (!p.contains("$k|score")) return null
        return Record(
            score = p.getInt("$k|score", 0),
            rank = runCatching { Rank.valueOf(p.getString("$k|rank", "D")!!) }.getOrDefault(Rank.D),
            fullCombo = p.getBoolean("$k|fc", false),
            allPerfect = p.getBoolean("$k|ap", false),
        )
    }

    /** Guarda si es mejor que el récord anterior. Devuelve true si es un récord nuevo. */
    fun save(context: Context, path: String, d: Difficulty, result: GameResult): Boolean {
        if (result.failed) return false
        val old = get(context, path, d)
        val k = key(path, d)
        val newBest = old == null || result.score > old.score
        prefs(context).edit().apply {
            if (newBest) {
                putInt("$k|score", result.score)
                putString("$k|rank", result.rank.name)
            }
            putBoolean("$k|fc", result.fullCombo || old?.fullCombo == true)
            putBoolean("$k|ap", result.allPerfect || old?.allPerfect == true)
        }.apply()
        return newBest
    }
}

/** Ajustes del juego guardados en el teléfono. */
object GameSettings {
    private lateinit var prefs: SharedPreferences

    private val _speed = mutableIntStateOf(6)
    private val _offset = mutableIntStateOf(0)
    private val _tapSound = mutableStateOf(true)
    private val _difficulty = mutableStateOf(Difficulty.Normal)
    private val _volume = mutableFloatStateOf(1f)

    /** Velocidad de las notas, 1 (lenta) a 10 (rápida). */
    val speed: State<Int> = _speed

    /** Ajuste de sincronía en ms: positivo si las notas llegan antes que el sonido. */
    val offsetMs: State<Int> = _offset
    val tapSound: State<Boolean> = _tapSound
    val difficulty: State<Difficulty> = _difficulty
    val songVolume: State<Float> = _volume

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("game", Context.MODE_PRIVATE)
        _speed.intValue = prefs.getInt("speed", 6)
        _offset.intValue = prefs.getInt("offset", 0)
        _tapSound.value = prefs.getBoolean("tap", true)
        _difficulty.value = runCatching { Difficulty.valueOf(prefs.getString("difficulty", "Normal")!!) }.getOrDefault(Difficulty.Normal)
        _volume.floatValue = prefs.getFloat("songVolume", 1f)
        loadKeyboard()
    }

    /** Tiempo (ms) que tarda una nota desde el fondo hasta la línea. */
    val approachMs: Int get() = 2400 - (_speed.intValue - 1) * 200

    fun setSpeed(v: Int) { _speed.intValue = v.coerceIn(1, 10); save { putInt("speed", _speed.intValue) } }
    fun setOffset(v: Int) { _offset.intValue = v.coerceIn(-300, 300); save { putInt("offset", _offset.intValue) } }
    fun setTapSound(v: Boolean) { _tapSound.value = v; save { putBoolean("tap", v) } }
    fun setDifficulty(d: Difficulty) { _difficulty.value = d; save { putString("difficulty", d.name) } }
    fun setSongVolume(v: Float) { _volume.floatValue = v; save { putFloat("songVolume", v) } }

    // ---------------------------------------------------------------- modo teclado

    /** Teclas por defecto para los 5 carriles: D F Espacio J K. */
    val DEFAULT_KEYS = listOf(
        android.view.KeyEvent.KEYCODE_D,
        android.view.KeyEvent.KEYCODE_F,
        android.view.KeyEvent.KEYCODE_SPACE,
        android.view.KeyEvent.KEYCODE_J,
        android.view.KeyEvent.KEYCODE_K,
    )

    private val _keyboard = mutableStateOf(false)

    /** Jugar con un teclado físico (Bluetooth o USB con adaptador). */
    val keyboardMode: State<Boolean> = _keyboard

    /** Código de tecla (KeyEvent.KEYCODE_*) de cada carril, de izquierda a derecha. */
    val laneKeys = mutableStateListOf<Int>().apply { addAll(DEFAULT_KEYS) }

    fun setKeyboardMode(on: Boolean) { _keyboard.value = on; save { putBoolean("keyboard", on) } }

    /** Asigna una tecla a un carril; si ya la usaba otro carril, se intercambian. */
    fun setLaneKey(lane: Int, keyCode: Int) {
        val other = laneKeys.indexOf(keyCode)
        if (other >= 0 && other != lane) laneKeys[other] = laneKeys[lane]
        laneKeys[lane] = keyCode
        saveKeys()
    }

    fun resetKeys() {
        laneKeys.clear()
        laneKeys.addAll(DEFAULT_KEYS)
        saveKeys()
    }

    private fun saveKeys() = save { putString("keys", laneKeys.joinToString(",")) }

    private fun loadKeyboard() {
        _keyboard.value = prefs.getBoolean("keyboard", false)
        prefs.getString("keys", null)
            ?.split(',')?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == DEFAULT_KEYS.size }
            ?.let { laneKeys.clear(); laneKeys.addAll(it) }
        _pad.value = prefs.getBoolean("pad", false)
        prefs.getString("padKeys", null)
            ?.split(',')?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == DEFAULT_PAD.size }
            ?.let { padKeys.clear(); padKeys.addAll(it) }
    }

    // ---------------------------------------------------------------- modo mando

    /**
     * Botones por defecto del mando, como los trastes de una guitarra de Guitar Hero conectada
     * como gamepad: verde = A, rojo = B, amarillo = Y, azul = X, naranja = LB.
     */
    val DEFAULT_PAD = listOf(
        android.view.KeyEvent.KEYCODE_BUTTON_A,
        android.view.KeyEvent.KEYCODE_BUTTON_B,
        android.view.KeyEvent.KEYCODE_BUTTON_Y,
        android.view.KeyEvent.KEYCODE_BUTTON_X,
        android.view.KeyEvent.KEYCODE_BUTTON_L1,
    )

    private val _pad = mutableStateOf(false)

    /** Jugar con un mando (Bluetooth o USB): Xbox, PlayStation, guitarra de Guitar Hero… */
    val padMode: State<Boolean> = _pad

    /** Botón del mando (KeyEvent.KEYCODE_BUTTON_*) de cada carril. */
    val padKeys = mutableStateListOf<Int>().apply { addAll(DEFAULT_PAD) }

    fun setPadMode(on: Boolean) { _pad.value = on; save { putBoolean("pad", on) } }

    fun setPadKey(lane: Int, keyCode: Int) {
        val other = padKeys.indexOf(keyCode)
        if (other >= 0 && other != lane) padKeys[other] = padKeys[lane]
        padKeys[lane] = keyCode
        save { putString("padKeys", padKeys.joinToString(",")) }
    }

    fun resetPad() {
        padKeys.clear()
        padKeys.addAll(DEFAULT_PAD)
        save { putString("padKeys", padKeys.joinToString(",")) }
    }

    /** Nombre corto y legible de una tecla o botón ("D", "␣", "A", "LB", "←"…). */
    fun keyLabel(keyCode: Int): String = when (keyCode) {
        android.view.KeyEvent.KEYCODE_BUTTON_A -> "A"
        android.view.KeyEvent.KEYCODE_BUTTON_B -> "B"
        android.view.KeyEvent.KEYCODE_BUTTON_X -> "X"
        android.view.KeyEvent.KEYCODE_BUTTON_Y -> "Y"
        android.view.KeyEvent.KEYCODE_BUTTON_L1 -> "LB"
        android.view.KeyEvent.KEYCODE_BUTTON_R1 -> "RB"
        android.view.KeyEvent.KEYCODE_BUTTON_L2 -> "LT"
        android.view.KeyEvent.KEYCODE_BUTTON_R2 -> "RT"
        android.view.KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
        android.view.KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
        android.view.KeyEvent.KEYCODE_BUTTON_START -> "Start"
        android.view.KeyEvent.KEYCODE_BUTTON_SELECT -> "Select"
        in android.view.KeyEvent.KEYCODE_A..android.view.KeyEvent.KEYCODE_Z ->
            ('A' + (keyCode - android.view.KeyEvent.KEYCODE_A)).toString()
        in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9 ->
            ('0' + (keyCode - android.view.KeyEvent.KEYCODE_0)).toString()
        android.view.KeyEvent.KEYCODE_SPACE -> "␣"
        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> "←"
        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> "→"
        android.view.KeyEvent.KEYCODE_DPAD_UP -> "↑"
        android.view.KeyEvent.KEYCODE_DPAD_DOWN -> "↓"
        android.view.KeyEvent.KEYCODE_SEMICOLON -> ";"
        android.view.KeyEvent.KEYCODE_COMMA -> ","
        android.view.KeyEvent.KEYCODE_PERIOD -> "."
        android.view.KeyEvent.KEYCODE_SLASH -> "/"
        else -> android.view.KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_").replace('_', ' ')
            .let { if (it.startsWith("NUMPAD ")) "Num " + it.removePrefix("NUMPAD ") else it }
    }

    private fun save(block: SharedPreferences.Editor.() -> Unit) {
        if (::prefs.isInitialized) prefs.edit().apply(block).apply()
    }
}

/** Canciones marcadas con estrella (favoritas). */
object SongFavorites {
    private lateinit var prefs: SharedPreferences
    private val _paths = mutableStateOf(emptySet<String>())
    val paths: State<Set<String>> = _paths

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("favorites", Context.MODE_PRIVATE)
        _paths.value = prefs.getStringSet("songs", emptySet()).orEmpty().toSet()
    }

    fun isFavorite(path: String) = path in _paths.value

    fun toggle(path: String) {
        _paths.value = if (path in _paths.value) _paths.value - path else _paths.value + path
        if (::prefs.isInitialized) prefs.edit().putStringSet("songs", _paths.value).apply()
    }
}
