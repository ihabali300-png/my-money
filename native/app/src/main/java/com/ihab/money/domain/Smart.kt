package com.ihab.money.domain

import com.ihab.money.data.*
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.*

/* ===================================================================== */
/* Notes ↔ sheet: item/place/sub travel inside the note column.          */
/*   "[item @ place] {sub} note"  — same as the web version              */
/* ===================================================================== */
object NoteCodec {
    fun encode(t: Tx): String {
        var h = ""; if (t.item.isNotBlank() || t.place.isNotBlank()) h = "[" + t.item + (if (t.place.isNotBlank()) " @ " + t.place else "") + "]"
        if (t.sub.isNotBlank()) h += (if (h.isNotEmpty()) " " else "") + "{" + t.sub + "}"
        return h + if (t.note.isNotBlank()) (if (h.isNotEmpty()) " " else "") + t.note else ""
    }
    private val RX = Regex("^(?:\\[(.*?)(?: @ (.+?))?\\]\\s?)?(?:\\{(.+?)\\}\\s?)?([\\s\\S]*)$")
    fun decode(t: Tx): Tx {
        val m = RX.find(t.note) ?: return t
        val hasHead = t.note.startsWith("[") || t.note.startsWith("{")
        if (!hasHead) return t
        return t.copy(item = m.groupValues[1], place = m.groupValues[2], sub = m.groupValues[3], note = m.groupValues[4])
    }
}

/* ===================================================================== */
/* 📩 bank SMS / 🎙️ voice / 🧾 receipt parsers                            */
/* ===================================================================== */
data class Parsed(val amount: Double?, val place: String, val type: String, val cur: String, val item: String = "", val cat: String? = null, val sub: String = "")

object Parsers {
    fun latin(t: String) = t.map { c -> when (c) { in '٠'..'٩' -> '0' + (c - '٠'); in '۰'..'۹' -> '0' + (c - '۰'); '٫' -> '.'; '٬' -> ','; else -> c } }.joinToString("")

    fun bankSms(raw: String): Parsed? {
        val b = latin(raw)
        if (Regex("رمز|OTP|كلمة المرور|verification|التحقق|code", RegexOption.IGNORE_CASE).containsMatchIn(b)) return null
        val isIn = Regex("إيداع|ايداع|راتب|حوالة واردة|وارد|مستلم|استلام|Credit(?!\\s*card)|deposit|refund|استرداد", RegexOption.IGNORE_CASE).containsMatchIn(b)
        val isOut = Regex("شراء|خصم|سحب|مدى|mada|Purchase|POS|Debit|دفع|سداد|حوالة صادرة|صادرة|مشتريات|Apple Pay|عملية", RegexOption.IGNORE_CASE).containsMatchIn(b)
        if (!isIn && !isOut) return null
        val m = Regex("(?:مبلغ|بمبلغ|المبلغ|Amount|amt|SAR|ر\\.?س|ريال)\\s*:?\\s*(?:SAR|ر\\.?س)?\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)", RegexOption.IGNORE_CASE).find(b)
            ?: Regex("([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*(?:SAR|ر\\.?س|ريال|SR)", RegexOption.IGNORE_CASE).find(b) ?: return null
        val amount = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        if (amount <= 0 || amount > 1e6) return null
        var place = Regex("(?:لدى|عند|من|في|التاجر|المتجر|at|At|Merchant|Mer)\\s*:?\\s*([^\\n\\r:]{2,40})").find(b)?.groupValues?.get(1) ?: ""
        place = place.replace(Regex("\\s*(?:بتاريخ|تاريخ|في\\s*\\d|on\\s.*|\\d{1,2}[/:-]\\d{1,2}.*|SAR.*|مبلغ.*|رصيد.*|بطاقة.*|card.*)$", RegexOption.IGNORE_CASE), "").replace(Regex("[*#]+"), "").trim()
        if (place.length < 2 || place.all { it.isDigit() }) place = ""
        val cur = if (Regex("EGP|جنيه", RegexOption.IGNORE_CASE).containsMatchIn(b)) "EGP" else "SAR"
        val type = if (isIn && !Regex("شراء|Purchase|POS", RegexOption.IGNORE_CASE).containsMatchIn(b)) "in" else "out"
        return Parsed(amount, place, type, cur)
    }

