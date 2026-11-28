package com.dfdx047.dragonfury.game

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.dfdx047.dragonfury.controls.ControlAction
import com.dfdx047.dragonfury.controls.ControlElement
import com.dfdx047.dragonfury.controls.ControlIcon
import com.dfdx047.dragonfury.controls.ControlLayout
import com.dfdx047.dragonfury.controls.ElementKind
import com.dfdx047.dragonfury.controls.GameActions
import com.dfdx047.dragonfury.controls.PadInput
import com.dfdx047.dragonfury.data.ButtonBadge
import com.dfdx047.dragonfury.data.ControlStyle
import com.dfdx047.dragonfury.data.Directional
import com.dfdx047.dragonfury.data.Haptic
import com.dfdx047.dragonfury.data.StickMode
import com.dfdx047.dragonfury.data.TouchTuning
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Controles por toque desenhados por cima do jogo (e no editor de layout).
 *
 * Estilos: DRAGON (circulos translucidos com icones de soco, chute, ki,
 * defesa..., nas cores do tema) e classico XBOX / PLAYSTATION (letras ou
 * simbolos). Os botoes de ajuda (ki, agarrao, transformacao...) usam sempre
 * o icone.
 */
@SuppressLint("ViewConstructor")
class TouchControlsView(context: Context) : View(context) {

    interface Listener {
        fun onPress(element: ControlElement)
        fun onRelease(element: ControlElement)
        fun onStick(x: Float, y: Float)
        fun onRightStick(x: Float, y: Float) {}
        fun onDpad(element: ControlElement, inputs: Set<PadInput>)
    }

    interface EditListener {
        fun onSelected(id: String?)
        fun onMoved(layout: ControlLayout)
    }

    var layout: ControlLayout = GameActions.defaultLayout()
        set(value) {
            field = value
            invalidate()
        }
    var style: ControlStyle = ControlStyle.DRAGON
        set(value) {
            field = value
            invalidate()
        }
    /** D-pad de 8 direcoes, analogico ou ambos. */
    var directional: Directional = Directional.DPAD
        set(value) {
            field = value
            invalidate()
        }
    /** Segundo analogico (direito, RX/RY) visivel. */
    var rightStickEnabled: Boolean = false
        set(value) {
            field = value
            invalidate()
        }
    /** Indicacao do botao do comando (Xbox / PlayStation) no canto de cada botao. */
    var badge: ButtonBadge = ButtonBadge.XBOX
        set(value) {
            field = value
            invalidate()
        }
    var globalOpacity: Float = 0.75f
        set(value) {
            field = value.coerceIn(0.1f, 1f)
            invalidate()
        }
    var haptics = true
    /** Toque Pro (0.8): direcional, zona morta, area de toque, deslizar, dois botoes de uma vez, toque alterna, vibracao. */
    var tuning: TouchTuning = TouchTuning()
        set(value) {
            if (value != field) releaseAll()
            field = value
        }
    var editMode = false
    var selectedId: String? = null
        set(value) {
            field = value
            invalidate()
        }
    var listener: Listener? = null
    var editListener: EditListener? = null

    private val density = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val zonePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val editDash = android.graphics.DashPathEffect(floatArrayOf(8f * density, 6f * density), 0f)
    private val zoneDash = android.graphics.DashPathEffect(floatArrayOf(6f * density, 5f * density), 0f)
    private val triPath = Path()
    private val glassShaders = HashMap<Int, RadialGradient>()
    private val pressedShaders = HashMap<Int, RadialGradient>()
    private val knobDragonShaders = HashMap<Int, RadialGradient>()
    private val knobRightDragonShaders = HashMap<Int, RadialGradient>()
    private val knobClassicShaders = HashMap<Int, RadialGradient>()
    private val icons = HashMap<ControlIcon, Drawable>()

    /** id do elemento -> quantos dedos (ou o "toque alterna") o seguram. */
    private val held = HashMap<String, Int>()
    /** Botoes "toque alterna" ligados agora. */
    private val latched = HashSet<String>()
    /** pointerId -> botoes que esse dedo segura (1, ou 2 entre dois botoes). */
    private val pointerButtons = HashMap<Int, MutableSet<String>>()
    /** pointerId -> direcional que esse dedo move. */
    private val pointerDir = HashMap<Int, String>()
    /** Dedos que tocaram um botao "toque alterna": nao deslizam para outros. */
    private val consumed = HashSet<Int>()
    /** Centro do direcional flutuante/dinamico enquanto o dedo esta nele (em px). */
    private val floatCenter = HashMap<String, android.graphics.PointF>()
    private var stickPointer = -1
    private var stickDx = 0f
    private var stickDy = 0f
    private var rightStickPointer = -1
    private var rightStickDx = 0f
    private var rightStickDy = 0f
    private val dpadState = HashMap<String, Set<PadInput>>()

