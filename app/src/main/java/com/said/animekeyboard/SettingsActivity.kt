package com.said.animekeyboard

import android.Manifest
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.view.MotionEvent
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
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
    private val pickGalleryCode = 1005

    // palet layar pengaturan: terang/gelap mengikuti HP, aksen mengikuti tema keyboard aktif
    private var dark = false
    private var accent = 0xFF5865F2.toInt() // aksen yang sudah disesuaikan kontrasnya untuk teks di atas kartu
    private var accentRaw = 0xFF5865F2.toInt() // aksen asli tema, untuk gradien dan dekorasi
    private var accent2 = 0xFF8E7CF3.toInt() // ujung gradien (hue aksen digeser)
    private var onAccent = Color.WHITE // warna teks/ikon di atas gradien aksen
    private var bgColor = 0xFFF4F5F9.toInt()
    private var card = Color.WHITE
    private var ink = 0xFF1C2130.toInt()
    private var sub = 0xFF59637A.toInt()
    private var hair = 0xFFE2E5EF.toInt()
    private var soft = 0xFFE8EBFF.toInt()
    private var trackOff = 0xFFD3D6DE.toInt()
    private var danger = 0xFFC62828.toInt()
    private var dangerSoft = 0xFFFDECEA.toInt()

    // peran warna Material 3 Expressive, diturunkan dari seed = aksen tema aktif
    private var primary = 0xFF9C2B5A.toInt()
    private var onPrimary = Color.WHITE
    private var primaryContainer = 0xFFFFD9E6.toInt()
    private var onPrimaryContainer = 0xFF5E1132.toInt()
    private var secondaryContainer = 0xFFF6DDE8.toInt()
    private var onSecondaryContainer = 0xFF4A2436.toInt()
    private var surfaceContainer = Color.WHITE
    private var surfaceContainerHigh = 0xFFF1DDE6.toInt()

    // halaman per tab dan navigasi bawah
    private val pages = ArrayList<ScrollView>()
    private class Tab(val item: LinearLayout, val icon: IconView, val label: TextView)
    private val tabs = ArrayList<Tab>()

    private class Found(val title: String, val text: String, val page: Int, val view: View)
    private val found = ArrayList<Found>()

    private fun reg(view: View, title: String, extra: String?) {
        found.add(Found(title, (title + " " + (extra ?: "")).lowercase(), pages.size - 1, view))
    }
    private var currentTab = 0

    // dua panel besar: Keyboard (halaman 0-4) dan Galeri (halaman 5-8)
    private enum class Panel { KEYBOARD, GALERI }
    private var currentPanel = Panel.KEYBOARD
    private var keyboardTab = 0
    private var galleryTab = 5
    private lateinit var navBar: LinearLayout
    private lateinit var fab: TextView
    private val segmentViews = ArrayList<Pair<LinearLayout, Panel>>()
    private val keyboardTabSpecs = listOf(
        Icon.HOME to "Beranda", Icon.PALETTE to "Tema", Icon.KEYBOARD to "Keyboard",
        Icon.TEXT to "Teks", Icon.MORE to "Lainnya",
    )
    private val galleryTabSpecs = listOf(
        Icon.IMAGE to "Foto", Icon.FACE to "Wajah", Icon.ALBUM to "Album", Icon.HEART to "Favorit",
    )
    private fun pageOffset(panel: Panel) = if (panel == Panel.KEYBOARD) 0 else keyboardTabSpecs.size
    private fun panelOfPage(page: Int) =
        if (page < keyboardTabSpecs.size) Panel.KEYBOARD else Panel.GALERI

    // galeri: penyimpanan lokal + wadah grid yang digambar ulang saat berubah
    private lateinit var galleryStore: GalleryStore
    private lateinit var faceStore: FaceStore
    private var galleryFilterFav = false
    private var photoGrid: LinearLayout? = null
    private var favGrid: LinearLayout? = null
    private var albumGrid: LinearLayout? = null
    private var peopleGrid: LinearLayout? = null
    private var accessBox: LinearLayout? = null
    private var faceSummary: TextView? = null
    private var scanProgress: ProgressBar? = null
    private var scanStatus: TextView? = null
    private var scanButton: TextView? = null
    private var cancelScanButton: TextView? = null
    private var autoMergeButton: TextView? = null
    private val thumbCache = HashMap<String, Bitmap>()
    private val faceCropCache = HashMap<Long, Bitmap>()

    // foto perangkat dari MediaStore (bila izin galeri diberikan)
    private enum class GalleryAccess { NONE, PARTIAL, FULL }
    private var devicePhotos: List<DevicePhoto> = emptyList()
    private var devicePhotosLoaded = false
    private var devicePhotosLoading = false
    private var albumFilterId: String? = null
    private var albumFilterName: String? = null
    private var photoShowLimit = 120
    private var galleryPermissionExplained = false
    private val galleryPermissionCode = 2001

    // pindai wajah: berjalan di thread latar, bisa dibatalkan
    @Volatile private var scanCancelled = false
    @Volatile private var scanning = false

    // token bentuk M3 Expressive: 12/16/20/28/32/48/full
    private val radiusBanner = 32f
    private val radiusCard = 28f
    private val radiusControl = 16f
    private val radiusChip = 24f
    private val radius12 = 12f
    private val radius20 = 20f
    private val radiusFull = 100f
    private var homePreview: ThemePreview? = null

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
        if (dark) {
            bgColor = 0xFF101218.toInt()
            card = 0xFF1A1D27.toInt()
            ink = 0xFFEEF0F7.toInt()
            sub = 0xFFABB3C6.toInt()
            hair = 0xFF2B2F3D.toInt()
            trackOff = 0xFF3A3F4E.toInt()
            danger = 0xFFFF8A80.toInt()
        }
        // aksen layar pengaturan mengikuti tema keyboard yang sedang aktif
        accentRaw = prefs.theme.accent
        accent = readableAccent(accentRaw, card)
        accent2 = shiftHue(accentRaw, 38f)
        onAccent = if ((luminance(vivid(accentRaw)) + luminance(accent2)) / 2.0 > 0.32) {
            0xFF1F2430.toInt()
        } else {
            Color.WHITE
        }
        soft = blend(card, accentRaw, if (dark) 0.20f else 0.11f)
        bgColor = blend(bgColor, accentRaw, if (dark) 0.05f else 0.035f)
        hair = blend(hair, accentRaw, 0.10f)
        dangerSoft = blend(card, danger, if (dark) 0.20f else 0.10f)

        // peran M3 dari seed aksen tema: primary cukup kontras di atas surface,
        // container adalah cucian seed di atas surface, teks di atasnya dijaga terbaca
        primary = readableAccent(vivid(accentRaw), bgColor)
        onPrimary = if (contrast(Color.WHITE, primary) >= contrast(Color.BLACK, primary)) {
            Color.WHITE
        } else {
            Color.BLACK
        }
        primaryContainer = blend(bgColor, accentRaw, if (dark) 0.38f else 0.24f)
        onPrimaryContainer = readableAccent(accentRaw, primaryContainer)
        secondaryContainer = blend(bgColor, accent2, if (dark) 0.30f else 0.18f)
        onSecondaryContainer = readableAccent(accent2, secondaryContainer)
        surfaceContainer = card
        surfaceContainerHigh = blend(card, accentRaw, if (dark) 0.16f else 0.10f)
        soft = primaryContainer
    }

    /** Campur dua warna; [ratio] 0 = warna [a] penuh, 1 = warna [b] penuh. */
    private fun blend(a: Int, b: Int, ratio: Float): Int {
        fun ch(x: Int, y: Int) = (x + (y - x) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(
            ch(Color.red(a), Color.red(b)),
            ch(Color.green(a), Color.green(b)),
            ch(Color.blue(a), Color.blue(b)),
        )
    }

    private fun luminance(c: Int): Double {
        fun lin(v: Int): Double {
            val x = v / 255.0
            return if (x <= 0.03928) x / 12.92 else Math.pow((x + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * lin(Color.red(c)) + 0.7152 * lin(Color.green(c)) + 0.0722 * lin(Color.blue(c))
    }

    private fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    /**
     * Gelapkan (mode terang) atau terangkan (mode gelap) aksen sampai terbaca di atas [bg],
     * supaya aksen terang seperti kuning Kaminari atau cyan Akiba Neon tetap aman dipakai teks.
     */
    private fun readableAccent(raw: Int, bg: Int): Int {
        var c = raw
        repeat(16) {
            if (contrast(c, bg) >= 4.5) return c
            c = blend(c, if (dark) Color.WHITE else Color.BLACK, 0.16f)
        }
        return c
    }

    /** Buat warna lebih hidup untuk gradien, tanpa mengubah hue-nya. */
    private fun vivid(c: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(c, hsv)
        hsv[1] = maxOf(hsv[1], 0.48f)
        hsv[2] = hsv[2].coerceIn(0.48f, 0.96f)
        return Color.HSVToColor(hsv)
    }

    private fun shiftHue(c: Int, degrees: Float): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(vivid(c), hsv)
        hsv[0] = (hsv[0] + degrees) % 360f
        return Color.HSVToColor(hsv)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        galleryStore = GalleryStore(this)
        faceStore = FaceStore(this)
        previewSounds = KeySounds(this)
        initPalette()
        window.navigationBarColor = bgColor

        startPage() // Beranda
        buildHero()
        buildSearch()
        buildQuickActions()

        section("Pasang keyboard", Icon.DONE, desc = "Dua langkah supaya Anime Keyboard siap dipakai.")
        buildSetup()

        section("Coba keyboard", Icon.KEYBOARD, desc = "Tes langsung gaya, saran kata, dan mode kana di sini.")
        val tryBox = inputField("Ketuk di sini untuk mencoba mengetik", lines = 3).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            contentDescription = "Kolom coba ketik"
        }
        target.addView(tryBox, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10); bottomMargin = dp(4) })
        note("Kalau yang muncul bukan Anime Keyboard, selesaikan dulu langkah pasang di atas.")

        startPage() // Tema
        tabHeader(
            "Tema", "Warna, bentuk tombol, dan efek yang bikin keyboard terasa punyamu.",
            chip = "✿  " + prefs.theme.name,
        )
        section("Pilih tema", Icon.PALETTE, desc = "Ketuk tema untuk memakai; aksen aplikasi ikut berubah.")
        buildThemeCard()

        section("Bentuk dan efek tombol", Icon.SPARKLE, desc = "Atur rupa tombol dan percikan saat mengetik.")
        subHeader("Tampilan tombol")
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
        subHeader("Efek saat mengetik")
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

        section("Ikon dan gambar latar", Icon.EMOJI, desc = "Sentuhan personal di layar utama dan di belakang tombol.")
        subHeader("Ikon aplikasi")
        chipGroupRow(
            "Ikon di layar utama",
            launcherIcons.map { it.first to it.second },
            currentLauncherIcon(),
        ) { setLauncherIcon(it) }

        subHeader("Gambar latar")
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
        tabHeader("Keyboard", "Toolbar, tombol, suara, dan mode horizontal — semua perilaku mengetik di sini.")
        section("Toolbar di atas keyboard", Icon.GEAR, desc = "Pilih yang tampil supaya bar atas tidak terlalu ramai.")
        subHeader("Tombol panel")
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
        subHeader("Aksi cepat dan teks cepat")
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
        val quickTexts = inputField("contoh: (｡•̀ᴗ-)✧", lines = 2).apply {
            setText(prefs.customToolTexts)
            textSize = 14f
            doAfterTextChanged { prefs.customToolTexts = it?.toString().orEmpty() }
        }
        target.addView(quickTexts, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8); bottomMargin = dp(8) })
        subHeader("Panel emoji dan klip")
        seekRow("Tinggi panel emoji dan klip", 60, 100, prefs.panelHeight, " %") { prefs.panelHeight = it }
        note("Makin kecil, makin sedikit layar yang tertutup saat panel emoji dibuka. Isinya tetap bisa digulir.")

        section("Tombol dan gestur", Icon.SPACE, desc = "Ukuran, rasa, dan jalan pintas saat mengetik.")
        subHeader("Ukuran dan rasa tombol")
        switchRow("Getar saat mengetik", null, prefs.haptic) { prefs.haptic = it }
        switchRow("Baris angka di atas", "Tampilkan 1 sampai 0 di atas huruf", prefs.numberRow) { prefs.numberRow = it }
        switchRow("Efek pop", "Huruf membesar sebentar saat ditekan", prefs.popEffect) { prefs.popEffect = it }
        seekRow("Tinggi tombol", 40, 64, prefs.keyHeight, " dp") { prefs.keyHeight = it }
        seekRow("Ukuran huruf tombol", 80, 130, prefs.keyTextScale, " %") { prefs.keyTextScale = it }
        subHeader("Mode dan gestur")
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

        section("Suara tombol", Icon.SPARKLE, desc = "Bunyi ketik bawaan, atau file suaramu sendiri.")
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

        section("Mode horizontal", Icon.EXPAND, desc = "Pengaturan khusus saat HP dimiringkan.")
        switchRow("Baris angka saat horizontal", "Mati secara bawaan supaya layar tidak sempit", prefs.landNumberRow) { prefs.landNumberRow = it }
        seekRow("Tinggi tombol saat horizontal", 28, 56, prefs.landKeyHeight, " dp") { prefs.landKeyHeight = it }
        seekRow("Lebar keyboard saat horizontal", 50, 100, prefs.landWidth, " %") { prefs.landWidth = it }

        startPage() // Teks
        tabHeader("Teks", "Saran kata, kamus pribadi, teks pintas, frasa, dan kaomoji buatanmu.")
        section("Saran kata dan kamus", Icon.SEARCH, desc = "Semua belajar dan tersimpan di perangkat saja.")
        subHeader("Saran dan koreksi")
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

        subHeader("Kamus pribadi")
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
            pill("Hapus semua kata", false, danger = true) {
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
                    .show().also { styleDialog(it) }
            },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6); bottomMargin = dp(6) },
        )

        section("Teks pintas", Icon.GO, desc = "Ketik pemicu singkat, teks panjang langsung ditempel.")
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

        section("Frasa dan kaomoji", Icon.CHAT, desc = "Koleksi buatanmu yang muncul di panel keyboard.")
        subHeader("Frasa kustom")
        note("Satu frasa per baris. Muncul di tab Frasa pada keyboard.")
        val phrases = inputField("contoh: Otsukaresama desu!", lines = 3).apply {
            setText(prefs.customPhrases)
            textSize = 14f
            doAfterTextChanged { prefs.customPhrases = it?.toString().orEmpty() }
        }
        target.addView(phrases, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8); bottomMargin = dp(8) })

        subHeader("Kaomoji sendiri")
        note("Satu kaomoji per baris. Muncul di tab Kaomoji pada keyboard, tepat di bawah Favorit.")
        val kaomoji = inputField("contoh: (｡•̀ᴗ-)✧", lines = 3).apply {
            setText(prefs.customKaomoji)
            textSize = 14f
            doAfterTextChanged { prefs.customKaomoji = it?.toString().orEmpty() }
        }
        target.addView(kaomoji, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8); bottomMargin = dp(8) })

        startPage() // Lainnya
        tabHeader("Lainnya", "Cadangan, tips, privasi, dan info aplikasi.")
        section("Cadangan", Icon.CLIPBOARD, desc = "Simpan dan pulihkan semua pengaturan ke satu file.")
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

        section("Tips", Icon.SPARKLE, collapsible = true, desc = "Gestur dan jalan pintas yang sering terlewat.")
        tip("Geser di spasi", "Pindahkan kursor ke kiri atau kanan.")
        tip("Geser kiri di tombol hapus", "Hapus satu kata setiap geseran.")
        tip("Tekan lama huruf baris atas", "Mengetik angka, kalau baris angka dimatikan.")
        tip("Backspace setelah koreksi", "Membatalkan koreksi otomatis.")
        tip("Tab Gaya", "Mengubah teks yang diseleksi, atau satu baris sebelum kursor.")
        tip("Alat edit di tab Klip", "Pilih semua, salin, potong, dan tempel tanpa menekan lama layar.")
        tip("Mode privat (ikon gembok)", "Mematikan saran kata, belajar kata, dan riwayat clipboard sampai dimatikan lagi.")
        tip("Teks pintas", "Ketik ;pemicu lalu spasi untuk menempelkan teks panjang.")
        tip("Ikon pin di tab Klip", "Menyematkan teks yang sering dipakai supaya tidak hilang.")

        section("Privasi", Icon.LOCK, collapsible = true, desc = "Tidak ada izin internet; datamu tetap di perangkat.")
        note(
            "Tidak ada izin internet, jadi tidak ada data yang keluar dari perangkat.\n\n" +
                "Izin galeri (bila kamu berikan) hanya dipakai panel Galeri untuk membaca " +
                "foto di perangkat dan mengelompokkannya per wajah, sepenuhnya offline. " +
                "Data wajah disimpan lokal dan bisa dihapus dari tab Wajah; izinnya bisa " +
                "dicabut kapan saja dari pengaturan sistem.\n\n" +
                "Riwayat clipboard hanya di memori. Hanya item yang kamu sematkan yang disimpan di perangkat, " +
                "sampai kamu melepasnya. Teks yang ditandai sensitif oleh aplikasi lain tidak ditangkap.\n\n" +
                "Kamus pribadi disimpan lokal, tidak aktif di kolom password, email, URL, dan terminal, " +
                "dan bisa dihapus kapan saja dari sini.",
        )

        section("Tentang", Icon.SPARKLE, desc = "Versi aplikasi dan kode sumber.")
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            null
        }
        note(
            "Anime Keyboard" + (if (!version.isNullOrEmpty()) " versi $version" else "") +
                "\nModel wajah: BlazeFace (Google MediaPipe) dan " +
                "face-reidentification-retail-0095 (Intel Open Model Zoo), " +
                "keduanya Apache License 2.0. Atribusi lengkap ada di berkas " +
                "NOTICE pada kode sumber.",
        )
        linkRow("Kode sumber", "github.com/Kaaerue/AnimeKeyboard-") {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Kaaerue/AnimeKeyboard-")))
            } catch (e: Exception) {
                toast("Tidak ada aplikasi untuk membuka tautan")
            }
        }
        subHeader("Zona hati-hati")
        linkRow("Atur ulang semua pengaturan", "Kembali ke pengaturan awal", danger = true) {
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
                .show().also { styleDialog(it) }
        }

        buildGalleryPages()
        buildTabs(savedInstanceState)
        refreshGallery()
    }

    override fun onResume() {
        super.onResume()
        for (r in setupRefresh) r()
        refreshDict()
        refreshSwatches()
        refreshEditor()
        refreshPreview()
        // izin galeri bisa berubah dari pengaturan sistem saat app di latar
        devicePhotosLoaded = false
        refreshGallery()
        if (currentPanel == Panel.GALERI) maybeExplainGalleryPermission()
    }

    override fun onDestroy() {
        scanCancelled = true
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

    /** Gradien aksen tema aktif, dipakai banner, tombol utama, chip, dan tab aktif. */
    private fun gradient(radiusDp: Float): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(vivid(accentRaw), accent2),
        ).apply { cornerRadius = dpF(radiusDp) }

    /**
     * Paksa outline (bentuk bayangan elevation) mengikuti sudut membulat latar.
     * Tanpa ini Android memakai outline persegi view, sehingga bayangan
     * permukaan melayang seperti pil navigasi terlihat berkotak di sudutnya.
     */
    private fun View.roundedOutline(radiusDp: Float) {
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, dpF(radiusDp))
            }
        }
        clipToOutline = true
    }

    private fun ripple(base: Drawable): Drawable =
        RippleDrawable(ColorStateList.valueOf(withAlpha(accent, 48)), base, null)

    /** Ripple yang terpotong mengikuti sudut membulat permukaan di bawahnya. */
    private fun rippleMasked(base: Drawable, radiusDp: Float): Drawable {
        val mask = GradientDrawable().apply {
            cornerRadius = dpF(radiusDp)
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(withAlpha(accent, 52)), base, mask)
    }

    /** Skala animasi sistem; 0 berarti pengguna mematikan animasi, morph jadi seketika. */
    private fun animatorScale(): Float = try {
        android.provider.Settings.Global.getFloat(
            contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        )
    } catch (e: Exception) {
        1f
    }

    /**
     * Morph sudut membulat ala M3 Expressive: spring spasial dengan overshoot
     * ringan untuk bentuk. Warna tidak dianimasikan di sini (easing tanpa overshoot
     * cukup lewat pergantian latar seketika + ripple).
     */
    private fun morphRadius(drawable: GradientDrawable, fromDp: Float, toDp: Float) {
        if (animatorScale() == 0f || fromDp == toDp) {
            drawable.cornerRadius = dpF(toDp)
            return
        }
        ValueAnimator.ofFloat(fromDp, toDp).apply {
            duration = 380
            interpolator = OvershootInterpolator(1.25f)
            addUpdateListener { drawable.cornerRadius = dpF(it.animatedValue as Float) }
            start()
        }
    }

    /** Latar bermorf: kembalikan drawable-nya supaya radiusnya bisa dianimasikan. */
    private fun morphBackground(view: View, color: Int, radiusDp: Float): GradientDrawable {
        val d = rounded(color, radiusDp)
        view.background = rippleMasked(d, radiusFull)
        return d
    }

    /** Latar kolom isian: garis halus, berubah aksen saat kolom sedang fokus. */
    private fun fieldBackground(): Drawable = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_focused), rounded(card, radiusControl, accent, 2))
        addState(intArrayOf(), rounded(bgColor, radiusControl, hair))
    }

    /** Kolom isian teks dengan gaya yang sama di semua tab. */
    private fun inputField(hintText: String, lines: Int = 1): EditText = EditText(this).apply {
        hint = hintText
        setHintTextColor(sub)
        setTextColor(ink)
        textSize = 15f
        setLineSpacing(0f, 1.15f)
        if (lines > 1) {
            minLines = lines
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        } else {
            minHeight = dp(52)
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT
        }
        setPadding(dp(16), dp(13), dp(16), dp(13))
        background = fieldBackground()
        highlightColor = withAlpha(accent, 72)
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            textCursorDrawable = GradientDrawable().apply {
                setColor(accent)
                setSize(dp(2), dp(20))
            }
        }
    }

    /** Samakan rupa dialog bawaan dengan kartu aplikasi (sudut, warna, tombol aksen). */
    private fun styleDialog(dialog: AlertDialog) {
        dialog.window?.setBackgroundDrawable(rounded(card, radiusCard, hair))
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(accent)
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(sub)
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(sub)
    }

    /** Keadaan kosong yang rapi: ikon lembut, judul, dan penjelasan singkat. */
    private fun emptyState(icon: Icon, title: String, desc: String): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            background = rounded(bgColor, radiusControl, hair)
        }
        val badge = FrameLayout(this).apply { background = rounded(soft, 16f) }
        badge.addView(
            IconView(this, icon).apply { tint = accent; iconSizeDp = 20f },
            FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER),
        )
        box.addView(badge, LinearLayout.LayoutParams(dp(40), dp(40)))
        box.addView(label(title, 15f, ink, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        })
        box.addView(label(desc, 13f, sub, false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        })
        AppFont.apply(box)
        return box
    }

    private fun label(text: String, sizeSp: Float, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            this.text = text
            textSize = sizeSp
            setLineSpacing(0f, 1.12f)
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
            setPadding(dp(16), dp(16), dp(16), dp(28))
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

    /** Pemilih panel tersegmentasi Keyboard ⇄ Galeri, bermorf 12 -> pil seperti prototipe. */
    private fun buildSegmented(): LinearLayout {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(surfaceContainer, radiusFull)
            elevation = dpF(if (dark) 0f else 1f)
            roundedOutline(radiusFull)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        val specs = listOf(
            Triple(Panel.KEYBOARD, Icon.KEYBOARD, "Keyboard"),
            Triple(Panel.GALERI, Icon.IMAGE, "Galeri"),
        )
        for ((panel, icon, name) in specs) {
            val iv = IconView(this, icon).apply { iconSizeDp = 21f }
            val lbl = label(name, 15f, sub, true).apply { gravity = Gravity.CENTER }
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                minimumHeight = dp(52)
                setPadding(dp(10), dp(8), dp(10), dp(8))
                contentDescription = "Panel $name"
                setOnClickListener { selectPanel(panel) }
            }
            item.addView(iv, LinearLayout.LayoutParams(dp(30), dp(28)))
            item.addView(lbl, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(4) })
            wrap.addView(item, LinearLayout.LayoutParams(0, WRAP, 1f))
            segmentViews.add(item to panel)
        }
        return wrap
    }

    private fun refreshSegmented(animate: Boolean) {
        for ((item, panel) in segmentViews) {
            val on = panel == currentPanel
            val iv = item.getChildAt(0) as IconView
            val lbl = item.getChildAt(1) as TextView
            iv.tint = if (on) onPrimary else sub
            iv.filled = on
            lbl.setTextColor(if (on) onPrimary else sub)
            item.isSelected = on
            val targetRadius = if (on) radiusFull else radius12
            val existing = item.tag as? GradientDrawable
            if (existing == null) {
                item.tag = morphBackground(item, if (on) primary else surfaceContainer, targetRadius)
            } else {
                existing.setColor(if (on) primary else surfaceContainer)
                if (animate) {
                    morphRadius(existing, if (on) radius12 else radiusFull, targetRadius)
                } else {
                    existing.cornerRadius = dpF(targetRadius)
                }
            }
        }
    }

    private fun selectPanel(panel: Panel) {
        if (panel == currentPanel) return
        currentPanel = panel
        prefs.lastPanel = if (panel == Panel.GALERI) "galeri" else "keyboard"
        refreshSegmented(animate = true)
        renderNav()
        selectTab(if (panel == Panel.KEYBOARD) keyboardTab else galleryTab)
    }

    /** Navigasi bawah melayang; isinya berganti mengikuti panel yang aktif. */
    private fun renderNav() {
        navBar.removeAllViews()
        tabs.clear()
        val specs = if (currentPanel == Panel.KEYBOARD) keyboardTabSpecs else galleryTabSpecs
        val offset = pageOffset(currentPanel)
        specs.forEachIndexed { i, (icon, name) ->
            val page = offset + i
            val iv = IconView(this, icon).apply { iconSizeDp = 22f }
            val lbl = label(name, 11.5f, sub, true).apply { gravity = Gravity.CENTER }
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                minimumHeight = dp(56)
                setPadding(dp(2), dp(7), dp(2), dp(6))
                contentDescription = "Tab $name"
                setOnClickListener { selectTab(page) }
            }
            item.addView(iv, LinearLayout.LayoutParams(dp(30), dp(25)))
            item.addView(lbl, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(2) })
            navBar.addView(item, LinearLayout.LayoutParams(0, WRAP, 1f))
            tabs.add(Tab(item, iv, lbl))
        }
        refreshNavSelection()
    }

    private fun refreshNavSelection() {
        val offset = pageOffset(currentPanel)
        tabs.forEachIndexed { idx, t ->
            val on = offset + idx == currentTab
            val targetRadius = if (on) radiusFull else radius12
            val existing = t.item.tag as? GradientDrawable
            if (existing == null) {
                t.item.tag = morphBackground(
                    t.item, if (on) primaryContainer else surfaceContainer, targetRadius,
                )
            } else {
                existing.setColor(if (on) primaryContainer else surfaceContainer)
                existing.cornerRadius = dpF(targetRadius)
            }
            t.item.isSelected = on
            t.icon.tint = if (on) onPrimaryContainer else sub
            t.icon.filled = on
            t.label.setTextColor(if (on) onPrimaryContainer else sub)
        }
    }

    private fun buildTabs(saved: Bundle?) {
        val content = FrameLayout(this)
        for (p in pages) content.addView(p, FrameLayout.LayoutParams(MATCH, MATCH))

        // navigasi bawah melayang berbentuk pil; outline membulat supaya
        // bayangannya mengikuti bentuk pil, bukan kotak persegi view-nya
        navBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(surfaceContainer, radiusFull)
            elevation = dpF(8f)
            roundedOutline(radiusFull)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgColor)
        }
        root.addView(
            buildSegmented(),
            LinearLayout.LayoutParams(MATCH, WRAP).apply {
                leftMargin = dp(16)
                rightMargin = dp(16)
                topMargin = dp(14)
                bottomMargin = dp(4)
            },
        )
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))
        root.addView(
            navBar,
            LinearLayout.LayoutParams(MATCH, WRAP).apply {
                leftMargin = dp(16)
                rightMargin = dp(16)
                topMargin = dp(6)
                bottomMargin = dp(14)
            },
        )

        // FAB tambah foto: 56dp radius 16, hanya tampil di tab Foto panel Galeri
        fab = label("+", 28f, onPrimaryContainer, false).apply {
            gravity = Gravity.CENTER
            contentDescription = "Pilih foto untuk ditambahkan ke galeri"
            elevation = dpF(6f)
            roundedOutline(radiusControl)
            visibility = View.GONE
            val bg = rounded(primaryContainer, radiusControl)
            background = rippleMasked(bg, radiusFull)
            setOnTouchListener { _, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> morphRadius(bg, radiusControl, radiusFull)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        morphRadius(bg, radiusFull, radiusControl)
                }
                false
            }
            setOnClickListener { pickGalleryPhotos() }
        }
        val frame = FrameLayout(this).apply { setBackgroundColor(bgColor) }
        frame.addView(root, FrameLayout.LayoutParams(MATCH, MATCH))
        frame.addView(
            fab,
            FrameLayout.LayoutParams(dp(56), dp(56), Gravity.BOTTOM or Gravity.END).apply {
                rightMargin = dp(20)
                bottomMargin = dp(104)
            },
        )
        AppFont.apply(frame)
        setContentView(frame)

        currentPanel = when (saved?.getString("panel") ?: prefs.lastPanel) {
            "galeri" -> Panel.GALERI
            else -> Panel.KEYBOARD
        }
        keyboardTab = (saved?.getInt("keyboardTab", 0) ?: 0).coerceIn(0, keyboardTabSpecs.size - 1)
        galleryTab = (saved?.getInt("galleryTab", pageOffset(Panel.GALERI))
            ?: pageOffset(Panel.GALERI))
            .coerceIn(pageOffset(Panel.GALERI), pages.size - 1)
        refreshSegmented(animate = false)
        renderNav()
        val start = if (currentPanel == Panel.KEYBOARD) keyboardTab else galleryTab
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
        val changed = i != currentTab
        currentTab = i
        val panel = panelOfPage(i)
        if (panel == Panel.KEYBOARD) keyboardTab = i else galleryTab = i
        if (panel != currentPanel) {
            // mis. lompat dari pencarian pengaturan saat sedang di panel Galeri
            currentPanel = panel
            prefs.lastPanel = if (panel == Panel.GALERI) "galeri" else "keyboard"
            refreshSegmented(animate = true)
            renderNav()
        }
        pages.forEachIndexed { idx, p -> p.visibility = if (idx == i) View.VISIBLE else View.GONE }
        refreshNavSelection()
        if (::fab.isInitialized) {
            fab.visibility = if (i == pageOffset(Panel.GALERI)) View.VISIBLE else View.GONE
        }
        if (panel == Panel.GALERI) {
            refreshGallery()
            maybeExplainGalleryPermission()
        }
        // transisi halaman: spring spasial ringan (naik + memudar), mati bila animasi sistem mati
        if (changed && pages[i].width > 0 && animatorScale() > 0f) {
            val page = pages[i]
            page.alpha = 0f
            page.translationY = dpF(14f)
            page.animate().alpha(1f).translationY(0f).setDuration(320)
                .setInterpolator(OvershootInterpolator(0.9f)).start()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("panel", if (currentPanel == Panel.GALERI) "galeri" else "keyboard")
        outState.putInt("keyboardTab", keyboardTab)
        outState.putInt("galleryTab", galleryTab)
        outState.putIntArray("scroll", IntArray(pages.size) { pages[it].scrollY })
    }

    // ---------------------------------------------------------------- cari

    private fun buildSearch() {
        val results = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(card, radiusCard, hair)
            elevation = dpF(if (dark) 0f else 1f)
            roundedOutline(radiusCard)
            setPadding(dp(16), dp(6), dp(16), dp(6))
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
            contentDescription = "Cari pengaturan"
            minHeight = dp(56)
            setPadding(dp(50), dp(14), dp(50), dp(14))
            background = null
        }
        val searchWrap = FrameLayout(this).apply {
            background = rounded(card, radiusCard, hair)
            elevation = dpF(if (dark) 0f else 1f)
            roundedOutline(radiusCard)
        }
        searchWrap.addView(
            IconView(this, Icon.SEARCH).apply { tint = accent; iconSizeDp = 21f },
            FrameLayout.LayoutParams(dp(50), MATCH, Gravity.START or Gravity.CENTER_VERTICAL),
        )
        searchWrap.addView(box, FrameLayout.LayoutParams(MATCH, WRAP))
        val clear = label("×", 24f, sub, true).apply {
            gravity = Gravity.CENTER
            contentDescription = "Hapus pencarian"
            visibility = View.GONE
            background = rippleMasked(rounded(soft, radiusChip), radiusChip)
            setOnClickListener { box.setText("") }
        }
        searchWrap.addView(
            clear,
            FrameLayout.LayoutParams(dp(40), dp(40), Gravity.END or Gravity.CENTER_VERTICAL)
                .apply { rightMargin = dp(8) },
        )
        target.addView(searchWrap, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(14) })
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
                clear.visibility = if (on) View.VISIBLE else View.GONE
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
                    results.addView(
                        emptyState(
                            Icon.SEARCH, "Tidak ada yang cocok",
                            "Coba kata lain, misalnya \"getar\", \"suara\", atau \"tema\".",
                        ),
                        LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10); bottomMargin = dp(10) },
                    )
                }
                for (f in hits) {
                    val row = LinearLayout(this@SettingsActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        minimumHeight = dp(56)
                        setPadding(dp(4), dp(12), dp(4), dp(12))
                        background = rippleMasked(rounded(card, radiusControl), radiusControl)
                        setOnClickListener { jump(f) }
                    }
                    row.addView(label(f.title, 15f, ink, true), LinearLayout.LayoutParams(0, WRAP, 1f))
                    row.addView(label(keyboardTabSpecs[f.page].second + "  ›", 12f, accent, true))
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
            background = gradient(radiusBanner)
            roundedOutline(radiusBanner)
            elevation = dpF(if (dark) 0f else 3f)
            setPadding(dp(22), dp(22), dp(22), dp(20))
        }
        box.addView(HeroDecor(this), FrameLayout.LayoutParams(MATCH, MATCH))

        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(
            label("KEYBOARD OFFLINE  ✿  INDONESIA · INGGRIS · JEPANG", 11f, withAlpha(onAccent, 215), true)
                .apply { letterSpacing = 0.08f },
        )
        texts.addView(label("Anime Keyboard", 29f, onAccent, true).apply { setPadding(0, dp(6), 0, 0) })
        texts.addView(
            label("Emoji, kaomoji, mode ひらがな, saran kata, dan tema buatanmu sendiri.", 14f, withAlpha(onAccent, 228), false)
                .apply { setPadding(0, dp(5), dp(44), 0) },
        )

        // chip status: keadaan keyboard, tema aktif, versi, dan janji privasi
        val chipBg = if (onAccent == Color.WHITE) withAlpha(Color.WHITE, 58) else withAlpha(Color.BLACK, 34)
        fun heroChip(text: String): TextView = label(text, 12f, onAccent, true).apply {
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = rounded(chipBg, radiusChip)
        }
        val chips = FlowLayout(this).apply { hGap = dp(8); vGap = dp(8) }
        val status = heroChip("")
        chips.addView(status)
        chips.addView(heroChip("✿  Tema " + prefs.theme.name))
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            null
        }
        if (!version.isNullOrEmpty()) chips.addView(heroChip("Versi $version"))
        chips.addView(heroChip("Offline · tanpa izin internet"))
        texts.addView(chips, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(16) })
        setupRefresh.add {
            status.text = when {
                isKeyboardSelected() -> "●  Sedang dipakai"
                isKeyboardEnabled() -> "●  Aktif, belum dipilih"
                else -> "●  Belum diaktifkan"
            }
        }

        // pratinjau keyboard langsung di Beranda, mengikuti tema & bentuk tombol aktif
        val preview = ThemePreview(this).apply {
            theme = prefs.theme
            keyShape = prefs.keyShape
            keyBorder = prefs.keyBorder
            keyGapDp = prefs.keyGap
            keyAlpha = prefs.keyAlpha
            contentDescription = "Pratinjau keyboard tema " + prefs.theme.name
        }
        homePreview = preview
        val previewFrame = FrameLayout(this).apply {
            background = rounded(withAlpha(onAccent, 34), 20f)
            roundedOutline(20f)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        previewFrame.addView(preview, FrameLayout.LayoutParams(MATCH, dp(126)))
        texts.addView(previewFrame, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(16) })

        box.addView(texts, FrameLayout.LayoutParams(MATCH, WRAP))
        box.addView(
            IconView(this, Icon.SPARKLE).apply {
                tint = withAlpha(onAccent, 230)
                iconSizeDp = 32f
            },
            FrameLayout.LayoutParams(dp(42), dp(42), Gravity.TOP or Gravity.END),
        )
        col.addView(box, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    /** Aksi cepat di Beranda: lompat ke tab yang paling sering dibuka. */
    private fun buildQuickActions() {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val actions = listOf(
            Triple(Icon.PALETTE, "Tema", 1),
            Triple(Icon.KEYBOARD, "Keyboard", 2),
            Triple(Icon.TEXT, "Teks", 3),
        )
        actions.forEachIndexed { i, (icon, name, tab) ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                minimumHeight = dp(78)
                setPadding(dp(8), dp(14), dp(8), dp(12))
                background = rippleMasked(rounded(card, radiusCard, hair), radiusCard)
                elevation = dpF(if (dark) 0f else 1f)
                roundedOutline(radiusCard)
                contentDescription = "Buka tab $name"
                setOnClickListener { selectTab(tab) }
            }
            val badge = FrameLayout(this).apply { background = rounded(soft, 14f) }
            badge.addView(
                IconView(this, icon).apply { tint = accent; iconSizeDp = 20f },
                FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER),
            )
            cell.addView(badge, LinearLayout.LayoutParams(dp(38), dp(38)))
            cell.addView(label(name, 13.5f, ink, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, 0)
            })
            row.addView(
                cell,
                LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                    if (i > 0) leftMargin = dp(10)
                },
            )
        }
        col.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
    }

    /** Banner gradien di atas tab selain Beranda: judul, deskripsi singkat, dan chip opsional. */
    private fun tabHeader(title: String, desc: String, chip: String? = null) {
        val box = FrameLayout(this).apply {
            background = gradient(radiusBanner)
            roundedOutline(radiusBanner)
            elevation = dpF(if (dark) 0f else 2f)
            setPadding(dp(22), dp(20), dp(22), dp(19))
        }
        box.addView(HeroDecor(this), FrameLayout.LayoutParams(MATCH, MATCH))
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(label(title, 25f, onAccent, true))
        texts.addView(
            label(desc, 14f, withAlpha(onAccent, 225), false)
                .apply { setPadding(0, dp(4), dp(40), 0) },
        )
        if (chip != null) {
            val chipBg = if (onAccent == Color.WHITE) withAlpha(Color.WHITE, 60) else withAlpha(Color.BLACK, 36)
            texts.addView(
                label(chip, 12f, onAccent, true).apply {
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                    background = rounded(chipBg, radiusChip)
                },
                LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(12) },
            )
        }
        box.addView(texts, FrameLayout.LayoutParams(MATCH, WRAP))
        col.addView(box, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    /** Judul kelompok (ikon, nama, deskripsi singkat) di atas kartu, lalu kartu baru jadi tempat baris berikutnya. */
    private fun section(
        title: String,
        icon: Icon? = null,
        collapsible: Boolean = false,
        desc: String? = null,
    ) {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), if (col.childCount == 0) dp(8) else dp(26), dp(4), dp(10))
        }
        if (icon != null) {
            val badge = FrameLayout(this).apply { background = rounded(soft, 13f) }
            badge.addView(
                IconView(this, icon).apply {
                    tint = accent
                    iconSizeDp = 18f
                },
                FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER),
            )
            header.addView(badge, LinearLayout.LayoutParams(dp(36), dp(36)).apply { rightMargin = dp(12) })
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(label(title, 17f, ink, true))
        if (desc != null) {
            texts.addView(label(desc, 13f, sub, false).apply { setPadding(0, dp(2), 0, 0) })
        }
        header.addView(texts, LinearLayout.LayoutParams(0, WRAP, 1f))

        col.addView(header, LinearLayout.LayoutParams(MATCH, WRAP))
        reg(header, title, desc)
        val cardView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(card, radiusCard, hair)
            elevation = dpF(if (dark) 0f else 1f)
            roundedOutline(radiusCard)
            setPadding(dp(18), dp(6), dp(18), dp(6))
        }
        col.addView(cardView, LinearLayout.LayoutParams(MATCH, WRAP))
        target = cardView
        if (collapsible) {
            // kartu dilipat dulu; ketuk judulnya untuk membuka
            cardView.visibility = View.GONE
            cardView.tag = header
            val toggle = label("+", 20f, accent, true).apply {
                gravity = Gravity.CENTER
                background = rounded(soft, radiusChip)
            }
            header.addView(toggle, LinearLayout.LayoutParams(dp(34), dp(34)).apply { leftMargin = dp(10) })
            header.minimumHeight = dp(52)
            header.contentDescription = "$title, ketuk untuk membuka atau menutup"
            header.setOnClickListener {
                val open = cardView.visibility != View.VISIBLE
                cardView.visibility = if (open) View.VISIBLE else View.GONE
                toggle.text = if (open) "\u2212" else "+"
                if (open) {
                    cardView.alpha = 0f
                    cardView.animate().alpha(1f).setDuration(200).start()
                }
            }
        }
    }

    /** Judul kecil di dalam kartu untuk memecah daftar panjang jadi kelompok yang jelas. */
    private fun subHeader(title: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, if (target.childCount == 0) dp(12) else dp(20), 0, dp(4))
        }
        row.addView(
            View(this).apply { background = gradient(2f) },
            LinearLayout.LayoutParams(dp(4), dp(16)).apply { rightMargin = dp(10) },
        )
        row.addView(label(title.uppercase(), 12f, accent, true).apply { letterSpacing = 0.07f })
        row.tag = "subheader"
        target.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
        reg(row, title, null)
    }

    private fun addRow(v: View, into: LinearLayout = target) {
        // tanpa garis pemisah tepat di bawah subjudul kelompok
        if (into.childCount > 0 && into.getChildAt(into.childCount - 1).tag != "subheader") {
            into.addView(
                View(this).apply { setBackgroundColor(withAlpha(hair, 190)) },
                LinearLayout.LayoutParams(MATCH, dp(1)),
            )
        }
        into.addView(v, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun note(text: String) {
        target.addView(
            label(text, 13f, sub, false).apply {
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = rounded(soft, radiusControl)
            },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8); bottomMargin = dp(8) },
        )
    }

    private fun tip(title: String, desc: String) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            minimumHeight = dp(56)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(12))
        }
        box.addView(label(title, 14.5f, ink, true))
        box.addView(label(desc, 13f, sub, false).apply { setPadding(0, dp(2), 0, 0) })
        addRow(box)
    }

    private fun pill(text: String, filled: Boolean, danger: Boolean = false, onClick: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 14f
            gravity = Gravity.CENTER
            minHeight = dp(52)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(
                when {
                    danger -> this@SettingsActivity.danger
                    filled -> onPrimary
                    else -> onSecondaryContainer
                },
            )
            setPadding(dp(16), dp(12), dp(16), dp(12))
            val bg = when {
                danger -> rounded(dangerSoft, radiusFull)
                filled -> rounded(primary, radiusFull)
                else -> rounded(secondaryContainer, radiusFull)
            }
            background = rippleMasked(bg, radiusFull)
            // tombol M3 Expressive bermorf dari pil ke kotak membulat 12 saat ditekan
            setOnTouchListener { _, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> morphRadius(bg, radiusFull, radius12)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        morphRadius(bg, radius12, radiusFull)
                }
                false
            }
            setOnClickListener { onClick() }
        }

    private fun switchRow(title: String, subtitle: String?, value: Boolean, onChange: (Boolean) -> Unit) {
        val sw = Switch(this).apply {
            contentDescription = title
            isChecked = value
            // ukuran switch M3 52x32, target sentuh barisnya tetap >= 48dp
            switchMinWidth = dp(52)
            minimumHeight = dp(48)
            thumbTintList = states(onPrimary, sub)
            trackTintList = states(primary, trackOff)
            setOnCheckedChangeListener { _, checked -> onChange(checked) }
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(label(title, 15f, ink, true))
        if (subtitle != null) texts.addView(label(subtitle, 13f, sub, false).apply { setPadding(0, dp(2), 0, 0) })
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(60)
            setPadding(dp(2), dp(11), dp(2), dp(11))
            background = rippleMasked(rounded(card, radiusControl), radiusControl)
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
        val valueView = label("$value$suffix", 13f, accent, true).apply {
            gravity = Gravity.CENTER
            minWidth = dp(58)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = rounded(soft, radiusChip)
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(label(title, 15f, ink, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        head.addView(valueView)
        val seek = SeekBar(this).apply {
            contentDescription = title
            minimumHeight = dp(48)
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
            setPadding(0, dp(14), 0, dp(8))
        }
        box.addView(head)
        box.addView(seek, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(2) })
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

        val chipBgs = HashMap<TextView, GradientDrawable>()
        fun refresh(animate: Boolean = false) {
            for ((tv, id) in views) {
                val on = id == selected
                tv.isSelected = on
                tv.setTextColor(if (on) onPrimary else ink)
                tv.setTypeface(if (on) AppFont.bold(this) else AppFont.get(this), Typeface.NORMAL)
                val targetRadius = if (on) radiusFull else radius12
                val existing = chipBgs[tv]
                if (existing == null) {
                    chipBgs[tv] = morphBackground(
                        tv, if (on) primary else surfaceContainerHigh, targetRadius,
                    )
                } else {
                    existing.setColor(if (on) primary else surfaceContainerHigh)
                    if (animate) {
                        morphRadius(existing, if (on) radius12 else radiusFull, targetRadius)
                    } else {
                        existing.cornerRadius = dpF(targetRadius)
                    }
                }
            }
        }

        for ((id, text) in options) {
            val tv = TextView(this).apply {
                this.text = text
                textSize = 14f
                gravity = Gravity.CENTER
                minHeight = dp(48)
                contentDescription = "$title: $text"
                setPadding(dp(16), dp(10), dp(16), dp(10))
                setOnClickListener {
                    if (selected != id) {
                        selected = id
                        refresh(animate = true)
                        onSelect(id)
                    }
                }
            }
            views.add(tv to id)
            flow.addView(tv)
        }
        refresh()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(14), 0, dp(14))
        }
        box.addView(label(title, 15f, ink, true))
        box.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        addRow(box)
        reg(box, title, options.joinToString(" ") { it.second })
    }

    /** Baris yang bisa diketuk dengan panah di kanan. Mengembalikan TextView ringkasan di kanan. */
    private fun linkRow(title: String, summary: String, danger: Boolean = false, onClick: () -> Unit): TextView {
        val summaryView = label(summary, 13f, if (danger) this.danger else accent, true).apply {
            if (summary.length <= 14) {
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(5), dp(10), dp(5))
                background = rounded(if (danger) dangerSoft else soft, radiusChip)
            } else {
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
            }
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(60)
            contentDescription = title
            if (danger) {
                setPadding(dp(14), dp(13), dp(14), dp(13))
                background = rippleMasked(rounded(dangerSoft, radiusControl), radiusControl)
            } else {
                setPadding(dp(2), dp(12), dp(2), dp(12))
                background = rippleMasked(rounded(card, radiusControl), radiusControl)
            }
            setOnClickListener { onClick() }
        }
        row.addView(
            label(title, 15f, if (danger) this.danger else ink, true),
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(10) },
        )
        row.addView(summaryView)
        row.addView(
            label("›", 18f, if (danger) this.danger else sub, true).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(dp(26), dp(26)).apply { leftMargin = dp(6) },
        )
        if (danger) {
            target.addView(
                row,
                LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8); bottomMargin = dp(8) },
            )
        } else {
            addRow(row)
        }
        reg(row, title, summary)
        return summaryView
    }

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
            val descView = label("", 12.5f, sub, false).apply { setPadding(0, dp(2), 0, 0) }
            val action1 = pill(button, true) { action() }.apply {
                minHeight = dp(48)
                setPadding(dp(16), dp(8), dp(16), dp(8))
                textSize = 13.5f
            }
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(titleView)
            texts.addView(descView)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(64)
                setPadding(0, dp(11), 0, dp(11))
            }
            row.addView(badge, LinearLayout.LayoutParams(dp(36), dp(36)).apply { rightMargin = dp(12) })
            row.addView(texts, LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(8) })
            row.addView(action1)
            addRow(row)

            setupRefresh.add {
                val ok = done()
                badge.text = if (ok) "✓" else number.toString()
                badge.setTextColor(if (ok) onAccent else accent)
                badge.background = if (ok) gradient(18f) else rounded(soft, 18f)
                titleView.setTextColor(if (ok) sub else ink)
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

        val tryField = inputField("Coba ketik di sini", lines = 2).apply {
            contentDescription = "Kolom coba ketik"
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
            .show().also { styleDialog(it) }
    }

    // ------------------------------------------------------------ teks pintas

    private fun renderShortcuts() {
        val box = shortcutHolder ?: return
        box.removeAllViews()
        val list = prefs.shortcuts
        if (list.isEmpty()) {
            box.addView(
                emptyState(
                    Icon.GO, "Belum ada teks pintas",
                    "Tambahkan pemicu seperti ;nim di bawah, lalu ketik pemicunya + spasi di keyboard.",
                ),
                LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) },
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
                    setPadding(0, dp(3), 0, 0)
                },
            )
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(60)
                setPadding(dp(14), dp(10), dp(10), dp(10))
                background = rounded(bgColor, radiusControl, hair)
            }
            row.addView(texts, LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(8) })
            row.addView(
                label("Hapus", 13f, danger, true).apply {
                    gravity = Gravity.CENTER
                    minHeight = dp(48)
                    contentDescription = "Hapus teks pintas ${item.first}"
                    setPadding(dp(14), dp(8), dp(14), dp(8))
                    background = rippleMasked(rounded(dangerSoft, 14f), 14f)
                    setOnClickListener {
                        val now = prefs.shortcuts.toMutableList()
                        if (i < now.size) now.removeAt(i)
                        prefs.shortcuts = now
                        renderShortcuts()
                    }
                },
            )
            box.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        }
        AppFont.apply(box)
    }

    private fun buildShortcutForm() {
        val trigger = inputField(";nim").apply {
            textSize = 14f
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            contentDescription = "Pemicu teks pintas"
        }
        val text = inputField("Teks yang ditempel", lines = 2).apply {
            textSize = 14f
            contentDescription = "Isi teks pintas"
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
        subHeader("Pratinjau dan pilihan tema")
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
            homePreview?.let {
                it.theme = prefs.theme
                it.keyShape = prefs.keyShape
                it.keyBorder = prefs.keyBorder
                it.keyGapDp = prefs.keyGap
                it.keyAlpha = prefs.keyAlpha
            }
        }
        preview.contentDescription = "Pratinjau keyboard tema " + prefs.theme.name
        val previewFrame = FrameLayout(this).apply {
            background = rounded(bgColor, 20f, hair)
            roundedOutline(20f)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        previewFrame.addView(preview, FrameLayout.LayoutParams(MATCH, dp(146)))
        target.addView(previewFrame, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })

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
                gravity = Gravity.CENTER
                minHeight = dp(50)
                setPadding(dp(16), dp(11), dp(16), dp(11))
                setOnClickListener {
                    if (t.id != prefs.themeId) {
                        prefs.themeId = t.id
                        // buat ulang layar supaya aksen aplikasi mengikuti tema baru;
                        // tab dan posisi gulir dipulihkan dari savedInstanceState
                        recreate()
                    } else {
                        preview.theme = t
                        refreshSwatches()
                        refreshEditor()
                    }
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
                tv.isSelected = selected
                tv.contentDescription = "Tema " + t.name + if (selected) ", sedang dipakai" else ""
                tv.setTextColor(t.text)
                tv.setTypeface(if (selected) AppFont.bold(this) else AppFont.get(this), Typeface.NORMAL)
                tv.background = rippleMasked(
                    GradientDrawable().apply {
                        cornerRadius = dpF(radiusControl)
                        setColor(t.background)
                        setStroke(dp(if (selected) 3 else 1), if (selected) t.accent else t.hint)
                    },
                    radiusControl,
                )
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
        subHeader("Tema otomatis")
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

        subHeader("Editor dan berbagi tema")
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
                    setStroke(dp(1), hair)
                }
            }
        }

        fun row(name: String, getter: () -> Int, setter: (Int) -> Unit) {
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(56)
                setPadding(dp(2), dp(10), dp(2), dp(10))
                background = rippleMasked(rounded(card, radiusControl), radiusControl)
                contentDescription = "Ubah warna $name"
            }
            val dot = View(this)
            dots.add(dot to getter)
            line.addView(dot, LinearLayout.LayoutParams(dp(32), dp(32)).apply { rightMargin = dp(14) })
            line.addView(label(name, 14.5f, ink, false), LinearLayout.LayoutParams(0, WRAP, 1f))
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
        val input = inputField("Nama tema").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            filters = arrayOf(InputFilter.LengthFilter(24))
            setSingleLine()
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
            .show().also { styleDialog(it) }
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
                        .show().also { styleDialog(it) }
                }
            }
            .show().also { styleDialog(it) }
    }

    private fun copyThemeCode(t: KeyTheme) {
        val code = Themes.encode(t)
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Kode tema Anime Keyboard", code))
        toast("Kode tema disalin")
    }

    private fun importThemeCode() {
        val input = inputField("AKB1:FFF0F5,FFFFFF,FFDCE7,...", lines = 2)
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
            .show().also { styleDialog(it) }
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
        val swatch = View(this).apply {
            setBackgroundColor(initial)
            roundedOutline(radiusControl)
        }
        box.addView(swatch, LinearLayout.LayoutParams(MATCH, dp(56)))

        val hex = inputField("#RRGGBB").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            filters = arrayOf(InputFilter.LengthFilter(7))
            setSingleLine()
            contentDescription = "Kode warna hex"
            setText(String.format("#%06X", 0xFFFFFF and initial))
        }

        fun slider(label: String, max: Int, value: Int): SeekBar {
            box.addView(label(label, 13f, ink, true).apply { setPadding(0, dp(12), 0, 0) })
            val s = SeekBar(this).apply {
                contentDescription = label
                minimumHeight = dp(48)
                this.max = max
                progress = value
                progressTintList = ColorStateList.valueOf(accent)
                thumbTintList = ColorStateList.valueOf(accent)
                progressBackgroundTintList = ColorStateList.valueOf(trackOff)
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
            .show().also { styleDialog(it) }
    }


    // ------------------------------------------------------------ panel Galeri

    /**
     * Empat halaman panel Galeri: Foto (galeri perangkat + pilihan manual),
     * Wajah (pengelompokan per orang), Album (folder MediaStore), Favorit.
     */
    private fun buildGalleryPages() {
        // ---- Foto
        startPage()
        tabHeader(
            "Galeri",
            "Foto perangkatmu dan pilihan manual, dikelompokkan per wajah — semua offline.",
            chip = "✿  Offline · tanpa izin internet",
        )
        section("Foto", Icon.IMAGE, desc = "Terbaru dulu. Ketuk untuk melihat besar, tahan lama untuk aksi.")
        val access = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        accessBox = access
        target.addView(access, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        val filterRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val filterChips = ArrayList<Pair<TextView, Boolean>>()
        fun refreshFilterChips(animate: Boolean) {
            for ((tv, favOnly) in filterChips) {
                val on = galleryFilterFav == favOnly
                tv.isSelected = on
                tv.setTextColor(if (on) onPrimary else ink)
                val targetRadius = if (on) radiusFull else radius12
                val existing = tv.tag as? GradientDrawable
                if (existing == null) {
                    tv.tag = morphBackground(tv, if (on) primary else surfaceContainerHigh, targetRadius)
                } else {
                    existing.setColor(if (on) primary else surfaceContainerHigh)
                    if (animate) {
                        morphRadius(existing, if (on) radius12 else radiusFull, targetRadius)
                    } else {
                        existing.cornerRadius = dpF(targetRadius)
                    }
                }
            }
        }
        for ((favOnly, text) in listOf(false to "Semua", true to "Favorit")) {
            val chip = label(text, 14f, ink, true).apply {
                gravity = Gravity.CENTER
                minHeight = dp(48)
                contentDescription = "Filter foto: $text"
                setPadding(dp(20), dp(10), dp(20), dp(10))
                setOnClickListener {
                    if (galleryFilterFav != favOnly) {
                        galleryFilterFav = favOnly
                        photoShowLimit = 120
                        refreshFilterChips(animate = true)
                        refreshGallery()
                    }
                }
            }
            filterChips.add(chip to favOnly)
            filterRow.addView(
                chip,
                LinearLayout.LayoutParams(WRAP, WRAP).apply { if (favOnly) leftMargin = dp(8) },
            )
        }
        refreshFilterChips(animate = false)
        target.addView(filterRow, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        photoGrid = grid
        target.addView(grid, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        target.addView(
            pill("Pilih foto manual", false) { pickGalleryPhotos() },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(14); bottomMargin = dp(6) },
        )
        note(
            "Izin galeri hanya dipakai membaca foto di perangkat ini untuk ditampilkan " +
                "dan dikelompokkan per wajah secara offline. Tidak ada foto yang dikirim " +
                "ke mana pun (aplikasi tidak punya izin internet), dan izinnya bisa " +
                "dicabut kapan saja dari pengaturan sistem. Tanpa izin, kamu tetap bisa " +
                "memilih foto manual lewat tombol di atas.",
        )

        // ---- Wajah
        startPage()
        tabHeader("Wajah", "Foto terkelompok per orang, dipindai langsung di perangkat.")
        section("Pindai wajah", Icon.FACE, desc = "Orang yang sama dikelompokkan otomatis, bisa kamu koreksi.")
        val summary = label("", 14f, onPrimaryContainer, true).apply {
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(primaryContainer, radius20)
        }
        faceSummary = summary
        target.addView(summary, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            visibility = View.GONE
            contentDescription = "Kemajuan pindai wajah"
            progressTintList = ColorStateList.valueOf(primary)
            progressBackgroundTintList = ColorStateList.valueOf(surfaceContainerHigh)
        }
        scanProgress = progress
        target.addView(progress, LinearLayout.LayoutParams(MATCH, dp(8)).apply { topMargin = dp(12) })
        val status = label("", 13f, sub, false).apply { visibility = View.GONE }
        scanStatus = status
        target.addView(status, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
        val scanBtn = pill("Pindai wajah", true) { startFaceScan(full = false) }
        scanButton = scanBtn
        target.addView(scanBtn, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        val cancelBtn = pill("Batalkan pindai", false) { scanCancelled = true }.apply {
            visibility = View.GONE
        }
        cancelScanButton = cancelBtn
        target.addView(cancelBtn, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        val autoMergeBtn = pill("Gabungkan otomatis", false) { runAutoMerge() }.apply {
            contentDescription =
                "Gabungkan otomatis kelompok orang yang sama yang terpecah"
        }
        autoMergeButton = autoMergeBtn
        target.addView(autoMergeBtn, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        note(
            "Pindai berjalan bertahap dari foto terbaru dan hanya memproses foto baru " +
                "atau yang berubah; hasil sebagian tetap tersimpan bila dibatalkan. " +
                "Wajah diproses di perangkat ini saja — data wajah (kelompok + vektor " +
                "wajah) disimpan lokal dan bisa dihapus di bawah. Akurasinya tidak " +
                "setara Google Photos: foto miring, gelap, atau wajah terlalu kecil " +
                "bisa meleset atau terlewat, jadi ada koreksi manual (beri nama, " +
                "gabungkan, keluarkan wajah dari kelompok). Kelompok orang sama yang " +
                "terpecah digabungkan otomatis di akhir pindai, atau kapan saja lewat " +
                "tombol \"Gabungkan otomatis\" tanpa pindai ulang; dua kelompok yang " +
                "sudah sama-sama diberi nama berbeda tidak akan digabung otomatis.",
        )
        section("Orang", Icon.FACE, desc = "Ketuk kelompok untuk melihat fotonya dan mengoreksinya.")
        val people = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        peopleGrid = people
        target.addView(people, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        target.addView(
            pill("Pindai ulang semua foto", false) { confirmFullRescan() },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(16) },
        )
        target.addView(
            pill("Hapus data wajah", false, danger = true) { confirmClearFaceData() },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8); bottomMargin = dp(6) },
        )

        // ---- Album
        startPage()
        tabHeader("Album", "Folder foto di perangkatmu, dari MediaStore.")
        section("Album perangkat", Icon.ALBUM, desc = "Ketuk album untuk melihat isinya di tab Foto.")
        val albums = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        albumGrid = albums
        target.addView(albums, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })

        // ---- Favorit
        startPage()
        tabHeader("Favorit", "Foto yang kamu tandai hati, terkumpul di satu tempat.")
        section("Foto favorit", Icon.HEART, desc = "Tahan lama foto di tab Foto untuk menandai atau melepas favorit.")
        val fav = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        favGrid = fav
        target.addView(fav, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
    }

    // ------------------------------------------------------- izin galeri

    private fun galleryAccess(): GalleryAccess {
        fun granted(permission: String) =
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        return when {
            Build.VERSION.SDK_INT >= 33 && granted(Manifest.permission.READ_MEDIA_IMAGES) ->
                GalleryAccess.FULL
            Build.VERSION.SDK_INT >= 34 &&
                granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ->
                GalleryAccess.PARTIAL
            Build.VERSION.SDK_INT < 33 &&
                granted(Manifest.permission.READ_EXTERNAL_STORAGE) ->
                GalleryAccess.FULL
            else -> GalleryAccess.NONE
        }
    }

    private fun galleryPermissionsToRequest(): Array<String> = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    /**
     * Jelaskan dulu sebelum dialog sistem, hanya saat panel Galeri dibuka
     * dan akses belum ada. Sekali per sesi supaya tidak mengganggu; tombol
     * di tab Foto tetap tersedia setelahnya.
     */
    private fun maybeExplainGalleryPermission() {
        if (galleryPermissionExplained) return
        if (!::galleryStore.isInitialized) return
        if (galleryAccess() != GalleryAccess.NONE) return
        galleryPermissionExplained = true
        val dialog = AlertDialog.Builder(this)
            .setTitle("Izinkan akses galeri?")
            .setMessage(
                "Supaya Galeri bisa menampilkan foto perangkatmu dan mengelompokkannya " +
                    "per wajah, aplikasi perlu izin membaca foto.\n\n" +
                    "Foto hanya dibaca dan diproses di perangkat ini, secara offline. " +
                    "Tidak ada yang dikirim ke mana pun, dan izin bisa dicabut kapan " +
                    "saja dari pengaturan sistem. Tanpa izin pun kamu tetap bisa " +
                    "memilih foto manual.",
            )
            .setPositiveButton("Beri akses") { _, _ -> requestGalleryPermission() }
            .setNegativeButton("Nanti saja", null)
            .show()
        styleDialog(dialog)
    }

    private fun requestGalleryPermission() {
        ActivityCompat.requestPermissions(
            this, galleryPermissionsToRequest(), galleryPermissionCode,
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != galleryPermissionCode) return
        devicePhotosLoaded = false
        refreshGallery()
        toast(
            when (galleryAccess()) {
                GalleryAccess.FULL -> "Akses galeri diberikan"
                GalleryAccess.PARTIAL -> "Akses sebagian: hanya foto pilihanmu yang tampil"
                GalleryAccess.NONE -> "Tanpa izin galeri, foto manual tetap bisa dipilih"
            },
        )
    }

    /** Muat daftar foto MediaStore di thread latar (sekali per perubahan izin). */
    private fun ensureDevicePhotos() {
        if (devicePhotosLoaded || devicePhotosLoading) return
        if (galleryAccess() == GalleryAccess.NONE) {
            devicePhotos = emptyList()
            devicePhotosLoaded = true
            return
        }
        devicePhotosLoading = true
        Thread {
            val photos = MediaGallery.queryPhotos(this)
            runOnUiThread {
                devicePhotos = photos
                devicePhotosLoaded = true
                devicePhotosLoading = false
                refreshGallery()
            }
        }.start()
    }

    /**
     * Semua foto yang tampil di Galeri: pilihan manual di depan, lalu foto
     * perangkat terbaru dulu, tanpa duplikat dan tanpa yang disembunyikan.
     */
    private fun allGalleryPhotos(): List<GalleryPhoto> {
        val manual = galleryStore.load()
        val seen = HashSet<String>()
        val out = ArrayList<GalleryPhoto>()
        for (p in manual) {
            if (galleryStore.isHidden(p.uri)) continue
            if (seen.add(p.uri)) {
                out.add(p.copy(favorite = galleryStore.isFavorite(p.uri)))
            }
        }
        for (d in devicePhotos) {
            if (galleryStore.isHidden(d.uri)) continue
            if (albumFilterId != null && d.bucketId != albumFilterId) continue
            if (seen.add(d.uri)) {
                out.add(
                    GalleryPhoto(
                        uri = d.uri,
                        favorite = galleryStore.isFavorite(d.uri),
                        addedAt = d.dateModified,
                    ),
                )
            }
        }
        return out
    }

    private fun isManualPhoto(uri: String): Boolean =
        galleryStore.load().any { it.uri == uri }

    /** Gambar ulang seluruh panel Galeri dari keadaan terbaru. */
    private fun refreshGallery() {
        if (!::galleryStore.isInitialized) return
        ensureDevicePhotos()
        renderAccessBox()
        val photos = allGalleryPhotos()
        photoGrid?.let { grid ->
            grid.removeAllViews()
            val shown = if (galleryFilterFav) photos.filter { it.favorite } else photos
            if (shown.isEmpty()) {
                grid.addView(
                    emptyState(
                        Icon.IMAGE,
                        when {
                            galleryFilterFav -> "Belum ada favorit di sini"
                            albumFilterId != null -> "Album ini kosong di aplikasi"
                            galleryAccess() == GalleryAccess.NONE -> "Galeri masih kosong"
                            devicePhotosLoading -> "Memuat foto perangkat…"
                            else -> "Tidak ada foto di perangkat"
                        },
                        when {
                            galleryFilterFav -> "Tahan lama sebuah foto lalu pilih \"Tandai favorit\"."
                            albumFilterId != null -> "Foto album ini mungkin disembunyikan dari galeri aplikasi."
                            galleryAccess() == GalleryAccess.NONE ->
                                "Beri akses galeri di atas, atau ketuk + untuk memilih foto manual."
                            else -> "Foto yang kamu ambil nanti akan muncul di sini."
                        },
                    ),
                    LinearLayout.LayoutParams(MATCH, WRAP),
                )
            } else {
                fillPhotoGrid(grid, shown.take(photoShowLimit))
                if (shown.size > photoShowLimit) {
                    grid.addView(
                        pill("Muat lagi (${shown.size - photoShowLimit} foto lagi)", false) {
                            photoShowLimit += 120
                            refreshGallery()
                        },
                        LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) },
                    )
                }
            }
            AppFont.apply(grid)
        }
        favGrid?.let { grid ->
            grid.removeAllViews()
            val favs = photos.filter { it.favorite }
            if (favs.isEmpty()) {
                grid.addView(
                    emptyState(
                        Icon.HEART, "Belum ada foto favorit",
                        "Tahan lama foto di tab Foto, lalu pilih \"Tandai favorit\".",
                    ),
                    LinearLayout.LayoutParams(MATCH, WRAP),
                )
            } else {
                fillPhotoGrid(grid, favs.take(photoShowLimit))
            }
            AppFont.apply(grid)
        }
        renderAlbums()
        renderPeople()
        updateFaceSummary()
    }

    /** Kotak status akses galeri + filter album aktif di tab Foto. */
    private fun renderAccessBox() {
        val box = accessBox ?: return
        box.removeAllViews()
        val access = galleryAccess()
        val (text, button) = when (access) {
            GalleryAccess.FULL ->
                "${devicePhotos.size} foto di perangkat terbaca. Pindai wajah ada di tab Wajah." to null
            GalleryAccess.PARTIAL ->
                "Akses sebagian: hanya foto yang kamu izinkan yang tampil. " +
                    "Ubah pilihan untuk menambah foto." to "Ubah pilihan foto"
            GalleryAccess.NONE ->
                "Aplikasi belum punya akses galeri. Beri akses supaya foto perangkat " +
                    "tampil dan bisa dikelompokkan per wajah, atau pilih foto manual." to
                    "Beri akses galeri"
        }
        box.addView(
            label(text, 13.5f, onPrimaryContainer, false).apply {
                setPadding(dp(16), dp(12), dp(16), dp(12))
                background = rounded(primaryContainer, radius20)
            },
            LinearLayout.LayoutParams(MATCH, WRAP),
        )
        if (button != null) {
            box.addView(
                pill(button, true) { requestGalleryPermission() },
                LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) },
            )
        }
        if (albumFilterId != null) {
            box.addView(
                pill("Album: ${albumFilterName ?: ""} — ketuk untuk tampilkan semua", false) {
                    albumFilterId = null
                    albumFilterName = null
                    photoShowLimit = 120
                    refreshGallery()
                },
                LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) },
            )
        }
        AppFont.apply(box)
    }

    private fun renderAlbums() {
        val grid = albumGrid ?: return
        grid.removeAllViews()
        if (galleryAccess() == GalleryAccess.NONE) {
            grid.addView(
                emptyState(
                    Icon.ALBUM, "Album butuh akses galeri",
                    "Beri akses galeri di tab Foto supaya folder foto perangkatmu " +
                        "muncul di sini. Foto pilihan manual tetap ada di tab Foto.",
                ),
                LinearLayout.LayoutParams(MATCH, WRAP),
            )
            AppFont.apply(grid)
            return
        }
        val albums = MediaGallery.albums(devicePhotos)
        if (albums.isEmpty()) {
            grid.addView(
                emptyState(
                    Icon.ALBUM,
                    if (devicePhotosLoading) "Memuat album…" else "Belum ada album",
                    "Folder foto di perangkatmu akan muncul di sini.",
                ),
                LinearLayout.LayoutParams(MATCH, WRAP),
            )
            AppFont.apply(grid)
            return
        }
        var row: LinearLayout? = null
        albums.forEachIndexed { i, album ->
            if (i % 2 == 0) {
                row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                grid.addView(
                    row,
                    LinearLayout.LayoutParams(MATCH, WRAP).apply { if (i > 0) topMargin = dp(10) },
                )
            }
            row?.addView(
                albumTile(album),
                LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                    if (i % 2 > 0) leftMargin = dp(10)
                },
            )
        }
        if (albums.size % 2 != 0) {
            row?.addView(View(this), LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(10) })
        }
        AppFont.apply(grid)
    }

    private fun albumTile(album: DeviceAlbum): LinearLayout {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(card, radius20, hair)
            roundedOutline(radius20)
            contentDescription = "Album ${album.name}, ${album.count} foto"
            setOnClickListener {
                albumFilterId = album.bucketId
                albumFilterName = album.name
                photoShowLimit = 120
                refreshGallery()
                selectTab(pageOffset(Panel.GALERI))
            }
        }
        val img = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = null
            setBackgroundColor(surfaceContainerHigh)
        }
        tile.addView(img, LinearLayout.LayoutParams(MATCH, dp(104)))
        loadThumb(album.coverUri, img, View(this))
        tile.addView(
            label(album.name, 15f, ink, true).apply {
                setPadding(dp(14), dp(10), dp(14), 0)
                maxLines = 1
            },
        )
        tile.addView(
            label("${album.count} foto", 13f, sub, false).apply {
                setPadding(dp(14), dp(2), dp(14), dp(12))
            },
        )
        return tile
    }

    // ---------------------------------------------------------- tab Wajah

    private fun updateFaceSummary() {
        val label = faceSummary ?: return
        if (!::faceStore.isInitialized) return
        val scanned = faceStore.scanned()
        val faces = faceStore.faces()
        val groups = faceStore.groups()
        val total = allGalleryPhotos().size
        label.text = when {
            scanning -> "Sedang memindai wajah… hasil sebagian langsung tersimpan."
            faces.isEmpty() && scanned.isEmpty() ->
                "$total foto siap dipindai. Ketuk \"Pindai wajah\" untuk mengelompokkan per orang."
            else -> {
                val skipped = scanned.values.sumOf { it.skipped }
                "${scanned.size} dari $total foto sudah dipindai · ${faces.size} wajah · " +
                    "${groups.size} orang" +
                    if (skipped > 0) " · $skipped wajah dilewati (kecil/miring)" else ""
            }
        }
    }

    private fun renderPeople() {
        val grid = peopleGrid ?: return
        grid.removeAllViews()
        if (!::faceStore.isInitialized) return
        val groups = faceStore.groups()
            .sortedByDescending { faceStore.facesOfGroup(it.id).size }
        if (groups.isEmpty()) {
            grid.addView(
                emptyState(
                    Icon.FACE, "Belum ada kelompok orang",
                    "Pindai wajah dulu; orang yang sama akan terkumpul di sini " +
                        "dengan foto sampul wajahnya.",
                ),
                LinearLayout.LayoutParams(MATCH, WRAP),
            )
            AppFont.apply(grid)
            return
        }
        var row: LinearLayout? = null
        groups.forEachIndexed { i, group ->
            if (i % 3 == 0) {
                row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                grid.addView(
                    row,
                    LinearLayout.LayoutParams(MATCH, WRAP).apply { if (i > 0) topMargin = dp(14) },
                )
            }
            row?.addView(
                personTile(group),
                LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                    if (i % 3 > 0) leftMargin = dp(10)
                },
            )
        }
        val rest = groups.size % 3
        if (rest != 0) {
            repeat(3 - rest) {
                row?.addView(View(this), LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(10) })
            }
        }
        AppFont.apply(grid)
    }

    private fun personTile(group: PersonGroup): LinearLayout {
        val faces = faceStore.facesOfGroup(group.id)
        val name = group.name.ifEmpty { "Belum diberi nama" }
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            contentDescription = "$name, ${faces.size} wajah"
            setOnClickListener { showPerson(group) }
        }
        val cover = FrameLayout(this).apply {
            background = rounded(primaryContainer, radiusFull)
            roundedOutline(radiusFull)
        }
        val img = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = null
        }
        cover.addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
        val placeholder = IconView(this, Icon.FACE).apply {
            tint = onPrimaryContainer
            iconSizeDp = 30f
        }
        cover.addView(placeholder, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER))
        tile.addView(cover, LinearLayout.LayoutParams(dp(84), dp(84)))
        faces.firstOrNull()?.let { loadFaceCrop(it, img, placeholder) }
        tile.addView(
            label(name, 14f, ink, true).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(dp(4), dp(8), dp(4), 0)
            },
        )
        tile.addView(
            label("${faces.map { it.photoUri }.distinct().size} foto", 12.5f, sub, false).apply {
                gravity = Gravity.CENTER
            },
        )
        return tile
    }

    /** Crop wajah dari foto aslinya untuk sampul kelompok/ubin wajah. */
    private fun loadFaceCrop(face: FaceRecord, img: ImageView, placeholder: View) {
        img.tag = face.id
        faceCropCache[face.id]?.let {
            img.setImageBitmap(it)
            placeholder.visibility = View.GONE
            return
        }
        Thread {
            val bmp = decodeGalleryBitmap(this, Uri.parse(face.photoUri), 640)
            val crop = bmp?.let { src ->
                val padX = (face.box[2] - face.box[0]) * 0.35f
                val padY = (face.box[3] - face.box[1]) * 0.35f
                val left = ((face.box[0] - padX) * src.width).toInt().coerceIn(0, src.width - 1)
                val top = ((face.box[1] - padY) * src.height).toInt().coerceIn(0, src.height - 1)
                val right = ((face.box[2] + padX) * src.width).toInt().coerceIn(left + 1, src.width)
                val bottom = ((face.box[3] + padY) * src.height).toInt().coerceIn(top + 1, src.height)
                try {
                    Bitmap.createBitmap(src, left, top, right - left, bottom - top)
                } catch (e: Exception) {
                    null
                }
            }
            runOnUiThread {
                if (crop != null) {
                    if (faceCropCache.size > 80) faceCropCache.clear()
                    faceCropCache[face.id] = crop
                    if (img.tag == face.id) {
                        img.setImageBitmap(crop)
                        placeholder.visibility = View.GONE
                    }
                }
            }
        }.start()
    }

    private fun showPerson(group: PersonGroup) {
        val faces = faceStore.facesOfGroup(group.id)
        if (faces.isEmpty()) {
            refreshGallery()
            return
        }
        val name = group.name.ifEmpty { "Belum diberi nama" }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(4))
        }
        content.addView(
            label(
                "${faces.size} wajah dari ${faces.map { it.photoUri }.distinct().size} foto. " +
                    "Ketuk wajah untuk melihat fotonya; tahan lama untuk mengeluarkannya " +
                    "dari kelompok ini.",
                13.5f, sub, false,
            ),
        )
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var row: LinearLayout? = null
        faces.forEachIndexed { i, face ->
            if (i % 3 == 0) {
                row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                grid.addView(
                    row,
                    LinearLayout.LayoutParams(MATCH, WRAP).apply { if (i > 0) topMargin = dp(8) },
                )
            }
            val tile = FrameLayout(this).apply {
                background = rounded(surfaceContainerHigh, radius20)
                roundedOutline(radius20)
                contentDescription = "Wajah $name"
                setOnClickListener {
                    showPhoto(
                        GalleryPhoto(
                            face.photoUri,
                            galleryStore.isFavorite(face.photoUri),
                            0L,
                        ),
                    )
                }
                setOnLongClickListener {
                    confirmRemoveFaceFromGroup(face, group)
                    true
                }
            }
            val img = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = null
            }
            tile.addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
            val placeholder = IconView(this, Icon.FACE).apply {
                tint = sub
                iconSizeDp = 24f
            }
            tile.addView(placeholder, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER))
            loadFaceCrop(face, img, placeholder)
            row?.addView(
                tile,
                LinearLayout.LayoutParams(0, dp(96), 1f).apply {
                    if (i % 3 > 0) leftMargin = dp(8)
                },
            )
        }
        val rest = faces.size % 3
        if (rest != 0) {
            repeat(3 - rest) {
                row?.addView(View(this), LinearLayout.LayoutParams(0, dp(96), 1f).apply { leftMargin = dp(8) })
            }
        }
        val scroll = ScrollView(this).apply { addView(grid) }
        content.addView(
            scroll,
            LinearLayout.LayoutParams(MATCH, dp(320)).apply { topMargin = dp(12) },
        )
        AppFont.apply(content)
        val dialog = AlertDialog.Builder(this)
            .setTitle(name)
            .setView(content)
            .setPositiveButton("Beri nama") { _, _ -> renamePerson(group) }
            .setNeutralButton("Gabungkan…") { _, _ -> mergePerson(group) }
            .setNegativeButton("Tutup", null)
            .show()
        styleDialog(dialog)
    }

    private fun renamePerson(group: PersonGroup) {
        val field = inputField("Nama orang ini").apply {
            setText(group.name)
            setSelection(text.length)
            contentDescription = "Nama orang"
        }
        val holder = LinearLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(field, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Beri nama")
            .setView(holder)
            .setPositiveButton("Simpan") { _, _ ->
                faceStore.renameGroup(group.id, field.text.toString())
                refreshGallery()
                toast("Nama disimpan")
            }
            .setNegativeButton("Batal", null)
            .show()
        styleDialog(dialog)
    }

    private fun mergePerson(group: PersonGroup) {
        val others = faceStore.groups().filter { it.id != group.id }
        if (others.isEmpty()) {
            toast("Belum ada kelompok lain untuk digabung")
            return
        }
        val labels = others.map { other ->
            val n = faceStore.facesOfGroup(other.id).size
            "${other.name.ifEmpty { "Belum diberi nama" }} ($n wajah)"
        }.toTypedArray()
        val dialog = AlertDialog.Builder(this)
            .setTitle("Gabungkan ke kelompok mana?")
            .setItems(labels) { _, which ->
                faceStore.mergeGroups(group.id, others[which].id)
                refreshGallery()
                toast("Kelompok digabungkan")
            }
            .setNegativeButton("Batal", null)
            .show()
        styleDialog(dialog)
    }

    private fun confirmRemoveFaceFromGroup(face: FaceRecord, group: PersonGroup) {
        val dialog = AlertDialog.Builder(this)
            .setTitle("Keluarkan wajah ini?")
            .setMessage(
                "Wajah ini dilepas dari kelompok \"${group.name.ifEmpty { "Belum diberi nama" }}\" " +
                    "dan menjadi kelompok sendiri. Foto aslinya tidak berubah.",
            )
            .setPositiveButton("Keluarkan") { _, _ ->
                faceStore.removeFaceFromGroup(face.id)
                refreshGallery()
                toast("Wajah dikeluarkan dari kelompok")
            }
            .setNegativeButton("Batal", null)
            .show()
        styleDialog(dialog)
    }

    private fun confirmFullRescan() {
        if (scanning) return
        val dialog = AlertDialog.Builder(this)
            .setTitle("Pindai ulang semua foto?")
            .setMessage(
                "Semua foto diproses lagi dari awal. Nama dan penggabungan kelompok " +
                    "yang sudah kamu buat akan hilang dan diganti hasil pindai baru.",
            )
            .setPositiveButton("Pindai ulang") { _, _ -> startFaceScan(full = true) }
            .setNegativeButton("Batal", null)
            .show()
        styleDialog(dialog)
    }

    private fun confirmClearFaceData() {
        if (scanning) {
            toast("Batalkan pindai dulu")
            return
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Hapus data wajah?")
            .setMessage(
                "Kelompok orang, vektor wajah, dan catatan pindai dihapus dari " +
                    "perangkat ini. Foto aslinya tidak ikut terhapus.",
            )
            .setPositiveButton("Hapus data wajah") { _, _ ->
                faceStore.clearAll()
                faceCropCache.clear()
                refreshGallery()
                toast("Data wajah dihapus")
            }
            .setNegativeButton("Batal", null)
            .show()
        styleDialog(dialog)
    }

    /**
     * Gabungkan otomatis kelompok orang sama yang terpecah, tanpa pindai
     * ulang — untuk kelompok yang sudah ada dari versi sebelumnya. Jalan
     * di thread latar karena perbandingan pasangan anggota bisa berat di
     * galeri besar.
     */
    private fun runAutoMerge() {
        if (scanning) {
            toast("Tunggu pindai selesai dulu")
            return
        }
        if (faceStore.groups().size < 2) {
            toast("Belum ada kelompok yang bisa digabung")
            return
        }
        autoMergeButton?.apply {
            isEnabled = false
            alpha = 0.5f
            text = "Menggabungkan…"
        }
        Thread {
            val merged = try {
                faceStore.autoMergeGroups()
            } catch (e: Exception) {
                -1
            }
            runOnUiThread {
                autoMergeButton?.apply {
                    isEnabled = true
                    alpha = 1f
                    text = "Gabungkan otomatis"
                }
                val message = when {
                    merged < 0 -> "Gabung otomatis gagal. Coba lagi."
                    merged == 0 ->
                        "Tidak ada kelompok yang perlu digabung. " +
                            "Kelompok yang mirip sudah menyatu."
                    else ->
                        "$merged kelompok tergabung otomatis. " +
                            "Sekarang ada ${faceStore.groups().size} orang."
                }
                scanStatus?.apply {
                    visibility = View.VISIBLE
                    text = message
                }
                toast(message)
                refreshGallery()
            }
        }.start()
    }

    // --------------------------------------------------------- pindai wajah

    private class ScanItem(val uri: String, val sig: String)

    /**
     * Pindai wajah bertahap di thread latar: foto terbaru dulu, yang sudah
     * dipindai dengan tanda tangan sama dilewati (kecuali [full]). Hasil
     * disimpan berkala, jadi batal/gagal di tengah tidak menghilangkan
     * hasil sebagian.
     */
    private fun startFaceScan(full: Boolean) {
        if (scanning) return
        val items = ArrayList<ScanItem>()
        val seen = HashSet<String>()
        for (d in devicePhotos) {
            if (galleryStore.isHidden(d.uri)) continue
            if (seen.add(d.uri)) items.add(ScanItem(d.uri, d.sig))
        }
        for (p in galleryStore.load()) {
            if (galleryStore.isHidden(p.uri)) continue
            if (seen.add(p.uri)) items.add(ScanItem(p.uri, "manual"))
        }
        if (items.isEmpty()) {
            toast(
                if (galleryAccess() == GalleryAccess.NONE) {
                    "Beri akses galeri atau pilih foto manual dulu"
                } else {
                    "Belum ada foto untuk dipindai"
                },
            )
            return
        }
        if (full) {
            faceStore.clearAll()
            faceCropCache.clear()
        }
        scanning = true
        scanCancelled = false
        updateScanUi(running = true, done = 0, total = items.size, text = "Menyiapkan model wajah…")
        Thread {
            var engine: FaceEngine? = null
            var processed = 0
            var skippedCached = 0
            var facesFound = 0
            var noFace = 0
            var skippedFaces = 0
            var failed = 0
            var mergedGroups = 0
            try {
                engine = FaceEngine(this)
                // Anggota tiap kelompok untuk penugasan wajah baru (skor
                // centroid + anggota terdekat, lihat FaceCluster).
                val membersByGroup = LinkedHashMap<Long, MutableList<FloatArray>>()
                val nameByGroup = HashMap<Long, String>()
                for (snap in faceStore.snapshots()) {
                    membersByGroup[snap.id] = snap.members.toMutableList()
                    nameByGroup[snap.id] = snap.name
                }
                var sinceSave = 0
                for ((index, item) in items.withIndex()) {
                    if (scanCancelled) break
                    if (!full && faceStore.scannedSig(item.uri) == item.sig) {
                        skippedCached++
                        continue
                    }
                    val bmp = decodeGalleryBitmap(this, Uri.parse(item.uri), 1024)
                    if (bmp == null) {
                        failed++
                        faceStore.recordScan(
                            ScannedPhoto(item.uri, item.sig, 0, 0), emptyList(),
                        )
                        continue
                    }
                    // Foto ini akan diganti hasil pindai barunya: keluarkan
                    // wajah lamanya dari peta anggota supaya tidak dihitung
                    // dua kali saat penugasan.
                    for (old in faceStore.faces().filter { it.photoUri == item.uri }) {
                        membersByGroup[old.groupId]?.remove(old.embedding)
                    }
                    val detected = try {
                        engine.detect(bmp)
                    } catch (e: Exception) {
                        failed++
                        bmp.recycle()
                        continue
                    }
                    if (detected.isEmpty()) noFace++
                    val records = ArrayList<FaceRecord>()
                    var skippedHere = 0
                    for (face in detected) {
                        if (engine.skipReason(bmp, face) != null) {
                            skippedHere++
                            continue
                        }
                        val embedding = try {
                            engine.embed(bmp, face)
                        } catch (e: Exception) {
                            null
                        }
                        if (embedding == null) {
                            skippedHere++
                            continue
                        }
                        val snapshots = membersByGroup.entries
                            .filter { it.value.isNotEmpty() }
                            .map { (id, members) ->
                                FaceCluster.GroupSnapshot(
                                    id, nameByGroup[id] ?: "", members,
                                )
                            }
                        val best = FaceCluster.bestGroupForFace(embedding, snapshots)
                        val groupId = if (best >= 0) {
                            best
                        } else {
                            val created = faceStore.newGroup()
                            membersByGroup[created.id] = ArrayList()
                            nameByGroup[created.id] = created.name
                            created.id
                        }
                        records.add(
                            FaceRecord(
                                id = faceStore.nextFaceId() + records.size,
                                photoUri = item.uri,
                                box = face.box,
                                embedding = embedding,
                                groupId = groupId,
                            ),
                        )
                        // Anggota kelompok diperbarui supaya wajah berikutnya
                        // di foto yang sama tidak membentuk kelompok ganda.
                        membersByGroup.getOrPut(groupId) { ArrayList() }
                            .add(embedding)
                    }
                    bmp.recycle()
                    facesFound += records.size
                    skippedFaces += skippedHere
                    faceStore.recordScan(
                        ScannedPhoto(item.uri, item.sig, records.size, skippedHere),
                        records,
                    )
                    processed++
                    sinceSave++
                    if (sinceSave >= 10 || index == items.size - 1) {
                        sinceSave = 0
                        val doneNow = index + 1
                        runOnUiThread {
                            updateScanUi(
                                running = true, done = doneNow, total = items.size,
                                text = "Memindai $doneNow dari ${items.size} foto · " +
                                    "$facesFound wajah ditemukan",
                            )
                            renderPeople()
                            updateFaceSummary()
                        }
                    }
                }
            } catch (e: Exception) {
                failed++
            } finally {
                engine?.close()
                // Gabung-otomatis di akhir setiap pindai (termasuk yang
                // dibatalkan, hasil sebagian tetap dirapikan).
                mergedGroups = try {
                    faceStore.autoMergeGroups()
                } catch (e: Exception) {
                    0
                }
                scanning = false
                val cancelled = scanCancelled
                val mergedNote = if (mergedGroups > 0) {
                    " $mergedGroups kelompok orang sama tergabung otomatis."
                } else {
                    ""
                }
                runOnUiThread {
                    updateScanUi(
                        running = false, done = items.size, total = items.size,
                        text = when {
                            cancelled ->
                                "Pindai dibatalkan. $processed foto baru diproses, " +
                                    "$facesFound wajah ditemukan; hasilnya tersimpan." +
                                    mergedNote
                            processed == 0 && skippedCached > 0 ->
                                "Semua foto sudah dipindai. Tidak ada yang baru." +
                                    mergedNote
                            else ->
                                "Selesai: $processed foto diproses, $facesFound wajah, " +
                                    "$noFace foto tanpa wajah" +
                                    (if (skippedFaces > 0) {
                                        ", $skippedFaces wajah dilewati (kecil/miring)"
                                    } else {
                                        ""
                                    }) +
                                    (if (failed > 0) ", $failed foto gagal dibaca" else "") +
                                    "." + mergedNote
                        },
                    )
                    refreshGallery()
                }
            }
        }.start()
    }

    private fun updateScanUi(running: Boolean, done: Int, total: Int, text: String) {
        scanProgress?.apply {
            visibility = if (running) View.VISIBLE else View.GONE
            max = maxOf(1, total)
            progress = done
        }
        scanStatus?.apply {
            visibility = View.VISIBLE
            this.text = text
        }
        scanButton?.apply {
            isEnabled = !running
            alpha = if (running) 0.5f else 1f
            this.text = if (running) "Memindai…" else "Pindai wajah"
        }
        cancelScanButton?.visibility = if (running) View.VISIBLE else View.GONE
        autoMergeButton?.apply {
            isEnabled = !running
            alpha = if (running) 0.5f else 1f
        }
        updateFaceSummary()
    }

    private fun fillPhotoGrid(grid: LinearLayout, photos: List<GalleryPhoto>) {
        var row: LinearLayout? = null
        photos.forEachIndexed { i, photo ->
            if (i % 3 == 0) {
                row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                grid.addView(
                    row,
                    LinearLayout.LayoutParams(MATCH, WRAP).apply { if (i > 0) topMargin = dp(8) },
                )
            }
            row?.addView(
                photoTile(photo),
                LinearLayout.LayoutParams(0, dp(108), 1f).apply {
                    if (i % 3 > 0) leftMargin = dp(8)
                },
            )
        }
        // genapkan baris terakhir supaya ubin tidak melebar sendiri
        val rest = photos.size % 3
        if (rest != 0) {
            repeat(3 - rest) {
                row?.addView(
                    View(this),
                    LinearLayout.LayoutParams(0, dp(108), 1f).apply { leftMargin = dp(8) },
                )
            }
        }
    }

    private fun photoTile(photo: GalleryPhoto): FrameLayout {
        val tile = FrameLayout(this).apply {
            background = rounded(surfaceContainerHigh, radius20)
            roundedOutline(radius20)
            contentDescription = if (photo.favorite) "Foto favorit" else "Foto"
            setOnClickListener { showPhoto(photo) }
            setOnLongClickListener {
                photoActions(photo)
                true
            }
        }
        val img = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = null
        }
        tile.addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
        val placeholder = IconView(this, Icon.IMAGE).apply {
            tint = sub
            iconSizeDp = 26f
        }
        tile.addView(placeholder, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER))
        if (photo.favorite) {
            val badge = FrameLayout(this).apply { background = rounded(primary, radiusFull) }
            badge.addView(
                IconView(this, Icon.HEART).apply {
                    tint = onPrimary
                    iconSizeDp = 15f
                    filled = true
                },
                FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER),
            )
            tile.addView(
                badge,
                FrameLayout.LayoutParams(dp(28), dp(28), Gravity.BOTTOM or Gravity.END).apply {
                    rightMargin = dp(8)
                    bottomMargin = dp(8)
                },
            )
        }
        loadThumb(photo.uri, img, placeholder)
        return tile
    }

    /** Muat thumbnail tersampel di thread latar; cache kecil supaya gulir tetap ringan. */
    private fun loadThumb(uriString: String, img: ImageView, placeholder: View) {
        img.tag = uriString
        val cached = thumbCache[uriString]
        if (cached != null) {
            img.setImageBitmap(cached)
            placeholder.visibility = View.GONE
            return
        }
        Thread {
            val bmp = decodeGalleryBitmap(this, Uri.parse(uriString), 384)
            runOnUiThread {
                if (bmp != null) {
                    if (thumbCache.size > 60) thumbCache.clear()
                    thumbCache[uriString] = bmp
                    if (img.tag == uriString) {
                        img.setImageBitmap(bmp)
                        placeholder.visibility = View.GONE
                    }
                }
                // gagal decode: placeholder ikon tetap tampil, ubin tidak rusak
            }
        }.start()
    }

    /** Tampilan foto lebih besar + aksi favorit/hapus. */
    private fun showPhoto(photo: GalleryPhoto) {
        val img = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            contentDescription = "Foto ukuran besar"
            setBackgroundColor(surfaceContainerHigh)
        }
        val holder = FrameLayout(this).apply {
            setPadding(dp(16), dp(16), dp(16), 0)
            addView(img, FrameLayout.LayoutParams(MATCH, dp(340)))
        }
        val dialog = AlertDialog.Builder(this)
            .setView(holder)
            .setPositiveButton(if (photo.favorite) "Lepas favorit" else "Tandai favorit") { _, _ ->
                galleryStore.setFavorite(photo.uri, !photo.favorite)
                refreshGallery()
                toast(if (photo.favorite) "Favorit dilepas" else "Ditandai favorit")
            }
            .setNeutralButton(
                if (isManualPhoto(photo.uri)) "Hapus dari galeri" else "Sembunyikan",
            ) { _, _ -> confirmRemovePhoto(photo) }
            .setNegativeButton("Tutup", null)
            .show()
        styleDialog(dialog)
        Thread {
            val bmp = decodeGalleryBitmap(this, Uri.parse(photo.uri), 1280)
            runOnUiThread {
                if (bmp != null) img.setImageBitmap(bmp)
                else toast("Foto tidak bisa dibuka lagi")
            }
        }.start()
    }

    private fun photoActions(photo: GalleryPhoto) {
        val options = arrayOf(
            if (photo.favorite) "Lepas favorit" else "Tandai favorit",
            if (isManualPhoto(photo.uri)) {
                "Hapus dari galeri aplikasi"
            } else {
                "Sembunyikan dari galeri aplikasi"
            },
        )
        val dialog = AlertDialog.Builder(this)
            .setTitle("Foto ini")
            .setItems(options) { _, which ->
                if (which == 0) {
                    galleryStore.setFavorite(photo.uri, !photo.favorite)
                    refreshGallery()
                    toast(if (photo.favorite) "Favorit dilepas" else "Ditandai favorit")
                } else {
                    confirmRemovePhoto(photo)
                }
            }
            .setNegativeButton("Batal", null)
            .show()
        styleDialog(dialog)
    }

    private fun confirmRemovePhoto(photo: GalleryPhoto) {
        val manual = isManualPhoto(photo.uri)
        val dialog = AlertDialog.Builder(this)
            .setTitle(
                if (manual) "Hapus dari galeri aplikasi?" else "Sembunyikan foto ini?",
            )
            .setMessage(
                "Foto hanya dilepas dari daftar di aplikasi ini, termasuk data " +
                    "wajahnya. File aslinya di perangkat tidak ikut terhapus.",
            )
            .setPositiveButton(if (manual) "Hapus dari galeri" else "Sembunyikan") { _, _ ->
                if (manual) galleryStore.remove(photo.uri)
                else galleryStore.setHidden(photo.uri, true)
                faceStore.removePhoto(photo.uri)
                faceCropCache.clear()
                thumbCache.remove(photo.uri)
                refreshGallery()
                toast(if (manual) "Foto dilepas dari galeri" else "Foto disembunyikan")
            }
            .setNegativeButton("Batal", null)
            .show()
        styleDialog(dialog)
    }

    /** Pilih foto manual lewat pemilih dokumen sistem (cadangan tanpa izin galeri). */
    private fun pickGalleryPhotos() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
            )
        }
        try {
            startActivityForResult(intent, pickGalleryCode)
        } catch (e: Exception) {
            toast("Tidak ada aplikasi pemilih foto")
        }
    }

    private fun onGalleryPicked(data: Intent?) {
        val uris = ArrayList<Uri>()
        val clip = data?.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { uris.add(it) }
            }
        }
        data?.data?.let { if (it !in uris) uris.add(it) }
        if (uris.isEmpty()) return
        for (uri in uris) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (e: Exception) {
                // sebagian penyedia tidak memberi izin persisten; foto tetap dicatat,
                // thumbnail akan jadi placeholder bila aksesnya hilang nanti
            }
        }
        val added = galleryStore.add(uris)
        refreshGallery()
        selectTab(pageOffset(Panel.GALERI))
        toast(
            when {
                added == 0 -> "Foto itu sudah ada di galeri"
                added == 1 -> "1 foto ditambahkan ke galeri"
                else -> "$added foto ditambahkan ke galeri"
            },
        )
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
        if (requestCode == pickGalleryCode) {
            onGalleryPicked(data)
            return
        }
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
        c.drawRoundRect(0f, 0f, w, h, dpF(15f), dpF(15f), p)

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

