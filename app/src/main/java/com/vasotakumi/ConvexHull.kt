package com.vasotakumi

/**
 * Envolvente convexa 2D (cadena monótona) sin reservar memoria al dibujar.
 * La silueta de un vaso o de su agua, que son cuerpos convexos, es la
 * envolvente de sus puntos proyectados en pantalla.
 */
class ConvexHull(maxPoints: Int) {
    private val px = FloatArray(maxPoints)
    private val py = FloatArray(maxPoints)
    private var n = 0

    val x = FloatArray(maxPoints * 2)
    val y = FloatArray(maxPoints * 2)
    var size = 0; private set

    fun clear() { n = 0; size = 0 }

    /** Inserta manteniendo el orden por x (y luego por y). */
    fun add(ax: Float, ay: Float) {
        var i = n++
        while (i > 0 && (px[i - 1] > ax || (px[i - 1] == ax && py[i - 1] > ay))) {
            px[i] = px[i - 1]
            py[i] = py[i - 1]
            i--
        }
        px[i] = ax
        py[i] = ay
    }

    fun compute() {
        size = 0
        if (n == 0) return
        for (i in 0 until n) push(i, 2)
        val lower = size + 1
        for (i in n - 2 downTo 0) push(i, lower)
        if (size > 1) size-- // el último repite al primero
    }

    private fun push(i: Int, minSize: Int) {
        while (size >= minSize) {
            val ax = x[size - 2]
            val ay = y[size - 2]
            val cross = (x[size - 1] - ax) * (py[i] - ay) - (y[size - 1] - ay) * (px[i] - ax)
            if (cross > 0f) break
            size--
        }
        x[size] = px[i]
        y[size] = py[i]
        size++
    }
}