    fun guessPlace(place: String, map: Map<String, PlaceHit>): PlaceHit {
        val k = place.lowercase(); map[k]?.let { return it }
        Catalog.FAMOUS.firstOrNull { k.contains(it.lowercase()) }?.let { return PlaceHit(place = it) }
        fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE).containsMatchIn(k)
        return when {
            r("harfi|herfy|hrfy|albaik|baik|mcdonald|kfc|kudu|burger|shawar|pizza|domino|restaurant|مطعم|بيك|هرفي|كودو") -> PlaceHit(cat = "food")
            r("starbucks|dunkin|tim hortons|barns|cafe|coffee|كوفي|قهوة|كافيه") -> PlaceHit(cat = "food")
            r("panda|othaim|danube|lulu|carrefour|tamimi|بنده|العثيم|الدانوب|لولو|كارفور|ماركت|market|تموينات") -> PlaceHit(cat = "grocery")
            r("uber|careem|bolt|petrol|aldrees|sasco|naft|بنزين|محطة|الدريس|ساسكو") -> PlaceHit(cat = "transport")
            r("nahdi|aldawaa|pharm|صيدلية|النهدي|الدواء") -> PlaceHit(cat = "health")
            r("stc|mobily|zain|سوا|موبايلي|زين") -> PlaceHit(cat = "bills")
            else -> PlaceHit()
        }
    }

    private val NUMW = mapOf("صفر" to 0.0,"واحد" to 1.0,"وحده" to 1.0,"واحده" to 1.0,"اتنين" to 2.0,"اثنين" to 2.0,"إتنين" to 2.0,"تلاته" to 3.0,"تلاتة" to 3.0,"ثلاثة" to 3.0,"ثلاثه" to 3.0,"اربعه" to 4.0,"اربعة" to 4.0,"أربعة" to 4.0,"خمسه" to 5.0,"خمسة" to 5.0,"سته" to 6.0,"ستة" to 6.0,"سبعه" to 7.0,"سبعة" to 7.0,"تمانيه" to 8.0,"تمانية" to 8.0,"ثمانية" to 8.0,"تسعه" to 9.0,"تسعة" to 9.0,"عشره" to 10.0,"عشرة" to 10.0,
        "حداشر" to 11.0,"احداشر" to 11.0,"اتناشر" to 12.0,"اطناشر" to 12.0,"تلتاشر" to 13.0,"اربعتاشر" to 14.0,"خمستاشر" to 15.0,"ستاشر" to 16.0,"سبعتاشر" to 17.0,"تمنتاشر" to 18.0,"تسعتاشر" to 19.0,"عشرين" to 20.0,"تلاتين" to 30.0,"ثلاثين" to 30.0,"اربعين" to 40.0,"أربعين" to 40.0,"خمسين" to 50.0,"ستين" to 60.0,"سبعين" to 70.0,"تمانين" to 80.0,"ثمانين" to 80.0,"تسعين" to 90.0,
        "ميه" to 100.0,"مية" to 100.0,"مائة" to 100.0,"مئة" to 100.0,"ميت" to 100.0,"ميتين" to 200.0,"مئتين" to 200.0,"تلتميه" to 300.0,"تلتمية" to 300.0,"ربعميه" to 400.0,"ربعمية" to 400.0,"خمسميه" to 500.0,"خمسمية" to 500.0,"ستميه" to 600.0,"ستمية" to 600.0,"سبعميه" to 700.0,"سبعمية" to 700.0,"تمنميه" to 800.0,"تمنمية" to 800.0,"تسعميه" to 900.0,"تسعمية" to 900.0,"الف" to 1000.0,"ألف" to 1000.0,"آلاف" to 1000.0,"الاف" to 1000.0,"الفين" to 2000.0,"ألفين" to 2000.0,"نص" to .5,"ونص" to .5)
    private fun nv(w: String): Double? = NUMW[w] ?: (if (w.length > 1 && (w[0] == 'و' || w[0] == 'ب')) NUMW[w.substring(1)] else null) ?: (if (w.startsWith("وب")) NUMW[w.substring(2)] else null)
    private fun wordsToNum(ws: List<String>): Double? { var total = 0.0; var cur = 0.0; var used = false
        ws.forEach { w -> val v = nv(w) ?: return@forEach; used = true; when (v) { 1000.0 -> { total += (if (cur == 0.0) 1.0 else cur) * 1000; cur = 0.0 }; 2000.0 -> total += 2000; else -> cur += v } }
        return if (used) total + cur else null }

    fun voice(text: String, items: List<Item>, txPlaces: List<String>, map: Map<String, PlaceHit>): Parsed {
        val t = latin(text).replace(Regex("[،,]"), " ").trim(); val words = t.split(Regex("\\s+"))
        var amount = Regex("\\d+(?:\\.\\d+)?").findAll(t).map { it.value.toDouble() }.maxOrNull()
        if (amount == null) { var run = mutableListOf<String>(); var best = listOf<String>()
            words.forEach { w -> if (nv(w) != null) run.add(w) else { if (run.size > best.size) best = run; run = mutableListOf() } }; if (run.size > best.size) best = run; amount = wordsToNum(best) }
        val rest = words.filter { it.isNotEmpty() && !it.first().isDigit() && nv(it) == null && it !in listOf("ريال", "ريالات", "جنيه", "ب", "بـ", "من", "في", "عند") }.joinToString(" ")
        val cur0 = if (t.contains("جنيه")) "EGP" else "SAR"
        val type = if (Regex("مرتب|راتب|قبضت|دخل|عمولة|مكافأة").containsMatchIn(t)) "in" else "out"
        val places = (items.map { it.pl } + txPlaces).filter { it.isNotBlank() }.distinct() + Catalog.FAMOUS
        val place = places.firstOrNull { t.contains(it) } ?: ""
        val left = if (place.isNotEmpty()) rest.replace(place, "").trim() else rest
        val names = (items.map { it.nm } + Catalog.LIBF.map { it.name }).filter { it.isNotBlank() }.sortedByDescending { it.length }
        val item = names.firstOrNull { left.contains(it) } ?: left.replace(Regex("^(اشتريت|جبت|دفعت|صرفت)\\s*"), "").trim()
        val it = items.firstOrNull { it.nm == item && it.pl == place } ?: items.firstOrNull { it.nm == item }
        val lib = Catalog.LIBF.firstOrNull { it.name == item }
        var cat = it?.ct ?: lib?.cat ?: guessPlace(place, map).cat; var sub = it?.sb ?: lib?.sub ?: ""
        if (cat == null) when {
            Regex("الزوجة|مراتي|زوجتي|المدام").containsMatchIn(t) -> { cat = "family"; sub = "wife" }
            Regex("أمي|امي|ابويا|أبويا|الأهل|اهلي").containsMatchIn(t) -> { cat = "family"; sub = "parents" }
            Regex("البيت في مصر|بيت مصر").containsMatchIn(t) -> { cat = "family"; sub = "house" }
        }
        val cur = if (Regex("جنيه|ريال").containsMatchIn(t)) cur0 else it?.cu ?: lib?.cur ?: (if (cat == "family") "EGP" else cur0)
        return Parsed(amount, place, type, cur, item, cat, sub)
    }

    fun receipt(text: String): Pair<Double?, String> {
        val lines = latin(text).split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        fun nums(l: String) = Regex("\\d{1,6}(?:[.,]\\d{1,2})?").findAll(l).mapNotNull { it.value.replace(',', '.').toDoubleOrNull() }.filter { it > 0 && it < 100000 }.toList()
        var amount: Double? = null
        lines.filter { Regex("total|grand|net|amount|due|balance|الإجمالي|الاجمالي|إجمالي|اجمالي|المجموع|المبلغ|الصافي|المستحق", RegexOption.IGNORE_CASE).containsMatchIn(it) && !Regex("vat|tax|ضريبة", RegexOption.IGNORE_CASE).containsMatchIn(it) }
            .reversed().forEach { l -> if (amount == null) nums(l).maxOrNull()?.let { amount = it } }
        if (amount == null) amount = lines.flatMap { l -> Regex("\\d+[.,]\\d{2}\\b").findAll(l).mapNotNull { it.value.replace(',', '.').toDoubleOrNull() }.toList() }.maxOrNull()
        val place = (lines.firstOrNull { Regex("[A-Za-z\\u0600-\\u06FF]{3,}").containsMatchIn(it) && !Regex("فاتورة|invoice|receipt|tax|ضريبي|simplified", RegexOption.IGNORE_CASE).containsMatchIn(it) } ?: "")
            .replace(Regex("[^A-Za-z\\u0600-\\u06FF0-9 &'-]"), "").trim().take(30)
        return amount to place
    }
}

