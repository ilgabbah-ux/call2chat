package com.gabbah.call2chat

import android.content.Context
import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Esporta e importa in un file JSON i messaggi, le impostazioni e gli allegati.
 * Il contatore dei messaggi gratis viaggia con il file ma non può scendere importandolo;
 * Pro non viene copiato (si ripristina dall'acquisto su Google Play).
 */
object Backup {
    private const val PREFS = "call2chat"
    private const val MAX_FILE = 15L * 1024 * 1024
    private val SKIP = setOf("pro", "call_state", "pending_n", "pending_s", "pending_t")

    fun export(ctx: Context, uri: Uri): Boolean = try {
        val prefs = JSONObject()
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.forEach { (k, v) ->
            if (k in SKIP || v == null) return@forEach
            val t = when (v) { is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is String -> "s"; is Set<*> -> "S"; else -> return@forEach }
            val value: Any = if (v is Set<*>) JSONArray(v.map { it.toString() }) else v
            prefs.put(k, JSONObject().put("t", t).put("v", value))
        }
        val files = JSONArray()
        val root = File(ctx.filesDir, "attach")
        root.walkTopDown().filter { it.isFile && it.length() <= MAX_FILE }.forEach {
            files.put(JSONObject().put("p", it.relativeTo(root).path)
                .put("d", Base64.encodeToString(it.readBytes(), Base64.NO_WRAP)))
        }
        val json = JSONObject().put("app", "call2chat").put("v", 1).put("prefs", prefs).put("files", files)
        ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toString().toByteArray()) }
        true
    } catch (e: Exception) { false }

    fun import(ctx: Context, uri: Uri): Boolean = try {
        val text = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        val json = JSONObject(text)
        require(json.optString("app") == "call2chat")
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val sentNow = sp.getInt("sent", 0)
        val prefs = json.getJSONObject("prefs")
        val e = sp.edit()
        prefs.keys().forEach { k ->
            if (k in SKIP) return@forEach
            val o = prefs.getJSONObject(k)
            when (o.getString("t")) {
                "b" -> e.putBoolean(k, o.getBoolean("v"))
                "i" -> e.putInt(k, if (k == "sent") maxOf(sentNow, o.getInt("v")) else o.getInt("v"))
                "l" -> e.putLong(k, o.getLong("v"))
                "f" -> e.putFloat(k, o.getDouble("v").toFloat())
                "s" -> e.putString(k, o.getString("v"))
                "S" -> o.getJSONArray("v").let { a -> e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet()) }
            }
        }
        val root = File(ctx.filesDir, "attach")
        val files = json.optJSONArray("files") ?: JSONArray()
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            val dest = File(root, f.getString("p")).canonicalFile
            if (!dest.path.startsWith(root.canonicalPath + File.separator)) continue // percorsi fuori cartella: ignorati
            dest.parentFile?.mkdirs()
            dest.writeBytes(Base64.decode(f.getString("d"), Base64.NO_WRAP))
        }
        e.commit()
        true
    } catch (e: Exception) { false }
}
