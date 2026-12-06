package com.ihab.money.ui.sheets

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ihab.money.data.*
import com.ihab.money.domain.*
import com.ihab.money.notify.SmsReader
import com.ihab.money.smsReq
import com.ihab.money.ui.*
import com.ihab.money.ui.components.*
import com.ihab.money.ui.screens.WeekBody
import com.ihab.money.ui.theme.P
import kotlin.math.ceil
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Sheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = P
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = p.card, contentColor = p.txt, dragHandle = { BottomSheetDefaults.DragHandle(color = p.line) }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 20.dp).navigationBarsPadding().imePadding()) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = p.txt, modifier = Modifier.padding(bottom = 10.dp)); content()
        }
    }
}

/* ---------- amount picker (same keypad everywhere) ---------- */
@Composable fun AmountPicker(r: PickReq, onClose: () -> Unit) {
    val p = P; val s by Repo.settings.collectAsState()
    var v by remember { mutableStateOf(if (r.value > 0) Calc.fmt(r.value).replace(",", "") else "0") }
    Sheet(r.title, onClose) {
        Text(v, style = MaterialTheme.typography.displaySmall.copy(textDirection = TextDirection.Ltr, textAlign = TextAlign.Center), color = p.acc, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(listOf(-100.0, -50.0, 50.0, 100.0, 500.0, 1000.0)) { d -> Pill((if (d > 0) "+" else "") + Calc.fmt(d), false) { v = Calc.fmt(maxOf(0.0, (v.toDoubleOrNull() ?: 0.0) + d)).replace(",", "") } } }
        Spacer(Modifier.height(10.dp)); Keypad(s.hand) { k -> v = applyKey(v, k) }
        Spacer(Modifier.height(14.dp)); GradButton("✓ تم") { r.onDone(v.toDoubleOrNull() ?: 0.0); onClose() }
    }
}

/* ---------- my quick items ---------- */
@Composable fun ItemsSheet(c: Calc, onClose: () -> Unit) {
    val ui = LocalUi.current; val p = P; val s = c.s
    Sheet("⭐ أصنافي السريعة", onClose) {
        Text("الصنف بيحفظ الاسم والسعر والمحل والقسم. دوسة عليه في الرئيسية بتسجّله، وضغطة طويلة بتعدّله.", style = MaterialTheme.typography.bodySmall, color = p.mut)
        if (s.items.isEmpty()) Empty("⭐", "لسه مفيش أصناف — ضيف القهوة والغدا اللي بتاخدهم كل يوم")
        s.items.forEach { it -> var sure by remember(it.id) { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(p.fg.copy(.07f)), contentAlignment = Alignment.Center) { Text(it.e ?: Catalog.cat(it.ct).e, fontSize = 22.sp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) { Text(it.nm, style = MaterialTheme.typography.titleSmall, color = p.txt); Text(listOf(if (it.pl.isNotBlank()) "🏪 ${it.pl}" else "", Catalog.cat(it.ct).n).filter { x -> x.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = p.mut) }
                Num(Calc.fmt(it.pr) + " " + (if (it.cu == "EGP") "ج.م" else "ر.س"), MaterialTheme.typography.labelLarge, p.acc)
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(p.fg.copy(.07f)).clickable { ui.add = AddReq(mode = "item", type = it.tp, amount = it.pr, cur = it.cu, cat = it.ct, sub = it.sb, item = it.nm, place = it.pl, itemEditId = it.id, emoji = it.e) }, contentAlignment = Alignment.Center) { Text("✏️") }
                Spacer(Modifier.width(4.dp))
                Box(Modifier.heightIn(min = 40.dp).widthIn(min = 40.dp).clip(RoundedCornerShape(11.dp)).background(if (sure) Color(0xFFEF4444) else p.fg.copy(.07f)).clickable { if (!sure) sure = true else Repo.setItems(s.items.filter { x -> x.id != it.id }) }.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) { Text(if (sure) "متأكد؟" else "🗑️", color = Color.White, style = MaterialTheme.typography.labelSmall) }
            }
        }
        Spacer(Modifier.height(10.dp)); GradButton("📚 اختار من الأصناف الجاهزة") { ui.libSheet = true }
        Spacer(Modifier.height(6.dp)); GhostButton("＋ صنف جديد بإيدك") { ui.add = AddReq(mode = "item") }
    }
}

