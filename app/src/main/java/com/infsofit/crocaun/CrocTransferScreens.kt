package com.infsofit.crocaun

import android.content.Intent
import android.net.Uri as AndroidUri
import android.os.Environment
import android.provider.Settings as AndroidSettings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.infsofit.crocaun.transferui.CrocTransferController
import com.infsofit.crocaun.transferui.LanDiscoveryOperation
import com.infsofit.crocaun.transferui.LanPeer
import com.infsofit.crocaun.transferui.RelayServerCheck
import com.infsofit.crocaun.transferui.TransferItem
import com.infsofit.crocaun.transferui.TransferLogStore
import com.infsofit.crocaun.transferui.TransferPasswordVault
import com.infsofit.crocaun.transferui.parseManualRelayAddress
import com.infsofit.crocaun.transferui.windowsCompatibleFileName

internal class CrocTransferUiState {
    var busy by mutableStateOf(false)
    var stagingSend by mutableStateOf(false)
    var exporting by mutableStateOf(false)
    var selectedSendItems by mutableStateOf<List<TransferItem>>(emptyList())
    var sendText by mutableStateOf("")
    var sendPassword by mutableStateOf("")
    var sendPasswordSaveError by mutableStateOf(false)
    var sendLogText by mutableStateOf("")
    var sendStatus by mutableStateOf<String?>(null)
    var sendError by mutableStateOf<String?>(null)
    var manualPaths by mutableStateOf("")
    var manualAccessGranted by mutableStateOf(false)
    var manualAccessError by mutableStateOf<String?>(null)
    var sendDiscoveryBusy by mutableStateOf(false)
    var sendDiscoveryStatus by mutableStateOf<String?>(null)
    var sendDiscoveryOperation by mutableStateOf<LanDiscoveryOperation?>(null)
    var sendPeers by mutableStateOf<List<LanPeer>>(emptyList())
    var sendLanPeer by mutableStateOf<LanPeer?>(null)
    var sendScanSummary by mutableStateOf("")
    var sendManualRelayInput by mutableStateOf("")
    var sendManualRelayAddress by mutableStateOf<String?>(null)
    var receivePassword by mutableStateOf("")
    var receivePasswordSaveError by mutableStateOf(false)
    var receivedText by mutableStateOf<String?>(null)
    var receiveLogText by mutableStateOf("")
    var receiveTreeUri by mutableStateOf<String?>(null)
    var receiveDirectoryPath by mutableStateOf("")
    var unpackReceivedZips by mutableStateOf(false)
    var receiveStatus by mutableStateOf<String?>(null)
    var receiveError by mutableStateOf<String?>(null)
    var receiveDiscoveryBusy by mutableStateOf(false)
    var receiveDiscoveryStatus by mutableStateOf<String?>(null)
    var receiveDiscoveryOperation by mutableStateOf<LanDiscoveryOperation?>(null)
    var receivePeers by mutableStateOf<List<LanPeer>>(emptyList())
    var receiveLanPeer by mutableStateOf<LanPeer?>(null)
    var receiveScanSummary by mutableStateOf("")
    var receiveManualRelayInput by mutableStateOf("")
    var receiveManualRelayAddress by mutableStateOf<String?>(null)
    var relayCheckBusy by mutableStateOf(false)
    var relayChecks by mutableStateOf<List<RelayServerCheck>>(emptyList())
    var relayCheckError by mutableStateOf<String?>(null)
    var exportStatus by mutableStateOf<String?>(null)
    var receivedItems by mutableStateOf<List<TransferItem>>(emptyList())
    var pendingExport by mutableStateOf<TransferItem?>(null)
}

