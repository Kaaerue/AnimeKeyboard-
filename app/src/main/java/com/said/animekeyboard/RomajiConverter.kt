package com.said.animekeyboard

/**
 * Konversi romaji -> hiragana secara bertahap (tanpa dependensi Android).
 *
 * feed(c) mengembalikan teks yang sudah pasti (boleh dikomit), sisanya tetap
 * di buffer `pending` sebagai teks composing.
 */
class RomajiConverter {

    private val buf = StringBuilder()

    val pending: String get() = buf.toString()

    fun hasPending(): Boolean = buf.isNotEmpty()

    fun reset() {
        buf.setLength(0)
    }

    fun feed(c: Char): String {
        buf.append(c.lowercaseChar())
        return drain()
    }

    /** Hapus satu huruf dari buffer. True kalau ada yang dihapus. */
    fun backspace(): Boolean {
        if (buf.isEmpty()) return false
        buf.deleteCharAt(buf.length - 1)
        return true
    }

    /** Keluarkan sisa buffer (dipanggil saat spasi, enter, ganti mode, dll). */
    fun flush(): String {
        val s = buf.toString()
        buf.setLength(0)
        return if (s == "n" || s == "nn") "ん" else s
    }

    private fun drain(): String {
        val out = StringBuilder()
        while (buf.isNotEmpty()) {
            val s = buf.toString()

            // konsonan ganda (kk, tt, ss, ...) -> っ
            if (s.length >= 2 && s[0] == s[1] && SOKUON.indexOf(s[0]) >= 0) {
                out.append('っ')
                buf.deleteCharAt(0)
                continue
            }

            // aturan huruf n
            if (s[0] == 'n' && s.length >= 2) {
                val c1 = s[1]
                if (c1 == 'n') {
                    if (s.length == 2) break // tunggu huruf berikutnya
                    val c2 = s[2]
                    if ("aiueoy".indexOf(c2) >= 0) {
                        // "nna" -> ん + "na"
                        out.append('ん')
                        buf.deleteCharAt(0)
                    } else {
                        // "nnk" -> ん + "k"
                        out.append('ん')
                        buf.delete(0, 2)
                    }
                    continue
                }
                if ("aiueoy".indexOf(c1) < 0) {
                    // "nk" -> ん + "k"
                    out.append('ん')
                    buf.deleteCharAt(0)
                    continue
                }
            }

            val kana = TABLE[s]
            if (kana != null) {
                out.append(kana)
                buf.setLength(0)
                continue
            }
            if (PREFIXES.contains(s)) break

            // tidak cocok: keluarkan huruf pertama apa adanya lalu coba lagi
            out.append(if (s[0] == 'n') 'ん' else s[0])
            buf.deleteCharAt(0)
        }
        return out.toString()
    }

    companion object {
        private const val SOKUON = "bcdfghjklmpqrstvwxyz"

        fun toKatakana(s: String): String {
            val sb = StringBuilder(s.length)
            for (ch in s) {
                sb.append(if (ch in 'ぁ'..'ゖ') (ch.code + 0x60).toChar() else ch)
            }
            return sb.toString()
        }

        fun toHiragana(s: String): String {
            val sb = StringBuilder(s.length)
            for (ch in s) {
                sb.append(if (ch in 'ァ'..'ヶ') (ch.code - 0x60).toChar() else ch)
            }
            return sb.toString()
        }

        /** Ubah hiragana ke katakana, atau katakana ke hiragana jika tidak ada hiragana. */
        fun toggleKana(s: String): String {
            val hasHira = s.any { it in 'ぁ'..'ゖ' }
            return if (hasHira) toKatakana(s) else toHiragana(s)
        }

        private val TABLE: Map<String, String> = buildMap {
            val v = "aiueo"
            fun row(prefix: String, kana: String) {
                kana.forEachIndexed { i, ch -> put(prefix + v[i], ch.toString()) }
            }
            fun combo(prefix: String, base: String) {
                put(prefix + "ya", base + "ゃ")
                put(prefix + "yu", base + "ゅ")
                put(prefix + "yo", base + "ょ")
            }

            row("", "あいうえお")
            row("k", "かきくけこ")
            row("s", "さしすせそ")
            row("t", "たちつてと")
            row("n", "なにぬねの")
            row("h", "はひふへほ")
            row("m", "まみむめも")
            row("r", "らりるれろ")
            row("g", "がぎぐげご")
            row("z", "ざじずぜぞ")
            row("d", "だぢづでど")
            row("b", "ばびぶべぼ")
            row("p", "ぱぴぷぺぽ")
            row("l", "ぁぃぅぇぉ")
            row("x", "ぁぃぅぇぉ")

            put("ya", "や"); put("yu", "ゆ"); put("yo", "よ")
            put("wa", "わ"); put("wo", "を"); put("wi", "うぃ"); put("we", "うぇ")

            put("shi", "し"); put("chi", "ち"); put("tsu", "つ"); put("fu", "ふ"); put("ji", "じ")
            put("sha", "しゃ"); put("shu", "しゅ"); put("sho", "しょ"); put("she", "しぇ")
            put("cha", "ちゃ"); put("chu", "ちゅ"); put("cho", "ちょ"); put("che", "ちぇ")
            put("ja", "じゃ"); put("ju", "じゅ"); put("jo", "じょ"); put("je", "じぇ")
            put("fa", "ふぁ"); put("fi", "ふぃ"); put("fe", "ふぇ"); put("fo", "ふぉ")
            put("thi", "てぃ"); put("dhi", "でぃ"); put("vu", "ゔ")

            combo("k", "き"); combo("g", "ぎ"); combo("s", "し"); combo("z", "じ")
            combo("t", "ち"); combo("d", "ぢ"); combo("n", "に"); combo("h", "ひ")
            combo("b", "び"); combo("p", "ぴ"); combo("m", "み"); combo("r", "り")
            combo("j", "じ")

            put("xtu", "っ"); put("ltu", "っ"); put("xtsu", "っ"); put("ltsu", "っ")
            put("xya", "ゃ"); put("lya", "ゃ"); put("xyu", "ゅ"); put("lyu", "ゅ")
            put("xyo", "ょ"); put("lyo", "ょ"); put("xwa", "ゎ"); put("lwa", "ゎ")
        }

        private val PREFIXES: Set<String> = buildSet {
            for (key in TABLE.keys) {
                for (i in 1 until key.length) add(key.substring(0, i))
            }
        }
    }
}
