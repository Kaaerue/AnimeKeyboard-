package com.said.animekeyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class Icon {
    SHIFT, CAPS, BACKSPACE, ENTER, SEARCH, SEND, GO, NEXT, DONE,
    KAOMOJI, EMOJI, CHAT, CLIPBOARD, SPARKLE, GEAR, SPACE, PIN, LOCK, ONE_HAND, ARROW_L, ARROW_R, EXPAND, GLOBE, HOME, PALETTE, KEYBOARD, TEXT, MORE,
}

/**
 * Ikon digambar langsung di Canvas pada grid 24x24, jadi warnanya selalu
 * mengikuti tema dan tidak bergantung pada font perangkat.
 */
object Icons {

    private class Shape(val path: Path, val fill: Boolean)

    private fun shape(fill: Boolean = false, build: Path.() -> Unit): Shape =
        Shape(Path().apply(build), fill)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val shapes: Map<Icon, List<Shape>> by lazy { buildShapes() }

    fun draw(
        c: Canvas, icon: Icon, cx: Float, cy: Float, size: Float, color: Int, filled: Boolean = false,
    ) {
        val list = shapes[icon] ?: return
        c.save()
        c.translate(cx - size / 2f, cy - size / 2f)
        val s = size / 24f
        c.scale(s, s)
        paint.color = color
        paint.strokeWidth = 2f
        for (sh in list) {
            paint.style = if (sh.fill || filled) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
            c.drawPath(sh.path, paint)
        }
        c.restore()
    }

    private fun arrow(dy: Float): Shape = shape {
        moveTo(12f, 3.5f + dy)
        lineTo(3.5f, 12.5f + dy)
        lineTo(8.5f, 12.5f + dy)
        lineTo(8.5f, 18.5f + dy)
        lineTo(15.5f, 18.5f + dy)
        lineTo(15.5f, 12.5f + dy)
        lineTo(20.5f, 12.5f + dy)
        close()
    }

    private fun buildShapes(): Map<Icon, List<Shape>> {
        val m = HashMap<Icon, List<Shape>>()

        m[Icon.SHIFT] = listOf(arrow(1f))
        m[Icon.CAPS] = listOf(
            arrow(-0.5f),
            shape { moveTo(8.5f, 21f); lineTo(15.5f, 21f) },
        )

        m[Icon.BACKSPACE] = listOf(
            shape {
                moveTo(9f, 5.5f); lineTo(20.5f, 5.5f); lineTo(20.5f, 18.5f)
                lineTo(9f, 18.5f); lineTo(3f, 12f); close()
            },
            shape { moveTo(12.5f, 9.5f); lineTo(17.5f, 14.5f) },
            shape { moveTo(17.5f, 9.5f); lineTo(12.5f, 14.5f) },
        )

        m[Icon.ENTER] = listOf(
            shape { moveTo(19.5f, 5f); lineTo(19.5f, 12f); lineTo(5f, 12f) },
            shape { moveTo(9f, 8f); lineTo(5f, 12f); lineTo(9f, 16f) },
        )

        m[Icon.SEARCH] = listOf(
            shape { addCircle(10.5f, 10.5f, 5.5f, Path.Direction.CW) },
            shape { moveTo(14.6f, 14.6f); lineTo(20f, 20f) },
        )

        m[Icon.SEND] = listOf(
            shape {
                moveTo(3f, 11f); lineTo(21f, 3.5f); lineTo(14f, 21f)
                lineTo(11.5f, 13.5f); close()
            },
            shape { moveTo(11.5f, 13.5f); lineTo(21f, 3.5f) },
        )

        m[Icon.GO] = listOf(
            shape { moveTo(4f, 12f); lineTo(20f, 12f) },
            shape { moveTo(14f, 6f); lineTo(20f, 12f); lineTo(14f, 18f) },
        )

        m[Icon.NEXT] = listOf(
            shape { moveTo(7f, 5f); lineTo(14f, 12f); lineTo(7f, 19f) },
            shape { moveTo(18.5f, 5f); lineTo(18.5f, 19f) },
        )

        m[Icon.DONE] = listOf(
            shape { moveTo(4f, 12.5f); lineTo(9.5f, 18f); lineTo(20f, 6.5f) },
        )

        // wajah kaomoji: (^_^)
        m[Icon.KAOMOJI] = listOf(
            shape { moveTo(6f, 5f); quadTo(1.5f, 12f, 6f, 19f) },
            shape { moveTo(18f, 5f); quadTo(22.5f, 12f, 18f, 19f) },
            shape { moveTo(8.5f, 11f); lineTo(10f, 9.5f); lineTo(11.5f, 11f) },
            shape { moveTo(12.5f, 11f); lineTo(14f, 9.5f); lineTo(15.5f, 11f) },
            shape { moveTo(9.5f, 14.5f); quadTo(12f, 17f, 14.5f, 14.5f) },
        )

        m[Icon.EMOJI] = listOf(
            shape { addCircle(12f, 12f, 9f, Path.Direction.CW) },
            shape(true) { addCircle(9f, 10f, 1.1f, Path.Direction.CW) },
            shape(true) { addCircle(15f, 10f, 1.1f, Path.Direction.CW) },
            shape { moveTo(7.8f, 14f); quadTo(12f, 19f, 16.2f, 14f) },
        )

        m[Icon.CHAT] = listOf(
            shape {
                moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 16f); lineTo(10f, 16f)
                lineTo(5.5f, 20.5f); lineTo(5.5f, 16f); lineTo(4f, 16f); close()
            },
            shape(true) {
                addCircle(8.5f, 10.5f, 1f, Path.Direction.CW)
                addCircle(12f, 10.5f, 1f, Path.Direction.CW)
                addCircle(15.5f, 10.5f, 1f, Path.Direction.CW)
            },
        )

