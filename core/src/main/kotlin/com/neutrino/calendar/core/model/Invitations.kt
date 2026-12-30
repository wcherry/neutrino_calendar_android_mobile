package com.neutrino.calendar.core.model

import com.neutrino.calendar.core.logic.EventFormatting
import com.neutrino.calendar.core.logic.EventOccurrence
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Invitations to events, as `neutrino/agent_docs/calendar-invitations.md` describes them.

enum class InvitationReply(val raw: String, val label: String) {
    PENDING("pending", "No reply yet"),
    ACCEPTED("accepted", "Yes"),
    TENTATIVE("tentative", "Maybe"),
    DECLINED("declined", "No");

    companion object {
        /** What a guest can answer, in the order the buttons are shown. */
        val ANSWERS = listOf(ACCEPTED, TENTATIVE, DECLINED)
        fun of(raw: String?): InvitationReply = entries.firstOrNull { it.raw == raw } ?: PENDING
    }
}

/** A guest who was invited, and what they said. Only the organiser is told. */
@Serializable
data class EventGuest(
    val email: String,
    val reply: String = "pending",
    /** The invitation could not be delivered. */
    val failed: Boolean = false,
) {
    val summary: String get() = if (failed) "Could not be reached" else InvitationReply.of(reply).label
}

/** On a guest's copy of somebody else's event: who invited them, and their own answer. */
@Serializable
data class EventInvitedBy(
    val invitationId: String,
    val organizerName: String,
    val organizerEmail: String,
    val reply: String = "pending",
)

/** One row of `GET /api/v1/calendar/invitations`. */
@Serializable
data class Invitation(
    val id: String,
    val organizerName: String,
    val organizerEmail: String,
    val reply: String = "pending",
    val event: Details,
) {
    @Serializable
    data class Details(
        val title: String,
        val location: String? = null,
        val startTime: String,
        val endTime: String,
        val allDay: Boolean = false,
        val recurrenceRule: String? = null,
    )

    /** The day and time, as the event's own screen writes them. */
    val whenText: String
        get() {
            val start = ServerDate.parse(event.startTime) ?: return ""
            val end = ServerDate.parse(event.endTime) ?: return ""
            val occurrence = EventOccurrence(CalendarEvent(id, event.title, start = start, end = end, allDay = event.allDay), start, end)
            return listOfNotNull(
                EventFormatting.dateSummary(occurrence), EventFormatting.timeSummary(occurrence),
                event.recurrenceRule?.takeIf { it.isNotEmpty() }?.let(EventFormatting::recurrenceSummary),
            ).joinToString(" · ")
        }
}

@Serializable
data class ListInvitationsWire(val invitations: List<Invitation> = emptyList())

data class InvitationReplyRequest(val reply: InvitationReply) : JsonBody {
    override fun toJson() = JsonObject(mapOf("reply" to JsonPrimitive(reply.raw)))
}
