package com.protegimaxma.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object C {
    val Gold = Color(0xFFD4A94E)
    val GoldLight = Color(0xFFFFE9B0)
    val GoldDark = Color(0xFF8A6D2B)
    val Parchment = Color(0xFFF7ECD7)
    val Ink = Color(0xFF3B2B1A)
    val DeepBlue = Color(0xFF101B2B)
    val NightGreen = Color(0xFF14221B)
    val Emerald = Color(0xFF2E6B4F)
    val Bordeaux = Color(0xFF7A1F2B)
    val Amber = Color(0xFFD9A441)
    val Crimson = Color(0xFFC0392B)
    val Muted = Color(0xFF8C96A8)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Snitch.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        val startTab = intent.getIntExtra("tab", 0)
        setContent { Root(startTab) }
    }
}

// ---------- helpers ----------

fun patronusSet(c: Context): Set<String> =
    c.getSharedPreferences("pm_store", Context.MODE_PRIVATE).getStringSet("patroni", emptySet()) ?: emptySet()

fun savePatronus(c: Context, name: String) {
    val s = patronusSet(c).toMutableSet()
    s.add(name)
    c.getSharedPreferences("pm_store", Context.MODE_PRIVATE).edit().putStringSet("patroni", s).apply()
    Store.bumpCounter(c, "patronus_get")
}

fun fmtRem(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

fun applyReport(c: Context, rp: Parser.Parsed) {
    val ts = Store.tasks(c).toMutableList()
    for ((text, date) in rp.tasks) ts.add(Task(Store.nextId(), text, date, "", false, false, ""))
    Store.saveTasks(c, ts)
    val ps = Store.purchases(c).toMutableList()
    for (n in rp.purchases) ps.add(Store.nextId() to (n to false))
    Store.savePurchases(c, ps)
    val ns = Store.notes(c).toMutableList(); ns.addAll(rp.notes); Store.saveNotes(c, ns)
    val ms = Store.memories(c).toMutableList(); ms.addAll(rp.memories); Store.saveMemories(c, ms)
    Store.bumpCounter(c, "pensieve")
    QuickCaptureWidget.push(c)
}

// ---------- root ----------

@Composable
fun Root(startTab: Int) {
    var tab by rememberSaveable { mutableStateOf(startTab) }
    var showSnitch by rememberSaveable { mutableStateOf(false) }
    var showRoom by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(C.NightGreen)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> TodayScreen(onSnitch = { showSnitch = true }, onRoom = { showRoom = true }, goTo = { tab = it })
                    1 -> TasksScreen()
                    2 -> PensieveScreen()
                    3 -> PurchasesScreen()
                    else -> LibraryScreen()
                }
            }
            BottomNav(tab) { tab = it }
        }
    }
    if (showSnitch) SnitchOverlay(onClose = { showSnitch = false })
    if (showRoom) RoomOverlay(onClose = { showRoom = false })
}

@Composable
fun BottomNav(tab: Int, onChange: (Int) -> Unit) {
    val items = listOf(
        "Сегодня" to "🕯", "Задачи" to "📜", "Омут" to "🌊",
        "Покупки" to "🧺", "Библиотека" to "📚"
    )
    Surface(color = C.DeepBlue) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().heightIn(min = 68.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { i, it ->
                val sel = tab == i
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable { onChange(i) }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text(it.second, fontSize = 20.sp, color = if (sel) C.Gold else C.Muted)
                    Text(it.first, fontSize = 11.sp, color = if (sel) C.Gold else C.Muted)
                }
            }
        }
    }
}

// ---------- shared pieces ----------

@Composable
fun ParchCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(C.Parchment)
            .border(1.dp, C.Gold.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun GoldHeading(text: String, subtitle: String? = null) {
    Text(text, color = C.Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    if (subtitle != null) Text(subtitle, color = C.Muted, fontSize = 13.sp)
    Spacer(Modifier.height(8.dp))
}

@Composable
fun Wallpaper(ctx: Context) {
    val m = Calendar.getInstance().get(Calendar.MONTH)
    val season = when (m) {
        in 8..10 -> 1
        11, 0, 1 -> 2
        in 2..4 -> 3
        else -> 4
    }
    val variant = if (Calendar.getInstance().get(Calendar.DAY_OF_MONTH) % 2 == 0) 0 else 1
    val names = mapOf(
        1 to listOf("bg_autumn_1", "bg_autumn_2"),
        2 to listOf("bg_winter_1", "bg_winter_2"),
        3 to listOf("bg_spring_1", "bg_spring_2"),
        4 to listOf("bg_summer_1", "bg_summer_2")
    )
    val ov = Store.bgOverride(ctx)
    val s = if (ov in 1..4) ov else season
    val list = names[s]!!
    var id = ctx.resources.getIdentifier(list[variant], "drawable", ctx.packageName)
    if (id == 0) id = ctx.resources.getIdentifier(list[0], "drawable", ctx.packageName)
    if (id == 0) id = ctx.resources.getIdentifier("bg_autumn_1", "drawable", ctx.packageName)
    if (id != 0) {
        Image(
            painterResource(id), contentDescription = null,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color(0xB30E1520), Color(0x550E1520), Color(0xE60E1520))
                )
            )
        )
    } else {
        Box(Modifier.fillMaxSize().background(C.DeepBlue))
    }
}

