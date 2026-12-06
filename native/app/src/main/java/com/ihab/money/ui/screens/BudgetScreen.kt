package com.ihab.money.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
fun BudgetScreen(c: Calc) {
    val ui = LocalUi.current; val p = P; val s = c.s; val ym = c.currentYM(); val sm = c.sums(c.monthTx(ym))
    var plansOpen by remember { mutableStateOf(s.budget.isEmpty()) }; var limitsOpen by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(6.dp))
            AppCard {
                Text("📈 ماشي إزاي الشهر ده؟", style = MaterialTheme.typography.titleSmall, color = p.txt)
                val rows = Catalog.OUT.filter { (s.budget[it.id] ?: 0.0) > 0 || sm.byCat.containsKey(it.id) }
                if (rows.isEmpty()) Empty("🎯", "لسه مفيش ميزانية — افتح «ميزانيات جاهزة» واختار واحدة")
                rows.forEach { ct -> val lim = s.budget[ct.id] ?: 0.0; val sp = sm.byCat[ct.id] ?: 0.0; val f = if (lim > 0) sp / lim else 1.0
                    Column(Modifier.padding(top = 12.dp)) {
                        Row { Text("${ct.e} ${ct.n}", style = MaterialTheme.typography.bodyMedium, color = p.txt, modifier = Modifier.weight(1f)); Num("${c.money(sp)} / ${if (lim > 0) c.money(lim) else "—"}", MaterialTheme.typography.labelLarge) }
                        Spacer(Modifier.height(5.dp)); ProgressBar(f.toFloat(), barBrush(f, lim > 0))
                        if (lim > 0 && f >= 1) Text("🚨 عدّيت الحد بـ ${c.money(sp - lim)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFCA5A5))
                        else if (lim > 0 && f >= .8) Text("⚠️ قربت تخلص", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFDE68A))
                    }
                }
            }
        }
        item {
            Fold("📋 ميزانيات جاهزة", plansOpen, { plansOpen = it }) {
                Row { Cell("💼", "المرتب", Calc.fmt(s.salary), Modifier.width(120.dp)) { ui.pick = PickReq("💼 المرتب (ريال)", s.salary) { v -> Repo.update { it.copy(salary = v) } } } }
                var edits by remember { mutableStateOf(mapOf<String, Map<String, Double>>()) }
                var open by remember { mutableStateOf<String?>(null) }
                Catalog.PLANS.forEach { (id, name, save) ->
                    val b = edits[id] ?: c.genPlan(save); val tot = b.values.sum(); val diff = s.salary - tot; val perDay = (b["food"] ?: 0.0) / 30; val rate = if (s.salary > 0) ((b["savings"] ?: 0.0) / s.salary * 100).roundToInt() else 0
                    val (lvl, lc) = when { perDay >= 35 -> "سهلة" to Color(0xFF4ADE80); perDay >= 22 -> "متوسطة" to Color(0xFFFBBF24); else -> "صعبة 🍳" to Color(0xFFFB7185) }
                    Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.fg.copy(.04f)).border(1.dp, if (open == id) p.acc else p.line, RoundedCornerShape(18.dp)).animateContentSize()) {
                        Row(Modifier.fillMaxWidth().clickable { open = if (open == id) null else id }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("$name — ادخار $rate%", style = MaterialTheme.typography.titleSmall, color = p.txt)
                                Row(verticalAlignment = Alignment.CenterVertically) { Text("🍔 أكل ${Calc.fmt(perDay)} ريال في اليوم · ", style = MaterialTheme.typography.labelSmall, color = p.mut); Text(lvl, style = MaterialTheme.typography.labelSmall, color = lc) }
                            }
                            Num(Calc.fmt(b["savings"] ?: 0.0), MaterialTheme.typography.titleMedium, p.acc)
                        }
                        if (open == id) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
                                b.keys.forEach { k -> val ct = Catalog.cat(k); Cell(ct.e, ct.n, Calc.fmt(b[k] ?: 0.0), Modifier.weight(1f)) { ui.pick = PickReq("${ct.e} ${ct.n} (ريال)", b[k] ?: 0.0) { v -> edits = edits + (id to (b + (k to v))) } } }
                            }
                            Insight(when { diff.roundToInt() == 0 -> "✅ المجموع = المرتب بالظبط"; diff > 0 -> "💡 فاضل ${Calc.fmt(diff)} ريال مش متوزع"; else -> "⚠️ زيادة ${Calc.fmt(-diff)} ريال عن المرتب" })
                            Spacer(Modifier.height(10.dp))
                            GradButton("✅ طبّق الميزانية دي") { Repo.setBudget(b.filterValues { it > 0 }); ui.celebrate = "🎯"; ui.toast("🎯 اتطبّقت ميزانية «$name»"); plansOpen = false; open = null }
                        }
                    }
                }
            }
        }
        item {
            Fold("✏️ حدود الأقسام (ريال)", limitsOpen, { limitsOpen = it }) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
                    Catalog.OUT.forEach { ct -> Cell(ct.e, ct.n, Calc.fmt(s.budget[ct.id] ?: 0.0), Modifier.weight(1f)) {
                        if (ct.id == "family" && c.egTotal() > 0) { ui.toast("🇪🇬 ميزانية مصر بتتحسب من بنودها"); ui.tab = "egypt" }
                        else ui.pick = PickReq("${ct.e} ${ct.n} (ريال)", s.budget[ct.id] ?: 0.0) { v -> Repo.setBudget((s.budget + (ct.id to v)).filterValues { it > 0 }) } } }
                }
                Insight("🎯 إجمالي الميزانية: ${Calc.fmt(c.budgetTotal)} ر.س" + if (s.rate > 0) " (≈ ${Calc.fmt(c.budgetTotal * s.rate)} ج.م)" else "")
            }
        }
        item {
            AppCard {
                Text("🔁 المتكرر كل شهر", style = MaterialTheme.typography.titleSmall, color = p.txt)
                Text("التطبيق بيكتشفه لوحده من مصاريفك وبيفكّرك قبل ميعاده.", style = MaterialTheme.typography.labelSmall, color = p.mut)
                val r = c.recurring { txIcon(it, s.items) }
                if (r.isEmpty()) Text("لسه بدري — بعد شهرين من التسجيل هيطلعلك هنا الإيجار والنت والاشتراكات.", style = MaterialTheme.typography.bodySmall, color = p.mut, modifier = Modifier.padding(top = 8.dp))
                r.forEach { x -> Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(x.e, fontSize = 24.sp); Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) { Text(x.name, style = MaterialTheme.typography.titleSmall, color = p.txt); Text("حوالي ${c.money(x.amount)} · يوم ${x.dom} في الشهر", style = MaterialTheme.typography.labelSmall, color = p.mut) }
                    Text(if (x.paid) "✅ اتدفع" else when (x.days) { 0 -> "النهارده"; 1 -> "بكرة"; else -> "بعد ${x.days} يوم" }, style = MaterialTheme.typography.labelMedium,
                        color = if (x.paid) p.inC else if (x.days <= 2) Color(0xFFFBBF24) else p.txt, modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(p.fg.copy(.07f)).padding(horizontal = 10.dp, vertical = 4.dp))
                } }
            }
        }
        item {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) { Text("🗓️ صناديق الحاجات السنوية", style = MaterialTheme.typography.titleSmall, color = p.txt, modifier = Modifier.weight(1f)); SmallAction("＋ صندوق") { ui.fundNew = true } }
                Text("حاجة جاية (تذكرة مصر، تجديد الإقامة…) بتتقسم على الشهور عشان لما ييجي ميعادها تلاقي فلوسها.", style = MaterialTheme.typography.labelSmall, color = p.mut)
                if (s.funds.isEmpty()) Text("مفيش صناديق لسه — دوس «＋ صندوق» واختار من الجاهز.", style = MaterialTheme.typography.bodySmall, color = p.mut, modifier = Modifier.padding(top = 8.dp))
                s.funds.forEach { f -> val st = c.fundStats(f); val fr = if (f.am > 0) st.saved / f.am else 0.0
                    Column(Modifier.padding(top = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Text("${f.em} ${f.nm}", style = MaterialTheme.typography.titleSmall, color = p.txt, modifier = Modifier.weight(1f)); Num("${Calc.fmt(st.saved)} / ${Calc.fmt(f.am)} ر.س", MaterialTheme.typography.labelMedium, p.mut); Spacer(Modifier.width(6.dp)); SmallAction("✏️") { ui.fundSheet = f } }
                        Spacer(Modifier.height(5.dp)); ProgressBar(fr.toFloat(), p.grad)
                        Text(if (st.left <= 0) "🎉 الصندوق اكتمل!" else "📅 ${if (f.du.isNotBlank()) f.du else "من غير ميعاد"} · محتاج ${c.money(st.monthly)} في الشهر (${st.months} شهر)", style = MaterialTheme.typography.labelSmall, color = p.mut, modifier = Modifier.padding(top = 4.dp))
                        if (st.left > 0) { if (st.thisM >= st.monthly) Text("✅ قسط الشهر اتحط", style = MaterialTheme.typography.labelSmall, color = p.inC)
                            else { Spacer(Modifier.height(4.dp)); SmallAction("＋ حط قسط الشهر") { ui.add = AddReq(amount = maxOf(0.0, st.monthly - st.thisM), cat = "savings", item = "صندوق " + f.nm) } } }
                    }
                }
                if (s.funds.isNotEmpty()) Insight("🗓️ مجموع أقساط الصناديق: ${c.money(s.funds.sumOf { c.fundStats(it).monthly })} في الشهر")
            }
        }
        item {
            AppCard {
                Text("🏆 أهدافي", style = MaterialTheme.typography.titleSmall, color = p.txt)
                Text("الهدف بيتملي من المبالغ اللي بتسجلها في قسمه (ادخار، العمارة، الخطوبة).", style = MaterialTheme.typography.labelSmall, color = p.mut)
                s.goals.forEach { g -> val st = c.goalStats(g); val fr = if (g.tg > 0) st.saved / g.tg else 0.0
                    Column(Modifier.padding(top = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Text("${g.em} ${g.nm}", style = MaterialTheme.typography.titleSmall, color = p.txt, modifier = Modifier.weight(1f)); Num("${Calc.fmt(st.saved)} / ${if (g.tg > 0) Calc.fmt(g.tg) else "؟"}", MaterialTheme.typography.labelMedium, p.mut); Spacer(Modifier.width(6.dp))
                            SmallAction("🎯 الهدف") { ui.pick = PickReq("${g.em} ${g.nm} (ريال)", g.tg) { v -> Repo.setGoals(s.goals.map { if (it.id == g.id) it.copy(target = v) else it }) } } }
                        Spacer(Modifier.height(5.dp)); ProgressBar(fr.toFloat(), p.grad)
                        Text(when { g.tg <= 0 -> "حط رقم الهدف وأنا أحسبلك هتوصل إمتى"; st.left <= 0 -> "🎉 وصلت للهدف!"; st.eta != null -> "⏳ على معدلك (${c.money(st.rate)} في الشهر) هتوصل بعد ${st.eta} شهر"; else -> "سجّل مبالغ في قسم ${Catalog.cat(g.ct).let { it.e + " " + it.n }} عشان الهدف يتملي" },
                            style = MaterialTheme.typography.labelSmall, color = p.mut, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable fun Fold(title: String, open: Boolean, onToggle: (Boolean) -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = P
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.card).border(1.dp, if (open) p.acc.copy(.5f) else p.line, RoundedCornerShape(22.dp)).animateContentSize()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onToggle(!open) }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = p.txt, modifier = Modifier.weight(1f)); Text(if (open) "▴" else "▾", color = p.mut, fontSize = 18.sp)
        }
        if (open) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), content = content)
    }
}