/* ---------- ready-made library ---------- */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable fun LibrarySheet(c: Calc, onClose: () -> Unit) {
    val ui = LocalUi.current; val p = P; val s = c.s; var q by remember { mutableStateOf("") }
    fun toggle(l: Catalog.LibItem, force: Boolean = false) { val cur = Repo.settings.value.items; val ex = cur.firstOrNull { it.nm == l.name }
        if (ex != null && !force) Repo.setItems(cur.filter { it.nm != l.name })
        else if (ex == null) Repo.setItems(cur + Item(Repo.uid(), l.name, "", l.price, l.cur, l.cat, l.type, l.e, l.sub)) }
    Sheet("📚 أصناف جاهزة (${Catalog.LIBF.size})", onClose) {
        Text("دوس على الصنف يتضاف لأصنافك ✓ — ودوسة تانية تشيله. ضغطة طويلة تعدّل السعر قبل ما تضيفه.", style = MaterialTheme.typography.bodySmall, color = p.mut)
        OutlinedTextField(q, { q = it }, placeholder = { Text("🔍 دوّر في الأصناف…") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(14.dp))
        val ql = q.trim().lowercase()
        Catalog.LIB.forEach { (g, l) -> val ls = l.filter { ql.isEmpty() || it.name.lowercase().contains(ql) }; if (ls.isEmpty()) return@forEach
            Row(Modifier.padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) { Text(g, style = MaterialTheme.typography.titleSmall, color = p.txt, modifier = Modifier.weight(1f)); SmallAction("＋ الكل") { ls.forEach { toggle(it, true) }; ui.toast("✓ اتضاف القسم كله") } }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp), maxItemsInEachRow = 3) {
                ls.forEach { li -> val mine = s.items.firstOrNull { it.nm == li.name }; val on = mine != null
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(if (on) p.acc.copy(.12f) else p.fg.copy(.04f)).border(1.dp, if (on) p.acc else p.line, RoundedCornerShape(15.dp))
                        .combinedClickable(onClick = { toggle(li) }, onLongClick = { ui.add = mine?.let { AddReq(mode = "item", type = it.tp, amount = it.pr, cur = it.cu, cat = it.ct, sub = it.sb, item = it.nm, place = it.pl, itemEditId = it.id, emoji = it.e) }
                            ?: AddReq(mode = "item", type = li.type, amount = li.price, cur = li.cur, cat = li.cat, sub = li.sub, item = li.name, emoji = li.e) }).padding(vertical = 9.dp, horizontal = 4.dp)) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(li.e, fontSize = 24.sp); Text(li.name, style = MaterialTheme.typography.labelMedium, color = p.txt, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.heightIn(min = 32.dp))
                            Num(Calc.fmt(mine?.pr ?: li.price) + " " + (if ((mine?.cu ?: li.cur) == "EGP") "ج.م" else "ر.س"), MaterialTheme.typography.labelSmall, p.mut)
                        }
                        Text(if (on) "✓" else "＋", style = MaterialTheme.typography.labelSmall, color = if (on) p.onAcc else p.mut, modifier = Modifier.align(Alignment.TopStart).size(20.dp).clip(RoundedCornerShape(10.dp)).background(if (on) p.acc else p.fg.copy(.07f)), textAlign = TextAlign.Center)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp)); GradButton("👌 تمام", onClick = onClose)
    }
}

