package com.infsofit.crocaun.transferui

import java.io.File
import java.io.RandomAccessFile
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrocTextSidecarTest {
    @Test
    fun `writes Windows-compatible sidecar as UTF-8`() {
        val root = createTempDirectory(prefix = "crocaun-text-send-").toFile()
        try {
            val sidecar = writeCrocTextSidecar(root, "Привет, croc 🐊")
            assertEquals("crocau-text.txt", sidecar.name)
            assertEquals("Привет, croc 🐊", sidecar.readText(Charsets.UTF_8))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `extracts sidecar and removes it from the ordinary received item list`() {
        val root = createTempDirectory(prefix = "crocaun-text-receive-").toFile()
        try {
            val content = "\uFEFFсообщение Windows"
            val sidecar = File(root, "CROCAU-TEXT.TXT").apply { writeText(content, Charsets.UTF_8) }
            val ordinary = File(root, "photo.jpg").apply { writeText("image") }
            val items = mutableListOf(
                TransferItem(sidecar, sidecar.name, sidecar.name, root),
                TransferItem(ordinary, ordinary.name, ordinary.name, root),
            )

            val extraction = extractCrocTextSidecar(items)
            assertEquals("сообщение Windows", extraction?.text)
            assertFalse(extraction?.oversized == true)
            assertEquals(listOf(ordinary.name), items.map { it.displayName })
            assertFalse(sidecar.exists())
            assertTrue(ordinary.exists())
            assertNull(extractCrocTextSidecar(items))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `discards oversized sidecar without consuming it and keeps ordinary files`() {
        val root = createTempDirectory(prefix = "crocaun-text-oversized-").toFile()
        try {
            val sidecar = File(root, CROCAU_TEXT_FILE)
            RandomAccessFile(sidecar, "rw").use { it.setLength(MAX_CROCAU_TEXT_BYTES.toLong() + 1L) }
            val ordinary = File(root, "document.pdf").apply { writeText("keep") }
            val items = mutableListOf(
                TransferItem(sidecar, sidecar.name, sidecar.name, root),
                TransferItem(ordinary, ordinary.name, ordinary.name, root),
            )

            val extraction = extractCrocTextSidecar(items)
            assertTrue(extraction?.oversized == true)
            assertNull(extraction?.text)
            assertEquals(listOf(ordinary.name), items.map { it.displayName })
            assertFalse(sidecar.exists())
            assertTrue(ordinary.exists())
        } finally {
            root.deleteRecursively()
        }
    }
}
