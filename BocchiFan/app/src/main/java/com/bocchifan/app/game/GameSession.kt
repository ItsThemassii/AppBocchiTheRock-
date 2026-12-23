package com.bocchifan.app.game

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bocchifan.app.R
import kotlin.math.abs

/**
 * Reloj de la canción: sabe en qué milisegundo de la canción estamos.
 *
 * Empieza en negativo (cuenta atrás antes de la música), arranca el audio al llegar a 0 y
 * suaviza la posición que da el reproductor (que avanza a saltos) para que las notas se muevan fluidas.
 */
class SongClock(private val player: MediaPlayer, leadInMs: Int, private var speed: Float = 1f) {
    private var estimate = -leadInMs.toDouble()
    private var lastNanos = System.nanoTime()
    private var musicStarted = false
    private var seeking = false
    var paused = false
        private set

    fun tick(): Int {
        val now = System.nanoTime()
        if (!paused && !seeking) estimate += (now - lastNanos) / 1_000_000.0 * speed
        lastNanos = now
        if (!paused && !seeking) {
            if (!musicStarted && estimate >= 0) {
                startPlayer()
                musicStarted = true
            } else if (musicStarted && player.isPlaying) {
                val error = player.currentPosition - estimate
                // Un salto brusco marcaría MISS en notas que no dio tiempo a tocar, así que se corrige
                // poco a poco; solo se recoloca de golpe si el desfase es enorme.
                if (abs(error) > 1000) estimate += error else estimate += (error * 0.06).coerceIn(-8.0, 8.0)
            }
        }
        return estimate.toInt()
    }

    fun pause() {
        if (paused) return
        tick()
        paused = true
        if (musicStarted && player.isPlaying) player.pause()
    }

    fun resume() {
        if (!paused) return
        paused = false
        lastNanos = System.nanoTime()
        if (musicStarted && !seeking) startPlayer()
    }

    /** Coloca la canción en [ms] (modo práctica). Si es negativo, hay cuenta atrás antes de la música. */
    fun startAt(ms: Int) {
        if (player.isPlaying) player.pause()
        estimate = ms.toDouble()
        lastNanos = System.nanoTime()
        musicStarted = ms >= 0
        if (ms > 0) {
            // Hasta que el reproductor no llega al punto pedido, el reloj espera.
            seeking = true
            player.setOnSeekCompleteListener {
                player.setOnSeekCompleteListener(null)
                seeking = false
                lastNanos = System.nanoTime()
                if (!paused) startPlayer()
            }
            player.seekTo(ms.toLong(), MediaPlayer.SEEK_CLOSEST)
        } else {
            seeking = false
            player.seekTo(0)
        }
    }

    private fun startPlayer() {
        player.start()
        // La velocidad se pone con la música en marcha: antes, en algunos teléfonos arrancaría sola.
        if (speed != 1f) {
            runCatching { player.playbackParams = player.playbackParams.setSpeed(speed) }.onFailure { speed = 1f }
        }
    }
}

/** Todo lo de una partida: chart, reglas, audio, reloj y sonido de toque. */
class GameSession(
    context: Context,
    fullChart: Chart,
    assetPath: String,
    songVolume: Float,
    private val tapSoundEnabled: Boolean,
    private val mods: com.bocchifan.app.data.GameMods = com.bocchifan.app.data.GameMods(),
    private val practice: com.bocchifan.app.data.Practice? = null,
) {
    /** En práctica, el trozo de canción elegido (0..duración si es entera). */
    private val range = practice?.range(fullChart.durationMs)
    val chart: Chart = if (range != null) fullChart.section(range) else fullChart

    /** En práctica por secciones se vuelve a empezar, con reglas nuevas, al acabar cada vuelta. */
    var engine by mutableStateOf(newEngine())
        private set

    private fun newEngine() = GameEngine(
        chart,
        noFail = mods.noFail || practice != null,
        suddenDeath = mods.suddenDeath && practice == null,
    )
    val player = MediaPlayer()
    val clock: SongClock
    var songCompleted = false
        private set

    /** Dedos apoyados en cada carril (para iluminar el carril pulsado). */
    val pressed = IntArray(LANES)

    /** Últimos juicios, para dibujar destellos. */
    val recentHits = ArrayDeque<HitEvent>()

    private val soundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val tapId = soundPool.load(context, R.raw.tap, 1)

    init {
        context.assets.openFd(assetPath).use { afd ->
            player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        }
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
        )
        player.setVolume(songVolume, songVolume)
        player.setOnCompletionListener { songCompleted = true }
        player.prepare()
        clock = SongClock(player, leadInMs = 1500, speed = practice?.speed ?: 1f)
        if (loops) clock.startAt(loopStart)
    }

    /** Fin de la última nota (incluidas las largas). */
    val lastNoteEndMs: Int = chart.notes.maxOfOrNull { it.endMs ?: it.timeMs } ?: 0

    val loops: Boolean get() = practice != null && practice.section != 0
    private val loopStart: Int get() = (range!!.first - 2000).let { if (it <= 0) -1500 else it }

    /** true si toca repetir la sección de práctica. */
    fun loopFinished(nowMs: Int): Boolean =
        loops && (songCompleted || nowMs > maxOf(range!!.last, lastNoteEndMs) + 600)

    /** Vuelve al principio de la sección. */
    fun restartLoop() {
        songCompleted = false
        engine = newEngine()
        recentHits.clear()
        clock.startAt(loopStart)
    }

    fun press(lane: Int, nowMs: Int) {
        pressed[lane]++
        val j = engine.press(lane, nowMs)
        if (j != null && j != Judgment.Miss && tapSoundEnabled) soundPool.play(tapId, 0.7f, 0.7f, 1, 0, 1f)
    }

    fun release(lane: Int, nowMs: Int) {
        pressed[lane] = (pressed[lane] - 1).coerceAtLeast(0)
        if (pressed[lane] == 0) engine.release(lane, nowMs)
    }

    /** Se levantó el dedo con el juego en pausa: apaga el carril sin juzgar la nota larga. */
    fun releaseWhilePaused(lane: Int) {
        pressed[lane] = (pressed[lane] - 1).coerceAtLeast(0)
    }

    /** Pasa los eventos nuevos del motor a la lista de destellos (máximo 24). */
    fun collectHits() {
        if (engine.events.isEmpty()) return
        recentHits.addAll(engine.events)
        engine.events.clear()
        while (recentHits.size > 24) recentHits.removeFirst()
    }

    fun stopMusic() {
        runCatching { if (player.isPlaying) player.pause() }
    }

    fun release() {
        runCatching { player.release() }
        soundPool.release()
    }
}
