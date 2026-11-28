package com.dfdx047.dragonfury.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dfdx047.dragonfury.R
import com.dfdx047.dragonfury.data.TouchTuning
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Guia do Toque Pro (0.8): uma pagina por funcao, cada uma com uma animacao do dedo a fazer a coisa e duas linhas de
 * texto. A ultima compara os modos e leva a area de teste.
 */
@Composable
fun TouchProGuide(current: TouchTuning, onDismiss: () -> Unit, onTry: () -> Unit) {
    val pages = listOf<Triple<Int, Int, @Composable (Modifier) -> Unit>>(
        Triple(R.string.tpg_slide, R.string.tpg_slide_desc) { m -> SlideDemo(m) },
        Triple(R.string.tpg_dual, R.string.tpg_dual_desc) { m -> DualDemo(m, current.dualZone.score) },
        Triple(R.string.tpg_toggle, R.string.tpg_toggle_desc) { m -> ToggleDemo(m) },
        Triple(R.string.tpg_hit, R.string.tpg_hit_desc) { m -> HitDemo(m) },
        Triple(R.string.tpg_dpad, R.string.tpg_dpad_desc) { m -> DpadDemo(m, current.dpadDiagonal, current.dpadDead) },
        Triple(R.string.tpg_stick, R.string.tpg_stick_desc) { m -> StickDemo(m) },
        Triple(R.string.tpg_zones, R.string.tpg_zones_desc) { m -> ZonesDemo(m) },
        Triple(R.string.tpg_modes, 0) { m -> ModesTable(m) },
    )
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.tp_title).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${pager.currentPage + 1}/${pages.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, stringResource(R.string.back)) }
                }
                HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { i ->
                    val (title, desc, demo) = pages[i]
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier
                                .widthIn(max = 460.dp)
                                .fillMaxWidth()
                                .aspectRatio(1.2f)
                                .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(20.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center,
                        ) { demo(Modifier.fillMaxSize().padding(12.dp)) }
                        Text(
                            stringResource(title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        if (desc != 0) {
                            Text(
                                stringResource(desc),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 460.dp),
                            )
                        }
                    }
                }
                // Pontos da pagina e navegacao
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                        enabled = pager.currentPage > 0,
                    ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                        repeat(pages.size) { i ->
                            val on = i == pager.currentPage
                            Box(
                                Modifier
                                    .padding(3.dp)
                                    .size(if (on) 10.dp else 7.dp)
                                    .background(
                                        if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                        CircleShape,
                                    ),
                            )
                        }
                    }
                    if (pager.currentPage == pages.size - 1) {
                        Button(onClick = onTry) {
                            Icon(Icons.Filled.TouchApp, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.tp_try))
                        }
                    } else {
                        TextButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ desenhos

private val Lit = Color(0xFFFF8A1F)
private val LitGlow = Color(0xFFFFC94A)

/** Tempo de 0 a 1 em ciclo de [ms]. */
@Composable
private fun cycle(ms: Int): Float {
    val t = rememberInfiniteTransition(label = "demo")
    val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing), RepeatMode.Restart), label = "t")
    return v
}

private fun DrawScope.button(c: Offset, r: Float, label: String, on: Boolean, tm: androidx.compose.ui.text.TextMeasurer, base: Color, ink: Color) {
    if (on) drawCircle(LitGlow.copy(alpha = 0.35f), r * 1.25f, c)
    drawCircle(if (on) Lit else base, r, c)
    drawCircle(ink.copy(alpha = 0.35f), r, c, style = Stroke(2.dp.toPx()))
    val l = tm.measure(label, TextStyle(fontSize = (r / density * 0.55f).sp, fontWeight = FontWeight.Bold, color = if (on) Color(0xFF2B1000) else ink))
    drawText(l, topLeft = Offset(c.x - l.size.width / 2f, c.y - l.size.height / 2f))
}

private fun DrawScope.finger(p: Offset, down: Boolean) {
    val r = 14.dp.toPx()
    drawCircle(Color.White.copy(alpha = if (down) 0.85f else 0.35f), r, p)
    drawCircle(Color.Black.copy(alpha = 0.3f), r, p, style = Stroke(1.5.dp.toPx()))
    if (down) drawCircle(Color.White.copy(alpha = 0.25f), r * 1.8f, p)
}

private fun lerp(a: Offset, b: Offset, t: Float) = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
private fun ease(t: Float) = (t * t * (3 - 2 * t)).coerceIn(0f, 1f)

