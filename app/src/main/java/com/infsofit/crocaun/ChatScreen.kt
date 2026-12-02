package com.infsofit.crocaun

import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.infsofit.crocaun.chat.ChatFile
import com.infsofit.crocaun.chat.ChatMessage
import com.infsofit.crocaun.chat.LanChatClient
import com.infsofit.crocaun.chat.ChatDiscoveryOperation
import com.infsofit.crocaun.chat.LanChatPeer
import com.infsofit.crocaun.transferui.TransferLogStore
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.atomic.AtomicLong

@Composable
internal fun ChatScreen(client: LanChatClient, startupError: String?, revision: Int) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var selectedRoomId by remember(client) { mutableStateOf<String?>(null) }
    var roomLabel by remember { mutableStateOf("Room") }
    var roomPassword by remember { mutableStateOf("") }
    var peerAddress by remember { mutableStateOf("") }
    var showInternetChat by remember { mutableStateOf(false) }
    var discoveryBusy by remember(client) { mutableStateOf(false) }
    var discoveryStatus by remember(client) { mutableStateOf<String?>(null) }
    var discoveredPeers by remember(client) { mutableStateOf<List<LanChatPeer>>(emptyList()) }
    var discoveryOperation by remember(client) { mutableStateOf<ChatDiscoveryOperation?>(null) }
    val discoveryGeneration = remember(client) { AtomicLong(0L) }
    DisposableEffect(client, discoveryOperation) {
        val activeOperation = discoveryOperation
        onDispose {
            if (activeOperation != null) {
                discoveryGeneration.incrementAndGet()
                activeOperation.cancel()
            }
        }
    }
    var draft by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingDownload by remember { mutableStateOf<ChatFile?>(null) }
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val file = pendingDownload
        if (uri != null && file != null) {
            Thread {
                val result = client.downloadFile(file, uri)
                mainHandler.post { error = result.exceptionOrNull()?.message ?: "File saved." }
            }.start()
        }
        pendingDownload = null
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val roomId = selectedRoomId
        if (uri != null && roomId != null) {
            Thread {
                val result = client.sendFile(roomId, uri)
                mainHandler.post { error = result.exceptionOrNull()?.message ?: "File offer sent." }
            }.start()
        }
    }

    val rooms = remember(revision) { client.roomLabels() }
    LaunchedEffect(revision, rooms) {
        if (selectedRoomId == null && rooms.isNotEmpty()) selectedRoomId = rooms.first().first
    }
    val selected = selectedRoomId?.let { id -> rooms.firstOrNull { it.first == id } }
    fun startChatDiscovery() {
        val generation = discoveryGeneration.incrementAndGet()
        discoveredPeers = emptyList()
        discoveryStatus = "Searching this LAN using UDP 29015…"
        discoveryBusy = true
        discoveryOperation?.cancel()
        val operation = client.discoverChatPeers { result ->
            mainHandler.post {
                if (discoveryGeneration.get() != generation) return@post
                discoveryBusy = false
                discoveryOperation = null
                result.onSuccess { peers ->
                    discoveredPeers = peers
                    discoveryStatus = "Chat devices found: ${peers.size}"
                }.onFailure { error ->
                    discoveryStatus = "Device search failed: ${error.message.orEmpty()}"
                }
            }
        }
        discoveryOperation = operation
    }

    val messages = remember(revision, selectedRoomId) { selectedRoomId?.let(client::messages).orEmpty() }

    if (showInternetChat) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Internet chat", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showInternetChat = false }) { Text("LAN chat") }
                OutlinedButton(onClick = { }) { Text("Internet chat · not implemented") }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Internet chat is separate from LAN chat and is not implemented yet.", fontWeight = FontWeight.SemiBold)
                    Text("The Windows Internet/Nostr chat protocol and its compatible networking are still pending. This view does not connect or send messages.")
                    Text("Proxy settings are also deferred until proxy routing is implemented end to end.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        return
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("LAN chat", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showInternetChat = false }) { Text("LAN chat · selected") }
            OutlinedButton(onClick = {
                discoveryGeneration.incrementAndGet()
                discoveryOperation?.cancel()
                discoveryOperation = null
                discoveryBusy = false
                showInternetChat = true
            }) { Text("Internet chat") }
        }
        Text(
            text = if (startupError != null) "Chat listener unavailable: $startupError" else "${client.peerCount()} connected · TCP 29014",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = peerAddress,
                onValueChange = { peerAddress = it },
                label = { Text("Windows IP[:port]") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { error = client.connect(peerAddress).exceptionOrNull()?.message ?: "Connecting…" }) {
                Text("Connect")
            }
        }
        Text(
            "LAN chat uses TCP 29014. Device search uses UDP 29015 and needs a reachable local network; Internet/Nostr chat is a separate, unfinished feature.",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(enabled = !discoveryBusy && startupError == null, onClick = { startChatDiscovery() }) {
                Text("Find LAN devices")
            }
            if (discoveryBusy) {
                OutlinedButton(onClick = {
                    discoveryGeneration.incrementAndGet()
                    discoveryOperation?.cancel()
                    discoveryOperation = null
                    discoveryBusy = false
                    discoveryStatus = "Device search cancelled."
                }) { Text("Cancel") }
            }
        }
        discoveryStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        discoveredPeers.forEach { peer ->
            OutlinedButton(
                enabled = startupError == null,
                onClick = {
                    val address = "${peer.address}:${peer.port}"
                    peerAddress = address
                    error = client.connect(address).exceptionOrNull()?.message ?: "Connecting to ${peer.address}…"
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("${peer.id} — ${peer.address}:${peer.port}")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(roomLabel, { roomLabel = it }, label = { Text("Room") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(roomPassword, { roomPassword = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = {
                val result = client.addRoom(roomLabel, roomPassword)
                selectedRoomId = result.getOrNull() ?: selectedRoomId
                error = result.exceptionOrNull()?.message
            }) { Text("Join") }
        }
        if (rooms.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rooms.forEach { (id, label) ->
                    OutlinedButton(onClick = { selectedRoomId = id }) {
                        Text(if (id == selectedRoomId) "• $label" else label)
                    }
                }
            }
        }
        HorizontalDivider()
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (messages.isEmpty()) {
                item { Text("No messages in ${selected?.second ?: "this room"} yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(messages, key = { it.id }) { message ->
                ChatMessageCard(message) { file ->
                    pendingDownload = file
                    saveFile.launch(file.name.ifBlank { "crocaun-file" })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Message") },
                modifier = Modifier.weight(1f),
                maxLines = 4,
                enabled = selectedRoomId != null,
            )
            IconButton(enabled = selectedRoomId != null, onClick = { pickFile.launch(arrayOf("*/*")) }) {
                Icon(Icons.Filled.AttachFile, contentDescription = "Attach file")
            }
            IconButton(enabled = selectedRoomId != null && draft.isNotBlank(), onClick = {
                val roomId = selectedRoomId ?: return@IconButton
                val result = client.sendText(roomId, draft)
                error = result.exceptionOrNull()?.message
                if (result.isSuccess) draft = ""
            }) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
    }
}

@Composable
internal fun ChatHistoryScreen(client: LanChatClient, revision: Int, logStore: TransferLogStore) {
    val savedRooms = remember(revision) { client.savedRoomLabels() }
    val activeRoomIds = remember(revision) { client.roomLabels().map { it.first }.toSet() }
    var showingLogs by remember(client) { mutableStateOf(false) }
    var reopenPassword by remember { mutableStateOf("") }
    var reopenError by remember { mutableStateOf<String?>(null) }
    if (showingLogs) {
        TransferHistoryLogScreen(logStore) { showingLogs = false }
        return
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Chat history", modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { showingLogs = true }) { Text(stringResource(R.string.transfer_logs_button)) }
        }
        if (savedRooms.isEmpty()) {
            Text(stringResource(R.string.chat_history_no_saved_rooms))
        } else {
            if (savedRooms.any { it.first !in activeRoomIds }) {
                Text(stringResource(R.string.chat_history_password_help), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = reopenPassword,
                    onValueChange = { reopenPassword = it; reopenError = null },
                    label = { Text(stringResource(R.string.chat_history_password_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            reopenError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                savedRooms.forEach { (id, label) ->
                    item(key = "room-$id") {
                        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    if (id in activeRoomIds) {
                        val messages = client.messages(id).takeLast(250)
                        if (messages.isEmpty()) {
                            item(key = "room-empty-$id") { Text(stringResource(R.string.chat_history_no_messages)) }
                        } else {
                            items(messages, key = { "$id-${it.id}" }) { message ->
                                ChatHistoryLine(message)
                            }
                        }
                    } else {
                        item(key = "room-locked-$id") {
                            OutlinedButton(
                                onClick = {
                                    val result = client.reopenSavedRoom(id, reopenPassword)
                                    reopenError = result.exceptionOrNull()?.message
                                    reopenPassword = ""
                                },
                            ) { Text(stringResource(R.string.chat_history_unlock)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatHistoryLine(message: ChatMessage) {
    val content = if (message.kind == "file" && message.file != null) {
        "[file] ${message.file.name} (${android.text.format.Formatter.formatFileSize(LocalContext.current, message.file.size)})"
    } else message.text.orEmpty()
    Text(
        "${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(message.timestamp))}  ${message.name}: $content",
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun ChatMessageCard(message: ChatMessage, onDownload: (ChatFile) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(message.name.ifBlank { "?" }, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(message.timestamp)), style = MaterialTheme.typography.labelSmall)
            }
            if (message.kind == "file" && message.file != null) {
                val file = message.file
                Text("${file.name} · ${android.text.format.Formatter.formatFileSize(LocalContext.current, file.size)}")
                if (!file.token.isNullOrBlank() && file.addresses.isNotEmpty()) {
                    OutlinedButton(onClick = { onDownload(file) }) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Save file")
                    }
                } else {
                    Text("No direct LAN download address is available.", style = MaterialTheme.typography.bodySmall)
                }
                if (!message.text.isNullOrBlank()) Text(message.text)
            } else if (message.kind == "msg") {
                Text(message.text.orEmpty())
            }
        }
    }
}
