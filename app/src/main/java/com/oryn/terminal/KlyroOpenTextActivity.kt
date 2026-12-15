package com.oryn.terminal

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.oryn.terminal.ui.KlyroColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Receives a single file Android granted for reading, never a path for the terminal. */
class KlyroOpenTextActivity : ComponentActivity() {
    private var state by mutableStateOf<OpenTextState>(OpenTextState.Loading)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = getSharedPreferences("klyro_ui_theme", MODE_PRIVATE)
        val mode = KlyroColors.normalizedThemeMode(preferences.getString("theme_mode", "system"))
        val accent = KlyroColors.normalizedAccent(preferences.getString("accent_id", null))
        setContent {
            val dark = mode == "dark" || mode == "mono-black" || (mode == "system" && isSystemInDarkTheme())
            val colors = if (mode.startsWith("mono-")) KlyroColors.monochrome(mode) else KlyroColors.create(dark, accent)
            MaterialTheme(colorScheme = if (colors.dark) darkColorScheme(
                primary = colors.accent, onPrimary = colors.onAccent, surface = colors.chrome,
                background = colors.background, onBackground = colors.foreground, onSurface = colors.foreground
            ) else lightColorScheme(
                primary = colors.accent, onPrimary = colors.onAccent, surface = colors.chrome,
                background = colors.background, onBackground = colors.foreground, onSurface = colors.foreground
            )) {
                KlyroOpenTextScreen(state, onClose = ::finish)
            }
        }
        val requestIntent = intent
        val uri = requestIntent?.data
        if (requestIntent == null || requestIntent.action != Intent.ACTION_VIEW || uri == null ||
            uri.scheme != "content" ||
            uri.authority.isNullOrEmpty() || uri.authority == "$packageName.updates") {
            state = OpenTextState.Failed(R.string.klyro_open_text_unsupported)
            return
        }
        val grant = Intent.FLAG_GRANT_READ_URI_PERMISSION
        if ((requestIntent.flags and grant) == 0 ||
            checkUriPermission(uri, Process.myPid(), Process.myUid(), grant) != PackageManager.PERMISSION_GRANTED) {
            state = OpenTextState.Failed(R.string.klyro_open_text_cannot_read)
            return
        }
        val selectedType = requestIntent.type
        lifecycleScope.launch {
            state = withContext(Dispatchers.IO) { readSelection(uri, selectedType) }
        }
    }

    private suspend fun readSelection(uri: Uri, selectedType: String?): OpenTextState {
        val request = currentCoroutineContext()
        return try {
            val displayName = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
                }
            val providerType = contentResolver.getType(uri) ?: selectedType
            if (!KlyroTextPreview.accepts(displayName, providerType)) {
                return OpenTextState.Failed(R.string.klyro_open_text_unsupported)
            }
            val content = contentResolver.openInputStream(uri)?.use { stream ->
                KlyroTextPreview.read(stream) { request.ensureActive() }
            } ?: return OpenTextState.Failed(R.string.klyro_open_text_cannot_read)
            OpenTextState.Ready(KlyroTextPreview.safeDisplayName(displayName), content)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: KlyroTextPreview.TooLarge) {
            OpenTextState.Failed(R.string.klyro_open_text_too_large)
        } catch (_: KlyroTextPreview.NotText) {
            OpenTextState.Failed(R.string.klyro_open_text_unsupported)
        } catch (_: IOException) {
            OpenTextState.Failed(R.string.klyro_open_text_cannot_read)
        } catch (_: RuntimeException) {
            OpenTextState.Failed(R.string.klyro_open_text_cannot_read)
        }
    }
}

internal sealed interface OpenTextState {
    data object Loading : OpenTextState
    data class Ready(val name: String, val body: String) : OpenTextState
    data class Failed(val message: Int) : OpenTextState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KlyroOpenTextScreen(state: OpenTextState, onClose: () -> Unit) {
    val title = (state as? OpenTextState.Ready)?.name?.ifBlank { null }
        ?: stringResource(R.string.klyro_open_text_title)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                actions = {
                    TextButton(onClick = onClose, modifier = Modifier.testTag("close-open-file")) {
                        Text(stringResource(R.string.klyro_open_text_close))
                    }
                }
            )
        }
    ) { insets ->
        when (state) {
            OpenTextState.Loading -> Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is OpenTextState.Failed -> Box(
                Modifier.fillMaxSize().padding(insets).padding(24.dp), contentAlignment = Alignment.Center
            ) {
                Text(stringResource(state.message), modifier = Modifier.testTag("open-file-error"))
            }
            is OpenTextState.Ready -> Column(
                Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.klyro_open_text_read_only), style = MaterialTheme.typography.labelLarge)
                SelectionContainer(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Text(
                        state.body.ifEmpty { stringResource(R.string.klyro_open_text_empty) },
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.testTag("open-file-content").padding(bottom = 16.dp)
                    )
                }
            }
        }
    }
}
