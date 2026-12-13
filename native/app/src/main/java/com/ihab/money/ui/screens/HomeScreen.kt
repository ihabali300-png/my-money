package com.ihab.money.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ihab.money.data.*
import com.ihab.money.domain.*
import com.ihab.money.smsReq
import com.ihab.money.ui.*
import com.ihab.money.ui.components.*
import com.ihab.money.ui.theme.P
import kotlin.math.roundToInt

@Composable
fun HomeScreen(c: Calc) {
    val ui = LocalUi.current; val p = P; val s = c.s
    val ym = ui.ym ?: c.currentYM()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp)) {
        item { Hero(c, ym) }
        item { LevelBar(c) }
        if (s.smsPending.isNotEmpty()) item { SmsCard(c) }
        if (c.isWeekendSummaryDay() && c.tx.isNotEmpty()) item { WeekCard(c) }
        item { CoachBlock(c) }
        item { QuickItems(c) }
        item {
            SectionHead("🕒 آخر الحركات", action = "الكل ←") { ui.tab = "log" }
            val l = c.tx.sortedWith(compareByDescending<Tx> { it.date }.thenByDescending { it.created }).take(6)
            AppCard(pad = 8.dp) {
                if (l.isEmpty()) Empty("👋", "سجّل أول مصروف من زرار ＋ تحت")
                l.forEach { t -> TxRow(c, t, showDay = true) { ui.add = editReq(t) } }
            }
        }
    }
}

fun editReq(t: Tx) = AddReq(type = t.type, amount = t.amount, cur = t.cur, cat = t.cat, sub = t.sub, item = t.item, place = t.place, note = t.note, date = t.date, editId = t.id)

