package com.ihab.money.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class RLine(val name: String, val price: Double, val cat: String)
data class Receipt(val place: String, val date: String?, val total: Double, val lines: List<RLine>)

/** Reads a receipt photo (Arabic or English) with Gemini, using the user's own free API key. */
object ReceiptAi {
    class Fail(m: String, val badKey: Boolean = false) : Exception(m)

    private val MODELS = listOf("gemini-flash-latest", "gemini-3.8-flash", "gemini-3.5-flash-lite")

    private const val PROMPT = "Read this shop receipt (Arabic and/or English). Return JSON only: " +
        "{\"place\":string,\"date\":\"yyyy-MM-dd\" or \"\",\"total\":number,\"items\":[{\"name\":string,\"qty\":number,\"price\":number,\"cat\":string}]}. " +
        "Include every purchased line. price is the amount paid for the whole line (all units, VAT included). total is the final amount paid. " +
        "name: the Arabic name if printed, otherwise as printed. Do not list VAT, subtotal, change or payment lines as items. " +
        "cat is one of: food, grocery, transport, bills, clothes, fun, health, gifts, other. " +
        "If the picture is not a receipt return an empty items array. Never invent lines."

    private fun jpeg(c: Context, u: Uri): ByteArray {
        val max = 2000
        val bmp: Bitmap = if (Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, u)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val big = maxOf(info.size.width, info.size.height)
            if (big > max) d.setTargetSize(info.size.width * max / big, info.size.height * max / big)
        } else c.contentResolver.openInputStream(u).use { s -> BitmapFactory.decodeStream(s, null, BitmapFactory.Options().apply { inSampleSize = 2 }) }
            ?: throw Fail("مقدرتش أفتح الصورة")
        return ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
    }

    suspend fun read(c: Context, u: Uri, key: String): Receipt = withContext(Dispatchers.IO) {
        val img = Base64.encodeToString(jpeg(c, u), Base64.NO_WRAP)
        val parts = JsonArray().apply {
            add(JsonObject().apply { addProperty("text", PROMPT) })
            add(JsonObject().apply { add("inline_data", JsonObject().apply { addProperty("mime_type", "image/jpeg"); addProperty("data", img) }) })
        }
        val body = JsonObject().apply {
            add("contents", JsonArray().apply { add(JsonObject().apply { add("parts", parts) }) })
            add("generationConfig", JsonObject().apply { addProperty("response_mime_type", "application/json"); addProperty("temperature", 0) })
        }.toString().toByteArray()

        var last: Fail = Fail("الخدمة مش متاحة دلوقتي، جرّب تاني")
        for (m in MODELS) {
            val h = URL("https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent").openConnection() as HttpURLConnection
            try {
                h.requestMethod = "POST"; h.doOutput = true; h.connectTimeout = 20000; h.readTimeout = 90000
                h.setRequestProperty("Content-Type", "application/json"); h.setRequestProperty("x-goog-api-key", key)
                h.outputStream.use { it.write(body) }
                val code = h.responseCode
                if (code == 200) return@withContext parse(h.inputStream.bufferedReader().use { it.readText() })
                val err = h.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code == 401 || code == 403 || err.contains("API key", true) || err.contains("API_KEY")) throw Fail("المفتاح مش مقبول، راجعه", true)
                last = if (code == 429) Fail("وصلت لحد الاستخدام المجاني، جرّب بعد شوية") else Fail("الخدمة رجّعت خطأ ($code)، جرّب تاني")
            } catch (e: java.io.IOException) { throw Fail("مفيش نت، جرّب تاني") }
            finally { h.disconnect() }
        }
        throw last
    }

    private fun parse(txt: String): Receipt {
        try {
            val out = JsonParser.parseString(txt).asJsonObject.getAsJsonArray("candidates")[0].asJsonObject
                .getAsJsonObject("content").getAsJsonArray("parts").joinToString("") { it.asJsonObject.get("text")?.asString.orEmpty() }
            val j = JsonParser.parseString(out.trim().removePrefix("```json").removeSuffix("```")).asJsonObject
            fun JsonObject.s(k: String) = get(k)?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            fun JsonObject.n(k: String) = get(k)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asDouble }.getOrNull() } ?: 0.0
            val lines = j.getAsJsonArray("items")?.mapNotNull { e -> val o = e.asJsonObject
                val q = o.n("qty"); val name = o.s("name") + if (q > 1 && q % 1.0 == 0.0) " ×${q.toInt()}" else ""
                if (o.s("name").isBlank() || o.n("price") <= 0) null else RLine(name, o.n("price"), o.s("cat").ifBlank { "other" }) }.orEmpty()
            val date = j.s("date").takeIf { runCatching { java.time.LocalDate.parse(it) }.isSuccess }
            return Receipt(j.s("place"), date, j.n("total"), lines)
        } catch (e: Exception) { throw Fail("مقدرتش أفهم الفاتورة، صوّرها أوضح") }
    }
}
