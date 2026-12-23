package com.bocchifan.app.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SportsEsports
import com.bocchifan.app.data.GameSettings
import kotlin.math.roundToInt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.bocchifan.app.ui.components.bocchiClickable
import com.bocchifan.app.game.LaneColors
import com.bocchifan.app.game.drawNoteShape
import com.bocchifan.app.R
import com.bocchifan.app.data.GameOptions
import com.bocchifan.app.data.NoteStyle
import com.bocchifan.app.ui.components.OptionChip
import com.bocchifan.app.ui.theme.FavoriteMember
import com.bocchifan.app.audio.MusicPlayer
import com.bocchifan.app.ui.components.ScreenTopBar
import com.bocchifan.app.ui.components.StickerCard
import com.bocchifan.app.ui.components.UiSounds
import com.bocchifan.app.ui.components.UiSound
import com.bocchifan.app.ui.components.BocchiSwitch
import com.bocchifan.app.ui.components.MadeByMassi
import com.bocchifan.app.ui.theme.Palette
import com.bocchifan.app.ui.theme.ThemeMode
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.ui.unit.sp
import com.bocchifan.app.ui.components.SystemBarsAppearance
import com.bocchifan.app.ui.components.notebookPaper
import com.bocchifan.app.ui.theme.BocchiPink
import com.bocchifan.app.ui.theme.BocchiPinkDeep
import com.bocchifan.app.ui.theme.Ink
import com.bocchifan.app.ui.theme.InkSoft
import com.bocchifan.app.ui.theme.KitaRed

/** Idiomas que ofrece la app. Una etiqueta vacía significa "seguir al sistema". */
private enum class AppLanguage(val tag: String) { System(""), Spanish("es"), English("en"), Japanese("ja") }

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    SystemBarsAppearance(lightBackground = com.bocchifan.app.ui.theme.PaperIsLight)

    // Al cambiar el idioma la pantalla se vuelve a crear, así que basta con leerlo una vez.
    val current = remember {
        val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        AppLanguage.entries.firstOrNull { it.tag.isNotEmpty() && tags.startsWith(it.tag) } ?: AppLanguage.System
    }

    Column(
        Modifier
            .fillMaxSize()
            .notebookPaper()
            .systemBarsPadding(),
    ) {
        ScreenTopBar(title = stringResource(R.string.menu_settings), accent = KitaRed, onBack = onBack)
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Section(Icons.Rounded.DarkMode, stringResource(R.string.settings_theme)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            ThemeMode.Light -> stringResource(R.string.theme_light)
                            ThemeMode.Dark -> stringResource(R.string.theme_dark)
                            ThemeMode.System -> stringResource(R.string.lang_system)
                        }
                        OptionChip(
                            label = label,
                            selected = Palette.mode == mode,
                            modifier = Modifier.weight(1f),
                            onClick = { Palette.setMode(mode) },
                        )
                    }
                }
            }

            Section(Icons.Rounded.Favorite, stringResource(R.string.settings_member)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FavoriteMember.entries.forEach { m -> MemberChip(m, Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.settings_member_hint), style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }

            Section(Icons.Rounded.Language, stringResource(R.string.settings_language)) {
                // 2 × 2: con cuatro idiomas en una sola fila los nombres no caben.
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppLanguage.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { language ->
                        val label = when (language) {
                            AppLanguage.System -> stringResource(R.string.lang_system)
                            AppLanguage.Spanish -> stringResource(R.string.lang_es)
                            AppLanguage.English -> stringResource(R.string.lang_en)
                            AppLanguage.Japanese -> stringResource(R.string.lang_ja)
                        }
                        OptionChip(
                            label = label,
                            selected = language == current,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (language != current) {
                                    val locales = if (language.tag.isEmpty()) {
                                        LocaleListCompat.getEmptyLocaleList()
                                    } else {
                                        LocaleListCompat.forLanguageTags(language.tag)
                                    }
                                    AppCompatDelegate.setApplicationLocales(locales)
                                }
                            },
                        )
                    }
                }
                }
                }
            }

            Section(Icons.Rounded.MusicNote, stringResource(R.string.settings_music)) {
                MusicSettings()
            }

            Section(Icons.Rounded.SportsEsports, stringResource(R.string.settings_game)) {
                GameSettingsSection()
            }

            Section(Icons.Rounded.Info, stringResource(R.string.settings_about)) {
                Text(
                    stringResource(R.string.settings_about_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                )
                Spacer(Modifier.height(12.dp))
                MadeByMassi(textColor = Ink, textSize = 15.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.settings_version, appVersion()),
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSoft,
                )
                Spacer(Modifier.height(12.dp))
                com.bocchifan.app.ui.update.UpdatePanel(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Section(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    StickerCard(color = Color.White, showTape = true, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, color = Ink)
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun MusicSettings() {
    val uiSounds by UiSounds.enabled
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.settings_ui_sounds),
            style = MaterialTheme.typography.bodyLarge,
            color = Ink,
            modifier = Modifier.weight(1f),
        )
        BocchiSwitch(checked = uiSounds, onCheckedChange = UiSounds::setEnabled)
    }
    Spacer(Modifier.height(10.dp))
    if (!MusicPlayer.hasTracks) {
        Text(
            stringResource(R.string.settings_music_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = InkSoft,
        )
        return
    }
    val enabled by MusicPlayer.enabled
    val volume by MusicPlayer.volume
    val sliderColors = SliderDefaults.colors(
        thumbColor = BocchiPinkDeep,
        activeTrackColor = BocchiPinkDeep,
        inactiveTrackColor = BocchiPink.copy(alpha = 0.4f),
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.settings_music_enabled),
            style = MaterialTheme.typography.bodyLarge,
            color = Ink,
            modifier = Modifier.weight(1f),
        )
        BocchiSwitch(checked = enabled, onCheckedChange = MusicPlayer::setEnabled)
    }
    Spacer(Modifier.height(10.dp))
    Text(stringResource(R.string.settings_music_volume), style = MaterialTheme.typography.labelLarge, color = InkSoft)
    Slider(
        value = volume,
        onValueChange = MusicPlayer::setVolume,
        onValueChangeFinished = { UiSounds.play(UiSound.Tap) },
        enabled = enabled,
        colors = sliderColors,
    )
}

