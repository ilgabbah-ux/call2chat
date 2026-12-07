package com.gabbah.call2chat

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "it")
class V199Test {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val sp get() = app.getSharedPreferences("call2chat", 0)

    @After fun reset() { Driving.btOverride = null }

    @Test fun deletingTemplateRealignsEverySituation() {
        val p = Prefs(app)
        p.saveTemplates(listOf(Template("A", "a"), Template("B", "b"), Template("C", "c"), Template("D", "d")))
        p.defaultIndex = 0; p.offIndex = 3; p.meetingIndex = 2; p.drivingIndex = 3
        p.repeatIndex = 1; p.vacationIndex = 2; p.foreignIndex = 3; p.setLangIndex("de", 2)
        p.removeTemplate(1) // tolgo "B"
        val names = p.templates().map { it.name }
        assertEquals(listOf("A", "C", "D"), names)
        assertEquals("D", names[p.offIndex]); assertEquals("C", names[p.meetingIndex])
        assertEquals("D", names[p.drivingIndex]); assertEquals("C", names[p.vacationIndex])
        assertEquals("D", names[p.foreignIndex]); assertEquals("C", names[p.langIndex("de")])
        assertEquals("A", names[p.repeatIndex]) // usava "B": passa al messaggio normale
    }

    @Test fun seenNumbersMigrateAndStayInOneKey() {
        val now = System.currentTimeMillis()
        sp.edit().putLong("notified_393331112222", now - 3_600_000L).commit()
        val p = Prefs(app)
        p.cooldownHours = 24
        assertTrue(p.recentlySeen("393331112222", now))
        assertFalse(sp.all.keys.any { it.startsWith("notified_") })
        p.markNotified("393339998888", now)
        p.markNotified("393330000000", now - 40L * 24 * 3_600_000L)
        p.markNotified("393337777777", now)
        assertTrue(sp.getString("notified", "")!!.contains("393339998888"))
        assertFalse(sp.getString("notified", "")!!.contains("393330000000"))
    }

    @Test fun exclusionsMatchTheWholeNumber() {
        val p = Prefs(app)
        p.excluded = "333 1234567\n12345"
        assertTrue(p.isExcluded("393331234567"))
        assertFalse(p.isExcluded("393409912345")) // prima bastava finire con 12345
        p.excluded = ""
        p.addExcluded("393331234567")
        assertTrue(p.isExcluded("393331234567"))
        assertEquals("+393331234567", p.excluded)
    }

    @Test fun carStateDoesNotSurviveReboot() {
        val p = Prefs(app)
        Driving.btOverride = { null }
        p.carConnected = true
        assertTrue(Driving.isDriving(app))
        sp.edit().putLong("car_bt_t", 1000L).commit() // collegata prima dell'ultima accensione
        assertFalse(Driving.isDriving(app))
        p.carConnected = true
        Driving.btOverride = { false } // vivavoce non più collegato
        assertFalse(Driving.isDriving(app))
    }

    @Test fun backupZipRoundTripKeepsAttachmentsAndCountersOnlyGoUp() {
        val p = Prefs(app)
        p.saveTemplates(listOf(Template("Ciao", "Ciao!")))
        p.sentCount = 40; p.trialUntil = 0L
        val att = File(app.filesDir, "attach/pdf_1/Catalogo.pdf").apply { parentFile!!.mkdirs(); writeBytes(ByteArray(300_000) { it.toByte() }) }
        val out = File(app.cacheDir, "b.zip")
        assertTrue(Backup.export(app, Uri.fromFile(out)))
        att.delete()
        p.saveTemplates(listOf(Template("Altro", "x")))
        p.sentCount = 70; p.trialUntil = 123L
        assertTrue(Backup.import(app, Uri.fromFile(out)))
        assertEquals("Ciao", Prefs(app).templates()[0].name)
        assertEquals(70, Prefs(app).sentCount)
        assertEquals(123L, Prefs(app).trialUntil)
        assertEquals(300_000L, att.length())
    }

    @Test fun phoneStepOnSingleSim() {
        val steps = Health.steps(app)
        assertTrue(Health.Step.PHONE in steps || Health.Step.SIMS in steps)
    }
}
