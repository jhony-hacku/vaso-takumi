package com.vasotakumi

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Vaso en 3D visto un poco desde arriba, proyectado a mano sobre el Canvas
 * (sin OpenGL ni librerías).
 *
 * El vaso se inclina atan(G) hacia donde empuja la fuerza. Con una G sostenida
 * el agua queda nivelada en pantalla y se sale por el borde más bajo, igual
 * que al ladear un vaso de verdad; el chapoteo se ve como desviación de ese nivel.
 *
 * Ejes: x -> derecha, y -> arriba, z -> hacia el que mira. Unidades en metros.
 * Solo se redibuja con datos nuevos del sensor o mientras caen gotas.
 */
class GlassView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    /** En modo juego se asigna la física; en el menú se usa [previewFill]. */
    var physics: SloshPhysics? = null

    var previewFill = 0.8f
        set(value) { field = value; invalidate() }

    private fun fill(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c }
    private fun line(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = c
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val shadowPaint = fill(0x55000000)
    private val coasterPaint = line(0x33FFFFFF)
    private val glassPaint = fill(0x1FE8F4FF)
    private val edgePaint = line(0x99E8F4FF.toInt())
    private val rimPaint = line(0xE6FFFFFF.toInt())
    private val shinePaint = fill(0x40FFFFFF)
    private val waterPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val surfacePaint = fill(0xD981D4FA.toInt())
    private val surfaceEdge = line(0xFFD6F3FF.toInt())
    private val dropPaint = fill(0xFF4FC3F7.toInt())

    private val path = Path()
    private val hull = ConvexHull(SEGMENTS * 2)
    private val cosT = FloatArray(SEGMENTS) { cos(2.0 * PI * it / SEGMENTS).toFloat() }
    private val sinT = FloatArray(SEGMENTS) { sin(2.0 * PI * it / SEGMENTS).toFloat() }

    // Cámara e inclinación del cuadro actual
    private var scale = 1f
    private var cx = 0f
    private var cy = 0f
    private var dirX = 1f
    private var dirZ = 0f
    private var cosTilt = 1f
    private var sinTilt = 0f
    private var outX = 0f
    private var outY = 0f

    // Gotas: x, y, vx, vy, vida
    private val drops = FloatArray(MAX_DROPS * 5)
    private var dropCount = 0
    private var lastFrameNs = 0L

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        scale = min(w / VIEW_W, h / VIEW_H)
        cx = w / 2f
        cy = h * 0.49f
        waterPaint.shader = LinearGradient(
            0f, cy - 0.06f * scale, 0f, cy + 0.07f * scale,
            0xC74FC3F7.toInt(), 0xE60D47A1.toInt(), Shader.TileMode.CLAMP
        )
        edgePaint.strokeWidth = 0.0011f * scale
        rimPaint.strokeWidth = 0.0018f * scale
        surfaceEdge.strokeWidth = 0.0011f * scale
        coasterPaint.strokeWidth = 0.001f * scale
    }

    /** Punto fijo en el carro -> pantalla (cámara con algo de perspectiva). */
    private fun projectWorld(x: Float, y: Float, z: Float) {
        val depth = y * SIN_CAM + z * COS_CAM
        val s = scale * CAM_DIST / (CAM_DIST - depth)
        outX = cx + x * s
        outY = cy - (y * COS_CAM - z * SIN_CAM) * s
    }

    /** Punto del vaso (y desde la base) -> inclinado alrededor de su centro -> pantalla. */
    private fun project(x: Float, yBase: Float, z: Float) {
        val y = yBase - HEIGHT / 2f
        val along = x * dirX + z * dirZ
        val across = x * dirZ - z * dirX
        val a = along * cosTilt + y * sinTilt
        projectWorld(a * dirX + across * dirZ, y * cosTilt - along * sinTilt, a * dirZ - across * dirX)
    }

    /** Radio interior a la altura y: el vaso es un poco más angosto abajo. */
    private fun radiusAt(y: Float) = RADIUS * (TAPER + (1f - TAPER) * y / HEIGHT)

    private fun appendPoint(first: Boolean) {
        if (first) path.moveTo(outX, outY) else path.lineTo(outX, outY)
    }

    private fun ring(y: Float, r: Float) {
        path.rewind()
        for (i in 0 until SEGMENTS) {
            project(r * cosT[i], y, r * sinT[i])
            appendPoint(i == 0)
        }
        path.close()
    }

    private fun addRingToHull(y: Float, r: Float) {
        for (i in 0 until SEGMENTS) {
            project(r * cosT[i], y, r * sinT[i])
            hull.add(outX, outY)
        }
    }

    private fun hullToPath() {
        hull.compute()
        path.rewind()
        for (i in 0 until hull.size) {
            if (i == 0) path.moveTo(hull.x[i], hull.y[i]) else path.lineTo(hull.x[i], hull.y[i])
        }
        path.close()
    }

    override fun onDraw(canvas: Canvas) {
        val p = physics
        val gx = p?.gX ?: 0f
        val gz = p?.gZ ?: 0f
        val g = sqrt(gx * gx + gz * gz)
        if (g > 1e-4f) {
            dirX = gx / g
            dirZ = gz / g
        }
        val tilt = atan(g).coerceAtMost(MAX_TILT)
        cosTilt = cos(tilt)
        sinTilt = sin(tilt)

        drawCoaster(canvas)

        // Cuerpo del vaso
        hull.clear()
        addRingToHull(-BASE, RADIUS * TAPER + WALL)
        addRingToHull(HEIGHT, RADIUS + WALL)
        hullToPath()
        canvas.drawPath(path, glassPaint)
        canvas.drawPath(path, edgePaint)

        drawWater(canvas, p?.waterHeight ?: (previewFill * HEIGHT), p?.sx ?: 0f, p?.sz ?: 0f)

        // Fondo, brillo y borde
        ring(0f, RADIUS * TAPER)
        canvas.drawPath(path, edgePaint)
        drawShine(canvas, 2.15f, 2.40f)
        drawShine(canvas, 0.75f, 0.83f)
        ring(HEIGHT, RADIUS + WALL)
        canvas.drawPath(path, rimPaint)
        ring(HEIGHT, RADIUS)
        canvas.drawPath(path, edgePaint)

        drawDrops(canvas, p)
    }

    /** Portavasos quieto: sirve de referencia para notar la inclinación. */
    private fun drawCoaster(canvas: Canvas) {
        path.rewind()
        for (i in 0 until SEGMENTS) {
            projectWorld(COASTER * cosT[i], FLOOR, COASTER * sinT[i])
            appendPoint(i == 0)
        }
        path.close()
        canvas.drawPath(path, shadowPaint)
        canvas.drawPath(path, coasterPaint)
    }

    private fun drawWater(canvas: Canvas, level: Float, sx: Float, sz: Float) {
        if (level <= 0f) return
        hull.clear()
        addRingToHull(0f, RADIUS * TAPER)
        for (i in 0 until SEGMENTS) {
            surfacePoint(i, level, sx, sz)
            hull.add(outX, outY)
        }
        hullToPath()
        canvas.drawPath(path, waterPaint)

        path.rewind()
        var area = 0f // con signo: dice si la superficie se ve por encima o por debajo
        surfacePoint(SEGMENTS - 1, level, sx, sz)
        var prevX = outX
        var prevY = outY
        for (i in 0 until SEGMENTS) {
            surfacePoint(i, level, sx, sz)
            appendPoint(i == 0)
            area += prevX * outY - outX * prevY
            prevX = outX
            prevY = outY
        }
        path.close()
        // Desde abajo se ve a través del agua, más tenue
        surfacePaint.alpha = if (area > 0f) 0xD9 else 0x50
        canvas.drawPath(path, surfacePaint)
        canvas.drawPath(path, surfaceEdge)
    }

    private fun surfacePoint(i: Int, level: Float, sx: Float, sz: Float) {
        val y = (level + RADIUS * (sx * cosT[i] + sz * sinT[i])).coerceIn(0f, HEIGHT)
        val r = radiusAt(y)
        project(r * cosT[i], y, r * sinT[i])
    }

    private fun drawShine(canvas: Canvas, from: Float, to: Float) {
        val low = 0.012f
        val high = HEIGHT - 0.008f
        val rl = radiusAt(low) + WALL
        val rh = radiusAt(high) + WALL
        path.rewind()
        project(rl * cos(from), low, rl * sin(from)); appendPoint(true)
        project(rh * cos(from), high, rh * sin(from)); appendPoint(false)
        project(rh * cos(to), high, rh * sin(to)); appendPoint(false)
        project(rl * cos(to), low, rl * sin(to)); appendPoint(false)
        path.close()
        canvas.drawPath(path, shinePaint)
    }

    private fun drawDrops(canvas: Canvas, p: SloshPhysics?) {
        val now = System.nanoTime()
        val dt = if (lastFrameNs == 0L) 0.016f else ((now - lastFrameNs) / 1e9f).coerceAtMost(0.05f)
        lastFrameNs = now

        if (p != null && p.isSpilling && p.waterHeight > 0f) {
            // Salen por el punto del borde donde el agua está más alta
            val slope = sqrt(p.sx * p.sx + p.sz * p.sz).coerceAtLeast(1e-4f)
            repeat(2) {
                if (dropCount < MAX_DROPS) {
                    val spread = (Random.nextFloat() - 0.5f) * 0.9f
                    val ux = (p.sx * cos(spread) - p.sz * sin(spread)) / slope
                    val uz = (p.sx * sin(spread) + p.sz * cos(spread)) / slope
                    project((RADIUS + WALL) * ux, HEIGHT, (RADIUS + WALL) * uz)
                    val o = dropCount * 5
                    val speed = (0.03f + Random.nextFloat() * 0.07f) * scale
                    drops[o] = outX
                    drops[o + 1] = outY
                    drops[o + 2] = ux * speed
                    drops[o + 3] = uz * speed * SIN_CAM - Random.nextFloat() * 0.04f * scale
                    drops[o + 4] = 1.2f
                    dropCount++
                }
            }
        }
        if (dropCount == 0) {
            lastFrameNs = 0L
            return
        }
        val gravityPx = 1.5f * scale
        val r = 0.0016f * scale
        var i = 0
        while (i < dropCount) {
            val o = i * 5
            drops[o + 3] += gravityPx * dt
            drops[o] += drops[o + 2] * dt
            drops[o + 1] += drops[o + 3] * dt
            drops[o + 4] -= dt
            if (drops[o + 4] <= 0f || drops[o + 1] > height) {
                // Quitar intercambiando con la última
                val last = (dropCount - 1) * 5
                for (k in 0 until 5) drops[o + k] = drops[last + k]
                dropCount--
            } else {
                canvas.drawCircle(drops[o], drops[o + 1], r, dropPaint)
                i++
            }
        }
        // Mientras haya gotas en el aire, seguir animando
        if (dropCount > 0) postInvalidateOnAnimation()
    }

    companion object {
        private const val MAX_DROPS = 80
        private const val SEGMENTS = 48

        private const val RADIUS = SloshPhysics.RADIUS
        private const val HEIGHT = SloshPhysics.HEIGHT
        private const val WALL = 0.002f
        private const val BASE = 0.006f
        private const val TAPER = 0.84f
        private const val COASTER = 0.042f
        private const val FLOOR = -0.069f
        private const val MAX_TILT = 0.8f // ~46°

        private const val CAM_DIST = 0.55f
        private val COS_CAM = cos(0.42f) // ~24° desde arriba
        private val SIN_CAM = sin(0.42f)

        // Metros que caben en la vista, con espacio para el vaso inclinado
        private const val VIEW_W = 0.18f
        private const val VIEW_H = 0.178f
    }
}