/** Deslizar: o dedo vai do Soco ao Chute sem levantar; o botao aceso troca. */
@Composable
private fun SlideDemo(m: Modifier) {
    val t = cycle(2600)
    val tm = rememberTextMeasurer()
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(m) {
        val r = size.minDimension * 0.17f
        val a = Offset(size.width * 0.3f, size.height * 0.5f)
        val b = Offset(size.width * 0.7f, size.height * 0.5f)
        // 0-.15 desce no A, .15-.6 desliza, .6-.85 fica no B, depois levanta
        val down = t in 0.1f..0.85f
        val p = when {
            t < 0.15f -> a
            t < 0.6f -> lerp(a, b, ease((t - 0.15f) / 0.45f))
            else -> b
        }
        val onA = down && hypot(p.x - a.x, p.y - a.y) < r * 1.2f && hypot(p.x - a.x, p.y - a.y) <= hypot(p.x - b.x, p.y - b.y)
        val onB = down && !onA && hypot(p.x - b.x, p.y - b.y) < r * 1.2f
        if (down && t > 0.15f) {
            drawLine(Lit.copy(alpha = 0.5f), a, p, 6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
        button(a, r, "X", onA, tm, base, ink)
        button(b, r, "Y", onB, tm, base, ink)
        finger(p, down)
    }
}

/** Dois botoes: a faixa entre eles (elipse) e o dedo no meio acende os dois. */
@Composable
private fun DualDemo(m: Modifier, score: Float) {
    val t = cycle(2400)
    val tm = rememberTextMeasurer()
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(m) {
        val r = size.minDimension * 0.16f
        val a = Offset(size.width * 0.33f, size.height * 0.5f)
        val b = Offset(size.width * 0.67f, size.height * 0.5f)
        val ab = b.x - a.x
        val k = maxOf(score, 1.06f)
        val major = k * ab / 2f
        val minor = ab / 2f * sqrt(k * k - 1f)
        val mid = Offset((a.x + b.x) / 2f, a.y)
        drawOval(Lit.copy(alpha = 0.22f), Offset(mid.x - major, mid.y - minor), Size(major * 2, minor * 2))
        val down = t in 0.2f..0.8f
        button(a, r, "X", down, tm, base, ink)
        button(b, r, "Y", down, tm, base, ink)
        finger(Offset(mid.x, mid.y + (if (down) 0f else -r * 0.6f)), down)
        if (down) {
            val l = tm.measure("X + Y", TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Lit))
            drawText(l, topLeft = Offset(mid.x - l.size.width / 2f, a.y + r * 1.6f))
        }
    }
}

/** Toque alterna: um toque liga (fica aceso, "segurando"), outro desliga. */
@Composable
private fun ToggleDemo(m: Modifier) {
    val t = cycle(4000)
    val tm = rememberTextMeasurer()
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = MaterialTheme.colorScheme.onSurface
    val holding = stringResource(R.string.tpg_holding)
    Canvas(m) {
        val r = size.minDimension * 0.2f
        val c = Offset(size.width / 2f, size.height * 0.45f)
        val tap1 = t in 0.1f..0.2f
        val tap2 = t in 0.6f..0.7f
        val on = t in 0.1f..0.6f
        button(c, r, "KI", on, tm, base, ink)
        if (on) {
            val l = tm.measure(holding, TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Lit))
            drawText(l, topLeft = Offset(c.x - l.size.width / 2f, c.y + r * 1.35f))
        }
        val up = Offset(c.x + r * 0.9f, c.y + r * 1.0f)
        finger(if (tap1 || tap2) c else up, tap1 || tap2)
    }
}

