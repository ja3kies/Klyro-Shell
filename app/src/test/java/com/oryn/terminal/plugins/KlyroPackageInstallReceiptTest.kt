package com.oryn.terminal.plugins

import org.junit.Assert.*
import org.junit.Test

class KlyroPackageInstallReceiptTest {
    @Test fun packageNamesAreNotShellCommands() {
        for (id in listOf("openssl-dev", "deepseek", "openrouter", "python; node", "openjdk-17-x")) {
            assertNull(KlyroPackageNextStep.forPackage(id))
        }
        assertEquals("rg --version", KlyroPackageNextStep.forPackage("ripgrep")?.command)
        assertEquals("node", KlyroPackageNextStep.forPackage("nodejs-lts")?.command)
    }

    @Test fun javaCheckTargetsTheInstalledJdkEvenWhenAnotherJavaIsOnPath() {
        val step = requireNotNull(KlyroPackageNextStep.forPackage("openjdk-17"))
        assertEquals(KlyroPackageNextStep.Action.CHECK, step.action)
        assertEquals("\"\$PREFIX/lib/jvm/java-17-openjdk/bin/java\" -version", step.command)
    }

    @Test fun receiptRemainsAfterProgressEndsUntilDismissed() {
        val receipt = KlyroPackageInstallReceipt("python", "Python", "3.13")
        KlyroPackageProgress.begin(receipt.name, refresh = false)
        try {
            assertNull(KlyroPackageProgress.installed.value)
            KlyroPackageProgress.recordInstall(receipt)
            KlyroPackageProgress.finish()
            KlyroPackageProgress.dismissInstall(receipt.copy(version = "3.12"))
            assertEquals(receipt, KlyroPackageProgress.installed.value)
            KlyroPackageProgress.dismissInstall(receipt)
            assertNull(KlyroPackageProgress.installed.value)
        } finally {
            KlyroPackageProgress.dismissInstall(receipt)
            KlyroPackageProgress.finish()
        }
    }
}
