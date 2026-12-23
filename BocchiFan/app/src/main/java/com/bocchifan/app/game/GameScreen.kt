package com.bocchifan.app.game

import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.bocchifan.app.R
import com.bocchifan.app.audio.MusicPlayer
import com.bocchifan.app.data.GameRecords
import com.bocchifan.app.data.GameSettings
import com.bocchifan.app.data.SongRepository
import com.bocchifan.app.ui.components.AnimatedAssetImage
import com.bocchifan.app.ui.components.UiSound
import com.bocchifan.app.ui.components.UiSounds
import com.bocchifan.app.ui.components.bocchiClickable
import com.bocchifan.app.ui.components.StickerCard
import com.bocchifan.app.ui.components.rememberEdgeColor
import com.bocchifan.app.ui.theme.FavoriteMember
import com.bocchifan.app.ui.theme.Paper
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.luminance
import com.bocchifan.app.ui.placeholder.MangoBox
import com.bocchifan.app.ui.theme.BocchiPink
import com.bocchifan.app.ui.theme.BocchiPinkDeep
import com.bocchifan.app.ui.theme.Palette
import com.bocchifan.app.data.Achievements
import com.bocchifan.app.data.DailyChallenge
import com.bocchifan.app.data.GameMods
import com.bocchifan.app.data.GameOptions
import com.bocchifan.app.data.GameSummary
import com.bocchifan.app.data.NoteStyle
import kotlin.math.abs
import kotlin.math.roundToInt
import com.bocchifan.app.ui.theme.Ink
import com.bocchifan.app.ui.theme.InkSoft
import com.bocchifan.app.ui.theme.KitaRed
import com.bocchifan.app.ui.theme.NijikaYellow
import com.bocchifan.app.ui.theme.StageDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.text.NumberFormat

private sealed interface Phase {
    data class Loading(val progress: Float) : Phase
    data object Playing : Phase
    data object Paused : Phase
    data class Finished(val result: GameResult, val newRecord: Boolean, val extras: ResultExtras) : Phase
    /** Festejo de FULL COMBO / ALL PERFECT antes de los resultados. */
    data class Celebrating(val result: GameResult) : Phase
    data object Error : Phase
}

