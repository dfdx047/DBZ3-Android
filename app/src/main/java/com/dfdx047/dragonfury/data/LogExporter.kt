package com.dfdx047.dragonfury.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.dfdx047.dragonfury.BuildConfig
import com.dfdx047.dragonfury.drivers.DriverRepository
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Junta num .zip tudo o que ajuda a depurar: logcat da app (o jogo corre no mesmo
 * processo, por isso inclui as linhas `dbz3` do runtime), o log da ultima sessao,
 * o dbz3_user.toml e o dbz1_user.toml, o cvars.txt, o driver ativo e as propriedades do aparelho.
 * Grava em Download/ (visivel no PC por adb ou MTP).
 */
object LogExporter {

    private fun run(vararg cmd: String): String = try {
        val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().use { it.readText() }
        p.waitFor()
        out
    } catch (e: Exception) {
        "erro: ${e.message}"
    }

    private fun deviceReport(context: Context): String = buildString {
        appendLine("Dragon Fury ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Aparelho: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        val gpu = DriverRepository.gpuProfile(forceRefresh = true)
        appendLine("SoC: ${DriverRepository.socName()}  GPU: ${gpu.label} (${gpu.vendor}/${gpu.tier}${if (gpu.isBifrost) "/Bifrost" else ""})")
        appendLine("Hardware: ${Build.HARDWARE}  Board: ${Build.BOARD}")
        SystemCheck.ram().let { appendLine("RAM: ${it.totalMb} MB no total, ${it.availableMb} MB disponiveis agora") }
        SystemCheck.cpu().let { appendLine("CPU ARMv8.2 (atomics): ${if (it.armv82) "sim" else "NAO (${it.coresWithoutAtomics}/${it.cores} nucleos)"}  Features: ${it.features}") }
        appendLine("Nativo: ${if (NativeLibs.legacy(context)) "ARMv8.0 (legacy-lib)" else "ARMv8.2 (APK)"}")
        appendLine("Driver Vulkan ativo: ${DriverRepository.activeDir() ?: "sistema"}")
        appendLine("Drivers instalados: " + DriverRepository.installed().joinToString { it.name })
        appendLine()
        appendLine("Arquivos do jogo:")
        try {
            GameFiles.check(false).checks.forEach { appendLine("  ${it.name}: ${it.status}") }
        } catch (e: Exception) {
            appendLine("  erro: ${e.message}")
        }
        appendLine()
        appendLine("Mods:")
        AppPaths.modsDir.listFiles()?.sortedBy { it.name }?.forEach { m ->
            val off = File(m, ".disabled").exists()
            appendLine("  ${m.name}${if (off) " (desativado)" else ""}")
        }
        appendLine()
        appendLine("getprop (graficos):")
        run("getprop").lines().filter { l ->
            listOf("vulkan", "egl", "gfx", "gpu", "opengles", "hwui", "soc", "board.platform", "adreno", "mali")
                .any { l.contains(it, ignoreCase = true) }
        }.forEach { appendLine("  $it") }
    }

    /** Cria o .zip e devolve o nome com que ficou em Download/. */
    fun export(context: Context): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
        val name = "DragonFury-logs-$stamp.zip"
        val tmp = File(context.cacheDir, name)
        ZipOutputStream(tmp.outputStream().buffered()).use { zip ->
            fun put(entry: String, text: String) {
                zip.putNextEntry(ZipEntry(entry))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
            fun putFile(entry: String, f: File) {
                if (!f.isFile) return
                zip.putNextEntry(ZipEntry(entry))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
            put("aparelho.txt", deviceReport(context))
            put("logcat.txt", run("logcat", "-d", "-v", "threadtime"))
            AppPaths.logsDir.listFiles()?.forEach { putFile("logs/${it.name}", it) }
            // Capturas de frames (.dfc): so a mais recente, que pode ter dezenas de MB.
            File(AppPaths.logsDir, "capture").listFiles { f -> f.extension == "dfc" }
                ?.maxByOrNull { it.lastModified() }?.let { putFile("logs/capture/${it.name}", it) }
            // Tempos por draw de cada captura (pequenos): todos.
            File(AppPaths.logsDir, "capture").listFiles { f -> f.name.endsWith(".timing.txt") }
                ?.forEach { putFile("logs/capture/${it.name}", it) }
            for (g in Game.entries) putFile(g.tomlName, java.io.File(AppPaths.appDir, g.tomlName))
            putFile("cvars.txt", File(AppPaths.appDir, "cvars.txt"))
            for (diag in listOf("renut_support.txt", "gpu_lost.txt", "gpu_bindings.txt", "gpu_maps.txt")) {
                putFile(diag, File(AppPaths.appDir, diag))
            }
            File(AppPaths.appDir, "cache").takeIf { it.isDirectory }?.walkTopDown()
                ?.filter { it.isFile && it.extension == "log" }
                ?.forEach { putFile("cache/${it.name}", it) }
        }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("sem acesso a Download/")
        resolver.openOutputStream(uri)?.use { out -> tmp.inputStream().use { it.copyTo(out) } }
        tmp.delete()
        return name
    }
}
