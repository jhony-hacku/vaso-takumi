package com.vasotakumi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelTest {
    @Test fun seisNivelesCadaVezMasLlenos() {
        assertEquals(6, Level.entries.size)
        assertEquals(Level.IGGY, Level.entries.first())
        assertEquals(Level.BUNTA, Level.entries.last())
        assertTrue(Level.entries.zipWithNext().all { (a, b) -> a.fill < b.fill })
    }

    @Test fun regarBajaLaClasificacion() {
        assertEquals(Level.BUNTA, Level.BUNTA.classify(0.2f))
        assertEquals(Level.TAKUMI, Level.BUNTA.classify(5f))
        assertEquals(Level.RYOSUKE, Level.BUNTA.classify(20f))
        assertEquals(Level.IGGY, Level.IKETANI.classify(400f))
    }

    /** ax/az: aceleración del carro; tilt: soporte inclinado hacia atrás (radianes). */
    private fun drive(ax: Float, az: Float, tilt: Double = 0.0): SloshPhysics {
        val c = Math.cos(tilt).toFloat()
        val s = Math.sin(tilt).toFloat()
        val p = SloshPhysics(0.5f)
        fun feed(x: Float, z: Float, n: Int) = repeat(n) {
            p.onAccelerometer(x, 9.81f * c - z * s, 9.81f * s + z * c, 0.02f)
        }
        feed(0f, 0f, 20)
        feed(ax, az, 100)
        return p
    }

    @Test fun direccionesDeLaFuerza() {
        // Frenar: el carro acelera hacia atrás (+z) y te empuja adelante
        assertEquals(-0.5f, drive(0f, 4.905f).gZ, 0.01f)
        // Curva a la izquierda: acelera a -x y te empuja a la derecha
        val left = drive(-4.905f, 0f)
        assertEquals(0.5f, left.gX, 0.01f)
        assertTrue("el agua sube del mismo lado", left.sx > 0.3f)
    }

    @Test fun soporteInclinadoMideLoMismo() {
        assertEquals(-0.5f, drive(0f, 4.905f, 0.4).gZ, 0.01f)
    }

    @Test fun envolventeDeUnCuadrado() {
        val h = ConvexHull(10)
        listOf(0f to 0f, 1f to 1f, .5f to .5f, 1f to 0f, .5f to 0f, 0f to 1f, 0f to 0f)
            .forEach { h.add(it.first, it.second) }
        h.compute()
        assertEquals(4, h.size)
    }
}
