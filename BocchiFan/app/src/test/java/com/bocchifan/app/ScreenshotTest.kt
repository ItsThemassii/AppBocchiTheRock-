package com.bocchifan.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.bocchifan.app.data.Achievement
import com.bocchifan.app.data.GameMods
import com.bocchifan.app.data.GameOptions
import com.bocchifan.app.data.NoteStyle
import com.bocchifan.app.data.Practice
import com.bocchifan.app.game.AchievementToasts
import com.bocchifan.app.game.BocchiMood
import com.bocchifan.app.game.ResultExtras
import com.bocchifan.app.game.SyncInfo
import com.bocchifan.app.ui.theme.FavoriteMember
import com.bocchifan.app.ui.theme.Palette
import com.bocchifan.app.game.Chart
import com.bocchifan.app.game.Difficulty
import com.bocchifan.app.game.GameEngine
import com.bocchifan.app.game.GameResult
import com.bocchifan.app.game.GameView
import com.bocchifan.app.game.Hud
import com.bocchifan.app.game.HudState
import com.bocchifan.app.game.Judgment
import com.bocchifan.app.game.LANES
import com.bocchifan.app.game.Note
import com.bocchifan.app.game.Rank
import com.bocchifan.app.game.ResultsOverlay
import com.bocchifan.app.ui.songs.SongSelectScreen
import com.bocchifan.app.ui.theme.BocchiPinkDeep
import com.bocchifan.app.ui.theme.StageDark
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.bocchifan.app.ui.characters.CharacterDetailScreen
import com.bocchifan.app.ui.characters.CharactersScreen
import com.bocchifan.app.ui.menu.MenuScreen
import com.bocchifan.app.ui.placeholder.ComingSoonScreen
import com.bocchifan.app.ui.settings.SettingsScreen
import com.bocchifan.app.ui.theme.BocchiTheme
import com.bocchifan.app.ui.theme.NijikaYellow
import com.bocchifan.app.ui.title.TitleScreen
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Capturas de cada pantalla sin emulador.
 * Ejecutar: ./gradlew recordRoborazziDebug  → imágenes en app/screenshots/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "es-w360dp-h780dp-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private fun shot(name: String, content: @Composable () -> Unit) {
        // Reloj manual: las animaciones infinitas no dejan que la UI quede "quieta" por sí sola.
        compose.mainClock.autoAdvance = false
        compose.setContent { BocchiTheme { content() } }
        compose.mainClock.advanceTimeBy(1600)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test
    fun title() = shot("01_title") { TitleScreen(onStart = {}) }

    @Test
    fun menu() = shot("02_menu") { MenuScreen(onNavigate = {}) }

    @Test
    fun comingSoon() = shot("03_coming_soon") {
        ComingSoonScreen(title = "Personajes", accent = NijikaYellow, phase = "Fase 2", onBack = {})
    }

    @Test
    fun settings() = shot("04_settings") { SettingsScreen(onBack = {}) }

    @Test
    @Config(qualifiers = "+h1900dp")
    fun characters() = shot("06_characters") { CharactersScreen(onBack = {}, onOpen = {}) }

    @Test
    fun characterBocchi() = shot("07_character_bocchi") { CharacterDetailScreen(id = "bocchi", onBack = {}) }

    @Test
    fun characterKikuri() = shot("08_character_kikuri") { CharacterDetailScreen(id = "kikuri", onBack = {}) }

    private fun darkShot(name: String, content: @Composable () -> Unit) {
        com.bocchifan.app.ui.theme.Palette.setMode(com.bocchifan.app.ui.theme.ThemeMode.Dark)
        try {
            shot(name, content)
        } finally {
            com.bocchifan.app.ui.theme.Palette.setMode(com.bocchifan.app.ui.theme.ThemeMode.Light)
        }
    }

    @Test
    @Config(qualifiers = "+h1300dp")
    fun scores() = shot("16_scores") { com.bocchifan.app.ui.songs.ScoresScreen(onBack = {}) }

    @Test
    @Config(qualifiers = "+h1700dp")
    fun settingsKeyboard() {
        com.bocchifan.app.data.GameSettings.setKeyboardMode(true)
        try {
            shot("17_settings_keyboard") { SettingsScreen(onBack = {}) }
        } finally {
            com.bocchifan.app.data.GameSettings.setKeyboardMode(false)
        }
    }

    @Test
    fun menuDark() = darkShot("13_menu_dark") { MenuScreen(onNavigate = {}) }

    @Test
    @Config(qualifiers = "+h1900dp")
    fun charactersDark() = darkShot("14_characters_dark") { CharactersScreen(onBack = {}, onOpen = {}) }

    @Test
    @Config(qualifiers = "+h1400dp")
    fun settingsDark() = darkShot("15_settings_dark") { SettingsScreen(onBack = {}) }

    @Test
    fun songSelect() = shot("10_song_select") {
        SongSelectScreen(title = "Jugar", accent = BocchiPinkDeep, onBack = {}, onPlay = { _, _ -> })
    }

    /** Partida simulada en un instante fijo: notas, nota larga sostenida, destellos y marcador. */
    @Test
    @Config(qualifiers = "es-w860dp-h400dp-xxhdpi")
    fun gameplay() = shot("11_gameplay") {
        val notes = buildList {
            for (i in 0 until 40) add(Note(1000 + i * 260, (i * 3) % LANES, if (i % 9 == 4) 1000 + i * 260 + 900 else null))
        }
        val chart = Chart(notes, 20_000)
        val engine = remember { GameEngine(chart) }
        val pressed = remember { IntArray(LANES) }
        val now = 3900
        val hud = remember { HudState() }
        remember {
            notes.filter { it.timeMs <= now - 60 }.forEach { engine.press(it.lane, it.timeMs + 20) }
            // Sostener la nota larga en curso.
            notes.firstOrNull { it.endMs != null && it.timeMs <= now && it.endMs!! > now }?.let { pressed[it.lane] = 1 }
            engine.update(now)
            hud.update(engine, now, chart.durationMs)
            hud.cutIn = com.bocchifan.app.game.CutIn("bocchi", 50, now - 700)
            0
        }
        val hits = remember { engine.events.map { it.copy(atMs = now - 120) }.takeLast(3) }
        Box(Modifier.fillMaxSize()) {
            GameView(chart, engine, pressed, hits, { now }, approachMs = 1400, modifier = Modifier.fillMaxSize())
            Hud("Guitar, Loneliness and Blue Planet", Difficulty.Hard, hud, { now - 100 }, onPause = {})
        }
    }

    /** Captura para la documentación: partida sin arte del anime (sin cut-in ni fondo). */
    @Test
    @Config(qualifiers = "es-w860dp-h400dp-xxhdpi")
    fun gameplayDocs() = shot("docs_gameplay") {
        val notes = buildList {
            for (i in 0 until 40) add(Note(1000 + i * 260, (i * 3) % LANES, if (i % 9 == 4) 1000 + i * 260 + 900 else null))
        }
        val chart = Chart(notes, 20_000)
        val engine = remember { GameEngine(chart) }
        val now = 3900
        val hud = remember {
            HudState().also { h ->
                notes.filter { it.timeMs <= now - 200 }.forEach { engine.press(it.lane, it.timeMs + 20) }
                engine.update(now - 200)
                h.update(engine, now, chart.durationMs)
            }
        }
        Box(Modifier.fillMaxSize()) {
            GameView(chart, engine, IntArray(LANES), emptyList(), { now }, approachMs = 1400, modifier = Modifier.fillMaxSize())
            Hud("Bocchi Fan", Difficulty.Hard, hud, { now }, onPause = {})
        }
    }

    @Test
    @Config(qualifiers = "es-w860dp-h400dp-xxhdpi")
    fun results() = shot("12_results") {
        val result = GameResult(
            score = 912_345,
            accuracy = 0.912f,
            rank = Rank.A,
            maxCombo = 214,
            counts = mapOf(Judgment.Perfect to 401, Judgment.Great to 120, Judgment.Good to 20, Judgment.Bad to 6, Judgment.Miss to 9),
            failed = false,
        )
        Box(Modifier.fillMaxSize().background(StageDark)) {
            ResultsOverlay("Seishun Complex", Difficulty.Expert, result, newRecord = true, onRetry = {}, onExit = {})
        }
    }

    @Test
    @Config(qualifiers = "+en")
    fun characterNijikaEnglish() = shot("09_character_nijika_en") { CharacterDetailScreen(id = "nijika", onBack = {}) }

    @Test
    @Config(qualifiers = "+en")
    fun menuEnglish() = shot("05_menu_en") { MenuScreen(onNavigate = {}) }

    @Test
    @Config(qualifiers = "+h2200dp")
    fun settingsPad() {
        com.bocchifan.app.data.GameSettings.setPadMode(true)
        try {
            shot("18_settings_pad") { SettingsScreen(onBack = {}) }
        } finally {
            com.bocchifan.app.data.GameSettings.setPadMode(false)
        }
    }

    @Test
    @Config(qualifiers = "+h1200dp")
    fun updateStates() {
        val release = com.bocchifan.app.data.AppUpdater.Release("1.2.1", "", "", 227_600_000)
        val states = listOf(
            com.bocchifan.app.data.AppUpdater.State.Idle,
            com.bocchifan.app.data.AppUpdater.State.Available(release),
            com.bocchifan.app.data.AppUpdater.State.Downloading(release, 0.42f),
            com.bocchifan.app.data.AppUpdater.State.UpToDate,
            com.bocchifan.app.data.AppUpdater.State.Failed(com.bocchifan.app.data.AppUpdater.Failure.Network),
        )
        shot("23_update_states") {
            androidx.compose.foundation.layout.Column(
                Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFFFFF6EE)).padding(16.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp),
            ) {
                states.forEach { s ->
                    com.bocchifan.app.ui.components.StickerCard(color = androidx.compose.ui.graphics.Color.White, showTape = false) {
                        com.bocchifan.app.ui.update.UpdatePanelContent(s, Modifier.padding(14.dp))
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "es-w860dp-h400dp-xxhdpi")
    fun resultsFailed() = failedShot("24_results_failed")

    @Test
    @Config(qualifiers = "es-w640dp-h360dp-xxhdpi")
    fun resultsFailedNijika() = failedAs(FavoriteMember.Nijika, "36_failed_nijika")

    @Test
    @Config(qualifiers = "ja-w640dp-h360dp-xxhdpi")
    fun resultsFailedRyo() = failedAs(FavoriteMember.Ryo, "37_failed_ryo")

    @Test
    @Config(qualifiers = "en-w640dp-h360dp-xxhdpi")
    fun resultsFailedKita() = failedAs(FavoriteMember.Kita, "38_failed_kita")

    private fun failedAs(member: FavoriteMember, name: String) {
        Palette.setMember(member)
        try { failedShot(name) } finally { Palette.setMember(FavoriteMember.Band) }
    }

    private fun failedShot(name: String) {
        val result = GameResult(
            score = 72_345, accuracy = 0.4f, rank = Rank.D, maxCombo = 31,
            counts = mapOf(Judgment.Perfect to 40, Judgment.Great to 12, Judgment.Good to 9, Judgment.Bad to 8, Judgment.Miss to 22),
            failed = true,
        )
        compose.mainClock.autoAdvance = false
        compose.setContent {
            BocchiTheme {
                Box(Modifier.fillMaxSize().background(StageDark)) {
                    ResultsOverlay("Seishun Complex", Difficulty.Hard, result, newRecord = false, onRetry = {}, onExit = {})
                }
            }
        }
        // El GIF se carga en segundo plano: se le da tiempo antes de la captura.
        repeat(10) { Thread.sleep(100); compose.mainClock.advanceTimeBy(100) }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test
    @Config(qualifiers = "+ja")
    fun menuJapanese() = shot("19_menu_ja") { MenuScreen(onNavigate = {}) }

    @Test
    @Config(qualifiers = "+ja")
    fun characterBocchiJapanese() = shot("20_character_bocchi_ja") { CharacterDetailScreen(id = "bocchi", onBack = {}) }

    @Test
    @Config(qualifiers = "ja-w360dp-h1700dp-xxhdpi")
    fun settingsJapanese() = shot("21_settings_ja") { SettingsScreen(onBack = {}) }

    @Test
    @Config(qualifiers = "ja-w860dp-h400dp-xxhdpi")
    fun resultsJapanese() = shot("22_results_ja") {
        val result = GameResult(
            score = 987_654,
            accuracy = 0.97f,
            rank = Rank.S,
            maxCombo = 512,
            counts = mapOf(Judgment.Perfect to 480, Judgment.Great to 40, Judgment.Good to 3, Judgment.Bad to 0, Judgment.Miss to 2),
            failed = false,
        )
        Box(Modifier.fillMaxSize().background(StageDark)) {
            ResultsOverlay("ギターと孤独と蒼い惑星", Difficulty.Hard, result, newRecord = false, onRetry = {}, onExit = {})
        }
    }

    // ---------------------------------------------------------------- 1.3.0

    private fun play(name: String, mood: BocchiMood, style: NoteStyle, feverOn: Boolean, tags: List<Int> = emptyList(), cutIn: Boolean = false) {
        val notes = List(60) { Note(1000 + it * 260, (it * 3) % LANES, if (it % 9 == 4) 1900 + it * 260 else null) }
        val chart = Chart(notes, 20_000)
        val engine = GameEngine(chart)
        val now = 13_400
        notes.filter { it.timeMs <= now - 60 }.forEach { engine.press(it.lane, it.timeMs + 10) }
        if (feverOn) engine.activateFever(now - 2500)
        val hud = HudState()
        hud.update(engine, now, chart.durationMs)
        hud.mood = mood
        hud.cutIn = if (cutIn) com.bocchifan.app.game.CutIn("bocchi", 50, now - 700) else null
        compose.mainClock.autoAdvance = false
        compose.setContent {
            BocchiTheme {
                Box(Modifier.fillMaxSize().background(StageDark)) {
                    GameView(chart, engine, IntArray(LANES), emptyList(), { now }, approachMs = 1400, modifier = Modifier.fillMaxSize(), noteStyle = style)
                    Hud("Seishun Complex", Difficulty.Hard, hud, { now }, onPause = {}, tags = tags)
                }
            }
        }
        repeat(8) { Thread.sleep(60); compose.mainClock.advanceTimeBy(200) }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test
    @Config(qualifiers = "es-w640dp-h360dp-xxhdpi")
    fun playFever() = play("25_fever", BocchiMood.Happy, NoteStyle.Star, feverOn = true, cutIn = true)

    @Test
    @Config(qualifiers = "es-w640dp-h360dp-xxhdpi")
    fun playPicks() = play("26_picks", BocchiMood.Nervous, NoteStyle.Pick, feverOn = false, tags = listOf(R.string.practice_title, R.string.mod_mirror))

    @Test
    @Config(qualifiers = "es-w860dp-h400dp-xxhdpi")
    fun playCubes() = play("27_cubes_melting", BocchiMood.Melting, NoteStyle.Cube, feverOn = false)

    private fun playAs(member: FavoriteMember, name: String, mood: BocchiMood) {
        Palette.setMember(member)
        try { play(name, mood, NoteStyle.Cube, feverOn = false) } finally { Palette.setMember(FavoriteMember.Band) }
    }

    @Test
    @Config(qualifiers = "es-w640dp-h360dp-xxhdpi")
    fun playNijika() = playAs(FavoriteMember.Nijika, "33_live_nijika", BocchiMood.Melting)

    @Test
    @Config(qualifiers = "es-w640dp-h360dp-xxhdpi")
    fun playRyo() = playAs(FavoriteMember.Ryo, "34_live_ryo", BocchiMood.Normal)

    @Test
    @Config(qualifiers = "es-w640dp-h360dp-xxhdpi")
    fun playKita() = playAs(FavoriteMember.Kita, "35_live_kita", BocchiMood.Happy)

    @Test
    fun achievementsScreen() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("achievements", 0).edit()
            .putStringSet("unlocked", setOf("FirstLive", "FullCombo", "Combo100", "Fails10", "Fever")).commit()
        shot("28_achievements") { com.bocchifan.app.ui.achievements.AchievementsScreen(onBack = {}) }
    }

    @Test
    @Config(qualifiers = "+h1300dp")
    fun playOptions() {
        GameOptions.setMods(GameMods(mirror = true, suddenDeath = true))
        GameOptions.setPractice(Practice(0.75f, 2))
        try {
            shot("29_play_options") {
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.White).padding(16.dp)) {
                    com.bocchifan.app.ui.songs.OptionsBody()
                }
            }
        } finally {
            GameOptions.setMods(GameMods())
            GameOptions.setPractice(null)
        }
    }

    @Test
    @Config(qualifiers = "+h1500dp")
    fun memberNijika() {
        Palette.setMember(FavoriteMember.Nijika)
        try { shot("30_menu_nijika") { MenuScreen(onNavigate = {}) } } finally { Palette.setMember(FavoriteMember.Band) }
    }

    @Test
    @Config(qualifiers = "+h2600dp")
    fun settingsRyo() {
        Palette.setMember(FavoriteMember.Ryo)
        try { shot("31_settings_ryo") { SettingsScreen(onBack = {}) } } finally { Palette.setMember(FavoriteMember.Band) }
    }

    @Test
    @Config(qualifiers = "es-w640dp-h360dp-xxhdpi")
    fun resultsExtras() = shot("32_results_extras") {
        val result = GameResult(
            score = 1_112_345, accuracy = 0.96f, rank = Rank.S, maxCombo = 214,
            counts = mapOf(Judgment.Perfect to 401, Judgment.Great to 120, Judgment.Good to 20, Judgment.Bad to 0, Judgment.Miss to 1),
            failed = false,
        )
        val extras = ResultExtras(listOf(R.string.mod_mirror), 3, SyncInfo(34, false), listOf(Achievement.Mirror))
        Box(Modifier.fillMaxSize().background(StageDark)) {
            ResultsOverlay("Seishun Complex", Difficulty.Expert, result, newRecord = true, onRetry = {}, onExit = {}, extras = extras)
            AchievementToasts(extras.achievements)
        }
    }
}
