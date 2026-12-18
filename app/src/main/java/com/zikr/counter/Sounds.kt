package com.zikr.counter

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream

object Sounds {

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