/* ===================================================================== */
/* 🧠 Coach — builds the tips list                                        */
/* ===================================================================== */
data class Tip(val e: String, val text: String, val color: Long, val action: String? = null)

object Coach {
    fun tips(c: Calc, title: (Tx) -> String, icon: (Tx) -> String): List<Tip> {
        val T = mutableListOf<Tip>(); fun add(e: String, t: String, col: Long, a: String? = null) { T += Tip(e, t, col, a) }
        val ym = c.currentYM(); val list = c.monthTx(ym); val sm = c.sums(list); val bt = c.budgetTotal
        val (a, b) = c.range(ym); val days = java.time.temporal.ChronoUnit.DAYS.between(a, b).toInt() + 1
        val passed = max(1, java.time.temporal.ChronoUnit.DAYS.between(a, c.now).toInt() + 1); val left = days - passed + 1
        val ACC = 0xFFD4AF37; val RED = 0xFFEF4444; val GRN = 0xFF4ADE80; val YEL = 0xFFFBBF24; val PUR = 0xFFA78BFA
        if (c.tx.isEmpty()) add("👋", "أهلاً! ابدأ بتسجيل أي مصروف النهارده — حتى لو قهوة. هتعلّم من مصاريفك وأديك نصايح على مقاسك.", ACC)
        if (bt <= 0) add("🎯", "لسه مفيش ميزانية. اختار واحدة جاهزة في دقيقة وأنا أحسبلك تصرف كام في اليوم.", YEL, "budget")
        if (bt > 0) {
            c.allowance()?.let { al ->
                if (al.todaySp > al.per) add("🚨", "صرفت النهارده ${c.money(al.todaySp)} وحدك النهارده ${c.money(al.per)}. الزيادة هتتوزع على باقي الشهر — خلّي بكرة يوم خفيف.", RED)
                else if (al.todaySp > 0) add("✅", "النهارده صرفت ${c.money(al.todaySp)} من ${c.money(al.per)} — فاضلك ${c.money(al.rest)}. كمّل كده 💪", GRN)
            }
            val proj = sm.out / passed * days
            if (passed >= 3 && proj > bt * 1.03) add("📈", "على المعدل ده هتصرف ${c.money(proj)} آخر الشهر، يعني زيادة ${c.money(proj - bt)}. قلّل ${c.money((proj - bt) / left)} في اليوم وترجع على الخط.", 0xFFFB923C)
            sm.byCat.forEach { (cat, v) -> val lim = c.s.budget[cat] ?: 0.0; if (lim <= 0 || cat in Catalog.SAVE_CATS) return@forEach
                val ct = Catalog.cat(cat)
                if (v >= lim) add("🔥", "قسم ${ct.e} ${ct.n} عدّى حده بـ ${c.money(v - lim)}. أي صرف زيادة فيه هياكل من ادخارك.", RED)
                else if (v >= lim * .8) add("⚠️", "قسم ${ct.e} ${ct.n} وصل ${(v / lim * 100).roundToInt()}% وفاضل $left يوم.", YEL) }
            val sv = sm.byCat["savings"] ?: 0.0; val svB = c.s.budget["savings"] ?: 0.0
            if (svB > 0 && sv < svB && passed >= 2) add("🔒", "لسه ادخرت ${c.money(sv)} من ${c.money(svB)} الشهر ده. حوّل الباقي لحساب الادخار دلوقتي قبل ما يتصرف — وسجّله في قسم 🏦 ادخار.", YEL)
            else if (svB > 0 && sv >= svB) add("🏆", "برافو! ادخرت ${c.money(sv)} الشهر ده — الهدف اتحقق 🎉", GRN)
        }
        val st = c.streak(); if (st >= 2) add("🔥", "سلسلتك $st يوم تحت حدك اليومي! متكسرهاش النهارده.", 0xFFFB923C)
        val bi = list.filter { it.type == "out" && it.item.isNotBlank() && it.cat in listOf("food", "fun", "grocery") }.groupBy { it.item }
        bi.maxByOrNull { e -> e.value.sumOf { c.sar(it) } }?.let { (name, l) -> if (l.size >= 3) {
            val v = l.sumOf { c.sar(it) }; val yearly = v / passed * 365
            add("🔍", "«$name» اتكرر ${l.size} مرات بـ ${c.money(v)}. على المعدل ده = ${c.money(yearly)} في السنة. لو نصّيته توفر ${c.money(yearly / 2)}.", 0xFF22D3EE)
            val wkStart = c.now.minusDays(((c.now.dayOfWeek.value % 7) + 1L) % 7); val wkN = c.tx.count { it.item == name && it.date >= wkStart.toString() }
            val goal = max(1, floor(l.size.toDouble() / passed * 7 / 2).toInt())
            add("🏅", "تحدي الأسبوع: «$name» $goal مرات بس لحد الجمعة. عملت $wkN لحد دلوقتي ${if (wkN <= goal) "✅" else "❌"}", if (wkN <= goal) GRN else RED) } }
        val out = list.filter { it.type == "out" }; val food = out.filter { it.cat == "food" }.sumOf { c.sar(it) }
        if (sm.out > 0 && food / sm.out > .35 && passed >= 5) add("🍔", "الأكل برة واخد ${(food / sm.out * 100).roundToInt()}% من مصروفك. جرّب وجبة واحدة من البقالة كل يوم — ده لوحده بيفرق مئات الريالات.", 0xFFF472B6)
        val deliv = out.count { Regex("توصيل|هنقرستيشن|جاهز|مرسول|كيتا").containsMatchIn(it.item + it.place) }
        if (deliv >= 4) add("🛵", "طلبت توصيل $deliv مرات الشهر ده. رسوم التوصيل لوحدها ممكن توصل لوجبة كاملة كل أسبوع.", 0xFFF472B6)
        val egT = c.egTotal(); if (egT > 0) { val sp = list.filter { it.cat == "family" }.sumOf { c.toEGP(it.amount, it.cur) }; if (sp > egT) add("🇪🇬", "مصاريف البيت في مصر عدّت ميزانيتها بـ ${Calc.fmt(sp - egT)} ج.م.", RED, "egypt") }
        c.recurring(icon).filter { !it.paid && it.days in 0..3 }.forEach { add("🔁", "${it.e} ${it.name} ميعاده ${when (it.days) { 0 -> "النهارده"; 1 -> "بكرة"; else -> "بعد ${it.days} يوم" }} — حوالي ${c.money(it.amount)}.", PUR, "budget") }
        val fm = c.s.funds.sumOf { f -> val s = c.fundStats(f); if (s.left > 0 && s.thisM < s.monthly) s.monthly - s.thisM else 0.0 }
        if (fm > 0) add("🗓️", "أقساط صناديقك (تذاكر، إقامة…) الشهر ده: ${c.money(fm)} لسه ماتحطتش.", PUR, "budget")
        c.s.goals.forEach { g -> if (g.tg <= 0) return@forEach; val s = c.goalStats(g); if (s.left > 0 && s.eta != null) add(g.em, "هدف ${g.nm}: فاضل ${c.money(s.left)} — هتوصله بعد ${s.eta} شهر على معدلك.", ACC, "budget") }
        if (LocalDateTime.now().hour >= 20 && c.tx.none { it.date == c.today }) add("📝", "ماسجلتش أي حاجة النهارده. افتكر صرفت إيه وسجّله دلوقتي قبل ما تنسى.", YEL)
        add("💡", "نصيحة اليوم: " + Catalog.TIPS[(LocalDate.now().toEpochDay() % Catalog.TIPS.size).toInt()], 0xFF8A8270)
        return T
    }
}