/** Partida completa: carga/analiza la canción, juega en horizontal y muestra los resultados. */
@Composable
fun GameScreen(songPath: String, difficulty: Difficulty, onExit: () -> Unit, daily: Boolean = false) {
    val context = LocalContext.current
    // El reto del día trae sus propias reglas; en una partida normal mandan las opciones elegidas.
    val dailyPick = remember { if (daily) DailyChallenge.pick(SongRepository.all(context)) else null }
    val mods = remember { if (daily) dailyPick?.mods ?: GameMods() else GameOptions.mods.value }
    val practice = remember { if (daily) null else GameOptions.practice.value }
    val rate = practice?.speed ?: 1f
    val noteStyle = GameOptions.noteStyle.value
    val song = remember(songPath) { SongRepository.byPath(context, songPath) }
    val title = song?.title ?: songPath.substringAfterLast('/')

    LandscapeImmersive()
    DisposableEffect(Unit) {
        MusicPlayer.suspended = true
        onDispose { MusicPlayer.suspended = false }
    }

    var attempt by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf<Phase>(Phase.Loading(0f)) }
    var session by remember { mutableStateOf<GameSession?>(null) }
    val time = remember { mutableIntStateOf(-1500) }
    val hud = remember { HudState() }
    val approach = GameSettings.approachMs
    // El reloj va en tiempo de canción: si va más lenta, el mismo retraso son menos ms de canción.
    val offset = (GameSettings.offsetMs.value * rate).roundToInt()

    // Carga (o recarga al reintentar) y bucle de la partida.
    LaunchedEffect(songPath, difficulty, attempt) {
        phase = Phase.Loading(0f)
        hud.reset()
        val loadStart = System.currentTimeMillis()
        val newSession = try {
            val analysis = withContext(Dispatchers.Default) {
                SongAnalysis.load(context, songPath) { p -> phase = Phase.Loading(p) }
            }
            val seed = when {
                !mods.random -> 7L
                dailyPick != null -> dailyPick.day // los mismos carriles para todos ese día
                else -> System.nanoTime()
            }
            val chart = ChartBuilder.build(analysis.onsets, analysis.durationMs, difficulty, seed, randomLanes = mods.random)
                .let { if (mods.mirror) it.mirrored() else it }
            withContext(Dispatchers.IO) {
                GameSession(context, chart, songPath, GameSettings.songVolume.value, GameSettings.tapSound.value, mods, practice)
            }
        } catch (e: Exception) {
            Log.e("GameScreen", "No se pudo cargar $songPath", e)
            phase = Phase.Error
            return@LaunchedEffect
        }
        // La pantalla de carga se ve al menos 1,8 s (si no, con la canción ya analizada solo parpadea).
        val shown = System.currentTimeMillis() - loadStart
        if (shown < 1800) {
            phase = Phase.Loading(1f)
            try {
                kotlinx.coroutines.delay(1800 - shown)
            } catch (e: kotlinx.coroutines.CancellationException) {
                newSession.release() // se salió durante la carga
                throw e
            }
        }
        session = newSession
        phase = Phase.Playing

        while (isActive) {
            withFrameNanos { }
            if (phase != Phase.Playing) continue
            val s = newSession
            val now = s.clock.tick() - offset
            s.engine.update(now)
            hud.update(s.engine, now, s.chart.durationMs) // antes de vaciar los eventos
            s.collectHits()
            time.intValue = now

            if (s.loopFinished(now)) {
                // Práctica por partes: otra vuelta.
                s.restartLoop()
                hud.reset()
                continue
            }
            val done = !s.loops && (
                s.engine.failed ||
                    (s.engine.finished && now > s.lastNoteEndMs + 1500) ||
                    s.songCompleted
                )
            if (done) {
                s.stopMusic()
                val result = s.engine.result()
                // Ni la práctica ni "Sin perder" guardan récord.
                val record = practice == null && !mods.noFail && GameRecords.save(context, songPath, difficulty, result)
                val streak = if (dailyPick != null && !result.failed) DailyChallenge.complete(context, dailyPick.day) else 0
                val news = if (practice != null) emptyList() else {
                    Achievements.onGameFinished(context, GameSummary(difficulty, result, mods, s.engine.feverCount, streak))
                }
                val sync = s.engine.typicalDelta?.let { (it / rate).roundToInt() }?.takeIf { abs(it) >= 12 }?.let {
                    val auto = GameOptions.autoSync.value
                    if (auto) GameSettings.setOffset(GameSettings.offsetMs.value + it)
                    SyncInfo(it, applied = auto)
                }
                val extras = ResultExtras(
                    tags = buildList {
                        if (daily && streak == 0) add(R.string.daily_title) // si se superó, ya sale la racha
                        if (practice != null) add(R.string.practice_title)
                        addAll(mods.labels)
                    },
                    dailyStreak = streak,
                    sync = sync,
                    achievements = news,
                )
                if (result.fullCombo && practice == null) {
                    // ¡Sin fallos! Un momento de festejo antes de los resultados.
                    phase = Phase.Celebrating(result)
                    UiSounds.play(UiSound.Chord)
                    kotlinx.coroutines.delay(2200)
                }
                phase = Phase.Finished(result, record, extras)
            }
        }
    }

    // El OST de fondo vuelve a sonar en la pantalla de resultados (y se calla al reintentar).
    val showingResults = phase is Phase.Finished
    LaunchedEffect(showingResults) { MusicPlayer.suspended = !showingResults }

    // Libera el audio al salir o al reintentar.
    DisposableEffect(session) {
        val s = session
        onDispose { s?.release() }
    }

    // Si la app pasa a segundo plano, pausa.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && phase == Phase.Playing) {
                session?.clock?.pause()
                phase = Phase.Paused
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    BackHandler {
        when (phase) {
            Phase.Playing -> { session?.clock?.pause(); phase = Phase.Paused }
            Phase.Paused -> { session?.clock?.resume(); phase = Phase.Playing }
            else -> onExit()
        }
    }

    // Fondo: una escena de contenido/imagenes/escenario al azar (distinta de la partida anterior).
    val backdrop = remember { BackdropScenes.pick(context) }

    // Modo teclado y modo mando (Bluetooth o USB): cada tecla o botón toca su carril.
    // Teclado: Esc pausa y Enter continúa. Mando: Start pausa y continúa.
    val keyboard = GameSettings.keyboardMode.value
    val pad = GameSettings.padMode.value
    val keys = GameSettings.laneKeys.toList()
    val padKeys = GameSettings.padKeys.toList()
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(phase, keyboard, pad) {
        if ((keyboard || pad) && phase == Phase.Playing) runCatching { focus.requestFocus() }
    }
    val startFever = {
        val s = session
        if (s != null && phase == Phase.Playing && s.engine.activateFever(time.intValue)) UiSounds.play(UiSound.Chord)
    }
    val keyHandler: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = handler@{ e ->
        if (!keyboard && !pad) return@handler false
        val native = e.nativeKeyEvent
        val code = native.keyCode
        val down = e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown
        when {
            (keyboard && (code == android.view.KeyEvent.KEYCODE_ESCAPE || code == android.view.KeyEvent.KEYCODE_P)) ||
                (pad && code == android.view.KeyEvent.KEYCODE_BUTTON_START) -> {
                if (down && native.repeatCount == 0) {
                    when (phase) {
                        Phase.Playing -> { session?.clock?.pause(); phase = Phase.Paused }
                        Phase.Paused -> { session?.clock?.resume(); phase = Phase.Playing }
                        else -> Unit
                    }
                }
                true
            }
            keyboard && code == android.view.KeyEvent.KEYCODE_ENTER && phase == Phase.Paused -> {
                if (down) { session?.clock?.resume(); phase = Phase.Playing }
                true
            }
            phase == Phase.Playing && (
                (keyboard && code == android.view.KeyEvent.KEYCODE_ENTER && code !in keys) ||
                    (pad && code == android.view.KeyEvent.KEYCODE_BUTTON_SELECT && code !in padKeys)
                ) -> {
                if (down && native.repeatCount == 0) startFever()
                true
            }
            else -> {
                val lane = when {
                    pad && code in padKeys -> padKeys.indexOf(code)
                    keyboard && code in keys -> keys.indexOf(code)
                    else -> -1
                }
                val s = session
                // Con el mando, los botones y la cruceta que no son de carril se "tragan" para que
                // no muevan el foco fuera del juego.
                val padNoise = pad && (android.view.KeyEvent.isGamepadButton(code) || code in android.view.KeyEvent.KEYCODE_DPAD_UP..android.view.KeyEvent.KEYCODE_DPAD_CENTER)
                if (lane >= 0 && !down && phase == Phase.Paused) s?.releaseWhilePaused(lane)
                if (lane < 0 || s == null || phase != Phase.Playing) return@handler lane >= 0 || padNoise
                if (down) {
                    if (native.repeatCount == 0) s.press(lane, s.clock.tick() - offset)
                } else {
                    s.release(lane, s.clock.tick() - offset)
                }
                true
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(StageDark)
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent(keyHandler),
    ) {
        val s = session
        if (s != null) {
            if (backdrop != null) {
                GameBackdrop(backdrop) { time.intValue }
            }
            GameView(
                chart = s.chart,
                engine = s.engine,
                pressed = s.pressed,
                hits = s.recentHits,
                nowMs = { time.intValue },
                approachMs = approach,
                overBackdrop = backdrop != null,
                noteStyle = noteStyle,
                keyLabels = when {
                    keyboard && pad -> keys.indices.map { "${GameSettings.keyLabel(keys[it])} · ${GameSettings.keyLabel(padKeys[it])}" }
                    pad -> padKeys.map(GameSettings::keyLabel)
                    keyboard -> keys.map(GameSettings::keyLabel)
                    else -> null
                },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(s) {
                        val lanes = HashMap<PointerId, Int>()
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val g = FieldGeometry(size.width.toFloat(), size.height.toFloat())
                                event.changes.forEach { c ->
                                    if (phase != Phase.Playing) {
                                        if (c.changedToUpIgnoreConsumed()) lanes.remove(c.id)?.let(s::releaseWhilePaused)
                                        return@forEach
                                    }
                                    if (c.changedToDownIgnoreConsumed()) {
                                        val lane = g.laneAt(c.position.x)
                                        lanes[c.id] = lane
                                        s.press(lane, s.clock.tick() - offset)
                                        c.consume()
                                    } else if (c.changedToUpIgnoreConsumed()) {
                                        lanes.remove(c.id)?.let { s.release(it, s.clock.tick() - offset) }
                                        c.consume()
                                    }
                                }
                            }
                        }
                    },
            )
            Hud(
                title = title,
                difficulty = difficulty,
                hud = hud,
                nowMs = { time.intValue },
                onPause = {
                    if (phase == Phase.Playing) {
                        s.clock.pause()
                        phase = Phase.Paused
                    }
                },
                tags = buildList {
                    if (practice != null) add(R.string.practice_title)
                    addAll(mods.labels)
                },
                feverKey = when {
                    keyboard -> "Enter"
                    pad -> "Select"
                    else -> null
                },
                onFever = startFever,
            )
        }

        when (val p = phase) {
            is Phase.Loading -> LoadingOverlay(title, p.progress)
            Phase.Paused -> PauseOverlay(
                onResume = { session?.clock?.resume(); phase = Phase.Playing },
                onRestart = { attempt++ },
                onQuit = onExit,
            )
            is Phase.Finished -> ResultsOverlay(
                title = title,
                difficulty = difficulty,
                result = p.result,
                newRecord = p.newRecord,
                extras = p.extras,
                onRetry = { attempt++ },
                onExit = onExit,
            )
            is Phase.Celebrating -> CelebrationOverlay(p.result)
            Phase.Error -> ErrorOverlay(onExit)
            Phase.Playing -> Unit
        }
        (phase as? Phase.Finished)?.let { AchievementToasts(it.extras.achievements) }
    }
}

