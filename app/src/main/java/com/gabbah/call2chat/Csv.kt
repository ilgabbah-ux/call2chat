package com.gabbah.call2chat

import android.content.Context
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Esporta lo storico delle chiamate in CSV (apribile con Excel o Fogli Google). */
object Csv {
    fun build(ctx: Context): String {
        val p = Prefs(ctx)
        val df = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val tf = SimpleDateFormat("HH:mm", Locale.US)
        val yes = ctx.getString(R.string.csv_yes); val no = ctx.getString(R.string.csv_no)
        val sb = StringBuilder()
        sb.append('﻿') // così Excel legge bene gli accenti
        sb.append(ctx.getString(R.string.csv_header)).append("\r\n")
        p.history().forEach { e ->
            val sim = if (e.sim >= 0) (e.sim + 1).toString() else ""
            sb.append(listOf("+" + e.number, df.format(Date(e.time)), tf.format(Date(e.time)),
                if (e.sent) yes else no, if (e.calledBack) yes else no, sim).joinToString(";") { "\"$it\"" }).append("\r\n")
        }
        return sb.toString()
    }

    fun export(ctx: Context, uri: Uri): Boolean = try {
        ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(build(ctx).toByteArray()) }
        true
    } catch (e: Exception) { false }
}
