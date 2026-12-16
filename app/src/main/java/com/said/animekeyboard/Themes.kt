package com.said.animekeyboard

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import androidx.core.graphics.ColorUtils

data class KeyTheme(
    val id: String,
    val name: String,
    val background: Int,
    val key: Int,
    val keyPressed: Int,
    val keySpecial: Int,
    val accent: Int,
    val text: Int,
    val hint: Int,
    val onAccent: Int,
)

private fun col(hex: String): Int = Color.parseColor(hex)

object Themes {
    val all: List<KeyTheme> = listOf(
        KeyTheme(
            "sakura", "Sakura",
            col("#FFF0F5"), col("#FFFFFF"), col("#FFC2D6"), col("#FFDCE7"),
            col("#FF6FA0"), col("#4A2C3A"), col("#B98A9C"), col("#FFFFFF"),
        ),
        KeyTheme(
            "tokyo", "Midnight Tokyo",
            col("#14112B"), col("#262050"), col("#4B3F94"), col("#1B1738"),
            col("#FF3EA5"), col("#EDE7FF"), col("#8E84C8"), col("#FFFFFF"),
        ),
        KeyTheme(
            "fontaine", "Fontaine",
            col("#F6F1E4"), col("#FFFDF6"), col("#BFE3F5"), col("#DCEBF2"),
            col("#2F8FC7"), col("#1F3A52"), col("#8AA3B5"), col("#FFFFFF"),
        ),
        KeyTheme(
            "matcha", "Matcha",
            col("#EEF5E6"), col("#FFFFFF"), col("#C5E1A5"), col("#D8E8C8"),
            col("#5E9E4D"), col("#263B26"), col("#8DA88A"), col("#FFFFFF"),
        ),
        KeyTheme(
            "neon", "Akiba Neon",
            col("#0D0D12"), col("#1E1E2A"), col("#2B5560"), col("#15151D"),
            col("#00E5FF"), col("#F2F2F7"), col("#70708A"), col("#001014"),
        ),
        // tema elemen dan musim (nama Jepang)
        KeyTheme(
            "mizu", "Mizu",
            col("#E6F4F8"), col("#FFFFFF"), col("#A8DDEB"), col("#CBE8F0"),
            col("#08809F"), col("#123845"), col("#6F97A6"), col("#FFFFFF"),
        ),
        KeyTheme(
            "honoo", "Honoo",
            col("#1C0F0B"), col("#33201A"), col("#7A3A22"), col("#26150F"),
            col("#FF7A2F"), col("#FFEDE0"), col("#B58A74"), col("#1C0A02"),
        ),
        KeyTheme(
            "mori", "Mori",
            col("#0F1C14"), col("#1D3326"), col("#2F5A40"), col("#15261C"),
            col("#5FD38D"), col("#E4F5EA"), col("#7FA58D"), col("#06210F"),
        ),
        KeyTheme(
            "kaminari", "Kaminari",
            col("#14161F"), col("#232738"), col("#4A4F73"), col("#1A1D2B"),
            col("#FFD52E"), col("#F1F3FA"), col("#8A90AD"), col("#231B00"),
        ),
        KeyTheme(
            "momiji", "Momiji",
            col("#FBF0E4"), col("#FFFDF9"), col("#F0C8A0"), col("#F2DCC4"),
            col("#C4521F"), col("#4A2A18"), col("#A47E62"), col("#FFFFFF"),
        ),
        KeyTheme(
            "yuki", "Yuki",
            col("#F1F5FA"), col("#FFFFFF"), col("#C9D8EA"), col("#DEE7F2"),
            col("#3F6FD0"), col("#24324A"), col("#7F90AA"), col("#FFFFFF"),
        ),
    )

    /**
     * Material You: warna diambil dari wallpaper lewat palet dinamis sistem (Android 12 ke atas),
     * dan ikut mode gelap/terang HP. Di Android lama dipakai palet Material standar.
     */
    fun materialYou(ctx: Context): KeyTheme {
        val dark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        if (Build.VERSION.SDK_INT >= 31) {
            fun c(id: Int) = ctx.getColor(id)
            return if (dark) {
                KeyTheme(
                    "material", "Material You",
                    c(android.R.color.system_neutral1_900), c(android.R.color.system_neutral1_800),
                    c(android.R.color.system_accent1_700), c(android.R.color.system_neutral2_800),
                    c(android.R.color.system_accent1_200), c(android.R.color.system_neutral1_100),
                    c(android.R.color.system_neutral2_400), c(android.R.color.system_accent1_800),
                )
            } else {
                KeyTheme(
                    "material", "Material You",
                    c(android.R.color.system_neutral1_10), c(android.R.color.system_neutral1_0),
                    c(android.R.color.system_accent1_200), c(android.R.color.system_accent2_100),
                    c(android.R.color.system_accent1_600), c(android.R.color.system_neutral1_900),
                    c(android.R.color.system_neutral2_500), Color.WHITE,
                )
            }
        }
        return if (dark) {
            KeyTheme(
                "material", "Material You",
                col("#141218"), col("#2B2930"), col("#4F378B"), col("#211F26"),
                col("#D0BCFF"), col("#E6E0E9"), col("#938F99"), col("#381E72"),
            )
        } else {
            KeyTheme(
                "material", "Material You",
                col("#FEF7FF"), col("#FFFFFF"), col("#D0BCFF"), col("#E8DEF8"),
                col("#6750A4"), col("#1D1B20"), col("#79747E"), col("#FFFFFF"),
            )
        }
    }

    fun byId(id: String): KeyTheme = all.firstOrNull { it.id == id } ?: all.first()

    /** Tema buatan pengguna; warna hint dan teks-di-atas-aksen dihitung otomatis. */
    fun custom(bg: Int, key: Int, special: Int, pressed: Int, accent: Int, text: Int): KeyTheme =
        KeyTheme(
            id = "custom",
            name = "Kustom",
            background = bg,
            key = key,
            keyPressed = pressed,
            keySpecial = special,
            accent = accent,
            text = text,
            hint = ColorUtils.blendARGB(text, key, 0.45f),
            onAccent = if (ColorUtils.calculateLuminance(accent) > 0.55) Color.BLACK else Color.WHITE,
        )
}
