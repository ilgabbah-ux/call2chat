package com.gabbah.call2chat

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.SystemClock
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/** Aggiorna widget e pulsante rapido quando cambia lo stato o il contatore. */
object Status {
    fun refresh(ctx: Context) {
        val app = ctx.applicationContext
        try {
            val mgr = AppWidgetManager.getInstance(app)
            val ids = mgr.getAppWidgetIds(ComponentName(app, StatusWidget::class.java))
            if (ids.isNotEmpty()) StatusWidget.update(app, mgr, ids)
        } catch (e: Exception) { }
        try { TileService.requestListeningState(app, ComponentName(app, PauseTile::class.java)) } catch (e: Exception) { }
    }

    fun toggle(ctx: Context) {
        val p = Prefs(ctx)
        p.enabled = !p.enabled
    }

    fun sentToday(ctx: Context) = Prefs(ctx).stats().days.last().sent
}

/** Pulsante nelle impostazioni rapide (tendina): attiva o mette in pausa Call2Chat. */
class PauseTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val on = Prefs(this).enabled
        qsTile?.apply {
            state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.app_name)
            subtitle = getString(if (on) R.string.status_on_short else R.string.status_off_short)
            icon = Icon.createWithResource(this@PauseTile, R.drawable.ic_notify)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        Status.toggle(this)
        onStartListening()
    }
}

/** Widget per la schermata Home: stato e messaggi inviati oggi; un tocco attiva/mette in pausa. */
class StatusWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = update(ctx, mgr, ids)

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == ACTION_TOGGLE) { Status.toggle(ctx); return }
        super.onReceive(ctx, intent)
    }

    companion object {
        const val ACTION_TOGGLE = "com.gabbah.call2chat.WIDGET_TOGGLE"

        fun update(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
            val on = Prefs(ctx).enabled
            val v = RemoteViews(ctx.packageName, R.layout.widget_status)
            v.setTextViewText(R.id.wStatus, ctx.getString(if (on) R.string.status_on_short else R.string.status_off_short))
            v.setTextViewText(R.id.wCount, ctx.getString(R.string.widget_sent_today, Status.sentToday(ctx)))
            v.setImageViewResource(R.id.wDot, if (on) R.drawable.dot_on else R.drawable.dot_off)
            val toggle = PendingIntent.getBroadcast(ctx, 9100,
                Intent(ctx, StatusWidget::class.java).setAction(ACTION_TOGGLE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            v.setOnClickPendingIntent(R.id.wToggle, toggle)
            val open = PendingIntent.getActivity(ctx, 9101, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            v.setOnClickPendingIntent(R.id.wOpen, open)
            ids.forEach { mgr.updateAppWidget(it, v) }
        }
    }
}

/** Promemoria "da richiamare": 2 ore dopo l'ultima chiamata senza risposta. */
class Recall : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pending = Prefs(ctx).toCallBack().filter { System.currentTimeMillis() - it.time >= DELAY_MS - 60_000L }
        if (pending.isEmpty()) return
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        Prefs(ctx).lastTab = 2
        val open = PendingIntent.getActivity(ctx, 9200, Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, App.CHANNEL_REMIND)
            .setSmallIcon(R.drawable.ic_phone)
            .setContentTitle(ctx.resources.getQuantityString(R.plurals.callback_count, pending.size, pending.size))
            .setContentText(pending.take(3).joinToString(", ") { Numbers.pretty(it.number) })
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        NotificationManagerCompat.from(ctx).notify(NOTIF_ID, n)
    }

    companion object {
        const val DELAY_MS = 2 * 3_600_000L
        const val NOTIF_ID = 4712

        fun schedule(ctx: Context) {
            val pi = PendingIntent.getBroadcast(ctx, 9201, Intent(ctx, Recall::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            ctx.getSystemService(AlarmManager::class.java).set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + DELAY_MS, pi)
        }
    }
}
