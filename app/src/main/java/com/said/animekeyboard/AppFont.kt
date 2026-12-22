package com.said.animekeyboard

import android.content.Context
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

/** Font aplikasi: Fluid Sans Regular dan Bold dari assets/fonts. Kalau gagal dimuat, pakai font sistem. */
object AppFont {

    @Volatile
    private var regular: Typeface? = null

    @Volatile
    private var bold: Typeface? = null

    private fun load(ctx: Context, file: String, fallback: Typeface): Typeface =
        try {
            Typeface.createFromAsset(ctx.applicationContext.assets, "fonts/$file")
        } catch (e: Exception) {
            fallback
        }

    fun get(ctx: Context): Typeface =
        regular ?: load(ctx, "app_font.ttf", Typeface.DEFAULT).also { regular = it }

    fun bold(ctx: Context): Typeface =
        bold ?: load(ctx, "app_font_bold.ttf", Typeface.DEFAULT_BOLD).also { bold = it }

    /** Terapkan font ke semua TextView di bawah [root]. Teks yang tebal memakai Bold asli, bukan tebal buatan. */
    fun apply(root: View) {
        if (root is TextView) {
            val current = root.typeface
            // idempoten: yang sudah memakai font aplikasi jangan diubah lagi
            // (font Bold tersimpan sebagai NORMAL, jadi apply kedua bisa
            // keliru menurunkannya jadi Regular)
            if (current !== bold(root.context) && current !== get(root.context)) {
                val isBold = current?.isBold == true
                if (isBold) root.setTypeface(bold(root.context), Typeface.NORMAL)
                else root.setTypeface(get(root.context), Typeface.NORMAL)
            }
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) apply(root.getChildAt(i))
        }
    }
}
