package com.zikr.counter

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.widget.Toast
import java.util.TimeZone

object AdhanGps {

    private fun say(a: MainActivity, s: String) {
        Toast.makeText(a, s, Toast.LENGTH_LONG).show()
    }

    private fun apply(a: MainActivity, l: Location) {
        AdhanCfg.setPlace(a, "موقعي", l.latitude, l.longitude, TimeZone.getDefault().id)
        say(a, "تم تحديد موقعك")
    }

    @Suppress("DEPRECATION")
    fun locate(a: MainActivity, done: () -> Unit) {
        val perm = Manifest.permission.ACCESS_COARSE_LOCATION
        if (a.checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(arrayOf(perm), 7)
            say(a, "وافق على الصلاحية وبعدها اضغط الزر تاني")
            return
        }
        val lm = a.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        var best: Location? = null
        for (pr in lm.getProviders(true)) {
            try {
                val l = lm.getLastKnownLocation(pr)
                val b = best
                if (l != null && (b == null || l.time > b.time)) best = l
            } catch (e: SecurityException) {
            }
        }
        val found = best
        if (found != null) {
            apply(a, found)
            done()
            return
        }
        val prov = when {
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> null
        }
        if (prov == null) {
            say(a, "شغّل الموقع (Location) من إعدادات الموبايل وجرّب تاني")
            return
        }
        say(a, "بحدد موقعك، استنى ثواني...")
        try {
            lm.requestSingleUpdate(prov, object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    apply(a, location)
                    done()
                }

                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }, Looper.getMainLooper())
        } catch (e: Exception) {
            say(a, "مقدرتش أحدد الموقع، اختار مدينتك من القايمة")
        }
    }
}
