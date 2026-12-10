package com.codewall
import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * Шрифты приложения:
 * - пресеты (системные семейства)
 * - свой .ttf/.otf
 * «Создать шрифт» = стиль начертания (не генерация TTF-файла).
 */
object CustomFont {
    private const val DIR = "fonts"
    private const val FILE = "ui.ttf"

    val PRESET_NAMES = listOf(
        "Futuristic", "Sans", "Serif", "Моно",
        "Тонкий", "Жирный", "Неон Mono", "Свой файл"
    )

    fun file(ctx: Context): File {
        val d = File(ctx.filesDir, DIR)
        d.mkdirs()
        return File(d, FILE)
    }

    fun has(ctx: Context): Boolean = file(ctx).isFile && file(ctx).length() > 100

    fun clear(ctx: Context) {
        try { file(ctx).delete() } catch (_: Exception) { }
    }

    fun importFromUri(ctx: Context, uri: Uri): Boolean {
        return try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                val out = file(ctx)
                FileOutputStream(out).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                    }
                }
                Typeface.createFromFile(out) != null
            } ?: false
        } catch (e: Exception) {
            CrashLog.add(ctx, "Импорт шрифта", e)
            clear(ctx)
            false
        }
    }

    fun load(ctx: Context): Typeface? {
        if (!has(ctx)) return null
        return try {
            Typeface.createFromFile(file(ctx))
        } catch (e: Exception) {
            CrashLog.add(ctx, "Чтение шрифта", e)
            null
        }
    }

    /** presetIndex из Prefs.fontPreset */
    fun resolve(ctx: Context, preset: Int, useFile: Boolean): Typeface {
        val i = preset.coerceIn(0, PRESET_NAMES.lastIndex)
        if (i == 7 || useFile) {
            load(ctx)?.let { return it }
        }
        return when (i) {
            0 -> { // Futuristic: condensed light tech look
                val tf = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
                Typeface.create(tf, Typeface.NORMAL)
            }
            1 -> Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            2 -> Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            3 -> Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            4 -> Typeface.create("sans-serif-thin", Typeface.NORMAL)
            5 -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            6 -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            else -> Typeface.DEFAULT
        }
    }

    fun displayName(ctx: Context, preset: Int, useFile: Boolean): String {
        val i = preset.coerceIn(0, PRESET_NAMES.lastIndex)
        return if ((i == 7 || useFile) && has(ctx))
            "Свой файл · ${file(ctx).length() / 1024} КБ"
        else PRESET_NAMES[i]
    }
}
