package com.dfdx047.dragonfury.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Toque Pro (0.8): como o controle na tela responde ao dedo. Gravado nas preferencias do launcher
 * (LauncherPrefs.touchTuning), que o processo do jogo le ao voltar ao primeiro plano (GameOverlay).
 *
 * O D-pad fica sempre onde foi posto no editor: o jogo e de D-pad e um D-pad que muda de lugar faz o polegar perder a
 * referencia. O flutuante e o dinamico so valem para o analogico (o do mapa do Dragon Universe, ou o escolhido no lugar
 * do D-pad).
 */

/**
 * Onde fica o analogico: FIXED onde foi posto no editor; FLOATING nasce onde o polegar toca (no lado esquerdo da tela);
 * DYNAMIC como o flutuante, e o centro segue o polegar quando ele passa da borda (virar para o outro lado e imediato).
 */
enum class StickMode(val key: String) { FIXED("fixed"), FLOATING("floating"), DYNAMIC("dynamic") }

/** A vibracao ao apertar: nenhuma, leve, forte. */
enum class Haptic(val key: String) { OFF("off"), LIGHT("light"), STRONG("strong") }

/** Os modos prontos e o do jogador. */
enum class TouchPreset(val key: String) { CASUAL("casual"), COMPETITIVE("competitive"), CUSTOM("custom") }

/** Largura da faixa entre dois botoes que aperta os dois: estreita, normal, larga. */
enum class DualZone(val key: String, val score: Float) { NARROW("narrow", 1.04f), NORMAL("normal", 1.08f), WIDE("wide", 1.15f) }

/**
 * Os ajustes.
 *
 * D-pad: [dpadDead] % do raio em que nada e mandado; [dpadDiagonal] graus de cada setor diagonal (45 = as 8 direcoes
 * iguais; menos = diagonais mais dificeis, menos golpes trocados); [dpadReach] % do raio desenhado em que o primeiro
 * toque ainda pega o D-pad (depois o dedo pode sair dele a vontade).
 *
 * Analogico: [stickMode]; [stickDead] % do curso parado; [stickRange] % do raio que da a inclinacao toda.
 *
 * Botoes: [hitArea] % do tamanho desenhado que conta como toque; [slide] o dedo que escorrega de um botao para outro
 * aperta o novo; [dualPress] o dedo entre dois botoes aperta os dois, com a faixa [dualZone], so entre os botoes que
 * nao estao em [dualExclude]; [toggles] ids em que um toque segura e o seguinte solta.
 *
 * Resposta: [haptic]; [slideHaptic] vibra tambem ao entrar num botao deslizando; [showZones] desenha a area de toque
 * de cada botao e as diagonais do D-pad (para aprender e ajustar).
 */
