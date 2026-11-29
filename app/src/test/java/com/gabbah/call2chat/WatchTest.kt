package com.gabbah.call2chat

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "it")
class WatchTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val nm get() = app.getSystemService(NotificationManager::class.java)

    @Test fun notificaPerOrologioEPromemoria() {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val n = "+393471234567"
        Core.notify(app, n)
        val notif = shadowOf(nm).getNotification(n.hashCode())
        assertNotNull(notif)
        val wear = NotificationCompat.WearableExtender(notif)
        // un pulsante per ogni messaggio pronto + "Tra 10 min"
        assertEquals(Prefs(app).templates().size + 1, wear.actions.size)
        assertEquals("Tra 10 min", wear.actions.last().title)
        assertTrue(wear.actions.first().title!!.startsWith("Invia: "))

        // Tocco "Tra 10 min": la notifica sparisce e parte la sveglia
        wear.actions.last().actionIntent!!.send()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val sent = shadowOf(app).broadcastIntents.last()
        Snooze().onReceive(app, sent)
        assertEquals(null, shadowOf(nm).getNotification(n.hashCode()))
        val alarm = shadowOf(app.getSystemService(AlarmManager::class.java)).nextScheduledAlarm
        assertNotNull(alarm)

        // Dopo 10 minuti torna
        val show = shadowOf(alarm!!.operation).savedIntent
        Snooze().onReceive(app, show)
        assertNotNull(shadowOf(nm).getNotification(n.hashCode()))
    }

    @Test fun chiamataPersaHaIlSuoCanale() {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val n = "+393389876543"
        Core.notify(app, n, missed = true)
        val notif = shadowOf(nm).getNotification(n.hashCode())
        assertEquals(App.CHANNEL_MISSED, notif.channelId)
        assertTrue(notif.extras.getString("android.title")!!.startsWith("Chiamata persa"))
        val ch = nm.getNotificationChannel(App.CHANNEL_MISSED)
        assertNotNull(ch)
    }

    @Test fun promemoriaNonTornaSeGiaInviato() {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val n = "+390116543210"
        Prefs(app).addCall(n); Prefs(app).markSent(n)
        val show = Intent(app, Snooze::class.java).setAction("com.gabbah.call2chat.SNOOZE_SHOW").putExtra("number", n)
        Snooze().onReceive(app, show)
        assertEquals(null, shadowOf(nm).getNotification(n.hashCode()))
    }
}
