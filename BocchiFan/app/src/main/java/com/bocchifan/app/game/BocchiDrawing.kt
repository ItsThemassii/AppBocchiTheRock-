package com.bocchifan.app.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.abs
import kotlin.math.sin

/** Cómo se siente el personaje durante la partida. */
enum class BocchiMood { Normal, Happy, Nervous, Melting }

/** Colores y rasgos de cada integrante. */
private class Look(
    val hair: Color,
    val hairDark: Color,
    val hairLight: Color,
    val line: Color,
    val eyeDark: Color,
    val eye: Color,
    val eyeLight: Color,
    val cloth: Color,
    val clothDark: Color,
    val lid: Float = 1f, // cuánto abre los ojos en reposo (Ryo los lleva entornados)
)

private val looks = mapOf(
    "bocchi" to Look(
        Color(0xFFF8AEC8), Color(0xFFDA7BA2), Color(0xFFFFDCE8), Color(0xFF8A3B5E),
        Color(0xFF1D466F), Color(0xFF3B8FC6), Color(0xFFA5EAF8), Color(0xFFF08DB2), Color(0xFFCB628D),
    ),
    "nijika" to Look(
        Color(0xFFFCDC7E), Color(0xFFE2A544), Color(0xFFFFF6CC), Color(0xFF8C5A20),
        Color(0xFF6E231C), Color(0xFFD35A3C), Color(0xFFFFBE88), Color(0xFFFFFFFF), Color(0xFFCFD6E8),
    ),
    "ryo" to Look(
        Color(0xFF6690D8), Color(0xFF3D5AA6), Color(0xFFB4D0F8), Color(0xFF25345F),
        Color(0xFF6B480E), Color(0xFFD9A32A), Color(0xFFFFEE9A), Color(0xFF3B4060), Color(0xFF262A44),
        lid = 0.72f,
    ),
    "kita" to Look(
        Color(0xFFF2705C), Color(0xFFBF403E), Color(0xFFFFB9A2), Color(0xFF7A2328),
        Color(0xFF1B5137), Color(0xFF4AA468), Color(0xFFC2F2A4), Color(0xFFFFE9B8), Color(0xFFE6BE78),
    ),
)

private val SkinTop = Color(0xFFFFF1E8)
private val Skin = Color(0xFFFFE6D8)
private val SkinShade = Color(0xFFF3BFAF)
private val SkinLine = Color(0xFF9C5A50)
private val MouthIn = Color(0xFFA83A4C)
private val Tongue = Color(0xFFFF8E99)

/**
 * Todo lo que define una expresión. Son números, no dibujos distintos, y por eso se puede pasar
 * de una emoción a otra poco a poco ([mix]) en vez de cambiar de golpe.
 */
private class Pose(
    val eyeOpen: Float, // 0 cerrados, 1 abiertos
    val closedArc: Float, // forma del ojo cerrado: 1 = ^ de alegría, -1 = parpadeo
    val iris: Float, // tamaño del iris (pequeño = susto)
    val gazeX: Float,
    val gazeY: Float,
    val brow: Float, // 1 = levantadas, -1 = caídas de preocupación
    val mouthOpen: Float,
    val smile: Float, // 1 = sonrisa, -1 = boca hacia abajo
    val wavy: Float, // boca ondulada
    val blush: Float,
    val gloom: Float, // sombra azul en la frente
    val yaw: Float, // giro de la cabeza a los lados, -1..1
    val pitch: Float,
    val roll: Float, // inclinación en grados
    val dx: Float,
    val dy: Float,
    val squash: Float,
    val arms: Float, // 1 = puños arriba
    val worry: Float, // 1 = manos juntas en el pecho
    val sparkle: Float,
    val sweat: Float,
) {
    fun values() = floatArrayOf(
        eyeOpen, closedArc, iris, gazeX, gazeY, brow, mouthOpen, smile, wavy, blush, gloom, yaw, pitch, roll, dx, dy,
        squash, arms, worry, sparkle, sweat,
    )
}

private fun mix(a: Pose, b: Pose, k: Float): Pose {
    if (k <= 0f) return a
    if (k >= 1f) return b
    val x = a.values()
    val y = b.values()
    val v = FloatArray(x.size) { x[it] + (y[it] - x[it]) * k }
    return Pose(
        v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11], v[12], v[13], v[14], v[15],
        v[16], v[17], v[18], v[19], v[20],
    )
}

private fun smooth(edge0: Float, edge1: Float, x: Float): Float {
    val k = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return k * k * (3f - 2f * k)
}

/** Párpado: 1 abierto, 0 cerrado. Un parpadeo cada 3,4 s y, de vez en cuando, uno doble. */
private fun blink(t: Float): Float {
    fun one(at: Float): Float {
        val d = (t % 6.8f) - at
        return if (d < 0f || d > 0.26f) 1f else if (d < 0.09f) 1f - smooth(0f, 0.09f, d) else smooth(0.12f, 0.26f, d)
    }
    return minOf(one(1.9f), one(5.1f), one(5.42f))
}

/** Mirada que salta de un punto a otro y se queda quieta, como la de una persona. */
private fun dart(t: Float, every: Float): Float {
    val i = (t / every).toInt()
    fun target(n: Int) = sin(n * 12.9898f) // valor fijo "al azar" para cada salto
    return target(i - 1) + (target(i) - target(i - 1)) * smooth(0f, 0.09f, t - i * every)
}

