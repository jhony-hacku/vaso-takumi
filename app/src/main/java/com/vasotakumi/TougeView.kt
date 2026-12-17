package com.vasotakumi

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.random.Random

/**
 * Fondo del menú: un puerto de montaña de noche, con franja roja y líneas de
 * velocidad tipo manga. Es estático: solo se dibuja al abrir o cambiar de tamaño.
 */
class TougeView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    /** Deja libre el centro (pantalla del vaso): la franja queda en la orilla. */
    var clearCenter = false
        set(value) { field = value; invalidate() }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val skyPaint = Paint()
    private val path = Path()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        skyPaint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.75f, 0xFF0A0D1C.toInt(), 0xFF2B3560.toInt(), Shader.TileMode.CLAMP
        )
    }

    /** Dibuja un polígono con coordenadas de 0 a 1. */
    private fun poly(c: Canvas, color: Int, vararg p: Float) {
        path.rewind()
        path.moveTo(p[0] * width, p[1] * height)
        for (i in 2 until p.size step 2) path.lineTo(p[i] * width, p[i + 1] * height)
        path.close()
        paint.color = color
        c.drawPath(path, paint)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(0f, 0f, w, h, skyPaint)

        // Estrellas y luna (semilla fija: siempre el mismo cielo)
        val rnd = Random(86)
        paint.color = 0xB3FFFFFF.toInt()
        repeat(40) {
            canvas.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.45f, (0.0008f + rnd.nextFloat() * 0.002f) * w, paint)
        }
        paint.color = 0xFFF5EFD8.toInt()
        if (clearCenter) canvas.drawCircle(w * 0.12f, h * 0.42f, w * 0.045f, paint)
        else canvas.drawCircle(w * 0.17f, h * 0.29f, w * 0.055f, paint)

        // Montañas
        poly(canvas, 0xFF1C2444.toInt(), 0f, .56f, .14f, .44f, .24f, .48f, .42f, .27f, .5f, .26f, .68f, .46f, .82f, .40f, 1f, .52f, 1f, 1f, 0f, 1f)
        poly(canvas, 0xFF10152B.toInt(), 0f, .62f, .2f, .55f, .38f, .6f, .6f, .52f, .8f, .6f, 1f, .56f, 1f, 1f, 0f, 1f)

        // Carretera en curva con su línea y la baranda
        poly(canvas, 0xFF23262F.toInt(), .30f, .60f, .36f, .60f, .30f, .68f, .40f, .78f, .95f, 1f, 0f, 1f, .06f, .80f, .18f, .68f)
        poly(canvas, 0xFFE9E9E9.toInt(), .245f, .68f, .252f, .68f, .235f, .75f, .222f, .75f)
        poly(canvas, 0xFFE9E9E9.toInt(), .222f, .80f, .24f, .80f, .27f, .90f, .242f, .90f)
        poly(canvas, 0xFFB9BECC.toInt(), .37f, .585f, .37f, .60f, .33f, .68f, .44f, .765f, 1f, .965f, 1f, .91f, .44f, .735f, .345f, .67f)

        // Franja roja diagonal detrás del personaje
        val top0 = if (clearCenter) .95f else .76f
        val bottom0 = if (clearCenter) .78f else .40f
        val slant = top0 - bottom0
        poly(canvas, 0xFFD7141A.toInt(), top0, 0f, 1f, 0f, 1f, 1f, bottom0, 1f)
        poly(canvas, 0xFFFFFFFF.toInt(), top0 - .025f, 0f, top0 - .01f, 0f, bottom0 - .01f, 1f, bottom0 - .025f, 1f)

        // Líneas de velocidad, paralelas a la franja
        repeat(16) {
            val x = top0 + .04f + rnd.nextFloat() * .5f
            val top = rnd.nextFloat() * .6f
            val len = .2f + rnd.nextFloat() * .5f
            val t = .002f + rnd.nextFloat() * .006f
            poly(
                canvas, 0x40000000,
                x - top * slant, top, x - top * slant + t, top,
                x - (top + len) * slant, top + len
            )
        }

        // Base oscura para que se lea el nombre
        paint.shader = LinearGradient(0f, h * .55f, 0f, h, 0x000B0C10, 0xF20B0C10.toInt(), Shader.TileMode.CLAMP)
        paint.color = 0xFF000000.toInt()
        canvas.drawRect(0f, h * .55f, w, h, paint)
        paint.shader = null
    }
}
