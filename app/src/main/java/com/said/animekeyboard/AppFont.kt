package com.said.animekeyboard

import android.content.Context
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

/** Font bawaan aplikasi (assets/fonts/app_font.ttf). Kalau gagal dimuat, pakai font sistem. */
object AppFont {

    @Volatile
    private var cached: Typeface? = null

    fun get(ctx: Context): Typeface =
        cached ?: try {
            Typeface.createFromAsset(ctx.applicationContext.assets, "fonts/app_font.ttf")
        } catch (e: Exception) {
            Typeface.DEFAULT
        }.also { cached = it }

    /** Terapkan font ke semua TextView di bawah [root], gaya tebal/miring tetap dipertahankan. */
    fun apply(root: View) {
        val font = get(root.context)
        if (root is TextView) {
            val style = root.typeface?.style ?: Typeface.NORMAL
            root.setTypeface(font, style)
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) apply(root.getChildAt(i))
        }
    }
}
