package com.ihab.money

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ihab.money.data.*
import com.ihab.money.domain.*
import com.ihab.money.notify.Notifier
import com.ihab.money.notify.SmsReader
import com.ihab.money.ui.*
import com.ihab.money.ui.components.*
import com.ihab.money.ui.screens.*
import com.ihab.money.ui.sheets.*
import com.ihab.money.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

class MainActivity : ComponentActivity() {
    private val shared = mutableStateOf<String?>(null)
    private val debugScreen = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            val s by Repo.settings.collectAsStateWithLifecycle()
            FelousyTheme(s.theme) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { AppRoot(shared, debugScreen) }
            }
        }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handle(intent) }
    private fun handle(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND) i.getStringExtra(Intent.EXTRA_TEXT)?.let { shared.value = it }
        i?.getStringExtra("screen")?.let { debugScreen.value = it }
        if (i?.getBooleanExtra("demo", false) == true) Repo.scope.launch { Repo.ready.first { it }; Demo.seed() }
    }
}

@Composable
fun AppRoot(shared: MutableState<String?>, debugScreen: MutableState<String?>) {
    val p = P; val ctx = LocalContext.current
    val snack = remember { SnackbarHostState() }; val scope = rememberCoroutineScope()
    val ui = remember { UiState(snack, scope) }
    val tx by Repo.tx.collectAsStateWithLifecycle(); val s by Repo.settings.collectAsStateWithLifecycle()
    val calc = remember(tx, s) { Calc(tx, s) }

    // app opened / resumed: read bank SMS, refresh EGP rate, mirror the sheet, refresh the daily reminder text
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            val n = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { SmsReader.scan(ctx) }
            if (n > 0) ui.toast("📩 لقيت $n مصروف جديد في رسايل البنك")
            Repo.autoRate(); Repo.pull()
        }
    }
    LaunchedEffect(tx, s.notifOn, s.notifHour) {
        delay(800); val c = Calc(tx, s); val al = c.allowance(); val tips = Coach.tips(c, ::txTitle) { txIcon(it, s.items) }.filter { it.e != "💡" }
        val wk = if (c.isWeekendSummaryDay()) c.week(::txTitle).let { "📊 أسبوعك: صرفت ${Calc.fmt(it.total)} ر.س · ${it.ud}/7 أيام تحت الحد\n" } else ""
        val body = wk + (al?.let { "🛡️ حدك اليومي حوالي ${Calc.fmt(it.per)} ر.س — " } ?: "") + "سجّلت مصاريف النهارده؟" + (tips.firstOrNull()?.let { "\n" + it.text } ?: "")
        Notifier.setDaily(ctx, s.notifOn, s.notifHour, "فلوسي 💰 — تقفيلة اليوم", body)
    }
    LaunchedEffect(shared.value) { val txt = shared.value ?: return@LaunchedEffect
        if (SmsReader.addManual(txt)) { ui.tab = "home"; delay(300); Repo.settings.value.smsPending.firstOrNull()?.let { ui.add = smsReq(it, Repo.settings.value) } } else ui.toast("🤔 مش لاقي مبلغ في الرسالة دي")
        shared.value = null }
    LaunchedEffect(debugScreen.value) { debugScreen.value?.let { d -> delay(600); when (d) {
        "add" -> ui.add = AddReq(); "addfood" -> ui.add = AddReq(cat = "food"); "receipt" -> ui.receipt = "demo"; "lib" -> ui.libSheet = true; "ach" -> ui.achSheet = true; "buy" -> ui.buySheet = true
        "items" -> ui.itemsSheet = true; "fund" -> { ui.fundNew = true }
        else -> ui.tab = d } } }

    BackHandler(ui.tab != "home") { ui.tab = "home" }

    CompositionLocalProvider(LocalUi provides ui) {
        Scaffold(containerColor = p.bg, snackbarHost = { SnackbarHost(snack) { Snackbar(it, containerColor = p.card2, contentColor = p.txt, shape = RoundedCornerShape(16.dp)) } },
            topBar = { TopBar(calc) }, bottomBar = { BottomNav(ui) }) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                AnimatedContent(ui.tab, transitionSpec = { (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 18 }) togetherWith fadeOut(tween(120)) }, label = "tab") { t ->
                    when (t) {
                        "analysis" -> AnalysisScreen(calc); "egypt" -> EgyptScreen(calc); "budget" -> BudgetScreen(calc)
                        "log" -> LogScreen(calc); "settings" -> SettingsScreen(calc); else -> HomeScreen(calc)
                    }
                }
            }
        }
        ui.add?.let { AddSheet(it, calc) { ui.add = null } }
        ui.receipt?.let { ReceiptSheet(it, calc) { ui.receipt = null } }
        ui.pick?.let { AmountPicker(it) { ui.pick = null } }
        if (ui.itemsSheet) ItemsSheet(calc) { ui.itemsSheet = false }
        if (ui.libSheet) LibrarySheet(calc) { ui.libSheet = false }
        if (ui.buySheet) BuySheet(calc) { ui.buySheet = false }
        if (ui.fundNew || ui.fundSheet != null) FundSheet(ui.fundSheet) { ui.fundSheet = null; ui.fundNew = false }
        if (ui.achSheet) AchSheet(calc) { ui.achSheet = false }
        if (ui.pasteSheet) PasteSheet { ui.pasteSheet = false }
        ui.celebrate?.let { Celebrate(it) { ui.celebrate = null } }
    }
}

