package com.said.animekeyboard

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore

/** Satu foto di galeri perangkat (MediaStore), metadata saja. */
data class DevicePhoto(
    val id: Long,
    val uri: String,
    val bucketId: String,
    val bucketName: String,
    val dateModified: Long,
    val size: Long,
) {
    /** Tanda tangan perubahan untuk cache pindai wajah. */
    val sig: String get() = "ms_${dateModified}_$size"
}

/** Album/folder MediaStore beserta foto sampulnya. */
data class DeviceAlbum(
    val bucketId: String,
    val name: String,
    val count: Int,
    val coverUri: String,
)

/**
 * Membaca daftar foto perangkat dari MediaStore. Hanya dipanggil bila izin
 * galeri diberikan pengguna; tanpa izin hasilnya kosong. Urut terbaru dulu.
 * Panggil dari thread latar.
 */
object MediaGallery {

    fun queryPhotos(ctx: Context): List<DevicePhoto> {
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = mutableListOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.SIZE,
        )
        if (Build.VERSION.SDK_INT >= 29) {
            projection.add(MediaStore.Images.Media.BUCKET_ID)
            projection.add(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        }
        val sort = "${MediaStore.Images.Media.DATE_TAKEN} DESC, " +
            "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
        val out = ArrayList<DevicePhoto>()
        try {
            ctx.contentResolver.query(
                collection, projection.toTypedArray(), null, null, sort,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val modCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED)
                val sizeCol = cursor.getColumnIndex(MediaStore.Images.Media.SIZE)
                val bucketCol = if (Build.VERSION.SDK_INT >= 29) {
                    cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_ID)
                } else {
                    -1
                }
                val bucketNameCol = if (Build.VERSION.SDK_INT >= 29) {
                    cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                } else {
                    -1
                }
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    out.add(
                        DevicePhoto(
                            id = id,
                            uri = ContentUris.withAppendedId(collection, id).toString(),
                            bucketId = if (bucketCol >= 0) {
                                cursor.getString(bucketCol) ?: ""
                            } else {
                                ""
                            },
                            bucketName = if (bucketNameCol >= 0) {
                                cursor.getString(bucketNameCol) ?: "Album"
                            } else {
                                "Semua foto"
                            },
                            dateModified = if (modCol >= 0) cursor.getLong(modCol) else 0L,
                            size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L,
                        ),
                    )
                }
            }
        } catch (e: Exception) {
            // tanpa izin / penyedia bermasalah: galeri manual tetap jalan
            return emptyList()
        }
        return out
    }

    fun albums(photos: List<DevicePhoto>): List<DeviceAlbum> {
        val byBucket = LinkedHashMap<String, MutableList<DevicePhoto>>()
        for (p in photos) byBucket.getOrPut(p.bucketId) { ArrayList() }.add(p)
        return byBucket.entries
            .map { (bucketId, list) ->
                DeviceAlbum(
                    bucketId = bucketId,
                    name = list.first().bucketName.ifEmpty { "Album" },
                    count = list.size,
                    coverUri = list.first().uri,
                )
            }
            .sortedByDescending { it.count }
    }
}
