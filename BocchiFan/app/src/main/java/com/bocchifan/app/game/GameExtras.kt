package com.bocchifan.app.game

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableStateOf
import com.bocchifan.app.ui.theme.Palette
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bocchifan.app.R
import com.bocchifan.app.data.Achievement
import com.bocchifan.app.ui.components.AnimatedAssetImage
import com.bocchifan.app.ui.components.StickerCard
import com.bocchifan.app.ui.components.UiSound
import com.bocchifan.app.ui.components.UiSounds
import com.bocchifan.app.ui.theme.BocchiPinkDeep
import com.bocchifan.app.ui.theme.Ink
import com.bocchifan.app.ui.theme.NijikaYellow
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * Animaciones de cada integrante (`contenido/imagenes/reacciones/<integrante>`): normal, feliz,
 * nerviosa o derretida (.gif, .webp, .png o .jpg). Puede haber varias por emoción (feliz1, feliz2…).
 * Sin imagen se usa el dibujo por código ([drawBocchi]).
 */
object ReactionImages {
    private val names = mapOf(
        BocchiMood.Normal to "normal",
        BocchiMood.Happy to "feliz",
        BocchiMood.Nervous to "nerviosa",
        BocchiMood.Melting to "derretida",
    )
    private val types = setOf("gif", "webp", "png", "jpg", "jpeg")

    fun load(context: Context, member: String): Map<BocchiMood, List<String>> {
        val dir = "imagenes/reacciones/$member"
        val files = context.assets.list(dir).orEmpty().filter { it.substringAfterLast('.').lowercase() in types }
        return names.mapValues { (_, name) -> files.filter { it.lowercase().startsWith(name) }.map { "$dir/$it" } }
    }
}

