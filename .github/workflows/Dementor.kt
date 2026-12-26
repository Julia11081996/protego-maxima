package com.protegimaxma.app

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

// ---------- Битва с Дементором ----------
// Помощник при исполнительной дисфункции. Мысль разбивается на микрошаги,
// каждый шаг ПИШЕТСЯ золотыми чернилами на глазах, как в дневнике Тома Реддла.
// Коснуться строки — значит, шаг сделан. Всё служебное живёт мелкими
// кнопками на полях, в самом низу экрана, и не отвлекает от одного шага.
object DementorBreaker {

    // Последняя причина, по которой работал офлайн (для подписи под дневником).
    var lastReason: String = ""

    // Офлайн-шаблоны микрошагов по ключевым словам.
    val templates: List<Pair<List<String>, List<String>>> = listOf(
        listOf("душ", "ванная", "ванну", "помыться") to listOf(
            "Сесть на край кровати. Ноги на пол.",
            "Взять полотенце и бельё.",
            "Дойти до ванной. Дверь открыть.",
            "Включить воду. Не входить — просто включить.",
            "Шагнуть под воду на десять секунд.",
            "Остаться, пока приятно."
        ),
        listOf("встать", "кровать", "подъём", "проснуться") to listOf(
            "Открыть глаза. Посмотреть на потолок.",
            "Сдвинуть одеяло на десять сантиметров.",
            "Сесть. Спустить ноги на пол.",
            "Постоять. Опереться на что-нибудь.",
            "Сделать два шага в любую сторону."
        ),
        listOf("зуб", "почистить зубы") to listOf(
            "Взять щётку.",
            "Намазать пастой.",
            "Включить воду.",
            "Провести щёткой по зубам десять секунд.",
            "Дочистить, пока щётка во рту."
        ),
        listOf("курсов", "работ", "задач", "проект", "учеб", "сесть за") to listOf(
            "Открыть файл курсовой. Только открыть и посмотреть.",
            "Перечитать название и последний абзац.",
            "Найти одно место, которое легко поправить.",
            "Поправить его. Одно.",
            "Если пошло — продолжить, если нет — всё равно молодцы."
        ),
        listOf("еда", "поесть", "готовить", "поужинать", "позавтракать") to listOf(
            "Открыть холодильник. Просто посмотреть.",
            "Выбрать что-то одно. Хоть что-то.",
            "Положить на тарелку.",
            "Сесть с тарелкой. Первый кусочек.",
            "Ещё один кусочек."
        ),
        listOf("выйти", "улица", "магазин", "прогулка") to listOf(
            "Найти ключи и телефон. Положить рядом.",
            "Обуться. Не вставая с места, если надо.",
            "Взять вещи в руки.",
            "Открыть дверь.",
            "Шагнуть за порог. Хотя бы на минуту."
        ),
        listOf("посуд", "убрать", "стирка", "бельё") to listOf(
            "Подойти к раковине. Просто стоять рядом.",
            "Включить воду.",
            "Взять один предмет.",
            "Помыть его.",
            "Продолжать, пока не станет скучно. Или пока не закончится."
        )
    )

    val fallback = listOf(
        "Сделать один медленный выдох.",
        "Коснуться того, о чём идёт речь. Только коснуться.",
        "Дать себе первые тридцать секунд. Больше не надо.",
        "Продолжить, пока легко.",
        "Закончить и отойти с чистой совестью."
    )

    // Осколки, когда шаг всё равно слишком велик. Без сети.
    val crushFallback = listOf(
        "Посмотреть на это. Ничего не делать.",
        "Коснуться. Только коснуться.",
        "Первое микродвижение — любое.",
        "Тридцать секунд. Больше не обещать."
    )

    fun offlineSteps(input: String): List<String> {
        val low = input.lowercase(Locale("ru"))
        for ((keys, steps) in templates) {
            if (keys.any { low.contains(it) }) return steps
        }
        return fallback
    }

