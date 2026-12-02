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

    @Test fun lossNoticeSurvivesAnotherRecreationUntilAcknowledged() {
        val noticeAfterLoss = KlyroSessionRecovery.restoreNotice(false, true, 0)
        assertTrue(noticeAfterLoss)
        // A second saved instance has no tabs; only the pending notice records the loss.
        assertTrue(KlyroSessionRecovery.restoreNotice(noticeAfterLoss, false, 0))
        assertFalse(KlyroSessionRecovery.restoreNotice(false, false, 0))
    }

    @Test fun normalRotationWithARetainedTabDoesNotRaiseALossNotice() {
        assertFalse(KlyroSessionRecovery.restoreNotice(false, true, 1))
    }

    @Test fun processDeathMessageDoesNotClaimTerminalOutputWasSaved() {
        assertTrue(KlyroSessionRecovery.PROCESS_DEATH_MESSAGE.contains("not restored"))
        assertTrue(KlyroSessionRecovery.PROCESS_DEATH_MESSAGE.contains("No command is replayed automatically"))
        assertFalse(KlyroSessionRecovery.canResumeWithoutNewProcess(0))
        assertTrue(KlyroSessionRecovery.canResumeWithoutNewProcess(1))
    }
}
