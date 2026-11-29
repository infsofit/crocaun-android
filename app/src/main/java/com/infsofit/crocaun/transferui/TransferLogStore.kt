package com.infsofit.crocaun.transferui

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** User-facing Croc transfer logs. The in-memory session starts empty on each app launch. */
internal class TransferLogStore(filesDirectory: File) {
    private val directory = File(filesDirectory, "croc-transfer-logs").apply { mkdirs() }
    private val currentSessionFile = File(directory, "current-session.log")
    private val cumulativeFile = File(directory, "transfer-history.log")
    private val sessionLines = mutableListOf<String>()
    private val lastMessageByDirection = mutableMapOf<String, String>()

    init {
        currentSessionFile.writeText("", Charsets.UTF_8)
    }

    @Synchronized
    fun record(direction: String, message: String, secret: String = "") {
        val safeDirection = direction.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }.take(12).ifBlank { "TRANSFER" }
        val safeMessage = message
            .replace('\r', ' ')
            .replace('\n', ' ')
            .let { if (secret.isEmpty()) it else it.replace(secret, "••••") }
            .take(MAX_MESSAGE_LENGTH)
        if (lastMessageByDirection[safeDirection] == safeMessage) return
        lastMessageByDirection[safeDirection] = safeMessage
        val line = "[${timestamp()}] [$safeDirection] $safeMessage"
        sessionLines += line
        appendBounded(currentSessionFile, line)
        appendBounded(cumulativeFile, line)
    }

    @Synchronized
    fun currentSession(direction: String? = null): String = sessionLines
        .filter { direction == null || it.contains("[${direction.uppercase(Locale.ROOT)}]") }
        .joinToString("\n")

    @Synchronized
    fun cumulativeHistory(): String = if (cumulativeFile.exists()) cumulativeFile.readText(Charsets.UTF_8) else ""

    @Synchronized
    fun clearCumulativeHistory() {
        cumulativeFile.writeText("", Charsets.UTF_8)
    }

    private fun appendBounded(file: File, line: String) {
        file.parentFile?.mkdirs()
        file.appendText(line + "\n", Charsets.UTF_8)
        if (file.length() <= MAX_LOG_BYTES) return
        val content = file.readText(Charsets.UTF_8)
        val tail = content.takeLast(RETAIN_LOG_BYTES)
        val firstLine = tail.indexOf('\n')
        file.writeText(if (firstLine >= 0) tail.substring(firstLine + 1) else tail, Charsets.UTF_8)
    }

    private fun timestamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

    private companion object {
        const val MAX_MESSAGE_LENGTH = 4_000
        const val MAX_LOG_BYTES = 2 * 1024 * 1024L
        const val RETAIN_LOG_BYTES = 1536 * 1024
    }
}
