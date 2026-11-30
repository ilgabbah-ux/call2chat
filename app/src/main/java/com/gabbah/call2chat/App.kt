package com.gabbah.call2chat

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Themes.apply(this)
        val ch = NotificationChannel(
            CHANNEL_CALLS,
            getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply { description = getString(R.string.channel_desc) }
        // Chiamate perse: vibrazione diversa (due colpi lunghi) per riconoscerle anche dall'orologio
        val missed = NotificationChannel(
            CHANNEL_MISSED,
            getString(R.string.channel_missed_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.channel_missed_desc)
            enableVibration(true)
            vibrationPattern = MISSED_VIBRATION
        }
        val remind = NotificationChannel(
            CHANNEL_REMIND,
            getString(R.string.channel_remind_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = getString(R.string.channel_remind_desc) }
        getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(ch, missed, remind))
    }

    companion object {
        const val CHANNEL_CALLS = "unknown_calls"
        const val CHANNEL_MISSED = "missed_calls"
        const val CHANNEL_REMIND = "call_back"
        val MISSED_VIBRATION = longArrayOf(0, 600, 250, 600)
    }
}
