package com.gabbah.call2chat

import android.content.Context
import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Esporta e importa i messaggi, le impostazioni e gli allegati.
 * Dalla 1.9.9 il file è uno ZIP (prefs.json + cartella attach/): i file passano a pezzi,
 * così anche un video grosso non riempie la memoria. Si importano ancora i vecchi backup JSON.
 * Il contatore dei messaggi gratis e la prova di Pro viaggiano con il file ma importandolo
 * non possono tornare indietro; Pro non viene copiato (si ripristina dall'acquisto su Google Play).
 */
object Backup {
    private const val PREFS = "call2chat"
    private const val MAX_FILE = 50L * 1024 * 1024
    private val SKIP = setOf("pro", "call_state", "pending_n", "pending_s", "pending_t", "car_bt", "car_bt_t")
    /** Valori che importando possono solo salire (niente messaggi gratis o prove di Pro in più) */
    private val ONLY_UP = setOf("sent", "trial_until")

    private fun root(ctx: Context) = File(ctx.filesDir, "attach")

    fun export(ctx: Context, uri: Uri): Boolean = try {
        val prefs = JSONObject()
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.forEach { (k, v) ->
            if (k in SKIP || v == null) return@forEach
            val t = when (v) { is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is String -> "s"; is Set<*> -> "S"; else -> return@forEach }
            val value: Any = if (v is Set<*>) JSONArray(v.map { it.toString() }) else v
            prefs.put(k, JSONObject().put("t", t).put("v", value))
        }
        val json = JSONObject().put("app", "call2chat").put("v", 2).put("prefs", prefs)
        ctx.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("prefs.json"))
                zip.write(json.toString().toByteArray())
                zip.closeEntry()
                val root = root(ctx)
                root.walkTopDown().filter { it.isFile && it.length() <= MAX_FILE }.forEach { f ->
                    zip.putNextEntry(ZipEntry("attach/" + f.relativeTo(root).invariantSeparatorsPath))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
        true
    } catch (e: Exception) { false }

    fun import(ctx: Context, uri: Uri): Boolean = try {
        ctx.contentResolver.openInputStream(uri)!!.use { raw ->
            val input = BufferedInputStream(raw)
            input.mark(4)
            val zip = input.read() == 'P'.code && input.read() == 'K'.code
            input.reset()
            if (zip) importZip(ctx, input) else importJson(ctx, input.readBytes().decodeToString())
        }
    } catch (e: Exception) { false }

    private fun importZip(ctx: Context, input: java.io.InputStream): Boolean {
        val root = root(ctx)
        var prefs: JSONObject? = null
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                when {
                    entry.isDirectory -> {}
                    entry.name == "prefs.json" -> prefs = JSONObject(zip.readBytes().decodeToString())
                    entry.name.startsWith("attach/") -> {
                        val dest = safeDest(root, entry.name.removePrefix("attach/")) ?: continue
                        dest.parentFile?.mkdirs()
                        dest.outputStream().use { zip.copyTo(it) }
                    }
                }
            }
        }
        val json = prefs ?: return false
        require(json.optString("app") == "call2chat")
        applyPrefs(ctx, json.getJSONObject("prefs"))
        return true
    }

    /** Backup delle versioni fino alla 1.9.8: un unico JSON con gli allegati in base64 */
    private fun importJson(ctx: Context, text: String): Boolean {
        val json = JSONObject(text)
        require(json.optString("app") == "call2chat")
        val root = root(ctx)
        val files = json.optJSONArray("files") ?: JSONArray()
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            val dest = safeDest(root, f.getString("p")) ?: continue
            dest.parentFile?.mkdirs()
            dest.writeBytes(Base64.decode(f.getString("d"), Base64.NO_WRAP))
        }
        applyPrefs(ctx, json.getJSONObject("prefs"))
        return true
    }

    /** Percorso dentro la cartella degli allegati; null se prova a uscirne */
    private fun safeDest(root: File, rel: String): File? {
        val dest = File(root, rel).canonicalFile
        return if (dest.path.startsWith(root.canonicalPath + File.separator)) dest else null
    }

    private fun applyPrefs(ctx: Context, prefs: JSONObject) {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val e = sp.edit()
        prefs.keys().forEach { k ->
            if (k in SKIP) return@forEach
            val o = prefs.getJSONObject(k)
            when (o.getString("t")) {
                "b" -> e.putBoolean(k, o.getBoolean("v"))
                "i" -> e.putInt(k, if (k in ONLY_UP) maxOf(sp.getInt(k, 0), o.getInt("v")) else o.getInt("v"))
                "l" -> e.putLong(k, if (k in ONLY_UP) maxOf(sp.getLong(k, 0L), o.getLong("v")) else o.getLong("v"))
                "f" -> e.putFloat(k, o.getDouble("v").toFloat())
                "s" -> e.putString(k, o.getString("v"))
                "S" -> o.getJSONArray("v").let { a -> e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet()) }
            }
        }
        e.commit()
    }
}
