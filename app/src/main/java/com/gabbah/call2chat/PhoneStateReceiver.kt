package com.gabbah.call2chat

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager

/**
 * Quando una chiamata riconosciuta squilla e nessuno risponde, ripropone la notifica
 * come "Chiamata persa": così il messaggio si può mandare anche dopo.
 */
class PhoneStateReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val prefs = Prefs(ctx)
        val last = prefs.lastCallState
        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> prefs.lastCallState = "RINGING"
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                prefs.lastCallState = "OFFHOOK"
                if (last == "RINGING") prefs.takePending() // ha risposto: niente "persa"
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                prefs.lastCallState = "IDLE"
                if (last == "RINGING") {
                    prefs.takePending()?.let { (n, s) -> Core.notify(ctx, n, s, missed = true) }
                }
            }
        }
    }
}
