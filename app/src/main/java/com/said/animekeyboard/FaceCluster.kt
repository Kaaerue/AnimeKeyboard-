package com.said.animekeyboard

import kotlin.math.sqrt

/**
 * Logika murni pengelompokan wajah: tanpa Android, supaya bisa diuji unit
 * test JVM. Embedding adalah vektor identitas 256-D ternormalisasi L2 dari
 * model Intel face-reidentification-retail-0095.
 */
object FaceCluster {

    /**
     * Ambang cosine "orang yang sama". Dipilih konservatif: pada pengukuran
     * paket konversi model ini, 0.34 kira-kira 1 salah terima per 1.000
     * pasangan orang berbeda di LFW (FAR 1e-3), sedangkan ambang paling
     * akuratnya 0.27. Untuk galeri pribadi, mencampur dua orang berbeda
     * lebih menyebalkan daripada memecah satu orang jadi dua kelompok —
     * yang terakhir bisa digabung manual. Jadi pakai 0.34.
     */
    const val SAME_PERSON_THRESHOLD = 0.34f

    /**
     * Ambang centroid untuk menggabungkan dua kelompok yang sudah terbentuk.
     * 0.27 adalah ambang paling akurat model ini di LFW; memakainya untuk
     * centroid (rata-rata banyak wajah, lebih stabil daripada satu pasangan)
     * menyatukan kelompok orang sama yang terpecah saat pindai, tanpa
     * menurunkan ambang penugasan wajah tunggal yang konservatif.
     */
    const val AUTO_MERGE_CENTROID_THRESHOLD = 0.27f

    /**
     * Pasangan anggota terbaik antarkelompok harus mencapai ambang orang
     * sama yang konservatif (0.34) agar jalur "pasangan sangat mirip"
     * boleh menggabungkan kelompok yang centroid-nya belum mencapai 0.27
     * (mis. kelompok kecil berisi pose yang beragam).
     */
    const val AUTO_MERGE_PAIR_THRESHOLD = SAME_PERSON_THRESHOLD

    /**
     * Lantai centroid untuk jalur pasangan: pasangan mirip saja tidak cukup
     * bila rata-rata kedua kelompok jauh (centroid < 0.20), karena itu pola
     * khas rantai penggabungan (chain merging) yang mencampur orang berbeda
     * lewat satu wajah perantara.
     */
    const val AUTO_MERGE_PAIR_CENTROID_FLOOR = 0.20f

    /**
     * Lantai rata-rata cosine semua pasangan anggota antarkelompok. Menjaga
     * agar dua kelompok besar yang hanya mirip di centroid/pasangan terbaik
     * tetapi secara umum berbeda tidak ikut tergabung.
     */
    const val AUTO_MERGE_MEAN_FLOOR = 0.18f

    /** Potret satu kelompok untuk keputusan gabung-otomatis (logika murni). */
    class GroupSnapshot(
        val id: Long,
        val name: String,
        val members: List<FloatArray>,
    )

    /** Satu langkah gabung: kelompok [fromId] dilebur ke [intoId]. */
    data class MergeStep(
        val fromId: Long,
        val intoId: Long,
        val centroidScore: Float,
        val bestPairScore: Float,
    )

    private class WorkingGroup(
        val id: Long,
        var name: String,
        val members: MutableList<FloatArray>,
    )

