package com.oryn.terminal.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.oryn.terminal.plugins.InstallableKind
import com.oryn.terminal.plugins.KlyroCatalogRuntime
import com.oryn.terminal.plugins.KlyroInstallable
import com.oryn.terminal.plugins.KlyroInstallableCatalog
import com.oryn.terminal.plugins.KlyroInstallablePolicy
import com.oryn.terminal.termux.ProotRuntimeInstaller
import com.oryn.terminal.termux.TermuxBootstrapInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val packageOperationLock = Any()

internal data class KlyroWorkspaceReport(val name: String, val total: Int, val finished: Int)

@Composable
internal fun KlyroInstallablePluginsPage(
    report: KlyroWorkspaceReport,
    runtimeChanging: Boolean = false,
    onBack: () -> Unit
) {
    val colors = LocalKlyroColors.current
    val context = LocalContext.current
    val runtime = remember(context) { KlyroCatalogRuntime(context) }
    val scope = rememberCoroutineScope()
    var shortcuts by rememberSaveable { mutableStateOf(false) }
    var installedOnly by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf(InstallableKind.EXTENSION.name) }
    var query by rememberSaveable { mutableStateOf("") }
    var versions by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var runtimeReady by remember { mutableStateOf(false) }
    var packageListVerified by remember { mutableStateOf(false) }
    var extensionEnabled by remember { mutableStateOf(false) }
    var revision by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<KlyroInstallable?>(null) }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var notice by remember { mutableStateOf<String?>(null) }
    var readError by remember { mutableStateOf<String?>(null) }
    var showReport by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(runtime, revision, category) {
        loading = true
        readError = null
        val extension = withContext(Dispatchers.IO) { runCatching(runtime::extensionEnabled) }
        extensionEnabled = extension.getOrDefault(false)
        if (category == InstallableKind.PACKAGE.name) {
            packageListVerified = false
            val (ready, installed) = withContext(Dispatchers.IO) {
                synchronized(packageOperationLock) {
                    val availability = runCatching(runtime::runtimeReady)
                    availability to availability.fold(
                        onSuccess = { if (it) runCatching(runtime::packageVersions) else Result.success(emptyMap()) },
                        onFailure = { Result.failure(it) }
                    )
                }
            }
            runtimeReady = ready.getOrDefault(false)
            versions = installed.getOrDefault(emptyMap())
            packageListVerified = runtimeReady && installed.isSuccess
            if (ready.isFailure || installed.isFailure) {
                readError = "Klyro could not verify the package list. Refresh to try again."
            }
        } else if (extension.isFailure) {
            readError = "Klyro could not verify offline extensions."
        }
        loading = false
    }

    if (shortcuts) {
        KlyroPluginsPage(onBack = { shortcuts = false }, title = "Shortcuts", backLabel = "Plugins")
        return
    }

    BackHandler { if (!busy) onBack() }

    fun state(entry: KlyroInstallable): String? = when (entry.kind) {
        InstallableKind.PACKAGE -> versions[entry.id]?.takeIf { packageListVerified }
        InstallableKind.EXTENSION -> if (extensionEnabled) entry.version else null
    }

    fun apply(entry: KlyroInstallable) {
        val packageWrite = entry.kind == InstallableKind.PACKAGE
        if (packageWrite && (runtimeChanging || TermuxBootstrapInstaller.isBusy() ||
                ProotRuntimeInstaller.isBusy() || !KlyroInstallablePolicy.tryBeginPackageWrite())) {
            selected = null
            notice = "Wait for the current package or runtime operation to finish."
            return
        }
        val enable = !extensionEnabled
        selected = null
        busy = true
        notice = null
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                notice = withContext(Dispatchers.IO + NonCancellable) {
                    when (entry.kind) {
                        InstallableKind.PACKAGE -> {
                            val version = synchronized(packageOperationLock) {
                                runtime.packageVersions()[entry.id] ?: runtime.installPackage(entry.id)
                            }
                            "${entry.name} is installed in Private Termux ($version)."
                        }
                        InstallableKind.EXTENSION -> {
                            runtime.setExtensionEnabled(enable)
                            if (enable) "Workspace report enabled." else "Workspace report disabled."
                        }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                notice = error.message?.take(200) ?: "The operation didn’t complete."
            } finally {
                if (packageWrite) KlyroInstallablePolicy.endPackageWrite()
                revision++
                busy = false
            }
        }
    }

    val entries = KlyroInstallableCatalog.entries.filter {
        it.kind.name == category && (!installedOnly || state(it) != null) &&
            (query.isBlank() || "${it.name} ${it.kind.label} ${it.description}".contains(query.trim(), ignoreCase = true))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("klyro_plugin_catalog")
            .padding(horizontal = KlyroUiMetrics.sheetGutter),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onBack, enabled = !busy) { Text("Back") }
                TextButton(onClick = { shortcuts = true }, enabled = !busy) { Text("Shortcuts") }
            }
            Text("Plugins", style = MaterialTheme.typography.headlineMedium)
            Text("Add offline features to Klyro or install tools in Private Termux.",
                style = MaterialTheme.typography.bodyMedium)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !installedOnly, onClick = { installedOnly = false }, label = { Text("Explore") })
                FilterChip(selected = installedOnly, onClick = { installedOnly = true }, label = { Text("Installed") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InstallableKind.entries.forEach { kind ->
                    FilterChip(selected = category == kind.name, onClick = {
                        category = kind.name
                        query = ""
                    }, label = { Text(kind.label) })
                }
            }
            OutlinedTextField(query, { query = it.take(100) }, Modifier.fillMaxWidth(),
                label = { Text("Find plugins") }, singleLine = true)
        }
        item {
            if (category == InstallableKind.PACKAGE.name && !loading && !runtimeReady && readError == null) {
                Text("Set up the Klyro terminal environment to install packages.")
            }
            readError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (loading || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            notice?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium) }
            if (installedOnly || readError != null) {
                TextButton(onClick = { revision++ }, enabled = !busy && !loading) { Text("Refresh installed") }
            }
        }
        if (entries.isEmpty() && !loading) item {
            Text(if (query.isBlank()) "No installations verified for these scopes." else "No matching plugins.")
        }
        items(entries, key = { "${it.kind}:${it.id}" }) { entry ->
            val installed = state(entry)
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(KlyroUiMetrics.cardCorner),
                color = colors.tile, contentColor = colors.foreground) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(entry.kind.label, style = MaterialTheme.typography.labelMedium)
                    Text(entry.name, style = MaterialTheme.typography.titleMedium)
                    Text(entry.description, style = MaterialTheme.typography.bodyMedium)
                    if (installed != null) Text(
                        if (entry.kind == InstallableKind.EXTENSION) "Enabled · $installed" else "Installed · $installed",
                        style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { selected = entry }, enabled = !busy) { Text("Details") }
                        if (entry.kind == InstallableKind.EXTENSION && extensionEnabled) {
                            TextButton(onClick = { showReport = true }) { Text("Open report") }
                        }
                    }
                }
            }
        }
    }

    selected?.let { entry ->
        val installed = state(entry)
        val canChange = when (entry.kind) {
            InstallableKind.PACKAGE -> runtimeReady && packageListVerified && installed == null && !loading && !runtimeChanging
            InstallableKind.EXTENSION -> !loading && readError == null
        }
        AlertDialog(
            containerColor = colors.sheet,
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
            titleContentColor = colors.foreground,
            textContentColor = colors.foreground,
            onDismissRequest = { selected = null },
            title = { Text(entry.name) },
            text = {
                Column(
                    Modifier.heightIn(max = 330.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(entry.description)
                    Text("Source: ${entry.source}")
                    Text("Version: ${entry.version ?: installed?.takeIf { entry.kind == InstallableKind.PACKAGE } ?: "selected by Termux"}")
                    Text(when (entry.kind) {
                        InstallableKind.PACKAGE -> "Installs in Private Termux. May download dependencies."
                        InstallableKind.EXTENSION -> "Scope: Klyro workspaces. Offline, with no shell or file access."
                    })
                }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Close") } },
            confirmButton = {
                if (canChange) Button(onClick = { apply(entry) }) {
                    Text(when {
                        entry.kind != InstallableKind.EXTENSION -> "Install"
                        extensionEnabled -> "Disable"
                        else -> "Enable"
                    })
                }
            }
        )
    }

    if (showReport && extensionEnabled) {
        AlertDialog(
            containerColor = colors.sheet,
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
            titleContentColor = colors.foreground,
            textContentColor = colors.foreground,
            onDismissRequest = { showReport = false },
            title = { Text("Workspace report") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(report.name, style = MaterialTheme.typography.titleSmall)
                    Text("Sessions in this workspace: ${report.total}")
                    Text("Running shells: ${(report.total - report.finished).coerceAtLeast(0)}")
                    Text("Finished sessions: ${report.finished}")
                }
            },
            confirmButton = { TextButton(onClick = { showReport = false }) { Text("Done") } }
        )
    }
}
