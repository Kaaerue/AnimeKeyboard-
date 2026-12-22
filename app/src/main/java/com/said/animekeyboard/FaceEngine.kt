package com.said.animekeyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** Wajah terdeteksi: kotak + 6 titik kunci, ternormalisasi terhadap foto. */
class DetectedFace(
    /** kiri, atas, kanan, bawah (0..1 terhadap lebar/tinggi foto). */
    val box: FloatArray,
    /** 6 titik (x,y) ternormalisasi: mata, mata, hidung, mulut, telinga, telinga. */
    val keypoints: FloatArray,
    val score: Float,
)

/**
 * Mesin wajah offline di perangkat:
 * - Deteksi: BlazeFace back-camera (Google MediaPipe, Apache-2.0),
 *   input 256x256, 896 anchor, 6 titik kunci per wajah.
 * - Embedding identitas: Intel face-reidentification-retail-0095
 *   (Open Model Zoo, Apache-2.0), input crop sejajar 128x128,
 *   keluaran vektor 256-D.
 * Berkas model diunduh saat build (lihat build.gradle.kts) dan dibundel
 * ke APK; saat runtime tidak ada jaringan sama sekali.
 * Panggil hanya dari satu thread latar (Interpreter tidak thread-safe).
 */
class FaceEngine(ctx: Context) {

    private val detector: Interpreter
    private val embedder: Interpreter

    init {
        val options = Interpreter.Options().apply { setNumThreads(2) }
        detector = Interpreter(loadAsset(ctx, DETECTOR_ASSET), options)
        embedder = Interpreter(loadAsset(ctx, EMBEDDER_ASSET), options)
    }

    fun close() {
        try { detector.close() } catch (e: Exception) { /* abaikan */ }
        try { embedder.close() } catch (e: Exception) { /* abaikan */ }
    }

    private fun loadAsset(ctx: Context, name: String): ByteBuffer {
        val bytes = ctx.assets.open(name).use { it.readBytes() }
        return ByteBuffer.allocateDirect(bytes.size)
            .order(ByteOrder.nativeOrder())
            .put(bytes)
            .apply { rewind() }
    }

    // ------------------------------------------------------------- deteksi

    /**
     * Deteksi wajah pada [bitmap] (sudah diputar mengikuti EXIF).
     * Foto di-letterbox ke 256x256; hasil dipetakan kembali ke koordinat
     * foto asli. Skor minimum 0.5 (bawaan MediaPipe), NMS IoU 0.3.
     */
    fun detect(bitmap: Bitmap): List<DetectedFace> {
        val size = DETECTOR_INPUT
        val scale = min(size.toFloat() / bitmap.width, size.toFloat() / bitmap.height)
        val scaledW = max(1, (bitmap.width * scale).toInt())
        val scaledH = max(1, (bitmap.height * scale).toInt())
        val padX = (size - scaledW) / 2
        val padY = (size - scaledH) / 2
        val canvasBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBmp)
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmap(
            bitmap, null,
            android.graphics.Rect(padX, padY, padX + scaledW, padY + scaledH),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
        val input = bitmapToTensor(canvasBmp)
        canvasBmp.recycle()

        // Keluaran BlazeFace: kotak [1,896,16] dan skor [1,896,1],
        // urutannya dikenali dari bentuk tensornya.
        val outputs = HashMap<Int, Any>()
        var boxIndex = -1
        var scoreIndex = -1
        for (i in 0 until detector.outputTensorCount) {
            val shape = detector.getOutputTensor(i).shape()
            val last = shape[shape.size - 1]
            if (last == VALUES_PER_BOX) {
                boxIndex = i
                outputs[i] = Array(1) { Array(ANCHOR_COUNT) { FloatArray(VALUES_PER_BOX) } }
            } else {
                scoreIndex = i
                outputs[i] = Array(1) { Array(ANCHOR_COUNT) { FloatArray(1) } }
            }
        }
        if (boxIndex < 0 || scoreIndex < 0) return emptyList()
        detector.runForMultipleInputsOutputs(arrayOf<Any>(input), outputs)
        @Suppress("UNCHECKED_CAST")
        val boxes = (outputs[boxIndex] as Array<Array<FloatArray>>)[0]
        @Suppress("UNCHECKED_CAST")
        val scores = (outputs[scoreIndex] as Array<Array<FloatArray>>)[0]

        val candidates = ArrayList<DetectedFace>()
        for (i in 0 until ANCHOR_COUNT) {
            val raw = scores[i][0].coerceIn(-100f, 100f)
            val score = (1.0 / (1.0 + exp(-raw.toDouble()))).toFloat()
            if (!(score >= MIN_SCORE)) continue
            val ax = anchors[i * 2]
            val ay = anchors[i * 2 + 1]
            val v = FloatArray(VALUES_PER_BOX) { boxes[i][it] / size }
            val xc = v[0] + ax
            val yc = v[1] + ay
            val w = v[2]
            val h = v[3]
            if (w <= 0f || h <= 0f) continue
            // dari ruang letterbox 256 ke koordinat foto asli ternormalisasi
            fun mapX(nx: Float) = ((nx * size - padX) / scaledW)
            fun mapY(ny: Float) = ((ny * size - padY) / scaledH)
            val kp = FloatArray(12)
            for (k in 0 until 6) {
                kp[k * 2] = mapX(v[4 + k * 2] + ax)
                kp[k * 2 + 1] = mapY(v[4 + k * 2 + 1] + ay)
            }
            candidates.add(
                DetectedFace(
                    box = floatArrayOf(
                        mapX(xc - w / 2), mapY(yc - h / 2),
                        mapX(xc + w / 2), mapY(yc + h / 2),
                    ),
                    keypoints = kp,
                    score = score,
                ),
            )
        }
        return nonMaxSuppression(candidates)
    }

