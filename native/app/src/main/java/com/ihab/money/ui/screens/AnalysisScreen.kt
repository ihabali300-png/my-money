package com.ihab.money.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ihab.money.domain.*
import com.ihab.money.ui.*
import com.ihab.money.ui.components.*
import com.ihab.money.ui.theme.P
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

@Composable
fun AnalysisScreen(c: Calc) {
    val ui = LocalUi.current; val p = P; val ym = ui.ym ?: c.currentYM()
    val list = c.monthTx(ym); val sm = c.sums(list)
    val ents = sm.byCat.entries.sortedByDescending { it.value }
    fun col(k: Int) = if (k == 0) p.acc else Color(Catalog.COLORS[(k - 1) % Catalog.COLORS.size])
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                SmallIcon("›") { ui.ym = ym.prev() }
                Text("📊 ${c.monthLabel(ym)}", style = MaterialTheme.typography.titleMedium, color = p.txt, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                SmallIcon("‹") { ui.ym = ym.next() }
            }
        }
        item {
            AppCard {
                Text("🍩 صرفت فين؟", style = MaterialTheme.typography.titleSmall, color = p.txt); Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Donut(ents.mapIndexed { k, e -> col(k) to e.value }) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("المصروف", style = MaterialTheme.typography.labelSmall, color = p.mut); Num(Calc.fmt(c.toDisp(sm.out)), MaterialTheme.typography.titleMedium) }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (ents.isEmpty()) Text("لسه مفيش مصاريف الشهر ده", style = MaterialTheme.typography.bodySmall, color = p.mut)
                        ents.forEachIndexed { k, e -> val ct = Catalog.cat(e.key)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(col(k))); Spacer(Modifier.width(6.dp))
                                Text("${ct.e} ${ct.n}", style = MaterialTheme.typography.labelMedium, color = p.txt, modifier = Modifier.weight(1f), maxLines = 1)
                                Num("${(e.value / sm.out * 100).roundToInt()}%", MaterialTheme.typography.labelMedium, p.mut)
                            }
                        }
                    }
                }
                Insight(if (ents.isNotEmpty()) "🏆 أكتر قسم: ${Catalog.cat(ents[0].key).let { it.e + " " + it.n }} — ${c.money(ents[0].value)}" else "سجّل أول مصروف وهتلاقي التحليل هنا ✨")
            }
        }
        item {
            AppCard {
                Text("🏷️ أكتر أصناف صرفت عليها", style = MaterialTheme.typography.titleSmall, color = p.txt); Spacer(Modifier.height(8.dp))
                val bi = list.filter { it.type == "out" }.groupBy { txTitle(it) }.map { (k, l) -> Triple(k, l, l.sumOf { c.sar(it) }) }.sortedByDescending { it.third }.take(6)
                if (bi.isEmpty()) Text("سمّي الأصناف وانت بتسجّل وهتشوف هنا بتصرف على إيه بالظبط 🍔☕", style = MaterialTheme.typography.bodySmall, color = p.mut)
                val mx = bi.firstOrNull()?.third ?: 1.0
                bi.forEach { (n, l, v) ->
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${txIcon(l[0], c.s.items)} $n", style = MaterialTheme.typography.bodyMedium, color = p.txt, modifier = Modifier.weight(1f), maxLines = 1)
                        Text("×${l.size}  ", style = MaterialTheme.typography.labelSmall, color = p.mut); Num(c.money(v), MaterialTheme.typography.labelLarge)
                    }
                    ProgressBar((v / mx).toFloat(), p.grad, Modifier.padding(top = 4.dp))
                }
                val pl = list.filter { it.type == "out" && it.place.isNotBlank() }.groupBy { it.place }.mapValues { e -> e.value.sumOf { c.sar(it) } }.entries.sortedByDescending { it.value }.take(3)
                if (pl.isNotEmpty()) Insight("🏪 أكتر محلات: " + pl.joinToString("، ") { "${it.key} (${c.money(it.value)})" })
            }
        }
        item {
            AppCard {
                Text("📅 الصرف يوم بيوم", style = MaterialTheme.typography.titleSmall, color = p.txt); Spacer(Modifier.height(10.dp))
                val (a, b) = c.range(ym); val days = ChronoUnit.DAYS.between(a, b).toInt() + 1; val arr = DoubleArray(days)
                list.filter { it.type == "out" }.forEach { t -> val k = ChronoUnit.DAYS.between(a, java.time.LocalDate.parse(t.date)).toInt(); if (k in 0 until days) arr[k] += c.sar(t) }
                val nowK = ChronoUnit.DAYS.between(a, c.now).toInt(); val passed = nowK.coerceIn(0, days - 1) + 1
                val avg = arr.take(passed).sum() / passed; val mx = (arr.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
                var go by remember { mutableStateOf(false) }; LaunchedEffect(ym) { go = true }
                val k by animateFloatAsState(if (go) 1f else 0f, tween(800), label = "bars")
                val acc = p.acc; val out = p.outC; val mut = p.mut
                Canvas(Modifier.fillMaxWidth().height(140.dp)) {
                    val w = size.width / days; val base = size.height - 10f
                    arr.forEachIndexed { i, v -> val h = (v / mx * (size.height - 20)).toFloat() * k
                        val x = size.width - (i + 1) * w + 1   // RTL: day 1 on the right
                        drawRoundRect(if (i == nowK) acc else if (v > avg * 1.5 && v > 0) out else acc.copy(.45f), Offset(x, base - h), Size((w - 2).coerceAtLeast(1f), h), androidx.compose.ui.geometry.CornerRadius(3f)) }
                    val ay = base - (avg / mx * (size.height - 20)).toFloat()
                    drawLine(Color(0xFFFBBF24), Offset(0f, ay), Offset(size.width, ay), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
                    drawLine(mut.copy(.4f), Offset(0f, base), Offset(size.width, base), 2f)
                }
                val maxK = arr.indices.maxByOrNull { arr[it] } ?: 0; val md = a.plusDays(maxK.toLong())
                Insight(if (sm.out > 0) "〰️ متوسطك اليومي ${c.money(avg)} · أعلى يوم ${md.dayOfMonth}/${md.monthValue} بـ ${c.money(arr[maxK])}\n🔴 الأيام الحمرا أعلى من المتوسط بكتير" else "مفيش صرف لسه 👌")
            }
        }
        item {
            AppCard {
                Text("⚖️ مقارنة بالشهر اللي فات", style = MaterialTheme.typography.titleSmall, color = p.txt)
                val c0 = c.sums(c.monthTx(ym.prev()))
                @Composable fun line(l: String, a1: Double, b1: Double, goodUp: Boolean) {
                    val up = a1 >= b1; val good = if (goodUp) up else !up; val d = if (b1 > 0) ((a1 - b1) / b1 * 100).roundToInt() else 0
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(l, style = MaterialTheme.typography.bodyMedium, color = p.txt); Text("الشهر اللي فات ${c.money(b1)}", style = MaterialTheme.typography.labelSmall, color = p.mut) }
                        Column(horizontalAlignment = Alignment.End) { Num(c.money(a1), MaterialTheme.typography.titleSmall)
                            Num(if (b1 == 0.0) "—" else (if (up) "▲ " else "▼ ") + "${kotlin.math.abs(d)}%", MaterialTheme.typography.labelSmall, if (b1 == 0.0) p.mut else if (good) p.inC else p.outC) }
                    }
                }
                line("💸 المصروف", sm.out, c0.out, false); line("💵 الدخل", sm.inc, c0.inc, true); line("🧮 الصافي", sm.inc - sm.out, c0.inc - c0.out, true)
            }
        }
    }
}