/**
 * Escenas de fondo de la partida (`contenido/imagenes/escenario`):
 *  - cada subcarpeta es una escena (1 o 2 GIFs del mismo lugar);
 *  - un GIF suelto en la carpeta principal es una escena de un solo GIF.
 */
object BackdropScenes {
    private const val DIR = "imagenes/escenario"
    private val IMAGE = setOf("gif", "webp", "png", "jpg", "jpeg")
    private var lastScene: String? = null

    fun all(context: Context): List<List<String>> {
        val assets = context.assets
        return assets.list(DIR).orEmpty().sorted().mapNotNull { entry ->
            if (entry.substringAfterLast('.').lowercase() in IMAGE) {
                listOf("$DIR/$entry")
            } else {
                assets.list("$DIR/$entry").orEmpty()
                    .filter { it.substringAfterLast('.').lowercase() in IMAGE }
                    .sorted()
                    .map { "$DIR/$entry/$it" }
                    .takeIf { it.isNotEmpty() }
            }
        }
    }

    /** Escena al azar, sin repetir la de la partida anterior (si hay más de una). */
    fun pick(context: Context): List<String>? {
        val scenes = all(context)
        if (scenes.isEmpty()) return null
        val options = scenes.filter { it.first() != lastScene }.ifEmpty { scenes }
        return options.random().also { lastScene = it.first() }
    }
}