@Composable
fun Hero(c: Calc, ym: YM) {
    val ui = LocalUi.current; val p = P
    val sm = c.sums(c.monthTx(ym)); val bt = c.budgetTotal; val frac = if (bt > 0) sm.out / bt else 0.0
    val col = when { frac >= 1 -> Color(0xFFEF4444); frac >= .85 -> Color(0xFFFBBF24); else -> p.acc }
    val mood = when { bt <= 0 -> "🙂"; frac < .6 -> "😎"; frac < .85 -> "🙂"; frac < 1 -> "😬"; else -> "🔥" }
    val inf = rememberInfiniteTransition(label = "hero"); val sweep = inf.animateFloat(-1f, 2f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "sw")
    val bob = inf.animateFloat(0f, -4f, infiniteRepeatable(tween(1500), RepeatMode.Reverse), label = "bob")
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.radialGradient(listOf(p.glow, p.card), radius = 900f, center = androidx.compose.ui.geometry.Offset(900f, 0f)))
        .border(1.dp, p.acc.copy(.35f), RoundedCornerShape(28.dp))) {
        val shine = p.fg.copy(.06f)
        Box(Modifier.matchParentSize().drawBehind { val x = sweep.value * 1200f
            drawRect(Brush.linearGradient(listOf(Color.Transparent, shine, Color.Transparent),
                start = androidx.compose.ui.geometry.Offset(x - 300f, 0f), end = androidx.compose.ui.geometry.Offset(x + 300f, 600f))) })
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallIcon("›") { ui.ym = ym.prev() }
                Text(c.monthLabel(ym), style = MaterialTheme.typography.titleMedium, color = p.txt, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                SmallIcon("‹") { ui.ym = ym.next() }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(frac.toFloat(), col) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(mood, fontSize = 30.sp, modifier = Modifier.graphicsLayer { translationY = bob.value.dp.toPx() })
                        Num(if (bt > 0) "${(frac * 100).roundToInt()}%" else "—", MaterialTheme.typography.titleLarge)
                        Text(if (bt > 0) "من الميزانية" else "حط ميزانية 🎯", style = MaterialTheme.typography.labelSmall, color = p.mut)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("💵 الدخل", c.toDisp(sm.inc), c.curLbl(), p.inC)
                    StatBox("💸 المصروف", c.toDisp(sm.out), c.curLbl(), p.outC)
                    StatBox("🧮 الصافي", c.toDisp(sm.inc - sm.out), c.curLbl(), if (sm.inc - sm.out < 0) p.outC else p.inC)
                }
            }
            val al = if (ym == c.currentYM()) c.allowance(ym) else null
            if (al != null) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.horizontalGradient(listOf(p.acc.copy(.2f), p.acc.copy(.05f)))).border(1.dp, p.acc.copy(.5f), RoundedCornerShape(16.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(if (al.rest < 0) "🚨 عدّيت حد النهارده بـ" else "🛡️ تقدر تصرف النهارده", style = MaterialTheme.typography.labelLarge, color = p.txt)
                        Text("مصروفك اليومي · فاضل ${al.left} يوم", style = MaterialTheme.typography.labelSmall, color = p.mut) }
                    AnimNum(c.toDisp(kotlin.math.abs(al.rest)), c.curLbl(), MaterialTheme.typography.titleLarge, if (al.rest < 0) p.outC else p.acc)
                }
            } else if (ym == c.currentYM() && c.budgetTotal <= 0) {
                Spacer(Modifier.height(12.dp)); Insight("🎯 حط ميزانية وأقولك تصرف كام في اليوم")
            }
            if (c.s.rate <= 0 && c.tx.any { it.cur == "EGP" }) Text("⚠️ حط سعر الجنيه من ⚙️ الإعدادات", style = MaterialTheme.typography.labelMedium, color = p.warn, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable private fun StatBox(label: String, v: Double, cur: String, color: Color) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(P.fg.copy(.05f)).padding(horizontal = 11.dp, vertical = 7.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = P.mut); AnimNum(v, cur, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color)
    }
}
@Composable fun SmallIcon(t: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(P.fg.copy(.07f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Text(t, fontSize = 20.sp, color = P.txt) }
}

@Composable private fun LevelBar(c: Calc) {
    val ui = LocalUi.current; val p = P; val lv = c.level(); val g = c.grade()
    val frac = lv.next?.let { (lv.xp - lv.cur).toFloat() / (it - lv.cur) } ?: 1f
    AppCard(Modifier.padding(top = 12.dp), pad = 12.dp, onClick = { ui.achSheet = true }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(p.grad), contentAlignment = Alignment.Center) { Text(g.letter, style = MaterialTheme.typography.titleLarge, color = p.onAcc) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("${lv.e} مستوى ${lv.idx + 1} · ${lv.name}", style = MaterialTheme.typography.titleSmall, color = p.txt)
                Text("تقييم الشهر ${g.letter} · ${lv.xp} نقطة" + (lv.next?.let { " — فاضل ${it - lv.xp}" } ?: ""), style = MaterialTheme.typography.labelSmall, color = p.mut)
                Spacer(Modifier.height(5.dp)); ProgressBar(frac, p.grad, height = 6.dp)
            }
            Text("‹", color = p.mut, fontSize = 20.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable private fun SmsCard(c: Calc) {
    val ui = LocalUi.current; val p = P; val l = c.s.smsPending
    AppCard(Modifier.padding(top = 12.dp), pad = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("📩 من رسايل البنك", style = MaterialTheme.typography.titleSmall, color = p.txt); Spacer(Modifier.width(6.dp))
            Text("${l.size}", style = MaterialTheme.typography.labelMedium, color = Color(0xFF22D3EE), modifier = Modifier.clip(CircleShape).background(Color(0x2222D3EE)).padding(horizontal = 8.dp))
            Spacer(Modifier.weight(1f)); Text("تجاهل الكل", style = MaterialTheme.typography.labelMedium, color = p.mut, modifier = Modifier.clip(CircleShape).clickable { Repo.update { it.copy(smsPending = emptyList()) } }.padding(horizontal = 8.dp, vertical = 14.dp))
        }
        l.take(6).forEach { x ->
            val g = Parsers.guessPlace(x.place, c.s.placeMap); val ct = g.cat?.let { Catalog.cat(it) }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(g.item?.takeIf { it.isNotBlank() } ?: g.place ?: x.place.ifBlank { "مصروف من البنك" }, style = MaterialTheme.typography.titleSmall, color = p.txt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(ct?.let { it.e + " " + it.n }, c.dayName(x.date)).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = p.mut)
                }
                Num((if (x.type == "in") "+" else "-") + Calc.fmt(x.amount), MaterialTheme.typography.titleMedium, if (x.type == "in") p.inC else p.outC)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(p.acc.copy(.2f)).clickable { ui.add = smsReq(x, c.s) }.semantics { contentDescription = "سجّل المصروف" }, contentAlignment = Alignment.Center) { Text("✅") }
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(p.fg.copy(.07f)).clickable { Repo.update { it.copy(smsPending = it.smsPending.filter { y -> y.id != x.id }) } }.semantics { contentDescription = "تجاهل الرسالة" }, contentAlignment = Alignment.Center) { Text("✖", color = p.mut) }
            }
        }
    }
}

