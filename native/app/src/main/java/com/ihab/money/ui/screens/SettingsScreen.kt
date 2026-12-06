package com.ihab.money.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ihab.money.data.Repo
import com.ihab.money.domain.Calc
import com.ihab.money.notify.Notifier
import com.ihab.money.notify.SmsReader
import com.ihab.money.ui.*
import com.ihab.money.ui.components.*
import com.ihab.money.ui.theme.P
import com.ihab.money.ui.theme.PALS
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(c: Calc) {
    val ui = LocalUi.current; val p = P; val s = c.s; val ctx = LocalContext.current
    var open by remember { mutableStateOf("theme") }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val smsPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r[Manifest.permission.READ_SMS] == true) { Repo.update { it.copy(smsLast = 0) }; ui.scope.launch { val n = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { SmsReader.scan(ctx) }; ui.toast("✅ اتفعّلت — لقيت $n رسالة بنك في آخر 10 أيام") } }
        else ui.toast("✋ محتاج إذن الرسايل عشان أقدر أقرا رسايل البنك") }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("⚙️ الإعدادات", style = MaterialTheme.typography.titleMedium, color = p.txt) }
        item { Fold("🎨 الثيم", open == "theme", { open = if (it) "theme" else "" }) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
                PALS.forEach { t -> Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).border(2.dp, if (s.theme == t.id) p.acc else Color.Transparent, RoundedCornerShape(16.dp)).clickable { Repo.setTheme(t.id) }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp)).background(t.bg).border(1.dp, t.acc.copy(.4f), RoundedCornerShape(12.dp))) {
                        Box(Modifier.padding(8.dp).size(34.dp, 8.dp).clip(CircleShape).background(t.acc).align(Alignment.TopEnd))
                        Box(Modifier.padding(8.dp).size(20.dp).clip(CircleShape).background(t.grad).align(Alignment.BottomStart)) }
                    Text(t.name, style = MaterialTheme.typography.labelMedium, color = p.txt, maxLines = 1) } }
            }
        } }
        item { Fold("💱 العملة وسعر الجنيه", open == "cur", { open = if (it) "cur" else "" }) {
            Text("العرض بعملة", style = MaterialTheme.typography.labelMedium, color = p.mut)
            Seg(listOf("SAR" to "🇸🇦 ريال", "EGP" to "🇪🇬 جنيه"), s.disp, Modifier.padding(top = 6.dp)) { v -> Repo.update { it.copy(disp = v) } }
            Spacer(Modifier.height(10.dp))
            var rate by remember(s.rate) { mutableStateOf(if (s.rate > 0) s.rate.toString() else "") }
            OutlinedTextField(rate, { rate = it; it.toDoubleOrNull()?.let { r -> Repo.setRate(r, false) } }, label = { Text("الريال = كام جنيه؟") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.height(8.dp))
            SwitchRow("🔄 حدّث السعر لوحده من النت", s.rateAuto) { on -> Repo.update { it.copy(rateAuto = on) }; if (on) ui.scope.launch { Repo.autoRate(true) } }
            Text(if (s.rateAuto) (if (s.rateDate.isNotBlank()) "🔄 آخر تحديث: ${s.rateDate} — الريال = ${s.rate} جنيه" else "🔄 هيتحدّث أول ما يبقى فيه نت") else "✍️ السعر بإيدك", style = MaterialTheme.typography.labelSmall, color = p.mut, modifier = Modifier.padding(top = 6.dp))
        } }
        item { Fold("🗓️ بداية الشهر المالي", open == "start", { open = if (it) "start" else "" }) {
            Text("لو مرتبك بينزل يوم 27 مثلاً، خلّي الشهر يبدأ من اليوم ده.", style = MaterialTheme.typography.bodySmall, color = p.mut)
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallIcon("−") { Repo.setStart((s.start - 1).coerceAtLeast(1)) }
                Num("يوم ${s.start}", MaterialTheme.typography.titleLarge, p.acc, Modifier.padding(horizontal = 20.dp))
                SmallIcon("+") { Repo.setStart((s.start + 1).coerceAtMost(28)) }
            }
        } }
        item { Fold("✋ لوحة الأرقام", open == "hand", { open = if (it) "hand" else "" }) {
            Seg(listOf("right" to "🫱 إيد يمين", "left" to "🫲 إيد شمال", "both" to "🙌 الإيدين"), s.hand) { v -> Repo.update { it.copy(hand = v) } }
        } }
        item { Fold("🔔 التنبيهات والتذكير", open == "notif", { open = if (it) "notif" else "" }) {
            SwitchRow("🔔 تذكير يومي بالمصاريف والنصايح", s.notifOn) { on -> if (on && Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS); Repo.update { it.copy(notifOn = on) }; ui.toast(if (on) "🔔 التذكير اشتغل" else "🔕 التذكير اتقفل") }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("⏰ الساعة", style = MaterialTheme.typography.bodyMedium, color = p.txt, modifier = Modifier.weight(1f))
                SmallIcon("−") { Repo.update { it.copy(notifHour = (it.notifHour + 23) % 24) } }
                Num("%02d:00".format(s.notifHour), MaterialTheme.typography.titleLarge, p.acc, Modifier.padding(horizontal = 16.dp))
                SmallIcon("+") { Repo.update { it.copy(notifHour = (it.notifHour + 1) % 24) } }
            }
            Text("كل يوم في الساعة دي: حدك اليومي + أهم نصيحة. وبيوصلك تنبيه لما أي قسم يقرب يخلص.", style = MaterialTheme.typography.labelSmall, color = p.mut, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(8.dp))
            GhostButton("🧪 جرّب تنبيه دلوقتي") { if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS); Notifier.show(ctx, 9, "فلوسي 💰 — تجربة", "التنبيهات شغالة ✅") }
        } }
        item { Fold("📩 رسايل البنك", open == "sms", { open = if (it) "sms" else "" }) {
            val has = SmsReader.has(ctx)
            Text(if (has) "✅ شغالة: أول ما توصل رسالة خصم هيجيلك تنبيه، ولما تفتح التطبيق تلاقيها جاهزة تسجّلها بدوسة." else "التطبيق بيقرا رسايل البنك (الراجحي، الرياض…) ويطلعلك المصروف جاهز تسجّله بدوسة. الرسايل بتتقرا على موبايلك بس، ومش بتتبعت لأي حد.", style = MaterialTheme.typography.bodySmall, color = p.mut)
            Spacer(Modifier.height(8.dp))
            GradButton(if (has) "🔄 دوّر في الرسايل دلوقتي" else "📩 فعّل قراءة رسايل البنك") {
                if (has) ui.scope.launch { val n = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { SmsReader.scan(ctx) }; ui.toast(if (n > 0) "📩 لقيت $n جديد" else "مفيش رسايل بنك جديدة") }
                else smsPerm.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)) }
            Spacer(Modifier.height(6.dp))
            GhostButton("📋 الصق رسالة بنك بإيدك") { ui.pasteSheet = true }
            Text("💡 أو من تطبيق الرسايل: اضغط على رسالة البنك ← مشاركة ← فلوسي", style = MaterialTheme.typography.labelSmall, color = p.mut, modifier = Modifier.padding(top = 6.dp))
        } }
        item { Fold("🔗 الربط بشيت جوجل", open == "sheet", { open = if (it) "sheet" else "" }) {
            var api by remember { mutableStateOf(s.api) }; var token by remember { mutableStateOf(s.token) }
            Text("كل حاجة متسجلة على موبايلك، والشيت نسخة احتياطية بتتحدّث لوحدها لما يبقى فيه نت.", style = MaterialTheme.typography.bodySmall, color = p.mut)
            OutlinedTextField(api, { api = it }, label = { Text("رابط Apps Script") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(14.dp))
            OutlinedTextField(token, { token = it }, label = { Text("كلمة السر") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.height(10.dp))
            GradButton("🔌 احفظ وجرّب الاتصال") { Repo.update { it.copy(api = api.trim(), token = token.trim().ifBlank { "ihab-money" }) }
                ui.scope.launch { try { Repo.call(com.google.gson.JsonObject().apply { addProperty("action", "ping") }); ui.toast("✅ الشيت متوصل"); Repo.pull() } catch (e: Repo.ServerError) { ui.toast(Repo.errMsg(e.message ?: "")) } catch (e: Exception) { ui.toast("📴 مفيش نت أو الرابط غلط") } } }
            Spacer(Modifier.height(6.dp))
            GhostButton("🔄 مزامنة دلوقتي") { ui.scope.launch { if (Repo.pull()) ui.toast("🔄 اتزامن مع الشيت ✅") else ui.toast(Repo.syncMsg.value ?: "📴 مستني نت — هيترفع لوحده") } }
            if (s.lastSync > 0) Text("آخر مزامنة: " + java.text.SimpleDateFormat("d/M HH:mm", java.util.Locale.US).format(java.util.Date(s.lastSync)), style = MaterialTheme.typography.labelSmall, color = p.mut, modifier = Modifier.padding(top = 6.dp))
        } }
        item { Fold("🧹 مسح البيانات من الموبايل", open == "reset", { open = if (it) "reset" else "" }) {
            var sure by remember { mutableStateOf(false) }
            Text("بيمسح من الموبايل بس — الشيت بيفضل زي ما هو، والمزامنة الجاية بترجّعها.", style = MaterialTheme.typography.bodySmall, color = p.mut)
            Spacer(Modifier.height(8.dp))
            GhostButton(if (sure) "⚠️ متأكد؟ دوس تاني" else "🗑️ امسح من الموبايل", color = Color(0xFFFCA5A5)) { if (!sure) sure = true else ui.scope.launch { Repo.resetLocal(); sure = false; ui.toast("🧹 اتمسح") } }
        } }
        item { Text("فلوسي ${com.ihab.money.BuildConfig.VERSION_NAME} · تطبيق أصلي 100% على موبايلك", style = MaterialTheme.typography.labelSmall, color = p.mut, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
    }
}
