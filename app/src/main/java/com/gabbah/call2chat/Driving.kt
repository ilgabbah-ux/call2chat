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
    fun isDriving(ctx: Context): Boolean {
        val car = try {
            ctx.getSystemService(UiModeManager::class.java)?.currentModeType == Configuration.UI_MODE_TYPE_CAR
        } catch (e: Exception) { false }
        return car || Prefs(ctx).carConnected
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