/** Fondo animado; si la escena tiene 2 GIFs, se alternan cada 20 s con un fundido. */
@Composable
private fun GameBackdrop(scene: List<String>, nowMs: () -> Int) {
    if (scene.size == 1) {
        AnimatedAssetImage(scene[0], Modifier.fillMaxSize(), crop = true)
        return
    }
    val index by remember(scene) { androidx.compose.runtime.derivedStateOf { (nowMs().coerceAtLeast(0) / 20_000) % scene.size } }
    androidx.compose.animation.Crossfade(targetState = scene[index], animationSpec = tween(900), label = "backdrop") { path ->
        AnimatedAssetImage(path, Modifier.fillMaxSize(), crop = true)
    }
}

/** Campo de juego completo (escenario + carriles + notas). Se redibuja en cada cuadro. */
@Composable
fun GameView(
    chart: Chart,
    engine: GameEngine,
    pressed: IntArray,
    hits: Collection<HitEvent>,
    nowMs: () -> Int,
    approachMs: Int,
    modifier: Modifier = Modifier,
    overBackdrop: Boolean = false,
    noteStyle: NoteStyle = NoteStyle.Classic,
    keyLabels: List<String>? = null, // en modo teclado: la tecla de cada carril bajo la línea
) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    Canvas(modifier) {
        val now = nowMs()
        val g = FieldGeometry(size.width, size.height)
        drawStage(now, overBackdrop, fever = engine.feverActive(now))
        drawPlayfield(g, chart, engine, pressed, hits, now, approachMs, noteStyle)
        keyLabels?.forEachIndexed { lane, label ->
            val layout = measurer.measure(
                label,
                TextStyle(color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp),
            )
            val x = g.laneCenterX(lane, 1f) - layout.size.width / 2f
            val y = g.judgeY + g.laneWidth * 0.16f
            drawRoundRect(
                Ink.copy(alpha = 0.75f),
                topLeft = androidx.compose.ui.geometry.Offset(x - 8.dp.toPx(), y - 2.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(layout.size.width + 16.dp.toPx(), layout.size.height + 4.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()),
            )
            drawText(layout, topLeft = androidx.compose.ui.geometry.Offset(x, y))
        }
    }
}
/** Datos del marcador que cambian poco (para no recomponer todo en cada cuadro). */
class HudState {
    var score by mutableIntStateOf(0)
    var combo by mutableIntStateOf(0)
    var life by mutableFloatStateOf(100f)
    var progress by mutableFloatStateOf(0f)
    var lastJudgment by mutableStateOf<HitEvent?>(null)

    /** Cut-in de una integrante de la banda al llegar a un combo redondo. */
    var cutIn by mutableStateOf<CutIn?>(null)
    private var lastCutInStep = 0

    /** Barra de Fever (0..1); con el Fever en marcha, lo que queda. */
    var fever by mutableFloatStateOf(0f)
    var feverActive by mutableStateOf(false)
    var mood by mutableStateOf(BocchiMood.Normal)
    private var lastMissMs = Int.MIN_VALUE / 2

    fun reset() {
        score = 0; combo = 0; life = 100f; progress = 0f; lastJudgment = null; cutIn = null; lastCutInStep = 0
        fever = 0f; feverActive = false; mood = BocchiMood.Normal; lastMissMs = Int.MIN_VALUE / 2
    }

    fun update(engine: GameEngine, nowMs: Int, durationMs: Int) {
        if (score != engine.score) score = engine.score
        if (combo != engine.combo) combo = engine.combo
        if (life != engine.life) life = engine.life
        val p = (nowMs.toFloat() / durationMs.coerceAtLeast(1)).coerceIn(0f, 1f)
        if ((p * 200).toInt() != (progress * 200).toInt()) progress = p
        // Si pasan varias cosas en el mismo cuadro se enseña la peor: así se ve por qué se cortó el combo.
        engine.events.maxByOrNull { it.judgment.ordinal }?.let { lastJudgment = it }
        val active = engine.feverActive(nowMs)
        if (feverActive != active) feverActive = active
        val f = ((if (active) engine.feverLeft(nowMs) else engine.fever) * 100).toInt() / 100f
        if (fever != f) fever = f

        if (engine.events.any { it.judgment.breaksCombo }) lastMissMs = nowMs
        val m = when {
            engine.life < 30f -> BocchiMood.Melting
            nowMs - lastMissMs < 1800 -> BocchiMood.Nervous
            active || combo >= 50 -> BocchiMood.Happy
            else -> BocchiMood.Normal
        }
        if (mood != m) mood = m
        // Cada 50 de combo entra la integrante elegida o, si no hay, una distinta de la banda.
        val step = combo / 50
        if (step < lastCutInStep) lastCutInStep = step // se cortó el combo: vuelven a salir desde el 50
        if (step > lastCutInStep) {
            lastCutInStep = step
            cutIn = CutIn(Palette.member.id ?: CUT_IN_MEMBERS[(step - 1) % CUT_IN_MEMBERS.size], step * 50, nowMs)
        }
    }
}

