package com.neutrino.calendar.ui.event

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.neutrino.calendar.core.model.InvitationReply
import com.neutrino.calendar.graph
import com.neutrino.calendar.ui.ErrorText
import com.neutrino.calendar.ui.FormSection
import com.neutrino.calendar.ui.PageBar
import kotlinx.coroutines.launch

/** Yes, Maybe and No, with the answer already given marked. */
@Composable
fun AnswerButtons(reply: InvitationReply, enabled: Boolean, onAnswer: (InvitationReply) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        InvitationReply.ANSWERS.forEach { answer ->
            FilterChip(
                selected = answer == reply,
                onClick = { if (answer != reply) onAnswer(answer) },
                enabled = enabled,
                label = { Text(answer.label, Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Every invitation to something still to come, answered ones too, so an answer can be changed. */
@Composable
fun InvitationsScreen(onBack: () -> Unit) {
    val graph = LocalContext.current.graph
    val service = graph.invitations
    val all by service.invitations.collectAsState()
    val answering by service.isAnswering.collectAsState()
    val error by service.error.collectAsState()
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxSize()) {
        PageBar("Invitations", onBack)
        ErrorText(error)
        if (all.isEmpty()) Text("You have no invitations to anything still to come.", Modifier.padding(16.dp), color = quiet)
        LazyColumn(Modifier.fillMaxSize()) {
            items(all, key = { it.id }) { invitation ->
                FormSection {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(invitation.event.title, style = MaterialTheme.typography.titleMedium)
                        Text(invitation.whenText, style = MaterialTheme.typography.bodyMedium)
                        invitation.event.location?.takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        Text("From ${invitation.organizerName} (${invitation.organizerEmail})", style = MaterialTheme.typography.bodySmall, color = quiet)
                        AnswerButtons(InvitationReply.of(invitation.reply), !answering) { reply ->
                            // In the app's scope: leaving the screen mustn't leave the calendar out of step.
                            graph.scope.launch {
                                service.answer(invitation.id, reply)
                                graph.events.pullChanges()
                            }
                        }
                    }
                }
            }
        }
    }
}
