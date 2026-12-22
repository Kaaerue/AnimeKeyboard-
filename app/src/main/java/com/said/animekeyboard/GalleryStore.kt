package com.said.animekeyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** Satu foto yang dipilih pengguna untuk panel Galeri. File aslinya tidak disalin. */
data class GalleryPhoto(
    val uri: String,
    val favorite: Boolean,
    val addedAt: Long,
)

/**
 * Penyimpanan daftar foto panel Galeri.
 *
 * Foto pilihan manual disimpan sebagai URI dokumen dari pemilih foto sistem
 * (persistable URI permission). Foto galeri perangkat dibaca langsung dari
 * MediaStore bila izin galeri diberikan; yang disimpan lokal hanya tanda
 * favorit dan daftar foto yang disembunyikan dari galeri aplikasi.
 * Menghapus/menyembunyikan foto di sini tidak pernah menghapus file aslinya.
 */
class GalleryStore(ctx: Context) {

    private val sp = ctx.getSharedPreferences("anime_kb_gallery", Context.MODE_PRIVATE)

    // cache sederhana: galeri perangkat bisa ribuan foto, jangan parse ulang
    // JSON / baca set favorit untuk setiap foto saat menggambar grid
    private var loadCache: List<GalleryPhoto>? = null
    private var favCache: Set<String>? = null
    private var hiddenCache: Set<String>? = null

    fun load(): List<GalleryPhoto> {
        loadCache?.let { return it }
        val loaded = try {
            val a = JSONArray(sp.getString(KEY, "[]") ?: "[]")
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                GalleryPhoto(
                    uri = o.getString("uri"),
                    favorite = o.optBoolean("fav", false),
                    addedAt = o.optLong("at", 0L),
                )
            }.filter { it.uri.isNotEmpty() }
        } catch (e: Exception) {
            emptyList()
        }
        loadCache = loaded
        return loaded
    }

    private fun save(photos: List<GalleryPhoto>) {
        val a = JSONArray()
        for (p in photos) {
            a.put(
                JSONObject()
                    .put("uri", p.uri)
                    .put("fav", p.favorite)
                    .put("at", p.addedAt),
            )
        }
        sp.edit().putString(KEY, a.toString()).apply()
        loadCache = photos
    }

    /** Tambahkan URI baru (yang sudah ada dilewati). Mengembalikan jumlah yang benar-benar baru. */
    fun add(uris: List<Uri>): Int {
        val current = load().toMutableList()
        val known = current.map { it.uri }.toHashSet()
        var added = 0
        val now = System.currentTimeMillis()
        for (uri in uris) {
            val s = uri.toString()
            if (s.isEmpty() || s in known) continue
            // foto terbaru tampil paling depan
            current.add(0, GalleryPhoto(s, favorite = false, addedAt = now + added))
            known.add(s)
            added++
        }
        if (added > 0) save(current)
        return added
    }

    fun setFavorite(uri: String, favorite: Boolean) {
        save(load().map { if (it.uri == uri) it.copy(favorite = favorite) else it })
        val favs = favoriteUris().toMutableSet()
        if (favorite) favs.add(uri) else favs.remove(uri)
        sp.edit().putStringSet(KEY_FAVS, favs).apply()
        favCache = favs
    }

    /** Favorit untuk foto apa pun (pilihan manual maupun MediaStore). */
    fun isFavorite(uri: String): Boolean =
        uri in favoriteUris() || load().any { it.uri == uri && it.favorite }

    fun favoriteUris(): Set<String> {
        favCache?.let { return it }
        val loaded = sp.getStringSet(KEY_FAVS, emptySet()) ?: emptySet()
        favCache = loaded
        return loaded
    }

    /** Foto MediaStore yang disembunyikan dari galeri aplikasi (file tetap ada). */
    fun isHidden(uri: String): Boolean {
        hiddenCache?.let { return uri in it }
        val loaded = sp.getStringSet(KEY_HIDDEN, emptySet()) ?: emptySet()
        hiddenCache = loaded
        return uri in loaded
    }

    fun setHidden(uri: String, hidden: Boolean) {
        val set = (sp.getStringSet(KEY_HIDDEN, emptySet()) ?: emptySet()).toMutableSet()
        if (hidden) set.add(uri) else set.remove(uri)
        sp.edit().putStringSet(KEY_HIDDEN, set).apply()
        hiddenCache = set
    }

    fun remove(uri: String) {
        save(load().filter { it.uri != uri })
        setFavorite(uri, false)
    }

    private companion object {
        const val KEY = "photos"
        const val KEY_FAVS = "favorite_uris"
        const val KEY_HIDDEN = "hidden_uris"
    }
}

/**
 * Decode gambar dari URI dokumen secara tersampel supaya hemat memori,
 * sekalian memutar mengikuti EXIF. Mengembalikan null bila URI tidak lagi
 * bisa diakses atau isinya bukan gambar yang bisa dibaca.
 * Panggil dari thread latar, bukan thread UI.
 */
fun decodeGalleryBitmap(ctx: Context, uri: Uri, maxPx: Int): Bitmap? {
    return try {
        val resolver = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxPx || bounds.outHeight / sample > maxPx) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null
        val orientation = try {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) {
            decoded
        } else {
            val rotated = Bitmap.createBitmap(
                decoded, 0, 0, decoded.width, decoded.height,
                Matrix().apply { postRotate(degrees) }, true,
            )
            if (rotated !== decoded) decoded.recycle()
            rotated
        }
    } catch (e: Exception) {
        null
    }
}
