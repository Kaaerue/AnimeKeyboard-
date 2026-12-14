package com.said.animekeyboard

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged

class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var col: LinearLayout
    private lateinit var previewSounds: KeySounds
    private val handler = Handler(Looper.getMainLooper())

    private val pickImageCode = 1001
    private val accent = 0xFFFF6FA0.toInt()

    private var refreshSwatches: () -> Unit = {}
    private var refreshEditor: () -> Unit = {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        previewSounds = KeySounds(this)

        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(32))
        }
        setContentView(ScrollView(this).apply { addView(col) })

        title("Anime Keyboard ✧")
        body("Keyboard bertema anime dengan emoji, kaomoji, mode hiragana/katakana, saran kata, dan tema kustom.")

        section("Pasang keyboard")
        button("1. Aktifkan keyboard") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        button("2. Pilih Anime Keyboard") {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }
        val tryField = EditText(this).apply {
            hint = "Coba ketik di sini…"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        col.addView(tryField, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })

        section("Tema")
        buildThemePicker()

        section("Tema kustom")
        body("Ketuk warna untuk mengubahnya. Perubahan pertama menyalin tema yang sedang dipilih jadi titik awal.")
        buildThemeEditor()

        section("Tombol")
        switchRow("Getar saat mengetik", prefs.haptic) { prefs.haptic = it }
        switchRow("Baris angka di atas", prefs.numberRow) { prefs.numberRow = it }
        switchRow("Efek pop saat tombol ditekan", prefs.popEffect) { prefs.popEffect = it }
        seekRow("Tinggi tombol", 40, 64, prefs.keyHeight, " dp") { prefs.keyHeight = it }

        section("Suara tombol")
        chipGroup(KeySounds.packs, prefs.soundPack) { id ->
            prefs.soundPack = id
            previewSounds.configure(id, prefs.soundVolume)
            handler.postDelayed({ previewSounds.play(KeySounds.Kind.NORMAL) }, 450)
        }
        seekRow("Volume suara", 10, 100, prefs.soundVolume, " %") {
            prefs.soundVolume = it
            previewSounds.configure(prefs.soundPack, it)
        }

        section("Saran kata")
        switchRow("Tampilkan saran kata", prefs.suggestOn) { prefs.suggestOn = it }
        body("Bahasa saran")
        chipGroup(
            listOf("both" to "Inggris + Indonesia", "en" to "Inggris", "id" to "Indonesia"),
            prefs.suggestLang,
        ) { prefs.suggestLang = it }
        switchRow("Koreksi otomatis (saat spasi)", prefs.autocorrect) { prefs.autocorrect = it }
        body("Di mode ひらがな, saran berisi kanji dari kamus kecil bawaan. Backspace tepat setelah koreksi akan membatalkannya.")

        section("Gambar latar")
        body("Pilih gambar sendiri (misalnya wallpaper anime favoritmu). Gambar disimpan di dalam aplikasi.")
        button("Pilih gambar latar") { pickImage() }
        button("Hapus gambar latar") {
            Prefs.backgroundFile(this).delete()
            toast("Gambar latar dihapus")
        }
        seekRow("Gelapkan latar", 0, 80, prefs.bgDim, " %") { prefs.bgDim = it }

        section("Frasa kustom")
        body("Satu frasa per baris. Muncul di tab Frasa pada keyboard.")
        val phrases = EditText(this).apply {
            setText(prefs.customPhrases)
            hint = "contoh: Otsukaresama desu!"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
            doAfterTextChanged { prefs.customPhrases = it?.toString().orEmpty() }
        }
        col.addView(phrases, LinearLayout.LayoutParams(MATCH, WRAP))

        section("Catatan")
        body(
            "Riwayat clipboard dan emoji terbaru: clipboard hanya di memori (hilang kalau keyboard dihentikan) " +
                "dan teks yang ditandai sensitif tidak disimpan. Saran kata tidak belajar dari ketikanmu, " +
                "dan tidak aktif di kolom password, email, URL, atau terminal.\n\n" +
                "Tab Gaya mengubah teks yang diseleksi, atau satu baris sebelum kursor.",
        )
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        previewSounds.release()
        super.onDestroy()
    }

    // ------------------------------------------------------------- UI helpers

    private fun title(text: String) {
        col.addView(
            TextView(this).apply {
                this.text = text
                textSize = 26f
                setTypeface(typeface, Typeface.BOLD)
            },
        )
    }

    private fun section(text: String) {
        col.addView(
            TextView(this).apply {
                this.text = text
                textSize = 16f
                setTextColor(accent)
                setTypeface(typeface, Typeface.BOLD)
                setPadding(0, dp(24), 0, dp(6))
            },
        )
    }

    private fun body(text: String) {
        col.addView(
            TextView(this).apply {
                this.text = text
                textSize = 14f
                setPadding(0, 0, 0, dp(6))
            },
        )
    }

    private fun button(label: String, onClick: () -> Unit) {
        col.addView(
            Button(this).apply {
                text = label
                isAllCaps = false
                setOnClickListener { onClick() }
            },
            LinearLayout.LayoutParams(MATCH, WRAP),
        )
    }

    private fun switchRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
        col.addView(
            Switch(this).apply {
                text = label
                textSize = 15f
                isChecked = value
                setPadding(0, dp(8), 0, dp(8))
                setOnCheckedChangeListener { _, checked -> onChange(checked) }
            },
            LinearLayout.LayoutParams(MATCH, WRAP),
        )
    }

    private fun seekRow(
        label: String, lo: Int, hi: Int, value: Int, suffix: String, onChange: (Int) -> Unit,
    ) {
        val caption = TextView(this).apply {
            textSize = 15f
            text = "$label: $value$suffix"
            setPadding(0, dp(10), 0, 0)
        }
        val seek = SeekBar(this).apply {
            max = hi - lo
            progress = value - lo
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = p + lo
                    caption.text = "$label: $v$suffix"
                    if (fromUser) onChange(v)
                }

                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        col.addView(caption)
        col.addView(seek, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    /** Deretan pilihan (satu terpilih) berbentuk chip. */
    private fun chipGroup(options: List<Pair<String, String>>, current: String, onSelect: (String) -> Unit) {
        val flow = FlowLayout(this).apply {
            hGap = dp(8)
            vGap = dp(8)
        }
        var selected = current
        val views = ArrayList<Pair<TextView, String>>()

        fun refresh() {
            for ((tv, id) in views) {
                val on = id == selected
                tv.setTextColor(if (on) Color.WHITE else 0xFF333333.toInt())
                tv.background = GradientDrawable().apply {
                    cornerRadius = dpF(16f)
                    setColor(if (on) accent else 0xFFEDEDED.toInt())
                }
            }
        }

        for ((id, label) in options) {
            val tv = TextView(this).apply {
                text = label
                textSize = 14f
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener {
                    selected = id
                    refresh()
                    onSelect(id)
                }
            }
            views.add(tv to id)
            flow.addView(tv)
        }
        refresh()
        col.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    // ------------------------------------------------------------------ tema

    private fun buildThemePicker() {
        val flow = FlowLayout(this).apply {
            hGap = dp(8)
            vGap = dp(8)
        }
        val swatches = ArrayList<TextView>()

        fun allThemes(): List<KeyTheme> = Themes.all + prefs.customTheme()

        fun refresh() {
            val themes = allThemes()
            for (i in swatches.indices) {
                val t = themes[i]
                val tv = swatches[i]
                val selected = t.id == prefs.themeId
                tv.text = (if (selected) "✓ " else "") + (if (t.id == "custom") "Kustom ✎" else t.name)
                tv.setTextColor(t.text)
                tv.background = GradientDrawable().apply {
                    cornerRadius = dpF(12f)
                    setColor(t.background)
                    setStroke(dp(if (selected) 3 else 1), if (selected) t.accent else t.hint)
                }
            }
        }

        for (t in allThemes()) {
            val tv = TextView(this).apply {
                textSize = 14f
                setPadding(dp(14), dp(10), dp(14), dp(10))
                setOnClickListener {
                    prefs.themeId = t.id
                    refresh()
                    refreshEditor()
                }
            }
            swatches.add(tv)
            flow.addView(tv)
        }
        refresh()
        refreshSwatches = ::refresh
        col.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun buildThemeEditor() {
        val preview = ThemePreview(this).apply { theme = prefs.theme }
        col.addView(preview, LinearLayout.LayoutParams(MATCH, dp(110)).apply { topMargin = dp(4) })

        val dots = ArrayList<Pair<View, () -> Int>>()

        fun refresh() {
            preview.theme = prefs.theme
            for ((dot, getter) in dots) {
                dot.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(getter())
                    setStroke(dp(1), 0x55000000)
                }
            }
        }

        fun row(label: String, getter: () -> Int, setter: (Int) -> Unit) {
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, dp(8))
            }
            val dot = View(this)
            dots.add(dot to getter)
            line.addView(dot, LinearLayout.LayoutParams(dp(28), dp(28)).apply { rightMargin = dp(14) })
            line.addView(TextView(this).apply {
                text = label
                textSize = 15f
            })
            line.setOnClickListener {
                pickColor(label, getter()) { c ->
                    prefs.startCustomFromCurrent()
                    setter(c)
                    refresh()
                    refreshSwatches()
                }
            }
            col.addView(line, LinearLayout.LayoutParams(MATCH, WRAP))
        }

        row("Latar", { prefs.theme.background }, { prefs.customBg = it })
        row("Tombol", { prefs.theme.key }, { prefs.customKey = it })
        row("Tombol khusus (shift, hapus, dll)", { prefs.theme.keySpecial }, { prefs.customSpecial = it })
        row("Tombol saat ditekan", { prefs.theme.keyPressed }, { prefs.customPressed = it })
        row("Aksen (enter, shift aktif, tab)", { prefs.theme.accent }, { prefs.customAccent = it })
        row("Teks dan ikon", { prefs.theme.text }, { prefs.customText = it })

        button("Atur ulang warna kustom") {
            prefs.resetCustom()
            refresh()
            refreshSwatches()
        }

        refresh()
        refreshEditor = ::refresh
    }

    /** Dialog pemilih warna sederhana: tiga slider HSV + kolom hex. */
    private fun pickColor(title: String, initial: Int, onPicked: (Int) -> Unit) {
        val hsv = FloatArray(3)
        Color.colorToHSV(initial, hsv)
        var changed = false
        var updating = false

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
        val swatch = View(this).apply { setBackgroundColor(initial) }
        box.addView(swatch, LinearLayout.LayoutParams(MATCH, dp(48)))

        val hex = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            filters = arrayOf(InputFilter.LengthFilter(7))
            setSingleLine()
            setText(String.format("#%06X", 0xFFFFFF and initial))
        }

        fun slider(label: String, max: Int, value: Int): SeekBar {
            box.addView(TextView(this).apply {
                text = label
                textSize = 13f
                setPadding(0, dp(10), 0, 0)
            })
            val s = SeekBar(this).apply {
                this.max = max
                progress = value
            }
            box.addView(s, LinearLayout.LayoutParams(MATCH, WRAP))
            return s
        }

        val hSeek = slider("Warna", 360, hsv[0].toInt())
        val sSeek = slider("Kejenuhan", 100, (hsv[1] * 100).toInt())
        val vSeek = slider("Kecerahan", 100, (hsv[2] * 100).toInt())
        box.addView(hex, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })

        fun syncSwatch(writeHex: Boolean) {
            updating = true
            val c = Color.HSVToColor(hsv)
            swatch.setBackgroundColor(c)
            if (writeHex) hex.setText(String.format("#%06X", 0xFFFFFF and c))
            updating = false
        }

        val seekListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                if (!fromUser) return
                changed = true
                hsv[0] = hSeek.progress.toFloat()
                hsv[1] = sSeek.progress / 100f
                hsv[2] = vSeek.progress / 100f
                syncSwatch(true)
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        }
        hSeek.setOnSeekBarChangeListener(seekListener)
        sSeek.setOnSeekBarChangeListener(seekListener)
        vSeek.setOnSeekBarChangeListener(seekListener)

        hex.doAfterTextChanged { text ->
            if (updating) return@doAfterTextChanged
            val s = text?.toString()?.trim().orEmpty()
            if (Regex("#?[0-9a-fA-F]{6}").matches(s)) {
                changed = true
                val c = Color.parseColor(if (s.startsWith("#")) s else "#$s")
                Color.colorToHSV(c, hsv)
                hSeek.progress = hsv[0].toInt()
                sSeek.progress = (hsv[1] * 100).toInt()
                vSeek.progress = (hsv[2] * 100).toInt()
                syncSwatch(false)
            }
        }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(box)
            .setPositiveButton("Pakai") { _, _ ->
                onPicked(if (changed) Color.HSVToColor(hsv) else initial)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    // ------------------------------------------------------- background image

    private fun pickImage() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        startActivityForResult(i, pickImageCode)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickImageCode && resultCode == RESULT_OK) {
            data?.data?.let { saveBackground(it) }
        }
    }

    private fun saveBackground(uri: Uri) {
        Thread {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2

                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: throw IllegalStateException("decode gagal")

                val orientation = contentResolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL,
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
                val degrees = when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
                val bmp = if (degrees != 0f) {
                    Bitmap.createBitmap(
                        decoded, 0, 0, decoded.width, decoded.height,
                        Matrix().apply { postRotate(degrees) }, true,
                    )
                } else {
                    decoded
                }

                Prefs.backgroundFile(this).outputStream().use {
                    bmp.compress(Bitmap.CompressFormat.JPEG, 90, it)
                }
                runOnUiThread { toast("Gambar latar disimpan") }
            } catch (e: Exception) {
                runOnUiThread { toast("Gagal memuat gambar") }
            }
        }.start()
    }
}

