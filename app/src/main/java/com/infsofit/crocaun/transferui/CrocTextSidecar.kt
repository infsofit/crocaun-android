package com.infsofit.crocaun.transferui

import java.io.File

internal const val CROCAU_TEXT_FILE = "crocau-text.txt"
internal const val MAX_CROCAU_TEXT_BYTES = 256 * 1024

internal data class CrocTextExtraction(
    val text: String? = null,
    val oversized: Boolean = false,
)

/** Stores text using the sidecar filename reserved by the Windows Crocaun client. */
internal fun writeCrocTextSidecar(directory: File, text: String): File {
    require(text.isNotBlank()) { "Text payload must not be blank." }
    require(directory.isDirectory) { "Croc staging folder does not exist." }
    require(text.length <= MAX_CROCAU_TEXT_BYTES) { "Text payload exceeds the 256 KiB Croc text limit." }
    val payload = text.toByteArray(Charsets.UTF_8)
    require(payload.size <= MAX_CROCAU_TEXT_BYTES) { "Text payload exceeds the 256 KiB Croc text limit." }
    val file = File(directory, CROCAU_TEXT_FILE)
    file.writeBytes(payload)
    return file
}

/** Removes the Windows-compatible sidecar from normal results; oversized text is discarded without buffering it. */
internal fun extractCrocTextSidecar(items: MutableList<TransferItem>): CrocTextExtraction? {
    val sidecar = items.firstOrNull { it.displayName.equals(CROCAU_TEXT_FILE, ignoreCase = true) } ?: return null
    items.remove(sidecar)
    if (sidecar.file.length() > MAX_CROCAU_TEXT_BYTES) {
        sidecar.file.delete()
        return CrocTextExtraction(oversized = true)
    }
    val text = String(sidecar.file.readBytes(), Charsets.UTF_8).removePrefix("\uFEFF")
    sidecar.file.delete()
    return CrocTextExtraction(text = text)
}
