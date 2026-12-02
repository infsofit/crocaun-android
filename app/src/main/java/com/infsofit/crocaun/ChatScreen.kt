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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.text.input.VisualTransformation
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
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var selectedRoomId by remember(client) { mutableStateOf<String?>(null) }
    var roomLabel by remember { mutableStateOf("Room") }
    var roomPassword by remember { mutableStateOf("") }
    var showRoomPassword by remember(client) { mutableStateOf(false) }
    var peerAddress by remember { mutableStateOf("") }
    var showInternetChat by remember { mutableStateOf(false) }
    var showDeviceTools by remember(client) { mutableStateOf(false) }
    var showJoinRoom by remember(client) { mutableStateOf(true) }
    var sendInProgress by remember(client) { mutableStateOf(false) }
    var sendStatus by remember(client) { mutableStateOf<String?>(null) }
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
                mainHandler.post {
                    result.onSuccess { sendStatus = context.getString(R.string.chat_file_saved); error = null }
                        .onFailure { error = it.message }
                }
            }.start()
        }
        pendingDownload = null
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val roomId = selectedRoomId
        if (uri != null && roomId != null) {
            Thread {
                val result = client.sendFile(roomId, uri)
                mainHandler.post {
                    result.onSuccess { sendStatus = context.getString(R.string.chat_file_offer_sent); error = null }
                        .onFailure { error = it.message }
                }
            }.start()
        }
    }

    val rooms = remember(revision) { client.roomLabels() }
    val onlinePeers = remember(client, revision) { client.onlinePeers() }
    LaunchedEffect(revision, rooms) {
        if (selectedRoomId == null && rooms.isNotEmpty()) selectedRoomId = rooms.first().first
    }
    val selected = selectedRoomId?.let { id -> rooms.firstOrNull { it.first == id } }
    fun connectToPeer(address: String, label: String) {
        error = null
        sendStatus = context.getString(R.string.chat_connecting, label)
        client.connect(address) { result ->
            mainHandler.post {
                result.onSuccess { peerName ->
                    sendStatus = context.getString(R.string.chat_connected, peerName)
                }.onFailure { failure ->
                    sendStatus = null
                    error = context.getString(R.string.chat_connect_failed, address, failure.message.orEmpty())
                }
            }
        }
    }
    fun startChatDiscovery() {
        val generation = discoveryGeneration.incrementAndGet()
        discoveredPeers = emptyList()
        discoveryStatus = context.getString(R.string.chat_searching)
        discoveryBusy = true
        discoveryOperation?.cancel()
        val operation = client.discoverChatPeers { result ->
            mainHandler.post {
                if (discoveryGeneration.get() != generation) return@post
                discoveryBusy = false
                discoveryOperation = null
                result.onSuccess { peers ->
                    discoveredPeers = peers
                    discoveryStatus = context.getString(R.string.chat_found_devices, peers.size)
                }.onFailure { error ->
                    discoveryStatus = context.getString(R.string.chat_search_failed, error.message.orEmpty())
                }
            }
        }
        discoveryOperation = operation
    }

    val messages = remember(revision, selectedRoomId) { selectedRoomId?.let(client::messages).orEmpty() }

    if (showInternetChat) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.chat_internet_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showInternetChat = false }) { Text(stringResource(R.string.chat_tab_lan)) }
                OutlinedButton(onClick = { }) { Text(stringResource(R.string.chat_tab_internet_unavailable)) }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.chat_internet_not_implemented), fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.chat_proxy_not_implemented), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        return
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.chat_lan_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showInternetChat = false }) { Text(stringResource(R.string.chat_tab_lan)) }
            OutlinedButton(onClick = {
                discoveryGeneration.incrementAndGet()
                discoveryOperation?.cancel()
                discoveryOperation = null
                discoveryBusy = false
                showInternetChat = true
            }) { Text(stringResource(R.string.chat_tab_internet)) }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.chat_current_room), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(selected?.second ?: stringResource(R.string.chat_no_room_selected), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                selected?.first?.let { Text("ID $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text(stringResource(R.string.chat_connected_count, onlinePeers.size), style = MaterialTheme.typography.bodySmall)
                if (startupError != null) Text(stringResource(R.string.chat_listener_unavailable, startupError), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (onlinePeers.isEmpty()) {
                    Text(stringResource(R.string.chat_no_connected_devices), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    onlinePeers.take(3).forEach { peer ->
                        val inRoom = selectedRoomId != null && selectedRoomId in peer.roomIds
                        Text("${peer.name} · ${peer.address} · ${stringResource(if (inRoom) R.string.chat_peer_in_room else R.string.chat_peer_not_in_room)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (onlinePeers.size > 3) Text(stringResource(R.string.chat_more_connected_devices, onlinePeers.size - 3), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showDeviceTools = !showDeviceTools }, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.chat_connect_section))
            }
            OutlinedButton(onClick = { showJoinRoom = !showJoinRoom }, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.chat_room_section))
            }
        }
        if (showDeviceTools) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = peerAddress,
                            onValueChange = { peerAddress = it },
                            label = { Text(stringResource(R.string.chat_windows_address)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = { connectToPeer(peerAddress, peerAddress) }) {
                            Text(stringResource(R.string.chat_connect))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !discoveryBusy, onClick = { startChatDiscovery() }) { Text(stringResource(R.string.chat_find_devices)) }
                        if (discoveryBusy) {
                            OutlinedButton(onClick = {
                                discoveryGeneration.incrementAndGet()
                                discoveryOperation?.cancel()
                                discoveryOperation = null
                                discoveryBusy = false
                                discoveryStatus = context.getString(R.string.chat_search_cancelled)
                            }) { Text(stringResource(R.string.chat_cancel_search)) }
                        }
                    }
                    discoveryStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                    discoveredPeers.forEach { peer ->
                        OutlinedButton(
                            onClick = {
                                val address = "${peer.address}:${peer.port}"
                                peerAddress = address
                                connectToPeer(address, peer.address)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("${peer.id} — ${peer.address}:${peer.port}") }
                    }
                }
            }
        }
        if (showJoinRoom) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = roomLabel,
                        onValueChange = { roomLabel = it },
                        label = { Text(stringResource(R.string.chat_room_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = roomPassword,
                        onValueChange = { roomPassword = it },
                        label = { Text(stringResource(R.string.chat_room_password)) },
                        singleLine = true,
                        visualTransformation = if (showRoomPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            val description = stringResource(if (showRoomPassword) R.string.password_hide else R.string.password_show)
                            IconButton(onClick = { showRoomPassword = !showRoomPassword }) {
                                Icon(
                                    imageVector = if (showRoomPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = description,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(onClick = {
                        val result = client.addRoom(roomLabel, roomPassword)
                        result.onSuccess { id ->
                            selectedRoomId = id
                            showJoinRoom = false
                            error = null
                        }.onFailure { error = it.message }
                    }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.chat_join_room)) }
                }
            }
        }
        if (rooms.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rooms.forEach { (id, label) ->
                    OutlinedButton(onClick = { selectedRoomId = id }) {
                        Text(if (id == selectedRoomId) "✓ $label" else label)
                    }
                }
            }
        }
        HorizontalDivider()
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (messages.isEmpty()) {
                item { Text(stringResource(R.string.chat_no_messages, selected?.second ?: stringResource(R.string.chat_no_room_selected)), color = MaterialTheme.colorScheme.onSurfaceVariant) }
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
                onValueChange = { draft = it; sendStatus = null; error = null },
                label = { Text(stringResource(R.string.chat_message)) },
                modifier = Modifier.weight(1f),
                maxLines = 4,
                enabled = selectedRoomId != null && !sendInProgress,
            )
            IconButton(enabled = selectedRoomId != null && !sendInProgress, onClick = { pickFile.launch(arrayOf("*/*")) }) {
                Icon(Icons.Filled.AttachFile, contentDescription = stringResource(R.string.chat_attach_file))
            }
            IconButton(enabled = selectedRoomId != null && draft.isNotBlank() && !sendInProgress, onClick = {
                val roomId = selectedRoomId ?: return@IconButton
                val text = draft
                sendInProgress = true
                sendStatus = context.getString(R.string.chat_sending)
                error = null
                client.sendTextAsync(roomId, text) { result ->
                    mainHandler.post {
                        sendInProgress = false
                        result.onSuccess { deliveredTo ->
                            draft = ""
                            sendStatus = if (deliveredTo > 0) {
                                context.getString(R.string.chat_send_delivered, deliveredTo)
                            } else {
                                context.getString(R.string.chat_send_local_only)
                            }
                        }.onFailure {
                            sendStatus = null
                            draft = text
                            error = it.message
                        }
                    }
                }
            }) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.chat_send_message))
            }
        }
        sendStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
internal fun ChatHistoryScreen(client: LanChatClient, revision: Int, logStore: TransferLogStore) {
    val savedRooms = remember(revision) { client.savedRoomLabels() }
    val activeRoomIds = remember(revision) { client.roomLabels().map { it.first }.toSet() }
    var showingLogs by remember(client) { mutableStateOf(false) }
    var reopenPassword by remember { mutableStateOf("") }
    var showReopenPassword by remember { mutableStateOf(false) }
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
            Text(stringResource(R.string.nav_history), modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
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
                    visualTransformation = if (showReopenPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        val description = stringResource(if (showReopenPassword) R.string.password_hide else R.string.password_show)
                        IconButton(onClick = { showReopenPassword = !showReopenPassword }) {
                            Icon(
                                imageVector = if (showReopenPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = description,
                            )
                        }
                    },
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
                        Text(stringResource(R.string.chat_save_file))
                    }
                } else {
                    Text(stringResource(R.string.chat_no_download_address), style = MaterialTheme.typography.bodySmall)
                }
                if (!message.text.isNullOrBlank()) Text(message.text)
            } else if (message.kind == "msg") {
                Text(message.text.orEmpty())
            }
        }
    }
}
