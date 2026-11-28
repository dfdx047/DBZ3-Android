package com.dfdx047.dragonfury.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import com.dfdx047.dragonfury.data.DualZone
import com.dfdx047.dragonfury.ui.components.HintButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dfdx047.dragonfury.R
import com.dfdx047.dragonfury.controls.ControlLayoutStore
import com.dfdx047.dragonfury.controls.ControlsEditorActivity
import com.dfdx047.dragonfury.data.ButtonBadge
import com.dfdx047.dragonfury.data.ControlStyle
import com.dfdx047.dragonfury.data.Directional
import com.dfdx047.dragonfury.data.Haptic
import com.dfdx047.dragonfury.data.StickMode
import com.dfdx047.dragonfury.data.TouchMode
import com.dfdx047.dragonfury.data.TouchPreset
import com.dfdx047.dragonfury.data.TouchTuning
import com.dfdx047.dragonfury.ui.LauncherViewModel
import com.dfdx047.dragonfury.ui.components.SectionCard
import com.dfdx047.dragonfury.ui.components.SettingDropdown
import com.dfdx047.dragonfury.ui.components.SettingSegmented
import com.dfdx047.dragonfury.ui.components.SettingSlider
import com.dfdx047.dragonfury.ui.components.SettingSwitch
import com.dfdx047.dragonfury.ui.components.TitleWithHint
import kotlin.math.roundToInt

/**
 * Aba Controles (0.8): controles na tela (quando aparecem, direcional, visual, opacidade, editor e o guia dos botoes),
 * o Toque Pro (modos Casual, Competitivo e Personalizado) e o comando fisico. As explicacoes ficam atras dos "?".
 */
