package com.ihab.money.data

import java.time.LocalDate

/** Sample data for screenshots/testing only (opened with the "demo" extra). */
object Demo {
    fun seed() {
        if (Repo.tx.value.isNotEmpty()) return
        val d = LocalDate.now()
        fun t(days: Long, type: String, amount: Double, cat: String, item: String = "", place: String = "", cur: String = "SAR", sub: String = "", hour: Int = 13) =
            Tx(Repo.uid() + days + amount.toInt(), type, amount, cur, cat, item, place, sub, "", d.minusDays(days).toString(), d.minusDays(days).toString() + "T%02d:10:00".format(hour))
        listOf(
            t(16, "in", 6000.0, "salary", "المرتب"), t(15, "out", 3000.0, "savings", "ادخار الشهر"), t(15, "out", 1000.0, "rent", "الإيجار"),
            t(14, "out", 230.0, "bills", "نت البيت", "STC"), t(9, "out", 25.0, "food", "برجر", "هرفي"), t(7, "out", 22.0, "food", "برجر", "البيك"),
            t(5, "out", 25.0, "food", "برجر", "هرفي"), t(3, "out", 19.0, "food", "قهوة", "ستاربكس", hour = 9), t(2, "out", 19.0, "food", "قهوة", "ستاربكس", hour = 9),
            t(1, "out", 120.0, "grocery", "مقاضي الأسبوع", "بنده"), t(1, "out", 2000.0, "family", "مصروف الأهل", cur = "EGP", sub = "parents"),
            t(0, "out", 19.0, "food", "قهوة", "ستاربكس", hour = 9), t(0, "out", 35.0, "food", "وجبة برجر كاملة", "هرفي"),
        ).forEach { Repo.saveTx(it, true) }
        Repo.update { it.copy(api = "", rate = 13.2, budget = mapOf("savings" to 3000.0, "rent" to 1000.0, "bills" to 450.0, "food" to 850.0, "grocery" to 125.0, "transport" to 150.0, "clothes" to 125.0, "fun" to 125.0, "other" to 175.0),
            items = listOf(Item("i1", "قهوة", "ستاربكس", 19.0, "SAR", "food", "out", "☕"), Item("i2", "برجر", "هرفي", 25.0, "SAR", "food", "out", "🍔"), Item("i3", "شاورما", "شاورمر", 12.0, "SAR", "food", "out", "🌯"), Item("i4", "مقاضي الأسبوع", "بنده", 120.0, "SAR", "grocery", "out", "🛒")),
            egypt = Egypt(listOf(Sub("wife", "الزوجة", "👩", 0.0), Sub("house", "مصاريف البيت", "🏠", 3000.0), Sub("parents", "الأهل", "👨‍👩‍👦", 2500.0), Sub("egbills", "فواتير مصر", "🧾", 500.0))),
            goals = DEFAULT_GOALS.map { if (it.id == "g2") it.copy(target = 150000.0) else it },
            funds = listOf(Fund("f1", "تذكرة مصر", "✈️", 1500.0, d.plusMonths(6).toString())),
            smsPending = listOf(SmsPending("s1", d.toString(), 25.5, "HERFY TABUK", "out", "SAR", "شراء")),
        ) }
    }
}
