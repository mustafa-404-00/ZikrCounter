package com.zikr.counter

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import android.util.Base64

object AdhanSounds {

    class Cat(val name: String, val sub: String, val group: String, val fajr: Boolean, val urls: List<String>) {
        constructor(name: String, sub: String, group: String, url: String) : this(name, sub, group, false, listOf(url))
    }

    private const val HOST = "https://raw.githubusercontent.com/mustafa-404-00/ZikrCounter/yaqeen-sounds/sounds/"

    /** Organized one-tap adhan downloads. Mustaf's own files first, original quality. */
    val catalog = listOf(
        Cat(
            "الأذان الأروع", "للفجر 🌙 • اختيار مصطفى • جودة أصلية", "اختيارات مصطفى", true,
            (0..7).map { HOST + "adhan-beautiful.mp3.b64.part0" + it }
        ),
        Cat(
            "ماهر المعيقلي", "اختيار مصطفى • جودة أصلية", "اختيارات مصطفى", false,
            listOf(HOST + "adhan-muaiqly.mp3.b64.part00", HOST + "adhan-muaiqly.mp3.b64.part01")
        ),
        Cat("مشاري راشد العفاسي", "الأشهر", "أصوات مشهورة",
            "https://archive.org/download/AdhanMisharyRashid/Adhan%20Mishary%20Rashid.mp3"),
        Cat("مصطفى النعمان", "من المسجد النبوي", "أصوات مشهورة",
            "https://archive.org/download/numan/numan.mp3"),
        Cat("أحمد العمادي", "من قطر", "أصوات مشهورة",
            "https://archive.org/download/AdanByAhmadAlemadiQatar/Adan%20by%20Ahmad%20Alemadi%20Qatar-%D8%A3%D8%B0%D8%A7%D9%86%20%D8%A8%D8%B5%D9%88%D8%AA%20%D8%A3%D8%AD%D9%85%D8%AF%20%D8%A7%D9%84%D8%B9%D9%85%D8%A7%D8%AF%D9%8A%20%D9%82%D8%B7%D8%B1.mp3"),
        Cat("إبراهيم البلوشي", "", "أصوات مشهورة",
            "https://archive.org/download/EbriheemAlbaloshi/1.mp3"),
        Cat("مصطفى إسماعيل", "من الأزهر 1960", "من مصر والشام",
            "https://archive.org/download/Mustafa_Azan/05-Azan_AlAzhar_1960%20(Fajr.Balad.Shams).mp3"),
        Cat("محمد صديق المنشاوي", "تسجيل نادر", "من مصر والشام",
            "https://archive.org/download/Athanlelmenshawy/%D8%A3%D8%B0%D8%A7%D9%86%20%D8%A7%D9%84%D8%B4%D9%8A%D8%AE%20%D9%85%D8%AD%D9%85%D8%AF%20%D8%B5%D8%AF%D9%8A%D9%82%20%D8%A7%D9%84%D9%85%D9%86%D8%B4%D8%A7%D9%88%D9%8A.mp3"),
        Cat("علي محمود", "صوت مصر القديم", "من مصر والشام",
            "https://archive.org/download/hanyelbaik1971_hotmail_201307/%25D8%25A3%25D8%25B0%25D8%25A7%25D9%2586%20%25D8%25A7%25D9%2584%25D8%25B4%25D9%258A%25D8%25AE%20%25D8%25B9%25D9%2584%25D9%258A%20%25D9%2585%25D8%2585%25D9%2585%25D9%2588%25D8%25AF.mp3"),
        Cat("راغب مصطفى غلوش", "", "من مصر والشام",
            "https://archive.org/download/azan.raghib/azan.raghib.mp3"),
        Cat("حمزة الحلبية", "", "من مصر والشام",
            "https://archive.org/download/AdhaN_M_up-by-muslem/001-.mp3"),
        Cat("أذان القدس", "", "من مصر والشام",
            "https://archive.org/download/AdhaN_M_up-by-muslem/007--.mp3")
    )

    private fun dir(c: Context): File {
        val d = File(c.filesDir, "adhan")
        if (!d.exists()) d.mkdirs()
        return d
    }

