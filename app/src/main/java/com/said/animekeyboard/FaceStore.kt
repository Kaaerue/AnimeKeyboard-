package com.said.animekeyboard

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Kelompok orang hasil pengelompokan wajah. Nama kosong = belum diberi nama. */
data class PersonGroup(val id: Long, val name: String)

/**
 * Satu wajah terdeteksi di satu foto. Kotak wajah ternormalisasi 0..1
 * terhadap foto (kiri, atas, kanan, bawah). Embedding hanya disimpan lokal
 * di perangkat dan bisa dihapus kapan saja dari tab Wajah.
 */
class FaceRecord(
    val id: Long,
    val photoUri: String,
    val box: FloatArray,
    val embedding: FloatArray,
    var groupId: Long,
)

/** Catatan foto yang sudah dipindai, untuk cache pindai inkremental. */
data class ScannedPhoto(
    val uri: String,
    /** Tanda tangan perubahan foto (mis. tanggal diubah + ukuran). */
    val sig: String,
    val faceCount: Int,
    /** Wajah yang dilewati karena terlalu kecil/miring. */
    val skipped: Int,
)

/**
 * Penyimpanan lokal data wajah: kelompok orang, wajah + embedding, dan
 * catatan foto yang sudah dipindai. Semua di SharedPreferences aplikasi,
 * tidak pernah dikirim ke mana pun (aplikasi tidak punya izin internet).
 */
class FaceStore(ctx: Context) {

    private val sp = ctx.getSharedPreferences("anime_kb_faces", Context.MODE_PRIVATE)

    private var groupsCache: MutableList<PersonGroup>? = null
    private var facesCache: MutableList<FaceRecord>? = null
    private var scannedCache: MutableMap<String, ScannedPhoto>? = null

    // Wajah yang dikeluarkan manual: faceId -> groupId asalnya. Gabung
    // otomatis tidak boleh menyatukan kembali pasangan itu. Kunci baru,
    // aditif: data versi lama tetap terbaca (kunci tidak ada = kosong).
    private var manualOutCache: MutableMap<Long, Long>? = null

    @Synchronized
    fun groups(): List<PersonGroup> = loadGroups().toList()

    @Synchronized
    fun faces(): List<FaceRecord> = loadFaces().toList()

    @Synchronized
    fun facesOfGroup(groupId: Long): List<FaceRecord> =
        loadFaces().filter { it.groupId == groupId }

    @Synchronized
    fun scanned(): Map<String, ScannedPhoto> = loadScanned().toMap()

    @Synchronized
    fun scannedSig(uri: String): String? = loadScanned()[uri]?.sig

    @Synchronized
    fun isEmpty(): Boolean = loadFaces().isEmpty() && loadScanned().isEmpty()

    /** Centroid tiap kelompok (sejajar dengan [groups]), untuk clustering. */
    @Synchronized
    fun centroids(): List<Pair<Long, FloatArray>> {
        val byGroup = loadFaces().groupBy { it.groupId }
        return loadGroups().mapNotNull { g ->
            val members = byGroup[g.id].orEmpty().map { it.embedding }
            FaceCluster.centroid(members)?.let { g.id to it }
        }
    }

    /** Potret semua kelompok + embedding anggotanya, untuk clustering. */
    @Synchronized
    fun snapshots(): List<FaceCluster.GroupSnapshot> {
        val byGroup = loadFaces().groupBy { it.groupId }
        return loadGroups().map { g ->
            FaceCluster.GroupSnapshot(
                g.id, g.name,
                byGroup[g.id].orEmpty().map { it.embedding },
            )
        }
    }

    /**
     * Gabungkan otomatis kelompok yang kemungkinan besar orang sama
     * (aturan di [FaceCluster.autoMergePlan]). Mengembalikan jumlah
     * kelompok yang dilebur; 0 berarti tidak ada yang perlu digabung.
     * Dua kelompok bernama berbeda dan pasangan yang pernah dipisahkan
     * manual tidak digabung.
     */
    @Synchronized
    fun autoMergeGroups(): Int {
        val forbidden = HashSet<Pair<Long, Long>>()
        val facesById = loadFaces().associateBy { it.id }
        for ((faceId, formerGroupId) in loadManualOut()) {
            val face = facesById[faceId] ?: continue
            if (face.groupId != formerGroupId) {
                forbidden.add(face.groupId to formerGroupId)
            }
        }
        val plan = FaceCluster.autoMergePlan(snapshots(), forbidden)
        if (plan.isEmpty()) return 0
        val faces = loadFaces()
        val groups = loadGroups()
        for (step in plan) {
            for (f in faces) if (f.groupId == step.fromId) f.groupId = step.intoId
            groups.removeAll { it.id == step.fromId }
        }
        pruneEmptyGroups()
        saveAll()
        return plan.size
    }

