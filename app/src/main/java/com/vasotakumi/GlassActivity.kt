package com.vasotakumi

import android.app.Activity
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * Pantalla del vaso. Pon el celular vertical en el soporte del carro,
 * con la pantalla mirando hacia ti (como el vaso en el AE86).
 *
 * Ahorro de batería:
 *  - Sensores a SENSOR_DELAY_GAME (~50 Hz), sin hilos extra ni bucle de juego.
 *  - Se apagan los sensores en onPause (al salir o bloquear la pantalla).
 *  - Solo se redibuja cuando llega un dato nuevo; el texto se actualiza 4 veces/s.
 */
class GlassActivity : Activity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var accel: Sensor? = null
    private var gyro: Sensor? = null

    private lateinit var physics: SloshPhysics
    private lateinit var glass: GlassView
    private lateinit var gForce: GForceView
    private lateinit var statusText: TextView
    private lateinit var rankPortrait: ImageView
    private lateinit var rankName: TextView
    private lateinit var waterValue: TextView
    private lateinit var spilledValue: TextView
    private lateinit var timesValue: TextView
    private var shownRank: Level? = null

    private var level = Level.IGGY
    private var lastAccelNs = 0L
    private var lastGyroNs = 0L
    private var lastHudMs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_glass)
        // La pantalla se queda encendida solo mientras juegas
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        level = Level.at(intent.getIntExtra(EXTRA_LEVEL, 0))
        physics = SloshPhysics(level.fill)

        findViewById<TougeView>(R.id.touge).clearCenter = true
        glass = findViewById(R.id.glass)
        glass.physics = physics
        gForce = findViewById(R.id.gForce)
        gForce.physics = physics
        statusText = findViewById(R.id.statusText)
        rankPortrait = findViewById(R.id.rankPortrait)
        rankName = findViewById(R.id.rankName)
        waterValue = findViewById(R.id.waterValue)
        spilledValue = findViewById(R.id.spilledValue)
        timesValue = findViewById(R.id.timesValue)
        findViewById<TextView>(R.id.levelChip).text =
            getString(R.string.level_chip, level.ordinal + 1, getString(level.nameRes))

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        findViewById<Button>(R.id.resetButton).setOnClickListener {
            physics.reset(level.fill)
            gForce.reset()
            glass.invalidate()
            updateHud(force = true)
        }
        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }

        updateHud(force = true)
        if (accel == null) statusText.setText(R.string.no_accelerometer)
        else if (gyro == null) findViewById<TextView>(R.id.noticeText).apply {
            setText(R.string.no_gyroscope)
            visibility = View.VISIBLE
        }
    }

    override fun onResume() {
        super.onResume()
        lastAccelNs = 0L
        lastGyroNs = 0L
        accel?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        gyro?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val v = event.values
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val dt = if (lastAccelNs == 0L) 0f else (event.timestamp - lastAccelNs) / 1e9f
                lastAccelNs = event.timestamp
                physics.onAccelerometer(v[0], v[1], v[2], dt)
                glass.postInvalidateOnAnimation()
                gForce.onNewSample()
                updateHud(force = false)
            }
            Sensor.TYPE_GYROSCOPE -> {
                val dt = if (lastGyroNs == 0L) 0f else (event.timestamp - lastGyroNs) / 1e9f
                lastGyroNs = event.timestamp
                physics.onGyroscope(v[0], v[1], v[2], dt)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun updateHud(force: Boolean) {
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastHudMs < 250) return
        lastHudMs = now

        statusText.setText(
            when {
                physics.isSpilling -> R.string.status_spilling
                physics.spilledMl < Level.TOLERANCE_ML -> R.string.status_ok
                else -> R.string.status_spilled
            }
        )
        statusText.setTextColor(
            if (physics.isSpilling) 0xFFFF5252.toInt()
            else if (physics.spilledMl < Level.TOLERANCE_ML) 0xFF69F0AE.toInt()
            else 0xFFFFB300.toInt()
        )
        waterValue.text = getString(R.string.percent_value, (physics.fillFraction * 100).roundToInt())
        spilledValue.text = getString(R.string.ml_value, physics.spilledMl.roundToInt())
        timesValue.text = physics.spillEvents.toString()
        updateRank()
    }

    /** Cara y nombre del piloto al que se parece tu manejo hasta ahora. */
    private fun updateRank() {
        // Con el carro quieto todavía no hay manejo que clasificar
        val pending = physics.maxLateralG < MIN_G_TO_RANK && physics.spilledMl < Level.TOLERANCE_ML
        val rank = level.classify(physics.spilledMl)
        rankName.setText(if (pending) R.string.rank_pending else rank.nameRes)
        rankPortrait.imageAlpha = if (pending) 110 else 255

        if (rank != shownRank) {
            val changed = shownRank != null
            shownRank = rank
            rankPortrait.setImageDrawable(CharacterArt.load(this, rank))
            if (changed) {
                rankPortrait.scaleX = 1.3f
                rankPortrait.scaleY = 1.3f
                rankPortrait.animate().scaleX(1f).scaleY(1f).setDuration(250).start()
            }
        }
    }

    companion object {
        const val EXTRA_LEVEL = "level"
        private const val MIN_G_TO_RANK = 0.2f
    }
}