/* ---------- can I buy it? ---------- */
@Composable fun BuySheet(c: Calc, onClose: () -> Unit) {
    val p = P; val s = c.s; var name by remember { mutableStateOf("") }; var price by remember { mutableStateOf("") }; var w by remember { mutableStateOf("now") }
    Sheet("🛍️ أقدر أشتري؟", onClose) {
        OutlinedTextField(name, { name = it }, placeholder = { Text("عاوز تشتري إيه؟ مثلاً: سماعة") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
        OutlinedTextField(price, { price = it }, placeholder = { Text("السعر بالريال") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(14.dp))
        Seg(listOf("now" to "🗓️ الشهر ده", "next" to "⏭️ الشهر الجاي"), w, Modifier.padding(top = 8.dp)) { w = it }
        val pr = price.toDoubleOrNull() ?: 0.0
        if (pr <= 0) { Text("اكتب السعر وأنا أقولك تأثيره على شهرك وادخارك وأهدافك.", style = MaterialTheme.typography.bodySmall, color = p.mut, modifier = Modifier.padding(top = 12.dp)); return@Sheet }
        val vb = c.varBudget; val sm = c.sums(c.monthTx(c.currentYM())); val varSp = Catalog.VAR_CATS.sumOf { sm.byCat[it] ?: 0.0 }; val room = maxOf(0.0, vb - varSp); val al = c.allowance()
        val lines = mutableListOf<String>(); val (v, col) = if (w == "now") when {
            vb <= 0 -> "🤔 حط ميزانية الأول عشان أقدر أحكم" to Color(0xFFFBBF24)
            pr <= room * .3 -> { lines += "هتاخد ${(pr / room * 100).roundToInt()}% من الباقي في مصروف الشهر."; "🟢 تقدر تشتريها" to Color(0xFF4ADE80) }
            pr <= room -> { al?.let { lines += "حدك اليومي هيبقى ${c.money(maxOf(0.0, (room - pr) / it.left))} بدل ${c.money(room / it.left)} لباقي الشهر." }; "🟡 تقدر… بس هتشد الحزام" to Color(0xFFFBBF24) }
            else -> { lines += "الباقي في مصروفك ${c.money(room)} بس. لو اشتريتها هتاكل ${c.money(pr - room)} من الادخار."; "🔴 مش الشهر ده" to Color(0xFFEF4444) }
        } else when { vb <= 0 -> "🤔 حط ميزانية الأول" to Color(0xFFFBBF24); pr <= vb * .25 -> { lines += "هتبقى ${(pr / vb * 100).roundToInt()}% من مصروف الشهر الجاي."; "🟢 خليها أول الشهر الجاي" to Color(0xFF4ADE80) }; else -> "🟡 الأحسن تحوّشلها" to Color(0xFFFBBF24) }
        s.goals.firstOrNull { it.tg > 0 && c.goalStats(it).rate > 0 }?.let { g -> lines += "لو اتدفعت من الادخار، هدف ${g.em} ${g.nm} هيتأخر حوالي ${maxOf(1, (pr / c.goalStats(g).rate * 30).roundToInt())} يوم." }
        if (s.salary > 0) lines += "⏱️ تمنها = ${Calc.fmt(pr / (s.salary / 208))} ساعة شغل من مرتبك."
        if (pr >= 100) lines += "⏳ قاعدة الـ 24 ساعة: لو لسه عاوزها بكرة بنفس الحماس، يبقى قرار صح."
        Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(col.copy(.1f)).border(1.dp, col.copy(.4f), RoundedCornerShape(18.dp)).padding(14.dp)) {
            Text(v, style = MaterialTheme.typography.titleMedium, color = col); Text("${name.ifBlank { "الحاجة دي" }} بـ ${c.money(pr)}", style = MaterialTheme.typography.bodyMedium, color = p.txt)
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = p.txt, modifier = Modifier.padding(top = 4.dp)) }
        }
        Insight("🐷 لو هتحوّشلها:\n" + listOf(200.0, 300.0, 500.0).joinToString("\n") { "• بعد ${ceil(pr / it).toInt()} شهر لو حطيت ${c.money(it)} كل شهر" })
    }
}

/* ---------- yearly fund ---------- */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun FundSheet(f: Fund?, onClose: () -> Unit) {
    val ui = LocalUi.current; val p = P; val s by Repo.settings.collectAsState()
    var name by remember { mutableStateOf(f?.nm ?: "") }; var e by remember { mutableStateOf(f?.em ?: "✈️") }
    var amt by remember { mutableStateOf(f?.am?.let { Calc.fmt(it).replace(",", "") } ?: "") }; var due by remember { mutableStateOf(f?.du ?: "") }; var sure by remember { mutableStateOf(false) }
    Sheet(if (f != null) "✏️ تعديل الصندوق" else "🗓️ صندوق جديد", onClose) {
        if (f == null) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(Catalog.FUND_PRESETS) { x -> Pill("${x.e} ${x.name}", name == x.name) { name = x.name; e = x.e; amt = Calc.fmt(x.amount).replace(",", "") } } }
        OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(14.dp))
        FlowRow(Modifier.padding(top = 8.dp), maxItemsInEachRow = 8) { Catalog.FUND_EMOJIS.forEach { em -> Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(10.dp)).background(if (em == e) p.acc.copy(.2f) else Color.Transparent).clickable { e = em }, contentAlignment = Alignment.Center) { Text(em, fontSize = 21.sp) } } }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(amt, { amt = it }, label = { Text("المبلغ (ريال)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp))
            OutlinedTextField(due, { due = it }, label = { Text("الميعاد yyyy-mm-dd") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp))
        }
        LazyRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(listOf(3L, 6L, 9L, 12L)) { m -> Pill("بعد $m شهور", false) { due = java.time.LocalDate.now().plusMonths(m).toString() } } }
        Spacer(Modifier.height(12.dp))
        GradButton("💾 احفظ الصندوق") { val a = amt.toDoubleOrNull() ?: 0.0; if (name.isBlank() || a <= 0) { ui.toast("✋ اكتب الاسم والمبلغ"); return@GradButton }
            val nf = Fund(f?.id ?: Repo.uid(), name.trim(), e, a, due.trim()); Repo.setFunds(if (f != null) s.funds.map { if (it.id == f.id) nf else it } else s.funds + nf); ui.celebrate = e; onClose() }
        if (f != null) { Spacer(Modifier.height(6.dp)); GhostButton(if (sure) "⚠️ متأكد؟ دوس تاني" else "🗑️ امسح الصندوق", color = Color(0xFFFCA5A5)) { if (!sure) sure = true else { Repo.setFunds(s.funds.filter { it.id != f.id }); onClose() } } }
    }
}

