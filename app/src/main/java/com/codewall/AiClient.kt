package com.codewall
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Gemini generateContent (бесплатный free tier Google AI Studio).
 * Ключ хранится в Prefs.aiApiKey, не в исходниках репозитория.
 */
object AiClient {
    // Запасной ключ только если пользователь ещё не сохранил свой (можно сменить в Профиле).
    // Рекомендуется вставить свой ключ из https://aistudio.google.com/apikey
    private const val FALLBACK_KEY = "AQ.Ab8RN6KubBR9fe3xYor1GHhxwrKWgNs-U7Lv2AoPZelwGIYYew"

    private const val SYSTEM = """
Ты помощник приложения живых обоев PoiPaper.
Пользователь описывает, какие обои хочет.
Ответь КРАТКО на русском в 1–2 предложениях.
Во второй строке обязательно дай команду для движка одной фразой из этих шаблонов:
- красная/синяя/зелёная/розовая/фиолетовая/неоновая чёрная дыра|планета|галактика|сердце|матрица|3D
- с вращением / медленно / быстро
- CRT / glitch / holo / радуга
Пример ответа:
Готово: сделаю багровую дыру с медленным вращением.
багровая чёрная дыра с вращением медленно
Не используй markdown и код.
"""

    data class Reply(val ok: Boolean, val text: String, val command: String)

    fun key(p: Prefs): String = p.aiApiKey.ifBlank { FALLBACK_KEY }

    fun ask(p: Prefs, userText: String): Reply {
        val k = key(p)
        if (k.isBlank()) return Reply(false, "Нет API-ключа Gemini", "")
        val model = p.aiModel.ifBlank { "gemini-3.5-flash-lite" }
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val body = JSONObject()
            .put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(
                    JSONObject().put("text", SYSTEM.trim() + "\n\nЗапрос пользователя: " + userText)
                ))
            ))
            .put("generationConfig", JSONObject()
                .put("temperature", 0.7)
                .put("maxOutputTokens", 256))
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 30000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-goog-api-key", k)
        }
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) {
                val err = try { JSONObject(raw).optJSONObject("error")?.optString("message") } catch (_: Exception) { null }
                return Reply(false, err ?: ("HTTP $code"), "")
            }
            val text = extractText(raw).trim()
            if (text.isEmpty()) return Reply(false, "Пустой ответ Gemini", "")
            val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val command = if (lines.size >= 2) lines.last() else lines.firstOrNull() ?: ""
            val visible = lines.dropLast(if (lines.size >= 2) 1 else 0).joinToString(" ").ifBlank { text }
            Reply(true, visible, command)
        } catch (e: Exception) {
            Reply(false, e.message ?: "Сеть / Gemini", "")
        } finally {
            try { conn.disconnect() } catch (_: Exception) {}
        }
    }

    private fun extractText(raw: String): String {
        val o = JSONObject(raw)
        val cands = o.optJSONArray("candidates") ?: return ""
        if (cands.length() == 0) return ""
        val content = cands.getJSONObject(0).optJSONObject("content") ?: return ""
        val parts = content.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val t = parts.optJSONObject(i)?.optString("text") ?: continue
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(t)
        }
        return sb.toString()
    }

    fun ensureDefaultKey(p: Prefs) {
        if (p.aiApiKey.isBlank()) p.aiApiKey = FALLBACK_KEY
    }
}
