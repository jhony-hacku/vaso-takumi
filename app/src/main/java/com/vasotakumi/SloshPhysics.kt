package com.vasotakumi

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Física del agua en un vaso cilíndrico.
 *
 * Ejes del teléfono (en vertical, pantalla hacia ti):
 *   x -> derecha, y -> arriba (eje del vaso), z -> sale de la pantalla.
 *
 * - El acelerómetro mide la "fuerza específica" f = (gravedad + fuerzas G del carro).
 *   En reposo la superficie del agua es perpendicular a f. Pendiente objetivo:
 *       sx = -fx / fy  (izquierda/derecha),  sz = -fz / fy  (adelante/atrás)
 * - La superficie real sigue ese objetivo como un oscilador amortiguado
 *   (primer modo de chapoteo de un cilindro). Por eso un frenazo o un
 *   cambio brusco de dirección hace que el agua "rebote" y se pueda regar.
 * - El giroscopio aporta la inercia de rotación: si giras el vaso rápido,
 *   el agua se queda nivelada respecto al mundo mientras las paredes giran.
 * - Si la altura del agua en la pared supera el borde, se derrama
 *   (caudal tipo vertedero) y el nivel baja.
 */
class SloshPhysics(initialFill: Float) {

    // Geometría de un vaso típico (metros)
    val radius = RADIUS
    val height = HEIGHT
    private val area = (PI * radius * radius).toFloat()
    val capacityMl = area * height * 1e6f

    /** Altura del agua en reposo (m) */
    var waterHeight = initialFill.coerceIn(0f, 1f) * height
        private set

    // Estado de la superficie: pendientes y sus velocidades
    var sx = 0f; private set
    var sz = 0f; private set
    private var vx = 0f
    private var vz = 0f

    // Fuerza específica filtrada (m/s²)
    private val f = floatArrayOf(0f, G, 0f)

    // Nivelación: inclinación del soporte del celular que se toma como "vaso derecho"
    private var baseX = 0f
    private var baseZ = 0f
    private var levelPending = true

    var spilledMl = 0f; private set
    var isSpilling = false; private set
    /** Cuántas veces se ha regado (eventos separados) */
    var spillEvents = 0; private set
    var maxLateralG = 0f; private set
    var lateralG = 0f; private set

    /**
     * Fuerza G que "se siente" (contraria a la aceleración del carro), suavizada.
     * gX > 0 empuja a la derecha (curva a la izquierda);
     * gZ > 0 empuja hacia el conductor (acelerando), gZ < 0 hacia adelante (frenando).
     */
    var gX = 0f; private set
    var gZ = 0f; private set

    val fillFraction get() = waterHeight / height
    val volumeMl get() = waterHeight * area * 1e6f

    fun reset(fill: Float) {
        waterHeight = fill.coerceIn(0f, 1f) * height
        sx = 0f; sz = 0f; vx = 0f; vz = 0f
        spilledMl = 0f; spillEvents = 0; isSpilling = false
        maxLateralG = 0f; lateralG = 0f; gX = 0f; gZ = 0f
        levelPending = true
    }

    /** Lectura del acelerómetro. dt en segundos desde la anterior. */
    fun onAccelerometer(ax: Float, ay: Float, az: Float, dt: Float) {
        // Filtro paso-bajo suave: quita ruido pero conserva las G del carro
        val a = 0.35f
        f[0] += a * (ax - f[0])
        f[1] += a * (ay - f[1])
        f[2] += a * (az - f[2])

        if (levelPending && ay > 1.5f) {
            // Toma la posición actual del celular como vaso derecho
            f[0] = ax; f[1] = ay; f[2] = az
            baseX = -ax / ay
            baseZ = -az / ay
            levelPending = false
        }

        val gMag = sqrt(f[0] * f[0] + f[1] * f[1] + f[2] * f[2])
        // Componente horizontal, descontando la inclinación del soporte.
        // Filtro extra para que la vibración del carro no infle el máximo.
        val lx = (f[0] + baseX * f[1]) / sqrt(1f + baseX * baseX)
        val lz = (f[2] + baseZ * f[1]) / sqrt(1f + baseZ * baseZ)
        if (!levelPending) {
            gX += 0.2f * (-lx / G - gX)
            gZ += 0.2f * (-lz / G - gZ)
        }
        lateralG = sqrt(gX * gX + gZ * gZ)
        if (lateralG > maxLateralG) maxLateralG = lateralG

        // Pasos pequeños para que el oscilador sea estable
        val total = dt.coerceIn(0f, 0.05f)
        val n = 4
        val h = total / n
        repeat(n) { step(h, gMag) }
    }

