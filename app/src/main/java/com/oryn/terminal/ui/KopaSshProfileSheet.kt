package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.oryn.terminal.R
import com.oryn.terminal.core.OrynPaths
import com.oryn.terminal.ssh.KopaSshProfile
import com.oryn.terminal.ssh.KopaSshProfileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val NEW_SSH_PROFILE = ""

@Composable
internal fun KopaSshProfileSheet(
    launching: Boolean,
    onDismiss: () -> Unit,
    onConnect: (KopaSshProfile) -> Unit
) {
    val context = LocalContext.current.applicationContext
    val colors = LocalKlyroColors.current
    val store = remember(context) { KopaSshProfileStore(context) }
    val scope = rememberCoroutineScope()
    var profiles by remember { mutableStateOf<List<KopaSshProfile>?>(null) }
    var availableKeys by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var storeError by remember { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = profiles?.firstOrNull { it.id == selectedId }

    LaunchedEffect(store) {
        profiles = withContext(Dispatchers.IO) { store.read() }
        loading = false
    }

    LaunchedEffect(context, editingId) {
        if (editingId != null) availableKeys = withContext(Dispatchers.IO) {
            runCatching {
                val paths = OrynPaths(context.filesDir, File(context.applicationInfo.nativeLibraryDir))
                KopaSshProfile.privateKeyNames(paths.home.toPath())
            }.getOrDefault(emptyList())
        }
    }

    fun persist(value: KopaSshProfile, onSuccess: () -> Unit, remove: Boolean = false) {
        if (saving || loading || profiles == null) return
        val old = profiles.orEmpty()
        val exists = old.any { it.id == value.id }
        val next = when {
            remove -> old.filterNot { it.id == value.id }
            exists -> old.map { if (it.id == value.id) value else it }
            else -> old + value
        }
        saving = true
        storeError = false
        scope.launch {
            val saved = withContext(Dispatchers.IO) { store.write(next) }
            saving = false
            if (saved) {
                profiles = next
                onSuccess()
            } else storeError = true
        }
    }

    KlyroSheet(onDismissRequest = onDismiss, dismissEnabled = !saving) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = KlyroUiMetrics.sheetGutter)
                .heightIn(max = KlyroUiMetrics.sheetContentMax).verticalScroll(rememberScrollState())
                .padding(bottom = KlyroUiMetrics.spaceLg),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
        ) {
            val editorId = editingId
            KlyroSheetTitle(stringResource(when {
                editorId == NEW_SSH_PROFILE -> R.string.ssh_new_profile
                editorId != null -> R.string.ssh_edit_profile
                else -> R.string.ssh_profiles
            }))
            if (loading) {
                Text(stringResource(R.string.ssh_loading), color = colors.muted)
            } else if (profiles == null) {
                Text(stringResource(R.string.ssh_read_failed), color = colors.danger)
            } else if (editorId != null) {
                val prior = profiles.orEmpty().firstOrNull { it.id == editorId }
                if (editorId == NEW_SSH_PROFILE || prior != null) {
                    KopaSshEditor(prior, availableKeys, saving, onSave = { value ->
                        persist(value, onSuccess = { editingId = null; selectedId = value.id })
                    }, onBack = { editingId = null })
                }
            } else if (selected != null) {
                Text(selected.name, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.ssh_destination, selected.user, selected.host, selected.port), color = colors.muted)
                selected.keyName?.let { Text(stringResource(R.string.ssh_selected_key, it), color = colors.muted) }
                Text(stringResource(R.string.ssh_host_prompt), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                KlyroModalPrimaryButton(enabled = !launching && !saving, onClick = {
                    onConnect(selected)
                    onDismiss()
                }, modifier = Modifier.testTag("ssh-connect")) { Text(stringResource(R.string.ssh_connect)) }
                KlyroActionRow(stringResource(R.string.ssh_edit_profile), R.drawable.hugeicons_pen_01,
                    onClick = { editingId = selected.id }, enabled = !saving)
                KlyroActionRow(stringResource(R.string.ssh_remove_profile), R.drawable.hugeicons_trash,
                    onClick = {
                        // This deletes only a replaceable profile, never a key or known_hosts.
                        persist(selected, remove = true, onSuccess = { selectedId = null })
                    }, enabled = !saving)
                KlyroModalQuietButton(onClick = { selectedId = null }) { Text(stringResource(R.string.ssh_back)) }
            } else {
                if (profiles.orEmpty().isEmpty()) Text(stringResource(R.string.ssh_empty), color = colors.muted)
                KlyroModalPrimaryButton(enabled = profiles.orEmpty().size < KopaSshProfileStore.MAX_PROFILES,
                    onClick = { editingId = NEW_SSH_PROFILE }, modifier = Modifier.testTag("ssh-add-profile")) {
                    Text(stringResource(R.string.ssh_new_profile))
                }
                if (profiles.orEmpty().size >= KopaSshProfileStore.MAX_PROFILES) {
                    Text(stringResource(R.string.ssh_limit, KopaSshProfileStore.MAX_PROFILES), color = colors.muted)
                }
                profiles.orEmpty().forEach { profile ->
                    KlyroActionRow(profile.name, R.drawable.hugeicons_terminal,
                        subtitle = stringResource(R.string.ssh_destination, profile.user, profile.host, profile.port),
                        onClick = { selectedId = profile.id }, trailing = true)
                }
            }
            if (storeError) KlyroInlineNotice(stringResource(R.string.ssh_write_failed), isError = true)
        }
    }
}

