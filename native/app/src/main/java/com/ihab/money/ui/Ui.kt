package com.ihab.money.ui

import androidx.compose.runtime.*
import androidx.compose.material3.SnackbarHostState
import com.ihab.money.data.*
import com.ihab.money.domain.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the add/edit sheet should open with. */
data class AddReq(
    val mode: String = "tx",               // "tx" | "item"
    val type: String = "out",
    val amount: Double = 0.0, val cur: String = "SAR", val cat: String? = null, val sub: String = "",
    val item: String = "", val place: String = "", val note: String = "", val date: String? = null,
    val editId: String? = null,            // tx being edited
    val itemEditId: String? = null,        // saved item being edited
    val emoji: String? = null,
    val smsId: String? = null, val smsRaw: String = "",
    val voice: Boolean = false, val receipt: Boolean = false,
)

data class PickReq(val title: String, val value: Double, val decimals: Boolean = false, val onDone: (Double) -> Unit)

/** UI-only state shared by screens (current tab and open windows). */
class UiState(val snack: SnackbarHostState, val scope: CoroutineScope) {
    var tab by mutableStateOf("home")          // home | analysis | egypt | budget | log | settings
    var ym by mutableStateOf<YM?>(null)
    var add by mutableStateOf<AddReq?>(null)
    var receipt by mutableStateOf<String?>(null)   // photo being read
    var pick by mutableStateOf<PickReq?>(null)
    var itemsSheet by mutableStateOf(false)
    var libSheet by mutableStateOf(false)
    var buySheet by mutableStateOf(false)
    var fundSheet by mutableStateOf<Fund?>(null); var fundNew by mutableStateOf(false)
    var achSheet by mutableStateOf(false)
    var pasteSheet by mutableStateOf(false)
    var celebrate by mutableStateOf<String?>(null)
    fun toast(m: String) { scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(m) } }
}
val LocalUi = staticCompositionLocalOf<UiState> { error("no ui") }

/* ---------- small helpers used everywhere ---------- */
fun txTitle(t: Tx) = t.item.ifBlank { t.place.ifBlank { Catalog.cat(t.cat).n } }
fun txIcon(t: Tx, items: List<Item>): String {
    val it = if (t.item.isNotBlank()) items.firstOrNull { it.nm == t.item && it.pl == t.place } ?: items.firstOrNull { it.nm == t.item } else null
    return it?.e ?: (if (t.item.isNotBlank()) Catalog.LIBF.firstOrNull { it.name == t.item }?.e else null) ?: Catalog.cat(t.cat).e
}
fun subOf(s: Settings, id: String) = s.egypt.list.firstOrNull { it.id == id }

/** All saving rules of the add sheet (learn price, auto-add frequent items, place memory, SMS, alerts). */
object Saver {
    fun saveTx(r: AddReq, t: Tx, star: Boolean, ui: UiState, ctx: android.content.Context) {
        val isNew = r.editId == null
        Repo.saveTx(t, isNew)
        val s = Repo.settings.value
        if (t.item.isNotBlank()) {
            val ex = s.items.firstOrNull { it.nm == t.item && it.pl == t.place }
            val libE = Catalog.LIBF.firstOrNull { it.name == t.item }?.e
            when {
                star -> { val it = Item(ex?.id ?: Repo.uid(), t.item, t.place, t.amount, t.cur, t.cat, t.type, ex?.e ?: libE ?: Catalog.cat(t.cat).e, t.sub)
                    Repo.setItems(if (ex != null) s.items.map { i -> if (i.id == ex.id) it else i } else s.items + it) }
                ex != null && isNew && (ex.pr != t.amount || ex.cu != t.cur) -> {
                    Repo.setItems(s.items.map { i -> if (i.id == ex.id) i.copy(price = t.amount, cur = t.cur) else i })
                    ui.toast("📝 سعر «${t.item}» اتحدّث من ${Calc.fmt(ex.pr)} لـ ${Calc.fmt(t.amount)}") }
                ex == null && isNew && Repo.tx.value.count { it.item == t.item && it.place == t.place } >= 3 -> {
                    Repo.setItems(s.items + Item(Repo.uid(), t.item, t.place, t.amount, t.cur, t.cat, t.type, libE ?: Catalog.cat(t.cat).e, t.sub))
                    ui.toast("⭐ ضفت «${t.item}» لأصنافك عشان بتجيبه كتير") }
            }
        }
        Repo.update { st ->
            var pm = st.placeMap
            if (t.place.isNotBlank()) pm = pm + (t.place.lowercase() to PlaceHit(t.cat, t.item, t.place))
            if (r.smsRaw.isNotBlank()) pm = pm + (r.smsRaw.lowercase() to PlaceHit(t.cat, t.item, t.place))
            st.copy(placeMap = pm, smsPending = if (r.smsId != null) st.smsPending.filter { it.id != r.smsId } else st.smsPending, usedSms = st.usedSms || r.smsId != null)
        }
        if (isNew && t.type == "out") checkAlert(t.cat, ui, ctx)
    }
    private fun checkAlert(cat: String, ui: UiState, ctx: android.content.Context) {
        val s = Repo.settings.value; val lim = s.budget[cat] ?: 0.0; if (lim <= 0 || cat in Catalog.SAVE_CATS) return
        val c = Calc(Repo.tx.value, s); val ym = c.currentYM(); val v = c.sums(c.monthTx(ym)).byCat[cat] ?: 0.0
        val k = "${ym.y}-${ym.m}-$cat"; val lvl = if (v >= lim) 2 else if (v >= lim * .8) 1 else 0
        if (lvl > (s.alerts[k] ?: 0)) {
            Repo.update { it.copy(alerts = it.alerts + (k to lvl)) }; val ct = Catalog.cat(cat)
            val msg = if (lvl == 2) "🚨 قسم ${ct.n} عدّى الحد (${Calc.fmt(v)} من ${Calc.fmt(lim)} ر.س)" else "⚠️ قسم ${ct.n} وصل ${(v / lim * 100).toInt()}% من حده"
            ui.toast(msg); com.ihab.money.notify.Notifier.show(ctx, 500 + cat.hashCode() % 100, "فلوسي 💰", msg)
        }
    }
}