/** La integrante elegida (Bocchi si no hay) abajo a la izquierda, reaccionando a cómo va la partida. */
@Composable
fun BoxScope.LiveBocchi(mood: BocchiMood, nowMs: () -> Int) {
    val context = LocalContext.current
    val member = Palette.member.id ?: "bocchi"
    val images = remember(member) { ReactionImages.load(context, member) }
    // Cada vez que cambia de emoción sale una de sus animaciones al azar.
    val image = remember(member, mood) { images[mood].orEmpty().randomOrNull() }
    // La cara pasa de una emoción a otra en vez de cambiar de golpe.
    var from by remember { mutableStateOf(mood) }
    var to by remember { mutableStateOf(mood) }
    val blend = remember { Animatable(1f) }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(mood) {
        if (to != mood) {
            from = if (blend.value > 0.5f) to else from
            blend.snapTo(0f)
            to = mood
            launch { blend.animateTo(1f, tween(320)) }
        }
        pop.snapTo(0.9f)
        pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
    }
    val happy = mood == BocchiMood.Happy
    Box(
        Modifier
            .align(Alignment.BottomStart)
            .padding(start = 12.dp, bottom = 12.dp)
            .size(92.dp)
            .graphicsLayer {
                val t = nowMs() / 1000f
                val melt = if (image != null && mood == BocchiMood.Melting) sin(t * 5f) * 0.05f else 0f
                transformOrigin = TransformOrigin(0.5f, 1f)
                scaleX = pop.value + melt
                scaleY = pop.value - melt
            }
            .clip(CircleShape)
            .background(
                when (mood) {
                    BocchiMood.Happy -> NijikaYellow
                    BocchiMood.Normal -> Color(0xFFFFE3EC)
                    BocchiMood.Nervous -> Color(0xFFC9D8F2)
                    BocchiMood.Melting -> Color(0xFF9A8FC0)
                },
            )
            .border(3.dp, if (happy || image != null) Color.White else Ink, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (happy && image == null) {
            // Rayos de brillo que giran detrás.
            Canvas(Modifier.fillMaxSize()) {
                val start = nowMs() * 0.06f
                repeat(6) { drawArc(Color.White.copy(alpha = 0.45f), start + it * 60f, 26f, true) }
            }
        }
        if (image != null) {
            AnimatedAssetImage(image, Modifier.fillMaxSize())
        } else {
            Canvas(Modifier.fillMaxSize().padding(top = 4.dp)) {
                drawBocchi(to, nowMs() / 1000f + 10f, member, from, blend.value)
            }
        }
    }
}

/** Botón redondo del Fever (abajo a la derecha): se llena con PERFECT y, lleno, se toca. */
@Composable
fun BoxScope.FeverButton(fever: Float, active: Boolean, nowMs: () -> Int, keyHint: String?, onActivate: () -> Unit) {
    val activate by rememberUpdatedState(onActivate)
    val ready = fever >= 1f && !active
    Box(
        Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 12.dp, bottom = 12.dp)
            .size(86.dp)
            .graphicsLayer {
                val beat = if (ready || active) 1f + sin(nowMs() / 90f) * 0.05f else 1f
                scaleX = beat
                scaleY = beat
            }
            // Reacciona al apoyar el dedo, sin esperar a levantarlo.
            .pointerInput(Unit) { detectTapGestures(onPress = { activate() }) }
            .clip(CircleShape)
            .background(
                if (ready || active) Brush.verticalGradient(listOf(NijikaYellow, BocchiPinkDeep))
                else Brush.verticalGradient(listOf(Ink.copy(alpha = 0.75f), Ink.copy(alpha = 0.75f))),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(5.dp)) {
            val stroke = Stroke(7.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2
            val area = Size(size.width - stroke.width, size.height - stroke.width)
            drawArc(Color.White.copy(alpha = 0.25f), 0f, 360f, false, Offset(inset, inset), area, style = stroke)
            if (fever > 0f) drawArc(if (ready || active) Color.White else NijikaYellow, -90f, 360f * fever, false, Offset(inset, inset), area, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("FEVER", color = Color.White, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, fontSize = 14.sp)
            val below = when {
                active -> "×2"
                ready -> keyHint ?: stringResource(R.string.fever_ready)
                else -> null
            }
            below?.let { Text(it, color = Color.White, fontWeight = FontWeight.Black, fontSize = if (active) 20.sp else 12.sp) }
        }
    }
}

/** Etiqueta pequeña redondeada. */
@Composable
fun SmallTag(text: String, background: Color, color: Color = Color.White) {
    Text(
        text.uppercase(),
        color = color,
        fontWeight = FontWeight.Black,
        fontSize = 11.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** Desfase medido en la partida: [deltaMs] positivo = toca tarde. */
data class SyncInfo(val deltaMs: Int, val applied: Boolean)

/** Lo que se enseña en los resultados además de la puntuación. */
data class ResultExtras(
    val tags: List<Int> = emptyList(),
    val dailyStreak: Int = 0,
    val sync: SyncInfo? = null,
    val achievements: List<Achievement> = emptyList(),
)

/** Avisos de stickers nuevos, uno detrás de otro, arriba de los resultados. */
@Composable
fun BoxScope.AchievementToasts(items: List<Achievement>) {
    if (items.isEmpty()) return
    var index by remember(items) { mutableIntStateOf(0) }
    val drop = remember(items) { Animatable(0f) }
    LaunchedEffect(items) {
        while (index < items.size) {
            UiSounds.play(UiSound.Chord)
            drop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
            delay(2400)
            drop.animateTo(0f)
            index++
        }
    }
    val a = items.getOrNull(index) ?: return
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .padding(top = 8.dp)
            .graphicsLayer { translationY = (drop.value - 1f) * 120.dp.toPx() },
    ) {
        StickerCard(color = a.color, rotation = -1.5f, showTape = false) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(a.emoji, fontSize = 26.sp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(stringResource(R.string.ach_new), color = Ink, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text(stringResource(a.title), color = Ink, fontWeight = FontWeight.Black, fontSize = 16.sp)
                }
            }
        }
    }
}
