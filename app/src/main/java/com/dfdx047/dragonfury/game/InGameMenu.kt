@file:OptIn(ExperimentalMaterial3Api::class)

package com.dfdx047.dragonfury.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import com.dfdx047.dragonfury.R
import com.dfdx047.dragonfury.controls.ControlsEditor
import com.dfdx047.dragonfury.controls.LayoutKind
import com.dfdx047.dragonfury.data.AppLog
import com.dfdx047.dragonfury.data.ButtonBadge
import com.dfdx047.dragonfury.data.ControlStyle
import com.dfdx047.dragonfury.data.Directional
import com.dfdx047.dragonfury.data.GameConfig
import com.dfdx047.dragonfury.data.LauncherPrefs
import com.dfdx047.dragonfury.data.LogExporter
import com.dfdx047.dragonfury.data.TouchMode
import com.dfdx047.dragonfury.ui.theme.DfColors
import com.dfdx047.dragonfury.ui.theme.LogoStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * O GameActivity e um SDLActivity (Activity simples, sem Lifecycle do AndroidX).
 * Para pôr um ComposeView por cima do jogo basta um "dono" de lifecycle e de
 * saved state sempre ativo.
 */
class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)

    init {
        savedState.performAttach()
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}

enum class InGameScreen { CLOSED, MENU, EDITOR }

/** Ações do menu, implementadas pelo GameOverlay. */
interface InGameActions {
    fun resume()
    fun openEditor()
    fun closeEditor()
    fun isInBattle(): Boolean
    /** Layout dos controles por toque em uso agora (luta, menus ou mapa do Dragon Universe). */
    fun currentLayoutKind(): LayoutKind = if (isInBattle()) LayoutKind.GAMEPLAY else LayoutKind.MENU
    fun applyAppearance()
    fun exitToLauncher()
    /** Pede ao runtime uma captura de frames (logs/capture, ficheiros .dfc) para o renderizador nativo. */
    fun captureFrames()
    /** Autoteste do render (RenderSelfTest): so numa luta. Devolve false se nao deu para comecar. */
    fun startSelfTest(): Boolean = false
}

/**
 * Menu do jogo (Voltar, Select + Start ou os botoes na tela). 0.8: um painel a esquerda, com as abas numa coluna
 * (Jogo, Video, Som, Controles, Depuracao) e o jogo visivel ao lado (tocar fora continua). Cores do tema do launcher
 * (Dragon Fury ou Material You, claro ou escuro), explicacoes atras do "?". So as opcoes que mudam ao vivo; resolucao,
 * renderizador, MSAA e idioma ficam no launcher. Comando: LB/RB abas, setas linhas e valores, A confirma, B volta.
 */
@Composable
fun InGameOverlay(screen: InGameScreen, prefs: LauncherPrefs, actions: InGameActions, nav: MenuNav) {
    when (screen) {
        InGameScreen.CLOSED -> Unit
        InGameScreen.EDITOR -> ControlsEditor(
            prefs,
            overGame = true,
            initialKind = actions.currentLayoutKind(),
        ) { actions.closeEditor() }
        InGameScreen.MENU -> Box(Modifier.fillMaxSize()) {
            // O resto da tela: o jogo um pouco escurecido; um toque continua.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) { actions.resume() },
            )
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                val w = minOf(440.dp, maxWidth * 0.62f).coerceAtLeast(minOf(maxWidth, 320.dp))
                GameMenuPanel(prefs, actions, nav, Modifier.width(w).fillMaxHeight())
            }
        }
    }
}

private enum class MenuTab(val title: Int, val icon: ImageVector) {
    GAME(R.string.ingame_tab_game, Icons.Filled.SportsEsports),
    VIDEO(R.string.ingame_tab_video, Icons.Filled.Tv),
    AUDIO(R.string.ingame_tab_audio, Icons.Filled.VolumeUp),
    CONTROLS(R.string.ingame_tab_controls, Icons.Filled.Gamepad),
    DEBUG(R.string.ingame_tab_debug, Icons.Filled.BugReport),
}

