package com.dfdx047.dragonfury.ui.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dfdx047.dragonfury.R
import com.dfdx047.dragonfury.controls.GameActions
import com.dfdx047.dragonfury.controls.PadInput
import com.dfdx047.dragonfury.ui.theme.DfColors

/*
 * Guia dos botoes (0.8): cada botao do controle na tela desenhado como no jogo (vidro com o icone dourado, ou a letra
 * do comando nos menus), com o nome, o botao do comando que ele aperta e uma frase do que faz. Luta, menus e os botoes
 * redondos de cima da tela.
 */

private sealed class Glyph {
    data class Icon(@DrawableRes val res: Int) : Glyph()
    data class Pad(val input: PadInput) : Glyph()
    data object Directional : Glyph()
}

private data class GuideItem(val glyph: Glyph, @StringRes val name: Int, @StringRes val desc: Int, val inputs: List<PadInput> = emptyList())

private val FIGHT = listOf(
    GuideItem(Glyph.Directional, R.string.guide_dir, R.string.guide_dir_desc),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_punch), R.string.guide_punch, R.string.guide_punch_desc, listOf(PadInput.X)),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_kick), R.string.guide_kick, R.string.guide_kick_desc, listOf(PadInput.Y)),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_ki), R.string.guide_ki, R.string.guide_ki_desc, listOf(PadInput.B)),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_guard), R.string.guide_guard, R.string.guide_guard_desc, listOf(PadInput.A)),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_charge), R.string.guide_charge, R.string.guide_charge_desc, listOf(PadInput.A)),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_grab), R.string.guide_grab, R.string.guide_grab_desc, listOf(PadInput.LB)),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_transform), R.string.guide_transform, R.string.guide_transform_desc, listOf(PadInput.RB)),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_hyper), R.string.guide_hyper, R.string.guide_hyper_desc, listOf(PadInput.LT)),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_counter), R.string.guide_counter, R.string.guide_counter_desc, listOf(PadInput.RT)),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_swap), R.string.guide_swap, R.string.guide_swap_desc, listOf(PadInput.BACK)),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_start), R.string.guide_start, R.string.guide_start_desc, listOf(PadInput.START)),
)

private val MENUS = listOf(
    GuideItem(Glyph.Pad(PadInput.A), R.string.guide_m_a, R.string.guide_m_a_desc),
    GuideItem(Glyph.Pad(PadInput.Y), R.string.guide_m_y, R.string.guide_m_y_desc),
    GuideItem(Glyph.Pad(PadInput.X), R.string.guide_m_x, R.string.guide_m_x_desc),
    GuideItem(Glyph.Pad(PadInput.LT), R.string.guide_m_lt, R.string.guide_m_lt_desc, listOf(PadInput.LT, PadInput.RT)),
    GuideItem(Glyph.Pad(PadInput.LB), R.string.guide_m_lb, R.string.guide_m_lb_desc, listOf(PadInput.LB, PadInput.RB)),
    GuideItem(Glyph.Pad(PadInput.BACK), R.string.guide_m_back, R.string.guide_m_back_desc),
)

private val TOP = listOf(
    GuideItem(Glyph.Icon(R.drawable.ic_btn_menu), R.string.guide_gear, R.string.guide_gear_desc),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_layout), R.string.guide_layout, R.string.guide_layout_desc),
    GuideItem(Glyph.Icon(R.drawable.ic_btn_pause), R.string.guide_pause, R.string.guide_pause_desc),
)

@Composable
fun ButtonGuide(playstation: Boolean, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.guide_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = DfColors.Gold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, stringResource(R.string.close)) }
                }
                GuideSection(R.string.guide_fight, FIGHT, playstation)
                GuideSection(R.string.guide_menus, MENUS, playstation)
                GuideSection(R.string.guide_top, TOP, playstation)
            }
        }
    }
}

@Composable
private fun GuideSection(@StringRes title: Int, items: List<GuideItem>, ps: Boolean) {
    Column(Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(title).uppercase(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 6.dp),
        )
        items.forEach { GuideRow(it, ps) }
    }
}

