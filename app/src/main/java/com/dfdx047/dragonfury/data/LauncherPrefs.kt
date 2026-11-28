package com.dfdx047.dragonfury.data

import android.content.Context
import android.content.SharedPreferences

enum class ThemeMode(val key: String) { DRAGON("dragon"), MATERIAL_YOU("material_you") }
enum class DarkMode(val key: String) { SYSTEM("system"), LIGHT("light"), DARK("dark") }
enum class AppLanguage(val tag: String) { SYSTEM(""), PORTUGUESE("pt"), ENGLISH("en"), SPANISH("es") }

/** Orientacao do jogo. Os valores sao lidos tambem pelo GameActivity (Java). */
enum class GameOrientation(val key: String) { LANDSCAPE("landscape"), REVERSE("reverse"), AUTO("auto") }

/** Aspeto dos controles por toque. */
enum class ControlStyle(val key: String) { DRAGON("dragon"), XBOX("xbox"), PLAYSTATION("playstation") }

/** Direcional na tela: D-pad de 8 direcoes (padrao), analogico, ou ambos. */
enum class Directional(val key: String) { DPAD("dpad"), STICK("stick"), BOTH("both") }

/**
 * Controles na tela. AUTO: aparecem ao tocar na tela e somem quando se usa um
 * comando fisico; ON: sempre; OFF: nunca (a engrenagem e o pause continuam).
 */
enum class TouchMode(val key: String) { AUTO("auto"), ON("on"), OFF("off") }

/** Indicacao do botao do comando no canto de cada botao (estilo Dragon Fury). */
enum class ButtonBadge(val key: String) { XBOX("xbox"), PLAYSTATION("playstation"), NONE("none") }

inline fun <reified T : Enum<T>> enumByKey(value: String?, default: T, key: (T) -> String): T =
    enumValues<T>().firstOrNull { key(it) == value } ?: default

/**
 * Preferencias do launcher (nao do jogo: essas vivem no dbz3_user.toml).
 * O GameActivity le as mesmas chaves (PREFS_NAME, KEY_*).
 */
class LauncherPrefs(context: Context) {
    private val appContext = context.applicationContext

