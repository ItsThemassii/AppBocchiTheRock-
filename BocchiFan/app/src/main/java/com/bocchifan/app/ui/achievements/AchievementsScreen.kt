package com.bocchifan.app.ui.achievements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bocchifan.app.R
import com.bocchifan.app.data.Achievement
import com.bocchifan.app.data.Achievements
import com.bocchifan.app.ui.components.ScreenTopBar
import com.bocchifan.app.ui.components.StickerCard
import com.bocchifan.app.ui.components.SystemBarsAppearance
import com.bocchifan.app.ui.components.notebookPaper
import com.bocchifan.app.ui.theme.BocchiPinkDeep
import com.bocchifan.app.ui.theme.Ink
import com.bocchifan.app.ui.theme.InkSoft
import com.bocchifan.app.ui.theme.OnPaper
import com.bocchifan.app.ui.theme.PaperIsLight

/** Cuaderno de logros: los conseguidos son stickers de colores; los demás, huecos grises con la pista. */
@Composable
fun AchievementsScreen(onBack: () -> Unit) {
    SystemBarsAppearance(lightBackground = PaperIsLight)
    val context = LocalContext.current
    val have = remember {
        Achievements.syncFromRecords(context) // cuenta también lo jugado en versiones anteriores
        Achievements.unlocked(context)
    }
    Column(Modifier.fillMaxSize().notebookPaper().systemBarsPadding()) {
        ScreenTopBar(title = stringResource(R.string.ach_title), accent = BocchiPinkDeep, onBack = onBack)
        Text(
            stringResource(R.string.ach_count, have.size, Achievement.entries.size),
            style = MaterialTheme.typography.titleMedium,
            color = OnPaper,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(Achievement.entries) { a -> Sticker(a, a in have) }
        }
    }
}

@Composable
private fun Sticker(a: Achievement, unlocked: Boolean) {
    StickerCard(
        color = if (unlocked) a.color else Color(0xFFE4E0EA),
        rotation = if (unlocked) (a.ordinal % 3 - 1) * 2f else 0f,
        showTape = unlocked,
        shadow = if (unlocked) 5.dp else 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.fillMaxWidth().height(142.dp).padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(if (unlocked) a.emoji else "?", fontSize = 36.sp, color = InkSoft, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(a.title), color = Ink, fontWeight = FontWeight.Black, fontSize = 14.sp, textAlign = TextAlign.Center, maxLines = 2)
            Spacer(Modifier.height(2.dp))
            Text(stringResource(a.description), color = InkSoft, fontSize = 11.sp, lineHeight = 14.sp, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}
