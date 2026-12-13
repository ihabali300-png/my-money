package com.ihab.money.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/* ------------------------------------------------------------------ */
/* Room: transactions + sync queue (everything lives on the phone)     */
/* ------------------------------------------------------------------ */
@Entity(tableName = "tx")
data class Tx(
    @PrimaryKey val id: String,
    val type: String,          // "in" | "out"
    val amount: Double,
    val cur: String,           // "SAR" | "EGP"
    val cat: String,
    val item: String = "",
    val place: String = "",
    val sub: String = "",      // Egypt sub-item (wife, house…)
    val note: String = "",
    val date: String,          // yyyy-MM-dd
    val created: String = "",  // ISO time
)

@Entity(tableName = "ops")
data class Op(@PrimaryKey(autoGenerate = true) val seq: Long = 0, val json: String)

@Dao
interface TxDao {
    @Query("SELECT * FROM tx") suspend fun all(): List<Tx>
    @Upsert suspend fun upsert(t: Tx)
    @Query("DELETE FROM tx WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM tx") suspend fun clear()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(l: List<Tx>)
    @Transaction suspend fun replaceAll(l: List<Tx>) { clear(); insertAll(l) }

    @Query("SELECT * FROM ops ORDER BY seq LIMIT 1") suspend fun firstOp(): Op?
    @Query("SELECT COUNT(*) FROM ops") suspend fun opCount(): Int
    @Query("SELECT COUNT(*) FROM ops") fun opCountFlow(): Flow<Int>
    @Insert suspend fun addOp(o: Op)
    @Query("DELETE FROM ops WHERE seq = :seq") suspend fun removeOp(seq: Long)
    @Query("DELETE FROM ops") suspend fun clearOps()
}

@Database(entities = [Tx::class, Op::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() { abstract fun dao(): TxDao }

/* ------------------------------------------------------------------ */
/* JSON models (same shape as the web version / the sheet's settings) */
/* Fields are nullable on purpose: Gson may leave missing keys null.  */
/* ------------------------------------------------------------------ */
data class Item(val id: String? = null, val name: String? = null, val place: String? = "", val price: Double? = 0.0, val cur: String? = "SAR",
                val cat: String? = "other", val type: String? = "out", val e: String? = null, val sub: String? = "") {
    val nm get() = name.orEmpty(); val pl get() = place.orEmpty(); val pr get() = price ?: 0.0; val cu get() = cur ?: "SAR"
    val ct get() = cat ?: "other"; val tp get() = type ?: "out"; val sb get() = sub.orEmpty()
}
data class Sub(val id: String? = null, val name: String? = null, val e: String? = "📦", val budget: Double? = 0.0) {
    val nm get() = name.orEmpty(); val em get() = e ?: "📦"; val bd get() = budget ?: 0.0
}
data class Egypt(val subs: List<Sub>? = null) { val list get() = subs.orEmpty() }
data class Goal(val id: String? = null, val name: String? = null, val e: String? = "🎯", val cat: String? = "savings", val target: Double? = 0.0) {
    val nm get() = name.orEmpty(); val em get() = e ?: "🎯"; val ct get() = cat ?: "savings"; val tg get() = target ?: 0.0
}
data class Fund(val id: String? = null, val name: String? = null, val e: String? = "✈️", val amount: Double? = 0.0, val due: String? = "") {
    val nm get() = name.orEmpty(); val em get() = e ?: "✈️"; val am get() = amount ?: 0.0; val du get() = due.orEmpty()
}
data class SmsPending(val id: String, val date: String, val amount: Double, val place: String, val type: String, val cur: String, val body: String)
data class PlaceHit(val cat: String? = null, val item: String? = null, val place: String? = null)

val DEFAULT_SUBS = listOf(Sub("wife", "الزوجة", "👩", 0.0), Sub("house", "مصاريف البيت", "🏠", 0.0), Sub("parents", "الأهل", "👨‍👩‍👦", 0.0), Sub("egbills", "فواتير مصر", "🧾", 0.0))
val DEFAULT_GOALS = listOf(Goal("g1", "ادخار عام", "🏦", "savings", 0.0), Goal("g2", "العمارة", "🏗️", "building", 0.0), Goal("g3", "الخطوبة والجواز", "💍", "wedding", 0.0))

/** Everything that is not a transaction. Saved to SharedPreferences as JSON. */
data class Settings(
    val budget: Map<String, Double> = emptyMap(),
    val items: List<Item> = emptyList(),
    val egypt: Egypt = Egypt(DEFAULT_SUBS),
    val goals: List<Goal> = DEFAULT_GOALS,
    val funds: List<Fund> = emptyList(),
    val rate: Double = 0.0, val rateAuto: Boolean = true, val rateDate: String = "",
    val disp: String = "SAR", val start: Int = 1, val theme: String = "gold", val salary: Double = 6000.0,
    val hand: String = "right", val notifOn: Boolean = false, val notifHour: Int = 22,
    val api: String = "https://script.google.com/macros/s/AKfycbw0htDZJS30Rb8d9S16gOSS7CdlnKFldBwlfZbsfiwL-ADByppjFW1fJPT6YC3c34FUpg/exec",
    val token: String = "ihab-money",
    val aiKey: String = "",
    val smsPending: List<SmsPending> = emptyList(), val smsSeen: List<String> = emptyList(), val smsLast: Long = 0,
    val placeMap: Map<String, PlaceHit> = emptyMap(), val alerts: Map<String, Int> = emptyMap(), val usedSms: Boolean = false,
    val lastSync: Long = 0,
)