    // Ключ хранится как folderId|ApiKey; голый ApiKey без folderId Яндексом не принимается.
    private fun parseKey(raw: String): Pair<String, String> {
        val t = raw.trim()
        if (t.contains("|")) {
            val parts = t.split("|", limit = 2).map { it.trim() }
            return parts[0] to parts[1]
        }
        return "" to t
    }

    // Ключ берём там же, где его сохранили Настройки, — и подстраховываемся вторым местом.
    private fun loadKey(ctx: Context): Pair<String, String> =
        parseKey(Store.yandexKey(ctx).ifBlank { AiCloud.loadKey(ctx) })

    // Умный разбор: с ключом Яндекс ИИ — нейросеть, без — шаблоны.
    suspend fun breakdown(ctx: Context, input: String): List<String> = coroutineScope {
        val (folder, apiKey) = loadKey(ctx)
        if (apiKey.isNotEmpty()) {
            if (folder.isEmpty()) {
                lastReason = "в ключе нет folderId — нужен формат folderId|ApiKey"
                return@coroutineScope offlineSteps(input)
            }
            val modelUri = "gpt://$folder/yandexgpt-lite/latest"
            val prompt = "Ты — помощник человека с СДВГ в момент паралича действий. " +
                    "Разбей сказанное на 3-6 микрошагов. Правила: " +
                    "1) шаг — конкретное физическое действие руками или ногами в реальном мире; " +
                    "2) никаких звуков, речи, дыхания и обрядов, если задача бытовая; " +
                    "3) повелительное наклонение, максимум восемь слов; " +
                    "4) первый шаг — самое лёгкое движение. " +
                    "Примеры разбиения: «покормить собаку» → " +
                    "[\"Взять пакет с кормом.\",\"Насыпать корм в миску.\",\"Налить воду в миску.\",\"Поставить миску на место.\"]; " +
                    "«написать курсовую» → [\"Открыть файл курсовой.\",\"Перечитать последний абзац.\",\"Написать одно предложение.\"]; " +
                    "«выйти в магазин» → [\"Взять ключи и телефон.\",\"Обуться.\",\"Открыть дверь.\",\"Шагнуть за порог.\"]. " +
                    "Ответ — строго JSON-массив строк без пояснений, вида [\"шаг 1\",\"шаг 2\"]. Мысль: " + input
            val (answer, err) = withContext(Dispatchers.IO) { askYandex(modelUri, apiKey, prompt) }
            val parsed = parseSteps(answer)
            if (parsed.isNotEmpty()) {
                lastReason = ""
                return@coroutineScope parsed
            }
            lastReason = if (err.isNotBlank()) err else "нейросеть ответила пустотой"
        } else {
            lastReason = "ключ не найден в настройках"
        }
        offlineSteps(input)
    }

    // Раздробить шаг на ещё более мелкие осколки.
    suspend fun crush(ctx: Context, step: String): List<String> = coroutineScope {
        val (folder, apiKey) = loadKey(ctx)
        if (apiKey.isNotEmpty()) {
            if (folder.isEmpty()) {
                lastReason = "в ключе нет folderId — нужен формат folderId|ApiKey"
                return@coroutineScope crushFallback
            }
            val modelUri = "gpt://$folder/yandexgpt-lite/latest"
            val prompt = "Человек с СДВГ не может сделать этот шаг. Раздроби его на 3-4 подшага — " +
                    "каждый настолько мал, что почти невозможно НЕ сделать его. " +
                    "Подшаги — реальные физические действия, повелительное наклонение, до восьми слов. " +
                    "Пример: «Помыть посуду» → [\"Включить воду.\",\"Взять одну тарелку.\",\"Провести по ней губкой.\",\"Поставить на сушку.\"] " +
                    "Ответ — строго JSON-массив строк без пояснений, вида [\"шаг 1\",\"шаг 2\"]. Шаг: " + step
            val (answer, err) = withContext(Dispatchers.IO) { askYandex(modelUri, apiKey, prompt) }
            val parsed = parseSteps(answer)
            if (parsed.isNotEmpty()) return@coroutineScope parsed
            lastReason = if (err.isNotBlank()) err else "нейросеть ответила пустотой"
        } else {
            lastReason = "ключ не найден в настройках"
        }
        crushFallback
    }

