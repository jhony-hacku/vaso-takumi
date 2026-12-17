package com.vasotakumi

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Círculo de fuerzas G en todas las direcciones.
 * El punto va hacia donde te empuja la fuerza: frenar -> arriba, acelerar -> abajo,
 * curva a la izquierda -> derecha. La mancha guarda el máximo por dirección y el
 * círculo punteado es lo que aguanta sin regarse el agua que queda.
 */
class GForceView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    var physics: SloshPhysics? = null

    private val dp = resources.displayMetrics.density

    private fun fill(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c }
    private fun line(c: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = c
        style = Paint.Style.STROKE
        strokeWidth = width * dp
        strokeCap = Paint.Cap.ROUND
    }

    private val discPaint = fill(0xFF181D24.toInt())
    private val ringPaint = line(0x33FFFFFF, 1f)
    private val outerPaint = line(0x80FFFFFF.toInt(), 2f)
    private val limitPaint = line(0xFFFF5252.toInt(), 1.5f).apply {
        pathEffect = DashPathEffect(floatArrayOf(6 * dp, 5 * dp), 0f)
    }
    private val maxPaint = fill(0x40FFB300)
    private val trailPaint = line(0xFFFFFFFF.toInt(), 2.5f)
    private val dotPaint = fill(0xFF69F0AE.toInt())
    private val dotEdge = line(0xFFFFFFFF.toInt(), 2f)
    private val textPaint = fill(0x99ECEFF1.toInt()).apply { textSize = 11 * dp }
    private val valuePaint = fill(0xFFECEFF1.toInt()).apply {
        textSize = 15 * dp
        typeface = Typeface.create("sans-serif-black", Typeface.ITALIC)
    }
    private val scalePaint = fill(0x80ECEFF1.toInt()).apply { textSize = 9 * dp }

    private val maxBySector = FloatArray(SECTORS)
    private val trailX = FloatArray(TRAIL)
    private val trailY = FloatArray(TRAIL)
    private var trailHead = 0
    private var trailSize = 0
    private val oval = RectF()

    // Máximos por sentido
    private var maxBrake = 0f
    private var maxAccel = 0f
    private var maxLeftTurn = 0f
    private var maxRightTurn = 0f

    private val brakeLabel = context.getString(R.string.g_brake)
    private val accelLabel = context.getString(R.string.g_accel)
    private val nowLabel = context.getString(R.string.g_now)
    private val maxLabel = context.getString(R.string.g_max)
    private val leftTurnLabel = context.getString(R.string.g_left_turn)
    private val rightTurnLabel = context.getString(R.string.g_right_turn)

    fun reset() {
        maxBySector.fill(0f)
        trailHead = 0
        trailSize = 0
        maxBrake = 0f
        maxAccel = 0f
        maxLeftTurn = 0f
        maxRightTurn = 0f
        invalidate()
    }

    /** Llamar con cada lectura del acelerómetro. */
    fun onNewSample() {
        val p = physics ?: return
        val x = p.gX
        val y = p.gZ // z hacia el conductor = hacia abajo en pantalla
        val g = sqrt(x * x + y * y)
        if (g > 0.02f) {
            val turn = (atan2(y, x) / (2 * PI) + 1.0) % 1.0
            val s = (turn * SECTORS + 0.5).toInt() % SECTORS
            maxBySector[s] = max(maxBySector[s], g)
        }
        maxBrake = max(maxBrake, -y)
        maxAccel = max(maxAccel, y)
        maxLeftTurn = max(maxLeftTurn, x)
        maxRightTurn = max(maxRightTurn, -x)

        trailX[trailHead] = x
        trailY[trailHead] = y
        trailHead = (trailHead + 1) % TRAIL
        if (trailSize < TRAIL) trailSize++
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        val p = physics ?: return
        val cx = width / 2f
        val cy = height / 2f
        val r = min(cx - 74 * dp, cy - 36 * dp) // margen para los rótulos
        if (r <= 0f) return
        val unit = r / FULL_SCALE_G

        canvas.drawCircle(cx, cy, r, discPaint)

        // Máximos por dirección
        val sweep = 360f / SECTORS
        for (s in 0 until SECTORS) {
            val m = min(maxBySector[s], FULL_SCALE_G) * unit
            if (m <= 0f) continue
            oval.set(cx - m, cy - m, cx + m, cy + m)
            canvas.drawArc(oval, (s - 0.5f) * sweep, sweep, true, maxPaint)
        }

        // Anillos cada 0.25 G y ejes
        for (i in 1..3) canvas.drawCircle(cx, cy, r * i / 4f, ringPaint)
        canvas.drawLine(cx - r, cy, cx + r, cy, ringPaint)
        canvas.drawLine(cx, cy - r, cx, cy + r, ringPaint)
        canvas.drawCircle(cx, cy, r, outerPaint)
        canvas.drawText("0.5", cx + 3 * dp, cy - r / 2f - 3 * dp, scalePaint)
        canvas.drawText("1 G", cx + 3 * dp, cy - r + 11 * dp, scalePaint)

        val limit = SloshPhysics.staticLimitSlope(p.fillFraction)
        if (limit < FULL_SCALE_G) canvas.drawCircle(cx, cy, limit * unit, limitPaint)

        // Estela
        for (i in 1 until trailSize) {
            val a = (trailHead - trailSize + i - 1 + TRAIL) % TRAIL
            val b = (a + 1) % TRAIL
            trailPaint.alpha = 170 * i / trailSize
            val ka = clampFactor(trailX[a], trailY[a]) * unit
            val kb = clampFactor(trailX[b], trailY[b]) * unit
            canvas.drawLine(
                cx + trailX[a] * ka, cy + trailY[a] * ka,
                cx + trailX[b] * kb, cy + trailY[b] * kb, trailPaint
            )
        }

        // Punto actual: verde, ámbar al acercarse al límite, rojo al pasarlo
        val g = p.lateralG
        dotPaint.color = when {
            g >= limit -> 0xFFFF5252.toInt()
            g >= limit * 0.6f -> 0xFFFFB300.toInt()
            else -> 0xFF69F0AE.toInt()
        }
        val k = clampFactor(p.gX, p.gZ) * unit
        canvas.drawCircle(cx + p.gX * k, cy + p.gZ * k, 9 * dp, dotPaint)
        canvas.drawCircle(cx + p.gX * k, cy + p.gZ * k, 9 * dp, dotEdge)

        // Fuerza total en las esquinas, que quedan libres
        label(canvas, nowLabel, g, 20 * dp, 14 * dp, Paint.Align.LEFT)
        label(canvas, maxLabel, p.maxLateralG, width - 20 * dp, 14 * dp, Paint.Align.RIGHT)

        // Máximo en cada sentido
        label(canvas, brakeLabel, maxBrake, cx, cy - r - 22 * dp, Paint.Align.CENTER)
        label(canvas, accelLabel, maxAccel, cx, cy + r + 14 * dp, Paint.Align.CENTER)
        label(canvas, rightTurnLabel, maxRightTurn, cx - r - 8 * dp, cy - 2 * dp, Paint.Align.RIGHT)
        label(canvas, leftTurnLabel, maxLeftTurn, cx + r + 8 * dp, cy - 2 * dp, Paint.Align.LEFT)
    }

    private fun clampFactor(x: Float, y: Float): Float {
        val g = sqrt(x * x + y * y)
        return if (g > FULL_SCALE_G) FULL_SCALE_G / g else 1f
    }

    private fun label(c: Canvas, text: String, g: Float, x: Float, y: Float, align: Paint.Align) {
        textPaint.textAlign = align
        valuePaint.textAlign = align
        c.drawText(text, x, y, textPaint)
        c.drawText(context.getString(R.string.g_value, g), x, y + 16 * dp, valuePaint)
    }

    companion object {
        private const val FULL_SCALE_G = 1f
        private const val SECTORS = 24
        private const val TRAIL = 60 // ~1.2 s a 50 Hz
    }
}
