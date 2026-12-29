package com.zikr.counter

import android.content.Context
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class FontPair(val name: String, val body: String, val head: String)

object Fonts {

    val pairs: List<FontPair> = listOf(
        FontPair("Tajawal", "tajawal/Tajawal-Medium.ttf", "tajawal/Tajawal-ExtraBold.ttf"),
        FontPair("Almarai", "almarai/Almarai-Regular.ttf", "almarai/Almarai-ExtraBold.ttf"),
        FontPair("Amiri", "amiri/Amiri-Regular.ttf", "amiri/Amiri-Bold.ttf"),
        FontPair("Tajawal + Aref Ruqaa", "tajawal/Tajawal-Medium.ttf", "arefruqaa/ArefRuqaa-Regular.ttf")
    )

    private const val BASE = "https://raw.githubusercontent.com/google/fonts/main/ofl/"

    private val cache = HashMap<String, Typeface>()
    private var customTf: Typeface? = null
    private var customStamp = 0L

    fun uiFile(c: Context): File = File(c.filesDir, "ui_font.ttf")

    private fun dir(c: Context): File {
        val d = File(c.filesDir, "fonts")
        if (!d.exists()) d.mkdirs()
        return d
    }

    private fun fileFor(c: Context, path: String): File =
        File(dir(c), path.replace('/', '_'))

    fun isReady(c: Context, idx: Int): Boolean {
        if (idx < 0 || idx >= pairs.size) return false
        val p = pairs[idx]
        return fileFor(c, p.body).exists() && fileFor(c, p.head).exists()
    }

    private fun load(c: Context, path: String): Typeface? {
        val cached = cache[path]
        if (cached != null) return cached
        val f = fileFor(c, path)
        if (!f.exists()) return null
        return try {
            val t = Typeface.createFromFile(f)
            cache[path] = t
            t
        } catch (e: Exception) {
            null
        }
    }

    fun custom(c: Context): Typeface? {
        val f = uiFile(c)
        if (!f.exists()) {
            customTf = null
            customStamp = 0L
            return null
        }
        val cur = customTf
        if (cur != null && customStamp == f.lastModified()) return cur
        return try {
            val t = Typeface.createFromFile(f)
            customTf = t
            customStamp = f.lastModified()
            t
        } catch (e: Exception) {
            null
        }
    }

    fun body(c: Context): Typeface? {
        val cu = custom(c)
        if (cu != null) return cu
        val idx = Prefs.of(c).getInt(Keys.UI_FONT, 0)
        if (idx < 0 || idx >= pairs.size) return null
        return load(c, pairs[idx].body)
    }

    fun head(c: Context): Typeface? {
        val cu = custom(c)
        if (cu != null) return cu
        val idx = Prefs.of(c).getInt(Keys.UI_FONT, 0)
        if (idx < 0 || idx >= pairs.size) return null
        return load(c, pairs[idx].head)
    }

    private var splashTf: Typeface? = null

    /**
     * The splash wordmark «يقين» in Amiri Bold — the same font and
     * style as the title on the download page — whatever UI font the
     * user picked. A tiny subset (only the wordmark's letters) ships
     * in assets as base64, so it is right from the very first open,
     * before any font download.
     */
    fun splashName(c: Context): Typeface? {
        splashTf?.let { return it }
        return try {
            val text = c.assets.open("amiri_yaqeen.b64")
                .bufferedReader().readText()
            val bytes = android.util.Base64.decode(text.trim(), android.util.Base64.DEFAULT)
            val f = File(c.cacheDir, "amiri_yaqeen.ttf")
            if (!f.exists() || f.length() != bytes.size.toLong()) {
                f.writeBytes(bytes)
            }
            val base = Typeface.createFromFile(f)
            val bold = Typeface.create(base, Typeface.BOLD)
            splashTf = bold
            bold
        } catch (e: Exception) {
            null
        }
    }

    fun download(c: Context, idx: Int, done: (Boolean) -> Unit) {
        val app = c.applicationContext
        Thread {
            var ok = true
            if (idx < 0 || idx >= pairs.size) {
                ok = false
            } else {
                val p = pairs[idx]
                for (path in listOf(p.body, p.head)) {
                    val f = fileFor(app, path)
                    if (!f.exists()) {
                        if (!fetch(BASE + path, f)) ok = false
                    }
                }
            }
            done(ok)
        }.start()
    }

    private fun fetch(url: String, dest: File): Boolean {
        val tmp = File(dest.parentFile, dest.name + ".tmp")
        return try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 25000
            conn.instanceFollowRedirects = true
            if (conn.responseCode != 200) {
                conn.disconnect()
                false
            } else {
                // Cap the download so a bad response cannot fill the storage.
                var total = 0L
                conn.inputStream.use { ins ->
                    FileOutputStream(tmp).use { out ->
                        val buf = ByteArray(8192)
                        while (true) {
                            val n = ins.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > 15_000_000L) throw Exception("file too large")
                            out.write(buf, 0, n)
                        }
                    }
                }
                conn.disconnect()
                if (tmp.length() < 10000L) {
                    tmp.delete()
                    false
                } else {
                    dest.delete()
                    tmp.renameTo(dest)
                }
            }
        } catch (e: Exception) {
            tmp.delete()
            false
        }
    }
}
