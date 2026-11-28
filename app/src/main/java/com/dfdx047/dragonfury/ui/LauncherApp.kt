@file:OptIn(ExperimentalMaterial3Api::class)

package com.dfdx047.dragonfury.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dfdx047.dragonfury.R
import com.dfdx047.dragonfury.ui.screens.AboutScreen
import com.dfdx047.dragonfury.ui.screens.CheatsScreen
import com.dfdx047.dragonfury.ui.screens.DebugScreen
import com.dfdx047.dragonfury.ui.screens.ControlsScreen
import com.dfdx047.dragonfury.ui.screens.DriversScreen
import com.dfdx047.dragonfury.ui.screens.HomeScreen
import com.dfdx047.dragonfury.ui.screens.ModsScreen
import com.dfdx047.dragonfury.ui.screens.PerformanceScreen
import com.dfdx047.dragonfury.ui.screens.SettingsScreen
import com.dfdx047.dragonfury.ui.screens.TexturesScreen
import com.dfdx047.dragonfury.DragonFuryApp
import com.dfdx047.dragonfury.ui.components.openUrl
import com.dfdx047.dragonfury.ui.components.dragonBackdrop
import com.dfdx047.dragonfury.ui.theme.DfColors
import com.dfdx047.dragonfury.ui.theme.LogoStyle

/**
 * As abas. [main] (0.8): as cinco do rodape (Inicio, Desempenho, Controles, Ajustes, Mais); as outras abrem pela aba
 * Mais, com [desc] na lista e uma barra com voltar em cima.
 */
enum class LauncherTab(@StringRes val title: Int, val icon: ImageVector, val main: Boolean, @StringRes val desc: Int = 0) {
    HOME(R.string.tab_home, Icons.Filled.Home, true),
    PERFORMANCE(R.string.tab_performance, Icons.Filled.Speed, true),
    CONTROLS(R.string.tab_controls, Icons.Filled.Gamepad, true),
    SETTINGS(R.string.tab_settings, Icons.Filled.Settings, true),
    MORE(R.string.tab_more, Icons.Filled.Apps, true),
    DRIVERS(R.string.tab_drivers, Icons.Filled.Memory, false, R.string.more_drivers_desc),
    MODS(R.string.tab_mods, Icons.Filled.Extension, false, R.string.more_mods_desc),
    TEXTURES(R.string.tab_textures, Icons.Filled.Texture, false, R.string.more_textures_desc),
    CHEATS(R.string.tab_cheats, Icons.Filled.AutoFixHigh, false, R.string.more_cheats_desc),
    DEBUG(R.string.tab_debug, Icons.Filled.BugReport, false, R.string.more_debug_desc),
    ABOUT(R.string.tab_about, Icons.Filled.Info, false, R.string.more_about_desc),
    ;

    /** Mods, texturas e cheats sao do codigo do Budokai 3 (port de PC): no Budokai 1 a aba nao aparece. */
    fun availableFor(game: com.dfdx047.dragonfury.data.Game): Boolean =
        game == com.dfdx047.dragonfury.data.Game.B3 || this !in setOf(MODS, TEXTURES, CHEATS)
}

@Composable
fun LauncherApp(vm: LauncherViewModel) {
    var tab by rememberSaveable { mutableStateOfTab() }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(vm.message) {
        val m = vm.message ?: return@LaunchedEffect
        snackbar.showSnackbar(context.getString(m.res, *m.args.toTypedArray()))
        vm.message = null
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
    ) { inner ->
        // Trocar para o Budokai 1 numa aba so do Budokai 3: volta ao Inicio.
        if (!tab.availableFor(vm.game)) tab = LauncherTab.HOME
        val tabs = LauncherTab.entries.filter { it.main }
        // Voltar numa aba da lista Mais volta a lista.
        androidx.activity.compose.BackHandler(enabled = !tab.main) { tab = LauncherTab.MORE }
        val body: @Composable (Modifier) -> Unit = { m ->
            Box(m) {
                if (tab.main) {
                    TabContent(tab, vm) { tab = it }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        SubHeader(tab) { tab = LauncherTab.MORE }
                        Box(Modifier.weight(1f).fillMaxWidth()) { TabContent(tab, vm) { tab = it } }
                    }
                }
            }
        }
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .dragonBackdrop(
                    base = MaterialTheme.colorScheme.background,
                    glow = MaterialTheme.colorScheme.primary,
                    lines = MaterialTheme.colorScheme.primary,
                )
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // Paisagem baixa (telemoveis deitados, portateis 16:9): abas numa barra lateral e sem cabecalho, para o
            // conteudo ter a altura toda (0.8).
            val side = maxWidth > maxHeight && maxHeight < 600.dp
            if (side) {
                Row(Modifier.fillMaxSize()) {
                    SideTabs(tabs, if (tab.main) tab else LauncherTab.MORE) { tab = it }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        BusyBar(vm.busy)
                        body(Modifier.weight(1f).fillMaxWidth())
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Header()
                    BusyBar(vm.busy)
                    body(Modifier.weight(1f).fillMaxWidth())
                    BottomTabs(tabs, if (tab.main) tab else LauncherTab.MORE) { tab = it }
                }
            }
        }
    }

    if (vm.showUpdateDialog) UpdateDialog(vm)
    else if (vm.renutCrashes > 0) RenutCrashDialog(vm, openTab = { tab = it })
    vm.error?.let { ErrorDialog(vm, it) }
}