private fun poseFor(mood: BocchiMood, t: Float, lid: Float): Pose = when (mood) {
    BocchiMood.Normal -> Pose(
        eyeOpen = blink(t) * lid, closedArc = -1f, iris = 1f, gazeX = dart(t, 1.7f) * 0.6f, gazeY = dart(t + 40f, 2.3f) * 0.25f,
        brow = 0.15f + sin(t * 0.9f) * 0.1f, mouthOpen = 0f, smile = 0.55f, wavy = 0f, blush = 0.55f, gloom = 0f,
        yaw = sin(t * 0.8f) * 0.6f + sin(t * 1.9f) * 0.15f, pitch = sin(t * 1.2f) * 0.35f, roll = sin(t * 1.05f) * 3f,
        dx = 0f, dy = sin(t * 2.1f) * 1f, squash = 0f, arms = 0f, worry = 0f, sparkle = 0f, sweat = 0f,
    )
    BocchiMood.Happy -> {
        // Salta al compás; a ratos cierra los ojos de alegría y canta.
        val beat = abs(sin(t * 6f))
        val laugh = smooth(1.1f, 1.25f, t % 2.8f) - smooth(2.6f, 2.75f, t % 2.8f)
        Pose(
            eyeOpen = 1.06f * (1f - laugh), closedArc = 1f, iris = 1.1f, gazeX = 0f, gazeY = -0.1f,
            brow = 0.9f, mouthOpen = 0.6f + 0.4f * abs(sin(t * 9f)), smile = 1f, wavy = 0f, blush = 1f, gloom = 0f,
            yaw = sin(t * 3f) * 0.75f, pitch = beat * 0.5f - 0.2f, roll = sin(t * 3f) * 6f,
            dx = sin(t * 3f) * 3f, dy = 2f - beat * 9f, squash = (0.35f - beat).coerceAtLeast(0f) * 0.12f,
            arms = 1f, worry = 0f, sparkle = 1f, sweat = 0f,
        )
    }
    BocchiMood.Nervous -> Pose(
        eyeOpen = 1.08f, closedArc = -1f, iris = 0.42f, gazeX = dart(t, 0.42f), gazeY = dart(t + 9f, 0.6f) * 0.4f,
        brow = -1f, mouthOpen = 0f, smile = -0.6f, wavy = 1f, blush = 0.2f, gloom = 0.75f,
        yaw = dart(t, 0.9f) * 0.5f, pitch = -0.4f, roll = sin(t * 31f) * 0.7f,
        dx = sin(t * 47f) * 1.5f, dy = 6f + sin(t * 39f) * 0.6f, squash = 0.02f,
        arms = 0f, worry = 1f, sparkle = 0f, sweat = 1f,
    )
    BocchiMood.Melting -> Pose(
        eyeOpen = 0.42f + sin(t * 1.6f) * 0.08f, closedArc = -1f, iris = 0.5f, gazeX = sin(t * 1.3f) * 0.5f, gazeY = 0.5f,
        brow = -0.8f, mouthOpen = 0.55f, smile = -0.8f, wavy = 0.3f, blush = 0f, gloom = 1f,
        yaw = sin(t * 0.9f) * 0.8f, pitch = -0.9f, roll = sin(t * 0.9f) * 9f,
        dx = sin(t * 0.9f) * 4f, dy = 20f + sin(t * 1.8f) * 3f, squash = 0.12f + sin(t * 1.8f) * 0.03f,
        arms = 0f, worry = 0f, sparkle = 0f, sweat = 0.7f,
    )
}

/**
 * Personaje animado, dibujado por código (dibujo propio, sin imágenes) en un cuadrado de 200 × 200.
 * [t] son segundos. [from] y [blend] sirven para pasar con suavidad de una emoción a otra.
 */
fun DrawScope.drawBocchi(mood: BocchiMood, t: Float, member: String = "bocchi", from: BocchiMood = mood, blend: Float = 1f) {
    val look = looks[member] ?: looks.getValue("bocchi")
    val p = mix(poseFor(from, t, look.lid), poseFor(mood, t, look.lid), blend)
    val unit = size.minDimension / 200f
    scale(unit, unit, pivot = Offset.Zero) {
        translate(p.dx, p.dy) {
            scale(1f + p.squash, 1f - p.squash, pivot = Offset(100f, 200f)) {
                Figure(this, look, member, p, t).draw()
            }
        }
        if (p.sparkle > 0.02f) sparkles(t, p.sparkle)
        if (p.sweat > 0.02f) sweat(t, p.sweat)
    }
}

/** Dibuja una figura capa por capa, de atrás hacia delante. */
private class Figure(val s: DrawScope, val look: Look, val member: String, val p: Pose, val t: Float) {

    // Cada capa se desplaza distinto al girar la cabeza: eso da la sensación de volumen.
    private val featureX = p.yaw * 7f
    private val featureY = -p.pitch * 4f
    private val faceX = p.yaw * 2.2f
    private val bangsX = p.yaw * 3.4f
    private val backX = -p.yaw * 2.6f

    /** Vaivén del pelo: las puntas ([lag] alto) llegan más tarde que la raíz. */
    private fun sway(lag: Float, amount: Float = 1f): Float {
        val speed = 1.05f + p.arms * 1.95f
        val strength = 1.6f + p.arms * 3f
        return (sin(t * speed - lag * 1.3f) * strength + sin(t * 2.7f - lag * 2f) * 0.7f) * amount * lag
    }

    fun draw() = with(s) {
        rotate(p.roll * 0.35f, pivot = Offset(100f, 210f)) {
            head { backHair() }
            body()
            head {
                face()
                frontHair()
                brows()
                accessories()
            }
            hands()
        }
    }

    private inline fun head(block: () -> Unit) = s.rotate(p.roll, pivot = Offset(100f, 152f)) { block() }

    private fun path(block: Path.() -> Unit) = Path().apply(block)