    // Возвращает (текст, причина ошибки: пустая строка = всё хорошо).
    private fun askYandex(modelUri: String, apiKey: String, prompt: String): Pair<String, String> {
        val (answer, err) = tryYandex(modelUri, apiKey, prompt)
        if (answer.isNotBlank()) return answer to ""
        // Яндекс сообщает: «ключ принадлежит другому каталогу» — и называет его.
        // Выцепляем этот каталог из текста ошибки и повторяем запрос сами.
        if (err.contains("service account folder ID")) {
            val fixed = Regex("service account folder ID '([a-zA-Z0-9]+)'").find(err)?.groupValues?.get(1) ?: ""
            if (fixed.isNotEmpty() && !modelUri.startsWith("gpt://$fixed/")) {
                val newUri = "gpt://$fixed/" + modelUri.substringAfter("gpt://").substringAfter('/')
                val (answer2, err2) = tryYandex(newUri, apiKey, prompt)
                if (answer2.isNotBlank()) return answer2 to ""
                return "" to (if (err2.isNotBlank()) err2 else err)
            }
        }
        return answer to err
    }

    private fun tryYandex(modelUri: String, apiKey: String, prompt: String): Pair<String, String> {
        var respText = ""
        return try {
            val body = JSONObject().apply {
                put("modelUri", modelUri)
                put("completionOptions", JSONObject().put("temperature", 0.3).put("maxTokens", "1000"))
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
            respText = stream?.bufferedReader()?.readText() ?: ""
            if (code !in 200..299) {
                "" to "HTTP $code · ${respText.take(600)}"
            } else {
                val text = JSONObject(respText).getJSONObject("result")
                    .getJSONArray("alternatives").getJSONObject(0)
                    .getJSONObject("message").getString("text")
                text to ""
            }
        } catch (e: Exception) {
            "" to ("сеть: " + (e.message ?: "недоступна"))
        }
    }

    private fun parseSteps(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        var t = text.replace("```json", "").replace("```", "").trim()
        val s = t.indexOf('[')
        val e = t.lastIndexOf(']')
        if (s < 0 || e <= s) return emptyList()
        t = t.substring(s, e + 1)
        return try {
            val arr = JSONArray(t)
            val out = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val item = when {
                    arr.get(i) is String -> arr.getString(i).trim()
                    else -> arr.getJSONObject(i).optString("step", "").trim()
                }
                if (item.isNotEmpty()) out.add(Parser.capFirst(item))
            }
            out.take(7)
        } catch (ex: Exception) {
            emptyList()
        }
    }
}

