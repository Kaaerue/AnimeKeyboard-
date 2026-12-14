package com.said.animekeyboard

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Cadangan pengaturan ke satu file JSON: preferensi, kamus pribadi, teks pintas, dan pin clipboard. */
object Backup {

    private const val APP = "AnimeKeyboard"
    private const val PREFS = "anime_kb"

    fun export(ctx: Context): String {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prefs = JSONObject()
        for ((k, v) in sp.all) {
            if (k !in Prefs.BACKUP_KEYS) continue
            val o = JSONObject()
            when (v) {
                is Boolean -> o.put("t", "b").put("v", v)
                is Int -> o.put("t", "i").put("v", v)
                is String -> o.put("t", "s").put("v", v)
                else -> continue
            }
            prefs.put(k, o)
        }
        val words = try {
            val f = File(ctx.filesDir, UserDict.FILE_NAME)
            if (f.exists()) f.readText() else ""
        } catch (e: Exception) {
            ""
        }
        return JSONObject()
            .put("app", APP)
            .put("version", 1)
            .put("prefs", prefs)
            .put("words", words)
            .toString(2)
    }

    /** True kalau berhasil. File yang bukan cadangan Anime Keyboard ditolak tanpa mengubah apa pun. */
    fun restore(ctx: Context, text: String): Boolean {
        try {
            val root = JSONObject(text)
            if (root.optString("app") != APP) return false
            val prefs = root.getJSONObject("prefs")
            val ed = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            val keys = prefs.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k !in Prefs.BACKUP_KEYS) continue
                val o = prefs.getJSONObject(k)
                when (o.getString("t")) {
                    "b" -> ed.putBoolean(k, o.getBoolean("v"))
                    "i" -> ed.putInt(k, o.getInt("v"))
                    "s" -> ed.putString(k, o.getString("v"))
                }
            }
            ed.commit()
            File(ctx.filesDir, UserDict.FILE_NAME).writeText(root.optString("words", ""))
            return true
        } catch (e: Exception) {
            return false
        }
    }
}
