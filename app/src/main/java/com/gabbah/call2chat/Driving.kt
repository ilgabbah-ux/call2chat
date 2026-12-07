package com.gabbah.call2chat

import android.app.UiModeManager
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build

/** Alla guida: telefono in modalità auto (Android Auto) o collegato in Bluetooth all'impianto dell'auto. */
object Driving {
    /** Per i test: sostituisce la verifica del Bluetooth (true/false collegato, null non verificabile) */
    @Volatile var btOverride: (() -> Boolean?)? = null

    fun isDriving(ctx: Context): Boolean {
        val car = try {
            ctx.getSystemService(UiModeManager::class.java)?.currentModeType == Configuration.UI_MODE_TYPE_CAR
        } catch (e: Exception) { false }
        return car || carStillConnected(ctx)
    }

    /**
     * "Auto collegata" vale solo se è successo dopo l'ultima accensione del telefono
     * e se il vivavoce Bluetooth risulta ancora collegato: se il telefono si spegne in auto
     * lo scollegamento non arriva, e senza questo controllo tutti riceverebbero "Alla guida".
     */
    fun carStillConnected(ctx: Context): Boolean {
        val p = Prefs(ctx)
        if (!p.carConnected) return false
        // (un minuto di margine per gli orologi che si correggono all'accensione)
        val bootedAt = System.currentTimeMillis() - android.os.SystemClock.elapsedRealtime() - 60_000L
        if (p.carConnectedAt in 1 until bootedAt) { p.carConnected = false; return false }
        val test = btOverride
        val stillOn = if (test != null) test() else try {
            val adapter = ctx.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter
            when {
                adapter == null -> null
                !adapter.isEnabled -> false
                else -> adapter.getProfileConnectionState(android.bluetooth.BluetoothProfile.HEADSET) ==
                    android.bluetooth.BluetoothProfile.STATE_CONNECTED ||
                    adapter.getProfileConnectionState(android.bluetooth.BluetoothProfile.A2DP) ==
                    android.bluetooth.BluetoothProfile.STATE_CONNECTED
            }
        } catch (e: SecurityException) { null }   // senza permesso non si può verificare: vale l'ultimo stato
        if (stillOn == false) { p.carConnected = false; return false }
        return true
    }

    fun isCarDevice(d: BluetoothDevice?): Boolean = try {
        val c = d?.bluetoothClass?.deviceClass
        c == BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO || c == BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE
    } catch (e: SecurityException) { false }

    /** Riceve collegamento/scollegamento Bluetooth e ricorda se è l'auto */
    class Receiver : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val dev: BluetoothDevice? = if (Build.VERSION.SDK_INT >= 33)
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            else @Suppress("DEPRECATION") intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            if (!isCarDevice(dev)) return
            val p = Prefs(ctx)
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> p.carConnected = true
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> p.carConnected = false
            }
        }
    }
}