@Composable
fun ControlsScreen(vm: LauncherViewModel) {
    val c = vm.config
    val context = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }
    var guide by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // ------------------------------------------------------ controles na tela
        SectionCard(stringResource(R.string.settings_controls), Icons.Filled.Gamepad, subtitle = stringResource(R.string.settings_touch_sub)) {
            SettingSegmented(
                title = stringResource(R.string.settings_touch),
                subtitle = stringResource(R.string.settings_touch_mode_sub),
                options = listOf(
                    TouchMode.AUTO to stringResource(R.string.touch_mode_auto),
                    TouchMode.ON to stringResource(R.string.touch_mode_on),
                    TouchMode.OFF to stringResource(R.string.touch_mode_off),
                ),
                selected = vm.touchMode,
                onSelect = vm::setTouchMode,
            )
            SettingSegmented(
                title = stringResource(R.string.ingame_directional),
                subtitle = stringResource(R.string.settings_directional_sub),
                options = listOf(
                    Directional.DPAD to stringResource(R.string.directional_dpad),
                    Directional.STICK to stringResource(R.string.directional_stick),
                    Directional.BOTH to stringResource(R.string.directional_both),
                ),
                selected = vm.directional,
                onSelect = vm::setDirectional,
            )
            SettingSwitch(
                stringResource(R.string.settings_right_stick),
                stringResource(R.string.settings_right_stick_sub),
                checked = vm.rightStick,
                onChange = vm::setRightStick,
            )
            SettingDropdown(
                title = stringResource(R.string.settings_touch_style),
                options = listOf(
                    ControlStyle.DRAGON to "Dragon Fury",
                    ControlStyle.XBOX to "Xbox",
                    ControlStyle.PLAYSTATION to "PlayStation",
                ),
                selected = vm.controlStyle,
                onSelect = vm::setControlStyle,
            )
            if (vm.controlStyle == ControlStyle.DRAGON) {
                SettingDropdown(
                    title = stringResource(R.string.ingame_badge),
                    options = listOf(
                        ButtonBadge.XBOX to "Xbox",
                        ButtonBadge.PLAYSTATION to "PlayStation",
                        ButtonBadge.NONE to stringResource(R.string.badge_none),
                    ),
                    selected = vm.buttonBadge,
                    onSelect = vm::setButtonBadge,
                )
            }
            SettingSlider(
                title = stringResource(R.string.settings_touch_opacity),
                value = vm.touchOpacity,
                range = 0.1f..1f,
                label = { v -> "${(v * 100).roundToInt()}%" },
            ) { v -> vm.setTouchOpacity(v) }
            SettingSwitch(
                stringResource(R.string.settings_pause_menus),
                stringResource(R.string.settings_pause_menus_sub),
                checked = vm.pauseOnMenus,
                onChange = vm::setPauseOnMenus,
            )
            FilledTonalButton(
                onClick = { context.startActivity(Intent(context, ControlsEditorActivity::class.java)) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Edit, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.settings_touch_edit))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { guide = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.MenuBook, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.guide_button), maxLines = 1)
                }
                OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.RestartAlt, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.reset), maxLines = 1)
                }
            }
        }

        TouchProSection(vm.touchTuning, onPreset = vm::selectTouchPreset, onChange = vm::updateTouchTuning)

        // --------------------------------------------------------- comando fisico
        SectionCard(stringResource(R.string.settings_physical_pad), Icons.Filled.SportsEsports) {
            SettingSlider(
                title = stringResource(R.string.settings_deadzone),
                value = c.deadzone.toFloat(),
                range = 0f..0.5f,
                label = { v -> "${(v * 100).roundToInt()}%" },
            ) { v -> vm.updateConfig { it.copy(deadzone = v.toDouble()) } }
            SettingSwitch(stringResource(R.string.settings_rumble), checked = c.rumble) { on -> vm.updateConfig { it.copy(rumble = on) } }
        }
    }

    if (guide) {
        val ps = vm.controlStyle == ControlStyle.PLAYSTATION ||
            (vm.controlStyle == ControlStyle.DRAGON && vm.buttonBadge == ButtonBadge.PLAYSTATION)
        ButtonGuide(playstation = ps, onDismiss = { guide = false })
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.settings_touch_reset_title)) },
            text = { Text(stringResource(R.string.settings_touch_reset_text)) },
            confirmButton = {
                TextButton(onClick = {
                    ControlLayoutStore.reset()
                    confirmReset = false
                }) { Text(stringResource(R.string.reset)) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * Toque Pro: o modo (Casual, Competitivo, Pessoal), o guia com animacoes e a area de teste. No Pessoal, tudo por
 * grupos (D-pad, analogico, botoes, aperto duplo, toque alterna, resposta), com previas desenhadas dos valores.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TouchProSection(t: TouchTuning, onPreset: (TouchPreset) -> Unit, onChange: (TouchTuning) -> Unit) {
    val context = LocalContext.current
    var guide by remember { mutableStateOf(false) }
    fun openTest() = context.startActivity(Intent(context, com.dfdx047.dragonfury.controls.TouchTestActivity::class.java))
    if (guide) TouchProGuide(t, onDismiss = { guide = false }, onTry = { guide = false; openTest() })

    SectionCard(stringResource(R.string.tp_title), Icons.Filled.TouchApp, subtitle = stringResource(R.string.tp_title_sub)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { guide = true },
                modifier = Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Filled.MenuBook, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.tp_how), maxLines = 1)
            }
            FilledTonalButton(
                onClick = ::openTest,
                modifier = Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Filled.TouchApp, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.tp_try), maxLines = 1)
            }
        }
        SettingSegmented(
            title = stringResource(R.string.tp_mode),
            subtitle = stringResource(R.string.tp_mode_sub),
            options = listOf(
                TouchPreset.CASUAL to stringResource(R.string.tp_casual),
                TouchPreset.COMPETITIVE to stringResource(R.string.tp_competitive),
                TouchPreset.CUSTOM to stringResource(R.string.tp_custom_short),
            ),
            selected = t.preset,
            onSelect = onPreset,
        )
        SettingSwitch(stringResource(R.string.tp_zones), stringResource(R.string.tp_zones_sub), checked = t.showZones) {
            onChange(t.copy(showZones = it))
        }
        if (t.preset != TouchPreset.CUSTOM) {
            // Resumo do modo pronto e um atalho para partir dele.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "D-pad ${t.dpadDiagonal}°",
                    "${stringResource(R.string.tp_dpad_dead)} ${t.dpadDead}%",
                    "${stringResource(R.string.tp_hit)} ${t.hitArea}%",
                    stringResource(if (t.dualZone == DualZone.NARROW) R.string.tp_zone_narrow else R.string.tp_zone_normal),
                ).forEach { SummaryPill(it) }
            }
            TextButton(onClick = { onChange(t.copy(preset = TouchPreset.CUSTOM)) }) {
                Icon(Icons.Filled.Tune, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.tp_customize_from))
            }
            return@SectionCard
        }
        fun set(n: TouchTuning) = onChange(n.copy(preset = TouchPreset.CUSTOM))

        // ------------------------------------------------------------- D-pad
        TpGroup(stringResource(R.string.tp_g_dpad)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SettingSlider(
                        title = stringResource(R.string.tp_dpad_diag),
                        subtitle = stringResource(R.string.tp_dpad_diag_sub),
                        value = t.dpadDiagonal.toFloat(),
                        range = 10f..70f,
                        steps = 11,
                        label = { v -> "${v.roundToInt()}°" },
                    ) { v -> set(t.copy(dpadDiagonal = (v / 5f).roundToInt() * 5)) }
                    SettingSlider(
                        title = stringResource(R.string.tp_dpad_dead),
                        subtitle = stringResource(R.string.tp_dpad_dead_sub),
                        value = t.dpadDead.toFloat(),
                        range = 0f..45f,
                        steps = 8,
                        label = { v -> "${v.roundToInt()}%" },
                    ) { v -> set(t.copy(dpadDead = (v / 5f).roundToInt() * 5)) }
                }
                DpadPreview(t.dpadDiagonal, t.dpadDead, Modifier.padding(start = 10.dp).size(92.dp))
            }
            SettingSlider(
                title = stringResource(R.string.tp_dpad_reach),
                subtitle = stringResource(R.string.tp_dpad_reach_sub),
                value = t.dpadReach.toFloat(),
                range = 100f..180f,
                steps = 15,
                label = { v -> "${v.roundToInt()}%" },
            ) { v -> set(t.copy(dpadReach = (v / 5f).roundToInt() * 5)) }
        }

        // -------------------------------------------------------- analogico
        TpGroup(stringResource(R.string.tp_g_stick), stringResource(R.string.tp_g_stick_sub)) {
            SettingSegmented(
                title = stringResource(R.string.tp_stick),
                subtitle = stringResource(R.string.tp_stick_sub),
                options = listOf(
                    StickMode.FIXED to stringResource(R.string.tp_stick_fixed),
                    StickMode.FLOATING to stringResource(R.string.tp_stick_floating),
                    StickMode.DYNAMIC to stringResource(R.string.tp_stick_dynamic),
                ),
                selected = t.stickMode,
                onSelect = { set(t.copy(stickMode = it)) },
            )
            SettingSlider(
                title = stringResource(R.string.tp_stick_dead),
                value = t.stickDead.toFloat(),
                range = 0f..40f,
                steps = 7,
                label = { v -> "${v.roundToInt()}%" },
            ) { v -> set(t.copy(stickDead = (v / 5f).roundToInt() * 5)) }
            SettingSlider(
                title = stringResource(R.string.tp_stick_range),
                subtitle = stringResource(R.string.tp_stick_range_sub),
                value = t.stickRange.toFloat(),
                range = 40f..100f,
                steps = 11,
                label = { v -> "${v.roundToInt()}%" },
            ) { v -> set(t.copy(stickRange = (v / 5f).roundToInt() * 5)) }
        }

        // ------------------------------------------------------------ botoes
        TpGroup(stringResource(R.string.tp_g_buttons)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SettingSlider(
                        title = stringResource(R.string.tp_hit),
                        subtitle = stringResource(R.string.tp_hit_sub),
                        value = t.hitArea.toFloat(),
                        range = 90f..170f,
                        steps = 15,
                        label = { v -> "${v.roundToInt()}%" },
                    ) { v -> set(t.copy(hitArea = (v / 5f).roundToInt() * 5)) }
                }
                HitPreview(t.hitArea, Modifier.padding(start = 10.dp).size(64.dp))
            }
            SettingSwitch(stringResource(R.string.tp_slide), stringResource(R.string.tp_slide_sub), checked = t.slide) { set(t.copy(slide = it)) }
        }

        // ------------------------------------------------------ aperto duplo
        TpGroup(stringResource(R.string.tp_dual)) {
            SettingSwitch(stringResource(R.string.tp_dual_on), stringResource(R.string.tp_dual_sub), checked = t.dualPress) { set(t.copy(dualPress = it)) }
            if (t.dualPress) {
                SettingSegmented(
                    title = stringResource(R.string.tp_dual_zone),
                    subtitle = stringResource(R.string.tp_dual_zone_sub),
                    options = listOf(
                        DualZone.NARROW to stringResource(R.string.tp_zone_narrow),
                        DualZone.NORMAL to stringResource(R.string.tp_zone_normal),
                        DualZone.WIDE to stringResource(R.string.tp_zone_wide),
                    ),
                    selected = t.dualZone,
                    onSelect = { set(t.copy(dualZone = it)) },
                )
                TitleWithHint(stringResource(R.string.tp_dual_buttons), stringResource(R.string.tp_dual_buttons_sub))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TouchTuning.DUAL_CANDIDATES.forEach { id ->
                        val on = id !in t.dualExclude
                        FilterChip(
                            selected = on,
                            onClick = { set(t.copy(dualExclude = if (on) t.dualExclude + id else t.dualExclude - id)) },
                            label = { Text(stringResource(buttonName(id))) },
                        )
                    }
                }
            }
        }

        // ----------------------------------------------------- toque alterna
        TpGroup(stringResource(R.string.tp_toggle), stringResource(R.string.tp_toggle_sub)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TouchTuning.TOGGLE_CANDIDATES.forEach { id ->
                    val on = id in t.toggles
                    FilterChip(
                        selected = on,
                        onClick = { set(t.copy(toggles = if (on) t.toggles - id else t.toggles + id)) },
                        label = { Text(stringResource(buttonName(id))) },
                    )
                }
            }
        }

        // ---------------------------------------------------------- resposta
        TpGroup(stringResource(R.string.tp_haptic)) {
            SettingSegmented(
                title = "",
                options = listOf(
                    Haptic.OFF to stringResource(R.string.tp_haptic_off),
                    Haptic.LIGHT to stringResource(R.string.tp_haptic_light),
                    Haptic.STRONG to stringResource(R.string.tp_haptic_strong),
                ),
                selected = t.haptic,
                onSelect = { set(t.copy(haptic = it)) },
            )
            if (t.haptic != Haptic.OFF) {
                SettingSwitch(stringResource(R.string.tp_slide_haptic), checked = t.slideHaptic) { set(t.copy(slideHaptic = it)) }
            }
        }

        // Recomecar o Pessoal com os valores de um modo pronto.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.RestartAlt, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(R.string.tp_restart_from),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp).weight(1f),
            )
            TextButton(onClick = { set(TouchTuning.CASUAL.copy(showZones = t.showZones)) }) { Text(stringResource(R.string.tp_casual)) }
            TextButton(onClick = { set(TouchTuning.COMPETITIVE.copy(showZones = t.showZones)) }) { Text(stringResource(R.string.tp_competitive)) }
        }
    }
}

private fun buttonName(id: String): Int = when (id) {
    "punch" -> R.string.guide_punch
    "kick" -> R.string.guide_kick
    "ki" -> R.string.guide_ki
    "guard" -> R.string.guide_guard
    "charge" -> R.string.guide_charge
    "grab" -> R.string.guide_grab
    "transform" -> R.string.guide_transform
    "hyper" -> R.string.guide_hyper
    else -> R.string.guide_counter
}

/** Um grupo do Personalizado: um rotulo pequeno na cor de destaque e os ajustes, num fundo um pouco mais claro. */
@Composable
private fun TpGroup(title: String, hint: String? = null, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            if (hint != null) HintButton(hint, title)
        }
        content()
    }
}

@Composable
private fun SummaryPill(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}
