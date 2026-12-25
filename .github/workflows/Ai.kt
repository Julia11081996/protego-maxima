package com.protegimaxma.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Ai {
    fun process(ctx: Context, text: String): Parser.Parsed {
        val stored = Store.yandexKey(ctx)
        if (stored.isBlank()) return Parser.parse(text)
        val parts = stored.split("|")
        if (parts.size < 2) return Parser.parse(text)
        val folder = parts[0].trim()
        val key = parts[1].trim()
        return try {
            val url = URL("https://llm.api.cloud.yandex.net/foundationModels/v1/completion")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Authorization", "Api-Key $key")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            val system = "Ты — парсер волшебного ежедневника. Разбей текст пользователя на категории. " +
                    "Ответь ТОЛЬКО JSON без пояснений: " +
                    "{\"tasks\":[{\"text\":\"...\",\"date\":\"YYYY-MM-DD\"}]," +
                    "\"purchases\":[\"...\"],\"notes\":[\"...\"],\"memories\":[\"...\"]," +
                    "\"unknown\":[\"...\"]}. " +
                    "Даты считай от сегодняшней даты: " + Store.today() + ". " +
                    "Задача — любое действие с датой или глаголом. Покупка — то, что нужно купить. " +
                    "Воспоминание — личное событие или наблюдение. Заметка — мысль без действия. " +
                    "Нераспознанное — в unknown. Ничего не выбрасывай."
            val body = JSONObject()
                .put("modelUri", "gpt://$folder/yandexgpt-lite")
                .put("completionOptions", JSONObject().put("temperature", 0.2).put("maxTokens", 1200))
                .put(
                    "messages", JSONArray()
                        .put(JSONObject().put("role", "system").put("text", system))
                        .put(JSONObject().put("role", "user").put("text", text))
                )
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val ok = conn.responseCode in 200..299
            val resp = if (ok) conn.inputStream.readBytes().toString(Charsets.UTF_8)
                       else conn.errorStream?.readBytes()?.toString(Charsets.UTF_8) ?: ""
            conn.disconnect()
            if (!ok || resp.isEmpty()) return Parser.parse(text)
            val content = JSONObject(resp).getJSONArray("result").getJSONObject(0)
                .getJSONObject("message").getString("text")
            fromAi(content)
        } catch (e: Exception) {
            Parser.parse(text)
        }
    }

    private fun fromAi(content: String): Parser.Parsed {
        return try {
            var s = content.trim()
            val a = s.indexOf('{')
            val b = s.lastIndexOf('}')
            if (a >= 0 && b > a) s = s.substring(a, b + 1)
            val j = JSONObject(s)
            val tasks = mutableListOf<Pair<String, String>>()
            val ta = j.optJSONArray("tasks") ?: JSONArray()
            for (i in 0 until ta.length()) {
                val o = ta.getJSONObject(i)
                val d = o.optString("date")
                tasks.add(o.optString("text") to (if (d.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) d else Store.today()))
            }
            fun strList(name: String): List<String> {
                val arr = j.optJSONArray(name) ?: return emptyList()
                val out = mutableListOf<String>()
                for (i in 0 until arr.length()) out.add(arr.getString(i))
                return out
            }
            Parser.Parsed(
                tasks = tasks,
                purchases = strList("purchases"),
                notes = strList("notes"),
                memories = strList("memories"),
                dates = emptyList(),
                unknown = strList("unknown")
            )
        } catch (e: Exception) {
            Parser.Parsed()
        }
    }
}