    /**
     * Rencana gabung-otomatis kelompok yang kemungkinan besar orang sama.
     *
     * Aturan per pasangan kelompok (semua cosine embedding ternormalisasi):
     * gabung bila centroid >= [AUTO_MERGE_CENTROID_THRESHOLD], atau pasangan
     * anggota terbaik >= [AUTO_MERGE_PAIR_THRESHOLD] dengan centroid >=
     * [AUTO_MERGE_PAIR_CENTROID_FLOOR]; keduanya juga wajib rata-rata
     * pasangan anggota >= [AUTO_MERGE_MEAN_FLOOR] sebagai rem rantai.
     *
     * Pasangan paling mirip digabung dulu, centroid dihitung ulang, lalu
     * diulang sampai tidak ada pasangan yang lolos — jadi tiga kelompok
     * orang sama bisa menyatu bertahap, tetapi setiap langkah dinilai ulang
     * dengan data terbaru.
     *
     * Koreksi pengguna dihormati: dua kelompok yang sama-sama sudah diberi
     * nama berbeda tidak pernah digabung otomatis, dan pasangan id di
     * [forbiddenPairs] (mis. wajah yang dikeluarkan manual) dilewati.
     * Tujuan gabung adalah kelompok bernama bila hanya satu yang bernama,
     * selain itu kelompok yang lebih besar; nama tujuan dipertahankan.
     */
    fun autoMergePlan(
        groups: List<GroupSnapshot>,
        forbiddenPairs: Set<Pair<Long, Long>> = emptySet(),
    ): List<MergeStep> {
        val work = groups
            .filter { it.members.isNotEmpty() }
            .map { WorkingGroup(it.id, it.name.trim(), it.members.toMutableList()) }
            .toMutableList()
        fun forbidden(a: Long, b: Long): Boolean =
            (a to b) in forbiddenPairs || (b to a) in forbiddenPairs
        val steps = ArrayList<MergeStep>()
        while (work.size > 1) {
            var bestStep: MergeStep? = null
            var bestRank = Float.NEGATIVE_INFINITY
            var bestFrom: WorkingGroup? = null
            var bestInto: WorkingGroup? = null
            for (i in work.indices) {
                for (j in i + 1 until work.size) {
                    val a = work[i]
                    val b = work[j]
                    if (a.name.isNotEmpty() && b.name.isNotEmpty() &&
                        !a.name.equals(b.name, ignoreCase = true)
                    ) {
                        continue
                    }
                    if (forbidden(a.id, b.id)) continue
                    val centroidA = centroid(a.members) ?: continue
                    val centroidB = centroid(b.members) ?: continue
                    val centroidScore = cosine(centroidA, centroidB)
                    // Saringan murah: di bawah lantai pasangan, aturan apa pun
                    // tidak akan lolos, jadi lewati hitungan pasangan anggota.
                    if (centroidScore < AUTO_MERGE_PAIR_CENTROID_FLOOR) continue
                    var bestPair = -1f
                    var pairSum = 0.0
                    var pairCount = 0
                    for (ma in a.members) {
                        for (mb in b.members) {
                            val s = cosine(ma, mb)
                            if (s > bestPair) bestPair = s
                            pairSum += s
                            pairCount++
                        }
                    }
                    val meanPair = if (pairCount > 0) (pairSum / pairCount).toFloat() else -1f
                    val eligible = meanPair >= AUTO_MERGE_MEAN_FLOOR && (
                        centroidScore >= AUTO_MERGE_CENTROID_THRESHOLD ||
                            bestPair >= AUTO_MERGE_PAIR_THRESHOLD
                        )
                    if (!eligible) continue
                    val rank = 0.6f * centroidScore + 0.4f * bestPair
                    if (rank > bestRank) {
                        val into = when {
                            a.name.isNotEmpty() && b.name.isEmpty() -> a
                            b.name.isNotEmpty() && a.name.isEmpty() -> b
                            a.members.size != b.members.size ->
                                if (a.members.size > b.members.size) a else b
                            else -> if (a.id < b.id) a else b
                        }
                        val from = if (into === a) b else a
                        bestRank = rank
                        bestFrom = from
                        bestInto = into
                        bestStep = MergeStep(from.id, into.id, centroidScore, bestPair)
                    }
                }
            }
            val step = bestStep ?: break
            val from = bestFrom ?: break
            val into = bestInto ?: break
            into.members.addAll(from.members)
            if (into.name.isEmpty()) into.name = from.name
            work.remove(from)
            steps.add(step)
        }
        return steps
    }