    // O jogo corre noutro processo (":game"). MODE_MULTI_PROCESS (obsoleto mas ainda
    // funcional) faz o Android reler o ficheiro quando o outro processo o mudou: sem
    // isto, o launcher gravaria por cima do que se mudou no menu dentro do jogo.
    @Suppress("DEPRECATION")
    private val prefs: SharedPreferences
        get() = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_MULTI_PROCESS)

    /** Jogo escolhido no cartao da aba Inicio (as opcoes, os presets e os controles das outras abas sao os dele). */
    var game: Game
        get() = Game.byId(prefs.getString(KEY_GAME, null))
        set(v) = prefs.edit().putString(KEY_GAME, v.id).apply()

    var themeMode: ThemeMode
        get() = enumByKey(prefs.getString(KEY_THEME, null), ThemeMode.DRAGON) { it.key }
        set(v) = prefs.edit().putString(KEY_THEME, v.key).apply()

    var darkMode: DarkMode
        get() = enumByKey(prefs.getString(KEY_DARK, null), DarkMode.SYSTEM) { it.key }
        set(v) = prefs.edit().putString(KEY_DARK, v.key).apply()

    var gameOrientation: GameOrientation
        get() = enumByKey(prefs.getString(KEY_ORIENTATION, null), GameOrientation.LANDSCAPE) { it.key }
        set(v) = prefs.edit().putString(KEY_ORIENTATION, v.key).apply()

    /**
     * Correcoes para o Turnip nos Adreno 6xx: bits independentes (ver TURNIP_* no
     * GameActivity, que le esta chave antes de o driver carregar).
     */
    var turnipCompatFlags: Int
        get() = prefs.getInt(KEY_TURNIP_COMPAT_FLAGS, 0)
        set(v) = prefs.edit().putInt(KEY_TURNIP_COMPAT_FLAGS, v).apply()

    var controlStyle: ControlStyle
        get() = enumByKey(prefs.getString(KEY_CONTROL_STYLE, null), ControlStyle.DRAGON) { it.key }
        set(v) = prefs.edit().putString(KEY_CONTROL_STYLE, v.key).apply()

    var directional: Directional
        get() = enumByKey(prefs.getString(KEY_DIRECTIONAL, null), Directional.DPAD) { it.key }
        set(v) = prefs.edit().putString(KEY_DIRECTIONAL, v.key).apply()

    var buttonBadge: ButtonBadge
        get() = enumByKey(prefs.getString(KEY_BADGE, null), ButtonBadge.XBOX) { it.key }
        set(v) = prefs.edit().putString(KEY_BADGE, v.key).apply()

    /** Pausar o jogo enquanto o menu dos controles ou o menu rapido do port estao abertos. */
    var pauseOnMenus: Boolean
        get() = prefs.getBoolean(KEY_PAUSE_MENUS, true)
        set(v) = prefs.edit().putBoolean(KEY_PAUSE_MENUS, v).apply()

    var touchMode: TouchMode
        get() {
            val v = prefs.getString(KEY_TOUCH_MODE, null)
            if (v == null && !prefs.getBoolean(KEY_TOUCH_ENABLED, true)) return TouchMode.OFF
            return enumByKey(v, TouchMode.AUTO) { it.key }
        }
        set(v) = prefs.edit().putString(KEY_TOUCH_MODE, v.key).apply()

    /** Segundo analogico (direito, eixos RX/RY) nos controles por toque. */
    var rightStick: Boolean
        get() = prefs.getBoolean(KEY_RIGHT_STICK, false)
        set(v) = prefs.edit().putBoolean(KEY_RIGHT_STICK, v).apply()

    var touchHaptics: Boolean
        get() = prefs.getBoolean(KEY_TOUCH_HAPTICS, true)
        set(v) = prefs.edit().putBoolean(KEY_TOUCH_HAPTICS, v).apply()

    /** Opacidade global dos controles (0.1-1), multiplica a de cada botao. */
    var touchOpacity: Float
        get() = prefs.getFloat(KEY_TOUCH_OPACITY, 0.75f)
        set(v) = prefs.edit().putFloat(KEY_TOUCH_OPACITY, v).apply()

    /**
     * Toque Pro (0.8). O modo escolhido (Casual, Competitivo, Personalizado) e, a parte, os valores do Personalizado,
     * que ficam guardados quando se volta a um modo pronto. A vibracao desligada no menu do jogo (touchHaptics) manda.
     */
    val customTouchTuning: TouchTuning
        get() = TouchTuning.fromJson(prefs.getString(KEY_TP_CUSTOM, null)) ?: TouchTuning.CASUAL.copy(preset = TouchPreset.CUSTOM)

    /** O jogador ja ajustou o Personalizado alguma vez. */
    val hasCustomTouchTuning: Boolean get() = prefs.contains(KEY_TP_CUSTOM)

    /** "Mostrar zonas de toque" vale em qualquer modo (e uma ajuda para aprender, nao um ajuste do modo). */
    var touchTuning: TouchTuning
        get() {
            val p = enumByKey(prefs.getString(KEY_TP_PRESET, null), TouchPreset.CASUAL) { it.key }
            val t = TouchTuning.preset(p, customTouchTuning).copy(showZones = prefs.getBoolean(KEY_TP_ZONES, false))
            return if (!touchHaptics) t.copy(haptic = Haptic.OFF) else t
        }
        set(v) {
            val e = prefs.edit()
                .putString(KEY_TP_PRESET, v.preset.key)
                .putBoolean(KEY_TOUCH_HAPTICS, v.haptic != Haptic.OFF)
                .putBoolean(KEY_TP_ZONES, v.showZones)
            if (v.preset == TouchPreset.CUSTOM) e.putString(KEY_TP_CUSTOM, v.toJson())
            e.apply()
        }

    /** Migracao unica: liga dbz3_rt_direct para todos (caminho principal de desempenho). */
    var rtDirectMigrated: Boolean
        get() = prefs.getBoolean(KEY_RT_DIRECT_MIGRATED, false)
        set(v) = prefs.edit().putBoolean(KEY_RT_DIRECT_MIGRATED, v).apply()

    /** Migracao unica: predefinicao inicial por tier da GPU (Mali, Adreno, Xclipse). */
    var gpuPresetApplied: Boolean
        get() = prefs.getBoolean(KEY_GPU_PRESET, prefs.getBoolean(KEY_MALI_PRESET, false))
        set(v) = prefs.edit().putBoolean(KEY_GPU_PRESET, v).putBoolean(KEY_MALI_PRESET, v).apply()

    /** Migracao unica (0.6.1): filtro de ampliacao bilinear por padrao (o FSR pesa muito). */
    var bilinearMigrated: Boolean
        get() = prefs.getBoolean(KEY_BILINEAR_MIGRATED, false)
        set(v) = prefs.edit().putBoolean(KEY_BILINEAR_MIGRATED, v).apply()

    /** Momento da ultima saida do jogo ja mostrada (erros do processo :game, SystemCheck). */
    var lastGameExitSeen: Long
        get() = prefs.getLong(KEY_LAST_GAME_EXIT, 0L)
        set(v) = prefs.edit().putLong(KEY_LAST_GAME_EXIT, v).apply()

    var checkUpdatesOnStart: Boolean
        get() = prefs.getBoolean(KEY_CHECK_UPDATES, true)
        set(v) = prefs.edit().putBoolean(KEY_CHECK_UPDATES, v).apply()

    /** Versao que o usuario mandou ignorar no pop-up de atualizacao. */
    var skippedUpdate: String?
        get() = prefs.getString(KEY_SKIPPED_UPDATE, null)
        set(v) = prefs.edit().putString(KEY_SKIPPED_UPDATE, v).apply()

    companion object {
        const val PREFS_NAME = "dragonfury"
        const val KEY_GAME = "game"
        const val KEY_THEME = "theme"
        const val KEY_DARK = "dark_mode"
        const val KEY_ORIENTATION = "game_orientation"
        const val KEY_TURNIP_COMPAT_FLAGS = "turnip_compat_flags"
        const val KEY_CONTROL_STYLE = "control_style"
        const val KEY_DIRECTIONAL = "touch_directional"
        const val KEY_BADGE = "touch_badge"
        const val KEY_PAUSE_MENUS = "pause_on_menus"
        const val KEY_TOUCH_MODE = "touch_mode"
        const val KEY_TOUCH_ENABLED = "touch_enabled"
        const val KEY_RIGHT_STICK = "touch_right_stick"
        const val KEY_TOUCH_HAPTICS = "touch_haptics"
        const val KEY_TOUCH_OPACITY = "touch_opacity"
        const val KEY_TP_PRESET = "tp_preset"
        const val KEY_TP_CUSTOM = "tp_custom"
        const val KEY_TP_ZONES = "tp_zones"
        const val KEY_RT_DIRECT_MIGRATED = "rt_direct_migrated"
        const val KEY_MALI_PRESET = "mali_preset_applied"
        const val KEY_GPU_PRESET = "gpu_preset_applied_v2"
        const val KEY_BILINEAR_MIGRATED = "bilinear_default_061"
        const val KEY_LAST_GAME_EXIT = "last_game_exit_seen"
        const val KEY_CHECK_UPDATES = "check_updates"
        const val KEY_SKIPPED_UPDATE = "skipped_update"
    }
}
