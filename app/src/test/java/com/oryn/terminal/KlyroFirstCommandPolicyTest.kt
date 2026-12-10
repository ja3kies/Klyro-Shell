package com.oryn.terminal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroFirstCommandPolicyTest {
    @Test fun firstCommandIsHarmlessAndNeverAutoSubmitted() {
        assertTrue(KlyroFirstCommandPolicy.safeToInsert(KlyroFirstCommandPolicy.SAFE_STARTER))
        assertFalse(KlyroFirstCommandPolicy.safeToInsert("pwd; rm -rf /"))
        assertFalse(KlyroFirstCommandPolicy.safeToInsert("pwd\n"))
        assertFalse(KlyroFirstCommandPolicy.safeToInsert("pwd\r"))
        assertFalse(KlyroFirstCommandPolicy.safeToInsert("pwd\t"))
    }
}