    /**
     * Kelompok terbaik untuk wajah baru saat pindai, memakai skor gabungan
     * centroid + anggota terdekat supaya wajah yang sangat mirip satu anggota
     * tidak membentuk kelompok terpecah hanya karena centroid kelompoknya
     * tertarik pose lain. Kelayakan tetap berlapis:
     * centroid >= 0.34 (aturan lama), atau centroid >= 0.27 dengan anggota
     * terdekat >= 0.34, atau anggota terdekat >= 0.42 dengan centroid
     * >= 0.24. Mengembalikan id kelompok, atau -1 untuk kelompok baru.
     */
    fun bestGroupForFace(
        embedding: FloatArray,
        groups: List<GroupSnapshot>,
    ): Long {
        var bestId = -1L
        var bestRank = Float.NEGATIVE_INFINITY
        for (group in groups) {
            if (group.members.isEmpty()) continue
            val centroid = centroid(group.members) ?: continue
            val centroidScore = cosine(embedding, centroid)
            // Di bawah 0.24 tidak ada jalur kelayakan; lewati anggota.
            if (centroidScore < 0.24f) continue
            var nearest = -1f
            for (member in group.members) {
                val s = cosine(embedding, member)
                if (s > nearest) nearest = s
            }
            val eligible =
                centroidScore >= SAME_PERSON_THRESHOLD ||
                    (centroidScore >= AUTO_MERGE_CENTROID_THRESHOLD &&
                        nearest >= AUTO_MERGE_PAIR_THRESHOLD) ||
                    (centroidScore >= 0.24f && nearest >= 0.42f)
            if (!eligible) continue
            val rank = 0.65f * centroidScore + 0.35f * nearest
            if (rank > bestRank) {
                bestRank = rank
                bestId = group.id
            }
        }
        return bestId
    }

    fun normalize(v: FloatArray): FloatArray {
        var sum = 0.0
        for (x in v) sum += x.toDouble() * x
        val norm = sqrt(sum)
        if (norm <= 0.0 || !norm.isFinite()) return v.copyOf()
        return FloatArray(v.size) { (v[it] / norm).toFloat() }
    }

    /** Cosine similarity dua embedding ternormalisasi; -1 bila tidak sebanding. */
    fun cosine(a: FloatArray, b: FloatArray): Float {
        if (a.isEmpty() || a.size != b.size) return -1f
        var sum = 0.0
        for (i in a.indices) sum += a[i].toDouble() * b[i]
        if (!sum.isFinite()) return -1f
        return sum.toFloat().coerceIn(-1f, 1f)
    }

    /** Rata-rata embedding anggota kelompok, dinormalisasi ulang (centroid). */
    fun centroid(members: List<FloatArray>): FloatArray? {
        if (members.isEmpty()) return null
        val dim = members[0].size
        if (dim == 0 || members.any { it.size != dim }) return null
        val acc = FloatArray(dim)
        for (m in members) for (i in 0 until dim) acc[i] += m[i]
        return normalize(acc)
    }

    /**
     * Indeks centroid kelompok yang paling mirip bila kemiripannya mencapai
     * [threshold]; -1 bila wajah ini sebaiknya jadi kelompok baru.
     */
    fun bestGroup(
        embedding: FloatArray,
        centroids: List<FloatArray>,
        threshold: Float = SAME_PERSON_THRESHOLD,
    ): Int {
        var best = -1
        var bestScore = threshold
        for (i in centroids.indices) {
            val s = cosine(embedding, centroids[i])
            if (s >= bestScore) {
                bestScore = s
                best = i
            }
        }
        return best
    }