data class CutIn(val memberId: String, val combo: Int, val atMs: Int)

private val CUT_IN_MEMBERS = listOf("bocchi", "nijika", "ryo", "kita")

private val numberFormat = NumberFormat.getIntegerInstance()

private val hudShadowStyle = TextStyle(fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)

@Composable
private fun OutlinedNumber(text: String, size: Int, color: Color, modifier: Modifier = Modifier) {
    Box(modifier) {
        Text(text, style = hudShadowStyle, fontSize = size.sp, color = Ink, modifier = Modifier.offset(3.dp, 3.dp))
        Text(text, style = hudShadowStyle, fontSize = size.sp, color = color)
    }
}

@Composable
fun BoxScope.Hud(
    title: String,
    difficulty: Difficulty,
    hud: HudState,
    nowMs: () -> Int,
    onPause: () -> Unit,
    tags: List<Int> = emptyList(),
    feverKey: String? = null, // tecla o botón que activa el Fever (teclado y mando)
    onFever: () -> Unit = {},
) {
    // Progreso de la canción.
    Box(
        Modifier
            .align(Alignment.TopStart)
            .fillMaxWidth(hud.progress)
            .height(4.dp)
            .background(BocchiPink),
    )
    Row(
        Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text("SCORE", color = BocchiPink, fontWeight = FontWeight.Black, fontSize = 11.sp, letterSpacing = 2.sp)
            OutlinedNumber("%07d".format(hud.score), 26, Color.White)
            // Modificadores: a la izquierda, para no tapar las notas que llegan por el centro.
            tags.forEach {
                Spacer(Modifier.height(4.dp))
                SmallTag(stringResource(it), Ink.copy(alpha = 0.8f))
            }
        }
        Column(
            Modifier.weight(1.4f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(difficulty.label).uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clip(RoundedCornerShape(50))
                    .background(difficulty.color)
                    .padding(horizontal = 10.dp, vertical = 1.dp),
            )
        }
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LifeBar(hud.life, Modifier.weight(1f, fill = false).widthIn(max = 150.dp).fillMaxWidth())
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.5.dp, Ink, CircleShape)
                    .bocchiClickable(sound = UiSound.Back, onClick = onPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Pause, contentDescription = stringResource(R.string.game_paused), tint = Ink)
            }
        }
    }

    if (GameOptions.liveBocchi.value) LiveBocchi(hud.mood, nowMs)
    FeverButton(hud.fever, hud.feverActive, nowMs, feverKey, onFever)

    // Cut-in de la banda a la izquierda (fuera de los carriles).
    hud.cutIn?.let { CutInPanel(it, nowMs) }

    // Combo a la derecha, como en el video de referencia.
    if (hud.combo >= 3) {
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OutlinedNumber(hud.combo.toString(), 52, Color.White)
            Text("COMBO", color = NijikaYellow, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
        }
    }

    // Texto del último juicio, con un pequeño "pop", justo encima de la línea de juicio
    // (la línea está al 84 % del alto) para no tapar las notas que vienen.
    hud.lastJudgment?.let { hit ->
        BoxWithConstraints(Modifier.matchParentSize()) {
            JudgmentText(hit, nowMs, Modifier.align(Alignment.TopCenter).offset(y = maxHeight * 0.84f - 78.dp))
        }
    }
}

@Composable
private fun JudgmentText(hit: HitEvent, nowMs: () -> Int, modifier: Modifier) {
    run {
        Box(
            modifier
                .graphicsLayer {
                    val age = nowMs() - hit.atMs
                    val p = (age / 450f).coerceIn(0f, 1f)
                    alpha = if (age < 0) 0f else 1f - p * p
                    val pop = if (age < 90) 0.7f + age / 90f * 0.45f else 1.15f - ((age - 90) / 360f).coerceIn(0f, 1f) * 0.15f
                    scaleX = pop
                    scaleY = pop
                },
        ) {
            OutlinedNumber(hit.judgment.label, 30, hit.judgment.color)
        }
    }
}

/**
 * Cut-in estilo BanG Dream: el retrato de una integrante entra deslizándose por la izquierda
 * con el combo, se queda un momento y vuelve a salir.
 */
