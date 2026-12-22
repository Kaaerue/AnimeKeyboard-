package com.said.animekeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Uji logika murni pengelompokan wajah. Workflow CI yang ada hanya
 * menjalankan assembleRelease, jadi test ini dijalankan manual lewat
 * `./gradlew testDebugUnitTest` (tidak diubah workflow-nya).
 */
class FaceClusterTest {

    private fun vec(vararg v: Float): FloatArray = FaceCluster.normalize(floatArrayOf(*v))

    @Test
    fun cosineIdenticalIsOne() {
        val a = vec(1f, 2f, 3f)
        assertEquals(1f, FaceCluster.cosine(a, a), 0.001f)
    }

    @Test
    fun cosineOrthogonalIsZero() {
        assertEquals(0f, FaceCluster.cosine(vec(1f, 0f), vec(0f, 1f)), 0.001f)
    }

    @Test
    fun cosineMismatchedSizeIsMinusOne() {
        assertEquals(-1f, FaceCluster.cosine(vec(1f, 0f), vec(1f, 0f, 0f)), 0f)
    }

    @Test
    fun bestGroupPicksMostSimilarAboveThreshold() {
        val centroids = listOf(vec(1f, 0f, 0f), vec(0f, 1f, 0f))
        assertEquals(1, FaceCluster.bestGroup(vec(0.1f, 1f, 0f), centroids))
    }

    @Test
    fun bestGroupRejectsBelowConservativeThreshold() {
        // cosine ~0.29: di atas ambang paling akurat 0.27, tapi di bawah
        // ambang konservatif 0.34, jadi harus jadi kelompok baru.
        val centroids = listOf(vec(1f, 0f))
        val candidate = vec(0.29f, 0.957f)
        assertEquals(-1, FaceCluster.bestGroup(candidate, centroids))
    }

    @Test
    fun centroidOfSameDirectionStaysSame() {
        val c = FaceCluster.centroid(listOf(vec(1f, 1f), vec(2f, 2f)))
        assertNotNull(c)
        assertEquals(1f, FaceCluster.cosine(c!!, vec(1f, 1f)), 0.001f)
    }

    @Test
    fun similarityTransformMapsPoints() {
        // skala 2x + geser (10, 20)
        val src = doubleArrayOf(0.0, 0.0, 1.0, 0.0, 0.0, 1.0)
        val dst = doubleArrayOf(10.0, 20.0, 12.0, 20.0, 10.0, 22.0)
        val m = FaceCluster.similarityTransform(src, dst)
        assertNotNull(m)
        assertEquals(2.0, m!![0], 0.001)
        assertEquals(10.0, m[2], 0.001)
        assertEquals(20.0, m[5], 0.001)
    }

    @Test
    fun similarityTransformCoincidentPointsIsNull() {
        val src = doubleArrayOf(5.0, 5.0, 5.0, 5.0)
        val dst = doubleArrayOf(0.0, 0.0, 1.0, 1.0)
        assertNull(FaceCluster.similarityTransform(src, dst))
    }

    @Test
    fun embeddingTransformPlacesEyesNearTemplate() {
        val m = FaceCluster.embeddingTransform(
            eyeImageLeft = 100.0 to 100.0,
            eyeImageRight = 180.0 to 100.0,
            noseTip = 140.0 to 140.0,
            mouthCenter = 140.0 to 175.0,
            outputSize = 128,
        )
        assertNotNull(m)
        fun map(x: Double, y: Double): Pair<Double, Double> =
            (m!![0] * x + m[1] * y + m[2]) to (m[3] * x + m[4] * y + m[5])
        val (lx, ly) = map(100.0, 100.0)
        val (rx, _) = map(180.0, 100.0)
        // mata harus mendarat di dalam crop 128x128, kiri sebelum kanan,
        // dan kira-kira sejajar horizontal
        assertTrue(lx in 0.0..128.0 && ly in 0.0..128.0)
        assertTrue(rx > lx)
        assertTrue(abs(ly - map(180.0, 100.0).second) < 6.0)
    }
}
