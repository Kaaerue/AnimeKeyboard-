package com.said.animekeyboard

class TextStyle(val title: String, val transform: (String) -> String)

object TextStyles {

    private const val SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ"

    private fun mapCp(s: String, f: (Int) -> Int): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            sb.appendCodePoint(f(cp))
            i += Character.charCount(cp)
        }
        return sb.toString()
    }

    private fun letters(s: String, upper: Int, lower: Int, digit: ((Int) -> Int)? = null): String =
        mapCp(s) { cp ->
            when (cp) {
                in 'A'.code..'Z'.code -> upper + (cp - 'A'.code)
                in 'a'.code..'z'.code -> lower + (cp - 'a'.code)
                in '0'.code..'9'.code -> digit?.invoke(cp) ?: cp
                else -> cp
            }
        }

    private fun fullwidth(s: String): String = mapCp(s) { cp ->
        when (cp) {
            0x20 -> 0x3000
            in 0x21..0x7E -> cp + 0xFEE0
            else -> cp
        }
    }

    private fun smallCaps(s: String): String = mapCp(s) { cp ->
        when (cp) {
            in 'a'.code..'z'.code -> SMALL_CAPS[cp - 'a'.code].code
            in 'A'.code..'Z'.code -> SMALL_CAPS[cp - 'A'.code].code
            else -> cp
        }
    }

    private fun uwu(s: String): String {
        var t = s.replace('r', 'w').replace('l', 'w').replace('R', 'W').replace('L', 'W')
        t = Regex("([nN])([aeiouAEIOU])").replace(t) { m ->
            val n = m.groupValues[1]
            val vowel = m.groupValues[2]
            val y = if (n == "N" && vowel[0].isUpperCase()) "Y" else "y"
            n + y + vowel
        }
        return if (t.isBlank()) t else "$t uwu"
    }

    val all: List<TextStyle> = listOf(
        TextStyle("Fullwidth") { fullwidth(it) },
        TextStyle("Small caps") { smallCaps(it) },
        TextStyle("Script") { letters(it, 0x1D4D0, 0x1D4EA) },
        TextStyle("Bubble") { s ->
            letters(s, 0x24B6, 0x24D0) { d -> if (d == '0'.code) 0x24EA else 0x2460 + (d - '1'.code) }
        },
        TextStyle("Monospace") { s ->
            letters(s, 0x1D670, 0x1D68A) { d -> 0x1D7F6 + (d - '0'.code) }
        },
        TextStyle("UwU speak") { uwu(it) },
        TextStyle("Sparkle") { "✧･ﾟ: *✧･ﾟ:* $it *:･ﾟ✧*:･ﾟ✧" },
    )
}