        m[Icon.CLIPBOARD] = listOf(
            shape { moveTo(6f, 5.5f); lineTo(18f, 5.5f); lineTo(18f, 21f); lineTo(6f, 21f); close() },
            shape { moveTo(9f, 3f); lineTo(15f, 3f); lineTo(15f, 7f); lineTo(9f, 7f); close() },
            shape { moveTo(9f, 12f); lineTo(15f, 12f); moveTo(9f, 16f); lineTo(15f, 16f) },
        )

        m[Icon.SPARKLE] = listOf(
            shape(true) {
                moveTo(10f, 5f); lineTo(12f, 11f); lineTo(18f, 13f); lineTo(12f, 15f)
                lineTo(10f, 21f); lineTo(8f, 15f); lineTo(2f, 13f); lineTo(8f, 11f); close()
            },
            shape(true) {
                moveTo(19f, 2f); lineTo(20f, 4.5f); lineTo(22.5f, 5.5f); lineTo(20f, 6.5f)
                lineTo(19f, 9f); lineTo(18f, 6.5f); lineTo(15.5f, 5.5f); lineTo(18f, 4.5f); close()
            },
        )

        m[Icon.GEAR] = listOf(
            shape {
                addCircle(12f, 12f, 6f, Path.Direction.CW)
                for (i in 0 until 8) {
                    val a = i * (PI / 4.0)
                    val ca = cos(a).toFloat()
                    val sa = sin(a).toFloat()
                    moveTo(12f + 6f * ca, 12f + 6f * sa)
                    lineTo(12f + 9.5f * ca, 12f + 9.5f * sa)
                }
            },
            shape { addCircle(12f, 12f, 2.5f, Path.Direction.CW) },
        )

        m[Icon.PIN] = listOf(
            shape {
                moveTo(8f, 3.5f); lineTo(16f, 3.5f); lineTo(15f, 10f)
                lineTo(18f, 13.5f); lineTo(6f, 13.5f); lineTo(9f, 10f); close()
            },
            shape { moveTo(12f, 13.5f); lineTo(12f, 21f) },
        )

        m[Icon.LOCK] = listOf(
            shape { moveTo(6f, 11f); lineTo(18f, 11f); lineTo(18f, 20f); lineTo(6f, 20f); close() },
            shape {
                moveTo(8.5f, 11f); lineTo(8.5f, 8f); lineTo(9.5f, 5.5f); lineTo(12f, 4.5f)
                lineTo(14.5f, 5.5f); lineTo(15.5f, 8f); lineTo(15.5f, 11f)
            },
        )