    fun file(c: Context, idx: Int): File = File(dir(c), "a_" + idx + ".dat")

    private fun nameKey(idx: Int): String = "ak_snd_name_" + idx

    fun list(c: Context): List<Pair<Int, String>> {
        val p = Prefs.of(c)
        val out = ArrayList<Pair<Int, String>>()
        for (i in 0 until p.getInt(AK.SND_NEXT, 0)) {
            val n = p.getString(nameKey(i), null)
            if (n != null && file(c, i).exists()) out.add(Pair(i, n))
        }
        return out
    }

    private fun save(c: Context, idx: Int, name: String, fajr: Boolean = false) {
        val p = Prefs.of(c)
        val ed = p.edit().putString(nameKey(idx), name).putInt(AK.SND_NEXT, idx + 1)
        if (fajr) ed.putInt(AK.SEL_FAJR, idx) else ed.putInt(AK.SEL, idx)
        ed.apply()
    }

    fun selectByName(c: Context, name: String, fajr: Boolean): Boolean {
        for (s in list(c)) if (s.second == name) {
            val ed = Prefs.of(c).edit()
            if (fajr) ed.putInt(AK.SEL_FAJR, s.first) else ed.putInt(AK.SEL, s.first)
            ed.apply(); return true
        }
        return false
    }

    fun addUri(c: Context, uri: Uri): Boolean {
        val idx = Prefs.of(c).getInt(AK.SND_NEXT, 0)
        var name = "أذان " + (idx + 1)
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
                    save(c, idx, name)
                    true
                }
            }
        } catch (e: Exception) {
            false
        }
    }

    fun addUrl(c: Context, name: String, urls: List<String>, fajr: Boolean, done: (Boolean) -> Unit) {
        // Only encrypted downloads, so a pasted link cannot be intercepted
        // or silently replaced on the network.
        if (urls.isEmpty() || urls.any { !it.startsWith("https://") }) {
            done(false)
            return
        }
        val app = c.applicationContext
        Thread {
            var ok = false
            var dest: File? = null
            try {
                val idx = Prefs.of(app).getInt(AK.SND_NEXT, 0)
                val d = file(app, idx)
                dest = d
                var total = 0L
                FileOutputStream(d).use { out ->
                    for (url in urls) {
                        val con = URL(url).openConnection() as HttpURLConnection
                        con.connectTimeout = 15000
                        con.readTimeout = 60000
                        con.setRequestProperty("User-Agent", "Mozilla/5.0")
                        if (con.responseCode != 200) throw Exception("download failed")
                        if (url.contains(".b64")) {
                            val text = con.inputStream.bufferedReader().readText()
                            val bytes = Base64.decode(text, Base64.DEFAULT)
                            total += bytes.size
                            if (total > 60_000_000L) throw Exception("file too large")
                            out.write(bytes)
                        } else {
                            con.inputStream.use { ins ->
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
                        con.disconnect()
                    }
                }
                if (d.length() > 20000L) {
                    save(app, idx, name, fajr)
                    ok = true
                } else {
                    d.delete()
                }
            } catch (e: Exception) {
                dest?.delete()
            }
            Handler(Looper.getMainLooper()).post { done(ok) }
        }.start()
    }

    fun remove(c: Context, idx: Int) {
        val p = Prefs.of(c)
        file(c, idx).delete()
        val ed = p.edit().remove(nameKey(idx))
        if (p.getInt(AK.SEL, -1) == idx) ed.putInt(AK.SEL, -1)
        if (p.getInt(AK.SEL_FAJR, -2) == idx) ed.putInt(AK.SEL_FAJR, -2)
        ed.apply()
    }

    // sound file for a prayer, or null = default alarm tone
    fun pick(c: Context, prayer: Int): File? {
        val p = Prefs.of(c)
        var sel = p.getInt(AK.SEL, -1)
        if (prayer == 0) {
            val f = p.getInt(AK.SEL_FAJR, -2)
            if (f != -2) sel = f
        }
        if (sel < 0) return null
        val f = file(c, sel)
        return if (f.exists()) f else null
    }
}
