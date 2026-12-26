package com.protegimaxma.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

// Умный разбор мысли. С ключом Яндекс ИИ (Настройки: folderId|ApiKey) мысль
// разносит нейросеть — она понимает падежи, склейки без запятых и даты словами.
// Без ключа Омут работает офлайн через Книгу заклинаний.
object Ai {

    suspend fun process(ctx: Context, input: String): Parser.Parsed = withContext(Dispatchers.IO) {
        // Ключ берём там же, где его сохранили Настройки, — и подстраховываемся вторым местом.
        val raw = Store.yandexKey(ctx).ifBlank { AiCloud.loadKey(ctx) }
        val parts = raw.split("|", limit = 2).map { it.trim() }
        val folder = parts.getOrNull(0) ?: ""
        val apiKey = parts.getOrNull(1) ?: ""
        if (folder.isNotEmpty() && apiKey.isNotEmpty()) {
            val answer = askYandex(folder, apiKey, input)
            val parsed = parseJson(answer)
            if (parsed != null) return@withContext parsed
        }
        // Сеть не ответила или ключ не задан — работает Книга заклинаний.
        Parser.parse(input)
    }

    private fun askYandex(folder: String, apiKey: String, input: String): String {
        return try {
            val prompt = "Ты — парсер мыслей в приложении самопомощи. Разбей мысль на отдельные пункты. " +
                    "Голосовые записи идут без запятых — разделяй по смыслу. " +
                    "Для каждого пункта выбери категорию: task (дело), purchase (покупка), note (просто заметка без действия), " +
                    "memory (воспоминание, идея, наблюдение). " +
                    "Для task определи дату в формате YYYY-MM-DD: сегодня, завтра, послезавтра, день недели, «31 декабря» — " +
                    "считай по текущей дате; если даты нет — пустая строка. " +
                    "Для purchase убери слово «купить». Тексты пиши чисто, без «надо не забыть». " +
                    "Ответ — строго JSON-массив без пояснений, вида " +
                    "[{\"category\":\"task\",\"item\":\"текст\",\"date\":\"\"}]. Мысль: " + input

            val body = JSONObject().apply {
                // Правильный формат modelUri для YandexGPT API.
                put("modelUri", "gpt://$folder/yandexgpt-lite/latest")
                put("completionOptions", JSONObject().put("temperature", 0.1).put("maxTokens", "2000"))
                put("messages", JSONArray().put(JSONObject().put("role", "user").put("text", prompt)))
            }
            val conn = URL("https://llm.api.cloud.yandex.net/foundationModels/v1/completion")
                .openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Authorization", "Api-Key $apiKey")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.doOutput = true
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val respText = stream?.bufferedReader()?.readText() ?: ""
            if (code !in 200..299) return "" // отказ сети — уходим в офлайн-парсер
            // Ответ YandexGPT: {"result":{"alternatives":[{"message":{"text":"..."}}]}}
            val root = JSONObject(respText)
            root.getJSONObject("result").getJSONArray("alternatives")
                .getJSONObject(0).getJSONObject("message").getString("text")
        } catch (e: Exception) {
            ""
        }
    }

    private fun parseJson(text: String): Parser.Parsed? {
        if (text.isBlank()) return null
        var t = text.replace("```json", "").replace("```", "").trim()
        val s = t.indexOf('[')
        val e = t.lastIndexOf(']')
        if (s < 0 || e <= s) return null
        t = t.substring(s, e + 1)
        return try {
            val arr = JSONArray(t)
            val tasks = mutableListOf<Pair<String, String>>()
            val purchases = mutableListOf<String>()
            val notes = mutableListOf<String>()
            val memories = mutableListOf<String>()
            val today = Store.today()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                var item = o.optString("item", "").trim()
                if (item.isEmpty()) continue
                val cat = o.optString("category", "").lowercase(Locale("ru")).trim()
                when (cat) {
                    "purchase", "покупка", "хогсмид" -> {
                        item = item.replaceFirst(Regex("^(купить|куплю|заказать)\\s+", RegexOption.IGNORE_CASE), "").trim()
                        purchases.add(Parser.capFirst(item))
                    }
                    "memory", "воспоминание", "омут" -> memories.add(Parser.capFirst(item))
                    "note", "заметка" -> notes.add(Parser.capFirst(item))
                    else -> {
                        var d = o.optString("date", "").trim()
                        if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(d)) d = today
                        tasks.add(Parser.capFirst(item) to d)
                    }
                }
            }
            if (tasks.isEmpty() && purchases.isEmpty() && notes.isEmpty() && memories.isEmpty()) null
            else Parser.Parsed(tasks, purchases, notes, memories, emptyList(), emptyList())
        } catch (e: Exception) {
            null
        }
    }
}
