package com.ihab.money.notify

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import com.ihab.money.MainActivity
import com.ihab.money.R
import com.ihab.money.data.Repo
import com.ihab.money.data.SmsPending
import com.ihab.money.domain.Parsers
import java.time.Instant
import java.time.ZoneId
import java.util.Calendar

object Notifier {
    const val CH = "felousy"
    private const val PREF = "felousy_notif"

    fun channel(c: Context) {
        if (Build.VERSION.SDK_INT >= 26) c.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CH, "فلوسي", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "تذكير المصاريف ونصايح الميزانية" })
    }

    fun show(c: Context, id: Int, title: String, body: String) {
        channel(c)
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val pi = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(c, CH).setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body)).setColor(0xFFD4AF37.toInt()).setAutoCancel(true).setContentIntent(pi).build()
        try { c.getSystemService(NotificationManager::class.java).notify(id, n) } catch (_: SecurityException) { }
    }

    /** Daily reminder: the text is refreshed every time the app is opened. */
    fun setDaily(c: Context, on: Boolean, hour: Int, title: String, body: String) {
        c.getSharedPreferences(PREF, 0).edit().putBoolean("on", on).putInt("h", hour).putString("title", title).putString("body", body).apply()
        schedule(c)
    }
    fun schedule(c: Context) {
        val p = c.getSharedPreferences(PREF, 0); val am = c.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(c, 7, Intent(c, DailyReceiver::class.java).setAction("felousy.DAILY"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.cancel(pi); if (!p.getBoolean("on", false)) return
        val t = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, p.getInt("h", 22)); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
        if (t.timeInMillis <= System.currentTimeMillis()) t.add(Calendar.DAY_OF_MONTH, 1)
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, t.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }
    fun fireDaily(c: Context) { val p = c.getSharedPreferences(PREF, 0); show(c, 1, p.getString("title", "فلوسي 💰") ?: "فلوسي 💰", p.getString("body", "سجّلت مصاريف النهارده؟") ?: "") }
}

class DailyReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.action) { Intent.ACTION_BOOT_COMPLETED, "android.intent.action.MY_PACKAGE_REPLACED" -> Notifier.schedule(c); else -> Notifier.fireDaily(c) }
    }
}

/** 📩 bank SMS arrived → small notification. The app itself reads the inbox when opened. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val body = Telephony.Sms.Intents.getMessagesFromIntent(i).joinToString("") { it.messageBody ?: "" }
        val p = Parsers.bankSms(body) ?: return
        Notifier.show(c, 2000 + (System.currentTimeMillis() % 1000).toInt(), "📩 ${if (p.type == "in") "دخل" else "مصروف"} ${com.ihab.money.domain.Calc.fmt(p.amount ?: 0.0)} ${if (p.cur == "EGP") "جنيه" else "ريال"}${if (p.place.isNotBlank()) " — " + p.place else ""}", "دوس عشان تسجّله في فلوسي بدوسة")
    }
}

object SmsReader {
    fun has(c: Context) = c.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
    /** Reads new bank messages into the «pending» list. Returns how many were added. */
    fun scan(c: Context): Int {
        if (!has(c)) return 0
        val s = Repo.settings.value; val since = if (s.smsLast > 0) s.smsLast else System.currentTimeMillis() - 10L * 86400000
        val found = mutableListOf<SmsPending>(); var last = s.smsLast; val seen = s.smsSeen.toMutableList()
        try {
            c.contentResolver.query(Uri.parse("content://sms/inbox"), arrayOf("_id", "body", "date"), "date > ?", arrayOf(since.toString()), "date DESC")?.use { cur ->
                var n = 0
                while (cur.moveToNext() && n++ < 300) {
                    val id = "s" + cur.getString(0); val body = cur.getString(1) ?: ""; val date = cur.getLong(2); last = maxOf(last, date)
                    if (id in seen) continue; seen += id
                    val p = Parsers.bankSms(body) ?: continue
                    found += SmsPending(id, Instant.ofEpochMilli(date).atZone(ZoneId.systemDefault()).toLocalDate().toString(), p.amount ?: 0.0, p.place, p.type, p.cur, body.take(220))
                }
            }
        } catch (_: Exception) { }
        Repo.update { it.copy(smsPending = found + it.smsPending, smsSeen = seen.takeLast(500), smsLast = last) }
        return found.size
    }
    fun addManual(text: String): Boolean {
        val p = Parsers.bankSms(text) ?: return false
        val sp = SmsPending("p" + System.currentTimeMillis(), java.time.LocalDate.now().toString(), p.amount ?: 0.0, p.place, p.type, p.cur, text.take(220))
        Repo.update { it.copy(smsPending = listOf(sp) + it.smsPending) }; return true
    }
}
