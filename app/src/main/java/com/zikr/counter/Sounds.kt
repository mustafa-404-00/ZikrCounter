package com.zikr.counter

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import android.os.Handler
import android.os.Looper
import android.util.Base64
import java.net.HttpURLConnection
import java.net.URL

object Sounds {

    class Cat(val name: String, val sub: String, val url: String)

    private const val HOST = "https://raw.githubusercontent.com/mustafa-404-00/ZikrCounter/yaqeen-sounds/sounds/"

    /** Mustaf's two salawat files, original quality, one-tap download. */
    val catalog = listOf(
        Cat("اللهم صل وسلم على نبينا محمد ١", "اختيار مصطفى • جودة أصلية", HOST + "dhikr-salawat-1.mp3.b64"),
        Cat("اللهم صل وسلم على نبينا محمد ٢", "اختيار مصطفى • جودة أصلية", HOST + "dhikr-salawat-2.mp3.b64")
    )

    fun selectByName(c: Context, name: String): Boolean {
        for (s in list(c)) if (s.second == name) {
            Prefs.of(c).edit().putInt(Keys.SND_SEL, s.first).apply(); return true
        }
        return false
    }

    fun addHosted(c: Context, cat: Cat, done: (Boolean) -> Unit) {
        val app = c.applicationContext
        Thread {
            var ok = false
            var dest: File? = null
            try {
                val idx = Prefs.of(app).getInt(Keys.SND_NEXT, 0)
                val con = URL(cat.url).openConnection() as HttpURLConnection
                con.connectTimeout = 15000
                con.readTimeout = 60000
                con.setRequestProperty("User-Agent", "Mozilla/5.0")
                if (con.responseCode == 200) {
                    val bytes = Base64.decode(con.inputStream.bufferedReader().readText(), Base64.DEFAULT)
                    val d = file(app, idx); dest = d
                    FileOutputStream(d).use { it.write(bytes) }
                    if (d.length() > 1000L) {
                        Prefs.of(app).edit().putString(nameKey(idx), cat.name)
                            .putInt(Keys.SND_NEXT, idx + 1).putInt(Keys.SND_SEL, idx).apply()
                        ok = true
                    } else d.delete()
                }
                con.disconnect()
            } catch (e: Exception) { dest?.delete() }
            Handler(Looper.getMainLooper()).post { done(ok) }
        }.start()
    }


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
