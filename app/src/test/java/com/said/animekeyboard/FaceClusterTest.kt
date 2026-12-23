package com.said.animekeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Uji logika murni pengelompokan wajah. Workflow CI yang ada hanya
 * menjalankan assembleRelease, jadi test ini dijalankan manual lewat
 * `./gradlew testDebugUnitTest` (tidak diubah workflow-nya).
 */
class FaceClusterTest {

    private fun vec(vararg v: Float): FloatArray = FaceCluster.normalize(floatArrayOf(*v))

    /** Vektor satuan 2-D pada sudut [deg]; cosine dua vektor = cos selisih sudutnya. */
    private fun angleVec(deg: Double): FloatArray {
        val rad = Math.toRadians(deg)
        return floatArrayOf(cos(rad).toFloat(), sin(rad).toFloat())
    }

    private fun group(id: Long, name: String = "", vararg angles: Double) =
        FaceCluster.GroupSnapshot(id, name, angles.map { angleVec(it) })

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

    // ---------------------------------------------------- gabung otomatis

    @Test
    fun autoMergeJoinsSimilarGroups() {
        val plan = FaceCluster.autoMergePlan(
            listOf(group(1, "", 0.0, 10.0), group(2, "", 25.0, 35.0)),
        )
        assertEquals(1, plan.size)
    }

    @Test
    fun autoMergeJoinsByCentroidBelowPairThreshold() {
        // cosine ~0.30: di bawah ambang pasangan 0.34, tapi centroid
        // mencapai ambang gabung 0.27, jadi tetap menyatu.
        val plan = FaceCluster.autoMergePlan(
            listOf(group(1, "", 0.0), group(2, "", 72.5)),
        )
        assertEquals(1, plan.size)
    }

    @Test
    fun autoMergeJoinsByBestPairWhenCentroidIsLow() {
        // Centroid kelompok pertama di 40°, kelompok kedua -35°: centroid
        // cosine ~0.26 (< 0.27) tetapi pasangan terbaik 0°/-35° cosine
        // ~0.82 dan rata-rata pasangan ~0.20, jadi jalur pasangan lolos.
        val plan = FaceCluster.autoMergePlan(
            listOf(group(1, "", 0.0, 80.0), group(2, "", -35.0)),
        )
        assertEquals(1, plan.size)
    }

    @Test
    fun autoMergeKeepsDifferentPeopleApart() {
        val plan = FaceCluster.autoMergePlan(
            listOf(group(1, "", 0.0, 10.0), group(2, "", 90.0, 100.0)),
        )
        assertTrue(plan.isEmpty())
    }

    @Test
    fun autoMergeNeverJoinsTwoDifferentNames() {
        val plan = FaceCluster.autoMergePlan(
            listOf(group(1, "Kaa", 0.0), group(2, "Said", 10.0)),
        )
        assertTrue(plan.isEmpty())
    }

    @Test
    fun autoMergeKeepsTheNamedGroupAsTarget() {
        val plan = FaceCluster.autoMergePlan(
            listOf(group(1, "", 0.0, 5.0, 10.0), group(2, "Kaa", 20.0)),
        )
        assertEquals(1, plan.size)
        assertEquals(2L, plan[0].intoId)
        assertEquals(1L, plan[0].fromId)
    }

    @Test
    fun autoMergeRespectsForbiddenPairs() {
        val plan = FaceCluster.autoMergePlan(
            listOf(group(1, "", 0.0), group(2, "", 10.0)),
            forbiddenPairs = setOf(1L to 2L),
        )
        assertTrue(plan.isEmpty())
    }

    @Test
    fun autoMergeIteratesAcrossThreeGroups() {
        // 0°/50°/100°: dua pertama menyatu, centroid gabungannya (25°)
        // masih cukup dekat ke 100° lewat pasangan terbaik 50°/100°.
        val plan = FaceCluster.autoMergePlan(
            listOf(group(1, "", 0.0), group(2, "", 50.0), group(3, "", 100.0)),
        )
        assertEquals(2, plan.size)
    }

    @Test
    fun autoMergeDoesNotChainAcrossDifferentPeople() {
        // 0°/60°/120°: pasangan pertama menyatu, tetapi centroid gabungan
        // (30°) terlalu jauh dari 120°, jadi rantai berhenti.
        val plan = FaceCluster.autoMergePlan(
            listOf(group(1, "", 0.0), group(2, "", 60.0), group(3, "", 120.0)),
        )
        assertEquals(1, plan.size)
    }

    @Test
    fun autoMergeHandlesEmptyAndSingleGroups() {
        assertTrue(FaceCluster.autoMergePlan(emptyList()).isEmpty())
        assertTrue(
            FaceCluster.autoMergePlan(listOf(group(1, "", 0.0))).isEmpty(),
        )
        // Kelompok kosong diabaikan, bukan bikin crash.
        val plan = FaceCluster.autoMergePlan(
            listOf(
                FaceCluster.GroupSnapshot(1, "", emptyList()),
                group(2, "", 0.0),
                group(3, "", 10.0),
            ),
        )
        assertEquals(1, plan.size)
    }

    @Test
    fun bestGroupForFaceUsesNearestMember() {
        // Centroid kelompok di 40°, wajah -35°: cosine centroid ~0.26
        // (di bawah ambang lama 0.34) tetapi sangat mirip anggota 0°.
        val groups = listOf(group(7, "", 0.0, 80.0))
        assertEquals(7L, FaceCluster.bestGroupForFace(angleVec(-35.0), groups))
    }

    @Test
    fun bestGroupForFaceRejectsUnrelatedFace() {
        val groups = listOf(group(7, "", 0.0, 10.0))
        assertEquals(-1L, FaceCluster.bestGroupForFace(angleVec(180.0), groups))
    }

    @Test
    fun bestGroupForFaceStaysStricterThanAutoMerge() {
        // cosine 0.30 ke satu-satunya anggota: cukup untuk gabung-otomatis
        // antarkelompok, tetapi wajah tunggal baru tetap jadi kelompok
        // sendiri dulu (nanti disatukan pass gabung-otomatis).
        val groups = listOf(group(7, "", 0.0))
        assertEquals(-1L, FaceCluster.bestGroupForFace(angleVec(72.5), groups))
    }
}