@Composable private fun WeekCard(c: Calc) {
    val p = P; val w = c.week(::txTitle)
    AppCard(Modifier.padding(top = 12.dp), accent = true, brush = Brush.linearGradient(listOf(p.acc.copy(.14f), p.card))) {
        Text("📊 ملخص أسبوعك", style = MaterialTheme.typography.titleSmall, color = p.txt); WeekBody(c, w)
    }
}
@Composable fun WeekBody(c: Calc, w: Calc.Week) {
    val p = P; val ch = if (w.prev > 0) ((w.total - w.prev) / w.prev * 100).roundToInt() else null
    Text("💸 صرفت ${c.money(w.total)} في ${w.n} حركة", style = MaterialTheme.typography.bodyMedium, color = p.txt, modifier = Modifier.padding(top = 6.dp))
    if (ch != null) Text(if (ch <= 0) "▼ ${-ch}% عن الأسبوع اللي قبله 👏" else "▲ $ch% عن الأسبوع اللي قبله", style = MaterialTheme.typography.bodySmall, color = if (ch <= 0) p.inC else p.outC)
    w.top?.let { Text("🏆 أكتر حاجة: ${it.first} بـ ${c.money(it.second)}", style = MaterialTheme.typography.bodyMedium, color = p.txt) }
    Text("🛡️ أيام تحت حدك: ${w.ud}/7", style = MaterialTheme.typography.bodyMedium, color = p.txt)
}

