package com.oryn.terminal.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.plugins.KlyroPackageInstallReceipt
import com.oryn.terminal.plugins.KlyroPackageNextStep

@Composable
internal fun KlyroPackageInstalledDialog(receipt: KlyroPackageInstallReceipt, onClose: () -> Unit) {
    val colors = LocalKlyroColors.current
    val context = LocalContext.current
    var copyResult by remember(receipt) { mutableStateOf<Boolean?>(null) }
    val step = receipt.nextStep
    AlertDialog(
        onDismissRequest = onClose,
        modifier = Modifier.testTag("klyro_package_installed"),
        containerColor = colors.sheet,
        shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
        titleContentColor = colors.foreground,
        title = { Text(
            stringResource(R.string.plugin_package_installed_title),
            modifier = Modifier.semantics { heading() }
        ) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
            ) {
                Text(stringResource(R.string.plugin_package_installed_version, receipt.name, receipt.version),
                    style = MaterialTheme.typography.bodyMedium, color = colors.foreground)
                if (step != null) {
                    Text(stringResource(when (step.action) {
                        KlyroPackageNextStep.Action.LAUNCH -> R.string.plugin_package_command_launch
                        KlyroPackageNextStep.Action.CHECK -> R.string.plugin_package_command_check
                        KlyroPackageNextStep.Action.HELP -> R.string.plugin_package_command_help
                    }), style = MaterialTheme.typography.labelLarge, color = colors.muted)
                    Surface(
                        modifier = Modifier.fillMaxWidth().testTag("klyro_package_command_block"),
                        color = colors.tile,
                        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
                        border = BorderStroke(1.dp, colors.foreground.copy(alpha = .14f)),
                    ) {
                        Column(Modifier.padding(
                            start = KlyroUiMetrics.spaceMd, end = KlyroUiMetrics.spaceXs,
                            bottom = KlyroUiMetrics.spaceMd
                        )) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.plugin_package_command_shell),
                                    style = MaterialTheme.typography.labelLarge, color = colors.muted)
                                IconButton(
                                    onClick = {
                                        copyResult = runCatching {
                                            val clipboard = checkNotNull(context.getSystemService(ClipboardManager::class.java))
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Klyro", step.command))
                                        }.isSuccess
                                    },
                                    modifier = Modifier.size(KlyroUiMetrics.minTouch)
                                        .testTag("klyro_package_copy_command"),
                                ) {
                                    Icon(
                                        painter = painterResource(if (copyResult == true) R.drawable.hugeicons_tick_01
                                            else R.drawable.hugeicons_copy_01),
                                        contentDescription = stringResource(R.string.plugin_package_command_copy),
                                        tint = colors.foreground,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Text(
                                step.command, modifier = Modifier.padding(end = KlyroUiMetrics.spaceSm),
                                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                                fontFamily = FontFamily.Monospace, color = colors.foreground,
                            )
                        }
                    }
                    copyResult?.let {
                        Text(stringResource(if (it) R.string.plugin_package_command_copied else R.string.plugin_package_command_copy_error),
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onClose,
                modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch).testTag("klyro_package_close"),
            ) {
                Text(stringResource(R.string.terminal_theme_close), color = colors.foreground)
            }
        },
    )
}
