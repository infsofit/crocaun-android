package com.infsofit.crocaun.transferui

import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferLogStoreTest {
    @Test
    fun `current session starts empty while cumulative log survives a new store instance`() {
        val root = createTempDirectory(prefix = "crocaun-transfer-logs-").toFile()
        try {
            val first = TransferLogStore(root)
            first.record("send", "started")
            first.record("receive", "connected")
            assertTrue(first.currentSession("send").contains("started"))

            val nextLaunch = TransferLogStore(root)
            assertTrue(nextLaunch.currentSession().isEmpty())
            assertTrue(nextLaunch.cumulativeHistory().contains("started"))
            assertTrue(nextLaunch.cumulativeHistory().contains("connected"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `redacts secrets and avoids consecutive duplicate status lines`() {
        val root = createTempDirectory(prefix = "crocaun-transfer-logs-").toFile()
        try {
            val store = TransferLogStore(root)
            store.record("receive", "connecting with room-secret", "room-secret")
            store.record("receive", "connecting with room-secret", "room-secret")

            val log = store.currentSession("receive")
            assertTrue(log.contains("••••"))
            assertFalse(log.contains("room-secret"))
            assertTrue(log.lineSequence().count() == 1)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `clear removes cumulative log but keeps current launch log`() {
        val root = createTempDirectory(prefix = "crocaun-transfer-logs-").toFile()
        try {
            val store = TransferLogStore(root)
            store.record("send", "sent one file")
            store.clearCumulativeHistory()

            assertTrue(store.cumulativeHistory().isEmpty())
            assertTrue(store.currentSession("send").contains("sent one file"))
        } finally {
            root.deleteRecursively()
        }
    }
}
