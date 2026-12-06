package com.ihab.money.domain

import com.ihab.money.data.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.*

/* ===================================================================== */
/* Pure money logic — ported 1:1 from the web version.                   */
/* ===================================================================== */

data class YM(val y: Int, val m: Int) { // m: 0..11
    fun prev() = if (m == 0) YM(y - 1, 11) else YM(y, m - 1)
    fun next() = if (m == 11) YM(y + 1, 0) else YM(y, m + 1)
}

class Calc(val tx: List<Tx>, val s: Settings, val now: LocalDate = LocalDate.now()) {
    val today: String = now.toString()

    /* ---------- money helpers ---------- */
    fun toSAR(a: Double, c: String) = if (c == "EGP") (if (s.rate > 0) a / s.rate else 0.0) else a
    fun toEGP(a: Double, c: String) = if (c == "EGP") a else a * s.rate
    fun toDisp(sar: Double) = if (s.disp == "EGP") sar * s.rate else sar
    fun curLbl(c: String = s.disp) = if (c == "EGP") "ج.م" else "ر.س"
    fun money(sar: Double) = fmt(toDisp(sar)) + " " + curLbl()
    fun sar(t: Tx) = toSAR(t.amount, t.cur)

    /* ---------- financial month (starts on settings.start) ---------- */
    fun currentYM(): YM { var y = now.year; var m = now.monthValue - 1; if (now.dayOfMonth < s.start) { m--; if (m < 0) { m = 11; y-- } }; return YM(y, m) }
    fun range(ym: YM): Pair<LocalDate, LocalDate> {
        val st = safeDate(ym.y, ym.m, s.start)
        val nx = ym.next(); val en = safeDate(nx.y, nx.m, s.start).minusDays(1)
        return st to en
    }
    private fun safeDate(y: Int, m0: Int, d: Int): LocalDate { val first = LocalDate.of(y, m0 + 1, 1); return first.plusDays((min(d, first.lengthOfMonth()) - 1).toLong()) }
    fun monthTx(ym: YM): List<Tx> { val (a, b) = range(ym); val sa = a.toString(); val sb = b.toString(); return tx.filter { it.date in sa..sb } }
    fun monthLabel(ym: YM): String { val (a, b) = range(ym); return if (s.start == 1) "${Catalog.MONTHS[ym.m]} ${ym.y}" else "${Catalog.MONTHS[ym.m]} ${ym.y} (${a.dayOfMonth}/${a.monthValue} ← ${b.dayOfMonth}/${b.monthValue})" }

    data class Sums(val inc: Double, val out: Double, val byCat: Map<String, Double>)
    fun sums(l: List<Tx>): Sums { var i = 0.0; var o = 0.0; val bc = HashMap<String, Double>()
        l.forEach { val v = sar(it); if (it.type == "in") i += v else { o += v; bc[it.cat] = (bc[it.cat] ?: 0.0) + v } }; return Sums(i, o, bc) }
    val budgetTotal get() = s.budget.values.sum()
    val varBudget get() = Catalog.VAR_CATS.sumOf { s.budget[it] ?: 0.0 }

    /* ---------- daily allowance ---------- */
    data class Allow(val per: Double, val todaySp: Double, val left: Int) { val rest get() = per - todaySp }
    fun allowance(ym: YM = currentYM()): Allow? {
        val (a, b) = range(ym); if (now < a || now > b) return null
        val vb = varBudget; if (vb <= 0) return null
        val left = ChronoUnit.DAYS.between(now, b).toInt() + 1
        var before = 0.0; var td = 0.0
        monthTx(ym).filter { it.type == "out" && it.cat in Catalog.VAR_CATS }.forEach { val v = sar(it); if (it.date < today) before += v else if (it.date == today) td += v }
        return Allow(max(0.0, (vb - before) / left), td, left)
    }
    fun dailyLimit(ym: YM = currentYM()): Double { val (a, b) = range(ym); val days = ChronoUnit.DAYS.between(a, b) + 1; return varBudget / days }
    fun streak(): Int {
        val lim = dailyLimit(); if (lim <= 0) return 0
        val byDay = HashMap<String, Double>(); tx.filter { it.type == "out" && it.cat in Catalog.VAR_CATS }.forEach { byDay[it.date] = (byDay[it.date] ?: 0.0) + sar(it) }
        val first = tx.minOfOrNull { it.date } ?: return 0
        var n = 0; if ((byDay[today] ?: 0.0) in 0.0001..lim) n++
        var d = now.minusDays(1)
        while (d.toString() >= first && n < 366) { if ((byDay[d.toString()] ?: 0.0) <= lim) n++ else break; d = d.minusDays(1) }
        return n
    }