@Composable
private fun BoxScope.CutInPanel(cut: CutIn, nowMs: () -> Int) {
    val portrait by com.bocchifan.app.ui.components.rememberAssetImage("personajes/${cut.memberId}")
    val color = when (cut.memberId) {
        "nijika" -> NijikaYellow
        "ryo" -> com.bocchifan.app.ui.theme.RyoBlue
        "kita" -> KitaRed
        else -> com.bocchifan.app.ui.theme.BocchiRose
    }
    Box(
        Modifier
            .align(Alignment.CenterStart)
            .padding(start = 14.dp)
            .graphicsLayer {
                val age = nowMs() - cut.atMs
                val enter = (age / 260f).coerceIn(0f, 1f)
                val exit = ((age - 1500) / 260f).coerceIn(0f, 1f)
                val slide = 1f - (1f - enter) * (1f - enter) // entra frenando
                translationX = (slide - 1f - exit) * 280.dp.toPx()
                alpha = if (age < 0 || age > 1760) 0f else 1f
                rotationZ = -5f
            },
    ) {
        StickerCard(color = color, shadow = 5.dp) {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val shape = RoundedCornerShape(12.dp)
                Box(
                    Modifier
                        .size(76.dp)
                        .clip(shape)
                        .background(Color.White)
                        .border(2.5.dp, Ink, shape),
                ) {
                    portrait?.let {
                        androidx.compose.foundation.Image(
                            it,
                            contentDescription = null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
                Column(Modifier.padding(start = 10.dp, end = 8.dp)) {
                    OutlinedNumber(cut.combo.toString(), 34, Color.White)
                    Text("COMBO!", color = Ink, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                }
            }
        }
    }
}

/** Festejo al terminar sin fallos: "FULL COMBO!" o "ALL PERFECT!" con rebote y ráfagas. */
@Composable
private fun BoxScope.CelebrationOverlay(result: GameResult) {
    val pop = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.matchParentSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        LaunchedEffect(Unit) {
            pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.4f, stiffness = 300f))
        }
        LaunchedEffect(Unit) {
            // Ráfagas de estrellitas y púas por la pantalla.
            repeat(8) {
                com.bocchifan.app.ui.components.TapFx.spawn(
                    androidx.compose.ui.geometry.Offset(w * (0.15f + 0.7f * kotlin.random.Random.nextFloat()), h * (0.25f + 0.5f * kotlin.random.Random.nextFloat())),
                    big = true,
                )
                kotlinx.coroutines.delay(220)
            }
        }
        Box(
            Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    scaleX = 0.4f + 0.6f * pop.value
                    scaleY = 0.4f + 0.6f * pop.value
                    rotationZ = -6f
                },
            ) {
                OutlinedNumber(if (result.allPerfect) "ALL PERFECT!" else "FULL COMBO!", 54, if (result.allPerfect) NijikaYellow else BocchiPink)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.game_celebration),
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun LifeBar(life: Float, modifier: Modifier) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .height(16.dp)
            .clip(shape)
            .background(Ink.copy(alpha = 0.8f))
            .border(2.dp, Color.White, shape),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(life / 100f)
                .background(
                    Brush.horizontalGradient(
                        if (life > 30f) listOf(Color(0xFF3FB27F), Color(0xFF9BE15D)) else listOf(KitaRed, BocchiPinkDeep),
                    ),
                ),
        )
    }
}

