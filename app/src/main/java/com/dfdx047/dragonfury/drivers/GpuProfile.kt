package com.dfdx047.dragonfury.drivers

import android.os.Build
import com.dfdx047.dragonfury.data.AppPaths
import java.io.File
import java.util.Locale

enum class GpuVendor { ADRENO, MALI, XCLIPSE, OTHER }

enum class GpuTier { LOW, MID, HIGH }

/**
 * Perfil unificado da GPU do aparelho (Mali, Adreno, Xclipse) para presets iniciais,
 * exibicao na aba Drivers e compatibilidade do renderizador.
 */
data class GpuProfile(
    val vendor: GpuVendor,
    val tier: GpuTier,
    val model: String,
    /** Mali Bifrost (G52/G72): Vulkan 1.1 apenas (sem bufferDeviceAddress para o Renut). */
    val isBifrost: Boolean = false,
) {
    val label: String
        get() = if (model.isNotBlank()) model else when (vendor) {
            GpuVendor.ADRENO -> "Adreno"
            GpuVendor.MALI -> "Mali"
            GpuVendor.XCLIPSE -> "Xclipse"
            GpuVendor.OTHER -> Build.HARDWARE
        }
}

object GpuDetector {
    @Volatile
    private var cached: GpuProfile? = null

    fun detect(forceRefresh: Boolean = false): GpuProfile {
        if (!forceRefresh) cached?.let { return it }
        val profile = compute()
        cached = profile
        return profile
    }

    private fun compute(): GpuProfile {
        val rawModel = readGpuModelHint()
        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL.uppercase(Locale.ROOT) else ""
        val socMfg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MANUFACTURER.lowercase(Locale.ROOT) else ""
        val hw = Build.HARDWARE.lowercase(Locale.ROOT)
        val board = Build.BOARD.lowercase(Locale.ROOT)
        val modelLow = rawModel.lowercase(Locale.ROOT)

        val vendor = when {
            "xclipse" in modelLow || socModel in XCLIPSE_SOCS -> GpuVendor.XCLIPSE
            "adreno" in modelLow || socMfg == "qti" || "qualcomm" in socMfg ||
                "qcom" in hw || "msm" in board || "sm8" in board || File("/sys/class/kgsl/kgsl-3d0/gpu_model").exists() ->
                GpuVendor.ADRENO
            "mali" in modelLow || "immortalis" in modelLow ||
                File("/dev/mali0").exists() || File("/sys/class/misc/mali0").exists() ||
                "mediatek" in socMfg || "spreadtrum" in socMfg || "unisoc" in socMfg ||
                hw.startsWith("mt") || hw.startsWith("ums") ->
                GpuVendor.MALI
            "samsung" in socMfg && (hw.startsWith("s5e") || "exynos" in board) ->
                if (socModel in XCLIPSE_SOCS) GpuVendor.XCLIPSE else GpuVendor.MALI
            else -> GpuVendor.OTHER
        }

        val (tier, bifrost) = when (vendor) {
            GpuVendor.ADRENO -> classifyAdreno(modelLow, socModel) to false
            GpuVendor.MALI -> classifyMali(modelLow, socModel, hw)
            GpuVendor.XCLIPSE -> classifyXclipse(modelLow, socModel) to false
            GpuVendor.OTHER -> GpuTier.MID to false
        }

        val prettyModel = rawModel.ifBlank {
            when (vendor) {
                GpuVendor.XCLIPSE -> XCLIPSE_SOC_NAMES[socModel] ?: "Samsung Xclipse"
                GpuVendor.ADRENO -> if (socModel.isNotBlank()) "Adreno ($socModel)" else "Adreno"
                GpuVendor.MALI -> if (socModel.isNotBlank()) "Mali ($socModel)" else "Mali"
                GpuVendor.OTHER -> socModel.ifBlank { Build.HARDWARE }
            }
        }
        return GpuProfile(vendor, tier, prettyModel, bifrost)
    }

    private fun readGpuModelHint(): String {
        // 1) Ultimo arranque Vulkan (driver status ou log do Renut).
        try {
            val status = File(AppPaths.logsDir, "vulkan_driver_status.txt")
            if (status.isFile) {
                val txt = status.readText()
                Regex("(Adreno \\(TM\\) \\d+|Mali-[A-Za-z0-9]+|Immortalis-[A-Za-z0-9]+|Samsung Xclipse \\d+|Xclipse \\d+)", RegexOption.IGNORE_CASE)
                    .find(txt)?.let { return it.value }
            }
        } catch (_: Exception) {
        }
        // 2) KGSL no Adreno.
        try {
            val f = File("/sys/class/kgsl/kgsl-3d0/gpu_model")
            if (f.isFile) {
                val m = f.readText().trim()
                if (m.isNotEmpty()) return m
            }
        } catch (_: Exception) {
        }
        // 3) Log do ultimo arranque do runtime (linha "Renut: <deviceName> (Vulkan ...)").
        try {
            val log = AppPaths.lastRunLog
            if (log.isFile) {
                log.useLines { lines ->
                    lines.take(200).forEach { line ->
                        Regex("Renut: ([^(\\n]+) \\(Vulkan").find(line)?.let { return it.groupValues[1].trim() }
                    }
                }
            }
        } catch (_: Exception) {
        }
        return ""
    }

