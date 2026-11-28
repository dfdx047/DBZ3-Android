package com.dfdx047.dragonfury.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dfdx047.dragonfury.R
import com.dfdx047.dragonfury.data.TurnipCompat
import com.dfdx047.dragonfury.drivers.DriverRelease
import com.dfdx047.dragonfury.drivers.DriverRepository
import com.dfdx047.dragonfury.drivers.InstalledDriver
import com.dfdx047.dragonfury.ui.LauncherViewModel
import com.dfdx047.dragonfury.ui.components.Level
import com.dfdx047.dragonfury.ui.components.Pill
import com.dfdx047.dragonfury.ui.components.SectionCard
import com.dfdx047.dragonfury.ui.components.SettingSwitch
import com.dfdx047.dragonfury.ui.components.StatusLine
import com.dfdx047.dragonfury.ui.components.formatBytes
import com.dfdx047.dragonfury.ui.theme.DfColors

@Composable
fun DriversScreen(vm: LauncherViewModel) {
    val context = LocalContext.current
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.importDriver(uri)
    }
    LaunchedEffect(Unit) {
        vm.refreshDrivers()
        if (vm.isAdreno && vm.driverReleases.isEmpty() && !vm.driverReleasesLoading) vm.loadDriverReleases()
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // ------------------------------------------------- driver em uso (0.8: um cartao so, explicacoes no "?")
        item {
            val gpuHint = when {
                vm.isAdreno -> R.string.drivers_adreno_hint
                vm.isXclipse -> R.string.drivers_xclipse_hint
                else -> R.string.drivers_not_adreno
            }
            val hint = listOf(
                stringResource(R.string.drivers_restart_note),
                stringResource(gpuHint),
                stringResource(R.string.drivers_debug_hint),
            ).joinToString("\n\n")
            SectionCard(stringResource(R.string.drivers_active_title), Icons.Filled.Memory, subtitle = hint) {
                val active = vm.activeDriver
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(active ?: stringResource(R.string.driver_system_name), style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${vm.gpuProfile.label} · ${vm.socName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    vm.activeDriverStatus?.let { st -> Pill(if (st.ok) "OK" else "!", if (st.ok) DfColors.Ok else DfColors.Error) }
                }
                if (!vm.isAdreno) StatusLine(stringResource(gpuHint), Level.INFO)
                vm.activeDriverStatus?.takeIf { !it.ok }?.let { st ->
                    StatusLine(stringResource(R.string.driver_status_failed, st.detail), Level.ERROR)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.useSystemDriver() }, enabled = active != null, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.drivers_system_short), maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { pickFile.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                        enabled = vm.busy == null,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.FileOpen, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.drivers_import_short), maxLines = 1)
                    }
                }
                // Turnip num Adreno 6xx no modo Xenia: exige autorizacao explicita (no Renut ja entra direto).
                if (active != null && !vm.config.useRenut && TurnipCompat.isTurnip(active) && TurnipCompat.isAdreno6xx()) {
                    val ctx6 = LocalContext.current
                    var allowed by remember { mutableStateOf(TurnipCompat.a6xxAllowed(ctx6)) }
                    SettingSwitch(stringResource(R.string.turnip_a6xx_allow), stringResource(R.string.turnip_a6xx_notice), checked = allowed) {
                        allowed = it
                        TurnipCompat.setA6xxAllowed(ctx6, it)
                    }
                }
                // Modo de compatibilidade automatico do Turnip (sobe sozinho quando a GPU cai): so aparece quando subiu.
                if (active != null && TurnipCompat.isTurnip(active)) {
                    val ctx = LocalContext.current
                    var level by remember(active) { mutableIntStateOf(TurnipCompat.level(ctx, active)) }
                    if (level > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.dfdx047.dragonfury.ui.components.TitleWithHint(
                                stringResource(R.string.turnip_auto_short, level),
                                stringResource(R.string.turnip_auto_text, active, level),
                                Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                TurnipCompat.reset(ctx, active)
                                level = 0
                            }) { Text(stringResource(R.string.turnip_auto_reset)) }
                        }
                    }
                }
            }
        }
        // ------------------------------------------------------------- instalados
        if (vm.installedDrivers.isNotEmpty()) {
            item {
                SectionCard(stringResource(R.string.drivers_installed)) {
                    vm.installedDrivers.forEach { d ->
                        InstalledDriverRow(
                            d,
                            active = vm.activeDriver == d.dir.name,
                            onActivate = { vm.activateDriver(d) },
                            onDelete = { vm.deleteDriver(d) },
                        )
                    }
                }
            }
        }
        // --------------------------------------------------------------- baixar
        // Os Turnip so servem nas Adreno: nas outras GPUs a lista nao aparece.
        if (vm.isAdreno) item {
            SectionCard(stringResource(R.string.drivers_download_title), Icons.Filled.CloudDownload, subtitle = stringResource(R.string.drivers_download_sub)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        com.dfdx047.dragonfury.ui.components.SettingDropdown(
                            title = stringResource(R.string.drivers_source),
                            options = DriverRepository.SOURCES.map { it to it.owner },
                            selected = vm.driverSource,
                            onSelect = { vm.loadDriverReleases(it) },
                        )
                    }
                    IconButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(vm.driverSource.pageUrl)))
                    }) { Icon(Icons.Filled.OpenInNew, stringResource(R.string.open_on_github)) }
                }
                when {
                    vm.driverReleasesLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.loading))
                    }
                    vm.driverReleasesError -> StatusLine(stringResource(R.string.drivers_load_error), Level.ERROR)
                    vm.driverReleases.isEmpty() -> Text(stringResource(R.string.drivers_none_found), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (vm.isAdreno) items(vm.driverReleases, key = { "${it.source.owner}/${it.tag}" }) { r ->
            ReleaseCard(r, enabled = vm.busy == null) { vm.downloadDriver(it) }
        }
    }
}

/** Um driver instalado numa linha: nome, versao/autor, em uso ou Usar, apagar. */
@Composable
private fun InstalledDriverRow(d: InstalledDriver, active: Boolean, onActivate: () -> Unit, onDelete: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(d.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val meta = listOfNotNull(d.version.takeIf { it.isNotBlank() }, d.author.takeIf { it.isNotBlank() }).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (active) Pill(stringResource(R.string.drivers_in_use), DfColors.Ok)
        else TextButton(onClick = onActivate) { Text(stringResource(R.string.drivers_use)) }
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
    }
}

/** Uma versao para baixar: titulo, tag e data numa linha, e cada arquivo com o botao de baixar. */
@Composable
private fun ReleaseCard(r: DriverRelease, enabled: Boolean, onDownload: (com.dfdx047.dragonfury.drivers.DriverAsset) -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(r.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${r.tag} · ${r.date}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            r.assets.forEach { a ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${a.name} · ${formatBytes(a.size)}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onDownload(a) }, enabled = enabled) {
                        Icon(Icons.Filled.CloudDownload, stringResource(R.string.download), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