    /* ---------- Egypt ---------- */
    fun egTotal() = s.egypt.list.sumOf { it.bd }

    /* ---------- goals & funds ---------- */
    data class GoalSt(val saved: Double, val rate: Double, val left: Double, val eta: Int?)
    fun goalStats(g: Goal): GoalSt {
        val all = tx.filter { it.type == "out" && it.cat == g.ct }; val saved = all.sumOf { sar(it) }
        val since = now.minusMonths(3).toString(); val recent = all.filter { it.date >= since }.sumOf { sar(it) }
        val first = all.minOfOrNull { it.date }?.let { LocalDate.parse(it) } ?: now
        val months = (ChronoUnit.DAYS.between(first, now) / 30.0).coerceIn(1.0, 3.0)
        val rate = recent / months; val left = max(0.0, g.tg - saved)
        return GoalSt(saved, rate, left, if (rate > 0) ceil(left / rate).toInt() else null)
    }
    data class FundSt(val saved: Double, val left: Double, val months: Int, val monthly: Double, val thisM: Double)
    fun fundStats(f: Fund): FundSt {
        val key = "صندوق " + f.nm; val l = tx.filter { it.cat == "savings" && it.item == key }
        val saved = l.sumOf { sar(it) }
        val months = if (f.du.isNotBlank()) max(1, ceil(ChronoUnit.DAYS.between(now, runCatching { LocalDate.parse(f.du) }.getOrDefault(now.plusYears(1))) / 30.4).toInt()) else 12
        val left = max(0.0, f.am - saved); val ym = today.take(7)
        return FundSt(saved, left, months, ceil(left / months / 5) * 5, l.filter { it.date.take(7) == ym }.sumOf { sar(it) })
    }

    /* ---------- recurring detection ---------- */
    data class Rec(val name: String, val e: String, val amount: Double, val dom: Int, val paid: Boolean, val days: Int)
    fun recurring(icon: (Tx) -> String): List<Rec> {
        val g = HashMap<String, MutableList<Tx>>()
        tx.filter { it.type == "out" }.forEach { t -> val k = if (t.item.isNotBlank()) t.item + "@" + t.place else if (t.cat in listOf("rent", "bills")) "cat:" + t.cat else null; if (k != null) g.getOrPut(k) { mutableListOf() }.add(t) }
        val nowYm = today.take(7); val out = mutableListOf<Rec>()
        g.values.forEach { l ->
            val months = l.map { it.date.take(7) }.toSet(); if (months.size < 2) return@forEach
            if (l.size.toDouble() / months.size > 2.5) return@forEach
            val am = l.map { sar(it) }.sorted(); val med = am[am.size / 2]
            val close = l.filter { abs(sar(it) - med) <= med * .2 }; if (close.size < 2) return@forEach
            val dom = (close.sumOf { it.date.takeLast(2).toInt() }.toDouble() / close.size).roundToInt().coerceIn(1, 28)
            val paid = l.any { it.date.take(7) == nowYm }
            var nd = LocalDate.of(now.year, now.monthValue, dom); if (paid) nd = nd.plusMonths(1) else if (nd < now) nd = now
            val t0 = l.maxBy { it.date }
            out += Rec(t0.item.ifBlank { Catalog.cat(t0.cat).n }, icon(t0), med, dom, paid, ChronoUnit.DAYS.between(now, nd).toInt())
        }
        return out.sortedBy { it.days }
    }

    /* ---------- plans ---------- */
    fun genPlan(save: Double): LinkedHashMap<String, Double> {
        val rent = s.budget["rent"] ?: 1000.0; val bills = s.budget["bills"] ?: 450.0; val family = s.budget["family"] ?: 0.0
        val b = linkedMapOf("savings" to save, "rent" to rent, "bills" to bills); if (family > 0) b["family"] = family
        val left = max(0.0, s.salary - save - rent - bills - family); var used = 0.0
        Catalog.VAR_W.forEach { (c, w) -> val v = floor(left * w / 25) * 25; b[c] = v; used += v }
        b["other"] = (b["other"] ?: 0.0) + (left - used); return b
    }