    private fun classifyAdreno(modelLow: String, socModel: String): GpuTier {
        val num = Regex("adreno[^0-9]*(\\d{3})").find(modelLow)?.groupValues?.get(1)?.toIntOrNull()
        if (num != null) {
            return when {
                num >= 740 -> GpuTier.HIGH
                num >= 640 -> GpuTier.MID
                else -> GpuTier.LOW // 5xx, 610, 612, 616, 618, 619, 620
            }
        }
        return when {
            socModel in ADRENO_HIGH_SOCS -> GpuTier.HIGH
            socModel in ADRENO_LOW_SOCS -> GpuTier.LOW
            else -> GpuTier.MID
        }
    }

    private fun classifyMali(modelLow: String, socModel: String, hw: String): Pair<GpuTier, Boolean> {
        if ("immortalis" in modelLow || Regex("mali-g(71[05]|72[05]|925)").containsMatchIn(modelLow)) {
            return GpuTier.HIGH to false
        }
        if (Regex("mali-g(52|51|31|71|72)").containsMatchIn(modelLow)) {
            return GpuTier.LOW to true
        }
        if (Regex("mali-g(57|68|76)").containsMatchIn(modelLow)) {
            return GpuTier.LOW to false
        }
        if (Regex("mali-g(77|78|610|615)").containsMatchIn(modelLow)) {
            return GpuTier.MID to false
        }
        return when {
            socModel in MALI_HIGH_SOCS -> GpuTier.HIGH to false
            socModel in MALI_BIFROST_SOCS || hw in MALI_BIFROST_HW -> GpuTier.LOW to true
            socModel in MALI_MID_SOCS -> GpuTier.MID to false
            else -> GpuTier.LOW to false
        }
    }

    private fun classifyXclipse(modelLow: String, socModel: String): GpuTier {
        val num = Regex("xclipse[^0-9]*(\\d{3})").find(modelLow)?.groupValues?.get(1)?.toIntOrNull()
        if (num != null) return if (num >= 900) GpuTier.HIGH else GpuTier.MID
        return if (socModel in XCLIPSE_MID_SOCS) GpuTier.MID else GpuTier.HIGH
    }

    private val XCLIPSE_SOC_NAMES = mapOf(
        "S5E9925" to "Samsung Xclipse 920",
        "S5E9945" to "Samsung Xclipse 940",
        "S5E9955" to "Samsung Xclipse 950",
        "S5E9965" to "Samsung Xclipse 960",
        "S5E8845" to "Samsung Xclipse 530",
        "S5E8855" to "Samsung Xclipse 540",
    )
    private val XCLIPSE_SOCS = XCLIPSE_SOC_NAMES.keys
    private val XCLIPSE_MID_SOCS = setOf("S5E8845", "S5E8855")

    private val ADRENO_HIGH_SOCS = setOf(
        "SM8550", "SM8650", "SM8750", "SM8850", "SM8635", "SM8735",
    )
    private val ADRENO_LOW_SOCS = setOf(
        "SM4350", "SM4375", "SM4450", "SM6115", "SM6125", "SM6150", "SM6225",
        "SM6350", "SM6375", "SM7125", "SM7150", "SM7225", "SDM660", "SDM670", "SDM710", "SDM730",
    )

    private val MALI_BIFROST_SOCS = setOf(
        "MT6768", "MT6769", "MT6769V", "MT6769Z", "MT6769H", // Helio G70/G80/G85/G88 (Mali-G52)
        "MT6765", "MT6762", "MT6771", "T606", "T610", "T612", "T616", "T618", "UMS9230",
    )
    private val MALI_BIFROST_HW = setOf("mt6768", "mt6769", "mt6765", "mt6771")
    private val MALI_MID_SOCS = setOf(
        "MT6891", "MT6893", "MT6895", "MT6897", "MT6877", "MT6878", "MT6886", "MT8797",
    )
    private val MALI_HIGH_SOCS = setOf(
        "MT6983", "MT6985", "MT6989", "MT6991", "MT6993",
    )
}