data class TouchTuning(
    val preset: TouchPreset = TouchPreset.CASUAL,
    val dpadDead: Int = 22,
    val dpadDiagonal: Int = 45,
    val dpadReach: Int = 145,
    val stickMode: StickMode = StickMode.DYNAMIC,
    val stickDead: Int = 15,
    val stickRange: Int = 80,
    val hitArea: Int = 135,
    val slide: Boolean = true,
    val dualPress: Boolean = true,
    val dualZone: DualZone = DualZone.NORMAL,
    val dualExclude: Set<String> = DEFAULT_DUAL_EXCLUDE,
    val toggles: Set<String> = setOf(TOGGLE_CHARGE),
    val haptic: Haptic = Haptic.STRONG,
    val slideHaptic: Boolean = true,
    val showZones: Boolean = false,
) {
    fun toJson(): String = JSONObject()
        .put("dpadDead", dpadDead)
        .put("dpadDiagonal", dpadDiagonal)
        .put("dpadReach", dpadReach)
        .put("stickMode", stickMode.key)
        .put("stickDead", stickDead)
        .put("stickRange", stickRange)
        .put("hitArea", hitArea)
        .put("slide", slide)
        .put("dualPress", dualPress)
        .put("dualZone", dualZone.key)
        .put("dualExclude", JSONArray(dualExclude.toList()))
        .put("toggles", JSONArray(toggles.toList()))
        .put("haptic", haptic.key)
        .put("slideHaptic", slideHaptic)
        .put("showZones", showZones)
        .toString()

    companion object {
        const val TOGGLE_GUARD = "guard"
        const val TOGGLE_CHARGE = "charge"
        /** Botoes da luta que podem ser "toque alterna": os que se seguram. */
        val TOGGLE_CANDIDATES = listOf(TOGGLE_GUARD, TOGGLE_CHARGE)
        /** Botoes da luta que podem entrar no aperto duplo (os 4 de ataque e os 4 de ombro). */
        val DUAL_CANDIDATES = listOf("punch", "kick", "ki", "guard", "grab", "transform", "hyper", "counter")
        /** Os de ombro ficam fora por padrao: estao longe do losango e um raspao neles troca o golpe. */
        val DEFAULT_DUAL_EXCLUDE = setOf("grab", "transform", "hyper", "counter")

        val CASUAL = TouchTuning()

        /**
         * Competitivo: diagonais estreitas e zonas mortas pequenas (direcoes exatas e rapidas), area de toque perto do
         * desenho e faixa dupla estreita (menos toques trocados), nada alternado, vibracao leve so ao apertar.
         */
        val COMPETITIVE = TouchTuning(
            preset = TouchPreset.COMPETITIVE,
            dpadDead = 14,
            dpadDiagonal = 32,
            dpadReach = 125,
            stickMode = StickMode.FLOATING,
            stickDead = 8,
            stickRange = 65,
            hitArea = 115,
            dualZone = DualZone.NARROW,
            toggles = emptySet(),
            haptic = Haptic.LIGHT,
            slideHaptic = false,
        )

        fun preset(p: TouchPreset, custom: TouchTuning): TouchTuning = when (p) {
            TouchPreset.CASUAL -> CASUAL
            TouchPreset.COMPETITIVE -> COMPETITIVE
            TouchPreset.CUSTOM -> custom.copy(preset = TouchPreset.CUSTOM)
        }

        /** Le o Personalizado gravado; o que faltar ou vier fora dos limites fica com o valor do Casual. */
        fun fromJson(s: String?): TouchTuning? {
            if (s.isNullOrBlank()) return null
            return try {
                val o = JSONObject(s)
                val d = CASUAL
                fun int(k: String, def: Int, lo: Int, hi: Int) = o.optInt(k, def).coerceIn(lo, hi)
                fun set(k: String, def: Set<String>, allowed: List<String>): Set<String> {
                    val a = o.optJSONArray(k) ?: return def
                    return (0 until a.length()).map { a.optString(it) }.filter { it in allowed }.toSet()
                }
                TouchTuning(
                    preset = TouchPreset.CUSTOM,
                    dpadDead = int("dpadDead", d.dpadDead, 0, 45),
                    dpadDiagonal = int("dpadDiagonal", d.dpadDiagonal, 10, 70),
                    dpadReach = int("dpadReach", d.dpadReach, 100, 180),
                    stickMode = StickMode.entries.firstOrNull { it.key == o.optString("stickMode") } ?: d.stickMode,
                    stickDead = int("stickDead", d.stickDead, 0, 40),
                    stickRange = int("stickRange", d.stickRange, 40, 100),
                    hitArea = int("hitArea", d.hitArea, 90, 170),
                    slide = o.optBoolean("slide", d.slide),
                    dualPress = o.optBoolean("dualPress", d.dualPress),
                    dualZone = DualZone.entries.firstOrNull { it.key == o.optString("dualZone") } ?: d.dualZone,
                    dualExclude = set("dualExclude", d.dualExclude, DUAL_CANDIDATES),
                    toggles = set("toggles", d.toggles, TOGGLE_CANDIDATES),
                    haptic = Haptic.entries.firstOrNull { it.key == o.optString("haptic") } ?: d.haptic,
                    slideHaptic = o.optBoolean("slideHaptic", d.slideHaptic),
                    showZones = o.optBoolean("showZones", d.showZones),
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}
