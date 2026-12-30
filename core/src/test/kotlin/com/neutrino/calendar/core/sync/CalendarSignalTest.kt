package com.neutrino.calendar.core.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarSignalTest {
    @Test
    fun theTokenGoesInAHeaderAndNotInTheAddress() {
        val request = CalendarSignal.socketRequest("http://10.0.2.2:8080", "a.b-c_d")
        assertEquals("http://10.0.2.2:8080/api/v1/drive/notifications/ws", request?.url.toString())
        assertEquals("Bearer a.b-c_d", request?.header("Authorization"))
        assertNull(CalendarSignal.socketRequest("nonsense", "t"))
    }
}
