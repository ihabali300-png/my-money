package com.ihab.money.ui.sheets

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.ihab.money.data.*
import com.ihab.money.domain.*
import com.ihab.money.ui.*
import com.ihab.money.ui.components.*
import com.ihab.money.ui.theme.P
import kotlin.math.abs

private data class Row1(val name: String, val price: Double, val cat: String, val on: Boolean = true)

/** Photo of a receipt -> every line with its price -> one tap records them all. */
@Composable
fun ReceiptSheet(uri: String, c: Calc, onClose: () -> Unit) {
    val ui = LocalUi.current; val p = P; val ctx = LocalContext.current; val s by Repo.settings.collectAsState()
    var key by remember { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var askKey by remember { mutableStateOf(false) }
    var res by remember { mutableStateOf<Receipt?>(null) }
    var rows by remember { mutableStateOf(listOf<Row1>()) }

    LaunchedEffect(attempt) {
        val k = Repo.settings.value.aiKey
        val demo = uri == "demo"
        if (!demo && k.isBlank()) { askKey = true; return@LaunchedEffect }
        askKey = false; error = null; res = null
        try {
            val r = if (demo) Receipt("بنده", null, 58.5, listOf(RLine("حليب طازج ×2", 14.0, "grocery"), RLine("خبز", 6.5, "grocery"), RLine("جبنة بيضاء", 23.0, "grocery"), RLine("مناديل", 15.0, "other")))
                    else ReceiptAi.read(ctx, Uri.parse(uri), k)
            res = r; rows = r.lines.map { Row1(it.name, it.price, it.cat) }
        } catch (e: ReceiptAi.Fail) { error = e.message; askKey = e.badKey }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { error = "مقدرتش أقرا الصورة، جرّب تاني" }
    }

    fun totalOnly() {
        try {
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(InputImage.fromFilePath(ctx, Uri.parse(uri)))
                .addOnSuccessListener { t -> val (a, pl) = Parsers.receipt(t.text)
                    if (a == null) ui.toast("⚠️ مقدرتش ألاقي الإجمالي، اكتبه بإيدك")
                    onClose(); ui.add = AddReq(amount = a ?: 0.0, place = pl) }
                .addOnFailureListener { ui.toast("⚠️ مقدرتش أقرا الصورة") }
        } catch (e: Exception) { ui.toast("⚠️ مقدرتش أفتح الصورة") }
    }

    Sheet("🧾 الفاتورة", onClose) {
        error?.let { Insight("⚠️ $it") }
        val r = res
        if (askKey) {
            Text("عشان أقرا الأصناف العربي محتاج مفتاح Gemini مجاني، بتحطه مرة واحدة بس. صورة الفاتورة بتتبعت لجوجل، وفي الخطة المجانية ممكن يستخدموها لتحسين خدماتهم.", style = MaterialTheme.typography.bodySmall, color = p.mut)
            Spacer(Modifier.height(10.dp))
            GhostButton("🔑 افتح صفحة المفتاح", color = p.acc) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))) } }
            OutlinedTextField(key, { key = it }, label = { Text("الصق المفتاح هنا") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.height(10.dp))
            GradButton("احفظ واقرا الفاتورة", enabled = key.isNotBlank()) { Repo.update { it.copy(aiKey = key.trim()) }; attempt++ }
            Spacer(Modifier.height(8.dp)); GhostButton("اقرا الإجمالي بس من غير مفتاح") { totalOnly() }
        } else if (r == null) {
            if (error == null) { LinearProgressIndicator(Modifier.fillMaxWidth(), color = p.acc); Text("📷 بقرا الأصناف…", style = MaterialTheme.typography.bodyMedium, color = p.txt, modifier = Modifier.padding(top = 10.dp)) }
            else { Spacer(Modifier.height(10.dp)); GradButton("🔄 جرّب تاني") { attempt++ }; Spacer(Modifier.height(8.dp)); GhostButton("اقرا الإجمالي بس") { totalOnly() } }
        } else if (rows.isEmpty()) {
            Empty("🤔", "مالقيتش أصناف، صوّر الفاتورة كاملة في نور كويس")
        } else {
            val date = r.date?.takeIf { it <= c.today } ?: c.today
            Text(listOf(r.place, c.dayName(date)).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.labelLarge, color = p.acc)
            Text("دوس على الصنف تشيله، وعلى السعر أو القسم تغيّره.", style = MaterialTheme.typography.labelSmall, color = p.mut)
            fun set(i: Int, f: (Row1) -> Row1) { rows = rows.mapIndexed { n, x -> if (n == i) f(x) else x } }
            rows.forEachIndexed { i, x ->
                Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.fg.copy(if (x.on) .06f else .02f)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).clickable { val o = Catalog.OUT; set(i) { r0 -> r0.copy(cat = o[(o.indexOfFirst { it.id == r0.cat } + 1) % o.size].id) } }, contentAlignment = Alignment.Center) { Text(Catalog.cat(x.cat).e) }
                    Column(Modifier.weight(1f).heightIn(min = 48.dp).clickable { set(i) { it.copy(on = !it.on) } }.padding(horizontal = 6.dp), verticalArrangement = Arrangement.Center) {
                        Text((if (x.on) "✅ " else "⬜ ") + x.name, style = MaterialTheme.typography.titleSmall, color = if (x.on) p.txt else p.mut)
                        Text(Catalog.cat(x.cat).n, style = MaterialTheme.typography.labelSmall, color = p.mut)
                    }
                    Pill("✏️ ${Calc.fmt(x.price)}", false) { ui.pick = PickReq("سعر ${x.name}", x.price, true) { v -> if (v > 0) set(i) { it.copy(price = v) } } }
                }
            }
            val chosen = rows.filter { it.on }; val sum = chosen.sumOf { it.price }
            val all = rows.sumOf { it.price }; val diff = r.total - all
            Insight("مجموع اللي اخترته ${Calc.fmt(sum)} ر.س" + if (r.total > 0) " · إجمالي الفاتورة ${Calc.fmt(r.total)}" else "")
            if (r.total > 0 && abs(diff) >= 0.5) {
                if (diff > 0) { Spacer(Modifier.height(8.dp)); GhostButton("＋ ضيف الفرق ${Calc.fmt(diff)} (ضريبة أو صنف ناقص)", color = p.warn) { rows = rows + Row1("فرق الفاتورة", diff, "other") } }
                else Text("⚠️ مجموع الأصناف أكبر من الإجمالي، راجع الأسعار (ممكن فيه خصم).", style = MaterialTheme.typography.labelMedium, color = p.warn, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(12.dp))
            GradButton("✅ سجّل ${chosen.size} أصناف", enabled = chosen.isNotEmpty()) {
                chosen.forEach { x -> Saver.saveTx(AddReq(), Tx(Repo.uid(), "out", x.price, "SAR", x.cat, x.name, r.place, "", "", date, Repo.nowIso()), false, ui, ctx) }
                ui.toast("💸 اتسجل ${chosen.size} أصناف بـ ${Calc.fmt(sum)} ر.س"); ui.celebrate = "🧾"; onClose()
            }
        }
    }
}
