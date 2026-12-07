package com.gabbah.call2chat

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "it")
class Situations198Test {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private fun cal(h: Int) = Calendar.getInstance().apply { clear(); set(2026, 11, 2, h, 0) } // mercoledì

    @After fun reset() { Meetings.override = null }

    @Test fun newVariables() {
        val l = Vars.Links(business = "Idraulica Rossi", end = "15:30")
        assertEquals("Idraulica Rossi fino alle 15:30", Vars.render("{attività} fino alle {fine}", cal(10), links = l))
        assertEquals("Idraulica Rossi 15:30", Vars.render("{business} {end}", cal(10), links = l))
    }

    @Test fun meetingWinsOverDefaultAndFillsEnd() {
        val p = Prefs(app)
        p.meetingEnabled = true; p.meetingIndex = 2
        val c = cal(11)
        val end = c.timeInMillis + 45 * 60_000L
        Meetings.override = { end }
        assertEquals(Prefs.Reason.MEETING, p.autoReason(c))
        assertEquals(2, p.autoIndex(c))
        assertTrue(p.links(c.timeInMillis).end.matches(Regex("\\d\\d:\\d\\d")))
        Meetings.override = { null }
        assertEquals(Prefs.Reason.DEFAULT, p.autoReason(c))
    }

    @Test fun drivingWinsOverMeeting() {
        val p = Prefs(app)
        p.meetingEnabled = true; Meetings.override = { 1L }
        p.drivingEnabled = true; p.drivingIndex = 1
        assertEquals(Prefs.Reason.MEETING, p.autoReason(cal(11)))
        Driving.btOverride = { null }; p.carConnected = true
        assertEquals(Prefs.Reason.DRIVING, p.autoReason(cal(11)))
        assertEquals(1, p.autoIndex(cal(11)))
    }

    @Test fun repeatCaller() {
        val p = Prefs(app)
        p.repeatEnabled = true; p.repeatIndex = 3
        val n = "393421112233"
        p.addCall(n)
        assertFalse(p.isRepeat(n))
        p.addCall(n)
        assertTrue(p.isRepeat(n))
        assertEquals(3, p.autoIndex(Calendar.getInstance(), n))
    }

    @Test fun foreignLanguages() {
        assertEquals("de", Numbers.languageOf("4915112345678"))
        assertEquals("fr", Numbers.languageOf("33612345678"))
        assertEquals("es", Numbers.languageOf("34612345678"))
        assertNull(Numbers.languageOf("447700900123"))
        val p = Prefs(app)
        p.foreignIndex = 1
        p.setLangIndex("de", 2)
        assertEquals(2, p.foreignIndexFor("4915112345678"))
        assertEquals(1, p.foreignIndexFor("33612345678"))
        assertEquals(1, p.foreignIndexFor("447700900123"))
    }

    @Test fun wildcardExclusions() {
        val p = Prefs(app)
        p.excluded = "800*\n+44*\n02 1234*"
        assertTrue(p.isExcluded("39800123456"))
        assertTrue(p.isExcluded("447700900123"))
        assertTrue(p.isExcluded("390212345678"))
        assertFalse(p.isExcluded("393421112233"))
        assertTrue(p.skipUnverified)
    }

    @Test fun proTrial() {
        val p = Prefs(app)
        assertFalse(p.trialActive)
        p.startTrial()
        assertTrue(p.trialActive); assertTrue(p.canSend)
        val first = p.trialUntil
        p.startTrial()
        assertEquals(first, p.trialUntil)
    }
}
