package com.dfdx047.dragonfury.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dfdx047.dragonfury.R
import com.dfdx047.dragonfury.data.DisplayRates
import com.dfdx047.dragonfury.data.Game
import com.dfdx047.dragonfury.data.GameConfig
import com.dfdx047.dragonfury.data.ScreenFit
import com.dfdx047.dragonfury.ui.LauncherViewModel
import com.dfdx047.dragonfury.ui.components.Level
import com.dfdx047.dragonfury.ui.components.SectionCard
import com.dfdx047.dragonfury.ui.components.SettingDropdown
import com.dfdx047.dragonfury.ui.components.SettingSegmented
import com.dfdx047.dragonfury.ui.components.SettingSlider
import com.dfdx047.dragonfury.ui.components.SettingSwitch
import com.dfdx047.dragonfury.ui.components.StatusLine
import kotlin.math.roundToInt

/**
 * Aba Desempenho: tudo o que pesa na GPU (FPS, resolucao interna, efeitos do jogo,
 * filtros de imagem, proporcao). As otimizacoes internas do renderizador estao na Depuracao. Tudo vai para o
 * dbz3_user.toml (GameConfig), lido pelo jogo no arranque.
 */
@Composable
fun PerformanceScreen(vm: LauncherViewModel) {
    val c = vm.config

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // ------------------------------------------------------------ desempenho
        SectionCard(stringResource(R.string.settings_performance), Icons.Filled.Speed) {
            // Renderizador (30/10, decisao do dono): Auto = o Renut em todas as GPUs; o Xenia so por escolha do jogador.
            SettingSegmented(
                title = stringResource(R.string.perf_renderer),
                subtitle = stringResource(R.string.perf_renderer_sub),
                options = listOf(
                    "auto" to stringResource(R.string.perf_renderer_auto),
                    "renut" to "Renut",
                    "xenos" to "Xenia",
                ),
                selected = c.renderer,
                onSelect = { v -> vm.updateConfig { it.copy(renderer = v) } },
            )
            // 30 grava dbz3_frame_cap = 30 e dbz3_frameskip = 1; 120 (interpolado, patch 0057) grava
            // dbz3_frame_interpolation e a tela passa a 120 Hz. As opcoes de 120 so aparecem em
            // telas de 110 Hz ou mais (DisplayRates).
            val context = LocalContext.current
            val maxHz = remember { DisplayRates.maxRefreshHz(context) }
            val has120 = maxHz >= DisplayRates.MIN_120_HZ
            val fps = when {
                c.frameInterp && has120 -> 120
                c.frameCap == 30 -> 30
                else -> 60
            }
            SettingSegmented(
                title = stringResource(R.string.perf_fps_title),
                subtitle = stringResource(R.string.perf_fps_sub),
                options = buildList {
                    add(30 to "30 FPS")
                    add(60 to "60 FPS")
                    if (has120) add(120 to stringResource(R.string.perf_fps_120_interp))
                },
                selected = fps,
                onSelect = { v ->
                    vm.updateConfig {
                        when (v) {
                            30 -> it.copy(frameCap = 30, frameInterp = false)
                            120 -> it.copy(frameCap = 60, frameInterp = true)
                            else -> it.copy(frameCap = 60, frameInterp = false)
                        }
                    }
                },
            )
            // Resolucao: a altura em que o jogo e desenhado. 360p/540p (abaixo de 1x, patch 0055), 720p x 1-3 e,
            // so no Renut, 1080p (escala 3/2 do render_scale.h).
            SettingDropdown(
                title = stringResource(R.string.settings_resolution),
                subtitle = stringResource(R.string.perf_resolution_sub),
                options = buildList {
                    add((1 to GameConfig.SCREEN_PERCENT) to stringResource(R.string.perf_resolution_screen,
                        if (c.useRenut) ScreenFit.renutHeight(c.letterbox && !c.wideOn) else ScreenFit.xeniaPercent(c.letterbox) * 720 / 100))
                    add((1 to 50) to "360p")
                    add((1 to 75) to "540p")
                    add((1 to 100) to "720p")
                    if (c.useRenut) add((1 to GameConfig.PERCENT_1080) to "1080p")
                    add((2 to 100) to "1440p")
                    add((3 to 100) to "2160p")
                },
                selected = c.resolutionChoice,
                onSelect = { v -> vm.updateConfig { it.withResolution(v) } },
            )
            if (c.resolutionScale >= 3) StatusLine(stringResource(R.string.settings_resolution_warn), Level.WARN)
            SettingSwitch(stringResource(R.string.settings_show_fps), checked = c.showFps) { on -> vm.updateConfig { it.copy(showFps = on) } }
        }

        // ------------------------------------------------------------------ tela
        SectionCard(stringResource(R.string.perf_display_title), Icons.Filled.PhotoSizeSelectLarge) {
            // Proporcao: Original (16:9 com barras) ou Esticar. O ultrawide e um interruptor a parte (0.8), para
            // combinar com qualquer resolucao (720p + ultrawide fica leve).
            SettingSegmented(
                title = stringResource(R.string.settings_aspect),
                subtitle = stringResource(R.string.perf_aspect_sub),
                options = listOf(true to stringResource(R.string.aspect_original), false to stringResource(R.string.aspect_stretch)),
                selected = c.letterbox,
                onSelect = { v -> vm.updateConfig { it.copy(letterbox = v) } },
            )
            if (c.wideAvailable) {
                SettingSwitch(
                    stringResource(R.string.perf_ultrawide),
                    stringResource(R.string.perf_ultrawide_sub),
                    checked = c.widescreen,
                ) { on -> vm.updateConfig { it.copy(widescreen = on) } }
            }
        }

        // ------------------------------------------------------- efeitos do jogo
        SectionCard(
            stringResource(R.string.perf_effects_title),
            Icons.Filled.BlurOn,
            subtitle = stringResource(R.string.perf_effects_sub),
        ) {
            SettingSwitch(
                stringResource(R.string.fx_bloom),
                stringResource(R.string.fx_bloom_sub),
                checked = c.fxBloom,
                enabled = c.rtDirect || c.useRenut,
            ) { on -> vm.updateConfig { it.copy(fxBloom = on) } }
            SettingSwitch(
                stringResource(R.string.fx_dof),
                stringResource(R.string.fx_dof_sub),
                checked = c.fxDof,
                enabled = c.rtDirect || c.useRenut,
            ) { on -> vm.updateConfig { it.copy(fxDof = on) } }
            SettingSwitch(
                stringResource(R.string.fx_fxaa),
                stringResource(R.string.fx_fxaa_sub),
                checked = c.fxFxaa,
                enabled = c.rtDirect || c.useRenut,
            ) { on -> vm.updateConfig { it.copy(fxFxaa = on) } }
            if (!c.rtDirect && !c.useRenut) StatusLine(stringResource(R.string.fx_needs_rt_direct), Level.WARN)
        }

        // ---------------------------------------------------------------- imagem
        SectionCard(stringResource(R.string.settings_image), Icons.Filled.Wallpaper) {
            SettingSegmented(
                title = stringResource(R.string.settings_filter),
                subtitle = stringResource(R.string.settings_filter_sub),
                options = listOf("bilinear" to "Bilinear", "cas" to "AMD CAS", "fsr" to "AMD FSR 1"),
                selected = c.presentEffect,
                onSelect = { v -> vm.updateConfig { it.copy(presentEffect = v) } },
            )
            if (c.presentEffect == "fsr") {
                if (!c.useRenut) {
                    SettingDropdown(
                        title = stringResource(R.string.settings_fsr_mode),
                        subtitle = stringResource(R.string.settings_fsr_mode_sub),
                        options = listOf(
                            "native" to stringResource(R.string.fsr_native),
                            "quality" to stringResource(R.string.fsr_quality),
                            "balanced" to stringResource(R.string.fsr_balanced),
                            "performance" to stringResource(R.string.fsr_performance),
                            "ultra_performance" to stringResource(R.string.fsr_ultra),
                        ),
                        selected = c.fsrRender,
                        onSelect = { v -> vm.updateConfig { it.copy(fsrRender = v) } },
                    )
                }
                SettingSlider(
                    title = stringResource(R.string.settings_fsr_sharpness),
                    value = (2.0 - c.fsrSharpness).toFloat(),
                    range = 0f..2f,
                    label = { v -> "${(v / 2f * 100).roundToInt()}%" },
                ) { v -> vm.updateConfig { it.copy(fsrSharpness = (2.0 - v).coerceIn(0.0, 2.0)) } }
            }
            if (c.presentEffect == "cas") {
                SettingSlider(
                    title = stringResource(R.string.settings_cas_sharpness),
                    value = c.casSharpness.toFloat(),
                    range = 0f..1f,
                    label = { v -> "${(v * 100).roundToInt()}%" },
                ) { v -> vm.updateConfig { it.copy(casSharpness = v.toDouble()) } }
            }
            // Opcoes exclusivas do presenter/GPU do Xenia (no Renut nao tem efeito).
            if (!c.useRenut) {
                HorizontalDivider()
                SettingDropdown(
                    title = stringResource(R.string.settings_aa),
                    options = listOf(
                        "none" to stringResource(R.string.off),
                        "fxaa" to "FXAA",
                        "fxaa_extreme" to "FXAA Extreme",
                    ),
                    selected = c.fxaa,
                    onSelect = { v -> vm.updateConfig { it.copy(fxaa = v) } },
                )
                SettingSwitch(
                    stringResource(R.string.settings_msaa),
                    stringResource(R.string.settings_msaa_sub),
                    checked = c.msaa2x,
                ) { on -> vm.updateConfig { it.copy(msaa2x = on) } }
                SettingDropdown(
                    title = stringResource(R.string.settings_aniso),
                    options = listOf(0 to stringResource(R.string.off), 1 to "1x", 2 to "2x", 3 to "4x", 4 to "8x", 5 to "16x"),
                    selected = c.anisotropic,
                    onSelect = { v -> vm.updateConfig { it.copy(anisotropic = v) } },
                )
                SettingSwitch(stringResource(R.string.settings_dither), stringResource(R.string.settings_dither_sub), checked = c.dither) { on ->
                    vm.updateConfig { it.copy(dither = on) }
                }
            }
            if (vm.game == Game.B3) {
                if (c.useRenut) HorizontalDivider()
                SettingSlider(
                    title = stringResource(R.string.settings_rim_light),
                    subtitle = stringResource(R.string.settings_rim_light_sub),
                    value = c.rimLight.toFloat(),
                    range = 0f..1f,
                    label = { v -> "${(v * 100).roundToInt()}%" },
                ) { v -> vm.updateConfig { it.copy(rimLight = v.toDouble()) } }
            }
        }

    }
}
