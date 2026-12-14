package com.said.animekeyboard

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File

/**
 * Kamus pribadi: kata yang sering kamu ketik, supaya muncul di saran.
 * Disimpan di file lokal milik aplikasi, tidak pernah dikirim ke mana pun.
 * Satu baris per kata: kata, jumlah, penanda huruf kapital (tab sebagai pemisah).
 */
class UserDict(ctx: Context) {

    class Item(val key: String, val label: String, val count: Int)

    private class Entry(var count: Int, var cap: Boolean)

    private val file = File(ctx.applicationContext.filesDir, FILE_NAME)
    private val words = HashMap<String, Entry>()
    private val handler = Handler(Looper.getMainLooper())
    private var dirty = false
    private val saveRunnable = Runnable { save() }

    init {
        load()
    }

    companion object {
        /** Kata baru tampil di saran setelah diketik sebanyak ini. */
        const val FILE_NAME = "user_words.txt"
        const val MIN_SHOW = 2
        private const val MIN_LEN = 3
        private const val MAX_LEN = 24
        private const val MAX_WORDS = 2000
    }

    private fun form(key: String, e: Entry): String =
        if (e.cap) key.replaceFirstChar { it.uppercase() } else key

    fun load() {
        words.clear()
        try {
            if (!file.exists()) return
            file.forEachLine { line ->
                val p = line.split('\t')
                val c = p.getOrNull(1)?.toIntOrNull()
                if (p.size >= 2 && p[0].isNotEmpty() && c != null) {
                    words[p[0]] = Entry(c, p.getOrNull(2) == "1")
                }
            }
        } catch (ex: Exception) {
            // file rusak: mulai dari kosong
        }
    }

    /** Muat ulang dari disk (mis. setelah pengaturan menghapus kata), kecuali ada perubahan yang belum disimpan. */
    fun reloadIfClean() {
        if (!dirty) load()
    }

    fun save() {
        handler.removeCallbacks(saveRunnable)
        if (!dirty) return
        dirty = false
        try {
            val sb = StringBuilder()
            for ((w, en) in words) {
                sb.append(w).append('\t').append(en.count).append('\t')
                    .append(if (en.cap) "1" else "0").append('\n')
            }
            file.writeText(sb.toString())
        } catch (ex: Exception) {
            // gagal menyimpan: abaikan, keyboard tetap jalan
        }
    }

    /** Catat satu kata yang selesai diketik. [cap] true kalau ditulis kapital di tengah kalimat (nama, dll). */
    fun learn(word: String, cap: Boolean) {
        val key = word.lowercase()
        if (key.length < MIN_LEN || key.length > MAX_LEN) return
        val e = words.getOrPut(key) { Entry(0, false) }
        e.count++
        if (cap) e.cap = true
        if (words.size > MAX_WORDS) prune()
        dirty = true
        handler.removeCallbacks(saveRunnable)
        handler.postDelayed(saveRunnable, 5000)
    }

    private fun prune() {
        val drop = words.size - MAX_WORDS * 9 / 10
        val victims = words.entries.sortedBy { it.value.count }.take(drop).map { it.key }
        for (k in victims) words.remove(k)
    }

    fun knows(word: String): Boolean = (words[word.lowercase()]?.count ?: 0) >= MIN_SHOW

    fun suggest(prefix: String, n: Int): List<String> {
        val p = prefix.lowercase()
        if (p.isEmpty()) return emptyList()
        return words.entries
            .filter { it.value.count >= MIN_SHOW && it.key.length > p.length && it.key.startsWith(p) }
            .sortedByDescending { it.value.count }
            .take(n)
            .map { form(it.key, it.value) }
    }

    /** Kata yang sudah tampil di saran, urut dari yang paling sering. */
    fun items(): List<Item> =
        words.entries
            .filter { it.value.count >= MIN_SHOW }
            .sortedByDescending { it.value.count }
            .map { Item(it.key, form(it.key, it.value), it.value.count) }

    fun remove(keys: Collection<String>) {
        for (k in keys) words.remove(k)
        dirty = true
        save()
    }

    fun clear() {
        words.clear()
        dirty = true
        save()
    }
}
