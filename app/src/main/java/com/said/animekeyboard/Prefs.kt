package com.said.animekeyboard

import android.content.Context
import org.json.JSONArray
import java.io.File

class Prefs(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("anime_kb", Context.MODE_PRIVATE)

    var themeId: String
        get() = sp.getString("theme", "sakura") ?: "sakura"
        set(v) = sp.edit().putString("theme", v).apply()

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

    /** Seberapa gelap lapisan di atas gambar latar (0-80 persen). */
    var bgDim: Int
        get() = sp.getInt("bg_dim", 35)
        set(v) = sp.edit().putInt("bg_dim", v).apply()

    var customPhrases: String
        get() = sp.getString("custom_phrases", "") ?: ""
        set(v) = sp.edit().putString("custom_phrases", v).apply()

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

    val theme: KeyTheme
        get() = if (themeId == "custom") customTheme() else Themes.byId(themeId)

    val hasBackground: Boolean get() = backgroundFile(ctx).exists()

    companion object {
        fun backgroundFile(ctx: Context): File = File(ctx.filesDir, "keyboard_bg.jpg")
    }
}