fun smsReq(x: SmsPending, s: Settings): AddReq {
    val g = Parsers.guessPlace(x.place, s.placeMap)
    return AddReq(type = x.type, amount = x.amount, cur = x.cur, cat = g.cat, item = g.item ?: "", place = g.place ?: x.place, date = x.date, smsId = x.id, smsRaw = x.place)
}

@Composable
private fun TopBar(c: Calc) {
    val p = P; val ui = LocalUi.current
    val st by Repo.syncState.collectAsStateWithLifecycle(); val pend by Repo.pending.collectAsStateWithLifecycle()
    val (dot, label) = when (st) { "ok" -> Color(0xFF4ADE80) to "متزامن"; "busy" -> Color(0xFFFBBF24) to "بيرفع…"; "err" -> Color(0xFFEF4444) to "خطأ"; "off" -> Color(0xFF555555) to "محلي"; else -> Color(0xFFFBBF24) to (if (pend > 0) "$pend مستني" else "مستني نت") }
    Row(Modifier.fillMaxWidth().background(p.bg).statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        val inf = rememberInfiniteTransition(label = "logo"); val rot = inf.animateFloat(-8f, 8f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "r")
        Text("💰", fontSize = 26.sp, modifier = Modifier.graphicsLayer { rotationZ = rot.value }); Spacer(Modifier.width(6.dp))
        Text("فلوسي", style = MaterialTheme.typography.headlineSmall, color = p.acc)
        Spacer(Modifier.weight(1f))
        Row(Modifier.clip(CircleShape).clickable { ui.scope.launch { if (!Repo.pull()) Repo.syncMsg.value?.let { ui.toast(it) } else ui.toast("🔄 اتزامن مع الشيت ✅") } }.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Dot(dot, st == "ok"); Text(label, style = MaterialTheme.typography.labelSmall, color = p.mut) }
        Spacer(Modifier.width(4.dp))
        IconBtn("📜", "السجل", ui.tab == "log") { ui.tab = if (ui.tab == "log") "home" else "log" }
        Spacer(Modifier.width(6.dp))
        IconBtn("⚙️", "الإعدادات", ui.tab == "settings") { ui.tab = if (ui.tab == "settings") "home" else "settings" }
    }
}
fun Modifier.graphicsLayerRotate(deg: Float) = this.then(Modifier.graphicsLayer { rotationZ = deg })
@Composable fun IconBtn(e: String, label: String, on: Boolean = false, onClick: () -> Unit) {
    val p = P
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if (on) p.acc.copy(.18f) else p.card).border(1.dp, if (on) p.acc else p.line, RoundedCornerShape(14.dp)).clickable(onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) { Text(e, fontSize = 18.sp) }
}

@Composable
private fun BottomNav(ui: UiState) {
    val p = P
    val tabs = listOf(Triple("home", "🏠", "الرئيسية"), Triple("analysis", "📊", "تحليل"), null, Triple("egypt", "🇪🇬", "مصر"), Triple("budget", "🎯", "الميزانية"))
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().height(68.dp).shadow(16.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).background(p.card).border(1.dp, p.line, RoundedCornerShape(26.dp)), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEach { t ->
                if (t == null) { Spacer(Modifier.width(80.dp)); return@forEach }
                val on = ui.tab == t.first
                val sc by animateFloatAsState(if (on) 1.18f else 1f, spring(dampingRatio = .45f), label = "nb")
                Column(Modifier.weight(1f).fillMaxHeight().clickable { ui.tab = t.first }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(t.second, fontSize = 22.sp, modifier = Modifier.graphicsLayer { scaleX = sc; scaleY = sc; alpha = if (on) 1f else .6f })
                    Text(t.third, style = MaterialTheme.typography.labelSmall, color = if (on) p.acc else p.mut, maxLines = 1)
                }
            }
        }
        // ＋ : tap = new expense · long-press = speak it
        val inf = rememberInfiniteTransition(label = "fab"); val glow = inf.animateFloat(8f, 20f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "g")
        Box(Modifier.align(Alignment.TopCenter).offset(y = (-18).dp).size(66.dp).graphicsLayer { shadowElevation = glow.value.dp.toPx(); shape = RoundedCornerShape(22.dp); ambientShadowColor = p.acc; spotShadowColor = p.acc }
            .semantics { contentDescription = "مصروف جديد" }
            .clip(RoundedCornerShape(22.dp)).background(p.grad)
            .pointerInput(Unit) { detectTapGestures(onTap = { ui.add = AddReq() }, onLongPress = { ui.add = AddReq(voice = true) }) }, contentAlignment = Alignment.Center) {
            Text("＋", fontSize = 34.sp, color = p.onAcc, fontWeight = FontWeight.Light)
        }
    }
}

@Composable
private fun Celebrate(e: String, done: () -> Unit) {
    val s = remember { Animatable(0f) }
    LaunchedEffect(e) { s.animateTo(1.15f, tween(350)); s.animateTo(1f, tween(200)); delay(450); done() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(e, fontSize = 96.sp, modifier = Modifier.graphicsLayer { scaleX = s.value; scaleY = s.value; alpha = s.value.coerceIn(0f, 1f) }) }
}