@Composable
internal fun CrocSendScreen(
    controller: CrocTransferController,
    state: CrocTransferUiState,
    passwordVault: TransferPasswordVault,
    logStore: TransferLogStore,
) {
    val context = LocalContext.current
    var showSendPassword by remember { mutableStateOf(false) }
    LaunchedEffect(passwordVault) { state.sendPassword = passwordVault.loadSendPassword() }
    val selectDocuments = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            state.sendError = null
            state.sendStatus = context.getString(R.string.transfer_copying_files, uris.size)
            state.stagingSend = true
            controller.stageSelectedDocuments(uris) { result ->
                state.stagingSend = false
                result.onSuccess { items ->
                    state.selectedSendItems = state.selectedSendItems + items
                    state.sendStatus = context.getString(R.string.transfer_files_ready, state.selectedSendItems.size)
                }.onFailure { error ->
                    state.sendStatus = null
                    state.sendError = readableError(context.getString(R.string.transfer_stage_failed), error, state.sendPassword)
                }
            }
        }
    }
    val selectFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            state.sendError = null
            state.sendStatus = context.getString(R.string.transfer_staging_folder)
            state.stagingSend = true
            controller.stageSelectedFolder(uri) { result ->
                state.stagingSend = false
                result.onSuccess { items ->
                    state.selectedSendItems = state.selectedSendItems + items
                    state.sendStatus = context.getString(R.string.transfer_files_ready, state.selectedSendItems.size)
                }.onFailure { error ->
                    state.sendStatus = null
                    state.sendError = readableError(context.getString(R.string.transfer_stage_failed), error, state.sendPassword)
                }
            }
        }
    }
    val allFilesAccessLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        state.manualAccessGranted = Environment.isExternalStorageManager()
    }
    LaunchedEffect(Unit) {
        state.manualAccessGranted = Environment.isExternalStorageManager()
    }

    fun stageManualPaths() {
        state.sendError = null
        state.sendStatus = context.getString(R.string.transfer_manual_staging)
        state.stagingSend = true
        controller.stageManualPaths(state.manualPaths) { result ->
            state.stagingSend = false
            result.onSuccess { items ->
                state.selectedSendItems = state.selectedSendItems + items
                state.manualPaths = ""
                state.sendStatus = context.getString(R.string.transfer_files_ready, state.selectedSendItems.size)
            }.onFailure { error ->
                state.sendStatus = null
                state.sendError = readableError(context.getString(R.string.transfer_stage_failed), error, state.sendPassword)
            }
        }
    }

    fun startSendDiscovery() {
        state.sendError = null
        state.sendPeers = emptyList()
        state.sendScanSummary = ""
        state.sendDiscoveryStatus = context.getString(R.string.transfer_discovery_scanning)
        state.sendDiscoveryBusy = true
        state.sendDiscoveryOperation = controller.discoverLanPeers("recv") { result ->
            state.sendDiscoveryBusy = false
            state.sendDiscoveryOperation = null
            result.onSuccess { peers ->
                state.sendPeers = peers.peers
                state.sendScanSummary = peers.scanSummary
                state.sendDiscoveryStatus = context.getString(R.string.transfer_discovery_results, peers.peers.size)
            }.onFailure { error ->
                state.sendDiscoveryStatus = null
                state.sendError = readableError(context.getString(R.string.transfer_discovery_failed), error, state.sendPassword)
            }
        }
    }

    val openAllFilesSettings = {
        val appSettings = Intent(
            AndroidSettings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            AndroidUri.parse("package:${context.packageName}"),
        )
        try {
            allFilesAccessLauncher.launch(appSettings)
        } catch (_: Exception) {
            val generalSettings = Intent(AndroidSettings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            runCatching { allFilesAccessLauncher.launch(generalSettings) }
                .onFailure { state.manualAccessError = context.getString(R.string.transfer_manual_access_settings_failed) }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(R.string.transfer_send_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.transfer_send_description), style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(
            enabled = !state.busy && !state.stagingSend && !state.exporting,
            onClick = { selectDocuments.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.AttachFile, contentDescription = null)
            Text(stringResource(R.string.transfer_add_files), modifier = Modifier.padding(start = 8.dp))
        }
        OutlinedButton(
            enabled = !state.busy && !state.stagingSend && !state.exporting,
            onClick = { selectFolder.launch(null) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.transfer_add_folder))
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.transfer_selected_files, state.selectedSendItems.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val totalBytes = state.selectedSendItems.fold(0L) { total, item ->
                            val size = item.file.length()
                            if (Long.MAX_VALUE - total < size) Long.MAX_VALUE else total + size
                        }
                        Text(
                            stringResource(R.string.transfer_selection_total_size, Formatter.formatShortFileSize(context, totalBytes)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    TextButton(
                        enabled = state.selectedSendItems.isNotEmpty() && !state.busy && !state.stagingSend,
                        onClick = {
                            val removed = state.selectedSendItems
                            state.selectedSendItems = emptyList()
                            controller.discard(removed)
                        },
                    ) { Text(stringResource(R.string.transfer_clear_selection)) }
                }
                if (state.selectedSendItems.isEmpty()) {
                    Text(stringResource(R.string.transfer_selection_empty), style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    ) {
                        items(state.selectedSendItems, key = { it.file.absolutePath }) { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        item.displayName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        Formatter.formatShortFileSize(context, item.file.length()),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                IconButton(
                                    enabled = !state.busy && !state.stagingSend,
                                    onClick = {
                                        state.selectedSendItems = state.selectedSendItems.filterNot { it.file.absolutePath == item.file.absolutePath }
                                        controller.discardOne(item)
                                    },
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.transfer_remove_selected_file),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Text(
            stringResource(R.string.transfer_folder_flatten_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(stringResource(R.string.transfer_manual_paths_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.transfer_manual_paths_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = state.manualPaths,
            onValueChange = { state.manualPaths = it; state.sendError = null },
            label = { Text(stringResource(R.string.transfer_manual_paths_label)) },
            minLines = 2,
            maxLines = 5,
            enabled = !state.busy && !state.stagingSend,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            enabled = !state.busy && !state.stagingSend && !state.exporting && state.manualPaths.isNotBlank(),
            onClick = { stageManualPaths() },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.transfer_stage_manual_paths))
        }
        Text(stringResource(R.string.transfer_manual_access_explanation), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!state.manualAccessGranted) {
            OutlinedButton(
                enabled = !state.busy && !state.stagingSend,
                onClick = { openAllFilesSettings() },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.transfer_manual_access_action))
            }
        } else {
            Text(stringResource(R.string.transfer_manual_access_enabled), color = MaterialTheme.colorScheme.primary)
        }
        state.manualAccessError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Text(stringResource(R.string.transfer_local_devices_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.transfer_find_exchange_receivers_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(
            enabled = !state.busy && !state.sendDiscoveryBusy,
            onClick = { startSendDiscovery() },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (state.sendDiscoveryBusy) R.string.transfer_discovery_scanning_button else R.string.transfer_find_devices))
        }
        if (state.sendDiscoveryBusy) {
            OutlinedButton(
                onClick = {
                    state.sendDiscoveryOperation?.cancel()
                    state.sendDiscoveryOperation = null
                    state.sendDiscoveryBusy = false
                    state.sendDiscoveryStatus = context.getString(R.string.transfer_discovery_cancelled)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.transfer_discovery_cancel)) }
        }
        state.sendDiscoveryStatus?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        if (state.sendScanSummary.isNotBlank()) {
            Text(stringResource(R.string.transfer_discovery_scan_scope, state.sendScanSummary), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.transfer_discovery_routing_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.sendPeers.take(MAX_VISIBLE_PEERS).forEach { peer ->
            OutlinedButton(
                enabled = !state.busy,
                onClick = { state.sendLanPeer = peer; state.sendManualRelayAddress = null },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(peerLabel(peer, state.sendLanPeer == peer))
            }
        }
        state.sendLanPeer?.let { peer ->
            Text(stringResource(R.string.transfer_local_target_selected, peer.address, peer.port), color = MaterialTheme.colorScheme.primary)
            OutlinedButton(enabled = !state.busy, onClick = { state.sendLanPeer = null; state.sendManualRelayAddress = null }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.transfer_use_public_relays))
            }
        }
        OutlinedTextField(
            value = state.sendManualRelayInput,
            onValueChange = { state.sendManualRelayInput = it; state.sendManualRelayAddress = null; state.sendError = null },
            label = { Text(stringResource(R.string.transfer_manual_lan_address)) },
            placeholder = { Text(stringResource(R.string.transfer_manual_lan_address_example)) },
            singleLine = true,
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            enabled = !state.busy,
            onClick = {
                runCatching { parseManualRelayAddress(state.sendManualRelayInput) }
                    .onSuccess { address ->
                        state.sendManualRelayAddress = address
                        state.sendLanPeer = null
                        state.sendError = null
                    }
                    .onFailure { state.sendError = it.message }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.transfer_use_manual_lan_address)) }
        state.sendManualRelayAddress?.let { Text(stringResource(R.string.transfer_manual_lan_selected, it), color = MaterialTheme.colorScheme.primary) }
        OutlinedTextField(
            value = state.sendText,
            onValueChange = { state.sendText = it },
            label = { Text(stringResource(R.string.transfer_optional_text)) },
            minLines = 2,
            maxLines = 5,
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.sendPassword,
            onValueChange = {
                state.sendPassword = it
                state.sendPasswordSaveError = !passwordVault.saveSendPassword(it)
                state.sendError = null
            },
            label = { Text(stringResource(R.string.transfer_password)) },
            singleLine = true,
            visualTransformation = if (showSendPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                val description = stringResource(if (showSendPassword) R.string.password_hide else R.string.password_show)
                IconButton(onClick = { showSendPassword = !showSendPassword }) {
                    Icon(
                        imageVector = if (showSendPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = description,
                    )
                }
            },
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.sendPasswordSaveError) Text(stringResource(R.string.transfer_password_storage_failed), color = MaterialTheme.colorScheme.error)
        Button(
            enabled = !state.busy && !state.stagingSend && !state.exporting &&
                (state.selectedSendItems.isNotEmpty() || state.sendText.isNotBlank()) && state.sendPassword.isNotBlank(),
            onClick = {
                val items = state.selectedSendItems
                val text = state.sendText
                if (items.isEmpty() && text.isBlank()) return@Button
                if (state.sendPassword.codePointCount(0, state.sendPassword.length) < MIN_CROC_PASSWORD_LENGTH) {
                    state.sendError = context.getString(R.string.transfer_password_too_short)
                    return@Button
                }
                state.sendError = null
                state.sendStatus = context.getString(R.string.transfer_connecting)
                logStore.record("send", "Transfer started: ${items.size} file(s); text=${text.isNotBlank()}", state.sendPassword)
                state.sendLogText = logStore.currentSession("send")
                state.busy = true
                controller.send(
                    items = items,
                    password = state.sendPassword,
                    text = text,
                    relayAddress = state.sendManualRelayAddress ?: state.sendLanPeer?.relayAddress().orEmpty(),
                    onStatus = { status ->
                        if (state.busy) {
                            state.sendStatus = displayStatus(context, status)
                            logStore.record("send", status, state.sendPassword)
                            state.sendLogText = logStore.currentSession("send")
                        }
                    },
                    onComplete = { result ->
                        state.busy = false
                        result.onSuccess {
                            val textSuffix = context.getString(
                                if (text.isNotBlank()) R.string.transfer_text_included else R.string.transfer_text_not_included,
                            )
                            state.sendStatus = context.getString(R.string.transfer_send_complete, items.size, textSuffix)
                            logStore.record("send", "Completed successfully: ${items.size} file(s), text=${text.isNotBlank()}", state.sendPassword)
                            state.sendLogText = logStore.currentSession("send")
                            state.selectedSendItems = emptyList()
                        }.onFailure { error ->
                            val message = readableError(context.getString(R.string.transfer_send_failed), error, state.sendPassword)
                            state.sendStatus = context.getString(R.string.transfer_failed_status)
                            state.sendError = message
                            logStore.record("send", message, state.sendPassword)
                            state.sendLogText = logStore.currentSession("send")
                        }
                    },
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (state.busy) R.string.transfer_sending else R.string.transfer_send_action))
        }
        state.sendStatus?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        state.sendError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TransferLogPanel(
            title = stringResource(R.string.transfer_current_session_log),
            logText = state.sendLogText,
            emptyText = stringResource(R.string.transfer_log_empty),
            fileName = "crocaun-send-session.log",
        )
        Spacer(Modifier.height(2.dp))
        Text(stringResource(R.string.transfer_keep_open), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun CrocReceiveScreen(
    controller: CrocTransferController,
    state: CrocTransferUiState,
    passwordVault: TransferPasswordVault,
    logStore: TransferLogStore,
) {
    val context = LocalContext.current
    var showReceivePassword by remember { mutableStateOf(false) }
    val exportDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val item = state.pendingExport
        state.pendingExport = null
        if (uri != null && item != null) {
            state.exporting = true
            state.exportStatus = null
            controller.exportToDocument(item, uri) { result ->
                state.exporting = false
                result.onSuccess {
                    state.receivedItems = state.receivedItems.filterNot { it.file.absolutePath == item.file.absolutePath }
                    state.exportStatus = context.getString(R.string.transfer_export_complete, item.displayName)
                }.onFailure { error ->
                    state.exportStatus = readableError(context.getString(R.string.transfer_export_failed), error, state.receivePassword)
                }
            }
        }
    }

    val receivePreferences = remember(context) { context.getSharedPreferences("crocaun-receive", android.content.Context.MODE_PRIVATE) }
    LaunchedEffect(passwordVault) { state.receivePassword = passwordVault.loadReceivePassword() }
    LaunchedEffect(receivePreferences) {
        state.receiveTreeUri = receivePreferences.getString("tree-uri", null)
        state.receiveDirectoryPath = receivePreferences.getString("directory-path", "").orEmpty()
        state.unpackReceivedZips = receivePreferences.getBoolean("unpack-zips", false)
    }
    val chooseReceiveFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val permission = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            if (permission.isSuccess) {
                state.receiveTreeUri = uri.toString()
                state.receiveDirectoryPath = ""
                state.receiveError = null
                receivePreferences.edit().putString("tree-uri", uri.toString()).remove("directory-path").apply()
            } else {
                state.receiveTreeUri = null
                receivePreferences.edit().remove("tree-uri").apply()
                state.receiveError = readableError(
                    context.getString(R.string.transfer_saf_permission_failed),
                    permission.exceptionOrNull() ?: IllegalStateException("No persistable folder permission was returned."),
                    state.receivePassword,
                )
            }
        }
    }

    fun startReceiveDiscovery() {
        state.receiveError = null
        state.receivePeers = emptyList()
        state.receiveScanSummary = ""
        state.receiveDiscoveryStatus = context.getString(R.string.transfer_discovery_scanning)
        state.receiveDiscoveryBusy = true
        state.receiveDiscoveryOperation = controller.discoverLanPeers("send") { result ->
            state.receiveDiscoveryBusy = false
            state.receiveDiscoveryOperation = null
            result.onSuccess { peers ->
                state.receivePeers = peers.peers
                state.receiveScanSummary = peers.scanSummary
                state.receiveDiscoveryStatus = context.getString(R.string.transfer_discovery_results, peers.peers.size)
            }.onFailure { error ->
                state.receiveDiscoveryStatus = null
                state.receiveError = readableError(context.getString(R.string.transfer_discovery_failed), error, state.receivePassword)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.transfer_receive_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.transfer_receive_description), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.transfer_receive_folder_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        OutlinedButton(
            enabled = !state.busy && !state.exporting,
            onClick = { chooseReceiveFolder.launch(null) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.transfer_choose_receive_folder)) }
        state.receiveTreeUri?.let { Text(stringResource(R.string.transfer_receive_saf_selected), color = MaterialTheme.colorScheme.primary) }
        OutlinedTextField(
            value = state.receiveDirectoryPath,
            onValueChange = { path ->
                state.receiveDirectoryPath = path
                if (path.isNotBlank()) {
                    state.receiveTreeUri = null
                    receivePreferences.edit().remove("tree-uri").putString("directory-path", path).apply()
                } else {
                    receivePreferences.edit().remove("directory-path").apply()
                }
            },
            label = { Text(stringResource(R.string.transfer_receive_path_label)) },
            singleLine = true,
            enabled = !state.busy && !state.exporting,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(stringResource(R.string.transfer_receive_path_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Checkbox(
                checked = state.unpackReceivedZips,
                onCheckedChange = { enabled ->
                    state.unpackReceivedZips = enabled
                    receivePreferences.edit().putBoolean("unpack-zips", enabled).apply()
                },
                enabled = !state.busy,
            )
            Text(stringResource(R.string.transfer_unpack_zip_option))
        }
        Text(stringResource(R.string.transfer_local_devices_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.transfer_find_waiting_senders_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(
            enabled = !state.busy && !state.receiveDiscoveryBusy,
            onClick = { startReceiveDiscovery() },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (state.receiveDiscoveryBusy) R.string.transfer_discovery_scanning_button else R.string.transfer_find_devices))
        }
        if (state.receiveDiscoveryBusy) {
            OutlinedButton(
                onClick = {
                    state.receiveDiscoveryOperation?.cancel()
                    state.receiveDiscoveryOperation = null
                    state.receiveDiscoveryBusy = false
                    state.receiveDiscoveryStatus = context.getString(R.string.transfer_discovery_cancelled)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.transfer_discovery_cancel)) }
        }
        state.receiveDiscoveryStatus?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        if (state.receiveScanSummary.isNotBlank()) {
            Text(stringResource(R.string.transfer_discovery_scan_scope, state.receiveScanSummary), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.transfer_discovery_routing_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.receivePeers.take(MAX_VISIBLE_PEERS).forEach { peer ->
            OutlinedButton(
                enabled = !state.busy,
                onClick = { state.receiveLanPeer = peer; state.receiveManualRelayAddress = null },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(peerLabel(peer, state.receiveLanPeer == peer)) }
        }
        state.receiveLanPeer?.let { peer ->
            Text(stringResource(R.string.transfer_local_target_selected, peer.address, peer.port), color = MaterialTheme.colorScheme.primary)
            OutlinedButton(enabled = !state.busy, onClick = { state.receiveLanPeer = null; state.receiveManualRelayAddress = null }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.transfer_use_public_relays))
            }
        }
        OutlinedTextField(
            value = state.receiveManualRelayInput,
            onValueChange = { state.receiveManualRelayInput = it; state.receiveManualRelayAddress = null; state.receiveError = null },
            label = { Text(stringResource(R.string.transfer_manual_lan_address)) },
            placeholder = { Text(stringResource(R.string.transfer_manual_lan_address_example)) },
            singleLine = true,
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            enabled = !state.busy,
            onClick = {
                runCatching { parseManualRelayAddress(state.receiveManualRelayInput) }
                    .onSuccess { address ->
                        state.receiveManualRelayAddress = address
                        state.receiveLanPeer = null
                        state.receiveError = null
                    }
                    .onFailure { state.receiveError = it.message }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.transfer_use_manual_lan_address)) }
        state.receiveManualRelayAddress?.let { Text(stringResource(R.string.transfer_manual_lan_selected, it), color = MaterialTheme.colorScheme.primary) }
        OutlinedTextField(
            value = state.receivePassword,
            onValueChange = {
                state.receivePassword = it
                state.receivePasswordSaveError = !passwordVault.saveReceivePassword(it)
                state.receiveError = null
            },
            label = { Text(stringResource(R.string.transfer_password)) },
            singleLine = true,
            visualTransformation = if (showReceivePassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                val description = stringResource(if (showReceivePassword) R.string.password_hide else R.string.password_show)
                IconButton(onClick = { showReceivePassword = !showReceivePassword }) {
                    Icon(
                        imageVector = if (showReceivePassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = description,
                    )
                }
            },
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.receivePasswordSaveError) Text(stringResource(R.string.transfer_password_storage_failed), color = MaterialTheme.colorScheme.error)
        Button(
            enabled = !state.busy && !state.stagingSend && !state.exporting && state.receivePassword.isNotBlank(),
            onClick = {
                if (state.receivePassword.codePointCount(0, state.receivePassword.length) < MIN_CROC_PASSWORD_LENGTH) {
                    state.receiveError = context.getString(R.string.transfer_password_too_short)
                    return@Button
                }
                state.receiveError = null
                state.receiveStatus = context.getString(R.string.transfer_connecting)
                state.receivedText = null
                logStore.record("receive", "Receive started", state.receivePassword)
                state.receiveLogText = logStore.currentSession("receive")
                state.busy = true
                controller.receive(
                    password = state.receivePassword,
                    relayAddress = state.receiveManualRelayAddress ?: state.receiveLanPeer?.relayAddress().orEmpty(),
                    unpackZipArchives = state.unpackReceivedZips,
                    onStatus = { status ->
                        if (state.busy) {
                            state.receiveStatus = displayStatus(context, status)
                            logStore.record("receive", status, state.receivePassword)
                            state.receiveLogText = logStore.currentSession("receive")
                        }
                    },
                    onComplete = { result ->
                        state.busy = false
                        result.onSuccess { batch ->
                            state.receivedText = batch.text
                            logStore.record(
                                "receive",
                                "Croc transfer completed: ${batch.items.size} file(s), text=${!batch.text.isNullOrBlank()}",
                                state.receivePassword,
                            )
                            batch.items.forEach { item ->
                                logStore.record("receive", "Received ${item.relativePath} (${item.file.length()} bytes)", state.receivePassword)
                            }
                            batch.text?.takeIf(String::isNotBlank)?.let { text ->
                                logStore.record("receive", "Received text payload (${text.length} characters)", state.receivePassword)
                            }
                            val warnings = batch.warnings.joinToString("\n").takeIf(String::isNotBlank)
                            val treeUri = state.receiveTreeUri?.let { AndroidUri.parse(it) }
                            val manualPath = state.receiveDirectoryPath.trim()
                            if (treeUri != null || manualPath.isNotBlank()) {
                                state.exporting = true
                                controller.saveReceivedItems(batch.items, treeUri, manualPath) { saveResult ->
                                    state.exporting = false
                                    state.receivedItems = state.receivedItems + saveResult.remainingItems
                                    state.receiveStatus = context.getString(
                                        if (!batch.text.isNullOrBlank()) R.string.transfer_auto_save_complete_with_text
                                        else R.string.transfer_auto_save_complete,
                                        saveResult.savedCount,
                                        saveResult.remainingItems.size,
                                    )
                                    val saveError = saveResult.error?.message?.takeIf(String::isNotBlank)
                                    state.receiveError = listOfNotNull(warnings, saveError).joinToString("\n").takeIf(String::isNotBlank)
                                    logStore.record(
                                        "receive",
                                        "Auto-save finished: ${saveResult.savedCount} saved, ${saveResult.remainingItems.size} left in private staging; text=${!batch.text.isNullOrBlank()}${saveError?.let { "; error: $it" }.orEmpty()}",
                                        state.receivePassword,
                                    )
                                    state.receiveLogText = logStore.currentSession("receive")
                                }
                            } else {
                                state.receivedItems = state.receivedItems + batch.items
                                val textSuffix = context.getString(
                                    if (!batch.text.isNullOrBlank()) R.string.transfer_text_included else R.string.transfer_text_not_included,
                                )
                                state.receiveStatus = context.getString(R.string.transfer_receive_complete, batch.items.size, textSuffix)
                                state.receiveError = warnings
                            }
                            state.receiveLogText = logStore.currentSession("receive")
                        }.onFailure { error ->
                            val message = readableError(context.getString(R.string.transfer_receive_failed), error, state.receivePassword)
                            state.receiveStatus = context.getString(R.string.transfer_failed_status)
                            state.receiveError = message
                            logStore.record("receive", message, state.receivePassword)
                            state.receiveLogText = logStore.currentSession("receive")
                        }
                    },
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (state.busy) R.string.transfer_receiving else R.string.transfer_receive_action))
        }
        state.receiveStatus?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        state.receiveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TransferLogPanel(
            title = stringResource(R.string.transfer_current_session_log),
            logText = state.receiveLogText,
            emptyText = stringResource(R.string.transfer_log_empty),
            fileName = "crocaun-receive-session.log",
        )
        state.receivedText?.let { text ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.transfer_received_text), fontWeight = FontWeight.SemiBold)
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                    val clipboard = LocalClipboardManager.current
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(text)) }) {
                        Text(stringResource(R.string.transfer_copy_text))
                    }
                }
            }
        }
        state.exportStatus?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        if (state.receivedItems.isNotEmpty()) {
            Text(stringResource(R.string.transfer_received_files), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.receivedItems.take(MAX_VISIBLE_RECEIVED_FILES).forEach { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.displayName, fontWeight = FontWeight.Medium)
                                if (item.relativePath != item.displayName) {
                                    Text(item.relativePath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            OutlinedButton(
                                enabled = !state.busy && !state.exporting,
                                onClick = {
                                    state.pendingExport = item
                                    exportDocument.launch(windowsCompatibleFileName(item.displayName))
                                },
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null)
                                Text(stringResource(R.string.transfer_export), modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }
                val hiddenCount = state.receivedItems.size - MAX_VISIBLE_RECEIVED_FILES
                if (hiddenCount > 0) Text(stringResource(R.string.transfer_more_files, hiddenCount), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (state.exporting) Text(stringResource(R.string.transfer_exporting), color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(2.dp))
        Text(stringResource(R.string.transfer_keep_open), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun CrocSettingsScreen(controller: CrocTransferController, state: CrocTransferUiState) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.transfer_relay_check_description), style = MaterialTheme.typography.bodyMedium)
        Button(
            enabled = !state.relayCheckBusy,
            onClick = {
                state.relayCheckBusy = true
                state.relayCheckError = null
                state.relayChecks = emptyList()
                controller.checkRelayServers { result ->
                    state.relayCheckBusy = false
                    result.onSuccess { checks -> state.relayChecks = checks }
                        .onFailure { error -> state.relayCheckError = readableError(context.getString(R.string.transfer_relay_check_failed), error, "") }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (state.relayCheckBusy) R.string.transfer_relay_check_running else R.string.transfer_relay_check_action))
        }
        state.relayCheckError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        state.relayChecks.forEach { check ->
            val result = if (check.available) {
                context.getString(R.string.transfer_relay_available, check.rttMillis ?: 0L)
            } else {
                context.getString(R.string.transfer_relay_unavailable, check.error.orEmpty())
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(check.address, fontWeight = FontWeight.SemiBold)
                    Text(result, color = if (check.available) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.transfer_proxy_status_title), fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.transfer_proxy_status_help), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun LanPeer.relayAddress(): String = "$address:$port"

private fun peerLabel(peer: LanPeer, selected: Boolean): String {
    val selection = if (selected) "✓ " else ""
    val role = if (peer.role == "recv") " — ${peer.address}:${peer.port}" else " — ${peer.address}:${peer.port}"
    return "$selection${peer.name}$role"
}

private fun displayStatus(context: android.content.Context, status: String): String {
    return if (status.startsWith("connecting", ignoreCase = true)) {
        context.getString(R.string.transfer_connecting)
    } else {
        status
    }
}

private fun readableError(prefix: String, error: Throwable, password: String): String {
    val message = error.message.orEmpty()
    val redacted = if (password.isEmpty()) message else message.replace(password, "••••")
    val detail = redacted.ifBlank { error.javaClass.simpleName }
    return "$prefix: $detail"
}

@Composable
internal fun TransferLogPanel(title: String, logText: String, emptyText: String, fileName: String) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val saveLog = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output -> output.write(logText.toByteArray(Charsets.UTF_8)) }
                    ?: error("Could not open the selected log destination.")
            }
        }
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = logText.isNotBlank(),
                    onClick = { clipboard.setText(AnnotatedString(logText)) },
                ) { Text(stringResource(R.string.transfer_copy_log)) }
                OutlinedButton(
                    enabled = logText.isNotBlank(),
                    onClick = { saveLog.launch(fileName) },
                ) { Text(stringResource(R.string.transfer_save_log)) }
            }
            Text(
                logText.ifBlank { emptyText },
                modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodySmall,
                color = if (logText.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun TransferHistoryLogScreen(logStore: TransferLogStore, onBack: () -> Unit) {
    var revision by remember { mutableStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    val content = remember(revision) { logStore.cumulativeHistory() }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack) { Text(stringResource(R.string.transfer_logs_back)) }
            Text(stringResource(R.string.transfer_cumulative_logs), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (content.isNotBlank()) {
            TransferLogPanel(
                title = stringResource(R.string.transfer_cumulative_logs),
                logText = content,
                emptyText = stringResource(R.string.transfer_log_empty),
                fileName = "crocaun-transfer-history.log",
            )
            OutlinedButton(onClick = { confirmClear = true }) { Text(stringResource(R.string.transfer_clear_logs)) }
        } else {
            Text(stringResource(R.string.transfer_log_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.transfer_clear_logs)) },
            text = { Text(stringResource(R.string.transfer_clear_logs_confirmation)) },
            confirmButton = {
                TextButton(onClick = {
                    logStore.clearCumulativeHistory()
                    revision++
                    confirmClear = false
                }) { Text(stringResource(R.string.transfer_clear_logs)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.transfer_cancel)) } },
        )
    }
}

private const val MAX_VISIBLE_SELECTED_FILES = 5
private const val MAX_VISIBLE_PEERS = 5
private const val MAX_VISIBLE_RECEIVED_FILES = 100
private const val MIN_CROC_PASSWORD_LENGTH = 3