@Composable
private fun GameMenuPanel(prefs: LauncherPrefs, actions: InGameActions, nav: MenuNav, modifier: Modifier) {
    val context = LocalContext.current
    var c by remember { mutableStateOf(GameConfig.load()) }
    fun set(next: GameConfig, cvars: Map<String, String>) {
        c = next
        NativeGameState.setCvars(cvars)
        AppLog.i(R.string.log_menu, cvars.entries.joinToString { "${it.key}=${it.value}" })
    }
    fun pct(x: Float) = "${(x * 100).roundToInt()}%"
    var touchMode by remember { mutableStateOf(prefs.touchMode) }
    var directional by remember { mutableStateOf(prefs.directional) }
    var rightStick by remember { mutableStateOf(prefs.rightStick) }
    var style by remember { mutableStateOf(prefs.controlStyle) }
    var badge by remember { mutableStateOf(prefs.buttonBadge) }
    var opacity by remember { mutableFloatStateOf(prefs.touchOpacity) }
    var tpPreset by remember { mutableStateOf(prefs.touchTuning.preset) }
    var zones by remember { mutableStateOf(prefs.touchTuning.showZones) }
    var confirmExit by remember { mutableStateOf(false) }
    var selfTestRefused by remember { mutableStateOf(false) }
    var logStatus by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val tabs = MenuTab.entries
    nav.tabCount = tabs.size
    val tab = tabs[nav.tab.intValue.coerceIn(0, tabs.size - 1)]
    val off = stringResource(R.string.off)

    // ------------------------------------------------------------ linhas de cada aba
    val items: List<MItem> = when (tab) {
        MenuTab.GAME -> listOf(
            MItem.Action(stringResource(R.string.ingame_resume), accent = true) { actions.resume() },
            MItem.Action(stringResource(R.string.ingame_edit_touch)) { actions.openEditor() },
            MItem.Action(
                stringResource(if (confirmExit) R.string.ingame_exit_confirm else R.string.ingame_exit),
                hint = stringResource(R.string.ingame_restart_note),
            ) { if (confirmExit) actions.exitToLauncher() else confirmExit = true },
        )
        MenuTab.VIDEO -> buildList {
            // FPS como no launcher: 30, 60 e, so em telas de 110 Hz ou mais, 120 interpolado. Ao vivo: o present le
            // dbz3_frame_interpolation a cada frame e a tela muda de taxa aqui.
            val has120 = remember { com.dfdx047.dragonfury.data.DisplayRates.maxRefreshHz(context) >=
                com.dfdx047.dragonfury.data.DisplayRates.MIN_120_HZ }
            val fpsValues = if (has120) listOf(30, 60, 120) else listOf(30, 60)
            val fps = when {
                c.frameInterp && has120 -> 120
                c.frameCap == 30 -> 30
                else -> 60
            }
            add(
                MItem.Choice(
                    stringResource(R.string.perf_fps_title),
                    fpsValues.map { if (it == 120) "120" else "$it" },
                    fpsValues.indexOf(fps).let { if (it < 0) 1 else it },
                    hint = stringResource(R.string.perf_fps_sub),
                ) {
                    val v = fpsValues[it]
                    val next = c.copy(frameCap = if (v == 30) 30 else 60, frameInterp = v == 120)
                    set(next, mapOf(
                        "dbz3_frame_cap" to (if (v == 30) 30 else 60).toString(),
                        "dbz3_frameskip" to (if (v == 30) 1 else 0).toString(),
                        "dbz3_frame_interpolation" to (v == 120).toString(),
                    ))
                    (context as? GameActivity)?.requestDisplayRate(next.outputHz)
                },
            )
            add(MItem.Toggle(stringResource(R.string.settings_show_fps), c.showFps) {
                set(c.copy(showFps = it), mapOf("dbz3_show_fps" to it.toString()))
            })
            // Ao vivo: present_letterbox, swordman_aspect e dbz3_widescreen sao lidos a cada quadro.
            add(
                MItem.Choice(
                    stringResource(R.string.settings_aspect),
                    listOf(stringResource(R.string.aspect_original), stringResource(R.string.aspect_stretch)),
                    if (c.letterbox) 0 else 1,
                    hint = stringResource(R.string.perf_aspect_sub),
                ) {
                    val n = c.copy(letterbox = it == 0)
                    set(n, n.aspectToml())
                },
            )
            if (c.wideAvailable) {
                add(MItem.Toggle(stringResource(R.string.perf_ultrawide), c.widescreen, hint = stringResource(R.string.perf_ultrawide_sub)) {
                    val n = c.copy(widescreen = it)
                    set(n, n.aspectToml())
                })
            }
            val effects = listOf("bilinear", "cas", "fsr")
            add(
                MItem.Choice(
                    stringResource(R.string.settings_filter),
                    listOf("Bilinear", "CAS", "FSR 1"),
                    effects.indexOf(c.presentEffect).coerceAtLeast(0),
                    hint = stringResource(R.string.settings_filter_sub),
                ) { set(c.copy(presentEffect = effects[it]), mapOf("dbz3_present_effect" to effects[it])) },
            )
            if (c.presentEffect == "fsr") {
                add(
                    MItem.Slider(
                        stringResource(R.string.settings_fsr_sharpness),
                        (2.0 - c.fsrSharpness).toFloat(), 0f..2f, 0.1f, { "${(it / 2f * 100).roundToInt()}%" },
                    ) {
                        val red = (2.0 - it).coerceIn(0.0, 2.0)
                        set(c.copy(fsrSharpness = red), mapOf("dbz3_fsr_sharpness" to TomlNum.d(red)))
                    },
                )
            }
            if (c.presentEffect == "cas") {
                add(
                    MItem.Slider(stringResource(R.string.settings_cas_sharpness), c.casSharpness.toFloat(), 0f..1f, 0.05f, ::pct) {
                        set(c.copy(casSharpness = it.toDouble()), mapOf("dbz3_cas_sharpness" to TomlNum.d(it.toDouble())))
                    },
                )
            }
            if (!c.useRenut) {
                val aa = listOf("none", "fxaa", "fxaa_extreme")
                add(
                    MItem.Choice(stringResource(R.string.settings_aa), listOf(off, "FXAA", "FXAA+"), aa.indexOf(c.fxaa).coerceAtLeast(0)) {
                        set(c.copy(fxaa = aa[it]), mapOf("dbz3_fxaa" to aa[it]))
                    },
                )
            }
            // Efeitos do jogo (antes uma aba so para eles).
            val fxOn = c.rtDirect || c.useRenut
            add(MItem.Toggle(stringResource(R.string.fx_bloom), c.fxBloom, enabled = fxOn, hint = stringResource(R.string.fx_bloom_sub)) {
                set(c.copy(fxBloom = it), mapOf("dbz3_fx_bloom" to it.toString()))
            })
            add(MItem.Toggle(stringResource(R.string.fx_dof), c.fxDof, enabled = fxOn, hint = stringResource(R.string.fx_dof_sub)) {
                set(c.copy(fxDof = it), mapOf("dbz3_fx_dof" to it.toString()))
            })
            add(MItem.Toggle(stringResource(R.string.fx_fxaa), c.fxFxaa, enabled = fxOn, hint = stringResource(R.string.fx_fxaa_sub)) {
                set(c.copy(fxFxaa = it), mapOf("dbz3_fx_fxaa" to it.toString()))
            })
            if (com.dfdx047.dragonfury.data.AppPaths.game == com.dfdx047.dragonfury.data.Game.B3) {
                add(
                    MItem.Slider(
                        stringResource(R.string.settings_rim_light), c.rimLight.toFloat(), 0f..1f, 0.05f, ::pct,
                        hint = stringResource(R.string.settings_rim_light_sub),
                    ) {
                        set(c.copy(rimLight = it.toDouble()), mapOf("dbz3_hd_rim_light" to TomlNum.d(it.toDouble())))
                    },
                )
            }
        }
        MenuTab.AUDIO -> listOf(
            MItem.Slider(stringResource(R.string.settings_volume), c.masterVolume.toFloat(), 0f..1f, 0.05f, ::pct) {
                set(c.copy(masterVolume = it.toDouble()), mapOf("dbz3_master_volume" to TomlNum.d(it.toDouble())))
            },
            MItem.Toggle(stringResource(R.string.settings_mute), c.mute) {
                set(c.copy(mute = it), mapOf("dbz3_mute" to it.toString()))
            },
        )
        MenuTab.CONTROLS -> buildList {
            val modes = listOf(TouchMode.AUTO, TouchMode.ON, TouchMode.OFF)
            add(
                MItem.Choice(
                    stringResource(R.string.ingame_touch_mode),
                    listOf(stringResource(R.string.touch_mode_auto), stringResource(R.string.touch_mode_on), stringResource(R.string.touch_mode_off)),
                    modes.indexOf(touchMode).coerceAtLeast(0),
                    hint = stringResource(R.string.settings_touch_mode_sub),
                ) {
                    touchMode = modes[it]
                    prefs.touchMode = modes[it]
                    actions.applyAppearance()
                },
            )
            // Toque Pro (0.8): o modo pronto; o Personalizado so se ajusta no launcher (aba Controles).
            val presets = com.dfdx047.dragonfury.data.TouchPreset.entries
            add(
                MItem.Choice(
                    stringResource(R.string.tp_title),
                    listOf(stringResource(R.string.tp_casual), stringResource(R.string.tp_competitive), stringResource(R.string.tp_custom_short)),
                    presets.indexOf(tpPreset).coerceAtLeast(0),
                    hint = stringResource(R.string.tp_mode_sub),
                ) {
                    tpPreset = presets[it]
                    prefs.touchTuning = com.dfdx047.dragonfury.data.TouchTuning.preset(presets[it], prefs.customTouchTuning)
                        .copy(showZones = zones)
                    actions.applyAppearance()
                },
            )
            add(MItem.Toggle(stringResource(R.string.tp_zones), zones, hint = stringResource(R.string.tp_zones_sub)) {
                zones = it
                prefs.touchTuning = prefs.touchTuning.copy(showZones = it)
                actions.applyAppearance()
            })
            val dirs = listOf(Directional.DPAD, Directional.STICK, Directional.BOTH)
            add(
                MItem.Choice(
                    stringResource(R.string.ingame_directional),
                    listOf("D-pad", stringResource(R.string.directional_stick), stringResource(R.string.directional_both)),
                    dirs.indexOf(directional).coerceAtLeast(0),
                    hint = stringResource(R.string.settings_directional_sub),
                ) {
                    directional = dirs[it]
                    prefs.directional = dirs[it]
                    actions.applyAppearance()
                },
            )
            add(MItem.Toggle(stringResource(R.string.settings_right_stick), rightStick, hint = stringResource(R.string.settings_right_stick_sub)) {
                rightStick = it
                prefs.rightStick = it
                actions.applyAppearance()
            })
            val styles = listOf(ControlStyle.DRAGON, ControlStyle.XBOX, ControlStyle.PLAYSTATION)
            add(
                MItem.Choice(stringResource(R.string.settings_touch_style), listOf("Dragon", "Xbox", "PS"), styles.indexOf(style).coerceAtLeast(0)) {
                    style = styles[it]
                    prefs.controlStyle = styles[it]
                    actions.applyAppearance()
                },
            )
            if (style == ControlStyle.DRAGON) {
                val badges = listOf(ButtonBadge.XBOX, ButtonBadge.PLAYSTATION, ButtonBadge.NONE)
                add(
                    MItem.Choice(
                        stringResource(R.string.ingame_badge),
                        listOf("Xbox", "PS", stringResource(R.string.badge_none)),
                        badges.indexOf(badge).coerceAtLeast(0),
                    ) {
                        badge = badges[it]
                        prefs.buttonBadge = badges[it]
                        actions.applyAppearance()
                    },
                )
            }
            add(
                MItem.Slider(stringResource(R.string.settings_touch_opacity), opacity, 0.1f..1f, 0.05f, ::pct) {
                    opacity = it
                    prefs.touchOpacity = it
                    actions.applyAppearance()
                },
            )
            add(MItem.Toggle(stringResource(R.string.settings_rumble), c.rumble) {
                set(c.copy(rumble = it), mapOf("dbz3_rumble" to it.toString()))
            })
            add(MItem.Action(stringResource(R.string.ingame_edit_touch)) { actions.openEditor() })
        }
        MenuTab.DEBUG -> buildList {
            val saving = stringResource(R.string.ingame_saving)
            add(
                MItem.Action(stringResource(R.string.error_save_log), detail = logStatus, hint = stringResource(R.string.error_hint)) {
                    logStatus = saving
                    scope.launch {
                        logStatus = try {
                            val name = withContext(Dispatchers.IO) { LogExporter.export(context.applicationContext) }
                            context.getString(R.string.ingame_log_saved, name)
                        } catch (e: Exception) {
                            context.getString(R.string.ingame_log_failed)
                        }
                    }
                },
            )
            // Captura de frames (.dfc) e autoteste do render (dbz3_freeze_frame) sao exclusivos do modo emulado (Xenia).
            if (!c.useRenut) {
                add(MItem.Action(stringResource(R.string.ingame_capture)) { actions.captureFrames(); actions.resume() })
                add(
                    MItem.Action(
                        stringResource(R.string.ingame_selftest),
                        detail = if (selfTestRefused) stringResource(R.string.ingame_selftest_refused) else null,
                        hint = stringResource(R.string.ingame_selftest_only_fight),
                    ) { selfTestRefused = !actions.startSelfTest() },
                )
            }
        }
    }
    SideEffect {
        nav.items = items
        nav.onBack = {
            if (confirmExit) {
                confirmExit = false
                true
            } else {
                false
            }
        }
    }
    // A confirmacao de saida so vale na aba Jogo.
    LaunchedEffect(tab) { if (tab != MenuTab.GAME) confirmExit = false }

    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
    // Entra deslizando da esquerda.
    val slideIn = remember { androidx.compose.animation.core.Animatable(-1f) }
    LaunchedEffect(Unit) { slideIn.animateTo(0f, androidx.compose.animation.core.tween(170)) }
    val pad = nav.padActive.value
    Row(
        modifier
            .graphicsLayer { translationX = slideIn.value * size.width }
            // Um toque em qualquer ponto do painel tira a borda do comando (a selecao fica para quem usa setas).
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        if (ev.type == androidx.compose.ui.input.pointer.PointerEventType.Press) nav.padActive.value = false
                    }
                }
            }
            .clip(shape)
            .background(cs.surface, shape)
            .border(1.dp, cs.outline.copy(alpha = 0.25f), shape)
            // Toques no vazio do painel ficam nele (sem isto atravessavam ate ao fundo, que continua o jogo).
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
            ) {}
            .windowInsetsPadding(WindowInsets.safeDrawing.only(androidx.compose.foundation.layout.WindowInsetsSides.Start + androidx.compose.foundation.layout.WindowInsetsSides.Vertical)),
    ) {
        // -------------------------------------------------------- abas (coluna)
        Column(
            Modifier
                .fillMaxHeight()
                .width(76.dp)
                .background(cs.surfaceContainer)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (pad) ShoulderHint("LB") { nav.switchTab(-1) }  // so com o comando em uso, como as dicas de baixo
            tabs.forEachIndexed { i, t ->
                val sel = t == tab
                Column(
                    Modifier
                        .width(70.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { nav.selectTab(i) }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(width = 48.dp, height = 28.dp)
                            .background(if (sel) cs.primary else Color.Transparent, RoundedCornerShape(50)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(t.icon, null, tint = if (sel) cs.onPrimary else cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        stringResource(t.title),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        color = if (sel) cs.primary else cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (pad) ShoulderHint("RB") { nav.switchTab(1) }  // so com o comando em uso, como as dicas de baixo
        }

        Column(Modifier.weight(1f).fillMaxHeight()) {
            // ---------------------------------------------------------- cabecalho
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(tab.title).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.primary,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                androidx.compose.material3.IconButton(onClick = { actions.resume() }) {
                    Icon(Icons.Filled.Close, stringResource(R.string.ingame_resume), tint = cs.onSurfaceVariant)
                }
            }

            // ------------------------------------------------------------- linhas
            val list = rememberLazyListState()
            val sel = nav.row.intValue
            LaunchedEffect(tab, sel) {
                val visible = list.layoutInfo.visibleItemsInfo
                val first = visible.firstOrNull()?.index ?: 0
                val last = visible.lastOrNull()?.index ?: 0
                if (visible.isEmpty() || sel <= first || sel >= last) list.animateScrollToItem((sel - 1).coerceAtLeast(0))
            }
            LazyColumn(
                state = list,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(items) { i, item ->
                    MenuRow(item, selected = pad && i == sel) { nav.row.intValue = i }
                }
                item { Spacer(Modifier.height(10.dp)) }
            }
            // Com o comando: os botoes do menu numa linha discreta em baixo.
            if (pad) {
                Text(
                    stringResource(R.string.ingame_nav_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().background(cs.surfaceContainer).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun ShoulderHint(text: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, cs.outline.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
    }
}

/**
 * Uma linha, nas cores do tema. Interruptores e acoes numa linha so; escolhas e sliders com o titulo em cima e o
 * controle por baixo, para caberem no painel estreito. A selecionada (comando) ganha a borda da cor de destaque.
 */
@Composable
private fun MenuRow(item: MItem, selected: Boolean, onSelect: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    if (item is MItem.Note) {
        Text(item.label, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp))
        return
    }
    val shape = RoundedCornerShape(12.dp)
    val accentAction = item is MItem.Action && item.accent
    var showHint by remember(item.label) { mutableStateOf(false) }
    val textColor = if (accentAction) cs.onPrimary else cs.onSurface
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                when {
                    accentAction -> cs.primary
                    selected -> cs.primary.copy(alpha = 0.12f)
                    else -> cs.surfaceContainerHigh
                },
                shape,
            )
            .then(if (selected) Modifier.border(2.dp, if (accentAction) cs.onPrimary.copy(alpha = 0.7f) else cs.primary, shape) else Modifier)
            .clickable {
                onSelect()
                when (item) {
                    is MItem.Toggle -> if (item.enabled) item.set(!item.value)
                    is MItem.Action -> if (item.enabled) item.run()
                    else -> Unit
                }
            }
            .padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected || accentAction) FontWeight.Bold else FontWeight.Medium,
                    color = textColor.copy(alpha = if (item.enabled) 1f else 0.45f),
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.hint != null) {
                    // "?" abre a explicacao aqui mesmo, por baixo (uma janela por cima do jogo tirava o foco ao SDL).
                    androidx.compose.material3.IconButton(onClick = { onSelect(); showHint = !showHint }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            androidx.compose.material.icons.Icons.AutoMirrored.Outlined.HelpOutline,
                            stringResource(R.string.hint_open),
                            tint = if (showHint) cs.primary else (if (accentAction) cs.onPrimary else cs.onSurfaceVariant).copy(alpha = 0.75f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            when (item) {
                is MItem.Toggle -> Switch(checked = item.value, onCheckedChange = { onSelect(); item.set(it) }, enabled = item.enabled)
                is MItem.Slider -> Text(item.format(item.value), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.primary)
                is MItem.Action -> if (!accentAction) Icon(Icons.Filled.ChevronRight, null, tint = cs.onSurfaceVariant)
                else -> Unit
            }
        }
        if (showHint && item.hint != null) {
            Text(
                item.hint!!,
                style = MaterialTheme.typography.bodySmall,
                color = textColor.copy(alpha = 0.75f),
                modifier = Modifier.padding(end = 4.dp, bottom = 6.dp),
            )
        }
        (item as? MItem.Action)?.detail?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.7f), modifier = Modifier.padding(bottom = 4.dp))
        }
        when (item) {
            is MItem.Choice -> ChoiceControl(item, onSelect)
            is MItem.Slider -> SliderControl(item, onSelect)
            else -> Unit
        }
    }
}

/** Opcoes como os botoes segmentados do launcher: toca-se numa, ou muda-se com ← →. */
@Composable
private fun ChoiceControl(item: MItem.Choice, onSelect: () -> Unit) {
    // Tres opcoes e uma comprida (Competitivo, Personalizado): letra menor para caber no painel.
    val long = item.options.size >= 3 && item.options.any { it.length > 9 }
    androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(end = 4.dp, bottom = 6.dp)) {
        item.options.forEachIndexed { i, label ->
            SegmentedButton(
                selected = i == item.index,
                onClick = {
                    onSelect()
                    if (i != item.index) item.set(i)
                },
                shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(index = i, count = item.options.size),
                enabled = item.enabled,
                icon = {},
            ) {
                Text(
                    label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = if (long) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

/** Slider (aplica ao soltar); o valor fica no titulo. */
@Composable
private fun SliderControl(item: MItem.Slider, onSelect: () -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    var local by remember { mutableFloatStateOf(item.value) }
    val shown = if (dragging) local else item.value
    Slider(
        value = shown,
        onValueChange = {
            onSelect()
            dragging = true
            local = it
        },
        onValueChangeFinished = {
            dragging = false
            item.set(local)
        },
        valueRange = item.range,
        enabled = item.enabled,
        modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
    )
}

/** Numeros para cvars (ponto decimal, sem notacao cientifica). */
private object TomlNum {
    fun d(x: Double): String = String.format(java.util.Locale.ROOT, "%.4f", x)
}