@Composable
fun DementorOverlay(onClose: () -> Unit, onWin: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var thought by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf(listOf<String>()) }
    var current by remember { mutableIntStateOf(0) }
    var doneSet by remember { mutableStateOf(setOf<Int>()) }
    var skippedSet by remember { mutableStateOf(setOf<Int>()) }
    var skipStreak by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var editText by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var addText by remember { mutableStateOf("") }
    var busyCrush by remember { mutableStateOf(false) }
    var typed by remember { mutableIntStateOf(0) }
    var phase by remember { mutableIntStateOf(0) } // 0 вход, 1 бой, 2 победа, 3 отступление
    var busy by remember { mutableStateOf(false) }
    var aiUsed by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }

    BackHandler { onClose() }

    // Письмо чернилами: текущий шаг проявляется буква за буквой.
    LaunchedEffect(current, steps, editing) {
        if (phase == 1 && current < steps.size && !editing) {
            val s = steps[current]
            typed = 0
            delay(280)
            while (typed < s.length) {
                delay(40)
                typed++
            }
        }
    }

    fun markDone(i: Int) {
        doneSet = doneSet + i
        skipStreak = 0
        if (i + 1 >= steps.size) {
            phase = 2
            onWin()
        } else {
            current = i + 1
        }
    }

    fun markSkipped(i: Int) {
        skippedSet = skippedSet + i
        skipStreak++
        if (skipStreak >= 3) {
            phase = 3
        } else if (i + 1 >= steps.size) {
            phase = 2
            onWin()
        } else {
            current = i + 1
        }
    }

    // Мелкая кнопка на полях — тихая, бледная.
    @Composable
    fun MarginAction(text: String, onClick: () -> Unit) {
        Text(
            text,
            color = C.Muted, fontSize = 12.sp, fontFamily = TitleFont,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .border(1.dp, C.Muted.copy(alpha = 0.3f), RoundedCornerShape(50))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }

    Box(Modifier.fillMaxSize().background(Color(0xE6100A18))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(
                    "Битва с Дементором", color = C.Gold, fontSize = 24.sp,
                    fontFamily = TitleFont, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text("✕", color = C.Muted, fontSize = 20.sp, modifier = Modifier
                    .clickable { onClose() }
                    .padding(8.dp))
            }

            // Страница дневника.
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Туман Дементора: редеет с каждым выполненным шагом.
                if (phase == 1) {
                    val mistT = rememberInfiniteTransition(label = "mist")
                    val mistA by mistT.animateFloat(0.25f, 0.6f, infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "mistA")
                    val total = steps.size.coerceAtLeast(1)
                    val progress = doneSet.size.toFloat() / total
                    Canvas(Modifier.size(100.dp)) {
                        val alpha = (mistA * (1f - progress)).coerceIn(0f, 1f)
                        if (alpha > 0.01f) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF3A3350).copy(alpha = alpha), Color.Transparent),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.width * 0.48f
                                ),
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.width * 0.48f
                            )
                        }
                    }
                }

                when (phase) {
                    0 -> {
                        Text(
                            "Что сейчас держит в параличе? Одной фразой, своими словами.",
                            color = C.Silver, fontSize = 14.sp, fontFamily = TitleFont
                        )
                        OutlinedTextField(
                            value = thought, onValueChange = { thought = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Что сейчас парализует?", color = C.Muted) },
                            minLines = 2,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = C.Paper, unfocusedTextColor = C.Paper,
                                focusedBorderColor = C.Gold, unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                            )
                        )
                        Button(
                            onClick = {
                                if (thought.isNotBlank()) {
                                    busy = true
                                    scope.launch(Dispatchers.IO) {
                                        val s = DementorBreaker.breakdown(ctx, thought.trim())
                                        val isAi = s != DementorBreaker.offlineSteps(thought.trim())
                                        val why = DementorBreaker.lastReason
                                        withContext(Dispatchers.Main) {
                                            steps = s
                                            current = 0
                                            doneSet = emptySet()
                                            skippedSet = emptySet()
                                            skipStreak = 0
                                            editing = false
                                            adding = false
                                            aiUsed = isAi
                                            reason = why
                                            phase = 1
                                            busy = false
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = C.Emerald),
                            enabled = !busy
                        ) { Text("Вызвать патронуса", color = Color.White, fontFamily = TitleFont) }
                        if (busy) CircularProgressIndicator(color = C.Gold, modifier = Modifier.size(22.dp))
                    }

                    1 -> {
                        Text(
                            "Дневник пишет сам. Коснитесь строки — и она сделана.",
                            color = C.Muted, fontSize = 12.sp, fontFamily = TitleFont
                        )
                        Surface(
                            color = Color(0xCC0D1224),
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, C.Gold.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                // Прожитые строки: сделанные и отложенные остаются на странице.
                                val shown = current.coerceAtMost(steps.size)
                                for (i in 0 until shown) {
                                    val isDone = doneSet.contains(i)
                                    val isSkipped = skippedSet.contains(i)
                                    val shift = ((i % 3) * 9 - 4).dp
                                    val tilt = if (i % 2 == 0) -0.6f else 0.8f
                                    Column(
                                        Modifier
                                            .offset(x = shift)
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp)
                                    ) {
                                        Text(
                                            steps[i],
                                            color = if (isDone) C.Gold.copy(alpha = 0.42f) else C.Silver.copy(alpha = 0.55f),
                                            fontSize = 16.sp,
                                            fontFamily = TitleFont,
                                            fontStyle = FontStyle.Italic,
                                            lineHeight = 22.sp,
                                            textDecoration = if (isSkipped) TextDecoration.LineThrough else null,
                                            modifier = Modifier
                                                .alpha(0.9f)
                                                .rotate(tilt)
                                        )
                                        Text(
                                            if (isDone) "— сделано" else "— позже",
                                            color = C.Gold.copy(alpha = 0.3f), fontSize = 11.sp,
                                            fontFamily = TitleFont, fontStyle = FontStyle.Italic
                                        )
                                    }
                                }

                                // Текущий шаг: пишется на глазах. Сама строка — кнопка.
                                if (current < steps.size) {
                                    val s = steps[current]
                                    val shift = ((current % 3) * 9 - 4).dp
                                    val tilt = if (current % 2 == 0) -0.6f else 0.8f

                                    when {
                                        editing -> {
                                            OutlinedTextField(
                                                value = editText, onValueChange = { editText = it },
                                                modifier = Modifier.fillMaxWidth(),
                                                label = { Text("Перепишите шаг", color = C.Muted) },
                                                minLines = 2,
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedTextColor = C.GoldLight, unfocusedTextColor = C.GoldLight,
                                                    focusedBorderColor = C.Gold, unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                                                )
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Text(
                                                    "Сохранить чернилами",
                                                    color = C.DeepBlue, fontSize = 13.sp, fontFamily = TitleFont,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(C.Gold)
                                                        .clickable {
                                                            if (editText.isNotBlank()) {
                                                                val m = steps.toMutableList()
                                                                m[current] = editText.trim()
                                                                steps = m
                                                            }
                                                            editing = false
                                                        }
                                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                                )
                                                Text(
                                                    "Отмена",
                                                    color = C.Muted, fontSize = 12.sp, fontFamily = TitleFont,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .border(1.dp, C.Muted.copy(alpha = 0.4f), RoundedCornerShape(50))
                                                        .clickable { editing = false }
                                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                                )
                                            }
                                        }

                                        adding -> {
                                            OutlinedTextField(
                                                value = addText, onValueChange = { addText = it },
                                                modifier = Modifier.fillMaxWidth(),
                                                label = { Text("Свой шаг", color = C.Muted) },
                                                singleLine = true,
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedTextColor = C.GoldLight, unfocusedTextColor = C.GoldLight,
                                                    focusedBorderColor = C.Gold, unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                                                )
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Text(
                                                    "Вписать",
                                                    color = C.DeepBlue, fontSize = 13.sp, fontFamily = TitleFont,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(C.Gold)
                                                        .clickable {
                                                            if (addText.isNotBlank()) {
                                                                val m = steps.toMutableList()
                                                                m.add(current + 1, addText.trim())
                                                                steps = m
                                                                addText = ""
                                                                adding = false
                                                            }
                                                        }
                                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                                )
                                                Text(
                                                    "Отмена",
                                                    color = C.Muted, fontSize = 12.sp, fontFamily = TitleFont,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .border(1.dp, C.Muted.copy(alpha = 0.4f), RoundedCornerShape(50))
                                                        .clickable { adding = false }
                                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                                )
                                            }
                                        }

                                        else -> {
                                            Column(
                                                Modifier
                                                    .offset(x = shift)
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp)
                                            ) {
                                                val inkAlpha by rememberInfiniteTransition(label = "ink").animateFloat(
                                                    0.8f, 1f, infiniteRepeatable(tween(1500), RepeatMode.Reverse), label = "inkA"
                                                )
                                                Text(
                                                    s.take(typed),
                                                    color = C.GoldLight,
                                                    fontSize = 17.sp,
                                                    fontFamily = TitleFont,
                                                    fontStyle = FontStyle.Italic,
                                                    lineHeight = 24.sp,
                                                    modifier = Modifier
                                                        .alpha(inkAlpha)
                                                        .rotate(tilt)
                                                        .clickable(enabled = typed >= s.length) { markDone(current) }
                                                )
                                                if (typed >= s.length) {
                                                    Text(
                                                        "— коснитесь строки, когда сделано",
                                                        color = C.Gold.copy(alpha = 0.3f), fontSize = 11.sp,
                                                        fontFamily = TitleFont, fontStyle = FontStyle.Italic
                                                    )
                                                }
                                                if (busyCrush) {
                                                    Spacer(Modifier.height(6.dp))
                                                    Text(
                                                        "Дневник дробит чернила…",
                                                        color = C.Muted, fontSize = 11.sp, fontFamily = TitleFont
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        "Страница кончилась — и победа осталась на ней.",
                                        color = C.Silver, fontSize = 13.sp, fontFamily = TitleFont
                                    )
                                    Button(
                                        onClick = { phase = 2; onWin() },
                                        colors = ButtonDefaults.buttonColors(containerColor = C.Gold)
                                    ) { Text("Mischief managed", color = C.DeepBlue, fontFamily = TitleFont) }
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (aiUsed) "чернила нейросети"
                                else if (reason.isNotBlank()) "чернила офлайн-шаблона · $reason"
                                else "чернила офлайн-шаблона",
                                color = if (aiUsed) C.Emerald else C.Muted,
                                fontSize = 11.sp, fontFamily = TitleFont, fontStyle = FontStyle.Italic,
                                lineHeight = 16.sp
                            )
                            Text(
                                "Сделано шагов: ${doneSet.size} из ${steps.size}. Дементор отступает.",
                                color = C.Silver, fontSize = 12.sp, fontFamily = TitleFont
                            )
                        }
                    }

                    2 -> {
                        Text(
                            "Mischief managed.",
                            color = C.Gold, fontSize = 26.sp, fontFamily = TitleFont,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Дементор отступил. Страница осталась — как доказательство.",
                            color = C.Silver, fontSize = 14.sp, fontFamily = TitleFont
                        )
                        Button(
                            onClick = { onClose() },
                            colors = ButtonDefaults.buttonColors(containerColor = C.Gold)
                        ) { Text("Закрыть дневник", color = C.DeepBlue, fontFamily = TitleFont) }
                    }

                    else -> {
                        Text("Дементор ушёл сам.", color = C.Gold, fontSize = 20.sp, fontFamily = TitleFont)
                        Text(
                            "Он вернётся. А вы пока живы — этого достаточно.",
                            color = C.Silver, fontSize = 14.sp, fontFamily = TitleFont
                        )
                        Button(
                            onClick = { onClose() },
                            colors = ButtonDefaults.buttonColors(containerColor = C.Emerald)
                        ) { Text("Закрыть", color = Color.White, fontFamily = TitleFont) }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            // Поля дневника: всё служебное — мелким шрифтом в самом низу экрана.
            if (phase == 1 && current < steps.size && !editing && !adding) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarginAction("Раздробить") {
                            if (!busyCrush) {
                                busyCrush = true
                                val st = steps[current]
                                scope.launch(Dispatchers.IO) {
                                    val smaller = DementorBreaker.crush(ctx, st)
                                    withContext(Dispatchers.Main) {
                                        val m = steps.toMutableList()
                                        m.removeAt(current)
                                        m.addAll(current, smaller)
                                        steps = m
                                        busyCrush = false
                                    }
                                }
                            }
                        }
                        MarginAction("Править") {
                            editText = steps[current]
                            editing = true
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarginAction("Не смог — позже") { markSkipped(current) }
                        MarginAction("+ Свой шаг") { adding = true }
                        MarginAction("✕ Убрать шаг") {
                            val m = steps.toMutableList()
                            m.removeAt(current)
                            steps = m
                            if (m.isEmpty()) {
                                phase = 2
                                onWin()
                            }
                        }
                    }
                }
            }
        }
    }
}