    /**
     * Catat hasil pindai satu foto: wajah lama foto itu diganti yang baru
     * (kelompok kosong yang ditinggalkan dibersihkan), lalu catatan pindai
     * diperbarui. Wajah baru harus sudah punya groupId (lihat [newGroup]).
     */
    @Synchronized
    fun recordScan(photo: ScannedPhoto, newFaces: List<FaceRecord>) {
        val faces = loadFaces()
        val removedIds = faces.filter { it.photoUri == photo.uri }.map { it.id }
        faces.removeAll { it.photoUri == photo.uri }
        faces.addAll(newFaces)
        // Wajah hasil pindai ulang adalah catatan baru; tanda "dikeluarkan
        // manual" wajah lama tidak bisa dipetakan ke wajah baru.
        for (id in removedIds) loadManualOut().remove(id)
        loadScanned()[photo.uri] = photo
        pruneEmptyGroups()
        saveAll()
    }

    @Synchronized
    fun newGroup(name: String = ""): PersonGroup {
        val groups = loadGroups()
        val id = (groups.maxOfOrNull { it.id } ?: 0L) + 1L
        val group = PersonGroup(id, name)
        groups.add(group)
        saveAll()
        return group
    }

    @Synchronized
    fun nextFaceId(): Long = (loadFaces().maxOfOrNull { it.id } ?: 0L) + 1L

    @Synchronized
    fun renameGroup(groupId: Long, name: String) {
        val groups = loadGroups()
        val i = groups.indexOfFirst { it.id == groupId }
        if (i >= 0) {
            groups[i] = groups[i].copy(name = name.trim())
            saveAll()
        }
    }

    /** Gabungkan kelompok [fromId] ke [intoId]; nama tujuan dipertahankan. */
    @Synchronized
    fun mergeGroups(fromId: Long, intoId: Long) {
        if (fromId == intoId) return
        for (f in loadFaces()) if (f.groupId == fromId) f.groupId = intoId
        loadGroups().removeAll { it.id == fromId }
        saveAll()
    }

    /** Keluarkan satu wajah dari kelompoknya menjadi kelompok sendiri. */
    @Synchronized
    fun removeFaceFromGroup(faceId: Long): Long? {
        val face = loadFaces().firstOrNull { it.id == faceId } ?: return null
        if (loadFaces().count { it.groupId == face.groupId } <= 1) return face.groupId
        val formerGroupId = face.groupId
        val group = newGroup()
        face.groupId = group.id
        // Ingat pemisahan manual ini: gabung otomatis tidak boleh
        // menyatukan wajah ini kembali ke kelompok asalnya.
        loadManualOut()[faceId] = formerGroupId
        saveAll()
        return group.id
    }

    /** Hapus semua wajah satu kelompok (foto dan catatan pindainya tetap). */
    @Synchronized
    fun deleteGroup(groupId: Long) {
        val removedIds = loadFaces().filter { it.groupId == groupId }.map { it.id }
        loadFaces().removeAll { it.groupId == groupId }
        loadGroups().removeAll { it.id == groupId }
        for (id in removedIds) loadManualOut().remove(id)
        loadManualOut().entries.removeAll { it.value == groupId }
        saveAll()
    }

    /** Foto dilepas dari galeri aplikasi: data wajah + catatan pindainya ikut bersih. */
    @Synchronized
    fun removePhoto(uri: String) {
        val removedIds = loadFaces().filter { it.photoUri == uri }.map { it.id }
        loadFaces().removeAll { it.photoUri == uri }
        loadScanned().remove(uri)
        for (id in removedIds) loadManualOut().remove(id)
        pruneEmptyGroups()
        saveAll()
    }

    /** Hapus seluruh data wajah: kelompok, embedding, dan catatan pindai. */
    @Synchronized
    fun clearAll() {
        groupsCache = ArrayList()
        facesCache = ArrayList()
        scannedCache = HashMap()
        manualOutCache = HashMap()
        sp.edit().clear().apply()
    }