private fun mutableStateOfTab() = androidx.compose.runtime.mutableStateOf(LauncherTab.HOME)

/** Cabecalho fino: so o nome, em dourado inclinado como o titulo do jogo. */
@Composable
private fun Header() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("DRAGON FURY", style = LogoStyle, color = DfColors.Gold)
        Spacer(Modifier.weight(1f))
        Text(
            "v" + com.dfdx047.dragonfury.BuildConfig.VERSION_NAME,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Barra das abas em baixo (mais facil de alcancar com o polegar): cinco abas de largura igual (0.8; antes eram dez,
 * a rolar). A aba atual ganha uma capsula laranja atras do icone e uma faixa de energia (dourado -> laranja -> azul)
 * corre por cima da barra.
 */
@Composable
private fun BottomTabs(tabs: List<LauncherTab>, selected: LauncherTab, onSelect: (LauncherTab) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        Brush.horizontalGradient(listOf(DfColors.Gold, DfColors.Orange, DfColors.KiBlue.copy(alpha = 0.6f))),
                        size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()),
                    )
                }
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { t ->
                val on = t == selected
                val pill by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, label = "tab")
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(t) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(width = 52.dp, height = 30.dp)
                            .graphicsLayer { alpha = 0.25f + 0.75f * pill }
                            .background(
                                if (on) Brush.horizontalGradient(listOf(DfColors.Gold, DfColors.Orange))
                                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)),
                                RoundedCornerShape(50),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            t.icon,
                            null,
                            tint = if (on) Color(0xFF2B1000) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Text(
                        stringResource(t.title),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        color = if (on) DfColors.Gold else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
    }
}