/** Dekorasi latar banner: lingkaran, cincin, bintang, kelopak sakura, dan glif kana/simbol. */
private class HeroDecor(context: Context) : View(context) {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // lingkaran lembut
        p.style = Paint.Style.FILL
        p.color = withAlpha(Color.WHITE, 17)
        c.drawCircle(w * 0.93f, h * 0.10f, h * 0.55f, p)
        p.color = withAlpha(Color.WHITE, 12)
        c.drawCircle(w * 0.68f, h * 1.05f, h * 0.48f, p)
        p.color = withAlpha(Color.WHITE, 14)
        c.drawCircle(w * 0.06f, h * 1.12f, h * 0.34f, p)

        // cincin tipis
        p.style = Paint.Style.STROKE
        p.strokeWidth = dpF(1.5f)
        p.color = withAlpha(Color.WHITE, 32)
        c.drawCircle(w * 0.84f, h * 0.72f, dpF(17f), p)
        p.color = withAlpha(Color.WHITE, 30)
        c.drawCircle(w * 0.60f, h * 0.16f, dpF(10f), p)
        p.style = Paint.Style.FILL

        // bintang empat sudut (sparkle)
        sparkle(c, w * 0.78f, h * 0.30f, dpF(10f), 105)
        sparkle(c, w * 0.90f, h * 0.58f, dpF(7f), 78)
        sparkle(c, w * 0.52f, h * 0.78f, dpF(6f), 62)