    /** Lectura del giroscopio (rad/s). Rota la superficie con la inercia del agua. */
    fun onGyroscope(wx: Float, wy: Float, wz: Float, dt: Float) {
        val d = dt.coerceIn(0f, 0.05f)
        // Normal de la superficie actual en ejes del teléfono
        var nx = -sx
        var ny = 1f
        var nz = -sz
        // Visto desde el teléfono, lo que está fijo en el mundo gira al revés: dn = -(w × n) dt
        val cx = wy * nz - wz * ny
        val cy = wz * nx - wx * nz
        val cz = wx * ny - wy * nx
        nx -= cx * d
        ny -= cy * d
        nz -= cz * d
        if (ny > 0.05f) {
            sx = (-nx / ny).coerceIn(-MAX_SLOPE, MAX_SLOPE)
            sz = (-nz / ny).coerceIn(-MAX_SLOPE, MAX_SLOPE)
        }
    }

    private fun step(h: Float, gMag: Float) {
        val fy = f[1]

        // Vaso acostado o boca abajo: se vacía
        if (fy < 1.5f) {
            val lost = min(waterHeight, waterHeight * 1.5f * h + 0.02f * h)
            drain(lost)
            return
        }

        val tx = (-f[0] / fy - baseX).coerceIn(-MAX_SLOPE, MAX_SLOPE)
        val tz = (-f[2] / fy - baseZ).coerceIn(-MAX_SLOPE, MAX_SLOPE)

        // Frecuencia del primer modo de chapoteo (cilindro): w² = g k/R tanh(k h/R)
        val depth = max(waterHeight, 0.002f)
        val w2 = gMag * K / radius * tanh(K * depth / radius)
        val w = sqrt(w2)
        val damp = 2f * ZETA * w

        // Euler semi-implícito
        vx += (-w2 * (sx - tx) - damp * vx) * h
        vz += (-w2 * (sz - tz) - damp * vz) * h
        sx = (sx + vx * h).coerceIn(-MAX_SLOPE, MAX_SLOPE)
        sz = (sz + vz * h).coerceIn(-MAX_SLOPE, MAX_SLOPE)

        // Altura máxima en la pared (en la dirección de mayor pendiente)
        val slope = sqrt(sx * sx + sz * sz)
        val wall = waterHeight + radius * slope
        val excess = wall - height
        if (excess > 0f && waterHeight > 0f) {
            // Caudal de vertedero: Q = Cd·(2/3)·√(2g)·L·e^1.5, L ≈ cuerda sobre el borde
            val chord = 2f * sqrt(max(0f, 2f * radius * min(excess, radius)))
            val q = 0.6f * (2f / 3f) * sqrt(2f * gMag) * chord * excess * sqrt(excess)
            drain(min(q * h, waterHeight * area) / area)
        } else {
            isSpilling = false
        }
    }

    private fun drain(dh: Float) {
        if (dh <= 0f) return
        if (!isSpilling) spillEvents++
        isSpilling = true
        val real = min(dh, waterHeight)
        waterHeight -= real
        spilledMl += real * area * 1e6f
        if (waterHeight < 1e-5f) waterHeight = 0f
    }

    companion object {
        const val G = 9.81f
        const val RADIUS = 0.035f
        const val HEIGHT = 0.12f
        private const val K = 1.841f      // primer cero de J1' (modo de chapoteo)
        private const val ZETA = 0.06f    // amortiguación del agua
        private const val MAX_SLOPE = 6f

        /** Inclinación/aceleración lateral sostenida que aguanta un nivel sin regarse. */
        fun staticLimitSlope(fill: Float, radius: Float = RADIUS, height: Float = HEIGHT): Float {
            val free = (1f - fill.coerceIn(0f, 1f)) * height
            return abs(free / radius)
        }
    }
}
