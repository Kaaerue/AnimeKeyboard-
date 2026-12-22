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
    SELECT_ALL, COPY, CUT, PASTE, DELETE_WORD,
    IMAGE, FACE, ALBUM, HEART,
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

        // wajah kaomoji: (^_^), kurung dan mata seimbang di tengah grid
        m[Icon.KAOMOJI] = listOf(
            shape { moveTo(5.5f, 5f); quadTo(2.5f, 12f, 5.5f, 19f) },
            shape { moveTo(18.5f, 5f); quadTo(21.5f, 12f, 18.5f, 19f) },
            shape { moveTo(8.2f, 11.2f); lineTo(9.8f, 9.6f); lineTo(11.4f, 11.2f) },
            shape { moveTo(12.6f, 11.2f); lineTo(14.2f, 9.6f); lineTo(15.8f, 11.2f) },
            shape { moveTo(9.8f, 14.8f); quadTo(12f, 16.8f, 14.2f, 14.8f) },
        )

        m[Icon.EMOJI] = listOf(
            shape { addCircle(12f, 12f, 8.6f, Path.Direction.CW) },
            shape(true) { addCircle(9f, 10.2f, 1.15f, Path.Direction.CW) },
            shape(true) { addCircle(15f, 10.2f, 1.15f, Path.Direction.CW) },
            shape { moveTo(8f, 14.2f); quadTo(12f, 18.2f, 16f, 14.2f) },
        )

        // balon chat membulat dengan ekor di kiri bawah
        m[Icon.CHAT] = listOf(
            shape {
                moveTo(7f, 4.5f); lineTo(17f, 4.5f)
                quadTo(20.5f, 4.5f, 20.5f, 8f); lineTo(20.5f, 13f)
                quadTo(20.5f, 16.5f, 17f, 16.5f); lineTo(10.5f, 16.5f)
                lineTo(6f, 20.5f); lineTo(6f, 16.5f); lineTo(7f, 16.5f)
                quadTo(3.5f, 16.5f, 3.5f, 13f); lineTo(3.5f, 8f)
                quadTo(3.5f, 4.5f, 7f, 4.5f); close()
            },
            shape(true) {
                addCircle(8.5f, 10.5f, 1.05f, Path.Direction.CW)
                addCircle(12f, 10.5f, 1.05f, Path.Direction.CW)
                addCircle(15.5f, 10.5f, 1.05f, Path.Direction.CW)
            },
        )

        // papan klip membulat, penjepit terisi di atas
        m[Icon.CLIPBOARD] = listOf(
            shape { addRoundRect(5.5f, 5f, 18.5f, 20.5f, 3f, 3f, Path.Direction.CW) },
            shape(true) { addRoundRect(9f, 3f, 15f, 7.5f, 2.2f, 2.2f, Path.Direction.CW) },
            shape { moveTo(9f, 12f); lineTo(15f, 12f); moveTo(9f, 15.8f); lineTo(13.5f, 15.8f) },
        )

        // bintang empat sudut khas anime dengan lekuk cekung
        m[Icon.SPARKLE] = listOf(
            shape(true) {
                moveTo(10f, 3.8f)
                quadTo(10.9f, 10.4f, 17.2f, 12f)
                quadTo(10.9f, 13.6f, 10f, 20.2f)
                quadTo(9.1f, 13.6f, 2.8f, 12f)
                quadTo(9.1f, 10.4f, 10f, 3.8f); close()
            },
            shape(true) {
                moveTo(19.2f, 2.5f)
                quadTo(19.7f, 5.2f, 22.2f, 5.8f)
                quadTo(19.7f, 6.4f, 19.2f, 9.1f)
                quadTo(18.7f, 6.4f, 16.2f, 5.8f)
                quadTo(18.7f, 5.2f, 19.2f, 2.5f); close()
            },
        )

        // roda gigi sungguhan: delapan gigi trapesium mengelilingi lubang tengah
        m[Icon.GEAR] = listOf(
            shape {
                fun pt(r: Float, deg: Double): Pair<Float, Float> {
                    val a = deg * PI / 180.0
                    return (12f + r * cos(a).toFloat()) to (12f + r * sin(a).toFloat())
                }
                for (i in 0 until 8) {
                    val base = i * 45.0 - 90.0
                    val pts = listOf(
                        pt(6.9f, base), pt(9.4f, base + 10.0),
                        pt(9.4f, base + 26.0), pt(6.9f, base + 36.0),
                    )
                    if (i == 0) moveTo(pts[0].first, pts[0].second)
                    else lineTo(pts[0].first, pts[0].second)
                    for (k in 1..3) lineTo(pts[k].first, pts[k].second)
                }
                close()
            },
            shape { addCircle(12f, 12f, 3.1f, Path.Direction.CW) },
        )

        m[Icon.PIN] = listOf(
            shape {
                moveTo(8f, 3.5f); lineTo(16f, 3.5f); lineTo(15f, 10f)
                lineTo(18f, 13.5f); lineTo(6f, 13.5f); lineTo(9f, 10f); close()
            },
            shape { moveTo(12f, 13.5f); lineTo(12f, 21f) },
        )

        m[Icon.LOCK] = listOf(
            shape { addRoundRect(5.5f, 10.5f, 18.5f, 20.5f, 3f, 3f, Path.Direction.CW) },
            shape {
                moveTo(8.5f, 11f); lineTo(8.5f, 8.2f)
                quadTo(8.5f, 4.8f, 12f, 4.8f)
                quadTo(15.5f, 4.8f, 15.5f, 8.2f); lineTo(15.5f, 11f)
            },
            shape(true) { addCircle(12f, 14.6f, 1.3f, Path.Direction.CW) },
            shape { moveTo(12f, 15.6f); lineTo(12f, 17.6f) },
        )

        // ponsel membulat dengan chevron geser: mode satu tangan
        m[Icon.ONE_HAND] = listOf(
            shape { addRoundRect(7f, 3f, 17f, 21f, 3f, 3f, Path.Direction.CW) },
            shape { moveTo(10.5f, 6.3f); lineTo(13.5f, 6.3f) },
            shape { moveTo(14.6f, 10.3f); lineTo(9.8f, 14f); lineTo(14.6f, 17.7f) },
        )

        m[Icon.ARROW_L] = listOf(shape { moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f) })
        m[Icon.ARROW_R] = listOf(shape { moveTo(9f, 5f); lineTo(16f, 12f); lineTo(9f, 19f) })

        m[Icon.HOME] = listOf(
            shape { moveTo(4f, 11f); lineTo(12f, 4f); lineTo(20f, 11f) },
            shape {
                moveTo(6f, 9.6f); lineTo(6f, 18.4f)
                quadTo(6f, 20f, 7.6f, 20f); lineTo(16.4f, 20f)
                quadTo(18f, 20f, 18f, 18.4f); lineTo(18f, 9.6f)
            },
            shape {
                moveTo(10f, 20f); lineTo(10f, 15.8f)
                quadTo(10f, 14f, 12f, 14f)
                quadTo(14f, 14f, 14f, 15.8f); lineTo(14f, 20f)
            },
        )

        // palet cat: bintik warna dan lubang jempol di kanan bawah
        m[Icon.PALETTE] = listOf(
            shape { addCircle(12f, 12f, 8.6f, Path.Direction.CW) },
            shape(true) { addCircle(8.2f, 9.8f, 1.15f, Path.Direction.CW) },
            shape(true) { addCircle(12f, 7.6f, 1.15f, Path.Direction.CW) },
            shape(true) { addCircle(15.8f, 9.8f, 1.15f, Path.Direction.CW) },
            shape(true) { addCircle(8.6f, 14.6f, 1.15f, Path.Direction.CW) },
            shape { addCircle(15.4f, 15.4f, 2.3f, Path.Direction.CW) },
        )

        m[Icon.KEYBOARD] = listOf(
            shape { addRoundRect(2.8f, 6.2f, 21.2f, 17.8f, 3f, 3f, Path.Direction.CW) },
            shape(true) {
                addCircle(6.5f, 10.2f, 1f, Path.Direction.CW)
                addCircle(10f, 10.2f, 1f, Path.Direction.CW)
                addCircle(13.5f, 10.2f, 1f, Path.Direction.CW)
                addCircle(17f, 10.2f, 1f, Path.Direction.CW)
            },
            shape { moveTo(8.5f, 14.6f); lineTo(15.5f, 14.6f) },
        )

        // huruf T dengan garis teks di bawahnya
        m[Icon.TEXT] = listOf(
            shape { moveTo(5f, 5f); lineTo(19f, 5f) },
            shape { moveTo(12f, 5f); lineTo(12f, 13.5f) },
            shape { moveTo(7f, 17.2f); lineTo(17f, 17.2f) },
            shape { moveTo(9.5f, 20.5f); lineTo(14.5f, 20.5f) },
        )

        m[Icon.MORE] = listOf(
            shape(fill = true) { addCircle(5f, 12f, 1.6f, Path.Direction.CW) },
            shape(fill = true) { addCircle(12f, 12f, 1.6f, Path.Direction.CW) },
            shape(fill = true) { addCircle(19f, 12f, 1.6f, Path.Direction.CW) },
        )

        m[Icon.GLOBE] = listOf(
            shape { addCircle(12f, 12f, 8.6f, Path.Direction.CW) },
            shape { addOval(8.6f, 3.4f, 15.4f, 20.6f, Path.Direction.CW) },
            shape { moveTo(3.4f, 12f); lineTo(20.6f, 12f) },
            shape { moveTo(4.8f, 7.6f); quadTo(12f, 9.6f, 19.2f, 7.6f) },
            shape { moveTo(4.8f, 16.4f); quadTo(12f, 14.4f, 19.2f, 16.4f) },
        )

        // ---- ikon aksi cepat (shortcut toolbar) ----

        // pilih semua: kurung seleksi mengelilingi baris teks
        m[Icon.SELECT_ALL] = listOf(
            shape { moveTo(9f, 4f); lineTo(4.5f, 4f); lineTo(4.5f, 9f) },
            shape { moveTo(15f, 4f); lineTo(19.5f, 4f); lineTo(19.5f, 9f) },
            shape { moveTo(19.5f, 15f); lineTo(19.5f, 20f); lineTo(15f, 20f) },
            shape { moveTo(9f, 20f); lineTo(4.5f, 20f); lineTo(4.5f, 15f) },
            shape { moveTo(8f, 10f); lineTo(16f, 10f); moveTo(8f, 14f); lineTo(16f, 14f) },
        )

        // salin: dua dokumen bertumpuk
        m[Icon.COPY] = listOf(
            shape { addRoundRect(9f, 3.5f, 20f, 14.5f, 2.5f, 2.5f, Path.Direction.CW) },
            shape { addRoundRect(4f, 8.5f, 15f, 20.5f, 2.5f, 2.5f, Path.Direction.CW) },
        )

        // potong: gunting dengan poros di tengah
        m[Icon.CUT] = listOf(
            shape { addCircle(6.3f, 6.3f, 2.8f, Path.Direction.CW) },
            shape { addCircle(6.3f, 17.7f, 2.8f, Path.Direction.CW) },
            shape { moveTo(8.6f, 8.2f); lineTo(20f, 17.5f) },
            shape { moveTo(8.6f, 15.8f); lineTo(20f, 6.5f) },
            shape(true) { addCircle(12.6f, 12f, 1f, Path.Direction.CW) },
        )

        // tempel: papan klip dengan panah masuk ke bawah
        m[Icon.PASTE] = listOf(
            shape { addRoundRect(5.5f, 5f, 18.5f, 20.5f, 3f, 3f, Path.Direction.CW) },
            shape(true) { addRoundRect(9f, 3f, 15f, 7.5f, 2.2f, 2.2f, Path.Direction.CW) },
            shape { moveTo(12f, 10.5f); lineTo(12f, 16.5f) },
            shape { moveTo(9.2f, 13.8f); lineTo(12f, 16.8f); lineTo(14.8f, 13.8f) },
        )

        // hapus kata: bentuk backspace berisi baris kata, bukan tanda silang
        m[Icon.DELETE_WORD] = listOf(
            shape {
                moveTo(9.5f, 5.5f); lineTo(18f, 5.5f)
                quadTo(20.5f, 5.5f, 20.5f, 8f); lineTo(20.5f, 16f)
                quadTo(20.5f, 18.5f, 18f, 18.5f); lineTo(9.5f, 18.5f)
                lineTo(3.5f, 12f); close()
            },
            shape { moveTo(12.5f, 10f); lineTo(17.5f, 10f); moveTo(12.5f, 14f); lineTo(17.5f, 14f) },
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

        // ---- ikon panel Galeri (gaya sama: garis membulat grid 24) ----

        // foto: bingkai membulat, matahari, dan pegunungan
        m[Icon.IMAGE] = listOf(
            shape { addRoundRect(3.5f, 5f, 20.5f, 19f, 3.5f, 3.5f, Path.Direction.CW) },
            shape(true) { addCircle(8.6f, 9.6f, 1.5f, Path.Direction.CW) },
            shape {
                moveTo(4.5f, 17.5f); lineTo(9.5f, 12.5f); lineTo(13f, 15.5f)
                lineTo(15.8f, 12.8f); lineTo(19.5f, 17.5f)
            },
        )

        // wajah: lingkaran, dua mata, senyum — untuk tab Wajah
        m[Icon.FACE] = listOf(
            shape { addCircle(12f, 12f, 8.6f, Path.Direction.CW) },
            shape(true) { addCircle(8.8f, 10.2f, 1.15f, Path.Direction.CW) },
            shape(true) { addCircle(15.2f, 10.2f, 1.15f, Path.Direction.CW) },
            shape { moveTo(8.2f, 14.2f); quadTo(12f, 17.6f, 15.8f, 14.2f) },
        )

        // album: dua kartu foto bertumpuk miring
        m[Icon.ALBUM] = listOf(
            shape { addRoundRect(7.5f, 3.5f, 20f, 16f, 3f, 3f, Path.Direction.CW) },
            shape { addRoundRect(4f, 8f, 16.5f, 20.5f, 3f, 3f, Path.Direction.CW) },
            shape(true) { addCircle(8.6f, 12.4f, 1.2f, Path.Direction.CW) },
            shape { moveTo(5.2f, 18.8f); lineTo(9.6f, 14.8f); lineTo(12.2f, 17f); lineTo(14f, 15.4f); lineTo(15.6f, 18.8f) },
        )

        // hati favorit
        m[Icon.HEART] = listOf(
            shape {
                moveTo(12f, 20f)
                cubicTo(5f, 15.5f, 3.6f, 11.8f, 3.6f, 8.9f)
                cubicTo(3.6f, 6.2f, 5.6f, 4.2f, 8.1f, 4.2f)
                cubicTo(9.9f, 4.2f, 11.3f, 5.2f, 12f, 6.6f)
                cubicTo(12.7f, 5.2f, 14.1f, 4.2f, 15.9f, 4.2f)
                cubicTo(18.4f, 4.2f, 20.4f, 6.2f, 20.4f, 8.9f)
                cubicTo(20.4f, 11.8f, 19f, 15.5f, 12f, 20f)
                close()
            },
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
