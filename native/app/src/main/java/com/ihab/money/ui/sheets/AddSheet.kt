package com.ihab.money.ui.sheets

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.ihab.money.data.*
import com.ihab.money.domain.*
import com.ihab.money.ui.*
import com.ihab.money.ui.components.*
import com.ihab.money.ui.theme.P
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

private data class Sug(val name: String, val place: String, val price: Double, val cur: String, val cat: String?, val sub: String, val e: String?)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddSheet(r: AddReq, c: Calc, onClose: () -> Unit) {
    val ui = LocalUi.current; val p = P; val ctx = LocalContext.current; val s = c.s
    val isItem = r.mode == "item"
    var type by remember { mutableStateOf(r.type) }
    var amt by remember { mutableStateOf(if (r.amount > 0) Calc.fmt(r.amount).replace(",", "") else "0") }
    var cur by remember { mutableStateOf(r.cur) }
    var cat by remember { mutableStateOf(r.cat) }
    var sub by remember { mutableStateOf(r.sub.ifBlank { if (r.cat == "family") s.egypt.list.firstOrNull()?.id ?: "" else "" }) }
    var item by remember { mutableStateOf(r.item) }
    var place by remember { mutableStateOf(r.place) }
    var note by remember { mutableStateOf(r.note) }
    var date by remember { mutableStateOf(r.date ?: c.today) }
    var star by remember { mutableStateOf(false) }
    var emoji by remember { mutableStateOf(r.emoji) }
    var more by remember { mutableStateOf(isItem) }
    var ocr by remember { mutableStateOf<String?>(null) }
    var showCam by remember { mutableStateOf(false) }
    var datePick by remember { mutableStateOf(false) }
    var sure by remember { mutableStateOf(false) }
    var needCat by remember { mutableStateOf(false) }

