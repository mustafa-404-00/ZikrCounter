package com.zikr.counter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

object AdhanNotif {

    const val CH_BAR = "adhan_bar"
    const val CH_ALERT = "adhan_alert"
    const val NID_BAR = 41
    const val NID_PLAY = 42
    const val NID_ALERT = 43

    private fun nm(c: Context): NotificationManager =
        c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun channels(c: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val m = nm(c)
        m.createNotificationChannel(
            NotificationChannel(CH_BAR, "الصلاة القادمة", NotificationManager.IMPORTANCE_LOW)
        )
        m.createNotificationChannel(
            NotificationChannel(CH_ALERT, "تنبيهات الصلاة", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    @Suppress("DEPRECATION")
    private fun builder(c: Context, ch: String): Notification.Builder {
        return if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, ch) else Notification.Builder(c)
    }

    private fun open(c: Context): PendingIntent {
        val f = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return PendingIntent.getActivity(c, 51, Intent(c, MainActivity::class.java), f)
    }

    fun bar(c: Context): Notification {
        val now = System.currentTimeMillis()
        val nx = AdhanSchedule.next(c, now)
        val name = AdhanSchedule.label(c, nx.first, nx.second)
        return builder(c, CH_BAR)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("الصلاة القادمة: " + name + "  " + AdhanSchedule.clock(c, nx.second))
            .setContentText("باقي " + AdhanSchedule.remain(nx.second - now))
            .setContentIntent(open(c))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .build()
    }

    @Suppress("DEPRECATION")
    fun alert(c: Context, title: String, text: String) {
        val b = builder(c, CH_ALERT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open(c))
            .setAutoCancel(true)
        if (Build.VERSION.SDK_INT < 26) {
            b.setPriority(Notification.PRIORITY_HIGH)
            b.setDefaults(Notification.DEFAULT_ALL)
        }
        nm(c).notify(NID_ALERT, b.build())
    }

    @Suppress("DEPRECATION")
    fun playing(c: Context, name: String) {
        val f = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val stop = PendingIntent.getService(
            c, 52, Intent(c, AdhanService::class.java).setAction("AD_STOP"), f
        )
        val n = builder(c, CH_BAR)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("أذان " + name)
            .setContentText("حان الآن موعد الصلاة")
            .setContentIntent(open(c))
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف الأذان", stop)
            .build()
        nm(c).notify(NID_PLAY, n)
    }

    fun cancel(c: Context, id: Int) {
        nm(c).cancel(id)
    }
}