/** Retrato de una integrante para elegirla como favorita (o las cuatro). */
@Composable
private fun MemberChip(member: FavoriteMember, modifier: Modifier) {
    val selected = Palette.member == member
    val portrait by com.bocchifan.app.ui.components.rememberAssetImage("personajes/${member.id ?: "-"}")
    Column(
        modifier.bocchiClickable { Palette.setMember(member) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(54.dp)
                .background(member.main, CircleShape)
                .clip(CircleShape)
                .border(if (selected) 5.dp else 2.dp, if (selected) member.deep else Ink, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val image = portrait
            if (image != null) {
                androidx.compose.foundation.Image(
                    image,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.matchParentSize().padding(if (selected) 5.dp else 2.dp).clip(CircleShape),
                )
            } else {
                Text(if (member.id == null) "♪" else member.name.take(1), color = Ink, fontWeight = FontWeight.Black)
            }
        }
        Text(
            if (member.id == null) stringResource(R.string.member_band) else member.name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Black else FontWeight.Medium,
            color = Ink,
            maxLines = 1,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Chips con la forma de las notas dibujada tal como sale en el juego. */
@Composable
private fun NoteStylePicker() {
    Text(stringResource(R.string.notes_title), style = MaterialTheme.typography.labelLarge, color = InkSoft)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        NoteStyle.entries.forEachIndexed { i, style ->
            val selected = GameOptions.noteStyle.value == style
            StickerCard(
                color = if (selected) BocchiPink else Color.White,
                shadow = if (selected) 1.dp else 4.dp,
                showTape = false,
                onClick = { GameOptions.setNoteStyle(style) },
                modifier = Modifier.weight(1f),
            ) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    androidx.compose.foundation.Canvas(Modifier.size(40.dp)) {
                        drawNoteShape(style, center, size.width * 0.72f, LaneColors[listOf(4, 0, 1, 3)[i]])
                    }
                    Text(stringResource(style.label), color = Ink, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Ink, modifier = Modifier.weight(1f).padding(end = 8.dp))
        BocchiSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun GameSettingsSection() {
    NoteStylePicker()
    SwitchRow(stringResource(R.string.settings_live_bocchi), GameOptions.liveBocchi.value, GameOptions::setLiveBocchi)
    Spacer(Modifier.height(14.dp))

    val offset by GameSettings.offsetMs
    val tap by GameSettings.tapSound
    val songVolume by GameSettings.songVolume
    val sliderColors = SliderDefaults.colors(
        thumbColor = BocchiPinkDeep,
        activeTrackColor = BocchiPinkDeep,
        inactiveTrackColor = BocchiPink.copy(alpha = 0.4f),
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.settings_offset), style = MaterialTheme.typography.bodyLarge, color = Ink, modifier = Modifier.weight(1f))
        Text("${if (offset > 0) "+" else ""}$offset ms", style = MaterialTheme.typography.titleMedium, color = Ink)
    }
    Slider(
        value = offset.toFloat(),
        onValueChange = { GameSettings.setOffset((it / 10).roundToInt() * 10) },
        onValueChangeFinished = { UiSounds.play(UiSound.Tap) },
        valueRange = -300f..300f,
        colors = sliderColors,
    )
    Text(stringResource(R.string.settings_offset_hint), style = MaterialTheme.typography.bodySmall, color = InkSoft)
    Spacer(Modifier.height(8.dp))
    SwitchRow(stringResource(R.string.settings_auto_sync), GameOptions.autoSync.value, GameOptions::setAutoSync)
    Text(stringResource(R.string.settings_auto_sync_hint), style = MaterialTheme.typography.bodySmall, color = InkSoft)
    Spacer(Modifier.height(12.dp))

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.settings_tap_sound), style = MaterialTheme.typography.bodyLarge, color = Ink, modifier = Modifier.weight(1f))
        BocchiSwitch(checked = tap, onCheckedChange = GameSettings::setTapSound)
    }
    Spacer(Modifier.height(10.dp))
    Text(stringResource(R.string.settings_song_volume), style = MaterialTheme.typography.labelLarge, color = InkSoft)
    Slider(
        value = songVolume,
        onValueChange = GameSettings::setSongVolume,
        onValueChangeFinished = { UiSounds.play(UiSound.Tap) },
        colors = sliderColors,
    )

    Spacer(Modifier.height(10.dp))
    InputMappingSettings(
        title = stringResource(R.string.settings_keyboard),
        hint = stringResource(R.string.settings_keyboard_hint),
        keysTitle = stringResource(R.string.settings_keyboard_keys),
        tip = stringResource(R.string.settings_keyboard_tip),
        enabled = GameSettings.keyboardMode.value,
        onEnabled = GameSettings::setKeyboardMode,
        keys = GameSettings.laneKeys,
        laneCaption = { lane -> "${lane + 1}" },
        onKey = GameSettings::setLaneKey,
        onReset = GameSettings::resetKeys,
        captureHint = stringResource(R.string.settings_keyboard_press_hint),
    )
    Spacer(Modifier.height(14.dp))
    val frets = listOf(
        stringResource(R.string.fret_green),
        stringResource(R.string.fret_red),
        stringResource(R.string.fret_yellow),
        stringResource(R.string.fret_blue),
        stringResource(R.string.fret_orange),
    )
    InputMappingSettings(
        title = stringResource(R.string.settings_pad),
        hint = stringResource(R.string.settings_pad_hint),
        keysTitle = stringResource(R.string.settings_pad_keys),
        tip = stringResource(R.string.settings_pad_tip),
        enabled = GameSettings.padMode.value,
        onEnabled = GameSettings::setPadMode,
        keys = GameSettings.padKeys,
        laneCaption = { lane -> frets[lane] },
        onKey = GameSettings::setPadKey,
        onReset = GameSettings::resetPad,
        captureHint = stringResource(R.string.settings_pad_press_hint),
    )
}

/**
 * Activar un modo de control (teclado o mando) y elegir la tecla/botón de cada uno de los 5 carriles.
 * Al tocar un carril se abre una ventana que espera la pulsación.
 */
@Composable
private fun InputMappingSettings(
    title: String,
    hint: String,
    keysTitle: String,
    tip: String,
    enabled: Boolean,
    onEnabled: (Boolean) -> Unit,
    keys: List<Int>,
    laneCaption: (Int) -> String,
    onKey: (lane: Int, keyCode: Int) -> Unit,
    onReset: () -> Unit,
    captureHint: String,
) {
    var capturing by remember { mutableStateOf<Int?>(null) } // carril que espera una tecla

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Ink)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
        BocchiSwitch(checked = enabled, onCheckedChange = onEnabled)
    }
    if (!enabled) return

    Spacer(Modifier.height(10.dp))
    Text(keysTitle, style = MaterialTheme.typography.labelLarge, color = InkSoft)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        keys.forEachIndexed { lane, code ->
            StickerCard(
                color = com.bocchifan.app.game.LaneColors[lane],
                shadow = 3.dp,
                showTape = false,
                onClick = { capturing = lane },
                modifier = Modifier.weight(1f),
            ) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        laneCaption(lane),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.sp),
                        color = Ink,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                    )
                    Text(
                        GameSettings.keyLabel(code),
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tip, style = MaterialTheme.typography.bodySmall, color = InkSoft, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        StickerCard(color = Color.White, shadow = 3.dp, showTape = false, sound = UiSound.Back, onClick = onReset) {
            Text(
                stringResource(R.string.settings_keyboard_reset),
                style = MaterialTheme.typography.labelLarge,
                color = Ink,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }

    capturing?.let { lane ->
        KeyCaptureDialog(
            lane = lane,
            hint = captureHint,
            onKey = { code ->
                onKey(lane, code)
                UiSounds.play(UiSound.Tap)
                capturing = null
            },
            onDismiss = { capturing = null },
        )
    }
}

/** Ventana que espera a que se pulse una tecla del teclado físico. */
@Composable
private fun KeyCaptureDialog(lane: Int, hint: String, onKey: (Int) -> Unit, onDismiss: () -> Unit) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Box(
            Modifier
                .focusRequester(focus)
                .focusable()
                .onPreviewKeyEvent { e ->
                    val code = e.nativeKeyEvent.keyCode
                    when {
                        code == android.view.KeyEvent.KEYCODE_BACK -> false // deja que cierre la ventana
                        e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown -> { onKey(code); true }
                        else -> true
                    }
                },
        ) {
            StickerCard(color = Color.White) {
                Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(R.string.settings_keyboard_press, lane + 1),
                        style = MaterialTheme.typography.titleLarge,
                        color = Ink,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(14.dp))
                    StickerCard(color = BocchiPink, shadow = 3.dp, showTape = false, sound = UiSound.Back, onClick = onDismiss) {
                        Text(
                            stringResource(R.string.lyrics_cancel),
                            color = Ink,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
private fun appVersion(): String {
    val context = LocalContext.current
    return remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: "?"
    }
}
