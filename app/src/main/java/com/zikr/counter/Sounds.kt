package com.zikr.counter

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.io.FileOutputStream

object Sounds {

    class Cat(val name: String, val sub: String, val url: String)

    /** One-tap salawat downloads for the voice reminder, hosted on archive.org. */
    val catalog = listOf(
        Cat(
            "الصلاة على النبي ﷺ — بدر النفيس", "مكررة • 18 ثانية",
            "https://archive.org/download/20250731_20250731_2344/" +
                "%D8%A7%D9%84%D8%B5%D9%84%D8%A7%D8%A9%20%D8%B9%D9%84%D9%89%20" +
                "%D8%A7%D9%84%D9%86%D8%A8%D9%8A%20%D9%85%D9%83%D8%B1%D8%B1%D8%A9%20" +
                "%D8%A8%D8%AF%D8%B1%20%D8%A7%D9%84%D9%86%D9%81%D9%8A%D8%B3.mp3"
        ),
        Cat(
            "اللهم صل على النبي — منصور السالمي", "12 ثانية",
            "https://archive.org/download/100-.-salawat-repeated-100-times-1/" +
                "%D8%A7%D9%84%D9%84%D9%87%D9%85%20%D8%B5%D9%84%20%D8%B9%D9%84%D9%89%20" +
                "%D8%A7%D9%84%D9%86%D8%A8%D9%8A%20%20%D9%85%D9%86%D8%B5%D9%88%D8%B1%20" +
                "%D8%A7%D9%84%D8%B3%D8%A7%D9%84%D9%85%D9%8A%20...mp3"
        ),
        Cat(
            "صل على محمد ﷺ", "نغمة قصيرة • 5 ثواني",
            "https://archive.org/download/100-.-salawat-repeated-100-times-1/" +
                "%D9%86%D8%BA%D9%85%D8%A9%20%20%D8%B5%D9%84%D9%8A%20%D8%B9%D9%84%D9%89%20" +
                "%D9%85%D8%AD%D9%85%D8%AF%20%EF%B7%BA.mp3"
        ),
        Cat(
            "الصلاة على النبي محمد ﷺ", "للرسائل • 4 ثواني",
            "https://archive.org/download/100-.-salawat-repeated-100-times-1/" +
                "%D8%A7%D9%84%D8%B5%D9%84%D8%A7%D8%A9%20%D8%B9%D9%84%D9%89%20" +
                "%D8%A7%D9%84%D9%86%D8%A8%D9%8A%20%D9%85%D8%AD%D9%85%D8%AF%20" +
                "%D9%84%D9%84%D8%B1%D8%B3%D8%A7%D8%A6%D9%84.mp3"
        ),
        Cat(
            "الصلاة على النبي ﷺ مكررة 100 مرة", "9 دقائق للاستماع",
            "https://archive.org/download/100-.-salawat-repeated-100-times-1/" +
                "%D8%A7%D9%84%D8%B5%D9%84%D8%A7%D8%A9%20%D8%B9%D9%84%D9%89%20" +
                "%D8%A7%D9%84%D9%86%D8%A8%D9%8A%20-%20%D9%85%D9%83%D8%B1%D8%B1%D8%A9%20" +
                "100%20%D9%85%D8%B1%D8%A9%20.%20Salawat%20-%20repeated%20100%20times.mp3"
        )
    )

    private fun dir(c: Context): File {
        val d = File(c.filesDir, "sounds")
        if (!d.exists()) d.mkdirs()
        return d
    }

    fun file(c: Context, idx: Int): File = File(dir(c), "snd_" + idx + ".dat")

    private fun nameKey(idx: Int): String = "snd_name_" + idx

    fun list(c: Context): List<Pair<Int, String>> {
        val p = Prefs.of(c)
        val n = p.getInt(Keys.SND_NEXT, 0)
        val out = ArrayList<Pair<Int, String>>()
        for (i in 0 until n) {
            val name = p.getString(nameKey(i), null)
            if (name != null && file(c, i).exists()) {
                out.add(Pair(i, name))
            }
        }
        return out
    }

    fun add(c: Context, uri: Uri): Boolean {
        val p = Prefs.of(c)
        val idx = p.getInt(Keys.SND_NEXT, 0)
        var name = "صوت " + (idx + 1)
        try {
            val cur = c.contentResolver.query(uri, null, null, null, null)
            if (cur != null) {
                if (cur.moveToFirst()) {
                    val col = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (col >= 0) {
                        val n = cur.getString(col)
                        if (n != null && n.isNotEmpty()) name = n
                    }
                }
                cur.close()
            }
        } catch (e: Exception) {
        }
        return try {
            val ins = c.contentResolver.openInputStream(uri)
            if (ins == null) {
                false
            } else {
                val dest = file(c, idx)
                val out = FileOutputStream(dest)
                ins.copyTo(out)
                out.close()
                ins.close()
                if (dest.length() < 1000L) {
                    dest.delete()
                    false
                } else {
                    p.edit()
                        .putString(nameKey(idx), name)
                        .putInt(Keys.SND_NEXT, idx + 1)
                        .putInt(Keys.SND_SEL, idx)
                        .apply()
                    true
                }
            }
        } catch (e: Exception) {
            false
        }
    }

    fun addUrl(c: Context, name: String, url: String, done: (Boolean) -> Unit) {
        if (!url.startsWith("https://")) {
            done(false)
            return
        }
        val app = c.applicationContext
        Thread {
            var ok = false
            var dest: File? = null
            try {
                val idx = Prefs.of(app).getInt(Keys.SND_NEXT, 0)
                val con = URL(url).openConnection() as HttpURLConnection
                con.connectTimeout = 15000
                con.readTimeout = 30000
                con.setRequestProperty("User-Agent", "Mozilla/5.0")
                if (con.responseCode == 200) {
                    val d = file(app, idx)
                    dest = d
                    var total = 0L
                    con.inputStream.use { ins ->
                        FileOutputStream(d).use { out ->
                            val buf = ByteArray(8192)
                            while (true) {
                                val n = ins.read(buf)
                                if (n < 0) break
                                total += n
                                if (total > 60_000_000L) throw Exception("file too large")
                                out.write(buf, 0, n)
                            }
                        }
                    }
                    if (d.length() > 10000L) {
                        Prefs.of(app).edit()
                            .putString(nameKey(idx), name)
                            .putInt(Keys.SND_NEXT, idx + 1)
                            .putInt(Keys.SND_SEL, idx)
                            .apply()
                        ok = true
                    } else {
                        d.delete()
                    }
                }
                con.disconnect()
            } catch (e: Exception) {
                dest?.delete()
            }
            Handler(Looper.getMainLooper()).post { done(ok) }
        }.start()
    }

    fun remove(c: Context, idx: Int) {
        val p = Prefs.of(c)
        file(c, idx).delete()
        val ed = p.edit()
        ed.remove(nameKey(idx))
        if (p.getInt(Keys.SND_SEL, 0) == idx) {
            var other = -1
            for (pr in list(c)) {
                if (pr.first != idx) {
                    other = pr.first
                    break
                }
            }
            ed.putInt(Keys.SND_SEL, if (other >= 0) other else 0)
        }
        ed.apply()
    }
}
