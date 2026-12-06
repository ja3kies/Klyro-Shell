package com.oryn.terminal.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.oryn.terminal.R
import com.oryn.terminal.commands.PromptEditorSessions
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun KlyroPromptPreference(motionEnabled: Boolean) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val colors = LocalKlyroColors.current
    var enabled by remember(context) { mutableStateOf(PromptEditorSessions.isEnabled(context)) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var weeklyReview by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(enabled) {
        weeklyReview = enabled && withContext(Dispatchers.IO) {
            try {
                PromptEditorSessions.offerWeeklyReview(context, LocalDate.now())
            } catch (_: IOException) {
                false
            }
        }
    }

    KlyroAnimatedSwitchRow(
        stringResource(R.string.prompt_suggestions_label),
        stringResource(R.string.prompt_suggestions_help),
        checked = enabled,
        motionEnabled = motionEnabled,
        onCheckedChange = { next ->
            if (!busy) scope.launch {
                busy = true
                failed = false
                try {
                    withContext(Dispatchers.IO) { PromptEditorSessions.setEnabled(context, next) }
                } catch (_: IOException) {
                    failed = true
                } finally {
                    enabled = PromptEditorSessions.isEnabled(context)
                    busy = false
                }
            }
        }
    )
    if (failed) Text(
        stringResource(R.string.prompt_suggestions_error),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall
    )
    if (weeklyReview) Text(
        stringResource(R.string.prompt_suggestions_weekly),
        style = MaterialTheme.typography.bodySmall
    )
    TextButton(onClick = { confirmClear = true }, enabled = !busy,
        modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
        Text(stringResource(R.string.prompt_suggestions_clear))
    }

    if (confirmClear) KlyroModalTheme {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmClear = false },
            shape = RoundedCornerShape(KlyroUiMetrics.modalCorner),
            containerColor = colors.sheet,
            title = { Text(stringResource(R.string.prompt_suggestions_clear_title)) },
            text = { Text(stringResource(R.string.prompt_suggestions_clear_help)) },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch),
                    onClick = {
                        scope.launch {
                            failed = false
                            busy = true
                            try {
                                withContext(Dispatchers.IO) { PromptEditorSessions.clear(context) }
                                weeklyReview = false
                                confirmClear = false
                            } catch (_: IOException) {
                                confirmClear = false
                                failed = true
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text(stringResource(R.string.prompt_suggestions_clear_action), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }, enabled = !busy,
                    modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }
}