/** Area de toque: o anel tracejado cresce; toques fora do desenho mas dentro do anel ainda acendem. */
@Composable
private fun HitDemo(m: Modifier) {
    val t = cycle(3200)
    val tm = rememberTextMeasurer()
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(m) {
        val r = size.minDimension * 0.18f
        val c = Offset(size.width / 2f, size.height / 2f)
        val k = 1f + 0.5f * (0.5f - 0.5f * cos(t * 2 * PI.toFloat()))
        val reach = r * k
        val p = Offset(c.x + r * 1.25f * cos(0.8f), c.y - r * 1.25f * sin(0.8f))
        val on = hypot(p.x - c.x, p.y - c.y) <= reach
        drawCircle(Lit.copy(alpha = 0.1f), reach, c)
        drawCircle(
            ink.copy(alpha = 0.6f), reach, c,
            style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
        )
        button(c, r, "A", on, tm, base, ink)
        finger(p, true)
        val l = tm.measure("${(k * 100).toInt()}%", TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
        drawText(l, topLeft = Offset(c.x - l.size.width / 2f, c.y + reach + 4.dp.toPx()))
    }
}

/** As direcoes do D-pad para um angulo (mesmo calculo do TouchControlsView). */
private fun dirsAt(a: Double, diag: Int): Set<Int> {
    val h = diag / 2.0
    val s = HashSet<Int>()
    if (abs(a) < 45 + h) s += 0 // direita
    if (a > 45 - h && a < 135 + h) s += 1 // baixo
    if (abs(a) > 135 - h) s += 2 // esquerda
    if (a < -(45 - h) && a > -(135 + h)) s += 3 // cima
    return s
}

/** D-pad fixo: o polegar roda a volta; os setores diagonais e a zona morta (centro) com os valores atuais. */
@Composable
private fun DpadDemo(m: Modifier, diag: Int, dead: Int) {
    val t = cycle(6000)
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(m) {
        val r = size.minDimension * 0.42f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawDpad(c, r, diag, dead, base, ink)
        // 0-.8 roda; .8-1 entra no centro (zona morta: nada)
        val ang = t / 0.8f * 2 * PI
        val p = if (t < 0.8f) Offset(c.x + r * 0.7f * cos(ang).toFloat(), c.y + r * 0.7f * sin(ang).toFloat()) else c
        val dirs = if (t < 0.8f) dirsAt(Math.toDegrees(atan2((p.y - c.y).toDouble(), (p.x - c.x).toDouble())), diag) else emptySet()
        dpadArms(c, r, dirs, base)
        finger(p, true)
    }
}

/** O D-pad com os setores diagonais e a zona morta. Usado no guia e na previa do ajuste. */
fun DrawScope.drawDpad(c: Offset, r: Float, diag: Int, dead: Int, base: Color, ink: Color) {
    drawCircle(base.copy(alpha = 0.6f), r, c)
    val h = diag / 2f
    for (q in 0 until 4) {
        drawArc(Lit.copy(alpha = 0.22f), 45f + 90f * q - h, 2 * h, true, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r))
    }
    drawCircle(Lit.copy(alpha = 0.45f), r * dead / 100f, c)
    drawCircle(ink.copy(alpha = 0.3f), r, c, style = Stroke(1.5.dp.toPx()))
}

/** Os 4 bracos do D-pad, acesos os de [dirs] (0 direita, 1 baixo, 2 esquerda, 3 cima). */
fun DrawScope.dpadArms(c: Offset, r: Float, dirs: Set<Int>, base: Color) {
    val w = r * 0.42f
    val len = r * 0.82f
    for (q in 0 until 4) {
        rotate(90f * q, c) {
            drawRoundRect(
                if (q in dirs) Lit else base,
                topLeft = Offset(c.x + w * 0.5f, c.y - w / 2f),
                size = Size(len - w * 0.5f, w),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.25f),
            )
        }
    }
    drawRect(base, Offset(c.x - w / 2f, c.y - w / 2f), Size(w, w))
}

/** Analogico flutuante: nasce onde o polegar toca, na metade esquerda. */
@Composable
private fun StickDemo(m: Modifier) {
    val t = cycle(4200)
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(m) {
        // A zona (metade esquerda)
        drawRect(Lit.copy(alpha = 0.08f), Offset.Zero, Size(size.width * 0.55f, size.height))
        drawLine(
            ink.copy(alpha = 0.3f), Offset(size.width * 0.55f, 0f), Offset(size.width * 0.55f, size.height), 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        )
        val spots = listOf(Offset(0.22f, 0.62f), Offset(0.38f, 0.38f))
        val i = if (t < 0.5f) 0 else 1
        val lt = (t % 0.5f) / 0.5f
        val c = Offset(size.width * spots[i].x, size.height * spots[i].y)
        val r = size.minDimension * 0.22f
        val down = lt in 0.1f..0.85f
        if (down) {
            drawCircle(base, r, c)
            drawCircle(ink.copy(alpha = 0.3f), r, c, style = Stroke(1.5.dp.toPx()))
            val k = ease(((lt - 0.2f) / 0.4f).coerceIn(0f, 1f))
            val knob = Offset(c.x + r * 0.55f * k * (if (i == 0) 1f else -0.6f), c.y - r * 0.4f * k)
            drawCircle(Lit, r * 0.4f, knob)
            finger(knob, true)
        } else {
            finger(Offset(c.x, c.y - r * 0.4f), false)
        }
    }
}

