package com.vasotakumi

import kotlin.math.ceil

/** Los 6 niveles, de más fácil a más difícil: cuanto más lleno el vaso, menos G aguanta. */
enum class Level(val fill: Float, val nameRes: Int, val descRes: Int) {
    IGGY(0.50f, R.string.level_iggy, R.string.level_iggy_desc),
    IKETANI(0.65f, R.string.level_iketani, R.string.level_iketani_desc),
    KEISUKE(0.75f, R.string.level_keisuke, R.string.level_keisuke_desc),
    RYOSUKE(0.85f, R.string.level_ryosuke, R.string.level_ryosuke_desc),
    TAKUMI(0.92f, R.string.level_takumi, R.string.level_takumi_desc),
    BUNTA(0.97f, R.string.level_bunta, R.string.level_bunta_desc);

    /**
     * Clasificación según lo regado: sin regar conservas el nivel elegido
     * y bajas uno por cada [ML_PER_LEVEL] ml (o fracción) que pierdas.
     */
    fun classify(spilledMl: Float): Level {
        if (spilledMl < TOLERANCE_ML) return this
        val lost = ceil(spilledMl / ML_PER_LEVEL).toInt()
        return entries[(ordinal - lost).coerceAtLeast(0)]
    }

    companion object {
        const val ML_PER_LEVEL = 15f
        /** Menos de esto no cuenta como regar. */
        const val TOLERANCE_ML = 0.5f

        fun at(index: Int) = entries[index.coerceIn(0, entries.size - 1)]
    }
}
