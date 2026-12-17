package com.vasotakumi

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import kotlin.math.roundToInt

/** Menú: eliges uno de los 6 pilotos (niveles) y ves cuánto aguanta su vaso. */
class MainActivity : Activity() {

    private var level = Level.IGGY

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getPreferences(MODE_PRIVATE)
        level = Level.at(prefs.getInt(KEY_LEVEL, 0))

        val portrait = findViewById<ImageView>(R.id.portrait)
        val art = Level.entries.map { CharacterArt.load(this, it) }
        val cards = Level.entries.map { driverCard(it) }
        val selector = findViewById<LinearLayout>(R.id.levelSelector)
        cards.forEach { selector.addView(it) }

        fun update(animate: Boolean) {
            portrait.setImageDrawable(art[level.ordinal])
            portrait.contentDescription = getString(level.nameRes)
            if (animate) {
                portrait.translationX = portrait.width * 0.25f
                portrait.alpha = 0f
                portrait.animate().translationX(0f).alpha(1f).setDuration(220).start()
            }

            findViewById<TextView>(R.id.levelNumber).text =
                getString(R.string.level_number, level.ordinal + 1, Level.entries.size)
            findViewById<TextView>(R.id.levelName).setText(level.nameRes)
            findViewById<TextView>(R.id.levelCar).setText(level.carRes)
            findViewById<TextView>(R.id.levelDesc).setText(level.descRes)

            findViewById<GlassView>(R.id.preview).previewFill = level.fill
            val percent = (level.fill * 100).roundToInt()
            findViewById<TextView>(R.id.waterText).text =
                getString(R.string.water_format, percent, (level.fill * CAPACITY_ML).roundToInt())
            findViewById<ProgressBar>(R.id.waterBar).progress = percent
            val limit = SloshPhysics.staticLimitSlope(level.fill)
            findViewById<TextView>(R.id.limitText).text = getString(R.string.g_value, limit)
            findViewById<ProgressBar>(R.id.limitBar).progress =
                (100 * limit / SloshPhysics.staticLimitSlope(Level.IGGY.fill)).roundToInt()

            cards.forEachIndexed { i, card -> card.isSelected = i == level.ordinal }
        }

        cards.forEachIndexed { i, card ->
            card.setOnClickListener {
                if (i == level.ordinal) return@setOnClickListener
                level = Level.at(i)
                prefs.edit().putInt(KEY_LEVEL, i).apply()
                update(animate = true)
            }
        }
        findViewById<Button>(R.id.startButton).setOnClickListener {
            startActivity(
                Intent(this, GlassActivity::class.java)
                    .putExtra(GlassActivity.EXTRA_LEVEL, level.ordinal)
            )
        }
        update(animate = false)
    }

    /** Ficha del selector: cara y nombre. */
    private fun driverCard(option: Level): View {
        val dp = resources.displayMetrics.density
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_driver_card)
            contentDescription = getString(
                R.string.level_button, option.ordinal + 1, getString(option.nameRes)
            )
            val edge = (2 * dp).roundToInt()
            setPadding(edge, edge, edge, edge)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = edge; marginEnd = edge }
            addView(ImageView(context).apply {
                // Drawable propio: compartirlo con el retrato grande mezclaría los tamaños
                setImageDrawable(CharacterArt.load(context, option))
                scaleType = ImageView.ScaleType.CENTER_CROP
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (50 * dp).roundToInt()))
            addView(TextView(context).apply {
                setText(option.nameRes)
                gravity = Gravity.CENTER
                maxLines = 1
                textSize = 11f
                setTextColor(getColorStateList(R.color.driver_name))
                setPadding(0, edge, 0, edge)
            })
        }
    }

    companion object {
        private const val KEY_LEVEL = "level"
        private val CAPACITY_ML = SloshPhysics(1f).capacityMl
    }
}
