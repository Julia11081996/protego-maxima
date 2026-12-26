package com.protegimaxma.app

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import kotlin.random.Random

// ---------- Экспекто Патронум ----------
// Инструмент против самобичевания. Вы пишете жестокую мысль о себе —
// экран вспыхивает светом, мысль зачёркивается, и буква за буквой
// проявляется тёплый ответ чернилами Патронуса. Пишет нейросеть,
// без сети — запасные «чернила памяти». Показывает причину офлайна.
object PatronusSpell {

    // Ключ хранится как folderId|ApiKey; голый ApiKey без folderId Яндексом не принимается.
    private fun parseKey(raw: String): Pair<String, String> {
        val t = raw.trim()
        if (t.contains("|")) {
            val parts = t.split("|", limit = 2).map { it.trim() }
            return parts[0] to parts[1]
        }
        return "" to t
    }

    // Чернила памяти: если сеть недоступна или ключа нет.
    private val offlineChild = listOf(
        "Быть рядом с ребёнком — это настоящая работа, даже если со стороны она не видна. То, что вам тяжело, не делает вас плохим родителем: усталость не вина. С вами всё в порядке.",
        "Вы не «не в состоянии». Вы несёте больше, чем замечает любой, кто стоит рядом. Ребёнку нужен не идеальный родитель, а живой — а он у него есть.",
        "То, что вам нужна передышка, — знак силы, а не слабости. Дети вырастают рядом с людьми, которые умеют это признавать. Вы умеете."
    )

    private val offlineWork = listOf(
        "Способность сесть и работать пропадает не от лени — от того, сколько всего вы уже держите на себе. Один абзац в день — это движение. С вами всё в порядке.",
        "Вы не то, что о вас говорит усталость. Вы человек, который день за днём тянет то, что не всякий вытянет. Это говорит о вас лучше всякой курсовой.",
        "Курсовая — это не мерило вашей ценности. Она допишется. А вы уже давно кто-то, кого стоит беречь."
    )

    private val offlineGeneral = listOf(
        "Тот голос, что назвал вас так, не знает всей правды о вас. Правда в том, что вы здесь, вы держитесь и сегодня это уже немало. С вами всё в порядке.",
        "Штрафовать себя за человеческое — старая, но не обязательная привычка. Вы имеете право на усталость, на паузу и на доброту к себе.",
        "Вы не проблема, которую надо чинить. Вы человек, которому нужно чуть больше поддержки, чем он себе даёт. С этого сегодня и начнём."
    )

    fun offlineReply(input: String): String {
        val low = input.lowercase(Locale("ru"))
        return when {
            listOf("ребён", "ребен", "доч", "сын", "малыш").any { low.contains(it) } ->
                offlineChild[Random.nextInt(offlineChild.size)]
            listOf("курсов", "работ", "учеб", "диплом", "сесть за").any { low.contains(it) } ->
                offlineWork[Random.nextInt(offlineWork.size)]
            else -> offlineGeneral[Random.nextInt(offlineGeneral.size)]
        }
    }