    fun applyVoice(text: String) {
        val v = Parsers.voice(text, s.items, c.tx.map { it.place }, s.placeMap)
        type = v.type; v.amount?.let { amt = Calc.fmt(it).replace(",", "") }; cur = v.cur; v.cat?.let { cat = it }; if (v.sub.isNotBlank()) sub = v.sub
        item = v.item; if (v.place.isNotBlank()) place = v.place; ui.toast("🎙️ «$text»")
    }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val l = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        if (res.resultCode == Activity.RESULT_OK && !l.isNullOrEmpty()) applyVoice(l[0]) else ui.toast("🎙️ مسمعتش حاجة، جرّب تاني")
    }
    fun startVoice() = try { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG").putExtra(RecognizerIntent.EXTRA_PROMPT, "قول الصنف والمبلغ… مثلاً: برجر هرفي خمسة وعشرين")) } catch (e: Exception) { ui.toast("⚠️ الموبايل مفيهوش خدمة التعرف على الصوت") }
    LaunchedEffect(Unit) { if (r.voice) startVoice() }

    fun runOcr(uri: Uri) {
        ocr = "📷 بقرا الإيصال…"
        try {
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(InputImage.fromFilePath(ctx, uri))
                .addOnSuccessListener { t -> val (a, pl) = Parsers.receipt(t.text)
                    a?.let { amt = Calc.fmt(it).replace(",", "") }; if (pl.isNotBlank() && place.isBlank()) place = pl
                    Parsers.guessPlace(pl, s.placeMap).cat?.let { if (cat == null) cat = it }
                    ocr = if (a != null) "✅ لقيت المبلغ ${Calc.fmt(a)}${if (pl.isNotBlank()) " من $pl" else ""} — راجعه وسجّل" else "⚠️ مقدرتش ألاقي الإجمالي — اكتبه بإيدك" }
                .addOnFailureListener { ocr = "⚠️ مقدرتش أقرا الصورة — جرّب صورة أوضح" }
        } catch (e: Exception) { ocr = "⚠️ مقدرتش أفتح الصورة" }
    }
    var shot by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) shot?.let { runOcr(it) } }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> u?.let { runOcr(it) } }
    fun openCamera() { val f = File(File(ctx.cacheDir, "photos").apply { mkdirs() }, "r${System.currentTimeMillis()}.jpg"); val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f); shot = u; camera.launch(u) }

    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet, containerColor = p.card, contentColor = p.txt, dragHandle = { BottomSheetDefaults.DragHandle(color = p.line) }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding().imePadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(when { isItem -> if (r.itemEditId != null) "✏️ تعديل الصنف" else "⭐ صنف جديد"; r.editId != null -> "✏️ تعديل"; type == "out" -> "➖ مصروف جديد"; else -> "➕ دخل جديد" }, style = MaterialTheme.typography.titleLarge, color = p.txt, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Seg(listOf("out" to "➖ مصروف", "in" to "➕ دخل"), type, tint = { if (it == "out") p.outC else p.inC }) { if (it != type) { type = it; cat = null } }

            // name + mic + camera
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(item, { item = it }, placeholder = { Text("🏷️ اسم الصنف… برجر، قهوة") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp))
                if (!isItem) { Spacer(Modifier.width(8.dp)); SqBtn("🎙️", "سجّل بالصوت") { startVoice() }; Spacer(Modifier.width(6.dp)); SqBtn("📷", "صوّر الإيصال") { showCam = !showCam } }
            }
            AnimatedVisibility(showCam) { Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("📷 صوّر الإيصال", false) { showCam = false; openCamera() }; Pill("🖼️ من الصور", false) { showCam = false; gallery.launch("image/*") } } }
            ocr?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = p.acc, modifier = Modifier.padding(top = 6.dp)) }

            // suggestions (time-aware when empty)
            val sugg = remember(item, type, place) {
                val q = item.trim().lowercase(); val m = LinkedHashMap<String, Sug>()
                s.items.filter { it.tp == type }.forEach { m[it.nm + "@" + it.pl] = Sug(it.nm, it.pl, it.pr, it.cu, it.ct, it.sb, it.e) }
                c.tx.filter { it.item.isNotBlank() && it.type == type }.sortedByDescending { it.date }.forEach { t -> m.putIfAbsent(t.item + "@" + t.place, Sug(t.item, t.place, t.amount, t.cur, t.cat, t.sub, null)) }
                if (q.isNotEmpty()) Catalog.LIBF.filter { it.type == type }.forEach { l -> if (m.values.none { it.name == l.name }) m[l.name + "@"] = Sug(l.name, "", l.price, l.cur, l.cat, l.sub, l.e) }
                var l = m.values.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.place.lowercase().contains(q) }.filter { !(it.name.lowercase() == q && it.place == place) }
                if (q.isEmpty()) l = l.sortedByDescending { x -> c.timeScore(Item(name = x.name, place = x.place)) }
                l.take(14)
            }
            if (!isItem && sugg.isNotEmpty()) LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(sugg) { x -> Pill("${x.e ?: x.cat?.let { Catalog.cat(it).e } ?: "🏷️"} ${x.name}${if (x.place.isNotBlank()) " · " + x.place else ""} · ${Calc.fmt(x.price)}", false) {
                    item = x.name; place = x.place; amt = Calc.fmt(x.price).replace(",", ""); cur = x.cur; x.cat?.let { cat = it }; if (x.sub.isNotBlank()) sub = x.sub } }
            }

            // amount
            Row(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.fg.copy(.05f)).border(1.dp, p.line, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (cur == "EGP") "ج.م" else "ر.س", style = MaterialTheme.typography.labelLarge, color = p.onAcc, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(p.grad).clickable { cur = if (cur == "SAR") "EGP" else "SAR" }.padding(horizontal = 12.dp, vertical = 6.dp))
                Text(amt, style = MaterialTheme.typography.headlineSmall.copy(textDirection = TextDirection.Ltr, textAlign = TextAlign.Left), color = p.txt, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                val hands = listOf("right", "left", "both")
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(p.fg.copy(.07f)).clickable { val n = hands[(hands.indexOf(s.hand) + 1) % 3]; Repo.update { it.copy(hand = n) } }, contentAlignment = Alignment.Center) {
                    Text(when (s.hand) { "right" -> "🫱"; "left" -> "🫲"; else -> "🙌" }, fontSize = 18.sp) }
            }
            Spacer(Modifier.height(6.dp))
            Keypad(s.hand) { k -> amt = applyKey(amt, k) }

            // category (one scrollable row)
            Text("📂 القسم", style = MaterialTheme.typography.labelMedium, color = if (needCat) p.outC else p.mut, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
            val cats = Catalog.cats(type); val lst = rememberLazyListState()
            LaunchedEffect(cat) { cats.indexOfFirst { it.id == cat }.takeIf { it >= 0 }?.let { lst.animateScrollToItem(maxOf(0, it - 1)) } }
            LazyRow(state = lst, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(cats) { ct -> val on = cat == ct.id
                    Column(Modifier.width(74.dp).clip(RoundedCornerShape(14.dp)).background(if (on) p.acc.copy(.2f) else p.fg.copy(.04f)).border(1.dp, if (on) p.acc else if (needCat) p.outC.copy(.6f) else p.line, RoundedCornerShape(14.dp))
                        .clickable { cat = ct.id; needCat = false; if (ct.id == "family" && sub.isBlank()) sub = s.egypt.list.firstOrNull()?.id ?: "" }.padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(ct.e, fontSize = 22.sp); Text(ct.n, style = MaterialTheme.typography.labelSmall, color = if (on) p.acc else p.txt, maxLines = 1)
                    } }
            }
            AnimatedVisibility(cat == "family") { LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(s.egypt.list) { x -> Pill("${x.em} ${x.nm}", sub == x.id) { sub = x.id ?: "" } } } }

            // details
            Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, if (more) p.acc.copy(.5f) else p.line, RoundedCornerShape(16.dp)).animateContentSize()) {
                Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).clickable { more = !more }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("➕ تفاصيل", style = MaterialTheme.typography.titleSmall, color = p.txt)
                    Text(listOf(if (place.isNotBlank()) "🏪 $place" else "", if (!isItem) c.dayName(date) else "", if (note.isNotBlank()) "📝" else "", if (star) "⭐" else "").filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium, color = p.acc, modifier = Modifier.weight(1f).padding(horizontal = 8.dp), textAlign = TextAlign.End, maxLines = 1)
                    Text(if (more) "▴" else "▾", color = p.mut)
                }
                if (more) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                    OutlinedTextField(place, { place = it }, label = { Text("🏪 المحل (عشان تفرّق برجر هرفي عن البيك)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    if (cat != "family") {
                        val q = place.trim().lowercase()
                        val mine = (s.items.map { it.pl } + c.tx.map { it.place }).filter { it.isNotBlank() }.distinct()
                        val forItem = if (item.isNotBlank()) (s.items.filter { it.nm == item && it.pl.isNotBlank() }.map { it.pl } + c.tx.filter { it.item == item && it.place.isNotBlank() }.map { it.place }).distinct() else emptyList()
                        val pl = (forItem + mine + Catalog.FAMOUS).distinct().filter { q.isEmpty() || it.lowercase().contains(q) }.filter { it.lowercase() != q }.take(10)
                        LazyRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(pl) { x -> Pill("🏪 $x", x in forItem) { place = x
                            s.items.firstOrNull { it.nm == item && it.pl == x }?.let { amt = Calc.fmt(it.pr).replace(",", ""); cur = it.cu; cat = it.ct } } } }
                    }
                    if (!isItem) {
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Pill("النهارده", date == c.today) { date = c.today }; Pill("امبارح", date == c.now.minusDays(1).toString()) { date = c.now.minusDays(1).toString() }
                            Pill("📅 ${if (date != c.today && date != c.now.minusDays(1).toString()) date else "تاريخ تاني"}", false) { datePick = true }
                        }
                        OutlinedTextField(note, { note = it }, label = { Text("📝 ملاحظة (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(14.dp))
                        Spacer(Modifier.height(8.dp)); SwitchRow("⭐ احفظه في أصنافي السريعة", star) { star = it }
                    } else {
                        Text("😀 الأيقونة", style = MaterialTheme.typography.labelMedium, color = p.mut, modifier = Modifier.padding(top = 10.dp))
                        FlowRow(maxItemsInEachRow = 8) { Catalog.ITEM_EMOJIS.forEach { e -> Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(10.dp)).background(if (emoji == e) p.acc.copy(.2f) else Color.Transparent).clickable { emoji = e }, contentAlignment = Alignment.Center) { Text(e, fontSize = 21.sp) } } }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            GradButton(when { isItem -> "💾 احفظ الصنف"; r.editId != null -> "💾 احفظ التعديل"; else -> "✅ سجّل" }) {
                val amount = amt.toDoubleOrNull() ?: 0.0; val name = item.trim(); val pl = place.trim()
                if (isItem && name.isBlank()) { ui.toast("✋ اكتب اسم الصنف"); return@GradButton }
                if (amount <= 0) { ui.toast(if (isItem) "✋ اكتب السعر" else "✋ اكتب المبلغ الأول"); return@GradButton }
                if (cat == null) { needCat = true; ui.toast("✋ اختار القسم"); return@GradButton }
                val ct = cat!!
                if (isItem) {
                    val it = Item(r.itemEditId ?: Repo.uid(), name, pl, amount, cur, ct, type, emoji ?: Catalog.LIBF.firstOrNull { l -> l.name == name }?.e ?: Catalog.cat(ct).e, if (ct == "family") sub else "")
                    Repo.setItems(if (r.itemEditId != null) s.items.map { i -> if (i.id == r.itemEditId) it else i } else s.items + it)
                    ui.toast("⭐ اتحفظ «$name»"); ui.celebrate = it.e; onClose(); return@GradButton
                }
                val old = r.editId?.let { id -> c.tx.firstOrNull { it.id == id } }
                val t = Tx(r.editId ?: Repo.uid(), type, amount, cur, ct, name, pl, if (ct == "family") sub else "", note.trim(), date, old?.created ?: Repo.nowIso())
                Saver.saveTx(r, t, star, ui, ctx)
                if (r.editId == null) { ui.celebrate = if (type == "in") "💰" else txIcon(t, s.items); ui.toast((if (type == "out") "💸 " else "💰 ") + "اتسجل ${if (name.isNotBlank()) "$name " else ""}${Calc.fmt(amount)} ${if (cur == "EGP") "ج.م" else "ر.س"}") }
                else ui.toast("💾 اتعدّل")
                onClose()
            }
            if (r.editId != null) { Spacer(Modifier.height(8.dp)); GhostButton(if (sure) "⚠️ متأكد؟ دوس تاني" else "🗑️ امسح الحركة", color = Color(0xFFFCA5A5)) { if (!sure) sure = true else { Repo.deleteTx(r.editId); ui.toast("🗑️ اتمسح"); onClose() } } }
            if (isItem && r.itemEditId != null) { Spacer(Modifier.height(8.dp)); GhostButton(if (sure) "⚠️ متأكد؟ دوس تاني" else "🗑️ امسح الصنف", color = Color(0xFFFCA5A5)) { if (!sure) sure = true else { Repo.setItems(s.items.filter { it.id != r.itemEditId }); ui.toast("🗑️ اتمسح الصنف"); onClose() } } }
        }
    }
    if (datePick) {
        val st = rememberDatePickerState(initialSelectedDateMillis = LocalDate.parse(date).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { datePick = false }, confirmButton = { TextButton({ st.selectedDateMillis?.let { date = java.time.Instant.ofEpochMilli(it).atZone(ZoneId.of("UTC")).toLocalDate().toString() }; datePick = false }) { Text("تمام") } },
            dismissButton = { TextButton({ datePick = false }) { Text("إلغاء") } }) { DatePicker(st) }
    }
}

@Composable fun SqBtn(e: String, label: String, onClick: () -> Unit) {
    Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(P.fg.copy(.07f)).border(1.dp, P.line, RoundedCornerShape(14.dp)).clickable(onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) { Text(e, fontSize = 20.sp) }
}