    private fun fill(path: Path, brush: Brush, line: Color, width: Float = 1.7f) {
        s.drawPath(path, brush)
        s.drawPath(path, line, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    private fun line(color: Color, width: Float, block: Path.() -> Unit) =
        s.drawPath(path(block), color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

    private fun hairBrush(top: Float, bottom: Float) =
        Brush.verticalGradient(0f to look.hair, 0.55f to look.hair, 1f to look.hairDark, startY = top, endY = bottom)

    private fun backBrush(top: Float, bottom: Float) =
        Brush.verticalGradient(listOf(look.hairDark, look.hair.mixed(look.hairDark, 0.55f)), top, bottom)

    // ------------------------------------------------------------------ pelo de atrás

    private fun backHair() {
        val x = backX
        when (member) {
            "ryo" -> {
                // Melena corta que se abre a la altura del cuello.
                val a = sway(0.6f)
                fill(
                    path {
                        moveTo(100f + x, 26f)
                        cubicTo(62f + x, 26f, 46f + x, 58f, 46f + x, 92f)
                        cubicTo(46f + x, 118f, 42f + x + a, 134f, 36f + x + a, 146f)
                        quadraticBezierTo(50f + x + a, 150f, 58f + x + a, 144f)
                        quadraticBezierTo(62f + x, 156f, 76f + x + a, 154f)
                        lineTo(126f + x + a, 154f)
                        quadraticBezierTo(140f + x, 156f, 143f + x + a, 144f)
                        quadraticBezierTo(152f + x + a, 150f, 165f + x + a, 145f)
                        cubicTo(157f + x + a, 132f, 154f + x, 116f, 154f + x, 92f)
                        cubicTo(154f + x, 58f, 138f + x, 26f, 100f + x, 26f)
                        close()
                    },
                    backBrush(60f, 154f), look.line,
                )
            }
            else -> {
                // Melena larga: tres ondas que caen por detrás de los hombros.
                val a = sway(1f, 1.6f)
                val b = sway(1.6f, 1.6f)
                val long = if (member == "kita") 178f else 214f
                val spread = if (member == "bocchi") 8f else 0f
                fill(
                    path {
                        moveTo(100f + x, 24f)
                        cubicTo(58f + x, 24f, 43f + x, 58f, 43f + x, 94f)
                        cubicTo(43f + x, 128f, 36f + x + a - spread, 150f, 30f + x + b - spread, long - 6f)
                        quadraticBezierTo(44f + x + b, long + 4f, 56f + x + b, long - 8f)
                        lineTo(66f + x + b, long)
                        lineTo(134f + x + b, long)
                        lineTo(144f + x + b, long - 8f)
                        quadraticBezierTo(158f + x + b, long + 4f, 170f + x + b + spread, long - 6f)
                        cubicTo(164f + x + a + spread, 150f, 157f + x, 128f, 157f + x, 94f)
                        cubicTo(157f + x, 58f, 142f + x, 24f, 100f + x, 24f)
                        close()
                    },
                    backBrush(70f, long), look.line,
                )
                for (i in 0 until 3) {
                    val sx = 47f + i * 5f
                    line(look.line.copy(alpha = 0.35f), 1.1f) {
                        moveTo(sx + x, 112f + i * 9f)
                        quadraticBezierTo(sx - 3f + x + a, 150f, sx - 8f + i * 3f + x + b, long - 14f)
                    }
                    line(look.line.copy(alpha = 0.35f), 1.1f) {
                        moveTo(200f - sx + x, 112f + i * 9f)
                        quadraticBezierTo(203f - sx + x + a, 150f, 208f - sx - i * 3f + x + b, long - 14f)
                    }
                }
            }
        }
        if (member == "nijika" || member == "kita") sidePonytail()
        if (member == "bocchi") sideTail()
    }

    /** Coleta lateral de Nijika y Kita. */
    private fun sidePonytail() {
        val a = sway(1.1f, 1.8f)
        val b = sway(1.9f, 2.2f)
        val side = if (member == "nijika") -1f else 1f
        val rx = 100f + side * 46f + backX
        val len = if (member == "nijika") 134f else 112f
        fill(
            path {
                moveTo(rx, 50f)
                cubicTo(rx + side * 26f + a, 42f, rx + side * 34f + a, 76f, rx + side * 28f + b, len)
                quadraticBezierTo(rx + side * 22f + b, len - 14f, rx + side * 17f + b, len - 6f)
                quadraticBezierTo(rx + side * 15f + a, 86f, rx - side * 2f, 68f)
                close()
            },
            hairBrush(44f, len), look.line,
        )
        line(look.line.copy(alpha = 0.4f), 1.1f) {
            moveTo(rx + side * 6f, 56f)
            quadraticBezierTo(rx + side * 24f + a, 66f, rx + side * 23f + b, len - 18f)
        }
    }

    /** Mechón de Bocchi que sale de los cubos y cuelga a un lado. */
    private fun sideTail() {
        val a = sway(1f, 1.6f)
        val b = sway(1.7f, 2.2f)
        val x = backX
        fill(
            path {
                moveTo(50f + x, 52f)
                cubicTo(24f + x + a, 40f, 10f + x + a, 70f, 17f + x + b, 112f)
                quadraticBezierTo(24f + x + b, 92f, 32f + x + a, 82f)
                quadraticBezierTo(38f + x, 74f, 50f + x, 72f)
                close()
            },
            hairBrush(46f, 112f), look.line,
        )
        line(look.line.copy(alpha = 0.4f), 1.1f) {
            moveTo(44f + x, 58f)
            quadraticBezierTo(24f + x + a, 60f, 21f + x + b, 94f)
        }
    }

    // ------------------------------------------------------------------ cuerpo

    private fun body() {
        val breath = sin(t * 2.1f) * 1.1f
        // Cuello con la sombra de la barbilla.
        val neck = path { moveTo(88f, 138f); lineTo(112f, 138f); lineTo(114f, 168f); lineTo(86f, 168f); close() }
        fill(neck, Brush.verticalGradient(listOf(SkinShade, Skin), 146f, 168f), SkinLine, 1.4f)
        val top = 162f - breath
        val shoulders = path {
            moveTo(42f, 216f)
            cubicTo(44f, 184f, 58f, top + 10f, 86f, top)
            quadraticBezierTo(100f, top + 10f, 114f, top)
            cubicTo(142f, top + 10f, 156f, 184f, 158f, 216f)
            close()
        }
        fill(shoulders, Brush.verticalGradient(listOf(look.cloth, look.clothDark), 166f, 214f), if (member == "nijika") Color(0xFF6B7290) else look.clothDark.mixed(Color(0xFF2A1830), 0.55f))
        when (member) {
            "bocchi" -> {
                // Cuello alto del chándal, cremallera y pliegues.
                fill(
                    path {
                        moveTo(83f, top + 3f); quadraticBezierTo(80f, top - 9f, 86f, top - 12f)
                        lineTo(100f, top + 7f); lineTo(114f, top - 12f)
                        quadraticBezierTo(120f, top - 9f, 117f, top + 3f); lineTo(100f, top + 19f); close()
                    },
                    Brush.verticalGradient(listOf(look.cloth.mixed(Color.White, 0.25f), look.cloth), top - 12f, top + 19f), look.clothDark.mixed(Color(0xFF2A1830), 0.55f), 1.5f,
                )
                line(Color.White, 2.4f) { moveTo(100f, top + 19f); lineTo(100f, 216f) }
                line(look.clothDark.mixed(Color.Black, 0.2f), 0.8f) { moveTo(98.4f, top + 19f); lineTo(98.4f, 216f) }
            }
            "nijika", "kita" -> {
                val ribbon = if (member == "nijika") Color(0xFFE0473F) else Color(0xFF4F7FD0)
                fill(path { moveTo(86f, top); lineTo(100f, top + 18f); lineTo(80f, top + 21f); close() }, Brush.linearGradient(listOf(Color.White, Color(0xFFE6E9F4))), Color(0xFF6B7290), 1.4f)
                fill(path { moveTo(114f, top); lineTo(100f, top + 18f); lineTo(120f, top + 21f); close() }, Brush.linearGradient(listOf(Color.White, Color(0xFFE6E9F4))), Color(0xFF6B7290), 1.4f)
                bow(Offset(100f, top + 20f), 10f, ribbon)
            }
            "ryo" -> {
                fill(path { moveTo(85f, top); quadraticBezierTo(100f, top + 22f, 115f, top); lineTo(119f, top + 4f); quadraticBezierTo(100f, top + 32f, 81f, top + 4f); close() }, Brush.linearGradient(listOf(Color.White, Color(0xFFDDE3F2))), look.line, 1.4f)
            }
        }
        line(look.clothDark.mixed(Color.Black, 0.12f), 1.2f) { moveTo(66f, 190f); quadraticBezierTo(70f, 200f, 68f, 212f) }
        line(look.clothDark.mixed(Color.Black, 0.12f), 1.2f) { moveTo(134f, 190f); quadraticBezierTo(130f, 200f, 132f, 212f) }
    }

    private fun bow(c: Offset, r: Float, color: Color) {
        val dark = color.mixed(Color.Black, 0.45f)
        listOf(-1f, 1f).forEach { side ->
            fill(
                path {
                    moveTo(c.x, c.y)
                    cubicTo(c.x + side * r * 0.6f, c.y - r, c.x + side * r * 1.5f, c.y - r * 0.8f, c.x + side * r * 1.4f, c.y)
                    cubicTo(c.x + side * r * 1.5f, c.y + r * 0.7f, c.x + side * r * 0.6f, c.y + r * 0.6f, c.x, c.y)
                    close()
                },
                Brush.verticalGradient(listOf(color.mixed(Color.White, 0.15f), color.mixed(Color.Black, 0.12f)), c.y - r, c.y + r), dark, 1.3f,
            )
        }
        s.drawCircle(color, r * 0.32f, c)
        s.drawCircle(dark, r * 0.32f, c, style = Stroke(1.2f))
    }

    // ------------------------------------------------------------------ manos

    private fun hands() {
        val cuffLine = if (member == "nijika") Color(0xFF6B7290) else look.clothDark.mixed(Color(0xFF2A1830), 0.55f)
        if (p.arms > 0.02f) {
            val wave = sin(t * 12f) * 3f * p.arms
            listOf(-1f, 1f).forEach { side ->
                val hx = 100f + side * 61f
                val hy = 218f - p.arms * 70f + wave * side
                val elbow = 100f + side * 44f
                line(cuffLine, 25f) { moveTo(elbow, 216f); quadraticBezierTo(hx + side * 2f, hy + 42f, hx, hy + 15f) }
                line(look.cloth, 21.6f) { moveTo(elbow, 216f); quadraticBezierTo(hx + side * 2f, hy + 42f, hx, hy + 15f) }
                line(look.clothDark.copy(alpha = 0.55f), 3f) { moveTo(elbow + side * 5f, 214f); quadraticBezierTo(hx + side * 9f, hy + 42f, hx + side * 6f, hy + 20f) }
                fist(hx, hy, side, 1f)
            }
        }
        if (p.worry > 0.02f) {
            val y = 216f - p.worry * 42f
            fist(89f, y, -1f, 0.92f)
            fist(111f, y, 1f, 0.92f)
        }
    }

    private fun fist(x: Float, y: Float, side: Float, k: Float) {
        fill(
            path {
                moveTo(x - 10f * k, y + 8f * k)
                cubicTo(x - 14f * k, y - 2f * k, x - 11f * k, y - 11f * k, x - 5f * k, y - 11f * k)
                quadraticBezierTo(x, y - 14f * k, x + 5f * k, y - 11f * k)
                cubicTo(x + 11f * k, y - 11f * k, x + 14f * k, y - 2f * k, x + 10f * k, y + 8f * k)
                quadraticBezierTo(x, y + 13f * k, x - 10f * k, y + 8f * k)
                close()
            },
            Brush.verticalGradient(listOf(SkinTop, SkinShade.mixed(Skin, 0.55f)), y - 12f * k, y + 12f * k), SkinLine, 1.5f,
        )
        // Dedos doblados y pulgar.
        for (i in -1..1) line(SkinLine.copy(alpha = 0.8f), 1.1f) { moveTo(x + i * 5.2f * k, y - 9.5f * k); quadraticBezierTo(x + i * 5.8f * k, y - 5f * k, x + i * 5f * k, y - 1.5f * k) }
        line(SkinLine, 1.3f) { moveTo(x - side * 9f * k, y + 3f * k); quadraticBezierTo(x - side * 1f * k, y - 1f * k, x + side * 4f * k, y + 3f * k) }
    }

    // ------------------------------------------------------------------ cara

    private fun face() {
        val x = faceX
        val chin = 151f + p.mouthOpen * 1.6f - p.pitch * 1.5f
        val outline = path {
            moveTo(56f + x, 84f)
            cubicTo(55f + x, 112f, 60f + x, 124f, 70f + x, 134f)
            cubicTo(80f + x, 143f, 91f + x + p.yaw, chin, 100f + x + p.yaw * 2f, chin)
            cubicTo(109f + x + p.yaw, chin, 120f + x, 143f, 130f + x, 134f)
            cubicTo(140f + x, 124f, 145f + x, 112f, 144f + x, 84f)
            cubicTo(140f + x, 40f, 60f + x, 40f, 56f + x, 84f)
            close()
        }
        fill(outline, Brush.verticalGradient(listOf(SkinTop, Skin), 90f, 150f), SkinLine, 1.7f)
        s.clipPath(outline) {
            // Sombra del pelo sobre la frente y de un lado de la cara.
            translate(1.5f, 7f) { drawPath(bangs(), SkinShade.copy(alpha = 0.75f)) }
            drawPath(
                path { moveTo(148f + x, 70f); lineTo(148f + x, 150f); lineTo(118f + x, 150f); cubicTo(134f + x, 136f, 139f + x, 118f, 138f + x, 84f); close() },
                SkinShade.copy(alpha = 0.35f),
            )
            if (p.gloom > 0.02f) {
                drawRect(
                    Brush.verticalGradient(listOf(Color(0xFF50609E).copy(alpha = 0.75f * p.gloom), Color.Transparent), 72f, 116f),
                    Offset(40f, 40f), Size(120f, 80f),
                )
            }
        }
        val fx = 100f + featureX
        val fy = featureY
        // Rubor con rayitas.
        listOf(-1f, 1f).forEach { side ->
            val c = Offset(fx + side * 29f, 129f + fy)
            drawBlush(c)
        }
        eye(-1f)
        eye(1f)
        // Nariz: apenas un toque.
        line(SkinLine.copy(alpha = 0.75f), 1.4f) { moveTo(fx + p.yaw * 2.2f - 0.8f, 128.5f + fy); lineTo(fx + p.yaw * 2.2f + 0.8f, 129.4f + fy) }
        mouth(fx + p.yaw * 1.2f, 138.5f + fy)
        if (member == "ryo") s.drawCircle(look.line, 1f, Offset(fx + 23f, 131f + fy)) // su lunar
        if (p.gloom > 0.3f) {
            for (i in 0 until 5) line(Color(0xFF45528C).copy(alpha = (p.gloom - 0.3f) * 0.9f), 1.1f) { moveTo(112f + i * 5f + x, 86f); lineTo(112f + i * 5f + x, 98f + (i % 2) * 5f) }
        }
    }

    private fun drawBlush(c: Offset) {
        if (p.blush <= 0.02f) return
        val color = Color(0xFFFF7F92)
        s.drawOval(
            Brush.radialGradient(listOf(color.copy(alpha = 0.6f * p.blush), Color.Transparent), c, 10.5f),
            Offset(c.x - 10.5f, c.y - 6f), Size(21f, 12f),
        )
        for (i in -1..1) line(Color(0xFFE8607A).copy(alpha = 0.7f * p.blush), 1.1f) { moveTo(c.x + i * 4f + 1.2f, c.y - 2.4f); lineTo(c.x + i * 4f - 1.2f, c.y + 2.4f) }
    }

    private fun eye(side: Float) {
        val cx = 100f + featureX + side * 21.5f
        val cy = 113f + featureY
        // El ojo del lado hacia el que gira se ve un poco más estrecho.
        val w = 11.8f * (1f - side * p.yaw * 0.09f)
        val open = p.eyeOpen.coerceIn(0f, 1.1f)
        val lash = look.line.mixed(Color(0xFF1E1226), 0.55f)
        if (open < 0.14f) {
            // Cerrado: arco hacia arriba (alegría) o hacia abajo (parpadeo).
            val bend = if (p.closedArc > 0f) -11f * p.closedArc else 5f
            val y = cy + if (p.closedArc > 0f) 5f else 6f
            line(lash, 3.1f) { moveTo(cx - w, y); quadraticBezierTo(cx, y + bend, cx + w, y) }
            line(lash, 1.6f) { moveTo(cx + side * w, y); lineTo(cx + side * (w + 3.4f), y - if (p.closedArc > 0f) -1.6f else 1.4f) }
            return
        }
        val h = 14.2f
        val topY = cy + 7f - (h + 7f) * open
        val botY = cy + h - 1.5f
        val shape = path {
            moveTo(cx - w, cy + 2f - 4f * open + 3f)
            cubicTo(cx - w * 0.8f, topY, cx + w * 0.8f, topY, cx + w, cy + 2f - 4f * open + 3f)
            cubicTo(cx + w * 0.95f, botY + 1f, cx + w * 0.5f, botY + 1.5f, cx, botY + 1.5f)
            cubicTo(cx - w * 0.5f, botY + 1.5f, cx - w * 0.95f, botY + 1f, cx - w, cy + 2f - 4f * open + 3f)
            close()
        }
        s.drawPath(shape, Color.White)
        s.clipPath(shape) {
            val gx = cx + p.gazeX * 3.6f + p.yaw * 1.2f
            val gy = cy + 0.6f + p.gazeY * 3f
            val rx = 8.9f * p.iris
            val ry = 12.6f * p.iris
            drawOval(
                Brush.verticalGradient(0f to look.eyeDark, 0.45f to look.eye, 1f to look.eyeLight, startY = gy - ry, endY = gy + ry),
                Offset(gx - rx, gy - ry), Size(rx * 2, ry * 2),
            )
            drawOval(look.eyeDark, Offset(gx - rx, gy - ry), Size(rx * 2, ry * 2), style = Stroke(1.5f))
            drawOval(look.eyeDark.mixed(Color.Black, 0.35f), Offset(gx - rx * 0.42f, gy - ry * 0.42f), Size(rx * 0.84f, ry * 0.9f))
            // Media luna clara de abajo.
            drawOval(look.eyeLight.copy(alpha = 0.85f), Offset(gx - rx * 0.55f, gy + ry * 0.48f), Size(rx * 1.1f, ry * 0.34f))
            // Sombra del párpado.
            drawRect(Brush.verticalGradient(listOf(Color(0xFF40305A).copy(alpha = 0.45f), Color.Transparent), topY, topY + 11f), Offset(cx - 16f, topY - 2f), Size(32f, 15f))
            // Brillos: tiemblan un poco, como ojos húmedos.
            val shine = sin(t * 7f) * 0.35f
            val hs = if (p.iris < 0.7f) 0.45f else 1f
            drawOval(Color.White, Offset(gx - rx * 0.62f + shine, gy - ry * 0.62f), Size(6f * hs, 7.4f * hs))
            drawCircle(Color.White.copy(alpha = 0.95f), 1.7f * hs, Offset(gx + rx * 0.46f - shine, gy + ry * 0.38f))
            if (p.sparkle > 0.3f) drawPath(star(Offset(gx + rx * 0.3f, gy - ry * 0.25f), 3f * p.sparkle), Color.White)
        }
        // Pestañas: trazo grueso arriba que se afina hacia el lagrimal, y uno fino abajo.
        val cornerY = cy + 2f - 4f * open + 3f
        s.drawPath(
            path {
                moveTo(cx - side * w, cornerY + 0.5f)
                cubicTo(cx - side * w * 0.8f, topY - 0.6f, cx + side * w * 0.75f, topY - 1.8f, cx + side * (w + 1.2f), cornerY)
                lineTo(cx + side * (w + 4.4f), cornerY - 1.6f)
                lineTo(cx + side * (w + 1.8f), cornerY - 4.2f)
                cubicTo(cx + side * w * 0.72f, topY - 5.4f, cx - side * w * 0.75f, topY - 3.6f, cx - side * w, cornerY + 0.5f)
                close()
            },
            lash,
        )
        line(lash.copy(alpha = 0.7f), 1.2f) { moveTo(cx + side * w * 0.92f, botY - 3f); quadraticBezierTo(cx + side * w * 0.5f, botY + 1.9f, cx - side * w * 0.3f, botY + 1.7f) }
        // Pliegue del párpado.
        line(SkinLine.copy(alpha = 0.6f), 1f) { moveTo(cx - side * w * 0.5f, topY - 4.4f); quadraticBezierTo(cx + side * w * 0.3f, topY - 7f, cx + side * w, cornerY - 8f) }
    }

    /** Las cejas se dibujan encima del flequillo, como en el anime. */
    private fun brows() {
        listOf(-1f, 1f).forEach { side ->
            val cx = 100f + featureX + side * 21.5f
            val y = 93f + featureY - p.brow.coerceAtLeast(0f) * 3f
            val tilt = -p.brow.coerceAtMost(0f) * 5f // preocupada: suben por dentro
            line(look.line.copy(alpha = 0.85f), 2f) {
                moveTo(cx - side * 8f, y - tilt)
                quadraticBezierTo(cx + side * 1f, y - 3.4f - tilt * 0.3f, cx + side * 9.5f, y + 1.2f + tilt * 0.5f)
            }
        }
    }

    private fun mouth(x: Float, y: Float) {
        val open = p.mouthOpen
        if (open > 0.12f) {
            val w = 6.5f + p.smile * 3f
            val h = 11f * open
            val up = p.smile * 1.6f
            val shape = path {
                moveTo(x - w, y - up)
                quadraticBezierTo(x, y + up * 0.9f, x + w, y - up)
                cubicTo(x + w * 0.85f, y + h * 0.95f, x + w * 0.35f, y + h, x, y + h)
                cubicTo(x - w * 0.35f, y + h, x - w * 0.85f, y + h * 0.95f, x - w, y - up)
                close()
            }
            s.drawPath(shape, MouthIn)
            s.clipPath(shape) {
                drawOval(Tongue, Offset(x - w * 0.62f, y + h * 0.52f), Size(w * 1.24f, h * 0.8f))
                if (p.smile > 0.3f) drawRect(Color.White, Offset(x - w, y - 3f), Size(w * 2, 3.6f + up * 0.4f))
            }
            s.drawPath(shape, SkinLine.mixed(Color(0xFF5A1E2C), 0.5f), style = Stroke(1.5f, join = StrokeJoin.Round))
            return
        }
        val color = SkinLine.mixed(Color(0xFF5A1E2C), 0.5f)
        if (p.wavy > 0.3f) {
            val a = 2.4f * p.wavy
            val shake = sin(t * 26f) * 0.7f
            line(color, 1.8f) {
                moveTo(x - 9f, y + 1f)
                cubicTo(x - 7f, y - a + shake, x - 5f, y - a, x - 3.5f, y + 1f)
                cubicTo(x - 2f, y + 1f + a, x + 0.5f, y + 1f + a - shake, x + 1.8f, y + 1f)
                cubicTo(x + 3.5f, y - a, x + 6f, y - a + shake, x + 9f, y + 1.6f)
            }
        } else {
            line(color, 1.7f) { moveTo(x - 5f, y); quadraticBezierTo(x, y + 4.4f * p.smile, x + 5f, y) }
        }
    }

    // ------------------------------------------------------------------ pelo de delante

    /** Silueta del flequillo: la cúpula del pelo y las puntas, de derecha a izquierda. */
    private fun bangs(): Path {
        val x = bangsX
        val k = sway(0.55f)
        // (valle, punta) de cada mechón
        val locks: List<Pair<Offset, Offset>> = when (member) {
            "nijika" -> listOf(
                Offset(141f, 84f) to Offset(133f, 106f), Offset(126f, 82f) to Offset(117f, 101f),
                Offset(110f, 78f) to Offset(97f, 100f), Offset(92f, 78f) to Offset(80f, 102f), Offset(74f, 80f) to Offset(64f, 107f),
            )
            "ryo" -> listOf(
                Offset(144f, 90f) to Offset(138f, 112f), Offset(131f, 86f) to Offset(126f, 107f), Offset(118f, 80f) to Offset(113f, 104f),
                Offset(100f, 76f) to Offset(88f, 104f), Offset(82f, 82f) to Offset(66f, 112f),
            )
            "kita" -> listOf(
                Offset(142f, 86f) to Offset(136f, 108f), Offset(128f, 82f) to Offset(119f, 103f), Offset(112f, 74f) to Offset(108f, 96f),
                Offset(98f, 78f) to Offset(82f, 104f), Offset(76f, 82f) to Offset(63f, 109f),
            )
            else -> listOf(
                Offset(142f, 86f) to Offset(135f, 110f), Offset(128f, 84f) to Offset(121f, 104f), Offset(114f, 80f) to Offset(101f, 107f),
                Offset(94f, 82f) to Offset(84f, 103f), Offset(77f, 84f) to Offset(65f, 110f),
            )
        }
        return path {
            moveTo(47f + x, 104f)
            cubicTo(38f + x * 0.6f, 54f, 62f, 21f, 100f, 21f)
            cubicTo(138f, 21f, 162f + x * 0.6f, 54f, 153f + x, 104f)
            quadraticBezierTo(147f + x, 98f, locks[0].first.x + x, locks[0].first.y)
            locks.forEachIndexed { i, (valley, tip) ->
                val s = k * (0.7f + 0.15f * i)
                // Hasta la punta y de vuelta al siguiente valle, con una curva a cada lado.
                quadraticBezierTo(valley.x - 1f + x, (valley.y + tip.y) / 2f, tip.x + x + s, tip.y)
                val next = locks.getOrNull(i + 1)?.first ?: Offset(56f, 88f)
                quadraticBezierTo((tip.x + next.x) / 2f - 3f + x + s * 0.5f, (tip.y + next.y) / 2f + 3f, next.x + x, next.y)
            }
            quadraticBezierTo(53f + x, 98f, 47f + x, 104f)
            close()
        }
    }

    private fun frontHair() {
        val x = bangsX
        sideLocks()
        val shape = bangs()
        fill(shape, hairBrush(24f, 112f), look.line, 1.8f)
        s.clipPath(shape) {
            // Aro de brillo en zigzag, siguiendo la curva de la cabeza.
            val ring = path {
                moveTo(50f + x, 66f)
                quadraticBezierTo(100f + x, 40f, 150f + x, 66f)
                val teeth = 9
                for (i in 0..teeth) {
                    val u = 1f - i / teeth.toFloat()
                    val px = 50f + 100f * u
                    val base = 66f - 4f * 13f * u * (1f - u)
                    lineTo(px + x, base + if (i % 2 == 0) 5f else 11f)
                }
                close()
            }
            drawPath(ring, Brush.horizontalGradient(listOf(look.hairLight.copy(alpha = 0.1f), look.hairLight.copy(alpha = 0.95f), look.hairLight.copy(alpha = 0.95f), look.hairLight.copy(alpha = 0.1f)), 50f + x, 150f + x))
            // Sombra suave a la derecha, el lado contrario a la luz.
            drawPath(path { moveTo(128f, 20f); cubicTo(146f + x, 44f, 146f + x, 80f, 142f + x, 112f); lineTo(170f, 112f); lineTo(170f, 20f); close() }, look.hairDark.copy(alpha = 0.35f))
        }
        // Hebras que salen de la coronilla.
        listOf(76f to 80f, 95f to 76f, 113f to 76f, 128f to 80f).forEach { (tx, ty) ->
            line(look.line.copy(alpha = 0.42f), 1.1f) {
                moveTo(100f + (tx - 100f) * 0.22f, 27f)
                quadraticBezierTo(100f + (tx - 100f) * 0.85f + x * 0.6f, 44f, tx + x, ty)
            }
        }
    }

    /** Mechones largos a los lados de la cara. */
    private fun sideLocks() {
        val x = bangsX
        val a = sway(0.8f, 1.2f)
        val b = sway(1.4f, 1.6f)
        val len = when (member) { "ryo" -> 142f; "kita" -> 150f; "nijika" -> 162f; else -> 172f }
        listOf(-1f, 1f).forEach { side ->
            val o = 100f + side * 48f + x
            fill(
                path {
                    moveTo(o - side * 4f, 78f)
                    cubicTo(o + side * 7f, 92f, o + side * 8f + a, 120f, o + side * 3f + b, len)
                    quadraticBezierTo(o - side * 4f + b, len - 16f, o - side * 5f + a, len - 32f)
                    cubicTo(o - side * 8f + a, 116f, o - side * 11f, 100f, o - side * 10f, 80f)
                    close()
                },
                hairBrush(80f, len + 6f), look.line, 1.6f,
            )
            line(look.line.copy(alpha = 0.4f), 1f) { moveTo(o - side * 2f, 92f); quadraticBezierTo(o + side * 2f + a, 116f, o - side * 0.5f + b, len - 14f) }
        }
    }

    private fun accessories() {
        val x = bangsX
        val a = sway(0.9f, 1.3f)
        when (member) {
            "bocchi" -> {
                strand(98f, 23f, 94f + a, 4f, 124f + a, 8f)
                cube(Offset(54f + x, 45f), Color(0xFF63BDE8), -24f)
                cube(Offset(43f + x, 61f), Color(0xFFFFD64A), -24f)
            }
            "nijika" -> {
                // Su mechón triangular y el lazo de la coleta.
                fill(
                    path { moveTo(92f, 24f); quadraticBezierTo(92f + a * 0.5f, 10f, 104f + a, 1f); quadraticBezierTo(112f + a * 0.6f, 12f, 110f, 24f) },
                    hairBrush(0f, 40f), look.line, 1.6f,
                )
                rotate(-28f, Offset(53f + x, 54f)) { bow(Offset(53f + x, 54f), 11f, Color(0xFFE0473F)) }
            }
            "ryo" -> {
                strand(104f, 23f, 100f + a, 10f, 84f + a, 12f)
                // Dos horquillas.
                listOf(0f, 7f).forEach { d ->
                    line(look.line, 4.6f) { moveTo(127f + x, 66f + d); lineTo(141f + x, 71f + d) }
                    line(Color(0xFFE9EEF9), 2.4f) { moveTo(127f + x, 66f + d); lineTo(141f + x, 71f + d) }
                }
            }
            "kita" -> {
                strand(100f, 23f, 106f + a, 8f, 120f + a, 13f)
                rotate(24f, Offset(147f + x, 54f)) {
                    fill(
                        path { moveTo(141f + x, 47f); lineTo(153f + x, 47f); lineTo(153f + x, 60f); lineTo(141f + x, 60f); close() },
                        Brush.linearGradient(listOf(Color(0xFFFFE27A), Color(0xFFE9AE3A)), Offset(141f + x, 47f), Offset(153f + x, 60f)), Color(0xFF7A5216), 1.5f,
                    )
                }
            }
        }
    }

    private inline fun rotate(deg: Float, pivot: Offset, block: () -> Unit) = s.rotate(deg, pivot) { block() }

    /** Pelo rebelde de la coronilla. */
    private fun strand(x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float) = fill(
        path {
            // Sin cerrar: así no queda una raya donde nace del pelo.
            val d = if (x1 < x0) -1f else 1f
            moveTo(x0 - d * 3.5f, y0)
            quadraticBezierTo(cx - d * 3f, cy - 3f, x1, y1)
            quadraticBezierTo(cx + d * 5f, cy + 5f, x0 + d * 4f, y0)
        },
        hairBrush(0f, 40f), look.line, 1.5f,
    )

    /** Cubo del pelo de Bocchi, con tres caras. */
    private fun cube(c: Offset, color: Color, deg: Float) = rotate(deg, c) {
        val r = 8f
        val d = 3.4f
        val ink = color.mixed(Color(0xFF2B2040), 0.62f)
        fill(path { moveTo(c.x - r, c.y - r); lineTo(c.x - r + d, c.y - r - d); lineTo(c.x + r + d, c.y - r - d); lineTo(c.x + r, c.y - r); close() }, Brush.linearGradient(listOf(color.mixed(Color.White, 0.55f), color.mixed(Color.White, 0.4f))), ink, 1.3f)
        fill(path { moveTo(c.x + r, c.y - r); lineTo(c.x + r + d, c.y - r - d); lineTo(c.x + r + d, c.y + r - d); lineTo(c.x + r, c.y + r); close() }, Brush.linearGradient(listOf(color.mixed(Color.Black, 0.18f), color.mixed(Color.Black, 0.25f))), ink, 1.3f)
        fill(path { moveTo(c.x - r, c.y - r); lineTo(c.x + r, c.y - r); lineTo(c.x + r, c.y + r); lineTo(c.x - r, c.y + r); close() }, Brush.linearGradient(listOf(color.mixed(Color.White, 0.25f), color), Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)), ink, 1.5f)
        s.drawRoundRect(Color.White.copy(alpha = 0.6f), Offset(c.x - r + 2.4f, c.y - r + 2.4f), Size(5.6f, 2.6f), androidx.compose.ui.geometry.CornerRadius(1.3f))
    }
}

private fun Color.mixed(other: Color, k: Float) = androidx.compose.ui.graphics.lerp(this, other, k)

private fun star(c: Offset, r: Float) = Path().apply {
    moveTo(c.x, c.y - r)
    quadraticBezierTo(c.x, c.y, c.x + r, c.y)
    quadraticBezierTo(c.x, c.y, c.x, c.y + r)
    quadraticBezierTo(c.x, c.y, c.x - r, c.y)
    quadraticBezierTo(c.x, c.y, c.x, c.y - r)
    close()
}

private fun DrawScope.sparkles(t: Float, alpha: Float) {
    listOf(Offset(172f, 52f), Offset(182f, 96f), Offset(26f, 40f), Offset(148f, 18f), Offset(14f, 92f)).forEachIndexed { i, c ->
        val pulse = abs(sin(t * 3f + i * 1.3f))
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3B0).copy(alpha = 0.7f * pulse * alpha), Color.Transparent), c, 15f), 15f, c)
        val p = star(c, 4f + 8f * pulse)
        drawPath(p, Color(0xFFE59A1E).copy(alpha = alpha), style = Stroke(1.5f, join = StrokeJoin.Round))
        drawPath(p, Color(0xFFFFF0A0).copy(alpha = alpha))
    }
}

