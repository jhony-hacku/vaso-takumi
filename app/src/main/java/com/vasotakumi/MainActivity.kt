package com.vasotakumi

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.widget.Button
import android.widget.GridLayout
import android.widget.TextView
import kotlin.math.atan
import kotlin.math.roundToInt

/** Menú: eliges uno de los 6 niveles y ves cuánto aguanta antes de regarse. */
class MainActivity : Activity() {

    private var level = Level.IGGY

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val preview = findViewById<GlassView>(R.id.preview)
        val levelText = findViewById<TextView>(R.id.levelText)
        val predictionText = findViewById<TextView>(R.id.predictionText)
        val grid = findViewById<GridLayout>(R.id.levelGrid)

        level = Level.at(savedInstanceState?.getInt(KEY_LEVEL) ?: 0)

        val buttons = Level.entries.map { option ->
            Button(this).apply {
                text = getString(R.string.level_button, option.ordinal + 1, getString(option.nameRes))
                isAllCaps = false
                maxLines = 1
                layoutParams = GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f)
                ).apply { width = 0 }
                grid.addView(this)
            }
        }

        fun update() {
            preview.previewFill = level.fill
            levelText.text = getString(
                R.string.level_format, getString(level.nameRes),
                (level.fill * 100).roundToInt(), (level.fill * CAPACITY_ML).roundToInt()
            )
            val slope = SloshPhysics.staticLimitSlope(level.fill)
            val deg = Math.toDegrees(atan(slope.toDouble())).roundToInt()
            predictionText.text =
                getString(level.descRes) + "\n" + getString(R.string.prediction_format, slope, deg)

            buttons.forEachIndexed { i, b ->
                val selected = i == level.ordinal
                b.isSelected = selected
                b.backgroundTintList =
                    ColorStateList.valueOf(if (selected) getColor(R.color.accent) else 0xFF2A313B.toInt())
                b.setTextColor(getColor(if (selected) R.color.bg else R.color.text))
            }
        }

        buttons.forEachIndexed { i, b ->
            b.setOnClickListener {
                level = Level.at(i)
                update()
            }
        }
        findViewById<Button>(R.id.startButton).setOnClickListener {
            startActivity(
                Intent(this, GlassActivity::class.java)
                    .putExtra(GlassActivity.EXTRA_LEVEL, level.ordinal)
            )
        }
        update()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_LEVEL, level.ordinal)
    }

    companion object {
        private const val KEY_LEVEL = "level"
        private val CAPACITY_ML = SloshPhysics(1f).capacityMl
    }
}
