package com.ihab.money.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ihab.money.data.Repo
import com.ihab.money.data.Tx
import com.ihab.money.domain.*
import com.ihab.money.ui.*
import com.ihab.money.ui.components.*
import com.ihab.money.ui.theme.P
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogScreen(c: Calc) {
    val ui = LocalUi.current; val p = P
    var q by remember { mutableStateOf("") }; var f by remember { mutableStateOf("month") }; var type by remember { mutableStateOf("all") }
    val ym = c.currentYM()
    val (a, b) = when (f) {
        "month" -> c.range(ym).let { it.first.toString() to it.second.toString() }
        "prev" -> c.range(ym.prev()).let { it.first.toString() to it.second.toString() }
        "7" -> c.now.minusDays(6).toString() to c.today
        else -> "0000" to "9999"
    }
    val ql = q.trim().lowercase()
    val list = c.tx.filter { it.date in a..b && (type == "all" || it.type == type) && (ql.isEmpty() || "${Catalog.cat(it.cat).n} ${it.item} ${it.place} ${it.note} ${it.amount}".lowercase().contains(ql)) }
        .sortedWith(compareByDescending<Tx> { it.date }.thenByDescending { it.created })
    val sm = c.sums(list)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp)) {
        item {
            Text("📜 السجل", style = MaterialTheme.typography.titleMedium, color = p.txt, modifier = Modifier.padding(bottom = 8.dp))
            OutlinedTextField(q, { q = it }, placeholder = { Text("🔍 دوّر بالصنف أو المحل أو المبلغ") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
            LazyRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("month" to "الشهر ده", "prev" to "الشهر اللي فات", "7" to "٧ أيام", "all" to "الكل")) { (k, l) -> Pill(l, f == k) { f = k } }
            }
            LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("all" to "الكل", "out" to "➖ مصروف", "in" to "➕ دخل")) { (k, l) -> Pill(l, type == k) { type = k } }
            }
            Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cell("💵", "دخل", c.money(sm.inc), Modifier.weight(1f), p.inC); Cell("💸", "مصروف", c.money(sm.out), Modifier.weight(1f), p.outC); Cell("🧾", "عدد", "${list.size}", Modifier.weight(1f), p.txt)
            }
            if (list.isEmpty()) Empty("📭", "مفيش حاجة هنا")
            else Text("💡 اسحب الحركة يمين أو شمال عشان تمسحها", style = MaterialTheme.typography.labelSmall, color = p.mut, modifier = Modifier.padding(bottom = 4.dp))
        }
        var last = ""
        list.forEach { t ->
            if (t.date != last) { val d = t.date; last = d; item(key = "h$d") { Text(c.dayName(d), style = MaterialTheme.typography.labelLarge, color = p.acc, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)) } }
            item(key = t.id) {
                val st = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
                    if (v != SwipeToDismissBoxValue.Settled) { Repo.deleteTx(t.id)
                        ui.scope.launch { ui.snack.currentSnackbarData?.dismiss(); if (ui.snack.showSnackbar("🗑️ اتمسح «${txTitle(t)}»", "تراجع", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) Repo.saveTx(t, true) }
                        true } else false })
                SwipeToDismissBox(st, backgroundContent = {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(Color(0xFFEF4444).copy(.85f)).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterEnd) { Text("🗑️ مسح", color = Color.White, style = MaterialTheme.typography.labelLarge) }
                }) {
                    Box(Modifier.clip(RoundedCornerShape(14.dp)).background(p.card)) { TxRow(c, t) { ui.add = editReq(t) } }
                }
            }
        }
    }
}
