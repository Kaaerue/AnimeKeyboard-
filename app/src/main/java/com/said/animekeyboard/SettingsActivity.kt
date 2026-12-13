package com.said.animekeyboard

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.drawable.GradientDrawable
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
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

    private val pickImageCode = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(32))
        }
        setContentView(ScrollView(this).apply { addView(col) })

        title("Anime Keyboard ✧")
        body("Keyboard bertema anime dengan kaomoji, mode hiragana/katakana, riwayat clipboard, dan gaya teks.")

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

        section("Tombol")
        switchRow("Getar saat mengetik", prefs.haptic) { prefs.haptic = it }
        switchRow("Suara tombol", prefs.sound) { prefs.sound = it }
        switchRow("Baris angka di atas", prefs.numberRow) { prefs.numberRow = it }
        switchRow("Efek pop saat tombol ditekan", prefs.popEffect) { prefs.popEffect = it }
        seekRow("Tinggi tombol", 40, 64, prefs.keyHeight, " dp") { prefs.keyHeight = it }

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
            "Riwayat clipboard hanya disimpan di memori dan hilang kalau keyboard dihentikan. " +
                "Teks yang ditandai sensitif oleh aplikasi lain (mis. password manager) tidak disimpan.\n\n" +
                "Tab Gaya mengubah teks yang diseleksi, atau satu baris sebelum kursor.",
        )
    }

    // ------------------------------------------------------------- UI helpers

    private fun title(text: String) {
        col.addView(
            TextView(this).apply {
                this.text = text
                textSize = 26f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            },
        )
    }

    private fun section(text: String) {
        col.addView(
            TextView(this).apply {
                this.text = text
                textSize = 16f
                setTextColor(0xFFFF6FA0.toInt())
                setTypeface(typeface, android.graphics.Typeface.BOLD)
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

    private fun buildThemePicker() {
        val flow = FlowLayout(this).apply {
            hGap = dp(8)
            vGap = dp(8)
        }
        val swatches = ArrayList<Pair<TextView, KeyTheme>>()

        fun refresh() {
            for ((tv, t) in swatches) {
                val selected = t.id == prefs.themeId
                tv.text = (if (selected) "✓ " else "") + t.name
                tv.setTextColor(t.text)
                tv.background = GradientDrawable().apply {
                    cornerRadius = dpF(12f)
                    setColor(t.background)
                    setStroke(dp(if (selected) 3 else 1), if (selected) t.accent else t.hint)
                }
            }
        }

        for (t in Themes.all) {
            val tv = TextView(this).apply {
                textSize = 14f
                setPadding(dp(14), dp(10), dp(14), dp(10))
                setOnClickListener {
                    prefs.themeId = t.id
                    refresh()
                }
            }
            swatches.add(tv to t)
            flow.addView(tv)
        }
        refresh()
        col.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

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