        // ponsel dengan panah geser: mode satu tangan
        m[Icon.ONE_HAND] = listOf(
            shape {
                moveTo(7.5f, 3f); lineTo(16.5f, 3f); lineTo(16.5f, 21f); lineTo(7.5f, 21f); close()
            },
            shape { moveTo(13.5f, 9f); lineTo(10.5f, 12f); lineTo(13.5f, 15f) },
        )

        m[Icon.ARROW_L] = listOf(shape { moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f) })
        m[Icon.ARROW_R] = listOf(shape { moveTo(9f, 5f); lineTo(16f, 12f); lineTo(9f, 19f) })

        m[Icon.HOME] = listOf(
            shape { moveTo(3.5f, 11f); lineTo(12f, 3.5f); lineTo(20.5f, 11f) },
            shape { moveTo(5.5f, 9.5f); lineTo(5.5f, 20f); lineTo(18.5f, 20f); lineTo(18.5f, 9.5f) },
            shape { moveTo(10f, 20f); lineTo(10f, 14f); lineTo(14f, 14f); lineTo(14f, 20f) },
        )

        m[Icon.PALETTE] = listOf(
            shape { addCircle(12f, 12f, 8.5f, Path.Direction.CW) },
            shape(fill = true) { addCircle(8.5f, 10.5f, 1.1f, Path.Direction.CW) },
            shape(fill = true) { addCircle(12f, 7.8f, 1.1f, Path.Direction.CW) },
            shape(fill = true) { addCircle(15.5f, 10.5f, 1.1f, Path.Direction.CW) },
            shape(fill = true) { addCircle(9.5f, 15f, 1.1f, Path.Direction.CW) },
        )

        m[Icon.KEYBOARD] = listOf(
            shape { addRoundRect(3f, 6f, 21f, 18f, 2.5f, 2.5f, Path.Direction.CW) },
            shape { moveTo(7f, 10f); lineTo(7.5f, 10f) },
            shape { moveTo(11.75f, 10f); lineTo(12.25f, 10f) },
            shape { moveTo(16.5f, 10f); lineTo(17f, 10f) },
            shape { moveTo(8f, 14f); lineTo(16f, 14f) },
        )

        m[Icon.TEXT] = listOf(
            shape { moveTo(5f, 6f); lineTo(19f, 6f) },
            shape { moveTo(12f, 6f); lineTo(12f, 19f) },
        )

        m[Icon.MORE] = listOf(
            shape(fill = true) { addCircle(5.5f, 12f, 1.3f, Path.Direction.CW) },
            shape(fill = true) { addCircle(12f, 12f, 1.3f, Path.Direction.CW) },
            shape(fill = true) { addCircle(18.5f, 12f, 1.3f, Path.Direction.CW) },
        )

        m[Icon.GLOBE] = listOf(
            shape { addCircle(12f, 12f, 8.5f, Path.Direction.CW) },
            shape { addOval(8.3f, 3.5f, 15.7f, 20.5f, Path.Direction.CW) },
            shape { moveTo(3.5f, 12f); lineTo(20.5f, 12f) },
        )

        m[Icon.EXPAND] = listOf(
            shape { moveTo(4f, 10f); lineTo(4f, 4f); lineTo(10f, 4f) },
            shape { moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f) },
            shape { moveTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f) },
            shape { moveTo(10f, 20f); lineTo(4f, 20f); lineTo(4f, 14f) },
        )

        m[Icon.SPACE] = listOf(
            shape { moveTo(4f, 10f); lineTo(4f, 15f); lineTo(20f, 15f); lineTo(20f, 10f) },
        )

        return m
    }
}

/** View kecil yang menggambar satu ikon dengan warna tint. */
class IconView(context: Context, initial: Icon) : View(context) {

    var icon: Icon = initial
        set(value) {
            field = value
            invalidate()
        }

    var tint: Int = Color.BLACK
        set(value) {
            field = value
            invalidate()
        }

    var filled: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    var iconSizeDp: Float = 22f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            resolveSize(dp(44), widthMeasureSpec),
            resolveSize(dp(40), heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        Icons.draw(canvas, icon, width / 2f, height / 2f, dpF(iconSizeDp), tint, filled)
    }
}