    // Заклинание: (ответ, писал ли нейросеть, причина если нет).
    suspend fun cast(ctx: Context, input: String): Triple<String, Boolean, String> {
        // Ключ берём там же, где его сохранили Настройки, — и подстраховываемся вторым местом.
        val raw = Store.yandexKey(ctx).ifBlank { AiCloud.loadKey(ctx) }.trim()
        if (raw.isBlank()) return Triple(offlineReply(input), false, "ключ не найден в настройках")
        val (folder, apiKey) = parseKey(raw)
        if (apiKey.isBlank()) return Triple(offlineReply(input), false, "ключ пустой")
        if (folder.isEmpty()) return Triple(offlineReply(input), false, "в ключе нет folderId — нужен формат folderId|ApiKey")
        val modelUri = "gpt://$folder/yandexgpt-lite/latest"
        val prompt = "Ты — Патронус человека с СДВГ: его собственная тёплая сила. " +
                "Он написал о себе жестокую мысль. Перепиши её правдиво и тепло: " +
                "сначала признай, как это тяжело и сколько сил это требует, потом напомни правду о нём — " +
                "конкретную, живую, без шаблонного коучинга, без советов и без инструкций. " +
                "2-3 коротких предложения, не больше 45 слов, по-русски, обращение на «вы». " +
                "Никаких кавычек и пояснений — только сам текст. Его мысль: " + input
        val (answer, err) = withContext(Dispatchers.IO) { askYandex(modelUri, apiKey, prompt) }
        if (answer.isNotBlank()) return Triple(Parser.capFirst(answer.trim()), true, "")
        if (err.isNotBlank()) return Triple(offlineReply(input), false, err)
        return Triple(offlineReply(input), false, "нейросеть ответила пустотой")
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
        return try {
            val body = JSONObject().apply {
                put("modelUri", modelUri)
                put("completionOptions", JSONObject().put("temperature", 0.6).put("maxTokens", "400"))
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
}

// Свет Патронуса: нежный голубой, всегда чуть живой.
private val PatronusBlue = Color(0xFFBFE3FF)
private val PatronusGlow = Color(0xFF6FB7FF)
private val PatronusDeep = Color(0xFF16324F)

@Composable
fun PatronusOverlay(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { Store.bumpCounter(ctx, "patronus_cast") }

    var harsh by remember { mutableStateOf("") }
    var reply by remember { mutableStateOf("") }
    var aiUsed by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var phase by remember { mutableIntStateOf(0) } // 0 вход, 1 каст, 2 откровение
    var typed by remember { mutableIntStateOf(0) }
    val flash = remember { Animatable(0f) }

    BackHandler { onClose() }

    // Вспышка при касте.
    LaunchedEffect(phase) {
        if (phase == 1) {
            flash.snapTo(0f)
            flash.animateTo(1f, tween(1200, easing = LinearEasing))
        }
    }

    // Письмо чернилами Патронуса: буква за буквой, светящимися.
    LaunchedEffect(phase, reply) {
        if (phase == 2) {
            typed = 0
            delay(400)
            while (typed < reply.length) {
                delay(45)
                typed++
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xE60A1122))) {
        // Вспышка: свет разливается от центра.
        if (phase == 1) {
            val t = rememberInfiniteTransition(label = "cast")
            val shimmer by t.animateFloat(0.7f, 1f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "shimmer")
            Canvas(Modifier.fillMaxSize()) {
                val p = flash.value
                val alpha = (1f - p) * 0.9f
                if (alpha > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = alpha),
                                PatronusGlow.copy(alpha = alpha * 0.7f),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height * 0.42f),
                            radius = size.maxDimension * (0.15f + p * 0.9f)
                        ),
                        center = Offset(size.width / 2f, size.height * 0.42f),
                        radius = size.maxDimension * (0.15f + p * 0.9f)
                    )
                }
            }
            Text(
                "Экспекто Патронум…",
                color = Color.White.copy(alpha = shimmer),
                fontSize = 20.sp, fontFamily = TitleFont,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text(
                    "Экспекто Патронум", color = PatronusBlue, fontSize = 24.sp,
                    fontFamily = TitleFont, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text("✕", color = C.Muted, fontSize = 20.sp, modifier = Modifier
                    .clickable { onClose() }
                    .padding(8.dp))
            }

            when (phase) {
                0 -> {
                    Text(
                        "Что шепчет вам Дементор? Напишите, как есть — пусть Патронус услышит.",
                        color = C.Silver, fontSize = 14.sp, fontFamily = TitleFont
                    )
                    OutlinedTextField(
                        value = harsh, onValueChange = { harsh = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Мысль, как она есть", color = C.Muted) },
                        minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = C.Paper, unfocusedTextColor = C.Paper,
                            focusedBorderColor = PatronusBlue, unfocusedBorderColor = PatronusBlue.copy(alpha = 0.4f)
                        )
                    )
                    Button(
                        onClick = {
                            if (harsh.isNotBlank()) {
                                busy = true
                                phase = 1
                                scope.launch(Dispatchers.IO) {
                                    val (text, ai, why) = PatronusSpell.cast(ctx, harsh.trim())
                                    withContext(Dispatchers.Main) {
                                        reply = text
                                        aiUsed = ai
                                        reason = why
                                        delay(1300) // даём вспышке разгореться и погаснуть
                                        phase = 2
                                        busy = false
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PatronusDeep),
                        enabled = !busy
                    ) { Text("Экспекто Патронум", color = PatronusBlue, fontFamily = TitleFont) }
                    Text(
                        "Здесь не бывает осуждения. Дементор услышит, Патронус ответит.",
                        color = C.Muted, fontSize = 12.sp, fontFamily = TitleFont, fontStyle = FontStyle.Italic
                    )
                }

                2 -> {
                    // Жестокая мысль: серая, зачёркнутая — свет её переубедил.
                    Surface(
                        color = Color(0x330B1526),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                "Вы сказали:",
                                color = C.Muted, fontSize = 11.sp, fontFamily = TitleFont
                            )
                            Text(
                                harsh.trim(),
                                color = C.Muted.copy(alpha = 0.8f),
                                fontSize = 14.sp, fontFamily = TitleFont, fontStyle = FontStyle.Italic,
                                textDecoration = TextDecoration.LineThrough,
                                lineHeight = 20.sp
                            )
                        }
                    }

                    // Светящийся круг Патронуса.
                    val t = rememberInfiniteTransition(label = "orb")
                    val orbA by t.animateFloat(0.55f, 0.95f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "orbA")
                    val orbR by t.animateFloat(0.9f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "orbR")
                    Canvas(Modifier.size(120.dp)) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    PatronusBlue.copy(alpha = 0.30f * orbA),
                                    PatronusGlow.copy(alpha = 0.12f * orbA),
                                    Color.Transparent
                                ),
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.minDimension * 0.5f
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.minDimension * 0.5f
                        )
                        drawCircle(
                            PatronusBlue.copy(alpha = 0.7f * orbA),
                            radius = size.minDimension * 0.30f * orbR,
                            center = Offset(size.width / 2f, size.height / 2f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    // Ответ Патронуса: голубые светящиеся чернила.
                    if (typed > 0) {
                        Text(
                            reply.take(typed),
                            color = PatronusBlue,
                            fontSize = 18.sp,
                            fontFamily = TitleFont,
                            fontStyle = FontStyle.Italic,
                            lineHeight = 27.sp,
                            textAlign = TextAlign.Center,
                            style = TextStyle(
                                shadow = Shadow(
                                    color = PatronusGlow.copy(alpha = 0.85f),
                                    blurRadius = 22f
                                )
                            )
                        )
                    }
                    if (typed >= reply.length) {
                        Text(
                            if (aiUsed) "чернила Патронуса"
                            else if (reason.isNotBlank()) "чернила памяти · $reason"
                            else "чернила памяти",
                            color = if (aiUsed) PatronusGlow else C.Muted,
                            fontSize = 11.sp, fontFamily = TitleFont, fontStyle = FontStyle.Italic,
                            lineHeight = 16.sp
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { phase = 0; harsh = ""; reply = ""; reason = "" },
                            colors = ButtonDefaults.buttonColors(containerColor = PatronusDeep)
                        ) { Text("Ещё заклинание", color = PatronusBlue, fontFamily = TitleFont) }
                        Button(
                            onClick = { onClose() },
                            colors = ButtonDefaults.buttonColors(containerColor = C.Gold)
                        ) { Text("Спрятать жезл", color = C.DeepBlue, fontFamily = TitleFont) }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
