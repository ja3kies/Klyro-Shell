package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.oryn.terminal.R
import com.oryn.terminal.core.OrynPaths
import com.oryn.terminal.workspace.AndroidProjectCheck
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun KlyroAndroidProjectDialog(
    folder: String, onFolderChange: (String) -> Unit, onDismiss: () -> Unit, onPackage: (String) -> Unit
) {
    val context = LocalContext.current
    var requested by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var result by remember { mutableStateOf<AndroidProjectCheck.Result?>(null) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(requested) {
        val folderToCheck = requested?.first ?: return@LaunchedEffect
        result = withContext(Dispatchers.IO) {
            runCatching {
                val paths = OrynPaths(context.filesDir, File(context.applicationInfo.nativeLibraryDir))
                AndroidProjectCheck.check(paths.home, paths.prefix, folderToCheck)
            }.getOrElse { AndroidProjectCheck.Result(AndroidProjectCheck.Problem.FOLDER) }
        }
        loading = false
    }
    KlyroModalTheme {
        AlertDialog(
            onDismissRequest = onDismiss,
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
            containerColor = LocalKlyroColors.current.sheet,
            title = { Text(stringResource(R.string.project_check_title)) },
            text = {
                Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.project_check_explain))
                    OutlinedTextField(
                        value = folder, onValueChange = { onFolderChange(it.take(512)); result = null },
                        enabled = !loading, singleLine = true,
                        label = { Text(stringResource(R.string.project_check_folder)) },
                        placeholder = { Text("projects/Oryn") }
                    )
                    if (loading) Text(stringResource(R.string.project_check_busy))
                    result?.let { check ->
                        when (check.problem) {
                            AndroidProjectCheck.Problem.FOLDER -> Text(stringResource(R.string.project_check_invalid))
                            AndroidProjectCheck.Problem.NOT_GRADLE -> Text(stringResource(R.string.project_check_not_gradle))
                            null -> {
                                Text(stringResource(when {
                                    check.wrapper -> R.string.project_check_wrapper
                                    check.gradle -> R.string.project_check_gradle
                                    else -> R.string.project_check_no_gradle
                                }))
                                if (!check.wrapper && !check.gradle) {
                                    TextButton(modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch), onClick = { onPackage("gradle") }) { Text("Gradle · Packages") }
                                }
                                Text(stringResource(if (check.jdk) R.string.project_check_jdk else R.string.project_check_no_jdk))
                                if (!check.jdk) {
                                    TextButton(modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch), onClick = { onPackage("openjdk-17") }) { Text("OpenJDK 17 · Packages") }
                                }
                                val sdk = check.compileSdk
                                Text(if (sdk == null) stringResource(R.string.project_check_sdk_unknown)
                                else stringResource(if (check.platform) R.string.project_check_sdk_found
                                    else R.string.project_check_sdk_missing, sdk))
                                Text(stringResource(R.string.project_check_no_build))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch), enabled = folder.isNotBlank() && !loading, onClick = {
                    loading = true
                    result = null
                    requested = folder.trim() to ((requested?.second ?: 0) + 1)
                }) { Text(stringResource(R.string.project_check_run)) }
            },
            dismissButton = { TextButton(modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch), onClick = onDismiss) { Text(stringResource(R.string.project_check_back)) } }
        )
    }
}
