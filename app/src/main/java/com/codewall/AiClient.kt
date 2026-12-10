package com.codewall
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Gemini generateContent. Ключ в Prefs.aiApiKey.
 * Если облако недоступно — Assist.apply локально всё равно работает.
 */
object AiClient {
    private const val FALLBACK_KEY = "AQ.Ab8RN6KubBR9fe3xYor1GHhxwrKWgNs-U7Lv2AoPZelwGIYYew"

    private val MODELS = listOf(
        "gemini-2.0-flash",
        "gemini-1.5-flash",
        "gemini-1.5-flash-latest",
        "gemini-pro"
    )

    private const val SYSTEM = """
Ты помощник живых обоев PoiPaper. Ответь на русском 1 короткой фразой что сделаешь.
Второй строкой — команда для движка простыми словами без markdown, например:
галактика фиолетовая медленно
или: синяя чёрная дыра CRT
или: 3D кристалл радуга
Можно: сцена (галактика/дыра/планета/матрица/сердце/3D/фигура), цвет, радуга/перелив, CRT/glitch, быстро/медленно, вращение.
"""

    data class Reply(val ok: Boolean, val text: String, val command: String)

    fun key(p: Prefs): String = p.aiApiKey.ifBlank { FALLBACK_KEY }

    fun ensureDefaultKey(p: Prefs) {
        if (p.aiApiKey.isBlank()) p.aiApiKey = FALLBACK_KEY
        if (p.aiModel.isBlank() || p.aiModel.contains("3.5")) p.aiModel = "gemini-2.0-flash"
    }

    fun ask(p: Prefs, userText: String): Reply {
        ensureDefaultKey(p)
        val k = key(p)
        if (k.isBlank()) return Reply(false, "Нет ключа — работает только локальный помощник", "")
        val models = listOf(p.aiModel).filter { it.isNotBlank() } + MODELS
        var lastErr = ""
        for (model in models.distinct()) {
            val r = askModel(k, model, userText)
            if (r.ok) {
                p.aiModel = model
                return r
            }
            lastErr = r.text
        }
        return Reply(false, lastErr.ifBlank { "Gemini недоступен" }, "")
    }

    private fun askModel(k: String, model: String, userText: String): Reply {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            val body = JSONObject()
                .put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(
                        JSONObject().put("text", SYSTEM.trim() + "\n\nЗапрос: " + userText)
                    ))
                ))
                .put("generationConfig", JSONObject()
                    .put("temperature", 0.4)
                    .put("maxOutputTokens", 180))
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12000
                readTimeout = 20000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("x-goog-api-key", k)
            }
            OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = BufferedReader(InputStreamReader(stream)).use { it.readText() }
            if (code !in 200..299) {
                return Reply(false, "HTTP $code · $model", "")
            }
            val root = JSONObject(raw)
            val text = root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                ?.trim().orEmpty()
            if (text.isEmpty()) return Reply(false, "Пустой ответ $model", "")
            val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val cmd = if (lines.size >= 2) lines.drop(1).joinToString(" ") else lines.firstOrNull().orEmpty()
            Reply(true, lines.firstOrNull().orEmpty(), cmd)
        } catch (e: Exception) {
            Reply(false, e.message ?: "сеть", "")
        }
    }

    fun test(p: Prefs): Reply = ask(p, "галактика")
}
