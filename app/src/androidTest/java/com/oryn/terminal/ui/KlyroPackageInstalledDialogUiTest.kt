package com.oryn.terminal.ui

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.oryn.terminal.plugins.KlyroPackageInstallReceipt
import org.junit.Rule
import org.junit.Test

class KlyroPackageInstalledDialogUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun verifiedPackageShowsItsLiteralCommandWithAnExplicitCopyAction() {
        ui.setContent { KlyroPackageInstalledDialog(KlyroPackageInstallReceipt("ripgrep", "ripgrep", "15.1")) {} }
        val codeBlock = hasAnyAncestor(hasTestTag("klyro_package_command_block"))
        ui.onNode(hasText("rg --version") and codeBlock, useUnmergedTree = true).assertExists()
        ui.onNode(hasTestTag("klyro_package_copy_command") and codeBlock, useUnmergedTree = true).assertHasClickAction()
        ui.onNodeWithTag("klyro_package_close").assertExists()
    }

    @Test fun packagesWithoutKnownCommandsOfferCloseNotCopy() {
        ui.setContent { KlyroPackageInstalledDialog(KlyroPackageInstallReceipt("libexample", "libexample", "1.0")) {} }
        ui.onNodeWithTag("klyro_package_command_block").assertDoesNotExist()
        ui.onNodeWithTag("klyro_package_copy_command").assertDoesNotExist()
        ui.onNodeWithTag("klyro_package_close").performClick()
    }
}
