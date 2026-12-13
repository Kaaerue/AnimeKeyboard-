package com.said.animekeyboard

import android.graphics.Color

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
    )

    fun byId(id: String): KeyTheme = all.firstOrNull { it.id == id } ?: all.first()
}