    /* ---------- grade, xp, level, badges ---------- */
    data class Grade(val score: Int, val letter: String, val parts: List<Triple<String, Double, Int>>)
    fun grade(ym: YM = currentYM()): Grade {
        val l = monthTx(ym); val sm = sums(l); val bt = budgetTotal; val (a, b) = range(ym)
        val end = if (now < b) now else b; val passed = max(1, ChronoUnit.DAYS.between(a, end).toInt() + 1); val days = ChronoUnit.DAYS.between(a, b) + 1
        val exp = bt * passed / days
        val p1 = if (bt <= 0) 20.0 else if (sm.out <= exp) 40.0 else max(0.0, 40 - (sm.out - exp) / exp * 80)
        val svB = s.budget["savings"] ?: 0.0; val p2 = if (svB > 0) min(1.0, (sm.byCat["savings"] ?: 0.0) / svB) * 30 else 15.0
        val logged = l.map { it.date }.toSet().size; val p3 = min(1.0, logged.toDouble() / passed) * 20
        val lim = dailyLimit(ym); val byDay = HashMap<String, Double>()
        l.filter { it.type == "out" && it.cat in Catalog.VAR_CATS }.forEach { byDay[it.date] = (byDay[it.date] ?: 0.0) + sar(it) }
        var ud = 0; var d = a; while (d <= end) { if ((byDay[d.toString()] ?: 0.0) <= lim) ud++; d = d.plusDays(1) }
        val p4 = if (lim > 0) ud.toDouble() / passed * 10 else 5.0
        val sc = (p1 + p2 + p3 + p4).roundToInt()
        val L = when { sc >= 90 -> "A+"; sc >= 80 -> "A"; sc >= 70 -> "B"; sc >= 55 -> "C"; else -> "D" }
        return Grade(sc, L, listOf(Triple("🎯 الالتزام بالميزانية", p1, 40), Triple("🏦 الادخار", p2, 30), Triple("📝 التسجيل اليومي", p3, 20), Triple("🛡️ أيام تحت الحد", p4, 10)))
    }
    fun xp(): Int {
        var x = 0; tx.groupBy { it.date }.values.forEach { x += min(it.size, 4) * 5 }; x += streak() * 10
        val svB = s.budget["savings"] ?: 0.0
        if (svB > 0) tx.groupBy { it.date.take(7) }.values.forEach { l -> if (l.filter { it.cat == "savings" }.sumOf { sar(it) } >= svB) x += 150 }
        return x + s.items.size * 2
    }
    data class Lvl(val xp: Int, val idx: Int, val name: String, val e: String, val cur: Int, val next: Int?)
    fun level(): Lvl { val x = xp(); var i = 0; Catalog.LEVELS.forEachIndexed { k, l -> if (x >= l.xp) i = k }; return Lvl(x, i, Catalog.LEVELS[i].name, Catalog.LEVELS[i].e, Catalog.LEVELS[i].xp, Catalog.LEVELS.getOrNull(i + 1)?.xp) }
    data class Badge(val e: String, val n: String, val d: String, val on: Boolean)
    fun badges(): List<Badge> {
        val days = tx.map { it.date }.toSortedSet().toList(); var run = 0; var best = 0; var prev: String? = null
        days.forEach { d -> run = if (prev != null && ChronoUnit.DAYS.between(LocalDate.parse(prev), LocalDate.parse(d)) == 1L) run + 1 else 1; best = max(best, run); prev = d }
        val spendDays = tx.filter { it.type == "out" && it.cat in Catalog.VAR_CATS }.map { it.date }.toSet()
        var zero = false; days.firstOrNull()?.let { f -> var d = LocalDate.parse(f); while (d < now) { if (d.toString() !in spendDays) { zero = true; break }; d = d.plusDays(1) } }
        val svB = s.budget["savings"] ?: 0.0
        val svHit = svB > 0 && tx.groupBy { it.date.take(7) }.values.any { l -> l.filter { it.cat == "savings" }.sumOf { sar(it) } >= svB }
        val st = streak()
        return listOf(
            Badge("🐣", "أول خطوة", "سجّلت أول مصروف", tx.isNotEmpty()), Badge("📅", "أسبوع منتظم", "سجّلت 7 أيام ورا بعض", best >= 7),
            Badge("🔥", "سلسلة نار", "7 أيام تحت حدك", st >= 7), Badge("🧊", "يوم صفر", "يوم من غير صرف يومي", zero),
            Badge("🏦", "حوّشت الهدف", "وصلت لادخار الشهر", svHit), Badge("⭐", "جامع الأصناف", "10 أصناف سريعة", s.items.size >= 10),
            Badge("🇪🇬", "منظّم مصر", "حطيت ميزانية مصر", egTotal() > 0), Badge("🗓️", "مخطط", "عملت صندوق سنوي", s.funds.isNotEmpty()),
            Badge("🧾", "100 حركة", "سجّلت 100 مصروف", tx.size >= 100), Badge("💯", "تقييم A", "الشهر تقييمه A أو أعلى", grade().letter.startsWith("A")),
            Badge("🏆", "هدف كبير", "حطيت رقم لهدف", s.goals.any { it.tg > 0 }), Badge("📩", "أوتوماتيكي", "سجّلت من رسايل البنك", s.usedSms),
        )
    }

