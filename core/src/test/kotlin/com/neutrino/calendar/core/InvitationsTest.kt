package com.neutrino.calendar.core

import com.neutrino.calendar.core.logic.EventDraft
import com.neutrino.calendar.core.model.CalendarContext
import com.neutrino.calendar.core.model.CalendarEvent
import com.neutrino.calendar.core.model.CalendarRules
import com.neutrino.calendar.core.model.EventGuest
import com.neutrino.calendar.core.model.EventInvitedBy
import com.neutrino.calendar.core.model.InvitationReply
import com.neutrino.calendar.core.service.InvitationsService
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Inviting guests and answering (`neutrino/agent_docs/calendar-invitations.md`). */
class InvitationsTest {
    private val context = CalendarContext(ZoneId.of("UTC"))
    private val start = Instant.parse("2026-10-01T09:00:00Z")
    private val event = CalendarEvent("e", "Lunch", start = start, end = start.plusSeconds(3600))
    private val invitedBy = EventInvitedBy("i1", "Ada", "ada@x.org", "accepted")

    @Test
    fun guestsTypedInAreInvitedUnlessTurnedOff() {
        val empty = EventDraft.newOn(LocalDate.of(2026, 10, 1), start, context).copy(title = "Lunch")
        assertNull(empty.createRequest().inviteGuests)
        val draft = empty.addingTypedGuest("Bob@x.org")!!
        assertNull("already a guest", draft.addingTypedGuest("bob@X.org"))
        assertEquals(true, draft.createRequest().inviteGuests)
        assertNull(draft.copy(inviteChoice = false).createRequest().inviteGuests)
    }

    @Test
    fun guestsFromAFileOrAlreadyOnTheEventAreNotInvitedUnlessAsked() {
        val original = EventDraft.editing(event.copy(attendees = listOf("boss@y.org")), context)
        assertFalse(original.inviteGuests)
        assertTrue("nothing to save", original.updateRequest(original).isEmpty)
        val draft = original.addingTypedGuest("bob@x.org")!!
        assertNull("the boss would be invited too", draft.updateRequest(original).inviteGuests)
        assertEquals(true, draft.copy(inviteChoice = true).updateRequest(original).inviteGuests)
    }

    @Test
    fun onlyThoseNotReachedCanBeInvitedAgain() {
        val guests = listOf(EventGuest("bob@x.org", "accepted"), EventGuest("cy@x.org", failed = true))
        val draft = EventDraft.editing(event.copy(attendees = listOf("Bob@x.org", "cy@x.org"), guests = guests), context)
        assertEquals(listOf("cy@x.org"), draft.uninvited)
        assertEquals(listOf("Yes", "Could not be reached"), guests.map { it.summary })
    }

    @Test
    fun somebodyElsesEventCannotBeEdited() {
        val rules = CalendarRules(emptyList())
        assertTrue(rules.isEditable(event))
        assertFalse(rules.isEditable(event.copy(invitation = invitedBy).with(start, start.plusSeconds(60), null)))
    }

    @Test
    fun listsAnswersAndExplainsACancelledEvent() = runBlocking {
        val server = FakeCalendar()
        val service = InvitationsService(server.signedIn())
        fun put(id: String, reply: String) {
            server.invitations!![id] = Json.parseToJsonElement("""{"id":"$id","organizerName":"Ada","organizerEmail":"ada@x.org","email":"b@x.org",
                "reply":"$reply","eventId":null,"event":{"title":"Lunch $id","description":null,"location":null,"startTime":"2099-01-05T10:00:00Z",
                "endTime":"2099-01-05T11:00:00Z","allDay":false,"timezone":null,"recurrenceRule":"FREQ=WEEKLY"}}""").jsonObject
        }
        put("i1", "pending")
        put("i2", "declined")
        assertFalse("nothing is offered before the server has answered", service.isSupported.value)
        service.reload()
        assertTrue(service.isSupported.value)
        val waiting = InvitationsService.waiting(service.invitations.value)
        assertEquals("Ada invited you to Lunch i1", InvitationsService.summary(waiting))
        assertTrue(waiting[0].whenText, waiting[0].whenText.contains("10:00") || waiting[0].whenText.contains("·"))

        assertTrue(service.answer("i1", InvitationReply.TENTATIVE))
        assertEquals("tentative", service.invitations.value.first { it.id == "i1" }.reply)
        assertNull(InvitationsService.summary(InvitationsService.waiting(service.invitations.value)))

        server.invitations!!.remove("i2")
        assertFalse(service.answer("i2", InvitationReply.ACCEPTED))
        assertEquals(InvitationsService.GONE, service.error.value)
        assertEquals(listOf("i1"), service.invitations.value.map { it.id })
    }

    @Test
    fun anOlderServerOffersNoInviting() = runBlocking {
        val server = FakeCalendar().also { it.invitations = null }
        val service = InvitationsService(server.signedIn())
        service.reload()
        assertFalse(service.isSupported.value)
    }

    @Test
    fun readsRepliesAndTheInvitationOnAnEvent() = runBlocking {
        val server = FakeCalendar()
        val api = server.signedIn()
        server.putEvent("e") {
            Json.parseToJsonElement("""{"guests":[{"email":"b@x.org","reply":"tentative","failed":false}],
                "invitation":{"invitationId":"i1","organizerName":"Ada","organizerEmail":"ada@x.org","reply":"accepted"}}""").jsonObject
        }
        val read = api.event("e")
        assertEquals(listOf("Maybe"), read.guests.map { it.summary })
        assertEquals(invitedBy, read.invitation)
    }
}
