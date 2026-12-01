package com.gabbah.call2chat

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat

/** Impegni del calendario del telefono: se adesso c'è un impegno "occupato", ne dà l'ora di fine. */
object Meetings {
    /** Per i test: sostituisce la lettura del calendario */
    @Volatile var override: ((Long) -> Long?)? = null

    fun current(ctx: Context, now: Long = System.currentTimeMillis()): Long? {
        override?.let { return it(now) }
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) return null
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, now - 12 * 3_600_000L); ContentUris.appendId(it, now + 60_000L)
        }.build()
        val cols = arrayOf(CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.AVAILABILITY)
        return try {
            ctx.contentResolver.query(uri, cols, null, null, null)?.use { c ->
                var end: Long? = null
                while (c.moveToNext()) {
                    val b = c.getLong(0); val e = c.getLong(1)
                    val allDay = c.getInt(2) == 1
                    val busy = c.getInt(3) == CalendarContract.Instances.AVAILABILITY_BUSY
                    if (!allDay && busy && b <= now && now < e) end = maxOf(end ?: 0L, e)
                }
                end
            }
        } catch (e: Exception) { null }
    }
}
