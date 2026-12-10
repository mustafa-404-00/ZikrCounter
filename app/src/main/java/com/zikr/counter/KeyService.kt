package com.zikr.counter

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class KeyService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return false
        if (!Prefs.of(this).getBoolean(K3.VOL_COUNT, false)) return false
        val svc = OverlayService.instance ?: return false
        if (!svc.isCircleVisible()) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            if (code == KeyEvent.KEYCODE_VOLUME_UP) svc.countFromKey() else svc.undoFromKey()
        }
        return true
    }
}
