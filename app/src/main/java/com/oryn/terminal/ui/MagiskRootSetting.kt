package com.oryn.terminal.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.oryn.terminal.R
import com.oryn.terminal.core.OrynPaths
import com.oryn.terminal.termux.MagiskRuntimeLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Live status for the managed Magisk root bridge: the `su` wrapper that
 * TermuxBootstrapInstaller generates in the private prefix on session start.
 */
@Composable
internal fun MagiskRootStatusSetting() {
    val context = LocalContext.current
    var status by remember { mutableStateOf("Checking Magisk…") }
    var detail by remember { mutableStateOf<String?>(null) }
    var showInfo by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val computed = withContext(Dispatchers.IO) {
            val magiskTmp = runCatching { MagiskRuntimeLocator.findMagiskTmp() }.getOrNull()
            val writer = runCatching {
                OrynPaths(
                    context.filesDir,
                    File(context.applicationInfo.nativeLibraryDir)
                )
            }.getOrNull()
            val bridgeReady = writer != null &&
                File(context.filesDir, "klyro-runtime/magisk-root-launcher.sh").isFile &&
                File(writer.prefix, "libexec/klyro-root/bin/su").let { it.isFile && it.canExecute() }
            when {
                magiskTmp == null ->
                    "Not detected on this device" to
                        "Kopa found no Magisk runtime (its /debug_ramdisk, /sbin, or dynamic /dev tmpfs locations are not visible to the app). " +
                        "Some Magisk forks hide the runtime from app mount namespaces: in the Magisk app, set Settings > Mount namespace mode > Global and exclude Kopa from DenyList/hiding, then reopen a terminal."
                !bridgeReady ->
                    "Magisk found — open a terminal once to finish setup" to
                        "Magisk runtime detected at $magiskTmp. The su bridge files are generated when a terminal session starts."
                else ->
                    "Ready — type su in a terminal" to
                        "Magisk runtime detected at $magiskTmp and the su bridge is installed."
            }
        }
        status = computed.first
        detail = computed.second
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("Magisk root shell") },
            text = {
                Text(
                    (detail ?: "") +
                        "\n\nIn a terminal:\n" +
                        "• su — interactive root shell (red prompt, home ~/.suroot)\n" +
                        "• su -c 'command' — run one root command\n\n" +
                        "Magisk may prompt you to grant Kopa root access. " +
                        "Without Magisk, su explains that root is unavailable instead of failing silently."
                )
            },
            confirmButton = {
                TextButton(onClick = { showInfo = false }) { Text("OK") }
            }
        )
    }

    SettingsRowLink(
        "Magisk root (su)",
        status,
        R.drawable.hugeicons_terminal
    ) { showInfo = true }
}
