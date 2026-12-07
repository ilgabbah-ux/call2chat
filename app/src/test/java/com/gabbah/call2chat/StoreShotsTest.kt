package com.gabbah.call2chat

import android.app.Activity
import android.app.Application
import android.app.role.RoleManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl
import java.io.File

/**
 * Screenshot per la scheda del Play Store (gira solo se esiste la cartella /home/claude/shots).
 * ./gradlew testGithubDebugUnitTest --tests '*StoreShotsTest*' -Dshots=/percorso
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-notnight-xxhdpi")
class StoreShotsTest {

    private val out: String? get() = "/home/claude/shots".takeIf { File(it).isDirectory }

    private fun save(v: View, name: String, w: Int, h: Int) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            if (h > 0) View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
            else View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val bmp = Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun setup(lang: String): Application {
        val app = ApplicationProvider.getApplicationContext<Application>()
        ShadowSettings.setCanDrawOverlays(true)
        shadowOf(app.getSystemService(RoleManager::class.java)).addHeldRole(RoleManager.ROLE_CALL_SCREENING)
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS, android.Manifest.permission.READ_PHONE_STATE)
        shadowOf(app.packageManager).installPackage(android.content.pm.PackageInfo().apply { packageName = "com.whatsapp" })
        val p = Prefs(app)
        p.setupSeen = true
        (shadowOf(app.packageManager) as org.robolectric.shadows.ShadowApplicationPackageManager).setAutoRevokeWhitelisted(true)
        Health.Step.values().forEach { st -> p.setConfirmed(st.name, true) }
        p.theme = "dark"
        val L = T.getValue(lang)
        p.saveTemplates(listOf(Template("Standard", L[0]), Template(L[1], L[2]), Template(L[3], L[4])))
        // Statistiche di esempio sugli ultimi giorni
        val cal = java.util.Calendar.getInstance()
        val calls = listOf(6, 9, 4, 11, 8, 13, 10); val sent = listOf(5, 8, 4, 10, 7, 12, 10)
        for (d in 6 downTo 0) {
            val c = (cal.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_YEAR, -d) }
            repeat(calls[6 - d]) { p.countCall(c) }
            repeat(sent[6 - d]) { p.countSent(c) }
        }
        repeat(41) { p.countTemplate("Standard") }; repeat(14) { p.countTemplate(L[1]) }
        listOf("+393471234567", "+393389876543", "+390116543210").forEach { n -> p.addCall(n); p.markSent(n) }
        p.addCall("+393402223344")
        p.sentCount = 12
        p.offEnabled = false; p.workStart = 9 * 60; p.workEnd = 19 * 60; p.weekendOff = true; p.offIndex = 1
        // Allegati di esempio: 3 foto e il catalogo PDF
        val dir = File(app.filesDir, "attach")
        val arr = org.json.JSONArray()
        fun add(k: String, f: String, write: (File) -> Unit) {
            val file = File(dir, f); file.parentFile!!.mkdirs(); write(file)
            arr.put(org.json.JSONObject().put("k", k).put("f", f).put("n", file.name))
        }
        val names = listOf(L[5], "Bungalow", L[6])
        listOf("piscina", "bungalow", "spiaggia").forEachIndexed { i, n ->
            add("photo", "photo_$i/${names[i]}.jpg") { it.writeBytes(File("/home/claude/shots/foto/$n.jpg").readBytes()) }
        }
        add("pdf", "pdf_1/" + L[7] + " 2026.pdf") { it.writeText("%PDF-1.4") }
        app.getSharedPreferences("call2chat", Context.MODE_PRIVATE).edit().putString("attachments", arr.toString()).commit()
        return app
    }

    private val SIT = mapOf(
        "it" to listOf("In riunione", "Ciao! Sono in riunione fino alle {fine}: ti richiamo appena finisco. Se è urgente scrivimi qui.", "Alla guida", "Ciao! Sto guidando: ti scrivo appena mi fermo. {attività}", "Ha richiamato", "Ho visto che hai richiamato! Sono ancora occupato, ma ti rispondo a brevissimo. Grazie della pazienza 🙏"),
        "en" to listOf("In a meeting", "Hi! I'm in a meeting until {end}: I'll call you back right after. If it's urgent, text me here.", "Driving", "Hi! I'm driving right now: I'll write to you as soon as I stop. {business}", "Called again", "I saw you called again! I'm still busy, but I'll get back to you very soon. Thanks for your patience 🙏"),
        "es" to listOf("En reunión", "¡Hola! Estoy en una reunión hasta las {end}: te llamo en cuanto termine. Si es urgente, escríbeme aquí.", "Conduciendo", "¡Hola! Estoy conduciendo: te escribo en cuanto pare. {business}", "Ha vuelto a llamar", "¡He visto que has vuelto a llamar! Sigo ocupado, pero te respondo muy pronto. Gracias por la paciencia 🙏"),
        "pt" to listOf("Em reunião", "Olá! Estou numa reunião até às {end}: ligo-lhe logo a seguir. Se for urgente, escreva-me aqui.", "A conduzir", "Olá! Estou a conduzir: escrevo-lhe assim que parar. {business}", "Voltou a ligar", "Vi que voltou a ligar! Ainda estou ocupado, mas respondo muito em breve. Obrigado pela paciência 🙏"),
        "fr" to listOf("En réunion", "Bonjour ! Je suis en réunion jusqu'à {end} : je vous rappelle juste après. Si c'est urgent, écrivez-moi ici.", "Au volant", "Bonjour ! Je conduis : je vous écris dès que je m'arrête. {business}", "A rappelé", "J'ai vu que vous avez rappelé ! Je suis encore occupé, mais je vous réponds très vite. Merci de votre patience 🙏"),
        "de" to listOf("Im Termin", "Hallo! Ich bin bis {end} in einem Termin: Ich rufe dich gleich danach zurück. Wenn es dringend ist, schreib mir hier.", "Beim Fahren", "Hallo! Ich fahre gerade: Ich schreibe dir, sobald ich anhalte. {business}", "Erneut angerufen", "Ich habe gesehen, dass du nochmal angerufen hast! Ich bin noch beschäftigt, melde mich aber gleich. Danke für deine Geduld 🙏")
    )

    private fun main(app: Application, tab: Int, name: String) {
        Prefs(app).lastTab = tab
        val act: Activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        save(act.window.decorView, name, 1080, 2340)
        save(act.window.decorView, name + "_full", 1080, 7000)
        // Posizioni (nella schermata lunga) per inquadrare allo stesso modo in ogni lingua
        fun y(id: Int): Int { val v = act.findViewById<View>(id) ?: return -1; val l = IntArray(2); v.getLocationInWindow(l); return l[1] }
        File(out, name + "_pos.json").writeText(org.json.JSONObject().put("tabs", y(R.id.tabs)).put("att", y(R.id.attList)).put("meet", y(R.id.meetOn)).toString())
    }

    private fun run(lang: String) {
        assumeTrue(out != null)
        val app = setup(lang)
        main(app, 0, "${lang}_messaggi")
        main(app, 2, "${lang}_statistiche")
        Prefs(app).offEnabled = true
        main(app, 1, "${lang}_orari")
        // Situazioni 1.9.8: riunione, guida, chi richiama
        val q = Prefs(app)
        val L2 = SIT.getValue(lang)
        q.saveTemplates(q.templates() + listOf(Template(L2[0], L2[1]), Template(L2[2], L2[3]), Template(L2[4], L2[5])))
        q.meetingEnabled = true; q.meetingIndex = 3
        q.drivingEnabled = true; q.drivingIndex = 4; Driving.btOverride = { null }; q.carConnected = true
        q.repeatEnabled = true; q.repeatIndex = 5
        Meetings.override = { it + 45 * 60_000L }
        main(app, 1, "${lang}_situazioni")
        Meetings.override = null
        q.meetingEnabled = false; q.drivingEnabled = false; q.repeatEnabled = false; q.carConnected = false
        q.saveTemplates(q.templates().take(3))
        Prefs(app).offEnabled = false
        // Scheda durante la chiamata
        Core.onUnknownCall(app, "+393471234567")
        shadowOf(Looper.getMainLooper()).idle()
        val wm = app.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val card = (shadowOf(wm) as ShadowWindowManagerImpl).views.first { (it.layoutParams as? WindowManager.LayoutParams)?.type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY }
        save(card, "${lang}_scheda", 1080, 0)
        val setupAct = Robolectric.buildActivity(SetupActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        save(setupAct.window.decorView, "${lang}_setup", 1080, 2340)
    }

    @Test @Config(qualifiers = "+it") fun shotsIt() = run("it")
    @Test @Config(qualifiers = "+en") fun shotsEn() = run("en")
    @Test @Config(qualifiers = "+es") fun shotsEs() = run("es")
    @Test @Config(qualifiers = "+pt") fun shotsPt() = run("pt")
    @Test @Config(qualifiers = "+fr") fun shotsFr() = run("fr")
    @Test @Config(qualifiers = "+de") fun shotsDe() = run("de")

    companion object {
        // testo standard, nome/testo "chiuso", nome/testo "riunione", piscina, spiaggia, listino
        val T = mapOf(
            "it" to listOf("Ciao! Ho visto la tua chiamata, ora non posso rispondere.\nTi mando listino e foto qui sotto, ti richiamo entro le {ora+1}.",
                "Chiuso", "Siamo chiusi, riapriamo domani alle 9. Scrivici qui!", "Riunione", "Sono in riunione, ti scrivo appena esco.", "Piscina", "Spiaggia", "Listino"),
            "en" to listOf("Hi! I saw your call but can't answer right now.\nHere are our prices and photos, I'll call you back by {time+1}.",
                "Closed", "We're closed, back tomorrow at 9. Text us here!", "Meeting", "In a meeting, I'll text you after.", "Pool", "Beach", "Price list"),
            "es" to listOf("¡Hola! He visto tu llamada, ahora no puedo contestar.\nTe envío precios y fotos aquí abajo, te llamo antes de las {time+1}.",
                "Cerrado", "Estamos cerrados, abrimos mañana a las 9. ¡Escríbenos aquí!", "Reunión", "Estoy en una reunión, te escribo al salir.", "Piscina", "Playa", "Precios"),
            "pt" to listOf("Olá! Vi a sua chamada, agora não posso atender.\nEnvio preços e fotos aqui em baixo, ligo de volta até às {time+1}.",
                "Fechado", "Estamos fechados, abrimos amanhã às 9. Escreva-nos aqui!", "Reunião", "Estou numa reunião, escrevo quando sair.", "Piscina", "Praia", "Preços"),
            "fr" to listOf("Bonjour ! J'ai vu votre appel, je ne peux pas répondre.\nVoici nos tarifs et photos ci-dessous, je vous rappelle avant {time+1}.",
                "Fermé", "Nous sommes fermés, réouverture demain à 9h. Écrivez-nous ici !", "Réunion", "Je suis en réunion, je vous écris en sortant.", "Piscine", "Plage", "Tarifs"),
            "de" to listOf("Hallo! Ich habe deinen Anruf gesehen, kann gerade nicht rangehen.\nHier unten Preise und Fotos, ich rufe bis {time+1} zurück.",
                "Geschlossen", "Wir haben geschlossen, morgen ab 9 Uhr wieder da. Schreib uns hier!", "Meeting", "Bin im Meeting, ich schreibe dir danach.", "Pool", "Strand", "Preisliste"),
        )
    }
}