    private fun pruneEmptyGroups() {
        val used = loadFaces().map { it.groupId }.toHashSet()
        loadGroups().removeAll { it.id !in used }
    }

    // ------------------------------------------------------------ muat/simpan

    private fun loadGroups(): MutableList<PersonGroup> {
        groupsCache?.let { return it }
        val out = ArrayList<PersonGroup>()
        try {
            val a = JSONArray(sp.getString(KEY_GROUPS, "[]") ?: "[]")
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(PersonGroup(o.getLong("id"), o.optString("name", "")))
            }
        } catch (e: Exception) {
            out.clear()
        }
        groupsCache = out
        return out
    }

    private fun loadFaces(): MutableList<FaceRecord> {
        facesCache?.let { return it }
        val out = ArrayList<FaceRecord>()
        try {
            val a = JSONArray(sp.getString(KEY_FACES, "[]") ?: "[]")
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val boxArr = o.getJSONArray("box")
                out.add(
                    FaceRecord(
                        id = o.getLong("id"),
                        photoUri = o.getString("uri"),
                        box = FloatArray(4) { boxArr.optDouble(it, 0.0).toFloat() },
                        embedding = decodeEmbedding(o.getString("emb")),
                        groupId = o.getLong("g"),
                    ),
                )
            }
        } catch (e: Exception) {
            out.clear()
        }
        facesCache = out
        return out
    }

    private fun loadScanned(): MutableMap<String, ScannedPhoto> {
        scannedCache?.let { return it }
        val out = HashMap<String, ScannedPhoto>()
        try {
            val a = JSONArray(sp.getString(KEY_SCANNED, "[]") ?: "[]")
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val uri = o.getString("uri")
                out[uri] = ScannedPhoto(
                    uri = uri,
                    sig = o.optString("sig", ""),
                    faceCount = o.optInt("faces", 0),
                    skipped = o.optInt("skip", 0),
                )
            }
        } catch (e: Exception) {
            out.clear()
        }
        scannedCache = out
        return out
    }

    private fun loadManualOut(): MutableMap<Long, Long> {
        manualOutCache?.let { return it }
        val out = HashMap<Long, Long>()
        try {
            val o = JSONObject(sp.getString(KEY_MANUAL_OUT, "{}") ?: "{}")
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val faceId = k.toLongOrNull() ?: continue
                out[faceId] = o.getLong(k)
            }
        } catch (e: Exception) {
            out.clear()
        }
        manualOutCache = out
        return out
    }

    private fun saveAll() {
        val groups = JSONArray()
        for (g in loadGroups()) {
            groups.put(JSONObject().put("id", g.id).put("name", g.name))
        }
        val faces = JSONArray()
        for (f in loadFaces()) {
            val box = JSONArray()
            for (v in f.box) box.put(v.toDouble())
            faces.put(
                JSONObject()
                    .put("id", f.id)
                    .put("uri", f.photoUri)
                    .put("box", box)
                    .put("emb", encodeEmbedding(f.embedding))
                    .put("g", f.groupId),
            )
        }
        val scanned = JSONArray()
        for (s in loadScanned().values) {
            scanned.put(
                JSONObject()
                    .put("uri", s.uri)
                    .put("sig", s.sig)
                    .put("faces", s.faceCount)
                    .put("skip", s.skipped),
            )
        }
        val manualOut = JSONObject()
        for ((faceId, groupId) in loadManualOut()) {
            manualOut.put(faceId.toString(), groupId)
        }
        sp.edit()
            .putString(KEY_GROUPS, groups.toString())
            .putString(KEY_FACES, faces.toString())
            .putString(KEY_SCANNED, scanned.toString())
            .putString(KEY_MANUAL_OUT, manualOut.toString())
            .apply()
    }

    private fun encodeEmbedding(v: FloatArray): String {
        val buf = ByteBuffer.allocate(v.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (x in v) buf.putFloat(x)
        return Base64.encodeToString(buf.array(), Base64.NO_WRAP)
    }

    private fun decodeEmbedding(s: String): FloatArray {
        val bytes = Base64.decode(s, Base64.NO_WRAP)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(bytes.size / 4) { buf.getFloat(it * 4) }
    }

    private companion object {
        const val KEY_GROUPS = "groups"
        const val KEY_FACES = "faces"
        const val KEY_SCANNED = "scanned"
        const val KEY_MANUAL_OUT = "manual_out"
    }
}
