package com.said.animekeyboard

import android.content.Context
import kotlin.math.abs

/**
 * Saran kata dan koreksi otomatis dari kamus kecil di res/raw.
 * Kamus Inggris/Indonesia: satu kata per baris, urut dari yang paling sering.
 * Kamus Jepang: romaji,kana,kanji.
 */
object Suggester {

    class JaEntry(val romaji: String, val kana: String, val kanji: String?)

    @Volatile private var en: List<String> = emptyList()
    @Volatile private var id: List<String> = emptyList()
    @Volatile private var ja: List<JaEntry> = emptyList()
    @Volatile private var enSet: Set<String> = emptySet()
    @Volatile private var idSet: Set<String> = emptySet()
    @Volatile private var started = false

    fun load(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        Thread {
            try {
                val e = readLines(app, R.raw.words_en).distinct()
                en = e
                enSet = e.toHashSet()
                val i = readLines(app, R.raw.words_id).distinct()
                id = i
                idSet = i.toHashSet()
                ja = readLines(app, R.raw.words_ja).mapNotNull { parseJa(it) }
            } catch (e: Exception) {
                // kamus gagal dimuat: saran kosong, keyboard tetap jalan
            }
        }.start()
    }

    private fun readLines(ctx: Context, res: Int): List<String> =
        ctx.resources.openRawResource(res).bufferedReader(Charsets.UTF_8).use { r ->
            r.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        }

    private fun parseJa(line: String): JaEntry? {
        val p = line.split(',')
        if (p.size < 2) return null
        val romaji = p[0].trim().lowercase()
        val kana = p[1].trim()
        if (romaji.isEmpty() || kana.isEmpty()) return null
        val kanji = p.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() }
        return JaEntry(romaji, kana, kanji)
    }

    // ------------------------------------------------------------------ util

    /** Kata di ujung teks sebelum kursor (huruf dan apostrof). */
    fun trailingWord(text: String): String {
        var i = text.length
        while (i > 0 && (text[i - 1].isLetter() || text[i - 1] == '\'')) i--
        return text.substring(i).trimStart('\'')
    }

    fun applyCase(typed: String, candidate: String): String = when {
        typed.length > 1 && typed.all { it.isUpperCase() } -> candidate.uppercase()
        typed.isNotEmpty() && typed[0].isUpperCase() ->
            candidate.replaceFirstChar { it.uppercase() }
        else -> candidate
    }

    private fun lists(lang: String): List<List<String>> = when (lang) {
        "en" -> listOf(en)
        "id" -> listOf(id)
        else -> listOf(en, id)
    }

    private fun isKnown(word: String, lang: String): Boolean = when (lang) {
        "en" -> word in enSet
        "id" -> word in idSet
        else -> word in enSet || word in idSet
    }

    // --------------------------------------------------------- Inggris / Indo

    fun suggest(prefix: String, lang: String, n: Int): List<String> {
        val p = prefix.lowercase()
        if (p.isEmpty()) return emptyList()
        val ls = lists(lang)
        val maxSize = ls.maxOf { it.size }
        val out = ArrayList<String>()
        var rank = 0
        while (rank < maxSize && out.size < n) {
            for (l in ls) {
                if (rank >= l.size) continue
                val w = l[rank]
                if (w.length > p.length && w.startsWith(p) && w !in out) {
                    out.add(w)
                    if (out.size >= n) break
                }
            }
            rank++
        }
        return out
    }

    /** Koreksi: kata tidak dikenal yang selisih satu huruf dari kata kamus. */
    fun correct(word: String, lang: String): String? {
        val w = word.lowercase()
        if (w.length < 4 || isKnown(w, lang)) return null
        val ls = lists(lang)
        val maxSize = ls.maxOf { it.size }
        for (rank in 0 until maxSize) {
            for (l in ls) {
                if (rank >= l.size) continue
                val c = l[rank]
                if (c.length >= 3 && c[0] == w[0] && withinOneEdit(w, c)) return c
            }
        }
        return null
    }

    /** True kalau a dan b beda paling banyak satu huruf (ganti, tambah, hapus, atau tukar dua huruf bersebelahan). */
    fun withinOneEdit(a: String, b: String): Boolean {
        if (a == b) return true
        val la = a.length
        val lb = b.length
        if (abs(la - lb) > 1) return false
        if (la == lb) {
            var first = -1
            var second = -1
            var count = 0
            for (i in 0 until la) {
                if (a[i] != b[i]) {
                    count++
                    if (count == 1) first = i else if (count == 2) second = i else return false
                }
            }
            if (count == 1) return true
            return count == 2 && second == first + 1 && a[first] == b[second] && a[second] == b[first]
        }
        val s = if (la < lb) a else b
        val l = if (la < lb) b else a
        var i = 0
        var j = 0
        var skipped = false
        while (i < s.length && j < l.length) {
            if (s[i] == l[j]) {
                i++
                j++
            } else {
                if (skipped) return false
                skipped = true
                j++
            }
        }
        return true
    }

    // ---------------------------------------------------------------- Jepang

    /** Saran kanji/kana dari romaji yang sedang diketik. */
    fun suggestJa(raw: String, katakana: Boolean, n: Int): List<String> {
        val r = raw.lowercase()
        if (r.isEmpty()) return emptyList()
        fun kana(s: String) = if (katakana) RomajiConverter.toKatakana(s) else s
        val out = LinkedHashSet<String>()
        var firstExactKana: String? = null
        for (e in ja) {
            if (e.romaji == r) {
                if (firstExactKana == null) firstExactKana = kana(e.kana)
                out.add(e.kanji ?: kana(e.kana))
            }
        }
        for (e in ja) {
            if (out.size >= n) break
            if (e.romaji.length > r.length && e.romaji.startsWith(r)) out.add(e.kanji ?: kana(e.kana))
        }
        firstExactKana?.let { if (out.size < n) out.add(it) }
        return out.take(n)
    }
}
