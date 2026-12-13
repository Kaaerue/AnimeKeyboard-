package com.said.animekeyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import kotlin.math.max

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
fun Context.dpF(v: Float): Float = v * resources.displayMetrics.density
fun Context.spF(v: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

fun View.dp(v: Int): Int = context.dp(v)
fun View.dpF(v: Float): Float = context.dpF(v)

fun withAlpha(color: Int, alpha: Int): Int =
    Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

/** Background keyboard: warna tema, atau gambar (center-crop) + lapisan gelap. */
class ThemedBackground(
    private var color: Int,
    private var bitmap: Bitmap?,
    private var dimPercent: Int,
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()

    fun update(color: Int, bitmap: Bitmap?, dimPercent: Int) {
        this.color = color
        this.bitmap = bitmap
        this.dimPercent = dimPercent
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        paint.color = color
        canvas.drawRect(b, paint)
        val bmp = bitmap ?: return
        val scale = max(b.width() / bmp.width.toFloat(), b.height() / bmp.height.toFloat())
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        val left = b.left + (b.width() - dw) / 2f
        val top = b.top + (b.height() - dh) / 2f
        dst.set(left, top, left + dw, top + dh)
        canvas.save()
        canvas.clipRect(b)
        canvas.drawBitmap(bmp, null, dst, paint)
        canvas.restore()
        paint.color = Color.argb(dimPercent * 255 / 100, 0, 0, 0)
        canvas.drawRect(b, paint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
