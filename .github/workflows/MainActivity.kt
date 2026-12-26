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
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.draw.rotate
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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------- Палитра «Ночной замок» ----------
object C {
    val Gold = Color(0xFFD4A94E)
    val GoldLight = Color(0xFFF3E3B3)
    val GoldDark = Color(0xFFC9A75C)
    val Glass = Color(0xF716233A.toInt())
    val Paper = Color(0xFFEDE6D6)
    val DeepBlue = Color(0xFF0B1526)
    val Silver = Color(0xFFB9C2D0)
    val Emerald = Color(0xFF2E6B4F)
    val Bordeaux = Color(0xFF6E1B26)
    val Amber = Color(0xFFD9A441)
    val Crimson = Color(0xFFC0392B)
    val Muted = Color(0xFF9AA7BC)
    val Parchment get() = Glass
    val Ink get() = Paper
    val NightGreen get() = DeepBlue
}

val TitleFont: FontFamily = /*PM_FONT*/ FontFamily.Serif

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Snitch.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        val startTab = intent.getIntExtra("tab", 0).coerceIn(0, 3)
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

// ---------- правила дат ----------
// Слова-указатели дат, по которым режем мысль на куски.
val DateWords = Regex(
    "(?i)(сегодня|завтра|послезавтра|в\\s+понедельник|во\\s+вторник|в\\s+среду|в\\s+четверг|в\\s+пятницу|в\\s+субботу|в\\s+воскресенье)"
)

// Сколько дней прибавить к сегодня: 0 — сегодня, 1 — завтра, 2 — послезавтра,
// а для дня недели — ближайший будущий (если сегодня тот же день — этот день).
fun dateOffsetFrom(low: String): Int {
    if (low.contains("послезавтра")) return 2
    if (low.contains("завтра")) return 1
    val todayDow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) // вс=1 ... сб=7
    val targets = listOf(
        "понедельник" to 2,
        "вторник" to 3,
        "сред" to 4,
        "четверг" to 5,
        "пятниц" to 6,
        "суббот" to 7,
        "воскресень" to 1
    )
    for ((w, t) in targets) {
        if (low.contains(w)) return (t - todayDow + 7) % 7
    }
    return -1 // указателя даты нет
}

fun applyReport(c: Context, rp: Parser.Parsed) {
    val today = Store.today()
    val ts = Store.tasks(c).toMutableList()
    for ((text, date) in rp.tasks) {
        // Страховка: пустая или кривая дата от нейросети — считаем делом на сегодня.
        val d = if (Regex("\\d{4}-\\d{2}-\\d{2}").matches(date)) date else today
        // Дедупликация: одно и то же дело на ту же дату не пишем второй раз.
        if (ts.none { it.text == text && it.date == d })
            ts.add(Task(Store.nextId(), text, d, "", false, false, ""))
    }
    Store.saveTasks(c, ts)
    val ps = Store.purchases(c).toMutableList()
    for (n in rp.purchases) ps.add(Store.nextId() to (n to false))
    Store.savePurchases(c, ps)
    val ns = Store.notes(c).toMutableList()
    ns.addAll(rp.notes)
    // Страховка: нераспознанное не исчезает в никуда — падает в заметки.
    if (rp.unknown.isNotEmpty()) ns.addAll(rp.unknown)
    Store.saveNotes(c, ns)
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
    var showDementor by rememberSaveable { mutableStateOf(false) }
    var showPatronus by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var settingsTick by remember { mutableIntStateOf(0) }

    BackHandler(enabled = showSnitch || showRoom || showDementor || showPatronus || showSettings || tab != 0) {
        when {
            showSnitch -> showSnitch = false
            showRoom -> showRoom = false
            showDementor -> showDementor = false
            showPatronus -> showPatronus = false
            showSettings -> { showSettings = false; settingsTick++ }
            tab != 0 -> tab = 0
        }
    }

    Box(Modifier.fillMaxSize().background(C.DeepBlue)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> TodayScreen(
                        onSnitch = { showSnitch = true },
                        onRoom = { showRoom = true },
                        onDementor = { showDementor = true },
                        onPatronus = { showPatronus = true },
                        onSettings = { showSettings = true },
                        goTo = { tab = it },
                        settingsTick = settingsTick
                    )
                    1 -> TasksScreen()
                    2 -> PensieveScreen()
                    else -> HogsmeadeScreen()
                }
            }
            BottomNav(tab) { tab = it }
        }
    }
    if (showSnitch) SnitchOverlay(onClose = { showSnitch = false })
    if (showRoom) RoomOverlay(onClose = { showRoom = false })
    if (showDementor) {
        val rootCtx = androidx.compose.ui.platform.LocalContext.current
        DementorOverlay(
            onClose = { showDementor = false },
            onWin = { Store.bumpCounter(rootCtx, "dementor_win") }
        )
    }
    if (showPatronus) PatronusOverlay(onClose = { showPatronus = false })
    if (showSettings) SettingsOverlay(onClose = { showSettings = false; settingsTick++ })
}

@Composable
fun BottomNav(tab: Int, onChange: (Int) -> Unit) {
    val items = listOf(
        "Сегодня" to "🕯", "Задачи" to "📜", "Омут" to "🌊", "Хогсмид" to "🧺"
    )
    Surface(color = Color(0xFF0A1220)) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().heightIn(min = 66.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { i, it ->
                val sel = tab == i
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable { onChange(i) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(it.second, fontSize = 19.sp, color = if (sel) C.Gold else C.Muted)
                    Text(
                        it.first, fontSize = 11.sp, fontFamily = TitleFont,
                        color = if (sel) C.GoldLight else C.Muted
                    )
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
            .clip(RoundedCornerShape(18.dp))
            .background(C.Glass)
            .border(1.dp, C.Gold.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
    ) {
        Column(Modifier.padding(14.dp), content = content)
    }
}

@Composable
fun GoldHeading(text: String, subtitle: String? = null) {
    Text(text, color = C.Gold, fontSize = 24.sp, fontFamily = TitleFont, fontWeight = FontWeight.SemiBold)
    if (subtitle != null) Text(subtitle, color = C.Muted, fontSize = 12.sp, fontFamily = TitleFont)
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
                    listOf(Color(0xB30B1526), Color(0x660B1526), Color(0xF20B1526))
                )
            )
        )
    } else {
        Box(Modifier.fillMaxSize().background(C.DeepBlue))
    }
}