/* ---------- achievements ---------- */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun AchSheet(c: Calc, onClose: () -> Unit) {
    val p = P; val g = c.grade(); val lv = c.level(); val b = c.badges()
    Sheet("🏆 إنجازاتي", onClose) {
        Text(g.letter, style = MaterialTheme.typography.displaySmall.copy(brush = p.grad, fontSize = 64.sp, textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
        Text("تقييم ${c.monthLabel(c.currentYM())} · ${g.score}/100", style = MaterialTheme.typography.bodySmall, color = p.mut, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        g.parts.forEach { (n, v, mx) -> Row(Modifier.padding(top = 10.dp)) { Text(n, style = MaterialTheme.typography.bodyMedium, color = p.txt, modifier = Modifier.weight(1f)); Num("${v.roundToInt()}/$mx", MaterialTheme.typography.labelLarge) }
            ProgressBar((v / mx).toFloat(), p.grad, Modifier.padding(top = 4.dp)) }
        Insight("${lv.e} مستوى ${lv.idx + 1} — ${lv.name} · ${lv.xp} نقطة\nالنقط بتيجي من: التسجيل كل يوم، الأيام تحت الحد، وتحقيق ادخار الشهر.")
        Text("🏅 الشارات (${b.count { it.on }}/${b.size})", style = MaterialTheme.typography.titleSmall, color = p.txt, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
            b.forEach { x -> Column(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(p.fg.copy(.04f)).border(1.dp, if (x.on) p.acc.copy(.5f) else p.line, RoundedCornerShape(15.dp)).padding(vertical = 10.dp, horizontal = 4.dp)
                .then(if (x.on) Modifier else Modifier.alpha(.4f)), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(x.e, fontSize = 30.sp); Text(x.n, style = MaterialTheme.typography.labelMedium, color = p.txt, textAlign = TextAlign.Center); Text(x.d, style = MaterialTheme.typography.labelSmall, color = p.mut, textAlign = TextAlign.Center, maxLines = 2) } }
        }
        Text("📊 ملخص آخر 7 أيام", style = MaterialTheme.typography.titleSmall, color = p.txt, modifier = Modifier.padding(top = 16.dp))
        WeekBody(c, c.week(::txTitle))
    }
}

/* ---------- paste a bank SMS ---------- */
@Composable fun PasteSheet(onClose: () -> Unit) {
    val ui = LocalUi.current; var t by remember { mutableStateOf("") }
    Sheet("📋 رسالة البنك", onClose) {
        Text("انسخ رسالة البنك والصقها هنا — وأنا أطلّع المبلغ والمحل.", style = MaterialTheme.typography.bodySmall, color = P.mut)
        OutlinedTextField(t, { t = it }, minLines = 4, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(14.dp))
        Spacer(Modifier.height(10.dp))
        GradButton("🔍 اقرا الرسالة") { if (!SmsReader.addManual(t)) { ui.toast("🤔 مش لاقي مبلغ في الرسالة دي"); return@GradButton }
            onClose(); ui.tab = "home"; Repo.settings.value.smsPending.firstOrNull()?.let { ui.add = smsReq(it, Repo.settings.value) } }
    }
}
