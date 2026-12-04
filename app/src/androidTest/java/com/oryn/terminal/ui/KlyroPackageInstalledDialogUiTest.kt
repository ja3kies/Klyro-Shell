package com.oryn.terminal.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.oryn.terminal.plugins.KlyroPackageInstallReceipt
import org.junit.Rule
import org.junit.Test

class KlyroPackageInstalledDialogUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun verifiedPackageShowsItsLiteralCommandWithAnExplicitCopyAction() {
        ui.setContent { KlyroPackageInstalledDialog(KlyroPackageInstallReceipt("ripgrep", "ripgrep", "15.1")) {} }
        ui.onNodeWithText("rg --version").assertExists()
        ui.onNodeWithTag("klyro_package_copy_command").assertExists()
    }

    @Test fun packagesWithoutKnownCommandsOfferCloseNotCopy() {
        ui.setContent { KlyroPackageInstalledDialog(KlyroPackageInstallReceipt("libexample", "libexample", "1.0")) {} }
        ui.onNodeWithTag("klyro_package_copy_command").assertDoesNotExist()
        ui.onNodeWithTag("klyro_package_close").performClick()
    }
}
