package com.dfdx047.dragonfury.controls

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.dfdx047.dragonfury.R
import com.dfdx047.dragonfury.data.AppPaths
import com.dfdx047.dragonfury.data.LauncherPrefs
import com.dfdx047.dragonfury.data.TouchPreset
import com.dfdx047.dragonfury.data.TouchTuning
import com.dfdx047.dragonfury.game.TouchControlsView
import com.dfdx047.dragonfury.ui.theme.DragonFuryTheme

/**
 * Area de teste do Toque Pro (0.8): o layout da luta como no jogo (paisagem), e no meio o que esta a ser apertado
 * agora. O modo e as zonas mudam aqui mesmo (e ficam gravados), para sentir a diferenca sem abrir o jogo.
 */
class TouchTestActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppPaths.init(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        val prefs = LauncherPrefs(this)
        setContent {
            DragonFuryTheme(themeMode = prefs.themeMode, darkMode = prefs.darkMode) {
                TouchTest(prefs) { finish() }
            }
        }
    }
}

@Composable
private fun TouchTest(prefs: LauncherPrefs, close: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var tuning by remember { mutableStateOf(prefs.touchTuning) }
    val held = remember { mutableStateListOf<String>() }
    var dirs by remember { mutableStateOf<Set<PadInput>>(emptySet()) }
    var stick by remember { mutableStateOf(0f to 0f) }
    var rightStick by remember { mutableStateOf(0f to 0f) }
    // O ultimo aperto com dois botoes juntos (para ver o aperto duplo a funcionar).
    var lastCombo by remember { mutableStateOf<String?>(null) }
    val names = mapOf(
        "punch" to stringResource(R.string.guide_punch),
        "kick" to stringResource(R.string.guide_kick),
        "ki" to stringResource(R.string.guide_ki),
        "guard" to stringResource(R.string.guide_guard),
        "charge" to stringResource(R.string.guide_charge),
        "grab" to stringResource(R.string.guide_grab),
        "transform" to stringResource(R.string.guide_transform),
        "hyper" to stringResource(R.string.guide_hyper),
        "counter" to stringResource(R.string.guide_counter),
        "swap" to stringResource(R.string.guide_swap),
        "start" to stringResource(R.string.guide_start),
    )
    fun set(t: TouchTuning) {
        prefs.touchTuning = t
        tuning = prefs.touchTuning
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1B2A4A), Color(0xFF3A2A1A), Color(0xFF14100C)))),
    ) {
        AndroidView(
            factory = { ctx ->
                TouchControlsView(ctx).apply {
                    layout = ControlLayoutStore.load(LayoutKind.GAMEPLAY)
                    style = prefs.controlStyle
                    directional = prefs.directional
                    rightStickEnabled = prefs.rightStick
                    badge = prefs.buttonBadge
                    globalOpacity = prefs.touchOpacity
                    listener = object : TouchControlsView.Listener {
                        override fun onPress(element: ControlElement) {
                            held += element.id
                            if (held.size >= 2) lastCombo = held.joinToString(" + ") { names[it] ?: it }
                        }

                        override fun onRelease(element: ControlElement) {
                            held -= element.id
                        }

                        override fun onStick(x: Float, y: Float) {
                            stick = x to y
                        }

                        override fun onRightStick(x: Float, y: Float) {
                            rightStick = x to y
                        }

                        override fun onDpad(element: ControlElement, inputs: Set<PadInput>) {
                            dirs = inputs
                        }
                    }
                }
            },
            update = { it.tuning = tuning },
            modifier = Modifier.fillMaxSize(),
        )

        IconButton(onClick = close, modifier = Modifier.padding(8.dp).align(Alignment.TopStart)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White)
        }

        // No meio (onde o layout nao tem botoes): o modo, as zonas e a leitura do que esta apertado.
        Column(
            Modifier
                .align(Alignment.Center)
                .padding(top = 40.dp)
                .width(300.dp)
                .background(cs.surface.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                .border(1.dp, cs.outline.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.tp_try_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
            val presets = TouchPreset.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                presets.forEachIndexed { i, p ->
                    SegmentedButton(
                        selected = tuning.preset == p,
                        onClick = { set(TouchTuning.preset(p, prefs.customTouchTuning).copy(showZones = tuning.showZones)) },
                        shape = SegmentedButtonDefaults.itemShape(i, presets.size),
                        icon = {},
                    ) {
                        Text(
                            stringResource(
                                when (p) {
                                    TouchPreset.CASUAL -> R.string.tp_casual
                                    TouchPreset.COMPETITIVE -> R.string.tp_competitive
                                    TouchPreset.CUSTOM -> R.string.tp_custom_short
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.tp_zones), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                Switch(checked = tuning.showZones, onCheckedChange = { set(tuning.copy(showZones = it)) })
            }
            // Leitura
            val arrows = buildString {
                if (PadInput.UP in dirs) append("↑")
                if (PadInput.DOWN in dirs) append("↓")
                if (PadInput.LEFT in dirs) append("←")
                if (PadInput.RIGHT in dirs) append("→")
            }.let {
                when (it) {
                    "↑←" -> "↖"
                    "↑→" -> "↗"
                    "↓←" -> "↙"
                    "↓→" -> "↘"
                    else -> it
                }
            }
            val stickTxt = if (stick.first != 0f || stick.second != 0f) "L ◎ %.0f%%".format(100 * kotlin.math.hypot(stick.first, stick.second).coerceAtMost(1f)) else ""
            val rstickTxt = if (rightStick.first != 0f || rightStick.second != 0f) "R ◎ %.0f%%".format(100 * kotlin.math.hypot(rightStick.first, rightStick.second).coerceAtMost(1f)) else ""
            val now = listOf(arrows, stickTxt, rstickTxt).filter { it.isNotEmpty() } + held.map { names[it] ?: it }
            Text(
                if (now.isEmpty()) stringResource(R.string.tp_try_hint) else now.joinToString("  ·  "),
                style = if (now.isEmpty()) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleMedium,
                fontWeight = if (now.isEmpty()) FontWeight.Normal else FontWeight.Bold,
                color = if (now.isEmpty()) cs.onSurfaceVariant else cs.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            )
            lastCombo?.let {
                Text(
                    stringResource(R.string.tp_try_combo, it),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
