package com.ihab.money.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ihab.money.data.*
import com.ihab.money.domain.*
import com.ihab.money.ui.*
import com.ihab.money.ui.components.*
import com.ihab.money.ui.theme.P
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EgyptScreen(c: Calc) {
    val ui = LocalUi.current; val p = P; val s = c.s; val ym = c.currentYM()
    var sel by remember { mutableStateOf("all") }; var editing by remember { mutableStateOf(false) }
    val list = c.monthTx(ym).filter { it.cat == "family" && it.type == "out" }
    val spent = list.sumOf { c.toEGP(it.amount, it.cur) }; val tot = c.egTotal(); val frac = if (tot > 0) spent / tot else 0.0
    val bySub = list.groupBy { it.sub }.mapValues { e -> e.value.sumOf { c.toEGP(it.amount, it.cur) } }
    if (sel != "all" && subOf(s, sel) == null) sel = "all"

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp)) {
        item {
            AppCard(accent = true, brush = Brush.radialGradient(listOf(Color(0xFFCE1126).copy(.28f), p.card), radius = 900f, center = androidx.compose.ui.geometry.Offset(900f, 0f))) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text("🇪🇬 البيت في مصر", style = MaterialTheme.typography.titleMedium, color = p.txt, modifier = Modifier.weight(1f)); Text(c.monthLabel(ym), style = MaterialTheme.typography.labelMedium, color = p.acc) }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ring(frac.toFloat(), if (frac >= 1) Color(0xFFEF4444) else if (frac >= .85) Color(0xFFFBBF24) else p.acc, 130.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("🏡", fontSize = 28.sp); Num(if (tot > 0) "${(frac * 100).roundToInt()}%" else "—", MaterialTheme.typography.titleLarge); Text("من ميزانية مصر", style = MaterialTheme.typography.labelSmall, color = p.mut) }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniStat("💸 اتصرف", Calc.fmt(spent) + " ج.م", p.outC); MiniStat("🎯 الميزانية", Calc.fmt(tot) + " ج.م", p.acc)
                        val bt = c.budgetTotal; MiniStat("📊 من ميزانيتك الكبيرة", if (bt > 0 && (s.budget["family"] ?: 0.0) > 0) "${((s.budget["family"] ?: 0.0) / bt * 100).roundToInt()}%" else "—", p.txt)
                    }
                }
            }
        }
        item {
            SectionHead("📂 البنود", action = "＋ بند جديد") { val x = Sub(Repo.uid(), "بند جديد", "📦", 0.0); Repo.setEgypt(Egypt(s.egypt.list + x)); sel = x.id!!; editing = true }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Pill("🗂️ الكل", sel == "all") { sel = "all"; editing = false } }
                items(s.egypt.list) { x -> Pill("${x.em} ${x.nm}", sel == x.id) { sel = x.id ?: "all"; editing = false } }
            }
            Spacer(Modifier.height(10.dp))
        }
        if (sel == "all") item {
            AppCard {
                s.egypt.list.forEach { x -> val sp = bySub[x.id] ?: 0.0; val b = x.bd; val f = if (b > 0) sp / b else 0.0
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { sel = x.id ?: "all" }.padding(vertical = 8.dp)) {
                        Row { Text("${x.em} ${x.nm}", style = MaterialTheme.typography.bodyMedium, color = p.txt, modifier = Modifier.weight(1f)); Num("${Calc.fmt(sp)} / ${if (b > 0) Calc.fmt(b) else "—"} ج.م", MaterialTheme.typography.labelLarge) }
                        Spacer(Modifier.height(5.dp)); ProgressBar(f.toFloat(), barBrush(f, b > 0))
                    }
                }
                if (s.rate <= 0) Text("⚠️ حط سعر الجنيه من ⚙️ الإعدادات عشان نربط مصر بميزانيتك الكبيرة", style = MaterialTheme.typography.labelMedium, color = p.warn, modifier = Modifier.padding(top = 6.dp))
                Insight("💡 مجموع بنود مصر ${Calc.fmt(tot)} ج.م" + if (s.rate > 0 && tot > 0) " ≈ ${Calc.fmt(tot / s.rate)} ر.س — وده بيتحط لوحده في قسم «🇪🇬 البيت في مصر» في ميزانيتك الكبيرة" else "")
            }
        } else subOf(s, sel)?.let { x ->
            item {
                val sp = bySub[x.id] ?: 0.0; val b = x.bd; val f = if (b > 0) sp / b else 0.0
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text(x.em, fontSize = 28.sp); Spacer(Modifier.width(8.dp)); Text(x.nm, style = MaterialTheme.typography.titleMedium, color = p.txt, modifier = Modifier.weight(1f)); SmallAction(if (editing) "إقفل" else "✏️ تعديل") { editing = !editing } }
                    if (editing) SubEditor(x, s) { editing = false; if (it) sel = "all" }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Cell("🎯", "الميزانية الشهرية", Calc.fmt(b), Modifier.weight(1f)) { ui.pick = PickReq("${x.em} ${x.nm} (جنيه)", b) { v -> Repo.setEgypt(Egypt(s.egypt.list.map { if (it.id == x.id) it.copy(budget = v) else it })) } }
                        Cell("💸", "اتصرف", Calc.fmt(sp), Modifier.weight(1f), p.outC)
                        Cell("🧮", "الباقي", if (b > 0) Calc.fmt(b - sp) else "—", Modifier.weight(1f), p.txt)
                    }
                    Spacer(Modifier.height(10.dp)); ProgressBar(f.toFloat(), barBrush(f, b > 0))
                    Row(Modifier.padding(top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("⚡ أصناف ${x.nm}", style = MaterialTheme.typography.titleSmall, color = p.txt, modifier = Modifier.weight(1f))
                        SmallAction("＋ صنف") { ui.add = AddReq(mode = "item", cat = "family", sub = x.id ?: "", cur = "EGP") }
                    }
                    val mine = s.items.filter { it.ct == "family" && it.sb == x.id }
                    val lib = (Catalog.EG_LIB[x.id] ?: emptyList()).filter { l -> mine.none { it.nm == l.name } }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
                        mine.forEach { it -> GridItem(it.e ?: "📦", it.nm, Calc.fmt(it.pr) + " ج.م", true, Modifier.weight(1f),
                            onLong = { ui.add = AddReq(mode = "item", type = "out", amount = it.pr, cur = it.cu, cat = "family", sub = it.sb, item = it.nm, place = it.pl, itemEditId = it.id, emoji = it.e) }) {
                            ui.add = AddReq(amount = it.pr, cur = it.cu, cat = "family", sub = it.sb, item = it.nm, place = it.pl) } }
                        lib.forEach { l -> GridItem(l.e, l.name, Calc.fmt(l.price) + " ج.م", false, Modifier.weight(1f)) { ui.add = AddReq(amount = l.price, cur = "EGP", cat = "family", sub = l.sub, item = l.name) } }
                    }
                    Spacer(Modifier.height(12.dp))
                    GradButton("＋ مصروف تاني لـ${x.nm}") { ui.add = AddReq(cur = "EGP", cat = "family", sub = x.id ?: "") }
                    val txs = list.filter { it.sub == x.id }.sortedByDescending { it.date }
                    Spacer(Modifier.height(8.dp))
                    if (txs.isEmpty()) Empty(x.em, "لسه مفيش مصاريف للبند ده الشهر ده")
                    txs.forEach { t -> TxRow(c, t, true) { ui.add = editReq(t) } }
                }
            }
        }
    }
}

