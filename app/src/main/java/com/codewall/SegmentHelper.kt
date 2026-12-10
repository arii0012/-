package com.codewall
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions

/** Вырезка человека (selfie) через ML Kit — без API-ключа, on-device. */
object SegmentHelper {
    fun cutSelfie(ctx: Context, src: Bitmap, onOk: (Bitmap) -> Unit, onErr: (String) -> Unit) {
        try {
            val opts = SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build()
            val client = Segmentation.getClient(opts)
            val image = InputImage.fromBitmap(src, 0)
            client.process(image)
                .addOnSuccessListener { mask ->
                    try {
                        val mw = mask.width
                        val mh = mask.height
                        val buf = mask.buffer
                        buf.rewind()
                        val confs = FloatArray(mw * mh)
                        buf.asFloatBuffer().get(confs)
                        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
                        val px = IntArray(src.width * src.height)
                        src.getPixels(px, 0, src.width, 0, 0, src.width, src.height)
                        for (y in 0 until src.height) {
                            val my = (y * mh / src.height).coerceIn(0, mh - 1)
                            for (x in 0 until src.width) {
                                val mx = (x * mw / src.width).coerceIn(0, mw - 1)
                                if (confs[my * mw + mx] < 0.5f) {
                                    px[y * src.width + x] = Color.TRANSPARENT
                                }
                            }
                        }
                        out.setPixels(px, 0, src.width, 0, 0, src.width, src.height)
                        onOk(out)
                    } catch (e: Exception) {
                        onErr(e.message ?: "ошибка маски")
                    } finally {
                        try { client.close() } catch (_: Exception) {}
                    }
                }
                .addOnFailureListener { e ->
                    try { client.close() } catch (_: Exception) {}
                    onErr(e.message ?: "Нужны Google Play Services")
                }
        } catch (e: Exception) {
            onErr(e.message ?: "ML Kit не найден")
        }
    }
}