@Composable
fun MagicCheck(done: Boolean, onClick: () -> Unit, sizeDp: Int = 22) {
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(done) {
        if (done) {
            pulse.snapTo(1.3f)
            pulse.animateTo(1f, tween(350, easing = FastOutSlowInEasing))
        }
    }
    Box(
        Modifier
            .size(sizeDp.dp)
            .scale(pulse.value)
            .clip(CircleShape)
            .background(if (done) C.Gold.copy(alpha = 0.22f) else Color.Transparent)
            .border(1.5.dp, C.Gold.copy(alpha = if (done) 0.9f else 0.6f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (done) {
            Canvas(Modifier.size((sizeDp * 0.55).dp)) {
                val w = size.width; val h = size.height
                drawLine(C.GoldLight, Offset(w * 0.15f, h * 0.55f), Offset(w * 0.42f, h * 0.85f), strokeWidth = w * 0.14f, cap = StrokeCap.Round)
                drawLine(C.GoldLight, Offset(w * 0.42f, h * 0.85f), Offset(w * 0.88f, h * 0.18f), strokeWidth = w * 0.14f, cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
fun TaskTitle(full: String, size: Int = 15) {
    val m = Regex("^(.*?)\\s*\\((.*)\\)\\s*$").find(full)
    if (m != null) {
        Column {
            Text(m.groupValues[1], color = C.Paper, fontSize = size.sp, fontFamily = TitleFont)
            Text(
                "(${m.groupValues[2]})",
                color = C.Silver, fontSize = (size - 4).sp,
                fontFamily = TitleFont, fontStyle = FontStyle.Italic, lineHeight = (size - 3).sp
            )
        }
    } else {
        Text(full, color = C.Paper, fontSize = size.sp, fontFamily = TitleFont)
    }
}

@Composable
fun Chip(text: String, sel: Boolean, tint: Color = C.Gold, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 12.sp, fontFamily = TitleFont,
        color = if (sel) C.DeepBlue else C.GoldLight,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (sel) tint else Color.Transparent)
            .border(1.dp, tint.copy(alpha = 0.7f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

// ---------- Чаша сил ----------

@Composable
fun ChaliceCompact(energy: Int, onSet: (Int) -> Unit) {
    val liquidTarget = when (energy) {
        0 -> Color(0xFF2E8B57)
        1 -> Color(0xFFD9A441)
        else -> Color(0xFFC0392B)
    }
    val liquid by animateColorAsState(liquidTarget, tween(900), label = "liquid")
    val glow = rememberInfiniteTransition(label = "gl").animateFloat(
        0.35f, 0.8f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "gl"
    ).value
    val ctx = LocalContext.current

    ParchCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val goldId = ctx.resources.getIdentifier("goblet_gold", "drawable", ctx.packageName)
            val greenId = ctx.resources.getIdentifier("goblet_green", "drawable", ctx.packageName)
            val redId = ctx.resources.getIdentifier("goblet_red", "drawable", ctx.packageName)
            if (goldId != 0 && greenId != 0 && redId != 0) {
                val id = when (energy) { 0 -> greenId; 1 -> goldId; else -> redId }
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(1.dp, C.Gold.copy(alpha = 0.6f), CircleShape)
                ) {
                    Image(
                        painterResource(id), contentDescription = "Чаша сил",
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                    )
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(
                            liquid.copy(alpha = 0.22f * glow),
                            radius = size.minDimension / 2.4f,
                            center = Offset(size.width * 0.5f, size.height * 0.45f)
                        )
                    }
                }
            } else {
                MiniChalice(liquid, glow)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Чаша сил", color = C.Gold, fontSize = 16.sp, fontFamily = TitleFont)
                Text(
                    when (energy) {
                        0 -> "Зелье полное — обычный день"
                        1 -> "Зелье на половину — щадящий режим"
                        else -> "Зелье почти пусто — только необходимое"
                    },
                    color = C.Silver, fontSize = 12.sp, fontFamily = TitleFont
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Полная", "Щадяще", "Минимум").forEachIndexed { i, label ->
                        Chip(label, energy == i, tint = when (i) { 0 -> C.Emerald; 1 -> C.Amber; else -> C.Crimson }) { onSet(i) }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0x22222222))
        ) {
            val fill by animateFloatAsState(if (energy == 0) 1f else if (energy == 1) 0.5f else 0.18f, tween(900), label = "fill")
            Box(
                Modifier
                    .fillMaxWidth(fill)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Brush.horizontalGradient(listOf(liquid.copy(alpha = 0.5f), liquid)))
            )
        }
    }
}

@Composable
fun MiniChalice(liquid: Color, glow: Float) {
    Canvas(Modifier.size(56.dp)) {
        val w = size.width; val h = size.height
        val cx = w / 2
        val bowlW = w * 0.62f
        val bowlH = h * 0.42f
        drawCircle(liquid.copy(alpha = 0.18f * glow), radius = bowlW * 0.8f, center = Offset(cx, h * 0.3f))
        drawOval(liquid, topLeft = Offset(cx - bowlW / 2 + 3.dp.toPx(), h * 0.14f), size = Size(bowlW - 6.dp.toPx(), bowlH - 6.dp.toPx()))
        drawOval(C.Gold, topLeft = Offset(cx - bowlW / 2, h * 0.12f), size = Size(bowlW, bowlH), style = Stroke(width = 2.dp.toPx()))
        drawLine(C.Gold, Offset(cx, h * 0.52f), Offset(cx, h * 0.8f), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        drawOval(C.Gold, topLeft = Offset(cx - w * 0.2f, h * 0.8f), size = Size(w * 0.4f, h * 0.12f), style = Stroke(width = 2.dp.toPx()))
    }
}

// ---------- TODAY ----------

@Composable
fun TodayScreen(onSnitch: () -> Unit, onRoom: () -> Unit, onDementor: () -> Unit, onPatronus: () -> Unit, onSettings: () -> Unit, goTo: (Int) -> Unit, settingsTick: Int = 0) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { Store.carryOver(ctx) }
    var tasks by remember { mutableStateOf(Store.tasks(ctx).toMutableList()) }
    var refreshKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(refreshKey) { tasks = Store.tasks(ctx).toMutableList() }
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
    val dateStr = SimpleDateFormat("d MMMM yyyy", Locale("ru")).format(cal.time)
    val dowStr = SimpleDateFormat("EEEE", Locale("ru")).format(cal.time)

    Box(Modifier.fillMaxSize()) {
        key(settingsTick) { Wallpaper(ctx) }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("$greeting!", color = C.GoldLight, fontSize = 14.sp, fontFamily = TitleFont)
                    Text(
                        dateStr, color = C.Silver, fontSize = 19.sp,
                        fontFamily = TitleFont, fontWeight = FontWeight.Light, letterSpacing = 1.2.sp
                    )
                    Text(dowStr, color = C.Gold, fontSize = 13.sp, fontFamily = TitleFont, letterSpacing = 2.sp)
                }
                Text("⚙", color = C.Muted, fontSize = 20.sp, modifier = Modifier.clickable { onSettings() }.padding(8.dp))
            }

            ParchCard {
                Text("Дела дня", color = C.Gold, fontSize = 16.sp, fontFamily = TitleFont)
                Spacer(Modifier.height(8.dp))
                val today = Store.today()
                val todayTasks = tasks.filter { it.date == today && !it.done }
                if (todayTasks.isEmpty()) {
                    Text("На сегодня дел нет — значит, можно просто дышать.", color = C.Silver, fontSize = 14.sp, fontFamily = TitleFont)
                } else {
                    todayTasks.forEach { t ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MagicCheck(done = false, onClick = {
                                val list = Store.tasks(ctx).toMutableList()
                                val i = list.indexOfFirst { it.id == t.id }
                                if (i >= 0) {
                                    list[i] = t.copy(done = true)
                                    Store.saveTasks(ctx, list)
                                    tasks = list
                                    refreshKey++
                                    Store.bumpCounter(ctx, "done")
                                    Store.markDoneDay(ctx)
                                    if (Random.nextInt(100) < 35) showReward = true
                                }
                            })
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                TaskTitle(t.text, 15)
                                if (t.time.isNotEmpty()) Text(t.time, color = C.GoldDark, fontSize = 12.sp, fontFamily = TitleFont)
                            }
                            if (t.important) Text("★", color = C.Amber, fontSize = 14.sp)
                        }
                    }
                }
                TextButton(onClick = { goTo(1) }) {
                    Text("Все задачи и календарь →", color = C.GoldDark, fontSize = 13.sp, fontFamily = TitleFont)
                }
            }

            ChaliceCompact(energy) { energy = it; Store.setEnergy(ctx, it) }

            MimbulaCard(ctx)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallGate("🌊 Омут памяти", Modifier.weight(1f)) { goTo(2) }
                SmallGate("⚡ Снитч", Modifier.weight(1f), gold = true) { onSnitch() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallGate("🐉 Дыхание дракона", Modifier.weight(1f), tint = C.Bordeaux) { onRoom() }
                SmallGate("⚔ Битва с Дементором", Modifier.weight(1f), tint = Color(0xFF3A3350)) { onDementor() }
            }
            SmallGate("🦌 Экспекто Патронум", Modifier.fillMaxWidth(), tint = Color(0xFF16324F)) { onPatronus() }

            Spacer(Modifier.height(6.dp))
        }
    }
    if (showReward) RewardDialog(onClose = { showReward = false })
}