    private fun nonMaxSuppression(candidates: List<DetectedFace>): List<DetectedFace> {
        val sorted = candidates.sortedByDescending { it.score }
        val kept = ArrayList<DetectedFace>()
        for (c in sorted) {
            if (kept.none { iou(it.box, c.box) > NMS_IOU }) kept.add(c)
        }
        return kept
    }

    private fun iou(a: FloatArray, b: FloatArray): Float {
        val left = max(a[0], b[0])
        val top = max(a[1], b[1])
        val right = min(a[2], b[2])
        val bottom = min(a[3], b[3])
        if (right <= left || bottom <= top) return 0f
        val inter = (right - left) * (bottom - top)
        val areaA = max(0f, a[2] - a[0]) * max(0f, a[3] - a[1])
        val areaB = max(0f, b[2] - b[0]) * max(0f, b[3] - b[1])
        val union = areaA + areaB - inter
        return if (union <= 0f) 0f else inter / union
    }

    // ------------------------------------------------------------ embedding

    /**
     * Embedding identitas ternormalisasi untuk satu wajah, atau null bila
     * wajahnya terlalu kecil/miring untuk dipercaya. [bitmap] harus bitmap
     * yang sama dengan yang dipakai saat deteksi (koordinat ternormalisasi).
     */
    fun embed(bitmap: Bitmap, face: DetectedFace): FloatArray? {
        val w = bitmap.width.toDouble()
        val h = bitmap.height.toDouble()
        // dua mata adalah titik kunci 0 dan 1; urutkan dari sisi gambar
        val eyeA = face.keypoints[0] * w to face.keypoints[1] * h
        val eyeB = face.keypoints[2] * w to face.keypoints[3] * h
        val (eyeLeft, eyeRight) = if (eyeA.first <= eyeB.first) eyeA to eyeB else eyeB to eyeA
        val eyeDist = abs(eyeRight.first - eyeLeft.first)
        if (eyeDist < MIN_EYE_DISTANCE_PX) return null
        val tiltDeg = abs(
            Math.toDegrees(
                atan2(eyeRight.second - eyeLeft.second, eyeRight.first - eyeLeft.first),
            ),
        )
        if (tiltDeg > MAX_TILT_DEGREES) return null
        val nose = face.keypoints[4] * w to face.keypoints[5] * h
        val mouth = face.keypoints[6] * w to face.keypoints[7] * h
        val m = FaceCluster.embeddingTransform(
            eyeLeft, eyeRight, nose, mouth, EMBEDDER_INPUT,
        ) ?: return null
        val crop = Bitmap.createBitmap(EMBEDDER_INPUT, EMBEDDER_INPUT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(crop)
        canvas.drawColor(Color.BLACK)
        val matrix = Matrix()
        matrix.setValues(
            floatArrayOf(
                m[0].toFloat(), m[1].toFloat(), m[2].toFloat(),
                m[3].toFloat(), m[4].toFloat(), m[5].toFloat(),
                0f, 0f, 1f,
            ),
        )
        canvas.drawBitmap(bitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        val input = bitmapToTensor(crop)
        crop.recycle()
        val out = Array(1) { FloatArray(EMBEDDING_DIM) }
        embedder.run(input, out)
        return FaceCluster.normalize(out[0])
    }

    /** Alasan wajah dilewati embedding, untuk ringkasan pindai yang jujur. */
    fun skipReason(bitmap: Bitmap, face: DetectedFace): String? {
        val faceW = (face.box[2] - face.box[0]) * bitmap.width
        if (faceW < MIN_FACE_WIDTH_PX) return "kecil"
        val eyeDx = abs(face.keypoints[2] - face.keypoints[0]) * bitmap.width
        if (eyeDx < MIN_EYE_DISTANCE_PX) return "kecil"
        val tiltDeg = abs(
            Math.toDegrees(
                atan2(
                    (face.keypoints[3] - face.keypoints[1]) * bitmap.height,
                    (face.keypoints[2] - face.keypoints[0]) * bitmap.width,
                ).toDouble(),
            ),
        )
        if (tiltDeg > MAX_TILT_DEGREES) return "miring"
        return null
    }

    /** Bitmap RGB -> tensor float [-1,1] NHWC, sesuai kedua model. */
    private fun bitmapToTensor(bitmap: Bitmap): ByteBuffer {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val buf = ByteBuffer.allocateDirect(w * h * 3 * 4).order(ByteOrder.nativeOrder())
        for (p in pixels) {
            buf.putFloat(((p shr 16) and 0xFF) / 127.5f - 1f)
            buf.putFloat(((p shr 8) and 0xFF) / 127.5f - 1f)
            buf.putFloat((p and 0xFF) / 127.5f - 1f)
        }
        buf.rewind()
        return buf
    }

    companion object {
        const val DETECTOR_ASSET = "face_detection_back.tflite"
        const val EMBEDDER_ASSET = "intel0095_float32.tflite"
        private const val DETECTOR_INPUT = 256
        private const val EMBEDDER_INPUT = 128
        private const val EMBEDDING_DIM = 256
        private const val VALUES_PER_BOX = 16
        private const val MIN_SCORE = 0.5f
        private const val NMS_IOU = 0.3f
        private const val MIN_FACE_WIDTH_PX = 48f
        private const val MIN_EYE_DISTANCE_PX = 18.0
        private const val MAX_TILT_DEGREES = 40.0

        /**
         * Pusat anchor SSD BlazeFace back-camera: stride 16/32/32/32 pada
         * input 256, total 896. Lapisan ber-stride sama digabung per sel
         * (stride 32: 3 lapisan x 2 anchor = 6 anchor berurutan per sel),
         * sesuai urutan keluaran model. Ukuran anchor tetap, decode hanya
         * memakai pusatnya.
         */
        private val anchors: FloatArray by lazy {
            val out = ArrayList<Float>()
            for ((stride, layers) in listOf(16 to 1, 32 to 3)) {
                val grid = DETECTOR_INPUT / stride
                for (y in 0 until grid) {
                    for (x in 0 until grid) {
                        repeat(2 * layers) {
                            out.add((x + 0.5f) / grid)
                            out.add((y + 0.5f) / grid)
                        }
                    }
                }
            }
            FloatArray(out.size) { out[it] }
        }
        private val ANCHOR_COUNT: Int get() = anchors.size / 2
    }
}