/** Mostrar zonas: os aneis tracejados e as faixas duplas como aparecem no jogo. */
@Composable
private fun ZonesDemo(m: Modifier) {
    val tm = rememberTextMeasurer()
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(m) {
        val r = size.minDimension * 0.11f
        val cx = size.width * 0.72f
        val cy = size.height * 0.5f
        val d = r * 2.1f
        val pts = listOf("Y" to Offset(cx, cy - d), "X" to Offset(cx - d, cy), "B" to Offset(cx + d, cy), "A" to Offset(cx, cy + d))
        for (i in pts.indices) for (j in i + 1 until pts.size) {
            val a = pts[i].second
            val b = pts[j].second
            val ab = hypot(a.x - b.x, a.y - b.y)
            if (ab > d * 2f) continue
            val k = 1.08f
            val major = k * ab / 2f
            val minor = ab / 2f * sqrt(k * k - 1f)
            val mid = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
            rotate(Math.toDegrees(atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())).toFloat(), mid) {
                drawOval(Lit.copy(alpha = 0.25f), Offset(mid.x - major, mid.y - minor), Size(major * 2, minor * 2))
            }
        }
        for ((l, p) in pts) {
            drawCircle(ink.copy(alpha = 0.5f), r * 1.35f, p, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
            button(p, r, l, false, tm, base, ink)
        }
        val dc = Offset(size.width * 0.22f, cy)
        val dr = size.minDimension * 0.3f
        drawDpad(dc, dr, 45, 22, base, ink)
        dpadArms(dc, dr, emptySet(), base)
    }
}

/** Casual x Competitivo, linha a linha. */
@Composable
private fun ModesTable(m: Modifier) {
    val ca = TouchTuning.CASUAL
    val co = TouchTuning.COMPETITIVE
    val on = stringResource(R.string.on)
    val none = stringResource(R.string.badge_none)
    fun zone(z: com.dfdx047.dragonfury.data.DualZone) = z.name
    val rows = listOf(
        stringResource(R.string.tp_dpad_diag) to ("${ca.dpadDiagonal}°" to "${co.dpadDiagonal}°"),
        stringResource(R.string.tp_dpad_dead) to ("${ca.dpadDead}%" to "${co.dpadDead}%"),
        stringResource(R.string.tp_hit) to ("${ca.hitArea}%" to "${co.hitArea}%"),
        stringResource(R.string.tp_dual_zone) to (stringResource(R.string.tp_zone_normal) to stringResource(R.string.tp_zone_narrow)),
        stringResource(R.string.tp_toggle) to (stringResource(R.string.guide_charge) to none),
        stringResource(R.string.tp_haptic) to (stringResource(R.string.tp_haptic_strong) to stringResource(R.string.tp_haptic_light)),
        stringResource(R.string.tp_slide) to (on to on),
    )
    Column(m.padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1.3f))
            Text(stringResource(R.string.tp_casual), Modifier.weight(1f), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.tp_competitive), Modifier.weight(1f), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
        }
        rows.forEach { (k, v) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(k, Modifier.weight(1.3f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text(v.first, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, maxLines = 1)
                Text(v.second, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

/** Previa pequena do D-pad no ajuste (setores e zona morta com os valores do slider). */
@Composable
fun DpadPreview(diag: Int, dead: Int, modifier: Modifier = Modifier) {
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(modifier) {
        val r = size.minDimension / 2f * 0.95f
        val c = center
        drawDpad(c, r, diag, dead, base, ink)
        dpadArms(c, r, emptySet(), base)
    }
}

/** Previa da area de toque: o botao e o anel tracejado. */
@Composable
fun HitPreview(hit: Int, modifier: Modifier = Modifier) {
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(modifier) {
        val reach = size.minDimension / 2f * 0.95f
        val r = reach * 100f / maxOf(hit, 100)
        drawCircle(Lit.copy(alpha = 0.12f), reach, center)
        drawCircle(ink.copy(alpha = 0.6f), reach, center, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
        drawCircle(base, r, center)
        drawCircle(ink.copy(alpha = 0.35f), r, center, style = Stroke(1.5.dp.toPx()))
    }
}
