package com.oryn.terminal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotEquals
import org.junit.Test

class KlyroSessionRecoveryTest {
    @Test fun reportsLostPtysOnlyAfterProcessDeath() {
        assertTrue(KlyroSessionRecovery.shouldNotify(true, 0))
        assertFalse(KlyroSessionRecovery.shouldNotify(true, 1))
        assertFalse(KlyroSessionRecovery.shouldNotify(true, 8))
        assertFalse(KlyroSessionRecovery.shouldNotify(false, 0))
    }

    @Test fun processDeathMessageDoesNotClaimTerminalOutputWasSaved() {
        assertTrue(KlyroSessionRecovery.PROCESS_DEATH_MESSAGE.contains("not restored"))
        assertTrue(KlyroSessionRecovery.PROCESS_DEATH_MESSAGE.contains("No command is replayed automatically"))
        assertFalse(KlyroSessionRecovery.canResumeWithoutNewProcess(0))
        assertTrue(KlyroSessionRecovery.canResumeWithoutNewProcess(1))
    }
}
