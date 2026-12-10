package com.zikr.counter

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class WidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, build(context))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TAP) {
            val svc = OverlayService.instance
            if (svc != null) {
                svc.countFromKey()
            } else {
                val p = Prefs.of(context)
                p.edit().putInt(Keys.COUNT, p.getInt(Keys.COUNT, 0) + 1).apply()
                Stats.add(context, 1)
            }
            refresh(context)
        }
    }

    companion object {
        const val ACTION_TAP = "com.zikr.counter.WIDGET_TAP"

        fun build(c: Context): RemoteViews {
            val p = Prefs.of(c)
            val rv = RemoteViews(c.packageName, R.layout.counter_widget)
            val count = p.getInt(Keys.COUNT, 0)
            val goal = p.getInt(K2.GOAL, 0)
            rv.setTextViewText(R.id.widget_count, Cfg.num(count, p.getBoolean(Keys.ARABIC, false)))
            val name = p.getString(Keys.LABEL, Cfg.DEFAULT_LABEL) ?: Cfg.DEFAULT_LABEL
            val line = if (goal > 0) name + "  " + (count % goal) + "/" + goal else name
            rv.setTextViewText(R.id.widget_name, line)
            val i = Intent(c, WidgetProvider::class.java)
            i.action = ACTION_TAP
            val pi = PendingIntent.getBroadcast(
                c, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            rv.setOnClickPendingIntent(R.id.widget_root, pi)
            return rv
        }

        fun refresh(c: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(c)
                val ids = mgr.getAppWidgetIds(ComponentName(c, WidgetProvider::class.java))
                for (id in ids) {
                    mgr.updateAppWidget(id, build(c))
                }
            } catch (e: Exception) {
            }
        }
    }
}
