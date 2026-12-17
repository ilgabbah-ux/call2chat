package com.gabbah.call2chat

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** Tutte le impostazioni e i contatori, salvati solo sul telefono. */
class Prefs(ctx: Context) {
    private val app = ctx.applicationContext
    private val p: SharedPreferences = app.getSharedPreferences("call2chat", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = p.getBoolean("enabled", true)
        set(v) { p.edit().putBoolean("enabled", v).commit(); Status.refresh(app) }

    // ---- Messaggi pronti ----

    fun templates(): List<Template> {
        val raw = p.getString("templates", null)
        if (raw == null) {
            // Prima volta: il messaggio di prima (se c'era) + tre esempi
            val first = Template(app.getString(R.string.tpl_default_name),
                p.getString("message", null) ?: app.getString(R.string.default_message))
            val list = listOf(
                first,
                Template(app.getString(R.string.tpl_meeting_name), app.getString(R.string.tpl_meeting_text)),
                Template(app.getString(R.string.tpl_ride_name), app.getString(R.string.tpl_ride_text)),
                Template(app.getString(R.string.tpl_closed_name), app.getString(R.string.tpl_closed_text))
            )
            saveTemplates(list)
            return list
        }
        val arr = JSONArray(raw)
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it); Template(o.optString("n"), o.optString("t"))
        }.ifEmpty { listOf(Template(app.getString(R.string.tpl_default_name), app.getString(R.string.default_message))) }
    }

    fun saveTemplates(list: List<Template>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("n", it.name).put("t", it.text)) }
        p.edit().putString("templates", arr.toString()).apply()
        defaultIndex = defaultIndex.coerceIn(0, list.size - 1)
        offIndex = offIndex.coerceIn(0, list.size - 1)
    }

    /**
     * Toglie un messaggio pronto e riallinea tutte le situazioni che lo usavano
     * (normale, fuori orario, riunione, guida, chi richiama, ferie, estero e lingue).
     * Chi puntava al messaggio tolto passa al messaggio normale.
     */
    fun removeTemplate(removed: Int) {
        val list = templates()
        if (list.size <= 1 || removed !in list.indices) return
        val def = defaultIndex.let { if (it == removed) 0 else if (it > removed) it - 1 else it }
        fun shift(i: Int) = when { i == removed -> def; i > removed -> i - 1; else -> i }
        val keys = listOf("tpl_off", "tpl_meet", "tpl_drive", "tpl_repeat", "tpl_vac", "tpl_foreign") +
            p.all.keys.filter { it.startsWith("tpl_lang_") }
        val e = p.edit()
        keys.forEach { k ->
            val v = p.getInt(k, -1)
            if (v >= 0) e.putInt(k, shift(v))
        }
        e.putInt("tpl_default", def).apply()
        saveTemplates(list.filterIndexed { i, _ -> i != removed })
    }

    /** Messaggio predefinito (orario normale) */
    var defaultIndex: Int
        get() = p.getInt("tpl_default", 0)
        set(v) = p.edit().putInt("tpl_default", v).apply()

    var offEnabled: Boolean
        get() = p.getBoolean("off_on", false)
        set(v) = p.edit().putBoolean("off_on", v).apply()

    var workStart: Int
        get() = p.getInt("work_start", 9 * 60)
        set(v) = p.edit().putInt("work_start", v).apply()

    var workEnd: Int
        get() = p.getInt("work_end", 19 * 60)
        set(v) = p.edit().putInt("work_end", v).apply()

    var weekendOff: Boolean
        get() = p.getBoolean("weekend_off", true)
        set(v) = p.edit().putBoolean("weekend_off", v).apply()

    /** Messaggio fuori orario (di base "Fuori orario") */
    var offIndex: Int
        get() = p.getInt("tpl_off", 3)
        set(v) = p.edit().putInt("tpl_off", v).apply()

    fun schedule() = Schedule(offEnabled, workStart, workEnd, weekendOff, offIndex)

    /** Perché è stato scelto il messaggio automatico */
    enum class Reason { DEFAULT, OFF_HOURS, FOREIGN, REPEAT, MEETING, DRIVING, VACATION }

    /** Ordine: Ferie, guida, riunione in calendario, chi richiama, numero estero, fuori orario, normale */
    fun autoReason(now: Calendar = Calendar.getInstance(), number: String? = null): Reason = when {
        vacationActive(now) -> Reason.VACATION
        drivingEnabled && Driving.isDriving(app) -> Reason.DRIVING
        meetingEnabled && Meetings.current(app, now.timeInMillis) != null -> Reason.MEETING
        repeatEnabled && number != null && isRepeat(number, now.timeInMillis) -> Reason.REPEAT
        foreignEnabled && number != null && isForeign(number) -> Reason.FOREIGN
        schedule().isOffHours(now) -> Reason.OFF_HOURS
        else -> Reason.DEFAULT
    }

    /** Indice del messaggio da usare adesso */
    fun autoIndex(now: Calendar = Calendar.getInstance(), number: String? = null): Int {
        val n = templates().size
        return when (autoReason(now, number)) {
            Reason.VACATION -> vacationIndex
            Reason.DRIVING -> drivingIndex
            Reason.MEETING -> meetingIndex
            Reason.REPEAT -> repeatIndex
            Reason.FOREIGN -> foreignIndexFor(number!!)
            Reason.OFF_HOURS -> offIndex
            Reason.DEFAULT -> defaultIndex
        }.coerceIn(0, n - 1)
    }

    fun links(now: Long = System.currentTimeMillis()): Vars.Links {
        val end = if (meetingEnabled) Meetings.current(app, now)?.let {
            java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(it))
        } else null
        return Vars.Links(linkMaps.trim(), linkReviews.trim(), linkSite.trim(), businessName.trim(), end ?: "")
    }

    var businessName: String
        get() = p.getString("business", "") ?: ""
        set(v) = p.edit().putString("business", v).apply()

    // ---- Riunioni dal calendario ----
    var meetingEnabled: Boolean
        get() = p.getBoolean("meet_on", false)
        set(v) = p.edit().putBoolean("meet_on", v).apply()
    var meetingIndex: Int
        get() = p.getInt("tpl_meet", 1)
        set(v) = p.edit().putInt("tpl_meet", v).apply()

    // ---- Guida (auto collegata) ----
    var drivingEnabled: Boolean
        get() = p.getBoolean("drive_on", false)
        set(v) = p.edit().putBoolean("drive_on", v).apply()
    var drivingIndex: Int
        get() = p.getInt("tpl_drive", 0)
        set(v) = p.edit().putInt("tpl_drive", v).apply()
    /** Auto collegata in Bluetooth (aggiornato da Driving.Receiver) */
    var carConnected: Boolean
        get() = p.getBoolean("car_bt", false)
        set(v) = p.edit().putBoolean("car_bt", v).putLong("car_bt_t", System.currentTimeMillis()).apply()
    /** Quando è cambiato lo stato dell'auto collegata */
    val carConnectedAt: Long get() = p.getLong("car_bt_t", 0L)

    // ---- Chi richiama ----
    var repeatEnabled: Boolean
        get() = p.getBoolean("repeat_on", false)
        set(v) = p.edit().putBoolean("repeat_on", v).apply()
    var repeatIndex: Int
        get() = p.getInt("tpl_repeat", 0)
        set(v) = p.edit().putInt("tpl_repeat", v).apply()

    /** true se lo stesso numero ha già chiamato nelle ultime ore di pausa (o 24 h) */
    fun isRepeat(number: String, now: Long = System.currentTimeMillis()): Boolean {
        val win = (if (cooldownHours > 0) cooldownHours else 24) * 3_600_000L
        return history().count { it.number == number && now - it.time < win } >= 2
    }

    // ---- Lingue per i numeri esteri: tedesco, francese, spagnolo (gli altri usano foreignIndex) ----
    fun langIndex(lang: String): Int = p.getInt("tpl_lang_$lang", -1)
    fun setLangIndex(lang: String, i: Int) = p.edit().putInt("tpl_lang_$lang", i).apply()

    fun foreignIndexFor(number: String): Int =
        Numbers.languageOf(number)?.let { langIndex(it) }?.takeIf { it >= 0 } ?: foreignIndex

    // ---- Esclusioni: numeri non verificati (possibili falsi) ----
    var skipUnverified: Boolean
        get() = p.getBoolean("skip_unverified", true)
        set(v) = p.edit().putBoolean("skip_unverified", v).apply()

    // ---- Prova di Pro (7 giorni, una volta sola) ----
    var trialUntil: Long
        get() = p.getLong("trial_until", 0L)
        set(v) = p.edit().putLong("trial_until", v).apply()
    val trialUsed: Boolean get() = trialUntil > 0
    val trialActive: Boolean get() = System.currentTimeMillis() < trialUntil
    fun startTrial(days: Int = 7) { if (!trialUsed) trialUntil = System.currentTimeMillis() + days * 86_400_000L }

    /** Testo pronto da inviare (con le variabili già sostituite) */
    fun messageFor(index: Int? = null, now: Calendar = Calendar.getInstance(), number: String? = null): String {
        val list = templates()
        val i = (index ?: autoIndex(now, number)).coerceIn(0, list.size - 1)
        return Vars.render(list[i].text, now, links = links())
    }

    // ---- Numeri esteri: messaggio in un'altra lingua ----

    var foreignEnabled: Boolean
        get() = p.getBoolean("foreign_on", false)
        set(v) = p.edit().putBoolean("foreign_on", v).apply()

    var foreignIndex: Int
        get() = p.getInt("tpl_foreign", 0)
        set(v) = p.edit().putInt("tpl_foreign", v).apply()

    /** true se il prefisso del numero è di un altro Paese rispetto al telefono */
    fun isForeign(number: String, region: String = Numbers.region(app)): Boolean = try {
        val util = com.google.i18n.phonenumbers.PhoneNumberUtil.getInstance()
        util.parse("+" + Numbers.digits(number), null).countryCode != util.getCountryCodeForRegion(region)
    } catch (e: Exception) { false }

    // ---- Ferie: dal... al..., poi si spegne da sola ----

    var vacationOn: Boolean
        get() = p.getBoolean("vac_on", false)
        set(v) = p.edit().putBoolean("vac_on", v).apply()

    /** Inizio e fine (millisecondi; la fine è inclusa fino a mezzanotte) */
    var vacationStart: Long
        get() = p.getLong("vac_start", 0L)
        set(v) = p.edit().putLong("vac_start", v).apply()

    var vacationEnd: Long
        get() = p.getLong("vac_end", 0L)
        set(v) = p.edit().putLong("vac_end", v).apply()

    var vacationIndex: Int
        get() = p.getInt("tpl_vac", 0)
        set(v) = p.edit().putInt("tpl_vac", v).apply()

    fun vacationActive(now: Calendar = Calendar.getInstance()): Boolean {
        if (!vacationOn) return false
        val t = now.timeInMillis
        val endOfDay = Calendar.getInstance().apply {
            timeInMillis = vacationEnd; set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59)
        }.timeInMillis
        if (t > endOfDay) { vacationOn = false; return false }   // finite: si spegne da sola
        val startOfDay = Calendar.getInstance().apply {
            timeInMillis = vacationStart; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
        }.timeInMillis
        return t >= startOfDay
    }

    // ---- Link dell'attività per le variabili ----

    var linkMaps: String
        get() = p.getString("link_maps", "") ?: ""
        set(v) = p.edit().putString("link_maps", v).apply()

    var linkReviews: String
        get() = p.getString("link_reviews", "") ?: ""
        set(v) = p.edit().putString("link_reviews", v).apply()

    var linkSite: String
        get() = p.getString("link_site", "") ?: ""
        set(v) = p.edit().putString("link_site", v).apply()

    /** Il testo del messaggio automatico di adesso */
    val message: String get() = messageFor()

    // ---- Passaggi confermati a mano nella configurazione ----

    fun isConfirmed(step: String) = p.getBoolean("ok_$step", false)
    fun setConfirmed(step: String, v: Boolean) = p.edit().putBoolean("ok_$step", v).apply()

    var setupSeen: Boolean
        get() = p.getBoolean("setup_seen", false)
        set(v) = p.edit().putBoolean("setup_seen", v).apply()

    /** Ultima versione di cui si sono viste le novità */
    var whatsNewSeen: Int
        get() = p.getInt("whats_new_seen", 0)
        set(v) = p.edit().putInt("whats_new_seen", v).apply()

    // ---- Statistiche ----

    data class Day(val label: String, val calls: Int, val sent: Int)
    data class Stats(val calls7: Int, val sent7: Int, val callsAll: Int, val sentAll: Int, val days: List<Day>,
                     val callsPrev7: Int, val sentPrev7: Int, val topTemplate: String?, val topCount: Int)

    fun countTemplate(name: String) {
        val o = JSONObject(p.getString("tpl_used", "{}"))
        o.put(name, o.optInt(name) + 1)
        p.edit().putString("tpl_used", o.toString()).apply()
    }

    private fun dayKey(c: Calendar) = "%04d%02d%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))

    private fun bump(field: String, now: Calendar) {
        val o = JSONObject(p.getString("stats", "{}"))
        val k = dayKey(now)
        val d = o.optJSONObject(k) ?: JSONObject()
        d.put(field, d.optInt(field) + 1)
        o.put(k, d)
        // tengo solo gli ultimi 60 giorni
        val keys = o.keys().asSequence().toList().sorted()
        keys.dropLast(60).forEach { o.remove(it) }
        p.edit().putString("stats", o.toString())
            .putInt("stat_$field", p.getInt("stat_$field", 0) + 1).apply()
    }

    fun countCall(now: Calendar = Calendar.getInstance()) {
        bump("c", now)
        // Orari di punta: chiamate per ora del giorno e per giorno della settimana
        val h = JSONArray(p.getString("by_hour", null) ?: JSONArray(IntArray(24).toList()).toString())
        val w = JSONArray(p.getString("by_wday", null) ?: JSONArray(IntArray(7).toList()).toString())
        val hi = now.get(Calendar.HOUR_OF_DAY); val wi = now.get(Calendar.DAY_OF_WEEK) - 1
        h.put(hi, h.optInt(hi) + 1); w.put(wi, w.optInt(wi) + 1)
        p.edit().putString("by_hour", h.toString()).putString("by_wday", w.toString()).apply()
    }

    /** Chiamate per ora (24 valori) e per giorno della settimana (7 valori, da domenica) */
    fun byHour(): IntArray = JSONArray(p.getString("by_hour", null) ?: "[]").let { a -> IntArray(24) { a.optInt(it) } }
    fun byWeekday(): IntArray = JSONArray(p.getString("by_wday", null) ?: "[]").let { a -> IntArray(7) { a.optInt(it) } }
    fun countSent(now: Calendar = Calendar.getInstance()) { bump("s", now); Status.refresh(app) }

    fun stats(now: Calendar = Calendar.getInstance()): Stats {
        val o = JSONObject(p.getString("stats", "{}"))
        fun day(back: Int): Day {
            val c = now.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -back)
            val d = o.optJSONObject(dayKey(c))
            return Day(java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault()).format(c.time),
                d?.optInt("c") ?: 0, d?.optInt("s") ?: 0)
        }
        val days = (6 downTo 0).map { day(it) }
        val prev = (13 downTo 7).map { day(it) }
        val used = JSONObject(p.getString("tpl_used", "{}"))
        val top = used.keys().asSequence().maxByOrNull { used.optInt(it) }
        return Stats(
            calls7 = days.sumOf { it.calls }, sent7 = days.sumOf { it.sent },
            callsAll = p.getInt("stat_c", 0), sentAll = p.getInt("stat_s", 0),
            days = days, callsPrev7 = prev.sumOf { it.calls }, sentPrev7 = prev.sumOf { it.sent },
            topTemplate = top, topCount = top?.let { used.optInt(it) } ?: 0
        )
    }

    /** Canale scelto (prima della 1.8 c'era solo WhatsApp / Business) */
    var channel: Channel
        get() = p.getString("channel", null)?.let { Channel.of(it) }
            ?: if (p.getString("target", WA) == WA_BUSINESS) Channel.WA_BUSINESS else Channel.AUTO
        set(v) = p.edit().putString("channel", v.id).apply()

    // ---- Doppia SIM: ogni SIM attiva/spenta e con il suo canale ----

    fun simEnabled(sub: Int) = p.getBoolean("sim_on_$sub", true)
    fun setSimEnabled(sub: Int, v: Boolean) = p.edit().putBoolean("sim_on_$sub", v).apply()
    fun simChannel(sub: Int): Channel? = p.getString("sim_ch_$sub", null)?.let { Channel.of(it) }
    fun setSimChannel(sub: Int, c: Channel) = p.edit().putString("sim_ch_$sub", c.id).apply()

    /** Canale per la chiamata arrivata su quella SIM (o quello generale) */
    fun channelFor(sim: Int?): Channel = sim?.takeIf { it >= 0 }?.let { simChannel(it) } ?: channel

    /** Tema: "dark" (predefinito), "light", "auto" (come il telefono) */
    var theme: String
        get() = p.getString("theme", "dark") ?: "dark"
        set(v) = p.edit().putString("theme", v).apply()

    var lastTab: Int
        get() = p.getInt("tab", 0)
        set(v) = p.edit().putInt("tab", v).apply()

    /** Ore prima di riproporre lo stesso numero (0 = sempre) */
    var cooldownHours: Int
        get() = p.getInt("cooldown", 24)
        set(v) = p.edit().putInt("cooldown", v.coerceIn(0, 720)).apply()

    var hoursEnabled: Boolean
        get() = p.getBoolean("hours_on", false)
        set(v) = p.edit().putBoolean("hours_on", v).apply()

    /** Minuti dalla mezzanotte */
    var hoursStart: Int
        get() = p.getInt("hours_start", 8 * 60)
        set(v) = p.edit().putInt("hours_start", v).apply()

    var hoursEnd: Int
        get() = p.getInt("hours_end", 20 * 60)
        set(v) = p.edit().putInt("hours_end", v).apply()

    /** Numeri esclusi, uno per riga */
    var excluded: String
        get() = p.getString("excluded", "") ?: ""
        set(v) = p.edit().putString("excluded", v).apply()

    /** Aggiunge un numero alle esclusioni (dallo storico) */
    fun addExcluded(e164Digits: String) {
        if (isExcluded(e164Digits)) return
        excluded = (excluded.trimEnd().let { if (it.isEmpty()) "" else it + "\n" }) + "+" + e164Digits
    }

    var sentCount: Int
        get() = p.getInt("sent", 0)
        set(v) = p.edit().putInt("sent", v).apply()

    var isPro: Boolean
        get() = p.getBoolean("pro", false)
        set(v) = p.edit().putBoolean("pro", v).apply()

    val freeLeft: Int get() = (FREE_LIMIT - sentCount).coerceAtLeast(0)
    val canSend: Boolean get() = isPro || trialActive || sentCount < FREE_LIMIT

    fun isWithinHours(now: Calendar = Calendar.getInstance()): Boolean {
        if (!hoursEnabled) return true
        val m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val s = hoursStart
        val e = hoursEnd
        return if (s == e) true else if (s < e) m in s until e else (m >= s || m < e)
    }

    /** Numeri esclusi: uno per riga; con * finale vale come prefisso (es. "+39 02*" o "800*") */
    fun isExcluded(e164Digits: String): Boolean = excluded.lines().map { it.trim() }.filter { it.isNotEmpty() }.any { line ->
        val d = Numbers.digits(line)
        if (line.endsWith("*")) {
            if (d.length < 2) false
            else if (line.startsWith("+") || line.startsWith("00")) e164Digits.startsWith(d.removePrefix("00"))
            // prefisso nazionale senza +: confronto dopo il prefisso internazionale del numero
            else e164Digits.drop(countryCodeLength(e164Digits)).startsWith(d.removePrefix("0")) || e164Digits.drop(countryCodeLength(e164Digits)).startsWith(d)
        } else sameNumber(line, e164Digits)
    }

    /** Il numero scritto nelle esclusioni è proprio questo? ("333 1234567", "+39 333…", "0039…") */
    private fun sameNumber(line: String, e164Digits: String): Boolean {
        val d = Numbers.digits(line)
        if (d.length < 5) return false
        val full = Numbers.toWhatsApp(line, Numbers.region(app))
        if (full != null && full == e164Digits) return true
        // Numero nazionale scritto senza prefisso: confronto la parte dopo il prefisso internazionale
        val national = e164Digits.drop(countryCodeLength(e164Digits))
        return d == e164Digits || d == national || (d.length >= 8 && d.removePrefix("0") == national)
    }

    private fun countryCodeLength(e164Digits: String): Int = try {
        val cc = com.google.i18n.phonenumbers.PhoneNumberUtil.getInstance().parse("+$e164Digits", null).countryCode
        cc.toString().length
    } catch (e: Exception) { 2 }

    // ---- Storico delle ultime chiamate (max 30) ----

    data class Entry(val number: String, val time: Long, val sent: Boolean, val sim: Int = -1, val calledBack: Boolean = false)

    fun history(): List<Entry> {
        val arr = JSONArray(p.getString("history", "[]"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Entry(o.getString("n"), o.getLong("t"), o.optBoolean("s"), o.optInt("m", -1), o.optBoolean("r"))
        }
    }

    private fun saveHistory(list: List<Entry>) {
        val arr = JSONArray()
        list.take(HISTORY_MAX).forEach {
            arr.put(JSONObject().put("n", it.number).put("t", it.time).put("s", it.sent).put("m", it.sim).put("r", it.calledBack))
        }
        p.edit().putString("history", arr.toString()).apply()
    }

    /** true se a quel numero è già stata proposta la notifica entro le ore di pausa */
    fun recentlySeen(number: String, now: Long = System.currentTimeMillis()): Boolean {
        val h = cooldownHours
        if (h == 0) return false
        val last = notified().optLong(number, 0L)
        return last > 0 && now - last < h * 3_600_000L
    }

    fun markNotified(number: String, now: Long = System.currentTimeMillis()) {
        val o = notified()
        o.put(number, now)
        // Tengo solo quelli dentro la pausa più lunga possibile (30 giorni)
        val keep = 720 * 3_600_000L
        o.keys().asSequence().toList().forEach { if (now - o.optLong(it) > keep) o.remove(it) }
        p.edit().putString("notified", o.toString()).apply()
    }

    /** Numeri già proposti → quando. Le versioni fino alla 1.9.8 usavano una chiave per numero: le raccolgo qui. */
    private fun notified(): JSONObject {
        val o = JSONObject(p.getString("notified", null) ?: "{}")
        val old = p.all.keys.filter { it.startsWith("notified_") }
        if (old.isNotEmpty()) {
            val e = p.edit()
            old.forEach { k -> o.put(k.removePrefix("notified_"), p.getLong(k, 0L)); e.remove(k) }
            e.putString("notified", o.toString()).apply()
        }
        return o
    }

    fun registerListener(l: SharedPreferences.OnSharedPreferenceChangeListener) =
        p.registerOnSharedPreferenceChangeListener(l)

    fun unregisterListener(l: SharedPreferences.OnSharedPreferenceChangeListener) =
        p.unregisterOnSharedPreferenceChangeListener(l)

    @androidx.annotation.VisibleForTesting
    internal fun saveHistoryForTest(list: List<Entry>) = saveHistory(list)

    fun addCall(number: String, sim: Int = -1) {
        saveHistory(listOf(Entry(number, System.currentTimeMillis(), false, sim)) + history())
    }

    /** Segna (o toglie) "richiamato" su una chiamata dello storico */
    fun setCalledBack(number: String, time: Long, v: Boolean) {
        saveHistory(history().map { if (it.number == number && it.time == time) it.copy(calledBack = v) else it })
    }

    /** Chiamate a cui non hai risposto né con un messaggio né richiamando (ultimi giorni) */
    fun toCallBack(now: Long = System.currentTimeMillis(), days: Int = 3): List<Entry> =
        history().filter { !it.sent && !it.calledBack && now - it.time < days * 86_400_000L }
            .distinctBy { it.number }

    fun markSent(number: String) {
        var done = false
        saveHistory(history().map {
            if (!done && it.number == number) { done = true; it.copy(sent = true) } else it
        })
    }

    // Ultima chiamata proposta, per la notifica "chiamata persa"
    fun setPending(number: String, sim: Int) = p.edit().putString("pending_n", number)
        .putInt("pending_s", sim).putLong("pending_t", System.currentTimeMillis()).apply()

    /** Numero e SIM della chiamata in sospeso, se recente (3 minuti) e non ancora risposta con un messaggio */
    fun takePending(now: Long = System.currentTimeMillis()): Pair<String, Int>? {
        val n = p.getString("pending_n", null) ?: return null
        val t = p.getLong("pending_t", 0L); val s = p.getInt("pending_s", -1)
        p.edit().remove("pending_n").remove("pending_t").remove("pending_s").apply()
        if (now - t > 180_000L) return null
        if (history().firstOrNull { it.number == n }?.sent == true) return null
        return n to s
    }

    /** Messaggi inviati in totale (anche da Pro): per la richiesta di recensione */
    var totalSent: Int
        get() = p.getInt("sent_total", sentCount)
        set(v) = p.edit().putInt("sent_total", v).apply()

    var reviewAsked: Boolean
        get() = p.getBoolean("review_asked", false)
        set(v) = p.edit().putBoolean("review_asked", v).apply()

    /** Avviso "ti restano 10 messaggi": 0 = mai, 1 = da mostrare nell'app, 2 = già mostrato */
    var lowWarn: Int
        get() = p.getInt("low_warn", 0)
        set(v) = p.edit().putInt("low_warn", v).apply()

    var lastCallState: String
        get() = p.getString("call_state", "IDLE") ?: "IDLE"
        set(v) = p.edit().putString("call_state", v).apply()

    companion object {
        const val FREE_LIMIT = 100
        const val HISTORY_MAX = 200
        const val WA = "com.whatsapp"
        const val WA_BUSINESS = "com.whatsapp.w4b"
    }
}
