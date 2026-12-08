package com.oryn.terminal

import com.oryn.terminal.session.SessionRecoverySnapshot
import com.oryn.terminal.session.SessionRecoveryStore
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

class SessionRecoveryStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private var now = 123456789L
    private fun store() = SessionRecoveryStore(folder.root) { now }

    @Test fun noSnapshotExistsUntilExplicitSaveAndRecreatedStoreCanReadIt() {
        val first = store()
        assertNull(first.load())
        assertTrue(first.save("general", "General", "progress\nfinished ✓", true))
        assertEquals(SessionRecoverySnapshot("general", "General", now, "progress\nfinished ✓", true), store().load())
    }

    @Test fun expiryAndBackwardClockDoNotExposeOldText() {
        assertTrue(store().save("general", "General", "output", false))
        now += TimeUnit.HOURS.toMillis(24) + 1
        assertNull(store().load())
        assertTrue(folder.root.listFiles()!!.isEmpty())
        assertTrue(store().save("general", "General", "new output", false))
        now--
        assertNull(store().load())
    }

    @Test fun malformedOversizedAndAbandonedWritesNeverAppear() {
        val file = File(folder.root, "terminal-recovery-v1")
        val pending = File(folder.root, "terminal-recovery-v1.pending")
        pending.writeText("interrupted")
        file.writeBytes(ByteArray(100_000))
        assertNull(store().load())
        assertFalse(file.exists())
        assertFalse(pending.exists())
    }

    @Test fun controlAndBidirectionalMarkersAreRemovedBeforeKeepingTheExcerpt() {
        assertEquals("vis\ntext\t", SessionRecoveryStore.plainText("v\u0007is\u202E\ntext\t\uD800"))
        assertTrue(store().save("general", "General", "val\u202Eue", false))
        assertEquals("value", store().load()!!.text)
        assertFalse(store().save("invalid", "General", "bad", false))
        assertFalse(store().save("general", "General", "x".repeat(8193), false))
        assertEquals("value", store().load()!!.text)
    }

    @Test fun staleForgetDoesNotDeleteReplacementAndExplicitForgetRemovesOnlySnapshot() {
        val store = store()
        val arbitrary = File(folder.root, "workspace-file").apply { writeText("unchanged") }
        assertTrue(store.save("general", "General", "first", false))
        val old = store.load()!!
        assertTrue(store.save("general", "General", "newer", false))
        assertFalse(store.forget(old))
        assertEquals("newer", store.load()!!.text)
        assertTrue(store.forget(store.load()!!))
        assertNull(store.load())
        assertEquals("unchanged", arbitrary.readText())
    }

    @Test fun linkedFileIsNotReadOrFollowed() {
        val arbitrary = File(folder.root, "unrelated").apply { writeText("unchanged") }
        Files.createSymbolicLink(File(folder.root, "terminal-recovery-v1").toPath(), arbitrary.toPath())
        assertNull(store().load())
        assertEquals("unchanged", arbitrary.readText())
    }
}
