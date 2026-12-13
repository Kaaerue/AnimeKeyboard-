package com.said.animekeyboard

import android.content.Context
import java.io.File

class Prefs(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("anime_kb", Context.MODE_PRIVATE)

    var themeId: String
        get() = sp.getString("theme", "sakura") ?: "sakura"
        set(v) = sp.edit().putString("theme", v).apply()

    var haptic: Boolean
        get() = sp.getBoolean("haptic", true)
        set(v) = sp.edit().putBoolean("haptic", v).apply()

    var sound: Boolean
        get() = sp.getBoolean("sound", false)
        set(v) = sp.edit().putBoolean("sound", v).apply()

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

    val theme: KeyTheme get() = Themes.byId(themeId)

    val hasBackground: Boolean get() = backgroundFile(ctx).exists()

    companion object {
        fun backgroundFile(ctx: Context): File = File(ctx.filesDir, "keyboard_bg.jpg")
    }
}
