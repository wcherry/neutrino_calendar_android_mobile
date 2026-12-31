package com.neutrino.calendar.core.service

import com.neutrino.calendar.core.api.CalendarApi
import com.neutrino.calendar.core.api.httpStatus
import com.neutrino.calendar.core.api.isNotFound
import com.neutrino.calendar.core.model.Invitation
import com.neutrino.calendar.core.model.InvitationReply
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Invitations to events still to come, and answering them. Loaded with everything else by [CalendarSync]. */
class InvitationsService(private val api: CalendarApi) {
    private val _invitations = MutableStateFlow<List<Invitation>>(emptyList())
    val invitations: StateFlow<List<Invitation>> = _invitations

    /**
     * Whether the server can invite guests. Until it has said so, the event form must not offer to:
     * an older server would take the request and tell nobody.
     */
    val isSupported = MutableStateFlow(false)
    val isAnswering = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)

    suspend fun reload() {
        try {
            _invitations.value = api.invitations()
            isSupported.value = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.isNotFound) reset()
        }
    }

    /**
     * Sends the answer. Returns whether it was taken; [error] says why not. The caller refreshes the
     * events: yes or maybe puts the event in the calendar, and no takes it out.
     */
    suspend fun answer(id: String, reply: InvitationReply): Boolean {
        isAnswering.value = true
        error.value = null
        try {
            api.answerInvitation(id, reply)
            reload()
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.isNotFound || e.httpStatus == 410) {
                reload()
                error.value = GONE
            } else {
                error.value = e.message
            }
            return false
        } finally {
            isAnswering.value = false
        }
    }

    fun reset() {
        _invitations.value = emptyList()
        isSupported.value = false
        error.value = null
    }

    companion object {
        const val GONE = "This event was cancelled, or you are no longer invited."

        fun waiting(all: List<Invitation>) = all.filter { InvitationReply.of(it.reply) == InvitationReply.PENDING }

        /** What the banner says while something waits for an answer. */
        fun summary(waiting: List<Invitation>): String? = when (waiting.size) {
            0 -> null
            1 -> "${waiting[0].organizerName} invited you to ${waiting[0].event.title}"
            else -> "${waiting.size} invitations to answer"
        }
    }
}
