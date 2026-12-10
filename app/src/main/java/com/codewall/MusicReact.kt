package com.codewall
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import kotlin.math.sqrt

/**
 * Лёгкая реакция на громкость окружения (микрофон).
 * Без постоянного потока в UI — только уровень 0..1.
 */
object MusicReact {
    @Volatile var level = 0f
    private var record: AudioRecord? = null
    private var thread: Thread? = null
    @Volatile private var running = false
    private var lastStart = 0L

    fun start() {
        if (running) return
        if (SystemClock.uptimeMillis() - lastStart < 1500) return
        lastStart = SystemClock.uptimeMillis()
        try {
            val rate = 22050
            val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (min <= 0) return
            val ar = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 2)
            if (ar.state != AudioRecord.STATE_INITIALIZED) { ar.release(); return }
            record = ar
            running = true
            ar.startRecording()
            thread = Thread {
                val buf = ShortArray(min)
                var smooth = 0f
                while (running) {
                    val n = try { ar.read(buf, 0, buf.size) } catch (_: Exception) { -1 }
                    if (n <= 0) { try { Thread.sleep(50) } catch (_: Exception) {}; continue }
                    var sum = 0.0
                    for (i in 0 until n) {
                        val v = buf[i].toDouble()
                        sum += v * v
                    }
                    val rms = sqrt(sum / n) / 32768.0
                    smooth = (smooth * 0.7f + rms.toFloat() * 0.3f).coerceIn(0f, 1f)
                    level = smooth
                    try { Thread.sleep(40) } catch (_: Exception) {}
                }
            }.also { it.isDaemon = true; it.start() }
        } catch (_: Exception) {
            stop()
        }
    }

    fun stop() {
        running = false
        try { thread?.join(300) } catch (_: Exception) {}
        thread = null
        try { record?.stop() } catch (_: Exception) {}
        try { record?.release() } catch (_: Exception) {}
        record = null
        level = 0f
    }
}
