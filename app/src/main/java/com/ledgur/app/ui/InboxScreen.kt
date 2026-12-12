package com.ledgur.app.ui

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ledgur.app.LedgurApp
import com.ledgur.app.data.RawMessage
import com.ledgur.app.data.RawStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun InboxScreen(app: LedgurApp) {
    val s = LocalStrings.current
    val raw by app.repo.raw.collectAsState()
    val cards by app.repo.cards.collectAsState()
    val context = LocalContext.current

    var onlyUnread by remember { mutableStateOf(true) }
    var creatingFrom by remember { mutableStateOf<RawMessage?>(null) }
    val shown = if (onlyUnread) raw.filter { it.status == RawStatus.UNPARSED } else raw

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "title") {
            Column {
                Text(s.tabInbox, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Text(s.inboxBody, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onlyUnread) {
                        Button(onClick = {}) { Text(s.needsReview) }
                        OutlinedButton(onClick = { onlyUnread = false }) { Text(s.all) }
                    } else {
                        OutlinedButton(onClick = { onlyUnread = true }) { Text(s.needsReview) }
                        Button(onClick = {}) { Text(s.all) }
                    }
                    Spacer(Modifier.weight(1f))
                    if (raw.isNotEmpty()) {
                        TextButton(onClick = { app.appScope.launch { app.repo.clearRaw() } }) { Text(s.clear) }
                    }
                }
            }
        }
        if (shown.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    if (onlyUnread) s.allCaughtUp else s.nothingCaptured,
                    s.inboxEmptyBody,
                    Modifier.animateItem(),
                )
            }
        }
        items(shown, key = { it.id }) { msg ->
            RawCard(
                msg = msg,
                modifier = Modifier.animateItem(),
                onRetry = {
                    app.appScope.launch {
                        val ok = app.ingest.reprocess(msg)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, if (ok) s.booked else s.stillCantRead, Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onCreate = { creatingFrom = msg },
                onDismiss = { app.appScope.launch { app.repo.setRawStatus(msg.id, RawStatus.IGNORED, null) } },
                onDelete = { app.appScope.launch { app.repo.deleteRaw(msg.id) } },
            )
        }
    }

    creatingFrom?.let { msg ->
        val cardId = cards.firstOrNull { it.packageName == msg.source }?.id
        TxnEditorSheet(
            app = app,
            original = null,
            cards = cards.filter { it.kind.holdsMoney },
            defaultCardId = cardId,
            onDismiss = { creatingFrom = null },
            prefillTimestamp = msg.timestamp,
            onSaved = { id -> app.repo.setRawStatus(msg.id, RawStatus.PARSED, id) },
        )
    }
}

@Composable
private fun RawCard(
    msg: RawMessage,
    modifier: Modifier,
    onRetry: () -> Unit,
    onCreate: () -> Unit,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    val s = LocalStrings.current
    Card(shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth().animateContentSize()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (msg.source == "sms") "SMS · ${msg.sender}" else msg.sender,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(msg.status)
            }
            Text(Fmt.dateTime(msg.timestamp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (msg.title.isNotBlank()) Text(msg.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(msg.body, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (msg.status == RawStatus.UNPARSED) {
                    TextButton(onClick = onDismiss) { Text(s.notATransaction) }
                    TextButton(onClick = onRetry) { Text(s.retry) }
                    TextButton(onClick = onCreate) { Text(s.addByHand) }
                } else {
                    TextButton(onClick = onDelete) { Text(s.remove) }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(status: RawStatus) {
    val s = LocalStrings.current
    val color = when (status) {
        RawStatus.PARSED, RawStatus.BALANCE -> MaterialTheme.colorScheme.primaryContainer
        RawStatus.UNPARSED -> MaterialTheme.colorScheme.errorContainer
        RawStatus.DUPLICATE, RawStatus.IGNORED -> MaterialTheme.colorScheme.surfaceVariant
    }
    Surface(color = color, shape = RoundedCornerShape(50)) {
        Text(s.status(status), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}
