package com.codewall
import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * Кастомный шрифт интерфейса: один .ttf/.otf в filesDir/fonts/ui.ttf
 * Если файла нет — используется системный из Skin.
 */
object CustomFont {
    private const val DIR = "fonts"
    private const val FILE = "ui.ttf"

    fun file(ctx: Context): File {
        val d = File(ctx.filesDir, DIR)
        d.mkdirs()
        return File(d, FILE)
    }

    fun has(ctx: Context): Boolean = file(ctx).isFile && file(ctx).length() > 100

    fun clear(ctx: Context) {
        try { file(ctx).delete() } catch (_: Exception) { }
    }

    /** Копирует Uri (из ACTION_OPEN_DOCUMENT) в постоянное хранилище. */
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
                // проверка, что Typeface читается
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

    fun displayName(ctx: Context): String =
        if (has(ctx)) "Свой шрифт · ${file(ctx).length() / 1024} КБ" else "Системный"
}