@Composable private fun CoachBlock(c: Calc) {
    val ui = LocalUi.current; val p = P; var all by remember { mutableStateOf(false) }
    val tips = remember(c) { Coach.tips(c, ::txTitle) { txIcon(it, c.s.items) } }
    SectionHead("🧠 مدربك", extra = { SmallAction("🛍️ أقدر أشتري؟") { ui.buySheet = true }; Spacer(Modifier.width(6.dp)) }, action = if (all) "أقل" else "الكل (${tips.size})") { all = !all }
    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (if (all) tips else tips.take(3)).forEach { t ->
            val col = Color(t.color)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(18.dp)).background(p.card).border(1.dp, col.copy(.55f), RoundedCornerShape(18.dp)), verticalAlignment = Alignment.Top) {
                Text(t.e, fontSize = 24.sp, modifier = Modifier.padding(start = 10.dp, top = 10.dp))
                Column(Modifier.weight(1f).padding(10.dp)) {
                    Text(t.text, style = MaterialTheme.typography.bodyMedium, color = p.txt)
                    t.action?.let { a -> Spacer(Modifier.height(6.dp)); SmallAction("افتح ←") { ui.tab = a } }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun QuickItems(c: Calc) {
    val ui = LocalUi.current; val p = P
    var pf by remember { mutableStateOf("all") }
    val places = c.s.items.map { it.pl }.filter { it.isNotBlank() }.distinct()
    if (pf != "all" && pf !in places) pf = "all"
    val list = remember(c, pf) { c.s.items.filter { pf == "all" || it.pl == pf }.map { it to c.timeScore(it) }.sortedByDescending { it.second } }
    SectionHead("⚡ أصنافي السريعة", action = "✏️ تعديل") { ui.itemsSheet = true }
    if (places.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
        item { Pill("⭐ الكل", pf == "all") { pf = "all" } }
        items(places) { pl -> Pill("🏪 $pl", pf == pl) { pf = pl } }
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(list, key = { it.first.id ?: it.first.nm }) { (it, score) ->
            QCard(it.e ?: Catalog.cat(it.ct).e, it.nm, it.pl, Calc.fmt(it.pr) + " " + (if (it.cu == "EGP") "ج.م" else "ر.س"), hot = score >= 3,
                onTap = { ui.add = AddReq(type = it.tp, amount = it.pr, cur = it.cu, cat = it.ct, sub = it.sb, item = it.nm, place = it.pl) },
                onLong = { ui.add = AddReq(mode = "item", type = it.tp, amount = it.pr, cur = it.cu, cat = it.ct, sub = it.sb, item = it.nm, place = it.pl, itemEditId = it.id, emoji = it.e) })
        }
        item { QCard("📚", "أصناف جاهزة", "", "${Catalog.LIBF.size}+", dashed = true, onTap = { ui.libSheet = true }) }
        item { QCard("＋", "صنف جديد", "", " ", dashed = true, onTap = { ui.add = AddReq(mode = "item") }) }
    }
}

@Composable private fun QCard(e: String, name: String, place: String, price: String, hot: Boolean = false, dashed: Boolean = false, onTap: () -> Unit, onLong: (() -> Unit)? = null) {
    val p = P; val h = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(Modifier.width(100.dp).clip(RoundedCornerShape(18.dp)).background(p.card).border(1.dp, if (dashed) p.acc.copy(.55f) else p.line, RoundedCornerShape(18.dp))
        .pointerInput(name, place) { detectTapGestures(onTap = { onTap() }, onLongPress = { h.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); onLong?.invoke() }) }
        .padding(vertical = 10.dp, horizontal = 6.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(e, fontSize = 28.sp)
            Text(name, style = MaterialTheme.typography.labelLarge, color = if (dashed) p.acc else p.txt, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (place.isNotBlank()) Text("🏪 $place", style = MaterialTheme.typography.labelSmall, color = p.mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Num(price, MaterialTheme.typography.labelLarge, p.acc)
        }
        if (hot) Text("🕐", fontSize = 12.sp, modifier = Modifier.align(Alignment.TopStart))
    }
}

/** One transaction line. */
@Composable
fun TxRow(c: Calc, t: Tx, showDay: Boolean = false, onClick: () -> Unit) {
    val p = P; val sb = subOf(c.s, t.sub); val ct = Catalog.cat(t.cat)
    val sub = listOf(if (t.place.isNotBlank() && t.item.isNotBlank()) "🏪 " + t.place else "", if (t.item.isNotBlank() || t.place.isNotBlank()) ct.n else "", sb?.let { it.em + " " + it.nm } ?: "", t.note, if (showDay) c.dayName(t.date) else "").filter { it.isNotBlank() }.joinToString(" · ")
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(p.fg.copy(.07f)), contentAlignment = Alignment.Center) { Text(txIcon(t, c.s.items), fontSize = 22.sp) }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(txTitle(t), style = MaterialTheme.typography.titleSmall, color = p.txt, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelSmall, color = p.mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Num((if (t.type == "out") "-" else "+") + Calc.fmt(t.amount) + " " + c.curLbl(t.cur), MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), if (t.type == "out") p.outC else p.inC)
    }
}
