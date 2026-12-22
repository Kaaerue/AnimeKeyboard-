package com.said.animekeyboard

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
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
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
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
    private lateinit var target: LinearLayout
    private lateinit var previewSounds: KeySounds
    private val handler = Handler(Looper.getMainLooper())

    private val pickImageCode = 1001
    private val exportCode = 1002
    private val importCode = 1003
    private val pickSoundCode = 1004

    // palet layar pengaturan (terang atau gelap, mengikuti HP)
    private var dark = false
    private var accent = 0xFF5865F2.toInt()
    private var bgColor = 0xFFF5F6F8.toInt()
    private var card = Color.WHITE
    private var ink = 0xFF1F2430.toInt()
    private var sub = 0xFF747B8C.toInt()
    private var hair = 0xFFE6E8EE.toInt()
    private var soft = 0xFFE8EBFF.toInt()
    private var trackOff = 0xFFD3D6DE.toInt()

    // halaman per tab dan navigasi bawah
    private val pages = ArrayList<ScrollView>()
    private class Tab(val pill: FrameLayout, val icon: IconView, val label: TextView)
    private val tabs = ArrayList<Tab>()

    private class Found(val title: String, val text: String, val page: Int, val view: View)
    private val found = ArrayList<Found>()

    private fun reg(view: View, title: String, extra: String?) {
        found.add(Found(title, (title + " " + (extra ?: "")).lowercase(), pages.size - 1, view))
    }
    private var currentTab = 0
    private val tabSpecs = listOf(
        Icon.HOME to "Beranda", Icon.PALETTE to "Tema", Icon.KEYBOARD to "Keyboard",
        Icon.TEXT to "Teks", Icon.MORE to "Lainnya",
    )

    private var refreshSwatches: () -> Unit = {}
    private var refreshEditor: () -> Unit = {}
    private var refreshPreview: () -> Unit = {}
    private val setupRefresh = ArrayList<() -> Unit>()
    private var dictSummary: TextView? = null
    private var shortcutHolder: LinearLayout? = null

    // pilihan ikon launcher: id, nama, nama alias di manifest
    private val launcherIcons = listOf(
        Triple("sakura", "Sakura", "IconSakura"),
        Triple("night", "Malam", "IconNight"),
        Triple("mono", "Mono", "IconMono"),
        Triple("indigo", "Indigo", "IconIndigo"),
    )

    private fun initPalette() {
        dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        if (!dark) return
        accent = 0xFF7C87F5.toInt()
        bgColor = 0xFF12141A.toInt()
        card = 0xFF1B1E27.toInt()
        ink = 0xFFECEEF5.toInt()
        sub = 0xFF9AA1B4.toInt()
        hair = 0xFF2A2E3A.toInt()
        soft = 0xFF2B3160.toInt()
        trackOff = 0xFF3A3F4E.toInt()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        previewSounds = KeySounds(this)
        initPalette()
        window.navigationBarColor = card

        startPage() // Beranda
        buildHero()
        buildSearch()

        section("Pasang keyboard", Icon.DONE)
        buildSetup()

        section("Coba keyboard", Icon.KEYBOARD)
        val tryBox = EditText(this).apply {
            hint = "Ketuk di sini untuk mencoba mengetik"
            setHintTextColor(sub)
            setTextColor(ink)
            textSize = 15f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(bgColor, 14f, hair)
        }
        target.addView(tryBox, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10); bottomMargin = dp(4) })
        note("Kalau yang muncul bukan Anime Keyboard, selesaikan dulu langkah pasang di atas.")

        startPage() // Tema
        section("Tema", Icon.PALETTE)
        buildThemeCard()

        section("Bentuk dan efek tombol", Icon.SPARKLE)
        chipGroupRow(
            "Bentuk tombol",
            listOf("rounded" to "Membulat", "square" to "Kotak", "pill" to "Kapsul", "flat" to "Datar"),
            prefs.keyShape,
        ) {
            prefs.keyShape = it
            refreshPreview()
        }
        switchRow("Garis tepi tombol", "Bingkai tipis di sekeliling setiap tombol", prefs.keyBorder) {
            prefs.keyBorder = it
            refreshPreview()
        }
        seekRow("Jarak antar tombol", 0, 6, prefs.keyGap, " dp") {
            prefs.keyGap = it
            refreshPreview()
        }
        seekRow("Opasitas tombol", 0, 100, prefs.keyAlpha, " %") {
            prefs.keyAlpha = it
            refreshPreview()
        }
        note("Bentuk datar atau opasitas rendah cocok dipakai bersama gambar latar anime supaya gambarnya lebih terlihat.")
        chipGroupRow(
            "Efek partikel ketik",
            listOf(
                "auto" to "Sesuai tema", "off" to "Mati", "sakura" to "Sakura",
                "star" to "Bintang", "spark" to "Percikan", "ripple" to "Riak",
                "snow" to "Salju", "leaf" to "Daun",
            ),
            prefs.particleStyle,
        ) { prefs.particleStyle = it }
        note("Animasi ringan saat tombol ditekan dan berhenti otomatis begitu efek menghilang.")

        section("Ikon aplikasi", Icon.EMOJI)
        chipGroupRow(
            "Ikon di layar utama",
            launcherIcons.map { it.first to it.second },
            currentLauncherIcon(),
        ) { setLauncherIcon(it) }

        section("Gambar latar", Icon.EXPAND)
        note("Pakai gambar sendiri, misalnya wallpaper anime favoritmu. Gambar disimpan di dalam aplikasi.")
        val bgButtons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bgButtons.addView(
            pill("Pilih gambar", true) { pickImage() },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(6) },
        )
        bgButtons.addView(
            pill("Hapus", false) {
                Prefs.backgroundFile(this).delete()
                toast("Gambar latar dihapus")
            },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(6) },
        )
        target.addView(bgButtons, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        seekRow("Gelapkan latar", 0, 80, prefs.bgDim, " %") { prefs.bgDim = it }

        startPage() // Keyboard
        section("Toolbar di atas keyboard", Icon.GEAR)
        note("Pilih tombol yang mau ditampilkan supaya tidak terlalu ramai. Pil bahasa dan gerigi selalu ada. Tahan pil A / あ / ア untuk mengubah teks hiragana ⇄ katakana.")
        val toolNames = listOf(
            "emoji" to "Emoji",
            "kaomoji" to "Kaomoji",
            "phrases" to "Frasa",
            "clipboard" to "Klip dan alat edit",
            "style" to "Gaya teks",
            "onehand" to "Mode satu tangan",
            "private" to "Mode privat",
        )
        for ((key, name) in toolNames) {
            switchRow("Tampilkan $name", null, key !in prefs.toolbarHidden) { on ->
                prefs.toolbarHidden = if (on) prefs.toolbarHidden - key else prefs.toolbarHidden + key
            }
        }
        switchRow(
            "Tampilkan tombol ganti keyboard",
            "Ikon bola dunia di sebelah gerigi. Ketuk untuk membuka pilihan keyboard",
            prefs.switchButton,
        ) { prefs.switchButton = it }
        note("Tombol aksi cepat di toolbar. Maksimal 4 tombol, sisanya diabaikan.")
        val actionNames = listOf(
            "selectall" to "Pilih semua", "copy" to "Salin", "cut" to "Potong",
            "paste" to "Tempel", "delword" to "Hapus kata", "kanaswap" to "Ubah あ⇄ア",
        )
        for ((key, name) in actionNames) {
            switchRow("Tombol $name", null, key in prefs.customTools) { on ->
                prefs.customTools = if (on) prefs.customTools + key else prefs.customTools - key
            }
        }
        note("Teks cepat: satu per baris (maksimal 3), misalnya kaomoji atau salam. Ketuk tombolnya untuk menempel teks itu.")
        val quickTexts = EditText(this).apply {
            setText(prefs.customToolTexts)
            hint = "contoh: (｡•̀ᴗ-)✧"
            setHintTextColor(sub)
            setTextColor(ink)
            textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(bgColor, 14f, hair)
            doAfterTextChanged { prefs.customToolTexts = it?.toString().orEmpty() }
        }
        target.addView(quickTexts, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8); bottomMargin = dp(8) })
        seekRow("Tinggi panel emoji dan klip", 60, 100, prefs.panelHeight, " %") { prefs.panelHeight = it }
        note("Makin kecil, makin sedikit layar yang tertutup saat panel emoji dibuka. Isinya tetap bisa digulir.")

        section("Tombol dan suara", Icon.SPACE)
        switchRow("Getar saat mengetik", null, prefs.haptic) { prefs.haptic = it }
        switchRow("Baris angka di atas", "Tampilkan 1 sampai 0 di atas huruf", prefs.numberRow) { prefs.numberRow = it }
        switchRow("Efek pop", "Huruf membesar sebentar saat ditekan", prefs.popEffect) { prefs.popEffect = it }
        seekRow("Tinggi tombol", 40, 64, prefs.keyHeight, " dp") { prefs.keyHeight = it }
        seekRow("Ukuran huruf tombol", 80, 130, prefs.keyTextScale, " %") { prefs.keyTextScale = it }
        switchRow("Baris angka saat horizontal", "Mati secara bawaan supaya layar tidak sempit", prefs.landNumberRow) { prefs.landNumberRow = it }
        seekRow("Tinggi tombol saat horizontal", 28, 56, prefs.landKeyHeight, " dp") { prefs.landKeyHeight = it }
        seekRow("Lebar keyboard saat horizontal", 50, 100, prefs.landWidth, " %") { prefs.landWidth = it }
        chipGroupRow(
            "Mode satu tangan",
            listOf("off" to "Mati", "left" to "Keyboard di kiri", "right" to "Keyboard di kanan"),
            prefs.oneHand,
        ) {
            prefs.oneHand = it
            if (it != "off") prefs.oneHandLast = it
        }
        chipGroupRow(
            "Baris terminal (Esc, Tab, Ctrl, panah)",
            listOf("auto" to "Otomatis", "on" to "Selalu", "off" to "Mati"),
            prefs.terminalMode,
        ) { prefs.terminalMode = it }
        note(
            "Otomatis aktif di Termux, ConnectBot, JuiceSSH, Termius, dan beberapa terminal lain. " +
                "Ketuk Ctrl atau Alt sekali untuk satu tombol berikutnya, ketuk dua kali cepat untuk mengunci.",
        )
        switchRow(
            "Tahan spasi untuk ganti keyboard",
            "Tahan spasi sebentar tanpa menggeser untuk membuka pilihan keyboard",
            prefs.switchHold,
        ) { prefs.switchHold = it }
        switchRow(
            "Spasi dua kali jadi titik",
            "Ketuk spasi dua kali cepat setelah kata untuk mengakhiri kalimat. Huruf berikutnya otomatis kapital",
            prefs.doubleSpacePeriod,
        ) { prefs.doubleSpacePeriod = it }

        chipGroupRow("Jenis suara", KeySounds.packs, prefs.soundPack) { id ->
            prefs.soundPack = id
            previewSounds.configure(id, prefs.soundVolume)
            if (id == "custom" && !KeySounds.customFile(this).exists()) {
                pickSound()
            } else {
                handler.postDelayed({ previewSounds.play(KeySounds.Kind.NORMAL) }, 450)
            }
        }
        target.addView(
            pill("Pilih file suara", false) { pickSound() },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) },
        )
        note("Untuk \"File sendiri\": MP3, OGG, atau WAV pendek (di bawah 1 detik, maksimal 1 MB).")
        seekRow("Volume", 10, 100, prefs.soundVolume, " %") {
            prefs.soundVolume = it
            previewSounds.configure(prefs.soundPack, it)
        }

        startPage() // Teks
        section("Saran kata dan kamus", Icon.SEARCH)
        switchRow("Tampilkan saran kata", "Muncul di atas keyboard saat mengetik", prefs.suggestOn) { prefs.suggestOn = it }
        chipGroupRow(
            "Bahasa saran",
            listOf("both" to "Inggris + Indonesia", "en" to "Inggris", "id" to "Indonesia"),
            prefs.suggestLang,
        ) { prefs.suggestLang = it }
        switchRow(
            "Koreksi otomatis",
            "Diperbaiki saat spasi. Backspace langsung membatalkan",
            prefs.autocorrect,
        ) { prefs.autocorrect = it }
        switchRow(
            "Perluas singkatan chat",
            "yg jadi yang, dgn jadi dengan, tdk jadi tidak, dan sejenisnya saat spasi. Backspace langsung membatalkan",
            prefs.expandAbbrev,
        ) { prefs.expandAbbrev = it }

        switchRow(
            "Belajar dari ketikanmu",
            "Kata yang sering kamu ketik, misalnya nama atau slang, ikut muncul di saran. Disimpan di perangkat saja",
            prefs.learnWords,
        ) { prefs.learnWords = it }
        switchRow(
            "Prediksi kata berikutnya",
            "Setelah spasi, muncul kata yang biasa kamu ketik sesudah kata itu, misalnya \"terima\" lalu \"kasih\". Butuh belajar dari ketikanmu, dan disimpan di perangkat saja",
            prefs.predictNext,
        ) { prefs.predictNext = it }
        val dictRow = linkRow("Kata tersimpan", "") { showWords() }
        dictSummary = dictRow
        refreshDict()
        target.addView(
            pill("Hapus semua kata", false) {
                AlertDialog.Builder(this)
                    .setTitle("Hapus semua kata?")
                    .setMessage("Kamus pribadi dan riwayat pasangan kata untuk prediksi dikosongkan. Saran dari kamus bawaan tidak terpengaruh.")
                    .setPositiveButton("Hapus") { _, _ ->
                        UserDict(this).clear()
                        NextWords(this).clear()
                        refreshDict()
                        toast("Kamus pribadi dikosongkan")
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6); bottomMargin = dp(6) },
        )

        section("Teks pintas", Icon.GO)
        note("Ketik pemicu lalu spasi, teks langsung diganti. Pemicu diawali titik koma, misalnya ;nim. Backspace tepat setelahnya membatalkan.")
        switchRow(
            "Pemicu tanggal dan jam bawaan",
            ";tgl, ;jam, ;hari, dan ;waktu. Teks pintasmu dengan pemicu sama diutamakan",
            prefs.builtinShortcuts,
        ) { prefs.builtinShortcuts = it }
        val shortcutBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        target.addView(shortcutBox, LinearLayout.LayoutParams(MATCH, WRAP))
        shortcutHolder = shortcutBox
        renderShortcuts()
        buildShortcutForm()

        section("Frasa kustom", Icon.CHAT)
        note("Satu frasa per baris. Muncul di tab Frasa pada keyboard.")
        val phrases = EditText(this).apply {
            setText(prefs.customPhrases)
            hint = "contoh: Otsukaresama desu!"
            setHintTextColor(sub)
            setTextColor(ink)
            textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(bgColor, 14f, hair)
            doAfterTextChanged { prefs.customPhrases = it?.toString().orEmpty() }
        }
        target.addView(phrases, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8); bottomMargin = dp(8) })

        section("Kaomoji sendiri", Icon.KAOMOJI)
        note("Satu kaomoji per baris. Muncul di tab Kaomoji pada keyboard, tepat di bawah Favorit.")
        val kaomoji = EditText(this).apply {
            setText(prefs.customKaomoji)
            hint = "contoh: (｡•̀ᴗ-)✧"
            setHintTextColor(sub)
            setTextColor(ink)
            textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(bgColor, 14f, hair)
            doAfterTextChanged { prefs.customKaomoji = it?.toString().orEmpty() }
        }
        target.addView(kaomoji, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8); bottomMargin = dp(8) })

        startPage() // Lainnya
        section("Cadangan", Icon.CLIPBOARD)
        note(
            "Simpan tema, frasa, kaomoji, kata pribadi, teks pintas, dan item yang disematkan ke satu file, " +
                "supaya mudah dipulihkan setelah ganti HP atau pasang ulang. File berisi teks-teks itu, jadi simpan di tempat yang aman.",
        )
        val backupButtons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        backupButtons.addView(
            pill("Simpan cadangan", true) { exportBackup() },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(6) },
        )
        backupButtons.addView(
            pill("Pulihkan", false) { importBackup() },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(6) },
        )
        target.addView(backupButtons, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8); bottomMargin = dp(8) })

        section("Tips", Icon.SPARKLE, collapsible = true)
        tip("Geser di spasi", "Pindahkan kursor ke kiri atau kanan.")
        tip("Geser kiri di tombol hapus", "Hapus satu kata setiap geseran.")
        tip("Tekan lama huruf baris atas", "Mengetik angka, kalau baris angka dimatikan.")
        tip("Backspace setelah koreksi", "Membatalkan koreksi otomatis.")
        tip("Tab Gaya", "Mengubah teks yang diseleksi, atau satu baris sebelum kursor.")
        tip("Alat edit di tab Klip", "Pilih semua, salin, potong, dan tempel tanpa menekan lama layar.")
        tip("Mode privat (ikon gembok)", "Mematikan saran kata, belajar kata, dan riwayat clipboard sampai dimatikan lagi.")
        tip("Teks pintas", "Ketik ;pemicu lalu spasi untuk menempelkan teks panjang.")
        tip("Ikon pin di tab Klip", "Menyematkan teks yang sering dipakai supaya tidak hilang.")

        section("Privasi", Icon.LOCK, collapsible = true)
        note(
            "Tidak ada izin internet, jadi tidak ada data yang keluar dari perangkat.\n\n" +
                "Riwayat clipboard hanya di memori. Hanya item yang kamu sematkan yang disimpan di perangkat, " +
                "sampai kamu melepasnya. Teks yang ditandai sensitif oleh aplikasi lain tidak ditangkap.\n\n" +
                "Kamus pribadi disimpan lokal, tidak aktif di kolom password, email, URL, dan terminal, " +
                "dan bisa dihapus kapan saja dari sini.",
        )

        section("Tentang", Icon.SPARKLE)
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            null
        }
        note("Anime Keyboard" + if (!version.isNullOrEmpty()) " versi $version" else "")
        linkRow("Kode sumber", "github.com/Kaaerue/AnimeKeyboard-") {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Kaaerue/AnimeKeyboard-")))
            } catch (e: Exception) {
                toast("Tidak ada aplikasi untuk membuka tautan")
            }
        }
        linkRow("Atur ulang semua pengaturan", "Kembali ke pengaturan awal") {
            AlertDialog.Builder(this)
                .setTitle("Atur ulang semua pengaturan?")
                .setMessage(
                    "Pengaturan, tema buatanmu, frasa, teks pintas, dan item yang disematkan dihapus. " +
                        "Kata pribadi tidak ikut terhapus. Simpan cadangan dulu kalau perlu.",
                )
                .setPositiveButton("Atur ulang") { _, _ ->
                    getSharedPreferences("anime_kb", MODE_PRIVATE).edit().clear().commit()
                    recreate()
                }
                .setNegativeButton("Batal", null)
                .show()
        }

        buildTabs(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        for (r in setupRefresh) r()
        refreshDict()
        refreshSwatches()
        refreshEditor()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        previewSounds.release()
        super.onDestroy()
    }

    // ------------------------------------------------------------ gaya dasar

    private fun rounded(color: Int, radiusDp: Float, stroke: Int? = null, strokeDp: Int = 1): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = dpF(radiusDp)
            setColor(color)
            if (stroke != null) setStroke(dp(strokeDp), stroke)
        }

    private fun ripple(base: Drawable): Drawable =
        RippleDrawable(ColorStateList.valueOf(0x305865F2), base, null)

    private fun label(text: String, sizeSp: Float, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            this.text = text
            textSize = sizeSp
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun states(on: Int, off: Int) = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
        intArrayOf(on, off),
    )

    // --------------------------------------------------------------- kerangka

    /** Mulai halaman (tab) baru: bagian berikutnya masuk ke halaman ini. */
    private fun startPage() {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(28))
        }
        val sv = ScrollView(this).apply {
            setBackgroundColor(bgColor)
            isVerticalScrollBarEnabled = false
            visibility = View.GONE
            addView(c)
        }
        pages.add(sv)
        col = c
        target = c
    }

    private fun buildTabs(saved: Bundle?) {
        val content = FrameLayout(this)
        for (p in pages) content.addView(p, FrameLayout.LayoutParams(MATCH, MATCH))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(card)
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }
        tabSpecs.forEachIndexed { i, (icon, name) ->
            val iv = IconView(this, icon).apply { iconSizeDp = 22f }
            val pill = FrameLayout(this)
            pill.addView(iv, FrameLayout.LayoutParams(dp(56), dp(30), Gravity.CENTER))
            val lbl = label(name, 11f, sub, true).apply { gravity = Gravity.CENTER }
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(4), 0, dp(2))
                background = ripple(rounded(card, 14f))
                setOnClickListener { selectTab(i) }
            }
            item.addView(pill, LinearLayout.LayoutParams(dp(56), dp(30)))
            item.addView(lbl, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(2) })
            bar.addView(item, LinearLayout.LayoutParams(0, WRAP, 1f))
            tabs.add(Tab(pill, iv, lbl))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgColor)
        }
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))
        root.addView(View(this).apply { setBackgroundColor(hair) }, LinearLayout.LayoutParams(MATCH, 1))
        root.addView(bar, LinearLayout.LayoutParams(MATCH, WRAP))
        AppFont.apply(root)
        setContentView(root)

        val start = (saved?.getInt("tab", 0) ?: 0).coerceIn(0, pages.size - 1)
        selectTab(start)
        // kembalikan posisi gulir halaman yang sedang dibuka (mis. setelah recreate)
        val y = saved?.getIntArray("scroll")?.getOrNull(start) ?: 0
        if (y > 0) {
            val page = pages[start]
            page.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    page.viewTreeObserver.removeOnPreDrawListener(this)
                    page.scrollTo(0, y)
                    return true
                }
            })
        }
    }

    private fun selectTab(i: Int) {
        currentTab = i
        pages.forEachIndexed { idx, p -> p.visibility = if (idx == i) View.VISIBLE else View.GONE }
        tabs.forEachIndexed { idx, t ->
            val on = idx == i
            t.pill.background = if (on) rounded(soft, 15f) else null
            t.icon.tint = if (on) accent else sub
            t.label.setTextColor(if (on) accent else sub)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", currentTab)
        outState.putIntArray("scroll", IntArray(pages.size) { pages[it].scrollY })
    }

    // ---------------------------------------------------------------- cari

    private fun buildSearch() {
        val results = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(card, 18f, hair)
            setPadding(dp(14), dp(4), dp(14), dp(4))
            visibility = View.GONE
        }
        val box = EditText(this).apply {
            hint = "Cari pengaturan (getar, suara, tema...)"
            setHintTextColor(sub)
            setTextColor(ink)
            textSize = 15f
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = rounded(card, 16f, hair)
        }
        target.addView(box, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(14) })
        target.addView(results, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        val home = col
        val resultsAt = home.indexOfChild(results)

        fun visibleEntry(v: View): Boolean {
            val chain = generateSequence<View>(v) { it.parent as? View }.takeWhile { it !== home.parent }
            for (node in chain) {
                if (node.visibility == View.GONE && node.tag !is View) return false
            }
            return true
        }

        fun jump(f: Found) {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(box.windowToken, 0)
            box.clearFocus()
            box.setText("")
            val chain = generateSequence<View>(f.view) { it.parent as? View }.toList()
            for (node in chain) {
                val t = node.tag
                if (node.visibility == View.GONE && t is View) t.performClick()
            }
            selectTab(f.page)
            val page = pages[f.page]
            val doScroll = {
                var y = 0
                var v: View = f.view
                while (v !== page.getChildAt(0)) {
                    y += v.top
                    v = v.parent as View
                }
                page.smoothScrollTo(0, (y - dp(24)).coerceAtLeast(0))
                f.view.alpha = 0.25f
                f.view.animate().alpha(1f).setDuration(900).start()
            }
            page.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    page.viewTreeObserver.removeOnPreDrawListener(this)
                    page.post { doScroll() }
                    return true
                }
            })
            page.invalidate()
        }

        box.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(e: android.text.Editable?) {
                val q = e.toString().trim().lowercase()
                val on = q.isNotEmpty()
                for (i in resultsAt + 1 until home.childCount) {
                    home.getChildAt(i).visibility = if (on) View.GONE else View.VISIBLE
                }
                results.visibility = if (on) View.VISIBLE else View.GONE
                results.removeAllViews()
                if (!on) return
                val words = q.split(" ").filter { it.isNotEmpty() }
                val hits = found.filter { f -> words.all { f.text.contains(it) } && visibleEntry(f.view) }
                    .sortedBy { if (words.all { w -> f0(it, w) }) 0 else 1 }
                    .take(8)
                if (hits.isEmpty()) {
                    results.addView(label("Tidak ada yang cocok.", 14f, sub, false).apply { setPadding(0, dp(12), 0, dp(12)) })
                }
                for (f in hits) {
                    val row = LinearLayout(this@SettingsActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, dp(12), 0, dp(12))
                        background = ripple(transparent())
                        setOnClickListener { jump(f) }
                    }
                    row.addView(label(f.title, 15f, ink, true), LinearLayout.LayoutParams(0, WRAP, 1f))
                    row.addView(label(tabSpecs[f.page].second + "  ›", 12f, accent, true))
                    if (results.childCount > 0) {
                        results.addView(View(this@SettingsActivity).apply { setBackgroundColor(hair) }, LinearLayout.LayoutParams(MATCH, dp(1)))
                    }
                    results.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
                    AppFont.apply(row)
                }
            }
        })
    }

    private fun f0(f: Found, w: String) = f.title.lowercase().contains(w)

    private fun buildHero() {
        val box = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF4F5BD5.toInt(), 0xFF6B6FF0.toInt(), 0xFF8E7CF3.toInt()),
            ).apply { cornerRadius = dpF(26f) }
            clipToOutline = true
            setPadding(dp(22), dp(24), dp(22), dp(22))
        }
        box.addView(HeroDecor(this), FrameLayout.LayoutParams(MATCH, MATCH))

        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(label("Anime Keyboard", 28f, Color.WHITE, true))
        texts.addView(
            label("Emoji, kaomoji, mode ひらがな, saran kata, dan tema buatanmu sendiri.", 14f, withAlpha(Color.WHITE, 230), false)
                .apply { setPadding(0, dp(6), dp(48), 0) },
        )

        // status keyboard dan versi, sebaris
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val status = label("", 12f, Color.WHITE, true).apply {
            setPadding(dp(12), dp(5), dp(12), dp(5))
            background = rounded(withAlpha(Color.WHITE, 60), 12f)
        }
        chips.addView(status)
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            null
        }
        if (!version.isNullOrEmpty()) {
            chips.addView(
                label("Versi $version", 12f, Color.WHITE, true).apply {
                    setPadding(dp(12), dp(5), dp(12), dp(5))
                    background = rounded(withAlpha(Color.WHITE, 36), 12f)
                },
                LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(8) },
            )
        }
        texts.addView(chips, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(16) })
        setupRefresh.add {
            status.text = when {
                isKeyboardSelected() -> "●  Sedang dipakai"
                isKeyboardEnabled() -> "●  Aktif, belum dipilih"
                else -> "●  Belum diaktifkan"
            }
        }

        box.addView(texts, FrameLayout.LayoutParams(MATCH, WRAP))
        box.addView(
            IconView(this, Icon.SPARKLE).apply {
                tint = withAlpha(Color.WHITE, 235)
                iconSizeDp = 34f
            },
            FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.END),
        )
        col.addView(box, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    /** Judul kelompok (ikon dan nama) di atas kartu, lalu kartu baru jadi tempat baris berikutnya. */
    private fun section(
        title: String,
        icon: Icon? = null,
        collapsible: Boolean = false,
    ) {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), if (col.childCount == 0) dp(8) else dp(26), dp(6), dp(10))
        }
        if (icon != null) {
            val badge = FrameLayout(this).apply { background = rounded(soft, 10f) }
            badge.addView(
                IconView(this, icon).apply {
                    tint = accent
                    iconSizeDp = 16f
                },
                FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER),
            )
            header.addView(badge, LinearLayout.LayoutParams(dp(30), dp(30)).apply { rightMargin = dp(10) })
        }
        header.addView(label(title, 16f, ink, true), LinearLayout.LayoutParams(0, WRAP, 1f))

        col.addView(header, LinearLayout.LayoutParams(MATCH, WRAP))
        reg(header, title, null)
        val cardView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(card, 22f, hair)
            elevation = dpF(if (dark) 0f else 1.5f)
            setPadding(dp(18), dp(6), dp(18), dp(6))
        }
        col.addView(cardView, LinearLayout.LayoutParams(MATCH, WRAP))
        target = cardView
        if (collapsible) {
            // kartu dilipat dulu; ketuk judulnya untuk membuka
            cardView.visibility = View.GONE
            cardView.tag = header
            val toggle = label("+", 22f, accent, true)
            header.addView(toggle)
            header.setOnClickListener {
                val open = cardView.visibility != View.VISIBLE
                cardView.visibility = if (open) View.VISIBLE else View.GONE
                toggle.text = if (open) "\u2212" else "+"
            }
        }
    }

    private fun addRow(v: View, into: LinearLayout = target) {
        if (into.childCount > 0) {
            into.addView(
                View(this).apply { setBackgroundColor(hair) },
                LinearLayout.LayoutParams(MATCH, dp(1)),
            )
        }
        into.addView(v, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun note(text: String) {
        target.addView(
            label(text, 13f, sub, false).apply { setPadding(0, dp(10), 0, dp(4)) },
            LinearLayout.LayoutParams(MATCH, WRAP),
        )
    }

    private fun tip(title: String, desc: String) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(11), 0, dp(11))
        }
        box.addView(label(title, 14f, ink, true))
        box.addView(label(desc, 13f, sub, false).apply { setPadding(0, dp(2), 0, 0) })
        addRow(box)
    }

    private fun pill(text: String, filled: Boolean, onClick: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 14f
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(if (filled) Color.WHITE else accent)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = ripple(rounded(if (filled) accent else soft, 16f))
            setOnClickListener { onClick() }
        }

    private fun switchRow(title: String, subtitle: String?, value: Boolean, onChange: (Boolean) -> Unit) {
        val sw = Switch(this).apply {
            isChecked = value
            thumbTintList = states(Color.WHITE, Color.WHITE)
            trackTintList = states(accent, trackOff)
            setOnCheckedChangeListener { _, checked -> onChange(checked) }
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(label(title, 15f, ink, true))
        if (subtitle != null) texts.addView(label(subtitle, 12f, sub, false).apply { setPadding(0, dp(2), 0, 0) })
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(12))
            setOnClickListener { sw.toggle() }
        }
        row.addView(texts, LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(12) })
        row.addView(sw)
        addRow(row)
        reg(row, title, subtitle)
    }

    private fun seekRow(
        title: String, lo: Int, hi: Int, value: Int, suffix: String, onChange: (Int) -> Unit,
    ) {
        val valueView = label("$value$suffix", 14f, accent, true)
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(label(title, 15f, ink, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        head.addView(valueView)
        val seek = SeekBar(this).apply {
            max = hi - lo
            progress = value - lo
            progressTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
            progressBackgroundTintList = ColorStateList.valueOf(trackOff)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = p + lo
                    valueView.text = "$v$suffix"
                    if (fromUser) onChange(v)
                }

                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(8))
        }
        box.addView(head)
        box.addView(seek, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) })
        addRow(box)
        reg(box, title, null)
    }

    /** Judul + deretan pilihan (satu terpilih) berbentuk chip. */
    private fun chipGroupRow(
        title: String, options: List<Pair<String, String>>, current: String, onSelect: (String) -> Unit,
    ) {
        val flow = FlowLayout(this).apply {
            hGap = dp(8)
            vGap = dp(8)
        }
        var selected = current
        val views = ArrayList<Pair<TextView, String>>()

        fun refresh() {
            for ((tv, id) in views) {
                val on = id == selected
                tv.setTextColor(if (on) Color.WHITE else ink)
                tv.background = rounded(if (on) accent else bgColor, 16f, if (on) accent else hair)
            }
        }

        for ((id, text) in options) {
            val tv = TextView(this).apply {
                this.text = text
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
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(12))
        }
        box.addView(label(title, 15f, ink, true))
        box.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        addRow(box)
        reg(box, title, options.joinToString(" ") { it.second })
    }

    /** Baris yang bisa diketuk dengan panah di kanan. Mengembalikan TextView ringkasan di kanan. */
    private fun linkRow(title: String, summary: String, onClick: () -> Unit): TextView {
        val summaryView = label(summary, 13f, accent, true)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(14), 0, dp(14))
            background = ripple(transparent())
            setOnClickListener { onClick() }
        }
        row.addView(label(title, 15f, ink, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(summaryView)
        row.addView(label("  ›", 18f, sub, true))
        addRow(row)
        reg(row, title, summary)
        return summaryView
    }

    private fun transparent(): Drawable = ColorDrawable(Color.TRANSPARENT)

    // -------------------------------------------------------- pasang keyboard

    private fun isKeyboardEnabled(): Boolean {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        return imm.enabledInputMethodList.any { it.packageName == packageName }
    }

    private fun isKeyboardSelected(): Boolean {
        val cur = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        return cur != null && cur.startsWith("$packageName/")
    }

    private fun buildSetup() {
        fun step(
            number: Int, title: String, doneDesc: String, todoDesc: String, button: String,
            done: () -> Boolean, action: () -> Unit,
        ) {
            val badge = TextView(this).apply {
                gravity = Gravity.CENTER
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
            }
            val titleView = label(title, 15f, ink, true)
            val descView = label("", 12f, sub, false).apply { setPadding(0, dp(2), 0, 0) }
            val action1 = pill(button, true) { action() }.apply {
                setPadding(dp(14), dp(8), dp(14), dp(8))
                textSize = 13f
            }
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(titleView)
            texts.addView(descView)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(12), 0, dp(12))
            }
            row.addView(badge, LinearLayout.LayoutParams(dp(32), dp(32)).apply { rightMargin = dp(12) })
            row.addView(texts, LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(8) })
            row.addView(action1)
            addRow(row)

            setupRefresh.add {
                val ok = done()
                badge.text = if (ok) "✓" else number.toString()
                badge.setTextColor(if (ok) Color.WHITE else accent)
                badge.background = if (ok) rounded(accent, 16f) else rounded(soft, 16f)
                descView.text = if (ok) doneDesc else todoDesc
                action1.visibility = if (ok) View.GONE else View.VISIBLE
            }
        }

        step(
            1, "Aktifkan keyboard", "Anime Keyboard sudah aktif", "Nyalakan Anime Keyboard di daftar", "Buka",
            { isKeyboardEnabled() },
        ) { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }

        step(
            2, "Pilih sebagai keyboard", "Sedang dipakai", "Pilih Anime Keyboard di dialog yang muncul", "Pilih",
            { isKeyboardSelected() },
        ) { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker() }

        val tryField = EditText(this).apply {
            hint = "Coba ketik di sini"
            setHintTextColor(sub)
            setTextColor(ink)
            textSize = 15f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(bgColor, 14f, hair)
        }
        target.addView(tryField, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6); bottomMargin = dp(10) })
        for (r in setupRefresh) r()
    }

    // ------------------------------------------------------------ ikon aplikasi

    private fun aliasComponent(alias: String) = android.content.ComponentName(packageName, "com.said.animekeyboard.$alias")

    private fun currentLauncherIcon(): String {
        for ((id, _, alias) in launcherIcons) {
            val state = packageManager.getComponentEnabledSetting(aliasComponent(alias))
            if (state == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return id
        }
        return "sakura"
    }

    private fun setLauncherIcon(id: String) {
        val pm = packageManager
        for ((aliasId, _, alias) in launcherIcons) {
            val newState = if (aliasId == id) {
                android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            pm.setComponentEnabledSetting(aliasComponent(alias), newState, android.content.pm.PackageManager.DONT_KILL_APP)
        }
        toast("Ikon diganti. Launcher bisa butuh beberapa detik untuk memperbarui.")
    }

    // --------------------------------------------------------- kamus pribadi

    private fun refreshDict() {
        val n = UserDict(this).items().size
        dictSummary?.text = if (n == 0) "Kosong" else "$n kata"
    }

    private fun showWords() {
        val dict = UserDict(this)
        val items = dict.items().take(300)
        if (items.isEmpty()) {
            toast("Belum ada kata. Kata muncul di sini setelah diketik beberapa kali.")
            return
        }
        val labels = items.map { "${it.label}   ·   ${it.count}×" }.toTypedArray<CharSequence>()
        val checked = BooleanArray(items.size)
        AlertDialog.Builder(this)
            .setTitle("Kata tersimpan (${items.size})")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked -> checked[which] = isChecked }
            .setPositiveButton("Hapus terpilih") { _, _ ->
                val keys = items.filterIndexed { i, _ -> checked[i] }.map { it.key }
                if (keys.isNotEmpty()) {
                    dict.remove(keys)
                    refreshDict()
                    toast("${keys.size} kata dihapus")
                }
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    // ------------------------------------------------------------ teks pintas

    private fun renderShortcuts() {
        val box = shortcutHolder ?: return
        box.removeAllViews()
        val list = prefs.shortcuts
        if (list.isEmpty()) {
            box.addView(
                label("Belum ada teks pintas.", 13f, sub, false).apply { setPadding(0, dp(12), 0, dp(4)) },
            )
            AppFont.apply(box)
            return
        }
        for ((i, item) in list.withIndex()) {
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(label(item.first, 15f, accent, true))
            texts.addView(
                label(item.second.replace('\n', ' '), 13f, ink, false).apply {
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setPadding(0, dp(2), 0, 0)
                },
            )
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
            }
            row.addView(texts, LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(8) })
            row.addView(
                label("Hapus", 13f, sub, true).apply {
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    background = ripple(transparent())
                    setOnClickListener {
                        val now = prefs.shortcuts.toMutableList()
                        if (i < now.size) now.removeAt(i)
                        prefs.shortcuts = now
                        renderShortcuts()
                    }
                },
            )
            addRow(row, box)
        }
        AppFont.apply(box)
    }

    private fun buildShortcutForm() {
        val trigger = EditText(this).apply {
            hint = ";nim"
            setHintTextColor(sub)
            setTextColor(ink)
            textSize = 14f
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(bgColor, 14f, hair)
        }
        val text = EditText(this).apply {
            hint = "Teks yang ditempel"
            setHintTextColor(sub)
            setTextColor(ink)
            textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(bgColor, 14f, hair)
        }
        target.addView(trigger, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        target.addView(text, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        target.addView(
            pill("Tambah teks pintas", true) {
                var k = trigger.text.toString().trim().lowercase().replace(" ", "")
                val v = text.text.toString().trim()
                if (k.isNotEmpty() && !k.startsWith(";")) k = ";$k"
                val list = prefs.shortcuts
                when {
                    k.length < 2 || k.length > 20 -> toast("Pemicu 1 sampai 19 karakter setelah titik koma")
                    v.isEmpty() -> toast("Isi teks yang mau ditempel")
                    list.size >= 50 -> toast("Maksimal 50 teks pintas")
                    else -> {
                        prefs.shortcuts = list.filter { it.first != k } + (k to v)
                        trigger.setText("")
                        text.setText("")
                        renderShortcuts()
                        toast("$k ditambahkan")
                    }
                }
            },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10); bottomMargin = dp(8) },
        )
    }

    // --------------------------------------------------------------- cadangan

    private fun exportBackup() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "AnimeKeyboard-cadangan.json")
        }
        startActivityForResult(i, exportCode)
    }

    private fun importBackup() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(i, importCode)
    }

    private fun writeBackup(uri: Uri) {
        try {
            val out = contentResolver.openOutputStream(uri) ?: throw IllegalStateException("tidak bisa menulis")
            out.use { it.write(Backup.export(this).toByteArray(Charsets.UTF_8)) }
            toast("Cadangan disimpan")
        } catch (e: Exception) {
            toast("Gagal menyimpan cadangan")
        }
    }

    private fun readBackup(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            if (text != null && Backup.restore(this, text)) {
                toast("Cadangan dipulihkan")
                recreate()
            } else {
                toast("Bukan file cadangan Anime Keyboard")
            }
        } catch (e: Exception) {
            toast("Gagal membaca file")
        }
    }

    // ------------------------------------------------------------------ tema

    private fun buildThemeCard() {
        val preview = ThemePreview(this).apply {
            theme = prefs.theme
            keyShape = prefs.keyShape
            keyBorder = prefs.keyBorder
            keyGapDp = prefs.keyGap
            keyAlpha = prefs.keyAlpha
        }
        refreshPreview = {
            preview.theme = prefs.theme
            preview.keyShape = prefs.keyShape
            preview.keyBorder = prefs.keyBorder
            preview.keyGapDp = prefs.keyGap
            preview.keyAlpha = prefs.keyAlpha
        }
        target.addView(preview, LinearLayout.LayoutParams(MATCH, dp(150)).apply { topMargin = dp(10) })

        // pilihan tema
        val flow = FlowLayout(this).apply {
            hGap = dp(8)
            vGap = dp(8)
        }
        val swatches = ArrayList<TextView>()

        fun allThemes(): List<KeyTheme> = Themes.all + Themes.materialYou(this) + prefs.customTheme() + prefs.savedThemes()

        for (t in allThemes()) {
            val tv = TextView(this).apply {
                textSize = 14f
                setPadding(dp(14), dp(10), dp(14), dp(10))
                setOnClickListener {
                    prefs.themeId = t.id
                    preview.theme = t
                    refreshSwatches()
                    refreshEditor()
                }
                if (t.id.startsWith(Prefs.SAVED_PREFIX)) {
                    setOnLongClickListener {
                        manageSavedTheme(t)
                        true
                    }
                }
            }
            swatches.add(tv)
            flow.addView(tv)
        }

        refreshSwatches = {
            val themes = allThemes()
            for (i in swatches.indices) {
                val t = themes[i]
                val tv = swatches[i]
                val selected = t.id == prefs.themeId
                tv.text = (if (selected) "✓ " else "") + (if (t.id == "custom") "Kustom ✎" else t.name)
                tv.setTextColor(t.text)
                tv.background = GradientDrawable().apply {
                    cornerRadius = dpF(14f)
                    setColor(t.background)
                    setStroke(dp(if (selected) 3 else 1), if (selected) t.accent else t.hint)
                }
            }
        }
        refreshSwatches()
        target.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        if (prefs.savedThemes().isNotEmpty()) {
            target.addView(
                label("Tahan lama tema buatanmu untuk mengganti nama atau menghapus.", 12f, sub, false)
                    .apply { setPadding(0, dp(8), 0, 0) },
            )
        }

        // tema otomatis: satu tema untuk mode terang, satu untuk mode gelap
        val autoBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (prefs.autoTheme) View.VISIBLE else View.GONE
        }
        val cardTarget = target
        switchRow("Tema otomatis", "Ganti sendiri mengikuti mode gelap atau terang HP", prefs.autoTheme) { on ->
            prefs.autoTheme = on
            autoBox.visibility = if (on) View.VISIBLE else View.GONE
            refreshEditor()
        }
        target.addView(autoBox, LinearLayout.LayoutParams(MATCH, WRAP))
        target = autoBox
        val options = allThemes().map { it.id to (if (it.id == "custom") "Kustom" else it.name) }
        chipGroupRow("Tema saat mode terang", options, prefs.themeLight) {
            prefs.themeLight = it
            refreshEditor()
        }
        chipGroupRow("Tema saat mode gelap", options, prefs.themeDark) {
            prefs.themeDark = it
            refreshEditor()
        }
        target = cardTarget

        // editor warna (dilipat supaya halaman tetap rapi)
        val editor = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        buildThemeEditor(editor, preview)
        val toggle = pill("Sunting warna", false) {}
        toggle.setOnClickListener {
            val open = editor.visibility != View.VISIBLE
            editor.visibility = if (open) View.VISIBLE else View.GONE
            toggle.text = if (open) "Tutup editor warna" else "Sunting warna"
        }
        target.addView(toggle, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        target.addView(editor, LinearLayout.LayoutParams(MATCH, WRAP))

        val shareRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        shareRow.addView(
            pill("Salin kode tema", false) { copyThemeCode(prefs.theme) },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(6) },
        )
        shareRow.addView(
            pill("Impor kode", false) { importThemeCode() },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(6) },
        )
        target.addView(shareRow, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        target.addView(View(this), LinearLayout.LayoutParams(MATCH, dp(8)))
    }

    private fun buildThemeEditor(into: LinearLayout, preview: ThemePreview) {
        into.addView(
            label(
                "Ketuk warna untuk mengubahnya. Perubahan pertama menyalin tema yang sedang dipilih jadi titik awal.",
                12f, sub, false,
            ).apply { setPadding(0, dp(10), 0, dp(4)) },
        )

        val dots = ArrayList<Pair<View, () -> Int>>()

        fun refresh() {
            preview.theme = prefs.theme
            for ((dot, getter) in dots) {
                dot.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(getter())
                    setStroke(dp(1), 0x33000000)
                }
            }
        }

        fun row(name: String, getter: () -> Int, setter: (Int) -> Unit) {
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
                background = ripple(transparent())
            }
            val dot = View(this)
            dots.add(dot to getter)
            line.addView(dot, LinearLayout.LayoutParams(dp(28), dp(28)).apply { rightMargin = dp(14) })
            line.addView(label(name, 14f, ink, false), LinearLayout.LayoutParams(0, WRAP, 1f))
            line.addView(label("›", 18f, sub, true))
            line.setOnClickListener {
                pickColor(name, getter()) { c ->
                    prefs.startCustomFromCurrent()
                    setter(c)
                    refresh()
                    refreshSwatches()
                }
            }
            addRow(line, into)
        }

        row("Latar", { prefs.theme.background }, { prefs.customBg = it })
        row("Tombol", { prefs.theme.key }, { prefs.customKey = it })
        row("Tombol khusus (shift, hapus, dll)", { prefs.theme.keySpecial }, { prefs.customSpecial = it })
        row("Tombol saat ditekan", { prefs.theme.keyPressed }, { prefs.customPressed = it })
        row("Aksen (enter, shift aktif, tab)", { prefs.theme.accent }, { prefs.customAccent = it })
        row("Teks dan ikon", { prefs.theme.text }, { prefs.customText = it })

        into.addView(
            pill("Simpan sebagai tema baru", true) {
                askThemeName("Simpan tema", "") { name ->
                    val saved = prefs.saveThemeAs(name)
                    toast("Tema \"${saved.name}\" disimpan")
                    recreate()
                }
            },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) },
        )
        into.addView(
            pill("Atur ulang warna kustom", false) {
                prefs.resetCustom()
                refresh()
                refreshSwatches()
            },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) },
        )

        refresh()
        refreshEditor = ::refresh
    }

    /** Dialog kecil untuk mengetik nama tema. */
    private fun askThemeName(title: String, initial: String, onOk: (String) -> Unit) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            filters = arrayOf(InputFilter.LengthFilter(24))
            setSingleLine()
            hint = "Nama tema"
            setText(initial)
            setSelection(text.length)
        }
        val box = FrameLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0) }
        box.addView(input, FrameLayout.LayoutParams(MATCH, WRAP))
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(box)
            .setPositiveButton("Simpan") { _, _ -> onOk(input.text.toString()) }
            .setNegativeButton("Batal", null)
            .show()
    }

    /** Menu untuk tema buatan sendiri: salin kode, ganti nama, atau hapus. */
    private fun manageSavedTheme(t: KeyTheme) {
        AlertDialog.Builder(this)
            .setTitle(t.name)
            .setItems(arrayOf<CharSequence>("Salin kode tema", "Ganti nama", "Hapus")) { _, which ->
                when (which) {
                    0 -> copyThemeCode(t)
                    1 -> askThemeName("Ganti nama tema", t.name) { name ->
                        prefs.renameSavedTheme(t.id, name)
                        recreate()
                    }
                    else -> AlertDialog.Builder(this)
                        .setTitle("Hapus \"${t.name}\"?")
                        .setMessage("Tema ini hilang dari daftar. Tema lain tidak terpengaruh.")
                        .setPositiveButton("Hapus") { _, _ ->
                            prefs.deleteSavedTheme(t.id)
                            recreate()
                        }
                        .setNegativeButton("Batal", null)
                        .show()
                }
            }
            .show()
    }

    private fun copyThemeCode(t: KeyTheme) {
        val code = Themes.encode(t)
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Kode tema Anime Keyboard", code))
        toast("Kode tema disalin")
    }

    private fun importThemeCode() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            hint = "AKB1:FFF0F5,FFFFFF,FFDCE7,..."
            setTextColor(ink)
            setHintTextColor(sub)
        }
        val box = FrameLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0) }
        box.addView(input, FrameLayout.LayoutParams(MATCH, WRAP))
        AlertDialog.Builder(this)
            .setTitle("Impor kode tema")
            .setMessage("Tempel kode tema satu baris (diawali AKB1:) untuk disimpan sebagai tema baru.")
            .setView(box)
            .setPositiveButton("Impor") { _, _ ->
                val decoded = Themes.decode(input.text.toString())
                if (decoded == null) {
                    toast("Kode tema tidak valid")
                } else {
                    val saved = prefs.saveTheme(decoded)
                    toast("Tema \"${saved.name}\" diimpor")
                    recreate()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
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
    private fun pickSound() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
        }
        startActivityForResult(i, pickSoundCode)
    }

    private fun saveSound(uri: Uri) {
        Thread {
            val tmp = java.io.File(filesDir, "custom_sound.tmp")
            try {
                var total = 0L
                val input = contentResolver.openInputStream(uri) ?: throw IllegalStateException("baca")
                input.use { src ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(8192)
                        while (true) {
                            val n = src.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > 1_000_000) throw IllegalStateException("besar")
                            out.write(buf, 0, n)
                        }
                    }
                }
                KeySounds.test(tmp) { ok ->
                    runOnUiThread {
                        if (ok) {
                            tmp.renameTo(KeySounds.customFile(this))
                            toast("Suara disimpan. Pilih \"File sendiri\" untuk memakainya")
                            previewSounds.configure(prefs.soundPack, prefs.soundVolume)
                            if (prefs.soundPack == "custom") {
                                handler.postDelayed({ previewSounds.play(KeySounds.Kind.NORMAL) }, 450)
                            }
                        } else {
                            tmp.delete()
                            toast("File ini tidak bisa diputar. Coba MP3, OGG, atau WAV pendek")
                        }
                    }
                }
            } catch (e: Exception) {
                tmp.delete()
                runOnUiThread { toast(if (e.message == "besar") "File terlalu besar (maksimal 1 MB)" else "Gagal membaca file") }
            }
        }.start()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            pickImageCode -> saveBackground(uri)
            exportCode -> writeBackup(uri)
            importCode -> readBackup(uri)
            pickSoundCode -> saveSound(uri)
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

    var keyShape: String = "rounded"
        set(value) {
            field = value
            invalidate()
        }

    var keyBorder: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    var keyGapDp: Int = 3
        set(value) {
            field = value
            invalidate()
        }

    var keyAlpha: Int = 100
        set(value) {
            field = value
            invalidate()
        }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpF(1f)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        p.color = theme.background
        c.drawRoundRect(0f, 0f, w, h, dpF(14f), dpF(14f), p)

        val pad = dpF(8f)
        val gap = dpF((keyGapDp * 1.4f).coerceAtLeast(1f))
        val n = 6
        // baris saran kata di atas
        val barH = dpF(24f)
        p.color = theme.keySpecial
        c.drawRoundRect(pad, pad, w - pad, pad + barH, dpF(8f), dpF(8f), p)
        p.color = theme.text
        p.textSize = context.spF(12f)
        c.drawText(theme.name, w / 2f, pad + barH / 2f - (p.fontMetrics.ascent + p.fontMetrics.descent) / 2f, p)
        p.color = theme.accent
        c.drawCircle(pad + dpF(12f), pad + barH / 2f, dpF(4f), p)
        val top = pad + barH + gap
        val rowH = (h - top - pad - gap) / 2f
        val kw = (w - 2 * pad - gap * (n - 1)) / n
        val radius = when (keyShape) {
            "square" -> dpF(3f)
            "pill" -> rowH / 2f
            else -> dpF(8f)
        }
        val flat = keyShape == "flat"
        val letters = arrayOf("QWERTY", "ASDF")
        for (r in 0..1) {
            for (i in 0 until n) {
                val x = pad + i * (kw + gap)
                val y = top + r * (rowH + gap)
                val accentKey = r == 1 && i == 5
                val specialKey = r == 1 && i == 0
                val pressedKey = r == 0 && i == 0
                val rawColor = when {
                    accentKey -> theme.accent
                    specialKey -> theme.keySpecial
                    pressedKey -> theme.keyPressed
                    else -> theme.key
                }
                val alpha = when {
                    flat && accentKey -> 190
                    flat && pressedKey -> 115
                    flat -> 0
                    else -> (255 * keyAlpha / 100).coerceIn(0, 255)
                }
                if (alpha > 0) {
                    p.color = withAlpha(rawColor, alpha)
                    c.drawRoundRect(x, y, x + kw, y + rowH, radius, radius, p)
                }
                if (keyBorder) {
                    borderPaint.color = withAlpha(if (accentKey) theme.accent else theme.hint, if (accentKey) 185 else 110)
                    c.drawRoundRect(x, y, x + kw, y + rowH, radius, radius, borderPaint)
                }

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

/** Lingkaran tembus pandang sebagai hiasan latar kartu judul. */
private class HeroDecor(context: Context) : View(context) {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        p.color = withAlpha(Color.WHITE, 26)
        c.drawCircle(w * 0.93f, h * 0.10f, h * 0.55f, p)
        p.color = withAlpha(Color.WHITE, 18)
        c.drawCircle(w * 0.68f, h * 1.05f, h * 0.48f, p)
    }
}
