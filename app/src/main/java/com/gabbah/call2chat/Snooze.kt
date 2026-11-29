package com.gabbah.call2chat

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat

/**
 * "Ricordamelo tra 10 minuti": toglie la notifica e la ripropone più tardi,
 * così dallo smartwatch si rimanda l'invio a quando si ha il telefono in mano.
 */
class Snooze : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val number = intent.getStringExtra(EXTRA_NUMBER) ?: return
        val sim = intent.getIntExtra(EXTRA_SIM, -1)
        val missed = intent.getBooleanExtra(EXTRA_MISSED, false)
        if (intent.action == ACTION_SHOW) {
            // Se nel frattempo il messaggio è già stato inviato, niente promemoria
            if (Prefs(ctx).history().firstOrNull { it.number == number }?.sent == true) return
            Core.notify(ctx, number, sim, missed)
            return
        }
        NotificationManagerCompat.from(ctx).cancel(number.hashCode())
        val later = Intent(ctx, Snooze::class.java).setAction(ACTION_SHOW)
            .putExtra(EXTRA_NUMBER, number).putExtra(EXTRA_SIM, sim).putExtra(EXTRA_MISSED, missed)
        val pi = PendingIntent.getBroadcast(ctx, number.hashCode() * 31 + 7, later,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        ctx.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + DELAY_MS, pi)
    }

    companion object {
        const val DELAY_MS = 10 * 60_000L
        private const val ACTION_SNOOZE = "com.gabbah.call2chat.SNOOZE"
        private const val ACTION_SHOW = "com.gabbah.call2chat.SNOOZE_SHOW"
        private const val EXTRA_NUMBER = "number"
        private const val EXTRA_SIM = "sim"
        private const val EXTRA_MISSED = "missed"

        fun intent(ctx: Context, number: String, sim: Int, missed: Boolean): PendingIntent =
            PendingIntent.getBroadcast(ctx, number.hashCode() * 31 + 5,
                Intent(ctx, Snooze::class.java).setAction(ACTION_SNOOZE)
                    .putExtra(EXTRA_NUMBER, number).putExtra(EXTRA_SIM, sim).putExtra(EXTRA_MISSED, missed),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