@Composable
private fun KopaSshEditor(
    prior: KopaSshProfile?,
    keys: List<String>,
    saving: Boolean,
    onSave: (KopaSshProfile) -> Unit,
    onBack: () -> Unit
) {
    var name by rememberSaveable(prior?.id) { mutableStateOf(prior?.name.orEmpty()) }
    var host by rememberSaveable(prior?.id) { mutableStateOf(prior?.host.orEmpty()) }
    var user by rememberSaveable(prior?.id) { mutableStateOf(prior?.user.orEmpty()) }
    var port by rememberSaveable(prior?.id) { mutableStateOf(prior?.port?.toString() ?: "22") }
    var keyName by rememberSaveable(prior?.id) { mutableStateOf(prior?.keyName) }
    var showKeys by remember { mutableStateOf(false) }
    var invalid by rememberSaveable { mutableStateOf(false) }

    OutlinedTextField(name, { name = it.take(96); invalid = false }, Modifier.fillMaxWidth().testTag("ssh-profile-name"),
        label = { Text(stringResource(R.string.ssh_name)) }, shape = KlyroUiMetrics.inputFieldShape, singleLine = true, enabled = !saving)
    OutlinedTextField(host, { host = it.take(253); invalid = false }, Modifier.fillMaxWidth().testTag("ssh-profile-host"),
        label = { Text(stringResource(R.string.ssh_host)) }, shape = KlyroUiMetrics.inputFieldShape, singleLine = true, enabled = !saving,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii))
    OutlinedTextField(user, { user = it.take(64); invalid = false }, Modifier.fillMaxWidth().testTag("ssh-profile-user"),
        label = { Text(stringResource(R.string.ssh_user)) }, shape = KlyroUiMetrics.inputFieldShape, singleLine = true, enabled = !saving,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii))
    OutlinedTextField(port, { port = it.take(5); invalid = false }, Modifier.fillMaxWidth().testTag("ssh-profile-port"),
        label = { Text(stringResource(R.string.ssh_port)) }, shape = KlyroUiMetrics.inputFieldShape, singleLine = true, enabled = !saving,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    Box {
        TextButton(onClick = { showKeys = true }, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
            enabled = !saving) {
            Text(keyName?.let { stringResource(R.string.ssh_selected_key, it) } ?: stringResource(R.string.ssh_key))
        }
        KlyroAnchoredMenu(title = stringResource(R.string.ssh_key), expanded = showKeys,
            onDismissRequest = { showKeys = false }, singleChoice = true) {
            KlyroMenuChoice(stringResource(R.string.ssh_no_key), selected = keyName == null) {
                keyName = null; showKeys = false
            }
            keys.forEach { key ->
                KlyroMenuChoice(key, selected = key == keyName) { keyName = key; showKeys = false }
            }
        }
    }
    if (keys.isEmpty() || (keyName != null && keyName !in keys)) {
        Text(stringResource(R.string.ssh_key_help), color = LocalKlyroColors.current.muted, style = MaterialTheme.typography.bodySmall)
    }
    if (invalid) KlyroInlineNotice(stringResource(R.string.ssh_invalid_profile), isError = true)
    Row(horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)) {
        KlyroModalQuietButton(onClick = onBack, enabled = !saving) { Text(stringResource(R.string.ssh_back)) }
        KlyroModalPrimaryButton(enabled = !saving, modifier = Modifier.testTag("ssh-save"), onClick = {
            val profile = runCatching {
                if (prior == null) KopaSshProfile.create(name, host, user, port, keyName)
                else KopaSshProfile.restore(prior.id, name, host, user, port, keyName)
            }.getOrNull()
            if (profile == null) invalid = true else onSave(profile)
        }) { Text(stringResource(R.string.ssh_save)) }
    }
}