@Composable private fun MiniStat(l: String, v: String, color: Color) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(P.fg.copy(.05f)).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text(l, style = MaterialTheme.typography.labelSmall, color = P.mut, maxLines = 1); Num(v, MaterialTheme.typography.titleSmall, color) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun GridItem(e: String, name: String, price: String, mine: Boolean, modifier: Modifier = Modifier, onLong: (() -> Unit)? = null, onTap: () -> Unit) {
    val p = P
    Column(modifier.clip(RoundedCornerShape(15.dp)).background(if (mine) p.acc.copy(.12f) else p.fg.copy(.04f)).border(1.dp, if (mine) p.acc else p.line, RoundedCornerShape(15.dp))
        .combinedClickable(onClick = onTap, onLongClick = onLong).padding(vertical = 9.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(e, fontSize = 24.sp)
        Text(name, style = MaterialTheme.typography.labelMedium, color = p.txt, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.heightIn(min = 32.dp))
        Num(price, MaterialTheme.typography.labelSmall, p.mut)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun SubEditor(x: Sub, s: Settings, done: (deleted: Boolean) -> Unit) {
    val p = P; var name by remember(x.id) { mutableStateOf(x.nm) }; var e by remember(x.id) { mutableStateOf(x.em) }; var sure by remember { mutableStateOf(false) }
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp))
    FlowRow(Modifier.padding(top = 8.dp), maxItemsInEachRow = 8) { Catalog.SUB_EMOJIS.forEach { em ->
        Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(10.dp)).background(if (em == e) p.acc.copy(.2f) else Color.Transparent).clickable { e = em }, contentAlignment = Alignment.Center) { Text(em, fontSize = 22.sp) } } }
    Spacer(Modifier.height(8.dp))
    GradButton("💾 احفظ") { Repo.setEgypt(Egypt(s.egypt.list.map { if (it.id == x.id) it.copy(name = name.ifBlank { x.nm }, e = e) else it })); done(false) }
    Spacer(Modifier.height(6.dp))
    GhostButton(if (sure) "⚠️ متأكد؟ دوس تاني" else "🗑️ امسح البند", color = Color(0xFFFCA5A5)) { if (!sure) sure = true else { Repo.setEgypt(Egypt(s.egypt.list.filter { it.id != x.id })); done(true) } }
}