        // kelopak sakura sederhana (oval miring)
        petal(c, w * 0.70f, h * 0.52f, dpF(9f), -32f, 66)
        petal(c, w * 0.96f, h * 0.34f, dpF(7f), 24f, 56)
        petal(c, w * 0.42f, h * 0.14f, dpF(6f), -18f, 44)

        // glif kana dan simbol musik, samar di kanan
        p.typeface = Typeface.DEFAULT_BOLD
        p.textAlign = Paint.Align.CENTER
        p.color = withAlpha(Color.WHITE, 44)
        p.textSize = context.spF(30f)
        c.drawText("あ", w * 0.90f, h * 0.42f, p)
        p.color = withAlpha(Color.WHITE, 36)
        p.textSize = context.spF(20f)
        c.drawText("♪", w * 0.63f, h * 0.40f, p)
        p.color = withAlpha(Color.WHITE, 46)
        p.textSize = context.spF(17f)
        c.drawText("✿", w * 0.80f, h * 0.92f, p)
    }

    private fun sparkle(c: Canvas, cx: Float, cy: Float, r: Float, alpha: Int) {
        val k = r * 0.22f
        path.reset()
        path.moveTo(cx, cy - r)
        path.quadTo(cx + k, cy - k, cx + r, cy)
        path.quadTo(cx + k, cy + k, cx, cy + r)
        path.quadTo(cx - k, cy + k, cx - r, cy)
        path.quadTo(cx - k, cy - k, cx, cy - r)
        path.close()
        p.style = Paint.Style.FILL
        p.color = withAlpha(Color.WHITE, alpha)
        c.drawPath(path, p)
    }

    private fun petal(c: Canvas, cx: Float, cy: Float, r: Float, degrees: Float, alpha: Int) {
        c.save()
        c.translate(cx, cy)
        c.rotate(degrees)
        p.style = Paint.Style.FILL
        p.color = withAlpha(Color.WHITE, alpha)
        c.drawOval(RectF(-r * 0.55f, -r, r * 0.55f, r), p)
        c.restore()
    }
}