/** As abas numa coluna a esquerda (paisagem), com a mesma capsula da barra de baixo. */
@Composable
private fun SideTabs(tabs: List<LauncherTab>, selected: LauncherTab, onSelect: (LauncherTab) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxHeight()) {
        Column(
            Modifier
                .fillMaxHeight()
                .width(92.dp)
                .drawBehind {
                    drawRect(
                        Brush.verticalGradient(listOf(DfColors.Gold, DfColors.Orange, DfColors.KiBlue.copy(alpha = 0.6f))),
                        topLeft = androidx.compose.ui.geometry.Offset(size.width - 2.dp.toPx(), 0f),
                        size = androidx.compose.ui.geometry.Size(2.dp.toPx(), size.height),
                    )
                }
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            tabs.forEach { t ->
                val on = t == selected
                Column(
                    Modifier
                        .width(84.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(t) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(width = 52.dp, height = 30.dp)
                            .background(
                                if (on) Brush.horizontalGradient(listOf(DfColors.Gold, DfColors.Orange))
                                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)),
                                RoundedCornerShape(50),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            t.icon,
                            null,
                            tint = if (on) Color(0xFF2B1000) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Text(
                        stringResource(t.title),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        color = if (on) DfColors.Gold else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
    }
}

/** Barra de uma aba aberta pela lista Mais: voltar e o nome. */
@Composable
private fun SubHeader(tab: LauncherTab, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
        }
        Text(
            stringResource(tab.title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Aba Mais: as abas que nao estao no rodape, cada uma numa linha com icone, nome e uma frase. */
@Composable
private fun MoreScreen(vm: LauncherViewModel, goTo: (LauncherTab) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LauncherTab.entries.filter { !it.main && it.availableFor(vm.game) }.forEach { t ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { goTo(t) },
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .background(DfColors.Orange.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(t.icon, null, tint = DfColors.Gold, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(t.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(t.desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * Janela de erro: o titulo, o que aconteceu (texto traduzido), os detalhes tecnicos e o pedido
 * para salvar o log e mandar no Discord.
 */
@Composable
private fun ErrorDialog(vm: LauncherViewModel, report: ErrorReport) {
    val context = LocalContext.current
    var showDetail by rememberSaveable(report.id) { androidx.compose.runtime.mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { vm.dismissError() },
        title = { Text(stringResource(report.title)) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(report.message, *report.args.toTypedArray()), style = MaterialTheme.typography.bodyMedium)
                if (report.detail.isNotBlank()) {
                    TextButton(onClick = { showDetail = !showDetail }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Text(stringResource(R.string.error_details))
                    }
                    if (showDetail) {
                        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Text(
                                report.detail,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.error_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.exportLogs(context) }) { Text(stringResource(R.string.error_save_log)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { openUrl(context, DragonFuryApp.DISCORD_URL) }) {
                    Text(stringResource(R.string.error_open_discord))
                }
                TextButton(onClick = { vm.dismissError() }) { Text(stringResource(R.string.close)) }
            }
        },
    )
}

@Composable
private fun BusyBar(busy: Busy?) {
    if (busy == null) return
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            stringResource(busy.label) + if (busy.detail.isNotEmpty()) " · ${busy.detail}" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.heightIn(min = 4.dp))
        if (busy.progress != null) {
            LinearProgressIndicator(progress = { busy.progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun TabContent(tab: LauncherTab, vm: LauncherViewModel, goTo: (LauncherTab) -> Unit) {
    // Em telas largas o conteudo fica numa coluna central (cartoes de 760 dp no maximo, nao esticados de ponta a ponta).
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      Box(Modifier.fillMaxHeight().widthIn(max = 760.dp).fillMaxWidth()) {
        when (tab) {
            LauncherTab.HOME -> HomeScreen(vm, goTo)
            LauncherTab.PERFORMANCE -> PerformanceScreen(vm)
            LauncherTab.CONTROLS -> ControlsScreen(vm)
            LauncherTab.MODS -> ModsScreen(vm)
            LauncherTab.TEXTURES -> TexturesScreen(vm)
            LauncherTab.CHEATS -> CheatsScreen(vm)
            LauncherTab.DRIVERS -> DriversScreen(vm)
            LauncherTab.SETTINGS -> SettingsScreen(vm)
            LauncherTab.DEBUG -> DebugScreen(vm)
            LauncherTab.ABOUT -> AboutScreen(vm)
            LauncherTab.MORE -> MoreScreen(vm, goTo)
        }
      }
    }
}

@Composable
private fun UpdateDialog(vm: LauncherViewModel) {
    val info = vm.updateInfo ?: return
    val context = LocalContext.current
    val language = context.resources.configuration.locales[0].language
    AlertDialog(
        onDismissRequest = { vm.showUpdateDialog = false },
        title = { Text(stringResource(R.string.update_title, info.version)) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.update_current, com.dfdx047.dragonfury.BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(stringResource(R.string.update_changelog), style = MaterialTheme.typography.titleSmall)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        info.changelog(language).ifBlank { stringResource(R.string.update_no_changelog) },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.downloadUpdate(context) }) {
                Text(stringResource(if (info.apkUrl != null) R.string.update_install else R.string.update_open_page))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { vm.skipUpdate() }) { Text(stringResource(R.string.update_skip)) }
                TextButton(onClick = { vm.showUpdateDialog = false }) { Text(stringResource(R.string.later)) }
            }
        },
    )
}

/**
 * O Renut fechou o jogo (RenutCrash): pede os logs (Exportar logs, issues). Se o driver nao tiver os recursos do
 * Renut (falha deterministica em renut_support.txt), ja oferece na 1a tentativa trocar para Xenia ou (em Adreno)
 * instalar um driver Turnip; nos demais crashes, pergunta a partir do 2o seguido. Nunca troca sozinho.
 */
@Composable
private fun RenutCrashDialog(vm: LauncherViewModel, openTab: (LauncherTab) -> Unit) {
    val context = LocalContext.current
    val unsupportedDriver = vm.renutCrashReason.isNotEmpty()
    val ask = unsupportedDriver || vm.renutCrashes >= 2
    val issues = DragonFuryApp.GITHUB_URL + "/issues"
    AlertDialog(
        onDismissRequest = { vm.answerRenutCrash(false) },
        icon = { Icon(Icons.Filled.Memory, null) },
        title = { Text(stringResource(R.string.renut_crash_title, stringResource(vm.renutCrashGame.nameRes))) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Em paisagem o aviso nao cabe: a pergunta primeiro.
                if (ask) {
                    Text(
                        if (unsupportedDriver) stringResource(R.string.renut_crash_ask_driver)
                        else stringResource(R.string.renut_crash_ask, vm.renutCrashes),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(stringResource(R.string.renut_crash_text))
                if (unsupportedDriver) Text(stringResource(R.string.renut_crash_reason, vm.renutCrashReason))
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(issues, style = MaterialTheme.typography.bodySmall)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (vm.isAdreno && unsupportedDriver) {
                        androidx.compose.material3.FilledTonalButton(onClick = {
                            vm.answerRenutCrash(false)
                            openTab(LauncherTab.DRIVERS)
                        }) {
                            Text(stringResource(R.string.renut_crash_drivers))
                        }
                    }
                    androidx.compose.material3.OutlinedButton(onClick = { vm.exportLogs(context) }, enabled = vm.busy == null) {
                        Text(stringResource(R.string.export_logs))
                    }
                    androidx.compose.material3.OutlinedButton(onClick = {
                        try {
                            context.startActivity(
                                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(issues)),
                            )
                        } catch (_: Exception) {
                        }
                    }) { Text(stringResource(R.string.renut_crash_issues)) }
                }
            }
        },
        confirmButton = {
            if (ask) TextButton(onClick = { vm.answerRenutCrash(true) }) { Text(stringResource(R.string.renut_crash_use_xenia)) }
            else TextButton(onClick = { vm.answerRenutCrash(false) }) { Text(stringResource(R.string.renut_crash_close)) }
        },
        dismissButton = {
            if (ask) TextButton(onClick = { vm.answerRenutCrash(false) }) { Text(stringResource(R.string.renut_crash_keep)) }
        },
    )
}
