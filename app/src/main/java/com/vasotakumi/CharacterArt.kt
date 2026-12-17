package com.vasotakumi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import java.io.IOException

/**
 * Imagen de cada personaje. Si existe `assets/personajes/<nombre>.png` (o .jpg / .webp)
 * se usa esa foto; si no, la ilustración incluida en la app.
 */
object CharacterArt {
    private const val DIR = "personajes"
    private const val MAX_SIDE = 1024

    fun load(context: Context, level: Level): Drawable {
        val name = level.name.lowercase()
        val file = context.assets.list(DIR).orEmpty().firstOrNull {
            it.substringBeforeLast('.') == name && it.substringAfterLast('.') in setOf("png", "jpg", "webp")
        }
        val photo = file?.let { decode(context, "$DIR/$it") }
        return if (photo != null) BitmapDrawable(context.resources, photo)
        else context.getDrawable(level.artRes)!!
    }

    /** Lee la foto reducida para no gastar memoria con imágenes enormes. */
    private fun decode(context: Context, path: String): Bitmap? = try {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(path).use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / sample > MAX_SIDE) sample *= 2
        opts.inJustDecodeBounds = false
        opts.inSampleSize = sample
        context.assets.open(path).use { BitmapFactory.decodeStream(it, null, opts) }
    } catch (e: IOException) {
        null
    }
}
