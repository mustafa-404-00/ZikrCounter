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

object AdhanSounds {

    class Cat(val name: String, val url: String)

    val catalog = listOf(
        Cat(
            "مشاري العفاسي",
            "https://archive.org/download/AdhanMisharyRashid/Adhan%20Mishary%20Rashid.mp3"
        )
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

    private fun save(c: Context, idx: Int, name: String) {
        val p = Prefs.of(c)
        val ed = p.edit().putString(nameKey(idx), name).putInt(AK.SND_NEXT, idx + 1)
        if (p.getInt(AK.SEL, -1) < 0) ed.putInt(AK.SEL, idx)
        ed.apply()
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

    fun addUrl(c: Context, name: String, url: String, done: (Boolean) -> Unit) {
        // Only encrypted downloads, so a pasted link cannot be intercepted
        // or silently replaced on the network.
        if (!url.startsWith("https://")) {
            done(false)
            return
        }
        val app = c.applicationContext
        Thread {
            var ok = false
            var dest: File? = null
            try {
                val idx = Prefs.of(app).getInt(AK.SND_NEXT, 0)
                val con = URL(url).openConnection() as HttpURLConnection
                con.connectTimeout = 15000
                con.readTimeout = 30000
                con.setRequestProperty("User-Agent", "Mozilla/5.0")
                if (con.responseCode == 200) {
                    val d = file(app, idx)
                    dest = d
                    // Cap the download so a bad link cannot fill the storage.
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
                    if (d.length() > 20000L) {
                        save(app, idx, name)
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