    // Edicao
    private var dragId: String? = null
    private var dragOffX = 0f
    private var dragOffY = 0f

    // Cores Dragon Fury: icones dourados/laranja sobre vidro fosco.
    private val gold = Color.parseColor("#FFD27A")
    private val orange = Color.parseColor("#FF8A1F")
    private val yellow = Color.parseColor("#FFC94A")
    private val kiBlue = Color.parseColor("#47C7FF")
    private val kiBlueDeep = Color.parseColor("#1D6FE0")
    private val glassEdge = Color.parseColor("#FFF3DE")
    private val iconFilterNormal = PorterDuffColorFilter(gold, PorterDuff.Mode.SRC_IN)
    private val iconFilterPressed = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)

    init {
        isHapticFeedbackEnabled = true
    }

    private fun icon(i: ControlIcon): Drawable =
        icons.getOrPut(i) { ContextCompat.getDrawable(context, i.drawable)!!.mutate() }

    private fun baseXFrac(e: ControlElement): Float {
        // Quando D-pad + Analogico estao ativos juntos e no mesmo ponto padrao, separa o analogico para a direita.
        if (!layout.map && directional == Directional.BOTH && e.kind == ElementKind.STICK) {
            val dpad = layout.elements.firstOrNull { it.kind == ElementKind.DPAD && it.visible }
            if (dpad != null && kotlin.math.abs(e.x - dpad.x) < 0.03f && kotlin.math.abs(e.y - dpad.y) < 0.03f) {
                return (e.x + 0.17f).coerceAtMost(0.42f)
            }
        }
        return e.x
    }

    private fun cx(e: ControlElement) = floatCenter[e.id]?.x ?: (baseXFrac(e) * width)
    private fun cy(e: ControlElement) = floatCenter[e.id]?.y ?: (e.y * height)
    private fun isDown(id: String) = (held[id] ?: 0) > 0
    private fun radius(e: ControlElement) = e.sizeDp * density / 2f

    private fun alphaOf(e: ControlElement, base: Float): Int =
        (255 * base * e.opacity * (if (editMode) 1f else globalOpacity)).toInt().coerceIn(0, 255)

    /**
     * Visivel agora: escondido pelo usuario ou pelo tipo de direcional escolhido. No layout
     * do mapa (voo livre, precisa do analogico) cada um so depende do proprio "visivel".
     */
    private fun isShown(e: ControlElement): Boolean = e.visible && when (e.kind) {
        ElementKind.STICK -> layout.map || directional == Directional.STICK || directional == Directional.BOTH
        ElementKind.DPAD -> layout.map || directional == Directional.DPAD || directional == Directional.BOTH
        ElementKind.RIGHT_STICK -> rightStickEnabled
        ElementKind.BUTTON -> true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (tuning.showZones && !editMode) drawZones(canvas)
        for (e in layout.elements) {
            if (!isShown(e)) continue
            when (e.kind) {
                ElementKind.BUTTON -> drawButton(canvas, e)
                ElementKind.STICK -> drawStick(canvas, e, isRight = false)
                ElementKind.RIGHT_STICK -> drawStick(canvas, e, isRight = true)
                ElementKind.DPAD -> drawDpad(canvas, e)
            }
            if (editMode && e.id == selectedId) {
                ring.color = yellow
                ring.alpha = 255
                ring.strokeWidth = 2.5f * density
                ring.pathEffect = editDash
                canvas.drawCircle(cx(e), cy(e), radius(e) + 6 * density, ring)
                ring.pathEffect = null
            }
        }
    }

    /**
     * "Mostrar zonas" do Toque Pro: a area de toque de cada botao (tracejado), a faixa entre dois botoes que aperta os
     * dois (a elipse com focos nos centros, menos o miolo de cada um) e, no D-pad, a zona morta e os setores diagonais.
     */
    private fun drawZones(c: Canvas) {
        val zone = zonePaint
        ring.pathEffect = zoneDash
        ring.strokeWidth = 1.5f * density
        ring.color = glassEdge
        ring.alpha = 120
        val buttons = layout.elements.filter { isShown(it) && it.kind == ElementKind.BUTTON }
        if (tuning.dualPress && !layout.menu) {
            zone.color = orange
            zone.alpha = 70
            val cands = buttons.filter(::pairable)
            for (i in cands.indices) for (j in i + 1 until cands.size) {
                val a = cands[i]
                val b = cands[j]
                val ab = hypot(cx(a) - cx(b), cy(a) - cy(b))
                if (ab > (reachOf(a) + reachOf(b)) * 1.9f || ab == 0f) continue
                val k = tuning.dualZone.score
                val major = k * ab / 2f
                val minor = ab / 2f * kotlin.math.sqrt(k * k - 1f)
                c.save()
                c.translate((cx(a) + cx(b)) / 2f, (cy(a) + cy(b)) / 2f)
                c.rotate(Math.toDegrees(atan2((cy(b) - cy(a)).toDouble(), (cx(b) - cx(a)).toDouble())).toFloat())
                c.drawOval(-major, -minor, major, minor, zone)
                c.restore()
            }
        }
        for (e in buttons) c.drawCircle(cx(e), cy(e), reachOf(e), ring)
        shownDirectional()?.let { d ->
            val x = cx(d)
            val y = cy(d)
            val r = radius(d)
            c.drawCircle(x, y, reachOf(d), ring)
            if (d.kind == ElementKind.DPAD) {
                zone.color = orange
                zone.alpha = 90
                c.drawCircle(x, y, r * tuning.dpadDead / 100f, zone)
                // Setores diagonais: entre 45-h e 45+h graus de cada quadrante.
                zone.alpha = 45
                val h = tuning.dpadDiagonal / 2f
                for (q in 0 until 4) {
                    val mid = 45f + 90f * q
                    c.drawArc(x - r, y - r, x + r, y + r, mid - h, 2 * h, true, zone)
                }
            } else {
                zone.color = orange
                zone.alpha = 90
                c.drawCircle(x, y, r * 0.69f * tuning.stickRange / 100f * tuning.stickDead / 100f, zone)
            }
        }
        ring.pathEffect = null
    }

    /** Entrada principal do botao (para o rotulo classico). */
    private fun mainInput(e: ControlElement): PadInput? =
        (e.action as? ControlAction.Press)?.inputs?.singleOrNull()

    private fun isFaceButton(e: ControlElement): Boolean =
        mainInput(e) in setOf(PadInput.A, PadInput.B, PadInput.X, PadInput.Y)

    /**
     * Fundo "vidro fosco": branco muito translucido com um brilho em cima e uma
     * borda clara fina. Premido: o vidro acende em laranja por baixo do icone.
     * Os gradientes ficam em cache por raio (zero alocacoes por frame em onDraw).
     */
    private fun drawGlass(c: Canvas, e: ControlElement, x: Float, y: Float, r: Float, down: Boolean) {
        val key = (r * 2f).toInt().coerceAtLeast(1)
        val baseShader = glassShaders.getOrPut(key) {
            RadialGradient(
                0f, -r * 0.45f, r * 1.4f,
                intArrayOf(Color.argb(95, 255, 255, 255), Color.argb(38, 255, 255, 255), Color.argb(26, 20, 16, 40)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
            )
        }
        c.save()
        c.translate(x, y)
        fill.shader = baseShader
        fill.alpha = alphaOf(e, 1f)
        c.drawCircle(0f, 0f, r, fill)
        if (down) {
            fill.shader = pressedShaders.getOrPut(key) {
                RadialGradient(
                    0f, 0f, r,
                    intArrayOf(Color.argb(170, 255, 201, 74), Color.argb(110, 255, 138, 31), Color.argb(0, 255, 138, 31)),
                    floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP,
                )
            }
            fill.alpha = alphaOf(e, 1f)
            c.drawCircle(0f, 0f, r, fill)
        }
        c.restore()
        fill.shader = null
        ring.strokeWidth = 1.5f * density
        ring.color = if (down) yellow else glassEdge
        ring.alpha = alphaOf(e, if (down) 0.95f else 0.55f)
        c.drawCircle(x, y, r - ring.strokeWidth / 2, ring)
    }

    private fun drawButton(c: Canvas, e: ControlElement) {
        val x = cx(e)
        val y = cy(e)
        val r = radius(e)
        val down = isDown(e.id)
        // Nos menus os A/B/X/Y mostram sempre o simbolo do comando (no estilo Dragon
        // Fury, o da indicacao escolhida).
        val classic = (style != ControlStyle.DRAGON || layout.menu) && isFaceButton(e)
        val psGlyph = style == ControlStyle.PLAYSTATION || (style == ControlStyle.DRAGON && badge == ButtonBadge.PLAYSTATION)

        drawGlass(c, e, x, y, r, down)

        if (classic) {
            drawClassicGlyph(c, mainInput(e)!!, psGlyph, x, y, r * 0.95f, alphaOf(e, 1f))
        } else if (layout.menu && e.icon == ControlIcon.MACRO && mainInput(e) != null) {
            text.color = if (down) Color.WHITE else gold
            text.alpha = alphaOf(e, 1f)
            text.textSize = r * 0.5f
            c.drawText(GameActions.classicLabel(mainInput(e)!!, psGlyph), x, y + text.textSize / 3, text)
        } else if (e.icon == ControlIcon.MACRO && e.label.isNotBlank()) {
            text.color = if (down) Color.WHITE else gold
            text.alpha = alphaOf(e, 1f)
            text.textSize = r * 0.55f
            c.drawText(e.label.take(4), x, y + text.textSize / 3, text)
        } else {
            val d = icon(e.icon)
            val s = (r * 1.05f).toInt()
            d.setBounds((x - s / 2).toInt(), (y - s / 2).toInt(), (x + s / 2).toInt(), (y + s / 2).toInt())
            d.colorFilter = if (down) iconFilterPressed else iconFilterNormal
            d.alpha = alphaOf(e, 1f)
            d.draw(c)
        }
        // Indicacao do botao do comando no canto (nos classicos so nos que nao sao A/B/X/Y).
        val badgeStyle = when {
            style == ControlStyle.XBOX -> ButtonBadge.XBOX
            style == ControlStyle.PLAYSTATION -> ButtonBadge.PLAYSTATION
            else -> badge
        }
        if (badgeStyle != ButtonBadge.NONE && !classic && !layout.menu) drawBadge(c, e, badgeStyle == ButtonBadge.PLAYSTATION, x, y, r)
    }

    /** O que o botao faz no comando: um botao, uma combinacao ou "defesa + tras tras". */
    private fun badgeInputs(e: ControlElement): Pair<List<PadInput>, String> = when (val a = e.action) {
        is ControlAction.Press -> a.inputs.toList() to ""
        is ControlAction.Sequence -> {
            val firstButtons = a.steps.flatMap { it.inputs }.filter { it.ordinal <= PadInput.R3.ordinal }.distinct()
            val dirs = a.steps.count { PadInput.BACKWARD in it.inputs }
            firstButtons to (if (dirs > 0) "◀".repeat(dirs.coerceAtMost(2)) else "")
        }
    }

    private fun drawBadge(c: Canvas, e: ControlElement, ps: Boolean, x: Float, y: Float, r: Float) {
        val (inputs, suffix) = badgeInputs(e)
        if (inputs.isEmpty()) return
        // Selo pequeno a 45 graus, em cima a direita.
        val br = (r * 0.36f).coerceIn(9f * density, 15f * density)
        val bx = x + r * 0.72f
        val by = y - r * 0.72f
        val face = inputs.filter { it in setOf(PadInput.A, PadInput.B, PadInput.X, PadInput.Y) }
        val label = if (face.size == inputs.size && face.size == 1 && suffix.isEmpty()) null
        else inputs.joinToString("+") { GameActions.classicLabel(it, ps) } + suffix
        if (label != null) {
            // Texto (LB, R1, ✕◀◀, X+Y...): pilula escura translucida.
            text.textSize = br * 0.95f
            val w = text.measureText(label) + br * 0.9f
            fill.shader = null
            fill.color = Color.argb(150, 12, 10, 28)
            fill.alpha = alphaOf(e, 0.75f)
            c.drawRoundRect(bx - w / 2, by - br * 0.8f, bx + w / 2, by + br * 0.8f, br, br, fill)
            text.color = Color.WHITE
            text.alpha = alphaOf(e, 1f)
            c.drawText(label, bx, by + text.textSize / 3, text)
            return
        }
        fill.shader = null
        fill.color = Color.argb(160, 12, 10, 28)
        fill.alpha = alphaOf(e, 0.8f)
        c.drawCircle(bx, by, br, fill)
        drawClassicGlyph(c, face[0], ps, bx, by, br * 1.05f, alphaOf(e, 1f))
    }

    private fun classicColor(i: PadInput, ps: Boolean): Int = if (ps) {
        when (i) {
            PadInput.A -> Color.parseColor("#7CB2E8")
            PadInput.B -> Color.parseColor("#FF6666")
            PadInput.X -> Color.parseColor("#E899C9")
            else -> Color.parseColor("#40E2A0")
        }
    } else {
        when (i) {
            PadInput.A -> Color.parseColor("#5DC21E")
            PadInput.B -> Color.parseColor("#E5312C")
            PadInput.X -> Color.parseColor("#2C8BE5")
            else -> Color.parseColor("#F6C41B")
        }
    }

    /** Letra do Xbox ou simbolo do PlayStation, centrado em (x, y) com raio r. */
    private fun drawClassicGlyph(c: Canvas, i: PadInput, ps: Boolean, x: Float, y: Float, r: Float, alpha: Int) {
        val color = classicColor(i, ps)
        if (!ps) {
            text.color = color
            text.alpha = alpha
            text.textSize = r * 0.9f
            c.drawText(GameActions.classicLabel(i, false), x, y + text.textSize / 3, text)
            return
        }
        ring.color = color
        ring.alpha = alpha
        ring.strokeWidth = (r * 0.12f).coerceAtLeast(1.5f * density)
        val s = r * 0.42f
        when (i) {
            PadInput.A -> { // cruz
                c.drawLine(x - s, y - s, x + s, y + s, ring)
                c.drawLine(x - s, y + s, x + s, y - s, ring)
            }
            PadInput.B -> c.drawCircle(x, y, s, ring)
            PadInput.X -> c.drawRect(x - s * 0.9f, y - s * 0.9f, x + s * 0.9f, y + s * 0.9f, ring)
            else -> {
                triPath.reset()
                triPath.moveTo(x, y - s)
                triPath.lineTo(x + s, y + s * 0.75f)
                triPath.lineTo(x - s, y + s * 0.75f)
                triPath.close()
                c.drawPath(triPath, ring)
            }
        }
    }

    private fun drawStick(c: Canvas, e: ControlElement, isRight: Boolean) {
        val x = cx(e)
        val y = cy(e)
        val r = radius(e)
        drawGlass(c, e, x, y, r, false)
        text.color = if (isRight) kiBlue else gold
        text.alpha = alphaOf(e, 0.7f)
        text.textSize = r * 0.16f
        c.drawText("▲", x, y - r * 0.72f, text)
        c.drawText("▼", x, y + r * 0.84f, text)
        c.drawText("◀", x - r * 0.78f, y + r * 0.06f, text)
        c.drawText("▶", x + r * 0.78f, y + r * 0.06f, text)
        // Pomo: esfera do dragao (esquerdo) ou energia azul "R" (direito).
        val active = (if (isRight) rightStickPointer >= 0 else stickPointer >= 0) && !editMode
        val dx = if (isRight) rightStickDx else stickDx
        val dy = if (isRight) rightStickDy else stickDy
        val kx = x + (if (active) dx else 0f) * r * 0.55f
        val ky = y + (if (active) dy else 0f) * r * 0.55f
        val kr = r * 0.4f
        val key = (kr * 2f).toInt().coerceAtLeast(1)
        val knobShader = when {
            style != ControlStyle.DRAGON -> knobClassicShaders.getOrPut(key) {
                RadialGradient(-kr * 0.3f, -kr * 0.3f, kr * 1.3f, intArrayOf(Color.LTGRAY, Color.GRAY), null, Shader.TileMode.CLAMP)
            }
            isRight -> knobRightDragonShaders.getOrPut(key) {
                RadialGradient(-kr * 0.3f, -kr * 0.3f, kr * 1.3f, intArrayOf(kiBlue, kiBlueDeep), null, Shader.TileMode.CLAMP)
            }
            else -> knobDragonShaders.getOrPut(key) {
                RadialGradient(-kr * 0.3f, -kr * 0.3f, kr * 1.3f, intArrayOf(yellow, orange), null, Shader.TileMode.CLAMP)
            }
        }
        c.save()
        c.translate(kx, ky)
        fill.shader = knobShader
        fill.alpha = alphaOf(e, if (active) 0.9f else 0.65f)
        c.drawCircle(0f, 0f, kr, fill)
        c.restore()
        fill.shader = null
        if (isRight) {
            text.color = Color.WHITE
            text.alpha = alphaOf(e, 0.95f)
            text.textSize = kr * 0.85f
            c.drawText("R", kx, ky + text.textSize / 3f, text)
        } else if (style == ControlStyle.DRAGON) {
            text.color = Color.parseColor("#D7261E")
            text.alpha = alphaOf(e, 0.9f)
            text.textSize = kr * 0.55f
            c.drawText("★", kx, ky - kr * 0.12f, text)
            c.drawText("★★", kx, ky + kr * 0.42f, text)
        }
    }

    /**
     * D-pad de 8 direcoes: vidro redondo com as 4 setas e 4 marcas nas
     * diagonais; as direcoes premidas (incluindo diagonais) acendem.
     */
    private fun drawDpad(c: Canvas, e: ControlElement) {
        val x = cx(e)
        val y = cy(e)
        val r = radius(e)
        val state = dpadState[e.id].orEmpty()
        drawGlass(c, e, x, y, r, false)
        // Cruz
        val arm = r * 0.30f
        fill.shader = null
        fill.color = Color.argb(70, 255, 255, 255)
        fill.alpha = alphaOf(e, 0.6f)
        c.drawRoundRect(x - arm, y - r * 0.82f, x + arm, y + r * 0.82f, arm * 0.4f, arm * 0.4f, fill)
        c.drawRoundRect(x - r * 0.82f, y - arm, x + r * 0.82f, y + arm, arm * 0.4f, arm * 0.4f, fill)
        // Direcoes premidas acendem em laranja.
        fun lit(dir: PadInput, l: Float, t: Float, rr: Float, b: Float) {
            if (dir !in state) return
            fill.color = orange
            fill.alpha = alphaOf(e, 0.75f)
            c.drawRoundRect(l, t, rr, b, arm * 0.4f, arm * 0.4f, fill)
        }
        lit(PadInput.UP, x - arm, y - r * 0.82f, x + arm, y - arm)
        lit(PadInput.DOWN, x - arm, y + arm, x + arm, y + r * 0.82f)
        lit(PadInput.LEFT, x - r * 0.82f, y - arm, x - arm, y + arm)
        lit(PadInput.RIGHT, x + arm, y - arm, x + r * 0.82f, y + arm)
        // Setas
        text.color = gold
        text.alpha = alphaOf(e, 1f)
        text.textSize = r * 0.24f
        c.drawText("▲", x, y - r * 0.5f, text)
        c.drawText("▼", x, y + r * 0.62f, text)
        c.drawText("◀", x - r * 0.56f, y + r * 0.08f, text)
        c.drawText("▶", x + r * 0.56f, y + r * 0.08f, text)
        // Diagonais (marcas que acendem quando a diagonal esta premida)
        val d = r * 0.62f
        for ((dx, dy) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) {
            val h = if (dx < 0) PadInput.LEFT else PadInput.RIGHT
            val v = if (dy < 0) PadInput.UP else PadInput.DOWN
            val on = h in state && v in state
            fill.color = if (on) yellow else glassEdge
            fill.alpha = alphaOf(e, if (on) 0.95f else 0.45f)
            c.drawCircle(x + dx * d * 0.72f, y + dy * d * 0.72f, r * (if (on) 0.07f else 0.045f), fill)
        }
        // Centro
        fill.color = Color.argb(60, 255, 255, 255)
        fill.alpha = alphaOf(e, 0.6f)
        c.drawCircle(x, y, arm * 0.7f, fill)
    }

    // ------------------------------------------------------------------ toque

    /** Ate onde um toque conta para o elemento: botoes pela area de toque do Toque Pro, direcionais com folga fixa. */
    private fun reachOf(e: ControlElement): Float =
        radius(e) * (if (e.kind == ElementKind.BUTTON) tuning.hitArea / 100f else tuning.dpadReach / 100f)

    private fun hit(px: Float, py: Float): ControlElement? {
        var best: ControlElement? = null
        var bestD = Float.MAX_VALUE
        for (e in layout.elements) {
            if (!isShown(e)) continue
            val reach = reachOf(e)
            val d = hypot(px - cx(e), py - cy(e))
            if (d <= reach && d / reach < bestD) {
                bestD = d / reach
                best = e
            }
        }
        return best
    }

    private fun isToggle(e: ControlElement) = !layout.menu && e.id in tuning.toggles

    /** Botoes que podem entrar num aperto duplo: os de luta (nao Start/Back nem os alternados). */
    private fun pairable(e: ControlElement): Boolean {
        if (e.kind != ElementKind.BUTTON || isToggle(e) || e.id in tuning.dualExclude) return false
        // Macros (carregar ki) nao entram: um toque de raspao nao deve disparar uma sequencia.
        val ins = (e.action as? ControlAction.Press)?.inputs ?: return false
        return PadInput.START !in ins && PadInput.BACK !in ins
    }

    /**
     * Os botoes sob o dedo: o mais perto dentro da area de toque e, com o aperto duplo (so nos layouts de luta), tambem
     * o vizinho quando o dedo esta no meio dos dois (na lente entre os centros) e nao no miolo de um so.
     */
    private fun buttonsAt(px: Float, py: Float): List<ControlElement> {
        val buttons = layout.elements.filter { isShown(it) && it.kind == ElementKind.BUTTON }
        val ranked = buttons.map { it to hypot(px - cx(it), py - cy(it)) / reachOf(it) }.sortedBy { it.second }
        val first = ranked.firstOrNull()?.takeIf { it.second <= 1f }
        if (!tuning.dualPress || layout.menu) return listOfNotNull(first?.first)
        if (first != null && (!pairable(first.first) || first.second < 0.7f)) return listOf(first.first)
        // O par mais perto em que o dedo fica entre os dois: soma das distancias ate 8% acima da distancia entre eles.
        var bestPair: Pair<ControlElement, ControlElement>? = null
        var bestScore = Float.MAX_VALUE
        val cands = ranked.take(4).map { it.first }.filter(::pairable)
        for (i in cands.indices) for (j in i + 1 until cands.size) {
            val a = cands[i]
            val b = cands[j]
            val ab = hypot(cx(a) - cx(b), cy(a) - cy(b))
            if (ab > (reachOf(a) + reachOf(b)) * 1.9f) continue
            val sum = hypot(px - cx(a), py - cy(a)) + hypot(px - cx(b), py - cy(b))
            val score = sum / ab
            if (score <= tuning.dualZone.score && score < bestScore) {
                bestScore = score
                bestPair = a to b
            }
        }
        bestPair?.let { return listOf(it.first, it.second) }
        return listOfNotNull(first?.first)
    }

    /** O direcional que aparece agora (o do mapa e o analogico; senao o escolhido). */
    private fun shownDirectional(): ControlElement? =
        layout.elements.firstOrNull { isShown(it) && it.kind == ElementKind.STICK } ?: layout.elements.firstOrNull { isShown(it) && it.kind == ElementKind.DPAD }

    /** O analogico flutua (flutuante ou dinamico); o D-pad fica sempre no lugar. */
    private fun floats(e: ControlElement?) = e != null && e.kind == ElementKind.STICK && tuning.stickMode != StickMode.FIXED

    /** Zona do direcional flutuante: a metade esquerda, abaixo da faixa dos botoes de cima. */
    private fun inFloatZone(x: Float, y: Float) = x < width * 0.45f && y > height * 0.28f

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (editMode) return onEditTouch(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = ev.actionIndex
                fingerDown(ev.getPointerId(i), ev.getX(i), ev.getY(i))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until ev.pointerCount) fingerMove(ev.getPointerId(i), ev.getX(i), ev.getY(i))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> endPointer(ev.getPointerId(ev.actionIndex))
            MotionEvent.ACTION_CANCEL -> (pointerButtons.keys + pointerDir.keys + consumed).toList().forEach(::endPointer)
        }
        return true
    }

    private fun fingerDown(pid: Int, x: Float, y: Float) {
        val buttons = buttonsAt(x, y)
        val target = hit(x, y)
        // Um botao ganha de um direcional quando o dedo esta mais dentro dele.
        if (buttons.isNotEmpty() && (target == null || target.kind == ElementKind.BUTTON)) {
            val first = buttons[0]
            if (isToggle(first)) {
                consumed += pid
                if (latched.remove(first.id)) release(first) else {
                    latched += first.id
                    press(first)
                }
                return
            }
            val set = HashSet<String>()
            for (b in buttons) {
                set += b.id
                press(b)
            }
            pointerButtons[pid] = set
            return
        }
        val dir = when {
            target != null && target.kind != ElementKind.BUTTON -> target
            inFloatZone(x, y) && floats(shownDirectional()) -> shownDirectional()
            else -> null
        } ?: return
        if (pointerDir.containsValue(dir.id)) return
        pointerDir[pid] = dir.id
        if (floats(dir)) floatCenter[dir.id] = android.graphics.PointF(x, y)
        if (dir.kind == ElementKind.STICK) stickPointer = pid
        if (dir.kind == ElementKind.RIGHT_STICK) rightStickPointer = pid
        moveDirectional(dir, x, y)
    }

    private fun fingerMove(pid: Int, x: Float, y: Float) {
        pointerDir[pid]?.let { id ->
            val e = layout.elements.firstOrNull { it.id == id } ?: return
            moveDirectional(e, x, y)
            return
        }
        if (pid in consumed || !tuning.slide) return
        val set = pointerButtons[pid] ?: return
        // Deslizar: os botoes sob o dedo passam a ser os apertados; fora de todos, fica o que estava.
        val now = buttonsAt(x, y).filter { !isToggle(it) }
        if (now.isEmpty()) return
        val ids = now.map { it.id }.toSet()
        if (ids == set) return
        for (id in set.toList()) if (id !in ids) {
            set -= id
            layout.elements.firstOrNull { it.id == id }?.let(::release)
        }
        for (e in now) if (set.add(e.id)) press(e, slid = true)
    }

    private fun moveDirectional(e: ControlElement, x: Float, y: Float) {
        // Dinamico: o centro vem atras do polegar quando ele passa da borda.
        if (e.kind == ElementKind.STICK && tuning.stickMode == StickMode.DYNAMIC) {
            val c = floatCenter[e.id]
            if (c != null) {
                val edge = radius(e) * (if (e.kind == ElementKind.STICK) 0.55f else 0.6f)
                val d = hypot(x - c.x, y - c.y)
                if (d > edge) {
                    val k = (d - edge) / d
                    c.x += (x - c.x) * k
                    c.y += (y - c.y) * k
                }
            }
        }
        when (e.kind) {
            ElementKind.STICK -> updateStick(e, x, y, isRight = false)
            ElementKind.RIGHT_STICK -> updateStick(e, x, y, isRight = true)
            ElementKind.DPAD -> updateDpad(e, x, y)
            ElementKind.BUTTON -> {}
        }
    }

    private fun endPointer(pid: Int) {
        consumed -= pid
        pointerButtons.remove(pid)?.forEach { id -> layout.elements.firstOrNull { it.id == id }?.let(::release) }
        val id = pointerDir.remove(pid) ?: return
        floatCenter.remove(id)
        val e = layout.elements.firstOrNull { it.id == id }
        if (e == null || e.kind == ElementKind.STICK) {
            stickPointer = -1
            stickDx = 0f
            stickDy = 0f
            listener?.onStick(0f, 0f)
        }
        if (e != null && e.kind == ElementKind.RIGHT_STICK) {
            rightStickPointer = -1
            rightStickDx = 0f
            rightStickDy = 0f
            listener?.onRightStick(0f, 0f)
        }
        if (e != null && e.kind == ElementKind.DPAD) {
            dpadState.remove(e.id)
            listener?.onDpad(e, emptySet())
        }
        invalidate()
    }

    private fun buzz() {
        if (!haptics) return
        when (tuning.haptic) {
            Haptic.OFF -> {}
            Haptic.LIGHT -> performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            Haptic.STRONG -> performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    /** Mais um dedo (ou o alterna) segura o botao: o comando so ve o aperto no primeiro. */
    private fun press(e: ControlElement, slid: Boolean = false) {
        val n = (held[e.id] ?: 0) + 1
        held[e.id] = n
        if (n > 1) return
        if (!slid || tuning.slideHaptic) buzz()
        listener?.onPress(e)
        invalidate()
    }

    private fun release(e: ControlElement) {
        val n = (held[e.id] ?: return) - 1
        if (n > 0) {
            held[e.id] = n
            return
        }
        held.remove(e.id)
        listener?.onRelease(e)
        invalidate()
    }

    private fun updateStick(e: ControlElement, px: Float, py: Float, isRight: Boolean) {
        // Curso: a inclinacao toda a stickRange% de 0.69 do raio (80% = os 0.55 de antes).
        val r = radius(e) * 0.69f * tuning.stickRange / 100f
        var dx = (px - cx(e)) / r
        var dy = (py - cy(e)) / r
        val len = hypot(dx, dy)
        // Zona morta: nada ate a borda dela; dali a inclinacao cresce de 0 a 1 (andar devagar continua possivel).
        val dead = tuning.stickDead / 100f
        if (len <= dead || len == 0f) {
            dx = 0f
            dy = 0f
        } else {
            val t = ((len - dead) / (1f - dead)).coerceIn(0f, 1f)
            dx = dx / len * t
            dy = dy / len * t
        }
        if (isRight) {
            rightStickDx = dx
            rightStickDy = dy
            listener?.onRightStick(dx, dy)
        } else {
            stickDx = dx
            stickDy = dy
            listener?.onStick(dx, dy)
        }
        invalidate()
    }

    private fun updateDpad(e: ControlElement, px: Float, py: Float) {
        val dx = px - cx(e)
        val dy = py - cy(e)
        val dead = radius(e) * (tuning.dpadDead / 100f).coerceAtLeast(0.06f)
        val set = HashSet<PadInput>()
        if (hypot(dx, dy) > dead) {
            // 8 direcoes; cada diagonal ocupa dpadDiagonal graus (45 = setores iguais), o resto e das 4 retas.
            val a = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
            val h = tuning.dpadDiagonal / 2.0
            if (kotlin.math.abs(a) < 45 + h) set += PadInput.RIGHT
            if (kotlin.math.abs(a) > 135 - h) set += PadInput.LEFT
            if (a > 45 - h && a < 135 + h) set += PadInput.DOWN
            if (a < -(45 - h) && a > -(135 + h)) set += PadInput.UP
        }
        if (dpadState[e.id] != set) {
            if (set.isNotEmpty() && dpadState[e.id].isNullOrEmpty()) buzz()
            dpadState[e.id] = set
            listener?.onDpad(e, set)
            invalidate()
        }
    }

    /** Solta tudo (ex.: o jogo foi para segundo plano, ou o layout trocou), os alternados tambem. */
    fun releaseAll() {
        (pointerButtons.keys + pointerDir.keys + consumed).toList().forEach(::endPointer)
        latched.toList().forEach { id ->
            latched.remove(id)
            layout.elements.firstOrNull { it.id == id }?.let(::release)
        }
        held.keys.toList().forEach { id -> layout.elements.firstOrNull { it.id == id }?.let { listener?.onRelease(it) } }
        held.clear()
        floatCenter.clear()
        invalidate()
    }

    // ----------------------------------------------------------------- edicao

    private fun onEditTouch(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val e = hit(ev.x, ev.y)
                selectedId = e?.id
                editListener?.onSelected(e?.id)
                if (e != null) {
                    dragId = e.id
                    dragOffX = ev.x - cx(e)
                    dragOffY = ev.y - cy(e)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val id = dragId ?: return true
                if (width == 0 || height == 0) return true
                val nx = ((ev.x - dragOffX) / width).coerceIn(0f, 1f)
                val ny = ((ev.y - dragOffY) / height).coerceIn(0f, 1f)
                layout = layout.copy(elements = layout.elements.map { if (it.id == id) it.copy(x = nx, y = ny) else it })
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragId != null) editListener?.onMoved(layout)
                dragId = null
            }
        }
        return true
    }
}
