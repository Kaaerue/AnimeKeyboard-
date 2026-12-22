package com.said.animekeyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Keyboard yang digambar manual di Canvas: QWERTY, simbol, dan simbol Jepang. */
class KeyboardView(context: Context) : View(context) {

    interface Listener {
        fun onText(text: String)
        fun onDelete()
        fun onEnter()
        fun onSpace()
        fun onCursorMove(steps: Int)
        fun onDeleteWord()

        /** Tombol khusus (Esc, Tab, panah) dengan Ctrl/Alt bila sedang aktif. */
        fun onKey(keyCode: Int, ctrl: Boolean, alt: Boolean)

        /** Satu karakter yang ditekan bersama Ctrl dan/atau Alt, misalnya Ctrl+C. */
        fun onCombo(ch: Char, ctrl: Boolean, alt: Boolean)

        /** Spasi ditahan tanpa menggeser: buka pilihan keyboard. */
        fun onSwitchKeyboard()
    }

    private enum class Mode { LETTERS, SYM1, SYM2, NUM }
    private enum class Shift { OFF, ONCE, CAPS }
    private enum class Mod { OFF, ONCE, LOCK }

    private class Key(
        val label: String,
        val code: Int = CODE_CHAR,
        val weight: Float = 1f,
        val alt: String? = null,
        val more: List<String> = emptyList(),
    ) {
        var x = 0f
        var y = 0f
        var w = 0f
        var h = 0f
        val isSpacer: Boolean get() = code == CODE_NONE
        val isLetter: Boolean
            get() = code == CODE_CHAR && label.length == 1 && label[0] in 'a'..'z'
    }

    companion object {
        private const val CODE_CHAR = 0
        private const val CODE_SHIFT = -1
        private const val CODE_DELETE = -2
        private const val CODE_ENTER = -3
        private const val CODE_SYMBOLS = -4
        private const val CODE_LETTERS = -5
        private const val CODE_PAGE = -6
        private const val CODE_SPACE = -7
        private const val CODE_ESC = -10
        private const val CODE_TAB = -11
        private const val CODE_CTRL = -12
        private const val CODE_ALT = -13
        private const val CODE_LEFT = -14
        private const val CODE_UP = -15
        private const val CODE_DOWN = -16
        private const val CODE_RIGHT = -17
        private const val CODE_NONE = -99

        private const val LONG_PRESS_MS = 380L
        private const val REPEAT_DELAY_MS = 45L
        private const val SWIPE_START_DP = 18f
        private const val SWIPE_SPACE_STEP_DP = 11f
        private const val SWIPE_DELETE_STEP_DP = 40f
        private const val POPUP_CELL_DP = 44f

        /** Karakter alternatif saat tombol huruf/tanda baca ditahan. */
        private val LETTER_MORE: Map<Char, List<String>> = mapOf(
            'a' to listOf("à", "á", "â", "ä", "ã", "å", "ā"),
            'e' to listOf("è", "é", "ê", "ë", "ē"),
            'i' to listOf("ì", "í", "î", "ï", "ī"),
            'o' to listOf("ò", "ó", "ô", "ö", "õ", "ō"),
            'u' to listOf("ù", "ú", "û", "ü", "ū"),
            'n' to listOf("ñ"),
            'c' to listOf("ç"),
            's' to listOf("ß", "š"),
            'y' to listOf("ý", "ÿ"),
            'z' to listOf("ž"),
            ',' to listOf(";", ":", "、", "'"),
            '.' to listOf("…", "!", "?", "。", "\""),
        )

        /** Alternatif di halaman simbol pertama. */
        private val SYMBOL_MORE: Map<Char, List<String>> = mapOf(
            '$' to listOf("Rp", "€", "£", "¥", "¢"),
            '-' to listOf("–", "—", "•"),
            '+' to listOf("±", "×", "÷", "="),
            '%' to listOf("‰"),
            '0' to listOf("°"),
            '(' to listOf("[", "{", "<"),
            ')' to listOf("]", "}", ">"),
            '/' to listOf("\\", "|"),
            '"' to listOf("“", "”", "„", "«", "»"),
            '\'' to listOf("‘", "’", "‚"),
            '!' to listOf("¡"),
            '?' to listOf("¿"),
        )
    }

    var listener: Listener? = null

    var theme: KeyTheme = Themes.all.first()
        set(value) {
            field = value
            invalidate()
        }