@Composable
fun SmallGate(text: String, modifier: Modifier = Modifier, gold: Boolean = false, tint: Color = C.Glass, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (gold) C.Gold else tint)
            .border(1.dp, C.Gold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, fontSize = 13.sp, fontFamily = TitleFont,
            color = if (gold) C.DeepBlue else C.GoldLight
        )
    }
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
        containerColor = C.Glass,
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Спасибо, магия!", color = C.Gold, fontFamily = TitleFont) } },
        title = { Text("Магическая награда", color = C.Gold, fontWeight = FontWeight.SemiBold, fontFamily = TitleFont) },
        text = {
            Surface(color = C.Glass.copy(alpha = 0.6f), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(12.dp)) {
                    when (kind) {
                        0 -> {
                            val q = remember { Rewards.randomQuote() }
                            Text("«${q.en}»", color = C.Paper, fontSize = 15.sp, fontFamily = TitleFont, fontStyle = FontStyle.Italic)
                            Spacer(Modifier.height(8.dp))
                            Text("«${q.ru}»", color = C.Paper.copy(alpha = 0.85f), fontSize = 14.sp, fontFamily = TitleFont)
                            Text("— ${q.by}", color = C.GoldDark, fontSize = 12.sp, fontFamily = TitleFont)
                        }
                        1, 3 -> {
                            Text("Новый патронус: ${pat?.name ?: "..."}", color = C.GoldLight, fontSize = 16.sp, fontFamily = TitleFont)
                            Spacer(Modifier.height(6.dp))
                            Text(pat?.fact ?: "", color = C.Paper.copy(alpha = 0.85f), fontSize = 14.sp, fontFamily = TitleFont)
                        }
                        else -> {
                            Text("Весточка:", color = C.GoldDark, fontSize = 12.sp, fontFamily = TitleFont)
                            Text(Rewards.randomWhisper(), color = C.Paper, fontSize = 15.sp, fontFamily = TitleFont)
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
    var newImportant by remember { mutableStateOf(false) }
    var repDaily by remember { mutableStateOf(false) }
    var repDays by remember { mutableStateOf(setOf<Int>()) }
    var showReward by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { tasks = Store.tasks(ctx) }

    fun save(list: List<Task>) { Store.saveTasks(ctx, list); tasks = list.toMutableList() }

    Column(
        Modifier.fillMaxSize().background(C.DeepBlue).verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Задачи", color = C.Gold, fontSize = 24.sp, fontFamily = TitleFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = { calMode = !calMode }) { Text(if (calMode) "Список" else "Календарь", color = C.GoldLight, fontFamily = TitleFont) }
        }

        ParchCard {
            Text("Новое дело", color = C.Gold, fontSize = 16.sp, fontFamily = TitleFont)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = newText, onValueChange = { newText = it },
                label = { Text("Что сделать?", color = C.Muted) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = C.Paper, unfocusedTextColor = C.Paper,
                    focusedBorderColor = C.Gold, unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                )
            )
            Spacer(Modifier.height(6.dp))
            // Дата выбирается пальцем через календарь Android — никаких «ГГГГ-ММ-ДД» руками.
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, C.Gold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .clickable {
                            val c0 = Calendar.getInstance()
                            android.app.DatePickerDialog(
                                ctx,
                                { _, y, m, d ->
                                    newDate = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)
                                },
                                c0.get(Calendar.YEAR), c0.get(Calendar.MONTH), c0.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Text(
                        if (newDate.isEmpty()) "Выбрать дату" else newDate,
                        color = if (newDate.isEmpty()) C.Muted else C.Paper,
                        fontSize = 14.sp, fontFamily = TitleFont
                    )
                }
                OutlinedTextField(
                    value = newTime, onValueChange = { newTime = it },
                    label = { Text("ЧЧ:ММ", color = C.Muted) }, modifier = Modifier.weight(1f), singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = C.Paper, unfocusedTextColor = C.Paper,
                        focusedBorderColor = C.Gold, unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                    )
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(if (newImportant) "★ Важно" else "☆ Важно", newImportant, tint = C.Amber) { newImportant = !newImportant }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { repDaily = !repDaily; if (repDaily) repDays = setOf() }) {
                    Text(if (repDaily) "🔁 Каждый день" else "Повтор", color = C.GoldDark, fontFamily = TitleFont)
                }
            }
            if (!repDaily) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEachIndexed { idx, d ->
                        val day = idx + 1
                        val sel = repDays.contains(day)
                        Text(
                            d,
                            fontSize = 12.sp, fontFamily = TitleFont,
                            color = if (sel) C.DeepBlue else C.GoldLight,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) C.Gold else Color.Transparent)
                                .border(1.dp, C.Gold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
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
                        list.add(Task(Store.nextId(), newText.trim(), date, time, false, newImportant, rep))
                        save(list)
                        newText = ""; newDate = ""; newTime = ""; newImportant = false; repDaily = false; repDays = setOf()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = C.Emerald)
            ) { Text("Добавить", color = Color.White, fontFamily = TitleFont) }
        }

        if (calMode) {
            ParchCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { monthOffset -= 1 }) { Text("←", color = C.Gold) }
                    val mc = Calendar.getInstance(); mc.add(Calendar.MONTH, monthOffset)
                    Text(SimpleDateFormat("LLLL yyyy", Locale("ru")).format(mc.time), color = C.Paper, fontSize = 15.sp, fontFamily = TitleFont, modifier = Modifier.weight(1f))
                    TextButton(onClick = { monthOffset += 1 }) { Text("→", color = C.Gold) }
                }
                MonthView(tasks, monthOffset, selectedDay) { selectedDay = it }
                selectedDay?.let { day ->
                    Spacer(Modifier.height(8.dp))
                    Text("Дела на $day", color = C.Gold, fontSize = 15.sp, fontFamily = TitleFont)
                    val dayTasks = tasks.filter { it.date == day && !it.done }
                    if (dayTasks.isEmpty()) Text("Пусто и спокойно.", color = C.Silver, fontSize = 13.sp, fontFamily = TitleFont)
                    dayTasks.forEach { t ->
                        Row(Modifier.padding(vertical = 2.dp)) {
                            Text("•  ", color = C.GoldDark, fontSize = 14.sp)
                            TaskTitle(t.text, 14)
                        }
                    }
                }
            }
        }

        val today = Store.today()
        val overdue = tasks.filter { it.date < today && !it.done && it.repeat.isEmpty() }
        if (overdue.isNotEmpty()) {
            ParchCard {
                Text("Отстало от графика", color = C.Gold, fontSize = 16.sp, fontFamily = TitleFont)
                Text("Бывает у каждого волшебника. Можно перенести на сегодня — одним нажатием.", color = C.Silver, fontSize = 12.sp, fontFamily = TitleFont)
                overdue.forEach { t ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TaskTitle(t.text, 14)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = {
                            val list = Store.tasks(ctx).toMutableList()
                            val i = list.indexOfFirst { it.id == t.id }
                            if (i >= 0) { list[i] = t.copy(date = today); save(list) }
                        }) { Text("→ сегодня", color = C.GoldDark, fontFamily = TitleFont) }
                    }
                }
            }
        }

        ParchCard {
            Text("Сегодня", color = C.Gold, fontSize = 16.sp, fontFamily = TitleFont)
            val tt = tasks.filter { it.date == today && !it.done }
            if (tt.isEmpty()) Text("Чистый пергамент.", color = C.Silver, fontSize = 13.sp, fontFamily = TitleFont)
            tt.forEach { t ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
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
                        TaskTitle(t.text, 15)
                        if (t.time.isNotEmpty() || t.repeat.isNotEmpty()) {
                            Text(
                                (if (t.time.isNotEmpty()) t.time + "  " else "") +
                                        (if (t.repeat == "daily") "🔁 каждый день" else if (t.repeat.startsWith("week:")) "🔁 по дням недели" else ""),
                                color = C.Silver, fontSize = 11.sp, fontFamily = TitleFont
                            )
                        }
                    }
                    // Перенести дело на завтра одним тапом.
                    Text("→ завтра", color = C.GoldDark, fontSize = 12.sp, fontFamily = TitleFont,
                        modifier = Modifier.clickable {
                            val list = Store.tasks(ctx).toMutableList()
                            val i = list.indexOfFirst { it.id == t.id }
                            if (i >= 0) { list[i] = t.copy(date = Store.addDays(Store.today(), 1)); save(list) }
                        }.padding(4.dp))
                    if (t.important) Text("★", color = C.Amber, fontSize = 14.sp)
                    Text("✕", color = C.GoldDark, fontSize = 15.sp, modifier = Modifier
                        .clickable { save(Store.tasks(ctx).filter { it.id != t.id }) }
                        .padding(6.dp))
                }
            }
        }

        val future = tasks.filter { it.date > today && !it.done }.sortedBy { it.date }
        if (future.isNotEmpty()) {
            ParchCard {
                Text("Будущее", color = C.Gold, fontSize = 16.sp, fontFamily = TitleFont)
                future.forEach { t ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            TaskTitle(t.text, 14)
                            Text(t.date + if (t.time.isNotEmpty()) " ${t.time}" else "", color = C.Silver, fontSize = 11.sp, fontFamily = TitleFont)
                        }
                        Text("✕", color = C.GoldDark, fontSize = 15.sp, modifier = Modifier
                            .clickable { save(Store.tasks(ctx).filter { it.id != t.id }) }
                            .padding(6.dp))
                    }
                }
            }
        }

        val done = tasks.filter { it.done }.sortedByDescending { it.date }
        if (done.isNotEmpty()) {
            ParchCard {
                Text("Завершённые", color = C.Muted, fontSize = 15.sp, fontFamily = TitleFont)
                done.take(15).forEach { t ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        MagicCheck(done = true, onClick = {
                            save(Store.tasks(ctx).map { if (it.id == t.id) it.copy(done = false) else it })
                        })
                        Spacer(Modifier.width(10.dp))
                        TaskTitle(t.text, 13)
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
                Text(it, fontSize = 11.sp, color = C.Muted, fontFamily = TitleFont, modifier = Modifier.weight(1f))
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
                                fontFamily = TitleFont,
                                color = if (sel) C.Gold else if (has) C.GoldLight else Color(0xFF7C8AA0),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (has) C.Gold.copy(alpha = 0.18f) else Color.Transparent)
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
    var listTick by remember { mutableIntStateOf(0) }
    val notes = remember(listTick) { Store.notes(ctx) }
    val memories = remember(listTick) { Store.memories(ctx) }
    val aiOn = remember(listTick) { Store.yandexKey(ctx).isNotBlank() }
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
            Text("Омут памяти", color = C.Gold, fontSize = 26.sp, fontFamily = TitleFont, fontWeight = FontWeight.SemiBold)
            val pid = ctx.resources.getIdentifier("pensive_art", "drawable", ctx.packageName)
            if (pid != 0) {
                PensiveImage(pid)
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
                modifier = Modifier.size(76.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = C.Gold)
            ) { Text("🎙", fontSize = 26.sp, color = C.DeepBlue) }
            Text("Надиктовать", color = C.Silver, fontSize = 12.sp, fontFamily = TitleFont, letterSpacing = 1.sp)

            OutlinedTextField(
                value = input, onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Мысль…", color = C.Muted) },
                minLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = C.Paper,
                    unfocusedTextColor = C.Paper,
                    focusedBorderColor = C.Gold,
                    unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                )
            )
            Button(
                onClick = {
                    if (input.isNotBlank()) {
                        busy = true
                        val raw = input
                        scope.launch(Dispatchers.IO) {
                            // Даты решает приложение, а не нейросеть: мысль режем на куски
                            // по словам-указателям — «сегодня», «завтра», «послезавтра», «в пятницу» и т.д.
                            // У каждого куска своя дата. Нейросеть только формулирует.
                            val segs = raw.split('\n').flatMap { line ->
                                line.split(Regex("(?=(?i)(?:$DateWords))"))
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                            }
                            val today = Store.today()
                            val mTasks = mutableListOf<Pair<String, String>>()
                            val mPurchases = mutableListOf<String>()
                            val mNotes = mutableListOf<String>()
                            val mMemories = mutableListOf<String>()
                            val mUnknown = mutableListOf<String>()
                            for (seg in segs) {
                                val low = seg.lowercase(Locale("ru"))
                                val off = dateOffsetFrom(low)
                                // Вычищаем слова дат, чтобы они не липли к тексту дела.
                                val clean = seg.replace(DateWords, " ")
                                    .replace(Regex("\\s{2,}"), " ")
                                    .trim(' ', ',', '.', '-', '–')
                                if (clean.isBlank()) continue // кусок был только словом даты
                                val r = Ai.process(ctx, clean)
                                if (r.tasks.isEmpty() && r.purchases.isEmpty() && r.notes.isEmpty() &&
                                    r.memories.isEmpty() && r.unknown.isEmpty()
                                ) {
                                    mUnknown.add(seg) // не разобралось — не теряем
                                } else {
                                    for ((t, d) in r.tasks) {
                                        val d2 = if (off >= 0) Store.addDays(today, off)
                                        else if (Regex("\\d{4}-\\d{2}-\\d{2}").matches(d)) d else today
                                        mTasks.add(Parser.capFirst(t) to d2)
                                    }
                                    mPurchases.addAll(r.purchases)
                                    mNotes.addAll(r.notes + r.unknown)
                                    mMemories.addAll(r.memories)
                                }
                            }
                            val merged = Parser.Parsed(
                                tasks = mTasks,
                                purchases = mPurchases,
                                notes = mNotes,
                                memories = mMemories,
                                dates = emptyList(),
                                unknown = mUnknown
                            )
                            withContext(Dispatchers.Main) {
                                report = merged
                                busy = false
                                input = ""
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = C.Emerald),
                enabled = !busy
            ) { Text("Отпустить в чашу", color = Color.White, fontFamily = TitleFont) }
            if (busy) CircularProgressIndicator(color = C.Gold)
            Text(
                if (aiOn) "Разносит Яндекс ИИ" else "Работает Книга заклинаний (офлайн)",
                color = if (aiOn) C.Emerald else C.Muted, fontSize = 11.sp, fontFamily = TitleFont
            )

            if (memories.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text("Мысли без дел", color = C.GoldDark, fontSize = 14.sp, fontFamily = TitleFont)
                memories.reversed().take(10).forEach { m ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("✦  $m", color = C.Silver, fontSize = 13.sp, fontFamily = TitleFont, modifier = Modifier.weight(1f).padding(vertical = 2.dp))
                        Text("✕", color = C.GoldDark, fontSize = 15.sp, modifier = Modifier
                            .clickable {
                                Store.saveMemories(ctx, Store.memories(ctx).filter { it != m })
                                listTick++
                            }
                            .padding(6.dp))
                    }
                }
            }

            if (notes.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text("Заметки", color = C.GoldDark, fontSize = 14.sp, fontFamily = TitleFont)
                notes.reversed().take(10).forEach { n ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("✎  $n", color = C.Silver, fontSize = 13.sp, fontFamily = TitleFont, modifier = Modifier.weight(1f).padding(vertical = 2.dp))
                        Text("✕", color = C.GoldDark, fontSize = 15.sp, modifier = Modifier
                            .clickable {
                                Store.saveNotes(ctx, Store.notes(ctx).filter { it != n })
                                listTick++
                            }
                            .padding(6.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        report?.let { rp ->
            // Редактируемый отчёт: ✎ переписать строку, ✕ убрать, внизу — добавить своё.
            var eTasks by remember(rp) { mutableStateOf(rp.tasks.toMutableList()) }
            var ePurchases by remember(rp) { mutableStateOf(rp.purchases.toMutableList()) }
            var eNotes by remember(rp) { mutableStateOf((rp.notes + rp.unknown).toMutableList()) }
            var eMemories by remember(rp) { mutableStateOf(rp.memories.toMutableList()) }
            var editKey by remember(rp) { mutableStateOf("") }
            var editText by remember(rp) { mutableStateOf("") }
            var addCat by remember(rp) { mutableIntStateOf(0) }
            var addText by remember(rp) { mutableStateOf("") }
            var savedMsg by remember(rp) { mutableStateOf("") }

            @Composable
            fun EditRow(id: String, text: String, fs: Int, pretty: Boolean, onSet: (String) -> Unit, onDel: () -> Unit) {
                if (editKey == id) {
                    OutlinedTextField(
                        value = editText, onValueChange = { editText = it },
                        modifier = Modifier.fillMaxWidth(), minLines = 1,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = C.GoldLight, unfocusedTextColor = C.GoldLight,
                            focusedBorderColor = C.Gold, unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Готово",
                            color = C.DeepBlue, fontSize = 12.sp, fontFamily = TitleFont,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(C.Gold)
                                .clickable {
                                    if (editText.isNotBlank()) onSet(editText.trim())
                                    editKey = ""
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                        Text(
                            "Убрать",
                            color = C.GoldLight, fontSize = 12.sp, fontFamily = TitleFont,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .border(1.dp, C.Gold.copy(alpha = 0.4f), RoundedCornerShape(50))
                                .clickable { onDel(); editKey = "" }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                        Text(
                            "Отмена",
                            color = C.Muted, fontSize = 12.sp, fontFamily = TitleFont,
                            modifier = Modifier.clickable { editKey = "" }.padding(horizontal = 6.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("•  ", color = C.GoldDark, fontSize = fs.sp)
                        Box(Modifier.weight(1f)) {
                            if (pretty) TaskTitle(text, fs)
                            else Text(text, color = C.Paper, fontSize = fs.sp, fontFamily = TitleFont)
                        }
                        Text("✎", color = C.GoldDark, fontSize = fs.sp,
                            modifier = Modifier.clickable { editKey = id; editText = text }.padding(4.dp))
                        Text("✕", color = C.GoldDark, fontSize = fs.sp,
                            modifier = Modifier.clickable(onClick = onDel).padding(4.dp))
                    }
                }
            }

            Box(
                Modifier.fillMaxSize().background(Color(0xD90B1526)),
                contentAlignment = Alignment.Center
            ) {
                Surface(color = C.Glass, shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, C.Gold.copy(alpha = 0.4f))) {
                    Column(
                        Modifier.padding(16.dp).heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Отчёт Омута", color = C.Gold, fontSize = 18.sp, fontFamily = TitleFont, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Можно поправить: ✎ — переписать строку, ✕ — убрать. Внизу — добавить своё в нужную категорию.",
                            color = C.Muted, fontSize = 11.sp, fontFamily = TitleFont
                        )

                        if (eTasks.isNotEmpty()) {
                            Text("Задачи: ${eTasks.size}", color = C.Emerald, fontWeight = FontWeight.Bold, fontFamily = TitleFont)
                            eTasks.forEachIndexed { i, t ->
                                EditRow(
                                    "t$i", t, 14, pretty = true,
                                    onSet = { newT -> eTasks = eTasks.toMutableList().also { it[i] = newT } },
                                    onDel = { eTasks = eTasks.toMutableList().also { it.removeAt(i) } }
                                )
                            }
                        }
                        if (ePurchases.isNotEmpty()) {
                            Text("Хогсмид: ${ePurchases.size}", color = C.Emerald, fontWeight = FontWeight.Bold, fontFamily = TitleFont)
                            ePurchases.forEachIndexed { i, p ->
                                EditRow(
                                    "p$i", p, 13, pretty = false,
                                    onSet = { newT -> ePurchases = ePurchases.toMutableList().also { it[i] = newT } },
                                    onDel = { ePurchases = ePurchases.toMutableList().also { it.removeAt(i) } }
                                )
                            }
                        }
                        if (eNotes.isNotEmpty()) {
                            Text("Заметки: ${eNotes.size}", color = C.Paper, fontWeight = FontWeight.Bold, fontFamily = TitleFont)
                            eNotes.forEachIndexed { i, n ->
                                EditRow(
                                    "n$i", n, 13, pretty = false,
                                    onSet = { newT -> eNotes = eNotes.toMutableList().also { it[i] = newT } },
                                    onDel = { eNotes = eNotes.toMutableList().also { it.removeAt(i) } }
                                )
                            }
                        }
                        if (eMemories.isNotEmpty()) {
                            Text("Мысли: ${eMemories.size}", color = C.Bordeaux, fontWeight = FontWeight.Bold, fontFamily = TitleFont)
                            eMemories.forEachIndexed { i, m ->
                                EditRow(
                                    "m$i", m, 13, pretty = false,
                                    onSet = { newT -> eMemories = eMemories.toMutableList().also { it[i] = newT } },
                                    onDel = { eMemories = eMemories.toMutableList().also { it.removeAt(i) } }
                                )
                            }
                        }
                        if (eTasks.isEmpty() && ePurchases.isEmpty() && eNotes.isEmpty() && eMemories.isEmpty()) {
                            Text("Омут молчит. Попробуйте переформулировать.", color = C.Paper, fontSize = 14.sp, fontFamily = TitleFont)
                        }

                        Spacer(Modifier.height(6.dp))
                        Text("Добавить в отчёт:", color = C.GoldDark, fontSize = 12.sp, fontFamily = TitleFont)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Задача", "Хогсмид", "Заметка", "Мысль").forEachIndexed { i, n ->
                                Chip(n, addCat == i, tint = when (i) { 0 -> C.Emerald; 1 -> C.Amber; 2 -> C.Gold; else -> C.Bordeaux }) { addCat = i }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = addText, onValueChange = { addText = it },
                                label = { Text("Своё, одним куском", color = C.Muted) },
                                modifier = Modifier.weight(1f), singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = C.GoldLight, unfocusedTextColor = C.GoldLight,
                                    focusedBorderColor = C.Gold, unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                                )
                            )
                            Text(
                                "Добавить",
                                fontSize = 13.sp, fontFamily = TitleFont, color = C.Gold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .border(1.dp, C.Gold.copy(alpha = 0.7f), RoundedCornerShape(50))
                                    .clickable {
                                        val t = addText.trim()
                                        if (t.isNotBlank()) {
                                            when (addCat) {
                                                0 -> eTasks = eTasks.toMutableList().also { it.add(t) }
                                                1 -> ePurchases = ePurchases.toMutableList().also { it.add(t) }
                                                2 -> eNotes = eNotes.toMutableList().also { it.add(t) }
                                                else -> eMemories = eMemories.toMutableList().also { it.add(t) }
                                            }
                                            addText = ""
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        if (savedMsg.isEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val final = Parser.Parsed(
                                            tasks = eTasks.toList(),
                                            purchases = ePurchases.toList(),
                                            notes = eNotes.toList(),
                                            memories = eMemories.toList(),
                                            dates = emptyList(),
                                            unknown = emptyList()
                                        )
                                        applyReport(ctx, final)
                                        listTick++
                                        val parts = mutableListOf<String>()
                                        if (eTasks.isNotEmpty()) parts.add("заклятий: ${eTasks.size}")
                                        if (ePurchases.isNotEmpty()) parts.add("покупок: ${ePurchases.size}")
                                        if (eNotes.isNotEmpty()) parts.add("заметок: ${eNotes.size}")
                                        if (eMemories.isNotEmpty()) parts.add("мыслей: ${eMemories.size}")
                                        savedMsg = "Записано: " + parts.joinToString(", ")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = C.Emerald),
                                    enabled = eTasks.isNotEmpty() || ePurchases.isNotEmpty() || eNotes.isNotEmpty() || eMemories.isNotEmpty()
                                ) { Text("Сохранить всё", color = Color.White, fontFamily = TitleFont) }
                                OutlinedButton(onClick = { report = null }) { Text("Отмена", color = C.GoldLight, fontFamily = TitleFont) }
                            }
                        } else {
                            Text(savedMsg, color = C.GoldLight, fontSize = 13.sp, fontFamily = TitleFont)
                            OutlinedButton(onClick = { report = null }) { Text("Закрыть", color = C.GoldLight, fontFamily = TitleFont) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PensiveImage(resId: Int) {
    Box(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(20.dp))) {
        Image(
            painterResource(resId), contentDescription = null,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
        )
        val t = rememberInfiniteTransition(label = "water")
        val glowA by t.animateFloat(0.05f, 0.18f, infiniteRepeatable(tween(3000), RepeatMode.Reverse), label = "glowA")
        val glowR by t.animateFloat(0.35f, 0.55f, infiniteRepeatable(tween(3000), RepeatMode.Reverse), label = "glowR")
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFD4A94E).copy(alpha = glowA),
                        Color.Transparent
                    ),
                    center = Offset(w / 2f, h * 0.42f),
                    radius = size.minDimension * glowR
                ),
                center = Offset(w / 2f, h * 0.42f),
                radius = size.minDimension * glowR
            )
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
        drawCircle(Color(0xFFBFD9FF).copy(alpha = ((1f - r) * 0.5f).coerceIn(0f, 1f)), radius = size.width * (0.24f + r * 0.22f), center = Offset(cx, cy), style = Stroke(width = 2.dp.toPx()))
        drawCircle(C.Gold, radius = size.width * 0.29f, center = Offset(cx, cy), style = Stroke(width = 3.dp.toPx()))
    }
}

// ---------- HOGSMEADE ----------

@Composable
fun HogsmeadeScreen() {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf(Store.purchases(ctx)) }
    var newText by remember { mutableStateOf("") }
    fun save(l: List<Pair<Long, Pair<String, Boolean>>>) { Store.savePurchases(ctx, l); list = Store.purchases(ctx) }
    Column(
        Modifier.fillMaxSize().background(C.DeepBlue).verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Хогсмид", color = C.Gold, fontSize = 26.sp, fontFamily = TitleFont, fontWeight = FontWeight.SemiBold)
        ParchCard {
            OutlinedTextField(
                value = newText, onValueChange = { newText = it },
                label = { Text("Заказать у поставщиков…", color = C.Muted) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = C.Paper, unfocusedTextColor = C.Paper,
                    focusedBorderColor = C.Gold, unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                )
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
            ) { Text("Отправить сову", color = Color.White, fontFamily = TitleFont) }
        }
        ParchCard {
            if (list.isEmpty()) Text("Заказов нет — совы отдыхают.", color = C.Silver, fontSize = 14.sp, fontFamily = TitleFont)
            list.forEach { item ->
                val (id, t) = item
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    MagicCheck(done = t.second, onClick = {
                        save(list.map { if (it.first == id) it.first to (it.second.first to !it.second.second) else it })
                    })
                    Spacer(Modifier.width(10.dp))
                    Text(
                        t.first,
                        color = if (t.second) C.Muted else C.Paper,
                        fontSize = 15.sp, fontFamily = TitleFont,
                        modifier = Modifier.weight(1f)
                    )
                    Text("✕", color = C.GoldDark, fontSize = 15.sp, modifier = Modifier
                        .clickable { save(list.filter { it.first != id }) }
                        .padding(6.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

// ---------- SNITCH OVERLAY ----------

@Composable
fun FlyingSnitch(flying: Boolean, calm: Boolean, folded: Boolean) {
    val t = rememberInfiniteTransition(label = "snitch")
    val amp = if (flying) 38f else 6f
    val flap by t.animateFloat(-amp, amp, infiniteRepeatable(tween(if (flying) 85 else 900, easing = LinearEasing), RepeatMode.Reverse), label = "flap")
    val bob by t.animateFloat(if (flying) -8f else -2f, if (flying) 8f else 2f, infiniteRepeatable(tween(if (flying) 320 else 1900), RepeatMode.Reverse), label = "bob")
    val shine by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "shine")
    val flutter by t.animateFloat(0.55f, 1f, infiniteRepeatable(tween(if (flying) 170 else 1400), RepeatMode.Reverse), label = "flutter")

    Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(260.dp).offset(y = (bob * 4).dp)) {
            val w = size.width; val h = size.height
            val cx = w / 2; val cy = h / 2
            val r = w * 0.14f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(C.Gold.copy(alpha = (0.28f * shine).coerceIn(0f, 1f)), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = w * 0.32f
                ),
                center = Offset(cx, cy),
                radius = w * 0.32f
            )

            if (!folded) {
                listOf(-1f, 1f).forEach { side ->
                    val ang = flap * side
                    rotate(ang, pivot = Offset(cx, cy)) {
                        val layers = listOf(0.46f to 0.085f, 0.38f to 0.07f, 0.28f to 0.055f)
                        layers.forEachIndexed { li, (len, thick) ->
                            val spread = (li - 1) * 14f * side
                            val path = Path()
                            path.moveTo(cx, cy)
                            path.cubicTo(
                                cx + side * w * 0.08f, cy - w * (0.10f + li * 0.012f),
                                cx + side * w * (len * 0.65f), cy - w * (0.26f + li * 0.02f) + spread * 0.4f,
                                cx + side * w * len, cy - w * (0.10f + li * 0.025f) + spread * 0.7f
                            )
                            path.cubicTo(
                                cx + side * w * (len * 0.7f), cy - w * (0.03f + li * 0.01f),
                                cx + side * w * 0.14f, cy - w * 0.005f,
                                cx, cy
                            )
                            val featherAlpha = ((0.55f + flutter * 0.35f) * (1f - li * 0.18f)).coerceIn(0f, 1f)
                            drawPath(path, Color(0xFFE8E4D8).copy(alpha = featherAlpha))
                            drawPath(path, C.Gold.copy(alpha = 0.8f), style = Stroke(width = thick.dp.toPx()))
                        }
                    }
                }
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        C.GoldLight.copy(alpha = (shine).coerceIn(0f, 1f)),
                        C.Gold,
                        Color(0xFF9A742A)
                    ),
                    center = Offset(cx - r * 0.3f, cy - r * 0.3f),
                    radius = r * 1.6f
                ),
                radius = r,
                center = Offset(cx, cy)
            )
            drawCircle(Color(0xFFB8892E), radius = r, center = Offset(cx, cy), style = Stroke(width = 2.5.dp.toPx()))
            drawCircle(C.GoldLight.copy(alpha = (shine * 0.85f).coerceIn(0f, 1f)), radius = r * 0.34f, center = Offset(cx - r * 0.3f, cy - r * 0.32f))
            for (i in 0..2) {
                val rr = r * (0.45f + i * 0.22f)
                drawCircle(C.GoldDark.copy(alpha = 0.45f), radius = rr, center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))
            }

            if (flying) {
                repeat(7) { i ->
                    val ang = (i * 51f) * (Math.PI / 180.0).toFloat() + bob
                    val dist = w * (0.24f + (i % 3) * 0.05f) * flutter
                    val sx = cx + cos(ang) * dist
                    val sy = cy + sin(ang) * dist * 0.7f
                    drawCircle(C.GoldLight.copy(alpha = (0.5f * flutter).coerceIn(0f, 1f)), radius = 2.dp.toPx(), center = Offset(sx, sy))
                }
            }

            if (folded) {
                drawLine(C.GoldDark, Offset(cx - r * 0.9f, cy), Offset(cx - r * 0.4f, cy), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                drawLine(C.GoldDark, Offset(cx + r * 0.4f, cy), Offset(cx + r * 0.9f, cy), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        if (folded) {
            Text("Крылышки сложены", color = C.Muted, fontSize = 12.sp, fontFamily = TitleFont)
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

    BackHandler { onClose() }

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
        Modifier.fillMaxSize().background(Color(0xF20B1526)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text("Золотой снитч", color = C.Gold, fontSize = 24.sp, fontFamily = TitleFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("✕", color = C.Muted, fontSize = 20.sp, modifier = Modifier.clickable { onClose() }.padding(8.dp))
            }
            val running = state == 1
            val paused = state == 2
            FlyingSnitch(flying = running, calm = paused, folded = finished)
            if (!finished) {
                Text(
                    fmtRem(if (running || paused) rem else Snitch.duration(ctx)),
                    color = C.GoldLight, fontSize = 52.sp, fontFamily = TitleFont, fontWeight = FontWeight.Light,
                    letterSpacing = 3.sp
                )
                Text(
                    when {
                        running -> "Снитч порхает — летите своим курсом"
                        paused -> "Снитч отдыхает вместе с вами"
                        else -> "Сколько он будет порхать?"
                    },
                    color = C.Silver, fontSize = 13.sp, fontFamily = TitleFont, letterSpacing = 0.6.sp
                )
            } else {
                Text("Крылышки сложены.", color = C.Gold, fontSize = 24.sp, fontFamily = TitleFont)
                Text("Время вышло. Дальше — только ваше решение.", color = C.Silver, fontSize = 14.sp, fontFamily = TitleFont)
            }
            if (!running && !paused) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15, 20, 25).forEach { mins ->
                        val sel = Snitch.duration(ctx) == mins * 60000L && !finished
                        Text(
                            "$mins",
                            fontSize = 16.sp, fontFamily = TitleFont, fontWeight = FontWeight.Light,
                            color = if (sel) C.DeepBlue else C.GoldLight,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (sel) C.Gold else Color.Transparent)
                                .border(1.dp, C.Gold.copy(alpha = 0.6f), CircleShape)
                                .clickable { Snitch.start(ctx, mins); finished = false; state = 1 }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = custom, onValueChange = { custom = it },
                        label = { Text("Своё, мин", color = C.Muted) },
                        modifier = Modifier.width(130.dp), singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = C.GoldLight, unfocusedTextColor = C.GoldLight,
                            focusedBorderColor = C.Gold, unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                        )
                    )
                    Text(
                        "Полетели",
                        fontSize = 15.sp, fontFamily = TitleFont, color = C.Gold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, C.Gold.copy(alpha = 0.7f), RoundedCornerShape(50))
                            .clickable {
                                val n = custom.trim().toIntOrNull()
                                if (n != null && n in 1..600) { Snitch.start(ctx, n); finished = false; state = 1; custom = "" }
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
            if (running) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip("Пауза", false) { Snitch.pause(ctx); state = 2 }
                    Chip("Сброс", false) { Snitch.reset(ctx); state = 0; finished = false }
                }
            }
            if (paused) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip("Продолжить", false) { Snitch.resume(ctx); state = 1 }
                    Chip("Сброс", false) { Snitch.reset(ctx); state = 0; finished = false }
                }
            }
            if (finished) {
                Text(
                    "Новый полёт",
                    fontSize = 15.sp, fontFamily = TitleFont, color = C.DeepBlue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(C.Gold)
                        .clickable { finished = false; state = 0 }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
    if (showReward) RewardDialog(onClose = { showReward = false })
}

// ---------- DRAGON BREATHING ----------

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
    var rituals by remember { mutableStateOf(Store.rituals(ctx)) }
    var ritualEnabled by remember { mutableStateOf(Store.ritualEnabled(ctx)) }
    var ritualText by remember { mutableStateOf("") }
    var ritualTime by remember { mutableStateOf("") }

    BackHandler { onClose() }

    Box(
        Modifier.fillMaxSize().background(Color(0xF20B1526)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text("Дыхание дракона", color = C.Gold, fontSize = 24.sp, fontFamily = TitleFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("✕", color = C.Muted, fontSize = 20.sp, modifier = Modifier.clickable { onClose() }.padding(8.dp))
            }
            Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(190.dp)) {
                    drawCircle(C.Amber.copy(alpha = 0.28f), radius = size.minDimension / 2f * scale)
                    drawCircle(Color(0xFFE8863A).copy(alpha = 0.25f), radius = size.minDimension / 2.4f * scale)
                    drawCircle(C.Gold.copy(alpha = 0.85f), radius = size.minDimension / 2f * scale, style = Stroke(width = 2.dp.toPx()))
                }
                Text(if (scale < 0.82f) "Выдох…" else "Вдох…", color = C.GoldLight, fontSize = 18.sp, fontFamily = TitleFont)
            }
            ParchCard {
                Text("Что помогает при перегрузе", color = C.Gold, fontSize = 16.sp, fontFamily = TitleFont)
                Text("Ничего из этого не является обязательным. Просто варианты, когда сил мало.", color = C.Silver, fontSize = 12.sp, fontFamily = TitleFont)
                actions.forEachIndexed { i, a ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        MagicCheck(done = checked.contains(i), onClick = {
                            checked = if (checked.contains(i)) checked - i else checked + i
                        })
                        Spacer(Modifier.width(10.dp))
                        Text(a, color = C.Paper, fontSize = 14.sp, fontFamily = TitleFont)
                    }
                }
            }
            ParchCard {
                Text("Цитата дня", color = C.Gold, fontSize = 15.sp, fontFamily = TitleFont)
                Text("«${quoteOfDay.en}»", color = C.Paper, fontSize = 14.sp, fontFamily = TitleFont)
                Text("«${quoteOfDay.ru}»", color = C.Paper.copy(alpha = 0.85f), fontSize = 13.sp, fontFamily = TitleFont)
                Text("— ${quoteOfDay.by}", color = C.GoldDark, fontSize = 11.sp, fontFamily = TitleFont)
            }
            ParchCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ритуалы", color = C.Gold, fontSize = 16.sp, fontFamily = TitleFont, modifier = Modifier.weight(1f))
                    Text(
                        if (ritualEnabled) "вкл" else "выкл",
                        fontSize = 12.sp, fontFamily = TitleFont,
                        color = if (ritualEnabled) C.Emerald else C.Muted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, C.Gold.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .clickable {
                                ritualEnabled = !ritualEnabled
                                Store.setRitualEnabled(ctx, ritualEnabled)
                                Rituals.scheduleDaily(ctx)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Text("Мягкое напоминание о воде, капе и привычках — одно в день.", color = C.Silver, fontSize = 12.sp, fontFamily = TitleFont)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = ritualText, onValueChange = { ritualText = it },
                        label = { Text("Ритуал", color = C.Muted) }, modifier = Modifier.weight(2f), singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = C.Paper, unfocusedTextColor = C.Paper,
                            focusedBorderColor = C.Gold, unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                        )
                    )
                    OutlinedTextField(
                        value = ritualTime, onValueChange = { ritualTime = it },
                        label = { Text("ЧЧ:ММ", color = C.Muted) }, modifier = Modifier.weight(1f), singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = C.Paper, unfocusedTextColor = C.Paper,
                            focusedBorderColor = C.Gold, unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                        )
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Добавить",
                    fontSize = 14.sp, fontFamily = TitleFont, color = C.Gold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .border(1.dp, C.Gold.copy(alpha = 0.7f), RoundedCornerShape(50))
                        .clickable {
                            if (ritualText.isNotBlank()) {
                                val tt = if (ritualTime.matches(Regex("\\d{1,2}:\\d{2}"))) ritualTime else "20:00"
                                val l = Store.rituals(ctx).toMutableList()
                                l.add(ritualText.trim() + "|" + tt)
                                Store.saveRituals(ctx, l)
                                rituals = Store.rituals(ctx)
                                ritualText = ""; ritualTime = ""
                                Rituals.scheduleDaily(ctx)
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
                rituals.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Text("• ${r.split("|").getOrNull(0) ?: r}  (${r.split("|").getOrNull(1) ?: ""})", color = C.Paper, fontSize = 14.sp, fontFamily = TitleFont, modifier = Modifier.weight(1f))
                        Text("✕", color = C.GoldDark, fontSize = 15.sp, modifier = Modifier
                            .clickable {
                                val l = Store.rituals(ctx).toMutableList()
                                l.remove(r)
                                Store.saveRituals(ctx, l)
                                rituals = Store.rituals(ctx)
                                Rituals.scheduleDaily(ctx)
                            }
                            .padding(6.dp))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

// ---------- SETTINGS ----------

@Composable
fun SettingsOverlay(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var key by remember { mutableStateOf(Store.yandexKey(ctx)) }
    var selWall by remember { mutableStateOf(Store.bgOverride(ctx)) }
    val bgNames = listOf("Авто", "Осень", "Зима", "Весна", "Лето")

    BackHandler { onClose() }

    Box(Modifier.fillMaxSize().background(Color(0xB30B1526)), contentAlignment = Alignment.Center) {
        Surface(color = C.Glass, shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, C.Gold.copy(alpha = 0.4f))) {
            Column(
                Modifier.padding(16.dp).width(320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Настройки", color = C.Gold, fontSize = 18.sp, fontFamily = TitleFont, modifier = Modifier.weight(1f))
                    Text("✕", color = C.Muted, fontSize = 18.sp, modifier = Modifier.clickable { onClose() }.padding(4.dp))
                }
                Text("Сезонные обои", color = C.Paper, fontSize = 14.sp, fontFamily = TitleFont)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    bgNames.forEachIndexed { i, n ->
                        Chip(n, selWall == i) {
                            selWall = i
                            Store.setBgOverride(ctx, i)
                        }
                    }
                }
                Text("Яндекс ИИ (необязательно)", color = C.Paper, fontSize = 14.sp, fontFamily = TitleFont)
                Text("Формат: ApiKey или folderId|ApiKey — без пробелов. С ключом Омут, Дементор и Патронус разносят мысли нейросетью, без ключа — Книга заклинаний офлайн.", color = C.Silver, fontSize = 12.sp, fontFamily = TitleFont)
                OutlinedTextField(
                    value = key, onValueChange = { key = it },
                    label = { Text("ApiKey или folderId|ApiKey", color = C.Muted) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = C.Paper, unfocusedTextColor = C.Paper,
                        focusedBorderColor = C.Gold, unfocusedBorderColor = C.Gold.copy(alpha = 0.4f)
                    )
                )
                Text(
                    "Сохранить ключ",
                    fontSize = 14.sp, fontFamily = TitleFont, color = C.Gold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .border(1.dp, C.Gold.copy(alpha = 0.7f), RoundedCornerShape(50))
                        .clickable { Store.setYandexKey(ctx, key.trim()) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
                Text(
                    "Серия: ${Store.streak(ctx)} дней подряд с хотя бы одним делом. Просто заметка на полях.",
                    color = C.Silver, fontSize = 12.sp, fontFamily = TitleFont
                )
            }
        }
    }
}
