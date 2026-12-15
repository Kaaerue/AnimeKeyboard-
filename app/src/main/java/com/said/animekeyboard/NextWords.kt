package com.said.animekeyboard

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File

/**
 * Prediksi kata berikutnya: mengingat kata apa yang biasa kamu ketik setelah kata tertentu
 * (misalnya "terima" lalu "kasih"). Disimpan di file lokal milik aplikasi, tidak pernah dikirim
 * ke mana pun, dan bisa dihapus dari pengaturan.
 * Satu baris per pasangan: kata sebelumnya, kata berikutnya, jumlah (tab sebagai pemisah).
 */
class NextWords(ctx: Context) {

    /** [label] adalah bentuk penulisan terakhir (huruf besar nama tetap terjaga). */
    private class Entry(var label: String, var count: Int)

    private val file = File(ctx.applicationContext.filesDir, FILE_NAME)
    private val pairs = HashMap<String, HashMap<String, Entry>>()
    private var size = 0
    private val handler = Handler(Looper.getMainLooper())
    private var dirty = false
    private val saveRunnable = Runnable { save() }

    init {
        load()
    }

    companion object {
        const val FILE_NAME = "next_words.txt"

        /** Prediksi tanpa awalan baru tampil setelah pasangan terlihat sebanyak ini. */
        const val MIN_SHOW = 2
        private const val MAX_LEN = 24
        private const val MAX_PAIRS = 6000
        private const val MAX_PER_PREV = 12
    }

    fun load() {
        pairs.clear()
        size = 0
        try {
            if (!file.exists()) return
            file.forEachLine { line ->
                val p = line.split('\t')
                val c = p.getOrNull(2)?.toIntOrNull()
                if (p.size >= 3 && p[0].isNotEmpty() && p[1].isNotEmpty() && c != null) {
                    put(p[0], p[1], c)
                }
            }
        } catch (ex: Exception) {
            // file rusak: mulai dari kosong
            pairs.clear()
            size = 0
        }
    }

    /** Muat ulang dari disk (mis. setelah pengaturan menghapus data), kecuali ada perubahan yang belum disimpan. */
    fun reloadIfClean() {
        if (!dirty) load()
    }

    fun save() {
        handler.removeCallbacks(saveRunnable)
        if (!dirty) return
        dirty = false
        try {
            val sb = StringBuilder()
            for ((prev, nexts) in pairs) {
                for (e in nexts.values) {
                    sb.append(prev).append('\t').append(e.label).append('\t').append(e.count).append('\n')
                }
            }
            file.writeText(sb.toString())
        } catch (ex: Exception) {
            // gagal menyimpan: abaikan, keyboard tetap jalan
        }
    }

    private fun put(prev: String, label: String, count: Int) {
        val nexts = pairs.getOrPut(prev.lowercase()) { HashMap() }
        val key = label.lowercase()
        val e = nexts[key]
        if (e == null) {
            nexts[key] = Entry(label, count)
            size++
        } else {
            e.count += count
            e.label = label
        }
    }

    /** Catat bahwa [next] diketik tepat setelah [prev]. Keduanya harus berupa satu kata utuh. */
    fun learn(prev: String, next: String) {
        if (prev.isEmpty() || next.isEmpty() || prev.length > MAX_LEN || next.length > MAX_LEN) return
        put(prev, next, 1)
        val nexts = pairs[prev.lowercase()]
        if (nexts != null && nexts.size > MAX_PER_PREV) {
            val keep = next.lowercase()
            val victim = nexts.entries.filter { it.key != keep }.minByOrNull { it.value.count }
            if (victim != null) {
                nexts.remove(victim.key)
                size--
            }
        }
        if (size > MAX_PAIRS) prune()
        dirty = true
        handler.removeCallbacks(saveRunnable)
        handler.postDelayed(saveRunnable, 5000)
    }

    private fun prune() {
        val all = ArrayList<Triple<String, String, Int>>(size)
        for ((prev, nexts) in pairs) for ((k, e) in nexts) all.add(Triple(prev, k, e.count))
        all.sortBy { it.third }
        for ((prev, k, _) in all.take(size - MAX_PAIRS * 9 / 10)) {
            val nexts = pairs[prev] ?: continue
            if (nexts.remove(k) != null) size--
            if (nexts.isEmpty()) pairs.remove(prev)
        }
    }

    /**
     * Kata yang paling sering mengikuti [prev]. Kalau [prefix] diisi, hanya yang diawali [prefix]
     * dan lebih panjang darinya, dan satu kali muncul sudah cukup. Tanpa awalan, butuh [MIN_SHOW] kali.
     */
    fun predict(prev: String, n: Int, prefix: String = ""): List<String> {
        val nexts = pairs[prev.lowercase()] ?: return emptyList()
        val p = prefix.lowercase()
        val min = if (p.isEmpty()) MIN_SHOW else 1
        return nexts.entries
            .filter { it.value.count >= min && it.key.length > p.length && it.key.startsWith(p) }
            .sortedByDescending { it.value.count }
            .take(n)
            .map { it.value.label }
    }

    /** Jumlah pasangan yang tersimpan. */
    fun count(): Int = size

    fun clear() {
        pairs.clear()
        size = 0
        dirty = true
        save()
    }
}