@Composable
private fun GuideRow(item: GuideItem, ps: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphDrawing(item.glyph, ps)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(item.name), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                item.inputs.forEach { i ->
                    Spacer(Modifier.width(6.dp))
                    Text(
                        GameActions.classicLabel(i, ps),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .background(Color(0xCC0C0A1C), RoundedCornerShape(50))
                            .padding(horizontal = 7.dp, vertical = 1.dp),
                    )
                }
            }
            Text(
                stringResource(item.desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** O botao desenhado: vidro escuro com borda clara e o icone dourado, como no TouchControlsView. */
@Composable
private fun GlyphDrawing(glyph: Glyph, ps: Boolean) {
    Box(
        Modifier
            .size(52.dp)
            .background(
                Brush.radialGradient(listOf(Color(0x55FFFFFF), Color(0x22FFFFFF), Color(0x40141028))),
                CircleShape,
            )
            .border(1.5.dp, Color(0x99FFF3DE), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when (glyph) {
            is Glyph.Icon -> Image(
                painterResource(glyph.res),
                null,
                colorFilter = ColorFilter.tint(Color(0xFFFFD27A)),
                modifier = Modifier.size(30.dp),
            )
            is Glyph.Pad -> PadGlyph(glyph.input, ps)
            Glyph.Directional -> Canvas(Modifier.size(34.dp)) {
                val arm = size.width * 0.3f
                val c = Color(0xFFFFD27A)
                drawRoundRect(c.copy(alpha = 0.85f), Offset((size.width - arm) / 2, 0f), Size(arm, size.height), CornerRadius(arm * 0.3f))
                drawRoundRect(c.copy(alpha = 0.85f), Offset(0f, (size.height - arm) / 2), Size(size.width, arm), CornerRadius(arm * 0.3f))
                drawCircle(Color(0xFF2B1000), arm * 0.3f)
            }
        }
    }
}

/** Letra do Xbox ou simbolo do PlayStation, nas cores dos comandos (como drawClassicGlyph). */
@Composable
private fun PadGlyph(input: PadInput, ps: Boolean) {
    val color = when (input) {
        PadInput.A -> if (ps) Color(0xFF7CB2E8) else Color(0xFF5DC21E)
        PadInput.B -> if (ps) Color(0xFFFF6666) else Color(0xFFE5312C)
        PadInput.X -> if (ps) Color(0xFFE899C9) else Color(0xFF2C8BE5)
        PadInput.Y -> if (ps) Color(0xFF40E2A0) else Color(0xFFF6C41B)
        else -> Color(0xFFFFD27A)
    }
    val face = input in setOf(PadInput.A, PadInput.B, PadInput.X, PadInput.Y)
    if (ps && face) {
        Canvas(Modifier.size(26.dp)) {
            val s = size.width * 0.4f
            val cx = size.width / 2
            val cy = size.height / 2
            val st = Stroke(width = size.width * 0.1f)
            when (input) {
                PadInput.A -> {
                    drawLine(color, Offset(cx - s, cy - s), Offset(cx + s, cy + s), st.width)
                    drawLine(color, Offset(cx - s, cy + s), Offset(cx + s, cy - s), st.width)
                }
                PadInput.B -> drawCircle(color, s, style = st)
                PadInput.X -> drawRect(color, Offset(cx - s * 0.9f, cy - s * 0.9f), Size(s * 1.8f, s * 1.8f), style = st)
                else -> drawPath(
                    Path().apply {
                        moveTo(cx, cy - s)
                        lineTo(cx + s, cy + s * 0.75f)
                        lineTo(cx - s, cy + s * 0.75f)
                        close()
                    },
                    color,
                    style = st,
                )
            }
        }
    } else {
        Text(
            GameActions.classicLabel(input, ps),
            color = color,
            fontWeight = FontWeight.Black,
            fontSize = if (face) 22.sp else 13.sp,
        )
    }
}