/** Pratinjau kecil keyboard dengan warna tema yang sedang diedit. */
private class ThemePreview(context: Context) : View(context) {

    var theme: KeyTheme = Themes.all.first()
        set(value) {
            field = value
            invalidate()
        }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        p.color = theme.background
        c.drawRoundRect(0f, 0f, w, h, dpF(14f), dpF(14f), p)

        val pad = dpF(8f)
        val gap = dpF(5f)
        val n = 6
        val rowH = (h - 2 * pad - gap) / 2f
        val kw = (w - 2 * pad - gap * (n - 1)) / n
        val letters = arrayOf("QWERTY", "ASDF")
        for (r in 0..1) {
            for (i in 0 until n) {
                val x = pad + i * (kw + gap)
                val y = pad + r * (rowH + gap)
                val accentKey = r == 1 && i == 5
                val specialKey = r == 1 && i == 0
                p.color = when {
                    accentKey -> theme.accent
                    specialKey -> theme.keySpecial
                    r == 0 && i == 0 -> theme.keyPressed
                    else -> theme.key
                }
                c.drawRoundRect(x, y, x + kw, y + rowH, dpF(8f), dpF(8f), p)

                val cx = x + kw / 2f
                val cy = y + rowH / 2f
                when {
                    accentKey -> Icons.draw(c, Icon.ENTER, cx, cy, dpF(18f), theme.onAccent)
                    specialKey -> Icons.draw(c, Icon.SHIFT, cx, cy, dpF(18f), theme.text)
                    r == 1 && i == 4 -> Icons.draw(c, Icon.BACKSPACE, cx, cy, dpF(18f), theme.text)
                    else -> {
                        val ch = letters[r].getOrNull(if (r == 0) i else i - 1)
                        if (ch != null) {
                            p.color = theme.text
                            p.textSize = context.spF(15f)
                            val fm = p.fontMetrics
                            c.drawText(ch.toString(), cx, cy - (fm.ascent + fm.descent) / 2f, p)
                        }
                    }
                }
            }
        }
    }
}
