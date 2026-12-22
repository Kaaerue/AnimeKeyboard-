package com.said.animekeyboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class Prefs(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("anime_kb", Context.MODE_PRIVATE)

    var themeId: String
        get() = sp.getString("theme", "sakura") ?: "sakura"
        set(v) = sp.edit().putString("theme", v).apply()

    /** Panel besar terakhir dibuka di aplikasi: keyboard | galeri. */
    var lastPanel: String
        get() = sp.getString("last_panel", "keyboard") ?: "keyboard"
        set(v) = sp.edit().putString("last_panel", v).apply()

    var haptic: Boolean
        get() = sp.getBoolean("haptic", true)
        set(v) = sp.edit().putBoolean("haptic", v).apply()

    /** off | system | pon | bell | koto | click */
    var soundPack: String
        get() = sp.getString("sound_pack", "off") ?: "off"
        set(v) = sp.edit().putString("sound_pack", v).apply()

    var soundVolume: Int
        get() = sp.getInt("sound_volume", 60)
        set(v) = sp.edit().putInt("sound_volume", v).apply()

    var numberRow: Boolean
        get() = sp.getBoolean("number_row", true)
        set(v) = sp.edit().putBoolean("number_row", v).apply()

    var popEffect: Boolean
        get() = sp.getBoolean("pop_effect", true)
        set(v) = sp.edit().putBoolean("pop_effect", v).apply()

    /** Tinggi satu baris tombol (dp). */
    var keyHeight: Int
        get() = sp.getInt("key_height", 48)
        set(v) = sp.edit().putInt("key_height", v).apply()

    /** Pengaturan khusus layar horizontal (landscape). */
    var landKeyHeight: Int
        get() = sp.getInt("land_key_height", 38)
        set(v) = sp.edit().putInt("land_key_height", v).apply()

    var landNumberRow: Boolean
        get() = sp.getBoolean("land_number_row", false)
        set(v) = sp.edit().putBoolean("land_number_row", v).apply()

    /** Lebar keyboard saat horizontal, persen layar (50-100), di tengah. */
    var landWidth: Int
        get() = sp.getInt("land_width", 100)
        set(v) = sp.edit().putInt("land_width", v).apply()

    /** Ukuran huruf di tombol, persen dari ukuran normal (80-130). */
    var keyTextScale: Int
        get() = sp.getInt("key_text_scale", 100)
        set(v) = sp.edit().putInt("key_text_scale", v).apply()

    /** Seberapa gelap lapisan di atas gambar latar (0-80 persen). */
    var bgDim: Int
        get() = sp.getInt("bg_dim", 35)
        set(v) = sp.edit().putInt("bg_dim", v).apply()

    /** rounded | square | pill | flat */
    var keyShape: String
        get() = sp.getString("key_shape", "rounded") ?: "rounded"
        set(v) = sp.edit().putString("key_shape", v).apply()

    /** Gambar garis tepi tipis di sekeliling tombol. */
    var keyBorder: Boolean
        get() = sp.getBoolean("key_border", false)
        set(v) = sp.edit().putBoolean("key_border", v).apply()

    /** Jarak antar tombol (0-6 dp). */
    var keyGap: Int
        get() = sp.getInt("key_gap", 3)
        set(v) = sp.edit().putInt("key_gap", v).apply()

    /** Opasitas latar tombol (0-100 persen). 100 = bawaan tema (otomatis sedikit transparan bila ada gambar latar). */
    var keyAlpha: Int
        get() = sp.getInt("key_alpha", 100)
        set(v) = sp.edit().putInt("key_alpha", v).apply()

    /** auto | off | sakura | spark | ripple | snow | leaf | star */
    var particleStyle: String
        get() = sp.getString("particle_style", "auto") ?: "auto"
        set(v) = sp.edit().putString("particle_style", v).apply()

    var customPhrases: String
        get() = sp.getString("custom_phrases", "") ?: ""
        set(v) = sp.edit().putString("custom_phrases", v).apply()

    /** Spasi dua kali cepat setelah kata jadi titik dan spasi. */
    var doubleSpacePeriod: Boolean
        get() = sp.getBoolean("double_space", true)
        set(v) = sp.edit().putBoolean("double_space", v).apply()

    /** Singkatan chat (yg, tdk, dgn, ...) diperluas saat spasi. */
    var expandAbbrev: Boolean
        get() = sp.getBoolean("expand_abbrev", true)
        set(v) = sp.edit().putBoolean("expand_abbrev", v).apply()

    /** Tahan spasi (tanpa menggeser) untuk membuka pilihan keyboard. */
    var switchHold: Boolean
        get() = sp.getBoolean("switch_hold", true)
        set(v) = sp.edit().putBoolean("switch_hold", v).apply()

    /** Tombol bola dunia di toolbar untuk membuka pilihan keyboard. */
    var switchButton: Boolean
        get() = sp.getBoolean("switch_button", false)
        set(v) = sp.edit().putBoolean("switch_button", v).apply()

    /** auto | on | off: baris Esc, Tab, Ctrl, Alt, dan panah untuk aplikasi terminal. */
    var terminalMode: String
        get() = sp.getString("terminal_mode", "auto") ?: "auto"
        set(v) = sp.edit().putString("terminal_mode", v).apply()

    /** Prediksi kata berikutnya dari pasangan kata yang sering kamu ketik (butuh "belajar dari ketikanmu"). */
    var predictNext: Boolean
        get() = sp.getBoolean("predict_next", true)
        set(v) = sp.edit().putBoolean("predict_next", v).apply()

    // -------------------------------------------------------------- kaomoji

    /** Kaomoji favorit (ditahan lama di panel), yang terbaru di depan. */
    var favKaomoji: List<String>
        get() = try {
            val a = JSONArray(sp.getString("fav_kaomoji", "[]") ?: "[]")
            List(a.length()) { a.getString(it) }
        } catch (e: Exception) {
            emptyList()
        }
        set(v) = sp.edit().putString("fav_kaomoji", JSONArray(v).toString()).apply()

    /** Kaomoji buatan sendiri, satu per baris. */
    var customKaomoji: String
        get() = sp.getString("custom_kaomoji", "") ?: ""
        set(v) = sp.edit().putString("custom_kaomoji", v).apply()

    // ---------------------------------------------------------- saran kata

    var suggestOn: Boolean
        get() = sp.getBoolean("suggest_on", true)
        set(v) = sp.edit().putBoolean("suggest_on", v).apply()

    /** both | en | id */
    var suggestLang: String
        get() = sp.getString("suggest_lang", "both") ?: "both"
        set(v) = sp.edit().putString("suggest_lang", v).apply()

    var autocorrect: Boolean
        get() = sp.getBoolean("autocorrect", false)
        set(v) = sp.edit().putBoolean("autocorrect", v).apply()

    /** Belajar dari kata yang kamu ketik (disimpan lokal, bisa dihapus). */
    var learnWords: Boolean
        get() = sp.getBoolean("learn_words", true)
        set(v) = sp.edit().putBoolean("learn_words", v).apply()

    // ------------------------------------------------------------ clipboard

    /** Item clipboard yang disematkan; disimpan di perangkat sampai kamu melepasnya. */
    var pinnedClips: List<String>
        get() = try {
            val a = JSONArray(sp.getString("pinned_clips", "[]") ?: "[]")
            List(a.length()) { a.getString(it) }
        } catch (e: Exception) {
            emptyList()
        }
        set(v) = sp.edit().putString("pinned_clips", JSONArray(v).toString()).apply()

    // ---------------------------------------------------------- teks pintas

    /** Daftar (pemicu, teks). Pemicu huruf kecil dan diawali titik koma, misalnya ";nim". */
    var shortcuts: List<Pair<String, String>>
        get() = try {
            val a = JSONArray(sp.getString("shortcuts", "[]") ?: "[]")
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                o.getString("k") to o.getString("v")
            }
        } catch (e: Exception) {
            emptyList()
        }
        set(v) = sp.edit().putString(
            "shortcuts",
            JSONArray().also { a ->
                for ((k, t) in v) a.put(JSONObject().put("k", k).put("v", t))
            }.toString(),
        ).apply()

    /** Pemicu bawaan yang berisi tanggal dan jam (;tgl, ;jam, ;hari, ;waktu). */
    var builtinShortcuts: Boolean
        get() = sp.getBoolean("builtin_shortcuts", true)
        set(v) = sp.edit().putBoolean("builtin_shortcuts", v).apply()

    // ---------------------------------------------------------------- toolbar

    /** Tombol toolbar yang disembunyikan: emoji, kaomoji, phrases, clipboard, style, onehand, private. */
    var toolbarHidden: Set<String>
        get() = (sp.getString("toolbar_hidden", "") ?: "").split(',').filter { it.isNotEmpty() }.toSet()
        set(v) = sp.edit().putString("toolbar_hidden", v.sorted().joinToString(",")).apply()

    /** Aksi cepat di toolbar: selectall, copy, cut, paste, delword. */
    var customTools: Set<String>
        get() = (sp.getString("tb_custom", "") ?: "").split(',').filter { it.isNotEmpty() }.toSet()
        set(v) = sp.edit().putString("tb_custom", v.sorted().joinToString(",")).apply()

    /** Teks cepat di toolbar, satu per baris. */
    var customToolTexts: String
        get() = sp.getString("tb_texts", "") ?: ""
        set(v) = sp.edit().putString("tb_texts", v).apply()

    /** Tinggi panel emoji/kaomoji/klip, persen dari tinggi keyboard (60-100). */
    var panelHeight: Int
        get() = sp.getInt("panel_height", 90)
        set(v) = sp.edit().putInt("panel_height", v).apply()

    // ------------------------------------------------------- mode satu tangan

    /** off | left | right: sisi tempat keyboard ditempatkan. */
    var oneHand: String
        get() = sp.getString("one_hand", "off") ?: "off"
        set(v) = sp.edit().putString("one_hand", v).apply()

    /** Sisi terakhir yang dipakai, untuk tombol cepat di toolbar. */
    var oneHandLast: String
        get() = sp.getString("one_hand_last", "right") ?: "right"
        set(v) = sp.edit().putString("one_hand_last", v).apply()

    // ---------------------------------------------------------------- emoji

    var recentEmoji: List<String>
        get() = (sp.getString("recent_emoji", "") ?: "").split('|').filter { it.isNotEmpty() }
        set(v) = sp.edit().putString("recent_emoji", v.joinToString("|")).apply()

    fun pushRecentEmoji(e: String) {
        val list = recentEmoji.toMutableList()
        list.remove(e)
        list.add(0, e)
        while (list.size > 30) list.removeAt(list.lastIndex)
        recentEmoji = list
    }

    // ---------------------------------------------------------- tema kustom

    private val base: KeyTheme get() = Themes.all.first()

    var customBg: Int
        get() = sp.getInt("c_bg", base.background)
        set(v) = sp.edit().putInt("c_bg", v).apply()

    var customKey: Int
        get() = sp.getInt("c_key", base.key)
        set(v) = sp.edit().putInt("c_key", v).apply()

    var customSpecial: Int
        get() = sp.getInt("c_special", base.keySpecial)
        set(v) = sp.edit().putInt("c_special", v).apply()

    var customPressed: Int
        get() = sp.getInt("c_pressed", base.keyPressed)
        set(v) = sp.edit().putInt("c_pressed", v).apply()

    var customAccent: Int
        get() = sp.getInt("c_accent", base.accent)
        set(v) = sp.edit().putInt("c_accent", v).apply()

    var customText: Int
        get() = sp.getInt("c_text", base.text)
        set(v) = sp.edit().putInt("c_text", v).apply()

    fun customTheme(): KeyTheme =
        Themes.custom(customBg, customKey, customSpecial, customPressed, customAccent, customText)

    /** Salin warna tema yang sedang dipakai ke slot kustom, lalu aktifkan tema kustom. */
    fun startCustomFromCurrent() {
        if (themeId == "custom") return
        val t = theme
        customBg = t.background
        customKey = t.key
        customSpecial = t.keySpecial
        customPressed = t.keyPressed
        customAccent = t.accent
        customText = t.text
        themeId = "custom"
    }

    fun resetCustom() {
        val t = base
        customBg = t.background
        customKey = t.key
        customSpecial = t.keySpecial
        customPressed = t.keyPressed
        customAccent = t.accent
        customText = t.text
    }

    // ------------------------------------------------------ tema tersimpan

    /** Daftar tema buatan sendiri yang sudah diberi nama, urut dari yang pertama disimpan. */
    fun savedThemes(): List<KeyTheme> {
        val raw = sp.getString("saved_themes", "") ?: ""
        if (raw.isEmpty()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Themes.custom(
                    o.getInt("bg"), o.getInt("key"), o.getInt("special"),
                    o.getInt("pressed"), o.getInt("accent"), o.getInt("text"),
                ).copy(id = o.getString("id"), name = o.getString("name"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeSavedThemes(list: List<KeyTheme>) {
        val arr = JSONArray()
        for (t in list) {
            arr.put(
                JSONObject()
                    .put("id", t.id).put("name", t.name)
                    .put("bg", t.background).put("key", t.key).put("special", t.keySpecial)
                    .put("pressed", t.keyPressed).put("accent", t.accent).put("text", t.text),
            )
        }
        sp.edit().putString("saved_themes", arr.toString()).apply()
    }

    /** Simpan warna tema yang sedang dipilih sebagai tema baru bernama [name], lalu aktifkan. */
    fun saveThemeAs(name: String): KeyTheme {
        val clean = name.trim().take(24).ifEmpty { "Tema saya" }
        val src = themeFor(themeId)
        val saved = src.copy(id = SAVED_PREFIX + System.currentTimeMillis(), name = clean)
        writeSavedThemes(savedThemes() + saved)
        themeId = saved.id
        return saved
    }

    fun renameSavedTheme(id: String, name: String) {
        val clean = name.trim().take(24).ifEmpty { return }
        writeSavedThemes(savedThemes().map { if (it.id == id) it.copy(name = clean) else it })
    }

    fun deleteSavedTheme(id: String) {
        writeSavedThemes(savedThemes().filter { it.id != id })
        // jangan biarkan pilihan tema menunjuk ke tema yang sudah tidak ada
        if (themeId == id) themeId = "sakura"
        if (themeLight == id) themeLight = "sakura"
        if (themeDark == id) themeDark = "tokyo"
    }

    /** Simpan tema [t] ke daftar tema tersimpan lalu aktifkan. */
    fun saveTheme(t: KeyTheme): KeyTheme {
        val clean = t.name.trim().take(24).ifEmpty { "Tema impor" }
        val saved = t.copy(id = SAVED_PREFIX + System.currentTimeMillis(), name = clean)
        writeSavedThemes(savedThemes() + saved)
        themeId = saved.id
        return saved
    }

    /** Ganti tema otomatis mengikuti mode gelap/terang HP. */
    var autoTheme: Boolean
        get() = sp.getBoolean("auto_theme", false)
        set(v) = sp.edit().putBoolean("auto_theme", v).apply()

    var themeLight: String
        get() = sp.getString("theme_light", "sakura") ?: "sakura"
        set(v) = sp.edit().putString("theme_light", v).apply()

    var themeDark: String
        get() = sp.getString("theme_dark", "tokyo") ?: "tokyo"
        set(v) = sp.edit().putString("theme_dark", v).apply()

    private fun isNight(): Boolean =
        (ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES

    fun themeFor(id: String): KeyTheme = when {
        id == "custom" -> customTheme()
        id == "material" -> Themes.materialYou(ctx)
        id.startsWith(SAVED_PREFIX) -> savedThemes().firstOrNull { it.id == id } ?: Themes.all.first()
        else -> Themes.byId(id)
    }

    val theme: KeyTheme
        get() = themeFor(if (autoTheme) (if (isNight()) themeDark else themeLight) else themeId)

    val hasBackground: Boolean get() = backgroundFile(ctx).exists()

    companion object {
        const val SAVED_PREFIX = "saved:"

        /** Kunci yang ikut dicadangkan; kunci lain diabaikan saat memulihkan. */
        val BACKUP_KEYS = setOf(
            "theme", "haptic", "sound_pack", "sound_volume", "number_row", "pop_effect",
            "key_height", "key_text_scale", "bg_dim", "key_shape", "key_border", "key_gap", "key_alpha", "particle_style",
            "custom_phrases", "suggest_on", "suggest_lang", "autocorrect",
            "learn_words", "builtin_shortcuts", "toolbar_hidden", "panel_height", "auto_theme", "theme_light", "theme_dark", "pinned_clips", "shortcuts", "one_hand", "one_hand_last", "recent_emoji",
            "c_bg", "c_key", "c_special", "c_pressed", "c_accent", "c_text", "saved_themes", "fav_kaomoji", "custom_kaomoji", "predict_next", "terminal_mode", "double_space", "expand_abbrev", "switch_hold", "switch_button", "tb_custom", "tb_texts", "land_key_height", "land_number_row", "land_width",
        )

        fun backgroundFile(ctx: Context): File = File(ctx.filesDir, "keyboard_bg.jpg")
    }
}