@Composable
fun MagicCheck(done: Boolean, onClick: () -> Unit) {
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(done) {
        if (done) {
            pulse.snapTo(1.25f)
            pulse.animateTo(1f, tween(350, easing = FastOutSlowInEasing))
        }
    }
    Box(
        Modifier
            .size(44.dp)
            .scale(pulse.value)
            .clip(CircleShape)
            .background(if (done) C.Gold.copy(alpha = 0.25f) else Color.Transparent)
            .border(2.dp, C.Gold, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (done) {
            Canvas(Modifier.size(20.dp)) {
                val w = size.width; val h = size.height
                drawLine(C.GoldLight, Offset(w * 0.15f, h * 0.55f), Offset(w * 0.42f, h * 0.85f), strokeWidth = w * 0.14f, cap = StrokeCap.Round)
                drawLine(C.GoldLight, Offset(w * 0.42f, h * 0.85f), Offset(w * 0.88f, h * 0.18f), strokeWidth = w * 0.14f, cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
fun Chalice(energy: Int) {
    val liquidTarget = when (energy) {
        0 -> Color(0xFF2E8B57)
        1 -> Color(0xFFD9A441)
        else -> Color(0xFFC0392B)
    }
    val liquid by animateColorAsState(liquidTarget, tween(900), label = "liquid")
    val glow = rememberInfiniteTransition(label = "g").animateFloat(
        0.25f, 0.7f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "g"
    ).value
    Canvas(Modifier.fillMaxWidth().height(150.dp)) {
        val w = size.width; val h = size.height
        val cx = w / 2
        val bowlTop = h * 0.06f
        val bowlW = w * 0.40f
        val bowlH = h * 0.58f
        drawCircle(liquid.copy(alpha = 0.16f * glow), radius = bowlW * 0.9f, center = Offset(cx, bowlTop + bowlH / 2))
        drawOval(
            liquid.copy(alpha = 0.9f),
            topLeft = Offset(cx - bowlW / 2 + 6.dp.toPx(), bowlTop + 8.dp.toPx()),
            size = Size(bowlW - 12.dp.toPx(), bowlH - 16.dp.toPx())
        )
        drawOval(
            C.Gold, topLeft = Offset(cx - bowlW / 2, bowlTop),
            size = Size(bowlW, bowlH), style = Stroke(width = 3.dp.toPx())
        )
        drawLine(C.Gold, Offset(cx, bowlTop + bowlH - 2.dp.toPx()), Offset(cx, h * 0.86f), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
        drawOval(
            C.Gold, topLeft = Offset(cx - w * 0.13f, h * 0.85f),
            size = Size(w * 0.26f, h * 0.12f), style = Stroke(width = 3.dp.toPx())
        )
    }
}

// ---------- TODAY ----------

@Composable
fun TodayScreen(onSnitch: () -> Unit, onRoom: () -> Unit, goTo: (Int) -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { Store.carryOver(ctx) }
    var tasks by remember { mutableStateOf(Store.tasks(ctx)) }
    var energy by remember { mutableIntStateOf(Store.energy(ctx)) }
    var showReward by remember { mutableStateOf(false) }
    val cal = Calendar.getInstance()
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val greeting = when {
        hour < 6 -> "Тихой ночи"
        hour < 12 -> "Доброе утро"
        hour < 18 -> "Добрый день"
        else -> "Добрый вечер"
    }
    val dateStr = SimpleDateFormat("d MMMM yyyy, EEEE", Locale("ru")).format(cal.time)

    Box(Modifier.fillMaxSize()) {
        Wallpaper(ctx)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("PROTEGO MAXIMA", color = C.Gold, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Хроники волшебного дня", color = C.GoldLight, fontSize = 14.sp)
            Text("$greeting!\n$dateStr", color = Color(0xFFE8E4D8), fontSize = 15.sp)

            ParchCard {
                Text("Дела дня", color = C.Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val today = Store.today()
                val todayTasks = tasks.filter { it.date == today && !it.done }
                if (todayTasks.isEmpty()) {
                    Text("На сегодня дел нет — значит, можно просто дышать.", color = C.Ink.copy(alpha = 0.7f), fontSize = 14.sp)
                } else {
                    todayTasks.forEach { t ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MagicCheck(done = false, onClick = {
                                val list = Store.tasks(ctx).toMutableList()
                                val i = list.indexOfFirst { it.id == t.id }
                                if (i >= 0) {
                                    list[i] = t.copy(done = true)
                                    Store.saveTasks(ctx, list)
                                    tasks = list
                                    Store.bumpCounter(ctx, "done")
                                    Store.markDoneDay(ctx)
                                    if (Random.nextInt(100) < 35) showReward = true
                                }
                            })
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.text, color = C.Ink, fontSize = 15.sp)
                                if (t.time.isNotEmpty()) Text(t.time, color = C.GoldDark, fontSize = 12.sp)
                            }
                            if (t.important) Text("★", color = C.Amber, fontSize = 18.sp)
                        }
                    }
                }
                TextButton(onClick = { goTo(1) }) { Text("Все задачи и календарь →", color = C.GoldDark) }
            }

            ParchCard {
                Text("Чаша сил", color = C.Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Chalice(energy)
                val labels = listOf("Сил достаточно", "Щадящий режим", "Только необходимое")
                val colors = listOf(C.Emerald, C.Amber, C.Crimson)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (i in 0..2) {
                        val sel = energy == i
                        Button(
                            onClick = { energy = i; Store.setEnergy(ctx, i) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (sel) colors[i] else colors[i].copy(alpha = 0.35f)
                            )
                        ) { Text(labels[i], fontSize = 11.sp) }
                    }
                }
                Text(
                    when (energy) {
                        0 -> "Заливайте полную чашу: обычный день, обычные дела."
                        1 -> "Чаша наполовину пуста: выберите пару простых дел и не корите себя."
                        else -> "Чаша почти пуста: только самое необходимое. Отдых — тоже дело."
                    },
                    color = C.Ink.copy(alpha = 0.75f), fontSize = 12.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { goTo(2) }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = C.DeepBlue)) {
                    Text("🌊 Омут памяти", color = C.GoldLight, fontSize = 13.sp)
                }
                Button(onClick = onSnitch, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = C.Gold)) {
                    Text("⚡ Снитч", color = C.Ink, fontSize = 13.sp)
                }
                Button(onClick = onRoom, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = C.Bordeaux)) {
                    Text("🚪 Выручай-комната", color = C.GoldLight, fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
    if (showReward) RewardDialog(onClose = { showReward = false })
}

// ---------- REWARD DIALOG ----------

@Composable
fun RewardDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val kind = remember { Rewards.randomReward() }
    var pat by remember { mutableStateOf<Rewards.Patronus?>(null) }
    LaunchedEffect(kind) {
        if (kind == 1 || kind == 3) {
            val p = Rewards.randomPatronus()
            pat = p
            savePatronus(ctx, p.name)
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Спасибо, магия!", color = C.GoldDark) } },
        title = { Text("Магическая награда", color = C.Ink, fontWeight = FontWeight.Bold) },
        text = {
            Surface(color = C.Parchment.copy(alpha = 0.4f), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(12.dp)) {
                    when (kind) {
                        0 -> {
                            val q = remember { Rewards.randomQuote() }
                            Text("«${q.en}»", color = C.Ink, fontSize = 15.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                            Spacer(Modifier.height(8.dp))
                            Text("«${q.ru}»", color = C.Ink.copy(alpha = 0.85f), fontSize = 14.sp)
                            Text("— ${q.by}", color = C.GoldDark, fontSize = 12.sp)
                        }
                        1, 3 -> {
                            Text("Новый патронус: ${pat?.name ?: "..."}", color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(pat?.fact ?: "", color = C.Ink.copy(alpha = 0.85f), fontSize = 14.sp)
                        }
                        else -> {
                            Text("Весточка:", color = C.GoldDark, fontSize = 12.sp)
                            Text(Rewards.randomWhisper(), color = C.Ink, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    )
}

// ---------- TASKS ----------

@Composable
fun TasksScreen() {
    val ctx = LocalContext.current
    var tasks by remember { mutableStateOf(Store.tasks(ctx)) }
    var calMode by remember { mutableStateOf(false) }
    var monthOffset by remember { mutableIntStateOf(0) }
    var selectedDay by remember { mutableStateOf<String?>(null) }
    var newText by remember { mutableStateOf("") }
    var newDate by remember { mutableStateOf("") }
    var newTime by remember { mutableStateOf("") }
    var repDaily by remember { mutableStateOf(false) }
    var repDays by remember { mutableStateOf(setOf<Int>()) }
    var showReward by remember { mutableStateOf(false) }

    fun save(list: List<Task>) { Store.saveTasks(ctx, list); tasks = list }

    Column(
        Modifier.fillMaxSize().background(C.NightGreen).verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Задачи", color = C.Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { calMode = !calMode }) { Text(if (calMode) "Список" else "Календарь", color = C.GoldLight) }
        }

        ParchCard {
            Text("Новое дело", color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = newText, onValueChange = { newText = it },
                label = { Text("Что сделать?") },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = newDate, onValueChange = { newDate = it },
                    label = { Text("Дата ГГГГ-ММ-ДД") }, modifier = Modifier.weight(1f), singleLine = true
                )
                OutlinedTextField(
                    value = newTime, onValueChange = { newTime = it },
                    label = { Text("ЧЧ:ММ") }, modifier = Modifier.weight(1f), singleLine = true
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Важно", color = C.Ink, fontSize = 13.sp)
                Switch(checked = false, onCheckedChange = {})
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { repDaily = !repDaily; if (repDaily) repDays = setOf() }) {
                    Text(if (repDaily) "🔁 Каждый день" else "Повтор", color = C.GoldDark)
                }
            }
            if (!repDaily) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEachIndexed { idx, d ->
                        val day = idx + 1
                        val sel = repDays.contains(day)
                        Text(
                            d,
                            fontSize = 12.sp,
                            color = if (sel) Color.White else C.Ink,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) C.Emerald else C.Gold.copy(alpha = 0.2f))
                                .clickable {
                                    repDays = if (sel) repDays - day else repDays + day
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    if (newText.isNotBlank()) {
                        val date = if (newDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) newDate else Store.today()
                        val time = if (newTime.matches(Regex("\\d{1,2}:\\d{2}"))) newTime else ""
                        val rep = when {
                            repDaily -> "daily"
                            repDays.isNotEmpty() -> "week:" + repDays.sorted().joinToString(",")
                            else -> ""
                        }
                        val list = Store.tasks(ctx).toMutableList()
                        list.add(Task(Store.nextId(), newText.trim(), date, time, false, false, rep))
                        save(list)
                        newText = ""; newDate = ""; newTime = ""; repDaily = false; repDays = setOf()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = C.Emerald)
            ) { Text("Добавить в ежедневник", color = Color.White) }
        }

        if (calMode) {
            ParchCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { monthOffset -= 1 }) { Text("←", color = C.GoldDark) }
                    val mc = Calendar.getInstance(); mc.add(Calendar.MONTH, monthOffset)
                    Text(SimpleDateFormat("LLLL yyyy", Locale("ru")).format(mc.time), color = C.Ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { monthOffset += 1 }) { Text("→", color = C.GoldDark) }
                }
                MonthView(tasks, monthOffset, selectedDay) { selectedDay = it }
                selectedDay?.let { day ->
                    Spacer(Modifier.height(8.dp))
                    Text("Дела на $day", color = C.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    val dayTasks = tasks.filter { it.date == day && !it.done }
                    if (dayTasks.isEmpty()) Text("Пусто и спокойно.", color = C.Ink.copy(alpha = 0.6f), fontSize = 13.sp)
                    dayTasks.forEach { t ->
                        Text("• ${t.text}" + if (t.time.isNotEmpty()) " (${t.time})" else "", color = C.Ink, fontSize = 14.sp)
                    }
                }
            }
        }

        val today = Store.today()
        val overdue = tasks.filter { it.date < today && !it.done && it.repeat.isEmpty() }
        if (overdue.isNotEmpty()) {
            ParchCard {
                Text("Отстало от графика", color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Бывает у каждого волшебника. Можно перенести на сегодня — одним нажатием.", color = C.Ink.copy(alpha = 0.7f), fontSize = 12.sp)
                overdue.forEach { t ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("• ${t.text}", color = C.Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            val list = Store.tasks(ctx).toMutableList()
                            val i = list.indexOfFirst { it.id == t.id }
                            if (i >= 0) { list[i] = t.copy(date = today); save(list) }
                        }) { Text("→ сегодня", color = C.GoldDark) }
                    }
                }
            }
        }

        ParchCard {
            Text("Сегодня", color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            val tt = tasks.filter { it.date == today && !it.done }
            if (tt.isEmpty()) Text("Чистый пергамент.", color = C.Ink.copy(alpha = 0.6f), fontSize = 13.sp)
            tt.forEach { t ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    MagicCheck(done = false, onClick = {
                        val list = Store.tasks(ctx).toMutableList()
                        val i = list.indexOfFirst { it.id == t.id }
                        if (i >= 0) {
                            list[i] = t.copy(done = true)
                            save(list)
                            Store.bumpCounter(ctx, "done")
                            Store.markDoneDay(ctx)
                            if (Random.nextInt(100) < 35) showReward = true
                        }
                    })
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.text, color = C.Ink, fontSize = 14.sp)
                        if (t.time.isNotEmpty() || t.repeat.isNotEmpty()) {
                            Text(
                                (if (t.time.isNotEmpty()) t.time + "  " else "") +
                                        (if (t.repeat == "daily") "🔁 каждый день" else if (t.repeat.startsWith("week:")) "🔁 по дням недели" else ""),
                                color = C.GoldDark, fontSize = 11.sp
                            )
                        }
                    }
                    Text("✕", color = C.GoldDark, fontSize = 16.sp, modifier = Modifier
                        .clickable { save(Store.tasks(ctx).filter { it.id != t.id }) }
                        .padding(6.dp))
                }
            }
        }

        val future = tasks.filter { it.date > today && !it.done }.sortedBy { it.date }
        if (future.isNotEmpty()) {
            ParchCard {
                Text("Будущее", color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                future.forEach { t ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("• ${t.text}", color = C.Ink, fontSize = 14.sp)
                            Text(t.date + if (t.time.isNotEmpty()) " ${t.time}" else "", color = C.GoldDark, fontSize = 11.sp)
                        }
                        Text("✕", color = C.GoldDark, fontSize = 16.sp, modifier = Modifier
                            .clickable { save(Store.tasks(ctx).filter { it.id != t.id }) }
                            .padding(6.dp))
                    }
                }
            }
        }

        val done = tasks.filter { it.done }.sortedByDescending { it.date }
        if (done.isNotEmpty()) {
            ParchCard {
                Text("Завершённые", color = C.Ink.copy(alpha = 0.7f), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                done.take(15).forEach { t ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        MagicCheck(done = true, onClick = {
                            save(Store.tasks(ctx).map { if (it.id == t.id) it.copy(done = false) else it })
                        })
                        Spacer(Modifier.width(10.dp))
                        Text(t.text, color = C.Ink.copy(alpha = 0.55f), fontSize = 13.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
    if (showReward) RewardDialog(onClose = { showReward = false })
}

@Composable
fun MonthView(tasks: List<Task>, monthOffset: Int, selectedDay: String?, onPick: (String?) -> Unit) {
    val base = Calendar.getInstance()
    base.add(Calendar.MONTH, monthOffset)
    val year = base.get(Calendar.YEAR)
    val month = base.get(Calendar.MONTH)
    val first = Calendar.getInstance()
    first.set(year, month, 1, 12, 0)
    val firstDow = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val daysIn = first.getActualMaximum(Calendar.DAY_OF_MONTH)
    val marked = tasks.map { it.date }.toSet()
    val cells = firstDow + daysIn
    val rows = (cells + 6) / 7
    Column {
        Row(Modifier.fillMaxWidth()) {
            listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach {
                Text(it, fontSize = 11.sp, color = C.Muted, modifier = Modifier.weight(1f))
            }
        }
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (d in 0 until 7) {
                    val dayNum = r * 7 + d - firstDow + 1
                    Box(Modifier.weight(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                        if (dayNum in 1..daysIn) {
                            val dateStr = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayNum)
                            val has = marked.contains(dateStr)
                            val sel = selectedDay == dateStr
                            Text(
                                "$dayNum",
                                fontSize = 13.sp,
                                color = if (sel) C.Gold else if (has) C.GoldLight else Color(0xFFC8CDD6),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (has) C.Emerald.copy(alpha = 0.35f) else Color.Transparent)
                                    .border(1.dp, if (sel) C.Gold else Color.Transparent, CircleShape)
                                    .clickable { onPick(if (sel) null else dateStr) }
                                    .padding(6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------- PENSIEVE ----------

@Composable
fun PensieveScreen() {
    val ctx = LocalContext.current
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<Parser.Parsed?>(null) }
    val scope = rememberCoroutineScope()
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val t = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (t != null) input = t
        }
    }

    Box(Modifier.fillMaxSize().background(C.DeepBlue)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Омут памяти", color = C.Gold, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(
                "Выгрузите всё, что держите в голове: обычными словами. Омут разберёт сам.",
                color = Color(0xFFBFD9FF), fontSize = 13.sp
            )
            val pid = ctx.resources.getIdentifier("pensive_art", "drawable", ctx.packageName)
            if (pid != 0) {
                Image(
                    painterResource(pid), contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(20.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                ShimmerBowl()
            }
            Button(
                onClick = {
                    val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                    try { voice.launch(i) } catch (e: Exception) {}
                },
                modifier = Modifier.size(84.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = C.Gold)
            ) { Text("🎙", fontSize = 30.sp, color = C.Ink) }
            Text("Надиктовать", color = C.GoldLight, fontSize = 12.sp)

            OutlinedTextField(
                value = input, onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("…или напишите вручную") },
                placeholder = { Text("Например: завтра купить молоко, в пятницу записаться к врачу, сегодня нашла красивый камень") },
                minLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = C.Gold,
                    unfocusedBorderColor = C.Muted
                )
            )
            Button(
                onClick = {
                    if (input.isNotBlank()) {
                        busy = true
                        scope.launch(Dispatchers.IO) {
                            val r = Ai.process(ctx, input)
                            withContext(Dispatchers.Main) {
                                report = r
                                busy = false
                                input = ""
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = C.Emerald),
                enabled = !busy
            ) { Text("Опустить в чашу", color = Color.White) }
            if (busy) CircularProgressIndicator(color = C.Gold)
            Spacer(Modifier.height(10.dp))
        }
        report?.let { rp ->
            Box(
                Modifier.fillMaxSize().background(Color(0xD9080F18)),
                contentAlignment = Alignment.Center
            ) {
                Surface(color = C.Parchment, shape = RoundedCornerShape(20.dp)) {
                    Column(
                        Modifier.padding(16.dp).heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Отчёт Омута", color = C.Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        if (rp.tasks.isNotEmpty()) {
                            Text("Задачи: ${rp.tasks.size}", color = C.Emerald, fontWeight = FontWeight.Bold)
                            rp.tasks.forEach { Text("• ${it.first} → ${it.second}", color = C.Ink, fontSize = 13.sp) }
                        }
                        if (rp.purchases.isNotEmpty()) {
                            Text("Покупки: ${rp.purchases.size}", color = C.Emerald, fontWeight = FontWeight.Bold)
                            rp.purchases.forEach { Text("• $it", color = C.Ink, fontSize = 13.sp) }
                        }
                        if (rp.notes.isNotEmpty()) {
                            Text("Заметки: ${rp.notes.size}", color = C.Ink, fontWeight = FontWeight.Bold)
                            rp.notes.forEach { Text("• $it", color = C.Ink, fontSize = 13.sp) }
                        }
                        if (rp.memories.isNotEmpty()) {
                            Text("Воспоминания: ${rp.memories.size}", color = C.Bordeaux, fontWeight = FontWeight.Bold)
                            rp.memories.forEach { Text("• $it", color = C.Ink, fontSize = 13.sp) }
                        }
                        if (rp.dates.isNotEmpty()) {
                            Text("Даты: ${rp.dates.joinToString(", ")}", color = C.Ink, fontSize = 13.sp)
                        }
                        if (rp.unknown.isNotEmpty()) {
                            Text("Нераспознанное:", color = C.Crimson, fontWeight = FontWeight.Bold)
                            rp.unknown.forEach { Text("• $it", color = C.Ink, fontSize = 13.sp) }
                        }
                        if (rp.tasks.isEmpty() && rp.purchases.isEmpty() && rp.notes.isEmpty() && rp.memories.isEmpty() && rp.unknown.isEmpty()) {
                            Text("Омут молчит. Попробуйте переформулировать.", color = C.Ink, fontSize = 14.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { applyReport(ctx, rp); report = null },
                                colors = ButtonDefaults.buttonColors(containerColor = C.Emerald)
                            ) { Text("Сохранить всё", color = Color.White) }
                            OutlinedButton(onClick = { report = null }) { Text("Отмена", color = C.Ink) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShimmerBowl() {
    val t = rememberInfiniteTransition(label = "bowl")
    val a by t.animateFloat(0.2f, 0.85f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "a")
    val r by t.animateFloat(0.0f, 1f, infiniteRepeatable(tween(2200), RepeatMode.Restart), label = "r")
    Canvas(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF0B1626))) {
        val cx = size.width / 2; val cy = size.height / 2
        drawCircle(Color(0xFF22405E), radius = size.width * 0.28f, center = Offset(cx, cy))
        drawCircle(Color(0xFF9FC6E8).copy(alpha = a), radius = size.width * 0.24f, center = Offset(cx, cy))
        drawCircle(Color(0xFFBFD9FF).copy(alpha = (1f - r) * 0.5f), radius = size.width * (0.24f + r * 0.22f), center = Offset(cx, cy), style = Stroke(width = 2.dp.toPx()))
        drawCircle(C.Gold, radius = size.width * 0.29f, center = Offset(cx, cy), style = Stroke(width = 3.dp.toPx()))
    }
}

// ---------- PURCHASES ----------

@Composable
fun PurchasesScreen() {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf(Store.purchases(ctx)) }
    var newText by remember { mutableStateOf("") }
    fun save(l: List<Pair<Long, Pair<String, Boolean>>>) { Store.savePurchases(ctx, l); list = Store.purchases(ctx) }
    Column(
        Modifier.fillMaxSize().background(C.NightGreen).verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GoldHeading("Покупки", "Одна сумка на всё: из Омута памяти попадает сюда само")
        ParchCard {
            OutlinedTextField(
                value = newText, onValueChange = { newText = it },
                label = { Text("Что купить?") }, modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    if (newText.isNotBlank()) {
                        val l = list.toMutableList()
                        l.add(Store.nextId() to (newText.trim() to false))
                        save(l)
                        newText = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = C.Emerald)
            ) { Text("Добавить", color = Color.White) }
        }
        ParchCard {
            if (list.isEmpty()) Text("Список пуст — магия снабжения отдыхает.", color = C.Ink.copy(alpha = 0.6f), fontSize = 14.sp)
            list.forEach { item ->
                val (id, t) = item
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    MagicCheck(done = t.second, onClick = {
                        save(list.map { if (it.first == id) it.first to (it.second.first to !it.second.second) else it })
                    })
                    Spacer(Modifier.width(10.dp))
                    Text(
                        t.first,
                        color = if (t.second) C.Ink.copy(alpha = 0.5f) else C.Ink,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text("✕", color = C.GoldDark, fontSize = 16.sp, modifier = Modifier
                        .clickable { save(list.filter { it.first != id }) }
                        .padding(6.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

// ---------- LIBRARY ----------

@Composable
fun LibraryScreen() {
    val ctx = LocalContext.current
    var section by rememberSaveable { mutableIntStateOf(0) }
    val sections = listOf("Воспоминания", "Патронусы", "Достижения", "Ритуалы", "Настройки")
    Column(Modifier.fillMaxSize().background(C.NightGreen)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp)
        ) {
            GoldHeading("Библиотека", "Память, коллекции и настройки волшебства")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScrollCompat()) {
                sections.forEachIndexed { i, s ->
                    val sel = section == i
                    Text(
                        s, fontSize = 12.sp,
                        color = if (sel) Color.White else C.GoldLight,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) C.Emerald else C.DeepBlue)
                            .clickable { section = i }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            when (section) {
                0 -> MemoriesSection()
                1 -> PatronusSection()
                2 -> AchievementSection(ctx)
                3 -> RitualSection(ctx)
                else -> SettingsSection(ctx)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun Modifier.horizontalScrollCompat(): Modifier = this

@Composable
fun MemoriesSection() {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf(Store.memories(ctx)) }
    var query by remember { mutableStateOf("") }
    var newText by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ParchCard {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                label = { Text("Поиск по воспоминаниям") },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = newText, onValueChange = { newText = it },
                label = { Text("Новое воспоминание, мысль, находка…") },
                modifier = Modifier.fillMaxWidth(), minLines = 2
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    if (newText.isNotBlank()) {
                        val l = Store.memories(ctx).toMutableList()
                        l.add(SimpleDateFormat("d MMM yyyy: ", Locale("ru")).format(Calendar.getInstance().time) + newText.trim())
                        Store.saveMemories(ctx, l)
                        list = Store.memories(ctx)
                        newText = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = C.Bordeaux)
            ) { Text("Вписать в книгу", color = Color.White) }
        }
        ParchCard {
            val shown = if (query.isBlank()) list else list.filter { it.contains(query, ignoreCase = true) }
            if (shown.isEmpty()) Text("Страницы пусты. Знаменательный день уже ждёт вас.", color = C.Ink.copy(alpha = 0.6f), fontSize = 14.sp)
            shown.reversed().forEach { m ->
                Text("✦  $m", color = C.Ink, fontSize = 14.sp, modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}

@Composable
fun PatronusSection() {
    val collected = patronusSet(LocalContext.current)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ParchCard {
            Text("Коллекция патронусов", color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("Появляются как награда за выполненные дела.", color = C.Ink.copy(alpha = 0.7f), fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            if (collected.isEmpty()) {
                Text("Пока ни одного. Всё впереди — выполняйте дела, и свет появится.", color = C.Ink.copy(alpha = 0.6f), fontSize = 13.sp)
            } else {
                Rewards.patronuses.filter { collected.contains(it.name) }.forEach { p ->
                    Text("✨ ${p.name}", color = C.GoldDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(p.fact, color = C.Ink.copy(alpha = 0.85f), fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
                }
            }
        }
    }
}

@Composable
fun AchievementSection(ctx: Context) {
    ParchCard {
        Text("Достижения", color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Rewards.achievements.forEach { a ->
            val have = when (a.id) {
                "streak3", "streak7" -> Store.streak(ctx)
                else -> Store.counter(ctx, when (a.id) {
                    "first", "ten", "fifty" -> "done"
                    "pensieve10" -> "pensieve"
                    "snitch5" -> "snitch_done"
                    "patronus1", "patronus5" -> "patronus_get"
                    else -> "room"
                })
            }
            val got = have >= a.need
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (got) "🏆" else "☆", fontSize = 18.sp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.title, color = if (got) C.GoldDark else C.Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(a.desc, color = C.Ink.copy(alpha = 0.7f), fontSize = 12.sp)
                }
                Text("$have/${a.need}", color = C.Ink.copy(alpha = 0.6f), fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun RitualSection(ctx: Context) {
    var list by remember { mutableStateOf(Store.rituals(ctx)) }
    var enabled by remember { mutableStateOf(Store.ritualEnabled(ctx)) }
    var text by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ParchCard {
            Text("Ритуалы и напоминания", color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("Мягкие напоминания без давления: вода, капа, привычки. Одно уведомление в день по самому раннему времени.", color = C.Ink.copy(alpha = 0.7f), fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Включить напоминания", color = C.Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(checked = enabled, onCheckedChange = {
                    enabled = it
                    Store.setRitualEnabled(ctx, it)
                    Rituals.scheduleDaily(ctx)
                })
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    label = { Text("Ритуал") }, modifier = Modifier.weight(2f), singleLine = true
                )
                OutlinedTextField(
                    value = time, onValueChange = { time = it },
                    label = { Text("ЧЧ:ММ") }, modifier = Modifier.weight(1f), singleLine = true
                )
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    if (text.isNotBlank()) {
                        val t = if (time.matches(Regex("\\d{1,2}:\\d{2}"))) time else "20:00"
                        val l = Store.rituals(ctx).toMutableList()
                        l.add(text.trim() + "|" + t)
                        Store.saveRituals(ctx, l)
                        list = Store.rituals(ctx)
                        text = ""; time = ""
                        Rituals.scheduleDaily(ctx)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = C.Emerald)
            ) { Text("Добавить ритуал", color = Color.White) }
            Spacer(Modifier.height(6.dp))
            list.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("• ${r.split("|").getOrNull(0) ?: r}  (${r.split("|").getOrNull(1) ?: ""})", color = C.Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("✕", color = C.GoldDark, fontSize = 16.sp, modifier = Modifier
                        .clickable {
                            val l = Store.rituals(ctx).toMutableList()
                            l.remove(r)
                            Store.saveRituals(ctx, l)
                            list = Store.rituals(ctx)
                            Rituals.scheduleDaily(ctx)
                        }
                        .padding(6.dp))
                }
            }
        }
    }
}

@Composable
fun SettingsSection(ctx: Context) {
    var key by remember { mutableStateOf(Store.yandexKey(ctx)) }
    val bgNames = listOf("Авто (по сезону)", "Осень", "Зима", "Весна", "Лето")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ParchCard {
            Text("Сезонные обои", color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                bgNames.forEachIndexed { i, n ->
                    val sel = Store.bgOverride(ctx) == i
                    Text(
                        n, fontSize = 11.sp,
                        color = if (sel) Color.White else C.Ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) C.Emerald else C.Gold.copy(alpha = 0.25f))
                            .clickable { Store.setBgOverride(ctx, i) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }
        ParchCard {
            Text("Яндекс ИИ (необязательно)", color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                "Формат: folderId|ApiKey — без пробелов. Без ключа Омут работает полностью офлайн.",
                color = C.Ink.copy(alpha = 0.7f), fontSize = 12.sp
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = key, onValueChange = { key = it },
                label = { Text("folderId|ApiKey") }, modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { Store.setYandexKey(ctx, key.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = C.Emerald)
            ) { Text("Сохранить ключ", color = Color.White) }
        }
        ParchCard {
            Text("Серия дней", color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("Вы выполняли хотя бы одно дело ${Store.streak(ctx)} дней подряд. Это не обязанность, а просто приятная заметка на полях.", color = C.Ink.copy(alpha = 0.75f), fontSize = 13.sp)
        }
    }
}

// ---------- SNITCH OVERLAY ----------

@Composable
fun FlyingSnitch(flying: Boolean, calm: Boolean, folded: Boolean) {
    val t = rememberInfiniteTransition(label = "snitch")
    val amp = if (flying) 32f else 5f
    val flap by t.animateFloat(-amp, amp, infiniteRepeatable(tween(if (flying) 160 else 900, easing = LinearEasing), RepeatMode.Reverse), label = "flap")
    val bob by t.animateFloat(if (flying) -7f else -2f, if (flying) 7f else 2f, infiniteRepeatable(tween(if (flying) 750 else 1900), RepeatMode.Reverse), label = "bob")
    val shine by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "shine")
    Canvas(Modifier.size(240.dp)) {
        val w = size.width; val h = size.height
        val cx = w / 2; val cy = h / 2 + bob
        val r = w * 0.17f
        if (!folded) {
            listOf(-1f, 1f).forEach { side ->
                val ang = flap * side
                rotate(ang, pivot = Offset(cx, cy)) {
                    val path = Path()
                    path.moveTo(cx, cy)
                    path.cubicTo(
                        cx + side * w * 0.10f, cy - w * 0.16f,
                        cx + side * w * 0.32f, cy - w * 0.34f,
                        cx + side * w * 0.46f, cy - w * 0.08f
                    )
                    path.cubicTo(
                        cx + side * w * 0.30f, cy - w * 0.05f,
                        cx + side * w * 0.13f, cy, cx, cy
                    )
                    drawPath(path, Color(0xFFE8E4D8).copy(alpha = 0.55f + shine * 0.4f))
                    drawPath(path, C.Gold, style = Stroke(width = 2.dp.toPx()))
                }
            }
        }
        drawCircle(C.Gold, radius = r, center = Offset(cx, cy))
        drawCircle(Color(0xFFB8892E), radius = r, center = Offset(cx, cy), style = Stroke(width = 3.dp.toPx()))
        drawCircle(C.GoldLight.copy(alpha = shine * 0.8f), radius = r * 0.5f, center = Offset(cx - r * 0.28f, cy - r * 0.28f))
        if (folded) {
            drawLine(C.GoldDark, Offset(cx - r * 0.9f, cy), Offset(cx - r * 0.4f, cy), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            drawLine(C.GoldDark, Offset(cx + r * 0.4f, cy), Offset(cx + r * 0.9f, cy), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

@Composable
fun SnitchOverlay(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var state by remember { mutableIntStateOf(if (Snitch.isRunning(ctx)) 1 else if (Snitch.isPaused(ctx)) 2 else 0) }
    var rem by remember { mutableLongStateOf(Snitch.remaining(ctx)) }
    var custom by remember { mutableStateOf("") }
    var finished by remember { mutableStateOf(false) }
    var showReward by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        while (state == 1) {
            rem = Snitch.remaining(ctx)
            if (rem <= 0L) {
                finished = true
                Snitch.reset(ctx)
                Store.bumpCounter(ctx, "snitch_done")
                state = 0
                if (Random.nextInt(100) < 50) showReward = true
            }
            delay(500)
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color(0xF00B1420)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text("Золотой снитч", color = C.Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("✕", color = C.Muted, fontSize = 20.sp, modifier = Modifier.clickable { onClose() }.padding(8.dp))
            }
            val running = state == 1
            val paused = state == 2
            FlyingSnitch(flying = running, calm = paused, folded = finished)
            if (!finished) {
                Text(fmtRem(if (running || paused) rem else Snitch.duration(ctx)), color = C.GoldLight, fontSize = 46.sp, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        running -> "Снитч порхает — летите своим курсом"
                        paused -> "Снитч отдыхает вместе с вами"
                        else -> "Выберите, сколько он будет порхать"
                    },
                    color = C.Muted, fontSize = 13.sp
                )
            } else {
                Text("Крылышки сложены.", color = C.Gold, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Время вышло. Дальше — только ваше решение.", color = C.Muted, fontSize = 14.sp)
            }
            if (!running && !paused) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScrollCompat()) {
                    listOf(5, 10, 15, 20, 25, 30, 45, 60).forEach { mins ->
                        Button(
                            onClick = { Snitch.start(ctx, mins); finished = false; state = 1 },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (Snitch.duration(ctx) == mins * 60000L && !finished) C.Gold else C.DeepBlue
                            )
                        ) { Text("$min", color = C.GoldLight, fontSize = 14.sp) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = custom, onValueChange = { custom = it },
                        label = { Text("Своё, мин") },
                        modifier = Modifier.width(140.dp), singleLine = true
                    )
                    Button(
                        onClick = {
                            val n = custom.trim().toIntOrNull()
                            if (n != null && n in 1..600) {
                                Snitch.start(ctx, n); finished = false; state = 1; custom = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = C.Emerald)
                    ) { Text("Полетели", color = Color.White) }
                }
            }
            if (running) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { Snitch.pause(ctx); state = 2 }, colors = ButtonDefaults.buttonColors(containerColor = C.Amber)) { Text("Пауза", color = C.Ink) }
                    OutlinedButton(onClick = { Snitch.reset(ctx); state = 0; finished = false }) { Text("Сброс", color = C.GoldLight) }
                }
            }
            if (paused) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { Snitch.resume(ctx); state = 1 }, colors = ButtonDefaults.buttonColors(containerColor = C.Emerald)) { Text("Продолжить", color = Color.White) }
                    OutlinedButton(onClick = { Snitch.reset(ctx); state = 0; finished = false }) { Text("Сброс", color = C.GoldLight) }
                }
            }
            if (finished) {
                Button(
                    onClick = { finished = false; state = 0 },
                    colors = ButtonDefaults.buttonColors(containerColor = C.Gold)
                ) { Text("Новый полёт", color = C.Ink) }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
    if (showReward) RewardDialog(onClose = { showReward = false })
}

// ---------- ROOM OF REQUIREMENT ----------

@Composable
fun RoomOverlay(onClose: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { Store.bumpCounter(ctx, "room") }
    val t = rememberInfiniteTransition(label = "breath")
    val scale by t.animateFloat(0.62f, 1.0f, infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "scale")
    val quoteOfDay = Rewards.quotes[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % Rewards.quotes.size]
    val actions = listOf(
        "Полежать с закрытыми глазами",
        "Послушать спокойную музыку",
        "Медленное дыхание: вдох на 4, выдох на 6",
        "Завернуться в плед",
        "Выпить стакан воды",
        "Пять минут тишины без дел",
        "Посмотреть в окно на небо"
    )
    var checked by remember { mutableStateOf(setOf<Int>()) }
    Box(
        Modifier.fillMaxSize().background(Color(0xF014221B)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text("Выручай-комната", color = C.Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("✕", color = C.Muted, fontSize = 20.sp, modifier = Modifier.clickable { onClose() }.padding(8.dp))
            }
            Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(200.dp)) {
                    drawCircle(C.Emerald.copy(alpha = 0.5f), radius = size.minDimension / 2f * scale)
                    drawCircle(C.Gold.copy(alpha = 0.8f), radius = size.minDimension / 2f * scale, style = Stroke(width = 2.dp.toPx()))
                }
                Text(if (scale < 0.82f) "Выдох…" else "Вдох…", color = C.GoldLight, fontSize = 18.sp)
            }
            ParchCard {
                Text("Что помогает при перегрузе", color = C.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Ничего из этого не является обязательным. Просто варианты, когда сил мало.", color = C.Ink.copy(alpha = 0.65f), fontSize = 12.sp)
                actions.forEachIndexed { i, a ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        MagicCheck(done = checked.contains(i), onClick = {
                            checked = if (checked.contains(i)) checked - i else checked + i
                        })
                        Spacer(Modifier.width(10.dp))
                        Text(a, color = C.Ink, fontSize = 14.sp)
                    }
                }
            }
            ParchCard {
                Text("Цитата дня", color = C.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("«${quoteOfDay.en}»", color = C.Ink, fontSize = 14.sp)
                Text("«${quoteOfDay.ru}»", color = C.Ink.copy(alpha = 0.85f), fontSize = 13.sp)
                Text("— ${quoteOfDay.by}", color = C.GoldDark, fontSize = 11.sp)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