    /**
     * Transformasi similaritas (rotasi + skala seragam + translasi) kuadrat
     * terkecil yang memetakan titik [src] ke [dst], masing-masing pasangan
     * x,y berurutan. Hasilnya matriks 2x3 baris-mayor (a, -b, tx, b, a, ty),
     * atau null bila titik sumber berimpit.
     */
    fun similarityTransform(src: DoubleArray, dst: DoubleArray): DoubleArray? {
        if (src.size != dst.size || src.size < 4 || src.size % 2 != 0) return null
        val n = src.size / 2
        var msx = 0.0; var msy = 0.0; var mdx = 0.0; var mdy = 0.0
        for (i in 0 until n) {
            msx += src[2 * i]; msy += src[2 * i + 1]
            mdx += dst[2 * i]; mdy += dst[2 * i + 1]
        }
        msx /= n; msy /= n; mdx /= n; mdy /= n
        var sxx = 0.0; var numA = 0.0; var numB = 0.0
        for (i in 0 until n) {
            val x = src[2 * i] - msx
            val y = src[2 * i + 1] - msy
            val u = dst[2 * i] - mdx
            val v = dst[2 * i + 1] - mdy
            sxx += x * x + y * y
            numA += x * u + y * v
            numB += x * v - y * u
        }
        if (sxx <= 0.0) return null
        val a = numA / sxx
        val b = numB / sxx
        return doubleArrayOf(
            a, -b, mdx - (a * msx - b * msy),
            b, a, mdy - (b * msx + a * msy),
        )
    }

    // Templat ArcFace 112x112: mata kiri (sisi gambar), mata kanan, hidung,
    // sudut mulut kiri, sudut mulut kanan.
    private val ARC_TEMPLATE = doubleArrayOf(
        38.2946, 51.6963,
        73.5318, 51.5014,
        56.0252, 71.7366,
        41.5493, 92.3655,
        70.7299, 92.2041,
    )

    /**
     * Matriks 2x3 yang memetakan piksel foto sumber ke crop wajah
     * [outputSize] x [outputSize] yang sejajar dengan templat model
     * embedding Intel (96x112, diskalakan). Mata diurutkan dari sisi gambar:
     * [eyeImageLeft] adalah mata yang tampak di kiri gambar.
     */
    fun embeddingTransform(
        eyeImageLeft: Pair<Double, Double>,
        eyeImageRight: Pair<Double, Double>,
        noseTip: Pair<Double, Double>?,
        mouthCenter: Pair<Double, Double>?,
        outputSize: Int = 128,
    ): DoubleArray? {
        val src = ArrayList<Double>()
        val dst = ArrayList<Double>()
        src.add(eyeImageLeft.first); src.add(eyeImageLeft.second)
        src.add(eyeImageRight.first); src.add(eyeImageRight.second)
        dst.add(ARC_TEMPLATE[0]); dst.add(ARC_TEMPLATE[1])
        dst.add(ARC_TEMPLATE[2]); dst.add(ARC_TEMPLATE[3])
        if (noseTip != null && mouthCenter != null) {
            src.add(noseTip.first); src.add(noseTip.second)
            src.add(mouthCenter.first); src.add(mouthCenter.second)
            dst.add(ARC_TEMPLATE[4]); dst.add(ARC_TEMPLATE[5])
            dst.add((ARC_TEMPLATE[6] + ARC_TEMPLATE[8]) / 2)
            dst.add((ARC_TEMPLATE[7] + ARC_TEMPLATE[9]) / 2)
        }
        val s = similarityTransform(
            src.toDoubleArray(), dst.toDoubleArray(),
        ) ?: return null
        val r = outputSize.toDouble()
        val kx = r / 96.0
        val ky = r / 112.0
        val kt = -8.0 * r / 96.0
        return doubleArrayOf(
            kx * s[0], kx * s[1], kx * s[2] + kt,
            ky * s[3], ky * s[4], ky * s[5],
        )
    }

    private fun List<Double>.toDoubleArray(): DoubleArray {
        val out = DoubleArray(size)
        for (i in indices) out[i] = this[i]
        return out
    }
}