@Composable
private fun BoxScope.Dim(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .matchParentSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Pantalla de carga: uno de los GIFs de `contenido/imagenes/carga` al azar, enmarcado como sticker,
 * sobre un fondo del mismo color que el GIF con notas musicales flotando.
 */
@Composable
private fun BoxScope.LoadingOverlay(title: String, progress: Float) {
    val context = LocalContext.current
    val gif = remember {
        context.assets.list("imagenes/carga").orEmpty()
            .filter { it.substringAfterLast('.').lowercase() in setOf("gif", "webp", "png", "jpg") }
            .randomOrNull()
            ?.let { "imagenes/carga/$it" }
    }
    val background by if (gif != null) rememberEdgeColor(gif, Paper) else remember { mutableStateOf(Paper) }
    val text = if (background.luminance() > 0.5f) Ink else Color.White

    Box(
        Modifier
            .matchParentSize()
            .background(background)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
        contentAlignment = Alignment.Center,
    ) {
        FloatingNotes(Modifier.matchParentSize(), darken(background).copy(alpha = 0.45f))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(24.dp)) {
            if (gif != null) {
                val bob by rememberInfiniteTransition(label = "gifBob").animateFloat(
                    initialValue = -4f,
                    targetValue = 4f,
                    animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                    label = "bob",
                )
                StickerCard(
                    color = Color.White,
                    rotation = -3f,
                    modifier = Modifier.graphicsLayer { translationY = bob * density },
                ) {
                    AnimatedAssetImage(
                        gif,
                        crop = false,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(width = 300.dp, height = 210.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(background),
                    )
                }
            } else {
                MangoBox(Modifier.graphicsLayer { scaleX = 0.8f; scaleY = 0.8f })
            }
            Spacer(Modifier.width(32.dp))
            Column(Modifier.widthIn(max = 320.dp)) {
                Text(title, color = text, style = MaterialTheme.typography.titleLarge, maxLines = 2)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.game_loading), color = BocchiPinkDeep, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(12.dp))
                val shape = RoundedCornerShape(50)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(shape)
                        .background(Color.White)
                        .border(2.dp, Ink, shape),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                            .background(BocchiPinkDeep),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.game_loading_hint), color = text.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Notas musicales que suben despacio balanceándose (animación de fondo de la carga). */
@Composable
private fun FloatingNotes(modifier: Modifier, color: Color) {
    val t by rememberInfiniteTransition(label = "notes").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "t",
    )
    val notes = remember {
        val r = kotlin.random.Random(3)
        List(16) { Triple(r.nextFloat(), r.nextFloat(), 0.7f + r.nextFloat() * 0.8f) }
    }
    Canvas(modifier) {
        notes.forEachIndexed { i, (x, phase, scale) ->
            val p = (phase + t * (1 + i % 2)) % 1f
            val cx = size.width * x + kotlin.math.sin(p * 12.6f) * 16.dp.toPx()
            val cy = size.height * (1.1f - p * 1.2f)
            val s = 10.dp.toPx() * scale
            val a = kotlin.math.sin(p * Math.PI.toFloat()) // aparece y desaparece
            val c = color.copy(alpha = color.alpha * a)
            // Cabeza, plica y bandera de una corchea.
            drawOval(c, androidx.compose.ui.geometry.Offset(cx - s, cy - s * 0.7f), androidx.compose.ui.geometry.Size(s * 2, s * 1.4f))
            drawLine(c, androidx.compose.ui.geometry.Offset(cx + s * 0.9f, cy), androidx.compose.ui.geometry.Offset(cx + s * 0.9f, cy - s * 3.2f), s * 0.35f)
            drawLine(c, androidx.compose.ui.geometry.Offset(cx + s * 0.9f, cy - s * 3.2f), androidx.compose.ui.geometry.Offset(cx + s * 2f, cy - s * 2.4f), s * 0.35f)
        }
    }
}

@Composable
private fun OverlayButton(text: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    StickerCard(color = color, shadow = 4.dp, showTape = false, onClick = onClick, modifier = modifier) {
        Text(
            text,
            color = Ink,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun BoxScope.PauseOverlay(onResume: () -> Unit, onRestart: () -> Unit, onQuit: () -> Unit) {
    Dim {
        StickerCard(color = Color.White, modifier = Modifier.width(320.dp)) {
            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.game_paused), style = MaterialTheme.typography.headlineMedium, color = Ink)
                Spacer(Modifier.height(16.dp))
                OverlayButton(stringResource(R.string.game_resume), BocchiPink, onResume, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OverlayButton(stringResource(R.string.game_restart), NijikaYellow, onRestart, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OverlayButton(stringResource(R.string.game_quit), Color.White, onQuit, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun BoxScope.ErrorOverlay(onExit: () -> Unit) {
    Dim {
        StickerCard(color = Color.White, modifier = Modifier.width(360.dp)) {
            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.game_error), style = MaterialTheme.typography.titleLarge, color = Ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                OverlayButton(stringResource(R.string.game_quit), BocchiPink, onExit, Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * GIFs al perder: uno al azar, sin repetir el anterior. Los de Bocchi (o la banda) están en
 * `contenido/imagenes/derrota`; los de las demás, en una carpeta con su nombre.
 */
internal object DefeatGifs {
    private const val DIR = "imagenes/derrota"
    private var last: String? = null

    fun pick(context: android.content.Context, member: FavoriteMember = FavoriteMember.Band): String? {
        val own = member != FavoriteMember.Band && member != FavoriteMember.Bocchi
        val dir = if (own) "$DIR/${member.id}" else DIR
        val all = context.assets.list(dir).orEmpty()
            // Solo los archivos sueltos: las subcarpetas son de otras integrantes.
            .filter { '/' !in it && it.substringAfterLast('.').lowercase() in setOf("gif", "webp", "png", "jpg", "jpeg") }
            .map { "$dir/$it" }
        return all.filter { it != last }.ifEmpty { all }.randomOrNull()?.also { last = it }
    }

    /** Lo que se dice de cada una al perder, según su carácter. */
    fun hint(member: FavoriteMember): Int = when (member) {
        FavoriteMember.Band, FavoriteMember.Bocchi -> R.string.game_failed_hint
        FavoriteMember.Nijika -> R.string.game_failed_nijika
        FavoriteMember.Ryo -> R.string.game_failed_ryo
        FavoriteMember.Kita -> R.string.game_failed_kita
    }
}

/** Pantalla de resultados: rango, puntuación, combo y conteo de juicios. */
@Composable
fun BoxScope.ResultsOverlay(
    title: String,
    difficulty: Difficulty,
    result: GameResult,
    newRecord: Boolean,
    onRetry: () -> Unit,
    onExit: () -> Unit,
    speed: Int = GameSettings.speed.value,
    extras: ResultExtras = ResultExtras(),
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val defeatGif = remember(result) { if (result.failed) DefeatGifs.pick(context, Palette.member) else null }
    // Capa donde se "graba" la parte del resultado que se comparte como imagen.
    val shareLayer = androidx.compose.ui.graphics.rememberGraphicsLayer()
    Dim {
        // Compacta para que quepa en la altura de un teléfono en horizontal (~360 dp),
        // y con desplazamiento por si la pantalla es aún más baja.
        StickerCard(
            color = Color.White,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(
                Modifier
                    .drawWithContent {
                        shareLayer.record {
                            drawRect(Color.White) // fondo blanco en la imagen compartida
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(shareLayer)
                    }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Rango.
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(150.dp)) {
                    Text(
                        stringResource(if (result.failed) R.string.game_failed else R.string.game_clear),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (result.failed) KitaRed else BocchiPinkDeep,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .size(if (defeatGif != null) 112.dp else 92.dp)
                            .clip(CircleShape)
                            .background(if (result.failed) Color(0xFFDDD8E8) else BocchiPink)
                            .border(4.dp, Ink, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (defeatGif != null) {
                            // Un poco hacia dentro, para que el borde de tinta quede por fuera del GIF.
                            AnimatedAssetImage(defeatGif, Modifier.matchParentSize().padding(3.dp).clip(CircleShape), crop = true)
                        } else {
                            OutlinedNumber(if (result.failed) "—" else result.rank.label, 44, Color.White)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val badge = when {
                        result.allPerfect -> "ALL PERFECT"
                        result.fullCombo -> "FULL COMBO"
                        else -> null
                    }
                    badge?.let {
                        Text(
                            it,
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Brush.horizontalGradient(listOf(BocchiPinkDeep, Color(0xFF8E6FE0))))
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                    if (newRecord) {
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.game_new_record), color = KitaRed, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                    if (result.failed) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(DefeatGifs.hint(Palette.member)),
                            color = InkSoft,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    // Dificultad y velocidad de notas con las que se jugó.
                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                    androidx.compose.foundation.layout.FlowRow(
                        Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            stringResource(difficulty.label).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(difficulty.color)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                        Text(
                            stringResource(R.string.game_speed, speed).uppercase(),
                            color = Ink,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(NijikaYellow)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                        extras.tags.forEach { SmallTag(stringResource(it), Ink) }
                        if (extras.dailyStreak > 0) SmallTag(stringResource(R.string.daily_streak, extras.dailyStreak), KitaRed)
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(numberFormat.format(result.score), fontSize = 30.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, color = Ink)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "%.1f%%".format(result.accuracy * 100) + " · " + stringResource(R.string.game_max_combo) + " " + result.maxCombo,
                            color = InkSoft,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    // Juicios en una sola fila.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Judgment.entries.forEach { j ->
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(j.color.copy(alpha = 0.18f))
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    j.label,
                                    color = if (j == Judgment.Perfect) BocchiPinkDeep else darken(j.color),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                )
                                Text("${result.counts[j] ?: 0}", color = Ink, fontWeight = FontWeight.Black, fontSize = 16.sp)
                            }
                        }
                    }
                }
            }
            extras.sync?.let { SyncRow(it) }
            // Botones (fuera de la imagen que se comparte).
            Row(
                Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OverlayButton(stringResource(R.string.game_restart), NijikaYellow, onRetry, Modifier.weight(1f))
                OverlayButton(stringResource(R.string.game_share), Color(0xFFC9E6FF), {
                    scope.launch {
                        val bitmap = shareLayer.toImageBitmap().asAndroidBitmap()
                        shareResultImage(
                            context,
                            bitmap,
                            context.getString(R.string.share_text, numberFormat.format(result.score), if (result.failed) "—" else result.rank.label, title),
                            context.getString(R.string.share_chooser),
                        )
                    }
                }, Modifier.weight(1f))
                OverlayButton(stringResource(R.string.game_choose_song), BocchiPink, onExit, Modifier.weight(1f))
            }
            }
        }
    }
}

/** "Sueles tocar 30 ms tarde" con un botón para corregirlo (o el aviso de que ya se corrigió). */
@Composable
private fun SyncRow(info: SyncInfo) {
    var applied by remember(info) { mutableStateOf(info.applied) }
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(if (info.deltaMs > 0) R.string.sync_late else R.string.sync_early, abs(info.deltaMs)),
            color = InkSoft,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
        if (applied) {
            Text("✓ " + stringResource(R.string.sync_fixed), color = Color(0xFF2C8A60), fontWeight = FontWeight.Black, fontSize = 13.sp)
        } else {
            Text(
                stringResource(R.string.sync_fix),
                color = Ink,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(NijikaYellow)
                    .border(2.dp, Ink, RoundedCornerShape(50))
                    .bocchiClickable {
                        GameSettings.setOffset(GameSettings.offsetMs.value + info.deltaMs)
                        applied = true
                    }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

/** Guarda la captura del resultado y abre el menú de compartir (WhatsApp, Instagram…). */
private fun shareResultImage(context: Context, bitmap: android.graphics.Bitmap, text: String, chooserTitle: String) {
    runCatching {
        val dir = java.io.File(context.cacheDir, "compartir").apply { mkdirs() }
        val file = java.io.File(dir, "bocchi_fan_resultado.png")
        file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val send = android.content.Intent(android.content.Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(android.content.Intent.EXTRA_STREAM, uri)
            .putExtra(android.content.Intent.EXTRA_TEXT, text)
            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(
            android.content.Intent.createChooser(send, chooserTitle).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.onFailure { Log.e("GameScreen", "No se pudo compartir", it) }
}

private fun darken(c: Color) = Color(c.red * 0.7f, c.green * 0.7f, c.blue * 0.7f)

/** Gira la pantalla a horizontal y oculta las barras del sistema mientras se juega. */
@Composable
private fun LandscapeImmersive() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val activity = view.context.findActivity()
        val window = activity?.window
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = previous ?: ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
