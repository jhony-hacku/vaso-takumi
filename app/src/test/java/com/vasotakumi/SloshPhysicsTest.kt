package com.vasotakumi

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class SloshPhysicsTest {
    private fun run(p: SloshPhysics, ax: Float, ay: Float, az: Float, secs: Float) {
        repeat((secs / 0.02f).toInt()) { p.onAccelerometer(ax, ay, az, 0.02f) }
    }

    @Test fun reposoNoRiega() {
        val p = SloshPhysics(0.9f); run(p, 0f, 9.81f, 0f, 3f)
        assertTrue(p.spilledMl < 0.01f)
    }

    @Test fun inclinacionPequenaNoRiega() {
        val p = SloshPhysics(0.8f); run(p, 0f, 9.81f, 0f, 0.5f)
        val a = Math.toRadians(20.0)
        run(p, (-9.81 * sin(a)).toFloat(), (9.81 * cos(a)).toFloat(), 0f, 0.2f) // inclinación lenta no aplica aquí; chapoteo inicial
        val p2 = SloshPhysics(0.8f); run(p2, 0f, 9.81f, 0f, 0.5f)
        // rampa lenta a 20°
        for (i in 1..200) { val b = a * i / 200; p2.onAccelerometer((-9.81 * sin(b)).toFloat(), (9.81 * cos(b)).toFloat(), 0f, 0.02f) }
        run(p2, (-9.81 * sin(a)).toFloat(), (9.81 * cos(a)).toFloat(), 0f, 3f)
        assertTrue("regó ${p2.spilledMl}", p2.spilledMl < 0.5f)
    }

    @Test fun inclinacionGrandeRiegaYSeEstabiliza() {
        val p = SloshPhysics(0.8f); run(p, 0f, 9.81f, 0f, 0.5f)
        val a = Math.toRadians(50.0)
        run(p, (-9.81 * sin(a)).toFloat(), (9.81 * cos(a)).toFloat(), 0f, 10f)
        val limit = SloshPhysics.staticLimitSlope(p.fillFraction)
        println("regado=${p.spilledMl} ml, nivel=${p.fillFraction}, limite=$limit, tan=${Math.tan(a)}")
        assertTrue(p.spilledMl > 5f)
        assertTrue(p.sx.isFinite())
    }

    @Test fun frenazoBruscoConCasiLlenoRiega() {
        val p = SloshPhysics(0.95f); run(p, 0f, 9.81f, 0f, 0.5f)
        run(p, 0f, 9.81f, 4f, 0.3f); run(p, 0f, 9.81f, 0f, 2f)
        println("frenazo regado=${p.spilledMl} ml, eventos=${p.spillEvents}")
        assertTrue(p.spilledMl > 0.5f)
    }

    @Test fun bocaAbajoSeVacia() {
        val p = SloshPhysics(0.8f); run(p, 0f, 9.81f, 0f, 0.2f); run(p, 0f, -9.81f, 0f, 5f)
        assertTrue(p.fillFraction < 0.01f)
    }
}
