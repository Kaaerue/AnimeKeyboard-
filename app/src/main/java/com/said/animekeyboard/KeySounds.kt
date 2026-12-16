package com.said.animekeyboard

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Pemutar suara tombol. Suara "bertema" dibuat sendiri (sintesis), tanpa file audio. */
class KeySounds(private val context: Context) {

    enum class Kind { NORMAL, SPACE, DELETE, ENTER }

    companion object {
        /** id -> nama tampilan */
        val packs: List<Pair<String, String>> = listOf(
            "off" to "Mati",
            "system" to "Sistem",
            "pon" to "Pon",
            "bell" to "Lonceng",
            "koto" to "Koto",
            "click" to "Klik",
            "custom" to "File sendiri",
        )

        /** Salinan file suara pilihan pengguna. */
        fun customFile(ctx: Context): File = File(ctx.filesDir, "custom_sound")

        /** Coba muat [file] sebagai suara; hasilnya (bisa diputar atau tidak) dikirim ke [onResult]. */
        fun test(file: File, onResult: (Boolean) -> Unit) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val p = SoundPool.Builder().setMaxStreams(1).setAudioAttributes(attrs).build()
            p.setOnLoadCompleteListener { pool, _, status ->
                pool.release()
                onResult(status == 0)
            }
            if (p.load(file.path, 1) == 0) {
                p.release()
                onResult(false)
            }
        }
    }

    private var pack = "off"
    private var volume = 0.6f
    private var customStamp = 0L
    private var pool: SoundPool? = null
    private var soundId = 0
    @Volatile private var loaded = false
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun configure(newPack: String, volumePercent: Int) {
        volume = volumePercent.coerceIn(0, 100) / 100f
        val custom = if (newPack == "custom") customFile(context) else null
        val stamp = custom?.lastModified() ?: 0L
        // file sendiri yang diganti harus dimuat ulang
        if (newPack == pack && stamp == customStamp) return
        pack = newPack
        customStamp = stamp
        releasePool()
        if (newPack == "off" || newPack == "system") return
        val file = if (custom != null) custom.takeIf { it.exists() } else SoundSynth.ensureWav(context, newPack)
        if (file == null) return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val p = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build()
        p.setOnLoadCompleteListener { _, _, status -> loaded = status == 0 }
        soundId = p.load(file.path, 1)
        pool = p
    }

    fun play(kind: Kind) {
        when (pack) {
            "off" -> return
            "system" -> {
                val fx = when (kind) {
                    Kind.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                    Kind.DELETE -> AudioManager.FX_KEYPRESS_DELETE
                    Kind.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                    Kind.NORMAL -> AudioManager.FX_KEYPRESS_STANDARD
                }
                audio?.playSoundEffect(fx, volume)
            }
            else -> {
                if (!loaded) return
                val rate = when (kind) {
                    Kind.NORMAL -> 1.0f
                    Kind.SPACE -> 0.8f
                    Kind.DELETE -> 0.9f
                    Kind.ENTER -> 1.25f
                }
                pool?.play(soundId, volume, volume, 1, 0, rate)
            }
        }
    }

    fun release() {
        releasePool()
        pack = "off"
    }

    private fun releasePool() {
        loaded = false
        pool?.release()
        pool = null
    }
}

/** Sintesis suara pendek (mono, 16-bit, 22,05 kHz) lalu disimpan sebagai WAV di cache. */
object SoundSynth {

    private const val SR = 22050

    fun ensureWav(ctx: Context, pack: String): File? {
        val f = File(ctx.cacheDir, "kb_sound_${pack}_v1.wav")
        if (f.exists() && f.length() > 44) return f
        val samples = when (pack) {
            "pon" -> pon()
            "bell" -> bell()
            "koto" -> koto()
            "click" -> click()
            else -> return null
        }
        return try {
            writeWav(f, toPcm(samples))
            f
        } catch (e: Exception) {
            null
        }
    }

    private fun len(seconds: Double) = (SR * seconds).toInt()

    private fun pon(): DoubleArray {
        val n = len(0.14)
        return DoubleArray(n) { i ->
            val t = i / SR.toDouble()
            val attack = min(1.0, t / 0.002)
            attack * (sin(2 * PI * 680 * t) * exp(-t * 34) + 0.35 * sin(2 * PI * 1360 * t) * exp(-t * 55))
        }
    }

    private fun bell(): DoubleArray {
        val n = len(0.5)
        val f = 1046.0
        return DoubleArray(n) { i ->
            val t = i / SR.toDouble()
            val attack = min(1.0, t / 0.001)
            attack * (
                sin(2 * PI * f * t) * exp(-t * 9) +
                    0.5 * sin(2 * PI * f * 2.76 * t) * exp(-t * 14) +
                    0.25 * sin(2 * PI * f * 5.4 * t) * exp(-t * 22)
                )
        }
    }

    /** Karplus-Strong: petikan senar, terdengar seperti koto. */
    private fun koto(): DoubleArray {
        val n = len(0.35)
        val period = (SR / 392.0).toInt()
        val rnd = Random(7)
        val buf = DoubleArray(period) { rnd.nextDouble() * 2 - 1 }
        var idx = 0
        val out = DoubleArray(n)
        for (i in 0 until n) {
            out[i] = buf[idx]
            val next = buf[(idx + 1) % period]
            buf[idx] = 0.996 * 0.5 * (buf[idx] + next)
            idx = (idx + 1) % period
        }
        return out
    }

    private fun click(): DoubleArray {
        val n = len(0.03)
        val rnd = Random(3)
        return DoubleArray(n) { i ->
            val t = i / SR.toDouble()
            (rnd.nextDouble() * 2 - 1) * exp(-t * 220) * 0.7 + sin(2 * PI * 2200 * t) * exp(-t * 300) * 0.5
        }
    }

    private fun toPcm(d: DoubleArray): ShortArray {
        var peak = 0.0
        for (v in d) peak = max(peak, abs(v))
        if (peak == 0.0) peak = 1.0
        val fadeOut = (SR * 0.02).toInt()
        val fadeIn = (SR * 0.001).toInt()
        return ShortArray(d.size) { i ->
            var v = d[i] / peak * 0.9
            if (i < fadeIn) v *= i / fadeIn.toDouble()
            val left = d.size - 1 - i
            if (left < fadeOut) v *= left / fadeOut.toDouble()
            (v * 32767).toInt().coerceIn(-32768, 32767).toShort()
        }
    }

    private fun writeWav(f: File, pcm: ShortArray) {
        val dataLen = pcm.size * 2
        val bb = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray())
        bb.putInt(36 + dataLen)
        bb.put("WAVE".toByteArray())
        bb.put("fmt ".toByteArray())
        bb.putInt(16)
        bb.putShort(1.toShort())          // PCM
        bb.putShort(1.toShort())          // mono
        bb.putInt(SR)
        bb.putInt(SR * 2)
        bb.putShort(2.toShort())          // block align
        bb.putShort(16.toShort())         // bit depth
        bb.put("data".toByteArray())
        bb.putInt(dataLen)
        for (s in pcm) bb.putShort(s)
        f.writeBytes(bb.array())
    }
}
