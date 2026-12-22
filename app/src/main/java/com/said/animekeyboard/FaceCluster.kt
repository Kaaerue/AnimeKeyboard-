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
