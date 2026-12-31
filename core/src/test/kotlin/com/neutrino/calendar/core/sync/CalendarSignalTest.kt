package com.neutrino.calendar.core.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarSignalTest {
    @Test
    fun newsOfAnInvitationCountsAsAChange() {
        assertTrue(CalendarSignal.isRemoteChange("""{"id":"n","eventType":"event_invited"}""", "me"))
        assertFalse(CalendarSignal.isRemoteChange("""{"id":"n","eventType":"file_shared"}""", "me"))
        assertFalse(CalendarSignal.isRemoteChange("""{"type":"calendar.changed","originClientId":"me"}""", "me"))
    }

    @Test
    fun theTokenGoesInAHeaderAndNotInTheAddress() {
        val request = CalendarSignal.socketRequest("http://10.0.2.2:8080", "a.b-c_d")
        assertEquals("http://10.0.2.2:8080/api/v1/drive/notifications/ws", request?.url.toString())
        assertEquals("Bearer a.b-c_d", request?.header("Authorization"))
        assertNull(CalendarSignal.socketRequest("nonsense", "t"))
    }
}
