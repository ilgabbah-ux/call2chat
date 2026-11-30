package com.gabbah.call2chat

import android.app.Application
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "it")
class V197Test {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private fun cal(y: Int, m: Int, d: Int, h: Int = 10) = Calendar.getInstance().apply { set(y, m - 1, d, h, 0, 0) }

    private fun prefs3(): Prefs = Prefs(app).apply {
        saveTemplates(listOf(Template("A", "aaa {sito}"), Template("B", "bbb"), Template("C", "ccc"), Template("D", "ddd")))
        defaultIndex = 0
    }

    @Test fun ferieHannoLaPrecedenzaESiSpengonoDaSole() {
        val p = prefs3()
        p.vacationOn = true; p.vacationIndex = 2
        p.vacationStart = cal(2026, 12, 20).timeInMillis
        p.vacationEnd = cal(2027, 1, 6).timeInMillis
        assertEquals(0, p.autoIndex(cal(2026, 12, 19)))          // prima delle ferie
        assertEquals(2, p.autoIndex(cal(2026, 12, 20, 0)))       // primo giorno
        assertEquals(2, p.autoIndex(cal(2027, 1, 6, 23)))        // ultimo giorno, sera
        assertEquals(0, p.autoIndex(cal(2027, 1, 7, 8)))         // finite
        assertFalse(p.vacationOn)                                // spente da sole
    }

    @Test fun numeriEsteriUsanoIlLoroMessaggio() {
        val p = prefs3()
        p.foreignEnabled = true; p.foreignIndex = 3
        assertTrue(p.isForeign("447700900123", "IT"))
        assertFalse(p.isForeign("393471234567", "IT"))
        assertEquals(3, p.autoIndex(cal(2026, 12, 1), "447700900123"))
        assertEquals(0, p.autoIndex(cal(2026, 12, 1), "393471234567"))
        p.foreignEnabled = false
        assertEquals(0, p.autoIndex(cal(2026, 12, 1), "447700900123"))
    }

    @Test fun linkNelleVariabili() {
        val p = prefs3()
        p.linkSite = "https://campeggio.it"
        p.linkReviews = "https://g.page/r/abc/review"
        assertEquals("aaa https://campeggio.it", p.messageFor(0))
        assertEquals("Lascia una recensione: https://g.page/r/abc/review", Vars.render("Lascia una recensione: {recensioni}", links = p.links()))
        assertEquals("map: ", Vars.render("map: {maps}", links = p.links()))
    }

    @Test fun daRichiamareECsv() {
        val p = Prefs(app)
        p.addCall("393471111111"); p.addCall("393472222222"); p.markSent("393472222222")
        assertEquals(1, p.toCallBack().size)
        val e = p.history().first { it.number == "393471111111" }
        p.setCalledBack(e.number, e.time, true)
        assertEquals(0, p.toCallBack().size)
        val csv = Csv.build(app)
        assertTrue(csv.contains("Numero;Data;Ora;Messaggio inviato;Richiamato;SIM"))
        assertTrue(csv.contains("\"+393471111111\""))
        assertEquals(3, csv.trim().lines().size)
    }

    @Test fun orariDiPunta() {
        val p = Prefs(app)
        repeat(3) { p.countCall(cal(2026, 12, 1, 10)) }   // martedì alle 10
        p.countCall(cal(2026, 12, 2, 15))
        assertEquals(3, p.byHour()[10]); assertEquals(1, p.byHour()[15])
        assertEquals(3, p.byWeekday()[Calendar.TUESDAY - 1])
    }

    @Test fun pulsanteRapidoEWidget() {
        val p = Prefs(app)
        p.enabled = true
        Status.toggle(app); assertFalse(p.enabled)
        val wm = AppWidgetManager.getInstance(app)
        val id = shadowOf(wm).createWidget(StatusWidget::class.java, R.layout.widget_status)
        StatusWidget().onReceive(app, Intent(StatusWidget.ACTION_TOGGLE))
        assertTrue(p.enabled)
        val v = shadowOf(wm).getViewFor(id)
        assertEquals("Attivo", v.findViewById<android.widget.TextView>(R.id.wStatus).text.toString())
        val tile = Robolectric.setupService(PauseTile::class.java)
        tile.onClick(); assertFalse(p.enabled)
    }

    @Test fun promemoriaDaRichiamare() {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val p = Prefs(app)
        p.addCall("393473333333")
        // la chiamata risale a 3 ore fa
        val e = p.history().first()
        p.saveHistoryForTest(listOf(e.copy(time = System.currentTimeMillis() - 3 * 3_600_000L)))
        Recall().onReceive(app, Intent())
        val nm = app.getSystemService(NotificationManager::class.java)
        val n = shadowOf(nm).getNotification(Recall.NOTIF_ID)
        assertNotNull(n)
        assertEquals("1 persona da richiamare", n.extras.getString("android.title"))
    }
}