    /* ---------- weekly summary ---------- */
    data class Week(val total: Double, val prev: Double, val top: Pair<String, Double>?, val ud: Int, val n: Int)
    fun week(title: (Tx) -> String): Week {
        val end = now.minusDays(1); val st = end.minusDays(6); val pe = st.minusDays(1); val ps = pe.minusDays(6)
        fun inR(t: Tx, a: LocalDate, b: LocalDate) = t.type == "out" && t.date >= a.toString() && t.date <= b.toString() && t.cat !in Catalog.SAVE_CATS
        val cur = tx.filter { inR(it, st, end) }; val prv = tx.filter { inR(it, ps, pe) }
        val bi = cur.groupBy { title(it) }.mapValues { e -> e.value.sumOf { sar(it) } }
        val lim = dailyLimit(); val byDay = cur.filter { it.cat in Catalog.VAR_CATS }.groupBy { it.date }.mapValues { e -> e.value.sumOf { sar(it) } }
        var ud = 0; var d = st; while (d <= end) { if ((byDay[d.toString()] ?: 0.0) <= lim) ud++; d = d.plusDays(1) }
        return Week(cur.sumOf { sar(it) }, prv.sumOf { sar(it) }, bi.maxByOrNull { it.value }?.toPair(), ud, cur.size)
    }

    /* ---------- time-aware ordering of quick items ---------- */
    fun timeScore(it: Item): Double {
        val n = LocalDateTime.now(); val h = n.hour; val wd = n.dayOfWeek; var sc = 0.0
        tx.forEach { t ->
            if (t.item != it.nm || (it.pl.isNotBlank() && t.place != it.pl)) return@forEach
            val d = runCatching { LocalDateTime.parse(t.created.take(19)) }.getOrNull() ?: return@forEach
            val dh = min(abs(d.hour - h), 24 - abs(d.hour - h)); if (dh <= 1) sc += 3 else if (dh <= 2) sc += 1.5
            if (d.dayOfWeek == wd) sc += 1; if (ChronoUnit.DAYS.between(d.toLocalDate(), now) < 14) sc += .5
        }
        return sc
    }

    fun dayName(s0: String): String {
        if (s0 == today) return "النهارده"; if (s0 == now.minusDays(1).toString()) return "امبارح"
        val d = runCatching { LocalDate.parse(s0) }.getOrNull() ?: return s0
        return Catalog.DAYS[d.dayOfWeek.value % 7] + " " + d.dayOfMonth + " " + Catalog.MONTHS[d.monthValue - 1]
    }
    fun isWeekendSummaryDay() = now.dayOfWeek == DayOfWeek.FRIDAY || now.dayOfWeek == DayOfWeek.SATURDAY

    companion object {
        fun fmt(n: Double): String {
            val r = (n * 100).roundToLong() / 100.0
            return if (abs(r) >= 1000 || r == floor(r)) String.format(java.util.Locale.US, "%,.0f", r)
            else String.format(java.util.Locale.US, "%,.2f", r).trimEnd('0').trimEnd('.')
        }
    }
}
