package com.bocchifan.app.ui.songs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bocchifan.app.R
import com.bocchifan.app.data.DailyChallenge
import com.bocchifan.app.data.DailyPick
import com.bocchifan.app.data.GameOptions
import com.bocchifan.app.data.Practice
import com.bocchifan.app.data.Song
import com.bocchifan.app.game.SmallTag
import com.bocchifan.app.ui.components.BocchiSwitch
import com.bocchifan.app.ui.components.OptionChip
import com.bocchifan.app.ui.components.StickerCard
import com.bocchifan.app.ui.components.UiSound
import com.bocchifan.app.ui.components.bocchiClickable
import com.bocchifan.app.ui.theme.BocchiPinkDeep
import com.bocchifan.app.ui.theme.Ink
import com.bocchifan.app.ui.theme.InkSoft
import com.bocchifan.app.ui.theme.KitaRed
import com.bocchifan.app.ui.theme.NijikaYellow

/** Reto del día: canción, dificultad y reglas de hoy, con la racha de días seguidos. */
@Composable
internal fun DailyCard(songs: List<Song>, onPlay: (DailyPick) -> Unit) {
    val context = LocalContext.current
    val pick = remember(songs) { DailyChallenge.pick(songs) } ?: return
    val done = remember { DailyChallenge.isDone(context) }
    val streak = remember { DailyChallenge.streak(context) }
    StickerCard(
        color = if (done) Color(0xFFD9F2E3) else NijikaYellow,
        rotation = -0.8f,
        sound = UiSound.Chord,
        onClick = { onPlay(pick) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("📅 " + stringResource(R.string.daily_title), style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.weight(1f))
                if (streak > 0) Text("🔥 " + stringResource(R.string.daily_streak, streak), color = Ink, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
            Spacer(Modifier.height(4.dp))
            Text(pick.song.title, style = MaterialTheme.typography.titleMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallTag(stringResource(pick.difficulty.label), pick.difficulty.color)
                pick.mods.labels.forEach { SmallTag(stringResource(it), Ink) }
                Text(
                    stringResource(if (done) R.string.daily_done else R.string.daily_play) + if (done) "" else " ▶",
                    color = Ink,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                )
            }
        }
    }
    Spacer(Modifier.height(16.dp))
}

/** Modificadores y modo práctica, plegados para no alargar la lista. */
@Composable
internal fun GameOptionsCard() {
    var open by rememberSaveable { mutableStateOf(false) }
    val mods by GameOptions.mods
    val practice by GameOptions.practice
    val summary = buildList {
        practice?.let { add(R.string.practice_title) }
        addAll(mods.labels)
    }
    StickerCard(color = Color.White, showTape = false, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth().bocchiClickable { open = !open },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.mod_title), style = MaterialTheme.typography.titleMedium, color = Ink)
                    Text(
                        if (summary.isEmpty()) stringResource(R.string.mod_none) else summary.map { stringResource(it) }.joinToString(" · "),
                        color = if (summary.isEmpty()) InkSoft else BocchiPinkDeep,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                }
                Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = Ink)
            }
            AnimatedVisibility(open) { OptionsBody() }
        }
    }
}

@Composable
internal fun OptionsBody() {
    val mods by GameOptions.mods
    val practice by GameOptions.practice
    Column {
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Espejo y Al azar se excluyen, igual que Sin perder y Muerte súbita.
            OptionChip(stringResource(R.string.mod_mirror), mods.mirror, Modifier.weight(1f)) {
                GameOptions.setMods(mods.copy(mirror = !mods.mirror, random = false))
            }
            OptionChip(stringResource(R.string.mod_random), mods.random, Modifier.weight(1f)) {
                GameOptions.setMods(mods.copy(random = !mods.random, mirror = false))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OptionChip(stringResource(R.string.mod_nofail), mods.noFail, Modifier.weight(1f)) {
                GameOptions.setMods(mods.copy(noFail = !mods.noFail, suddenDeath = false))
            }
            OptionChip(stringResource(R.string.mod_sudden), mods.suddenDeath, Modifier.weight(1f)) {
                GameOptions.setMods(mods.copy(suddenDeath = !mods.suddenDeath, noFail = false))
            }
        }
        val hint = when {
            mods.noFail -> R.string.mod_nofail_hint
            mods.suddenDeath -> R.string.mod_sudden_hint
            else -> null
        }
        hint?.let {
            Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = KitaRed, modifier = Modifier.padding(top = 8.dp))
        }

        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.practice_title), style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            BocchiSwitch(checked = practice != null, onCheckedChange = { GameOptions.setPractice(if (it) Practice() else null) })
        }
        Text(stringResource(R.string.practice_hint), style = MaterialTheme.typography.bodySmall, color = InkSoft)
        practice?.let { p ->
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.practice_speed), style = MaterialTheme.typography.labelLarge, color = InkSoft)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Practice.SPEEDS.forEach { v ->
                    OptionChip("${(v * 100).toInt()}%", p.speed == v, Modifier.weight(1f)) { GameOptions.setPractice(p.copy(speed = v)) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.practice_section), style = MaterialTheme.typography.labelLarge, color = InkSoft)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..4).forEach { i ->
                    val label = if (i == 0) stringResource(R.string.practice_all) else "$i/4"
                    OptionChip(label, p.section == i, Modifier.weight(1f)) { GameOptions.setPractice(p.copy(section = i)) }
                }
            }
        }
    }
}