private fun DrawScope.sweat(t: Float, alpha: Float) {
    listOf(Offset(162f, 74f), Offset(174f, 104f), Offset(30f, 124f), Offset(146f, 44f)).forEachIndexed { i, c ->
        val fall = (t * 1.1f + i * 0.31f) % 1f
        val a = alpha * smooth(0f, 0.15f, fall) * (1f - smooth(0.7f, 1f, fall))
        translate(0f, fall * fall * 30f) {
            val drop = Path().apply {
                moveTo(c.x, c.y - 9f)
                cubicTo(c.x + 2f, c.y - 3f, c.x + 6f, c.y, c.x + 5f, c.y + 4f)
                cubicTo(c.x + 4f, c.y + 9f, c.x - 4f, c.y + 9f, c.x - 5f, c.y + 4f)
                cubicTo(c.x - 6f, c.y, c.x - 2f, c.y - 3f, c.x, c.y - 9f)
                close()
            }
            drawPath(drop, Brush.verticalGradient(listOf(Color(0xFFDDF6FF).copy(alpha = a), Color(0xFF6BC1EE).copy(alpha = a)), c.y - 9f, c.y + 8f))
            drawPath(drop, Color(0xFF2F6F9E).copy(alpha = a), style = Stroke(1.3f))
            drawCircle(Color.White.copy(alpha = a), 1.4f, Offset(c.x - 2f, c.y + 2f))
        }
    }
}
