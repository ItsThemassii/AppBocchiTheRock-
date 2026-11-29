package com.bocchifan.app.ui.songs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bocchifan.app.R
import com.bocchifan.app.data.GameRecords
import com.bocchifan.app.data.Record
import com.bocchifan.app.data.Song
import com.bocchifan.app.data.SongFavorites
import com.bocchifan.app.data.SongRepository
import com.bocchifan.app.game.Difficulty
import com.bocchifan.app.game.Rank
import com.bocchifan.app.ui.components.ScreenTopBar
import com.bocchifan.app.ui.components.StickerCard
import com.bocchifan.app.ui.components.SystemBarsAppearance
import com.bocchifan.app.ui.components.notebookPaper
import com.bocchifan.app.ui.theme.BocchiPink
import com.bocchifan.app.ui.theme.Ink
import com.bocchifan.app.ui.theme.InkSoft
import com.bocchifan.app.ui.theme.NijikaYellow
import com.bocchifan.app.ui.theme.OnPaperSoft
import com.bocchifan.app.ui.theme.PaperIsLight
import java.text.NumberFormat

/** Tabla de récords: un resumen general y el mejor resultado de cada canción en cada dificultad. */
@Composable
fun ScoresScreen(onBack: () -> Unit) {
    SystemBarsAppearance(lightBackground = PaperIsLight)
    val context = LocalContext.current
    val songs = remember { SongRepository.all(context) }
    val records = remember {
        songs.associateWith { song -> Difficulty.entries.associateWith { GameRecords.get(context, song.path, it) } }
    }
    val favorites by SongFavorites.paths
    val all = records.values.flatMap { it.values }.filterNotNull()

    Column(
        Modifier
            .fillMaxSize()
            .notebookPaper()
            .systemBarsPadding(),
    ) {
        ScreenTopBar(title = stringResource(R.string.songs_scores), accent = NijikaYellow, onBack = onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                StickerCard(color = BocchiPink, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp)) {
                        Stat(
                            "${records.count { (_, r) -> r.values.any { it != null } }}/${songs.size}",
                            stringResource(R.string.scores_played),
                            Modifier.weight(1f),
                        )
                        Stat("${all.count { it.fullCombo }}", "FULL COMBO", Modifier.weight(1f))
                        Stat("${all.count { it.allPerfect }}", "ALL PERFECT", Modifier.weight(1f))
                        Stat("${all.count { it.rank == Rank.SS }}", stringResource(R.string.scores_rank_ss), Modifier.weight(1f))
                    }
                }
            }
            if (all.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.scores_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = OnPaperSoft,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            items(songs, key = { it.path }) { song ->
                ScoreRow(song, records.getValue(song), favorite = song.path in favorites)
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Ink, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, fontSize = 24.sp)
        Text(label, color = Ink, fontWeight = FontWeight.Bold, fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun ScoreRow(song: Song, records: Map<Difficulty, Record?>, favorite: Boolean) {
    StickerCard(color = Color.White, shadow = 4.dp, showTape = false, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (favorite) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFF2B01E), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(song.title, style = MaterialTheme.typography.titleMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Difficulty.entries.forEach { d -> ScoreCell(d, records[d], Modifier.weight(1f)) }
            }
        }
    }
}

/** Celda de una dificultad: rango grande, puntuación y FC/AP. */
@Composable
private fun ScoreCell(d: Difficulty, record: Record?, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(d.color.copy(alpha = if (record != null) 0.2f else 0.08f))
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(d.label), color = d.color, fontWeight = FontWeight.Black, fontSize = 10.sp, maxLines = 1)
        if (record == null) {
            Text("—", color = InkSoft, fontWeight = FontWeight.Black, fontSize = 20.sp)
            Text(" ", fontSize = 10.sp)
        } else {
            Text(record.rank.label, color = Ink, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, fontSize = 20.sp)
            Text(NumberFormat.getIntegerInstance().format(record.score), color = InkSoft, fontSize = 10.sp, maxLines = 1)
            val badge = when {
                record.allPerfect -> "AP"
                record.fullCombo -> "FC"
                else -> null
            }
            if (badge != null) {
                Text(
                    badge,
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.sp,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (badge == "AP") Color(0xFF8E6FE0) else Color(0xFF3FB27F))
                        .padding(horizontal = 6.dp),
                )
            }
        }
    }
}