    /** True kalau ada gambar latar: tombol digambar sedikit transparan. */
    var translucent: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    /** Pengali ukuran huruf tombol (1.0 = normal). */
    var keyTextScale: Float = 1f
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var keyHeightDp: Int = 48
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }

    var numberRow: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                rebuild()
                requestLayout()
            }
        }

    /** Baris tambahan Esc, Tab, Ctrl, Alt, simbol, dan panah di atas keyboard (untuk aplikasi terminal). */
    var terminalMode: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                ctrl = Mod.OFF
                alt = Mod.OFF
                rebuild()
                requestLayout()
            }
        }

    /** Tahan spasi tanpa menggeser untuk ganti keyboard. */
    var spaceHold: Boolean = true

    var popEffect: Boolean = true
    var hapticOn: Boolean = true
    var sounds: KeySounds? = null

    /** rounded | square | pill | flat */
    var keyShape: String = "rounded"
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var keyBorder: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var keyGapDp: Int = 3
        set(value) {
            val clamped = value.coerceIn(0, 6)
            if (field != clamped) {
                field = clamped
                invalidate()
            }
        }

    var keyAlpha: Int = 100
        set(value) {
            val clamped = value.coerceIn(0, 100)
            if (field != clamped) {
                field = clamped
                invalidate()
            }
        }

    /** auto | off | sakura | spark | ripple | snow | leaf | star */
    var particleStyle: String = "auto"

    var spaceLabel: String = "English"
        set(value) {
            field = value
            invalidate()
        }

    var enterIcon: Icon = Icon.ENTER
        set(value) {
            field = value
            invalidate()
        }

    private class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var size: Float,
        var rot: Float,
        var vrot: Float,
        var born: Long,
        var life: Long,
        var kind: String,
        var color: Int,
    )

    private val particles = ArrayList<Particle>(36)
    private val particlePath = Path()
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val particleRect = RectF()
    private val rng = Random(SystemClock.uptimeMillis())

    private var mode = Mode.LETTERS
    private var shift = Shift.OFF
    private var autoShifted = false
    private var lastShiftTap = 0L
    private var ctrl = Mod.OFF
    private var alt = Mod.OFF
    private var lastCtrlTap = 0L
    private var lastAltTap = 0L
    private var repeatKey: Key? = null
    private var rows: List<List<Key>> = emptyList()

    private val pressed = HashMap<Int, Key>()
    private val consumed = HashSet<Int>()

    // geser di spasi (pindah kursor) dan di tombol hapus (hapus per kata)
    private val swipeStart = HashMap<Int, Float>()
    private val swipeAnchor = HashMap<Int, Float>()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = AppFont.get(context)
    }
    private val rect = RectF()

    private val handler = Handler(Looper.getMainLooper())
    private var repeatId = -1
    private var longPressId = -1

    // popup karakter alternatif (muncul saat tombol ditahan, geser lalu lepas untuk memilih)
    private var popupId = -1
    private var popupKey: Key? = null
    private var popupItems: List<String> = emptyList()
    private var popupSel = 0
    private var popupLeft = 0f
    private var popupCell = 0f
    private val popupRect = RectF()

    private val repeatRunnable = object : Runnable {
        override fun run() {
            if (repeatId >= 0) {
                val rk = repeatKey
                if (rk != null) fireSpecial(rk) else listener?.onDelete()
                buzz()
                handler.postDelayed(this, REPEAT_DELAY_MS)
            }
        }
    }

    private val longPressRunnable = Runnable {
        val id = longPressId
        val k = pressed[id] ?: return@Runnable
        if (k.code == CODE_SPACE) {
            // sudah menggeser kursor: bukan tahan lama
            if (swipeAnchor[id] != null) return@Runnable
            longPressId = -1
            consumed.add(id)
            buzz()
            listener?.onSwitchKeyboard()
            return@Runnable
        }
        val items = altItems(k)
        if (items.isEmpty()) return@Runnable
        longPressId = -1
        consumed.add(id)
        buzz()
        if (items.size == 1) listener?.onText(items[0]) else openPopup(id, k, items)
        invalidate()
    }

    @Suppress("DEPRECATION")
    private val vibrator: Vibrator? = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    init {
        rebuild()
    }

    // ------------------------------------------------------------------ API

    fun showLetters() = setMode(Mode.LETTERS)

    fun showNumpad() = setMode(Mode.NUM)

    /** Lepas Ctrl dan Alt (dipanggil saat pindah kolom ketik). */
    fun resetModifiers() {
        if (ctrl != Mod.OFF || alt != Mod.OFF) {
            ctrl = Mod.OFF
            alt = Mod.OFF
            invalidate()
        }
    }

    /** Dipanggil service untuk huruf kapital otomatis di awal kalimat. */
    fun setAutoShift(on: Boolean) {
        if (on && shift == Shift.OFF) {
            shift = Shift.ONCE
            autoShifted = true
            invalidate()
        } else if (!on && shift == Shift.ONCE && autoShifted) {
            shift = Shift.OFF
            autoShifted = false
            invalidate()
        }
    }

    private fun setMode(m: Mode) {
        if (mode == m) return
        mode = m
        rebuild()
    }

    // --------------------------------------------------------------- layout

    private fun rebuild() {
        rows = buildRows()
        layoutKeys()
        invalidate()
    }

    private fun spacer(weight: Float) = Key("", CODE_NONE, weight)

    private fun chars(s: String, alts: String? = null): List<Key> =
        s.mapIndexed { i, ch ->
            Key(ch.toString(), alt = alts?.getOrNull(i)?.toString(), more = moreFor(ch))
        }

    private fun moreFor(ch: Char): List<String> = when (mode) {
        Mode.LETTERS -> LETTER_MORE[ch].orEmpty()
        Mode.SYM1 -> SYMBOL_MORE[ch].orEmpty()
        Mode.SYM2, Mode.NUM -> emptyList()
    }

    private fun bottomRow(left: Key): List<Key> = listOf(
        left,
        Key(",", more = LETTER_MORE[','].orEmpty()),
        Key(" ", CODE_SPACE, 5f),
        Key(".", more = LETTER_MORE['.'].orEmpty()),
        Key("⏎", CODE_ENTER, 1.5f),
    )

    private fun terminalRow(): List<Key> =
        listOf(
            Key("Esc", CODE_ESC, 1.3f), Key("Tab", CODE_TAB, 1.2f),
            Key("Ctrl", CODE_CTRL, 1.3f), Key("Alt", CODE_ALT, 1.1f),
        ) + chars("|~/-") + listOf(
            Key("←", CODE_LEFT), Key("↑", CODE_UP), Key("↓", CODE_DOWN), Key("→", CODE_RIGHT),
        )

    private fun buildRows(): List<List<Key>> {
        val out = ArrayList<List<Key>>()
        if (terminalMode && mode != Mode.NUM) out.add(terminalRow())
        when (mode) {
            Mode.LETTERS -> {
                if (numberRow) out.add(chars("1234567890"))
                out.add(chars("qwertyuiop", if (numberRow) null else "1234567890"))
                out.add(listOf(spacer(0.5f)) + chars("asdfghjkl") + spacer(0.5f))
                out.add(listOf(Key("⇧", CODE_SHIFT, 1.5f)) + chars("zxcvbnm") + Key("⌫", CODE_DELETE, 1.5f))
                out.add(bottomRow(Key("?123", CODE_SYMBOLS, 1.5f)))
            }
            Mode.SYM1 -> {
                out.add(chars("1234567890"))
                out.add(chars("@#\$%&-+()/"))
                out.add(listOf(Key("1/2", CODE_PAGE, 1.5f)) + chars("*\"':;!?") + Key("⌫", CODE_DELETE, 1.5f))
                out.add(bottomRow(Key("ABC", CODE_LETTERS, 1.5f)))
            }
            Mode.SYM2 -> {
                out.add(chars("、。「」『』ー〜…・"))
                out.add(chars("~_=^`♡♥★☆♪"))
                out.add(listOf(Key("2/2", CODE_PAGE, 1f)) + chars("<>{}[]|\\") + Key("⌫", CODE_DELETE, 1f))
                out.add(bottomRow(Key("ABC", CODE_LETTERS, 1.5f)))
            }
            Mode.NUM -> {
                out.add(chars("123") + Key("-", more = listOf("_", "/", ":")))
                out.add(chars("456") + Key("+", more = listOf("*", "#", "(", ")")))
                out.add(chars("789") + Key("⌫", CODE_DELETE))
                out.add(
                    listOf(
                        Key("ABC", CODE_LETTERS),
                        Key(","),
                        Key("0", more = listOf("+")),
                        Key(".", more = listOf("/", ":")),
                        Key("⏎", CODE_ENTER),
                    ),
                )
            }
        }
        return out
    }

    private fun layoutKeys() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f || rows.isEmpty()) return
        val padX = dpF(3f)
        val padY = dpF(4f)
        val rowH = (h - 2 * padY) / rows.size
        val availW = w - 2 * padX
        rows.forEachIndexed { r, row ->
            val total = row.sumOf { it.weight.toDouble() }.toFloat()
            var x = padX
            for (k in row) {
                k.x = x
                k.w = availW * k.weight / total
                k.y = padY + r * rowH
                k.h = rowH
                x += k.w
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val nominalRows = (if (numberRow) 5 else 4) + (if (terminalMode) 1 else 0)
        val h = (dpF(keyHeightDp.toFloat()) * nominalRows + dpF(8f)).toInt()
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutKeys()
    }

    // -------------------------------------------------------------- drawing

    override fun onDraw(canvas: Canvas) {
        val pressedKeys = HashSet<Key>(pressed.values)
        for (row in rows) {
            for (k in row) {
                if (!k.isSpacer && k !in pressedKeys) drawKey(canvas, k, false)
            }
        }
        for (k in pressedKeys) drawKey(canvas, k, true)
        if (particles.isNotEmpty()) drawParticles(canvas)
        val pk = popupKey
        if (pk != null && popupItems.isNotEmpty()) drawPopup(canvas, pk)
    }

    /** Daftar pilihan saat [k] ditahan: angka petunjuk (kalau ada) lalu karakter alternatif. */
    private fun altItems(k: Key): List<String> {
        val base = listOfNotNull(k.alt) + k.more
        return if (k.isLetter && shift != Shift.OFF) {
            base.map { if (it == "ß") it else it.uppercase() }
        } else {
            base
        }
    }

    private fun openPopup(id: Int, k: Key, items: List<String>) {
        val cell = minOf(dpF(POPUP_CELL_DP), width.toFloat() / items.size)
        val total = cell * items.size
        val center = k.x + k.w / 2f
        val left = (center - cell / 2f).coerceIn(0f, maxOf(0f, width - total))
        popupId = id
        popupKey = k
        popupItems = items
        popupCell = cell
        popupLeft = left
        popupSel = ((center - left) / cell).toInt().coerceIn(0, items.size - 1)
    }

    private fun closePopup() {
        popupId = -1
        popupKey = null
        popupItems = emptyList()
        popupSel = 0
    }

    private fun drawPopup(c: Canvas, k: Key) {
        val inset = dpF(3.5f)
        // gambar di baris tepat di atas tombol; untuk baris paling atas, di baris di bawahnya
        var top = k.y - k.h
        if (top < 0f) top = k.y + k.h
        val left = popupLeft
        val right = left + popupCell * popupItems.size
        rect.set(left, top + inset, right, top + k.h - inset)
        val radius = dpF(12f)

        fillPaint.style = Paint.Style.FILL
        fillPaint.color = Color.argb(70, 0, 0, 0)
        c.drawRoundRect(rect.left, rect.top + dpF(2f), rect.right, rect.bottom + dpF(2f), radius, radius, fillPaint)
        fillPaint.color = theme.key
        c.drawRoundRect(rect, radius, radius, fillPaint)
        fillPaint.style = Paint.Style.STROKE
        fillPaint.strokeWidth = dpF(1.5f)
        fillPaint.color = theme.accent
        c.drawRoundRect(rect, radius, radius, fillPaint)
        fillPaint.style = Paint.Style.FILL

        textPaint.textSize = context.spF(20f * keyTextScale)
        val fm = textPaint.fontMetrics
        val baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f
        for (i in popupItems.indices) {
            val cellLeft = left + popupCell * i
            if (i == popupSel) {
                popupRect.set(
                    cellLeft + dpF(3f), rect.top + dpF(3f),
                    cellLeft + popupCell - dpF(3f), rect.bottom - dpF(3f),
                )
                fillPaint.color = theme.accent
                c.drawRoundRect(popupRect, dpF(9f), dpF(9f), fillPaint)
            }
            textPaint.color = if (i == popupSel) theme.onAccent else theme.text
            c.drawText(popupItems[i], cellLeft + popupCell / 2f, baseline, textPaint)
        }
    }

    private fun drawKey(c: Canvas, k: Key, isPressed: Boolean) {
        val gap = dpF(keyGapDp.toFloat())
        val insetX = gap * 0.85f
        val insetY = gap * 1.1f
        rect.set(k.x + insetX, k.y + insetY, k.x + k.w - insetX, k.y + k.h - insetY)
        val pop = isPressed && popEffect && k.code == CODE_CHAR
        if (pop) {
            rect.inset(-dpF(3f), -dpF(3f))
            rect.offset(0f, -dpF(4f))
        }

        val radius = when (keyShape) {
            "square" -> dpF(3f)
            "pill" -> rect.height() / 2f
            "flat" -> dpF(9f)
            else -> dpF(9f)
        }
        val flat = keyShape == "flat"
        val baseAlpha = when {
            flat && !isPressed -> 0
            keyAlpha < 100 -> (255 * keyAlpha / 100).coerceIn(0, 255)
            translucent -> 205
            else -> 255
        }

        val accentFill = k.code == CODE_ENTER || (k.code == CODE_SHIFT && shift != Shift.OFF) ||
            (k.code == CODE_CTRL && ctrl != Mod.OFF) || (k.code == CODE_ALT && alt != Mod.OFF)

        // bayangan tipis di bawah tombol (disembunyikan pada mode datar atau sangat transparan)
        if (!flat && baseAlpha > 40) {
            val shadowAlpha = ((if (translucent) 30 else 45) * baseAlpha / 255).coerceIn(0, 45)
            fillPaint.color = Color.argb(shadowAlpha, 0, 0, 0)
            c.drawRoundRect(
                rect.left, rect.top + dpF(1.5f), rect.right, rect.bottom + dpF(1.5f),
                radius, radius, fillPaint,
            )
        }

        val base = when {
            accentFill -> theme.accent
            k.code != CODE_CHAR && k.code != CODE_SPACE -> theme.keySpecial
            else -> theme.key
        }
        val fill = if (isPressed && !accentFill) theme.keyPressed else base
        val fillAlpha = when {
            flat && accentFill -> if (isPressed) 200 else 190
            flat && isPressed -> 115
            flat -> 0
            isPressed && accentFill -> 170
            else -> baseAlpha
        }
        if (fillAlpha > 0) {
            fillPaint.color = withAlpha(fill, fillAlpha)
            c.drawRoundRect(rect, radius, radius, fillPaint)
        }

        if (keyBorder) {
            strokePaint.strokeWidth = dpF(1f)
            strokePaint.color = withAlpha(
                if (accentFill) theme.accent else theme.hint,
                if (isPressed || accentFill) 185 else 105,
            )
            c.drawRoundRect(rect, radius, radius, strokePaint)
        }

        val fg = when {
            accentFill -> theme.onAccent
            k.code == CODE_SPACE -> theme.hint
            else -> theme.text
        }
        val icon: Icon? = when (k.code) {
            CODE_SHIFT -> if (shift == Shift.CAPS) Icon.CAPS else Icon.SHIFT
            CODE_DELETE -> Icon.BACKSPACE
            CODE_ENTER -> enterIcon
            else -> null
        }
        if (icon != null) {
            Icons.draw(
                c, icon, rect.centerX(), rect.centerY(), dpF(22f), fg,
                filled = k.code == CODE_SHIFT && shift != Shift.OFF,
            )
        } else {
            val label = when {
                k.code == CODE_SPACE -> if (isCursorSwiping()) "‹   ›" else spaceLabel
                k.isLetter && shift != Shift.OFF -> k.label.uppercase()
                else -> k.label
            }
            val sizeSp = when (k.code) {
                CODE_SPACE -> 13f
                CODE_CHAR -> if (pop) 28f else 22f
                CODE_ESC, CODE_TAB, CODE_CTRL, CODE_ALT -> 13f
                CODE_LEFT, CODE_UP, CODE_DOWN, CODE_RIGHT -> 18f
                else -> 15f
            }
            textPaint.color = fg
            textPaint.textSize = context.spF(sizeSp * keyTextScale)
            // Ctrl/Alt terkunci diberi garis bawah
            textPaint.isUnderlineText =
                (k.code == CODE_CTRL && ctrl == Mod.LOCK) || (k.code == CODE_ALT && alt == Mod.LOCK)
            val fm = textPaint.fontMetrics
            c.drawText(label, rect.centerX(), rect.centerY() - (fm.ascent + fm.descent) / 2f, textPaint)
            textPaint.isUnderlineText = false
        }

        // petunjuk tekan lama (angka di pojok kanan atas)
        if (k.alt != null && mode == Mode.LETTERS) {
            textPaint.textAlign = Paint.Align.RIGHT
            textPaint.textSize = context.spF(10f)
            textPaint.color = theme.hint
            c.drawText(k.alt, rect.right - dpF(5f), rect.top + dpF(12f), textPaint)
            textPaint.textAlign = Paint.Align.CENTER
        }
    }

    // ---------------------------------------------------------------- touch

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                press(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    move(e.getPointerId(i), e.getX(i), e.getY(i))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                release(e.getPointerId(e.actionIndex), true)
            }
            MotionEvent.ACTION_CANCEL -> {
                for (id in pressed.keys.toList()) release(id, false)
            }
        }
        return true
    }

    private fun keyAt(px: Float, py: Float): Key? {
        if (rows.isEmpty() || width <= 0) return null
        val last = rows.last()[0]
        val y = py.coerceIn(rows[0][0].y, last.y + last.h - 1f)
        val row = rows.firstOrNull { y >= it[0].y && y < it[0].y + it[0].h } ?: rows.last()
        val x = px.coerceIn(0f, width - 1f)
        val k = row.firstOrNull { x >= it.x && x < it.x + it.w } ?: row.last()
        if (!k.isSpacer) return k
        val idx = row.indexOf(k)
        return row.getOrNull(if (idx == 0) 1 else idx - 1)
    }

    private fun press(id: Int, x: Float, y: Float) {
        val k = keyAt(x, y) ?: return
        pressed[id] = k
        buzz()
        playSound(k)
        spawnParticles(k)
        when {
            k.code == CODE_DELETE -> {
                swipeStart[id] = x
                listener?.onDelete()
                consumed.add(id)
                repeatId = id
                handler.postDelayed(repeatRunnable, LONG_PRESS_MS)
            }
            k.code == CODE_SPACE -> {
                swipeStart[id] = x
                if (spaceHold) {
                    longPressId = id
                    handler.postDelayed(longPressRunnable, LONG_PRESS_MS)
                }
            }
            k.code in CODE_RIGHT..CODE_LEFT -> {
                // panah: langsung jalan dan berulang kalau ditahan
                fireSpecial(k)
                consumed.add(id)
                repeatId = id
                repeatKey = k
                handler.postDelayed(repeatRunnable, LONG_PRESS_MS)
            }
            k.alt != null || k.more.isNotEmpty() -> {
                longPressId = id
                handler.postDelayed(longPressRunnable, LONG_PRESS_MS)
            }
        }
        invalidate()
    }

    private fun isCursorSwiping(): Boolean =
        swipeAnchor.keys.any { pressed[it]?.code == CODE_SPACE }

    /** Tangani geser horizontal di spasi/hapus. True kalau sentuhan ini sedang dipakai untuk geser. */
    private fun handleSwipe(id: Int, x: Float): Boolean {
        val start = swipeStart[id] ?: return false
        val code = pressed[id]?.code ?: return false
        val existing = swipeAnchor[id]
        val anchor: Float
        if (existing == null) {
            val dx = x - start
            val started = when (code) {
                CODE_SPACE -> abs(dx) >= dpF(SWIPE_START_DP)
                CODE_DELETE -> dx <= -dpF(SWIPE_START_DP)
                else -> false
            }
            if (!started) return false
            anchor = start
            swipeAnchor[id] = start
            consumed.add(id)
            if (id == repeatId) {
                repeatId = -1
                handler.removeCallbacks(repeatRunnable)
            }
            invalidate()
        } else {
            anchor = existing
        }
        val step = dpF(if (code == CODE_SPACE) SWIPE_SPACE_STEP_DP else SWIPE_DELETE_STEP_DP)
        val steps = ((x - anchor) / step).toInt()
        if (steps != 0) {
            swipeAnchor[id] = anchor + steps * step
            if (code == CODE_SPACE) {
                listener?.onCursorMove(steps)
                buzz()
            } else if (steps < 0) {
                repeat(-steps) { listener?.onDeleteWord() }
                buzz()
            }
        }
        return true
    }

    private fun move(id: Int, x: Float, y: Float) {
        if (id == popupId) {
            val idx = ((x - popupLeft) / popupCell).toInt().coerceIn(0, popupItems.size - 1)
            if (idx != popupSel) {
                popupSel = idx
                buzz()
                invalidate()
            }
            return
        }
        if (handleSwipe(id, x)) return
        if (id in consumed) return
        val old = pressed[id] ?: return
        val nk = keyAt(x, y) ?: return
        if (nk !== old) {
            if (id == longPressId) {
                handler.removeCallbacks(longPressRunnable)
                longPressId = -1
            }
            pressed[id] = nk
            invalidate()
        }
    }

    private fun release(id: Int, commitIt: Boolean) {
        val k = pressed.remove(id)
        swipeStart.remove(id)
        swipeAnchor.remove(id)
        if (id == repeatId) {
            repeatId = -1
            repeatKey = null
            handler.removeCallbacks(repeatRunnable)
        }
        if (id == longPressId) {
            longPressId = -1
            handler.removeCallbacks(longPressRunnable)
        }
        if (id == popupId) {
            val item = popupItems.getOrNull(popupSel)
            closePopup()
            if (commitIt && item != null) {
                listener?.onText(item)
                if (shift == Shift.ONCE) {
                    shift = Shift.OFF
                    autoShifted = false
                }
            }
        }
        val wasConsumed = consumed.remove(id)
        if (k != null && commitIt && !wasConsumed) commit(k)
        invalidate()
    }

    private fun commit(k: Key) {
        when (k.code) {
            CODE_SHIFT -> onShiftTap()
            CODE_DELETE -> listener?.onDelete()
            CODE_ENTER -> listener?.onEnter()
            CODE_SPACE -> {
                if (ctrl != Mod.OFF || alt != Mod.OFF) {
                    listener?.onCombo(' ', ctrl != Mod.OFF, alt != Mod.OFF)
                    clearOneShotMods()
                } else {
                    listener?.onSpace()
                }
            }
            CODE_ESC, CODE_TAB, CODE_LEFT, CODE_UP, CODE_DOWN, CODE_RIGHT -> fireSpecial(k)
            CODE_CTRL -> {
                val now = SystemClock.uptimeMillis()
                ctrl = tapMod(ctrl, now - lastCtrlTap < 350)
                lastCtrlTap = now
            }
            CODE_ALT -> {
                val now = SystemClock.uptimeMillis()
                alt = tapMod(alt, now - lastAltTap < 350)
                lastAltTap = now
            }
            CODE_SYMBOLS -> setMode(Mode.SYM1)
            CODE_LETTERS -> setMode(Mode.LETTERS)
            CODE_PAGE -> setMode(if (mode == Mode.SYM1) Mode.SYM2 else Mode.SYM1)
            else -> {
                val text = if (k.isLetter && shift != Shift.OFF) k.label.uppercase() else k.label
                if ((ctrl != Mod.OFF || alt != Mod.OFF) && text.length == 1) {
                    listener?.onCombo(text[0], ctrl != Mod.OFF, alt != Mod.OFF)
                    clearOneShotMods()
                } else {
                    listener?.onText(text)
                }
                if (shift == Shift.ONCE) {
                    shift = Shift.OFF
                    autoShifted = false
                }
            }
        }
    }

    /** Ketuk sekali: aktif untuk satu tombol. Ketuk dua kali cepat: terkunci. Ketuk lagi: mati. */
    private fun tapMod(cur: Mod, quick: Boolean): Mod = when {
        cur == Mod.LOCK -> Mod.OFF
        cur == Mod.ONCE && quick -> Mod.LOCK
        cur == Mod.ONCE -> Mod.OFF
        else -> Mod.ONCE
    }

    private fun clearOneShotMods() {
        if (ctrl == Mod.ONCE) ctrl = Mod.OFF
        if (alt == Mod.ONCE) alt = Mod.OFF
        invalidate()
    }

    private fun fireSpecial(k: Key) {
        val code = when (k.code) {
            CODE_ESC -> KeyEvent.KEYCODE_ESCAPE
            CODE_TAB -> KeyEvent.KEYCODE_TAB
            CODE_LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
            CODE_UP -> KeyEvent.KEYCODE_DPAD_UP
            CODE_DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
            CODE_RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
            else -> return
        }
        listener?.onKey(code, ctrl != Mod.OFF, alt != Mod.OFF)
        clearOneShotMods()
    }

    private fun onShiftTap() {
        val now = SystemClock.uptimeMillis()
        val wasAuto = autoShifted
        shift = when {
            shift == Shift.CAPS -> Shift.OFF
            shift == Shift.ONCE && !wasAuto && now - lastShiftTap < 350 -> Shift.CAPS
            shift == Shift.ONCE -> Shift.OFF
            else -> Shift.ONCE
        }
        autoShifted = false
        lastShiftTap = now
    }

    // ------------------------------------------------------ feedback helpers

    private fun buzz() {
        if (!hapticOn) return
        val v = vibrator ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            v.vibrate(VibrationEffect.createOneShot(14, 90))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(14)
        }
    }

    private fun playSound(k: Key) {
        val s = sounds ?: return
        s.play(
            when (k.code) {
                CODE_SPACE -> KeySounds.Kind.SPACE
                CODE_DELETE -> KeySounds.Kind.DELETE
                CODE_ENTER -> KeySounds.Kind.ENTER
                else -> KeySounds.Kind.NORMAL
            },
        )
    }

    // -------------------------------------------------------- typing effects

    private fun resolveParticleKind(): String {
        if (particleStyle != "auto") return particleStyle
        return when (theme.id) {
            "sakura" -> "sakura"
            "tokyo", "neon", "kaminari" -> "star"
            "honoo" -> "spark"
            "mizu", "fontaine" -> "ripple"
            "yuki" -> "snow"
            "matcha", "mori", "momiji" -> "leaf"
            else -> "spark"
        }
    }

    private fun spawnParticles(k: Key) {
        val kind = resolveParticleKind()
        if (kind == "off" || k.isSpacer) return
        val now = SystemClock.uptimeMillis()
        val cx = k.x + k.w / 2f
        val cy = k.y + k.h / 2f
        val baseColor = when (kind) {
            "sakura" -> if (theme.id == "sakura") Color.parseColor("#FF8FB5") else theme.accent
            "leaf" -> theme.accent
            "snow" -> if (theme.id == "yuki") Color.parseColor("#A5C7F2") else theme.accent
            else -> theme.accent
        }
        val count = if (kind == "ripple") 1 else 4
        while (particles.size + count > 36) {
            if (particles.isNotEmpty()) particles.removeAt(0) else break
        }
        if (kind == "ripple") {
            particles.add(
                Particle(cx, cy, 0f, 0f, minOf(k.w, k.h) * 0.25f, 0f, 0f, now, 340L, kind, baseColor),
            )
            return
        }
        for (i in 0 until count) {
            val angle = -PI / 2.0 + (rng.nextFloat() - 0.5f) * PI * 1.35
            val speed = dpF(when (kind) {
                "sakura", "leaf", "snow" -> 0.055f + rng.nextFloat() * 0.045f
                else -> 0.085f + rng.nextFloat() * 0.075f
            })
            val life = when (kind) {
                "sakura", "leaf", "snow" -> 420L + rng.nextLong(140L)
                else -> 280L + rng.nextLong(110L)
            }
            val size = dpF(when (kind) {
                "sakura", "leaf" -> 5.5f + rng.nextFloat() * 2.5f
                "star" -> 4.5f + rng.nextFloat() * 2.5f
                "snow" -> 3.0f + rng.nextFloat() * 2.0f
                else -> 2.6f + rng.nextFloat() * 2.0f
            })
            val vyBase = if (kind == "spark") -dpF(0.06f) else 0f
            particles.add(
                Particle(
                    x = cx + (rng.nextFloat() - 0.5f) * k.w * 0.3f,
                    y = cy + (rng.nextFloat() - 0.5f) * k.h * 0.2f,
                    vx = (cos(angle) * speed).toFloat(),
                    vy = (sin(angle) * speed).toFloat() + vyBase,
                    size = size,
                    rot = rng.nextFloat() * 360f,
                    vrot = (rng.nextFloat() - 0.5f) * 0.45f,
                    born = now,
                    life = life,
                    kind = kind,
                    color = baseColor,
                ),
            )
        }
    }

    private fun drawParticles(c: Canvas) {
        val now = SystemClock.uptimeMillis()
        var i = particles.size - 1
        while (i >= 0) {
            val pt = particles[i]
            val age = now - pt.born
            if (age >= pt.life) {
                particles.removeAt(i)
                i--
                continue
            }
            val t = age.toFloat() / pt.life.toFloat()
            val alpha = ((1f - t) * (1f - t) * 210f).toInt().coerceIn(0, 210)
            val px = pt.x + pt.vx * age
            val py = pt.y + pt.vy * age + if (pt.kind == "sakura" || pt.kind == "leaf" || pt.kind == "snow") {
                dpF(0.00014f) * age * age
            } else {
                0f
            }
            when (pt.kind) {
                "ripple" -> {
                    particlePaint.style = Paint.Style.STROKE
                    particlePaint.strokeWidth = dpF(2f * (1f - t * 0.6f))
                    particlePaint.color = withAlpha(pt.color, alpha)
                    val r = pt.size + dpF(26f) * t
                    c.drawCircle(pt.x, pt.y, r, particlePaint)
                }
                "sakura", "leaf" -> {
                    particlePaint.style = Paint.Style.FILL
                    particlePaint.color = withAlpha(pt.color, alpha)
                    val s = pt.size * (1f - t * 0.35f)
                    c.save()
                    c.translate(px, py)
                    c.rotate(pt.rot + pt.vrot * age)
                    particleRect.set(-s, -s * 0.55f, s, s * 0.55f)
                    c.drawOval(particleRect, particlePaint)
                    c.restore()
                }
                "star" -> {
                    particlePaint.style = Paint.Style.FILL
                    particlePaint.color = withAlpha(pt.color, alpha)
                    val s = pt.size * (1f - t * 0.45f)
                    val inner = s * 0.34f
                    particlePath.reset()
                    particlePath.moveTo(0f, -s)
                    particlePath.lineTo(inner, -inner)
                    particlePath.lineTo(s, 0f)
                    particlePath.lineTo(inner, inner)
                    particlePath.lineTo(0f, s)
                    particlePath.lineTo(-inner, inner)
                    particlePath.lineTo(-s, 0f)
                    particlePath.lineTo(-inner, -inner)
                    particlePath.close()
                    c.save()
                    c.translate(px, py)
                    c.rotate(pt.rot + pt.vrot * age)
                    c.drawPath(particlePath, particlePaint)
                    c.restore()
                }
                else -> {
                    particlePaint.style = Paint.Style.FILL
                    particlePaint.color = withAlpha(pt.color, alpha)
                    val s = pt.size * (1f - t * 0.5f)
                    c.drawCircle(px, py, s, particlePaint)
                }
            }
            i--
        }
        if (particles.isNotEmpty()) postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacks(repeatRunnable)
        handler.removeCallbacks(longPressRunnable)
        pressed.clear()
        consumed.clear()
        swipeStart.clear()
        swipeAnchor.clear()
        particles.clear()
        repeatId = -1
        repeatKey = null
        longPressId = -1
        closePopup()
    }
}
